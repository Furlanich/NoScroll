package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.detector.MaskRect

/** Queries identifiers, not the app's complete accessibility tree. Each surface
 * fails independently: a changing feed cannot invalidate the navigation result. */
class TargetedReader(private val clock: () -> Long) {
    fun read(root: StructuralNode, settings: HidingSettings,
             shouldContinue: () -> Boolean = { true }): ProtectionObservation {
        val started = clock()
        var context: Context? = null
        return try {
            val ctx = Context(root, started, shouldContinue).also { context = it }
            if (ctx.pkg != IG && ctx.pkg != YT) return ctx.result(
                NavigationObservation(reason = "UNSUPPORTED_PACKAGE"),
                PlayerObservation(reason = "UNSUPPORTED_PACKAGE"),
                CardsObservation(reason = "UNSUPPORTED_PACKAGE"))
            ctx.check()
            if (ctx.rootBounds.width <= 0 || ctx.rootBounds.height <= 0 || !root.visible)
                throw Incomplete("ROOT_UNAVAILABLE")
            val navigation = ctx.navigation(settings)
            val player = ctx.player(settings)
            val cards = ctx.cards(settings)
            ctx.result(navigation, player, cards)
        } catch (error: RuntimeException) {
            val reason = (error as? Incomplete)?.code ?: "ROOT_UNAVAILABLE"
            ProtectionObservation(context?.pkg.orEmpty(), context?.windowId ?: -1,
                context?.displayId ?: 0, context?.rootBounds ?: MaskRect(0, 0, 0, 0),
                NavigationObservation(reason = reason), PlayerObservation(reason = reason),
                CardsObservation(reason = reason), context?.queries ?: 0,
                (clock() - started).coerceAtLeast(0))
        }
    }

    private inner class Context(val root: StructuralNode, val started: Long,
                                val shouldContinue: () -> Boolean) {
        val pkg = root.packageName
        val windowId = root.windowId
        val displayId = root.displayId
        val rootBounds = root.bounds
        var queries = 0
        private var searchSelected: Boolean? = null

        fun check() {
            if (!shouldContinue()) throw Incomplete("CANCELLED")
            if (clock() - started > MAX_READ_MS || queries >= MAX_QUERIES)
                throw Incomplete("READ_BUDGET")
        }

        fun result(nav: NavigationObservation, player: PlayerObservation, cards: CardsObservation) =
            ProtectionObservation(pkg, windowId, displayId, rootBounds, nav, player, cards,
                queries, (clock() - started).coerceAtLeast(0))

        private fun rect(node: StructuralNode): MaskRect? {
            check()
            if (!node.visible || node.packageName != pkg || node.windowId != windowId) return null
            val b = node.bounds
            return MaskRect(maxOf(rootBounds.left, b.left), maxOf(rootBounds.top, b.top),
                minOf(rootBounds.right, b.right), minOf(rootBounds.bottom, b.bottom))
                .takeIf { it.width > 0 && it.height > 0 }
        }

        private fun matches(scope: StructuralNode, id: String, use: (StructuralNode) -> Unit) {
            check(); queries++
            val nodes = scope.findByViewId("$pkg:id/$id")
            try {
                if (nodes.size > MAX_MATCHES) throw Incomplete("TOO_MANY_MATCHES")
                nodes.forEach { node -> if (rect(node) != null) use(node) }
            } finally { nodes.forEach { it.release() } }
        }

        private fun has(scope: StructuralNode, ids: List<String>): Boolean {
            for (id in ids) {
                var found = false
                matches(scope, id) { found = true }
                if (found) return true
            }
            return false
        }

        private fun tabRect(node: StructuralNode): MaskRect? = rect(node)?.takeIf {
            it.top >= rootBounds.top + rootBounds.height * .70 &&
                it.height <= rootBounds.height * .18 && it.width <= rootBounds.width * .36
        }

        fun navigation(settings: HidingSettings): NavigationObservation {
            val regions = linkedMapOf<String, MaskRect>()
            var anchor: MaskRect? = null
            return try {
                if (pkg == IG) {
                    if (!settings.instagramReels && !settings.instagramExplore)
                        return NavigationObservation(verified = true, reason = "DISABLED")
                    val names = buildList {
                        add("feed_tab")
                        if (settings.instagramReels) add("clips_tab")
                        if (settings.instagramExplore) add("search_tab")
                    }
                    var ambiguous = false
                    for (name in names) {
                        var count = 0
                        matches(root, name) { node ->
                            val b = tabRect(node) ?: return@matches
                            count++
                            if (name == "search_tab") searchSelected = node.selected
                            val bar = MaskRect(rootBounds.left, b.top, rootBounds.right, b.bottom)
                            if (anchor == null) anchor = bar
                            else if (anchor != bar) ambiguous = true
                            if (name != "feed_tab") regions[name] = b
                        }
                        if (count > 1) ambiguous = true
                        if (name == "search_tab" && count == 0) searchSelected = false
                    }
                    if (ambiguous) return NavigationObservation(reason = "AMBIGUOUS_NAVIGATION")
                } else {
                    if (!settings.youtubeShorts)
                        return NavigationObservation(verified = true, reason = "DISABLED")
                    var bars = 0
                    matches(root, "pivot_bar") { bar ->
                        val b = rect(bar) ?: return@matches
                        if (b.top < rootBounds.top + rootBounds.height * .70 ||
                            b.height > rootBounds.height * .18 || b.width < rootBounds.width * .60)
                            return@matches
                        bars++
                        anchor = b
                        children(bar, 8) { cell ->
                            val cellBounds = tabRect(cell) ?: return@children
                            if (navigationShorts(cell, 0)) regions["shorts_tab"] = cellBounds
                        }
                    }
                    if (bars > 1) return NavigationObservation(reason = "AMBIGUOUS_NAVIGATION")
                }
                NavigationObservation(regions, anchor, true,
                    if (anchor == null) "NO_KNOWN_NAVIGATION" else "KNOWN_NAVIGATION")
            } catch (error: RuntimeException) {
                NavigationObservation(reason = reason(error))
            }
        }

        /** Only a known bottom bar's direct cells and two levels of labels.
         * The platform adapter reduces each permitted label to a token immediately. */
        private fun navigationShorts(node: StructuralNode, depth: Int): Boolean {
            check()
            if (node.controlToken(navigation = true) == ControlToken.SHORTS) return true
            if (depth >= 2) return false
            var found = false
            children(node, 8) { child ->
                if (!found && navigationShorts(child, depth + 1)) found = true
            }
            return found
        }

        private fun children(node: StructuralNode, max: Int, use: (StructuralNode) -> Unit) {
            check()
            val count = node.childCount
            if (count > max) throw Incomplete("SCOPED_CHILD_LIMIT")
            for (index in 0 until count) {
                check(); queries++
                val child = node.childAt(index) ?: throw Incomplete("CHILD_UNAVAILABLE")
                try { if (rect(child) != null) use(child) } finally { child.release() }
            }
        }

        fun player(settings: HidingSettings): PlayerObservation { return try {
            if (pkg == IG && settings.instagramExplore) {
                val selected = searchSelected ?: run {
                    var value = false
                    matches(root, "search_tab") { if (tabRect(it) != null && it.selected) value = true }
                    value
                }
                if (selected) {
                    var explore: MaskRect? = null
                    matches(root, "swipeable_tab_view_pager") { pager ->
                        matches(pager, "action_bar_search_edit_text") { control ->
                            if (control.actionable) explore = rect(pager)
                        }
                    }
                    if (explore != null) return PlayerObservation(explore, "INSTAGRAM_EXPLORE", true,
                        "EXPLORE_TAB_AND_SEARCH_CONTROL")
                    return PlayerObservation(kind = "INSTAGRAM_EXPLORE", reason = "EXPLORE_UNCONFIRMED")
                }
            }
            if ((pkg == IG && !settings.instagramReels) || (pkg == YT && !settings.youtubeShorts))
                return PlayerObservation(verified = true, reason = "DISABLED")
            val ids = if (pkg == IG) IG_PLAYERS else YT_PLAYERS
            val kind = if (pkg == IG) "INSTAGRAM_REELS" else "YOUTUBE_SHORTS"
            val observedPlayers = linkedSetOf<MaskRect>()
            var confirmed: MaskRect? = null
            for (id in ids) {
                matches(root, id) { candidate ->
                    val b = rect(candidate) ?: return@matches
                    if (b.width < rootBounds.width * .65 || b.height < rootBounds.height * .65)
                        return@matches
                    observedPlayers += b
                    if (confirmed == null && confirmedPlayer(candidate)) confirmed = b
                }
                if (confirmed != null) break
            }
            when {
                confirmed != null -> PlayerObservation(confirmed, kind, true, "PLAYER_AND_CONTROLS")
                observedPlayers.size == 1 -> PlayerObservation(observedPlayers.single(), kind,
                    verified = false, reason = "PLAYER_CONTROLS_UNCONFIRMED")
                observedPlayers.size > 1 -> PlayerObservation(kind = kind, reason = "PLAYER_GEOMETRY_AMBIGUOUS")
                else -> PlayerObservation(verified = true, reason = "NO_KNOWN_PLAYER")
            }
        } catch (error: RuntimeException) { PlayerObservation(reason = reason(error)) } }

        private fun confirmedPlayer(player: StructuralNode): Boolean {
            if (pkg == IG) {
                val context = has(player, listOf("clips_media_component", "clips_video_container",
                    "clips_viewer_title", "clips_viewer_audio_attribution", "clips_viewer_music_attribution"))
                if (!context) return false
                val controls = listOf(
                    listOf("like_button", "clips_viewer_like_button"),
                    listOf("comment_button", "clips_viewer_comment_button"),
                    listOf("direct_share_button", "clips_viewer_share_button"),
                ).count { has(player, it) }
                return controls >= 2
            }
            val signals = linkedSetOf<ControlToken>()
            YT_SIGNALS.forEach { (token, ids) -> if (has(player, ids)) signals += token }
            if (enoughSignals(signals)) return true
            // Some YouTube versions expose control descriptions without resource IDs.
            // Read only small actionable controls in the player's right-hand rail;
            // captions, authors, comments and ordinary feed content are never scanned.
            var visited = 0
            fun visit(node: StructuralNode, depth: Int) {
                check()
                if (++visited > 80 || depth > 12) throw Incomplete("PLAYER_SCOPE_LIMIT")
                val localId = node.viewId.substringAfter(":id/", "")
                if (localId in YT_PRIVATE_SUBTREES) return
                val b = rect(node) ?: return
                val button = node.className in setOf("android.widget.Button", "android.widget.ImageButton",
                    "android.view.View", "android.view.ViewGroup")
                if (button && node.viewId.isEmpty() && node.actionable &&
                    b.left >= rootBounds.left + rootBounds.width * .65 &&
                    b.width <= rootBounds.width * .35 && b.height <= rootBounds.height * .15) {
                    node.controlToken(navigation = false)?.let { signals += it }
                }
                if (!enoughSignals(signals)) children(node, 24) { visit(it, depth + 1) }
            }
            visit(player, 0)
            return enoughSignals(signals)
        }

        private fun enoughSignals(signals: Set<ControlToken>): Boolean {
            val controls = signals.count { it in CONTROL_SIGNALS }
            val context = signals.count { it == ControlToken.SHORTS || it == ControlToken.REMIX }
            return controls >= 2 && controls + context * 2 >= 4
        }

        fun cards(settings: HidingSettings): CardsObservation { return try {
            if ((pkg == IG && !settings.instagramReels) || (pkg == YT && !settings.youtubeShorts))
                return CardsObservation(verified = true, reason = "DISABLED")
            val regions = linkedMapOf<String, MaskRect>()
            for (id in if (pkg == IG) IG_CARDS else YT_CARDS) {
                var index = 0
                matches(root, id) { card ->
                    val b = rect(card) ?: return@matches
                    // Resource IDs designate the entire dedicated shelf; no caption
                    // or title is needed to decide whether it is a Reels/Shorts shelf.
                    if (b.width >= rootBounds.width * .55 && b.height < rootBounds.height * .80)
                        regions["$id:${index++}"] = b
                }
            }
            CardsObservation(regions, true, if (regions.isEmpty()) "NO_KNOWN_CARDS" else "KNOWN_CARDS")
        } catch (error: RuntimeException) { CardsObservation(reason = reason(error)) } }

        private fun reason(error: RuntimeException) = (error as? Incomplete)?.code ?: "QUERY_UNAVAILABLE"
    }

    private class Incomplete(val code: String) : RuntimeException()

    companion object {
        private const val IG = "com.instagram.android"
        private const val YT = "com.google.android.youtube"
        private const val MAX_QUERIES = 180
        private const val MAX_MATCHES = 16
        private const val MAX_READ_MS = 450L
        private val IG_PLAYERS = listOf("clips_viewer_view_pager", "clips_viewer_recycler_view",
            "clips_viewer_root", "clips_viewer_container")
        private val YT_PLAYERS = listOf("reel_recycler", "reel_watch_fragment_root",
            "reel_watch_player", "shorts_player_container")
        private val IG_CARDS = listOf("clips_tray_container", "clips_netego_container")
        private val YT_CARDS = listOf("reel_shelf", "reel_shelf_renderer", "shorts_shelf")
        private val YT_SIGNALS = linkedMapOf(
            ControlToken.SHORTS to listOf("reel_player_shorts_logo"),
            ControlToken.LIKE to listOf("like_button", "reel_like_button"),
            ControlToken.DISLIKE to listOf("dislike_button", "reel_dislike_button"),
            ControlToken.COMMENTS to listOf("reel_comment_button", "comments_button"),
            ControlToken.SHARE to listOf("reel_share_button", "share_button"),
            ControlToken.REMIX to listOf("reel_remix_button"),
        )
        private val CONTROL_SIGNALS = setOf(ControlToken.LIKE, ControlToken.DISLIKE,
            ControlToken.COMMENTS, ControlToken.SHARE)
        private val YT_PRIVATE_SUBTREES = setOf("reel_video_title", "reel_channel_name",
            "reel_description", "reel_player_subhead", "reel_player_caption",
            "reel_player_caption_text", "reel_metapanel", "comments_section")
    }
}
