# NoScroll

[Español](README.md) | [English](README.en.md)

An Android app for reducing consumption of Reels, Explore and Shorts in the official
apps. It covers identified entry points and content, and requests **Back** when it
recognizes a blocked section. The feed and ordinary videos remain available.

It works without accounts, servers, ads or the Internet permission. Requires Android
8.0 or later and the user enabling its Accessibility service.

## Documentation for people

- [Installation, configuration and usage](docs/en/USAGE.md).
- [Internal operation and energy use](docs/en/ARCHITECTURE.md).
- [Accessibility disabling and connection loss](docs/en/ACCESSIBILITY.md).
- [Permissions, privacy and diagnostic handling](docs/en/PRIVACY.md).
- [Development guide and code map](docs/en/DEVELOPMENT.md).
- [Rewrite stages and scope](docs/en/REWRITE.md).

To understand the project, start with usage and architecture, then read the development
guide before making changes. Code comments explain decisions that names alone cannot:
thread ownership, cancellation, node ownership and overlay boundaries.

## Context for coding assistants

[AGENTS.en.md](AGENTS.en.md) contains working instructions, and
[LLM_CONTEXT.md](docs/en/LLM_CONTEXT.md) summarizes architecture, tools and limitations.
Both describe the current code without depending on private conversations or device
session records.

An initial task could be: “Read AGENTS.en.md and docs/en/LLM_CONTEXT.md, locate the
files relevant to this change, and preserve the privacy and session contracts.”

## Scope

Accessibility allows overlays to intercept touches in specific regions. It does not
remove internal Instagram or YouTube views. Protection is reactive and depends on the
system keeping the service available and the app's structure being recognized.
Content may briefly remain visible during screen transitions.

Cards are covered only when identified. Unknown structures and ordinary videos are
not blocked indiscriminately. Compatibility with each Android, HyperOS, Instagram or
YouTube version must be checked separately. Query frequency does not establish a
battery-consumption percentage.

## Development

Requires Android SDK 36 and JDK 21. The local SDK configuration belongs in
`local.properties`, which is excluded from Git.

```bash
./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Existing unit
tests use scenarios written in code; they must not load captures or samples from a
personal phone. Development outputs, auxiliary files and diagnostics are kept outside
the repository under the privacy policy.

### Shareable beta

```bash
./gradlew assembleBeta
```

Generates `app/build/outputs/apk/beta/app-beta.apk`, version `1.3.1-beta.3`, with
debugging disabled and the local development signing key. It preserves the app ID
and preferences when updating an installation with a compatible signature. Updates
for testers must keep that same signature; the key remains outside the repository
and is not included when sharing source code. This variant does not yet configure a
final publication key. Operational diagnostic scope is described in
[privacy](docs/en/PRIVACY.md).
Includes **Última salida de NoScroll** (“NoScroll's last exit”), which queries the
reason for its own process's exit. This diagnostic does not itself fix Accessibility disabling.

## License

Free software under [GNU GPLv3](LICENSE).
