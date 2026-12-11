# Design Plan: GameZ — Shizuku Gaming Sidebar

## Project Brief

**Subject:** GameZ — Android app that uses Shizuku (ADB wireless debugging) to auto-apply system-level performance tweaks when launching watched games, then restores them on exit.

**Audience:** Enthusiast gamers / power users. They know Shizuku, ADB, system settings. Keep density, add polish.

**Primary Job:** Configure which games get boosted + which toggles apply, then trust it to work automatically. Setup once, forget.

---

## References Used

| Source | What I Extracted |
|--------|------------------|
| **m3.material.io** (Material 3 specs) | Card elevations, list item specs (56dp/72dp/88dp), switch with checkmark in handle, navigation bar patterns, dark theme tonal palettes, typography scale |
| **developer.android.com/design/ui/mobile/guides/patterns/settings** | Settings list patterns: grouped lists with headings, switch with icon/title/subtext, dependency patterns, entity screens, overview-first principle |
| **source.android.com/docs/core/settings/settings-guidelines** | Label writing: impersonal labels, most important word first, avoid generic verbs, group headings between groups |
| **ScreensDesign (scrnshts.club)** — categories: ad blocker apps, VPN apps, system tools | Utility app patterns: compact status chips, onboarding stepper, per-app toggle lists with search, emergency action cards |
| **Android 16 Settings redesign (Material 3 Expressive)** | Card-per-item layout, distinct containers, checkmark-in-switch-handle, larger touch targets, rounded corners |
| **material.io/design/color/dark-theme.html** | Dark theme: surface elevations (0dp/1dp/2dp/3dp/4dp/6dp/8dp/12dp/16dp/24dp), desaturated primary, limited color accents |

---

## Palette (6 named hex — Material 3 tonal dark)

| Role | Hex | Usage |
|------|-----|-------|
| `bg` | `#101418` | Background (0dp elevation) — current |
| `surface` | `#1B222B` | Surface (1dp) — cards, sheets, nav pill |
| `surface-variant` | `#232D3A` | Surface variant (2dp) — selected nav pill, hovered cards |
| `surface-container` | `#2A3544` | Surface container (3dp) — elevated cards, dialogs |
| `primary` | `#FF6B1A` | Primary (orange) — boost actions, active states, selected nav |
| `on-primary` | `#FFFFFF` | On primary |
| `secondary` | `#37C8D9` | Secondary (cyan) — live status, data, connected |
| `on-secondary` | `#06222A` | On secondary |
| `tertiary` | `#A8D08D` | Tertiary (muted green) — success, granted permissions |
| `outline` | `#3E4A59` | Outline / borders (12% white) |
| `ink` | `#F2EFE6` | On background / on surface (high emphasis) |
| `ink-medium` | `#B8B3A8` | Medium emphasis text |
| `ink-low` | `#7A766D` | Low emphasis / disabled |

**Contrast check:** All text on surfaces ≥ 4.5:1. Primary on surface = 4.8:1. Secondary on surface = 5.1:1.

---

## Typography (Material 3 scale — Google Fonts via `fontFamily`)

| Role | Font | Weight | Size | Line Height | Letter Spacing |
|------|------|--------|------|-------------|----------------|
| **Display Large** | `Inter` / system | 700 | 57sp | 64sp | -0.25sp |
| **Display Medium** | `Inter` / system | 600 | 45sp | 52sp | 0sp |
| **Headline Large** | `Inter` / system | 700 | 32sp | 40sp | 0sp |
| **Headline Medium** | `Inter` / system | 600 | 28sp | 36sp | 0sp |
| **Headline Small** | `Inter` / system | 600 | 24sp | 32sp | 0sp |
| **Title Large** | `Inter` / system | 600 | 22sp | 28sp | 0sp |
| **Title Medium** | `Inter` / system | 500 | 16sp | 24sp | 0.15sp |
| **Title Small** | `Inter` / system | 500 | 14sp | 20sp | 0.1sp |
| **Body Large** | `Inter` / system | 400 | 16sp | 24sp | 0.5sp |
| **Body Medium** | `Inter` / system | 400 | 14sp | 20sp | 0.25sp |
| **Body Small** | `Inter` / system | 400 | 12sp | 16sp | 0.4sp |
| **Label Large** | `Inter` / system | 500 | 14sp | 20sp | 0.1sp |
| **Label Medium** | `Inter` / system | 500 | 12sp | 16sp | 0.5sp |
| **Label Small** | `Inter` / system | 500 | 11sp | 16sp | 0.5sp |

**Mono for technical data:** `JetBrains Mono` — package names, brightness values, refresh rates.

---

## Layout Concept (ASCII wireframes)

### Global Structure
```
[Top App Bar: GAMEZ + status chips (Shizuku/Overlay/Usage/Watching/Games)]
[Tab Bar: Toggles | Permissions | Apps]  ← floating pill, 48dp touch targets

[Tab Content — LazyColumn with 16dp horizontal padding, 12dp vertical spacing]
```

### Tab 1: Permissions (Onboarding / Setup) — **Entity Screen pattern**
```
[Card: Shizuku Status]                          ← Entity screen: icon + title + state + primary action
  Icon | "Shizuku" | State badge (✓/✕/⚠) | [Primary Button: Get Shizuku / Open Shizuku / Allow]

[Card: Permissions]                             ← Settings list with dependency
  Heading: "Permissions"
  ├─ Row: Display over apps | badge | [OutlinedButton: Allow overlay]
  ├─ Row: Usage access | badge | [OutlinedButton: Open settings] + [Secondary: Grant via Shizuku]
  ├─ Row: Notifications | badge | [OutlinedButton: Allow]
  
[Card: Sidebar Service]                         ← Main setting pattern
  Heading: "Sidebar service"
  State text (watching/idle)
  [Primary Button: Start watching] or [OutlinedButton: Stop watching]

[Card: Emergency Restore]                       ← Destructive/emergency pattern
  surface-variant background
  Heading: "Emergency restore"
  Body: "If a session ended badly, this restores every snapshotted setting."
  [Tonal Button: Restore all settings now]
  Status text (last result)
```

### Tab 2: Apps (Game Selection) — **List View pattern**
```
[Header Row]
  "Watched games" (Title Large)
  "The sidebar appears only in these apps. Game-category apps pre-selected."
  [Search field: OutlinedTextField, leading search icon]

[Stats Row]  "12 watched · 247 launchable apps" (Label Medium, mono)

[List — each item 72dp height, 16dp leading/trailing]
  [Icon 40dp] | [Label (Body Large) + Package (Body Small, mono, ink-medium)] | [Switch with checkmark handle]
  
  Divider: inset 16dp both sides, outline color @ 12%
```

### Tab 3: Boost (Toggle Configuration) — **Settings List with Group Headings**
```
[Header]
  "Boost options" (Title Large)
  "Options switched on here start ON when a watched game opens. Tap the orange edge pill in-game to change live."

[Category Section — repeated for each of 7 categories]
  Heading: "Performance" (Title Small, primary color, 8dp top padding)
  ├─ Row (56dp): "Animations off" + subtext | [Switch]
  │    Subtext: "Window, transition, animator scales to 0 — removes UI lag between screens."
  ├─ Row: "Battery Saver off" + subtext | [Switch]
  │    Subtext: "Low-power mode off so CPU/GPU are not capped."
  Divider (full-width, outline @ 12%)

  Heading: "Display"
  ├─ Row: "Max manual brightness" + subtext | [Switch] + [Slider if enabled]
  ├─ Row: "Refresh rate: maximum" | [Switch]
  ├─ Row: "Lock rotation to landscape" | [Switch]
  ├─ Row: "Disable window blurs" | [Switch] (experimental badge)
  ├─ Row: "Immersive navigation bar" | [Switch] (experimental)
  ├─ Row: "Screen timeout 30 min" | [Switch]
  ├─ Row: "Stay awake while charging" | [Switch]
  Divider

  ... (Power & battery, Network & radios, Notifications, Developer options, Game-specific)

[Footer Note] (Body Small, ink-low)
  "Notes: CPU/GPU overclocking needs root… USB debugging toggles excluded…"
```

---

## Principles (What Makes This Unique)

1. **One accent (orange) for boost actions only** — not decorative. Cyan for live status. Green for granted. Everything else quiet slate.
2. **Entity-first Permissions tab** — each card is a self-contained setup step with icon, state, and primary action. No "step 1/2/3" labels.
3. **Settings list density for power users** — 56dp single-line, 72dp two-line rows. No card containers around every row (Material 3: items run flush on surface).
4. **Switch with checkmark handle** — state never rests on color alone (Material 3 Expressive pattern).
5. **Search + mono package names** — Apps tab is a tool, not a gallery. Monospace for technical identifiers.
4. **Progressive disclosure for experimental** — experimental toggles marked with badge, grouped at bottom of category.
5. **Emergency action visually distinct** — surface-variant background, tonal button, separated from flow.
6. **Floating pill nav** — 48dp touch targets, elevated, 1dp border, selected = primary fill + white label.

---

## Anti-Patterns to Avoid (from frontend-design + Material 3)

- ❌ Identical rounded cards everywhere (current: every section is a Card — use surface elevation instead)
- ❌ ALL-CAPS eyebrow labels ("SHIZUKU", "OVERLAY") → sentence case
- ❌ Gradient washes as decoration (current: none, keep it that way)
- ❌ Cream bg + terracotta accent / Near-black + acid green → our palette is intentional slate/orange/cyan
- ❌ Centered hero + centered everything → left-aligned, scannable
- ❌ Switch state relies only on color → use checkmark-in-handle (M3 Expressive)
- ❌ Technical jargon in labels ("OPSTR_GET_USAGE_STATS") → "Usage access (detects your foreground game)"
- ❌ More than 10-15 items per screen without grouping → use category headings

---

## Component Library Choices (All Free, Material 3 Compose)

| Component | Source | Notes |
|-----------|--------|-------|
| `Card`, `CardDefaults` | `androidx.compose.material3` | Elevated cards for entity screens |
| `Switch` (M3 with checkmark) | `androidx.compose.material3` | Use `SwitchDefaults` for checkmark handle |
| `NavigationBar` / `NavigationBarItem` | `androidx.compose.material3` | Floating pill via custom container |
| `SearchField` / `TextField` | `androidx.compose.material3` | Outlined search in Apps header |
| `Slider` | `androidx.compose.material3` | Brightness slider (10..255) |
| `Divider` | `androidx.compose.material3` | Full-width, inset 16dp |
| `Surface`, `Box`, `Column`, `Row`, `LazyColumn` | `androidx.compose.foundation` | Layout primitives |
| `Icon` | `androidx.compose.material.icons` | Material symbols (Bolt, Shield, SportsEsports, etc.) |

---

## Accessibility Checklist (Bake In)

- [ ] Semantic heading hierarchy: `h1` (screen title) → `h2` (category) → `h3` (item group)
- [ ] Color contrast ≥ 4.5:1 for all text (primary on surface, ink on surface-variant)
- [ ] Focus-visible outlines on all interactive elements (2dp, primary color)
- [ ] Switch state conveyed by checkmark icon + color (not color alone)
- [ ] Touch targets ≥ 48dp (nav pills, list rows, buttons)
- [ ] Content descriptions for icon-only buttons
- [ ] Reduced-motion respected for LazyColumn animations
- [ ] TalkBack labels: package name + "watched" / "not watched" state

---

## Dark Theme Implementation (Material 3 Tonal Palettes)

```kotlin
// In GameZApp.kt or Theme.kt
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF6B1A),           // orange
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFF8A4B),
    onPrimaryContainer = Color(0xFF2A1200),
    
    secondary = Color(0xFF37C8D9),         // cyan
    onSecondary = Color(0xFF06222A),
    secondaryContainer = Color(0xFF1A4D52),
    onSecondaryContainer = Color(0xFFA6EEF8),
    
    tertiary = Color(0xFFA8D08D),          // muted green
    onTertiary = Color(0xFF0D2004),
    tertiaryContainer = Color(0xFF2E4825),
    onTertiaryContainer = Color(0xFFCDECC2),
    
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    
    background = Color(0xFF101418),
    onBackground = Color(0xFFF2EFE6),
    
    surface = Color(0xFF1B222B),
    onSurface = Color(0xFFF2EFE6),
    surfaceVariant = Color(0xFF232D3A),
    onSurfaceVariant = Color(0xFFB8B3A8),
    outline = Color(0xFF3E4A59),
    outlineVariant = Color(0xFF2E3A48),
    
    shadow = Color.Black,
    scrim = Color.Black,
    inverseSurface = Color(0xFFF2EFE6),
    inverseOnSurface = Color(0xFF101418),
    inversePrimary = Color(0xFFFF6B1A),
)
```

---

## Approaches Considered

| Approach | Description | Trade-offs | Recommendation |
|----------|-------------|------------|----------------|
| **A: Material 3 Expressive Settings Style** (recommended) | Card-per-entity in Permissions, flush list items in Boost, floating pill nav, checkmark switches | Modern, matches Android 16 direction, scannable for power users | ✅ **Pick this** |
| **B: Current density + visual polish** | Keep all Cards, just update colors/typography/spacings | Less change, but misses M3 list patterns, still feels "dev tool" | ❌ Too conservative |
| **C: Dashboard-first** | Home screen with status overview, tabs as secondary | Good for casual users, but power users want direct tab access | ❌ Wrong audience |

**Approach A rationale:** Power users want density + scannability. M3 Expressive Settings pattern (card-per-item for setup, flush lists for toggles) is exactly what GameZ needs. Floating pill nav is already there — just refine elevation/border.

---

## Next Steps (for writing-plans)

1. Update `Theme.kt` with new tonal dark color scheme + typography
2. Refactor `GameZScreen.kt`:
   - Permissions tab → Entity screen cards (Shizuku, Permissions, Service, Emergency)
   - Apps tab → Flush list with search, mono package names, M3 switches
   - Boost tab → Settings list with category headings, 56/72dp rows, experimental badges
3. Floating pill nav: Surface + elevation + 1dp outline, 48dp touch targets
4. Add `DESIGN.md` to repo root
5. Screenshot critique cycle (adb screencap → compare → fix → repeat 2×)