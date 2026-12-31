package com.overclocked.launcher.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Remote Downloads emulator catalog from the Overclocked hub file.
 *
 * Rift fetches [EMULATOR_CATALOG_URL] the same way it fetches
 * drivers.json: one GET, DataStore cache, last good copy on failure,
 * bundled list if nothing cached. Version checks still come from the
 * live GitHub / Forgejo release checker, using each hub entry's src.
 *
 * The hub file is a dict with `checked` and `emulators`. Unknown
 * fields are ignored, malformed rows are skipped, and missing
 * optional fields never crash Rift. Rift-only details (APK pattern,
 * warnings, caveat, package names, APK pick) come from the bundled
 * overlay keyed by id when the hub does not provide them.
 */
const val EMULATOR_CATALOG_URL = "https://overclockedhq.com/emulators-hub.json"

private val catalogJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
}

data class EmulatorHubFile(
    val checked: String = "",
    val emulators: List<EmulatorHubEntry> = emptyList(),
)

data class EmulatorHubEntry(
    val id: String,
    val name: String,
    val systems: List<String> = emptyList(),
    val platforms: List<String> = emptyList(),
    val status: String = "",
    val hidden: Boolean = false,
    val srcType: String = "",
    val srcHost: String = "",
    val srcRepo: String = "",
    val links: List<String> = emptyList(),
    val notes: String = "",
    /** Hub `logo.src`, usually a site-relative path such as `/emu-logos/eden.svg`. */
    val logoSrc: String = "",
    /** Hub `android.packages`, empty when the site has not published any. */
    val androidPackages: List<String> = emptyList(),
    /** Hub `android.launch`, null when missing or invalid. */
    val androidLaunch: HubLaunchSpec? = null,
)

enum class CatalogSource { REMOTE, CACHE, BUNDLED }

data class ResolvedEmulatorCatalog(
    val entries: List<EmulatorEntry>,
    val source: CatalogSource,
)

private val ID_OK = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")
private val REPO_OK = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
private val HOST_OK = Regex("^[A-Za-z0-9.-]+$")

/** Parse the hub file. Null when the body cannot be used. */
fun parseEmulatorCatalog(raw: String?): EmulatorHubFile? {
    if (raw.isNullOrBlank()) return null
    val root = runCatching { catalogJson.parseToJsonElement(raw) }.getOrNull() as? JsonObject
        ?: return null
    val rows = hubRows(root["emulators"]) ?: return null
    val parsed = rows.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        sanitizeHubEntry(obj)
    }
    if (parsed.isEmpty()) return null
    return EmulatorHubFile(
        checked = root.string("checked"),
        emulators = parsed,
    )
}

private fun hubRows(node: JsonElement?): List<JsonElement>? = when (node) {
    is JsonArray -> node
    is JsonObject -> node.values.toList()
    else -> null
}

internal fun sanitizeHubEntry(obj: JsonObject): EmulatorHubEntry? {
    val id = obj.string("id").trim().lowercase()
    val name = obj.string("name").trim()
    if (!ID_OK.matches(id) || name.isEmpty()) return null
    val src = obj["src"] as? JsonObject
    return EmulatorHubEntry(
        id = id,
        name = name,
        systems = obj.stringList("systems"),
        platforms = obj.stringList("platforms"),
        status = obj.string("status").trim(),
        hidden = obj.bool("hidden"),
        srcType = src?.string("type")?.trim()?.lowercase().orEmpty(),
        srcHost = src?.string("host")?.trim().orEmpty(),
        srcRepo = src?.string("repo")?.trim().orEmpty(),
        links = hubLinks(obj["links"]),
        notes = obj.string("notes").trim(),
        logoSrc = hubLogoSrc(obj["logo"]),
        androidPackages = parseHubAndroid(obj["android"] as? JsonObject).packages,
        androidLaunch = parseHubAndroid(obj["android"] as? JsonObject).launch,
    )
}

private fun hubLinks(node: JsonElement?): List<String> {
    val items = when (node) {
        is JsonArray -> node
        else -> return emptyList()
    }
    return items.mapNotNull { item ->
        val url = when (item) {
            is JsonPrimitive -> item.contentOrNull
            is JsonObject -> item.string("url")
            else -> null
        }?.trim().orEmpty()
        url.takeIf { it.startsWith("https://") }
    }
}

internal fun hostFromUrl(url: String): String {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://")) return ""
    return trimmed.removePrefix("https://").substringBefore('/').substringBefore(':')
}

fun hubEntryVisibleOnAndroid(entry: EmulatorHubEntry): Boolean {
    if (entry.hidden) return false
    val status = entry.status.lowercase()
    if (status == "hidden" || status == "discontinued" || "discontinued" in status) return false
    return entry.platforms.any { it.equals("Android", ignoreCase = true) }
}

/**
 * Map hub rows onto Rift emulator rows. Bundled overlay supplies
 * APK pick, pattern, warnings, caveat, logos, and package names.
 * A hub entry with no overlay still shows, using the hub name,
 * notes, and links.
 */
fun materializeCatalog(
    remote: List<EmulatorHubEntry>,
    bundled: List<EmulatorEntry>,
): List<EmulatorEntry> {
    val overlay = bundled.associateBy { it.id }
    return remote.mapIndexedNotNull { index, hub ->
        if (!hubEntryVisibleOnAndroid(hub)) return@mapIndexedNotNull null
        val base = overlay[hub.id]
        val githubRepo = when {
            hub.srcType == "github" && REPO_OK.matches(hub.srcRepo) -> hub.srcRepo
            hub.srcType.isBlank() -> base?.githubRepo
            else -> null
        }
        val forgejoRepo = when {
            hub.srcType == "forgejo" && REPO_OK.matches(hub.srcRepo) -> hub.srcRepo
            hub.srcType.isBlank() -> base?.forgejoRepo
            else -> null
        }
        val forgejoHost = when {
            forgejoRepo == null -> null
            hub.srcHost.isNotBlank() && HOST_OK.matches(hub.srcHost) -> hub.srcHost
            else -> hostFromUrl(hub.links.firstOrNull().orEmpty()).ifBlank { base?.forgejoHost }
        }
        val fallback = hub.links.firstOrNull()
            ?: base?.fallbackUrl
            ?: defaultReleaseUrl(githubRepo, forgejoRepo, forgejoHost)
            ?: return@mapIndexedNotNull null
        val notes = sanitizeUiCopy(hub.notes)
        val mapped = EmulatorPackages.packagesFor(hub.id, hub.androidPackages)
        val primary = mapped.firstOrNull() ?: base?.packageName
        val alternate = mapped.getOrNull(1) ?: base?.altPackageName
        EmulatorEntry(
            id = hub.id,
            name = hub.name.ifBlank { base?.name ?: hub.id },
            systems = hub.systems.joinToString(" & ").ifBlank { base?.systems.orEmpty() },
            githubRepo = githubRepo,
            apkPick = base?.apkPick ?: ApkPick.SINGLE,
            fallbackUrl = fallback,
            pcOnly = false,
            note = notes.ifBlank { base?.note },
            logoRes = base?.logoRes,
            logoUrl = resolveEmulatorLogoUrl(hub.logoSrc),
            packageName = primary,
            altPackageName = alternate?.takeIf { it != primary },
            packages = mapped.ifEmpty { listOfNotNull(base?.packageName, base?.altPackageName) },
            androidLaunch = hub.androidLaunch,
            forgejoRepo = forgejoRepo,
            forgejoHost = forgejoHost,
            apkPattern = base?.apkPattern,
            requirements = base?.requirements,
            warning = base?.warning,
            caveat = base?.caveat,
            description = notes.ifBlank { base?.description },
            order = (index + 1) * 10,
            hidden = false,
            includePrerelease = base?.includePrerelease == true,
        )
    }
}

private fun defaultReleaseUrl(
    githubRepo: String?,
    forgejoRepo: String?,
    forgejoHost: String?,
): String? = when {
    githubRepo != null -> "https://github.com/$githubRepo/releases"
    forgejoRepo != null && !forgejoHost.isNullOrBlank() ->
        "https://$forgejoHost/$forgejoRepo/releases"
    else -> null
}

internal fun sanitizeUiCopy(text: String): String =
    text.replace('\u2014', ',').replace('\u2013', '-').replace(" ,", ",").trim()

fun visibleCatalogEntries(entries: List<EmulatorEntry>): List<EmulatorEntry> =
    entries.filter { !it.hidden }

/**
 * Remote body, then last cached copy, then the bundled list.
 * [remoteRaw] is the just-fetched body (null when the GET failed).
 */
fun resolveEmulatorCatalog(
    remoteRaw: String?,
    cachedRaw: String?,
    bundled: List<EmulatorEntry>,
): ResolvedEmulatorCatalog {
    parseEmulatorCatalog(remoteRaw)?.let { file ->
        val entries = materializeCatalog(file.emulators, bundled)
        if (entries.isNotEmpty()) {
            return ResolvedEmulatorCatalog(entries = entries, source = CatalogSource.REMOTE)
        }
    }
    parseEmulatorCatalog(cachedRaw)?.let { file ->
        val entries = materializeCatalog(file.emulators, bundled)
        if (entries.isNotEmpty()) {
            return ResolvedEmulatorCatalog(entries = entries, source = CatalogSource.CACHE)
        }
    }
    return ResolvedEmulatorCatalog(entries = bundled, source = CatalogSource.BUNDLED)
}

/**
 * Match a release APK name against a catalog pattern.
 * `*` is a glob, `<version>` is a dotted version token that cannot
 * swallow a trailing -ludashi / -pubg suffix.
 */
fun apkPatternMatches(pattern: String, assetName: String): Boolean {
    val trimmed = pattern.trim()
    if (trimmed.isEmpty()) return false
    val regex = buildString {
        append('^')
        var i = 0
        while (i < trimmed.length) {
            when {
                trimmed.startsWith("<version>", i, ignoreCase = true) -> {
                    append("[0-9]+(?:[._][0-9A-Za-z]+)*")
                    i += "<version>".length
                }
                trimmed[i] == '*' -> {
                    append(".*")
                    i++
                }
                trimmed[i] == '?' -> {
                    append('.')
                    i++
                }
                else -> {
                    append(Regex.escape(trimmed[i].toString()))
                    i++
                }
            }
        }
        append('$')
    }
    return Regex(regex, RegexOption.IGNORE_CASE).matches(assetName.trim())
}

fun EmulatorEntry.releasesApiUrl(latestOnly: Boolean): String? {
    val github = githubRepo
    if (github != null) {
        return if (latestOnly && !includePrerelease) {
            "https://api.github.com/repos/$github/releases/latest"
        } else {
            "https://api.github.com/repos/$github/releases?per_page=10"
        }
    }
    val forgejo = forgejoRepo ?: return null
    val host = forgejoHost?.ifBlank { null } ?: return null
    return if (latestOnly && !includePrerelease) {
        "https://$host/api/v1/repos/$forgejo/releases/latest"
    } else {
        "https://$host/api/v1/repos/$forgejo/releases?limit=10"
    }
}

internal fun pickCatalogRelease(
    releases: List<DownloadsHub.GhRelease>,
    includePrerelease: Boolean,
): DownloadsHub.GhRelease? {
    val usable = releases.filter { !it.draft && it.tag_name.isNotBlank() }
    usable.firstOrNull { !it.prerelease }?.let { return it }
    return if (includePrerelease) usable.firstOrNull() else null
}

private fun JsonObject.string(key: String): String =
    (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun JsonObject.bool(key: String): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull == true

private fun JsonObject.stringList(key: String): List<String> = when (val node = this[key]) {
    is JsonArray -> node.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
        .filter { it.isNotEmpty() }
    is JsonPrimitive -> listOfNotNull(node.contentOrNull?.trim()?.takeIf { it.isNotEmpty() })
    else -> emptyList()
}
