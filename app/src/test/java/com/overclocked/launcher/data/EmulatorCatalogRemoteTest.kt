package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmulatorCatalogRemoteTest {

    private val bundled = listOf(
        EmulatorEntry(
            id = "eden", name = "Eden", systems = "Switch",
            githubRepo = null, apkPick = ApkPick.STANDARD,
            fallbackUrl = "https://eden-emu.dev/", pcOnly = false,
            forgejoRepo = "eden-emu/eden", forgejoHost = "git.eden-emu.dev",
        ),
        EmulatorEntry(
            id = "machlator", name = "Machlator", systems = "Mac games",
            githubRepo = "K1rAQu/Machlator", apkPick = ApkPick.PLAIN,
            fallbackUrl = "https://github.com/K1rAQu/Machlator/releases",
            pcOnly = false,
            apkPattern = "Machlator-<version>.apk",
            caveat = "You need your own Mac copy of each game; Machlator contains no game files.",
            includePrerelease = true,
        ),
        EmulatorEntry(
            id = "banana-native", name = "Banana Native", systems = "Switch",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://git.eden-emu.dev/Wick3dPhant0m/BananaNative/releases",
            pcOnly = false,
            forgejoRepo = "Wick3dPhant0m/BananaNative",
            forgejoHost = "git.eden-emu.dev",
            warning = "0.4.0 Preview uses a new signing key and installs alongside the old app.",
            includePrerelease = true,
        ),
        EmulatorEntry(
            id = "azahar", name = "Azahar", systems = "Nintendo 3DS",
            githubRepo = "azahar-emu/azahar", apkPick = ApkPick.VANILLA,
            fallbackUrl = "https://github.com/azahar-emu/azahar/releases",
            pcOnly = false,
        ),
    )

    private fun uploadedHub(): String {
        val fromClasspath = javaClass.classLoader?.getResourceAsStream("emulators-hub.json")
            ?.bufferedReader()?.use { it.readText() }
        if (!fromClasspath.isNullOrBlank()) return fromClasspath
        val uploaded = java.io.File(
            "/home/ubuntu/.cursor/projects/agent-repos-Rift-Launcher/uploads/emulators-hub_477b.json",
        )
        return uploaded.readText()
    }

    @Test
    fun uploadedHubFileParsesLeniently() {
        val file = parseEmulatorCatalog(uploadedHub())
        assertNotNull(file)
        assertEquals("2026-12-31", file!!.checked)
        assertTrue(file.emulators.size >= 40)
        val banana = file.emulators.first { it.id == "banana-native" }
        assertEquals("forgejo", banana.srcType)
        assertEquals("git.eden-emu.dev", banana.srcHost)
        assertEquals("Wick3dPhant0m/BananaNative", banana.srcRepo)
        val peanuts = file.emulators.first { it.id == "peanuts-native" }
        assertEquals("git.peanuts-native.dev", peanuts.srcHost)
        val xbased = file.emulators.first { it.id == "xbased" }
        assertTrue(xbased.links.any { it.contains("/releases/latest") })
        val machlator = file.emulators.first { it.id == "machlator" }
        assertEquals("K1rAQu/Machlator", machlator.srcRepo)
    }

    @Test
    fun hubMapsAndroidRowsAndKeepsOverlayDetails() {
        val resolved = resolveEmulatorCatalog(uploadedHub(), cachedRaw = null, bundled = bundled)
        assertEquals(CatalogSource.REMOTE, resolved.source)
        val visible = visibleCatalogEntries(resolved.entries)
        val ids = visible.map { it.id }
        listOf(
            "machlator", "banana-native", "asterwake", "peanuts-native",
            "xbased", "malibridge", "eden-duo", "watermelonds",
        ).forEach { assertTrue("$it missing", it in ids) }
        assertFalse("cemu" in ids)
        assertFalse("xemu" in ids)
        assertFalse("sudachi" in ids)
        assertFalse("aethersx2" in ids)
        assertFalse("ryubing" in ids)

        val eden = visible.first { it.id == "eden" }
        assertEquals("eden-emu/eden", eden.forgejoRepo)
        assertEquals("git.eden-emu.dev", eden.forgejoHost)
        assertEquals(ApkPick.STANDARD, eden.apkPick)
        assertEquals("https://overclockedhq.com/emu-logos/eden.svg", eden.logoUrl)

        val machlator = visible.first { it.id == "machlator" }
        assertEquals("Machlator-<version>.apk", machlator.apkPattern)
        assertEquals(ApkPick.PLAIN, machlator.apkPick)
        assertTrue(machlator.includePrerelease)

        val banana = visible.first { it.id == "banana-native" }
        assertEquals("git.eden-emu.dev", banana.forgejoHost)
        assertTrue(banana.warning!!.contains("signing key"))

        val lemon = visible.first { it.id == "lemon" }
        assertEquals("Lemon", lemon.name)
        assertEquals("git.lemon-emu.org", lemon.forgejoHost)
        assertNull(lemon.apkPattern)
        assertTrue(lemon.fallbackUrl.startsWith("https://"))
        assertTrue(lemon.note!!.isNotBlank())
        visible.forEach { entry ->
            listOfNotNull(entry.note, entry.description, entry.warning, entry.caveat).forEach { text ->
                assertFalse(text.contains('\u2014'))
            }
        }
    }

    @Test
    fun badRemoteFallsBackToCacheThenBundled() {
        val hub = uploadedHub()
        val cached = resolveEmulatorCatalog("{not json", hub, bundled)
        assertEquals(CatalogSource.CACHE, cached.source)
        assertTrue(cached.entries.any { it.id == "machlator" })

        val bundledOnly = resolveEmulatorCatalog("[]", "{also bad", bundled)
        assertEquals(CatalogSource.BUNDLED, bundledOnly.source)
        assertEquals(listOf("eden", "machlator", "banana-native", "azahar"), bundledOnly.entries.map { it.id })
    }

    @Test
    fun malformedRowsAreSkippedAndEmptyFilesRejected() {
        val mixed = """
            {
              "checked": "2026-12-31",
              "emulators": [
                {"id": "", "name": "Nope", "platforms": ["Android"], "status": "active"},
                {"name": "No id", "platforms": ["Android"]},
                {
                  "id": "ok-row",
                  "name": "Ok Row",
                  "systems": "PSP",
                  "platforms": ["Android"],
                  "status": "active",
                  "notes": "A link-out row.",
                  "links": [{"url": "https://example.com/ok"}]
                },
                {
                  "id": "pc-only",
                  "name": "PC Only",
                  "platforms": ["Windows"],
                  "status": "active",
                  "links": [{"url": "https://example.com/pc"}]
                },
                {
                  "id": "gone",
                  "name": "Gone",
                  "platforms": ["Android"],
                  "status": "discontinued",
                  "links": [{"url": "https://example.com/gone"}]
                },
                "not-an-object"
              ]
            }
        """.trimIndent()
        val file = parseEmulatorCatalog(mixed)
        assertNotNull(file)
        assertEquals(listOf("ok-row", "pc-only", "gone"), file!!.emulators.map { it.id })
        val visible = materializeCatalog(file.emulators, bundled)
        assertEquals(listOf("ok-row"), visible.map { it.id })
        assertEquals("https://example.com/ok", visible.first().fallbackUrl)

        assertNull(parseEmulatorCatalog("""{"checked":"x","emulators":[]}"""))
        assertNull(parseEmulatorCatalog("not-json"))
        assertNull(parseEmulatorCatalog(""))
        assertNull(parseEmulatorCatalog("""{"schemaVersion":1}"""))
    }

    @Test
    fun machlatorPatternRejectsLudashiAndPubg() {
        assertTrue(apkPatternMatches("Machlator-<version>.apk", "Machlator-0.6.72.apk"))
        assertFalse(apkPatternMatches("Machlator-<version>.apk", "Machlator-0.6.72-ludashi.apk"))
        assertFalse(apkPatternMatches("Machlator-<version>.apk", "Machlator-0.6.72-pubg.apk"))
        assertTrue(apkPatternMatches("DroidDeck-MaliBridge-v<version>.apk", "DroidDeck-MaliBridge-v0.5.9.1.apk"))
        assertFalse(apkPatternMatches("DroidDeck-MaliBridge-v<version>.apk", "DroidDeck-MaliBridge-0.5.9.1.apk"))
        assertTrue(apkPatternMatches("xbased-*-android-arm64.apk", "xbased-1.4.13-android-arm64.apk"))
        assertTrue(apkPatternMatches("EdenDuo-*.apk", "EdenDuo-1.4.2.apk"))
    }

    @Test
    fun forgejoReleaseUrlsUseHostAndListEndpoint() {
        val banana = EmulatorEntry(
            id = "banana-native", name = "Banana Native", systems = "Switch",
            githubRepo = null, apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://git.eden-emu.dev/Wick3dPhant0m/BananaNative/releases",
            pcOnly = false,
            forgejoRepo = "Wick3dPhant0m/BananaNative",
            forgejoHost = "git.eden-emu.dev",
            includePrerelease = true,
        )
        assertEquals(
            "https://git.eden-emu.dev/api/v1/repos/Wick3dPhant0m/BananaNative/releases?limit=10",
            banana.releasesApiUrl(latestOnly = false),
        )
        val peanuts = banana.copy(
            id = "peanuts-native",
            forgejoRepo = "igawa6/peanuts-native",
            forgejoHost = "git.peanuts-native.dev",
        )
        assertEquals(
            "https://git.peanuts-native.dev/api/v1/repos/igawa6/peanuts-native/releases?limit=10",
            peanuts.releasesApiUrl(latestOnly = false),
        )
        val xbased = EmulatorEntry(
            id = "xbased", name = "xbased", systems = "Xbox",
            githubRepo = "crazyriddler/xbased", apkPick = ApkPick.SINGLE,
            fallbackUrl = "https://github.com/crazyriddler/xbased/releases/latest",
            pcOnly = false,
        )
        assertEquals(
            "https://api.github.com/repos/crazyriddler/xbased/releases/latest",
            xbased.releasesApiUrl(latestOnly = true),
        )
    }

    @Test
    fun bundledCatalogKeepsNewOfficialRowsAndSkipsHeldProjects() {
        val ids = EmulatorCatalog.bundled.map { it.id }
        listOf(
            "machlator", "banana-native", "asterwake", "peanuts-native",
            "xbased", "malibridge", "eden-duo", "watermelonds",
        ).forEach { assertTrue(it in ids) }
        listOf("watermelon-u", "fractal", "pocketnt", "azaharplus", "proto-re").forEach {
            assertFalse(it in ids)
        }
        val machlator = EmulatorCatalog.bundled.first { it.id == "machlator" }
        assertEquals("Machlator-<version>.apk", machlator.apkPattern)
        val xbased = EmulatorCatalog.bundled.first { it.id == "xbased" }
        assertEquals("https://github.com/crazyriddler/xbased/releases/latest", xbased.fallbackUrl)
        val mali = EmulatorCatalog.bundled.first { it.id == "malibridge" }
        assertEquals("DroidDeck-MaliBridge-v<version>.apk", mali.apkPattern)
        val banana = EmulatorCatalog.bundled.first { it.id == "banana-native" }
        assertTrue(banana.warning!!.contains("signing key"))
        val peanuts = EmulatorCatalog.bundled.first { it.id == "peanuts-native" }
        assertTrue(peanuts.warning!!.contains("Install updates over the app"))
    }
}
