# Internal operation and energy use

[Español](../FUNCIONAMIENTO.md) | [English](ARCHITECTURE.md)

## Activation and states

Android delivers window-change events to the Accessibility service. Outside selected
Instagram and YouTube apps, or while the screen is off or locked, the engine stops
periodic queries and removes overlays. The service remains bound to receive future
system events.

The engine distinguishes disconnected, idle, entry pending, active session and
degraded protection. If a confirmed entry does not yet provide an accessible root,
it allows bounded retries at 100, 250 and 500 ms. Leaving the window or locking the
screen cancels them.

## Reading and scheduling

A worker queries control identifiers, selection, visibility and geometry. Labels are
queried only within bounded navigation or player controls and reduced to categories.
No general copy of screen text is constructed.

Session events are coalesced over 120 ms. A backup structural check is scheduled
600 ms after the preceding operation finishes, only during an active session.
Reader budgets bound queries and time. A system call already in progress may finish
after session cancellation, but its result is discarded if it is stale.

## Overlays and exit

Navigation, player and cards have independent states. The app uses bounded
`TYPE_ACCESSIBILITY_OVERLAY` windows with `FLAG_NOT_FOCUSABLE` and
`FLAG_NOT_TOUCH_MODAL`. Each window intercepts touches inside its own region while
leaving focus in the target app. Coordinates are screen-relative and updated from
identified controls.

The session retains app, window, orientation and generation. A late result cannot
apply or remove overlays belonging to a later session. Cards are invalidated when
they may have moved. Ambiguous regions are removed; unconfirmed coordinates are not
retained over other controls. Placement is reactive and requires geometry checks
after movement or window changes.

When a player or Explore is recognized, the service checks the surface again before
requesting Back. There are at most three attempts, with a delay between actions.
Android accepting an action is distinct from a subsequently verified exit.

## Energy and system limitations

The engine does not add usage access, an additional foreground service, alarms or
wake locks to keep itself awake. The worker waits for events outside sessions.
Remaining bound to Accessibility does not mean continuously reading screens or
literally consuming zero energy.

Energy use must be measured under equivalent conditions. Recommended battery mode
and autostart controls belong to the system or manufacturer. If firmware freezes
or stops the process, its suspended code cannot recover itself. The app must show
its limitations without treating permission alone as confirmed protection.

## Complete session sequence

1. Android connects the service. While idle, it subscribes only to window changes.
2. A notification triggers a metadata query for the focused window. Screen state,
   lock state and preferences are checked before starting a session.
3. If the root belongs to a selected app, the engine stores package and window,
   invalidates earlier work and enables session content events.
4. `StructuralReader` adapts the root and `TargetedReader` searches known surfaces.
5. The result is applied on the main thread only if it still belongs to the session.
6. A confirmed blocked surface starts Back revalidation. The next read must check
   the exit; Android's response alone does not establish it.
7. Leaving, pausing blocking options or turning off/locking the screen cancels the
   loop and retries, invalidates results and removes overlays.

Notifications from other apps are necessary to recognize an exit. The app queries
their window metadata without starting a structural traversal of their content.

## What the reader recognizes

| Surface | Signals used |
| --- | --- |
| Instagram navigation bar | Home, Reels and search IDs; small bottom cells and consistent bar geometry. Home is a reference and is not covered. |
| YouTube navigation bar | `pivot_bar` container; bounded cells and a classified Shorts label, with bounded depth. |
| Reels player | A sufficiently large dedicated container, a context component and at least two associated control groups. |
| Explore | Selected search tab, main pager and an actionable search control inside it. |
| Shorts player | Three specific containers with matching geometry, or a large dedicated container with sufficient controls/context. Label fallback visits only small, bounded controls. |
| Cards/shelves | Dedicated Reels/Shorts shelf IDs and compatible geometry; post wording does not drive the decision. |

These rules are code heuristics, not structures guaranteed by the other apps. Up to
180 operations are queried with a 450 ms budget and at most 16 matches per search.
This is not a hard deadline: an Android call already in progress may take longer
before the reader can check cancellation or its budget.

YouTube navigation may contain up to two intermediate groups before its cells.
The reader traverses those groups only within `pivot_bar` and queries labels only
in tab-sized cells. A small isolated label does not authorize covering an entire
tab, and two different Shorts regions are ambiguous.

The structural Shorts variant queries `reel_watch_fragment_root`,
`reel_watch_player` and `reel_recycler` from the root. Queries within a node may
return no descendants. The video and recycler must have the same large rectangle,
contained in the fragment, with valid package, window and visibility. This path
reads no labels; one ID, different geometry, different windows or a small shelf
cannot confirm a player.

## Absence, uncertainty and retention

A verified read may report that no known structure was found. This does not mean it
recognizes every variant of that Instagram or YouTube version. An unverified read
confirms neither presence nor exit.

Navigation remembers a missing tab for at most three observations when the same
window, anchor and bar geometry are reconfirmed. A fourth absence, a conflicting
cell or a scope change removes that region. A player may retain its shield if its
container keeps the same surface kind and coordinates; retention alone never
authorizes Back. Cards do not have this memory.

An isolated card error does not invalidate navigation. An inaccessible root during
a service inspection does publish failure and remove all session overlays. This
path remains a possible cause of discontinuity; the refactor does not demonstrate
that flickering has been resolved.

## Automatic exit and verification

There are up to three attempts per surface and a 1,200 ms cooldown preserved when
switching apps. The structure is read again before acting. On the main thread,
the window, interaction revision and a maximum validation age of 500 ms are checked.
Exit verification is requested after 200 ms.

`BACK_REQUESTED` means Android accepted the request. `EXIT_VERIFIED` appears only
when a later verified read no longer finds a blocked surface. Acceptance, a visible
overlay and enabled permission must not be treated as equivalent proof of success.

## State, screen and persistence

`ServiceHealth` communicates the latest state within the process. It is neither
persistent history nor external evidence that a suspended process is still acting.
Timestamps use the current boot's monotonic clock.

The activity observes this state while visible. Its one-second clock displays the
age of a check without reading the apps. An active state with a valid check older
than six seconds is shown as limited protection. Hiding the activity removes its
observers and clock.

The activity also queries its own package's latest exit through `ProcessExitReader`
on Android 11 or later. This is a one-off operation on returning to the screen or
pressing refresh, using a temporary worker shut down in `onStop`. Only category and
timestamp reach the UI; they are not saved and permissions are not restored. This
does not explain a still-frozen process or change the protection loop.

Only four preferences are saved. A compatible update preserves their keys. Classes,
threads and extension points are explained in [DEVELOPMENT.md](DEVELOPMENT.md).
