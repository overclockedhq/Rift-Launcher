package com.overclocked.launcher.data

/**
 * Pure logic for Sally's Rift Radio dropdown panel (Dec 31, 2026
 * spec). Kept out of the engine and the UI so every rule the spec
 * calls out — dedupe, BPM fallback, repeat cycling, Prev restart,
 * seek clamping — is unit-testable without Android.
 */

/** Repeat mode for the panel toggle: Off -> All -> One -> Off. */
enum class RadioRepeat { OFF, ALL, ONE }

object RadioPanelLogic {

    /** Next repeat mode when the toggle is activated. */
    fun repeatAfter(current: RadioRepeat): RadioRepeat = when (current) {
        RadioRepeat.OFF -> RadioRepeat.ALL
        RadioRepeat.ALL -> RadioRepeat.ONE
        RadioRepeat.ONE -> RadioRepeat.OFF
    }

    /**
     * Stable identity for dedupe: the track id, normalized so the
     * same track arriving from a manifest record and a downloaded
     * record (different case / separators) collapses to one row.
     */
    fun normalizedId(track: RadioTrack): String =
        track.id.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /**
     * Deduplicate the station by stable track ID, preserving the
     * original order (spec fix 1). The first record wins; later
     * duplicates — including ones a pagination/refresh append
     * tried to add again — are dropped.
     */
    fun dedupe(tracks: List<RadioTrack>): List<RadioTrack> {
        val seen = HashSet<String>()
        return tracks.filter { seen.add(normalizedId(it)) }
    }

    /**
     * BPM to display: manifest value first, then a detected/cached
     * value from the downloaded file (spec fix 3). Null, zero, or
     * invalid values are unavailable and render as a muted dash.
     */
    fun bpmFor(track: RadioTrack, detected: Map<String, Int>): Int? {
        val manifest = track.bpm
        if (manifest != null && manifest > 0) return manifest
        val cached = detected[track.id] ?: detected[normalizedId(track)]
        return cached?.takeIf { it > 0 }
    }

    /** Parse a BPM out of file metadata text (e.g. a Vorbis `BPM=135` comment). */
    fun parseBpmMetadata(text: String): Int? {
        val match = Regex("(?i)(?:^|[\\s;])BPM\\s*=\\s*(\\d{2,3})").find(text) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 20..300 }
    }

    enum class PrevAction { RESTART, PREVIOUS }

    /** Prev restarts the track when more than 3 seconds have elapsed. */
    fun prevAction(positionMs: Int): PrevAction =
        if (positionMs > 3_000) PrevAction.RESTART else PrevAction.PREVIOUS

    /** Seek target clamped inside the track (never past the last second). */
    fun seekTarget(positionMs: Int, deltaMs: Int, durationMs: Int): Int {
        if (durationMs <= 0) return positionMs.coerceAtLeast(0)
        return (positionMs + deltaMs).coerceIn(0, (durationMs - 1_000).coerceAtLeast(0))
    }

    enum class CompletionAction { RESTART_SAME, NEXT, STOP }

    /**
     * What happens when a track ends on its own. Repeat One
     * restarts it; Repeat All wraps the queue; Off advances until
     * the last track in the order, then stops. Manual Next always
     * wraps and never consults this.
     */
    fun completionAction(repeat: RadioRepeat, isLastInOrder: Boolean): CompletionAction = when {
        repeat == RadioRepeat.ONE -> CompletionAction.RESTART_SAME
        repeat == RadioRepeat.ALL -> CompletionAction.NEXT
        isLastInOrder -> CompletionAction.STOP
        else -> CompletionAction.NEXT
    }

    /** "m:ss" for the progress times. */
    fun formatTime(ms: Int): String {
        val totalSeconds = (ms / 1_000).coerceAtLeast(0)
        return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
    }
}
