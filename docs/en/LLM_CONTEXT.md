# Context for a coding assistant

[Español](../CONTEXTO_LLM.md) | [English](LLM_CONTEXT.md)

This document supports work without access to earlier conversations. Working rules
are in [AGENTS.en.md](../../AGENTS.en.md); details for people are in
[DEVELOPMENT.md](DEVELOPMENT.md). Read them before proposing another architecture.

Maintain comments and guides in Spanish and English. English versions are located
in `README.en.md`, `AGENTS.en.md` and `docs/en/`; translated comments are marked `EN:`.

## Product and scope

NoScroll is a local Android app that covers identified controls and content for
Instagram Reels, Explore/search and YouTube Shorts. It may request Back after
confirming a blocked surface. It must preserve the rest of the official apps,
including ordinary videos. It neither modifies their APKs nor uses their APIs,
credentials or SDKs.

No Internet, server, telemetry, app accounts, ads, root, VPN, usage access,
MediaProjection, additional foreground service or wake lock. The mechanism uses
Accessibility with `isAccessibilityTool=false` and `TYPE_ACCESSIBILITY_OVERLAY`.
The user enables permission in Android.

## Where to make changes

| Task | Entry point |
| --- | --- |
| Startup, exit, events or stale results | `NoScrollAccessibilityService` |
| Window/root selection | `ForegroundWindowReader` |
| Compatibility with an Instagram/YouTube structure | `TargetedReader` |
| Android data boundary | `StructuralReader`, `StructuralNode`, `ControlLabels` |
| Persistent overlays or touch regions | `ProtectionPresenter`, layer states, `ContentCover`, `OverlayRegions` |
| Entry retries | `EntryRetry`, `EntryRetryScheduler` |
| Coalescing and backup checks | `InspectionLoop` |
| Back retries | `BlockAttempts`, `BlockCooldown`, `ActionTicket`, `requestBack` |
| User-visible status | `ServiceHealth`, `NoScrollScreen`, `MainActivity` |
| Own-process exit reason | `diagnostics/ProcessExitReader`, `MainActivity`, `NoScrollScreen` |
| Preferences | `BlockPreferences` and `BlockingOptions` |

Production Kotlin files are under `app/src/main/java/com/tomas/noscroll/`. Shared
models are in `detector/ProtectionModels.kt`. The rest of the previous `detector`
package was moved to `src/test/.../detector/legacy/`: it is not the active engine.

## Engine contracts

- Main thread: events, overlay windows, publication and final Back validation.
- `NoScrollReader`: structural reads, sessions, retries and Back tracking.
- A bound, idle service is not an active periodic reader.
- Outside enabled apps or while the screen is locked/off, stop the loop and entry.
- A single pending read; events coalesced over 120 ms; a 600 ms backup after each
  inspection. Events may bring a read forward, never postpone the backup.
- Entry without a root: deadlines at 100, 250 and 500 ms from the initial candidate.
  Repeated events do not reset the budget.
- Reading: at most 180 queries, a 450 ms budget and up to 16 matches per ID. These
  are not hard timeouts for a framework call already in progress.
- Back: up to three attempts, 1,200 ms spacing, verification requested after 200 ms,
  and a maximum age of 500 ms for the prepared validation. The manual button allows
  retrying without bypassing the cooldown or structural checks.
- `EntryRetry` calculates absolute deadlines from the initial entry; its index consumes
  each deadline even when the callback arrives late. Do not turn them into cumulative
  waits.
- Switching surfaces in `BlockAttempts` or enabling manual retry does not reset
  `BlockCooldown`. Preserve this spacing when reorganizing state.
- Validate package, window and `generation` before applying results. Actions must also
  check `interactionRevision` and ownership through `sessionRevision`.
- Release nodes in `finally`. The root is borrowed; search results and children are
  temporary.

`verified=true` means a query finished and could decide presence or absence according
to known structures. It does not mean every possible variant is recognized.
`kind=null` with a verified read may confirm exit from a surface. An action accepted
by Android produces only `BACK_REQUESTED`; exit requires a later observation
(`EXIT_VERIFIED`).

Navigation, player and cards have independent lifecycles. Scrolling invalidates cards,
but does not by itself remove the other layers. Navigation may remember a missing
cell for three observations with the same anchor and geometry; the fourth removes
it. A player may retain its shield with an identical container, but that does not
authorize Back. A failed root or an unrelated window may remove all overlays.

## Data and configuration

`ProtectionObservation` carries package/window, geometry, categories, capabilities,
reasons, counters and duration. Do not add nodes, text, descriptions or captures.
`controlToken()` is called only on bounded controls. Android may include transient
text in its objects: do not promise the absolute absence of personal data.

Preference file: `blocking`; keys: `instagram_reels`, `instagram_explore`,
`youtube_shorts`, `hide_content`; all default to `true`. Do not rename them without
a migration. Turning `hide_content` off removes overlays, but does not disable
section-exit rules.

`ServiceLogger` history is DEBUG-only, bounded to 40 entries and free of screen
content. The service's `dump()` retains metadata in release builds: do not claim all
diagnostics are disabled in production.

## Tools available in a normal checkout

```bash
git status --short --branch
git diff --stat
rg --files app/src/main docs
rg -n 'requestBack|generation|stopSession' app/src/main/java
./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon
```

ADB is not needed to read or refactor the code. Do not assume a phone, network,
credentials, emulator, dependency cache or publication permission is available.
Use SDK 36; tool versions are pinned by the wrapper/build configuration. Inspect
the build before suggesting upgrades.

## What remains unproven or unresolved

For permission disabling and connection loss, read
[ACCESSIBILITY.md](ACCESSIBILITY.md). Distinguish force stops, crashes and freezing.
Beta 1.3.1-beta.3 queries the category and timestamp of its own package's latest exit
on returning to the activity or following a manual action, without persisting them.
There is no periodic polling or reading of descriptions or traces. `onStop` cancels
pending work and its revision discards late results. Do not attribute an incident
to the manufacturer without evidence or mistake this diagnostic for permission recovery.

The rewrite improves organization and explanation. It does not establish stability
on physical devices, autonomous HyperOS reconnection in recommended battery mode or
a specific energy cost. A frozen process cannot execute its own recovery. Protection
is reactive and may expose an initial frame.

Prominent in-app consent, an integrated policy, reduced release diagnostics, a full
dependency audit and analysis of ad interference and distribution terms remain
pending. Do not turn these limitations into supposedly implemented features or legal
approvals.

## Delivering a change

Explain the problem, the files addressing it and any behavior changes. State what
was actually compiled and tested. Update affected guides, preserve other work and
do not publish automatically. Do not request personal screens or logs to complete
a maintenance report.
