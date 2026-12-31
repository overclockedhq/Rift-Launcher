package com.overclocked.launcher.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Optional hub `android` block. Unknown or malformed values are dropped
 * so a bad site file cannot crash Rift.
 */
data class HubAndroidFields(
    val packages: List<String> = emptyList(),
    val launch: HubLaunchSpec? = null,
)

data class HubLaunchSpec(
    val component: String? = null,
    val action: String = "android.intent.action.VIEW",
    val data: String = "none",
    val mime: String? = null,
    val extras: Map<String, String> = emptyMap(),
    val flags: List<String> = emptyList(),
    val systems: Map<String, HubLaunchSpec> = emptyMap(),
) {
    fun forSystem(systemLabel: String): HubLaunchSpec =
        systems.entries.firstOrNull { it.key.equals(systemLabel, ignoreCase = true) }?.value
            ?: this
}

private val PACKAGE_OK = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
private val ACTION_OK = Regex("^[A-Za-z][A-Za-z0-9._]{0,120}$")
private val EXTRA_KEY_OK = Regex("^[A-Za-z][A-Za-z0-9._]{0,80}$")
private val COMPONENT_OK = Regex("^[A-Za-z][A-Za-z0-9._]*$")
private val DATA_KINDS = setOf("none", "content", "file", "path")
private val FLAG_OK = setOf("grant_read", "new_task", "clear_task", "clear_top")
private val EXTRA_VALUES = setOf("path", "content", "file", "rom_name", "title")

fun parseHubAndroid(node: JsonObject?): HubAndroidFields {
    if (node == null) return HubAndroidFields()
    val packages = when (val raw = node["packages"]) {
        is JsonArray -> raw.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            .filter { PACKAGE_OK.matches(it) }
            .distinct()
        is JsonPrimitive -> listOfNotNull(raw.contentOrNull?.trim()?.takeIf { PACKAGE_OK.matches(it) })
        else -> emptyList()
    }
    val launch = parseHubLaunch(node["launch"] as? JsonObject, allowSystems = true)
    return HubAndroidFields(packages = packages, launch = launch)
}

internal fun parseHubLaunch(obj: JsonObject?, allowSystems: Boolean): HubLaunchSpec? {
    if (obj == null) return null
    val action = obj.stringField("action").ifBlank { "android.intent.action.VIEW" }
    if (!ACTION_OK.matches(action)) return null
    val component = obj.stringField("component").ifBlank { null }
        ?.takeIf { COMPONENT_OK.matches(it) }
    val data = obj.stringField("data").ifBlank { "none" }.lowercase()
    if (data !in DATA_KINDS) return null
    val mime = obj.stringField("mime").ifBlank { null }?.takeIf { it.length <= 80 && '/' in it }
    val extras = parseExtras(obj["extras"] as? JsonObject)
    val flags = when (val raw = obj["flags"]) {
        is JsonArray -> raw.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase() }
            .filter { it in FLAG_OK }
            .distinct()
        else -> emptyList()
    }
    val systems = if (!allowSystems) {
        emptyMap()
    } else {
        val sys = obj["systems"] as? JsonObject ?: return HubLaunchSpec(
            component, action, data, mime, extras, flags, emptyMap(),
        )
        sys.mapNotNull { (key, value) ->
            val label = key.trim()
            if (label.isEmpty() || label.length > 40) return@mapNotNull null
            val nested = parseHubLaunch(value as? JsonObject, allowSystems = false) ?: return@mapNotNull null
            label to nested
        }.toMap()
    }
    return HubLaunchSpec(component, action, data, mime, extras, flags, systems)
}

private fun parseExtras(obj: JsonObject?): Map<String, String> {
    if (obj == null) return emptyMap()
    return obj.mapNotNull { (key, value) ->
        val k = key.trim()
        val v = (value as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase().orEmpty()
        if (!EXTRA_KEY_OK.matches(k) || v !in EXTRA_VALUES) null else k to v
    }.toMap()
}

private fun JsonObject.stringField(key: String): String =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

/**
 * Turn a validated hub launch spec into the same [EmulatorLaunch.LaunchSpec]
 * list the built-in table produces. Empty when the ROM cannot be mapped.
 */
fun buildHubLaunchSpecs(
    spec: HubLaunchSpec,
    pkg: String,
    romUri: String?,
    romName: String,
    system: GameSystem,
): List<EmulatorLaunch.LaunchSpec> {
    val resolved = spec.forSystem(system.label)
    val content = romUri?.takeIf { it.startsWith("content://") }
    val path = romUri?.let { EmulatorLaunch.safToPath(it) }
    val fileUri = path?.let { "file://$it" }
    val data = when (resolved.data) {
        "content" -> content ?: return emptyList()
        "file" -> fileUri ?: return emptyList()
        "path" -> path ?: return emptyList()
        else -> null
    }
    val extras = resolved.extras.mapNotNull { (key, kind) ->
        val value = when (kind) {
            "path" -> path
            "content" -> content
            "file" -> fileUri
            "rom_name" -> romName.ifBlank { null }
            "title" -> romName.ifBlank { null }
            else -> null
        } ?: return@mapNotNull null
        key to value
    }.toMap()
    if (resolved.data != "none" && data == null) return emptyList()
    if (resolved.extras.isNotEmpty() && extras.size != resolved.extras.size) return emptyList()
    val className = resolved.component?.let { component ->
        when {
            component.startsWith(".") -> pkg + component
            '.' in component -> component
            else -> "$pkg.$component"
        }
    }
    return listOf(
        EmulatorLaunch.LaunchSpec(
            packageName = pkg,
            className = className,
            action = resolved.action,
            data = data,
            mime = resolved.mime,
            extras = extras,
            clearTask = "clear_task" in resolved.flags || resolved.flags.isEmpty(),
            clearTop = "clear_top" in resolved.flags,
            grantUri = if (data?.startsWith("content://") == true || extras.values.any { it.startsWith("content://") }) {
                content
            } else {
                null
            },
        ),
    )
}
