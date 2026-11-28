package com.tomas.noscroll.accessibility

import com.tomas.noscroll.preferences.BlockPreferences

/**
 * Mantiene las cubiertas y publica su estado para la pantalla de NoScroll.
 * Sólo se usa desde el hilo principal. El servicio valida la sesión antes de llamarlo;
 * esta clase no consulta Android ni decide cuándo ejecutar Atrás.
 *
 * EN: Maintains overlays and publishes their state for the NoScroll screen. Used only on the main
 * thread. The service validates the session before calling it; this class neither queries Android
 * nor decides when to execute Back.
 */
internal class ProtectionPresenter(
    private val cover: ContentCover,
    private val preferences: BlockPreferences,
) {
    private val navigation = NavigationCoverState()
    private val player = PlayerCoverState()
    private var overlayFailure: String? = null

    fun recordFailure(reason: String) {
        overlayFailure = reason
    }

    fun clear() {
        navigation.clear()
        player.clear()
        cover.hide()
    }

    fun show(
        scope: OverlayScope,
        observation: ProtectionObservation,
        action: String,
        checkedAt: Long,
        lastValidReadAt: Long,
        lastEventAt: Long,
    ) {
        overlayFailure = null
        val hide = preferences.hideContent
        val observedNavigation = observation.navigation
        var retainedNavigation = false

        if (hide) {
            val regions = navigation.observe(
                scope,
                observedNavigation.regions,
                enabledTabs(scope.pkg),
                observedNavigation.anchor,
                observedNavigation.verified,
            )
            retainedNavigation = regions.keys.any { it !in observedNavigation.regions }
            cover.showNavigation(scope, regions)
            cover.showPlayer(scope, player.observe(scope, observation.player))
            cover.showCards(
                scope,
                observation.cards.regions.takeIf { observation.cards.verified } ?: emptyMap(),
            )
        } else {
            clear()
        }

        // Una región recordada puede seguir tapada, pero no se anuncia como una
        // identificación nueva. La interfaz debe distinguir retención y confirmación.
        // EN: A remembered region may remain covered, but is not reported as a new identification.
        // The UI must distinguish retention from confirmation.
        val navigationStatus = capability(
            observedNavigation.verified && !retainedNavigation,
            observedNavigation.regions.isNotEmpty(),
            hide,
        )
        val playerStatus = capability(
            observation.player.verified,
            observation.player.kind != null,
            observation.player.reason != "DISABLED",
        )
        val cardsStatus = capability(
            observation.cards.verified,
            observation.cards.regions.isNotEmpty(),
            hide && observation.cards.reason != "DISABLED",
        )
        val layoutKnown = observation.hasKnownLayout()
        val degraded = !layoutKnown || overlayFailure != null ||
            CapabilityStatus.UNKNOWN in listOf(navigationStatus, playerStatus, cardsStatus)
        val reason = when {
            overlayFailure != null -> "OVERLAY_ERROR"
            !layoutKnown -> "UNKNOWN_LAYOUT"
            !observation.player.verified -> observation.player.reason
            hide && !observedNavigation.verified -> observedNavigation.reason
            hide && !observation.cards.verified -> observation.cards.reason
            retainedNavigation -> "NAVIGATION_RETAINED"
            else -> "STRUCTURE_CHECKED"
        }

        ServiceHealth.publish(
            ServiceStatus(
                connected = true,
                lastCheckAt = checkedAt,
                lastValidReadAt = lastValidReadAt,
                lastEventAt = lastEventAt,
                targetPackage = scope.pkg,
                reason = reason,
                action = action,
                monitoring = true,
                phase = if (degraded) ProtectionPhase.DEGRADED else ProtectionPhase.ACTIVE,
                navigationStatus = navigationStatus,
                playerStatus = playerStatus,
                cardsStatus = cardsStatus,
            ),
        )
    }

    private fun enabledTabs(packageName: String): Set<String> = when (packageName) {
        "com.instagram.android" -> buildSet {
            if (preferences.instagramReels) add("clips_tab")
            if (preferences.instagramExplore) add("search_tab")
        }
        else -> setOf("shorts_tab")
    }

    private fun capability(verified: Boolean, present: Boolean, enabled: Boolean): CapabilityStatus = when {
        !enabled -> CapabilityStatus.DISABLED
        !verified -> CapabilityStatus.UNKNOWN
        present -> CapabilityStatus.CONFIRMED
        else -> CapabilityStatus.NOT_PRESENT
    }
}
