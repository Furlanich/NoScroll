# Rewrite stages

[Español](../REESCRITURA.md) | [English](REWRITE.md)

## Goal and criteria

Make NoScroll understandable, reviewable and modifiable without knowing how it was
originally created. Prioritize clear names, bounded responsibilities and comments
that explain decisions.

This first pass reorganizes the existing codebase. It adds no blocking rules,
permissions, dependencies or compatibility promises. Stages can be reviewed separately,
although they were delivered together in the working tree.

## Status of the four stages

All four stages below have a completed first implementation. Resuming the rewrite
means reviewing and clarifying that foundation rather than starting from scratch.
Functional validation on devices remains a separate task.

## Stage 1 — Service responsibilities

- Extract window selection into `ForegroundWindowReader`.
- Extract overlays and displayed state into `ProtectionPresenter`.
- Name timing constants and clarify session, read and interaction revisions.
- Rename the former `AccessibilityTreeReader` helper to `AccessibilityNodes`:
  it only releases resources; it does not read trees.
- Rename the logger to `ServiceLogger` and remove its previous-engine decision
  entry point, which had no production callers.

## Stage 2 — Reading and previous code

- Separate Instagram and YouTube navigation within the targeted reader.
- Explain budgets, bounded searches, ambiguity handling and resource release.
- Keep geometry and blocking selection in `ProtectionModels`.
- Remove the previous scoring engine from the APK. Preserve it in test sources
  beside existing synthetic scenarios, clearly marked as a reference implementation.

## Stage 3 — Screen and preferences

- Extract Compose into `NoScrollScreen`, with supplied state and change callbacks.
- Group the visible selection in `BlockingOptions`.
- Keep lifecycle, preference writes and settings entry points in the activity.
- Explain why the screen's clock is not an Instagram/YouTube monitor.
- Preserve keys, initial values, text and option behavior.

## Stage 4 — Two documentation paths

- People: usage, architecture, privacy and development guides.
- Assistants: `AGENTS.en.md` and `LLM_CONTEXT.md`, with a map, tools and boundaries.
- Code comments where resource ownership, concurrency, heuristics and actions matter;
  avoid merely restating every assignment in natural language.

## Checks and subsequent changes

### Second readability review

Names and transitions were clarified in `EntryRetry`, `InspectionLoop`,
`BlockCooldown`, `BlockAttempts` and `PlayerCoverState`. Comments explain absolute
deadlines, preserved action spacing and shield-retention conditions. Compressed
instructions for creating, moving and removing windows in `ContentCover` and
`OverlayRegions` were also expanded.

This review preserves timing, limits, retention conditions and the interfaces used
by the service. It introduces no new detection rules.

### Scope of verification

Kotlin compilation for debug and release completed successfully with JDK 21. Diff
review found no whitespace errors. This summary contains no raw output or device
information. Compilation does not establish behavior on a phone. No tests were added
or executed, and the app was not installed as part of this work.

Outstanding functional defects and privacy/distribution requirements are described
in the guides. Address them as separate tasks with identifiable behavior changes.
Do not present code reorganization as a demonstrated solution to process suspension
or overlay flickering.
