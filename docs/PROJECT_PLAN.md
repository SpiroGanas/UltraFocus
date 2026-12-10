# WhatToIgnore — Project Plan

An Android app, written in Kotlin, that blocks a user-chosen list of websites
(and optionally apps). Anything that weakens blocking — removing a website,
unblocking an app, pausing, loosening a setting — only takes effect **2 hours
after it is requested**.

- **Effort:** 3 phases, each about 1 month for one experienced Android programmer.
- **Status:** Phases 1 and 2 implemented (see [Phase 1 status](#phase-1-status) and [Phase 2 status](#phase-2-status)); Phase 3 not started.

---

## 1. Name

The original working name was *UltraFocus*. A search found no dominant product
with that name and no Google Play listing, but three small collisions:
`plutov/ultrafocus` (a 173-star command-line website blocker), a 3-star Android
app-blocker repository with the same name, and an iOS/macOS goal-tracking app
called "Ultra Focus".

The owner first renamed the app to *SpirosWebBlocker*, then chose the final
name **WhatToIgnore** for both the app and the repository. Google Play could
not be queried directly from the planning environment, so search Play for the
name once before the store listing is created.

| Item | Value |
|---|---|
| App label | `WhatToIgnore` |
| Application ID | `com.spiroganas.whattoignore` (permanent once published) |
| Repository | `SpiroGanas/WhatToIgnore` |
| License | MIT (already in the repository) |

---

## 2. Decisions

These are the owner's answers to the clarification questions. They are the
requirements; sections 3–8 expand them into a buildable specification.

| # | Topic | Decision |
|---|---|---|
| 1 | Name | WhatToIgnore (app and repository) |
| 2 | Distribution | Google Play **and** F-Droid |
| 3 | What is blocked | Listed websites in browsers, plus apps the user picks |
| 4 | Other VPNs | Users run an always-on VPN, so the app must not use the VPN slot |
| 5 | Blocking engine | Accessibility Service only |
| 6 | Browsers | About 10 major browsers supported; unrecognised browsers are blocked entirely |
| 7 | Matching | A listed domain blocks that domain and all its subdomains |
| 8 | Block experience | Full-screen block page with the site/app name and a "Go to home screen" button |
| 9 | Minimum Android | Android 13 (API 33) |
| 10 | Delay length | Fixed at 2 hours; no setting |
| 11 | Pending removal | Countdown shown; removed automatically; cancelable; notification when it unblocks |
| 12 | Delay also covers | Unblocking an app, pausing all blocking, loosening any setting |
| 13 | Emergency override | None |
| 14 | Tamper resistance | Honor system — nothing beyond working again after a reboot |
| 15 | Schedule | Always on; no schedules |
| 16 | List tools | Manual entry and an installed-app picker only (no presets, import/export, bulk paste) |
| 17 | Statistics | None recorded |
| 18 | Pricing | Free, open source, no ads, no analytics, no in-app purchases |
| 19 | Languages | English at launch; all strings externalised for later translation |
| 20 | Google Play account | **Personal** developer account; nothing may require an organization account (see 2.1) |

### 2.1 Personal developer account: hard constraints

The app is published from a **personal** Google Play developer account.
Google requires an [organization account](https://support.google.com/googleplay/android-developer/answer/13634885)
for apps that provide any of the following, so this project must never do any
of them, in version 1 or later:

| Organization-only category | What it means for this project |
|---|---|
| Apps approved to use the `VpnService` class | **Never use `VpnService`** or declare `android.permission.BIND_VPN_SERVICE`. No local-VPN, DNS-over-VPN or packet-filtering engine, even as an option. Blocking uses the Accessibility Service only (decisions 4 and 5). |
| Health apps (medical apps, human-subjects research) | List the app in the **Productivity** category, not Health & Fitness or Medical. The store listing, onboarding and in-app text must not claim to diagnose, treat or manage any medical or mental-health condition (for example ADHD or addiction). No health data is collected. |
| Financial products and services | None: no payments, banking, trading or crypto features (decision 18: no in-app purchases). |
| Government apps | None: the app is not built by or for a government agency. |

Before any feature that could touch one of these categories is added, check
the current Google policy again; if it would need an organization account, it
is out of scope. CI enforces the `VpnService` rule: the build fails if the
release APK declares a VPN service or the `BIND_VPN_SERVICE` permission.

Review of the project at the end of Phase 1: no code, manifest entry,
dependency or planned feature falls into any of the four categories. The only
conflict was the "optional local-VPN engine" idea in section 9, which has been
removed.

### Out of scope for version 1

VPN or DNS-based blocking (permanently excluded, see 2.1), Device Owner mode,
schedules, statistics, preset bundles, import/export, bulk add, emergency
passes, tamper protection (blocking Settings screens, uninstall guard, clock-
change resistance), URL-path or keyword rules, cloud sync, work-profile /
multi-user support, iOS.

---

## 3. Functional specification

### 3.1 The 2-hour rule

One rule governs the whole app:

> **Tightening is immediate. Loosening takes 2 hours. A pending loosening can
> be cancelled at any time.**

| Action | Kind | Takes effect |
|---|---|---|
| Add a website | Tighten | Immediately |
| Add an app | Tighten | Immediately |
| Turn blocking on (master switch) | Tighten | Immediately |
| Turn "Block unsupported browsers" on | Tighten | Immediately |
| Cancel any pending change | Tighten | Immediately |
| Remove a website | Loosen | 2 hours later |
| Remove an app | Loosen | 2 hours later |
| Turn blocking off (master switch) | Loosen | 2 hours later |
| Turn "Block unsupported browsers" off | Loosen | 2 hours later |

Details:

- The delay is the constant `LOOSEN_DELAY = 2.hours`. There is no setting.
- While a change is pending, the old (stricter) behaviour stays fully in force.
- Requesting the same loosening again while it is pending does nothing; it
  does not restart the timer.
- Adding a website or app that is pending removal cancels the removal.
- Entries cannot be edited. Changing an entry means removing it (2 hours) and
  adding a new one (immediate).
- Pausing does not shortcut anything else: while blocking is paused, removing
  an entry still takes 2 hours.
- After a pause takes effect, blocking stays off until the user turns it back
  on (which is immediate).
- Time is measured with the device wall clock. Per decision 14 there is no
  protection against changing the clock. All time access goes through a
  `Clock` interface so that a monotonic-clock implementation can be added
  later without touching callers.

### 3.2 Websites

**Input normalisation.** Whatever the user types is reduced to a bare host:

1. Trim whitespace; lower-case.
2. Strip scheme (`http://`, `https://`), user-info, port, path, query, fragment.
3. Strip a leading `www.` and any trailing dot.
4. Convert international names to ASCII with `java.net.IDN.toASCII`.
5. Validate: at least two labels, each 1–63 characters of `a-z 0-9 -`, not
   starting or ending with `-`, total length ≤ 253. IP addresses are rejected.

Examples: `https://www.Reddit.com/r/all?x=1` → `reddit.com`;
`old.reddit.com` → `old.reddit.com`; `reddit` → rejected.

The Add dialog shows the normalised form before saving. Duplicates are refused
with a message. A parent and a subdomain may both be listed.

**Matching.** A visited host `h` is blocked by rule `d` when `h == d` or `h`
ends with `"." + d`. So `reddit.com` blocks `www.reddit.com` and
`old.reddit.com`, but not `notreddit.com`.

### 3.3 Apps

- The picker lists installed apps that have a launcher icon, with search.
- Never offered: this app itself, the current default launcher, the system UI,
  and the default phone/dialer app (so emergency calls always work).
- Browsers may be picked like any other app.
- A blocked app that is uninstalled stays in the list (shown as "not
  installed") and is removed through the normal 2-hour path.

### 3.4 Browsers

Supported browsers have their address bar read by the accessibility service.
Any other installed app that can open arbitrary `https://` links is an
*unsupported browser* and, while "Block unsupported browsers" is on (the
default), is blocked like a blocked app, with a block page explaining why and
listing the supported browsers.

Starting adapter table (view IDs are well-known starting points; **verify each
against the current browser release with Layout Inspector or `uiautomator
dump`** — browsers change them without notice):

| Browser | Package | Address bar view ID |
|---|---|---|
| Chrome (and Beta/Dev/Canary) | `com.android.chrome`, `com.chrome.beta`, `com.chrome.dev`, `com.chrome.canary` | `url_bar` |
| Microsoft Edge | `com.microsoft.emmx` | `url_bar` |
| Brave | `com.brave.browser` | `url_bar` |
| Vivaldi | `com.vivaldi.browser` | `url_bar` |
| Firefox | `org.mozilla.firefox` | `mozac_browser_toolbar_url_view` |
| Firefox Focus | `org.mozilla.focus` | `mozac_browser_toolbar_url_view` |
| Samsung Internet | `com.sec.android.app.sbrowser` | `location_bar_edit_text` |
| Opera | `com.opera.browser` | `url_field` |
| Opera Mini | `com.opera.mini.native` | `url_field` |
| DuckDuckGo | `com.duckduckgo.mobile.android` | `omnibarTextInput` |

Known limitation, to be stated in the app and store listing: web pages shown
inside another app's embedded WebView cannot be inspected. Chrome Custom Tabs
*are* covered because they run inside Chrome. Users who need more can block
the embedding app itself.

### 3.5 Screens

1. **Onboarding** (first run)
   1. How it works, including the 2-hour rule and the honor-system caveat.
   2. Accessibility disclosure (required by Google Play): what is read (the
      foreground app and the browser address bar), why, that it is processed
      on the device and never transmitted, with explicit **Agree** / **Not
      now** buttons. Agree opens the system accessibility settings.
   3. Optional notification permission, used only to announce that something
      has become unblocked.
2. **Home** — two tabs, *Websites* and *Apps*.
   - Status banner at the top: *Blocking active* / *Blocking paused* /
     *Pause pending — 1 h 12 m* / *Accessibility service is off — tap to fix*.
   - Each row: name (and icon for apps) and either "Blocked" or
     "Unblocks in 1 h 42 m" with a **Cancel** button.
   - Remove icon on each row → confirmation dialog: "This stays blocked for 2
     more hours, then is removed. You can cancel any time before then."
   - Floating **Add** button: opens the Add-website dialog or the app picker.
3. **Add website** — one text field, live validation, normalised preview.
4. **App picker** — searchable, multi-select list.
5. **Settings**
   - *Blocking enabled* (master switch; turning off starts a 2-hour countdown).
   - *Block unsupported browsers* (turning off starts a 2-hour countdown).
   - Supported browser list; installed unsupported browsers.
   - Accessibility service status and shortcut to system settings.
   - Notification permission status.
   - About: version, licence, open-source licences, privacy policy, source link.
6. **Block page** — full screen: "Blocked by WhatToIgnore", the domain or
   app name, the reason (listed site / listed app / unsupported browser), if
   applicable "Unblocks in 1 h 42 m", and one button: **Go to home screen**.
   No link into the app's own remove flow.

### 3.6 Notifications

One low-importance channel, "Unblock notices". A notification is posted when a
pending change takes effect ("reddit.com is no longer blocked", "Blocking is
now paused"). If the permission is denied the app works identically, silently.

---

## 4. Technical design

### 4.1 Stack

| Concern | Choice |
|---|---|
| Language | Kotlin, coroutines and Flow |
| SDK levels | `minSdk 33`; `compileSdk` / `targetSdk` = latest stable at project start (and kept within Play's target-API window) |
| UI | Jetpack Compose, Material 3, Navigation Compose, light and dark themes |
| Architecture | Single `app` module; MVVM (`ViewModel` + `StateFlow`); manual dependency injection via one `AppContainer` |
| Storage | Room (via KSP) for lists; Preferences DataStore for settings |
| Background | WorkManager for the expiry sweep and notifications |
| Build | Gradle Kotlin DSL, version catalog, R8 for release |
| Quality | ktlint + detekt + Android Lint in CI |
| Tests | JUnit, kotlinx-coroutines-test, Turbine, Room in-memory, Compose UI tests, UI Automator |
| CI | GitHub Actions: build, lint, unit tests on every push; instrumented tests on an emulator; tagged release build |

Constraints from F-Droid and the privacy stance: **no Google Play Services, no
Firebase, no analytics or crash-reporting SDKs, no `INTERNET` permission.**
Constraint from the personal Play account (section 2.1): **no `VpnService` and
no `BIND_VPN_SERVICE` permission.**
Every dependency must be open source.

### 4.2 Package layout

```
com.spiroganas.whattoignore
├── core/            pure Kotlin, no Android imports
│   ├── DomainNormalizer.kt      input → normalised host or validation error
│   ├── DomainMatcher.kt         host + rule set → matching rule or null
│   ├── UrlBarParser.kt          raw address-bar text → host or null
│   ├── DelayPolicy.kt           LOOSEN_DELAY, isEffective(now, effectiveAt)
│   └── Clock.kt                 interface + SystemClock implementation
├── data/
│   ├── db/                      Room database, entities, DAOs
│   ├── SettingsStore.kt         DataStore wrapper
│   ├── BlockListRepository.kt   add / requestRemoval / cancelRemoval / observe
│   ├── SettingsRepository.kt    tighten / requestLoosen / cancel / observe
│   └── RuleSnapshotProvider.kt  StateFlow<RuleSnapshot> for the blocking engine
├── engine/
│   ├── BlockerAccessibilityService.kt
│   ├── BrowserAdapter.kt        adapter interface + registry (table in 3.4)
│   ├── BrowserDetector.kt       finds installed browsers; supported vs not
│   ├── BlockDecider.kt          pure function: (snapshot, event facts) → decision
│   └── BlockActivity.kt         the block page
├── work/
│   ├── ExpirySweeper.kt         applies due changes, posts notifications
│   └── ExpiryScheduler.kt       schedules the next sweep
├── ui/                          onboarding, home, add, picker, settings, theme
└── AppContainer.kt, WhatToIgnoreApp.kt, MainActivity.kt
```

### 4.3 Data model

Room tables:

```
blocked_site
  id                    INTEGER PRIMARY KEY AUTOINCREMENT
  domain                TEXT NOT NULL UNIQUE        -- normalised host
  created_at            INTEGER NOT NULL            -- epoch millis
  removal_requested_at  INTEGER NULL
  removal_effective_at  INTEGER NULL                -- requested_at + 2 h

blocked_app
  package_name          TEXT PRIMARY KEY
  label                 TEXT NOT NULL               -- cached display name
  created_at            INTEGER NOT NULL
  removal_requested_at  INTEGER NULL
  removal_effective_at  INTEGER NULL
```

DataStore keys:

```
blocking_enabled                 Boolean, default true
blocking_disable_effective_at    Long?, set while a pause is pending
block_unknown_browsers           Boolean, default true
unknown_browsers_off_effective_at Long?, set while that loosening is pending
onboarding_completed             Boolean, default false
```

### 4.4 Delay engine

The design principle is **lazy expiry**: correctness never depends on a
background job running on time.

- A rule is *in force* when its row exists and
  `removal_effective_at == null || now < removal_effective_at`.
- A setting is still strict while `now < *_effective_at`.
- `BlockDecider` evaluates these conditions with the current time on every
  check, so an entry stops being blocked at exactly the 2-hour mark even if no
  job has run.
- `ExpirySweeper` is housekeeping only: it deletes rows whose time has passed,
  flips settings whose time has passed, and posts the notification. It runs
  (a) from a WorkManager one-time job scheduled for the earliest pending
  `effective_at`, rescheduled after every change; (b) when the app is opened;
  (c) when the accessibility service connects. It is idempotent.
- No exact-alarm permission is used; a notification arriving a few minutes
  late is acceptable because blocking itself ends on time.
- WorkManager persists jobs across reboots, and Android re-binds an enabled
  accessibility service after boot, so no boot receiver is needed. This
  satisfies the "works again after reboot" requirement; verify it in testing.

State machine for a list entry:

```
            add                    requestRemoval
 (absent) ───────▶ BLOCKED ─────────────────────────▶ PENDING_REMOVAL
                      ▲                                   │        │
                      └──────────── cancel / re-add ──────┘        │ now ≥ effective_at
                                                                   ▼
                                                            (absent; row deleted by sweeper,
                                                             not in force from that instant)
```

The two settings follow the same shape (STRICT → PENDING_LOOSEN → LOOSE, with
cancel back to STRICT and "turn on" from LOOSE to STRICT immediately).

### 4.5 Blocking engine

**Service configuration** (`res/xml/accessibility_service_config.xml`):

- Event types: `typeWindowStateChanged | typeWindowContentChanged | typeWindowsChanged`
- Flags: `flagReportViewIds | flagRetrieveInteractiveWindows`
- `canRetrieveWindowContent="true"`, `notificationTimeout="100"`
- `isAccessibilityTool="false"` (it is not an assistive tool; Play requires this to be truthful)
- No package filter (needed to see every foreground app)

**Rule access.** The service collects `RuleSnapshotProvider.snapshot`, an
immutable in-memory object (site set, app set, settings, pending timestamps,
supported/unsupported browser packages). Event handling never touches the
database.

**Event handling.**

1. Ignore events from this app, the system UI and the launcher.
2. If blocking is not in force (master switch), stop.
3. Determine the packages of all visible application windows (via `windows`,
   so split-screen is covered), not only the active one.
4. For each visible package:
   - In the blocked-app set and in force → **block (app)**.
   - An unsupported browser and that setting is in force → **block (browser)**.
   - A supported browser → look up its adapter, find the address-bar node by
     view ID, read its text.
     - If the node is focused (the user is typing), skip — never block
       mid-typing.
     - `UrlBarParser` turns the text into a host (handles missing scheme,
       ignores search phrases and text without a dot).
     - `DomainMatcher` checks the host; a match → **block (site)**.
5. Debounce `typeWindowContentChanged` per package (about 200 ms) and suppress
   repeat blocks of the same package for about 1 second.

If an adapter's view ID is not found in a supported browser, fall back to a
heuristic scan (an editable or text node near the top of the window whose text
parses as a URL) and log the miss in debug builds.

**Block action — "redirect, then cover".**

- *Site:* first move the browser off the blocked page so the user is not
  trapped in a loop when they return to the browser, then show the block page.
  The first approach to try is sending that browser an `ACTION_VIEW` intent
  for a neutral page (e.g. `about:blank`) with `Browser.EXTRA_APPLICATION_ID`
  set so a single tab is reused; the fallback is `GLOBAL_ACTION_BACK`. The
  neutral URL is a per-adapter field. This is the main technical unknown and
  is the first spike in Phase 2.
- *App / unsupported browser:* `performGlobalAction(GLOBAL_ACTION_HOME)`, then
  show the block page.
- The block page is `BlockActivity` (`NEW_TASK | CLEAR_TASK`,
  `excludeFromRecents`, `noHistory`). Accessibility services are permitted to
  start activities from the background. If the spike shows flicker or races,
  switch to a full-screen `TYPE_ACCESSIBILITY_OVERLAY` window drawn by the
  service (no extra permission needed).

**Browser detection.** `BrowserDetector` resolves
`Intent(ACTION_VIEW, "https://example.com")` + `CATEGORY_BROWSABLE` with
`MATCH_ALL`; apps that handle an arbitrary host are browsers. Packages present
in the adapter registry are *supported*; the rest are *unsupported*. Refresh on
package added/removed/changed broadcasts (receiver registered by the service).

**Manifest.**

- Permissions: `POST_NOTIFICATIONS` only. No `INTERNET`, no
  `QUERY_ALL_PACKAGES`, no overlay or exact-alarm permission.
- `<queries>` entries for the launcher intent (app picker) and the `https`
  view intent (browser detection), which avoids `QUERY_ALL_PACKAGES`.
- The accessibility service declared with `BIND_ACCESSIBILITY_SERVICE`.

### 4.6 Platform issues to handle

| Issue | Handling |
|---|---|
| Android 13+ "restricted settings" greys out the accessibility toggle for sideloaded APKs | Onboarding detects that the service is still off and shows step-by-step instructions (App info → ⋮ → Allow restricted settings). Installs from Play or the F-Droid client are normally unaffected. |
| Aggressive battery managers (Xiaomi, Huawei, some Samsung modes) kill the service | Onboarding and the status banner link to battery-optimisation settings with a short explanation. No permission is requested. |
| Service turned off or app uninstalled | Allowed (honor system). The home banner makes the off state obvious. |
| Browsers change their view IDs | Adapter table is data, covered by an end-to-end test per browser and a release checklist; heuristic fallback; fast patch releases. |
| Android 14+ `accessibilityDataSensitive` views are hidden from non-tool services | Address bars are not currently marked this way; keep on the risk list and in the release checklist. |

---

## 5. Phases

Each phase is about four working weeks for one experienced Android programmer
and ends with a demonstrable build.

### Phase 1 (month 1) — Foundation, lists and the 2-hour delay engine

**Goal:** a complete app in every respect except real blocking: lists,
delayed loosening, countdowns, notifications, settings.

| Week | Work |
|---|---|
| 1 | Rename project to WhatToIgnore. Gradle project, version catalog, app ID, Compose + Material 3 theme, navigation skeleton, `AppContainer`. CI: build, ktlint, detekt, Lint, unit tests. Room schema and DataStore wrapper with schema export and migration test scaffold. |
| 2 | `core` package: `DomainNormalizer`, `DomainMatcher`, `UrlBarParser`, `DelayPolicy`, `Clock`. Repositories with the state machines from 4.4. Exhaustive unit tests with a fake clock (see section 6). |
| 3 | Home screen with Websites and Apps tabs, Add-website dialog, app picker (`<queries>`, icons, search, exclusions from 3.3), remove confirmation, live countdown rows, cancel, empty states. ViewModel tests. |
| 4 | Settings screen with the two delayed switches and their countdowns. `ExpirySweeper`, `ExpiryScheduler`, notification channel and permission flow. `RuleSnapshotProvider`. Debug-only "Would this be blocked?" screen that runs a typed URL through the real decision logic. Compose UI tests for the main flows. |

**Exit criteria**

- Adding a site/app is immediate; removing shows a 2-hour countdown and can be cancelled.
- With the clock faked forward 2 hours, the entry disappears, a notification is posted, and the debug checker reports "not blocked".
- Both settings behave per the table in 3.1.
- All state survives app kill and device reboot.
- CI is green; `core` and `data` have at least 90% line coverage.

<a id="phase-1-status"></a>
**Phase 1 status (implemented)**

- Everything in the week 1–4 table is in place, plus a pure `BlockDecider`
  and the browser adapter table, which the debug "Would this be blocked?"
  screen needs. `BrowserDetector` already lists installed browsers on the
  Settings screen; Phase 2 still has to refresh it on package changes.
- Debug builds use an `OffsetClock`; the debug screen moves it forward 2 hours
  to demonstrate the exit criteria by hand. Release builds use the wall clock.
- Notification permission is requested from Settings (onboarding is Phase 2).
- Besides `POST_NOTIFICATIONS`, the merged manifest contains the normal
  permissions that WorkManager declares for itself (`WAKE_LOCK`,
  `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`, `ACCESS_NETWORK_STATE`).
  They are needed for jobs to survive reboots. CI fails the build if the
  release APK ever requests `INTERNET`.
- Toolchain at the end of Phase 1: Gradle 9.9.3, Android Gradle Plugin 9.5.3
  (built-in Kotlin), Kotlin 2.5.0, KSP 2.3.15, `compileSdk` 37.2 (Compose 1.13 needs at least 37.1), `targetSdk` 37,
  Compose BOM 2026.12.00, Room 2.8.5, detekt 1.23.8 (latest stable), ktlint
  1.8.0. Coverage uses AGP's JaCoCo report and a `verifyCoverage` task.

### Phase 2 (month 2) — Blocking engine

**Goal:** listed websites and apps are actually blocked on real devices.

| Week | Work |
|---|---|
| 1 | Accessibility service skeleton and configuration. Onboarding flow with the disclosure/consent screen, service-status detection and home banner. App blocking end to end: foreground package detection → `GLOBAL_ACTION_HOME` → `BlockActivity`. |
| 2 | **Spike (first 2–3 days): "redirect, then cover" on Chrome**; decide Activity vs. accessibility overlay. Then `BrowserAdapter` framework, `BlockDecider`, debounce, typing-in-address-bar handling, heuristic fallback. Chromium family: Chrome, Edge, Brave, Vivaldi. |
| 3 | Firefox, Firefox Focus, Samsung Internet, Opera, Opera Mini, DuckDuckGo. `BrowserDetector`, unsupported-browser blocking and its block-page variant. Split-screen and multi-window handling. Package-change refresh. |
| 4 | UI Automator end-to-end tests on an emulator (Chrome and Firefox at minimum). Manual pass over the device/browser matrix in section 6. Profile event handling (target: under 5 ms median per event on a mid-range phone, no measurable battery impact in an overnight idle test). Bug fixing. |

**Exit criteria**

- For every supported browser: a listed domain and a subdomain are blocked within about 1 second of the page starting to load, in normal and private tabs; an unlisted domain is never blocked; typing a listed domain into the address bar does not trigger a block until navigation.
- After dismissing the block page the browser is usable without manually closing anything.
- Blocked apps cannot be used; unsupported browsers are blocked when the setting is on.
- Pending removal, pause and the unsupported-browser setting each stop blocking at the 2-hour mark without restarting anything.
- Blocking resumes after reboot with no user action.

<a id="phase-2-status"></a>
**Phase 2 status (implemented)**

- `BlockerAccessibilityService` with the configuration from 4.5, the
  `BlockActivity` block page, onboarding (how it works, the accessibility
  disclosure with Agree / Not now, the optional notification permission), the
  "Accessibility service is off — tap to fix" home banner and the service
  status row in Settings. After the user agrees but the service is still off,
  the disclosure shows the "Allow restricted settings" steps from 4.6.
- `BlockingEngine` is pure Kotlin and unit tested: it checks every visible
  application window (split-screen and multi-window), never blocks while the
  address bar is focused, falls back to `UrlBarLocator`'s bounded heuristic
  (editable fields or views whose ID mentions "url", web content skipped) when
  an adapter's view ID is missing, and logs the miss in debug builds. Checks are
  throttled to one per 200 ms while content changes (window changes are checked
  at once), and a package that was just blocked is not blocked again for 1
  second; a suppressed block is re-checked when that second ends.
- Ignored packages: this app, the system UI, the framework (`android`), the
  default launcher and the default dialer. Only the default launcher is
  ignored, because the Settings app also declares a (fallback) home activity.
  Browsers and the default launcher are re-detected on package
  added/removed/changed/replaced broadcasts.
- **Redirect, then cover — decision.** Sites use `GLOBAL_ACTION_BACK`, then the
  block page 150 ms later. Apps and unsupported browsers are covered by the
  block page directly, whose only way out is the home screen. There is no
  `GLOBAL_ACTION_HOME` first: the system handles it asynchronously, so the home
  screen could arrive after the block page and hide it (and `noHistory` would
  then finish the page). The `ACTION_VIEW about:blank`
  approach was not adopted: Chromium-based browsers treat internal schemes such
  as `about:` from other apps' intents as untrusted, so it could not be relied
  on across browsers. If going back lands on another page of a blocked site,
  the next check blocks again after the 1-second suppression. The block page is
  an Activity in its own task, kept out of recents; Back on it goes home.
- Automated end-to-end tests (UI Automator, CI emulator): a listed app is
  blocked, stays blocked while its removal is pending and is allowed at the
  2-hour mark without restarting anything (debug clock); in Chrome an unlisted
  site is not blocked, typing a listed site is not blocked until Enter, the
  listed site is then blocked, and Chrome is usable again afterwards. The same
  browser scenario runs for Firefox when it is installed.
- **Still to do on real devices** (cannot be done in CI; carry into Phase 3
  week 1): the manual device/browser matrix in section 6, including private
  tabs and Custom Tabs; verifying every adapter's view ID other than Chrome's
  against current releases; the flicker check of back-then-cover; profiling
  against the 5 ms median target; and the reboot check (Android re-binds an
  enabled accessibility service, so no code is needed, but it must be
  observed).

### Phase 3 (month 3) — Hardening, store compliance and release

**Goal:** version 1.0.0 live on Google Play and submitted to F-Droid.

> **Schedule dependency:** new personal Google Play developer accounts must
> run a closed test with at least 12 testers for 14 consecutive days before
> production access is granted. Create the Play listing and start the closed
> test with the Phase 2 build on **day 1 of this phase** (recruit testers
> during Phase 2). F-Droid inclusion review also takes weeks; submit in week 3.

| Week | Work |
|---|---|
| 1 | Start Play closed test. Edge cases: Chrome Custom Tabs, picture-in-picture, rotation, tablets and foldables, desktop-site mode, address bar hidden on scroll, rapid tab switching. Restricted-settings and battery-optimisation guidance screens. Own-UI accessibility: TalkBack labels, 200% font scale, contrast, touch-target sizes. Dark theme polish, app icon, edge-to-edge. |
| 2 | Play compliance: Accessibility API declaration and demo video, prominent-disclosure review, privacy policy (hosted from the repository), Data safety form ("no data collected or shared"), content rating, store listing in the Productivity category with no health or medical claims (section 2.1), store listing text and screenshots. Release signing, R8 rules, versioning scheme, GitHub Actions release workflow that attaches a signed APK/AAB to a tag. |
| 3 | F-Droid: `fastlane/metadata/android/en-US/` structure, dependency audit (no proprietary libraries), build recipe and merge request to `fdroiddata`, reproducible-build check. Documentation: README, CONTRIBUTING, translation guide, browser-adapter maintenance guide, release checklist. |
| 4 | Fix closed-test feedback. Full regression over the matrix. Production submission to Play. Tag `v1.0.0`. Write the post-launch maintenance routine (monthly browser re-verification; triage of "browser X stopped blocking" reports). |

**Exit criteria**

- Play production release approved (or, if review is still pending, submitted with all declarations accepted) and F-Droid merge request open with a passing build.
- No open severity-1 or severity-2 bugs.
- Release checklist and maintenance guide exist and have been followed once.

---

## 6. Testing

**Unit tests (JVM, every push)**

- `DomainNormalizer`: schemes, `www.`, ports, paths, user-info, upper case,
  trailing dots, international names, IP addresses, single labels, over-long
  labels, empty and whitespace input.
- `DomainMatcher`: exact, subdomain, look-alike suffix (`notreddit.com`),
  parent-and-child rules together, empty rule set.
- `UrlBarParser`: with and without scheme, search phrases, text without a dot,
  `about:` and `chrome://` pages, trailing paths and queries.
- Delay state machines with a fake clock: request, cancel, re-request (timer
  not reset), re-add during pending, exact boundary (`now == effective_at`),
  several pending items with different deadlines, pause interplay.
- `BlockDecider`: every combination of master switch state × rule state ×
  package category.
- `ExpirySweeper`: idempotence, nothing due, several due, notification content.

**Instrumented tests (emulator in CI)**

- Room DAOs and migrations; DataStore round trips.
- Compose UI: add site, invalid input, remove → countdown → cancel, app
  picker search and exclusions, settings switches, onboarding paths.
- UI Automator end to end: enable the service, open Chrome/Firefox at a listed
  and an unlisted URL, assert the block page appears or not.

**Manual device matrix (end of Phases 2 and 3)**

- Devices: a Pixel and a Samsung at minimum; add a Xiaomi or similar if
  available. Android 13, 14, 15 and the newest release.
- Each supported browser, normal and private tab: listed domain, subdomain,
  unlisted domain, typing a listed domain, link from another app, Custom Tab,
  split-screen, return to browser after a block.
- Lifecycle: reboot, app update install, force stop, service toggled off/on,
  battery saver, 8-hour idle then test.

---

## 7. Risks

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| A browser update changes its address-bar ID and blocking silently stops for that browser | High over time | High | Adapters as data, heuristic fallback, per-browser automated test, monthly re-verification, quick patch releases |
| Google Play rejects or later removes the app over Accessibility API use | Medium | High | Truthful `isAccessibilityTool="false"`, prominent disclosure and consent, declaration with video, no data leaves the device; F-Droid and GitHub releases remain as channels |
| "Redirect, then cover" behaves differently per browser | Medium | Medium | Spike at the start of Phase 2; per-adapter neutral URL; overlay fallback |
| Play's 12-tester / 14-day closed-test rule delays launch | Medium | Medium | Recruit testers during Phase 2; start the test on day 1 of Phase 3 |
| OEM battery management kills the service | Medium | Medium | Guidance screens, visible status banner |
| Users expect it to be un-bypassable | Medium | Low | Honor-system limits stated in onboarding and the store listing |
| Embedded WebViews are not covered | Certain | Low | Documented limitation; user can block the embedding app |
| A feature or listing text pushes the app into an organization-only category (VPN, health, finance, government) | Low | High | Section 2.1 rules; CI check against `VpnService`; review listing text and new features against the policy before release |

---

## 8. Definition of done for version 1.0.0

- Every decision in section 2 is implemented as specified in section 3.
- Exit criteria of all three phases are met.
- The app requests only `POST_NOTIFICATIONS` and the accessibility binding, and contains no network code.
- Nothing in the app or its store listing requires an organization developer account (section 2.1).
- All user-visible text lives in `strings.xml`.
- The same source builds the Google Play and F-Droid releases.

## 9. Candidates for later versions

Clock-change resistance (monotonic time), stronger tamper protection, schedules,
preset bundles, import/export, statistics, URL-path rules, translations.

Not a candidate, ever: a `VpnService`-based (local-VPN or DNS) blocking engine.
It would require an organization developer account (section 2.1).
