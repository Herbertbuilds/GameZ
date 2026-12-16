# GameZ

A Shizuku-powered gaming boost sidebar for Android. Open a game, swipe in from
the right edge, and GameZ applies the settings you chose — then puts every
one of them back when you leave the game.

No root. No telemetry. No `INTERNET` permission.

[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![minSdk 26](https://img.shields.io/badge/minSdk-26-brightgreen.svg)](app/build.gradle.kts)
[![Build](https://github.com/Herbertbuilds/GameZ/actions/workflows/build.yml/badge.svg)](https://github.com/Herbertbuilds/GameZ/actions/workflows/build.yml)

| Permissions | Toggles | Games |
|---|---|---|
| ![Permissions tab](docs/screenshots/permissions.png) | ![Toggles tab](docs/screenshots/boost.png) | ![Games tab](docs/screenshots/games.png) |

![In-game sidebar](docs/screenshots/sidebar.jpg)

## What it does

GameZ watches which app is in the foreground (via Usage Access). When one of
your watched games opens, it applies your selected boost toggles through a
Shizuku user service that runs as the shell user (`uid 2000`). Every value is
snapshotted *before* it is written, and restored when the game leaves the
foreground, when you stop the service, or from **Emergency restore** if
something goes wrong.

It is a sidebar in the sense that during play you swipe in from the right edge
of the screen and the boost panel slides out. A slim orange grabber bar marks
where the strip is; nothing else is drawn over the game, and the strip only
takes touches in that one narrow column.

## Boost toggles

All toggles can be changed in the **Toggles** tab. These start enabled by
default: Animations off, Battery Saver off, Max manual brightness, Refresh
rate: maximum, Lock rotation to landscape, Do Not Disturb, Heads-up popups
off, and Android Game Mode: Performance. Everything else starts off; ones
marked **experimental** are vendor specific or carry a trade-off.

**Performance**
- Animations off — window/transition/animator scales to 0
- Battery Saver off — clears low-power and the sticky flag
- Free RAM on game start — one-shot `am kill-all` when a session starts
- Samsung CPU responsiveness **experimental**
- Thermal throttle unlock **experimental** — stops thermal downclocking; runs hotter

**Display**
- Max manual brightness (with brightness slider in-app)
- Refresh rate: maximum — peak/min set to the panel's highest rate
- Lock rotation to landscape
- Show FPS — small non-interactive counter in the corner while a game runs
- Disable window blurs
- Immersive navigation bar **experimental**
- Screen timeout 30 min — only raises a shorter timeout
- Stay awake while charging
- Render at 540p **experimental** — renders at 75% and scales density to match

**Power & battery**
- Adaptive Battery off
- Cached-apps freezer off
- Data Saver off

**Network & radios**
- Wi-Fi on — can pick a worse network than mobile data
- Mobile data off — risky for online games if Wi-Fi drops

**Notifications**
- Do Not Disturb (alarms-only profile)
- Heads-up popups off

**Developer options**
- Disable HW overlays **experimental**
- 4x MSAA in OpenGL games **experimental**
- Fixed performance mode **experimental**

**Game-specific (per game)**
- Android Game Mode: Performance
- Render scale 80% **experimental**
- Game: battery unrestricted
- ANGLE graphics driver **experimental**

Per-game toggles are applied again a few seconds after the game takes focus,
because some vendors (notably Samsung Game Booster) rewrite their
interventions at launch.

## Requirements

- Android 8.0+ (API 26+), arm64 device tested on Android 17
- [Shizuku](https://shizuku.rikka.app/) installed and running
- Overlay, Usage Access, and notification permissions
- No root required

## Install

1. Download the latest APK from [Releases](../../releases).
2. Allow installation from your browser/file manager.
3. Open GameZ and follow the permission cards.

> Prebuilt APKs are **debug-signed**. They install and run, but Android treats
> them as debug builds and they are not Play Store ready. Build your own
> release with your own keystore if you need that.

## First-time setup

1. Install and start Shizuku (wireless debugging or ADB).
2. In GameZ, grant **Shizuku access**, **Display over apps**, **Usage access**,
   and **Notifications**. The Usage Access row can also be granted via Shizuku.
3. Turn on the toggles you want in the **Toggles** tab.
4. Pick your games in the **Games** tab. Games Android classifies as games are
   listed automatically; use **Add game** for anything missing.

   <img src="docs/screenshots/add-game.png" width="300" alt="Add game picker">

5. Start the sidebar service — it starts when the app opens and after reboot,
   or use the **GameZ sidebar** Quick Settings tile.

When a watched game is in front, swipe in from the right edge to open the
panel, flip the master switch, or change toggles live. Tap **✕** to close the
panel; the strip is there until you leave the game.

## Safety and restore

- Each setting is read and stored in `shared_prefs/snapshot.xml` before it is
  written. The store survives process death, so a crash does not strand your
  device in a boosted state.
- Leaving the game restores every applied value after a short debounce.
- **Restore all settings now** reverts everything immediately, including a
  previous session's leftovers.
- The service stops when you remove the app from recents (it restores first),
  or when you press **Stop watching**.

Some settings are inherently visible: brightness, rotation, resolution,
animation speed, and DND change while a session is active and go back
afterwards. That is expected, not a bug.

## Permissions

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | The edge swipe strip, boost panel and FPS counter |
| `PACKAGE_USAGE_STATS` | Detect which app/game is in the foreground |
| `POST_NOTIFICATIONS` | Foreground service notification and status actions |
| `FOREGROUND_SERVICE` / `SPECIAL_USE` | Keep watching while a game runs |
| `RECEIVE_BOOT_COMPLETED` | Restart the watcher after a reboot |
| `QUERY_ALL_PACKAGES` | List installed apps/games in the Games and Add-game pickers |
| `moe.shizuku.manager.permission.API_V23` | Talk to Shizuku |

There is **no `INTERNET` permission**, no analytics, and no account system.
Nothing leaves the device.

## Build from source

Requirements: JDK 21, Android SDK platform **37.2**, build-tools **37.0.0**.

```bash
./gradlew test            # unit tests, no device needed
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug    # with a device attached
```

The Gradle wrapper (9.9.3) and all dependencies come from Maven Central and
Google's Maven repository. `local.properties` is intentionally ignored; point
`ANDROID_HOME` or create it with your SDK path.

Release builds are currently unsigned:

```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release-unsigned.apk
```

## Project layout

```
app/src/main/kotlin/dev/herbert/gamez/
  MainActivity.kt      Compose UI (Permissions, Toggles, Games)
  Theme.kt             Material 3 theme and tokens
  Toggles.kt           Toggle registry: ids, descriptions, apply/revert rules
  GameService.kt       Foreground watcher, edge swipe panel, FPS meter, session loop
  ShizukuEngine.kt     Shizuku binding, snapshot store, apply/revert engine
  ShellUserService.kt  Shizuku user service that executes shell commands
  GameZTileService.kt  Quick Settings tile
  GameZBootReceiver.kt Boot auto-start
  Prefs.kt             User prefs and snapshot storage
app/src/test/          JVM unit tests for the toggle registry and parsers
docs/screenshots/      README images
```

## Tests

```bash
./gradlew test
```

The tests cover toggle id uniqueness, duplicate setting keys, default
selection sanity, and the per-game output parsers. CI runs them on every push
and pull request.

## Known limitations

- **Vendor dependent.** Some settings are ignored or rewritten by OEM firmware.
  Samsung Game Booster re-enables auto-rotate several seconds after a
  landscape game closes; GameZ re-asserts the saved rotation a few times, but
  the OEM can still win that race.
- **Per-game toggles** (`cmd game …`) only work where the game/device supports
  them. The panel reports "not supported" when the command fails.
- **Thermal unlock and 540p rendering** are experimental and visibly change
  what the phone does. Read the descriptions.
- **Refresh rate** reads the panel's supported range from `dumpsys display`,
  because games often pin the display to 60 Hz while running.
- **Single device tested.** Behaviour on other vendors may differ; bug reports
  with device details are welcome.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Security issues: please use GitHub's
private vulnerability reporting, not a public issue (see
[SECURITY.md](SECURITY.md)).

## License

Apache License 2.0 — see [LICENSE](LICENSE).

The header wordmark uses **Bebas Neue** by Dharma Type, licensed under the
SIL Open Font License 1.1 — see [licenses/BebasNeue-OFL.txt](licenses/BebasNeue-OFL.txt).


GameZ is not affiliated with Shizuku, Rikka, Samsung, or any game publisher.
Changing system settings carries risk; use it at your own discretion.
