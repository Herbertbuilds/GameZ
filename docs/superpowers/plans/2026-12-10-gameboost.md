# GameZ Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Shizuku gaming sidebar app: overlay panel in watched games, all settings snapshotted and auto-restored on game exit.

**Architecture:** Compose main activity (status/permissions/game picker/boost profile) + foreground service polling UsageStats, showing a draggable overlay handle/panel built from Views; a locked Shizuku shell engine applies/reverts toggle definitions from a registry.

**Tech Stack:** Kotlin, Jetpack Compose (template BOM), dev.rikka.shizuku api+provider 13.1.5, framework Views for overlay, SharedPreferences (no Room/Hilt).

**Spec:** docs/superpowers/specs/2026-12-10-gameboost-design.md

## Global Constraints

- Single-module app from AppTemplate; minSdk 26, targetSdk 37.
- Every toggled setting must be snapshotted before first apply and restorable to the exact prior value (absent key = delete).
- Gaming detection must revert on Home/exit even when the game was not launched by this app.
- No root-only claims (no overclock/thermal); USB-debugging toggles excluded.

## Review Focus

- Shizuku dies mid-session: restore attempt must fail soft, snapshot stays persisted for emergency restore.
- Quick app switch (chat/shade < 3 s) must not revert or flicker the sidebar.
- Game-to-game direct switch must restore old game's per-game commands (Game Mode, whitelist) before applying the new one.
- Overlay handle must stay on-screen across rotation/resize.
- Snapshot `"null"` sentinel must delete restored keys, not write the literal `null` where that would corrupt a setting (policy_control relies on delete).

---

### Task 1: Project + manifest + Shizuku wiring

**Files:**
- Modify: `app/build.gradle.kts` (shizuku 13.1.5 api+provider, junit test dep)
- Modify: `app/src/main/AndroidManifest.xml` (permissions, provider, FGS service specialUse)

- [ ] Add deps; manifest provider `rikka.shizuku.ShizukuProvider` authorities `${applicationId}.shizuku`.
- [ ] `./gradlew assembleDebug` compiles (stub MainActivity still).

### Task 2: Toggle registry + prefs + snapshot engine

**Files:**
- Create: `.../gameboost/Toggles.kt` (ToggleDef, categories, ~24 toggles)
- Create: `.../gameboost/Prefs.kt` (watched games, default profile, brightness, debounce, snapshot store)
- Create: `.../gameboost/ShizukuEngine.kt` (status/permission, locked shell exec, apply/revert/restore-all)
- Test: `app/src/test/.../ToggleRegistryTest.kt` (ids unique, setting keys not shared, default-on ids exist)

Interfaces: `ToggleDef(id,title,desc,category,defaultOn,experimental,settings,applyCmds,revertCmds,extraReads)`; `BoostEngine.applyToggle(id,ctx)`, `revertToggle(id,ctx)`, `restoreAllPersisted(ctx)`.

- [ ] Write registry test, run, see it fail (no registry yet), implement, pass.

### Task 3: Foreground service + overlay sidebar

**Files:**
- Create: `.../gameboost/GameService.kt` (FGS, UsageStats poll 600ms + dumpsys fallback, session state machine, overlay handle/panel views, master switch, restore-on-destroy)

- [ ] Compiles; handle draggable, panel switches call engine; debounce 3 s; rotation clamp.

### Task 4: Main activity UI

**Files:**
- Modify: `.../gameboost/MainActivity.kt` (Compose: Shizuku card, permissions card, start/stop, watched games picker, boost profile with brightness slider, emergency restore)

- [ ] Compiles; all buttons/intents wired; state survives recomposition via Prefs.

### Task 5: On-device verification

- [ ] Install APK, grant overlay/usage/notifications + Shizuku permission via UI.
- [ ] Start watching, launch jp.konami.pesam, confirm settings changed (zen_mode, low_power, animations, brightness).
- [ ] Open sidebar, flip one toggle off, confirm only it reverts.
- [ ] Home, wait > debounce, confirm all originals restored; screenshot sidebar.
