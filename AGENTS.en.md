# Working on NoScroll

[Español](AGENTS.md) | [English](AGENTS.en.md)

## Before editing

1. Read `README.en.md`, `docs/en/LLM_CONTEXT.md` and the files relevant to the task.
2. For architecture decisions, consult `docs/en/DEVELOPMENT.md` and
   `docs/en/ARCHITECTURE.md`. The usage guide is `docs/en/USAGE.md`.
3. Inspect `git status --short --branch` and the existing diff. Preserve other work.
4. If code contradicts an explanation, investigate and correct the documentation.
   Do not assume that a claim in a chat or report demonstrates working behavior.

## Product rules

- Use the official apps. Do not modify their APKs or introduce private APIs,
  credentials, code injection or mechanisms to bypass system controls.
- Only selected apps may have periodic structural queries. Stop the loop and entry
  retries when leaving them or locking the screen.
- Preserve package, window, generation and interaction checks before applying results
  or executing Back. Preserve the attempt limit.
- Navigation, player and card layers are independent. Do not replace them with a
  transparent touch surface covering the entire screen.
- An unknown structure does not authorize covering ordinary videos or other controls.
- Preserve preference keys, the application ID and the license. Do not choose between
  GPL-3.0-only and GPL-3.0-or-later on the owner's behalf.

## Privacy and devices

- Do not add screenshots, recordings, accessibility trees, raw dumps, accounts,
  conversations, notifications or phone-derived samples to the repository.
- Test cases must be synthetic. Do not turn a personal capture into a fixture, even
  after changing some names.
- A refactoring task does not authorize device tests. Do not use ADB or open phone
  apps without specific authorization. Installing does not authorize inspection.
- Do not run or add tests unless the task requests it. Kotlin compilation may be used
  to check that a refactoring compiles.
- Do not retain Accessibility nodes or text in observations or logs. Permitted labels
  cross the adapter boundary only as `ControlToken` values.
- Authorized auxiliary materials must stay outside the repository. An external folder
  is not a place to retain personal content either.

## Tools and workflow

- Use `rg` for searches and the `./gradlew` wrapper for builds. Do not add a tool or
  dependency for a task that Kotlin already expresses clearly.
- Compilation check without running tests:
  `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin --offline --no-daemon`.
  Requires previously downloaded dependencies. A cache failure is not a code failure.
- Make small changes grouped by responsibility. Explain why limits and validations
  exist; avoid comments that merely restate the next instruction.
- Keep code identifiers in English and comments in Spanish and English. Spanish
  guides live at the root and in `docs/`; their English versions are
  `README.en.md`, `AGENTS.en.md` and `docs/en/`. Update both languages together.
  Do not create generic abstractions for a single detail that is easy to express locally.
- Update affected documents alongside code. Do not copy test logs into documentation
  or claim that compilation amounts to functional validation.
- Do not automatically commit, push, rewrite history, publish or change visibility
  as a consequence of editing code.

## Limitations that must remain visible

Protection is reactive. HyperOS compatibility in recommended battery mode, energy use
and behavior on physical devices need authorized validation. In-app consent, the scope
of release diagnostics, and reviews of ad interference, dependency licenses and
distribution policies remain pending. Do not present this refactor as fixing these
problems or as a legal certification.

At completion, report changes, compilation performed, tests run or not run, and
remaining limitations. Do not invent results.
