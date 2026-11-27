package com.tomas.noscroll.accessibility

import org.junit.Assert.*
import org.junit.Test

class ControlLabelsTest {
    @Test fun dislikeIsNeverLikeAndCaptionsDoNotMatch() {
        assertEquals(ControlToken.DISLIKE, ControlLabels.classify("No me gusta", false))
        assertEquals(ControlToken.DISLIKE, ControlLabels.classify("Dislike", false))
        assertNull(ControlLabels.classify("I like this video", false))
        assertNull(ControlLabels.classify("Share your story", false))
        assertNull(ControlLabels.classify("Shorts by a creator", true))
        assertEquals(ControlToken.SHORTS, ControlLabels.classify("Shorts", true))
    }
}
