package com.overclocked.launcher.data

/**
 * Tiny INI / cfg / TOML readers for emulator configs. Only known keys
 * are kept; paths, tokens, and unknown sections are ignored.
 */
object CompatIni {
    fun parseIni(text: String): Map<String, Map<String, String>> {
        val out = linkedMapOf<String, MutableMap<String, String>>()
        var section = ""
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length - 1).trim()
                out.getOrPut(section) { linkedMapOf() }
                continue
            }
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim().removeSuffix("\\default")
            if (key.endsWith("\\default") || key.contains("\\default")) continue
            val value = line.substring(eq + 1).trim().trim('"')
            out.getOrPut(section) { linkedMapOf() }[key] = value
        }
        return out
    }

    fun parseCfg(text: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim()
            val value = line.substring(eq + 1).trim().trim('"')
            out[key] = value
        }
        return out
    }

    fun parseToml(text: String): Map<String, Map<String, String>> = parseIni(text)

    fun get(ini: Map<String, Map<String, String>>, section: String, key: String): String? =
        ini[section]?.get(key)?.takeIf { it.isNotBlank() }

    fun overlay(
        global: Map<String, Map<String, String>>,
        perGame: Map<String, Map<String, String>>?,
    ): Map<String, Map<String, String>> {
        if (perGame.isNullOrEmpty()) return global
        val out = global.mapValues { it.value.toMutableMap() }.toMutableMap()
        for ((section, values) in perGame) {
            val dest = out.getOrPut(section) { mutableMapOf() }
            dest.putAll(values)
        }
        return out
    }

    fun fileName(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val cleaned = path.trim().trim('\'', '"').substringAfterLast('/').substringAfterLast('\\')
        return cleaned.takeIf { it.isNotBlank() && !it.contains("..") }
    }
}
