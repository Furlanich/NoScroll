package com.tomas.noscroll.accessibility

/**
 * Una sola tarea pendiente. Los eventos adelantan una lectura, nunca retrasan
 * la revisión de respaldo. Los cambios se ejecutan en el hilo propietario (lector o principal).
 *
 * EN: A single pending task. Events bring a read forward and never postpone the backup check.
 * Mutations run on the owning thread, either the reader or the main thread.
 */
class InspectionLoop(
    private val now: () -> Long,
    private val post: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
    private val inspect: (String) -> Long?,
) {
    @Volatile private var running = false
    private var revision = 0L
    @Volatile private var scheduledAt: Long? = null
    val isRunning get() = running
    val hasPendingTask get() = scheduledAt != null
    private var scheduledReason = "CONNECTED"

    private val task = object : Runnable {
        override fun run() {
            scheduledAt = null
            if (!running) return
            val startedRevision = revision
            val nextDelay = inspect(scheduledReason)
            // Una revisión puede cambiar de sesión y reiniciar este mismo bucle.
            // La ejecución anterior no debe cancelar ni reprogramar la nueva.
            // EN: An inspection may switch sessions and restart this same loop. The previous
            // execution must neither cancel nor reschedule the new one.
            if (revision != startedRevision) return
            if (nextDelay == null) {
                stop()
                return
            }
            if (running) request("WATCHDOG", nextDelay)
        }
    }

    fun start() {
        if (running) return
        revision++
        running = true
        request("CONNECTED", 0)
    }

    /**
     * Conserva la cita más cercana: un flujo de eventos no posterga el respaldo.
     *
     * EN: Keeps the earliest scheduled time: a stream of events cannot postpone the backup check.
     */
    fun request(reason: String, delayMs: Long = 120) {
        if (!running) return
        val delay = delayMs.coerceAtLeast(0)
        val requestedAt = now() + delay
        if (scheduledAt?.let { it <= requestedAt } == true) return
        cancel(task)
        scheduledReason = reason
        scheduledAt = requestedAt
        post(task, delay)
    }

    fun stop() {
        revision++
        running = false
        scheduledAt = null
        cancel(task)
    }
}
