package com.tomas.noscroll.preferences

import android.content.Context
import android.content.SharedPreferences

/**
 * Único almacenamiento persistente de la app: cuatro preferencias de configuración.
 * Las claves forman parte de la compatibilidad de actualizaciones; no renombrar
 * sin migración. No se guarda actividad del usuario ni estado de las ventanas.
 *
 * EN: The app's only persistent storage: four configuration preferences. Keys are part of update
 * compatibility; do not rename them without a migration. No user activity or window state is
 * stored.
 */
class BlockPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("blocking", Context.MODE_PRIVATE)
    var hideContent: Boolean
        get() = prefs.getBoolean(HIDE_CONTENT, true)
        set(value) { prefs.edit().putBoolean(HIDE_CONTENT, value).apply() }
    var instagramExplore: Boolean
        get() = prefs.getBoolean(INSTAGRAM_EXPLORE, true)
        set(value) { prefs.edit().putBoolean(INSTAGRAM_EXPLORE, value).apply() }
    var instagramReels: Boolean
        get() = prefs.getBoolean(INSTAGRAM_REELS, true)
        set(value) { prefs.edit().putBoolean(INSTAGRAM_REELS, value).apply() }
    var youtubeShorts: Boolean
        get() = prefs.getBoolean(YOUTUBE_SHORTS, true)
        set(value) { prefs.edit().putBoolean(YOUTUBE_SHORTS, value).apply() }

    val anyBlockEnabled get() = instagramReels || instagramExplore || youtubeShorts
    fun observe(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)
    fun remove(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    private companion object {
        const val HIDE_CONTENT = "hide_content"
        const val INSTAGRAM_EXPLORE = "instagram_explore"
        const val INSTAGRAM_REELS = "instagram_reels"
        const val YOUTUBE_SHORTS = "youtube_shorts"
    }
}
