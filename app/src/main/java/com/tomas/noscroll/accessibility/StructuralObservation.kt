package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect

/** Geometry is screen-relative for non-focusable accessibility windows.
 * These values never retain nodes, UI text, captions, usernames or descriptions. */
data class ProtectionObservation(
    val packageName: String,
    val windowId: Int,
    val displayId: Int,
    val bounds: MaskRect,
    val navigation: NavigationObservation,
    val player: PlayerObservation,
    val cards: CardsObservation,
    val queries: Int,
    val durationMs: Long,
)

data class NavigationObservation(
    val regions: Map<String, MaskRect> = emptyMap(),
    val anchor: MaskRect? = null,
    val verified: Boolean = false,
    val reason: String = "UNAVAILABLE",
)

data class PlayerObservation(
    val rect: MaskRect? = null,
    val kind: String? = null,
    val verified: Boolean = false,
    val reason: String = "UNAVAILABLE",
)

data class CardsObservation(
    val regions: Map<String, MaskRect> = emptyMap(),
    val verified: Boolean = false,
    val reason: String = "UNAVAILABLE",
)

/** The only semantic values allowed to escape a known navigation/control label. */
enum class ControlToken { SHORTS, LIKE, DISLIKE, COMMENTS, SHARE, REMIX }

/** Small platform boundary for deterministic tests. The reader never traverses
 * root children: childAt is permitted only beneath a recognized pivot/player. */
interface StructuralNode {
    val packageName: String
    val windowId: Int
    val displayId: Int
    val bounds: MaskRect
    val visible: Boolean
    val selected: Boolean
    val actionable: Boolean
    val viewId: String
    val className: String
    val childCount: Int
    fun childAt(index: Int): StructuralNode?
    fun findByViewId(fullId: String): List<StructuralNode>
    fun controlToken(navigation: Boolean): ControlToken?
    fun release()
}
