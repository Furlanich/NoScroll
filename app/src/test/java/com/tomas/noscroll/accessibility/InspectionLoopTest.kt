package com.tomas.noscroll.accessibility

import org.junit.Assert.*
import org.junit.Test

class InspectionLoopTest {
    private class Clock {
        var now = 0L
        val tasks = mutableMapOf<Runnable, Long>()
        val inspections = mutableListOf<Pair<Long, String>>()
        var interval: Long? = 600L
        val loop = InspectionLoop({ now }, { task, delay -> tasks[task] = now + delay },
            { tasks.remove(it); Unit }, { reason -> inspections += now to reason; interval })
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
    @Test fun connectsAndContinuesWithoutAnyEvents() {
        val c = Clock(); c.loop.start(); c.until(1800)
        assertEquals(listOf(0L, 600L, 1200L, 1800L), c.inspections.map { it.first })
        assertEquals(listOf("CONNECTED", "WATCHDOG", "WATCHDOG", "WATCHDOG"), c.inspections.map { it.second })
        assertEquals(1, c.tasks.size)
    }
    @Test fun repeatedEventsNeverPostponeAnExistingDeadline() {
        val c = Clock(); c.loop.start(); c.until(0)
        c.until(500); c.loop.request("EVENT")
        c.until(550); c.loop.request("EVENT")
        c.until(600)
        assertEquals(600L to "WATCHDOG", c.inspections.last())
    }
    @Test fun eventsAdvanceTheNextReadAndRemainBatched() {
        val c = Clock(); c.loop.start(); c.until(100)
        c.loop.request("EVENT"); c.until(150); c.loop.request("EVENT")
        c.until(220)
        assertEquals(220L to "EVENT", c.inspections.last())
        assertEquals(2, c.inspections.size)
        assertEquals(1, c.tasks.size)
    }
    @Test fun explicitVerificationRunsBeforePeriodicRead() {
        val c = Clock(); c.loop.start(); c.until(0)
        c.loop.request("VERIFY", 200); c.until(200)
        assertEquals(200L to "VERIFY", c.inspections.last())
    }
    @Test fun cooldownRetryDoesNotNeedAnEvent() {
        val c = Clock(); c.interval = 180; c.loop.start(); c.until(360)
        assertEquals(listOf(0L, 180L, 360L), c.inspections.map { it.first })
    }
    @Test fun stopCancelsAndRestartScansImmediately() {
        val c = Clock(); c.loop.start(); c.until(0); c.loop.stop()
        c.loop.request("EVENT", 0); c.until(4000)
        assertEquals(1, c.inspections.size); assertTrue(c.tasks.isEmpty())
        c.loop.start(); c.loop.start(); c.until(4000)
        assertEquals(2, c.inspections.size)
        assertEquals(4000L to "CONNECTED", c.inspections.last())
    }
    @Test fun nullResultStopsWithoutAnIdleWatchdog() {
        val c = Clock(); c.interval = null
        c.loop.start(); c.until(60_000)
        assertEquals(1, c.inspections.size)
        assertTrue(c.tasks.isEmpty())
        c.loop.request("LATE_EVENT", 0); c.until(120_000)
        assertEquals(1, c.inspections.size)
        c.interval = 600
        c.loop.start(); c.until(120_000)
        assertEquals(2, c.inspections.size)
        assertEquals(1, c.tasks.size)
    }

    @Test fun oldInspectionCannotCancelANewSessionStartedInsideItsCallback() {
        val tasks = mutableMapOf<Runnable, Long>()
        lateinit var loop: InspectionLoop
        var count = 0
        loop = InspectionLoop({ 0 }, { task, delay -> tasks[task] = delay },
            { tasks.remove(it); Unit }, {
                count++
                if (count == 1) {
                    loop.stop(); loop.start()
                    null
                } else 600
            })
        loop.start()
        tasks.keys.single().also { tasks.remove(it); it.run() }
        assertEquals(1, tasks.size)
        assertEquals(0L, tasks.values.single())
        tasks.keys.single().also { tasks.remove(it); it.run() }
        assertEquals(2, count)
        assertEquals(600L, tasks.values.single())
    }

}
