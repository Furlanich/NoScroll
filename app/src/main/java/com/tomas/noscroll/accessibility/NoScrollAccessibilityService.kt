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
import android.view.accessibility.AccessibilityWindowInfo
import com.tomas.noscroll.BuildConfig
import com.tomas.noscroll.debug.AccessibilityTreeLogger
import com.tomas.noscroll.detector.HidingSettings
import com.tomas.noscroll.preferences.BlockPreferences
import java.io.FileDescriptor
import java.io.PrintWriter
import java.util.concurrent.atomic.AtomicInteger

/** Un único trabajador consulta Android. Main sólo recibe eventos, actualiza
 * ventanas y ejecuta Atrás tras una comprobación final de ventana. */
class NoScrollAccessibilityService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val thread = HandlerThread("NoScrollReader")
    private lateinit var worker: Handler
    private lateinit var loop: InspectionLoop
    private lateinit var preferences: BlockPreferences
    private lateinit var cover: ContentCover
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    private val generation = AtomicInteger()
    private val interactionRevision = AtomicInteger()
    private val sessionRevision = AtomicInteger()
    private lateinit var entry: EntryRetryScheduler // Sólo worker.
    private val attempts = BlockAttempts() // Sólo worker.
    private val playerCover = PlayerCoverState()
    private val navigation = NavigationCoverState() // Sólo main.
    private val logger = AccessibilityTreeLogger()
    @Volatile private var connected = false
    @Volatile private var screen: Screen? = null
    @Volatile private var lastEventAt = 0L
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
    private var overlayFailure: String? = null // Sólo main.
    private var lastValidReadAt = 0L // Sólo worker.

    private data class Screen(val pkg: String, val windowId: Int) {
        val key get() = "$pkg|$windowId"
    }
    private data class WindowRead(val root: AccessibilityNodeInfo?, val focusedId: Int,
                                  val allowed: Boolean, val displayId: Int)
    private data class Hint(val pkg: String?, val windowId: Int)

    private fun settings() = HidingSettings(preferences.instagramReels,
        preferences.instagramExplore, preferences.youtubeShorts)
    private fun available() = connected && power.isInteractive && !keyguard.isKeyguardLocked
    private fun eligible(pkg: String?) = MonitoringPolicy.shouldRead(pkg,
        power.isInteractive, keyguard.isKeyguardLocked, settings())
    private fun valid(expected: Screen, token: Int) = available() && screen == expected &&
        generation.get() == token && eligible(expected.pkg)

    private val changes = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val revision = generation.incrementAndGet()
        main.post { if (generation.get() == revision) { navigation.clear(); playerCover.clear(); cover.hide() } }
        worker.post { cancelEntry(); refresh("PREFERENCES") }
    }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            generation.incrementAndGet()
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                navigation.clear(); playerCover.clear(); cover.hide()
                worker.post { stopSession("SCREEN_OFF") }
            } else worker.post { refresh("SCREEN") }
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = BlockPreferences(this)
        power = getSystemService(PowerManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        thread.start(); worker = Handler(thread.looper)
        entry = EntryRetryScheduler(SystemClock::elapsedRealtime,
            { task, delay -> worker.postDelayed(task, delay) }, worker::removeCallbacks) { pending ->
            if (available()) refresh("ENTRY_RETRY", Hint(pending.packageName, pending.windowId))
            else cancelEntry()
        }
        loop = InspectionLoop(SystemClock::elapsedRealtime,
            { task, delay -> worker.postDelayed(task, delay) }, worker::removeCallbacks, ::inspect)
        cover = ContentCover(this, {
            worker.post { attempts.allowManualRetry(); loop.request("MANUAL", 0) }
        }, { failure ->
            overlayFailure = failure
            logger.stage("OVERLAY_ERROR", "type=$failure", true)
        }, { count -> logger.stage("NAVIGATION_VIEWS", "count=$count", true) })
        preferences.observe(changes)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerLegacy(filter)
    }
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerLegacy(filter: IntentFilter) { registerReceiver(screenReceiver, filter) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        updateSubscriptions(false)
        logger.stage("CONNECTED", "version=${BuildConfig.VERSION_NAME}", true)
        worker.post { refresh("CONNECTED") }
    }
    private fun updateSubscriptions(active: Boolean) {
        if (!connected) return
        val mask = if (active) ACTIVE_EVENTS else WINDOW_EVENTS
        if (mask == subscribedEvents) return
        serviceInfo = serviceInfo.apply {
            packageNames = null // Avisos de salida; nunca se lee contenido de otras apps.
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            eventTypes = mask; notificationTimeout = 80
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
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) generation.incrementAndGet()
            worker.post { refresh("WINDOW", hint) }
            return
        }
        val current = screen ?: return
        if (hint.pkg != current.pkg || (hint.windowId >= 0 && hint.windowId != current.windowId)) return
        lastEventAt = SystemClock.elapsedRealtime()
        interactionRevision.incrementAndGet()
        if (type == AccessibilityEvent.TYPE_VIEW_SCROLLED || type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            type == AccessibilityEvent.TYPE_VIEW_SELECTED) {
            generation.incrementAndGet()
            // Las tarjetas se mueven dentro de la ventana. Su invalidación no
            // afecta la barra ni el escudo del reproductor.
            cover.hideCards()
        }
        worker.post { if (screen == current) loop.request("EVENT", 120) }
    }

    /** Sólo paquetes y metadatos de ventanas, nunca texto/descripciones. */
    private fun foreground(): WindowRead {
        synchronized(this) { foregroundChecks++ }
        val all = windows
        try {
            val active = all.firstOrNull { it.isActive }
            val allowed = active == null || active.type == AccessibilityWindowInfo.TYPE_APPLICATION ||
                active.type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
            val focused = all.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }
            if (!allowed) return WindowRead(null, focused?.id ?: -1, false, 0)
            var root = focused?.root
            if (root == null) {
                val fallback = rootInActiveWindow
                if (fallback != null && (focused == null || fallback.windowId == focused.id)) root = fallback
                else fallback?.let(AccessibilityTreeReader::release)
            }
            return WindowRead(root, focused?.id ?: root?.windowId ?: -1, true,
                if (Build.VERSION.SDK_INT >= 30) focused?.displayId ?: 0 else 0)
        } finally {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 33) all.forEach { it.recycle() }
        }
    }

    private fun refresh(trigger: String, hint: Hint? = null) {
        if (!connected) return
        lastRefresh = trigger
        if (!available() || !preferences.anyBlockEnabled) {
            stopSession(if (!power.isInteractive) "SCREEN_OFF" else if (keyguard.isKeyguardLocked) "LOCKED" else "PAUSED")
            return
        }
        val state = try { foreground() } catch (_: RuntimeException) {
            stopSession("WINDOW_UNAVAILABLE", degraded = true); return
        }
        lastFocusedId = state.focusedId; lastRootAvailable = state.root != null
        if (!state.allowed) { stopSession("SYSTEM_WINDOW"); return }
        val root = state.root
        if (root != null) {
            val current = try { Screen(root.packageName?.toString().orEmpty(), root.windowId) }
                finally { AccessibilityTreeReader.release(root) }
            candidate = when (current.pkg) { IG -> "INSTAGRAM"; YT -> "YOUTUBE"; else -> "OTHER" }
            if (eligible(current.pkg)) startSession(current, trigger) else stopSession("WAITING_FOR_TARGET")
            return
        }
        candidate = "UNKNOWN"
        val existing = screen
        if (existing != null && existing.windowId == state.focusedId && eligible(existing.pkg)) {
            loop.request("WINDOW_UNAVAILABLE", 120); return
        }
        val pending = entry.candidate
        val proposed = when {
            hint != null && eligible(hint.pkg) && hint.windowId >= 0 && hint.windowId == state.focusedId ->
                EntryRetry.Candidate(requireNotNull(hint.pkg), hint.windowId)
            pending != null && pending.windowId == state.focusedId && eligible(pending.packageName) -> pending
            else -> null
        }
        if (proposed == null) { stopSession("WAITING_FOR_TARGET"); return }
        if (screen != null) stopSession("WINDOW_CHANGED")
        entry.updateCandidate(proposed)
        scheduleEntry()
    }

    private fun scheduleEntry() {
        entryPending = entry.requestNext()
        publishIdle(if (entryPending) ProtectionPhase.ENTRY_PENDING else ProtectionPhase.DEGRADED,
            if (entryPending) "ENTRY_PENDING" else "ENTRY_UNAVAILABLE")
    }
    private fun cancelEntry() { entry.cancel(); entryPending = false }
    private fun startSession(current: Screen, trigger: String) {
        cancelEntry()
        if (screen != current) {
            loop.stop(); attempts.select(null)
            screen = current
            sessionRevision.incrementAndGet()
            val token = generation.incrementAndGet()
            main.post {
                if (screen == current && generation.get() == token) { navigation.clear(); playerCover.clear(); cover.hide() }
            }
            logger.stage("MONITORING", "active=true target=${current.pkg}", true)
        }
        main.post { if (connected && screen == current) updateSubscriptions(true) }
        loop.start()
        loop.request(trigger, if (trigger in setOf("CONNECTED", "SCREEN", "PREFERENCES", "ENTRY_RETRY")) 0 else 120)
    }
    private fun stopSession(reason: String, degraded: Boolean = false) {
        val hadSession = screen != null
        screen = null; sessionRevision.incrementAndGet(); loop.stop(); cancelEntry(); attempts.select(null)
        val token = generation.incrementAndGet()
        main.post {
            if (screen == null && generation.get() == token) {
                navigation.clear(); playerCover.clear(); cover.hide(); updateSubscriptions(false)
            }
        }
        publishIdle(if (degraded) ProtectionPhase.DEGRADED else ProtectionPhase.IDLE, reason)
        if (hadSession) logger.stage("MONITORING", "active=false reason=$reason", true)
    }
    private fun publishIdle(phase: ProtectionPhase, reason: String) {
        val token = generation.get()
        val status = ServiceStatus(connected = connected, lastValidReadAt = lastValidReadAt,
            lastEventAt = lastEventAt, reason = reason, action = "WAITING", monitoring = false, phase = phase)
        main.post { if (screen == null && generation.get() == token) ServiceHealth.publish(status) }
    }

    private fun inspect(trigger: String): Long? {
        val expected = screen ?: return null
        if (!available() || !eligible(expected.pkg)) { stopSession("INACTIVE"); return null }
        if (actionInFlight) return 200
        val token = generation.get()
        inspections++
        try {
            if (Build.VERSION.SDK_INT >= 33 && trigger != "EVENT") clearCache()
            val window = foreground()
            val root = window.root
            if (!window.allowed || (window.focusedId >= 0 && window.focusedId != expected.windowId)) {
                root?.let(AccessibilityTreeReader::release); refresh("FOREGROUND_CHANGED"); return null
            }
            if (root == null) {
                publishFailure(expected, token, "ROOT_UNAVAILABLE")
                return 600
            }
            val observation = try {
                if (root.packageName?.toString() != expected.pkg || root.windowId != expected.windowId) {
                    worker.post { refresh("FOREGROUND_CHANGED") }; return null
                }
                readMeasured(root, expected, token)
            } finally { AccessibilityTreeReader.release(root) }
            if (!valid(expected, token)) return if (screen == null) null else 600
            logger.stage("PROBE", "target=${expected.pkg} queries=${observation.queries} readMs=${observation.durationMs} " +
                "navigation=${observation.navigation.verified} player=${observation.player.verified} cards=${observation.cards.verified}")
            val player = observation.player
            var action = "NONE"
            if (player.verified) {
                if (player.kind == null) {
                    if (attempts.awaitingExit) {
                        action = "EXIT_VERIFIED"; logger.stage("EXIT_VERIFIED", "target=${expected.pkg}", true)
                    }
                    attempts.select(null)
                } else {
                    attempts.select("${expected.key}|${player.kind}")
                    action = when {
                        attempts.remainingMs(SystemClock.elapsedRealtime()) > 0 -> "COOLDOWN"
                        !attempts.canAttempt(SystemClock.elapsedRealtime()) -> "ATTEMPT_LIMIT"
                        else -> "BACK_PENDING"
                    }
                }
            }
            val now = SystemClock.elapsedRealtime()
            if (knownLayout(observation) && player.verified && (!preferences.hideContent ||
                    observation.navigation.verified && observation.cards.verified)) lastValidReadAt = now
            publishObservation(expected, token, observation, action, now)
            if (action == "BACK_PENDING") requestBack(expected, token, requireNotNull(player.kind))
            return 600
        } catch (e: RuntimeException) {
            logger.stage("PROBE_ERROR", "type=${e.javaClass.simpleName}", true)
            publishFailure(expected, token, "READ_ERROR")
            return 600
        }
    }

    private fun publishFailure(expected: Screen, token: Int, reason: String) {
        val status = ServiceStatus(connected = true, lastCheckAt = SystemClock.elapsedRealtime(),
            lastValidReadAt = lastValidReadAt, lastEventAt = lastEventAt, targetPackage = expected.pkg,
            reason = reason, action = "WAITING", monitoring = true, phase = ProtectionPhase.DEGRADED)
        main.post {
            if (!valid(expected, token)) return@post // Tampoco un clear antiguo puede tocar otra sesión.
            navigation.clear(); playerCover.clear(); cover.hide()
            ServiceHealth.publish(status)
        }
    }
    private fun publishObservation(expected: Screen, token: Int, observation: ProtectionObservation,
                                   action: String, checkedAt: Long) {
        val lastValid = lastValidReadAt
        main.post {
            if (!valid(expected, token)) return@post
            overlayFailure = null
            val scope = OverlayScope(expected.pkg, expected.windowId, observation.displayId,
                observation.bounds, resources.configuration.orientation)
            val hide = preferences.hideContent
            val nav = observation.navigation
            val enabled = when (expected.pkg) {
                IG -> buildSet {
                    if (preferences.instagramReels) add("clips_tab")
                    if (preferences.instagramExplore) add("search_tab")
                }
                else -> setOf("shorts_tab")
            }
            var retained = false
            if (hide) {
                val regions = navigation.observe(scope, nav.regions, enabled, nav.anchor, nav.verified)
                retained = regions.keys.any { it !in nav.regions }
                cover.showNavigation(scope, regions)
                cover.showPlayer(scope, playerCover.observe(scope, observation.player))
                cover.showCards(scope, observation.cards.regions.takeIf { observation.cards.verified } ?: emptyMap())
            } else { navigation.clear(); playerCover.clear(); cover.hide() }
            fun capability(verified: Boolean, present: Boolean, enabled: Boolean = true) = when {
                !enabled -> CapabilityStatus.DISABLED
                !verified -> CapabilityStatus.UNKNOWN
                present -> CapabilityStatus.CONFIRMED
                else -> CapabilityStatus.NOT_PRESENT
            }
            val navStatus = capability(nav.verified && !retained, nav.regions.isNotEmpty(), hide)
            val playerStatus = capability(observation.player.verified, observation.player.kind != null,
                observation.player.reason != "DISABLED")
            val cardsStatus = capability(observation.cards.verified, observation.cards.regions.isNotEmpty(),
                hide && observation.cards.reason != "DISABLED")
            val layoutKnown = knownLayout(observation)
            val degraded = !layoutKnown || overlayFailure != null || CapabilityStatus.UNKNOWN in listOf(navStatus, playerStatus, cardsStatus)
            ServiceHealth.publish(ServiceStatus(true, checkedAt, lastValid, lastEventAt, expected.pkg,
                overlayFailure?.let { "OVERLAY_ERROR" } ?: when {
                    !layoutKnown -> "UNKNOWN_LAYOUT"
                    !observation.player.verified -> observation.player.reason
                    hide && !nav.verified -> nav.reason
                    hide && !observation.cards.verified -> observation.cards.reason
                    retained -> "NAVIGATION_RETAINED"
                    else -> "STRUCTURE_CHECKED"
                }, action, true, if (degraded) ProtectionPhase.DEGRADED else ProtectionPhase.ACTIVE,
                navStatus, playerStatus, cardsStatus))
        }
    }

    /** Revalidación estructural en worker; sólo la comprobación final de ventana
     * y la acción global ocurren en main, nunca un recorrido del árbol. */
    private fun knownLayout(observation: ProtectionObservation): Boolean =
        observation.navigation.anchor != null || observation.player.kind != null && observation.player.rect != null ||
            observation.cards.regions.isNotEmpty()

    private fun readMeasured(root: AccessibilityNodeInfo, expected: Screen, token: Int): ProtectionObservation {
        val observation = StructuralReader.read(root, settings()) { valid(expected, token) }
        queries += observation.queries
        readTimeMs += observation.durationMs
        return observation
    }

    private fun requestBack(expected: Screen, token: Int, kind: String) {
        if (actionInFlight || !valid(expected, token)) return
        val revision = interactionRevision.get()
        val ticket = ActionTicket(sessionRevision.get(), "${expected.key}|$kind")
        val state = foreground(); val root = state.root ?: return
        validationReads++
        val confirmed = try {
            state.allowed && root.packageName?.toString() == expected.pkg && root.windowId == expected.windowId &&
                readMeasured(root, expected, token).player.let { it.verified && it.kind == kind }
        } finally { AccessibilityTreeReader.release(root) }
        if (!confirmed || !valid(expected, token) || interactionRevision.get() != revision) return
        actionInFlight = true
        val capturedAt = SystemClock.elapsedRealtime()
        main.post {
            var attemptedAt: Long? = null
            var action = "STALE_SCREEN"
            try {
                if (valid(expected, token) && SystemClock.elapsedRealtime() - capturedAt <= 500) {
                    val finalWindow = foreground()
                    val fresh = finalWindow.root
                    val same = try { finalWindow.allowed && fresh?.packageName?.toString() == expected.pkg &&
                        fresh.windowId == expected.windowId }
                    finally { fresh?.let(AccessibilityTreeReader::release) }
                    if (same && valid(expected, token) && interactionRevision.get() == revision &&
                            SystemClock.elapsedRealtime() - capturedAt <= 500) {
                        attemptedAt = SystemClock.elapsedRealtime()
                        action = if (performGlobalAction(GLOBAL_ACTION_BACK)) "BACK_REQUESTED" else "BACK_FAILED"
                    }
                }
            } catch (_: RuntimeException) { action = "BACK_FAILED" }
            logger.stage("ACTION", "target=${expected.pkg} result=$action", true)
            worker.post {
                actionInFlight = false
                if (screen == expected && ticket.belongsTo(sessionRevision.get(), attempts.screen)) {
                    attemptedAt?.let(attempts::mark)
                    loop.request("VERIFY", 200)
                }
            }
        }
    }

    override fun onInterrupt() {
        generation.incrementAndGet(); navigation.clear(); playerCover.clear(); cover.hide()
        worker.post { refresh("RECOVER") }
    }
    private fun disconnect() {
        connected = false; screen = null; sessionRevision.incrementAndGet(); generation.incrementAndGet()
        navigation.clear(); playerCover.clear(); cover.hide()
        worker.post { loop.stop(); cancelEntry(); attempts.select(null) }
        ServiceHealth.publish(ServiceStatus())
    }
    override fun onUnbind(intent: Intent?): Boolean { disconnect(); return super.onUnbind(intent) }
    override fun onDestroy() {
        disconnect(); preferences.remove(changes); unregisterReceiver(screenReceiver)
        thread.quitSafely(); super.onDestroy()
    }

    override fun dump(fd: FileDescriptor, writer: PrintWriter, args: Array<out String>) {
        val current = screen; val health = ServiceHealth.current
        writer.println("NoScrollDiagnostic version=${BuildConfig.VERSION_NAME}")
        writer.println("connected=$connected interactive=${power.isInteractive} locked=${keyguard.isKeyguardLocked}")
        writer.println("target=${current?.pkg ?: "none"} target_window=${current?.windowId ?: -1}")
        writer.println("events=$subscribedEvents window_events=$windowEvents")
        writer.println("reader_running=${loop.isRunning} reader_pending=${loop.hasPendingTask} inspections=$inspections queries=$queries read_ms=$readTimeMs foreground_checks=$foregroundChecks validation_reads=$validationReads entry_pending=$entryPending")
        writer.println("navigation_covers=${cover.navigationRegionCount} content_covers=${cover.contentRegionCount} player_covers=${cover.playerRegionCount} backend=${cover.backendName}")
        writer.println("last_refresh=$lastRefresh candidate=$candidate focused_id=$lastFocusedId root_available=$lastRootAvailable")
        writer.println("health_monitoring=${health.monitoring} phase=${health.phase} reason=${health.reason} action=${health.action} last_check=${health.lastCheckAt} last_valid=${health.lastValidReadAt}")
        writer.println("capabilities navigation=${health.navigationStatus} player=${health.playerStatus} cards=${health.cardsStatus}")
        if (BuildConfig.DEBUG && args.contains("navigation")) dumpNavigation(writer)
        if (BuildConfig.DEBUG) logger.recentStages().forEach(writer::println)
    }
    private fun dumpNavigation(writer: PrintWriter) {
        if (!available()) return
        val root = foreground().root ?: return
        try {
            if (root.packageName?.toString() != IG) return
            for (id in listOf("feed_tab", "clips_tab", "search_tab")) {
                val nodes = root.findAccessibilityNodeInfosByViewId("$IG:id/$id")
                try { nodes.filter { it.isVisibleToUser }.forEach { node ->
                    val rect = Rect().also(node::getBoundsInScreen)
                    writer.println("tab=$id selected=${node.isSelected} bounds=${rect.left},${rect.top},${rect.right},${rect.bottom}")
                } } finally { nodes.forEach(AccessibilityTreeReader::release) }
            }
        } finally { AccessibilityTreeReader.release(root) }
    }
    companion object {
        private const val IG = "com.instagram.android"
        private const val YT = "com.google.android.youtube"
        private const val WINDOW_EVENTS = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOWS_CHANGED
        private const val ACTIVE_EVENTS = WINDOW_EVENTS or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
            AccessibilityEvent.TYPE_VIEW_SCROLLED or AccessibilityEvent.TYPE_VIEW_CLICKED or AccessibilityEvent.TYPE_VIEW_SELECTED
    }
}
