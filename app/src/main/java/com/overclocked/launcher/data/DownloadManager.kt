package com.overclocked.launcher.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Concurrent downloads for the Downloads hub (Chris, Dec 16, 2026):
 * updating several emulators used to allow only one download at a
 * time because the UI kept a single "downloading" id. This manager
 * owns the queue instead:
 *
 * - Up to [MAX_CONCURRENT] downloads run at once; further taps queue
 *   and start automatically as slots free.
 * - Every download carries its own state (Queued / Downloading % /
 *   Done / Failed / Cancelled) in [tasks], keyed by a stable id, so
 *   rows render independently and one failure never touches another
 *   download.
 * - Tapping an active row cancels just that download; the slot frees
 *   for the next queued item.
 * - The same id enqueued twice while active is a no-op (double-tap
 *   safe), and staging files are already unique per download
 *   ([RiftStorage.stagingFile]), so parallel writes never collide.
 *
 * The manager runs on its own scope, so downloads keep going while
 * the user moves around Settings or closes the driver dialog —
 * previously the composition-scoped launch cancelled them. State is
 * in-memory only: if the process dies, in-flight and queued
 * downloads drop (the same as before this change; partial staging
 * files are re-downloadable).
 *
 * Network budget: downloads are plain asset fetches. The only API
 * traffic stays inside [DownloadsHub]'s existing cached-state /
 * [GitHubBudget] paths — a cache-miss emulator fetch still goes
 * through the shared budget manager exactly as a single download
 * did, and progress reporting adds no requests.
 */
object DownloadManager {

    /** Downloads running at once; the rest wait in the queue. */
    const val MAX_CONCURRENT = 3

    enum class Kind { EMULATOR, DRIVER }

    enum class Status { QUEUED, DOWNLOADING, DONE, FAILED, CANCELLED }

    data class TaskState(
        val id: String,
        val kind: Kind,
        /** Display name (emulator name or driver file name). */
        val label: String,
        val status: Status,
        /** 0f..1f while downloading; -1f when the size is unknown. */
        val progress: Float = 0f,
        /** Emulator APK location when DONE; driver file name when DONE. */
        val resultLocation: String? = null,
        /** When the task reached DONE/FAILED/CANCELLED; 0 while active. */
        val finishedAtMs: Long = 0L,
    ) {
        val isActive: Boolean get() = status == Status.QUEUED || status == Status.DOWNLOADING
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val semaphore = Semaphore(MAX_CONCURRENT)
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _tasks = MutableStateFlow<Map<String, TaskState>>(emptyMap())
    val tasks: StateFlow<Map<String, TaskState>> = _tasks.asStateFlow()

    // Bug 14 (Dec 20): completion notices fire exactly once.
    // Finished tasks stay in [tasks] for the process lifetime,
    // so a screen that re-composes (re-entering a console) must
    // not treat an old DONE as news. The gate lives here, next
    // to the state it guards, instead of in a composition-local
    // "handled" set that dies with the screen.
    private val completionGate = DownloadCompletionGate()

    /**
     * Consumes the completion notice for the run of [taskId]
     * that finished at [finishedAtMs]: true exactly once per
     * run, false on every later observation (console re-entry
     * included). Callers toast only on true.
     */
    fun consumeCompletionNotice(taskId: String, finishedAtMs: Long): Boolean =
        completionGate.consume(taskId, finishedAtMs)

    /**
     * Marks a finished run as already seen without firing its
     * notice — for a completion a screen first observes long
     * after it happened (it was never armed in that screen, so
     * the notice belongs to the moment of completion, which
     * the Blade toast already covered).
     */
    fun markCompletionSeen(taskId: String, finishedAtMs: Long) =
        completionGate.seed(taskId, finishedAtMs)

    fun emulatorTaskId(entryId: String): String = "emu:$entryId"

    fun driverTaskId(url: String): String = "drv:$url"

    fun task(id: String): TaskState? = _tasks.value[id]

    /** Queue an emulator APK download (or return the active one). */
    fun enqueueEmulator(context: Context, entry: EmulatorEntry): String {
        val appContext = context.applicationContext
        return enqueue(emulatorTaskId(entry.id), Kind.EMULATOR, entry.name) { onProgress ->
            DownloadsHub.downloadEmulatorApk(appContext, entry, onProgress)
        }
    }

    /** Queue a driver zip download (or return the active one). */
    fun enqueueDriver(context: Context, asset: DriverAsset): String {
        val appContext = context.applicationContext
        return enqueue(driverTaskId(asset.url), Kind.DRIVER, asset.name) { onProgress ->
            if (DownloadsHub.downloadDriverAsset(appContext, asset, onProgress)) asset.name else null
        }
    }

    /**
     * Queue [block] under [id]. The block returns a result location
     * on success or null on failure, reporting progress as
     * (downloaded, total) with total <= 0 for unknown sizes.
     * Enqueueing an id that is already queued/downloading returns
     * the existing task unchanged.
     */
    fun enqueue(
        id: String,
        kind: Kind,
        label: String,
        block: suspend (onProgress: (Long, Long) -> Unit) -> String?,
    ): String {
        val existing = _tasks.value[id]
        if (existing != null && existing.isActive) return id
        // A fresh run of this id earns a fresh completion
        // notice (Bug 14): forget the previous run's
        // consumption so its DONE/FAILED can fire once.
        completionGate.reset(id)
        _tasks.update { it + (id to TaskState(id, kind, label, Status.QUEUED)) }
        val job = scope.launch {
            try {
                semaphore.withPermit {
                    updateTask(id) {
                        if (it.status == Status.QUEUED) it.copy(status = Status.DOWNLOADING, progress = 0f) else it
                    }
                    // Cancelled between queueing and the slot freeing.
                    if (_tasks.value[id]?.status == Status.CANCELLED) throw CancellationException()
                    val result = block { done, total -> reportProgress(id, done, total) }
                    // A download aborted by cancellation returns null;
                    // never let that read as a plain failure.
                    if (currentCoroutineContext()[Job]?.isActive == false) throw CancellationException()
                    updateTask(id) { current ->
                        if (current.status != Status.DOWNLOADING) current
                        else if (result != null) current.copy(
                            status = Status.DONE,
                            progress = 1f,
                            resultLocation = result,
                            finishedAtMs = System.currentTimeMillis(),
                        )
                        else current.copy(
                            status = Status.FAILED,
                            finishedAtMs = System.currentTimeMillis(),
                        )
                    }
                }
            } catch (e: CancellationException) {
                updateTask(id) { current ->
                    if (current.isActive) current.copy(
                        status = Status.CANCELLED,
                        finishedAtMs = System.currentTimeMillis(),
                    ) else current
                }
                throw e
            } catch (e: Exception) {
                updateTask(id) { current ->
                    if (current.isActive) current.copy(
                        status = Status.FAILED,
                        finishedAtMs = System.currentTimeMillis(),
                    ) else current
                }
            } finally {
                jobs.remove(id)
            }
        }
        jobs[id] = job
        return id
    }

    /** Cancel one queued/downloading task; finished tasks are untouched. */
    fun cancel(id: String) {
        val task = _tasks.value[id] ?: return
        if (!task.isActive) return
        updateTask(id) { it.copy(status = Status.CANCELLED, finishedAtMs = System.currentTimeMillis()) }
        jobs[id]?.cancel()
    }

    /** Drop a finished task so its row returns to the plain state. */
    fun dismiss(id: String) {
        val task = _tasks.value[id] ?: return
        if (task.isActive) return
        completionGate.reset(id)
        _tasks.update { it - id }
    }

    private fun reportProgress(id: String, done: Long, total: Long) {
        val fraction = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
        updateTask(id) { current ->
            if (current.status != Status.DOWNLOADING) current
            else {
                // Throttle: state writes only on whole-percent moves
                // (or indeterminate flips), so a fast download does
                // not recompose the list per 8 KB chunk.
                val changed = (fraction < 0f) != (current.progress < 0f) ||
                    abs(fraction - current.progress) >= 0.01f ||
                    fraction >= 1f
                if (changed) current.copy(progress = fraction) else current
            }
        }
    }

    private fun updateTask(id: String, transform: (TaskState) -> TaskState) {
        _tasks.update { map ->
            val current = map[id] ?: return@update map
            map + (id to transform(current))
        }
    }
}

/**
 * Once-only gate for download-completion notices (Bug 14,
 * Dec 20, 2026). Pure logic, no Android types, so the
 * fire-once contract is unit-testable.
 *
 * A run is identified by (taskId, finishedAtMs): the same id
 * re-downloaded later finishes at a new timestamp and earns
 * a new notice. [consume] returns true for a run exactly
 * once; [seed] records a run as seen without firing (a
 * screen that first observes a long-finished task must not
 * replay its notice); [reset] forgets an id entirely when
 * a new run starts or the task is dismissed.
 */
internal class DownloadCompletionGate {
    private val seen = HashMap<String, Long>()

    @Synchronized
    fun consume(taskId: String, finishedAtMs: Long): Boolean {
        if (finishedAtMs <= 0L) return false
        if (seen[taskId] == finishedAtMs) return false
        seen[taskId] = finishedAtMs
        return true
    }

    @Synchronized
    fun seed(taskId: String, finishedAtMs: Long) {
        if (finishedAtMs <= 0L) return
        if (seen[taskId] != finishedAtMs) seen[taskId] = finishedAtMs
    }

    @Synchronized
    fun reset(taskId: String) {
        seen.remove(taskId)
    }
}
