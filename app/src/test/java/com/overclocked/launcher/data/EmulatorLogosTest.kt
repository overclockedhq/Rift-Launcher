package com.overclocked.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EmulatorLogosTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun siteRelativeLogoResolvesAgainstHubOrigin() {
        assertEquals(
            "https://overclockedhq.com/emu-logos/eden.svg",
            resolveEmulatorLogoUrl("/emu-logos/eden.svg"),
        )
        assertEquals(
            "https://overclockedhq.com/emu-logos/winlator.png",
            resolveEmulatorLogoUrl("emu-logos/winlator.png"),
        )
        assertEquals(
            "https://overclockedhq.com/emu-logos/eden.svg",
            resolveEmulatorLogoUrl("/emu-logos/eden.svg", "https://overclockedhq.com/"),
        )
    }

    @Test
    fun absoluteHttpsLogoIsKeptAndUnsafeSrcIsRejected() {
        assertEquals(
            "https://malibridge.com/icons/apple-touch-icon.png",
            resolveEmulatorLogoUrl("https://malibridge.com/icons/apple-touch-icon.png"),
        )
        assertNull(resolveEmulatorLogoUrl(null))
        assertNull(resolveEmulatorLogoUrl("  "))
        assertNull(resolveEmulatorLogoUrl("http://overclockedhq.com/emu-logos/eden.svg"))
        assertNull(resolveEmulatorLogoUrl("//overclockedhq.com/emu-logos/eden.svg"))
        assertNull(resolveEmulatorLogoUrl("/emu-logos/../secret.png"))
        assertNull(resolveEmulatorLogoUrl("javascript:alert(1)"))
    }

    @Test
    fun fallbackPrefersHubThenBundledThenLetter() {
        assertEquals(EmulatorLogoFallback.HUB, emulatorLogoFallback(hubAvailable = true, bundledAvailable = true))
        assertEquals(EmulatorLogoFallback.HUB, emulatorLogoFallback(hubAvailable = true, bundledAvailable = false))
        assertEquals(EmulatorLogoFallback.BUNDLED, emulatorLogoFallback(hubAvailable = false, bundledAvailable = true))
        assertEquals(EmulatorLogoFallback.LETTER, emulatorLogoFallback(hubAvailable = false, bundledAvailable = false))
    }

    @Test
    fun hubCatalogCarriesResolvedLogoUrls() {
        val raw = """
            {
              "checked": "2026-12-31",
              "emulators": [
                {
                  "id": "eden",
                  "name": "Eden",
                  "platforms": ["Android"],
                  "status": "active",
                  "logo": { "src": "/emu-logos/eden.svg", "from": "https://git.eden-emu.dev/eden-emu/eden" },
                  "links": [{"url": "https://eden-emu.dev/"}]
                },
                {
                  "id": "winlator",
                  "name": "Winlator",
                  "platforms": ["Android"],
                  "status": "active",
                  "logo": { "src": "/emu-logos/winlator.png" },
                  "links": [{"url": "https://github.com/brunodev85/winlator/releases"}]
                },
                {
                  "id": "gamehub",
                  "name": "GameHub",
                  "platforms": ["Android"],
                  "status": "active",
                  "links": [{"url": "https://gamehub.xiaoji.com/"}]
                }
              ]
            }
        """.trimIndent()
        val file = parseEmulatorCatalog(raw)
        assertNotNull(file)
        assertEquals("/emu-logos/eden.svg", file!!.emulators.first { it.id == "eden" }.logoSrc)
        assertEquals("", file.emulators.first { it.id == "gamehub" }.logoSrc)

        val bundled = listOf(
            EmulatorEntry(
                id = "eden", name = "Eden", systems = "Switch",
                githubRepo = null, apkPick = ApkPick.STANDARD,
                fallbackUrl = "https://eden-emu.dev/", pcOnly = false,
                logoRes = 42,
            ),
            EmulatorEntry(
                id = "gamehub", name = "GameHub", systems = "PC",
                githubRepo = null, apkPick = ApkPick.SINGLE,
                fallbackUrl = "https://gamehub.xiaoji.com/", pcOnly = false,
                logoRes = 7,
            ),
        )
        val rows = materializeCatalog(file.emulators, bundled)
        val eden = rows.first { it.id == "eden" }
        assertEquals("https://overclockedhq.com/emu-logos/eden.svg", eden.logoUrl)
        assertEquals(42, eden.logoRes)
        val winlator = rows.first { it.id == "winlator" }
        assertEquals("https://overclockedhq.com/emu-logos/winlator.png", winlator.logoUrl)
        assertNull(winlator.logoRes)
        val gamehub = rows.first { it.id == "gamehub" }
        assertNull(gamehub.logoUrl)
        assertEquals(7, gamehub.logoRes)
        assertEquals(
            EmulatorLogoFallback.BUNDLED,
            emulatorLogoFallback(hubAvailable = false, bundledAvailable = gamehub.logoRes != null),
        )
    }

    @Test
    fun failedLogoWriteKeepsLastGoodFile() {
        val store = EmulatorLogoStore(tmp.newFolder("emulator-logos"))
        val first = byteArrayOf(1, 2, 3, 4)
        assertTrue(store.write("eden", "https://overclockedhq.com/emu-logos/eden.svg", first, 10L))
        val cached = store.lastGoodFile("eden")
        assertNotNull(cached)
        assertEquals(first.toList(), cached!!.readBytes().toList())
        assertEquals("https://overclockedhq.com/emu-logos/eden.svg", store.readMeta("eden")!!.url)

        assertFalse(store.write("eden", "https://overclockedhq.com/emu-logos/eden.svg", ByteArray(0), 20L))
        assertEquals(first.toList(), store.lastGoodFile("eden")!!.readBytes().toList())
        assertEquals(10L, store.readMeta("eden")!!.fetchedAt)

        val second = byteArrayOf(9, 8, 7)
        assertTrue(store.write("eden", "https://overclockedhq.com/emu-logos/eden-v2.svg", second, 30L))
        assertEquals(second.toList(), store.lastGoodFile("eden")!!.readBytes().toList())
        assertTrue(store.isFresh("eden", "https://overclockedhq.com/emu-logos/eden-v2.svg", 30L, staleMs = 100L))
        assertFalse(store.isFresh("eden", "https://overclockedhq.com/emu-logos/eden.svg", 30L, staleMs = 100L))
    }
}
