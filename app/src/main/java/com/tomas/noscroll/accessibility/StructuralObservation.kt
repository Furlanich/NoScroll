package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect

/**
 * Resultado de una lectura, con coordenadas relativas a la pantalla.
 * Nunca retiene nodos, etiquetas, nombres, publicaciones ni descripciones.
 */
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

/** verified también puede confirmar ausencia; anchor identifica la geometría de la barra. */
data class NavigationObservation(
    val regions: Map<String, MaskRect> = emptyMap(),
    val anchor: MaskRect? = null,
    val verified: Boolean = false,
    val reason: String = "UNAVAILABLE",
)

/** Una geometría sin verificar puede conservar un escudo previo, pero no autoriza Atrás. */
data class PlayerObservation(
    val rect: MaskRect? = null,
    val kind: String? = null,
    val verified: Boolean = false,
    val reason: String = "UNAVAILABLE",
)

/** Las tarjetas requieren coordenadas actuales; no se recuerdan después de un scroll. */
data class CardsObservation(
    val regions: Map<String, MaskRect> = emptyMap(),
    val verified: Boolean = false,
    val reason: String = "UNAVAILABLE",
)

/** Únicos significados que pueden salir de la lectura de una etiqueta permitida. */
enum class ControlToken { SHORTS, LIKE, DISLIKE, COMMENTS, SHARE, REMIX }

/**
 * Contrato acotado que también permite nodos sintéticos, sin depender de Android.
 * No ofrece text ni contentDescription. childAt sólo se usa bajo una barra o un
 * reproductor identificado; nunca para recorrer todos los hijos de la raíz.
 */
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

/** Reconocer una estructura no significa que toda la protección esté confirmada. */
internal fun ProtectionObservation.hasKnownLayout(): Boolean =
    navigation.anchor != null || (player.kind != null && player.rect != null) ||
        cards.regions.isNotEmpty()
