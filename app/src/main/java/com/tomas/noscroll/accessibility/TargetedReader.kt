package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.detector.MaskRect

/**
 * Busca identificadores conocidos y consulta sólo sus subárboles delimitados.
 * No recorre todos los hijos de la raíz ni conserva textos de la pantalla.
 * Navegación, reproductor y tarjetas producen resultados independientes.
 *
 * EN: Searches known identifiers and queries only their bounded subtrees. Does not traverse all
 * root children or retain screen text. Navigation, player and cards produce independent results.
 */
class TargetedReader(private val clock: () -> Long) {
    fun read(
        root: StructuralNode,
        settings: HidingSettings,
        shouldContinue: () -> Boolean = { true },
    ): ProtectionObservation {
        val started = clock()
        var readSession: ReadSession? = null
        return try {
            val session = ReadSession(root, started, shouldContinue).also { readSession = it }
            if (session.packageName != IG && session.packageName != YT) return session.result(
                NavigationObservation(reason = "UNSUPPORTED_PACKAGE"),
                PlayerObservation(reason = "UNSUPPORTED_PACKAGE"),
                CardsObservation(reason = "UNSUPPORTED_PACKAGE"))
            session.check()
            if (session.rootBounds.width <= 0 || session.rootBounds.height <= 0 || !root.visible)
                throw Incomplete("ROOT_UNAVAILABLE")
            val navigation = session.navigation(settings)
            val player = session.player(settings)
            val cards = session.cards(settings)
            session.result(navigation, player, cards)
        } catch (error: RuntimeException) {
            val reason = (error as? Incomplete)?.code ?: "ROOT_UNAVAILABLE"
            ProtectionObservation(readSession?.packageName.orEmpty(), readSession?.windowId ?: -1,
                readSession?.displayId ?: 0, readSession?.rootBounds ?: MaskRect(0, 0, 0, 0),
                NavigationObservation(reason = reason), PlayerObservation(reason = reason),
                CardsObservation(reason = reason), readSession?.queries ?: 0,
                (clock() - started).coerceAtLeast(0))
        }
    }

    private inner class ReadSession(
        val root: StructuralNode,
        val started: Long,
        val shouldContinue: () -> Boolean,
    ) {
        val packageName = root.packageName
        val windowId = root.windowId
        val displayId = root.displayId
        val rootBounds = root.bounds
        var queries = 0
        private var searchSelected: Boolean? = null

        // El presupuesto es compartido por la lectura completa. Cancelar una sesión
        // evita nuevas consultas; no puede interrumpir una llamada a Android ya iniciada.
        // EN: The budget is shared across the entire read. Cancelling a session prevents new
        // queries but cannot interrupt an Android call already in progress.
        fun check() {
            if (!shouldContinue()) throw Incomplete("CANCELLED")
            if (clock() - started > MAX_READ_MS || queries >= MAX_QUERIES)
                throw Incomplete("READ_BUDGET")
        }

        fun result(nav: NavigationObservation, player: PlayerObservation, cards: CardsObservation) =
            ProtectionObservation(packageName, windowId, displayId, rootBounds, nav, player, cards,
                queries, (clock() - started).coerceAtLeast(0))

        private fun rect(node: StructuralNode): MaskRect? {
            check()
            if (!node.visible || node.packageName != packageName || node.windowId != windowId) return null
            val bounds = node.bounds
            return MaskRect(maxOf(rootBounds.left, bounds.left), maxOf(rootBounds.top, bounds.top),
                minOf(rootBounds.right, bounds.right), minOf(rootBounds.bottom, bounds.bottom))
                .takeIf { it.width > 0 && it.height > 0 }
        }

        /**
         * Los nodos encontrados son temporales y se liberan aunque la consulta falle.
         *
         * EN: Found nodes are temporary and are released even if the query fails.
         */
        private fun matches(scope: StructuralNode, id: String, use: (StructuralNode) -> Unit) {
            check()
            queries++
            val nodes = scope.findByViewId("$packageName:id/$id")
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

        // Una coincidencia por ID fuera de la zona inferior no autoriza tapar la pantalla.
        // EN: An ID match outside the bottom area does not authorize covering the screen.
        private fun tabRect(node: StructuralNode): MaskRect? = rect(node)?.takeIf {
            it.top >= rootBounds.top + rootBounds.height * 0.70 &&
                it.height <= rootBounds.height * 0.18 && it.width <= rootBounds.width * 0.36
        }

        /**
         * Cada superficie informa sus propios fallos: el feed no invalida la barra.
         *
         * EN: Each surface reports its own failures: the feed does not invalidate the navigation
         * bar.
         */
        fun navigation(settings: HidingSettings): NavigationObservation {
            return try {
                if (packageName == IG) instagramNavigation(settings) else youtubeNavigation(settings)
            } catch (error: RuntimeException) {
                NavigationObservation(reason = reason(error))
            }
        }

        private fun instagramNavigation(settings: HidingSettings): NavigationObservation {
            if (!settings.instagramReels && !settings.instagramExplore) {
                return NavigationObservation(verified = true, reason = "DISABLED")
            }
            val names = buildList {
                add("feed_tab") // Sirve de referencia geométrica; no se cubre.
                // EN: Used as a geometry reference; it is not covered.
                if (settings.instagramReels) add("clips_tab")
                if (settings.instagramExplore) add("search_tab")
            }
            val regions = linkedMapOf<String, MaskRect>()
            var anchor: MaskRect? = null
            var ambiguous = false
            for (name in names) {
                var count = 0
                matches(root, name) { node ->
                    val bounds = tabRect(node) ?: return@matches
                    count++
                    if (name == "search_tab") searchSelected = node.selected
                    val bar = MaskRect(rootBounds.left, bounds.top, rootBounds.right, bounds.bottom)
                    if (anchor == null) anchor = bar else if (anchor != bar) ambiguous = true
                    if (name != "feed_tab") regions[name] = bounds
                }
                if (count > 1) ambiguous = true
                if (name == "search_tab" && count == 0) searchSelected = false
            }
            if (ambiguous) return NavigationObservation(reason = "AMBIGUOUS_NAVIGATION")
            return NavigationObservation(
                regions, anchor, true,
                if (anchor == null) "NO_KNOWN_NAVIGATION" else "KNOWN_NAVIGATION",
            )
        }

        private fun youtubeNavigation(settings: HidingSettings): NavigationObservation {
            if (!settings.youtubeShorts) {
                return NavigationObservation(verified = true, reason = "DISABLED")
            }
            val regions = linkedMapOf<String, MaskRect>()
            var anchor: MaskRect? = null
            var bars = 0
            var ambiguous = false
            matches(root, "pivot_bar") { bar ->
                val bounds = rect(bar) ?: return@matches
                if (bounds.top < rootBounds.top + rootBounds.height * 0.70 ||
                    bounds.height > rootBounds.height * 0.18 || bounds.width < rootBounds.width * 0.60) {
                    return@matches
                }
                bars++
                anchor = bounds
                // La barra puede envolver sus celdas en uno o dos grupos de ancho completo.
                // Sólo leemos etiquetas al alcanzar una celda del tamaño de una pestaña.
                // EN: The bar can wrap cells in one or two full-width groups. Labels are only
                // read after reaching a tab-sized cell.
                fun visit(node: StructuralNode, depth: Int) {
                    val nodeBounds = rect(node) ?: return
                    if (!nodeBounds.inside(bounds)) return
                    val cell = tabRect(node)?.takeIf {
                        it.height >= bounds.height * 0.65 && it.width >= bounds.width / 8
                    }
                    if (cell != null) {
                        if (navigationShorts(node, 0)) {
                            val previous = regions.put("shorts_tab", cell)
                            if (previous != null && previous != cell) ambiguous = true
                        }
                        return
                    }
                    if (depth < 2) children(node, 8) { visit(it, depth + 1) }
                }
                children(bar, 8) { visit(it, 0) }
            }
            if (bars > 1 || ambiguous) return NavigationObservation(reason = "AMBIGUOUS_NAVIGATION")
            return NavigationObservation(
                regions, anchor, anchor == null || regions.isNotEmpty(),
                when {
                    anchor == null -> "NO_KNOWN_NAVIGATION"
                    regions.isEmpty() -> "SHORTS_TAB_UNCONFIRMED"
                    else -> "KNOWN_NAVIGATION"
                },
            )
        }

        /**
         * Sólo celdas de una barra ya identificada, hasta dos niveles de etiquetas.
         * El adaptador convierte las etiquetas a categorías antes de devolverlas.
         *
         * EN: Only cells of an already identified bar, with at most two label levels. The adapter
         * converts labels to categories before returning them.
         */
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

        /**
         * Recorrido permitido sólo bajo una barra o un reproductor reconocido.
         *
         * EN: Traversal is permitted only below a recognized bar or player.
         */
        private fun children(node: StructuralNode, max: Int, use: (StructuralNode) -> Unit) {
            check()
            val count = node.childCount
            if (count > max) throw Incomplete("SCOPED_CHILD_LIMIT")
            for (index in 0 until count) {
                check()
                queries++
                val child = node.childAt(index) ?: throw Incomplete("CHILD_UNAVAILABLE")
                try { if (rect(child) != null) use(child) } finally { child.release() }
            }
        }

        fun player(settings: HidingSettings): PlayerObservation {
            return try {
                if (packageName == IG && settings.instagramExplore) {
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
                if ((packageName == IG && !settings.instagramReels) || (packageName == YT && !settings.youtubeShorts))
                    return PlayerObservation(verified = true, reason = "DISABLED")
                if (packageName == YT) youtubePlayerStructure()?.let { return it }
                val ids = if (packageName == IG) IG_PLAYERS else YT_PLAYERS
                val kind = if (packageName == IG) "INSTAGRAM_REELS" else "YOUTUBE_SHORTS"
                val observedPlayers = linkedSetOf<MaskRect>()
                var confirmed: MaskRect? = null
                for (id in ids) {
                    matches(root, id) { candidate ->
                        val bounds = rect(candidate) ?: return@matches
                        if (bounds.width < rootBounds.width * 0.65 || bounds.height < rootBounds.height * 0.65)
                            return@matches
                        observedPlayers += bounds
                        if (confirmed == null && confirmedPlayer(candidate)) confirmed = bounds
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
            } catch (error: RuntimeException) {
                PlayerObservation(reason = reason(error))
            }
        }

        /**
         * Algunos reproductores no exponen botones como hijos del contenedor de video.
         * Las búsquedas sobre esos nodos pueden devolver cero descendientes aunque la
         * raíz encuentre los controles. Consultamos sólo tres IDs desde la raíz y
         * exigimos igual geometría de video/recycler dentro del fragmento grande.
         * El rectángulo cubierto es el del reproductor,
         * sin extenderlo a la barra. Un único ID o un video normal no bastan.
         *
         * EN: Some players do not expose buttons as video-container children. Require all
         * Queries on those nodes may return no descendants even when root queries find
         * the controls. Query only three IDs from the root and require matching video/
         * recycler geometry inside a large fragment, all visible in the same window.
         * Cover the player rectangle without extending it over navigation. One ID or an
         * ordinary video is insufficient.
         */
        private fun youtubePlayerStructure(): PlayerObservation? {
            val fragments = mutableListOf<MaskRect>()
            val players = mutableSetOf<MaskRect>()
            val confirmed = linkedSetOf<MaskRect>()
            matches(root, "reel_watch_fragment_root") { fragment ->
                val outer = rect(fragment) ?: return@matches
                if (outer.width >= rootBounds.width * 0.65 && outer.height >= rootBounds.height * 0.65)
                    fragments += outer
            }
            if (fragments.isEmpty()) return null
            matches(root, "reel_watch_player") { player -> rect(player)?.let(players::add) }
            matches(root, "reel_recycler") { recycler ->
                val bounds = rect(recycler) ?: return@matches
                if (bounds.width >= rootBounds.width * 0.65 && bounds.height >= rootBounds.height * 0.65 &&
                    bounds in players && fragments.any { bounds.inside(it) }) confirmed += bounds
            }
            if (confirmed.size > 1) return PlayerObservation(kind = "YOUTUBE_SHORTS", reason = "PLAYER_GEOMETRY_AMBIGUOUS")
            return confirmed.singleOrNull()?.let {
                PlayerObservation(it, "YOUTUBE_SHORTS", true, "SHORTS_CONTAINER_AND_PLAYER")
            }
        }

        private fun confirmedPlayer(player: StructuralNode): Boolean {
            if (packageName == IG) {
                val hasReelsContext = has(player, listOf("clips_media_component", "clips_video_container",
                    "clips_viewer_title", "clips_viewer_audio_attribution", "clips_viewer_music_attribution"))
                if (!hasReelsContext) return false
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
            // Algunas versiones no publican IDs para los botones. La alternativa
            // admite sólo controles pequeños del lateral derecho de un reproductor
            // ya identificado; excluye los subárboles conocidos de contenido personal.
            // EN: Some versions do not expose button IDs. The fallback accepts only small controls
            // on the right side of an already identified player and excludes known subtrees
            // containing personal content.
            var visited = 0
            fun visit(node: StructuralNode, depth: Int) {
                check()
                if (++visited > 80 || depth > 12) throw Incomplete("PLAYER_SCOPE_LIMIT")
                val localId = node.viewId.substringAfter(":id/", "")
                if (localId in YT_PRIVATE_SUBTREES) return
                val bounds = rect(node) ?: return
                val button = node.className in setOf("android.widget.Button", "android.widget.ImageButton",
                    "android.view.View", "android.view.ViewGroup")
                if (button && node.viewId.isEmpty() && node.actionable &&
                    bounds.left >= rootBounds.left + rootBounds.width * 0.65 &&
                    bounds.width <= rootBounds.width * 0.35 && bounds.height <= rootBounds.height * 0.15) {
                    node.controlToken(navigation = false)?.let { signals += it }
                }
                if (!enoughSignals(signals)) children(node, 24) { visit(it, depth + 1) }
            }
            visit(player, 0)
            return enoughSignals(signals)
        }

        // Exigimos varios controles dentro del mismo contenedor para no confundir
        // un video común con Shorts. Estos umbrales son heurísticas de compatibilidad.
        // EN: Several controls within the same container are required to avoid mistaking an
        // ordinary video for Shorts. These thresholds are compatibility heuristics.
        private fun enoughSignals(signals: Set<ControlToken>): Boolean {
            val controls = signals.count { it in CONTROL_SIGNALS }
            val contextSignals = signals.count { it == ControlToken.SHORTS || it == ControlToken.REMIX }
            return controls >= 2 && controls + contextSignals * 2 >= 4
        }

        fun cards(settings: HidingSettings): CardsObservation {
            return try {
                if ((packageName == IG && !settings.instagramReels) || (packageName == YT && !settings.youtubeShorts))
                    return CardsObservation(verified = true, reason = "DISABLED")
                val regions = linkedMapOf<String, MaskRect>()
                for (id in if (packageName == IG) IG_CARDS else YT_CARDS) {
                    var index = 0
                    matches(root, id) { card ->
                        val bounds = rect(card) ?: return@matches
                        // El ID identifica el estante específico. No hace falta leer
                        // títulos ni descripciones de las publicaciones que contiene.
                        // EN: The ID identifies the dedicated shelf. There is no need to read the
                        // titles or descriptions of its posts.
                        if (bounds.width >= rootBounds.width * 0.55 && bounds.height < rootBounds.height * 0.80)
                            regions["$id:${index++}"] = bounds
                    }
                }
                CardsObservation(regions, true, if (regions.isEmpty()) "NO_KNOWN_CARDS" else "KNOWN_CARDS")
            } catch (error: RuntimeException) {
                CardsObservation(reason = reason(error))
            }
        }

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
