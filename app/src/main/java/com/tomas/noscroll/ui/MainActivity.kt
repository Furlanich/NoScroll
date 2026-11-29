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
import androidx.compose.runtime.*
import com.tomas.noscroll.accessibility.NoScrollAccessibilityService
import com.tomas.noscroll.accessibility.ServiceHealth
import com.tomas.noscroll.accessibility.ServiceStatus
import com.tomas.noscroll.diagnostics.ProcessExitReader
import com.tomas.noscroll.diagnostics.ProcessExitStatus
import com.tomas.noscroll.preferences.BlockPreferences
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Une preferencias, estado del servicio y ciclo de vida de la pantalla.
 * Abrir esta actividad no equivale a conectar el servicio de Accesibilidad.
 *
 * EN: Connects preferences, service state and the screen lifecycle. Opening this activity does not
 * connect the Accessibility service.
 */
class MainActivity : ComponentActivity() {
    private lateinit var preferences: BlockPreferences
    private var serviceEnabled by mutableStateOf(false)
    private var options by mutableStateOf(BlockingOptions())
    private var health by mutableStateOf(ServiceStatus())
    private var processExit by mutableStateOf(ProcessExitStatus())
    private var diagnosticExecutor: ExecutorService? = null
    private var diagnosticTask: Future<*>? = null
    private var diagnosticRevision = 0
    private var now by mutableLongStateOf(SystemClock.elapsedRealtime())
    private val handler = Handler(Looper.getMainLooper())
    private var observingHealth = false
    private val healthListener: (ServiceStatus) -> Unit = { status -> runOnUiThread {
        health = status
        now = SystemClock.elapsedRealtime()
        handler.removeCallbacks(tick)
        if (observingHealth && shouldRefreshClock(status)) handler.postDelayed(tick, 1_000)
    } }
    // Este temporizador vive sólo mientras la actividad es visible. No forma parte
    // del monitor de apps y onStop lo cancela incluso si el servicio sigue conectado.
    // EN: This timer lives only while the activity is visible. It is not part of app monitoring,
    // and onStop cancels it even if the service remains connected.
    private val tick = object : Runnable {
        override fun run() {
            if (!observingHealth || !shouldRefreshClock(health)) return
            now = SystemClock.elapsedRealtime()
            handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = BlockPreferences(this)
        enableEdgeToEdge()
        setContent {
            NoScrollScreen(
                serviceEnabled = serviceEnabled,
                options = options,
                health = health,
                processExit = processExit,
                now = now,
                showAutostart = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco"),
                onOptionsChanged = ::saveOptions,
                onOpenAccessibility = {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                onOpenApplicationSettings = ::openApplicationSettings,
                onOpenAutostartSettings = ::openAutostartSettings,
                onRefreshDiagnostics = ::refreshDiagnostics,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDiagnostics()
        options = BlockingOptions(
            instagramReels = preferences.instagramReels,
            instagramExplore = preferences.instagramExplore,
            youtubeShorts = preferences.youtubeShorts,
            hideContent = preferences.hideContent,
        )
    }

    override fun onStart() {
        super.onStart()
        observingHealth = true
        diagnosticExecutor = Executors.newSingleThreadExecutor()
        ServiceHealth.observe(healthListener)
    }

    override fun onStop() {
        observingHealth = false
        diagnosticRevision++
        diagnosticTask?.cancel(true)
        diagnosticTask = null
        diagnosticExecutor?.shutdownNow()
        diagnosticExecutor = null
        ServiceHealth.remove(healthListener)
        handler.removeCallbacks(tick)
        super.onStop()
    }

    /**
     * Sólo cambia las claves modificadas: cada notificación invalida la sesión del motor.
     *
     * EN: Writes only changed keys: each notification invalidates the engine session.
     */
    private fun saveOptions(updated: BlockingOptions) {
        if (updated.instagramReels != options.instagramReels) preferences.instagramReels = updated.instagramReels
        if (updated.instagramExplore != options.instagramExplore) preferences.instagramExplore = updated.instagramExplore
        if (updated.youtubeShorts != options.youtubeShorts) preferences.youtubeShorts = updated.youtubeShorts
        if (updated.hideContent != options.hideContent) preferences.hideContent = updated.hideContent
        options = updated
    }

    private fun refreshAccessibilityState() {
        val manager = getSystemService(AccessibilityManager::class.java)
        val expected = ComponentName(this, NoScrollAccessibilityService::class.java)
        // Habilitado es un permiso/configuración; la conexión se informa por ServiceHealth.
        // EN: Enabled is a permission/configuration state; ServiceHealth reports the connection
        // separately.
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

    /**
     * Sin temporizador: consultar al volver a la pantalla o por una acción del usuario.
     * Una llamada del sistema puede terminar tras onStop; su resultado ya no se aplica.
     *
     * EN: No timer: query when returning to the screen or following a user action.
     * A system call may finish after onStop; its result is no longer applied.
     */
    private fun refreshDiagnostics() {
        refreshAccessibilityState()
        val executor = diagnosticExecutor ?: return
        val revision = ++diagnosticRevision
        diagnosticTask?.cancel(true)
        processExit = ProcessExitStatus()
        val reader = ProcessExitReader(applicationContext)
        diagnosticTask = executor.submit {
            val result = reader.read()
            handler.post {
                if (observingHealth && diagnosticRevision == revision) processExit = result
            }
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
                // EN: The manufacturer's activity may change between versions.
            } catch (_: SecurityException) {
                // Algunas versiones no permiten abrir esta pantalla desde otra app.
                // EN: Some versions do not allow this screen to be opened from another app.
            }
        }
        Toast.makeText(this, "No se pudo abrir inicio automático. Revisá los ajustes de NoScroll.", Toast.LENGTH_LONG).show()
        openApplicationSettings()
    }
}
