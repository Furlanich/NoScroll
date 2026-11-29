package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.detector.MaskRect
import org.junit.Assert.*
import org.junit.Test

class TargetedReaderTest {
    private val enabled = HidingSettings(true, true, true)
    private val reader = TargetedReader { 1L }

    @Test fun emptyKnownScreenIsConclusiveWithoutWalkingRootOrReadingLabels() {
        val root = node()
        root.nodes += node("private_caption")
        val result = reader.read(root, enabled)
        assertTrue(result.navigation.verified)
        assertTrue(result.player.verified)
        assertTrue(result.cards.verified)
        assertEquals("NO_KNOWN_PLAYER", result.player.reason)
        assertEquals(0, root.childReads)
        assertEquals(0, root.totalLabels())
    }

    @Test fun instagramTabsComeFromCurrentGeometryWithoutReadingAnyText() {
        val root = instagramNavigation()
        val result = reader.read(root, enabled)
        assertEquals(setOf("clips_tab", "search_tab"), result.navigation.regions.keys)
        assertEquals(MaskRect(0, 1800, 1080, 1920), result.navigation.anchor)
        assertEquals(0, root.totalLabels())
    }

    @Test fun wrongAppPerformsNoQueriesAndIsNotVerified() {
        val root = node(pkg = "example.other")
        val result = reader.read(root, enabled)
        assertEquals(0, result.queries)
        assertFalse(result.navigation.verified)
        assertFalse(result.player.verified)
        assertEquals(0, root.childReads)
    }

    @Test fun cancelledReadReleasesTheQueryResultsAndAuthorizesNothing() {
        val root = instagramNavigation()
        var active = true
        root.onQuery = { active = false }
        val result = reader.read(root, enabled) { active }
        assertFalse(result.navigation.verified)
        assertFalse(result.player.verified)
        assertFalse(result.cards.verified)
        assertEquals(1, result.queries)
        assertEquals(1, root.nodes.first().releases)
    }

    @Test fun failureInCardsDoesNotRemoveVerifiedNavigationOrPlayer() {
        val root = instagramNavigation()
        root.failId = "clips_tray_container"
        val result = reader.read(root, enabled)
        assertTrue(result.navigation.verified)
        assertEquals(2, result.navigation.regions.size)
        assertTrue(result.player.verified)
        assertFalse(result.cards.verified)
        assertEquals("QUERY_UNAVAILABLE", result.cards.reason)
    }

    @Test fun inconsistentTabGeometryIsNotPublished() {
        val root = instagramNavigation()
        root.nodes[2].bounds = MaskRect(600, 1500, 816, 1600)
        val result = reader.read(root, enabled)
        assertFalse(result.navigation.verified)
        assertTrue(result.navigation.regions.isEmpty())
    }

    @Test fun genericVideoAndReelControlsWithoutPlayerNeverAuthorizeBack() {
        val root = node().apply { nodes += listOf(node("clips_media_component"),
            node("like_button"), node("comment_button"), node("video_container")) }
        val result = reader.read(root, enabled)
        assertTrue(result.player.verified)
        assertNull(result.player.kind)
        assertNull(result.player.rect)
        assertEquals(0, root.totalLabels())
    }

    @Test fun playerNeedsContextAndTwoDifferentControlsWithinSameScope() {
        val player = node("clips_viewer_view_pager").apply {
            nodes += node("clips_media_component")
            nodes += node("like_button")
        }
        val root = node().apply { nodes += player; nodes += node("comment_button") }
        val first = reader.read(root, enabled)
        assertFalse(first.player.verified)
        assertEquals(player.bounds, first.player.rect)
        player.nodes += node("comment_button")
        val second = reader.read(root, enabled)
        assertTrue(second.player.verified)
        assertEquals("INSTAGRAM_REELS", second.player.kind)
        assertEquals(player.bounds, second.player.rect)
    }

    @Test fun recognizedPlayerLosingControlsCannotVerifyExit() {
        val root = node().apply { nodes += node("clips_viewer_view_pager") }
        val result = reader.read(root, enabled)
        assertFalse(result.player.verified)
        assertEquals("PLAYER_CONTROLS_UNCONFIRMED", result.player.reason)
        assertEquals(root.nodes.single().bounds, result.player.rect)
        assertEquals("INSTAGRAM_REELS", result.player.kind)
    }

    @Test fun differentUnconfirmedPlayerGeometriesCannotAnchorPreviousShield() {
        val root = node().apply {
            nodes += node("clips_viewer_view_pager")
            nodes += node("clips_viewer_root", bounds = MaskRect(0, 100, 1080, 1920))
        }
        val result = reader.read(root, enabled)
        assertFalse(result.player.verified)
        assertEquals("PLAYER_GEOMETRY_AMBIGUOUS", result.player.reason)
        assertNull(result.player.rect)
    }

    @Test fun invisibleOffscreenAndSmallPlayersAreNotBlocked() {
        for (player in listOf(
            node("clips_viewer_view_pager").apply { visible = false },
            node("clips_viewer_view_pager", bounds = MaskRect(1080, 0, 2160, 1920)),
            node("clips_viewer_view_pager", bounds = MaskRect(0, 0, 1080, 400)),
        )) {
            player.nodes += listOf(node("clips_media_component"), node("like_button"), node("comment_button"))
            val result = reader.read(node().apply { nodes += player }, enabled)
            assertTrue(result.player.verified)
            assertNull(result.player.rect)
        }
    }

    @Test fun exploreRequiresSelectedTabAndActionableSearchInsidePager() {
        val root = instagramNavigation()
        root.nodes[2].selected = true
        root.nodes += node("swipeable_tab_view_pager").apply {
            nodes += node("action_bar_search_edit_text").apply { actionable = true }
        }
        val result = reader.read(root, enabled)
        assertTrue(result.player.verified)
        assertEquals("INSTAGRAM_EXPLORE", result.player.kind)
        assertEquals(0, root.totalLabels())
    }

    @Test fun selectedExploreWithoutItsPagerIsUnknown() {
        val root = instagramNavigation().apply { nodes[2].selected = true }
        val result = reader.read(root, enabled)
        assertFalse(result.player.verified)
        assertNull(result.player.rect)
    }

    @Test fun disabledSurfacesNeverInspectTheirPlayerOrCards() {
        val root = node()
        val result = reader.read(root, HidingSettings(false, false, false))
        assertEquals(0, result.queries)
        assertEquals("DISABLED", result.navigation.reason)
        assertEquals("DISABLED", result.player.reason)
        assertEquals("DISABLED", result.cards.reason)
    }

    @Test fun knownShelvesUseIdsWithoutReadingTheirCaptions() {
        val root = node().apply {
            nodes += node("clips_tray_container", bounds = MaskRect(0, 400, 1080, 900)).apply {
                nodes += node("caption")
            }
            nodes += node("video_container", bounds = MaskRect(0, 900, 1080, 1400))
        }
        val result = reader.read(root, enabled)
        assertTrue(result.cards.verified)
        assertEquals(listOf(MaskRect(0, 400, 1080, 900)), result.cards.regions.values.toList())
        assertEquals(0, root.totalLabels())
        assertEquals(0, root.childReads)
    }

    @Test fun foreignWindowResultsCannotBecomeMasks() {
        val root = instagramNavigation()
        root.nodes[1].windowId = 2
        val result = reader.read(root, enabled)
        assertFalse("clips_tab" in result.navigation.regions)
    }

    @Test fun youtubeShortsLabelIsReadOnlyInsideRecognizedBottomNavigation() {
        val root = node(pkg = YT)
        val bar = node("pivot_bar", YT, MaskRect(0, 1800, 1080, 1920))
        val cell = node("pivot_bar_item", YT, MaskRect(216, 1800, 432, 1920)).apply {
            permitLabel = true
            token = ControlToken.SHORTS
        }
        bar.nodes += cell
        root.nodes += bar
        root.nodes += node("caption", YT).apply { token = ControlToken.SHORTS }
        val result = reader.read(root, enabled)
        assertTrue(result.navigation.verified)
        assertEquals(cell.bounds, result.navigation.regions["shorts_tab"])
        assertEquals(1, root.totalLabels())
        assertEquals(0, root.childReads)
    }

    @Test fun youtubeNavigationFindsCellsInsideTwoWideWrappersWithoutReadingWrapperLabels() {
        val root = node(pkg = YT)
        val barBounds = MaskRect(0, 1800, 1080, 1920)
        val cell = node(pkg = YT, bounds = MaskRect(216, 1800, 432, 1920)).apply {
            permitLabel = true; token = ControlToken.SHORTS
        }
        val inner = node(pkg = YT, bounds = barBounds).apply { nodes += cell }
        val outer = node(pkg = YT, bounds = barBounds).apply { nodes += inner }
        root.nodes += node("pivot_bar", YT, barBounds).apply { nodes += outer }
        root.nodes += node("unrelated_caption", YT).apply { token = ControlToken.SHORTS }
        val result = reader.read(root, enabled)
        assertEquals(cell.bounds, result.navigation.regions["shorts_tab"])
        assertEquals(1, root.totalLabels())
        assertEquals(0, root.childReads)
    }

    @Test fun youtubeNavigationDoesNotUseTinyTextBoundsAsAnEntireTab() {
        val root = node(pkg = YT)
        root.nodes += node("pivot_bar", YT, MaskRect(0, 1800, 1080, 1920)).apply {
            nodes += node("text", YT, MaskRect(260, 1860, 330, 1890)).apply { token = ControlToken.SHORTS }
        }
        val result = reader.read(root, enabled)
        assertTrue(result.navigation.regions.isEmpty())
        assertFalse(result.navigation.verified)
        assertEquals(0, root.totalLabels())
    }

    @Test fun youtubeNavigationRejectsTwoDifferentShortsCells() {
        val root = node(pkg = YT)
        root.nodes += node("pivot_bar", YT, MaskRect(0, 1800, 1080, 1920)).apply {
            for (left in listOf(0, 216)) nodes += node(pkg = YT,
                bounds = MaskRect(left, 1800, left + 216, 1920)).apply {
                permitLabel = true; token = ControlToken.SHORTS
            }
        }
        val result = reader.read(root, enabled)
        assertFalse(result.navigation.verified)
        assertTrue(result.navigation.regions.isEmpty())
    }

    @Test fun youtubePlayerUsesIdsWithoutReadingLabelsWhenEvidenceSuffices() {
        val player = node("reel_recycler", YT).apply { nodes += listOf(
            node("reel_player_shorts_logo", YT), node("like_button", YT), node("reel_share_button", YT)) }
        val root = node(pkg = YT).apply { nodes += player }
        val result = reader.read(root, enabled)
        assertTrue(result.player.verified)
        assertEquals("YOUTUBE_SHORTS", result.player.kind)
        assertEquals(0, root.totalLabels())
        assertEquals(0, player.childReads)
    }

    @Test fun youtubePlayerCanUseCombinedSpecificContainersWithoutReadingText() {
        val root = node(pkg = YT)
        val viewport = MaskRect(0, 100, 1080, 1780)
        root.nodes += node("reel_watch_fragment_root", YT).apply {
            nodes += node("reel_recycler", YT, viewport)
            nodes += node("reel_watch_player", YT, viewport)
        }
        val result = reader.read(root, enabled)
        assertTrue(result.player.verified)
        assertEquals("YOUTUBE_SHORTS", result.player.kind)
        assertEquals(viewport, result.player.rect)
        assertEquals(0, root.totalLabels())
        assertEquals(0, root.childReads)
    }

    @Test fun youtubeContainerContextRequiresMatchingPlayerGeometry() {
        val root = node(pkg = YT)
        root.nodes += node("reel_watch_fragment_root", YT).apply {
            nodes += node("reel_recycler", YT, MaskRect(0, 100, 1080, 1780))
        }
        root.nodes += node("reel_watch_player", YT, MaskRect(0, 200, 1080, 1880))
        assertFalse(reader.read(root, enabled).player.verified)
        assertEquals(0, root.totalLabels())
    }

    @Test fun youtubePlayerCanConfirmFlatAccessibilityContainers() {
        val root = node(pkg = YT)
        val viewport = MaskRect(0, 100, 1080, 1780)
        root.nodes += node("reel_watch_fragment_root", YT)
        root.nodes += node("reel_recycler", YT, viewport)
        root.nodes += node("reel_watch_player", YT, viewport)
        val result = reader.read(root, enabled)
        assertTrue(result.player.verified)
        assertEquals(viewport, result.player.rect)
        assertEquals(0, root.totalLabels())
        assertEquals(0, root.childReads)
    }

    @Test fun youtubePlayerRejectsContainerFromAnotherWindow() {
        val root = node(pkg = YT)
        val viewport = MaskRect(0, 100, 1080, 1780)
        root.nodes += node("reel_watch_fragment_root", YT)
        root.nodes += node("reel_recycler", YT, viewport)
        root.nodes += node("reel_watch_player", YT, viewport).apply { windowId = 2 }
        assertFalse(reader.read(root, enabled).player.verified)
        assertEquals(0, root.totalLabels())
    }

    @Test fun youtubeSmallShelfWithContainerIdsIsNotAFullPlayer() {
        val root = node(pkg = YT)
        val shelf = MaskRect(0, 100, 1080, 500)
        root.nodes += node("reel_watch_fragment_root", YT, shelf).apply {
            nodes += node("reel_recycler", YT, shelf)
            nodes += node("reel_watch_player", YT, shelf)
        }
        assertNull(reader.read(root, enabled).player.rect)
        assertEquals(0, root.totalLabels())
    }

    @Test fun youtubeDescriptionFallbackReadsOnlyPlayerRailButtons() {
        val player = node("reel_recycler", YT)
        for ((index, signal) in listOf(ControlToken.LIKE, ControlToken.SHARE, ControlToken.REMIX).withIndex()) {
            player.nodes += node(pkg = YT, bounds = MaskRect(900, 600 + index * 150, 1050, 720 + index * 150)).apply {
                actionable = true; permitLabel = true; token = signal
            }
        }
        // ES: Sus getters lanzan una excepción si el lector pide texto arbitrario o privado.
        // EN: Their getters throw if a reader ever asks for arbitrary/private text.
        player.nodes += node("reel_video_title", YT, MaskRect(0, 1500, 900, 1700)).apply { actionable = true }
        player.nodes += node("reel_channel_name", YT, MaskRect(0, 1700, 900, 1800)).apply { actionable = true }
        player.nodes += node(pkg = YT, bounds = MaskRect(0, 100, 900, 500)).apply { actionable = true }
        val root = node(pkg = YT).apply { nodes += player; nodes += node("private_message", YT) }
        val result = reader.read(root, enabled)
        assertTrue(result.player.verified)
        assertEquals("YOUTUBE_SHORTS", result.player.kind)
        assertEquals(3, root.totalLabels())
        assertEquals(0, root.childReads)
    }

    @Test fun ordinaryYoutubeVideoCannotTriggerDescriptionFallback() {
        val root = node(pkg = YT).apply { nodes += node("video_player", YT).apply {
            nodes += node(pkg = YT, bounds = MaskRect(900, 600, 1050, 720)).apply {
                actionable = true; token = ControlToken.LIKE
            }
        } }
        assertNull(reader.read(root, enabled).player.rect)
        assertEquals(0, root.totalLabels())
    }


    @Test fun readBudgetStopsEvenWhenMatchingNodesKeepArriving() {
        var time = 0L
        val slowReader = TargetedReader { time }
        val root = instagramNavigation()
        root.onQuery = { time += 500 }
        val result = slowReader.read(root, enabled)
        assertFalse(result.navigation.verified)
        assertFalse(result.player.verified)
        assertFalse(result.cards.verified)
        assertEquals(1, result.queries)
    }

    private fun instagramNavigation() = node().apply {
        nodes += node("feed_tab", bounds = MaskRect(0, 1800, 216, 1920))
        nodes += node("clips_tab", bounds = MaskRect(216, 1800, 432, 1920))
        nodes += node("search_tab", bounds = MaskRect(648, 1800, 864, 1920))
    }

    private fun node(id: String = "", pkg: String = IG, bounds: MaskRect = MaskRect(0, 0, 1080, 1920)) =
        FakeNode(pkg, if (id.isEmpty()) "" else "$pkg:id/$id", bounds)

    private class FakeNode(override val packageName: String, override val viewId: String,
                           override var bounds: MaskRect) : StructuralNode {
        override var windowId = 1
        override val displayId = 0
        override var visible = true
        override var selected = false
        override var actionable = false
        override val className = "android.view.View"
        override val childCount get() = nodes.size
        val nodes = mutableListOf<FakeNode>()
        var permitLabel = false
        var token: ControlToken? = null
        var labelReads = 0
        var childReads = 0
        var releases = 0
        var failId: String? = null
        var onQuery: (() -> Unit)? = null
        override fun childAt(index: Int): StructuralNode { childReads++; return nodes[index] }
        override fun findByViewId(fullId: String): List<StructuralNode> {
            onQuery?.invoke()
            if (fullId.substringAfter(":id/") == failId) throw IllegalStateException("query failed")
            fun descendants(node: FakeNode): List<FakeNode> = listOf(node) + node.nodes.flatMap(::descendants)
            return descendants(this).filter { it.viewId == fullId }
        }
        override fun controlToken(navigation: Boolean): ControlToken? {
            check(permitLabel) { "Forbidden arbitrary text read at $viewId" }
            labelReads++
            return token
        }
        override fun release() { releases++ }
        fun totalLabels(): Int = labelReads + nodes.sumOf { it.totalLabels() }
    }

    companion object {
        private const val IG = "com.instagram.android"
        private const val YT = "com.google.android.youtube"
    }
}
