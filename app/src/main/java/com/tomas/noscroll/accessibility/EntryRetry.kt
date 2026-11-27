package com.tomas.noscroll.accessibility

/** Reintentos finitos desde el primer evento de entrada. Eventos repetidos
 * de la misma ventana no extienden la espera ni crean un watchdog inactivo. */
class EntryRetry {
    data class Candidate(val packageName: String, val windowId: Int)
    var candidate: Candidate? = null
        private set
    private var started = 0L
    private var next = 0
    fun begin(value: Candidate, now: Long) {
        if (candidate == value) return
        candidate = value; started = now; next = 0
    }
    fun nextDelay(now: Long): Long? {
        if (candidate == null || next == deadlines.size) return null
        return (started + deadlines[next++] - now).coerceAtLeast(0)
    }
    fun cancel() { candidate = null; next = 0 }
    companion object { private val deadlines = longArrayOf(100, 250, 500) }
}
