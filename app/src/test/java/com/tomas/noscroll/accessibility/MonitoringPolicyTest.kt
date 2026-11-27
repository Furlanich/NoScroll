package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.HidingSettings
import org.junit.Assert.*
import org.junit.Test

class MonitoringPolicyTest {
    private val all = HidingSettings(true, true, true)
    private val off = HidingSettings(false, false, false)
    private val instagram = "com.instagram.android"
    private val youtube = "com.google.android.youtube"
    @Test fun foreignAppsAndUnknownPackagesNeverStartReading() {
        for (pkg in listOf(null, "", "com.tomas.noscroll", "com.android.launcher", "com.android.systemui"))
            assertFalse(MonitoringPolicy.shouldRead(pkg, true, false, all))
    }
    @Test fun targetsStartOnlyWhenUnlockedAndInteractive() {
        for (pkg in listOf(instagram, youtube)) {
            assertTrue(MonitoringPolicy.shouldRead(pkg, true, false, all))
            assertFalse(MonitoringPolicy.shouldRead(pkg, false, false, all))
            assertFalse(MonitoringPolicy.shouldRead(pkg, true, true, all))
        }
    }
    @Test fun disablingAllBlocksLeavesNoTargetSession() {
        assertFalse(MonitoringPolicy.shouldRead(instagram, true, false, off))
        assertFalse(MonitoringPolicy.shouldRead(youtube, true, false, off))
    }
    @Test fun exploreAloneStillStartsInstagram() {
        val explore = HidingSettings(false, true, false)
        assertTrue(MonitoringPolicy.shouldRead(instagram, true, false, explore))
        assertFalse(MonitoringPolicy.shouldRead(youtube, true, false, explore))
    }
    @Test fun youtubeOnlyDoesNotStartInstagram() {
        val shorts = HidingSettings(false, false, true)
        assertFalse(MonitoringPolicy.shouldRead(instagram, true, false, shorts))
        assertTrue(MonitoringPolicy.shouldRead(youtube, true, false, shorts))
    }
}
