package com.tomas.noscroll.accessibility

import org.junit.Assert.*
import org.junit.Test

class BlockAttemptsTest {
    @Test fun limitsAutomaticBackToThreeAttempts() {
        val a = BlockAttempts(); a.select("reel")
        for (now in listOf(0L, 1200L, 2400L)) {
            assertTrue(a.canAttempt(now)); a.mark(now)
        }
        assertFalse(a.canAttempt(5000)); assertEquals(3, a.count)
        assertTrue(a.awaitingExit)
    }
    @Test fun sameScreenDoesNotResetAttemptsOrVerification() {
        val a = BlockAttempts(); a.select("reel"); a.mark(0); a.select("reel")
        assertEquals(1, a.count); assertTrue(a.awaitingExit)
    }
    @Test fun changingAppKeepsGlobalCooldown() {
        val a = BlockAttempts(); a.select("ig"); a.mark(100); a.select("yt")
        assertEquals(0, a.count); assertFalse(a.awaitingExit)
        assertFalse(a.canAttempt(200)); assertEquals(1100L, a.remainingMs(200))
        assertTrue(a.canAttempt(1300))
    }
    @Test fun exitClearsPendingVerificationAndDisablesAttempts() {
        val a = BlockAttempts(); a.select("reel"); a.mark(0); a.select(null)
        assertFalse(a.awaitingExit); assertFalse(a.canAttempt(5000))
    }
    @Test fun manualRetryRestoresAttemptsButKeepsCooldown() {
        val a = BlockAttempts(1); a.select("reel"); a.mark(0)
        a.allowManualRetry()
        assertFalse(a.canAttempt(100)); assertTrue(a.canAttempt(1200))
    }
}
