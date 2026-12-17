---
name: Bing Rewards Automator
description: Native Android Material 3 Expressive control deck for hands-free daily Microsoft Rewards searches.
colors:
  ms-blue: "#0061B0"
  on-ms-blue: "#FFFFFF"
  primary-container: "#D3E4FF"
  on-primary-container: "#001C3A"
  secondary: "#535F70"
  secondary-container: "#D7E3F8"
  on-secondary-container: "#101C2B"
  tertiary: "#6B5778"
  surface: "#F8F9FF"
  on-surface: "#191C20"
  surface-container-lowest: "#FFFFFF"
  surface-container-low: "#F2F3FA"
  surface-container-high: "#E6E8EE"
  surface-container-highest: "#E1E2E8"
  primary-dark: "#A2C9FF"
  primary-container-dark: "#004885"
  secondary-dark: "#BBC7DB"
  secondary-container-dark: "#3C4758"
  on-secondary-container-dark: "#D7E3F8"
  tertiary-dark: "#D7BEE4"
  surface-dark: "#111318"
  on-surface-dark: "#E1E2E8"
  surface-container-lowest-dark: "#0C0E13"
  surface-container-low-dark: "#191C20"
  surface-container-high-dark: "#282A2F"
  surface-container-highest-dark: "#32353A"
  amoled-black: "#000000"
  amoled-container-low: "#0A0A0A"
  amoled-container: "#121212"
  amoled-container-high: "#1A1A1A"
  amoled-container-highest: "#222222"
  error: "#B3261E"
  on-error: "#FFFFFF"
typography:
  display-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "57sp"
    fontWeight: 700
    lineHeight: "64sp"
    letterSpacing: "-0.25sp"
  headline-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "28sp"
    fontWeight: 700
    lineHeight: "36sp"
    letterSpacing: "-0.2sp"
  title-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "28sp"
    letterSpacing: "-0.15sp"
  title-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "24sp"
    letterSpacing: "0.1sp"
  label-large:
    fontFamily: "Roboto, sans-serif"
    fontSize: "14sp"
    fontWeight: 600
    lineHeight: "20sp"
    letterSpacing: "0.1sp"
rounded:
  extraSmall: "8px"
  small: "12px"
  medium: "16px"
  large: "24px"
  extraLarge: "28px"
spacing:
  tight: "4px"
  compact: "8px"
  control-gap: "10px"
  base: "12px"
  screen: "16px"
  hero: "28px"
components:
  button-primary:
    backgroundColor: "{colors.ms-blue}"
    textColor: "{colors.on-ms-blue}"
    typography: "{typography.label-large}"
    rounded: "{rounded.extraLarge}"
    height: "52px"
  button-destructive:
    backgroundColor: "{colors.error}"
    textColor: "{colors.on-error}"
    typography: "{typography.label-large}"
    rounded: "{rounded.extraLarge}"
    height: "52px"
  text-field-outlined:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.medium}"
  card-webview:
    backgroundColor: "{colors.surface-container-lowest}"
    rounded: "{rounded.large}"
  card-controls:
    backgroundColor: "{colors.surface-container-low}"
    rounded: "{rounded.large}"
    padding: "14px"
  segmented-list-item:
    backgroundColor: "{colors.surface-container-low}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.large}"
    padding: "14px 16px"
  streak-badge:
    backgroundColor: "{colors.secondary-container}"
    textColor: "{colors.on-secondary-container}"
    typography: "{typography.label-large}"
  stat-tile:
    backgroundColor: "{colors.primary-container}"
    textColor: "{colors.on-primary-container}"
    padding: "16px"
  dialog:
    backgroundColor: "{colors.surface-container-high}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.extraLarge}"
---

# Design System: Bing Rewards Automator

## Overview

**Creative North Star: "Expressive Control Deck"**

Bing Rewards Automator is a native Android Material 3 Expressive control deck for a single job: get daily Microsoft Rewards searches running, then monitor and stop them with minimal attention. Shape and motion carry state — morphing buttons, wavy progress, segmented list rows, expressive switches — while tonal surface containers keep the controls scannable and the embedded WebView dominant.

Color comes from Material You dynamic wallpaper palettes on Android 12+, with a static Microsoft Blue (`#0061B0`) seed fallback for older devices. Dark theme is a first-class scheme and pure-black AMOLED is a first-class theme mode. The interface stays direct and legible during unattended runs; it never turns the automation into a game or a marketing surface.

Explicit rejections confirmed for future work: no iOS/Cupertino controls or navigation patterns, no stock Material 2 default look, no neon/gamer HUD styling or glow effects.

**Key Characteristics:**
- Material 3 Expressive components with `MotionScheme.expressive()`
- Tonal surface hierarchy instead of drop shadows
- Dynamic Material You color with Microsoft Blue fallback
- Pure-black AMOLED floor with tonal gray containers
- 52dp morphing primary action buttons and connected toggle groups
- Wavy progress indicators with a forced `1f` amplitude while active

## Colors

Palette character: adaptive Material 3 role scheme led by Microsoft Blue, with slate-blue secondary, muted violet tertiary, a cool near-white tonal surface stack in light mode, and pure-black AMOLED collapse. All UI color resolves through `MaterialTheme.colorScheme` roles; the hex values below are the static fallback schemes and AMOLED overrides in `app/src/main/kotlin/com/znarfm/bing/ui/theme/Theme.kt`.

### Primary
- **Microsoft Blue** (`#0061B0`): light fallback primary; drives buttons, icons, section accents, progress waves, and link-style supporting text. On-primary is white (`#FFFFFF`).
- **Primary Container** (`#D3E4FF`): selected/active containers such as the current-streak stat tile, reminder time chip, and login avatar backdrop; paired with on-primary-container `#001C3A`.
- **Primary Dark** (`#A2C9FF`): dark-scheme primary; dark primary container is `#004885`.

### Secondary
- **Slate Blue** (`#535F70`): secondary role in light fallback; dark secondary is `#BBC7DB`.
- **Secondary Container** (`#D7E3F8`): streak badge, login info banner, and best-streak stat tile; paired with on-secondary-container `#101C2B` (dark container `#3C4758` on `#D7E3F8`).

### Tertiary
- **Muted Violet** (`#6B5778`): tertiary accent for pending states (e.g. "Pending today" status dot); dark tertiary is `#D7BEE4`.

### Neutral
- **Surface** (`#F8F9FF` light / `#111318` dark): background and base surface; on-surface is `#191C20` light / `#E1E2E8` dark.
- **Surface Container Lowest** (`#FFFFFF` light / `#0C0E13` dark): embedded WebView card backdrop.
- **Surface Container Low** (`#F2F3FA` light / `#191C20` dark): controls card, login card, segmented list rows.
- **Surface Container High** (`#E6E8EE` light / `#282A2F` dark): active progress panel inside the controls card.
- **Surface Container Highest** (`#E1E2E8` light / `#32353A` dark): default track color for wavy progress indicators.
- **AMOLED Black** (`#000000`): background, surface, surfaceDim, and surfaceContainerLowest in AMOLED mode.
- **AMOLED Containers** (`#0A0A0A` low, `#121212` container, `#1A1A1A` high, `#222222` highest): tonal steps above the pure-black floor.

### Error
- **Error** (`#B3261E`): destructive actions such as cancel search, exit confirmation, sign-out exit row; paired with on-error `#FFFFFF`. Resolved from the active Material scheme in Compose.

### Named Rules
**The Wallpaper Wins Rule.** On Android 12+ (`API 31+`) dynamic color replaces the fallback scheme; never hardcode a brand color in UI code — only the static fallback schemes and AMOLED conversion live in `Theme.kt`.

**The Pure-Black Floor Rule.** AMOLED mode sets `background`, `surface`, `surfaceDim`, and `surfaceContainerLowest` to `#000000`; containers rise only through the gray tonal steps `#0A0A0A`–`#222222`. Never use dark gray for the floor.

**The Role Token Rule.** Every composable color references `MaterialTheme.colorScheme` (or white-alpha on the black AMOLED overlay). Raw hex outside `Theme.kt` is a bug.

## Typography

**Display / Body / Label-Mono Fonts:** Material 3 default Roboto via `ExpressiveTypography` overriding select roles; no custom font assets. Display large is bold `57sp/64sp` with `-0.25sp` tracking; body and label roles inherit Material 3 defaults. Dynamic counters use tabular numerals (`fontFeatureSettings = "tnum"`).

### Hierarchy
- **Display Large** (700, `57sp`, line-height `64sp`, tracking `-0.25sp`): largest expressive role, defined in theme for scale completeness.
- **Headline Medium** (700, `28sp`, line-height `36sp`, tracking `-0.2sp`): section-scale emphasis.
- **Headline Small** (Material default, bolded via `FontWeight.ExtraBold`/`Bold`): login card title ("Sign in to Microsoft") and dialog titles.
- **Title Large** (600, `22sp`, line-height `28sp`, tracking `-0.15sp`): streak stat values, login WebView top bar title.
- **Title Medium** (600, `16sp`, line-height `24sp`, tracking `0.1sp`): top app bar title (rendered ExtraBold), config section headers (rendered Bold), button labels (bolded).
- **Title Small** (Material default, bolded): primary search button label.
- **Body Large** (Material default): config row titles (SemiBold), login description, dialog body.
- **Body Medium / Body Small** (Material default): checkbox label, supporting row text, progress meta labels.
- **Label Large** (600, `14sp`, line-height `20sp`, tracking `0.1sp`): section kickers ("App theme"), time chip value, progress status.
- **Label Medium / Label Small** (Material default, medium/bold overrides): streak badge, status subtitle, percentage readouts.

### Named Rules
**The Tabular Timer Rule.** Any live-changing number — countdown, percentage, `x/y` progress, streak count, reminder time, version text — sets `fontFeatureSettings = "tnum"` so digits do not jitter.

**The Bold Action Rule.** Primary actions and row titles use SemiBold/Bold weights (`FontWeight.Bold` / `SemiBold` / `ExtraBold`); supporting copy stays regular weight and `onSurfaceVariant`.

## Layout

Android native Compose layout, edge-to-edge with `enableEdgeToEdge()`, scaffold `innerPadding` + `consumeWindowInsets`, and `imePadding()` on scrollable/content surfaces. Values in frontmatter are px mirrors of Compose dp at baseline density.

- **Compact width (< 600dp):** single column, `16dp` horizontal screen padding. Search tab stacks a `weight(1f)` WebView card above the controls card (`widthIn(max = 600dp)`), with `10dp` gap; `ShortNavigationBar` at bottom with Search and Config destinations.
- **Expanded width (≥ 600dp) or short landscape (< 480dp height):** `NavigationRail` replaces bottom bar. Search tab switches to side-by-side when width ≥ 680dp or when short landscape height < 480dp and width ≥ 600dp: WebView `weight(1f)` plus a scrollable controls column (`42%` of width clamped to `280–340dp`) with `12dp` spacing. Narrower windows stack WebView above controls so the WebView keeps usable width.
- **Config screen:** centered column capped at `600dp`, `16dp` horizontal and `12dp` top/bottom padding, `16dp` section spacing, segmented rows separated by `ListItemDefaults.SegmentedGap`.
- **Login screen:** centered card capped at `480dp`, `24dp` outer padding, `28dp` card padding; WebView sign-in flow uses `16dp` horizontal padding.
- **Touch targets:** 48dp minimum; switches are full-row clickable via `ConfigSwitchRow`; primary buttons are `52dp` tall full-width.
- **Back behavior:** Predictive Back handled for Config → Search tab, WebView history, login WebView, and AMOLED overlay double-back wake.

## Elevation & Depth

No drop shadows anywhere. Depth is tonal: surfaces move up the Material 3 `surfaceContainer` scale (`Lowest` → `Low` → `High` → `Highest`) inside light/dark schemes, and gray steps above pure black in AMOLED. Dialogs and cards rely on rounded shape + tonal container contrast. The black AMOLED overlay is strictly flat `Color.Black` with white-alpha content (5% fill, 8% border, 85% icon/text).

**Shadow Vocabulary:** none — tonal elevation only (`surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainerHigh`, `surfaceContainerHighest`); AMOLED overlay uses `Color.White.copy(alpha = 0.05f)` fill and `alpha = 0.08f` border.

### Named Rules
**The No-Drop-Shadow Rule.** Never add `shadowElevation`, `Modifier.shadow`, or arbitrary drop shadows; separate layers through Material surface container tones.

**The Overlay Flatness Rule.** The AMOLED screen-off overlay is pure `#000000` with white-alpha feedback only; no colored accents or gradients.

## Shapes

Rounded, generous corners from the Material 3 Expressive shape scale, plus expressive `MaterialShapes` for signature moments.

- **Theme scale:** `extraSmall 8dp`, `small 12dp`, `medium 16dp`, `large 24dp`, `extraLarge 28dp` (`ExpressiveShapes`).
- **Component usage:** text fields `16dp`; WebView and controls cards `24dp`; dialogs and login card `28dp`; login WebView card `20dp`; progress panel and streak stat tiles `18dp`; streak badge `14dp`; reminder time chip `10dp`.
- **Expressive shapes:** `MaterialShapes.Cookie9Sided.toShape()` for the login lock-person avatar (`84dp` surface); `MaterialShapes.SoftBurst.toShape()` for the hold-to-wake backdrop (`132dp`).
- **Material morphing:** primary buttons use `ButtonDefaults.shapes()`; icon buttons use `IconButtonDefaults.shapes()`; ToggleButton groups use connected leading/trailing shapes; segmented list rows use `ListItemDefaults.segmentedShapes(index, count)`.
- **Progress waves:** `LinearWavyProgressIndicator` with `amplitude = { 1f }`, `wavelength = 20.dp`, `waveSpeed = 20.dp`; `CircularWavyProgressIndicator` with `amplitude = { 1f }` on the AMOLED overlay wake ring.

### Named Rules
**The Connected Group Rule.** Theme selection is a fixed 2×2 grid of connected `ToggleButton`s (`selectableGroup`, `connectedLeadingButtonShapes()` / `connectedTrailingButtonShapes()`, `ConnectedSpaceBetween`) — never an unconstrained `FlowRow`.

**The Never-Flatten Wave Rule.** Wavy progress indicators force `amplitude = { 1f }` (with animated progress) so waves stay visible below 10% and above 95%; indeterminate mode is used at 0% before the first search starts.

## Components

**Primary Button.** Expressive morphing shape via `ButtonDefaults.shapes()`, at least `52dp` tall (`heightIn`), full width in search/login flows, filled primary (`#0061B0` fallback) with on-primary content; bold title label (`titleSmall`/`titleMedium`) allowed to grow with font scale. Loading/active switch swaps to error container for Cancel search. States: default filled primary, pressed morphing shape + Material ripple, disabled tonal reduction, destructive error fill.

**Destructive Actions.** Cancel search button, exit-app row/icon, and exit-confirm button use `colorScheme.error` / `onError`; exit row row text is also tinted error. Dialog confirm for exit uses filled error button; dismiss is a `TextButton` with expressive shapes.

**Outlined Text Fields.** Search count and delay fields in the Search controls card: `16dp` rounded shape, leading rounded icon (`Search`, `Timer`), numeric/decimal keyboards, single-line, disabled while searching, `isError` + `supportingText` for validation errors, `onSurfaceVariant` labels.

**Connected Toggle Group.** Four theme modes (System, Light, Dark, AMOLED) in a fixed 2×2 column of two connected rows with icons + labels; `Role.RadioButton` semantics, `selectableGroup`, selected container from ToggleButton defaults, `ButtonGroupDefaults.ConnectedSpaceBetween` (`8dp`) row gap.

**Segmented List Rows (`ConfigSegmentedItem`).** `SegmentedListItem` with `segmentedShapes(index, count)` and `SegmentedGap`, `16dp` horizontal / `14dp` vertical content padding; leading `22dp` primary-tinted icon, `16dp` gap, bold `bodyLarge` title + `bodySmall` supporting text, optional trailing switch/loading indicator. Rows group into sections capped at `600dp`; section headers use an `18dp` primary icon + bold `titleMedium`. Switch rows wrap an `ExpressiveSwitch` (check/close thumb icons) and make the whole row toggleable.

**Cards.** WebView card: `surfaceContainerLowest`, `24dp` radius, dominant weight. Controls card: `surfaceContainerLow`, `24dp` radius, `14dp` padding, `10dp` vertical gap. Login card: `surfaceContainerLow` (surface fallback), `28dp` radius, `28dp` padding, centered `84dp` Cookie9Sided avatar. Stat tiles: `18dp` radius, `16dp` padding, centered `26dp` icon, `titleLarge` ExtraBold value with `tnum`, `labelMedium` caption.

**Wavy Progress.** Active-search progress panel inside controls card: `surfaceContainerHigh`, `18dp` radius, `12dp` padding, `8dp` gap; row with optional 18dp `LoadingIndicator` + primary status text, right-aligned percentage; `ExpressiveWavyProgress` (indeterminate at 0 searches, animated determinate afterwards, `1f` amplitude, `20dp` wavelength/speed, track `surfaceContainerHighest`); footer row with `x/y completed` and estimated time left. Login page load and update download reuse the same wavy indicator with `contentDescription` semantics.

**Top App Bar & Navigation.** `TopAppBar` title "Bing Rewards Automator" (titleMedium ExtraBold), status subtitle (7dp dot + labelSmall Medium tnum), trailing streak badge (`secondaryContainer`, `14dp` radius, emoji + count, accessible description) and `FilledTonalIconButton` with morphing shapes opening Rewards dashboard via tooltip "Open Rewards dashboard". Compact: `ShortNavigationBar`; expanded/short landscape: `NavigationRail` with rounded/outlined icon swap for selected state.

**Dialogs.** `AlertDialog` with `28dp` shape: Login reminder (title, body, 48dp checkbox row, "Got it"), Update available (release notes, wavy download progress + percentage, "Update now"/"Later"), Reminder time picker (`TimePicker`, 24h, "Save"/"Cancel"), Exit confirm (error-filled "Exit", "Cancel"). Titles bold `titleLarge`; confirms `Button` with `ButtonDefaults.shapes()`; dismisses `TextButton`.

**AMOLED Screen-Off Overlay (Signature).** Full-screen `Color.Black` overlay during active searches when AMOLED + overlay enabled. Interaction: hold anywhere 1.5s (CircularWavyProgressIndicator ring, percentage, LockOpen icon), double tap via accessibility action, or double Back within 2s to dismiss; single Back shows an inline white-alpha hint for 2s. Backdrop uses `MaterialShapes.SoftBurst`, `132dp`, animated scale `0.8→1f` (`defaultSpatialSpec`) and alpha `0→1` (`fastEffectsSpec`). Semantic description states wake instructions and exposes a "Wake screen" click action. System bars hidden while overlay active.

**Login Flow.** Pre-login card with Cookie9Sided lock avatar, "Sign in to Microsoft" title, supporting copy, 52dp filled Sign in button, "Skip for now" text button leading to confirm `AlertDialog`. WebView login screen has top app bar with FilledTonal back icon button, wavy loading bar, secondaryContainer info banner, `20dp` WebView card, and 52dp filled Continue button.

**Motion.** Global `MotionScheme.expressive()`; AnimatedVisibility expand/shrink with `defaultSpatialSpec()` + fade with `fastEffectsSpec()` for conditional config rows and active progress panel; progress animated with `ProgressIndicatorDefaults.ProgressAnimationSpec`; predictive back scales Config content and WebView by `1 - progress * 0.06` and alpha `1 - progress * 0.25`. Honor system animation scale.

## Do's and Don'ts

### Do:
- **Do** build UI from Material 3 Expressive components (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, `ToggleButton` connected groups, `SegmentedListItem`, wavy progress, `ShortNavigationBar`/`NavigationRail`).
- **Do** resolve colors through `MaterialTheme.colorScheme` roles and preserve dynamic color on API 31+ with the `#0061B0` fallback below API 31.
- **Do** keep AMOLED mode at pure `#000000` floor with gray tonal containers (`#0A0A0A`–`#222222`).
- **Do** use at least `52dp` height (`heightIn`) for primary buttons so labels grow with font scale, and at least `48dp` touch targets.
- **Do** force wavy progress `amplitude = { 1f }` (`wavelength = 20.dp`, `waveSpeed = 20.dp`) and use tabular numerals for all live numbers.
- **Do** place row content inside a `Row(verticalAlignment = Alignment.CenterVertically)` with symmetric `contentPadding` for `SegmentedListItem` to avoid top alignment on wrapped text.
- **Do** keep motion responsive to state (`defaultSpatialSpec` for spatial expansion/shrink, `fastEffectsSpec` for fades) and preserve predictive Back behavior.

### Don't:
- **Don't** use iOS/Cupertino controls, bottom-only nav on tablets, Cupertino dialogs, or ignore predictive Back.
- **Don't** fall back to stock Material 2 styling or flat default components where expressive components exist.
- **Don't** add neon/gamer HUD styling, glow effects, gradients, or arbitrary drop shadows.
- **Don't** hardcode hex colors in screens/components (only in `Theme.kt` schemes and white-alpha overlay feedback).
- **Don't** use fixed `px` text sizes; use Material type-scale roles in `sp` (`displayLarge`, `headlineMedium`, `titleLarge`, `titleMedium`, `labelLarge` overrides in `ExpressiveTypography`).
- **Don't** hand-pick ad-hoc radii outside the observed shape vocabulary (`8/10/12/14/16/18/20/24/28dp` + `Cookie9Sided`/`SoftBurst`); prefer theme `Shapes` tokens.
- **Don't** replace `ShortNavigationBar` with a custom bottom bar or stack FABs; keep one primary action per screen.
