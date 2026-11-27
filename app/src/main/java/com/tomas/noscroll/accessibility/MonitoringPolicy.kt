package com.tomas.noscroll.accessibility

import com.tomas.noscroll.detector.HidingSettings

/** Política sin Android: sólo una app seleccionada y una pantalla utilizable
 * habilitan consultas estructurales periódicas. */
object MonitoringPolicy {
    fun shouldRead(packageName: String?, interactive: Boolean, locked: Boolean,
                   settings: HidingSettings): Boolean {
        if (!interactive || locked) return false
        return when (packageName) {
            "com.instagram.android" -> settings.instagramReels || settings.instagramExplore
            "com.google.android.youtube" -> settings.youtubeShorts
            else -> false
        }
    }
}
