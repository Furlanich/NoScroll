package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect
import org.junit.Assert.*
import org.junit.Test

class NavigationCoverStateTest {
    private val scope = OverlayScope("com.instagram.android", 7, 0, MaskRect(0, 0, 1080, 2400), 1)
    private val bar = MaskRect(0, 2220, 1080, 2355)
    private val reels = MaskRect(216, 2220, 432, 2355)
    private val search = MaskRect(648, 2220, 864, 2355)
    private val tabs = mapOf("clips_tab" to reels, "search_tab" to search)
    private fun observe(state: NavigationCoverState, seen: Map<String, MaskRect>? = tabs,
                        current: OverlayScope? = scope, anchor: MaskRect? = bar,
                        verified: Boolean = true, enabled: Set<String> = tabs.keys) =
        state.observe(current, seen, enabled, anchor, verified)

    @Test fun repeatedConfirmedNavigationIsStableRegardlessOfContentReaderTiming() {
        val state = NavigationCoverState()
        repeat(100) { assertEquals(tabs, observe(state)) }
        assertEquals(0, state.retainedCount)
    }

    @Test fun threeMissingObservationsWithSameConfirmedBarRetainOnlyMissingTab() {
        val state = NavigationCoverState()
        observe(state)
        repeat(3) {
            assertEquals(tabs, observe(state, mapOf("search_tab" to search)))
            assertEquals(1, state.retainedCount)
        }
        assertEquals(mapOf("search_tab" to search), observe(state, mapOf("search_tab" to search)))
        assertEquals(0, state.retainedCount)
    }

    @Test fun reconfirmingTabRestartsItsBoundedRetention() {
        val state = NavigationCoverState()
        observe(state)
        repeat(3) { observe(state, emptyMap()) }
        assertEquals(tabs, observe(state))
        repeat(3) { assertEquals(tabs, observe(state, emptyMap())) }
        assertTrue(observe(state, emptyMap()).isEmpty())
    }

    @Test fun failedNavigationReadOrUnknownAnchorCannotReuseGeometry() {
        val state = NavigationCoverState()
        observe(state)
        assertTrue(observe(state, null, verified = false).isEmpty())
        observe(state)
        assertTrue(observe(state, emptyMap(), anchor = null).isEmpty())
    }

    @Test fun validCurrentTabsCanBeCoveredWithoutGuessingAnAnchor() {
        val state = NavigationCoverState()
        assertEquals(tabs, observe(state, anchor = null))
        assertTrue(observe(state, emptyMap(), anchor = null).isEmpty())
    }

    @Test fun switchingScopeOrGeometryInvalidatesRememberedTabs() {
        for (next in listOf(scope.copy(windowId = 8), scope.copy(displayId = 1),
            scope.copy(pkg = "com.google.android.youtube"), scope.copy(orientation = 2),
            scope.copy(bounds = MaskRect(0, 0, 2400, 1080)), null)) {
            val state = NavigationCoverState()
            observe(state)
            assertTrue(observe(state, emptyMap(), current = next).isEmpty())
        }
    }

    @Test fun movingBarAndOverlappingConfirmedTabInvalidateOldPositions() {
        val state = NavigationCoverState()
        observe(state)
        assertTrue(observe(state, emptyMap(), anchor = bar.copy(top = 2200)).isEmpty())
        observe(state)
        assertEquals(mapOf("search_tab" to reels), observe(state, mapOf("search_tab" to reels)))
    }

    @Test fun disablingFeatureAndClearRemoveRememberedRegionImmediately() {
        val state = NavigationCoverState()
        observe(state)
        assertEquals(mapOf("search_tab" to search), observe(state, emptyMap(), enabled = setOf("search_tab")))
        state.clear()
        assertNull(state.window)
        assertTrue(observe(state, emptyMap()).isEmpty())
    }

    @Test fun rejectsOffscreenOversizedOrOutOfBarRegions() {
        val badRegions = listOf(MaskRect(0, 0, 1080, 2400), reels.copy(top = 100, bottom = 200),
            reels.copy(left = -1), reels.copy(bottom = 2500), reels.copy(right = 1500),
            reels.copy(top = 2200), reels.copy(bottom = reels.top))
        for (bad in badRegions) {
            assertTrue(observe(NavigationCoverState(), mapOf("clips_tab" to bad)).isEmpty())
        }
    }

    @Test fun supportsWindowLocalAndLegacyScreenCoordinates() {
        val state = NavigationCoverState()
        val shifted = scope.copy(bounds = MaskRect(20, 100, 1100, 2500))
        val shiftedBar = MaskRect(20, 2320, 1100, 2455)
        val shiftedTab = MaskRect(236, 2320, 452, 2455)
        assertEquals(mapOf("clips_tab" to shiftedTab),
            state.observe(shifted, mapOf("clips_tab" to shiftedTab), setOf("clips_tab"), shiftedBar, true))
    }
}
