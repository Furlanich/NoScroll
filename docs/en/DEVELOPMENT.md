# Development guide

[Español](../DESARROLLO.md) | [English](DEVELOPMENT.md)

## Maintaining both languages

Keep the Spanish comment and its English translation in the same KDoc block or beside
the line comment, marked `EN:`. Update both when changing logic. Spanish guides have
equivalents in `docs/en/`; `README` and `AGENTS` have `.en.md` versions at the root.
Keep content and links synchronized.

## Each component's responsibility

NoScroll covers identified Reels, Explore and Shorts entry points and content, and
requests Back to leave a blocked surface. The current engine queries known structures
through Accessibility. It does not interpret a complete screen dump.

An intervention follows this path:

```text
Android event
  → NoScrollAccessibilityService: resolve session and validity
  → ForegroundWindowReader: obtain the focused window's root
  → StructuralReader: adapt Android nodes
  → TargetedReader: identify navigation, player and cards
  → ProtectionObservation: return metadata only
  → ProtectionPresenter / ContentCover: update overlays on the main thread
  → requestBack: revalidate and request Back when appropriate
  → next read: verify the exit
```

## Code map

Paths in this table are relative to `app/src/main/java/com/tomas/noscroll/`.

| File or group | Responsibility | Must not do |
| --- | --- | --- |
| `accessibility/NoScrollAccessibilityService.kt` | Lifecycle, session, coordination, action validation and diagnostics | Build general text trees |
| `accessibility/ForegroundWindowReader.kt` | Select the focused window and obtain its root | Decide whether content is Reels or Shorts |
| `accessibility/StructuralReader.kt` | Adapt `AccessibilityNodeInfo` to `StructuralNode` | Retain nodes after reading |
| `accessibility/TargetedReader.kt` | Specific queries, rules and read budgets | Manage views or execute Back |
| `accessibility/StructuralObservation.kt` | Input contracts and immutable results | Store text or Android references |
| `accessibility/ProtectionPresenter.kt` | Overlay states and publication of the visible result | Query other apps' content |
| `accessibility/ContentCover.kt` | Create, move and remove Accessibility windows | Choose content to block |
| `accessibility/OverlayScope.kt` | Validate and reconcile regions by layer and window | Accept regions outside observed bounds |
| `accessibility/NavigationCoverState.kt`, `PlayerCoverState.kt` | Bounded retention of confirmed positions | Authorize Back from a remembered position |
| `accessibility/InspectionLoop.kt` | A single pending read and its backup check | Remain active without a session |
| `accessibility/EntryRetry*.kt` | Retry entries whose root is not yet available | Extend deadlines indefinitely |
| `accessibility/BlockAttempts.kt`, `BlockCooldown.kt`, `ActionTicket.kt` | Action limits, spacing and ownership | Treat an accepted action as a verified exit |
| `accessibility/ServiceHealth.kt` | Latest state and in-memory observers | Persist usage history |
| `detector/ProtectionModels.kt` | Geometry and blocking selection | Access the system |
| `preferences/BlockPreferences.kt` | Persistent preferences and notifications | Perform detection |
| `ui/MainActivity.kt` | Lifecycle, preferences and opening settings | Read Instagram or YouTube |
| `ui/NoScrollScreen.kt` | Screen composition and status text | Save configuration directly |
| `debug/ServiceLogger.kt` | Bounded DEBUG diagnostics for states and counters | Log screen text |
| `diagnostics/ProcessExitReader.kt` | Category and timestamp of its own package's latest exit | Read traces or other packages, poll or persist history |

## Two threads with specific responsibilities

The main thread receives Android callbacks, updates overlays and executes the global
Back action. `NoScrollReader`, a `HandlerThread`, performs structural queries,
retries and action tracking.

The service does not maintain a second periodic reader on the main thread. The final
window check before Back does run there; it obtains root metadata without traversing
content. The DEBUG navigation diagnostic is also a separate on-demand path outside
the usual loop.

Three revisions prevent actions based on stale information:

- `generation`: invalidates a read result after relevant changes.
- `interactionRevision`: invalidates an action prepared before an interaction.
- `sessionRevision`: distinguishes sessions even if Android reuses the same package
  and window number after leaving and returning.

`@Volatile` makes some values visible across threads, but does not make compound
operations atomic. Do not move mutations between threads without checking ownership.
Overlay states belong to the main thread; attempts belong to the reader.

## Reading the small state algorithms

| Class | Retained state | Important decision |
| --- | --- | --- |
| `EntryRetry` | Candidate, starting timestamp and next deadline index | Deadlines are measured from the original entry. Repeating the same candidate does not renew attempts. |
| `InspectionLoop` | Running state, revision and next scheduled execution | Keeps the earliest appointment. An old inspection does not reschedule a new session. |
| `BlockCooldown` | Last attempt timestamp | Receives monotonic timestamps from its caller; does not query the wall clock. |
| `BlockAttempts` | Surface, attempts and pending exit | Switching surfaces resets the counter while preserving temporal spacing. Manual retry also preserves it. |
| `PlayerCoverState` | Confirmed scope, kind and rectangle | An incomplete read retains the shield only if those values still match. Retention does not authorize Back. |

In `OverlayRegions`, an unchanged region keeps its window. If only the rectangle
changes, that window is moved; a complete scope change discards all previous windows.
Keeping these cases separate makes resource creation, reuse and release reviewable.

## Node ownership and data

Whoever obtains a root from `ForegroundWindowReader.read()` must release it in
`finally`. `TargetedReader` releases search results and child nodes it queries, but
does not release the root borrowed from its caller. `AccessibilityNodes.release()`
centralizes the recycling difference before Android 13.

The service does not enqueue an `AccessibilityEvent` for later use: it copies package
and window number. Likewise, the reader returns rectangles, categories, states and
counters; it returns neither Accessibility objects nor unclassified labels.

`StructuralNode` exposes no general `text` or `contentDescription` properties. It
only allows `controlToken()`, used under bounded controls. This limits what the
reader can request; it does not prevent Android from including transient text in
its own objects. See [privacy](PRIVACY.md).

## Changing a compatibility rule

1. Identify the failing surface: navigation, player or card. A visible bar does not
   prove that the player is recognized, or vice versa.
2. Locate the rule in `TargetedReader`. Instagram and YouTube navigation have separate
   methods; player and shelf IDs are listed at the end.
3. Describe the structure with invented data using `StructuralNode`, if writing
   tests is authorized. Do not use dumps of real accounts.
4. Preserve package, window, visibility and geometry checks. A new ID alone does not
   justify removing other conditions or blocking all videos.
5. If a label is needed, first restrict which control can be queried, then immediately
   convert it to a `ControlToken` in the adapter.
6. Update documented behavior and distinguish an implemented rule from compatibility
   verified on a physical device.

Geometric thresholds are heuristics: a bar in the bottom 30%, small cells, large
containers and multiple associated controls. They are neither a Meta/YouTube contract
nor a guarantee against changes in those apps' interfaces.

## Changing preferences or the UI

Persistent keys are in `BlockPreferences`: `instagram_reels`, `instagram_explore`,
`youtube_shorts` and `hide_content`, in the `blocking` file. All default to `true`.
Renaming them without a migration loses existing installations' configuration.

`BlockingOptions` groups values presented by Compose. `NoScrollScreen` emits intents
through callbacks; `MainActivity` writes only changed keys. On returning from settings,
the activity reloads preferences and checks permission. The service connection is
reported separately through `ServiceHealth`.

The activity's one-second clock only updates state age while the NoScroll screen is
visible and should display it. It does not query target apps. `onStop` removes
observers and cancels that clock.

## Previous code and retained tests

`app/src/test/java/com/tomas/noscroll/detector/legacy/` contains the previous engine
based on `TreeSnapshot`, scoring and `HidingPlanner`. It remains a reference beside
its synthetic tests; **it is neither compiled into the APK nor called by the current
service**. Its results do not automatically validate `TargetedReader`.

The cases in `accessibility/` cover current engine components: scheduling, entry,
geometry, reading and cancellation. These are synthetic scenarios. YouTube rules include intermediate bar groups
and containers with matching geometry, with negative cases for privacy, size and
window identity. Adding or running tests requires task authorization.

## Environment setup and compilation

The wrapper uses Gradle 8.13, Android Gradle Plugin 8.13.2 and Kotlin 2.2.21. SDK 36
and a compatible JDK are required; the reference environment uses JDK 21. App bytecode
targets Java 17. The minimum Android version is API 26.

With dependencies already downloaded, run from the repository root:

```bash
./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon
```

Select a compatible JDK through `JAVA_HOME` if the system defaults to another version;
there is no need to change the global Java installation. This command compiles Kotlin
without running tests or installing anything. To generate a debug APK,
`./gradlew assembleDebug` writes `app/build/outputs/apk/debug/app-debug.apk`. Local SDK
configuration belongs in `local.properties`, which is excluded from Git. A successful
build does not demonstrate working overlays on a particular Instagram or HyperOS
version.

## Responsible diagnostics and publication

`diagnostics/ProcessExitReader` queries one exit for its own package through
`ActivityManager`. `MainActivity` runs it off the UI thread and discards the result
if the revision changed or visibility ended. The executor shuts down in `onStop`;
it is not part of monitoring and adds no periodic work. Only category and timestamp
are exposed, including beta/release. Do not read `description`, traces or other packages.

`ServiceLogger` only produces history and `logcat` entries in DEBUG. The service's
`dump()` still exposes operational metadata in release builds; reducing it remains
pending. Do not copy raw output into the repository or turn it into manuals. Report
issues through versions, affected component, state and steps using synthetic content.

Before distribution, outstanding work includes dependency-license review, in-app
consent, production diagnostic handling, possible effects on ads and each channel's
policies. GPLv3 does not replace that review.
