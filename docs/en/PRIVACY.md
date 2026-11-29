# Permissions, privacy and diagnostics

[Español](../PRIVACIDAD.md) | [English](PRIVACY.md)

## App access

NoScroll requires the user to enable Accessibility to receive window events, recognize
controls and show overlays. It does not request Internet, usage access, contacts,
messages, notifications, camera, microphone, storage, VPN, root or
`SYSTEM_ALERT_WINDOW` access.

Accessibility permission is broad. Android may include text and description fields
in system objects even when the code does not query them. NoScroll limits its own
queries to identifiers, structure and geometry; necessary labels are reduced to
categories within bounded controls. This minimizes the data used, but does not
guarantee the absolute absence of transient text in memory.

Only configuration preferences are persisted. In debug builds, the app's diagnostics
contain states, counters, timestamps, error codes and structural signals. They stay
in memory and `logcat`; the engine does not export them to files automatically.
They must not contain account names, posts, conversations, full descriptions,
screenshots or screen trees.

## What Android enables

| Declaration | Purpose |
| --- | --- |
| `BIND_ACCESSIBILITY_SERVICE` on the service | Restricts binding to Android. It is not authorization from Meta or YouTube. |
| `canRetrieveWindowContent` | Allows obtaining Accessibility nodes to recognize controls. This is a broad capability. |
| `flagReportViewIds` | Requests controls' resource identifiers. |
| `flagRetrieveInteractiveWindows` | Allows querying interactive windows and identifying the focused app. |
| Window events | Detect entry and exit, including notifications from other apps. |
| Additional events during a session | Update controls after content changes, scrolling, selection or clicks. |
| Visibility of `com.miui.securitycenter` | Allows checking whether HyperOS autostart settings can be opened; it does not grant access to their data. |

Overlays use the Accessibility service's own permission without requesting
`SYSTEM_ALERT_WINDOW`. The app does not receive a specific permission to read
notifications or conversations. Accessibility can still expose screen content:
privacy also depends on the reader's boundaries and not expanding them into personal
content.

## What leaves the reader and what is stored

Observations contain application and window identifiers, rectangles, verification
states, categories, technical reasons, query counts and durations. They contain
neither nodes nor original labels. Permitted labels are bounded and immediately
converted to categories such as Shorts, Like or Share.

NoScroll's persistence is limited to preferences. The manifest disables data backup.
The app does not transmit observations to a server or include automatic diagnostic
export.

## DEBUG and release differences

Since beta 1.3.1-beta.2, the screen queries its own package's latest exit reason
through `ApplicationExitInfo` on Android 11 or later. It reads only category and
timestamp. Queries run off the UI thread when returning to the screen or pressing
**Actualizar diagnóstico** (“Refresh diagnostics”); there is no periodic polling.
When the activity is hidden, pending work is cancelled and late results are discarded.

This panel is also available without DEBUG. Android owns the record; NoScroll does
not persist, export or transmit it. This diagnostic reads no free-form descriptions,
traces, other apps' logs or screen content. It adds no permissions.

`ServiceLogger` operates only in DEBUG: it retains up to 40 entries in memory and
writes the app's metadata to `logcat`, with repeated-message throttling. The on-demand
navigation diagnostic is also gated by DEBUG.

The service's `dump()` method **still includes operational metadata in release
builds**, such as target window, counters, state and timestamps. These are not feed
texts, but may reveal use of selected apps. Reducing this output remains pending;
do not claim that all diagnostics disappear in production. An external tool can save
what it queries; that does not authorize adding it to the repository.

Prominent consent and an in-app policy also remain pending. This document describes
the current code; it does not establish store approval or complete legal compliance.

## Repository contents

The repository contains code, app resources, synthetic scenarios and documentation
of operation and usage. Do not add screenshots, recordings, screen dumps, raw ADB
output, personal session logs or phone-derived samples, even if described as
anonymized. Do not add such data to Git history either.

Generated build files can be regenerated. Git exclusions help prevent accidental
inclusion, but do not replace content review.

## Separate technical materials

Builds and necessary auxiliary materials are kept outside the project in a separate
laboratory folder. Retain only synthetic data or technical summaries without personal
data. Archiving personal captures is not a substitute for deleting them.

Checks on a personal phone must stay within the authorized scope. Personal profiles,
conversations and notifications are out of scope. A cleanup task or installation
authorization does not authorize additional functional tests.
