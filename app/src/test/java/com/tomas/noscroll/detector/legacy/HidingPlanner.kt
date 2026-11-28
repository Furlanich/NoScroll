package com.tomas.noscroll.detector

// Referencia del motor anterior para pruebas sintéticas; no se incluye en el APK.
// EN: Reference implementation of the previous engine for synthetic tests; not included in the APK.

data class MaskPlan(val regions: List<MaskRect> = emptyList(), val shield: MaskRect? = null)

/**
 * Sólo coordenadas de elementos identificados: no se tapa una franja fija.
 * Un árbol incompleto nunca crea ni conserva una cubierta.
 *
 * EN: Only coordinates of identified elements: no fixed strip is covered. An incomplete tree never
 * creates or retains an overlay.
 */
object HidingPlanner {
    private const val INSTAGRAM = "com.instagram.android"
    private const val YOUTUBE = "com.google.android.youtube"

    fun plan(tree: TreeSnapshot, settings: HidingSettings, blocked: Boolean,
             includeNavigation: Boolean = true): MaskPlan {
        if (!tree.complete || tree.packageName !in setOf(INSTAGRAM, YOUTUBE)) return MaskPlan()
        val root = tree.nodes.firstOrNull() ?: return MaskPlan()
        if (root.width <= 0 || root.height <= 0) return MaskPlan()
        fun rect(node: NodeSnapshot): MaskRect? {
            if (!node.visible || node.packageName != tree.packageName) return null
            val r = MaskRect(maxOf(root.left, node.left), maxOf(root.top, node.top),
                minOf(root.right, node.right), minOf(root.bottom, node.bottom))
            return r.takeIf { it.width > 0 && it.height > 0 }
        }
        if (blocked) return MaskPlan(shield = rect(root))
        val regions = mutableListOf<MaskRect>()
        for ((index, node) in tree.nodes.withIndex()) {
            val r = rect(node) ?: continue
            val id = node.viewId.substringAfter(":id/", "")
            val bottomTab = r.top >= root.top + root.height * 0.70 &&
                r.height <= root.height * 0.18 && r.width <= root.width * 0.36
            if (tree.packageName == INSTAGRAM) {
                if (includeNavigation && bottomTab && ((settings.instagramReels && id == "clips_tab") ||
                        (settings.instagramExplore && id == "search_tab"))) regions += r
                // Sólo estantes específicos que además expongan el encabezado Reels.
                // EN: Only dedicated shelves that also expose the Reels heading.
                if (settings.instagramReels && id in setOf("clips_tray_container", "clips_netego_container") &&
                    tree.visibleSubtree(index).any { it.text.equals("Reels", true) }) regions += r
            } else if (settings.youtubeShorts) {
                if (includeNavigation && bottomTab && (node.text.equals("Shorts", true) || node.description.equals("Shorts", true))) {
                    // Cubrir la celda completa (icono y texto), no sólo su etiqueta.
                    // EN: Cover the whole cell, including icon and text, rather than just its
                    // label.
                    val tab = navigationTab(tree, index)?.let(::rect)
                    if (tab != null && tab.top >= root.top + root.height * 0.70 &&
                        tab.height <= root.height * 0.18 && tab.width <= root.width * 0.36) regions += tab
                }
                if (id in setOf("reel_shelf", "reel_shelf_renderer", "shorts_shelf") &&
                    r.width >= root.width * 0.55 && tree.visibleSubtree(index).any {
                        it.text.equals("Shorts", true) || it.description.equals("Shorts", true)
                    }) regions += r
            }
        }
        return MaskPlan(regions.distinct().take(12))
    }

    private fun navigationTab(tree: TreeSnapshot, index: Int): NodeSnapshot? {
        var child = index
        var parent = tree.nodes[index].parent
        var remaining = tree.nodes.size
        while (parent in tree.nodes.indices && remaining-- > 0) {
            if (tree.nodes[parent].viewId == "$YOUTUBE:id/pivot_bar") return tree.nodes[child]
            child = parent
            parent = tree.nodes[parent].parent
        }
        return null
    }
}
