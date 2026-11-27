package com.tomas.noscroll.accessibility

import java.text.Normalizer
import java.util.Locale

/** Called only at permitted navigation/control nodes. Raw labels are never
 * returned, logged or retained by the observation or its adapters. */
internal object ControlLabels {
    fun classify(raw: CharSequence?, navigation: Boolean): ControlToken? {
        if (raw.isNullOrBlank()) return null
        val value = Normalizer.normalize(raw.take(128).toString(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).trim()
        if (navigation) return ControlToken.SHORTS.takeIf { value == "shorts" }
        fun starts(label: String): Boolean = value == label || value.startsWith("$label,") ||
            value.startsWith("$label.") || value.startsWith("$label:") ||
            (value.startsWith("$label ") && value.drop(label.length + 1).firstOrNull()?.isDigit() == true)
        return when {
            starts("dislike") || starts("no me gusta") -> ControlToken.DISLIKE
            starts("like") || starts("me gusta") || starts("poner me gusta en este video") -> ControlToken.LIKE
            starts("comments") || starts("comment") || starts("comentarios") ||
                Regex("ver [0-9][0-9\\s.,]* comentarios.*").matches(value) -> ControlToken.COMMENTS
            starts("share") || starts("compartir") || starts("compartir este video") -> ControlToken.SHARE
            starts("remix") || starts("remixar") || starts("remezclar") ||
                value.startsWith("hacer un remix de este short con ") -> ControlToken.REMIX
            value == "shorts" -> ControlToken.SHORTS
            else -> null
        }
    }
}
