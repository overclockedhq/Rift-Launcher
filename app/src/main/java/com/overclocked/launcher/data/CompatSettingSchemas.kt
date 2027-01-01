package com.overclocked.launcher.data

/**
 * Predefined compat-report setting fields per emulator family
 * (Chris Jan 1: pull where truthful, selectable options
 * everywhere else, "Don't know settings" always available).
 * Choices are sourced from each emulator's docs/repo/UI —
 * see proactivity audit 2027-01-01; unverified vocabularies
 * stay generic and every field keeps an Other/custom escape.
 * Keys must match payload regex ^[a-z_]{1,30}$.
 */
object CompatSettingSchemas {
    data class Field(
        val key: String,
        val label: String,
        val choices: List<String> = emptyList(),
        /** Version-like / free-form value: text entry, no enum. */
        val freeText: Boolean = false,
    )

    const val UNKNOWN = "unknown"
    const val DONT_KNOW = "Don't know"
    const val OTHER = "Other / custom…"

    private fun f(key: String, label: String, vararg choices: String) =
        Field(key, label, choices.toList())
    private fun t(key: String, label: String) = Field(key, label, freeText = true)
    private val onOff = arrayOf("On", "Off")
    private val fps = arrayOf("30", "60", "90", "Uncapped")
    private val resP = arrayOf("720p", "800p", "1080p", "1440p", "4K", "Native")

    /** Family key for a site emulator / label / package. */
    fun family(siteEmulator: String, label: String = "", pkg: String? = null): String {
        val n = (siteEmulator + " " + label + " " + pkg.orEmpty()).lowercase()
        return when {
            "eden duo" in n -> "eden_duo"
            "banana" in n || "peanuts" in n || "asterwake" in n -> "native_layer"
            "lemon" in n -> "lemon"
            "eden" in n -> "eden"
            "xendroid" in n || "xenia" in n -> "xendroid"
            "x360" in n -> "x360mobile"
            "hakux" in n || "xbased" in n -> "xbox_og"
            "dolphin" in n -> "dolphin"
            "cemu" in n || "watermelonu" in n -> "cemu"
            "azahar" in n || "lime3ds" in n || "citra" in n -> "azahar"
            "melonds" in n || "watermelonds" in n || "drastic" in n -> "melonds"
            "ppsspp" in n -> "ppsspp"
            "vita3k" in n -> "vita3k"
            "armsx3" in n || "rpcs3" in n -> "armsx3"
            "armsx2" in n || "nethersx2" in n || "aethersx2" in n || "pcsx2" in n -> "ps2"
            "duckstation" in n || "swanstation" in n -> "duckstation"
            "flycast" in n -> "flycast"
            "mupen" in n -> "mupen"
            "yaba" in n -> "yaba"
            "retroarch" in n -> "retroarch"
            "droiddeck" in n -> "droiddeck"
            "gamenative" in n -> "gamenative"
            "gamehub" in n -> "gamehub"
            "winlator" in n -> "winlator"
            "malibridge" in n -> "malibridge"
            "machlator" in n -> "machlator"
            "bachata" in n -> "bachata"
            "capyps5" in n || "capy" in n -> "capyps5"
            "mame" in n || "dosbox" in n || "mgba" in n || "snes9x" in n ||
                "md.emu" in n || "mdemu" in n -> "retro_standalone"
            else -> "generic"
        }
    }

    fun fields(siteEmulator: String, label: String = "", pkg: String? = null): List<Field> =
        SCHEMAS[family(siteEmulator, label, pkg)] ?: SCHEMAS.getValue("generic")

    fun field(siteEmulator: String, key: String): Field? =
        fields(siteEmulator).firstOrNull { it.key == key }
            ?: SCHEMAS.values.flatten().firstOrNull { it.key == key }

    fun label(siteEmulator: String, key: String): String =
        field(siteEmulator, key)?.label
            ?: key.split('_').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }

    /** Dropdown rows for a field: choices + Don't know + Other. */
    fun choices(siteEmulator: String, key: String): List<String> {
        val fld = field(siteEmulator, key) ?: return emptyList()
        if (fld.freeText) return listOf(OTHER, DONT_KNOW)
        return fld.choices + DONT_KNOW + OTHER
    }

    private val SCHEMAS: Map<String, List<Field>> = mapOf(
        "eden" to listOf(
            f("res_scale", "Resolution scale", "0.5x", "0.75x", "1x (native)", "1.5x", "2x", "3x", "4x"),
            f("accuracy", "Accuracy", "Normal", "High", "Extreme"),
            f("astc", "ASTC decoding", "GPU", "CPU", "CPU async"),
            f("astc_recomp", "ASTC recompression", "Uncompressed", "BC1/BC3", "BC3"),
            f("vsync", "VSync", "Immediate (off)", "Mailbox", "FIFO (on)", "FIFO relaxed"),
            f("mode", "Mode", "Docked", "Handheld"),
            f("cpu_acc", "CPU accuracy", "Auto", "Accurate", "Unsafe", "Paranoid"),
            f("async_shaders", "Async shaders", *onOff),
        ),
        "eden_duo" to listOf(
            f("res_scale", "Resolution scale", "0.5x", "0.75x", "1x (native)", "1.5x", "2x", "3x", "4x"),
            f("accuracy", "Accuracy", "Normal", "High", "Extreme"),
            f("mode", "Mode", "Docked", "Handheld"),
            f("dual_screen", "Dual-screen mode", "Auto", "Physical", "Simulated", "Off"),
            f("vsync", "VSync", "Immediate (off)", "Mailbox", "FIFO (on)", "FIFO relaxed"),
            f("async_shaders", "Async shaders", *onOff),
        ),
        "lemon" to listOf(
            f("mode", "Mode", "Speed", "Normal", "Quality", "Custom"),
            f("res_scale", "Resolution scale", "0.25x", "0.5x", "1x (native)", "1.5x", "2x", "3x", "4x"),
            f("gpu_accuracy", "GPU accuracy", "Fast", "Accurate"),
            f("aa", "Anti-aliasing", "None", "FXAA", "SMAA"),
            f("vsync", "VSync", *onOff),
            f("astc", "ASTC decoding", "GPU", "CPU", "CPU async"),
        ),
        // Banana / Peanuts / Asterwake: native layers, NOT Eden forks.
        "native_layer" to listOf(
            f("resolution", "Game resolution", "Original", "1440p", "1080p", "720p", "540p", "480p"),
            f("fps_cap", "FPS cap", "Default (game)", "60", "30", "20", "15"),
            f("upscaler", "Upscaler", "Nearest", "Bilinear", "FSR1", "Native", "SGSR1"),
            f("framegen", "Frame generation", "Off", "ZeroFG", "LSFG"),
            f("ram_saver", "RAM saver", "Off", "On", "Strong"),
            t("driver_ver", "GPU driver / version"),
        ),
        "xendroid" to listOf(
            f("res_scale", "Draw resolution scale", "1x", "2x", "3x"),
            f("display_res", "Internal display resolution", "640x480", "1280x720", "1920x1080", "Custom"),
            f("fps_cap", "Framerate limit", "Unlimited", "30", "40", "45", "60", "90", "120"),
            f("postprocess", "Postprocess", "Bilinear", "CAS", "FSR1", "SGSR", "Lanczos", "CRT"),
            f("anisotropic", "Anisotropic filtering", "Game", "Off", "2x", "4x", "8x", "16x"),
            f("async_shaders", "Async shaders", *onOff),
            f("max_gpu_clock", "Force maximum GPU clocks", *onOff),
            f("framegen", "ZeroFG frame generation", "Off", "x2", "x3", "x4"),
        ),
        "x360mobile" to listOf(
            f("display_res", "Render resolution", "720p", "1080p", "1440p"),
            f("rendering_path", "Vulkan rendering path", "auto", "sysmem", "gmem"),
            f("profile", "Recommended profile applied", "Yes", "No"),
            t("cvars", "cVars / patches"),
            t("driver_ver", "GPU driver / version"),
        ),
        "xbox_og" to listOf(
            f("res_scale", "Resolution scale", "1x", "2x", "3x", "4x", "8x"),
            f("fps_cap", "Frame rate", "Original", "30", "60", "120", "Unlocked"),
            f("aa", "FXAA", *onOff),
            f("anisotropic", "Anisotropic filtering", "Off", "2x", "4x", "8x", "16x"),
            f("upscaler", "Upscaling filter", "Bilinear", "FSR1"),
            t("patches", "Patches / mods"),
        ),
        "dolphin" to listOf(
            f("backend", "Backend", "Vulkan", "OpenGL", "Software"),
            f("ir", "Internal resolution", "1x (native)", "2x", "3x", "4x", "5x", "6x"),
            f("shader_mode", "Shader compilation", "Specialized (default)", "Hybrid ubershaders", "Exclusive ubershaders", "Skip drawing"),
            f("compile_before", "Compile shaders before starting", *onOff),
            f("skip_efb", "Skip EFB access", *onOff),
            f("cpu_clock", "CPU clock override", "25%", "50%", "75%", "100%", "150%", "200%", "400%"),
            f("dual_core", "Dual core", *onOff),
        ),
        "cemu" to listOf(
            f("backend", "Graphics API", "Vulkan", "OpenGL"),
            f("resolution", "Resolution (graphic pack)", "720p", "1080p", "1440p", "4K", "Native"),
            f("async_compile", "Async shader compile", *onOff),
            f("vsync", "VSync", *onOff),
            f("fps_cap", "FPS cap / pack", *fps),
            t("graphic_packs", "Graphic packs"),
        ),
        "azahar" to listOf(
            f("backend", "Backend", "Vulkan", "OpenGL ES"),
            f("res", "Resolution", "1x", "2x", "3x", "4x", "5x"),
            f("layout", "Layout", "Default", "Single screen", "Large screen", "Side by side", "Custom"),
            f("async_shader", "Async shader compilation", *onOff),
            f("disk_cache", "Disk shader cache", *onOff),
            f("cpu_clock", "CPU clock", "25%", "50%", "100%", "150%", "200%"),
        ),
        "melonds" to listOf(
            f("backend", "Renderer", "Software", "OpenGL", "Vulkan"),
            f("res", "Internal resolution", "1x", "2x", "3x", "4x", "8x"),
            f("threaded", "Threaded rendering", *onOff),
            f("jit", "JIT", *onOff),
            f("layout", "Layout", "Default", "Single screen", "Side by side", "Custom"),
            f("filter", "Shader / filter", "None", "CRT", "Smooth"),
        ),
        "ppsspp" to listOf(
            f("backend", "Backend", "Vulkan", "OpenGL"),
            f("res", "Rendering resolution", "Auto", "1x PSP", "2x", "3x", "4x", "5x"),
            f("frameskip", "Frameskip", "Off", "Auto", "1", "2", "3"),
            f("buffer", "Buffer frames", "No buffer", "Up to 1", "Up to 2"),
            f("tex_filter", "Texture filtering", "Auto", "Nearest", "Linear", "Auto max quality"),
            f("cpu_clock", "Locked CPU speed", "Default", "222MHz", "333MHz", "444MHz"),
        ),
        "vita3k" to listOf(
            f("backend", "Backend", "Vulkan", "OpenGL"),
            f("res", "Internal resolution upscale", "0.5x", "1x", "1.5x", "2x", "3x", "4x"),
            f("anisotropic", "Anisotropic filtering", "Off", "2x", "4x", "8x", "16x"),
            f("accuracy", "Rendering accuracy", "Standard", "High"),
            f("async_compile", "Async pipeline compilation", *onOff),
            f("memory_mapping", "Memory mapping", "Double buffer", "Native buffer", "Disabled"),
            f("fps_cap", "FPS cap / hack", "30", "60", "Uncapped"),
        ),
        "armsx3" to listOf(
            f("backend", "Renderer", "Vulkan", "OpenGL"),
            f("res_scale", "Resolution scale", "50%", "75%", "100%", "150%", "200%", "300%"),
            f("fps_cap", "Frame limit", "30", "60", "Uncapped"),
            f("shader_mode", "Shader mode", "Async", "Legacy (sync)", "Async + interpreter", "Interpreter only"),
            f("spu_block", "SPU block size", "Safe", "Mega", "Giga"),
            f("write_color_buffers", "Write color buffers", *onOff),
            f("output_scaling", "Output scaling", "Nearest", "Bilinear", "FSR"),
            t("driver_ver", "GPU driver / version"),
        ),
        "ps2" to listOf(
            f("renderer", "Renderer", "Vulkan", "OpenGL", "Software"),
            f("upscale", "Upscale multiplier", "1x native", "2x", "3x", "4x", "5x", "6x", "8x"),
            f("blending", "Blending accuracy", "Minimum", "Basic", "Medium", "High"),
            f("ee_rate", "EE cycle rate", "-3", "-2", "-1", "0 (default)", "+1", "+2", "+3"),
            f("ee_skip", "EE cycle skip", "0 (off)", "1", "2", "3"),
            f("speedhacks", "Speedhacks", "Default", "Safe", "Aggressive", "MTVU on", "Custom"),
        ),
        "duckstation" to listOf(
            f("backend", "Renderer", "Auto", "Vulkan", "OpenGL", "Software"),
            f("res", "Internal resolution", "1x", "2x", "3x", "4x", "6x", "8x", "9x", "16x"),
            f("pgxp", "PGXP geometry correction", *onOff),
            f("tex_filter", "Texture filtering", "Nearest", "Bilinear", "JINC2", "xBR"),
            f("widescreen", "Widescreen hack", *onOff),
            f("cpu_clock", "CPU overclock", "100%", "150%", "200%", "300%", "400%"),
            f("msaa", "MSAA", "Off", "2x", "4x", "8x"),
        ),
        "flycast" to listOf(
            f("backend", "Graphics API", "Vulkan", "OpenGL"),
            f("res", "Internal resolution", "480p (native)", "x1.5", "x2", "x3", "x4", "x9"),
            f("sorting", "Transparent sorting", "Per Triangle", "Per Strip", "Per Pixel"),
            f("anisotropic", "Anisotropic filtering", "Disabled", "2x", "4x", "8x", "16x"),
            f("frameskip", "Auto frameskip", "Disabled", "Normal", "Maximum"),
            f("widescreen", "Widescreen", *onOff),
        ),
        "mupen" to listOf(
            f("profile", "Emulation profile", "GLideN64 Fast", "GLideN64 Medium", "GLideN64 Accurate", "GLideN64 Very Accurate", "Parallel", "Software", "Custom"),
            f("resolution", "Rendered resolution", "Native", "720p", "1080p", "1440p"),
            f("scaling", "Screen scaling", "Original", "Stretch"),
            f("framebuffer", "Framebuffer emulation", *onOff),
            t("shader", "Shader"),
        ),
        "yaba" to listOf(
            f("mode", "Mode", "Normal", "Super Enhanced"),
            f("backend", "Renderer", "Vulkan", "OpenGL ES 3.1"),
            f("resolution", "Rendering resolution", "Original", "2x", "4x", "720p", "1080p", "Native"),
            f("compute_shader", "Compute shader", *onOff),
            f("ram_cart", "RAM cartridge", "None", "1MB", "4MB"),
        ),
        "retroarch" to listOf(
            t("core", "Core (name + version)"),
            f("video_driver", "Video driver", "vulkan", "gl", "glcore"),
            f("runahead", "Run-ahead", "Off", "1 frame", "2 frames"),
            f("res_scale", "Resolution scale", "1x (native)", "2x", "3x", "4x"),
            f("fps_cap", "FPS cap", *fps),
            t("shader", "Shader preset"),
            t("core_options", "Core options"),
        ),
        "droiddeck" to listOf(
            f("proton_source", "Proton source", "DroidDeck", "GE-Proton", "CachyOS", "Valve Experimental ARM64"),
            t("proton_ver", "Proton build / version"),
            f("fex_preset", "FEX preset", "Stability", "Compatibility", "Intermediate", "Performance", "Performance + TSO", "Extreme", "Extreme + TSO"),
            f("wine_sync", "Wine sync", "esync", "fsync", "ntsync", "wineserver"),
            t("dxvk_ver", "DXVK / VKD3D version"),
            f("resolution", "Session resolution", *resP),
            f("scaling", "Scaling", "FSR1", "GSR", "NIS", "Linear", "Nearest"),
            f("in_game_settings", "In-game settings", "Low", "Medium", "High", "Ultra", "Custom"),
        ),
        "gamenative" to listOf(
            f("container", "Container", "bionic", "glibc"),
            t("proton_ver", "Wine / Proton version"),
            f("resolution", "Screen size", *resP),
            f("graphics_driver", "Graphics driver", "Wrapper Turnip", "System", "Vortek"),
            t("dxvk_ver", "DXVK / VKD3D version"),
            f("emulator_core", "CPU emulator", "FEXCore", "Box64", "Box32"),
            f("box64_preset", "Box64 preset", "Stability", "Compatibility", "Intermediate", "Performance", "Unity", "Bleeding Edge"),
            f("fps_cap", "FPS limiter", *fps),
        ),
        "winlator" to listOf(
            f("fork", "Fork / variant", "Stock Winlator", "Other fork"),
            f("resolution", "Screen size", *resP),
            f("graphics_driver", "Graphics driver", "Turnip", "Vortek", "VirGL"),
            f("dx_wrapper", "DX wrapper", "DXVK", "VKD3D", "WineD3D"),
            t("dxvk_ver", "DXVK / VKD3D version"),
            f("box64_preset", "Box64 preset", "Stability", "Compatibility", "Intermediate", "Performance"),
            f("windows_ver", "Windows version", "Windows 7", "Windows 10", "Windows 11"),
            f("in_game_settings", "In-game settings", "Low", "Medium", "High", "Ultra", "Custom"),
        ),
        "gamehub" to listOf(
            f("resolution", "Resolution", *resP),
            t("proton_ver", "Compat layer / Proton version"),
            f("translation_params", "Translation params", "Custom", "Game Presets", "Compatible", "Stable", "Performance", "Extreme"),
            t("dxvk_ver", "DXVK / VKD3D version"),
            f("fps_cap", "Frame limit", *fps),
            f("in_game_settings", "In-game settings", "Low", "Medium", "High", "Ultra", "Custom"),
        ),
        "malibridge" to listOf(
            f("bridge", "MaliBridge", *onOff),
            f("safe_mode", "Safe mode (compatible)", *onOff),
            f("proton", "Proton", "Compatible", "Other"),
            f("dxvk", "DXVK", "MaliBridge DXVK", "Other DXVK"),
            f("vkd3d", "VKD3D", "MLD3D", "Bundled VKD3D"),
            f("framegen", "ZeroFG frame generation", "Off", "x2", "x3", "x4"),
            f("resolution", "Resolution", *resP),
            f("in_game_settings", "In-game settings", "Low", "Medium", "High", "Ultra", "Custom"),
        ),
        "machlator" to listOf(
            f("resolution", "Render resolution", "720p", "1080p", "Lower than 720p", "Native"),
            f("fps_cap", "FPS limit", "Off", "30", "40", "60"),
            f("metalfx", "MetalFX", "Off", "FSR 3.1", "GSR2", "FSR4 Lite"),
            f("upscaler", "Output upscale", "FSR1", "GSR1", "None"),
            f("texture_size", "Texture size", "Full", "512", "256"),
            f("memory_budget", "Memory budget", "Auto", "4GB", "6GB", "8GB"),
            t("driver_ver", "GPU driver / version"),
        ),
        "bachata" to listOf(
            f("graphics_driver", "Graphics driver", "Vortek", "Turnip", "PanVK"),
            f("cpu_profile", "CPU profile", "Default", "Performance", "Safe", "Accurate", "Custom"),
            f("framegen", "Frame generation", "Off", "LSFG 2x", "ZeroFG 2x", "Quality 2x"),
            f("display", "Display", "Fit", "Stretch", "Crop"),
            f("fp16", "FP16", *onOff),
            t("patches", "Patches (incl. resolution)"),
        ),
        "capyps5" to listOf(
            f("res_scale", "Resolution scale", "100%", "75%", "50%", "25%"),
            f("framegen", "Frame generation", "Off", "x2", "x3", "x4"),
            f("fps_cap", "Frame limit", "15", "20", "30", "Uncapped"),
            f("upscaler", "Upscaler", "Default", "Nearest", "Bicubic", "FSR1", "GSR"),
            f("aa", "Anti-aliasing", "Off", "SMAA"),
            f("post_preset", "Post preset", "Clean", "Vivid", "Cinematic", "Retro", "Anime", "Dreamy"),
        ),
        "retro_standalone" to listOf(
            f("res_scale", "Resolution scale", "Native", "2x", "3x", "4x"),
            f("fps_cap", "FPS cap", *fps),
            f("frameskip", "Frameskip", "Off", "Auto", "1", "2"),
            f("filter", "Shader / filter", "None", "CRT", "Smooth"),
            t("core_or_profile", "Core / profile"),
        ),
        "generic" to listOf(
            f("res_scale", "Resolution scale", "Native", "1.5x", "2x", "3x", "4x"),
            f("resolution", "Resolution", *resP),
            f("fps_cap", "FPS cap", *fps),
            f("backend", "Backend", "Vulkan", "OpenGL", "Software"),
            f("filter", "Shader / filter", "None", "CRT", "Smooth"),
            t("core_or_profile", "Core / profile"),
        ),
    )
}
