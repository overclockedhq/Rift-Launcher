package com.overclocked.launcher.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * Concurrent downloads (Dec 16, 2026): the queue caps parallel
 * downloads at [DownloadManager.MAX_CONCURRENT], extra work waits
 * as QUEUED and starts as slots free, cancel frees its slot, a
 * failure never touches its neighbours, and re-enqueueing an
 * active id is a no-op. The manager core is pure coroutines — the
 * fake blocks here stand in for the real APK/zip fetches.
 */
class DownloadManagerTest {

    private suspend fun awaitStatus(id: String, status: DownloadManager.Status) {
        withTimeout(5_000) {
            while (DownloadManager.task(id)?.status != status) delay(10)
        }
    }

    @Test
    fun `at most three downloads run at once and the rest queue`() = runBlocking {
        val running = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val gate = CompletableDeferred<Unit>()
        val ids = (1..5).map { n ->
            DownloadManager.enqueue("test-cap-$n", DownloadManager.Kind.EMULATOR, "T$n") {
                val now = running.incrementAndGet()
                peak.updateAndGet { maxOf(it, now) }
                gate.await()
                running.decrementAndGet()
                "loc-$n"
            }
        }
        // Three start, two wait.
        withTimeout(5_000) {
            while (ids.count { DownloadManager.task(it)?.status == DownloadManager.Status.DOWNLOADING } < 3) delay(10)
        }
        assertEquals(2, ids.count { DownloadManager.task(it)?.status == DownloadManager.Status.QUEUED })
        gate.complete(Unit)
        ids.forEach { awaitStatus(it, DownloadManager.Status.DONE) }
        assertEquals(DownloadManager.MAX_CONCURRENT, peak.get())
        ids.forEach { assertEquals("loc-${it.removePrefix("test-cap-")}", DownloadManager.task(it)?.resultLocation) }
        ids.forEach { DownloadManager.dismiss(it) }
    }

    @Test
    fun `cancelling a download frees its slot for the queue`() = runBlocking {
        val gates = (1..4).associateWith { CompletableDeferred<Unit>() }
        val ids = (1..4).map { n ->
            DownloadManager.enqueue("test-cancel-$n", DownloadManager.Kind.DRIVER, "D$n") {
                gates.getValue(n).await()
                "done-$n"
            }
        }
        awaitStatus(ids[3], DownloadManager.Status.QUEUED)
        DownloadManager.cancel(ids[0])
        awaitStatus(ids[0], DownloadManager.Status.CANCELLED)
        // The queued fourth download takes the freed slot.
        awaitStatus(ids[3], DownloadManager.Status.DOWNLOADING)
        gates.values.forEach { it.complete(Unit) }
        awaitStatus(ids[1], DownloadManager.Status.DONE)
        awaitStatus(ids[2], DownloadManager.Status.DONE)
        awaitStatus(ids[3], DownloadManager.Status.DONE)
        assertEquals(DownloadManager.Status.CANCELLED, DownloadManager.task(ids[0])?.status)
        ids.forEach { DownloadManager.dismiss(it) }
    }

    @Test
    fun `cancelling a queued download never runs it`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val blockers = (1..3).map { n ->
            DownloadManager.enqueue("test-block-$n", DownloadManager.Kind.EMULATOR, "B$n") {
                gate.await()
                "loc"
            }
        }
        var ran = false
        val queued = DownloadManager.enqueue("test-never", DownloadManager.Kind.EMULATOR, "Never") {
            ran = true
            "loc"
        }
        awaitStatus(queued, DownloadManager.Status.QUEUED)
        DownloadManager.cancel(queued)
        awaitStatus(queued, DownloadManager.Status.CANCELLED)
        gate.complete(Unit)
        blockers.forEach { awaitStatus(it, DownloadManager.Status.DONE) }
        delay(100)
        assertTrue(!ran)
        assertEquals(DownloadManager.Status.CANCELLED, DownloadManager.task(queued)?.status)
        (blockers + queued).forEach { DownloadManager.dismiss(it) }
    }

    @Test
    fun `one failure leaves the others untouched`() = runBlocking {
        val ok1 = DownloadManager.enqueue("test-ok-1", DownloadManager.Kind.EMULATOR, "Ok1") { "a" }
        val bad = DownloadManager.enqueue("test-bad", DownloadManager.Kind.EMULATOR, "Bad") { null }
        val ok2 = DownloadManager.enqueue("test-ok-2", DownloadManager.Kind.EMULATOR, "Ok2") { "b" }
        awaitStatus(ok1, DownloadManager.Status.DONE)
        awaitStatus(bad, DownloadManager.Status.FAILED)
        awaitStatus(ok2, DownloadManager.Status.DONE)
        assertEquals("a", DownloadManager.task(ok1)?.resultLocation)
        assertEquals("b", DownloadManager.task(ok2)?.resultLocation)
        listOf(ok1, bad, ok2).forEach { DownloadManager.dismiss(it) }
    }

    @Test
    fun `re-enqueueing an active id is a no-op`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val runs = AtomicInteger(0)
        val first = DownloadManager.enqueue("test-dupe", DownloadManager.Kind.DRIVER, "Dupe") {
            runs.incrementAndGet()
            gate.await()
            "x"
        }
        awaitStatus(first, DownloadManager.Status.DOWNLOADING)
        val second = DownloadManager.enqueue("test-dupe", DownloadManager.Kind.DRIVER, "Dupe") {
            runs.incrementAndGet()
            "y"
        }
        assertEquals(first, second)
        gate.complete(Unit)
        awaitStatus(first, DownloadManager.Status.DONE)
        assertEquals(1, runs.get())
        assertEquals("x", DownloadManager.task(first)?.resultLocation)
        DownloadManager.dismiss(first)
    }

    @Test
    fun `progress is reported per download`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val id = DownloadManager.enqueue("test-progress", DownloadManager.Kind.EMULATOR, "Prog") { onProgress ->
            onProgress(25, 100)
            gate.await()
            onProgress(100, 100)
            "loc"
        }
        withTimeout(5_000) {
            while ((DownloadManager.task(id)?.progress ?: 0f) < 0.25f) delay(10)
        }
        assertEquals(DownloadManager.Status.DOWNLOADING, DownloadManager.task(id)?.status)
        gate.complete(Unit)
        awaitStatus(id, DownloadManager.Status.DONE)
        assertEquals(1f, DownloadManager.task(id)?.progress)
        DownloadManager.dismiss(id)
    }

    // ---- Bug 14: completion notices fire exactly once ----

    @Test
    fun `completion gate fires once per finished run`() {
        val gate = DownloadCompletionGate()
        assertTrue(gate.consume("drv:a", 1_000L))
        // Console re-entry observes the same DONE again: silent.
        assertFalse(gate.consume("drv:a", 1_000L))
        assertFalse(gate.consume("drv:a", 1_000L))
    }

    @Test
    fun `completion gate seeds a pre-existing finish without firing`() {
        val gate = DownloadCompletionGate()
        // First observed long after completion (console entry):
        // seeded, so no later observation can replay it.
        gate.seed("drv:b", 2_000L)
        assertFalse(gate.consume("drv:b", 2_000L))
    }

    @Test
    fun `completion gate fires again for a re-downloaded run`() {
        val gate = DownloadCompletionGate()
        assertTrue(gate.consume("drv:c", 3_000L))
        // Same id, new run, new finish timestamp.
        assertTrue(gate.consume("drv:c", 4_000L))
        assertFalse(gate.consume("drv:c", 4_000L))
    }

    @Test
    fun `completion gate reset forgets the id and zero never fires`() {
        val gate = DownloadCompletionGate()
        assertFalse(gate.consume("drv:d", 0L))
        assertTrue(gate.consume("drv:d", 5_000L))
        gate.reset("drv:d")
        assertTrue(gate.consume("drv:d", 5_000L))
    }

    @Test
    fun `manager completion notice is consumed once across re-observations`() = runBlocking {
        val id = DownloadManager.enqueue("test-notice", DownloadManager.Kind.DRIVER, "N") { "loc" }
        awaitStatus(id, DownloadManager.Status.DONE)
        val finishedAt = DownloadManager.task(id)?.finishedAtMs ?: 0L
        assertTrue(finishedAt > 0L)
        assertTrue(DownloadManager.consumeCompletionNotice(id, finishedAt))
        assertFalse(DownloadManager.consumeCompletionNotice(id, finishedAt))
        DownloadManager.dismiss(id)
    }

    @Test
    fun `a failed download can be retried by enqueueing again`() = runBlocking {
        val attempts = AtomicInteger(0)
        val id = DownloadManager.enqueue("test-retry", DownloadManager.Kind.EMULATOR, "Retry") {
            if (attempts.incrementAndGet() == 1) null else "second-try"
        }
        awaitStatus(id, DownloadManager.Status.FAILED)
        DownloadManager.enqueue(id, DownloadManager.Kind.EMULATOR, "Retry") {
            if (attempts.incrementAndGet() == 1) null else "second-try"
        }
        awaitStatus(id, DownloadManager.Status.DONE)
        assertEquals("second-try", DownloadManager.task(id)?.resultLocation)
        DownloadManager.dismiss(id)
    }
}
