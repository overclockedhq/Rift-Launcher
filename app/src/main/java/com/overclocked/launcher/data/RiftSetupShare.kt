package com.overclocked.launcher.data

import android.content.Context
import android.net.Uri
import com.overclocked.launcher.controlcenter.CcRepository
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RiftSetupPreview(
    val themeName: String,
    val widgetCount: Int,
    val overlayTiles: Int,
    val homeLayoutMode: String,
)

/**
 * Shareable Rift look. Builds on the existing .rifttheme zip: the pack
 * still lives in theme.json, and setup.json adds home layout, widgets,
 * and overlay tiles from :overlay-core.
 */
object RiftSetupShare {
    suspend fun export(context: Context, dest: Uri): Boolean {
        val repo = LauncherRepository(context)
        val layout = repo.captureHomeLayout()
        val overlay = CcRepository(context).exportJson()
        val pack = RiftThemeStore.active.value
        return runCatching {
            context.contentResolver.openOutputStream(dest)?.use { out ->
                ZipOutputStream(out).use { zip ->
                    zip.putNextEntry(ZipEntry("theme.json"))
                    zip.write(pack.toJson().toString(2).toByteArray())
                    zip.closeEntry()
                    val setup = JSONObject()
                        .put("format", "riftsetup")
                        .put("version", 1)
                        .put("homeWidgets", layout.first)
                        .put("homePages", layout.second)
                        .put("homeLayoutMode", layout.third)
                        .put("overlayConfig", overlay)
                        .put("customization", RiftCustomizationStore.toShareJson())
                        .put("libraryViewMode", repo.libraryViewMode.first().name)
                    zip.putNextEntry(ZipEntry("setup.json"))
                    zip.write(setup.toString(2).toByteArray())
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("README.txt"))
                    zip.write("Rift setup. Theme pack plus home layout, widgets, and overlay tiles.".toByteArray())
                    zip.closeEntry()
                }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun preview(context: Context, source: Uri): RiftSetupPreview? = runCatching {
        val unpacked = unpack(context, source) ?: return null
        val widgets = runCatching { org.json.JSONArray(unpacked.widgetsJson).length() }.getOrDefault(0)
        val tiles = runCatching {
            JSONObject(unpacked.overlayJson).optJSONArray("tiles")?.length() ?: 0
        }.getOrDefault(0)
        RiftSetupPreview(
            themeName = unpacked.themeName,
            widgetCount = widgets,
            overlayTiles = tiles,
            homeLayoutMode = unpacked.layoutMode,
        )
    }.getOrNull()

    suspend fun importConfirmed(context: Context, source: Uri): Boolean {
        val unpacked = unpack(context, source) ?: return false
        val repo = LauncherRepository(context)
        if (unpacked.themeJson != null) {
            val pack = RiftThemePack.fromJson(JSONObject(unpacked.themeJson)).copy(builtIn = false)
            RiftThemeStore.saveRemix(context, pack, asNew = true)
        }
        repo.restoreHomeLayout(unpacked.widgetsJson, unpacked.pagesJson, unpacked.layoutMode)
        if (unpacked.overlayJson.isNotBlank()) {
            CcRepository(context).importJson(unpacked.overlayJson)
        }
        unpacked.customizationJson?.let { RiftCustomizationStore.applyShareJson(context, JSONObject(it)) }
        unpacked.libraryViewMode?.let { name ->
            GamesViewMode.entries.firstOrNull { it.name == name }?.let { repo.setLibraryViewMode(it) }
        }
        return true
    }

    private data class Unpacked(
        val themeJson: String?,
        val themeName: String,
        val widgetsJson: String,
        val pagesJson: String,
        val layoutMode: String,
        val overlayJson: String,
        val customizationJson: String?,
        val libraryViewMode: String?,
    )

    private fun unpack(context: Context, source: Uri): Unpacked? {
        val tmp = File(context.cacheDir, "import.riftsetup")
        context.contentResolver.openInputStream(source)?.use { input ->
            tmp.outputStream().use { input.copyTo(it) }
        } ?: return null
        var themeJson: String? = null
        var setupJson: String? = null
        ZipInputStream(tmp.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == "theme.json" || entry.name.endsWith("/theme.json") ->
                        themeJson = zip.readBytes().toString(Charsets.UTF_8)
                    entry.name == "setup.json" || entry.name.endsWith("/setup.json") ->
                        setupJson = zip.readBytes().toString(Charsets.UTF_8)
                }
            }
        }
        val themeName = themeJson?.let { runCatching { JSONObject(it).optString("name", "Theme") }.getOrNull() } ?: "Current theme"
        if (setupJson == null && themeJson != null) {
            return Unpacked(themeJson, themeName, "[]", "", HomeLayoutMode.SCROLL_DOWN.name, "", null, null)
        }
        val setup = JSONObject(setupJson ?: return null)
        return Unpacked(
            themeJson = themeJson,
            themeName = themeName,
            widgetsJson = setup.optString("homeWidgets", "[]"),
            pagesJson = setup.optString("homePages", ""),
            layoutMode = setup.optString("homeLayoutMode", HomeLayoutMode.SCROLL_DOWN.name),
            overlayJson = setup.optString("overlayConfig", ""),
            customizationJson = setup.optJSONObject("customization")?.toString(),
            libraryViewMode = setup.optString("libraryViewMode").takeIf { it.isNotBlank() },
        )
    }
}
