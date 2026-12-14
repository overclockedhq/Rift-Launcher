package com.overclocked.launcher.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.random.Random

/**
 * Shared GitHub API budget (0.5.7). Rift polls api.github.com
 * unauthenticated, which GitHub caps at 60 requests/hour/IP —
 * and EVERY request counts, including 304s: the conditional-
 * request exemption applies only to authorized requests, a fact
 * the pre-0.5.7 code got wrong (the Dec 13 "Couldn't reach
 * GitHub" failure: one alerts poll cost 35 counted requests,
 * DownloadsHub re-fetched the same 14 emulator repos, and one
 * Refresh tap cost ~49 of the 60).
 *
 * Every api.github.com call in Rift now goes through [get]:
 * - the x-ratelimit headers of every response are recorded, so
 *   the budget state is always GitHub's own numbers;
 * - automatic polls stop at a reserve floor, keeping headroom
 *   for manual checks; manual checks may spend the reserve but
 *   never spend into a known-empty budget (they report the
 *   reset time instead);
 * - concurrency is capped at [MAX_CONCURRENT] with a small
 *   start jitter, so a 35-repo poll is a paced stream, not a
 *   burst;
 * - failures come back typed ([GhResult]) so callers can say
 *   "rate limited, resumes at 3:42 PM" instead of one catch-all
 *   connection error.
 *
 * Non-GitHub hosts (Eden's Forgejo) bypass the budget entirely —
 * different server, different limits — but share the concurrency
 * cap so a poll still paces itself.
 */
object GitHubBudget {

    private const val TAG = "GitHubBudget"

    /** Unauthenticated api.github.com allowance per hour per IP. */
    const val HOURLY_LIMIT = 60

    /** Requests automatic polls must leave untouched for manual checks. */
    const val AUTO_RESERVE = 12

    /** Max simultaneous GitHub requests across every caller. */
    const val MAX_CONCURRENT = 4

    private val semaphore = Semaphore(MAX_CONCURRENT)

    private val REMAINING_KEY = intPreferencesKey("gh_budget_remaining")
    private val LIMIT_KEY = intPreferencesKey("gh_budget_limit")
    private val RESET_AT_KEY = longPreferencesKey("gh_budget_reset_at_ms")
    private val UPDATED_AT_KEY = longPreferencesKey("gh_budget_updated_at_ms")

    /** GitHub's last-reported budget, as Rift knows it. */
    data class BudgetState(
        /** Requests left in the window; -1 = never observed. */
        val remaining: Int = -1,
        val limit: Int = HOURLY_LIMIT,
        /** When the window refills (epoch ms); 0 = unknown. */
        val resetAtMs: Long = 0L,
        /** When these numbers were observed; 0 = never. */
        val updatedAtMs: Long = 0L,
    ) {
        /** True when the budget is known-empty and the reset is still ahead. */
        fun exhausted(now: Long = System.currentTimeMillis()): Boolean =
            remaining == 0 && resetAtMs > now

        /**
         * Requests usable right now. Past the reset time the
         * window has refilled, so the stale count reads as the
         * full limit until the next response corrects it.
         */
        fun effectiveRemaining(now: Long = System.currentTimeMillis()): Int = when {
            remaining < 0 -> limit
            resetAtMs in 1..now -> limit
            else -> remaining
        }
    }

    /** One GitHub (or Forgejo) GET's typed outcome. */
    sealed interface GhResult {
        /** HTTP 200 with the body and the response ETag, if any. */
        data class Ok(val body: String, val etag: String?) : GhResult

        /** HTTP 304: the caller's ETag is still current. Costs 1 request (unauthenticated). */
        data object NotModified : GhResult

        /**
         * The hourly budget is spent; [resetAtMs] is when it
         * refills. [spent] is false when Rift declined to spend
         * a request it knew would fail (or an automatic poll
         * stopped at the reserve floor).
         */
        data class RateLimited(val resetAtMs: Long, val spent: Boolean) : GhResult

        /** Any other HTTP status. */
        data class HttpError(val code: Int) : GhResult

        /** No HTTP answer at all (offline, DNS, timeout). */
        data object NetworkError : GhResult
    }

    fun stateFlow(context: Context): Flow<BudgetState> =
        context.downloadsDataStore.data.map { prefs ->
            BudgetState(
                remaining = prefs[REMAINING_KEY] ?: -1,
                limit = prefs[LIMIT_KEY] ?: HOURLY_LIMIT,
                resetAtMs = prefs[RESET_AT_KEY] ?: 0L,
                updatedAtMs = prefs[UPDATED_AT_KEY] ?: 0L,
            )
        }

    suspend fun state(context: Context): BudgetState = stateFlow(context).first()

    /**
     * Can a [cost]-request operation run? Automatic work must
     * leave [AUTO_RESERVE] requests for manual checks; manual
     * work may spend down to zero but not into a known-empty
     * budget. Unknown state (never observed, or past reset)
     * always allows — the response will teach us the numbers.
     */
    suspend fun canAfford(context: Context, cost: Int, manual: Boolean): Boolean {
        val s = state(context)
        if (s.exhausted()) return false
        val remaining = s.effectiveRemaining()
        return if (manual) remaining >= 1 else remaining - cost >= AUTO_RESERVE
    }

    /**
     * One paced, budget-gated GET. Sends If-None-Match when
     * [etag] is given. Records rate-limit headers on every
     * api.github.com response. Blocking IO — call from an IO
     * dispatcher.
     */
    suspend fun get(
        context: Context,
        url: String,
        etag: String? = null,
        manual: Boolean = false,
    ): GhResult {
        val isGitHub = url.startsWith("https://api.github.com/")
        if (isGitHub) {
            val s = state(context)
            if (s.exhausted()) {
                Log.i(TAG, "budget empty until ${s.resetAtMs}; not spending on $url")
                return GhResult.RateLimited(s.resetAtMs, spent = false)
            }
            if (!manual && s.effectiveRemaining() - 1 < AUTO_RESERVE) {
                Log.i(TAG, "automatic request held at reserve floor (${s.effectiveRemaining()} left)")
                return GhResult.RateLimited(s.resetAtMs, spent = false)
            }
        }
        return semaphore.withPermit {
            // Small start jitter so capped concurrency still
            // reads as a stream, not a synchronized burst.
            delay(Random.nextLong(0, 150))
            fetch(context, url, etag, isGitHub)
        }
    }

    private suspend fun fetch(
        context: Context,
        url: String,
        etag: String?,
        isGitHub: Boolean,
    ): GhResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Rift-Launcher")
            if (etag != null) connection.setRequestProperty("If-None-Match", etag)
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            val code = connection.responseCode
            if (isGitHub) recordHeaders(context, connection)
            when (code) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> GhResult.NotModified
                HttpURLConnection.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    GhResult.Ok(body, connection.getHeaderField("ETag"))
                }
                HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                    val s = state(context)
                    if (isGitHub && (s.remaining == 0 || code == 429)) {
                        Log.w(TAG, "GitHub rate limited (HTTP $code); reset at ${s.resetAtMs}")
                        GhResult.RateLimited(s.resetAtMs, spent = true)
                    } else {
                        Log.w(TAG, "HTTP $code for $url")
                        GhResult.HttpError(code)
                    }
                }
                else -> {
                    Log.w(TAG, "HTTP $code for $url")
                    GhResult.HttpError(code)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "GET failed for $url: ${e.message}")
            GhResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    /** Persist x-ratelimit-* from one response (absent headers leave state untouched). */
    private suspend fun recordHeaders(context: Context, connection: HttpURLConnection) {
        val remaining = connection.getHeaderField("x-ratelimit-remaining")?.toIntOrNull() ?: return
        val limit = connection.getHeaderField("x-ratelimit-limit")?.toIntOrNull() ?: HOURLY_LIMIT
        val resetSec = connection.getHeaderField("x-ratelimit-reset")?.toLongOrNull() ?: 0L
        context.downloadsDataStore.edit { prefs ->
            prefs[REMAINING_KEY] = remaining
            prefs[LIMIT_KEY] = limit
            prefs[RESET_AT_KEY] = resetSec * 1000L
            prefs[UPDATED_AT_KEY] = System.currentTimeMillis()
        }
    }
}
