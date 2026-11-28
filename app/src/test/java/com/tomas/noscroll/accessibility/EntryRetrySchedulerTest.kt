package com.tomas.noscroll.accessibility

import org.junit.Assert.*
import org.junit.Test

class EntryRetrySchedulerTest {
    private val a = EntryRetry.Candidate("com.instagram.android", 7)
    private val b = EntryRetry.Candidate("com.instagram.android", 8)

    private class Clock {
        var now = 0L
        val tasks = linkedMapOf<Runnable, Long>()
        val calls = mutableListOf<Pair<Long, EntryRetry.Candidate>>()
        var afterRetry: () -> Unit = {}
        val scheduler = EntryRetryScheduler({ now },
            { task, delay -> tasks[task] = now + delay },
            { task -> tasks.remove(task); Unit },
            { candidate -> calls += now to candidate; afterRetry() })

        fun until(time: Long) {
            while (true) {
                val next = tasks.minByOrNull { it.value } ?: break
                if (next.value > time) break
                now = next.value
                tasks.remove(next.key)
                next.key.run()
            }
            now = time
        }
    }

    @Test fun replacementCancelsAAndOldCallbackCannotCancelB() {
        val c = Clock()
        c.scheduler.updateCandidate(a)
        assertTrue(c.scheduler.requestNext())
        val old = c.tasks.keys.single()
        c.until(40)
        c.scheduler.updateCandidate(b)
        assertTrue(c.tasks.isEmpty())
        assertTrue(c.scheduler.requestNext())
        val current = c.tasks.keys.single()
        old.run() // El ejecutor ya podría haber extraído esta tarea antes de cancelarla.
        // EN: The executor may already have removed this task from its queue before cancellation.
        assertEquals(b, c.scheduler.candidate)
        assertTrue(c.scheduler.hasPending)
        assertSame(current, c.tasks.keys.single())
        assertTrue(c.calls.isEmpty())
        c.until(140)
        assertEquals(listOf(140L to b), c.calls)
        assertFalse(c.scheduler.hasPending)
    }

    @Test fun leavingAndReenteringSameWindowInvalidatesOldCallback() {
        val c = Clock()
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        val old = c.tasks.keys.single()
        c.until(50)
        c.scheduler.cancel()
        assertNull(c.scheduler.candidate)
        assertFalse(c.scheduler.hasPending)
        assertTrue(c.tasks.isEmpty())
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        val current = c.tasks.keys.single()
        old.run()
        assertTrue(c.calls.isEmpty())
        assertSame(current, c.tasks.keys.single())
        assertTrue(c.scheduler.hasPending)
        c.until(150)
        assertEquals(listOf(150L to a), c.calls)
    }

    @Test fun repeatedEventsKeepOneTaskAndOriginalDeadlines() {
        val c = Clock()
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        val first = c.tasks.keys.single()
        c.until(70)
        repeat(10) {
            c.scheduler.updateCandidate(a)
            assertTrue(c.scheduler.requestNext())
        }
        assertSame(first, c.tasks.keys.single())
        assertEquals(100L, c.tasks.values.single())
        c.afterRetry = { c.scheduler.requestNext(); Unit }
        c.until(600)
        assertEquals(listOf(100L, 250L, 500L), c.calls.map { it.first })
        assertFalse(c.scheduler.hasPending)
        assertTrue(c.tasks.isEmpty())
    }

    @Test fun exhaustedCandidateCannotCreateAnIdleWatchdog() {
        val c = Clock()
        c.afterRetry = { c.scheduler.requestNext(); Unit }
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        c.until(60_000)
        assertEquals(3, c.calls.size)
        repeat(100) {
            c.scheduler.updateCandidate(a)
            assertFalse(c.scheduler.requestNext())
        }
        c.until(120_000)
        assertEquals(3, c.calls.size)
        assertTrue(c.tasks.isEmpty())
        assertFalse(c.scheduler.hasPending)
    }

    @Test fun cancelledCallbackCannotRetryOrRequeue() {
        val c = Clock()
        c.afterRetry = { c.scheduler.requestNext(); Unit }
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        val old = c.tasks.keys.single()
        c.scheduler.cancel()
        old.run()
        assertTrue(c.calls.isEmpty())
        assertTrue(c.tasks.isEmpty())
        assertFalse(c.scheduler.requestNext())
        assertFalse(c.scheduler.hasPending)
    }

    @Test fun callbackCanReplaceCandidateWithoutLosingNewTask() {
        val c = Clock()
        c.afterRetry = {
            if (c.scheduler.candidate == a) {
                c.scheduler.updateCandidate(b)
                c.scheduler.requestNext()
            }
        }
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        c.until(100)
        assertEquals(b, c.scheduler.candidate)
        assertTrue(c.scheduler.hasPending)
        c.until(200)
        assertEquals(listOf(100L to a, 200L to b), c.calls)
    }

    @Test fun duplicateDeliveryCannotConsumeNextDeadline() {
        val c = Clock()
        c.afterRetry = { c.scheduler.requestNext(); Unit }
        c.scheduler.updateCandidate(a); c.scheduler.requestNext()
        val first = c.tasks.keys.single()
        c.until(100)
        val second = c.tasks.keys.single()
        first.run()
        assertEquals(1, c.calls.size)
        assertSame(second, c.tasks.keys.single())
        assertEquals(250L, c.tasks.values.single())
    }
}
