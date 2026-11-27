package com.tomas.noscroll.accessibility

import java.util.concurrent.CopyOnWriteArraySet

/** Estado del motor, independiente de si Android conserva habilitado el permiso. */
enum class ProtectionPhase { DISCONNECTED, IDLE, ENTRY_PENDING, ACTIVE, DEGRADED }

/** CONFIRMED identifica una superficie; no acredita por sí solo que Atrás haya funcionado. */
enum class CapabilityStatus { CONFIRMED, NOT_PRESENT, UNKNOWN, DISABLED }

/** Tiempos de elapsedRealtime, válidos sólo en el arranque actual; no son fechas civiles. */
data class ServiceStatus(
    val connected: Boolean = false,
    val lastCheckAt: Long = 0,
    val lastValidReadAt: Long = 0,
    val lastEventAt: Long = 0,
    val targetPackage: String? = null,
    val reason: String = "",
    val action: String = "",
    val monitoring: Boolean = false,
    val phase: ProtectionPhase = when {
        !connected -> ProtectionPhase.DISCONNECTED
        monitoring -> ProtectionPhase.ACTIVE
        else -> ProtectionPhase.IDLE
    },
    val navigationStatus: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val playerStatus: CapabilityStatus = CapabilityStatus.UNKNOWN,
    val cardsStatus: CapabilityStatus = CapabilityStatus.UNKNOWN,
)

/**
 * Último estado del proceso en memoria: no contenido, Context ni historial persistente.
 * Los callbacks usan el hilo de quien publica; la actividad los lleva al principal.
 * Cada observador debe retirarse al terminar su ciclo de vida.
 */
object ServiceHealth {
    @Volatile var current = ServiceStatus()
        private set
    private val listeners = CopyOnWriteArraySet<(ServiceStatus) -> Unit>()
    fun publish(status: ServiceStatus) {
        current = status
        listeners.forEach { it(status) }
    }
    fun observe(listener: (ServiceStatus) -> Unit) {
        listeners += listener
        listener(current)
    }
    fun remove(listener: (ServiceStatus) -> Unit) { listeners -= listener }
}
