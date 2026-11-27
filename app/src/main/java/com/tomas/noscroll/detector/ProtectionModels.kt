package com.tomas.noscroll.detector

/** Rectángulo en píxeles de pantalla, con bordes derecho e inferior exclusivos. */
data class MaskRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/** Selección de secciones bloqueadas; ocultar cubiertas es una preferencia aparte. */
data class HidingSettings(
    val instagramReels: Boolean,
    val instagramExplore: Boolean,
    val youtubeShorts: Boolean,
)
