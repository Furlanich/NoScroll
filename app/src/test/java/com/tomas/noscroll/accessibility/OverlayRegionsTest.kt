package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect
import org.junit.Assert.*
import org.junit.Test

class OverlayRegionsTest {
    private val scope = OverlayScope("com.instagram.android", 7, 0, MaskRect(0, 0, 1080, 2400), 1)
    private val tab = MaskRect(216, 2220, 432, 2355)
    private val card = MaskRect(10, 200, 1000, 400)
    private class Handle(var rect: MaskRect) : OverlayHandle {
        var moves = 0
        var releases = 0
        var failMove = false
        override fun move(rect: MaskRect) {
            if (failMove) throw IllegalStateException()
            this.rect = rect
            moves++
        }
        override fun release() { releases++ }
    }
    private class Fixture {
        val handles = mutableListOf<Handle>()
        val failures = mutableListOf<String>()
        val navigationCounts = mutableListOf<Int>()
        val regions = OverlayRegions({ _, _, rect -> Handle(rect).also { handles += it } },
            { failures += it }, { navigationCounts += it })
    }

    @Test fun removingCardsDoesNotRemoveNavigationOrPlayer() {
        val f = Fixture()
        f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to tab))
        f.regions.show(OverlayLayer.PLAYER, scope, mapOf("player" to scope.bounds))
        f.regions.show(OverlayLayer.CARDS, scope, mapOf("card" to card))
        f.regions.clear(OverlayLayer.CARDS)
        assertEquals(1, f.regions.count(OverlayLayer.NAVIGATION))
        assertEquals(1, f.regions.count(OverlayLayer.PLAYER))
        assertEquals(0, f.regions.count(OverlayLayer.CARDS))
        assertEquals(listOf(0, 0, 1), f.handles.map { it.releases })
        assertEquals(listOf(1), f.navigationCounts)
    }

    @Test fun identicalFramesKeepHostsAndMovedRegionUpdatesExistingHost() {
        val f = Fixture()
        repeat(50) { f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to tab)) }
        assertEquals(1, f.handles.size)
        assertEquals(0, f.handles.single().moves)
        val moved = tab.copy(left = 220, right = 440)
        f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to moved))
        assertEquals(1, f.handles.size)
        assertEquals(1, f.handles.single().moves)
        assertEquals(moved, f.handles.single().rect)
        assertEquals(0, f.handles.single().releases)
    }

    @Test fun scopeChangeReleasesAllThreeLayersBeforeInstallingNewWindow() {
        for (next in listOf(scope.copy(windowId = 8), scope.copy(displayId = 1),
            scope.copy(orientation = 2), scope.copy(bounds = MaskRect(0, 0, 2400, 1080)))) {
            val f = Fixture()
            f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to tab))
            f.regions.show(OverlayLayer.PLAYER, scope, mapOf("player" to scope.bounds))
            f.regions.show(OverlayLayer.CARDS, scope, mapOf("card" to card))
            f.regions.show(OverlayLayer.CARDS, next, mapOf("card" to card))
            assertEquals(listOf(1, 1, 1, 0), f.handles.map { it.releases })
            assertEquals(0, f.regions.count(OverlayLayer.NAVIGATION))
            assertEquals(0, f.regions.count(OverlayLayer.PLAYER))
            assertEquals(1, f.regions.count(OverlayLayer.CARDS))
        }
    }

    @Test fun invalidRegionRemovesOnlyThatRegionAndReportsDegradation() {
        val f = Fixture()
        f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to tab))
        f.regions.show(OverlayLayer.CARDS, scope, mapOf("first" to card, "second" to card.copy(top = 500, bottom = 700)))
        f.regions.show(OverlayLayer.CARDS, scope, mapOf("first" to card.copy(left = -1), "second" to card.copy(top = 500, bottom = 700)))
        assertEquals(1, f.regions.count(OverlayLayer.NAVIGATION))
        assertEquals(1, f.regions.count(OverlayLayer.CARDS))
        assertEquals(listOf("INVALID_REGION_GEOMETRY"), f.failures)
        assertEquals(listOf(0, 1, 0), f.handles.map { it.releases })
    }

    @Test fun failedMoveReleasesFailedHostWithoutDestroyingOtherLayer() {
        val f = Fixture()
        f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to tab))
        f.regions.show(OverlayLayer.CARDS, scope, mapOf("card" to card))
        f.handles.last().failMove = true
        f.regions.show(OverlayLayer.CARDS, scope, mapOf("card" to card.copy(top = 300)))
        assertEquals(1, f.regions.count(OverlayLayer.NAVIGATION))
        assertEquals(0, f.regions.count(OverlayLayer.CARDS))
        assertEquals(listOf(0, 1), f.handles.map { it.releases })
        assertEquals(listOf("IllegalStateException"), f.failures)
    }

    @Test fun repeatedTeardownIsIdempotentAndLeavesNoHosts() {
        val f = Fixture()
        f.regions.show(OverlayLayer.NAVIGATION, scope, mapOf("reels" to tab))
        f.regions.show(OverlayLayer.PLAYER, scope, mapOf("player" to scope.bounds))
        repeat(3) { f.regions.clear() }
        assertEquals(listOf(1, 1), f.handles.map { it.releases })
        assertEquals(listOf(1, 0), f.navigationCounts)
        OverlayLayer.entries.forEach { assertEquals(0, f.regions.count(it)) }
    }
}
