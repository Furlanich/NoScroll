package com.tomas.noscroll.accessibility

/**
 * Separación entre peticiones de Atrás. El llamador entrega tiempos monotónicos
 * de elapsedRealtime; cambiar la hora civil del teléfono no altera esta espera.
 *
 * EN: Spacing between Back requests. The caller supplies monotonic elapsedRealtime timestamps;
 * changing the phone's wall clock does not affect this delay.
 */
class BlockCooldown(private val durationMs: Long = 1_200) {
    private var lastAttempt: Long? = null

    fun remainingMs(now: Long): Long {
        val previousAttempt = lastAttempt ?: return 0
        return (durationMs - (now - previousAttempt)).coerceAtLeast(0)
    }

    fun isReady(now: Long): Boolean = remainingMs(now) == 0L

    fun markAttempt(now: Long) {
        lastAttempt = now
    }
}
