package com.tomas.noscroll.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tomas.noscroll.accessibility.CapabilityStatus
import com.tomas.noscroll.accessibility.NoScrollAccessibilityService
import com.tomas.noscroll.accessibility.ProtectionPhase
import com.tomas.noscroll.accessibility.ServiceHealth
import com.tomas.noscroll.accessibility.ServiceStatus
import com.tomas.noscroll.preferences.BlockPreferences

class MainActivity : ComponentActivity() {
    private lateinit var preferences: BlockPreferences
    private var serviceEnabled by mutableStateOf(false)
    private var instagramEnabled by mutableStateOf(true)
    private var exploreEnabled by mutableStateOf(true)
    private var youtubeEnabled by mutableStateOf(true)
    private var hideContent by mutableStateOf(true)
    private var health by mutableStateOf(ServiceStatus())
    private var now by mutableLongStateOf(SystemClock.elapsedRealtime())
    private val handler = Handler(Looper.getMainLooper())
    private var observingHealth = false
    private val healthListener: (ServiceStatus) -> Unit = { status -> runOnUiThread {
        health = status
        now = SystemClock.elapsedRealtime()
        handler.removeCallbacks(tick)
        if (observingHealth && needsClock(status)) handler.postDelayed(tick, 1_000)
    } }
    private val tick = object : Runnable {
        override fun run() {
            if (!observingHealth || !needsClock(health)) return
            now = SystemClock.elapsedRealtime()
            handler.postDelayed(this, 1_000)
        }
    }

    private fun needsClock(status: ServiceStatus): Boolean = status.connected && status.monitoring &&
        status.phase in setOf(ProtectionPhase.ACTIVE, ProtectionPhase.DEGRADED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = BlockPreferences(this)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding()
                        .verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        val blocksPaused = !instagramEnabled && !exploreEnabled && !youtubeEnabled
                        val disconnected = !health.connected || health.phase == ProtectionPhase.DISCONNECTED
                        val stale = health.phase == ProtectionPhase.ACTIVE &&
                            (health.lastValidReadAt == 0L || now - health.lastValidReadAt > 6_000)
                        Text("NoScroll", style = MaterialTheme.typography.headlineLarge)
                        HorizontalDivider()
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
                        if (serviceEnabled && !disconnected && !blocksPaused && needsClock(health)) {
                            Text(if (health.lastValidReadAt == 0L) "Todavía no hay una comprobación válida."
                                else "Última comprobación válida: hace ${((now - health.lastValidReadAt) / 1_000).coerceAtLeast(0)} s.",
                                style = MaterialTheme.typography.bodySmall)
                            Text("Barra de navegación: ${capabilityLabel(health.navigationStatus)}\n" +
                                "Reproductor: ${capabilityLabel(health.playerStatus)}\n" +
                                "Tarjetas: ${capabilityLabel(health.cardsStatus)}",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                            Text(if (serviceEnabled) "Abrir configuración de accesibilidad" else "Activar servicio de accesibilidad")
                        }
                        PreferenceSwitch("Bloquear Instagram Reels", instagramEnabled) {
                            instagramEnabled = it; preferences.instagramReels = it
                        }
                        PreferenceSwitch("Bloquear Explorar y búsqueda de Instagram", exploreEnabled) {
                            exploreEnabled = it; preferences.instagramExplore = it
                        }
                        PreferenceSwitch("Bloquear YouTube Shorts", youtubeEnabled) {
                            youtubeEnabled = it; preferences.youtubeShorts = it
                        }
                        HorizontalDivider()
                        PreferenceSwitch("Ocultar accesos y contenido", hideContent) {
                            hideContent = it; preferences.hideContent = it
                        }
                        Text("Cubre pestañas, reproductores y tarjetas identificados de las secciones bloqueadas. " +
                            "Las variantes que todavía no se reconocen pueden permanecer visibles.",
                            style = MaterialTheme.typography.bodySmall)
                        Text("Menos señales. Menos estímulos. Más distancia del scroll.",
                            style = MaterialTheme.typography.titleMedium)
                        Text("Las cubiertas se colocan sobre Instagram o YouTube. Las publicaciones y videos normales " +
                            "del feed siguen disponibles. Funciona sin Internet y podés apagar cada bloqueo cuando quieras.",
                            style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = ::openApplicationSettings) { Text("Revisar ajustes de NoScroll") }
                        if (Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")) {
                            OutlinedButton(onClick = ::openAutostartSettings) { Text("Revisar inicio automático") }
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
    }

    override fun onResume() {
        super.onResume()
        refreshAccessibilityState()
        instagramEnabled = preferences.instagramReels
        exploreEnabled = preferences.instagramExplore
        youtubeEnabled = preferences.youtubeShorts
        hideContent = preferences.hideContent
    }

    override fun onStart() {
        super.onStart()
        observingHealth = true
        ServiceHealth.observe(healthListener)
    }

    override fun onStop() {
        observingHealth = false
        ServiceHealth.remove(healthListener)
        handler.removeCallbacks(tick)
        super.onStop()
    }

    private fun refreshAccessibilityState() {
        val manager = getSystemService(AccessibilityManager::class.java)
        val expected = ComponentName(this, NoScrollAccessibilityService::class.java)
        // Habilitado es un permiso/configuración; la conexión se informa por ServiceHealth.
        val listedAsEnabled = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val service = info.resolveInfo.serviceInfo
                ComponentName.createRelative(service.packageName, service.name) == expected
            }
        val configuredServices = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        serviceEnabled = listedAsEnabled || configuredServices.split(':').any {
            ComponentName.unflattenFromString(it) == expected
        }
    }

    private fun openApplicationSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun openAutostartSettings() {
        val intent = Intent().setComponent(ComponentName("com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        if (intent.resolveActivity(packageManager) != null) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // La actividad del fabricante puede cambiar entre versiones.
            } catch (_: SecurityException) {
                // Algunas versiones no permiten abrir esta pantalla desde otra app.
            }
        }
        Toast.makeText(this, "No se pudo abrir inicio automático. Revisá los ajustes de NoScroll.", Toast.LENGTH_LONG).show()
        openApplicationSettings()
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
