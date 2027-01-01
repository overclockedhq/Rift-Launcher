package com.overclocked.launcher.data

/**
 * Maps emulator config values onto the site's report keys. Unknown
 * values are omitted rather than invented.
 */
object EmulatorSettingsParse {
    data class Parsed(
        val settings: Map<String, String>,
        val driverHint: String? = null,
    )

    fun eden(globalIni: String, perGameIni: String?): Parsed {
        val merged = CompatIni.overlay(CompatIni.parseIni(globalIni), perGameIni?.let { CompatIni.parseIni(it) })
        val out = linkedMapOf<String, String>()
        CompatIni.get(merged, "Renderer", "resolution_setup")?.toIntOrNull()?.let { v ->
            edenRes(v)?.let { out["res_scale"] = it }
        }
        CompatIni.get(merged, "Renderer", "gpu_accuracy")?.toIntOrNull()?.let { v ->
            when (v) { 0 -> out["accuracy"] = "Normal"; 1 -> out["accuracy"] = "High"; 2 -> out["accuracy"] = "Extreme" }
        }
        CompatIni.get(merged, "Renderer", "accelerate_astc")?.toIntOrNull()?.let { v ->
            when (v) { 0 -> out["astc"] = "GPU"; 1 -> out["astc"] = "CPU"; 2 -> out["astc"] = "CPU async" }
        }
        CompatIni.get(merged, "Renderer", "astc_recompression")?.toIntOrNull()?.let { v ->
            when (v) { 0 -> out["astc_recomp"] = "Uncompressed"; 1 -> out["astc_recomp"] = "BC1/BC3"; 2 -> out["astc_recomp"] = "BC3" }
        }
        CompatIni.get(merged, "Renderer", "use_vsync")?.toIntOrNull()?.let { v ->
            when (v) {
                0 -> out["vsync"] = "Immediate (off)"
                1 -> out["vsync"] = "Mailbox"
                2 -> out["vsync"] = "FIFO (on)"
                3 -> out["vsync"] = "FIFO relaxed"
            }
        }
        CompatIni.get(merged, "Renderer", "use_docked_mode")?.let { v ->
            out["mode"] = if (truthy(v) || v == "1") "Docked" else "Handheld"
        }
        CompatIni.get(merged, "Cpu", "cpu_accuracy")?.toIntOrNull()?.let { v ->
            when (v) { 0 -> out["cpu_acc"] = "Auto"; 1 -> out["cpu_acc"] = "Accurate"; 2 -> out["cpu_acc"] = "Unsafe"; 3 -> out["cpu_acc"] = "Paranoid" }
        }
        CompatIni.get(merged, "Renderer", "shader_backend")?.toIntOrNull()?.let { v ->
            when (v) { 0 -> out["shader_backend"] = "GLSL"; 1 -> out["shader_backend"] = "GLASM"; 2 -> out["shader_backend"] = "SPIR-V" }
        }
        CompatIni.get(merged, "Renderer", "use_asynchronous_shaders")?.let { v ->
            out["async_shaders"] = if (truthy(v)) "On" else "Off"
        }
        val driverPath = CompatIni.get(merged, "GpuDriver", "driver_path")
        val hint = CompatIni.fileName(driverPath)
        if (!hint.isNullOrBlank()) {
            out["gpu_driver"] = classifyDriver(hint)
            driverVersion(hint)?.let { out["driver_ver"] = it }
        }
        return Parsed(out, hint)
    }

    fun dolphin(gfxIni: String, dolphinIni: String?, perGameIni: String?): Parsed {
        val gfx = CompatIni.overlay(CompatIni.parseIni(gfxIni), perGameIni?.let { CompatIni.parseIni(it) })
        val core = CompatIni.parseIni(dolphinIni.orEmpty())
        val per = perGameIni?.let { CompatIni.parseIni(it) }
        val out = linkedMapOf<String, String>()
        val backend = CompatIni.get(per ?: emptyMap(), "Core", "GFXBackend")
            ?: CompatIni.get(core, "Core", "GFXBackend")
        when (backend?.uppercase()) {
            "VULKAN" -> out["backend"] = "Vulkan"
            "OGL", "OPENGL" -> out["backend"] = "OpenGL"
            "SOFTWARE RENDERER", "NULL" -> out["backend"] = "Software"
        }
        // P1 truthfulness: per-game GameSettings/<ID>.ini uses
        // [Video_Settings]/[Video_Hacks]; it must win over the
        // global GFX.ini IR/hacks, not just the backend.
        val ir = per?.let {
            CompatIni.get(it, "Video_Settings", "InternalResolution")
                ?: CompatIni.get(it, "Settings", "InternalResolution")
        } ?: CompatIni.get(gfx, "Settings", "InternalResolution")
            ?: CompatIni.get(gfx, "Video_Settings", "InternalResolution")
        ir?.toIntOrNull()?.let { v ->
            out["ir"] = when (v) {
                1 -> "1x (native)"
                in 2..6 -> "${v}x"
                else -> return@let
            }
        }
        val shader = (per?.let {
            CompatIni.get(it, "Video_Settings", "ShaderCompilationMode")
                ?: CompatIni.get(it, "Settings", "ShaderCompilationMode")
        } ?: CompatIni.get(gfx, "Settings", "ShaderCompilationMode"))?.toIntOrNull()
        when (shader) {
            0 -> out["shader_mode"] = "Specialized (default)"
            1 -> out["shader_mode"] = "Hybrid ubershaders"
            2 -> out["shader_mode"] = "Exclusive ubershaders"
            3 -> out["shader_mode"] = "Skip drawing"
        }
        (per?.let { CompatIni.get(it, "Video_Settings", "WaitForShadersBeforeStarting") }
            ?: CompatIni.get(gfx, "Settings", "WaitForShadersBeforeStarting"))?.let {
            out["compile_before"] = if (truthy(it)) "On" else "Off"
        }
        val efb = per?.let {
            CompatIni.get(it, "Video_Hacks", "EFBAccessEnable")
                ?: CompatIni.get(it, "Hacks", "EFBAccessEnable")
        } ?: CompatIni.get(gfx, "Hacks", "EFBAccessEnable")
            ?: CompatIni.get(gfx, "Video_Hacks", "EFBAccessEnable")
        efb?.let { out["skip_efb"] = if (truthy(it)) "Off" else "On" }
        val cpu = CompatIni.get(core, "Core", "Overclock")
            ?: CompatIni.get(core, "Core", "OverclockEnable")
        cpu?.toFloatOrNull()?.let { out["cpu_clock"] = "${(it * 100).toInt()}%" }
        CompatIni.get(core, "Core", "CPUThread")?.let { out["dual_core"] = if (truthy(it)) "On" else "Off" }
        val driverPath = CompatIni.get(CompatIni.parseIni(dolphinIni.orEmpty()), "Core", "GPUDriversPath")
            ?: CompatIni.get(gfx, "Settings", "DriverLibName")
        val hint = CompatIni.fileName(driverPath)
        if (!hint.isNullOrBlank()) {
            out["gpu_driver"] = classifyDriver(hint)
        }
        return Parsed(out, hint)
    }

    fun azahar(globalIni: String, perGameIni: String?): Parsed {
        val merged = CompatIni.overlay(CompatIni.parseIni(globalIni), perGameIni?.let { CompatIni.parseIni(it) })
        val out = linkedMapOf<String, String>()
        when (CompatIni.get(merged, "Renderer", "graphics_api")?.toIntOrNull()) {
            1 -> out["backend"] = "OpenGL ES"
            2 -> out["backend"] = "Vulkan"
        }
        CompatIni.get(merged, "Renderer", "resolution_factor")?.toIntOrNull()?.let { v ->
            if (v in 1..5) out["res"] = "${v}x"
        }
        CompatIni.get(merged, "Renderer", "async_shader_compilation")?.let {
            out["async_shader"] = if (truthy(it)) "On" else "Off"
        }
        CompatIni.get(merged, "Renderer", "use_disk_shader_cache")?.let {
            out["disk_cache"] = if (truthy(it)) "On" else "Off"
        }
        CompatIni.get(merged, "Core", "cpu_clock_percentage")?.let { out["cpu_clock"] = "$it%" }
        CompatIni.get(merged, "Renderer", "spirv_shader_gen")?.let {
            out["spirv"] = if (truthy(it)) "On" else "Off"
        }
        when (CompatIni.get(merged, "Layout", "layout_option")?.toIntOrNull()) {
            0 -> out["layout"] = "Default"
            1 -> out["layout"] = "Single screen"
            2 -> out["layout"] = "Large screen"
            3 -> out["layout"] = "Side by side"
            4 -> out["layout"] = "Custom"
        }
        return Parsed(out)
    }

    fun ppsspp(ini: String, perGameIni: String?): Parsed {
        val merged = CompatIni.overlay(CompatIni.parseIni(ini), perGameIni?.let { CompatIni.parseIni(it) })
        val graphics = merged["Graphics"] ?: merged[""] ?: emptyMap()
        fun g(key: String) = graphics[key] ?: CompatIni.get(merged, "Graphics", key)
        val out = linkedMapOf<String, String>()
        when (g("GraphicsBackend")?.toIntOrNull()) {
            0 -> out["backend"] = "OpenGL"
            3 -> out["backend"] = "Vulkan"
        }
        g("InternalResolution")?.toIntOrNull()?.let { v ->
            out["res"] = when (v) {
                0 -> "Auto"
                1 -> "1x PSP"
                in 2..5 -> "${v}x"
                else -> return@let
            }
        }
        if (truthy(g("AutoFrameSkip").orEmpty())) out["frameskip"] = "Auto"
        else g("FrameSkip")?.toIntOrNull()?.let { v ->
            out["frameskip"] = if (v <= 0) "Off" else v.toString()
        }
        g("InflightFrames")?.toIntOrNull()?.let { v ->
            out["buffer"] = when (v) { 0 -> "No buffer"; 1 -> "Up to 1"; else -> "Up to 2" }
        }
        g("TextureFiltering")?.toIntOrNull()?.let { v ->
            out["tex_filter"] = when (v) {
                1 -> "Auto"
                2 -> "Nearest"
                3 -> "Linear"
                4 -> "Auto max quality"
                else -> return@let
            }
        }
        g("LockedCPUSpeed")?.let { out["cpu_clock"] = it }
        val hint = CompatIni.fileName(g("CustomDriver"))
        if (!hint.isNullOrBlank()) {
            out["gpu_driver"] = classifyDriver(hint)
        }
        return Parsed(out, hint)
    }

    fun retroarch(cfg: String, coreHint: String?): Parsed {
        val map = CompatIni.parseCfg(cfg)
        val out = linkedMapOf<String, String>()
        coreHint?.takeIf { it.isNotBlank() }?.let { out["core"] = it.take(200) }
        map["video_driver"]?.lowercase()?.let { v ->
            if (v in setOf("vulkan", "gl", "glcore")) out["video_driver"] = v
        }
        if (truthy(map["run_ahead_enabled"].orEmpty())) {
            val frames = map["run_ahead_frames"]?.toIntOrNull() ?: 1
            out["runahead"] = if (frames >= 2) "2 frames" else "1 frame"
        } else if (map.containsKey("run_ahead_enabled")) {
            out["runahead"] = "Off"
        }
        if (truthy(map["video_shader_enable"].orEmpty())) {
            CompatIni.fileName(map["video_shader"])?.let { out["shader"] = it.take(200) }
        }
        return Parsed(out)
    }

    fun pcsx2(ini: String, perGameIni: String?): Parsed {
        val merged = CompatIni.overlay(CompatIni.parseIni(ini), perGameIni?.let { CompatIni.parseIni(it) })
        val out = linkedMapOf<String, String>()
        when (CompatIni.get(merged, "EmuCore/GS", "Renderer")?.toIntOrNull()) {
            12 -> out["renderer"] = "OpenGL"
            14 -> out["renderer"] = "Vulkan"
            0 -> out["renderer"] = "Software"
        }
        CompatIni.get(merged, "EmuCore/GS", "upscale_multiplier")?.toFloatOrNull()?.let { v ->
            out["upscale"] = if (v <= 1.01f) "1x native" else "${v.toInt()}x"
        }
        CompatIni.get(merged, "EmuCore/Speedhacks", "EECycleRate")?.toIntOrNull()?.let { v ->
            out["ee_rate"] = when {
                v == 0 -> "0 (default)"
                v > 0 -> "+$v"
                else -> v.toString()
            }
        }
        CompatIni.get(merged, "EmuCore/Speedhacks", "EECycleSkip")?.toIntOrNull()?.let { v ->
            out["ee_skip"] = if (v == 0) "0 (off)" else v.toString()
        }
        val hacks = mutableListOf<String>()
        if (truthy(CompatIni.get(merged, "EmuCore/Speedhacks", "vuThread").orEmpty())) hacks += "MTVU on"
        if (truthy(CompatIni.get(merged, "EmuCore/Speedhacks", "vu1Instant").orEmpty())) hacks += "Instant VU1"
        if (truthy(CompatIni.get(merged, "EmuCore/Speedhacks", "fastCDVD").orEmpty())) hacks += "Fast CDVD"
        if (hacks.isNotEmpty()) out["speedhacks"] = hacks.joinToString(", ").take(200)
        when (CompatIni.get(merged, "EmuCore/GS", "accurate_blending_unit")?.toIntOrNull()) {
            0 -> out["blending"] = "Minimum"
            1 -> out["blending"] = "Basic"
            2 -> out["blending"] = "Medium"
            3 -> out["blending"] = "High"
        }
        return Parsed(out)
    }

    fun xendroid(globalToml: String, perGameToml: String?): Parsed {
        val merged = CompatIni.overlay(CompatIni.parseToml(globalToml), perGameToml?.let { CompatIni.parseToml(it) })
        val out = linkedMapOf<String, String>()
        val driverPath = CompatIni.get(merged, "Vulkan", "vulkan_lib_path")
        val hint = CompatIni.fileName(driverPath)
        if (!hint.isNullOrBlank()) {
            out["gpu_driver"] = classifyDriver(hint)
            driverVersion(hint)?.let { out["driver_ver"] = it }
        } else if (driverPath.isNullOrBlank()) {
            out["gpu_driver"] = "Qualcomm stock"
        }
        CompatIni.get(merged, "Storage", "mount_cache")?.let {
            out["mount_cache"] = if (truthy(it)) "true" else "false"
        }
        // P1: parse actual values (was override key names only).
        // Key spellings vary by build; search every section and
        // omit anything unrecognized rather than inventing.
        fun any(vararg keys: String): String? =
            merged.values.firstNotNullOfOrNull { sec -> keys.firstNotNullOfOrNull { sec[it] } }
        any("draw_resolution_scale", "draw_resolution_scale_x", "resolution_scale")
            ?.toIntOrNull()?.takeIf { it in 1..3 }?.let { out["res_scale"] = "${it}x" }
        any("internal_display_resolution", "display_resolution")?.let {
            if (it.contains("x")) out["display_res"] = it.take(20)
        }
        any("framerate_limit", "frame_rate_limit", "fps_limit")?.let {
            out["fps_cap"] = if (it == "0" || it.equals("unlimited", true)) "Unlimited" else it.take(10)
        }
        any("postprocess", "post_process", "postprocessing")?.let { out["postprocess"] = it.take(40) }
        any("anisotropic_filtering", "anisotropic")?.let { out["anisotropic"] = it.take(20) }
        any("async_shaders", "asynchronous_shaders")?.let {
            out["async_shaders"] = if (truthy(it)) "On" else "Off"
        }
        any("force_max_gpu_clocks", "max_gpu_clocks", "force_maximum_gpu_clocks")?.let {
            out["max_gpu_clock"] = if (truthy(it)) "On" else "Off"
        }
        any("vsync", "use_vsync")?.let { out["vsync"] = if (truthy(it)) "On" else "Off" }
        if (!perGameToml.isNullOrBlank()) {
            val keys = CompatIni.parseToml(perGameToml).flatMap { (sec, vals) ->
                vals.keys.map { "[$sec] $it" }
            }
            if (keys.isNotEmpty()) out["pergame"] = keys.take(8).joinToString(", ").take(200)
        }
        return Parsed(out, hint)
    }

    /** DuckStation settings.ini (+ gamesettings/<Serial>.ini).
     *  P2, only called when the file was actually read. */
    fun duckstation(ini: String, perGameIni: String?): Parsed {
        val merged = CompatIni.overlay(CompatIni.parseIni(ini), perGameIni?.let { CompatIni.parseIni(it) })
        val out = linkedMapOf<String, String>()
        fun g(sec: String, key: String) = CompatIni.get(merged, sec, key)
        when (g("GPU", "Renderer")?.lowercase()) {
            "vulkan" -> out["backend"] = "Vulkan"
            "opengl" -> out["backend"] = "OpenGL"
            "software" -> out["backend"] = "Software"
            "auto" -> out["backend"] = "Auto"
        }
        g("GPU", "ResolutionScale")?.toIntOrNull()?.takeIf { it in 1..16 }?.let { out["res"] = "${it}x" }
        g("GPU", "PGXPEnable")?.let { out["pgxp"] = if (truthy(it)) "On" else "Off" }
        g("GPU", "TextureFilter")?.let { out["tex_filter"] = it.take(40) }
        g("Display", "WidescreenHack")?.let { out["widescreen"] = if (truthy(it)) "On" else "Off" }
        g("CPU", "Overclock")?.let { out["cpu_clock"] = if (it.endsWith("%")) it else "$it%" }
        g("GPU", "MSAA")?.let { out["msaa"] = if (it == "0" || it == "1") "Off" else "${it}x" }
        val hint = CompatIni.fileName(g("GPU", "CustomDriver") ?: g("GPU", "DriverPath"))
        if (!hint.isNullOrBlank()) out["gpu_driver"] = classifyDriver(hint)
        return Parsed(out, hint)
    }

    fun classifyDriver(name: String): String {
        val n = name.lowercase()
        return when {
            "steven" in n -> "Turnip (StevenMXZ)"
            "whitebelyash" in n || "mainline" in n -> "Turnip (Whitebelyash)"
            "k11" in n -> "Turnip (K11MCH1)"
            "turnip" in n || "mesa" in n -> "Turnip (Mesa)"
            "radv" in n || "xclipse" in n -> "RADV Xclipse (JimVulkan)"
            "mali" in n -> "Mali/Xclipse stock"
            else -> "Other"
        }
    }

    fun driverVersion(name: String): String? {
        val m = Regex("""(?i)(?:turnip[_\s-]*)?v?(\d+(?:\.\d+)+(?:-?R\d+)?)""").find(name)
        return m?.groupValues?.get(1)
    }

    private fun edenRes(v: Int): String? = when (v) {
        0 -> "0.5x"
        1 -> "0.75x"
        2 -> "1x (native)"
        3 -> "1.5x"
        4 -> "2x"
        5 -> "3x"
        6 -> "4x"
        else -> null
    }

    private fun truthy(v: String): Boolean =
        v.equals("true", true) || v == "1" || v.equals("yes", true) || v.equals("on", true)
}
