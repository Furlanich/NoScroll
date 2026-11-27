package com.tomas.noscroll.accessibility

/** Reloj monotónico inyectado: cambiar la hora del teléfono no altera el debounce. */
class BlockCooldown(private val durationMs: Long = 1_200) {
    private var lastAttempt: Long? = null
    fun remainingMs(now: Long): Long = lastAttempt?.let {
        (durationMs - (now - it)).coerceAtLeast(0)
    } ?: 0
    fun isReady(now: Long): Boolean = remainingMs(now) == 0L
    fun markAttempt(now: Long) { lastAttempt = now }
}
