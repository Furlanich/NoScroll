package com.tomas.noscroll.accessibility

/** Una sola tarea pendiente. Los eventos adelantan una lectura, nunca retrasan
 * la revisión de respaldo. Los cambios se ejecutan en el hilo propietario (lector o principal). */
class InspectionLoop(
    private val now: () -> Long,
    private val post: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
    private val inspect: (String) -> Long?,
) {
    @Volatile private var running = false
    private var revision = 0L
    @Volatile private var due: Long? = null
    val isRunning get() = running
    val hasPendingTask get() = due != null
    private var reason = "CONNECTED"
    private val task = object : Runnable {
        override fun run() {
            due = null
            if (!running) return
            val startedRevision = revision
            val next = inspect(reason)
            // Una revisión puede cambiar de sesión y reiniciar este mismo bucle.
            // La ejecución anterior no debe cancelar ni reprogramar la nueva.
            if (revision != startedRevision) return
            if (next == null) { stop(); return }
            if (running) request("WATCHDOG", next)
        }
    }

    fun start() {
        if (running) return
        revision++
        running = true
        request("CONNECTED", 0)
    }

    fun request(reason: String, delayMs: Long = 120) {
        if (!running) return
        val next = now() + delayMs.coerceAtLeast(0)
        if (due?.let { it <= next } == true) return
        cancel(task)
        this.reason = reason
        due = next
        post(task, delayMs.coerceAtLeast(0))
    }

    fun stop() {
        revision++
        running = false
        due = null
        cancel(task)
    }
}
