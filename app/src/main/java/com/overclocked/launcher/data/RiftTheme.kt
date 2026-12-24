package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Rift 0.6.0 theme packs. Built-in themes and saved remixes share one
 * data-driven [RiftThemePack] so tokens stay easy to tweak. Community
 * browsing stays off until [COMMUNITY_THEMES_ENABLED] is flipped.
 */
const val COMMUNITY_THEMES_ENABLED = false

enum class ThemeLayoutPreset(val label: String) {
    GLASS_GRID("Glass grid"),
    HUD_COCKPIT("HUD cockpit"),
    CRT_CABINET("CRT split cabinet"),
    CROSS_MEDIA("Cross media bar"),
    INSTRUMENT("Instrument panel"),
    EDITORIAL("Editorial spread"),
}

enum class ThemeNavStyle(val label: String) {
    TOP_DOCK("Top status + bottom dock"),
    LEFT_TELEMETRY("Left telemetry rail"),
    CABINET_TABS("Cabinet top tab strip"),
    ICON_RIBBON("Icon ribbon + cascade"),
    NUMBERED_INDEX("Numbered left index"),
    MASTHEAD_INDEX("Masthead + right index"),
}

enum class ThemeFocusCursor(val label: String) {
    CORAL_GLOW("Soft coral glow ring"),
    NEON_RETICLE("Neon corner reticle"),
    PIXEL_ARROW("Blinking arrow + gold bar"),
    AQUA_GLOW("Glossy zoom + aqua glow"),
    RECESSED_KEY("Recessed orange keycap"),
    HIGHLIGHTER("Highlighter bar + ink shadow"),
}

enum class ThemeGlyphStyle(val label: String) {
    GLASS_CIRCLES("Round glass circles"),
    CHAMFER_TAGS("Chamfered tactical tags"),
    PIXEL_BADGES("Chunky pixel badges"),
    AQUA_ORBS("Glossy aqua orbs"),
    RECESSED_CAPS("Recessed keycaps"),
    PRINT_STAMPS("Printed circular stamps"),
}

enum class ThemeBladeStyle(val label: String) {
    PARALLELOGRAM("Blade First parallelogram"),
    HUD_PANEL("Chamfered HUD panel"),
    PIXEL_BANNER("Pixel arcade banner"),
    GLOSS_CAPSULE("Chrome gloss capsule"),
    LED_STRIP("Anodized LED strip"),
    PRINT_SLIP("Risograph print slip"),
}

enum class ThemeCornerStyle(val label: String) {
    SOFT_14("Soft, 14 px"),
    CHAMFER("Chamfered cuts"),
    PIXEL("Square pixel steps"),
    ROUND_18("Round, 18 px"),
    TIGHT_4("Tight, 4 px"),
    INK_SQUARE("Square, ink border"),
}

enum class ThemeBorderStyle(val label: String) {
    HAIRLINE("Hairline glass"),
    CYAN_NEON("Cyan neon line"),
    PIXEL_CREAM("Double cream pixel"),
    CHROME("Chrome gloss"),
    ANODIZED("Anodized edge"),
    INK_PRINT("Hard ink, print shadow"),
}

enum class ThemeBackgroundEffect(val label: String) {
    CORAL_GLOW("Soft coral glow"),
    SCAN_GRID("Scanlines + grid"),
    CRT("CRT scanlines"),
    SAPPHIRE("Sapphire waves"),
    TECH_GRID("Technical grid"),
    NEWSPRINT("Newsprint grain"),
}

enum class ThemeFontPack(val label: String) {
    RIFT_DEFAULT("Rift default"),
    MONO_HUD("Mono HUD"),
    PIXEL("Pixel"),
    MONO_LABELS("Mono labels"),
    SERIF("Serif headlines"),
}

enum class ThemeSoundPack(val label: String) {
    GLASS_TAP("Glass Tap"),
    CYBER_TICK("Cyber Tick"),
    CHIPTUNE("Chiptune Blip"),
    GLOSS_CHIME("Glossy Chime"),
    DETENT("Mechanical Detent"),
    PAPER_SNAP("Paper Snap"),
}

enum class ThemeColorway(val label: String) {
    USER_ACCENT("Follow accent"),
    NIGHT_WIRE("Night Wire"),
    CARTRIDGE("Cartridge gold"),
    AERO_AQUA("Aero aqua"),
    FIELD_ORANGE("Field orange"),
    ZINE_INK("Zine ink"),
}

data class RiftThemeSlots(
    val layout: ThemeLayoutPreset,
    val nav: ThemeNavStyle,
    val colors: ThemeColorway,
    val font: ThemeFontPack,
    val corners: ThemeCornerStyle,
    val focus: ThemeFocusCursor,
    val glyphs: ThemeGlyphStyle,
    val blade: ThemeBladeStyle,
    val background: ThemeBackgroundEffect,
    val sound: ThemeSoundPack,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("layout", layout.name)
        .put("nav", nav.name)
        .put("colors", colors.name)
        .put("font", font.name)
        .put("corners", corners.name)
        .put("focus", focus.name)
        .put("glyphs", glyphs.name)
        .put("blade", blade.name)
        .put("background", background.name)
        .put("sound", sound.name)

    companion object {
        fun fromJson(o: JSONObject, fallback: RiftThemeSlots): RiftThemeSlots = RiftThemeSlots(
            layout = enumOr(o.optString("layout"), fallback.layout),
            nav = enumOr(o.optString("nav"), fallback.nav),
            colors = enumOr(o.optString("colors"), fallback.colors),
            font = enumOr(o.optString("font"), fallback.font),
            corners = enumOr(o.optString("corners"), fallback.corners),
            focus = enumOr(o.optString("focus"), fallback.focus),
            glyphs = enumOr(o.optString("glyphs"), fallback.glyphs),
            blade = enumOr(o.optString("blade"), fallback.blade),
            background = enumOr(o.optString("background"), fallback.background),
            sound = enumOr(o.optString("sound"), fallback.sound),
        )
    }
}

data class RiftThemePack(
    val id: String,
    val name: String,
    val subtitle: String,
    val builtIn: Boolean,
    val baseId: String,
    val light: Boolean,
    val bg: Long,
    val surface: Long,
    val surfaceHi: Long,
    val ink: Long,
    val muted: Long,
    val faint: Long,
    val line: Long,
    val accent2: Long,
    val radiusDp: Int,
    val slots: RiftThemeSlots,
) {
    val isGlass: Boolean get() = id == GLASS_ID || (builtIn && baseId == GLASS_ID && slots == BuiltInThemes.glass.slots)

    fun toJson(): JSONObject = JSONObject()
        .put("format", "rifttheme")
        .put("version", 1)
        .put("id", id)
        .put("name", name)
        .put("subtitle", subtitle)
        .put("builtIn", builtIn)
        .put("baseId", baseId)
        .put("light", light)
        .put("bg", bg)
        .put("surface", surface)
        .put("surfaceHi", surfaceHi)
        .put("ink", ink)
        .put("muted", muted)
        .put("faint", faint)
        .put("line", line)
        .put("accent2", accent2)
        .put("radiusDp", radiusDp)
        .put("slots", slots.toJson())

    companion object {
        const val GLASS_ID = "glass"

        fun fromJson(o: JSONObject): RiftThemePack {
            val baseId = o.optString("baseId", GLASS_ID)
            val base = BuiltInThemes.byId(baseId) ?: BuiltInThemes.glass
            return RiftThemePack(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", base.name),
                subtitle = o.optString("subtitle", "Remix"),
                builtIn = o.optBoolean("builtIn", false),
                baseId = baseId,
                light = o.optBoolean("light", base.light),
                bg = o.optLong("bg", base.bg),
                surface = o.optLong("surface", base.surface),
                surfaceHi = o.optLong("surfaceHi", base.surfaceHi),
                ink = o.optLong("ink", base.ink),
                muted = o.optLong("muted", base.muted),
                faint = o.optLong("faint", base.faint),
                line = o.optLong("line", base.line),
                accent2 = o.optLong("accent2", base.accent2),
                radiusDp = o.optInt("radiusDp", base.radiusDp),
                slots = if (o.has("slots")) RiftThemeSlots.fromJson(o.getJSONObject("slots"), base.slots) else base.slots,
            )
        }
    }
}

object BuiltInThemes {
    val glass = RiftThemePack(
        id = "glass", name = "Rift Glass", subtitle = "Default", builtIn = true, baseId = "glass",
        light = false, bg = 0xFF0B0C10, surface = 0xC716151B, surfaceHi = 0xE01C1C25,
        ink = 0xFFF3F3F6, muted = 0xFFA6A8B3, faint = 0xFF6F7280, line = 0x1CFFFFFF,
        accent2 = 0xFFC26FD4, radiusDp = 14,
        slots = RiftThemeSlots(
            ThemeLayoutPreset.GLASS_GRID, ThemeNavStyle.TOP_DOCK, ThemeColorway.USER_ACCENT,
            ThemeFontPack.RIFT_DEFAULT, ThemeCornerStyle.SOFT_14, ThemeFocusCursor.CORAL_GLOW,
            ThemeGlyphStyle.GLASS_CIRCLES, ThemeBladeStyle.PARALLELOGRAM, ThemeBackgroundEffect.CORAL_GLOW,
            ThemeSoundPack.GLASS_TAP,
        ),
    )
    val cyber = RiftThemePack(
        id = "cyber", name = "Cyberpunk", subtitle = "Night Wire", builtIn = true, baseId = "cyber",
        light = false, bg = 0xFF07060F, surface = 0xEB121026, surfaceHi = 0xF21E1A3C,
        ink = 0xFFF4F6FF, muted = 0xFF9AA3C7, faint = 0xFF5C648C, line = 0x6600F0FF,
        accent2 = 0xFF00F0FF, radiusDp = 0,
        slots = RiftThemeSlots(
            ThemeLayoutPreset.HUD_COCKPIT, ThemeNavStyle.LEFT_TELEMETRY, ThemeColorway.NIGHT_WIRE,
            ThemeFontPack.MONO_HUD, ThemeCornerStyle.CHAMFER, ThemeFocusCursor.NEON_RETICLE,
            ThemeGlyphStyle.CHAMFER_TAGS, ThemeBladeStyle.HUD_PANEL, ThemeBackgroundEffect.SCAN_GRID,
            ThemeSoundPack.CYBER_TICK,
        ),
    )
    val bit = RiftThemePack(
        id = "bit", name = "8-Bit", subtitle = "Cartridge", builtIn = true, baseId = "bit",
        light = false, bg = 0xFF0D1126, surface = 0xFF161C40, surfaceHi = 0xFF1F2755,
        ink = 0xFFFFF7DC, muted = 0xFFB9C0E6, faint = 0xFF7C84B5, line = 0xFFF2E9C9,
        accent2 = 0xFFFF4D4D, radiusDp = 0,
        slots = RiftThemeSlots(
            ThemeLayoutPreset.CRT_CABINET, ThemeNavStyle.CABINET_TABS, ThemeColorway.CARTRIDGE,
            ThemeFontPack.PIXEL, ThemeCornerStyle.PIXEL, ThemeFocusCursor.PIXEL_ARROW,
            ThemeGlyphStyle.PIXEL_BADGES, ThemeBladeStyle.PIXEL_BANNER, ThemeBackgroundEffect.CRT,
            ThemeSoundPack.CHIPTUNE,
        ),
    )
    val aero = RiftThemePack(
        id = "aero", name = "Y2K Aero", subtitle = "Portable Gloss", builtIn = true, baseId = "aero",
        light = false, bg = 0xFF08162E, surface = 0xCC0C2348, surfaceHi = 0xE0143C6E,
        ink = 0xFFF4FBFF, muted = 0xFFB9D4EA, faint = 0xFF7E9CB8, line = 0x8CD6E8F5,
        accent2 = 0xFFE8F7FF, radiusDp = 18,
        slots = RiftThemeSlots(
            ThemeLayoutPreset.CROSS_MEDIA, ThemeNavStyle.ICON_RIBBON, ThemeColorway.AERO_AQUA,
            ThemeFontPack.RIFT_DEFAULT, ThemeCornerStyle.ROUND_18, ThemeFocusCursor.AQUA_GLOW,
            ThemeGlyphStyle.AQUA_ORBS, ThemeBladeStyle.GLOSS_CAPSULE, ThemeBackgroundEffect.SAPPHIRE,
            ThemeSoundPack.GLOSS_CHIME,
        ),
    )
    val field = RiftThemePack(
        id = "field", name = "Tactile Hardware", subtitle = "Field", builtIn = true, baseId = "field",
        light = false, bg = 0xFF151618, surface = 0xFF222428, surfaceHi = 0xFF2A2D31,
        ink = 0xFFECEAE4, muted = 0xFFA3A29C, faint = 0xFF6E6E69, line = 0x17FFFFFF,
        accent2 = 0xFFE6B84C, radiusDp = 4,
        slots = RiftThemeSlots(
            ThemeLayoutPreset.INSTRUMENT, ThemeNavStyle.NUMBERED_INDEX, ThemeColorway.FIELD_ORANGE,
            ThemeFontPack.MONO_LABELS, ThemeCornerStyle.TIGHT_4, ThemeFocusCursor.RECESSED_KEY,
            ThemeGlyphStyle.RECESSED_CAPS, ThemeBladeStyle.LED_STRIP, ThemeBackgroundEffect.TECH_GRID,
            ThemeSoundPack.DETENT,
        ),
    )
    val zine = RiftThemePack(
        id = "zine", name = "Paper Zine", subtitle = "Risograph Print", builtIn = true, baseId = "zine",
        light = true, bg = 0xFFF4EFE6, surface = 0xFFFBF8F2, surfaceHi = 0xFFFFFFFF,
        ink = 0xFF141311, muted = 0xFF4A4740, faint = 0xFF7A766C, line = 0xFF141311,
        accent2 = 0xFF1D4ED8, radiusDp = 0,
        slots = RiftThemeSlots(
            ThemeLayoutPreset.EDITORIAL, ThemeNavStyle.MASTHEAD_INDEX, ThemeColorway.ZINE_INK,
            ThemeFontPack.SERIF, ThemeCornerStyle.INK_SQUARE, ThemeFocusCursor.HIGHLIGHTER,
            ThemeGlyphStyle.PRINT_STAMPS, ThemeBladeStyle.PRINT_SLIP, ThemeBackgroundEffect.NEWSPRINT,
            ThemeSoundPack.PAPER_SNAP,
        ),
    )

    val all: List<RiftThemePack> = listOf(glass, cyber, bit, aero, field, zine)

    fun byId(id: String): RiftThemePack? = all.firstOrNull { it.id == id }
}

object RiftThemeStore {
    private const val PREFS = "rift_theme"
    private const val KEY_ACTIVE = "active_id"
    private const val KEY_REMIXES = "remixes"
    private const val KEY_PACK = "pack_json"

    private val _active = MutableStateFlow(BuiltInThemes.glass)
    val active: StateFlow<RiftThemePack> = _active.asStateFlow()
    private val _preview = MutableStateFlow<RiftThemePack?>(null)
    val preview: StateFlow<RiftThemePack?> = _preview.asStateFlow()
    private val _remixes = MutableStateFlow<List<RiftThemePack>>(emptyList())
    val remixes: StateFlow<List<RiftThemePack>> = _remixes.asStateFlow()
    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _remixes.value = readRemixes(sp.getString(KEY_REMIXES, "[]") ?: "[]")
        val id = sp.getString(KEY_ACTIVE, BuiltInThemes.glass.id) ?: BuiltInThemes.glass.id
        val stored = sp.getString(KEY_PACK, null)?.let { runCatching { RiftThemePack.fromJson(JSONObject(it)) }.getOrNull() }
        _active.value = resolve(id, stored)
        applyLiveTokens(_active.value)
    }

    fun displayed(): RiftThemePack = _preview.value ?: _active.value

    fun setPreview(pack: RiftThemePack?) { _preview.value = pack }

    fun apply(context: Context, pack: RiftThemePack) {
        init(context)
        _preview.value = null
        _active.value = pack
        applyLiveTokens(pack)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACTIVE, pack.id)
            .putString(KEY_PACK, pack.toJson().toString())
            .apply()
    }

    fun saveRemix(context: Context, pack: RiftThemePack, asNew: Boolean): RiftThemePack {
        init(context)
        val saved = if (asNew || pack.builtIn) {
            pack.copy(id = "remix-" + UUID.randomUUID().toString().take(8), builtIn = false, subtitle = "Remix")
        } else pack.copy(builtIn = false)
        val next = _remixes.value.filter { it.id != saved.id } + saved
        _remixes.value = next
        persistRemixes(context, next)
        apply(context, saved)
        return saved
    }

    fun deleteRemix(context: Context, id: String) {
        init(context)
        val next = _remixes.value.filter { it.id != id }
        _remixes.value = next
        persistRemixes(context, next)
        if (_active.value.id == id) apply(context, BuiltInThemes.glass)
    }

    fun remixFrom(base: RiftThemePack, slots: RiftThemeSlots = base.slots): RiftThemePack {
        val resolved = BuiltInThemes.byId(slotsBaseId(slots)) ?: base
        return base.copy(
            builtIn = false,
            subtitle = "Remix of ${base.name}",
            light = resolved.light,
            bg = resolved.bg,
            surface = resolved.surface,
            surfaceHi = resolved.surfaceHi,
            ink = resolved.ink,
            muted = resolved.muted,
            faint = resolved.faint,
            line = resolved.line,
            accent2 = resolved.accent2,
            radiusDp = when (slots.corners) {
                ThemeCornerStyle.SOFT_14 -> 14
                ThemeCornerStyle.ROUND_18 -> 18
                ThemeCornerStyle.TIGHT_4 -> 4
                else -> 0
            },
            slots = slots,
        )
    }

    fun exportPack(context: Context, pack: RiftThemePack, dest: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(dest)?.use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("theme.json"))
                zip.write(pack.toJson().toString(2).toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("README.txt"))
                zip.write("Rift theme pack. Version 1. Optional wallpaper, fonts, audio, and art can be added beside theme.json.".toByteArray())
                zip.closeEntry()
            }
        } ?: return false
        true
    }.getOrDefault(false)

    fun importPack(context: Context, source: Uri): RiftThemePack? = runCatching {
        val tmp = File(context.cacheDir, "import.rifttheme")
        context.contentResolver.openInputStream(source)?.use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        } ?: return null
        var json: String? = null
        ZipInputStream(tmp.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "theme.json" || entry.name.endsWith("/theme.json")) {
                    json = zip.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        val pack = RiftThemePack.fromJson(JSONObject(json ?: return null)).copy(builtIn = false)
        saveRemix(context, pack, asNew = true)
    }.getOrNull()

    fun allSelectable(): List<RiftThemePack> = BuiltInThemes.all + _remixes.value

    private fun resolve(id: String, stored: RiftThemePack?): RiftThemePack {
        BuiltInThemes.byId(id)?.let { return it }
        _remixes.value.firstOrNull { it.id == id }?.let { return it }
        return stored ?: BuiltInThemes.glass
    }

    private fun persistRemixes(context: Context, remixes: List<RiftThemePack>) {
        val arr = JSONArray()
        remixes.forEach { arr.put(it.toJson()) }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_REMIXES, arr.toString()).apply()
    }

    private fun readRemixes(raw: String): List<RiftThemePack> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { RiftThemePack.fromJson(arr.getJSONObject(it)).copy(builtIn = false) }
    }.getOrDefault(emptyList())

    private fun slotsBaseId(slots: RiftThemeSlots): String = when (slots.layout) {
        ThemeLayoutPreset.GLASS_GRID -> "glass"
        ThemeLayoutPreset.HUD_COCKPIT -> "cyber"
        ThemeLayoutPreset.CRT_CABINET -> "bit"
        ThemeLayoutPreset.CROSS_MEDIA -> "aero"
        ThemeLayoutPreset.INSTRUMENT -> "field"
        ThemeLayoutPreset.EDITORIAL -> "zine"
    }
}

private inline fun <reified T : Enum<T>> enumOr(name: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback

/** Live palette used by non-Compose readers and [com.overclocked.launcher.ui.theme.OverclockedColors]. */
object RiftThemeLive {
    @Volatile var pack: RiftThemePack = BuiltInThemes.glass
}

fun applyLiveTokens(pack: RiftThemePack) {
    RiftThemeLive.pack = pack
    com.overclocked.launcher.ui.theme.OverclockedColors.applyPack(pack)
    com.overclocked.launcher.data.RiftCustomizationStore.applyColors()
}
