package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect

/**
 * Un reproductor ya confirmado conserva escudo si su contenedor sigue visible
 * con igual geometría aunque falten controles. Esto nunca autoriza Atrás.
 *
 * EN: A previously confirmed player keeps its shield if its container remains visible with the same
 * geometry, even when controls are missing. This never authorizes Back.
 */
class PlayerCoverState {
    private var confirmedScope: OverlayScope? = null
    private var confirmedKind: String? = null
    private var confirmedRect: MaskRect? = null

    fun observe(current: OverlayScope, player: PlayerObservation): MaskRect? {
        if (player.verified && player.kind != null && player.rect != null) {
            confirmedScope = current
            confirmedKind = player.kind
            confirmedRect = player.rect
            return confirmedRect
        }

        // Una lectura incompleta sólo conserva el escudo si todavía describe
        // exactamente el contenedor confirmado. No se adivina una posición nueva.
        // EN: An incomplete read only retains the shield if it still describes exactly the
        // confirmed container. No new position is guessed.
        val canRetain = !player.verified && confirmedScope == current &&
            confirmedKind != null && player.kind == confirmedKind && player.rect == confirmedRect
        if (canRetain) return confirmedRect

        clear()
        return null
    }

    fun clear() {
        confirmedScope = null
        confirmedKind = null
        confirmedRect = null
    }
}
