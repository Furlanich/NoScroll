package com.tomas.noscroll.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.tomas.noscroll.BuildConfig
import com.tomas.noscroll.debug.ServiceLogger
import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.preferences.BlockPreferences
import java.io.FileDescriptor
import java.io.PrintWriter
import java.util.concurrent.atomic.AtomicInteger

/**
 * Punto de entrada de Android y coordinador de una sesión de protección.
 *
 * El hilo principal recibe eventos y administra ventanas. NoScrollReader hace las
 * consultas estructurales, los reintentos de entrada y el seguimiento de Atrás.
 * Sólo la validación final de ventana y performGlobalAction vuelven al principal.
 * Ver docs/DESARROLLO.md antes de cambiar esta frontera entre hilos.
 *
 * EN: Android entry point and coordinator for a protection session. The main thread receives events
 * and manages windows. NoScrollReader performs structural queries, entry retries and Back tracking.
 * Only the final window validation and performGlobalAction return to the main thread. See
 * docs/en/DEVELOPMENT.md before changing this thread boundary.
 */
class NoScrollAccessibilityService : AccessibilityService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val readerThread = HandlerThread("NoScrollReader")
    private lateinit var readerHandler: Handler
    private lateinit var inspectionLoop: InspectionLoop
    private lateinit var preferences: BlockPreferences
    private lateinit var covers: ContentCover
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    // generation invalida lecturas; interactionRevision invalida acciones tras un toque;
    // sessionRevision distingue salir y volver incluso a la misma ventana de Android.
    // EN: generation invalidates reads; interactionRevision invalidates actions after a touch;
    // sessionRevision distinguishes leaving and returning even to the same Android window.
    private val generation = AtomicInteger()
    private val interactionRevision = AtomicInteger()
    private val sessionRevision = AtomicInteger()
    private lateinit var entryRetries: EntryRetryScheduler // Sólo readerHandler.
    // EN: readerHandler only.
    private val backAttempts = BlockAttempts() // Sólo readerHandler.
    // EN: readerHandler only.
    private lateinit var presentation: ProtectionPresenter // Sólo mainHandler.
    // EN: mainHandler only.
    private val foregroundReader = ForegroundWindowReader(this)
    private val logger = ServiceLogger()
    @Volatile private var connected = false
    @Volatile private var screen: TargetWindow? = null
    @Volatile private var lastEventAt = 0L
    // Contadores de diagnóstico; nunca incluyen contenido de la pantalla.
    // EN: Diagnostic counters; they never contain screen content.
    @Volatile private var inspections = 0L
    @Volatile private var queries = 0L
    @Volatile private var foregroundChecks = 0L
    @Volatile private var validationReads = 0L
    @Volatile private var readTimeMs = 0L
    @Volatile private var windowEvents = 0L
    @Volatile private var lastRefresh = "NONE"
    @Volatile private var candidate = "UNKNOWN"
    @Volatile private var lastFocusedId = -1
    @Volatile private var lastRootAvailable = false
    @Volatile private var subscribedEvents = 0
    @Volatile private var entryPending = false
    @Volatile private var actionInFlight = false
    private var lastValidReadAt = 0L // Sólo readerHandler.
    // EN: readerHandler only.

    private data class TargetWindow(val packageName: String, val windowId: Int) {
        val key get() = "$packageName|$windowId"
    }
    private data class Hint(val packageName: String?, val windowId: Int)

    private fun blockingSettings() = HidingSettings(
        instagramReels = preferences.instagramReels,
        instagramExplore = preferences.instagramExplore,
        youtubeShorts = preferences.youtubeShorts,
    )
    private fun canUseScreen() = connected && power.isInteractive && !keyguard.isKeyguardLocked
    private fun shouldMonitor(packageName: String?) = MonitoringPolicy.shouldRead(
        packageName, power.isInteractive, keyguard.isKeyguardLocked, blockingSettings(),
    )
    private fun isCurrentSession(expected: TargetWindow, token: Int) = canUseScreen() && screen == expected &&
        generation.get() == token && shouldMonitor(expected.packageName)

    private val changes = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val revision = generation.incrementAndGet()
        mainHandler.post {
            if (generation.get() == revision) presentation.clear()
        }
        readerHandler.post {
            cancelEntry()
            refreshSession("PREFERENCES")
        }
    }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            generation.incrementAndGet()
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                presentation.clear()
                readerHandler.post { stopSession("SCREEN_OFF") }
            } else {
                readerHandler.post { refreshSession("SCREEN") }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = BlockPreferences(this)
        power = getSystemService(PowerManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        readerThread.start()
        readerHandler = Handler(readerThread.looper)
        entryRetries = EntryRetryScheduler(
            now = SystemClock::elapsedRealtime,
            post = { task, delay -> readerHandler.postDelayed(task, delay) },
            cancel = readerHandler::removeCallbacks,
            retry = { pending ->
                if (canUseScreen()) {
                    refreshSession("ENTRY_RETRY", Hint(pending.packageName, pending.windowId))
                } else {
                    cancelEntry()
                }
            },
        )
        inspectionLoop = InspectionLoop(
            now = SystemClock::elapsedRealtime,
            post = { task, delay -> readerHandler.postDelayed(task, delay) },
            cancel = readerHandler::removeCallbacks,
            inspect = ::inspect,
        )
        covers = ContentCover(
            service = this,
            onBack = {
                readerHandler.post {
                    backAttempts.allowManualRetry()
                    inspectionLoop.request("MANUAL", 0)
                }
            },
            onFailure = { failure ->
                presentation.recordFailure(failure)
                logger.stage("OVERLAY_ERROR", "type=$failure", true)
            },
            onNavigationChanged = { count ->
                logger.stage("NAVIGATION_VIEWS", "count=$count", true)
            },
        )
        presentation = ProtectionPresenter(covers, preferences)
        preferences.observe(changes)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerLegacy(filter)
        }
    }
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerLegacy(filter: IntentFilter) {
        registerReceiver(screenReceiver, filter)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        updateSubscriptions(false)
        logger.stage("CONNECTED", "version=${BuildConfig.VERSION_NAME}", true)
        readerHandler.post { refreshSession("CONNECTED") }
    }
    private fun updateSubscriptions(active: Boolean) {
        if (!connected) return
        val mask = if (active) ACTIVE_EVENTS else WINDOW_EVENTS
        if (mask == subscribedEvents) return
        serviceInfo = serviceInfo.apply {
            // Necesitamos avisos de otras apps para detectar la salida. Sólo consultamos
            // metadatos de ventana antes de comprobar el paquete objetivo.
            // EN: Notifications from other apps are needed to detect an exit. Only window metadata
            // is queried before checking the target package.
            packageNames = null
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            eventTypes = mask
            notificationTimeout = 80
        }
        subscribedEvents = mask
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val type = event.eventType
        val hint = Hint(event.packageName?.toString(), event.windowId)
        val windowEvent = type == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
            type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (windowEvent) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) interactionRevision.incrementAndGet()
            windowEvents++
            // WINDOWS_CHANGED también lo originan nuestras cubiertas: no debe
            // invalidar una lectura por el solo hecho de adjuntar una superficie.
            // EN: Our overlays also generate WINDOWS_CHANGED: attaching a surface alone must not
            // invalidate a read.
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) generation.incrementAndGet()
            readerHandler.post { refreshSession("WINDOW", hint) }
            return
        }
        val current = screen ?: return
        if (hint.packageName != current.packageName || (hint.windowId >= 0 && hint.windowId != current.windowId)) return
        lastEventAt = SystemClock.elapsedRealtime()
        interactionRevision.incrementAndGet()
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED || type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            type == AccessibilityEvent.TYPE_VIEW_SELECTED) {
            generation.incrementAndGet()
            // Las tarjetas se mueven dentro de la ventana. Su invalidación no
            // afecta la barra ni el escudo del reproductor.
            // EN: Cards move within the window. Invalidating them does not affect the navigation
            // bar or the player shield.
            covers.hideCards()
        }
        readerHandler.post { if (screen == current) inspectionLoop.request("EVENT", EVENT_DELAY_MS) }
    }

    /**
     * Obtiene la raíz; el llamador siempre la libera en un finally.
     *
     * EN: Obtains the root; the caller always releases it in a finally block.
     */
    private fun readForegroundWindow(): ForegroundWindow {
        synchronized(this) { foregroundChecks++ }
        return foregroundReader.read()
    }

    /**
     * Resuelve entrada, permanencia o salida a partir de la ventana actual. Sólo lector.
     *
     * EN: Resolves entry, continued activity or exit from the current window. Reader thread only.
     */
    private fun refreshSession(trigger: String, hint: Hint? = null) {
        if (!connected) return
        lastRefresh = trigger
        if (!canUseScreen() || !preferences.anyBlockEnabled) {
            stopSession(if (!power.isInteractive) "SCREEN_OFF" else if (keyguard.isKeyguardLocked) "LOCKED" else "PAUSED")
            return
        }
        val state = try { readForegroundWindow() } catch (_: RuntimeException) {
            stopSession("WINDOW_UNAVAILABLE", degraded = true)
            return
        }
        lastFocusedId = state.focusedId
        lastRootAvailable = state.root != null
        if (!state.allowed) {
            stopSession("SYSTEM_WINDOW")
            return
        }
        val root = state.root
        if (root != null) {
            val current = try { TargetWindow(root.packageName?.toString().orEmpty(), root.windowId) }
                finally { AccessibilityNodes.release(root) }
            candidate = when (current.packageName) {
                IG -> "INSTAGRAM"
                YT -> "YOUTUBE"
                else -> "OTHER"
            }
            if (shouldMonitor(current.packageName)) startSession(current, trigger) else stopSession("WAITING_FOR_TARGET")
            return
        }
        candidate = "UNKNOWN"
        val existing = screen
        if (existing != null && existing.windowId == state.focusedId && shouldMonitor(existing.packageName)) {
            inspectionLoop.request("WINDOW_UNAVAILABLE", EVENT_DELAY_MS)
            return
        }
        val pending = entryRetries.candidate
        val proposed = when {
            hint != null && shouldMonitor(hint.packageName) && hint.windowId >= 0 && hint.windowId == state.focusedId ->
                EntryRetry.Candidate(requireNotNull(hint.packageName), hint.windowId)
            pending != null && pending.windowId == state.focusedId && shouldMonitor(pending.packageName) -> pending
            else -> null
        }
        if (proposed == null) {
            stopSession("WAITING_FOR_TARGET")
            return
        }
        if (screen != null) stopSession("WINDOW_CHANGED")
        entryRetries.updateCandidate(proposed)
        scheduleEntry()
    }

    private fun scheduleEntry() {
        entryPending = entryRetries.requestNext()
        publishIdle(if (entryPending) ProtectionPhase.ENTRY_PENDING else ProtectionPhase.DEGRADED,
            if (entryPending) "ENTRY_PENDING" else "ENTRY_UNAVAILABLE")
    }
    private fun cancelEntry() {
        entryRetries.cancel()
        entryPending = false
    }

    private fun startSession(current: TargetWindow, trigger: String) {
        cancelEntry()
        if (screen != current) {
            inspectionLoop.stop()
            backAttempts.select(null)
            screen = current
            sessionRevision.incrementAndGet()
            val token = generation.incrementAndGet()
            mainHandler.post {
                if (screen == current && generation.get() == token) presentation.clear()
            }
            logger.stage("MONITORING", "active=true target=${current.packageName}", true)
        }
        mainHandler.post { if (connected && screen == current) updateSubscriptions(true) }
        inspectionLoop.start()
        inspectionLoop.request(trigger, if (trigger in setOf("CONNECTED", "SCREEN", "PREFERENCES", "ENTRY_RETRY")) 0 else EVENT_DELAY_MS)
    }
    private fun stopSession(reason: String, degraded: Boolean = false) {
        val hadSession = screen != null
        screen = null
        sessionRevision.incrementAndGet()
        inspectionLoop.stop()
        cancelEntry()
        backAttempts.select(null)
        val token = generation.incrementAndGet()
        mainHandler.post {
            if (screen == null && generation.get() == token) {
                presentation.clear()
                updateSubscriptions(false)
            }
        }
        publishIdle(if (degraded) ProtectionPhase.DEGRADED else ProtectionPhase.IDLE, reason)
        if (hadSession) logger.stage("MONITORING", "active=false reason=$reason", true)
    }
    private fun publishIdle(phase: ProtectionPhase, reason: String) {
        val token = generation.get()
        val status = ServiceStatus(connected = connected, lastValidReadAt = lastValidReadAt,
            lastEventAt = lastEventAt, reason = reason, action = "WAITING", monitoring = false, phase = phase)
        mainHandler.post { if (screen == null && generation.get() == token) ServiceHealth.publish(status) }
    }

    /**
     * Una pasada acotada. El retorno es la espera del respaldo; null detiene el bucle.
     *
     * EN: One bounded inspection. The return value is the backup delay; null stops the loop.
     */
    private fun inspect(trigger: String): Long? {
        val expected = screen ?: return null
        if (!canUseScreen() || !shouldMonitor(expected.packageName)) {
            stopSession("INACTIVE")
            return null
        }
        if (actionInFlight) return EXIT_CHECK_DELAY_MS
        val token = generation.get()
        inspections++
        try {
            if (Build.VERSION.SDK_INT >= 33 && trigger != "EVENT") clearCache()
            val window = readForegroundWindow()
            val root = window.root
            if (!window.allowed || (window.focusedId >= 0 && window.focusedId != expected.windowId)) {
                root?.let(AccessibilityNodes::release)
                refreshSession("FOREGROUND_CHANGED")
                return null
            }
            if (root == null) {
                publishFailure(expected, token, "ROOT_UNAVAILABLE")
                return BACKUP_INTERVAL_MS
            }
            val observation = try {
                if (root.packageName?.toString() != expected.packageName || root.windowId != expected.windowId) {
                    readerHandler.post { refreshSession("FOREGROUND_CHANGED") }
                    return null
                }
                readMeasured(root, expected, token)
            } finally { AccessibilityNodes.release(root) }
            if (!isCurrentSession(expected, token)) return if (screen == null) null else BACKUP_INTERVAL_MS
            logger.stage("PROBE", "target=${expected.packageName} queries=${observation.queries} readMs=${observation.durationMs} " +
                "navigation=${observation.navigation.verified} player=${observation.player.verified} cards=${observation.cards.verified}")
            val player = observation.player
            var action = "NONE"
            if (player.verified) {
                if (player.kind == null) {
                    if (backAttempts.awaitingExit) {
                        action = "EXIT_VERIFIED"
                        logger.stage("EXIT_VERIFIED", "target=${expected.packageName}", true)
                    }
                    backAttempts.select(null)
                } else {
                    backAttempts.select("${expected.key}|${player.kind}")
                    action = when {
                        backAttempts.remainingMs(SystemClock.elapsedRealtime()) > 0 -> "COOLDOWN"
                        !backAttempts.canAttempt(SystemClock.elapsedRealtime()) -> "ATTEMPT_LIMIT"
                        else -> "BACK_PENDING"
                    }
                }
            }
            val now = SystemClock.elapsedRealtime()
            if (observation.hasKnownLayout() && player.verified && (!preferences.hideContent ||
                    observation.navigation.verified && observation.cards.verified)) lastValidReadAt = now
            publishObservation(expected, token, observation, action, now)
            if (action == "BACK_PENDING") requestBack(expected, token, requireNotNull(player.kind))
            return BACKUP_INTERVAL_MS
        } catch (e: RuntimeException) {
            logger.stage("PROBE_ERROR", "type=${e.javaClass.simpleName}", true)
            publishFailure(expected, token, "READ_ERROR")
            return BACKUP_INTERVAL_MS
        }
    }

    private fun publishFailure(expected: TargetWindow, token: Int, reason: String) {
        val status = ServiceStatus(connected = true, lastCheckAt = SystemClock.elapsedRealtime(),
            lastValidReadAt = lastValidReadAt, lastEventAt = lastEventAt, targetPackage = expected.packageName,
            reason = reason, action = "WAITING", monitoring = true, phase = ProtectionPhase.DEGRADED)
        mainHandler.post {
            if (!isCurrentSession(expected, token)) return@post // Tampoco un clear antiguo puede tocar otra sesión.
            // EN: An old clear operation must not affect another session either.
            presentation.clear()
            ServiceHealth.publish(status)
        }
    }
    private fun publishObservation(
        expected: TargetWindow,
        token: Int,
        observation: ProtectionObservation,
        action: String,
        checkedAt: Long,
    ) {
        val lastValid = lastValidReadAt
        mainHandler.post {
            // El resultado pudo quedar encolado mientras el usuario cambiaba de app.
            // EN: The result may have been queued while the user switched apps.
            if (!isCurrentSession(expected, token)) return@post
            val scope = OverlayScope(
                expected.packageName,
                expected.windowId,
                observation.displayId,
                observation.bounds,
                resources.configuration.orientation,
            )
            presentation.show(scope, observation, action, checkedAt, lastValid, lastEventAt)
        }
    }

    private fun readMeasured(root: AccessibilityNodeInfo, expected: TargetWindow, token: Int): ProtectionObservation {
        val observation = StructuralReader.read(root, blockingSettings()) { isCurrentSession(expected, token) }
        queries += observation.queries
        readTimeMs += observation.durationMs
        return observation
    }

    /**
     * Confirma la superficie en el lector y revalida ventana, antigüedad e interacción
     * en el principal. Que Android acepte Atrás no demuestra que se haya salido.
     *
     * EN: Confirms the surface on the reader thread, then revalidates the window, age and
     * interaction on the main thread. Android accepting Back does not prove an exit.
     */
    private fun requestBack(expected: TargetWindow, token: Int, kind: String) {
        if (actionInFlight || !isCurrentSession(expected, token)) return
        val revision = interactionRevision.get()
        val ticket = ActionTicket(sessionRevision.get(), "${expected.key}|$kind")
        val state = readForegroundWindow()
        val root = state.root ?: return
        validationReads++
        val confirmed = try {
            state.allowed && root.packageName?.toString() == expected.packageName && root.windowId == expected.windowId &&
                readMeasured(root, expected, token).player.let { it.verified && it.kind == kind }
        } finally { AccessibilityNodes.release(root) }
        if (!confirmed || !isCurrentSession(expected, token) || interactionRevision.get() != revision) return
        actionInFlight = true
        val capturedAt = SystemClock.elapsedRealtime()
        mainHandler.post {
            var attemptedAt: Long? = null
            var action = "STALE_SCREEN"
            try {
                if (isCurrentSession(expected, token) && SystemClock.elapsedRealtime() - capturedAt <= ACTION_MAX_AGE_MS) {
                    val finalWindow = readForegroundWindow()
                    val fresh = finalWindow.root
                    val same = try { finalWindow.allowed && fresh?.packageName?.toString() == expected.packageName &&
                        fresh.windowId == expected.windowId }
                    finally { fresh?.let(AccessibilityNodes::release) }
                    if (same && isCurrentSession(expected, token) && interactionRevision.get() == revision &&
                            SystemClock.elapsedRealtime() - capturedAt <= ACTION_MAX_AGE_MS) {
                        attemptedAt = SystemClock.elapsedRealtime()
                        action = if (performGlobalAction(GLOBAL_ACTION_BACK)) "BACK_REQUESTED" else "BACK_FAILED"
                    }
                }
            } catch (_: RuntimeException) { action = "BACK_FAILED" }
            logger.stage("ACTION", "target=${expected.packageName} result=$action", true)
            readerHandler.post {
                actionInFlight = false
                if (screen == expected && ticket.belongsTo(sessionRevision.get(), backAttempts.screen)) {
                    attemptedAt?.let(backAttempts::mark)
                    inspectionLoop.request("VERIFY", EXIT_CHECK_DELAY_MS)
                }
            }
        }
    }

    override fun onInterrupt() {
        generation.incrementAndGet()
        presentation.clear()
        readerHandler.post { refreshSession("RECOVER") }
    }
    private fun disconnect() {
        connected = false
        screen = null
        sessionRevision.incrementAndGet()
        generation.incrementAndGet()
        presentation.clear()
        readerHandler.post {
            inspectionLoop.stop()
            cancelEntry()
            backAttempts.select(null)
        }
        ServiceHealth.publish(ServiceStatus())
    }
    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        preferences.remove(changes)
        unregisterReceiver(screenReceiver)
        readerThread.quitSafely()
        super.onDestroy()
    }

    /**
     * Diagnóstico operativo. Su alcance en release está documentado como pendiente.
     *
     * EN: Operational diagnostics. Their scope in release builds is documented as pending work.
     */
    override fun dump(fd: FileDescriptor, writer: PrintWriter, args: Array<out String>) {
        val current = screen
        val health = ServiceHealth.current
        writer.println("NoScrollDiagnostic version=${BuildConfig.VERSION_NAME}")
        writer.println("connected=$connected interactive=${power.isInteractive} locked=${keyguard.isKeyguardLocked}")
        writer.println("target=${current?.packageName ?: "none"} target_window=${current?.windowId ?: -1}")
        writer.println("events=$subscribedEvents window_events=$windowEvents")
        writer.println("reader_running=${inspectionLoop.isRunning} reader_pending=${inspectionLoop.hasPendingTask} inspections=$inspections queries=$queries read_ms=$readTimeMs foreground_checks=$foregroundChecks validation_reads=$validationReads entry_pending=$entryPending")
        writer.println("navigation_covers=${covers.navigationRegionCount} content_covers=${covers.contentRegionCount} player_covers=${covers.playerRegionCount} backend=${covers.backendName}")
        writer.println("last_refresh=$lastRefresh candidate=$candidate focused_id=$lastFocusedId root_available=$lastRootAvailable")
        writer.println("health_monitoring=${health.monitoring} phase=${health.phase} reason=${health.reason} action=${health.action} last_check=${health.lastCheckAt} last_valid=${health.lastValidReadAt}")
        writer.println("capabilities navigation=${health.navigationStatus} player=${health.playerStatus} cards=${health.cardsStatus}")
        if (BuildConfig.DEBUG && args.contains("navigation")) dumpNavigation(writer)
        if (BuildConfig.DEBUG) logger.recentStages().forEach(writer::println)
    }
    private fun dumpNavigation(writer: PrintWriter) {
        if (!canUseScreen()) return
        val root = readForegroundWindow().root ?: return
        try {
            if (root.packageName?.toString() != IG) return
            for (id in listOf("feed_tab", "clips_tab", "search_tab")) {
                val nodes = root.findAccessibilityNodeInfosByViewId("$IG:id/$id")
                try { nodes.filter { it.isVisibleToUser }.forEach { node ->
                    val rect = Rect().also(node::getBoundsInScreen)
                    writer.println("tab=$id selected=${node.isSelected} bounds=${rect.left},${rect.top},${rect.right},${rect.bottom}")
                } } finally { nodes.forEach(AccessibilityNodes::release) }
            }
        } finally { AccessibilityNodes.release(root) }
    }
    companion object {
        private const val EVENT_DELAY_MS = 120L
        private const val BACKUP_INTERVAL_MS = 600L
        private const val EXIT_CHECK_DELAY_MS = 200L
        private const val ACTION_MAX_AGE_MS = 500L
        private const val IG = "com.instagram.android"
        private const val YT = "com.google.android.youtube"
        private const val WINDOW_EVENTS = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
        private const val ACTIVE_EVENTS = WINDOW_EVENTS or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
            AccessibilityEvent.TYPE_VIEW_SCROLLED or AccessibilityEvent.TYPE_VIEW_CLICKED or AccessibilityEvent.TYPE_VIEW_SELECTED
    }
}
