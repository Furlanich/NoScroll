package com.tomas.noscroll.accessibility

/** El acuse de Atrás puede llegar después de un evento de UI o una reentrada.
 * Sólo la sesión y el detector que lo emitieron pueden consumir el intento. */
data class ActionTicket(val session: Int, val attemptKey: String) {
    fun belongsTo(session: Int, attemptKey: String?) = this.session == session && this.attemptKey == attemptKey
}
