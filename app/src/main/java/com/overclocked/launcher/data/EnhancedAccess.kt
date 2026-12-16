package com.overclocked.launcher.data

import android.content.Context
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.os.IBinder
import android.os.Parcel
import android.util.Base64
import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.security.SecureRandom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Rift Resume Tier 1: enhanced device access.
 *
 * Android gives unprivileged apps no way to see other apps'
 * tasks or bring one forward — that is exactly what Recents
 * does, and it is why Cocoon-style resume needs privilege.
 * AYN/Retroid handhelds expose an undocumented root shell
 * bridge (the "PServerBinder" binder service; AYANEO devices
 * ship /product/bin/xsu). With the user's explicit consent
 * (Settings → System → Device access, default OFF), Rift
 * launches a tiny root helper (app_process running
 * RiftTaskHelper from a dex asset) through that bridge. The
 * helper reads the real task list (IActivityTaskManager),
 * brings the session's task forward the way Recents does
 * (setFocusedTask — never an activity intent), and streams
 * task-removal/top-change events for ground-truth liveness.
 *
 * Everything here degrades silently to Tier 2 (launcher-intent
 * bring-forward + UsageStats liveness) when the bridge is
 * absent, the helper dies, or consent is off. The bridge is a
 * vendor implementation detail AYN could close in a firmware
 * update; the runtime probe is what keeps that safe.
 */
object EnhancedAccess {

    private const val TAG = "RiftResume"
    private const val PSERVER_SERVICE = "PServerBinder"
    private const val XSU_PATH = "/product/bin/xsu"
    private const val HELPER_CLASS = "com.overclocked.launcher.helper.RiftTaskHelper"
    private const val DEX_ASSET = "enhanced-access/classes.dex.b64"

    enum class Route { PSERVER, XSU }

    enum class HelperState { OFF, STARTING, RUNNING, UNAVAILABLE, UNRESPONSIVE }

    enum class FocusResult { FOCUSED, MISMATCH, TASK_GONE, UNAVAILABLE }

    /** Post-focus verification detail (fix #3). */
    enum class FocusVerify { GAME_ON_TOP, FRONTEND_ON_TOP, TASK_FORWARD_OTHER_TOP, NOT_FOCUSED, UNAVAILABLE }

    /**
     * One snapshot read classified for the fold decision:
     * INVALID means the helper gave no usable evidence (error,
     * timeout, or an empty task list — a live device always
     * has tasks, so empty is a helper failure, never proof
     * the session's task died).
     */
    data class SnapshotRead(
        val read: ResumeLogic.Tier1Read,
        val task: TaskInfo?,
        val tasks: List<TaskInfo>,
        val detail: String,
    )

    data class TaskInfo(
        val taskId: Int,
        val basePackage: String?,
        val baseClass: String?,
        val topClass: String?,
        val displayId: Int,
        val numActivities: Int,
        val focused: Boolean,
    )

    sealed interface HelperEvent {
        data class TaskRemoved(val taskId: Int) : HelperEvent
        data class TopChanged(val taskId: Int, val topClass: String?) : HelperEvent
        data class FocusChanged(val taskId: Int) : HelperEvent
    }

    /** Liveness source Tier 1 slots into; Tier 2 is UsageStats. */
    interface TaskLivenessSource {
        suspend fun snapshot(): List<TaskInfo>?
    }

    /** Resume executor Tier 1 slots into; Tier 2 is intents. */
    interface TaskResumeExecutor {
        suspend fun focusSessionTask(session: PlaySession): FocusResult
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private var appContext: Context? = null
    private var socketName: String? = null
    private var token: String? = null
    private var commandSocket: LocalSocket? = null
    private var commandWriter: OutputStreamWriter? = null
    private var commandReader: BufferedReader? = null
    private var watchJob: Job? = null
    private var route: Route? = null

    private val _state = MutableStateFlow(HelperState.OFF)
    val state: StateFlow<HelperState> = _state

    private val _events = MutableSharedFlow<HelperEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<HelperEvent> = _events

    fun init(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    fun currentRoute(): Route? = route

    // ---- capability probe ----

    /**
     * Which root bridge (if any) answers on this device.
     * PServer: transact(0) with [command, "1"], reply byte
     * array is stdout (protocol from PULSE's open code).
     */
    suspend fun probe(): Route? = withContext(Dispatchers.IO) {
        if (pserverExec("id")?.contains("uid=0") == true) return@withContext Route.PSERVER
        if (File(XSU_PATH).exists() && xsuExec("id")?.contains("uid=0") == true) {
            return@withContext Route.XSU
        }
        null
    }

    private fun pserverBinder(): IBinder? = runCatching {
        val serviceManager = Class.forName("android.os.ServiceManager")
        serviceManager.getMethod("getService", String::class.java)
            .invoke(null, PSERVER_SERVICE) as? IBinder
    }.getOrNull()

    private fun pserverExec(command: String): String? {
        val binder = pserverBinder() ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeStringArray(arrayOf(command, "1"))
            if (!binder.transact(0, data, reply, 0)) return null
            val bytes = reply.createByteArray() ?: return null
            String(bytes, Charsets.UTF_8)
        } catch (t: Throwable) {
            Log.w(TAG, "tier1: PServer exec failed: ${t.message}")
            null
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun xsuExec(command: String): String? = runCatching {
        val process = ProcessBuilder(XSU_PATH, "-c", command)
            .redirectErrorStream(true)
            .start()
        val out = process.inputStream.bufferedReader().readText()
        process.waitFor()
        out
    }.getOrNull()

    private fun rootExec(command: String): String? = when (route) {
        Route.PSERVER -> pserverExec(command)
        Route.XSU -> xsuExec(command)
        null -> null
    }

    // ---- helper lifecycle ----

    /** Extract the helper dex, launch it as root, connect. */
    suspend fun start(): Boolean = withContext(Dispatchers.IO) { mutex.withLock {
        val context = appContext ?: return@withLock false
        if (_state.value == HelperState.RUNNING && pingLocked()) return@withLock true
        _state.value = HelperState.STARTING
        val found = probe()
        if (found == null) {
            _state.value = HelperState.UNAVAILABLE
            Log.w(TAG, "tier1: no root bridge on this device")
            return@withLock false
        }
        route = found
        val dir = File(context.filesDir, "enhanced").apply { mkdirs() }
        val dexFile = File(dir, "classes.dex")
        val extracted = runCatching {
            val b64 = context.assets.open(DEX_ASSET).bufferedReader().readText()
            dexFile.writeBytes(Base64.decode(b64, Base64.DEFAULT))
            true
        }.getOrDefault(false)
        if (!extracted) {
            _state.value = HelperState.UNAVAILABLE
            Log.w(TAG, "tier1: helper dex asset missing/unreadable")
            return@withLock false
        }
        val tokenValue = ByteArray(24).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        token = tokenValue
        val tokenFile = File(dir, "token").apply { writeText(tokenValue) }
        val socket = "rift-helper-" + tokenValue.take(12)
        socketName = socket
        val logFile = File(dir, "helper.log")
        val launchScript = File(dir, "launch.sh")
        launchScript.writeText(
            "#!/system/bin/sh\n" +
                "( CLASSPATH=${dexFile.absolutePath} /system/bin/app_process /system/bin " +
                "$HELPER_CLASS $socket ${tokenFile.absolutePath} >> ${logFile.absolutePath} 2>&1 & )\n" +
                "echo started\n",
        )
        // Short command: AYN's PServer truncates long ones.
        val out = rootExec("sh ${launchScript.absolutePath}")
        Log.i(TAG, "tier1: helper launch via $found -> ${out?.trim()}")
        val connected = connectWithRetry()
        if (!connected) {
            _state.value = HelperState.UNRESPONSIVE
            Log.w(TAG, "tier1: helper did not answer on socket $socket")
            return@withLock false
        }
        _state.value = HelperState.RUNNING
        startWatch()
        Log.i(TAG, "tier1: helper running (route=$found)")
        true
    } }

    suspend fun stop() = withContext(Dispatchers.IO) { mutex.withLock {
        runCatching { sendCommandLocked("QUIT") }
        closeCommandSocket()
        watchJob?.cancel()
        watchJob = null
        if (_state.value != HelperState.UNAVAILABLE) _state.value = HelperState.OFF
        Log.i(TAG, "tier1: helper stopped")
    } }

    /** True when the helper answers PING (starts it if needed). */
    suspend fun ensureHealthy(): Boolean {
        if (_state.value == HelperState.RUNNING) {
            val ok = mutex.withLock { pingLocked() }
            if (ok) return true
            _state.value = HelperState.UNRESPONSIVE
        }
        return start()
    }

    private suspend fun connectWithRetry(): Boolean {
        repeat(12) {
            if (connectOnce()) return true
            delay(250)
        }
        return false
    }

    private fun connectOnce(): Boolean {
        val socket = socketName ?: return false
        val tokenValue = token ?: return false
        return runCatching {
            closeCommandSocket()
            val local = LocalSocket()
            local.connect(LocalSocketAddress(socket, LocalSocketAddress.Namespace.ABSTRACT))
            local.soTimeout = 2_000
            val writer = OutputStreamWriter(local.outputStream, Charsets.UTF_8)
            val reader = BufferedReader(InputStreamReader(local.inputStream, Charsets.UTF_8))
            writer.write("AUTH $tokenValue\n")
            writer.flush()
            if (reader.readLine() != "OK") {
                local.close()
                return false
            }
            commandSocket = local
            commandWriter = writer
            commandReader = reader
            true
        }.getOrDefault(false)
    }

    private fun closeCommandSocket() {
        runCatching { commandSocket?.close() }
        commandSocket = null
        commandWriter = null
        commandReader = null
    }

    private fun pingLocked(): Boolean {
        if (commandSocket == null && !connectOnce()) return false
        return sendCommandLocked("PING")?.firstOrNull() == "PONG"
    }

    /** Send one command; returns reply lines up to END/OK-style terminators handled by caller. */
    private fun sendCommandLocked(command: String): List<String>? {
        val writer = commandWriter ?: return null
        val reader = commandReader ?: return null
        return runCatching {
            writer.write(command + "\n")
            writer.flush()
            val lines = ArrayList<String>()
            while (true) {
                val line = reader.readLine() ?: return null
                lines += line
                if (line == "END" || line == "PONG" || line == "BYE" ||
                    line.startsWith("OK") || line.startsWith("MISMATCH") ||
                    line.startsWith("NOTFOUND") || line.startsWith("ERR")
                ) break
            }
            lines
        }.getOrElse {
            Log.w(TAG, "tier1: command '$command' failed: ${it.message}")
            closeCommandSocket()
            null
        }
    }

    // ---- task operations ----

    suspend fun snapshot(): List<TaskInfo>? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (_state.value != HelperState.RUNNING && !pingLocked()) {
                _state.value = HelperState.UNRESPONSIVE
                return@withLock dumpsysFallback()
            }
            val lines = sendCommandLocked("SNAPSHOT") ?: run {
                _state.value = HelperState.UNRESPONSIVE
                ResumeDiagnostics.record("tier1-snapshot", "result=unavailable reason=no-reply")
                return@withLock dumpsysFallback()
            }
            // Fix #3: a helper-side snapshot failure must read
            // as no evidence (null), never as an empty task
            // list. #113's helper swallowed reflection errors
            // into an empty END-terminated reply, which the
            // regain handler treated as ground-truth "task
            // absent" and folded live sessions.
            // Fix #4: an ERR (or a missing END) falls through
            // to the client-side dumpsys route before giving
            // up — Chris's Odin helper threw
            // NoSuchMethodException on every snapshot, and a
            // snapshot must essentially never be INVALID
            // while the root bridge answers.
            val errorLine = lines.firstOrNull { it.startsWith("ERR") }
            if (errorLine != null || lines.lastOrNull() != "END") {
                ResumeDiagnostics.record(
                    "tier1-snapshot",
                    "result=invalid error=${errorLine ?: "missing END"} lines=${lines.size}",
                )
                return@withLock dumpsysFallback()
            }
            val routeLine = lines.firstOrNull { it.startsWith("ROUTE ") }
            val tasks = lines.mapNotNull { parseTaskLine(it) }
            ResumeDiagnostics.record(
                "tier1-snapshot",
                "result=ok snapshot-route=${routeLine?.removePrefix("ROUTE ") ?: "reflect-legacy"} " +
                    "tasks=${tasks.size}",
            )
            tasks
        }
    }

    /**
     * Fix #4 client-side snapshot fallback: run
     * `dumpsys activity recents` through the root bridge and
     * parse it ([DumpsysRecentsParser]). Independent of the
     * helper dex, so even a stale helper that still throws
     * NoSuchMethodException cannot blind Tier 1. Null only
     * when the bridge itself gives nothing parseable.
     */
    private fun dumpsysFallback(): List<TaskInfo>? {
        val dump = rootExec("dumpsys activity recents")
        if (dump.isNullOrBlank()) {
            ResumeDiagnostics.record(
                "tier1-snapshot",
                "result=invalid snapshot-route=dumpsys-client error=no-dumpsys-output route=$route",
            )
            return null
        }
        val tasks = DumpsysRecentsParser.parse(dump).map {
            TaskInfo(
                taskId = it.taskId,
                basePackage = it.basePackage,
                baseClass = it.baseClass,
                topClass = it.topClass,
                displayId = 0,
                numActivities = it.numActivities,
                focused = it.focused,
            )
        }
        if (tasks.isEmpty()) {
            ResumeDiagnostics.record(
                "tier1-snapshot",
                "result=invalid snapshot-route=dumpsys-client error=unparseable chars=${dump.length}",
            )
            return null
        }
        ResumeDiagnostics.record(
            "tier1-snapshot",
            "result=ok snapshot-route=dumpsys-client tasks=${tasks.size}",
        )
        return tasks
    }

    private fun parseTaskLine(line: String): TaskInfo? {
        // TASK <id> <displayId> <numActivities> <focused 0/1> <basePkg|-> <baseClass|-> <topClass|->
        val parts = line.split(' ')
        if (parts.size < 8 || parts[0] != "TASK") return null
        fun field(v: String): String? = if (v == "-") null else v
        return TaskInfo(
            taskId = parts[1].toIntOrNull() ?: return null,
            displayId = parts[2].toIntOrNull() ?: 0,
            numActivities = parts[3].toIntOrNull() ?: 0,
            focused = parts[4] == "1",
            basePackage = field(parts[5]),
            baseClass = field(parts[6]),
            topClass = field(parts[7]),
        )
    }

    /**
     * The task hosting [session]: the bound taskId when it
     * still matches the session package, else the unique task
     * whose base package is the session's and whose top is the
     * game (or frontend) class. Null = no candidate (the task
     * is gone, or identity is ambiguous — never guess).
     */
    fun TaskInfo.toSnapshot(): TaskSnapshot = TaskSnapshot(
        taskId = taskId,
        basePackage = basePackage,
        baseClass = baseClass,
        topClass = topClass,
        focused = focused,
        numActivities = numActivities,
    )

    /**
     * The task hosting [session] (see [TaskMatching] for the
     * identity rules). Null = no candidate — ambiguous or
     * absent; the caller decides what absence means, and a
     * single absence never folds (fix #3).
     */
    fun matchTask(tasks: List<TaskInfo>, session: PlaySession): TaskInfo? {
        val matched = TaskMatching.match(tasks.map { it.toSnapshot() }, session) ?: return null
        return tasks.firstOrNull { it.taskId == matched.taskId }
    }

    /**
     * Read the session's task from one snapshot, classified
     * for [ResumeLogic.decideFold]. Records the read's inputs
     * (snapshot size, the package's tasks, match outcome) so
     * a wrong ABSENT names its evidence on-device.
     */
    suspend fun readSessionTask(session: PlaySession): SnapshotRead {
        val tasks = snapshotBounded()
        if (tasks == null) {
            ResumeDiagnostics.record(
                "tier1-read",
                "result=INVALID reason=snapshot-null state=${_state.value} " +
                    ResumeDiagnostics.sessionSummary(session),
            )
            return SnapshotRead(ResumeLogic.Tier1Read.INVALID, null, emptyList(), "snapshot null")
        }
        if (tasks.isEmpty()) {
            ResumeDiagnostics.record(
                "tier1-read",
                "result=INVALID reason=empty-snapshot state=${_state.value} " +
                    ResumeDiagnostics.sessionSummary(session),
            )
            return SnapshotRead(ResumeLogic.Tier1Read.INVALID, null, tasks, "empty snapshot")
        }
        val snapshots = tasks.map { it.toSnapshot() }
        val task = matchTask(tasks, session)
        val detail = "tasks=${tasks.size} " +
            TaskMatching.describePackageTasks(snapshots, session.packageName) +
            " matched=${task?.taskId}"
        ResumeDiagnostics.record(
            "tier1-read",
            "result=${if (task != null) "PRESENT" else "ABSENT"} $detail " +
                ResumeDiagnostics.sessionSummary(session),
        )
        return SnapshotRead(
            read = if (task != null) ResumeLogic.Tier1Read.PRESENT else ResumeLogic.Tier1Read.ABSENT,
            task = task,
            tasks = tasks,
            detail = detail,
        )
    }

    /**
     * Bring the session's task forward (setFocusedTask, the
     * Recents operation). The helper verifies the task's top
     * activity before focusing and the focused task after;
     * a mismatch focuses nothing. Every attempt records its
     * path and result (fix #3: #113's focus could fail
     * silently into a cold launch).
     */
    suspend fun focusSessionTask(session: PlaySession): FocusResult {
        val read = readSessionTask(session)
        val task = read.task ?: return when (read.read) {
            ResumeLogic.Tier1Read.ABSENT -> {
                ResumeDiagnostics.record(
                    "tier1-focus",
                    "result=TASK_GONE taskId=${session.taskId} ${read.detail}",
                )
                FocusResult.TASK_GONE
            }
            else -> {
                ResumeDiagnostics.record(
                    "tier1-focus",
                    "result=UNAVAILABLE read=${read.read} ${read.detail}",
                )
                FocusResult.UNAVAILABLE
            }
        }
        val expectedTop = task.topClass ?: "-"
        val reply = withContext(Dispatchers.IO) {
            mutex.withLock {
                sendCommandLocked("FOCUS ${task.taskId} $expectedTop")?.firstOrNull()
            }
        }
        ResumeDiagnostics.record(
            "tier1-focus",
            "taskId=${task.taskId} expectedTop=$expectedTop reply=$reply state=${_state.value}",
        )
        if (reply == null) return FocusResult.UNAVAILABLE
        return when {
            reply.startsWith("OK") -> FocusResult.FOCUSED
            reply.startsWith("NOTFOUND") -> FocusResult.TASK_GONE
            reply.startsWith("MISMATCH") -> FocusResult.MISMATCH
            else -> FocusResult.UNAVAILABLE
        }
    }

    /**
     * After a focus: what actually came forward? The session
     * task focused with the game (or a single-activity
     * frontend) on top is a true resume; the task focused
     * with an unrecorded top class is still the Recents
     * outcome (the task is forward; the top is whatever the
     * user left). The frontend on top of a two-activity
     * emulator means the game activity is not on top — the
     * caller runs the Tier 2 game-activity step.
     */
    suspend fun verifyFocusedDetailed(session: PlaySession): FocusVerify {
        val tasks = snapshotBounded() ?: return FocusVerify.UNAVAILABLE
        val focused = tasks.firstOrNull { it.focused }
        val task = matchTask(tasks, session)
        val verdict = when {
            focused == null || task == null || focused.taskId != task.taskId ->
                FocusVerify.NOT_FOCUSED
            focused.topClass == session.gameActivityClass ||
                session.gameActivityClass == null ||
                session.gameActivityClass == session.frontendClass ->
                FocusVerify.GAME_ON_TOP
            focused.topClass == session.frontendClass -> FocusVerify.FRONTEND_ON_TOP
            else -> FocusVerify.TASK_FORWARD_OTHER_TOP
        }
        ResumeDiagnostics.record(
            "tier1-verify",
            "verdict=$verdict focusedTask=${focused?.taskId} focusedTop=${focused?.topClass} " +
                "matchedTask=${task?.taskId} " + ResumeDiagnostics.sessionSummary(session),
        )
        return verdict
    }

    /** After a focus: is the session's task the focused one with the game on top? */
    suspend fun verifyFocused(session: PlaySession): Boolean =
        verifyFocusedDetailed(session) == FocusVerify.GAME_ON_TOP

    // ---- watch stream ----

    private fun startWatch() {
        watchJob?.cancel()
        watchJob = scope.launch {
            val socket = socketName ?: return@launch
            val tokenValue = token ?: return@launch
            runCatching {
                val local = LocalSocket()
                local.connect(LocalSocketAddress(socket, LocalSocketAddress.Namespace.ABSTRACT))
                val writer = OutputStreamWriter(local.outputStream, Charsets.UTF_8)
                val reader = BufferedReader(InputStreamReader(local.inputStream, Charsets.UTF_8))
                writer.write("AUTH $tokenValue\n")
                writer.flush()
                if (reader.readLine() != "OK") return@launch
                writer.write("WATCH\n")
                writer.flush()
                while (true) {
                    val line = reader.readLine() ?: break
                    parseEvent(line)?.let { _events.tryEmit(it) }
                }
            }.onFailure {
                Log.w(TAG, "tier1: watch stream ended: ${it.message}")
                if (_state.value == HelperState.RUNNING) _state.value = HelperState.UNRESPONSIVE
            }
        }
    }

    private fun parseEvent(line: String): HelperEvent? {
        // EVENT TASK_REMOVED <id> | EVENT TOP <id> <class|-> | EVENT FOCUS <id>
        val parts = line.split(' ')
        if (parts.size < 3 || parts[0] != "EVENT") return null
        val id = parts[2].toIntOrNull() ?: return null
        return when (parts[1]) {
            "TASK_REMOVED" -> HelperEvent.TaskRemoved(id)
            "TOP" -> HelperEvent.TopChanged(id, parts.getOrNull(3)?.takeIf { it != "-" })
            "FOCUS" -> HelperEvent.FocusChanged(id)
            else -> null
        }
    }

    /** Bounded snapshot for callers that must not hang the UI. */
    suspend fun snapshotBounded(timeoutMs: Long = 1_500): List<TaskInfo>? {
        val result = withTimeoutOrNull(timeoutMs) { snapshot() }
        if (result == null) {
            ResumeDiagnostics.record(
                "tier1-snapshot",
                "result=null state=${_state.value} route=$route timeoutMs=$timeoutMs",
            )
        }
        return result
    }
}
