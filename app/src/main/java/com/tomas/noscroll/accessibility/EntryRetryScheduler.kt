package com.tomas.noscroll.accessibility

/** Coordinador de entrada con una única tarea pendiente, usado desde el hilo worker.
 * Los plazos pertenecen al candidato. Cada reemplazo o cancelación invalida también
 * los callbacks que el ejecutor ya hubiera extraído de su cola. */
class EntryRetryScheduler(
    private val now: () -> Long,
    private val post: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
    private val retry: (EntryRetry.Candidate) -> Unit,
) {
    private val entry = EntryRetry()
    private var revision = 0L
    @Volatile private var pendingTask: Runnable? = null

    val candidate get() = entry.candidate
    val hasPending get() = pendingTask != null

    /** El mismo candidato conserva su presupuesto; uno nuevo cancela el anterior.
     * El llamador programa el primer intento con requestNext(). */
    fun updateCandidate(candidate: EntryRetry.Candidate) {
        if (entry.candidate == candidate) return
        cancel()
        entry.begin(candidate, now())
    }

    /** true: ya hay un intento pendiente o se acaba de programar.
     * false: no hay candidato o se agotaron sus tres plazos. */
    fun requestNext(): Boolean {
        if (pendingTask != null) return true
        val expected = entry.candidate ?: return false
        val delay = entry.nextDelay(now()) ?: return false
        val token = revision
        lateinit var task: Runnable
        task = Runnable {
            // Un callback antiguo no puede borrar una tarea nueva, ni siquiera si
            // se salió y volvió a entrar a la misma ventana/paquete.
            if (revision != token || pendingTask !== task || entry.candidate != expected) return@Runnable
            pendingTask = null
            retry(expected)
        }
        pendingTask = task
        post(task, delay)
        return true
    }

    fun cancel() {
        revision++
        val previous = pendingTask
        pendingTask = null
        entry.cancel()
        previous?.let(cancel)
    }
}
