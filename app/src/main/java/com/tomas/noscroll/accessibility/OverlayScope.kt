package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect

/**
 * Todas las coordenadas son de pantalla; el scope conserva la ventana de origen.
 *
 * EN: All coordinates are screen-relative; the scope retains the originating window.
 */
data class OverlayScope(
    val pkg: String,
    val windowId: Int,
    val displayId: Int,
    val bounds: MaskRect,
    val orientation: Int,
)

internal fun MaskRect.inside(bounds: MaskRect): Boolean =
    width > 0 && height > 0 && bounds.width > 0 && bounds.height > 0 &&
        left >= bounds.left && top >= bounds.top && right <= bounds.right && bottom <= bounds.bottom

internal enum class OverlayLayer(val z: Int) { CARDS(10), NAVIGATION(20), PLAYER(30) }

/**
 * Un recurso por región: nunca hay una superficie táctil transparente de pantalla completa.
 *
 * EN: One resource per region: never a transparent touch surface covering the entire screen.
 */
internal interface OverlayHandle {
    fun move(rect: MaskRect)
    fun release()
}

/**
 * Propiedad y reconciliación independientes de Android, usadas por las ventanas de accesibilidad.
 * No tiene reloj: sólo una observación del servicio puede reemplazar o retirar regiones.
 *
 * EN: Android-independent ownership and reconciliation used by accessibility windows. There is no
 * clock: only a service observation can replace or remove regions.
 */
internal class OverlayRegions(
    private val create: (OverlayScope, OverlayLayer, MaskRect) -> OverlayHandle,
    private val onFailure: (String) -> Unit,
    private val onNavigationChanged: (Int) -> Unit = {},
) {
    private data class Region(val handle: OverlayHandle, var rect: MaskRect)
    private val layers = OverlayLayer.entries.associateWith { linkedMapOf<String, Region>() }
    private var scope: OverlayScope? = null

    fun count(layer: OverlayLayer) = layers.getValue(layer).size

    fun show(layer: OverlayLayer, current: OverlayScope, requested: Map<String, MaskRect>) {
        if (current != scope) {
            // Una región nunca se reutiliza en otra ventana, pantalla u orientación.
            // EN: A region is never reused across a different window, display or orientation.
            clear()
            scope = current
        }
        val regions = layers.getValue(layer)
        val desired = requested.filterValues { it.inside(current.bounds) }
        if (desired.size != requested.size) onFailure("INVALID_REGION_GEOMETRY")
        var changed = false
        for ((id, rect) in desired) {
            val old = regions[id]
            if (old?.rect == rect) continue
            try {
                if (old == null) {
                    regions[id] = Region(create(current, layer, rect), rect)
                } else {
                    // Mover la misma ventana evita desmontarla y crear un hueco
                    // táctil cada vez que cambia ligeramente su geometría.
                    // EN: Moving the same window avoids removing it and creating a gap in touch
                    // protection whenever its geometry changes slightly.
                    old.handle.move(rect)
                    old.rect = rect
                }
                changed = true
            } catch (e: RuntimeException) {
                regions.remove(id)?.let { release(it.handle) }
                onFailure(e.javaClass.simpleName)
                changed = true
            }
        }
        // La lista es una copia: retirar regiones no modifica el iterador del mapa.
        // EN: This list is a copy: removing regions does not mutate the map iterator.
        for (id in regions.keys.filter { it !in desired }) {
            regions.remove(id)?.let { release(it.handle) }
            changed = true
        }
        if (layer == OverlayLayer.NAVIGATION && changed) onNavigationChanged(regions.size)
    }

    fun clear(layer: OverlayLayer) {
        val regions = layers.getValue(layer)
        val changed = regions.isNotEmpty()
        regions.values.forEach { release(it.handle) }
        regions.clear()
        if (layer == OverlayLayer.NAVIGATION && changed) onNavigationChanged(0)
    }

    fun clear() {
        OverlayLayer.entries.forEach(::clear)
        scope = null
    }

    private fun release(handle: OverlayHandle) {
        try {
            handle.release()
        } catch (e: RuntimeException) {
            onFailure(e.javaClass.simpleName)
        }
    }
}
