# Installation and usage

[Español](../USO.md) | [English](USAGE.md)

The app currently displays Spanish labels. This guide keeps the labels as shown and
explains their meaning in English.

1. Install the APK and open NoScroll. An update with the same application ID and
   signing key preserves preferences; uninstalling removes local configuration.
2. Choose what to block: Instagram Reels, Instagram Explore, and YouTube Shorts. The
   hide-content option controls visual overlays.
3. Go to Settings → Accessibility → NoScroll and enable **Usar NoScroll** (“Use
   NoScroll”). The menu's name and location depend on the manufacturer.
4. Return to NoScroll and distinguish permission being enabled from the service
   actually being connected.
5. On HyperOS, **Revisar inicio automático** (“Review autostart”) attempts to open the
   manufacturer's setting. Enable only NoScroll if it needs autostart. If the shortcut
   is unavailable, the app's settings open instead.

Autostart and battery mode are separate settings. Opening their screens neither
confirms their state nor guarantees that the firmware keeps the service available.
NoScroll does not change battery mode. Keep recommended mode when that is a usage
requirement.

## Screen states

| Displayed state | Meaning |
| --- | --- |
| Protección desactivada — Protection disabled | Accessibility is not enabled. |
| Servicio sin conexión — Service disconnected | Permission may remain enabled, but the service is not connected. |
| Bloqueos pausados — Blocking paused | No sections are selected for blocking. |
| En espera — Idle | The service is waiting for notification of entry into a selected app. |
| Comprobando aplicación — Checking app | Entry is pending, with bounded retries. |
| Monitor activo — Monitoring active | The engine is working in a target window and recognizes its structure. |
| Protección limitada — Limited protection | A structure or overlay application still needs confirmation. |

The screen reports navigation, player, cards and the last valid check separately.
Permission being enabled or a Back request alone does not prove content was blocked.

## If protection stops

Before toggling the service, check whether **Usar NoScroll** is off or remains on
with a warning. This distinction helps investigate the cause; no screenshot is
needed. See [disabling and connection loss](ACCESSIBILITY.md).

Check permission and connection separately. If disconnected, turn **Usar NoScroll**
off and on again in Accessibility settings. Merely opening the NoScroll screen does
not guarantee reconnection.

A process suspended or stopped by the system cannot perform protection. Autostart may
be relevant depending on the manufacturer, but does not prevent all terminations.
NoScroll does not depend on a USB cable.

To pause protection, turn off blocking options or disable the Accessibility service.

## Last-exit diagnostic

Since beta 1.3.1-beta.2, **Última salida de NoScroll** (“NoScroll's last exit”) shows
the category and timestamp of Android's latest available record. It refreshes when
returning to this screen or pressing **Actualizar diagnóstico** (“Refresh diagnostics”).
Requires Android 11; older versions retain the same protection scope without this query.

The record may belong to a previous version or the update just installed. A stop
request does not identify who ordered it; a timestamp before the failure does not
explain that failure. Missing records or query errors leave the cause unconfirmed.
This query also cannot identify a process that is still frozen.

If a failure occurs, check the Accessibility switch before opening NoScroll to read
the reason: opening it could resume a suspended process. The panel requests no new
permissions and stores no history or content from other apps.

## What each option changes

| Option shown in the app | Behavior |
| --- | --- |
| Bloquear Instagram Reels — Block Instagram Reels | Enables Reels recognition and exit, plus overlays when hiding is enabled. |
| Bloquear Explorar y búsqueda de Instagram — Block Instagram Explore and search | Enables recognition and exit for Explore/search, plus the tab overlay when identified. |
| Bloquear YouTube Shorts — Block YouTube Shorts | Enables Shorts recognition and exit, plus overlays when hiding is enabled. |
| Ocultar accesos y contenido — Hide entry points and content | Controls visual and touch-blocking overlays for selected sections. Turning this off does not disable automatic exit from those sections. |

All four options are initially enabled on a fresh installation. Turning off every
blocking option prevents reader sessions even if the service remains connected.
The app neither changes overall volume nor modifies original posts.

## What to expect during use

The app waits for Android events. When entering a selected app, it attempts to
recognize controls. Tab overlays intercept touches within their regions; identified
cards are covered at their current coordinates. A confirmed player may have a shield
with a **Volver** (“Back”) button.

The engine also requests Back automatically when it confirms a blocked surface. If
exit failed, the button allows another attempt with the same safety checks. It is
not a button for closing Instagram altogether.

Hiding does not remove internal Instagram or YouTube controls. Content may appear
before detection arrives, and an unknown variant may remain visible. Users may disable
individual blocking options or the service whenever they choose.

## Interpreting a problem

| What you see | What to check |
| --- | --- |
| Permission enabled, service disconnected | Android retains the setting, but the service is not bound. Toggling it can request a new connection. |
| Monitoring active, but a section remains accessible | The structure may have changed. Identifying whether navigation, player or cards are affected helps locate the missing rule. |
| Limited protection | A read is incomplete, geometry is ambiguous or an overlay failed. Protection is not confirmed. |
| Overlay covering the wrong control | Temporarily disable that blocking option or Accessibility to regain access, then describe the case without personal captures. |
| Stopped working after locking the screen or closing apps | The system may have suspended or terminated the process; do not assume a USB cable is required. |

A useful issue report includes NoScroll version, Android/manufacturer, target-app
version, affected component and reproducible steps using invented data. Chats,
profiles, notifications and raw phone logs are unnecessary.

## Pausing, updating and removing

Pause an individual section through its option. To stop everything, turn off the three
blocking options or disable the service in Accessibility. Remove NoScroll through
Android's uninstall settings; no content needs to be deleted within the other apps.

An APK signed with another key may require a separate installation; do not assume it
will replace an earlier version. Signing and official artifacts must be documented
when preparing public distribution.
