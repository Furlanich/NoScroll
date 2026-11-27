package com.tomas.noscroll.accessibility

import java.util.concurrent.CopyOnWriteArraySet

enum class ProtectionPhase { DISCONNECTED, IDLE, ENTRY_PENDING, ACTIVE, DEGRADED }

/** CONFIRMED identifica una superficie; no acredita por sí solo que Atrás haya funcionado. */
enum class CapabilityStatus { CONFIRMED, NOT_PRESENT, UNKNOWN, DISABLED }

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

/** Sólo estado de funcionamiento en memoria: no contenido ni Context. */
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
