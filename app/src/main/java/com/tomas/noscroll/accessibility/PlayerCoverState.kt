package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.MaskRect

/** Un reproductor ya confirmado conserva escudo si su contenedor sigue visible
 * con igual geometría aunque falten controles. Esto nunca autoriza Atrás. */
class PlayerCoverState {
    private var scope: OverlayScope? = null
    private var kind: String? = null
    private var rect: MaskRect? = null
    fun observe(current: OverlayScope, player: PlayerObservation): MaskRect? {
        if (player.verified && player.kind != null && player.rect != null) {
            scope = current; kind = player.kind; rect = player.rect
            return rect
        }
        if (!player.verified && scope == current && kind != null && player.kind == kind && player.rect == rect)
            return rect
        clear(); return null
    }
    fun clear() { scope = null; kind = null; rect = null }
}
