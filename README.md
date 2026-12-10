# WhatToIgnore

[![CI](https://github.com/SpiroGanas/WhatToIgnore/actions/workflows/ci.yml/badge.svg)](https://github.com/SpiroGanas/WhatToIgnore/actions/workflows/ci.yml)

Android app (Kotlin) that blocks distracting websites and apps. Anything that
weakens blocking — removing a site, unblocking an app, pausing — only takes
effect 2 hours after it is requested.

Free and open source (MIT), with no ads, no analytics and no `INTERNET`
permission.

## Google Play account constraints

The app is published from a **personal** Google Play developer account, so it
must never need an
[organization account](https://support.google.com/googleplay/android-developer/answer/13634885):

- **No `VpnService`** and no `BIND_VPN_SERVICE` permission, not even as an
  option. Blocking works through the Accessibility Service only. CI fails the
  build if the APK declares a VPN service.
- **Not a health app:** list it under Productivity and make no medical or
  mental-health claims.
- No financial features and nothing built for a government.

See section 2.1 of the [project plan](docs/PROJECT_PLAN.md) before adding a
feature that might touch these areas.

## Status

**Phases 1 and 2 of 3 are done:** the lists, the 2-hour delay engine,
countdowns, notifications and settings work, and the accessibility service
blocks listed websites in supported browsers, listed apps and unsupported
browsers. Phase 3 (hardening, store compliance and release) is next. See
[docs/PROJECT_PLAN.md](docs/PROJECT_PLAN.md) for the requirements, technical
design and delivery plan, and its Phase 2 status for what still needs checking
on real devices.

## Trying the blocking on a device

Install a debug build, finish onboarding and turn on **WhatToIgnore blocking**
in the system accessibility settings. On Android 13 and newer a sideloaded APK
may show that switch greyed out: open App info for WhatToIgnore, tap ⋮ and
choose **Allow restricted settings**. Then add a website or an app and open it.

## Building

Requirements: JDK 17 or newer (CI uses 21) and the Android SDK with API 37.2.

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

## Checks

These are what CI runs on every push and pull request:

```bash
./gradlew ktlintCheck detekt
```

```bash
./gradlew testDebugUnitTest verifyCoverage
```

```bash
./gradlew lintDebug assembleRelease
```

Instrumented tests (Room migrations, DAOs, onboarding and the main UI flow,
and end-to-end blocking of an app and of sites in Chrome, plus Firefox when it
is installed) need a device or emulator running Android 13 or newer. The
blocking tests turn the accessibility service on through `adb shell settings`
and off again afterwards:

```bash
./gradlew connectedDebugAndroidTest
```

`verifyCoverage` fails if the `core` or `data` packages drop below 90% line
coverage. `./gradlew ktlintFormat` fixes most style problems.

## Trying the delay by hand

Debug builds have a **Would this be blocked?** screen (Settings → Debug). It
runs typed address-bar text through the same decision logic the blocking
engine will use, and can move the app's clock forward by 2 hours so you can
watch a removal take effect and its notification arrive.

## Project layout

| Path | Contents |
|---|---|
| `app/src/main/java/.../core` | Pure Kotlin: domain normalising and matching, address-bar parsing, the 2-hour delay rules |
| `app/src/main/java/.../data` | Room database, DataStore settings, repositories, rule snapshot |
| `app/src/main/java/.../engine` | The accessibility service, blocking engine, address-bar reading, block page and supported-browser table |
| `app/src/main/java/.../work` | Expiry sweeper and its WorkManager scheduling |
| `app/src/main/java/.../system` | Android services: notifications, installed apps, browser detection, accessibility-service status |
| `app/src/main/java/.../ui` | Jetpack Compose screens and ViewModels |
| `app/schemas` | Exported Room schemas (commit every new version) |
