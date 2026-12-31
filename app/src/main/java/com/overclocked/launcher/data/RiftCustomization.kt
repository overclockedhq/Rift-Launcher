package com.overclocked.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.util.Log
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Independent customization layers. Each choice sits beside the active
 * theme: the default keeps today's Rift look, and a user can change one
 * piece without changing the theme.
 */
enum class GlyphOverride(val label: String) {
    FOLLOW_THEME("Follow theme"),
    GLASS_CIRCLES("Round glass circles"),
    CHAMFER_TAGS("Chamfered tactical tags"),
    PIXEL_BADGES("Chunky pixel badges"),
    AQUA_ORBS("Glossy aqua orbs"),
    RECESSED_CAPS("Recessed keycaps"),
    PRINT_STAMPS("Printed circular stamps");

    fun resolved(theme: ThemeGlyphStyle): ThemeGlyphStyle = when (this) {
        FOLLOW_THEME -> theme
        GLASS_CIRCLES -> ThemeGlyphStyle.GLASS_CIRCLES
        CHAMFER_TAGS -> ThemeGlyphStyle.CHAMFER_TAGS
        PIXEL_BADGES -> ThemeGlyphStyle.PIXEL_BADGES
        AQUA_ORBS -> ThemeGlyphStyle.AQUA_ORBS
        RECESSED_CAPS -> ThemeGlyphStyle.RECESSED_CAPS
        PRINT_STAMPS -> ThemeGlyphStyle.PRINT_STAMPS
    }
}

enum class TransitionStyle(val label: String) {
    THEME("Rift default"),
    INSTANT("Instant"),
    SLIDE("Slide"),
    FADE("Fade"),
}

enum class BuiltInSoundPack(val id: String, val label: String) {
    OFF("off", "Off"),
    RIFT("rift", "Rift"),
    GLASS_TAP("glass_tap", "Glass Tap"),
    CYBER_TICK("cyber_tick", "Cyber Tick"),
    CHIPTUNE("chiptune", "Chiptune Blip"),
    GLOSS_CHIME("gloss_chime", "Glossy Chime"),
    DETENT("detent", "Mechanical Detent"),
    PAPER_SNAP("paper_snap", "Paper Snap");

    companion object {
        fun fromId(id: String): BuiltInSoundPack? = entries.firstOrNull { it.id == id }
        fun fromTheme(pack: ThemeSoundPack): BuiltInSoundPack = when (pack) {
            ThemeSoundPack.GLASS_TAP -> GLASS_TAP
            ThemeSoundPack.CYBER_TICK -> CYBER_TICK
            ThemeSoundPack.CHIPTUNE -> CHIPTUNE
            ThemeSoundPack.GLOSS_CHIME -> GLOSS_CHIME
            ThemeSoundPack.DETENT -> DETENT
            ThemeSoundPack.PAPER_SNAP -> PAPER_SNAP
        }
    }
}

data class ImportedPack(
    val id: String,
    val name: String,
    val dir: File,
)

data class CommunityIconSource(
    val name: String,
    val license: String,
    val url: String,
    val note: String,
)

data class RiftCustomizationState(
    val iconPackId: String = RiftCustomizationStore.RIFT_ICONS,
    val soundPackId: String = BuiltInSoundPack.RIFT.id,
    val titleFontPath: String? = null,
    val bodyFontPath: String? = null,
    val backgroundArgb: Int? = null,
    val tileArgb: Int? = null,
    val textArgb: Int? = null,
    val focusArgb: Int? = null,
    val glyphOverride: GlyphOverride = GlyphOverride.FOLLOW_THEME,
    val transition: TransitionStyle = TransitionStyle.THEME,
    val animSpeed: Float = 1f,
    val revision: Int = 0,
)

object RiftCustomizationStore {
    const val RIFT_ICONS = "rift"
    const val FOLLOW_THEME_SOUND = "follow_theme"
    private const val TAG = "RiftCustomize"

    private val iconPackKey = stringPreferencesKey("custom_icon_pack")
    private val soundPackKey = stringPreferencesKey("custom_sound_pack")
    private val titleFontKey = stringPreferencesKey("custom_title_font")
    private val bodyFontKey = stringPreferencesKey("custom_body_font")
    private val bgKey = intPreferencesKey("custom_bg_argb")
    private val tileKey = intPreferencesKey("custom_tile_argb")
    private val textKey = intPreferencesKey("custom_text_argb")
    private val focusKey = intPreferencesKey("custom_focus_argb")
    private val glyphKey = stringPreferencesKey("custom_glyph_style")
    private val transitionKey = stringPreferencesKey("custom_transition")
    private val speedKey = floatPreferencesKey("custom_anim_speed")

    private val _state = MutableStateFlow(RiftCustomizationState())
    val state: StateFlow<RiftCustomizationState> = _state.asStateFlow()

    val communityIconSources = listOf(
        CommunityIconSource(
            name = "KyleBing retro game console icons",
            license = "CC BY 4.0",
            url = "https://github.com/KyleBing/retro-game-console-icons",
            note = "Download from the author's GitHub, then import the pack here.",
        ),
        CommunityIconSource(
            name = "Libretro RetroArch assets",
            license = "CC BY 4.0",
            url = "https://github.com/libretro/retroarch-assets",
            note = "Download from the author's GitHub, then import the pack here.",
        ),
        CommunityIconSource(
            name = "Scurker gamicons",
            license = "MIT",
            url = "https://github.com/scurker/gamicons",
            note = "Small set. Download from the author's GitHub, then import the pack here.",
        ),
    )

    val iconExtensions = setOf("png", "webp", "jpg", "jpeg", "svg", "gif")
    val soundExtensions = setOf("ogg", "wav", "mp3", "m4a", "flac")
    val fontExtensions = setOf("ttf", "otf")

    fun flow(context: Context): Flow<RiftCustomizationState> =
        context.launcherDataStore.data.map { prefs ->
            RiftCustomizationState(
                iconPackId = prefs[iconPackKey] ?: RIFT_ICONS,
                soundPackId = prefs[soundPackKey] ?: BuiltInSoundPack.RIFT.id,
                titleFontPath = prefs[titleFontKey],
                bodyFontPath = prefs[bodyFontKey],
                backgroundArgb = prefs[bgKey],
                tileArgb = prefs[tileKey],
                textArgb = prefs[textKey],
                focusArgb = prefs[focusKey],
                glyphOverride = prefs[glyphKey]?.let { name ->
                    GlyphOverride.entries.firstOrNull { it.name == name }
                } ?: GlyphOverride.FOLLOW_THEME,
                transition = prefs[transitionKey]?.let { name ->
                    TransitionStyle.entries.firstOrNull { it.name == name }
                } ?: TransitionStyle.THEME,
                animSpeed = (prefs[speedKey] ?: 1f).coerceIn(0.25f, 2.5f),
                revision = _state.value.revision,
            )
        }

    suspend fun init(context: Context) {
        val next = flow(context).first()
        _state.value = next.copy(revision = _state.value.revision + 1)
        applyFonts(context, next)
        applyColors(next)
        SoundVolumes.startWatching(context)
        UiSounds.reload(context, next)
    }

    suspend fun refresh(context: Context) {
        init(context)
    }

    fun current(): RiftCustomizationState = _state.value

    suspend fun setIconPack(context: Context, id: String) {
        context.launcherDataStore.edit { it[iconPackKey] = id }
        refresh(context)
    }

    suspend fun setSoundPack(context: Context, id: String) {
        context.launcherDataStore.edit { it[soundPackKey] = id }
        refresh(context)
    }

    suspend fun setGlyphOverride(context: Context, value: GlyphOverride) {
        context.launcherDataStore.edit { it[glyphKey] = value.name }
        refresh(context)
    }

    suspend fun setTransition(context: Context, value: TransitionStyle) {
        context.launcherDataStore.edit { it[transitionKey] = value.name }
        refresh(context)
    }

    suspend fun setAnimSpeed(context: Context, value: Float) {
        context.launcherDataStore.edit { it[speedKey] = value.coerceIn(0.25f, 2.5f) }
        refresh(context)
    }

    suspend fun setColor(context: Context, slot: ColorSlot, argb: Int?) {
        context.launcherDataStore.edit { prefs ->
            val key = when (slot) {
                ColorSlot.BACKGROUND -> bgKey
                ColorSlot.TILES -> tileKey
                ColorSlot.TEXT -> textKey
                ColorSlot.FOCUS -> focusKey
            }
            if (argb == null) prefs.remove(key) else prefs[key] = argb
        }
        refresh(context)
    }

    suspend fun clearFont(context: Context, title: Boolean) {
        context.launcherDataStore.edit { prefs ->
            if (title) prefs.remove(titleFontKey) else prefs.remove(bodyFontKey)
        }
        refresh(context)
    }

    fun importedIconPacks(context: Context): List<ImportedPack> =
        listPacks(File(context.filesDir, "icon-packs"))

    fun importedSoundPacks(context: Context): List<ImportedPack> =
        listPacks(File(context.filesDir, "sound-packs"))

    fun iconFile(context: Context, system: GameSystem): File? {
        val id = _state.value.iconPackId
        if (id == RIFT_ICONS) return null
        val dir = File(context.filesDir, "icon-packs/$id")
        if (!dir.isDirectory) return null
        val keys = matchKeys(system)
        val files = dir.walkTopDown().filter { it.isFile && it.extension.lowercase(Locale.US) in iconExtensions }.toList()
        for (key in keys) {
            files.firstOrNull { normalizeName(it.nameWithoutExtension) == key }?.let { return it }
        }
        return null
    }

    fun decodeIconBitmap(file: File, maxDim: Int = 256): Bitmap? = runCatching {
        when (file.extension.lowercase(Locale.US)) {
            "svg" -> decodeSvg(file, maxDim)
            else -> {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val sample = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    }.getOrNull()

    suspend fun importIconPack(context: Context, uri: Uri): ImportedPack? {
        val name = displayName(context, uri) ?: "Icon pack"
        val id = "icons-" + System.currentTimeMillis().toString(16)
        val dest = File(context.filesDir, "icon-packs/$id").apply { mkdirs() }
        val ok = unpackOrCopy(context, uri, dest, iconExtensions)
        if (!ok || dest.walkTopDown().none { it.isFile && it.extension.lowercase(Locale.US) in iconExtensions }) {
            dest.deleteRecursively()
            return null
        }
        File(dest, "pack.json").writeText(JSONObject().put("name", name.substringBeforeLast('.')).toString())
        setIconPack(context, id)
        return ImportedPack(id, name.substringBeforeLast('.'), dest)
    }

    suspend fun importSoundPack(context: Context, uri: Uri): ImportedPack? {
        val name = displayName(context, uri) ?: "Sound pack"
        val id = "sounds-" + System.currentTimeMillis().toString(16)
        val dest = File(context.filesDir, "sound-packs/$id").apply { mkdirs() }
        val ok = unpackOrCopy(context, uri, dest, soundExtensions)
        if (!ok || dest.walkTopDown().none { it.isFile && it.extension.lowercase(Locale.US) in soundExtensions }) {
            dest.deleteRecursively()
            return null
        }
        File(dest, "pack.json").writeText(JSONObject().put("name", name.substringBeforeLast('.')).toString())
        setSoundPack(context, id)
        return ImportedPack(id, name.substringBeforeLast('.'), dest)
    }

    suspend fun importSoundFile(context: Context, uri: Uri, role: String): Boolean {
        val ext = (displayName(context, uri) ?: "sound.ogg").substringAfterLast('.', "ogg").lowercase(Locale.US)
        if (ext !in soundExtensions) return false
        val id = _state.value.soundPackId.takeIf { it.startsWith("sounds-") } ?: run {
            val created = "sounds-" + System.currentTimeMillis().toString(16)
            File(context.filesDir, "sound-packs/$created").mkdirs()
            File(context.filesDir, "sound-packs/$created/pack.json")
                .writeText(JSONObject().put("name", "My sounds").toString())
            created
        }
        val dest = File(context.filesDir, "sound-packs/$id/$role.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { input.copyTo(it) }
        } ?: return false
        setSoundPack(context, id)
        return true
    }

    suspend fun importFont(context: Context, uri: Uri, title: Boolean): Boolean {
        val rawName = displayName(context, uri) ?: return false
        val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext !in fontExtensions) return false
        val dir = File(context.filesDir, "fonts").apply { mkdirs() }
        val dest = File(dir, if (title) "title.$ext" else "body.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { input.copyTo(it) }
        } ?: return false
        context.launcherDataStore.edit { prefs ->
            if (title) prefs[titleFontKey] = dest.absolutePath else prefs[bodyFontKey] = dest.absolutePath
        }
        refresh(context)
        return true
    }

    fun soundFile(context: Context, packId: String, role: String): File? {
        if (!packId.startsWith("sounds-")) return null
        val dir = File(context.filesDir, "sound-packs/$packId")
        if (!dir.isDirectory) return null
        val aliases = when (role) {
            "focus" -> listOf("focus", "move", "nav", "hover")
            "menu" -> listOf("menu", "menumove", "bumper", "tab", "lb", "rb")
            "select" -> listOf("select", "confirm", "ok", "accept")
            "launch" -> listOf("launch", "start", "play", "open")
            else -> listOf(role)
        }
        val files = dir.walkTopDown().filter { it.isFile && it.extension.lowercase(Locale.US) in soundExtensions }.toList()
        for (alias in aliases) {
            files.firstOrNull { normalizeName(it.nameWithoutExtension) == alias }?.let { return it }
        }
        return files.singleOrNull()
    }

    fun toShareJson(state: RiftCustomizationState = _state.value): JSONObject = JSONObject()
        .put("iconPackId", if (state.iconPackId.startsWith("icons-")) RIFT_ICONS else state.iconPackId)
        .put("soundPackId", if (state.soundPackId.startsWith("sounds-")) BuiltInSoundPack.RIFT.id else state.soundPackId)
        .put("titleFont", "rift")
        .put("bodyFont", "rift")
        .put("backgroundArgb", state.backgroundArgb ?: JSONObject.NULL)
        .put("tileArgb", state.tileArgb ?: JSONObject.NULL)
        .put("textArgb", state.textArgb ?: JSONObject.NULL)
        .put("focusArgb", state.focusArgb ?: JSONObject.NULL)
        .put("glyphOverride", state.glyphOverride.name)
        .put("transition", state.transition.name)
        .put("animSpeed", state.animSpeed.toDouble())
        .put("filesOmitted", true)

    suspend fun applyShareJson(context: Context, o: JSONObject) {
        context.launcherDataStore.edit { prefs ->
            val icon = o.optString("iconPackId", RIFT_ICONS)
            prefs[iconPackKey] = if (icon == RIFT_ICONS || !File(context.filesDir, "icon-packs/$icon").isDirectory) RIFT_ICONS else icon
            val sound = o.optString("soundPackId", BuiltInSoundPack.RIFT.id)
            prefs[soundPackKey] = if (sound.startsWith("sounds-") && !File(context.filesDir, "sound-packs/$sound").isDirectory) {
                BuiltInSoundPack.RIFT.id
            } else sound
            o.optString("glyphOverride").takeIf { it.isNotBlank() }?.let { prefs[glyphKey] = it }
            o.optString("transition").takeIf { it.isNotBlank() }?.let { prefs[transitionKey] = it }
            if (o.has("animSpeed")) prefs[speedKey] = o.optDouble("animSpeed", 1.0).toFloat()
            putNullableInt(prefs, bgKey, o, "backgroundArgb")
            putNullableInt(prefs, tileKey, o, "tileArgb")
            putNullableInt(prefs, textKey, o, "textArgb")
            putNullableInt(prefs, focusKey, o, "focusArgb")
        }
        refresh(context)
    }

    fun applyColors(state: RiftCustomizationState = _state.value) {
        com.overclocked.launcher.ui.theme.OverclockedColors.applyPack(RiftThemeLive.pack)
        val colors = com.overclocked.launcher.ui.theme.OverclockedColors
        state.backgroundArgb?.let { colors.Background = androidx.compose.ui.graphics.Color(it) }
        state.tileArgb?.let {
            colors.Card = androidx.compose.ui.graphics.Color(it)
            colors.CardElevated = androidx.compose.ui.graphics.Color(it)
        }
        state.textArgb?.let {
            colors.TextPrimary = androidx.compose.ui.graphics.Color(it)
        }
    }

    fun applyFonts(context: Context, state: RiftCustomizationState = _state.value) {
        val title = state.titleFontPath?.let { path -> loadFontFamily(path) }
        val body = state.bodyFontPath?.let { path -> loadFontFamily(path) }
        com.overclocked.launcher.controlcenter.RiftTitleFont =
            title ?: com.overclocked.launcher.controlcenter.DefaultRiftTitleFont
        com.overclocked.launcher.controlcenter.RiftBodyFont =
            body ?: com.overclocked.launcher.controlcenter.DefaultRiftBodyFont
    }

    fun resolvedGlyphs(theme: RiftThemePack, state: RiftCustomizationState = _state.value): ThemeGlyphStyle =
        state.glyphOverride.resolved(theme.slots.glyphs)

    fun motionDurationMs(base: Int, reduceEffects: Boolean, state: RiftCustomizationState = _state.value): Int {
        if (reduceEffects || state.transition == TransitionStyle.INSTANT) return 0
        return (base / state.animSpeed.coerceAtLeast(0.25f)).toInt().coerceAtLeast(0)
    }

    fun systemShortName(system: GameSystem): String = when (system) {
        GameSystem.SWITCH -> "SWITCH"
        GameSystem.PS2 -> "PS2"
        GameSystem.PS3 -> "PS3"
        GameSystem.PSP -> "PSP"
        GameSystem.PS1 -> "PS1"
        GameSystem.GAMECUBE -> "GC"
        GameSystem.WII -> "WII"
        GameSystem.WIIU -> "WII U"
        GameSystem.N64 -> "N64"
        GameSystem.GBA -> "GBA"
        GameSystem.DS -> "DS"
        GameSystem.N3DS -> "3DS"
        GameSystem.DREAMCAST -> "DC"
        GameSystem.SATURN -> "SS"
        GameSystem.XBOX360 -> "X360"
        GameSystem.XBOX -> "XBOX"
        GameSystem.PSVITA -> "VITA"
        GameSystem.NES -> "NES"
        GameSystem.SNES -> "SNES"
        GameSystem.GB -> "GB"
        GameSystem.GBC -> "GBC"
        GameSystem.GENESIS -> "MD"
        GameSystem.MASTER_SYSTEM -> "SMS"
        GameSystem.GAME_GEAR -> "GG"
        GameSystem.ATARI2600 -> "2600"
        GameSystem.NEOGEO -> "NEO GEO"
        GameSystem.ARCADE -> "ARCADE"
        GameSystem.PCENGINE -> "PCE"
        GameSystem.SEGACD -> "SEGA CD"
        GameSystem.SEGA32X -> "32X"
        GameSystem.NGPC -> "NGPC"
        GameSystem.WONDERSWAN -> "WS"
        GameSystem.C64 -> "C64"
        GameSystem.MSX -> "MSX"
        GameSystem.PC -> "STEAM"
        GameSystem.PS4 -> "PS4"
        GameSystem.PS5 -> "PS5"
        GameSystem.ATARI7800 -> "7800"
        GameSystem.ATARI_LYNX -> "LYNX"
        GameSystem.ATARI_JAGUAR -> "JAGUAR"
        GameSystem.VIRTUAL_BOY -> "VB"
        GameSystem.POKEMON_MINI -> "MINI"
        GameSystem.THREEDO -> "3DO"
        GameSystem.NEOGEO_CD -> "NEO CD"
        GameSystem.DOS -> "DOS"
        GameSystem.MAC -> "MAC"
    }

    private fun matchKeys(system: GameSystem): List<String> {
        val short = normalizeName(systemShortName(system))
        val extras = when (system) {
            GameSystem.GAMECUBE -> listOf("gamecube", "ngc", "gcn")
            GameSystem.WIIU -> listOf("wiiu", "wii u")
            GameSystem.GENESIS -> listOf("genesis", "megadrive", "mega drive", "md")
            GameSystem.N3DS -> listOf("3ds", "n3ds")
            GameSystem.PSVITA -> listOf("vita", "psvita", "ps vita")
            GameSystem.DREAMCAST -> listOf("dc", "dreamcast")
            GameSystem.SATURN -> listOf("ss", "saturn")
            GameSystem.PC -> listOf("steam", "pc")
            GameSystem.MASTER_SYSTEM -> listOf("sms", "mastersystem", "master system")
            GameSystem.SEGA32X -> listOf("32x", "sega32x")
            GameSystem.SEGACD -> listOf("segacd", "sega cd", "megacd")
            GameSystem.ATARI2600 -> listOf("2600", "atari2600", "atari")
            GameSystem.ATARI7800 -> listOf("7800", "atari7800", "atari 7800")
            GameSystem.ATARI_LYNX -> listOf("lynx", "atarilynx")
            GameSystem.ATARI_JAGUAR -> listOf("jaguar", "atarijaguar")
            GameSystem.VIRTUAL_BOY -> listOf("vb", "virtualboy", "virtual boy")
            GameSystem.POKEMON_MINI -> listOf("mini", "pokemini", "pokemon mini")
            GameSystem.THREEDO -> listOf("3do")
            GameSystem.NEOGEO_CD -> listOf("neocd", "neo geo cd", "neogeocd")
            GameSystem.DOS -> listOf("dos", "msdos")
            GameSystem.PS4 -> listOf("ps4", "playstation 4")
            GameSystem.PS5 -> listOf("ps5", "playstation 5")
            GameSystem.MAC -> listOf("mac", "macos")
            else -> emptyList()
        }
        return (listOf(short, normalizeName(system.name), normalizeName(system.label)) + extras.map(::normalizeName)).distinct()
    }

    private fun normalizeName(raw: String): String =
        raw.lowercase(Locale.US).replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ").trim()
            .replace(" ", "")

    private fun listPacks(root: File): List<ImportedPack> {
        if (!root.isDirectory) return emptyList()
        return root.listFiles()?.filter { it.isDirectory }?.map { dir ->
            val named = runCatching { JSONObject(File(dir, "pack.json").readText()).optString("name") }.getOrNull()
            ImportedPack(dir.name, named?.ifBlank { dir.name } ?: dir.name, dir)
        }?.sortedBy { it.name.lowercase(Locale.US) }.orEmpty()
    }

    private fun unpackOrCopy(context: Context, uri: Uri, dest: File, allowed: Set<String>): Boolean {
        val name = displayName(context, uri).orEmpty().lowercase(Locale.US)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                if (name.endsWith(".zip") || name.endsWith(".rifticons") || name.endsWith(".riftsounds")) {
                    ZipInputStream(input).use { zip ->
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            if (entry.isDirectory) continue
                            val leaf = File(entry.name).name
                            val ext = leaf.substringAfterLast('.', "").lowercase(Locale.US)
                            if (ext !in allowed && leaf != "pack.json") continue
                            File(dest, leaf).outputStream().use { zip.copyTo(it) }
                        }
                    }
                } else {
                    val ext = name.substringAfterLast('.', "")
                    if (ext !in allowed) return false
                    File(dest, name.ifBlank { "file.$ext" }).outputStream().use { input.copyTo(it) }
                }
            } ?: return false
            true
        }.onFailure { Log.w(TAG, "import failed", it) }.getOrDefault(false)
    }

    private fun displayName(context: Context, uri: Uri): String? {
        val cursor = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
        cursor?.use {
            if (it.moveToFirst()) return it.getString(0)
        }
        return uri.lastPathSegment
    }

    private fun loadFontFamily(path: String): FontFamily? = runCatching {
        val file = File(path)
        if (!file.isFile) return null
        FontFamily(Font(file))
    }.getOrNull()

    private fun decodeSvg(file: File, maxDim: Int): Bitmap? {
        val svg = com.caverock.androidsvg.SVG.getFromInputStream(file.inputStream())
        val w = (svg.documentWidth.takeIf { it > 0 } ?: maxDim.toFloat()).toInt().coerceAtLeast(1)
        val h = (svg.documentHeight.takeIf { it > 0 } ?: maxDim.toFloat()).toInt().coerceAtLeast(1)
        val scale = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val bw = (w * scale).toInt().coerceAtLeast(1)
        val bh = (h * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        svg.setDocumentWidth(bw.toFloat())
        svg.setDocumentHeight(bh.toFloat())
        svg.renderToCanvas(canvas)
        return bmp
    }

    private fun sampleSize(w: Int, h: Int, maxDim: Int): Int {
        var sample = 1
        var width = w
        var height = h
        while (width / 2 >= maxDim && height / 2 >= maxDim) {
            width /= 2
            height /= 2
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun putNullableInt(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: androidx.datastore.preferences.core.Preferences.Key<Int>,
        o: JSONObject,
        name: String,
    ) {
        if (!o.has(name) || o.isNull(name)) prefs.remove(key) else prefs[key] = o.optInt(name)
    }
}

enum class ColorSlot { BACKGROUND, TILES, TEXT, FOCUS }
