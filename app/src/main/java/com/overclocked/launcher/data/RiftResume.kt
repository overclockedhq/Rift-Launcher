package com.overclocked.launcher.data

/**
 * Rift Resume (0.6.0 track): the pure decision + animation math
 * behind true Jump Back In resume, kept free of Android types so
 * it is unit tested (RiftResumeTest).
 *
 * The approved design (mockup space rift-resume-portal-mockups,
 * locked Dec 14, 2026): Rift Purple four-corner Cracked Edge
 * indicator with a 2.8 s inward pulse, and Through the Tear —
 * a ~700 ms dive into the center of the tile artwork, reversed
 * as a ~650 ms seal when Rift regains the foreground. Every
 * track and polyline below is copied from that mockup's
 * renderDive / crack geometry; the Compose side only maps the
 * numbers onto real pixels.
 */
object ResumeMath {

    /** Piecewise-linear track: value of [t] through [knots] (t, value). */
    fun track(t: Float, knots: List<Pair<Float, Float>>): Float {
        if (knots.isEmpty()) return 0f
        if (t <= knots.first().first) return knots.first().second
        for (i in 1 until knots.size) {
            if (t <= knots[i].first) {
                val (at, av) = knots[i - 1]
                val (bt, bv) = knots[i]
                if (bt == at) return bv
                return av + (bv - av) * ((t - at) / (bt - at))
            }
        }
        return knots.last().second
    }

    private fun knots(vararg pairs: Pair<Float, Float>): List<Pair<Float, Float>> = pairs.toList()

    // ---- Through the Tear (mockup renderDive, t: 0 home -> 1 game) ----

    const val DIVE_MS = 880
    /**
     * Pre-#247 handoff: let the dive play before the game is
     * brought forward. Overlay permission uses 320 ms; without
     * it the surface covers the screen first (580 ms).
     */
    const val DIVE_FIRE_MS = 320
    const val DIVE_FIRE_FALLBACK_MS = 580
    const val DIVE_ATTACH_MS = 260
    const val DIVE_REVEAL_MS = 650
    /** Hold the flood frame until the game is foreground, then hand off. */
    const val DIVE_FLOOD_HOLD_MS = 600
    const val DIVE_HOLD_TIMEOUT_MS = 2_500
    const val DIVE_CAPTURE_TIMEOUT_MS = 400
    const val REDUCED_MS = 220
    const val SEAL_MS = 600
    const val EXIT_MS = 450
    const val PULSE_MS = 4_000

    fun phase(ms: Float, start: Float, end: Float, eased: Float): Float = eased

    /** Camera scale: a slow lean-in, then real momentum through the surface. */
    fun diveScale(t: Float): Float = track(t, knots(0f to 1f, .15f to 1.14f, .35f to 1.65f, .55f to 2.35f, .75f to 3.4f, .9f to 4.6f, 1f to 5.4f))

    /** How far the tile-center focus has moved toward the screen center. */
    fun diveMix(t: Float): Float = track(t, knots(0f to 0f, .15f to .06f, .35f to .32f, .55f to .65f, .75f to .92f, .85f to 1f, 1f to 1f))

    /** Jagged opening radius, screen units (100 = screen width). */
    fun diveRx(t: Float): Float = track(t, knots(0f to 0f, .24f to 0f, .38f to 2.8f, .55f to 8.5f, .72f to 20f, .86f to 42f, .95f to 70f, 1f to 94f))
    fun diveRy(t: Float): Float = track(t, knots(0f to 0f, .24f to 0f, .38f to 2.4f, .55f to 7f, .72f to 15.5f, .86f to 30f, .95f to 48f, 1f to 64f))

    /** How far the corner cracks have spread inward (extension growth). */
    fun diveSpread(t: Float): Float = track(t, knots(0f to 0f, .12f to 0f, .35f to .5f, .55f to 1f, 1f to 1f))

    /** Home-surface brightness while diving. */
    fun diveBright(t: Float): Float = track(t, knots(0f to 1f, .2f to .95f, .45f to .82f, .7f to .66f, 1f to .5f))

    /** Home-surface blur (mockup CSS px at ~1020 px screen width). */
    fun diveBlur(t: Float): Float = track(t, knots(0f to 0f, .62f to 0f, .85f to 1.2f, 1f to 2f))

    fun diveRingAlpha(t: Float): Float = track(t, knots(0f to 0f, .24f to 0f, .32f to 1f, .92f to 1f, 1f to 0f))
    fun diveFillAlpha(t: Float): Float = track(t, knots(0f to 0f, .24f to 0f, .38f to .18f, .65f to .1f, .88f to .03f, 1f to 0f))
    fun diveFlareAlpha(t: Float): Float = track(t, knots(0f to 0f, .1f to 1f, .68f to 1f, .86f to 0f, 1f to 0f))
    fun diveVignetteAlpha(t: Float): Float = track(t, knots(0f to 0f, .36f to .55f, .62f to .9f, .85f to .55f, .97f to 0f, 1f to 0f))
    fun diveBloomAlpha(t: Float): Float = track(t, knots(0f to 0f, .2f to .25f, .45f to .55f, .72f to .4f, .9f to 0f, 1f to 0f))
    fun diveBloomScale(t: Float): Float = track(t, knots(0f to .2f, .36f to .45f, .7f to 1f, 1f to 1.7f))

    /** Resume intent fires at 320 ms when the overlay can cover the task switch. */
    const val DIVE_FIRE_AT = DIVE_FIRE_MS / DIVE_MS.toFloat()

    /** Jagged ring: (angle degrees, radius factor), mockup DIVE_RING. */
    val DIVE_RING: List<Pair<Float, Float>> = listOf(
        -90f to 1.06f, -66f to .93f, -44f to 1.08f, -20f to .95f, 2f to 1.1f, 26f to .94f,
        48f to 1.05f, 72f to .92f, 94f to 1.07f, 118f to .95f, 140f to 1.09f, 164f to .93f,
        186f to 1.06f, 210f to .94f, 232f to 1.08f, 254f to .95f,
    )

    // ---- Cracked Edge geometry (tile units, 100 x 100, mockup CRACK_*) ----

    /** Fractured frame outline (mockup EDGE), closed. */
    val EDGE: List<Pair<Float, Float>> = listOf(
        4.5f to 8f, 7f to 3.2f, 22f to 4.4f, 37f to 2.6f, 41f to 5f, 58f to 3.4f, 74f to 4.8f,
        78f to 2.8f, 93f to 3.6f, 97f to 7f, 95.4f to 13f, 98f to 26f, 95.6f to 41f, 97.8f to 44f,
        96f to 62f, 98f to 79f, 95.6f to 93f, 92f to 97.2f, 76f to 95.6f, 72f to 98f, 55f to 96.2f,
        38f to 97.8f, 34f to 95.4f, 18f to 97f, 5f to 96.4f, 2.8f to 92f, 4.6f to 76f, 2.4f to 59f,
        5f to 55f, 3.2f to 38f, 5.4f to 22f, 2.8f to 18f,
    )

    /** A main crack in from each corner, corner-first (pulse runs inward). */
    val CRACK_MAIN: List<List<Pair<Float, Float>>> = listOf(
        listOf(-1f to -1f, 6f to 7f, 11f to 7f, 15f to 15f, 22f to 16f, 26f to 24f, 33f to 26f, 38f to 34f),
        listOf(101f to 0f, 94f to 6f, 88f to 5f, 83f to 13f, 76f to 14f, 72f to 22f, 65f to 25f, 61f to 32f),
        listOf(0f to 101f, 7f to 93f, 13f to 94f, 17f to 86f, 24f to 85f, 27f to 77f, 34f to 75f, 38f to 67f),
        listOf(101f to 101f, 93f to 94f, 87f to 96f, 81f to 88f, 74f to 86f, 70f to 78f, 63f to 76f, 60f to 69f),
    )

    /** Branches fanning along the edges. */
    val CRACK_BRANCH: List<List<Pair<Float, Float>>> = listOf(
        listOf(11f to 7f, 19f to 4f, 25f to 8f, 34f to 8f, 40f to 13f),
        listOf(15f to 15f, 9f to 23f, 12f to 32f, 8f to 42f),
        listOf(88f to 5f, 81f to 2f, 74f to 6f, 66f to 5f, 59f to 10f),
        listOf(83f to 13f, 90f to 20f, 87f to 29f, 92f to 38f),
        listOf(17f to 86f, 10f to 79f, 13f to 70f, 9f to 59f),
        listOf(13f to 94f, 21f to 97f, 27f to 92f, 36f to 93f, 42f to 88f),
        listOf(81f to 88f, 89f to 80f, 86f to 71f, 91f to 61f),
        listOf(87f to 96f, 79f to 98f, 72f to 93f, 64f to 95f, 57f to 90f),
    )

    /** Hairlines off the branches; nothing enters the central patch. */
    val CRACK_HAIR: List<List<Pair<Float, Float>>> = listOf(
        listOf(33f to 26f, 39f to 20f, 45f to 21f), listOf(26f to 24f, 20f to 33f, 22f to 43f), listOf(25f to 8f, 28f to 1f),
        listOf(65f to 25f, 60f to 18f, 54f to 19f), listOf(72f to 22f, 78f to 30f, 76f to 40f), listOf(74f to 6f, 72f to 0f),
        listOf(34f to 75f, 40f to 81f, 46f to 80f), listOf(27f to 77f, 21f to 68f, 23f to 58f), listOf(27f to 92f, 30f to 99f),
        listOf(63f to 76f, 58f to 82f, 52f to 81f), listOf(70f to 78f, 76f to 69f, 74f to 59f), listOf(72f to 93f, 70f to 100f),
    )

    /** Where each main crack runs to when the dive spreads it inward. */
    val CRACK_EXT: List<List<Pair<Float, Float>>> = listOf(
        listOf(43f to 38f, 46f to 45f), listOf(57f to 36f, 54f to 43f),
        listOf(43f to 63f, 46f to 56f), listOf(56f to 63f, 54f to 56f),
    )

    /** Root of a main crack (first 5 points) — light leaks strongest here. */
    fun crackRoot(main: List<Pair<Float, Float>>): List<Pair<Float, Float>> = main.take(5)

    /** Grow [line] toward its extension points by fraction [f] (mockup grow). */
    fun growCrack(
        line: List<Pair<Float, Float>>,
        ext: List<Pair<Float, Float>>,
        f: Float,
    ): List<Pair<Float, Float>> {
        if (f <= 0f || line.isEmpty()) return line
        val pts = listOf(line.last()) + ext
        val out = line.toMutableList()
        val span = f.coerceIn(0f, 1f) * (pts.size - 1)
        for (i in 1 until pts.size) {
            if (span >= i) {
                out += pts[i]
            } else if (span > i - 1) {
                val u = span - (i - 1)
                out += (pts[i - 1].first + (pts[i].first - pts[i - 1].first) * u) to
                    (pts[i - 1].second + (pts[i].second - pts[i - 1].second) * u)
                break
            } else break
        }
        return out
    }

    // ---- Pulsing cracks (2.8 s loop; travel 0-62%, then rest) ----

    /** Pulse segment start in pathLength-100 units: -20 (hidden) -> 100 (hidden). */
    fun pulseSegmentStart(phase: Float): Float =
        -20f + 120f * (phase / 0.62f).coerceIn(0f, 1f)

    fun pulseAlpha(phase: Float): Float = track(
        phase, knots(0f to 0f, .07f to 1f, .5f to 1f, .62f to 0f, 1f to 0f),
    )

    /** The faint center glow answering as the four pulses arrive. */
    fun heartAlpha(phase: Float): Float = track(
        phase, knots(0f to 0f, .42f to 0f, .6f to .8f, .8f to 0f, 1f to 0f),
    )

    fun heartScale(phase: Float): Float = track(
        phase, knots(0f to .72f, .42f to .72f, .6f to 1f, .8f to 1.12f, 1f to 1.12f),
    )

    // ---- Crack geometry mapping (wide surfaces) ----

    /**
     * Wide banner surfaces (Jump Back In) stretch the 100x100
     * crack geometry horizontally when it is scaled by width
     * and height independently. Past this aspect the geometry
     * is mapped corner-anchored instead (see [crackPoint]);
     * ordinary tiles keep the mockup's exact mapping.
     */
    fun useCornerAnchored(w: Float, h: Float): Boolean = h > 0f && w > h * 2.2f

    /**
     * Map a 100x100 crack-geometry point onto a w x h surface
     * with a uniform scale (short side / 100) anchored to the
     * nearest corner, so corner cracks keep their mockup
     * proportions on wide surfaces instead of stretching. On a
     * square surface this is the plain uniform mapping.
     */
    fun crackPoint(x: Float, y: Float, w: Float, h: Float): Pair<Float, Float> {
        val u = minOf(w, h) / 100f
        val px = if (x <= 50f) x * u else w - (100f - x) * u
        val py = if (y <= 50f) y * u else h - (100f - y) * u
        return px to py
    }
}

/** Whether the tracked session's task is still alive. */
enum class RunningState { ALIVE, DEAD, UNKNOWN }

enum class ColdVerdict { RESUMED_GAME, COLD_FRONTEND, INCONCLUSIVE }

/**
 * The resume decision logic over UsageStats class events
 * ([PlaySessions.Event] with class names). Pure: the repository
 * feeds real events in, tests feed fixtures.
 */
object ResumeLogic {

    /**
     * The activity class the game itself runs in: the last
     * non-frontend class resumed shortly after launch, else the
     * frontend (launcher) class for single-activity emulators.
     */
    fun resolveGameClass(
        events: List<PlaySessions.Event>,
        pkg: String,
        frontendClass: String?,
        launchedMs: Long,
    ): String? {
        val resumed = events
            .filter { it.packageName == pkg && it.type == PlaySessions.RESUMED }
            .filter { it.timeMs in (launchedMs - 2_000)..(launchedMs + 30_000) }
            .sortedBy { it.timeMs }
        // Classes destroyed after resuming (splash activities,
        // finishing frontends) are handoff sources, never the
        // game class. Without this, native games whose launcher
        // activity is the engine activity record the splash as
        // the game class, and liveness judges the wrong
        // activity's death.
        fun destroyedAfterResume(cls: String?): Boolean {
            val r = events.filter {
                it.packageName == pkg && it.className == cls && it.type == PlaySessions.RESUMED
            }.maxOfOrNull { it.timeMs } ?: return false
            val d = events.filter {
                it.packageName == pkg && it.className == cls && it.type == PlaySessions.DESTROYED
            }.maxOfOrNull { it.timeMs } ?: return false
            return d > r
        }
        val survivors = resumed.filter { it.className != null && !destroyedAfterResume(it.className) }
        return survivors.lastOrNull { it.className != frontendClass }?.className
            ?: survivors.lastOrNull()?.className
            ?: frontendClass
            ?: resumed.lastOrNull()?.className
    }

    /**
     * How long an uncorroborated DESTROYED (no same-class
     * PAUSED/STOPPED before it) stays "not yet death" after it
     * was emitted. UsageStats writes lag real lifecycle by a
     * beat, and Rift's ON_RESUME fires before the game
     * activity's STOPPED is delivered, so a regain-time read
     * can see a handoff destroy (splash/frontend finishing at
     * game start) without the game's own later STOPPED. The
     * #112 package-final-signal rule read that lagged sequence
     * as DEAD and folded live sessions on every Home return
     * (Chris's Dec 15 re-test: cracks gone, fresh opens, no
     * seal). Death now needs positive, settled evidence.
     */
    const val LAG_GRACE_MS = 1_500L

    /**
     * Conservative liveness over UsageStats class events.
     *
     * The session is judged by its *effective* game class: the
     * recorded game class, or a non-frontend successor that
     * resumed at/after it (splash → engine handoffs record the
     * splash; the engine is what lives and dies). DEAD requires
     * the effective class to be destroyed after its last
     * RESUMED with corroboration — a same-class PAUSED/STOPPED
     * before the destroy (the normal stop→destroy sequence), or
     * a destroy older than [LAG_GRACE_MS] so the event sequence
     * has settled. A fresh uncorroborated destroy is UNKNOWN:
     * the caller keeps the session and re-checks after a beat
     * instead of folding on a possibly-lagged read. A frontend
     * or splash destroy never kills the session while the game
     * class (or its successor) is undestroyed, and a frontend
     * resume after the game class died does not resurrect it
     * (exit-to-frontend stays DEAD).
     */
    fun runningState(
        events: List<PlaySessions.Event>,
        pkg: String,
        gameClass: String?,
        launchedMs: Long,
        hasUsageAccess: Boolean,
        nowMs: Long,
        frontendClass: String? = null,
    ): RunningState {
        if (!hasUsageAccess) return RunningState.UNKNOWN
        val pkgEvents = events.filter {
            it.packageName == pkg && it.timeMs >= launchedMs - 5_000
        }
        val resumed = pkgEvents.filter { it.type == PlaySessions.RESUMED }
        if (resumed.isEmpty()) return RunningState.UNKNOWN

        fun lastTime(type: Int, cls: String?): Long? =
            pkgEvents.filter { it.type == type && it.className == cls }.maxOfOrNull { it.timeMs }

        fun lastResumedOf(cls: String?): Long? = lastTime(PlaySessions.RESUMED, cls)
        fun lastDestroyedOf(cls: String?): Long? = lastTime(PlaySessions.DESTROYED, cls)

        /** Destroyed after its last resume, with no resume since. */
        fun destroyedAfterResume(cls: String?): Long? {
            val r = lastResumedOf(cls) ?: return null
            val d = lastDestroyedOf(cls) ?: return null
            return if (d > r) d else null
        }

        /** Stop/pause of the same class between its resume and destroy. */
        fun corroborated(cls: String?, resumedAt: Long, destroyedAt: Long): Boolean =
            pkgEvents.any {
                it.className == cls &&
                    (it.type == PlaySessions.STOPPED || it.type == PlaySessions.PAUSED) &&
                    it.timeMs in resumedAt..destroyedAt
            }

        val fgEvent = resumed.maxByOrNull { it.timeMs } ?: return RunningState.UNKNOWN
        val fgClass = fgEvent.className
        val gameResumedAt = lastResumedOf(gameClass)

        fun verdictFor(cls: String?, resumedAt: Long, destroyedAt: Long): RunningState =
            if (corroborated(cls, resumedAt, destroyedAt) ||
                nowMs - destroyedAt > LAG_GRACE_MS
            ) {
                RunningState.DEAD
            } else {
                RunningState.UNKNOWN
            }

        if (gameClass != null && gameResumedAt != null) {
            val gameDestroy = destroyedAfterResume(gameClass)
            if (gameDestroy == null) {
                // The recorded game activity still exists. One
                // exception: a handoff successor (a non-frontend
                // class that resumed after the recorded class)
                // is the activity that actually died while the
                // recorded class lingered undestroyed in the
                // event stream — judge death on the successor.
                val fgDestroy = destroyedAfterResume(fgClass)
                if (fgClass != null && fgClass != gameClass && fgClass != frontendClass &&
                    fgDestroy != null && fgEvent.timeMs >= gameResumedAt
                ) {
                    return verdictFor(fgClass, fgEvent.timeMs, fgDestroy)
                }
                return RunningState.ALIVE
            }
            // The recorded game activity died. A non-frontend
            // successor that resumed before the destroy and is
            // still undestroyed means the session handed off,
            // not ended. A frontend resume after the destroy
            // is exit-to-frontend: the session is over.
            val successorAlive = pkgEvents
                .filter { it.type == PlaySessions.RESUMED }
                .mapNotNull { it.className }
                .distinct()
                .any { cls ->
                    cls != gameClass && cls != frontendClass &&
                        (lastResumedOf(cls) ?: 0L) >= gameResumedAt &&
                        (lastResumedOf(cls) ?: Long.MAX_VALUE) < gameDestroy &&
                        destroyedAfterResume(cls) == null
                }
            if (successorAlive) return RunningState.ALIVE
            return verdictFor(gameClass, gameResumedAt, gameDestroy)
        }

        // No recorded game class (or it never resumed in the
        // window): judge the foreground class itself.
        val fgDestroy = destroyedAfterResume(fgClass) ?: return RunningState.ALIVE
        return verdictFor(fgClass, fgEvent.timeMs, fgDestroy)
    }

    /**
     * One-line liveness evidence for the RiftResume log: the
     * values the verdict was computed from, so a wrong verdict
     * on-device names its inputs instead of failing silently.
     */
    fun livenessSummary(
        events: List<PlaySessions.Event>,
        pkg: String,
        gameClass: String?,
        launchedMs: Long,
        frontendClass: String?,
    ): String {
        val pkgEvents = events.filter {
            it.packageName == pkg && it.timeMs >= launchedMs - 5_000
        }
        fun lastOf(type: Int): PlaySessions.Event? =
            pkgEvents.filter { it.type == type }.maxByOrNull { it.timeMs }
        val r = lastOf(PlaySessions.RESUMED)
        val d = lastOf(PlaySessions.DESTROYED)
        val s = lastOf(PlaySessions.STOPPED)
        return "pkg=$pkg gameClass=$gameClass frontend=$frontendClass " +
            "lastResumed=${r?.className}@${r?.timeMs} " +
            "lastDestroy=${d?.className}@${d?.timeMs} " +
            "lastStopped=${s?.className}@${s?.timeMs} events=${pkgEvents.size}"
    }

    /**
     * After a resume intent fires: did the game activity come
     * forward, or did the emulator frontend cold-start instead?
     * The LATEST resumed class after the attempt decides: a task
     * bring-forward can transiently resume the frontend before
     * the game activity lands on top, and the reverse order
     * (game, then frontend) is the frontend winning. Single-
     * activity packages (game class == frontend class) cannot be
     * told apart by class, so any resume counts.
     */
    fun coldVerdict(
        events: List<PlaySessions.Event>,
        pkg: String,
        gameClass: String?,
        frontendClass: String?,
        attemptMs: Long,
    ): ColdVerdict {
        val after = events.filter {
            it.packageName == pkg && it.type == PlaySessions.RESUMED && it.timeMs >= attemptMs - 500
        }
        if (after.isEmpty()) return ColdVerdict.INCONCLUSIVE
        if (gameClass == null || gameClass == frontendClass) return ColdVerdict.RESUMED_GAME
        val latest = after.maxByOrNull { it.timeMs } ?: return ColdVerdict.INCONCLUSIVE
        return when (latest.className) {
            gameClass -> ColdVerdict.RESUMED_GAME
            frontendClass -> ColdVerdict.COLD_FRONTEND
            else -> ColdVerdict.INCONCLUSIVE
        }
    }

    /**
     * Per-emulator bring-forward opt-out key: package + game
     * class whose launcher-intent bring-forward verified as a
     * frontend cold start. Versioned (v3): the opt-out now
     * reorders the resume plan (game-activity step first)
     * instead of blocking resume, so v2 keys learned under
     * the old block-resume semantics no longer match.
     */
    fun optOutKey(pkg: String, gameClass: String?): String = "v3|$pkg|${gameClass ?: ""}"

    /**
     * Should tapping [tappedKey] resume the tracked session
     * instead of cold-launching? Game identity ONLY: the tapped
     * key must be the session's own target. Matching by package
     * alone hijacked cold launches — tapping a different game
     * on the same emulator took the resume path and landed on
     * the emulator frontend instead of launching that game
     * (Chris's Odin test, Dec 14, 2026). [tappedPackage] is kept
     * for call-site compatibility and no longer matches.
     * [optOuts] no longer blocks resume: it reorders
     * [resumePlan] for emulators whose launcher bring-forward
     * cold-starts.
     */
    fun shouldResume(
        session: PlaySession?,
        tappedKey: String?,
        tappedPackage: String?,
        state: RunningState,
        optOuts: Set<String>,
    ): Boolean {
        if (session == null) return false
        session.packageName ?: return false
        if (tappedKey == null || tappedKey != session.targetKey) return false
        // A wrong resume (landing on the emulator frontend) is
        // worse than a cold launch: only attempt resume with
        // positive liveness evidence and a recorded game
        // class to verify against. UNKNOWN liveness (no usage
        // access, no events, uncorroborated fresh destroy) or
        // an unrecorded game class cold-launches normally.
        if (state != RunningState.ALIVE) return false
        if (session.gameActivityClass == null) return false
        return true
    }

    /** One step of the Tier-2 resume plan, in firing order. */
    enum class ResumeTarget { GAME_ACTIVITY, FRONTEND_TASK }

    /**
     * Tier-2 (unprivileged) resume order. FRONTEND_TASK is the
     * task bring-forward: the package's launcher intent with
     * FLAG_ACTIVITY_NEW_TASK only — Android brings the
     * existing task forward with its stack as-is, surfacing
     * the game activity on top, the way Recents does.
     * REORDER_TO_FRONT / CLEAR_TOP on that intent were #110's
     * bug: they pull the named frontend activity to the top
     * of its task. GAME_ACTIVITY is the explicit game-class
     * intent (NEW_TASK | REORDER_TO_FRONT) that pulls the
     * running game instance back to the top when the
     * bring-forward surfaced the frontend instead. Default
     * order is bring-forward first, verified after firing;
     * an emulator whose bring-forward verified as a cold
     * start ([optOutKey] learned) goes game-activity first.
     * Single-activity packages only get the bring-forward:
     * the launcher activity is the game activity.
     */
    fun resumePlan(
        gameClass: String?,
        frontendClass: String?,
        bringForwardOptedOut: Boolean = false,
    ): List<ResumeTarget> =
        if (gameClass != null && gameClass != frontendClass) {
            if (bringForwardOptedOut) {
                listOf(ResumeTarget.GAME_ACTIVITY, ResumeTarget.FRONTEND_TASK)
            } else {
                listOf(ResumeTarget.FRONTEND_TASK, ResumeTarget.GAME_ACTIVITY)
            }
        } else {
            listOf(ResumeTarget.FRONTEND_TASK)
        }

    /**
     * Should the suspend seal arm on this regain? Yes exactly
     * when Rift was left from inside the tracked session
     * ([leftKey] recorded on pause) and that session is still
     * the tracked one. Independent of any resume attempt's
     * outcome in between; a dead-task verdict at regain folds
     * the session only after the seal has played (the game
     * was alive when the user left it).
     */
    fun shouldArmSeal(leftKey: String?, session: PlaySession?): Boolean {
        if (session == null || session.packageName == null) return false
        return leftKey != null && leftKey == session.targetKey
    }

    /**
     * Leave-time evidence for the seal, captured when Rift is
     * left from inside the tracked game (launch, resume dive,
     * or ON_PAUSE while the session is unsuspended). The seal
     * arms from this snapshot on regain — never from the
     * post-return liveness verdict, so a verdict change after
     * return cannot suppress a seal the leave already earned
     * (fix #3: Chris's Dec 15 test came home to cracks but no
     * seal, then the session folded).
     */
    data class LeaveSnapshot(
        val targetKey: String,
        val packageName: String?,
        val taskId: Int,
        val leftAtUptimeMs: Long,
        /** True when the session was already suspended in Rift at capture (not in the game). */
        val wasSuspended: Boolean,
    )

    fun shouldArmSeal(snapshot: LeaveSnapshot?, session: PlaySession?): Boolean {
        if (session == null || session.packageName == null) return false
        if (snapshot == null || snapshot.wasSuspended) return false
        return snapshot.targetKey == session.targetKey
    }

    // ---- fix #3: fold decisions need positive, confirmed proof ----

    /** One Tier 1 snapshot read's answer about the session task. */
    enum class Tier1Read { PRESENT, ABSENT, INVALID }

    /**
     * The fold decision for one liveness resolution. [fold] is
     * true only on positive proof of death confirmed by a
     * second read after a grace interval; anything weaker
     * keeps the session (and its painted cracks) and reports
     * [RunningState.UNKNOWN] or ALIVE. [reason] names the
     * deciding signals for the diagnostics readout.
     */
    data class LivenessDecision(
        val state: RunningState,
        val fold: Boolean,
        val reason: String,
    )

    /**
     * Decide liveness from up to two Tier 1 snapshot reads and
     * up to two Tier 2 (UsageStats) reads.
     *
     * Rules (fix #3, from Chris's Dec 15 Odin verdict — the
     * Xendroid task was alive in Recents while #113 folded
     * the session seconds after Home):
     * - A Tier 1 PRESENT on either read is ALIVE, full stop.
     * - Tier 1 ABSENT folds only when a second valid snapshot
     *   also reads ABSENT *and* Tier 2 does not read ALIVE on
     *   either read. ABSENT + Tier 2 ALIVE is a conflict
     *   (snapshot identity mismatch vs. live activity events):
     *   UNKNOWN, never fold.
     * - An INVALID Tier 1 read (helper error, empty snapshot,
     *   timeout) is no evidence at all; Tier 2 decides, and
     *   Tier 2 DEAD folds only when confirmed by a second
     *   DEAD read.
     * - A single unconfirmed ABSENT/DEAD is UNKNOWN: the
     *   caller keeps the session painted and re-checks.
     */
    fun decideFold(
        tier1First: Tier1Read,
        tier1Second: Tier1Read?,
        tier2First: RunningState,
        tier2Second: RunningState?,
    ): LivenessDecision {
        if (tier1First == Tier1Read.PRESENT || tier1Second == Tier1Read.PRESENT) {
            return LivenessDecision(RunningState.ALIVE, fold = false, reason = "tier1 task present")
        }
        val tier2Alive = tier2First == RunningState.ALIVE || tier2Second == RunningState.ALIVE
        if (tier2Alive) {
            return LivenessDecision(
                RunningState.ALIVE, fold = false,
                reason = "tier2 alive (tier1=$tier1First/$tier1Second)",
            )
        }
        val tier1AbsentConfirmed =
            tier1First == Tier1Read.ABSENT && tier1Second == Tier1Read.ABSENT
        if (tier1AbsentConfirmed) {
            return LivenessDecision(
                RunningState.DEAD, fold = true,
                reason = "tier1 task absent on two valid snapshots, tier2 not alive",
            )
        }
        val tier1Usable = tier1First != Tier1Read.INVALID || tier1Second == Tier1Read.ABSENT
        if (!tier1Usable) {
            // Tier 1 gave no usable evidence: Tier 2 decides,
            // and only a confirmed DEAD folds.
            return if (tier2First == RunningState.DEAD && tier2Second == RunningState.DEAD) {
                LivenessDecision(
                    RunningState.DEAD, fold = true,
                    reason = "tier2 dead confirmed on second read (tier1 invalid)",
                )
            } else {
                LivenessDecision(
                    RunningState.UNKNOWN, fold = false,
                    reason = "tier1 invalid, tier2=$tier2First/$tier2Second unconfirmed",
                )
            }
        }
        return LivenessDecision(
            RunningState.UNKNOWN, fold = false,
            reason = "death unconfirmed tier1=$tier1First/$tier1Second tier2=$tier2First/$tier2Second",
        )
    }

    /**
     * The verdict the UI paints after a resolution: UNKNOWN
     * never overwrites the last-known verdict, so cracks for
     * a session that was ALIVE when Rift left stay painted
     * until death is positively confirmed.
     */
    fun paintedState(lastKnown: RunningState, decision: LivenessDecision): RunningState =
        if (decision.state == RunningState.UNKNOWN) lastKnown else decision.state

    /**
     * Should a tap on [tappedKey] attempt resume? Fix #3: the
     * gate is identity plus any positive evidence — a Tier 1
     * task match, the last-known ALIVE verdict, or a Tier 2
     * ALIVE. #113 gated the tap on a fresh Tier 2 read alone,
     * so a lagged/misread UsageStats verdict cold-launched
     * (restarted) a game whose task Recents could still
     * restore, even with Tier 1 on. A recorded game class is
     * required only for the Tier 2 intent path's
     * verification; a Tier 1 task match attempts resume
     * without one (setFocusedTask needs no class).
     */
    fun shouldAttemptResume(
        session: PlaySession?,
        tappedKey: String?,
        tier1TaskPresent: Boolean,
        lastKnown: RunningState,
        tier2: RunningState,
    ): Boolean = shouldAttemptResume(
        session, tappedKey, tier1TaskPresent, lastKnown, tier2,
        hasLeaveEvidence = false,
    )

    /**
     * Fix #4: leave evidence (Rift was left from inside this
     * session's game) is positive evidence too. Chris's Dec 15
     * 9:09 PM diagnostics showed both tiers blind on the Odin
     * (Tier 1 snapshot threw NoSuchMethodException, Tier 2 saw
     * zero UsageStats events), so lastKnown never reached
     * ALIVE and the tap gate cold-launched a game Recents
     * could still restore. With leave evidence and no
     * confirmed death, attempt the resume — the bring-forward
     * verification and cold-start fallback sort out a wrong
     * attempt, and identity still gates everything.
     */
    fun shouldAttemptResume(
        session: PlaySession?,
        tappedKey: String?,
        tier1TaskPresent: Boolean,
        lastKnown: RunningState,
        tier2: RunningState,
        hasLeaveEvidence: Boolean,
        cracksPainted: Boolean = false,
    ): Boolean {
        if (session == null || session.packageName == null) return false
        if (tappedKey == null || tappedKey != session.targetKey) return false
        if (tier1TaskPresent) return true
        val deathConfirmed = lastKnown == RunningState.DEAD || tier2 == RunningState.DEAD
        // Cracks mean this game is still the resume target. Attempt
        // the dive unless death is confirmed, even when both liveness
        // tiers are blind. Bring-forward verification still runs.
        if (cracksPainted && !deathConfirmed) return true
        // A missing game class used to refuse the resume even while
        // cracks were painted. Jump Back In then cold-launched and
        // skipped the launch animation. Attempt the resume unless
        // death is confirmed; bring-forward verification still runs.
        if (session.gameActivityClass == null) {
            return !deathConfirmed
        }
        if (lastKnown == RunningState.ALIVE || tier2 == RunningState.ALIVE) return true
        return hasLeaveEvidence && !deathConfirmed
    }

    /** Delay before the resume intent, matching the pre-#247 handoff. */
    fun diveFireDelayMs(reduced: Boolean, canOverlay: Boolean): Long = when {
        reduced -> 0L
        canOverlay -> ResumeMath.DIVE_FIRE_MS.toLong()
        else -> ResumeMath.DIVE_FIRE_FALLBACK_MS.toLong()
    }

    /**
     * Jump Back In and library taps must resume the stored session
     * even when the tapped id and the session key use different
     * prefixes for the same game or package.
     */
    fun resumeTapKey(
        session: PlaySession?,
        tappedKey: String?,
        tappedPackage: String?,
    ): String? {
        if (session == null || tappedKey == null) return tappedKey
        if (tappedKey == session.targetKey) return tappedKey
        val sessionPkg = session.packageName
        if (tappedPackage != null && tappedPackage == sessionPkg) {
            val tappedBare = tappedKey.removePrefix("game:").removePrefix("app:")
            val sessionBare = session.targetKey.removePrefix("game:").removePrefix("app:")
            if (tappedBare == sessionBare || tappedKey == "app:$sessionPkg" || session.targetKey == "app:$sessionPkg") {
                return session.targetKey
            }
        }
        return tappedKey
    }

    // ---- fix #4: UNKNOWN paints, Tier 2 cross-check, seal gating ----

    /**
     * Should the cracks paint for a suspended session? Fix #4:
     * yes unless death is positively confirmed. #116 required
     * ALIVE or a prior ALIVE verdict, but on Chris's Odin both
     * tiers were blind (Tier 1 snapshot NoSuchMethodException,
     * Tier 2 zero events), so neither ever landed: the seal
     * kept the indicator up for ~1 s, then the seal clear
     * unpainted live cracks. A suspended session exists
     * because Rift left it running and no fold has confirmed
     * its death — that is exactly the state the cracks mean.
     * Folding ends the session, which unpaints by itself.
     */
    fun shouldPaintCracks(suspended: Boolean, state: RunningState): Boolean =
        suspended && state != RunningState.DEAD

    /**
     * Tier 2 verdict with the UsageStats aggregate cross-check
     * (fix #4). [eventsVerdict] is [runningState]'s verdict
     * over class events. [lastTimeUsedMs] is the package's
     * lastTimeUsed from queryUsageStats(INTERVAL_BEST) — proof
     * the package was foreground during the session. It is
     * alive evidence ONLY: it can upgrade UNKNOWN to ALIVE
     * when the package was used at/after launch and no
     * recorded-class destroy postdates that use; it never
     * overrides an event-proven DEAD and never proves death.
     * Chris's diagnostics showed events=0 for Xendroid while
     * the game sat alive in Recents — the event stream alone
     * cannot be Tier 2's only signal.
     */
    fun tier2Verdict(
        eventsVerdict: RunningState,
        lastTimeUsedMs: Long?,
        launchedMs: Long,
        lastDestroyMs: Long?,
    ): RunningState {
        if (eventsVerdict != RunningState.UNKNOWN) return eventsVerdict
        if (lastTimeUsedMs == null || lastTimeUsedMs < launchedMs) {
            return RunningState.UNKNOWN
        }
        if (lastDestroyMs != null && lastDestroyMs > lastTimeUsedMs) {
            return RunningState.UNKNOWN
        }
        return RunningState.ALIVE
    }

    /** How long an armed seal waits for its tile to become visible. */
    const val SEAL_VISIBLE_WINDOW_MS = 10_000L

    enum class SealGate { START, WAIT, EXPIRED }

    /**
     * Seal visibility gate (fix #4). The seal clock starts
     * when the tile is actually composed on screen
     * ([visibleStartMs] > 0), not at ON_RESUME: #116's seal
     * "played" at elapsedMs=2324 with nothing seen because
     * its 650 ms window ran during the Home transition and
     * the liveness resolution. An armed seal whose tile
     * never becomes visible within [SEAL_VISIBLE_WINDOW_MS]
     * (another home page) expires and is logged, not played
     * invisibly.
     */
    fun sealGate(armedAtMs: Long, visibleStartMs: Long, nowMs: Long): SealGate = when {
        armedAtMs <= 0L -> SealGate.EXPIRED
        visibleStartMs > 0L -> SealGate.START
        nowMs - armedAtMs >= SEAL_VISIBLE_WINDOW_MS -> SealGate.EXPIRED
        else -> SealGate.WAIT
    }

    /** Total suspended (backgrounded-in-Rift) time inside a session. */
    fun suspendedMs(session: PlaySession, nowMs: Long): Long {
        val open = if (session.suspendedAtEpochMs > 0) {
            (nowMs - session.suspendedAtEpochMs).coerceAtLeast(0)
        } else 0L
        return session.suspendedTotalMs + open
    }
}

/** One task from a Tier 1 snapshot, as pure data for matching. */
data class TaskSnapshot(
    val taskId: Int,
    val basePackage: String?,
    val baseClass: String?,
    val topClass: String?,
    val focused: Boolean,
    val numActivities: Int,
)

/**
 * Which snapshot task hosts the session. Pure so the identity
 * rules are unit tested (fix #3: #113's matcher required the
 * task's top to equal the recorded game/frontend class, so a
 * task whose top activity was neither — an emulator game
 * activity class the session never recorded — read as
 * "task gone" and folded a live session).
 *
 * Order: the bound taskId (task ids are unique; a bound id
 * present in the snapshot IS the session's task even if its
 * parsed base package looks off), then the package's only
 * task, then a unique top-class candidate. Ambiguity never
 * guesses.
 */
object TaskMatching {

    fun match(tasks: List<TaskSnapshot>, session: PlaySession): TaskSnapshot? {
        val pkg = session.packageName ?: return null
        if (session.taskId >= 0) {
            tasks.firstOrNull { it.taskId == session.taskId }?.let { return it }
        }
        val pkgTasks = tasks.filter { it.basePackage == pkg }
        if (pkgTasks.size == 1) return pkgTasks.single()
        val candidates = pkgTasks.filter {
            it.topClass == session.gameActivityClass || it.topClass == session.frontendClass
        }
        return candidates.singleOrNull()
    }

    /** Diagnostics one-liner: every task of [pkg] in the snapshot. */
    fun describePackageTasks(tasks: List<TaskSnapshot>, pkg: String?): String {
        val pkgTasks = tasks.filter { it.basePackage == pkg }
        if (pkgTasks.isEmpty()) return "pkgTasks=none total=${tasks.size}"
        return pkgTasks.joinToString(prefix = "pkgTasks=[", postfix = "]") {
            "id=${it.taskId} base=${it.baseClass} top=${it.topClass} focused=${it.focused} acts=${it.numActivities}"
        }
    }
}

/**
 * Parser for `dumpsys activity recents` output (fix #4 Tier 1
 * fallback). Chris's Dec 15 diagnostics proved the helper's
 * IActivityTaskManager.getTasks(int) reflection throws
 * NoSuchMethodException on the Odin — that 1-arg signature
 * was removed in Android 12 — so every Tier 1 read was
 * INVALID. The dumpsys route needs no hidden-API signature:
 * the helper (and the client, via the same root bridge) can
 * always run it. Pure so the parsing is unit tested against
 * fixture dumps.
 *
 * Recents dump shape (Android 13/14, abridged):
 * ```
 *   * Recent #0: Task{8f3a1b2 #123 type=standard A=10123:xendroid.compose.fork U=0 ...}
 *     mLastPausedActivity: ActivityRecord{...}
 *     mTopActivity=ComponentInfo{xendroid.compose.fork/xendroid.compose.MainActivity}
 *     intent={flg=0x... cmp=xendroid.compose.fork/.MainActivity}
 *     Activities=[ActivityRecord{...}, ActivityRecord{...}]
 * ```
 * A task counts as focused when it carries a resumed
 * activity (mResumedActivity / topResumedActivity lines).
 */
object DumpsysRecentsParser {

    private val taskHeader = Regex("""Recent #\d+:\s*Task\{[^}]*#(\d+)""")
    private val taskAffinity = Regex("""\bA=\d+:([A-Za-z0-9_.]+)""")
    private val topActivity = Regex("""(?:mTopActivity|topActivity)=ComponentInfo\{([^}/]+)/([^}]+)\}""")
    private val intentComponent = Regex("""\bcmp=([A-Za-z0-9_.]+)/([A-Za-z0-9_.$]+)""")
    private val resumedActivity = Regex("""(?:mResumedActivity|topResumedActivity)[:=]""")

    fun parse(dump: String): List<TaskSnapshot> {
        if (dump.isBlank()) return emptyList()
        val out = ArrayList<TaskSnapshot>()
        var taskId: Int? = null
        var pkg: String? = null
        var topClass: String? = null
        var baseClass: String? = null
        var focused = false
        var activities = 0

        fun flush() {
            val id = taskId ?: return
            out += TaskSnapshot(
                taskId = id,
                basePackage = pkg,
                baseClass = baseClass,
                topClass = topClass,
                focused = focused,
                numActivities = activities,
            )
        }

        for (rawLine in dump.lineSequence()) {
            val line = rawLine.trim()
            val header = taskHeader.find(line)
            if (header != null) {
                flush()
                taskId = header.groupValues[1].toIntOrNull()
                pkg = taskAffinity.find(line)?.groupValues?.get(1)
                topClass = null
                baseClass = null
                focused = false
                activities = 0
                continue
            }
            if (taskId == null) continue
            topActivity.find(line)?.let { m ->
                if (pkg == null) pkg = m.groupValues[1]
                topClass = expandClass(m.groupValues[1], m.groupValues[2])
            }
            if (baseClass == null) {
                intentComponent.find(line)?.let { m ->
                    if (pkg == null) pkg = m.groupValues[1]
                    baseClass = expandClass(m.groupValues[1], m.groupValues[2])
                }
            }
            if (resumedActivity.containsMatchIn(line) &&
                !line.contains("null")
            ) {
                focused = true
            }
            if (line.startsWith("Activities=[")) {
                activities = line.countOccurrences("ActivityRecord{")
            }
        }
        flush()
        return out
    }

    /** "xendroid.compose.fork/.MainActivity" -> full class name. */
    private fun expandClass(pkg: String, cls: String): String =
        if (cls.startsWith(".")) pkg + cls else cls

    private fun String.countOccurrences(needle: String): Int {
        var count = 0
        var idx = indexOf(needle)
        while (idx >= 0) {
            count++
            idx = indexOf(needle, idx + needle.length)
        }
        return count
    }
}
