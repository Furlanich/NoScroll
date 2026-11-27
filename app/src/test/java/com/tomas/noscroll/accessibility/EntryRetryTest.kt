package com.tomas.noscroll.accessibility

import org.junit.Assert.*
import org.junit.Test

class EntryRetryTest {
    private val ig = EntryRetry.Candidate("com.instagram.android", 7)
    @Test fun boundedDeadlinesRemainRelativeToInitialEntry() {
        val retry = EntryRetry(); retry.begin(ig, 1000)
        assertEquals(100L, retry.nextDelay(1000))
        assertEquals(150L, retry.nextDelay(1100))
        assertEquals(250L, retry.nextDelay(1250))
        assertNull(retry.nextDelay(1500))
    }
    @Test fun repeatedEventsDoNotRestartExhaustedEntry() {
        val retry = EntryRetry(); retry.begin(ig, 0)
        repeat(3) { retry.nextDelay(1000) }
        retry.begin(ig, 2000)
        assertNull(retry.nextDelay(2000))
    }
    @Test fun newWindowStartsNewEntryButCancellationHasNoRemainingTask() {
        val retry = EntryRetry(); retry.begin(ig, 0); retry.nextDelay(0)
        retry.begin(ig.copy(windowId=8), 1000)
        assertEquals(100L, retry.nextDelay(1000))
        retry.cancel(); assertNull(retry.candidate); assertNull(retry.nextDelay(1001))
    }
    @Test fun delayedHandlerDoesNotPushDeadlinesIntoFuture() {
        val retry = EntryRetry(); retry.begin(ig, 0)
        assertEquals(0L, retry.nextDelay(300))
        assertEquals(0L, retry.nextDelay(300))
        assertEquals(200L, retry.nextDelay(300))
        assertNull(retry.nextDelay(300))
    }
}
