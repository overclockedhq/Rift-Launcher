package com.overclocked.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.WindowManager
import kotlin.math.roundToInt

/**
 * v0.3.5: the About page's launcher + device snapshot. No extra permissions.
 * Friendly names are best-effort (known handhelds and chip ids); anything
 * unknown falls back to the raw Build values.
 */
data class DeviceSnapshot(
    val launcherVersion: String,
    val launcherCode: Int,
    val deviceName: String,
    val manufacturer: String,
    val model: String,
    val chip: String,
    val gpu: String?,
    val ramTotalBytes: Long,
    val storageTotalBytes: Long,
    val storageFreeBytes: Long,
    val androidRelease: String,
    val sdk: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val densityDpi: Int,
) {
    fun copyable(): String = buildString {
        appendLine("Rift by Overclocked $launcherVersion ($launcherCode)")
        appendLine("Device: $deviceName")
        appendLine("Model: $manufacturer $model")
        appendLine("Chip: $chip")
        appendLine("GPU: ${gpu ?: "Unknown"}")
        appendLine("RAM: ${formatGb(ramTotalBytes)}")
        appendLine("Storage: ${formatGb(storageFreeBytes)} free of ${formatGb(storageTotalBytes)}")
        appendLine("Android $androidRelease (API $sdk)")
        appendLine("Screen: ${screenWidth}x${screenHeight} @ ${densityDpi}dpi")
    }.trim()
}

object DeviceInfo {
    fun snapshot(context: Context): DeviceSnapshot {
        val dm = context.resources.displayMetrics
        val (sw, sh) = screenPx(context)
        val (total, free) = storage()
        return DeviceSnapshot(
            launcherVersion = com.overclocked.launcher.BuildConfig.VERSION_NAME,
            launcherCode = com.overclocked.launcher.BuildConfig.VERSION_CODE,
            deviceName = friendlyDeviceName(Build.MANUFACTURER, Build.MODEL, Build.DEVICE),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            chip = friendlyChipName(
                if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else null,
                Build.HARDWARE
            ),
            gpu = gpuRenderer(),
            ramTotalBytes = ramTotal(context),
            storageTotalBytes = total,
            storageFreeBytes = free,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdk = Build.VERSION.SDK_INT,
            screenWidth = sw,
            screenHeight = sh,
            densityDpi = dm.densityDpi,
        )
    }

    private fun ramTotal(context: Context): Long = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        mi.totalMem
    }.getOrDefault(0L)

    private fun storage(): Pair<Long, Long> = runCatching {
        val fs = StatFs(Environment.getDataDirectory().absolutePath)
        fs.totalBytes to fs.availableBytes
    }.getOrDefault(0L to 0L)

    private fun screenPx(context: Context): Pair<Int, Int> = runCatching {
        if (Build.VERSION.SDK_INT >= 30) {
            val m = context.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
            m.width() to m.height()
        } else {
            val dm = context.resources.displayMetrics
            maxOf(dm.widthPixels, dm.heightPixels) to minOf(dm.widthPixels, dm.heightPixels)
        }
    }.getOrDefault(0 to 0)

    /** Best-effort GPU renderer via a throwaway EGL pbuffer. Never throws. */
    fun gpuRenderer(): String? = runCatching {
        val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (dpy == null || dpy == EGL14.EGL_NO_DISPLAY) return null
        val ver = IntArray(2)
        if (!EGL14.eglInitialize(dpy, ver, 0, ver, 1)) return null
        val cfgAttr = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE)
        val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
        val n = IntArray(1)
        EGL14.eglChooseConfig(dpy, cfgAttr, 0, configs, 0, 1, n, 0)
        val cfg = configs[0] ?: return null.also { EGL14.eglTerminate(dpy) }
        val ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        val surf = EGL14.eglCreatePbufferSurface(dpy, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(dpy, surf, surf, ctx)
        val name = GLES20.glGetString(GLES20.GL_RENDERER)
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(dpy, surf)
        EGL14.eglDestroyContext(dpy, ctx)
        EGL14.eglTerminate(dpy)
        name?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

fun formatGb(bytes: Long): String {
    if (bytes <= 0L) return "-"
    val gb = bytes / 1_073_741_824.0
    return if (gb >= 10) "${gb.roundToInt()} GB" else "%.1f GB".format(gb)
}

/** Human device name for known handhelds; otherwise "Manufacturer Model". */
fun friendlyDeviceName(manufacturer: String, model: String, device: String = ""): String {
    val blob = "$manufacturer $model $device".lowercase()
    return when {
        "odin" in blob && "portal" in blob && "3" in blob -> "AYN Odin 3 Portal"
        "odin" in blob && "3" in blob -> "AYN Odin 3"
        "odin" in blob && "portal" in blob && "2" in blob -> "AYN Odin 2 Portal"
        "odin" in blob && "mini" in blob -> "AYN Odin 2 Mini"
        "odin" in blob && "2" in blob -> "AYN Odin 2"
        "odin" in blob -> "AYN Odin"
        "pocket 6" in blob || "pocket6" in blob || "retroidpocket6" in blob || "rp6" in blob -> "Retroid Pocket 6"
        "pocket 5" in blob || "pocket5" in blob || "retroidpocket5" in blob || "rp5" in blob -> "Retroid Pocket 5"
        "pocket mini" in blob || "rpm" in blob -> "Retroid Pocket Mini"
        "pocket flip" in blob -> "Retroid Pocket Flip"
        "rp4" in blob || "pocket 4" in blob || "pocket4" in blob -> "Retroid Pocket 4"
        "thor" in blob && ("ayn" in blob || "ayn" in manufacturer.lowercase()) -> "AYN Thor"
        else -> listOf(manufacturer, model)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifBlank { "Unknown device" }
    }
}

/**
 * Friendly chip name from [Build.SOC_MODEL] (API 31+) or [Build.HARDWARE].
 * Unknown ids are returned as-is.
 */
fun friendlyChipName(socModel: String?, hardware: String? = null): String {
    val raw = socModel?.trim().orEmpty()
    val key = raw.uppercase().substringBefore(' ')
    val mapped = CHIP_NAMES[key] ?: CHIP_NAMES.entries.firstOrNull { key.startsWith(it.key) }?.value
    if (mapped != null) return mapped
    if (raw.isNotBlank()) return raw
    val hw = hardware?.trim().orEmpty()
    if (hw.isNotBlank()) return CHIP_NAMES[hw.uppercase()] ?: hw
    return "Unknown"
}

private val CHIP_NAMES = mapOf(
    "SM8750" to "Snapdragon 8 Elite",
    "SM8650" to "Snapdragon 8 Gen 3",
    "SM8550" to "Snapdragon 8 Gen 2",
    "SM8475" to "Snapdragon 8+ Gen 1",
    "SM8450" to "Snapdragon 8 Gen 1",
    "SM8350" to "Snapdragon 888",
    "SM7675" to "Snapdragon 7+ Gen 3",
    "SM7475" to "Snapdragon 7+ Gen 2",
    "SM7435" to "Snapdragon 7s Gen 2",
    "SM6450" to "Snapdragon 6 Gen 1",
    "MT6989" to "Dimensity 9300",
    "MT6985" to "Dimensity 9200",
    "MT6983" to "Dimensity 9000",
    "MT6895" to "Dimensity 8200",
    "MT6877" to "Dimensity 900",
)
