package com.tomas.noscroll.accessibility

/**
 * Presupuesto finito de entrada, contado desde el primer aviso de una ventana.
 * Esta clase calcula esperas; EntryRetryScheduler administra los callbacks.
 *
 * EN: Finite entry budget measured from a window's first notification. This class calculates
 * delays; EntryRetryScheduler manages callbacks.
 */
class EntryRetry {
    data class Candidate(val packageName: String, val windowId: Int)

    var candidate: Candidate? = null
        private set

    private var startedAt = 0L
    private var nextDeadlineIndex = 0

    fun begin(value: Candidate, now: Long) {
        // Los avisos repetidos no renuevan el presupuesto de la misma entrada.
        // EN: Repeated notifications do not renew the budget for the same entry.
        if (candidate == value) return
        candidate = value
        startedAt = now
        nextDeadlineIndex = 0
    }

    /**
     * Consume el siguiente plazo; null significa que ya no se debe reintentar.
     *
     * EN: Consumes the next deadline; null means no further retry should be made.
     */
    fun nextDelay(now: Long): Long? {
        if (candidate == null || nextDeadlineIndex == DEADLINES_MS.size) return null
        val deadline = DEADLINES_MS[nextDeadlineIndex++]
        // Son plazos desde startedAt, no tres esperas acumuladas. Un callback
        // atrasado se ejecuta sin agregar otra espera, pero también consume su plazo.
        // EN: These are deadlines relative to startedAt, not three cumulative delays. A late
        // callback runs without an additional wait, but still consumes its deadline.
        return (startedAt + deadline - now).coerceAtLeast(0)
    }

    fun cancel() {
        candidate = null
        nextDeadlineIndex = 0
    }

    private companion object {
        val DEADLINES_MS = longArrayOf(100, 250, 500)
    }
}
