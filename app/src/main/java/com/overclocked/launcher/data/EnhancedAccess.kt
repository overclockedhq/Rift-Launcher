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
                return@withLock null
            }
            val lines = sendCommandLocked("SNAPSHOT") ?: run {
                _state.value = HelperState.UNRESPONSIVE
                return@withLock null
            }
            lines.mapNotNull { parseTaskLine(it) }
        }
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
    fun matchTask(tasks: List<TaskInfo>, session: PlaySession): TaskInfo? {
        val pkg = session.packageName ?: return null
        val pkgTasks = tasks.filter { it.basePackage == pkg }
        if (session.taskId >= 0) {
            pkgTasks.firstOrNull { it.taskId == session.taskId }?.let { return it }
        }
        val candidates = pkgTasks.filter {
            it.topClass == session.gameActivityClass || it.topClass == session.frontendClass
        }
        return candidates.singleOrNull()
    }

    /**
     * Bring the session's task forward (setFocusedTask, the
     * Recents operation). The helper verifies the task's top
     * activity before focusing and the focused task after;
     * a mismatch focuses nothing.
     */
    suspend fun focusSessionTask(session: PlaySession): FocusResult {
        val tasks = snapshot() ?: return FocusResult.UNAVAILABLE
        val task = matchTask(tasks, session) ?: return FocusResult.TASK_GONE
        val expectedTop = task.topClass ?: "-"
        val reply = withContext(Dispatchers.IO) {
            mutex.withLock {
                sendCommandLocked("FOCUS ${task.taskId} $expectedTop")?.firstOrNull()
            }
        } ?: return FocusResult.UNAVAILABLE
        return when {
            reply.startsWith("OK") -> FocusResult.FOCUSED
            reply.startsWith("NOTFOUND") -> FocusResult.TASK_GONE
            reply.startsWith("MISMATCH") -> {
                Log.w(TAG, "tier1: focus mismatch task=${task.taskId} reply=$reply")
                FocusResult.MISMATCH
            }
            else -> FocusResult.UNAVAILABLE
        }
    }

    /** After a focus: is the session's task the focused one with the game on top? */
    suspend fun verifyFocused(session: PlaySession): Boolean {
        val tasks = snapshot() ?: return false
        val focused = tasks.firstOrNull { it.focused } ?: return false
        val task = matchTask(tasks, session) ?: return false
        return focused.taskId == task.taskId &&
            (focused.topClass == session.gameActivityClass || focused.topClass == session.frontendClass)
    }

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
    suspend fun snapshotBounded(timeoutMs: Long = 1_500): List<TaskInfo>? =
        withTimeoutOrNull(timeoutMs) { snapshot() }
}
