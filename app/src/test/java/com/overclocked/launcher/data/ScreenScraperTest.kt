package com.overclocked.launcher.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for ScreenScraper API v2 parsing, ranking, rating, system IDs, and test classification. */
class ScreenScraperTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun parsesTopLevelHeaderAndJeuxSearchResponse() {
        val payload = """
            {
              "header": {
                "APIversion": "2.0",
                "success": "true",
                "error": ""
              },
              "response": {
                "jeux": [
                  {
                    "id": "100",
                    "noms": [
                      { "region": "jp", "text": "Super Mario 64 Shindou" },
                      { "region": "us", "text": "Super Mario 64 DS" }
                    ],
                    "synopsis": [
                      { "langue": "en", "text": "DS remake" }
                    ]
                  },
                  {
                    "id": "42",
                    "noms": [
                      { "region": "jp", "text": "スーパーマリオ64" },
                      { "region": "us", "text": "Super Mario 64" }
                    ],
                    "synopsis": [
                      { "langue": "fr", "text": "Description FR" },
                      { "langue": "en", "text": "Jump into paintings to collect Power Stars." }
                    ],
                    "dates": [
                      { "region": "jp", "text": "1996-06-23" },
                      { "region": "us", "text": "1996-09-29" }
                    ],
                    "developpeur": { "id": "1", "text": "Nintendo EAD" },
                    "editeur": { "id": "1", "text": "Nintendo" },
                    "genres": [
                      { "noms": [{ "langue": "en", "text": "Platform" }] }
                    ],
                    "joueurs": { "text": "1" },
                    "note": { "text": "18" },
                    "medias": [
                      { "type": "ss", "region": "jp", "url": "https://ss.example/ss-jp.jpg" },
                      { "type": "ss", "region": "us", "url": "https://ss.example/ss-us.jpg" },
                      { "type": "fanart", "url": "https://ss.example/fanart.jpg" },
                      { "type": "video", "url": "https://ss.example/video.mp4" },
                      { "type": "video-normalized", "url": "https://ss.example/video-norm.mp4" },
                      { "type": "manuel", "region": "us", "url": "https://ss.example/manual.pdf" },
                      { "type": "box-2D-side", "region": "us", "url": "https://ss.example/spine-us.png" }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val md = MetadataAggregator.ScreenScraper.parseMetadataFromResponse("Super Mario 64", payload)
        assertNotNull(md)
        md!!
        assertEquals("Jump into paintings to collect Power Stars.", md.description)
        assertEquals("1996-09-29", md.releaseDate)
        assertEquals(1996, md.releaseYear)
        assertEquals("Nintendo EAD", md.developer)
        assertEquals("Nintendo", md.publisher)
        assertEquals(listOf("Platform"), md.genres)
        assertEquals("1", md.players)
        assertEquals(9.0, md.rating!!, 0.001)
        assertEquals("ScreenScraper", md.ratingSource)
        assertEquals(listOf("https://ss.example/ss-us.jpg", "https://ss.example/ss-jp.jpg"), md.screenshots)
        assertEquals("https://ss.example/fanart.jpg", md.fanArtUrl)
        assertEquals("https://ss.example/video-norm.mp4", md.videoUrl)
        assertEquals("https://ss.example/manual.pdf", md.manualUrl)
        assertEquals("https://ss.example/spine-us.png", md.spineUrl)
    }

    @Test fun returnsNullWhenTopLevelHeaderFailed() {
        val payload = """
            {
              "header": { "success": "false", "error": "Erreur : Jeu non trouvée !" },
              "response": {}
            }
        """.trimIndent()
        assertNull(MetadataAggregator.ScreenScraper.parseMetadataFromResponse("Missing", payload))
    }

    @Test fun ratingOutOf20HandlesPlainAndSlashFormats() {
        assertEquals(8.0, MetadataAggregator.ratingOutOf20("16")!!, 0.001)
        assertEquals(8.0, MetadataAggregator.ratingOutOf20("16/20")!!, 0.001)
        assertEquals(8.75, MetadataAggregator.ratingOutOf20("17.5")!!, 0.001)
        assertNull(MetadataAggregator.ratingOutOf20("0"))
        assertNull(MetadataAggregator.ratingOutOf20("25"))
        assertNull(MetadataAggregator.ratingOutOf20(null))
    }

    @Test fun systemIdsIncludeSwitchAndModernHandhelds() {
        assertEquals(225, MetadataAggregator.ScreenScraper.systemId(GameSystem.SWITCH))
        assertEquals(15, MetadataAggregator.ScreenScraper.systemId(GameSystem.DS))
        assertEquals(17, MetadataAggregator.ScreenScraper.systemId(GameSystem.N3DS))
        assertEquals(18, MetadataAggregator.ScreenScraper.systemId(GameSystem.WIIU))
        assertEquals(22, MetadataAggregator.ScreenScraper.systemId(GameSystem.SATURN))
        assertEquals(75, MetadataAggregator.ScreenScraper.systemId(GameSystem.ARCADE))
        assertEquals(142, MetadataAggregator.ScreenScraper.systemId(GameSystem.NEOGEO))
    }

    @Test fun testResponseClassificationHandlesHeaderAndHttpErrors() {
        val okJson = """{"header":{"success":"true","error":""},"response":{"serveurs":{"closefornomember":"0"}}}"""
        val closedJson = """{"header":{"success":"true","error":""},"response":{"serveurs":{"closefornomember":"1"}}}"""
        val badLoginJson = """{"header":{"success":"false","error":"Erreur de login"},"response":{}}"""

        assertEquals(
            MetadataAggregator.ScreenScraper.Check.VALID,
            MetadataAggregator.ScreenScraper.classifyTestResponse(200, okJson, hasUserLogin = false)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.BUSY_OR_LIMIT,
            MetadataAggregator.ScreenScraper.classifyTestResponse(200, closedJson, hasUserLogin = false)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.VALID,
            MetadataAggregator.ScreenScraper.classifyTestResponse(200, closedJson, hasUserLogin = true)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.INVALID,
            MetadataAggregator.ScreenScraper.classifyTestResponse(200, badLoginJson, hasUserLogin = true)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.INVALID,
            MetadataAggregator.ScreenScraper.classifyTestResponse(403, badLoginJson, hasUserLogin = false)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.BUSY_OR_LIMIT,
            MetadataAggregator.ScreenScraper.classifyTestResponse(429, null, hasUserLogin = false)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.BUSY_OR_LIMIT,
            MetadataAggregator.ScreenScraper.classifyTestResponse(401, null, hasUserLogin = false)
        )
        assertEquals(
            MetadataAggregator.ScreenScraper.Check.NETWORK_ERROR,
            MetadataAggregator.ScreenScraper.classifyTestResponse(-1, null, hasUserLogin = false)
        )
    }

    @Test fun rankGamesPrefersExactMatchOverPartial() {
        val jeux = json.parseToJsonElement(
            """
            [
              {"id":"1","noms":[{"region":"us","text":"Metroid Prime 2"}]},
              {"id":"2","noms":[{"region":"us","text":"Metroid Prime"}]}
            ]
            """.trimIndent()
        ).jsonArray.map { it.jsonObject }
        val ranked = MetadataAggregator.ScreenScraper.rankGames("Metroid Prime", jeux)
        assertEquals("2", ranked.first()["id"]?.toString()?.trim('"'))
    }

    @Test fun diskCacheRedactsScreenScraperSecrets() {
        val raw = "https://neoclone.screenscraper.fr/api2/mediaJeu.php?devid=abc&devpassword=secret123&softname=Rift&ssid=u&sspassword=pw&media=box-2D(us)"
        val redacted = MetadataDiskCache.redactUrl(raw)
        assertEquals(
            "https://neoclone.screenscraper.fr/api2/mediaJeu.php?devid=&devpassword=&softname=Rift&ssid=&sspassword=&media=box-2D(us)",
            redacted
        )
    }
}
