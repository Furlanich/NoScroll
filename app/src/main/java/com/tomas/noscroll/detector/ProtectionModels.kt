package com.tomas.noscroll.detector

/**
 * Rectángulo en píxeles de pantalla, con bordes derecho e inferior exclusivos.
 *
 * EN: Rectangle in screen pixels, with exclusive right and bottom edges.
 */
data class MaskRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/**
 * Selección de secciones bloqueadas; ocultar cubiertas es una preferencia aparte.
 *
 * EN: Selection of blocked sections; hiding overlays is a separate preference.
 */
data class HidingSettings(
    val instagramReels: Boolean,
    val instagramExplore: Boolean,
    val youtubeShorts: Boolean,
)
