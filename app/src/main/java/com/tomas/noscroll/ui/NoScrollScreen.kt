package com.tomas.noscroll.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tomas.noscroll.accessibility.CapabilityStatus
import com.tomas.noscroll.accessibility.ProtectionPhase
import com.tomas.noscroll.accessibility.ServiceStatus

/**
 * Valores de la pantalla; sólo MainActivity los guarda en preferencias.
 *
 * EN: Screen values; only MainActivity saves them to preferences.
 */
internal data class BlockingOptions(
    val instagramReels: Boolean = true,
    val instagramExplore: Boolean = true,
    val youtubeShorts: Boolean = true,
    val hideContent: Boolean = true,
)

/**
 * El reloj sólo actualiza la antigüedad del estado; no consulta Instagram ni YouTube.
 *
 * EN: The clock only updates the age of the state; it does not query Instagram or YouTube.
 */
internal fun shouldRefreshClock(status: ServiceStatus): Boolean =
    status.connected && status.monitoring &&
        status.phase in setOf(ProtectionPhase.ACTIVE, ProtectionPhase.DEGRADED)

/**
 * Presentación sin lecturas de Android ni escritura de preferencias.
 *
 * EN: Presentation without Android reads or preference writes.
 */
@Composable
internal fun NoScrollScreen(
    serviceEnabled: Boolean,
    options: BlockingOptions,
    health: ServiceStatus,
    now: Long,
    showAutostart: Boolean,
    onOptionsChanged: (BlockingOptions) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenApplicationSettings: () -> Unit,
    onOpenAutostartSettings: () -> Unit,
) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("NoScroll", style = MaterialTheme.typography.headlineLarge)
                HorizontalDivider()
                ProtectionSummary(serviceEnabled, options, health, now)
                OutlinedButton(onClick = onOpenAccessibility) {
                    Text(if (serviceEnabled) "Abrir configuración de accesibilidad" else "Activar servicio de accesibilidad")
                }
                PreferenceSwitch("Bloquear Instagram Reels", options.instagramReels) {
                    onOptionsChanged(options.copy(instagramReels = it))
                }
                PreferenceSwitch("Bloquear Explorar y búsqueda de Instagram", options.instagramExplore) {
                    onOptionsChanged(options.copy(instagramExplore = it))
                }
                PreferenceSwitch("Bloquear YouTube Shorts", options.youtubeShorts) {
                    onOptionsChanged(options.copy(youtubeShorts = it))
                }
                HorizontalDivider()
                PreferenceSwitch("Ocultar accesos y contenido", options.hideContent) {
                    onOptionsChanged(options.copy(hideContent = it))
                }
                Text("Cubre pestañas, reproductores y tarjetas identificados de las secciones bloqueadas. " +
                    "Las variantes que todavía no se reconocen pueden permanecer visibles.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Menos señales. Menos estímulos. Más distancia del scroll.",
                    style = MaterialTheme.typography.titleMedium)
                Text("Las cubiertas se colocan sobre Instagram o YouTube. Las publicaciones y videos normales " +
                    "del feed siguen disponibles. Funciona sin Internet y podés apagar cada bloqueo cuando quieras.",
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onOpenApplicationSettings) { Text("Revisar ajustes de NoScroll") }
                if (showAutostart) {
                    OutlinedButton(onClick = onOpenAutostartSettings) { Text("Revisar inicio automático") }
                }
                Text("El objetivo es funcionar con el modo de energía recomendado; esta compatibilidad " +
                    "todavía requiere pruebas en el teléfono. En HyperOS, el inicio automático es un ajuste " +
                    "separado y tampoco garantiza que el sistema mantenga la protección. " +
                    "NoScroll no puede confirmar esos ajustes del fabricante desde esta pantalla.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * El permiso, la conexión y una lectura reciente son condiciones distintas.
 *
 * EN: Permission, connection and a recent read are distinct conditions.
 */
@Composable
private fun ProtectionSummary(
    serviceEnabled: Boolean,
    options: BlockingOptions,
    health: ServiceStatus,
    now: Long,
) {
    val blocksPaused = !options.instagramReels && !options.instagramExplore && !options.youtubeShorts
    val disconnected = !health.connected || health.phase == ProtectionPhase.DISCONNECTED
    val stale = health.phase == ProtectionPhase.ACTIVE &&
        (health.lastValidReadAt == 0L || now - health.lastValidReadAt > 6_000)
    Text(when {
        !serviceEnabled -> "Protección desactivada"
        disconnected -> "Servicio sin conexión"
        blocksPaused -> "Bloqueos pausados"
        health.phase == ProtectionPhase.IDLE -> "En espera"
        health.phase == ProtectionPhase.ENTRY_PENDING -> "Comprobando aplicación"
        health.phase == ProtectionPhase.DEGRADED || stale -> "Protección limitada"
        else -> "Monitor activo"
    }, style = MaterialTheme.typography.titleLarge)
    Text(when {
        !serviceEnabled -> "Activá NoScroll en Accesibilidad para recibir los avisos de Android."
        disconnected -> "El permiso está habilitado, pero el servicio no está conectado. " +
            "Desactivá y volvé a activar Usar NoScroll en Accesibilidad para reconectarlo."
        blocksPaused -> "Activá al menos un bloqueo para retomar la protección."
        health.phase == ProtectionPhase.IDLE ->
            "Sin comprobaciones periódicas. NoScroll espera que Android avise la entrada " +
                "a Instagram o YouTube con sus bloqueos habilitados."
        health.phase == ProtectionPhase.ENTRY_PENDING ->
            "Android avisó un cambio de aplicación. NoScroll está confirmando la ventana antes de actuar."
        health.phase == ProtectionPhase.DEGRADED || stale ->
            "No se pudo confirmar toda la protección. Revisá qué componentes se reconocieron " +
                "y la antigüedad de la última comprobación válida."
        else -> "NoScroll comprueba los componentes de la aplicación actual. " +
            "Una superficie reconocida puede ocultarse; las variantes desconocidas requieren revisión."
    })
    if (serviceEnabled && !disconnected && !blocksPaused && shouldRefreshClock(health)) {
        Text(if (health.lastValidReadAt == 0L) "Todavía no hay una comprobación válida."
            else "Última comprobación válida: hace ${((now - health.lastValidReadAt) / 1_000).coerceAtLeast(0)} s.",
            style = MaterialTheme.typography.bodySmall)
        Text("Barra de navegación: ${capabilityLabel(health.navigationStatus)}\n" +
            "Reproductor: ${capabilityLabel(health.playerStatus)}\n" +
            "Tarjetas: ${capabilityLabel(health.cardsStatus)}",
            style = MaterialTheme.typography.bodySmall)
    }
}

private fun capabilityLabel(status: CapabilityStatus): String = when (status) {
    CapabilityStatus.CONFIRMED -> "identificado en esta pantalla"
    CapabilityStatus.NOT_PRESENT -> "no se encontró una estructura conocida"
    CapabilityStatus.UNKNOWN -> "sin confirmar"
    CapabilityStatus.DISABLED -> "desactivado"
}

@Composable
private fun PreferenceSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}
