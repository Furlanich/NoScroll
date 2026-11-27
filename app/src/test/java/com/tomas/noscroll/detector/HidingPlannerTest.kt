package com.tomas.noscroll.detector

import org.junit.Assert.*
import org.junit.Test

class HidingPlannerTest {
    private val ig = "com.instagram.android"
    private val yt = "com.google.android.youtube"
    private val on = HidingSettings(true, true, true)
    private val off = HidingSettings(false, false, false)
    private fun n(pkg: String = ig, id: String = "", text: String = "", parent: Int = 0,
                  depth: Int = 1, left: Int = 0, top: Int = 0, right: Int = 1080,
                  bottom: Int = 2400, visible: Boolean = true) =
        NodeSnapshot(parent, depth, pkg, "android.view.View", if (id.isEmpty()) "" else "$pkg:id/$id",
            text, "", visible, true, left, top, right, bottom)
    private fun root(pkg: String = ig) = n(pkg, parent = -1, depth = 0)
    private fun plan(nodes: List<NodeSnapshot>, settings: HidingSettings = on,
                     complete: Boolean = true, blocked: Boolean = false) =
        HidingPlanner.plan(TreeSnapshot(nodes, complete), settings, blocked)
    private fun tab(id: String) = n(id = id, left = 216, top = 2220, right = 432, bottom = 2355)

    @Test fun hidesRecognizedInstagramTabsAtTheirActualBounds() {
        val tabs = listOf(root(), tab("clips_tab"), tab("search_tab").copy(left = 648, right = 864))
        assertEquals(listOf(MaskRect(216,2220,432,2355), MaskRect(648,2220,864,2355)), plan(tabs).regions)
    }
    @Test fun independentNavigationDoesNotDuplicateTabsInTheContentLayer() {
        val tree = TreeSnapshot(listOf(root(), tab("clips_tab"), tab("search_tab")),true)
        assertEquals(MaskPlan(), HidingPlanner.plan(tree, on, false, includeNavigation = false))
        assertNotNull(HidingPlanner.plan(tree, on, true, includeNavigation = false).shield)
    }
    @Test fun independentSwitchesOnlyHideTheirSection() {
        val tabs = listOf(root(), tab("clips_tab"), tab("search_tab"))
        assertEquals(1, plan(tabs, HidingSettings(true,false,false)).regions.size)
        assertEquals(1, plan(tabs, HidingSettings(false,true,false)).regions.size)
        assertTrue(plan(tabs, off).regions.isEmpty())
    }
    @Test fun normalFeedVideosAndKeywordCaptionsStayVisible() {
        assertEquals(MaskPlan(), plan(listOf(root(), n(id = "video_container"),
            n(text = "Reels"), n(text = "Shorts"), n(id = "clips_media_component"))))
    }
    @Test fun navigationIdsOutsideBottomBarAreNotCovered() {
        assertTrue(plan(listOf(root(), tab("clips_tab").copy(top = 100, bottom = 200))).regions.isEmpty())
    }
    @Test fun hiddenAndOffscreenNodesAreNotCovered() {
        assertTrue(plan(listOf(root(), tab("clips_tab").copy(visible = false),
            tab("search_tab").copy(top = 2500,bottom = 2600))).regions.isEmpty())
    }
    @Test fun incompleteTreeRemovesMasksAndShield() {
        assertEquals(MaskPlan(), plan(listOf(root(),tab("clips_tab")), complete = false, blocked = true))
    }
    @Test fun foreignPackagesAreNeverCovered() {
        assertEquals(MaskPlan(), plan(listOf(root("other.app"), n("other.app", "clips_tab")), blocked = true))
        assertEquals(MaskPlan(), plan(listOf(root(), n(yt, "clips_tab", top = 2220,bottom = 2300,right = 200))))
    }
    @Test fun blockedPlayerUsesWholeWindowNeutralShield() {
        assertEquals(MaskPlan(shield = MaskRect(0,0,1080,2400)),
            plan(listOf(root(), tab("clips_tab")), blocked = true))
    }
    @Test fun recognizedInstagramShelfAlsoNeedsReelsHeading() {
        val shelf = n(id = "clips_tray_container", top = 300,bottom = 1000)
        assertTrue(plan(listOf(root(),shelf)).regions.isEmpty())
        assertEquals(listOf(MaskRect(0,300,1080,1000)), plan(listOf(root(), shelf,
            n(text = "Reels",parent = 1,depth = 2,top = 300,bottom = 400))).regions)
    }
    @Test fun instagramStoriesTrayDescriptionIsNotAReelsShelf() {
        val stories = n(top = 267, bottom = 649).copy(description = "reels tray container")
        assertTrue(plan(listOf(root(), stories)).regions.isEmpty())
    }
    @Test fun unknownCardsRemainVisibleEvenWithReelsHeading() {
        assertTrue(plan(listOf(root(), n(id = "unknown_card"),
            n(text = "Reels",parent = 1,depth = 2))).regions.isEmpty())
    }
    @Test fun youtubeTabRequiresPivotBarAncestor() {
        val tab = n(yt, text = "Shorts", parent = 1, depth = 2,
            left = 216,top = 2220,right = 432,bottom = 2355)
        assertEquals(listOf(MaskRect(216,2220,432,2355)),
            plan(listOf(root(yt), n(yt,"pivot_bar"),tab)).regions)
        assertTrue(plan(listOf(root(yt), n(yt,"unknown_bar"),tab)).regions.isEmpty())
    }
    @Test fun youtubeMaskCoversIconAndLabelOfTheWholeNavigationCell() {
        val cell = n(yt, "pivot_bar_item", parent = 1, depth = 2,
            left = 216,top = 2200,right = 432,bottom = 2355)
        val label = n(yt,text = "Shorts",parent = 2,depth = 3,
            left = 270,top = 2300,right = 375,bottom = 2340)
        assertEquals(listOf(MaskRect(216,2200,432,2355)),
            plan(listOf(root(yt),n(yt,"pivot_bar"),cell,label)).regions)
    }
    @Test fun youtubeShelfRequiresKnownIdAndHeading() {
        val shelf = n(yt,"reel_shelf",top = 300,bottom = 1400)
        val label = n(yt,text = "Shorts",parent = 1,depth = 2,top = 300,bottom = 400)
        assertEquals(listOf(MaskRect(0,300,1080,1400)),plan(listOf(root(yt),shelf,label)).regions)
        assertTrue(plan(listOf(root(yt),shelf)).regions.isEmpty())
        assertTrue(plan(listOf(root(yt),shelf,label), off).regions.isEmpty())
    }
    @Test fun clipsMasksToVisibleWindowAndDeduplicates() {
        val tab = tab("clips_tab").copy(left = -30,right = 100,bottom = 2450)
        assertEquals(listOf(MaskRect(0,2220,100,2400)),plan(listOf(root(),tab,tab)).regions)
    }
}
