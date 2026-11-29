# Accessibility: disabling and connection loss

[Español](../ACCESIBILIDAD.md) | [English](ACCESSIBILITY.md)

Code and public-source review: November 28, 2026, based on 1.3.1.
Describes system mechanisms and the diagnostic added since 1.3.1-beta.2,
also present in beta.3. Contains no device logs and establishes no single cause
for particular incidents. Authorized physical checks are documented outside the
repository; they do not prove immunity to Accessibility disabling.

## Distinguish the symptom

| What happens | What can be concluded |
| --- | --- |
| “Usar NoScroll” (“Use NoScroll”) is off in Android | Authorization was disabled; this is more than a detector failure. |
| It remains on, but the service does not connect | Configuration and execution differ. Investigate the connection and process. |
| The service connects, but a section remains visible | Investigate reading, recognition and overlays. |
| A “not working properly” message appears | The warning alone neither identifies the cause nor proves the switch is off. |

## Confirmed Android mechanisms

A **force stop** can disable Accessibility: in the reviewed AOSP source,
`onPackagesForceStoppedLocked` removes the package's services from the enabled
list and persists the change. This offers a possible explanation for an off switch.
It does not prove that a particular cleaner performs that operation or that every
dismissal from Recents is a force stop.
[Android source](https://android.googlesource.com/platform/frameworks/base/%2B/master/services/accessibility/java/com/android/server/accessibility/AccessibilityManagerService.java).

Connection death follows another path: `binderDied()` marks the service as crashed
and clears its connection; this callback does not itself remove authorization.
[AOSP service connection](https://android.googlesource.com/platform/frameworks/base/%2B/master/services/accessibility/java/com/android/server/accessibility/AccessibilityServiceConnection.java).

The freezer suspends threads without necessarily terminating the process. A
watchdog within that process cannot run while frozen either. That alone does not
prove that the switch was turned off.
[Android freezer](https://source.android.com/docs/core/perf/cached-apps-freezer).

These mechanisms come from the reviewed public Android source, not from inspecting
each manufacturer's particular firmware.

## Findings from reviewing NoScroll

- There are no calls to `disableSelf()`, writes to
  `ENABLED_ACCESSIBILITY_SERVICES`, or code disabling the service component.
  `MainActivity.refreshAccessibilityState()` only reads the setting.
- The manifest retains `BIND_ACCESSIBILITY_SERVICE`, the required intent filter
  and metadata. The beta keeps the package and service class.
- `stopSession()` cancels reads and overlays when leaving an app or locking the
  screen; it does not disable the service. `onInterrupt()` attempts session resolution again.
- `ServiceHealth` lives only in memory. Since beta.2, the activity queries Android
  for the latest available exit reason. `ServiceLogger` retains no history in the beta
  because debugging is disabled; `dump()` still contains operational metadata.
- The activity, reader and service share one process. An unhandled NoScroll failure
  can affect all of them. Static review does not establish that one occurred.
- Catching read and overlay errors does not establish that every startup and
  callback path is free from failures.

Entry points: `NoScrollAccessibilityService.kt`, `ServiceHealth.kt`,
`ForegroundWindowReader.kt`, `OverlayScope.kt` and `ui/MainActivity.kt`, under
`app/src/main/java/com/tomas/noscroll/`. The diagnostic lives in
`diagnostics/ProcessExitReader.kt`; it neither changes the blocking engine nor restores permissions.

## HyperOS and manual installation

Xiaomi documents **Background autostart** as a separate setting. It may be relevant
to startup; it neither guarantees Accessibility remains enabled nor identifies
what disabled it.
[Xiaomi support](https://www.mi.com/global/support/faq/details/KA-497677/).

Android can restrict sensitive settings for apps installed through an APK. Check
this if enabling Accessibility is blocked; it is insufficient to explain an app
working and subsequently being disabled during use.
[Restricted settings](https://support.google.com/android/answer/12623953?hl=en).

Recommended battery mode remains a requirement. “No restrictions” is not a
demonstrated fix. There is insufficient evidence to attribute this incident to
Instagram, the development signature or a specific HyperOS component.

## Diagnostic implemented since beta.2

1. When returning to NoScroll's screen or pressing **Actualizar diagnóstico**
   (“Refresh diagnostics”), one exit for **its own package** is queried through
   `getHistoricalProcessExitReasons`, available since Android 11. A bounded query
   without permanent polling or access to other apps.
   [ActivityManager API](https://developer.android.com/reference/android/app/ActivityManager#getHistoricalProcessExitReasons(java.lang.String,%20int,%20int)).
2. Only the latest exit's reason and time are displayed: exception, ANR, low memory,
   update or another available category. `REASON_USER_REQUESTED` does not identify
   the actor and, before Android 14, could also represent an update. It cannot
   explain a process that is still frozen.
   [ApplicationExitInfo](https://developer.android.com/reference/android/app/ApplicationExitInfo).
3. Authorization and connection are reported separately. Missing records are
   reported as unavailable history; query errors report an unknown cause. No
   free-form descriptions, traces, screens or other apps' logs are read, and no history is created.
4. A temporary worker queries off the UI thread. `onStop` cancels pending work and
   a revision discards late results. There is no polling.

The next fix depends on confirming the cause. Fix the path if NoScroll fails; if
the manufacturer terminates it, document compatibility by model and firmware,
keeping the required battery mode without promising immunity.

Android manages binding and requires explicit user activation; opening the
activity or calling `startService()` does not replace that authorization.
[Lifecycle](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService).
NoScroll also lacks `WRITE_SECURE_SETTINGS`, which Android does not intend for
ordinary apps. Modifying protected settings to restore permission is not proposed.
[System permission](https://developer.android.com/reference/android/Manifest.permission#WRITE_SECURE_SETTINGS).

## Minimum information for an issue report

NoScroll version, model, Android/HyperOS version, whether the switch is on or off,
any warning, and timing relative to installation, reboot, cleaning, dismissal or
locking. Written descriptions are sufficient; profiles, chats, notifications,
personal screenshots and raw dumps are unnecessary.

**The investigation identifies possible mechanisms and beta.2 adds diagnostics.
This establishes neither a fix nor a single cause of the problem.**
