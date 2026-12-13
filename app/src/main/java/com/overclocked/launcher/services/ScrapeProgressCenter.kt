package com.overclocked.launcher.services

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Live scrape progress shown inside Rift's notification center
 * (Chris, Dec 12): a bulk scrape keeps running in the background
 * after the user leaves the artwork screen, so the panel carries
 * an internal progress item — percentage + bar — while it runs.
 * Selecting it returns to the SteamGridDB artwork screen.
 *
 * This is an internal item model, not an Android system
 * notification: the panel renders it above the posted
 * notifications. In-memory only; nothing leaves the device.
 */
object ScrapeProgressCenter {

    data class Item(
        val runId: Long,
        val title: String,
        /** Current step, e.g. the game being scraped. */
        val detail: String,
        val done: Int,
        val total: Int,
        val running: Boolean,
        /** False when the run ended on an error (e.g. key rejected). */
        val finishedOk: Boolean = true,
    ) {
        val percent: Int get() = if (total <= 0) 0 else (done * 100 / total).coerceIn(0, 100)
        val fraction: Float get() = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)
    }

    private val _item = MutableStateFlow<Item?>(null)
    val item: StateFlow<Item?> = _item

    private var nextRunId = 1L

    /** Begin a run; returns its id so stale updates can't clobber a newer run. */
    fun start(title: String, total: Int): Long {
        val id = nextRunId++
        _item.value = Item(id, title, "", 0, total.coerceAtLeast(0), running = true)
        return id
    }

    fun update(runId: Long, done: Int, detail: String) {
        val cur = _item.value ?: return
        if (cur.runId != runId || !cur.running) return
        _item.value = cur.copy(done = done.coerceIn(0, cur.total.coerceAtLeast(done)), detail = detail)
    }

    /** Mark the run finished; the caller clears it after a short linger. */
    fun finish(runId: Long, detail: String, ok: Boolean = true) {
        val cur = _item.value ?: return
        if (cur.runId != runId) return
        _item.value = cur.copy(done = if (ok) cur.total else cur.done, detail = detail, running = false, finishedOk = ok)
    }

    fun clear(runId: Long) {
        if (_item.value?.runId == runId) _item.value = null
    }
}
