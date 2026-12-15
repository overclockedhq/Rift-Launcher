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
}
