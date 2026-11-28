package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect

/**
 * Conserva un tab ausente sólo con barra y geometría reconfirmadas por el lector de
 * navegación. Un fallo del lector, otra ventana o una barra distinta invalidan el recuerdo.
 * Tres observaciones ausentes toleran datos transitorios; la cuarta exige retirar la región.
 *
 * EN: Retains a missing tab only when the navigation reader reconfirms the bar and geometry. A
 * reader failure, another window or a different bar invalidates the remembered region. Three
 * missing observations tolerate transient data; the fourth requires removing the region.
 */
class NavigationCoverState(private val maxMissingObservations: Int = 3) {
    private data class Seen(val rect: MaskRect, var missing: Int = 0)
    var window: OverlayScope? = null
        private set
    var retainedCount: Int = 0
        private set
    private var previousAnchor: MaskRect? = null
    private val remembered = linkedMapOf<String, Seen>()

    init { require(maxMissingObservations >= 0) }

    fun observe(current: OverlayScope?, observed: Map<String, MaskRect>?, enabled: Set<String>,
                anchor: MaskRect?, verified: Boolean): Map<String, MaskRect> {
        val validAnchor = anchor?.takeIf { current != null && it.inside(current.bounds) }
        val retain = current != null && current == window && verified &&
            validAnchor != null && validAnchor == previousAnchor
        if (!retain) remembered.clear()
        window = current
        previousAnchor = validAnchor.takeIf { verified }
        retainedCount = 0
        if (current == null || !verified) return emptyMap()

        remembered.keys.retainAll(enabled)
        val valid = observed.orEmpty().filter { (id, rect) ->
            id in enabled && isBottomTab(rect, current.bounds) &&
                (validAnchor == null || rect.inside(validAnchor))
        }
        // Una celda observada ocupando el sitio recordado invalida esa posición.
        // EN: An observed cell occupying the remembered location invalidates that position.
        remembered.entries.removeAll { (id, seen) ->
            id !in valid && valid.any { (otherId, rect) -> otherId != id && intersects(rect, seen.rect) }
        }
        remembered.entries.removeAll { (id, seen) ->
            id !in valid && (!retain || ++seen.missing > maxMissingObservations)
        }
        valid.forEach { (id, rect) -> remembered[id] = Seen(rect) }
        retainedCount = remembered.keys.count { it !in valid }
        return remembered.mapValues { it.value.rect }
    }

    fun clear() {
        window = null
        previousAnchor = null
        remembered.clear()
        retainedCount = 0
    }

    companion object {
        fun isBottomTab(rect: MaskRect, window: MaskRect): Boolean =
            rect.inside(window) && rect.top >= window.top + window.height * 0.70 &&
                rect.height <= window.height * 0.18 && rect.width <= window.width * 0.36

        private fun intersects(a: MaskRect, b: MaskRect) =
            a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
    }
}
