# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Primary users are Android power users who personally install the app (side-loaded or via GitHub Releases, not Play Store) and run daily Microsoft Rewards Bing searches on their own phone without manual repetition. The job: complete daily search quotas hands-free while keeping control over timing, screen behavior, and battery/network usage.

## Product Purpose

Native Android app that signs the user into their Microsoft account inside an embedded WebView, then runs configurable Bing searches (count and randomized delay) to earn Microsoft Rewards points. Success: daily search quota completes reliably on-device with minimal attention, cancellable at any time, and streak/reminder data stays local.

## Positioning

On-device native Android only: embedded Microsoft WebView login, local-only `SharedPreferences` storage, no backend, no accounts, no cloud service. GitHub Releases self-update (ABI-aware APK + `FileProvider`) instead of Play Store distribution. Built specifically for power users with AMOLED, data-saver, proximity screen-off, and Live Update notification controls.

## Operating Context

- User logs in once via Microsoft login WebView, taps Continue to mark logged in.
- User configures search count (`1..50`), delay (`15s` default, randomized ±30%), and behavior toggles (AMOLED overlay, data saver, keep screen on, dim screen, proximity screen off, haptics, daily reminder, auto-check updates, theme).
- Runs searches via foreground `dataSync` service with progress notification and countdown; can cancel from notification or UI; app can run in background with partial wakelock.
- In-place upgrades from prior Flutter release (`v2.0.0` and earlier) must retain login, streaks, and settings.
- Built/tested locally via Gradle (`./gradlew testDebugUnitTest`, `assembleRelease`, `bundleRelease`) and released by `v*` git tags.

## Capabilities and Constraints

Confirmed features: automated Bing searches with configurable count and delay, retry with bounded page-load timeout, live countdown, cancel; Material 3 Expressive Compose UI; vector adaptive + monochrome Material You launcher icon; GitHub Releases self-updater; Android 16 promoted-progress Live Updates with Stop action; Material You dynamic color with Microsoft Blue (`#0061B0`) fallback; pure-black AMOLED theme and optional sticky blackout overlay with hold-to-wake/double-back; daily streak tracking; data saver, keep-awake, dim screen, proximity screen-off; WorkManager daily reminder that skips days already completed; haptics.

Technical constraints: `minSdk 24`, JVM 17 (avoid APIs above 24 without checks; `Calendar` over `java.time`); single Activity, single ViewModel, no DI; serial search loop over one shared WebView; keep 1-arg `SearchViewModel(Application)` ctor and ProGuard rules; `applicationId`/namespace `com.znarfm.bing`.

Persistence constraint: `SharedPreferences` file `FlutterSharedPreferences` with `flutter.*` keys and `Long`-encoded ints must never be renamed (upgrade compatibility asserted in tests). Defaults: count `"22"`, delay `"15"`, reminder off @19:00, keep screen on, login popup on, AMOLED overlay off, data saver on, haptics on, auto-check updates on, theme `system`.

Terminology: "Bing Rewards Automator" is the product name; automation may violate Microsoft Rewards terms — warning must remain in product documentation.

## Brand Commitments

- Existing name: Bing Rewards Automator (package `com.znarfm.bing`).
- Visible ToS / responsible-use warning retained (automation may violate Microsoft Rewards terms).
- Material 3 Expressive visual language is a confirmed design commitment (wavy progress indicators, connected toggle groups, segmented list items, expressive motion scheme).
- Material You dynamic color with Microsoft Blue seed fallback; AMOLED pure-black mode is a flagship capability.
- Release/signing identity and Flutter upgrade compatibility are binding assets.

## Evidence on Hand

- `README.md` — feature list, upgrade compatibility, development commands, ToS warning.
- `WORKFLOW.md` — local build and GitHub release tagging workflow.
- `AGENTS.md` — architecture, data flow, persistence, UI conventions, testing gotchas.
- Real assets: `app/src/main/res/mipmap-*/ic_launcher.png`, adaptive/monochrome vector icons (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`), notification icon.
- No marketing site, testimonials, benchmarks, or Play Store listing exist; do not fabricate them.

## Product Principles

1. On-device and local-only: no backend, no account system, no telemetry; user credentials stay in the embedded WebView.
2. Upgrade safety over novelty: never break Flutter-era persisted data, package identity, or signing compatibility.
3. Reliable unattended runs: bounded timeouts, retry, explicit cancel, notification controls, and streak accuracy under failures.
4. Respectful of device resources and user presence: opt-in battery/network savers, clear progress, easy stop.
5. Transparent about risk: keep responsible-use warning visible; do not disguise automation mechanics.
