package com.tomas.noscroll.accessibility

/** Limita los Atrás automáticos de una misma pantalla y conserva el cooldown
 * global al cambiar de aplicación. Un estado incompleto no confirma una salida. */
class BlockAttempts(private val maximum: Int = 3) {
    private val cooldown = BlockCooldown()
    var screen: String? = null
        private set
    var count = 0
        private set
    var awaitingExit = false
        private set

    fun select(screen: String?) {
        if (this.screen == screen) return
        this.screen = screen
        count = 0
        awaitingExit = false
    }
    fun remainingMs(now: Long) = cooldown.remainingMs(now)
    fun canAttempt(now: Long) = screen != null && count < maximum && cooldown.isReady(now)
    fun mark(now: Long) {
        count++
        awaitingExit = true
        cooldown.markAttempt(now)
    }
    fun allowManualRetry() { count = 0 }
}
