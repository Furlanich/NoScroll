package com.tomas.noscroll.accessibility

/**
 * Limita los Atrás automáticos de una misma pantalla y conserva el cooldown
 * global al cambiar de aplicación. Un estado incompleto no confirma una salida.
 *
 * EN: Limits automatic Back requests for the same screen and preserves the global cooldown when
 * switching apps. An incomplete observation does not confirm an exit.
 */
class BlockAttempts(private val maximum: Int = 3) {
    private val cooldown = BlockCooldown()

    var screen: String? = null
        private set
    var count = 0
        private set
    var awaitingExit = false
        private set

    /**
     * Cambiar de superficie reinicia el contador, pero conserva la separación global.
     *
     * EN: Changing surfaces resets the counter but preserves the global cooldown.
     */
    fun select(screen: String?) {
        if (this.screen == screen) return
        this.screen = screen
        count = 0
        awaitingExit = false
    }

    fun remainingMs(now: Long): Long = cooldown.remainingMs(now)

    fun canAttempt(now: Long): Boolean =
        screen != null && count < maximum && cooldown.isReady(now)

    /**
     * Registra la petición; una observación posterior debe confirmar la salida.
     *
     * EN: Records the request; a later observation must confirm the exit.
     */
    fun mark(now: Long) {
        count++
        awaitingExit = true
        cooldown.markAttempt(now)
    }

    /**
     * El botón manual renueva intentos, sin permitir peticiones demasiado seguidas.
     *
     * EN: The manual button renews attempts without allowing requests too close together.
     */
    fun allowManualRetry() {
        count = 0
    }
}
