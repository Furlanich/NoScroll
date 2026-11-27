package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect
import org.junit.Assert.*
import org.junit.Test

class SessionResultTest {
    private val rect = MaskRect(0,0,1080,2200)
    private val scope = OverlayScope("com.instagram.android",7,0,rect,1)
    private val known = PlayerObservation(rect,"INSTAGRAM_REELS",true)
    @Test fun staleAcknowledgementCannotConsumeNewSessionOrDifferentDetector() {
        val ticket=ActionTicket(1,"7|INSTAGRAM_REELS")
        assertTrue(ticket.belongsTo(1,"7|INSTAGRAM_REELS"))
        assertFalse(ticket.belongsTo(2,"7|INSTAGRAM_REELS"))
        assertFalse(ticket.belongsTo(1,"7|INSTAGRAM_EXPLORE"))
        assertFalse(ticket.belongsTo(1,null))
    }
    @Test fun confirmedPlayerSurvivesMissingControlsButRequiresSameAnchor() {
        val state=PlayerCoverState()
        assertEquals(rect,state.observe(scope,known))
        assertEquals(rect,state.observe(scope,known.copy(verified=false)))
        assertNull(state.observe(scope,known.copy(rect=rect.copy(top=10),verified=false)))
    }
    @Test fun unconfirmedPlayerCannotCreateShieldOrSurviveUnknownWindow() {
        val state=PlayerCoverState()
        assertNull(state.observe(scope,known.copy(verified=false)))
        state.observe(scope,known)
        assertNull(state.observe(scope.copy(windowId=8),known.copy(verified=false)))
    }
    @Test fun verifiedAbsenceOrUnknownContainerRemovesShield() {
        val state=PlayerCoverState();state.observe(scope,known)
        assertNull(state.observe(scope,PlayerObservation(verified=true)))
        state.observe(scope,known)
        assertNull(state.observe(scope,PlayerObservation()))
    }
}
