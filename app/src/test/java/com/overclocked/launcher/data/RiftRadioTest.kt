package com.overclocked.launcher.data

import kotlin.random.Random
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rift Radio (0.6.0 track): manifest parsing, checksums, queue order, pill text, download states. */
class RiftRadioTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun track(id: String, tier: Int) = RadioTrack(
        id = id,
        title = id.replaceFirstChar { it.uppercase() },
        artist = "Rios",
        bpm = 140,
        key = "C minor",
        tier = tier,
        full = RadioFile("$id.ogg", 1000L, "aa"),
        bed = RadioFile("$id.ogg", 900L, "bb"),
    )

    private val sampleManifest = """
        {
          "pack": "rift-radio-pack",
          "version": 1,
          "tracks": [
            {
              "id": "late",
              "title": "Late",
              "artist": "Rios",
              "bpm": 160,
              "key": "C minor",
              "tier": 4,
              "full": { "file": "late.ogg", "bytes": 2928754, "sha256": "9dfeb66cd7d0ed71f78851ea2577cce102105ea514662f179c75160edbb79669" },
              "bed": { "file": "late.ogg", "bytes": 2778001, "sha256": "f2122ce7e009b3949e78fd5236e5044cf0489ffa9ce694ec98d3324ae1fbc41f" }
            },
            {
              "id": "phantoms-and-ghosts",
              "title": "Phantoms and Ghosts",
              "artist": "YC x Rios",
              "bpm": 97,
              "key": null,
              "tier": 4,
              "full": { "file": "phantoms-and-ghosts.ogg", "bytes": 3912025, "sha256": "3565afeb9ba10fdca46598fa88e27e91bb3b2e9f10162d544ea56058af239b6d" },
              "bed": { "file": "phantoms-and-ghosts.ogg", "bytes": 3713088, "sha256": "5868db20720ed7b97b3dfb54ac0274575fce328056d5e98a9a5144a1c551f0f3" }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun manifestParsesPackShape() {
        val manifest = json.decodeFromString(RadioManifest.serializer(), sampleManifest)
        assertEquals("rift-radio-pack", manifest.pack)
        assertEquals(1, manifest.version)
        assertEquals(2, manifest.tracks.size)
        val late = manifest.tracks[0]
        assertEquals("Late", late.title)
        assertEquals(160, late.bpm)
        assertEquals(4, late.tier)
        assertEquals(2928754L, late.full.bytes)
        assertNull(manifest.tracks[1].key)
    }

    @Test
    fun assetNamesDeriveBedSuffix() {
        val late = track("late", 4)
        assertEquals("late.ogg", radioAssetName(late, RadioMix.FULL))
        assertEquals("late-bed.ogg", radioAssetName(late, RadioMix.BED))
        assertEquals("late-bed.ogg", radioLocalName(late, RadioMix.BED))
        assertEquals("bb", radioFileFor(late, RadioMix.BED).sha256)
        assertEquals("aa", radioFileFor(late, RadioMix.FULL).sha256)
    }

    @Test
    fun checksumVerificationMatchesManifest() {
        // SHA-256 of "abc" is a well-known constant.
        val abcSha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(abcSha, radioSha256("abc".toByteArray()))
        assertTrue(radioChecksumMatches(abcSha, radioSha256("abc".toByteArray())))
        assertTrue(radioChecksumMatches(abcSha.uppercase(), abcSha))
        assertFalse(radioChecksumMatches(abcSha, radioSha256("abd".toByteArray())))
    }

    @Test
    fun shuffleOrderIsTierWeightedCalmestFirst() {
        val tracks = listOf(
            track("hopeful", 2), track("intermission", 5), track("late", 4),
            track("clouds", 3), track("dirty-dancer", 5), track("tricks", 4),
        )
        val order = RadioQueue.order(tracks, shuffle = true, random = Random(42))
        assertEquals(tracks.size, order.size)
        assertEquals(setOf(5, 5), order.take(2).map { it.tier }.toSet())
        assertEquals(listOf(4, 4), order.drop(2).take(2).map { it.tier }.sorted())
        assertEquals(3, order[4].tier)
        assertEquals(2, order[5].tier)
        // Every track appears exactly once.
        assertEquals(tracks.map { it.id }.toSet(), order.map { it.id }.toSet())
    }

    @Test
    fun sequentialOrderKeepsManifestOrder() {
        val tracks = listOf(track("b", 2), track("a", 5), track("c", 3))
        assertEquals(
            listOf("b", "a", "c"),
            RadioQueue.order(tracks, shuffle = false, random = Random(1)).map { it.id }
        )
    }

    @Test
    fun avoidFirstNeverRepeatsJustFinishedTrack() {
        val tracks = listOf(track("a", 5), track("b", 5))
        repeat(20) { seed ->
            val order = RadioQueue.order(tracks, shuffle = true, random = Random(seed), avoidFirstId = "a")
            assertEquals("b", order.first().id)
        }
        // Single-track station: avoidFirst cannot move it.
        assertEquals(
            "a",
            RadioQueue.order(listOf(track("a", 5)), shuffle = true, random = Random(0), avoidFirstId = "a").first().id
        )
    }

    @Test
    fun nextWrapsAround() {
        val order = listOf(track("a", 5), track("b", 4), track("c", 3))
        assertEquals("b", RadioQueue.next(order, "a")?.id)
        assertEquals("a", RadioQueue.next(order, "c")?.id)
        assertEquals("a", RadioQueue.next(order, null)?.id)
        assertNull(RadioQueue.next(emptyList(), "a"))
    }

    @Test
    fun pillTextComposesPerState() {
        val late = track("late", 4).copy(title = "Late")
        assertEquals("", RadioText.pillLine(RiftRadio.State.Off))
        assertEquals(
            "Rift Radio · Downloading… 42%",
            RadioText.pillLine(RiftRadio.State.Downloading(42, RadioDownloadPhase.DOWNLOADING))
        )
        assertEquals(
            "Rift Radio · Download failed — tap to retry",
            RadioText.pillLine(RiftRadio.State.Failed("boom"))
        )
        assertEquals(
            "Rift Radio · Late — Rios",
            RadioText.pillLine(RiftRadio.State.Ready(late, playing = true, downloadedIds = setOf("late")))
        )
        assertEquals(
            "Rift Radio · Paused",
            RadioText.pillLine(RiftRadio.State.Ready(late, playing = false, downloadedIds = setOf("late")))
        )
        assertEquals(
            "Rift Radio",
            RadioText.pillLine(RiftRadio.State.Ready(null, playing = false, downloadedIds = emptySet()))
        )
    }

    @Test
    fun downloadMachineAllowsHappyPathAndRetry() {
        val m = RadioDownloadMachine
        assertTrue(m.canTransition(RadioDownloadPhase.IDLE, RadioDownloadPhase.FETCHING_MANIFEST))
        assertTrue(m.canTransition(RadioDownloadPhase.FETCHING_MANIFEST, RadioDownloadPhase.DOWNLOADING))
        assertTrue(m.canTransition(RadioDownloadPhase.DOWNLOADING, RadioDownloadPhase.VERIFYING))
        assertTrue(m.canTransition(RadioDownloadPhase.VERIFYING, RadioDownloadPhase.READY))
        assertTrue(m.canTransition(RadioDownloadPhase.FAILED, RadioDownloadPhase.FETCHING_MANIFEST))
        assertTrue(m.canTransition(RadioDownloadPhase.READY, RadioDownloadPhase.FETCHING_MANIFEST))
        assertTrue(m.canTransition(RadioDownloadPhase.READY, RadioDownloadPhase.IDLE))
    }

    @Test
    fun downloadMachineRejectsSkips() {
        val m = RadioDownloadMachine
        assertFalse(m.canTransition(RadioDownloadPhase.IDLE, RadioDownloadPhase.DOWNLOADING))
        assertFalse(m.canTransition(RadioDownloadPhase.IDLE, RadioDownloadPhase.VERIFYING))
        assertFalse(m.canTransition(RadioDownloadPhase.DOWNLOADING, RadioDownloadPhase.READY))
        assertFalse(m.canTransition(RadioDownloadPhase.FETCHING_MANIFEST, RadioDownloadPhase.READY))
        assertFalse(m.canTransition(RadioDownloadPhase.FAILED, RadioDownloadPhase.READY))
    }

    // ---- Packs (0.5.9) ----

    private fun packTrack(id: String, tier: Int, packId: String) =
        track(id, tier).copy(packId = packId)

    @Test
    fun pack2ManifestParsesWithTaggedFlag() {
        val manifest = json.decodeFromString(
            RadioManifest.serializer(),
            """
            {
              "pack": "rift-radio-pack",
              "version": 2,
              "name": "Pack 2",
              "tracks": [
                {
                  "id": "2nd-chance", "title": "2nd Chance", "artist": "Rios",
                  "bpm": 160, "tier": 5, "tagged": true,
                  "full": { "file": "2nd-chance.ogg", "bytes": 3261982, "sha256": "5fe76a15654276836f1006ae1757ef43d6d366d971bfc57b648fd0f91360ab63" },
                  "bed": { "file": "2nd-chance-bed.ogg", "bytes": 3056709, "sha256": "2f383b9e01f751c595deecb82a42a8d4385345c21d839d79a0fff0cda2496e20" }
                }
              ]
            }
            """.trimIndent(),
        )
        assertEquals("Pack 2", manifest.name)
        assertEquals(2, manifest.version)
        assertTrue(manifest.tracks.single().tagged)
        // The v1 manifest has no name/tagged fields: defaults keep it parsing.
        val v1 = json.decodeFromString(RadioManifest.serializer(), sampleManifest)
        assertEquals("", v1.name)
        assertTrue(v1.tracks.all { it.tagged })
    }

    @Test
    fun sourcePoolFiltersByPackAndMyPack() {
        val tracks = listOf(
            packTrack("late", 4, "pack1"),
            packTrack("tricks", 4, "pack1"),
            packTrack("2nd-chance", 5, "pack2"),
            packTrack("style", 4, "pack2"),
        )
        assertEquals(4, RadioSourceLogic.pool(RadioSource.ALL, tracks, emptyList()).size)
        assertEquals(
            listOf("2nd-chance", "style"),
            RadioSourceLogic.pool(RadioSource.PACK2, tracks, emptyList()).map { it.id },
        )
        // My Pack keeps the user's pick order, not manifest order.
        assertEquals(
            listOf("style", "late"),
            RadioSourceLogic.pool(RadioSource.MY_PACK, tracks, listOf("style", "late")).map { it.id },
        )
        assertEquals(RadioSource.PACK2, RadioSourceLogic.forPack("pack2"))
        assertEquals(RadioSource.ALL, RadioSourceLogic.forPack("pack3"))
    }

    @Test
    fun userStarsDriveEffectiveTier() {
        val rated = packTrack("style", 4, "pack2")
        val unrated = packTrack("life", 4, "pack2")
        val ratings = mapOf("style" to 5)
        assertEquals(5, RadioStarsLogic.effectiveTier(rated, ratings, useMyStars = true))
        assertEquals(4, RadioStarsLogic.effectiveTier(unrated, ratings, useMyStars = true))
        // Switch off: rotation returns to Rios's tiers, ratings kept.
        assertEquals(4, RadioStarsLogic.effectiveTier(rated, ratings, useMyStars = false))
        // Tap semantics: same star clears, Y steps and wraps.
        assertEquals(3, RadioStarsLogic.ratingAfterTap(0, 3))
        assertEquals(0, RadioStarsLogic.ratingAfterTap(3, 3))
        assertEquals(1, RadioStarsLogic.ratingAfterStep(0))
        assertEquals(0, RadioStarsLogic.ratingAfterStep(5))
        // Round-trip persistence.
        val parsed = RadioStarsLogic.parse(RadioStarsLogic.serialize(mapOf("style" to 5, "late" to 3)))
        assertEquals(mapOf("style" to 5, "late" to 3), parsed)
        assertTrue(RadioStarsLogic.parse(null).isEmpty())
        assertTrue(RadioStarsLogic.parse("junk,style:9,:2").isEmpty())
    }

    @Test
    fun queueOrderUsesEffectiveTiers() {
        val tracks = listOf(
            packTrack("calm", 5, "pack1"),
            packTrack("rated-up", 3, "pack2"),
        )
        val ratings = mapOf("rated-up" to 5)
        val order = RadioQueue.order(tracks, shuffle = true, Random(7), tierOf = { track ->
            RadioStarsLogic.effectiveTier(track, ratings, useMyStars = true)
        })
        // Both effective tier 5: the rated track is no longer stuck last.
        assertEquals(2, order.size)
        assertEquals(setOf("calm", "rated-up"), order.map { it.id }.toSet())
        val riosOrder = RadioQueue.order(tracks, shuffle = true, Random(7))
        assertEquals("calm", riosOrder.first().id)
    }

    @Test
    fun myPackToggleEnforcesCapAndMinimum() {
        var ids = emptyList<String>()
        repeat(RadioMyPackLogic.MAX_TRACKS) { i ->
            val (updated, result) = RadioMyPackLogic.toggle(ids, "t$i")
            assertEquals(RadioMyPackLogic.ToggleResult.ADDED, result)
            ids = updated
        }
        val (afterFull, fullResult) = RadioMyPackLogic.toggle(ids, "one-more")
        assertEquals(RadioMyPackLogic.ToggleResult.FULL, fullResult)
        assertEquals(ids, afterFull)
        val (afterRemove, removeResult) = RadioMyPackLogic.toggle(ids, "t0")
        assertEquals(RadioMyPackLogic.ToggleResult.REMOVED, removeResult)
        assertFalse("t0" in afterRemove)
        assertFalse(RadioMyPackLogic.canPlay(listOf("a", "b")))
        assertTrue(RadioMyPackLogic.canPlay(listOf("a", "b", "c", "d", "e")))
        assertEquals(ids, RadioMyPackLogic.parse(RadioMyPackLogic.serialize(ids)))
    }

    @Test
    fun displayNamesStripTagWording() {
        val tagged = track("x", 5).copy(title = "2nd Chance (Tagged)", artist = "Prod. Rios")
        assertEquals("2nd Chance", RadioDisplay.title(tagged))
        assertEquals("Rios", RadioDisplay.artist(tagged))
        assertEquals("2nd Chance — Rios", RadioDisplay.line(tagged))
        val plain = track("late", 4)
        assertEquals("Late", RadioDisplay.title(plain))
        assertEquals("Rios", RadioDisplay.artist(plain))
        val prodSuffix = track("y", 3).copy(title = "Global Prod.Rios")
        assertEquals("Global", RadioDisplay.title(prodSuffix))
    }
}
