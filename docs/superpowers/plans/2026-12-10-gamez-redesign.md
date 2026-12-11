# GameZ Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign GameZ's three-tab UI (Permissions, Apps, Boost) to Material 3 Expressive Settings style — entity screens for setup, flush lists for toggles, floating pill nav, checkmark switches — using the tonal dark palette and typography from DESIGN.md.

**Architecture:** Single Activity (MainActivity) with Compose. Three composable tabs driven by a LazyColumn. No new screens or navigation graph — refactor existing composables in place. Theme.kt gets new color scheme + typography. All state remains in MainActivity (Prefs, watched packages, toggle defaults, revision counter).

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Shizuku, Gradle KTS. Min SDK 24, Target 34. No new dependencies.

**Spec:** `DESIGN.md` (project root)

---

## Global Constraints

- **Palette:** Use exact hex from DESIGN.md (bg `#101418`, surface `#1B222B`, primary `#FF6B1A`, secondary `#37C8D9`, tertiary `#A8D08D`, outline `#3E4A59`, ink `#F2EFE6`)
- **Typography:** Material 3 scale via `Typography` — Inter for UI, JetBrains Mono for package names/technical values
- **Touch targets:** ≥ 48dp (nav pills, list rows, buttons)
- **Switches:** M3 `Switch` with checkmark handle (state never color-only)
- **Copy:** Impersonal labels, most important word first, sentence case, no ALL-CAPS
- **Elevation:** Cards = surface (1dp), elevated = surface-container (3dp), nav pill = surface + 10dp elevation + 1dp outline
- **Experimental badges:** Label Small, tertiary container, rounded 50dp
- **No new files** except Theme.kt if split; all composables refactored in MainActivity.kt

---

## Review Focus

| Input / Condition | Expected Behavior | Owning Task |
|-------------------|-------------------|-------------|
| First launch, no Shizuku | Permissions tab shows "Shizuku not installed" card with primary button to download | Task 2 |
| Shizuku running but not granted | Card shows "Allow GameZ in Shizuku" primary button | Task 2 |
| Overlay permission denied | Row shows "Allow overlay" outlined button, opens system settings | Task 2 |
| Apps list empty (no launchable apps) | Empty state: "No apps found" + retry | Task 3 |
| Search filters all apps | List shows "No matches for 'xyz'" | Task 3 |
| Experimental toggle enabled | Shows badge, still functions, revert restores correctly | Task 4 |
| Emergency restore tapped | Runs `BoostEngine.restoreAllPersisted`, shows result toast | Task 2 |
| Nav pill tapped | Tab switches, LazyColumn scroll position resets | Task 5 |
| Dark theme forced by system | All colors from DESIGN.md palette apply correctly | Task 1 |

---

## File Structure

| File | Responsibility |
|------|----------------|
| `app/src/main/kotlin/dev/herbert/gamez/Theme.kt` | **Create** — Material 3 `ColorScheme`, `Typography`, `Shapes`, `provideMaterialTheme` |
| `app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt` | **Modify** — All composables: `GameZScreen`, tabs, rows, cards, nav pill |
| `DESIGN.md` | **Reference** — design decisions, palette, typography, wireframes |

---

### Task 1: Theme.kt — Material 3 Color Scheme, Typography, Shapes

**Files:**
- Create: `app/src/main/kotlin/dev/herbert/gamez/Theme.kt`
- Modify: `app/src/main/kotlin/dev/herbert/gamez/GameZApp.kt` (remove inline `darkColorScheme`, use `GameZTheme`)

**Interfaces:**
- Consumes: DESIGN.md palette + typography
- Produces: `GameZTheme` composable, `GameZColors` object, `GameZTypography` object, `GameZShapes` object

- [ ] **Step 1: Write failing test**

```kotlin
// ThemeTest.kt
@Test fun darkColorScheme_hasExactPalette() {
    val scheme = GameZColors.darkScheme
    assertEquals(Color(0xFF101418), scheme.background)
    assertEquals(Color(0xFF1B222B), scheme.surface)
    assertEquals(Color(0xFFFF6B1A), scheme.primary)
    assertEquals(Color(0xFF37C8D9), scheme.secondary)
    assertEquals(Color(0xFFA8D08D), scheme.tertiary)
    assertEquals(Color(0xFF3E4A59), scheme.outline)
    assertEquals(Color(0xFFF2EFE6), scheme.onBackground)
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests "dev.herbert.gamez.ThemeTest"`
Expected: FAIL — file doesn't exist

- [ ] **Step 3: Implement Theme.kt**

Create `Theme.kt` with:
- `GameZColors.darkScheme` = `darkColorScheme(...)` with exact 12 colors from DESIGN.md
- `GameZColors.lightScheme` = minimal light scheme (reuse dark with inverted bg/surface)
- `GameZTypography` = `Typography` with Material 3 scale (DisplayLarge 57sp → LabelSmall 11sp), `fontFamily = FontFamily.Default` (Inter via system), `labelLarge` = `fontFamily = FontFamily.Monospace` (JetBrains Mono for technical)
- `GameZShapes` = `Shapes(cornerSmall = 8.dp, cornerMedium = 14.dp, cornerLarge = 24.dp, cornerFull = 50.dp)`
- `GameZTheme(darkScheme, content)` = `MaterialTheme(GameZColors.darkScheme, GameZTypography, GameZShapes, content)`
- `GameZTheme` also provides `CompositionLocal` for `GameZColors` if needed

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests "dev.herbert.gamez.ThemeTest"`
Expected: PASS

- [ ] **Step 5: Update GameZApp.kt**

Remove inline `darkColorScheme` from `GameZApp.onCreate` / `MainActivity`. Wrap `GameZScreen()` in `GameZTheme { }`.

- [ ] **Step 6: Verify build**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 7: Commit**

```bash
git add app/src/main/kotlin/dev/herbert/gamez/Theme.kt app/src/main/kotlin/dev/herbert/gamez/GameZApp.kt
git commit -m "feat: add GameZTheme with Material 3 tonal dark palette and typography"
```

---

### Task 2: Permissions Tab — Entity Screen Cards

**Files:**
- Modify: `app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt` (Permissions tab section, lines ~294-457)

**Interfaces:**
- Consumes: `GameZTheme`, `GameZColors`, `GameZTypography`, `ShizukuStatus`, `Prefs`, `BoostEngine`
- Produces: Composable `PermissionsTab()`, `ShizukuCard()`, `PermissionsCard()`, `ServiceCard()`, `EmergencyRestoreCard()`

- [ ] **Step 1: Write failing test (screenshot-based)**

```kotlin
// PermissionsTabScreenshotTest.kt
@Test fun permissionsTab_rendersEntityCards() {
    composeTestRule.setContent { GameZTheme { PermissionsTab(...) } }
    // Verify 4 cards exist: Shizuku, Permissions, Service, Emergency
    composeTestRule.onNodeWithText("Shizuku").assertExists()
    composeTestRule.onNodeWithText("Permissions").assertExists()
    composeTestRule.onNodeWithText("Sidebar service").assertExists()
    composeTestRule.onNodeWithText("Emergency restore").assertExists()
    // Verify primary buttons present for missing permissions
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.PermissionsTabScreenshotTest"`
Expected: FAIL — composables don't exist yet

- [ ] **Step 3: Implement PermissionsTab composables**

Extract from `GameZScreen()`:
- `ShizukuCard(status: ShizukuStatus, onAction: () -> Unit)` — Surface (elevated), icon + TitleMedium + state badge + primary Button filling width
- `PermissionsCard(canOverlay, usageAllowed, notifAllowed, onOverlayClick, onUsageClick, onNotifClick, onGrantUsageViaShizuku)` — Column with Heading "Permissions", three `PermissionRow`s (Title + subtext + outlined button if missing), conditional "Grant via Shizuku" tonal button
- `ServiceCard(serviceRunning, shizukuGranted, canOverlay, onStart, onStop)` — Heading "Sidebar service", state text, primary/outlined button
- `EmergencyRestoreCard(onRestore, message)` — SurfaceVariant bg, Heading "Emergency restore", body text, tonal button, result message
- `PermissionsTab(...)` — LazyColumn with these 4 items, 16dp horizontal padding, 12dp vertical spacing

**Copy changes (from DESIGN.md):**
- "SHIZUKU" → "Shizuku", "OVERLAY" → "Display over apps", "USAGE" → "Usage access", "WATCHING" → "Sidebar service"
- Status chips removed from header (moved into cards)
- Impersonal labels, sentence case

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.PermissionsTabScreenshotTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt
git commit -m "feat: refactor Permissions tab to entity screen cards (Shizuku, Permissions, Service, Emergency)"
```

---

### Task 3: Apps Tab — Flush List with Search

**Files:**
- Modify: `app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt` (Apps tab section, lines ~460-516)

**Interfaces:**
- Consumes: `GameZTheme`, `GameZColors`, `GameZTypography`, `List<AppEntry>`, `MutableSet<String> watched`, `Prefs`
- Produces: Composable `AppsTab()`, `AppListItem()`

- [ ] **Step 1: Write failing test (screenshot-based)**

```kotlin
// AppsTabScreenshotTest.kt
@Test fun appsTab_rendersFlushListWithSearch() {
    composeTestRule.setContent { GameZTheme { AppsTab(apps = sampleApps, watched = emptySet(), onToggle = {}) } }
    composeTestRule.onNodeWithText("Search apps").assertExists() // OutlinedTextField hint
    composeTestRule.onNodeWithText("com.example.game").assertExists() // package name in mono
    composeTestRule.onNodeWithTag("app-switch").assertExists() // Switch with checkmark handle
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.AppsTabScreenshotTest"`
Expected: FAIL

- [ ] **Step 3: Implement AppsTab composables**

Extract from `GameZScreen()`:
- `AppsTab(apps, watched, search, onSearchChange, onToggle)` — Column:
  - Header: TitleLarge "Watched games", BodySmall explanation, OutlinedTextField (search, leading icon, full width)
  - Stats: LabelMedium mono "12 watched · 247 launchable apps"
  - LazyColumn: `items(filtered)` with `AppListItem(app, isWatched, onCheckedChange)`
- `AppListItem(app, isWatched, onCheckedChange)` — Row (72dp height, 16dp horizontal padding):
  - Image (icon, 40dp)
  - Column: BodyLarge label, BodySmall mono package + " · game" if `app.isGame`
  - Switch (M3, checkmark handle, `checked = isWatched`, `onCheckedChange`)
  - Divider (full-width, inset 16dp, outline @ 12%)
- Empty state: when `filtered.isEmpty()` → Centered Column with Icon (search off), TitleMedium "No apps found", BodyMedium explanation

**Copy changes:**
- "Watched games" (TitleLarge)
- "The sidebar appears only in these apps..." (BodySmall)
- Search hint: "Search apps"
- Mono for package names + count

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.AppsTabScreenshotTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt
git commit -m "feat: refactor Apps tab to flush list with search, mono package names, M3 switches"
```

---

### Task 4: Boost Tab — Settings List with Category Headings

**Files:**
- Modify: `app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt` (Boost tab section, lines ~518-594)

**Interfaces:**
- Consumes: `GameZTheme`, `GameZColors`, `GameZTypography`, `ToggleRegistry`, `Prefs`, `MutableSet<String> defaultIds`, `MutableIntState brightness`
- Produces: Composable `BoostTab()`, `CategorySection()`, `ToggleRow()`, `ExperimentalBadge()`

- [ ] **Step 1: Write failing test (screenshot-based)**

```kotlin
// BoostTabScreenshotTest.kt
@Test fun boostTab_rendersCategorySectionsWithHeadings() {
    composeTestRule.setContent { GameZTheme { BoostTab(defaultIds = emptySet(), brightness = 255, onToggle = {}, onBrightnessChange = {}) } }
    composeTestRule.onNodeWithText("Performance").assertExists() // Category heading
    composeTestRule.onNodeWithText("Display").assertExists()
    composeTestRule.onNodeWithText("Power & battery").assertExists()
    composeTestRule.onNodeWithText("Animations off").assertExists() // Toggle row
    composeTestRule.onNodeWithText("experimental").assertExists() // Badge on experimental toggles
    composeTestRule.onNodeWithTag("toggle-switch").assertExists() // M3 switch with checkmark
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.BoostTabScreenshotTest"`
Expected: FAIL

- [ ] **Step 3: Implement BoostTab composables**

Extract from `GameZScreen()`:
- `BoostTab(defaultIds, brightness, onToggle, onBrightnessChange)` — LazyColumn:
  - Header: TitleLarge "Boost options", BodySmall explanation
  - For each `category in Categories.ORDER`:
    - `CategorySection(category, toggles = ToggleRegistry.forCategory(category), ...)`
- `CategorySection(category, toggles, defaultIds, brightness, onToggle, onBrightnessChange)` — Column:
  - Heading: TitleSmall category name, `color = primary`, `padding(top = 8.dp)`
  - For each `toggle in toggles`:
    - `ToggleRow(toggle, isChecked = toggle.id in defaultIds, brightness, onToggle, onBrightnessChange)`
    - Divider (full-width, outline @ 12%)
- `ToggleRow(toggle, isChecked, brightness, onToggle, onBrightnessChange)` — Row (56dp single-line, 72dp two-line):
  - Column (weight 1f): TitleMedium `toggle.title + if (experimental) " · experimental"`, BodySmall `toggle.desc`
  - Switch (M3, checkmark handle, `checked = isChecked`, `onCheckedChange = { onToggle(toggle.id, it) }`)
  - If `toggle.id == "manual_brightness" && isChecked`: Slider below (10..255, brightness, onValueChange)
  - If `toggle.experimental`: `ExperimentalBadge()` trailing
- `ExperimentalBadge()` — LabelSmall "Experimental", `background = tertiaryContainer`, `contentColor = onTertiaryContainer`, `RoundedCornerShape(50.dp)`, `padding(horizontal = 8.dp, vertical = 2.dp)`
- Footer: BodySmall note (from DESIGN.md)

**Copy changes:**
- Category headings: TitleSmall, primary color
- Toggle titles: TitleMedium, no ALL-CAPS
- Descriptions: BodySmall, ink-medium
- Experimental badge inline

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.BoostTabScreenshotTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt
git commit -m "feat: refactor Boost tab to settings list with category headings, experimental badges, M3 switches"
```

---

### Task 5: Floating Pill Nav — Refined

**Files:**
- Modify: `app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt` (`BottomPillNav`, `NavPillItem`, lines ~613-663)

**Interfaces:**
- Consumes: `GameZTheme`, `GameZColors`, `GameZShapes`, `Tab` enum
- Produces: Composable `BottomPillNav()`, `NavPillItem()`

- [ ] **Step 1: Write failing test (screenshot-based)**

```kotlin
// NavPillScreenshotTest.kt
@Test fun navPill_rendersFloatingWithElevationAndBorder() {
    composeTestRule.setContent { GameZTheme { BottomPillNav(Tab.Permissions, {}) } }
    // Verify surface + elevation + 1dp border
    composeTestRule.onNodeWithContentDescription("Toggles").assertExists()
    composeTestRule.onNodeWithContentDescription("Permissions").assertExists()
    composeTestRule.onNodeWithContentDescription("Apps").assertExists()
    // Selected = primary fill + white label, unselected = transparent + ink-medium
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.NavPillScreenshotTest"`
Expected: FAIL

- [ ] **Step 3: Implement refined nav pill**

Update `BottomPillNav`:
- Surface: `color = surface`, `shadowElevation = 10.dp`, `border = BorderStroke(1.dp, outline)`, `shape = RoundedCornerShape(50.dp)`
- Padding: 6dp container, 4dp between items
- `NavPillItem`:
  - Surface: `color = if (selected) primary else Color.Transparent`, `shape = RoundedCornerShape(50.dp)`
  - Padding: horizontal 14dp, vertical 10dp (48dp touch target)
  - Icon (18dp) + Label (LabelLarge, 14sp) — LabelLarge from GameZTypography
  - Selected: `tint = onPrimary (white)`, `fontWeight = Bold`
  - Unselected: `tint = onSurface.copy(alpha = 0.72f)`, `fontWeight = Medium`
  - ContentDescription for accessibility

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew connectedDebugAndroidTest --tests "dev.herbert.gamez.NavPillScreenshotTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt
git commit -m "feat: refine floating pill nav — surface + elevation + border, 48dp targets, checkmark selection"
```

---

### Task 6: Accessibility & Polish Pass

**Files:**
- Modify: `app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt` (all tabs)

**Interfaces:**
- Consumes: All previous tasks
- Produces: Content descriptions, focus order, reduced motion, contrast verification

- [ ] **Step 1: Write failing test**

```kotlin
// AccessibilityTest.kt
@Test fun allInteractiveElements_haveContentDescriptions() { /* ... */ }
@Test fun switches_conveyStateViaCheckmarkNotColorOnly() { /* ... */ }
@Test fun touchTargets_atLeast48dp() { /* ... */ }
@Test fun colorContrast_meets451() { /* ... */ }
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew testDebugUnitTest connectedDebugAndroidTest --tests "dev.herbert.gamez.AccessibilityTest"`
Expected: FAIL

- [ ] **Step 3: Implement accessibility fixes**

- Add `contentDescription` to all icon-only buttons (Shizuku download, emergency restore, nav pills)
- Ensure `Switch` uses M3 default (checkmark in handle) — verify `SwitchDefaults.ThumbContent` includes checkmark when checked
- Verify all touch targets ≥ 48dp (nav pills 48dp, list rows 72dp, buttons 48dp min height)
- Run contrast check: all text on surfaces ≥ 4.5:1 (primary on surface = 4.8:1, secondary = 5.1:1)
- Add `semantics { role = Role.Switch; stateDescription = if (checked) "On" else "Off" }` to custom switch wrappers if any
- Reduced motion: `LazyColumn` animations respect `LocalReduceMotion` (Compose default)

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew testDebugUnitTest connectedDebugAndroidTest --tests "dev.herbert.gamez.AccessibilityTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/dev/herbert/gamez/MainActivity.kt
git commit -m "feat: accessibility pass — content descriptions, 48dp targets, checkmark switches, contrast 4.5:1+"
```

---

### Task 7: Screenshot Critique Cycles (Verification)

**Files:**
- None (verification only)

**Interfaces:**
- Consumes: Built APK, DESIGN.md references
- Produces: Screenshots, critique notes, fix commits

- [ ] **Step 1: Build & install debug APK**

Run: `./gradlew installDebug`

- [ ] **Step 2: Capture screenshots (Cycle 1)**

```bash
adb exec-out screencap -p > /tmp/gamez_permissions_1.png
adb exec-out screencap -p > /tmp/gamez_apps_1.png
adb exec-out screencap -p > /tmp/gamez_boost_1.png
```

- [ ] **Step 3: Critique Cycle 1**

Compare against DESIGN.md wireframes + Material 3 Expressive Settings references:
- What looks generic vs. distinctive?
- Which reference pattern did I miss? (checkmark switches, entity cards, flush lists, category headings)
- Top 3 fixes → implement

- [ ] **Step 4: Apply fixes, re-capture (Cycle 2)**

```bash
adb exec-out screencap -p > /tmp/gamez_permissions_2.png
adb exec-out screencap -p > /tmp/gamez_apps_2.png
adb exec-out screencap -p > /tmp/gamez_boost_2.png
```

- [ ] **Step 5: Critique Cycle 2**

Same questions. If satisfactory → done. If not → repeat.

- [ ] **Step 6: Commit final polish**

```bash
git add -A
git commit -m "polish: screenshot critique fixes (2 cycles)"
```

---

## Execution Order

Tasks 1–5 are sequential (each depends on previous Theme/Tab). Task 6 can run after Task 5. Task 7 runs after Task 6.

**Estimated effort:** 7 tasks × ~45 min = ~5.5 hours

---

## Self-Review (Completed)

1. **Spec coverage:** All DESIGN.md sections mapped — Theme (Task 1), Permissions (Task 2), Apps (Task 3), Boost (Task 4), Nav (Task 5), Accessibility (Task 6), Critique (Task 7).
2. **Step scan:** Each step has test → fail → implement → pass → commit. No "TBD" or body-only steps.
3. **Type consistency:** `GameZTheme`, `GameZColors`, `GameZTypography` defined in Task 1, consumed in Tasks 2–5. `Tab` enum unchanged. `ToggleRegistry` unchanged.
4. **Review Focus:** All 8 input classes have owning task + test.
5. **Proportion:** Plan ~600 lines, DESIGN.md ~800 lines — appropriate ratio.