<img src="https://capsule-render.vercel.app/api?type=waving&height=180&color=0:00ff9c,100:0d1117&text=GameZ&fontColor=0d1117&fontSize=54&fontAlign=50&fontAlignY=38&desc=Swipe%20in.%20Boost.%20Leave%20the%20game%20and%20everything%20is%20put%20back.&descSize=16&descAlignY=60" width="100%" alt="GameZ" />

<div align="center">

![Android](https://img.shields.io/badge/Android-0d1117?style=for-the-badge&logo=android&logoColor=00ff9c)
![Kotlin](https://img.shields.io/badge/Kotlin-0d1117?style=for-the-badge&logo=kotlin&logoColor=00ff9c)
![Shizuku](https://img.shields.io/badge/Shizuku-no_root-00ff9c?style=for-the-badge&labelColor=0d1117)
![minSdk](https://img.shields.io/badge/minSdk-26-00ff9c?style=for-the-badge&labelColor=0d1117)
![License](https://img.shields.io/badge/license-Apache--2.0-00ff9c?style=for-the-badge&labelColor=0d1117)
[![Build](https://github.com/Herbertbuilds/GameZ/actions/workflows/build.yml/badge.svg)](https://github.com/Herbertbuilds/GameZ/actions/workflows/build.yml)

</div>

A Shizuku-powered gaming boost sidebar for Android. Open a game, swipe in from the right edge, and GameZ applies the settings you chose. When you leave the game, it puts every one of them back.

**No root. No telemetry. No `INTERNET` permission.**

| Permissions | Toggles | Games |
|---|---|---|
| ![Permissions tab](docs/screenshots/permissions.png) | ![Toggles tab](docs/screenshots/boost.png) | ![Games tab](docs/screenshots/games.png) |

![In-game sidebar](docs/screenshots/sidebar.jpg)

## How it works

1. GameZ watches which app is in the foreground (via Usage Access).
2. When one of your watched games opens, it applies your selected boost toggles through a Shizuku user service that runs as the shell user (`uid 2000`).
3. Every value is **snapshotted before it is written**.
4. Everything is restored when the game leaves the foreground, when you stop the service, or from **Emergency restore** if something goes wrong.

During play, swipe in from the right edge and the boost panel slides out. A slim orange grabber bar marks the strip. Nothing else is drawn over the game, and the strip only takes touches in that one narrow column.

## Boost toggles

Change them in the **Toggles** tab. Tagged `default` are on out of the box, everything else starts off. `experimental` ones are vendor specific or carry a trade-off.

<details>
<summary><b>Performance</b></summary>

- Animations off, with window, transition and animator scales set to 0 `default`
- Battery Saver off, which clears low-power and the sticky flag `default`
- Free RAM on game start, a one-shot `am kill-all` when a session starts
- Samsung CPU responsiveness `experimental`
- Thermal throttle unlock, which stops thermal downclocking so the phone runs hotter `experimental`

</details>

<details>
<summary><b>Display</b></summary>

- Max manual brightness, with a brightness slider in-app `default`
- Refresh rate: maximum, with peak and min set to the panel's highest rate `default`
- Lock rotation to landscape `default`
- Show FPS, a small non-interactive counter in the corner while a game runs
- Disable window blurs
- Immersive navigation bar `experimental`
- Screen timeout 30 min, which only raises a shorter timeout
- Stay awake while charging
- Render at 540p, which renders at 75% and scales density to match `experimental`

</details>

<details>
<summary><b>Power and battery</b></summary>

- Adaptive Battery off
- Cached-apps freezer off
- Data Saver off

</details>

<details>
<summary><b>Network and radios</b></summary>

- Wi-Fi on (can pick a worse network than mobile data)
- Mobile data off (risky for online games if Wi-Fi drops)

</details>

<details>
<summary><b>Notifications</b></summary>

- Do Not Disturb, using an alarms-only profile `default`
- Heads-up popups off `default`

</details>

<details>
<summary><b>Developer options</b></summary>

- Disable HW overlays `experimental`
- 4x MSAA in OpenGL games `experimental`
- Fixed performance mode `experimental`

</details>

<details>
<summary><b>Game-specific (per game)</b></summary>

- Android Game Mode: Performance `default`
- Render scale 80% `experimental`
- Game: battery unrestricted
- ANGLE graphics driver `experimental`

Per-game toggles are applied again a few seconds after the game takes focus, because some vendors (notably Samsung Game Booster) rewrite their interventions at launch.

</details>

## Requirements

- Android 8.0+ (API 26+). Tested on an arm64 device running Android 17.
- [Shizuku](https://shizuku.rikka.app/) installed and running.
- Overlay, Usage Access and notification permissions.
- No root required.

## Install

1. Download the latest APK from [Releases](../../releases).
2. Allow installation from your browser or file manager.
3. Open GameZ and follow the permission cards.

> [!NOTE]
> Prebuilt APKs are **debug-signed**. They install and run, but Android treats them as debug builds and they are not Play Store ready. Build your own release with your own keystore if you need that.

## First-time setup

1. Install and start Shizuku (wireless debugging or ADB).
2. In GameZ, grant **Shizuku access**, **Display over apps**, **Usage access** and **Notifications**. The Usage Access row can also be granted via Shizuku.
3. Turn on the toggles you want in the **Toggles** tab.
4. Pick your games in the **Games** tab. Games that Android classifies as games are listed automatically. Use **Add game** for anything missing.

   <img src="docs/screenshots/add-game.png" width="300" alt="Add game picker">

5. Start the sidebar service. It starts when the app opens and after reboot, or use the **GameZ sidebar** Quick Settings tile.

When a watched game is in front, swipe in from the right edge to open the panel, flip the master switch, or change toggles live. Tap **✕** to close the panel. The strip stays there until you leave the game.

## Safety and restore

- Each setting is read and stored in `shared_prefs/snapshot.xml` before it is written. The store survives process death, so a crash does not strand your device in a boosted state.
- Leaving the game restores every applied value after a short debounce.
- **Restore all settings now** reverts everything immediately, including a previous session's leftovers.
- The service stops when you remove the app from recents (it restores first), or when you press **Stop watching**.

Some settings are inherently visible: brightness, rotation, resolution, animation speed and DND change while a session is active and go back afterwards. That's expected, not a bug.

## Permissions

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | The edge swipe strip, boost panel and FPS counter |
| `PACKAGE_USAGE_STATS` | Detect which app or game is in the foreground |
| `POST_NOTIFICATIONS` | Foreground service notification and status actions |
| `FOREGROUND_SERVICE` / `SPECIAL_USE` | Keep watching while a game runs |
| `RECEIVE_BOOT_COMPLETED` | Restart the watcher after a reboot |
| `QUERY_ALL_PACKAGES` | List installed apps and games in the Games and Add-game pickers |
| `moe.shizuku.manager.permission.API_V23` | Talk to Shizuku |

There is **no `INTERNET` permission**, no analytics and no account system. Nothing leaves the device.

## Build from source

Requirements: JDK 21, Android SDK platform **37.2**, build-tools **37.0.0**.

```bash
./gradlew test            # unit tests, no device needed
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug    # with a device attached
```

The Gradle wrapper (9.9.3) and all dependencies come from Maven Central and Google's Maven repository. `local.properties` is intentionally ignored, so point `ANDROID_HOME` at your SDK or create the file with its path.

Release builds are currently unsigned:

```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release-unsigned.apk
```

## Project layout

```text
app/src/main/kotlin/dev/herbert/gamez/
  MainActivity.kt        Compose UI (Permissions, Toggles, Games)
  Theme.kt               Material 3 theme and tokens
  Toggles.kt             toggle registry: ids, descriptions, apply/revert rules
  GameService.kt         foreground watcher, edge swipe panel, FPS meter, session loop
  ShizukuEngine.kt       Shizuku binding, snapshot store, apply/revert engine
  ShellUserService.kt    Shizuku user service that executes shell commands
  GameZTileService.kt    Quick Settings tile
  GameZBootReceiver.kt   boot auto-start
  Prefs.kt               user prefs and snapshot storage
app/src/test/            JVM unit tests for the toggle registry and parsers
docs/screenshots/        README images
```

## Tests

```bash
./gradlew test
```

The tests cover toggle id uniqueness, duplicate setting keys, default selection sanity and the per-game output parsers. CI runs them on every push and pull request.

## Known limitations

- **Vendor dependent.** Some settings are ignored or rewritten by OEM firmware. Samsung Game Booster re-enables auto-rotate several seconds after a landscape game closes. GameZ re-asserts the saved rotation a few times, but the OEM can still win that race.
- **Per-game toggles** (`cmd game …`) only work where the game and device support them. The panel reports "not supported" when the command fails.
- **Thermal unlock and 540p rendering** are experimental and visibly change what the phone does. Read the descriptions.
- **Refresh rate** reads the panel's supported range from `dumpsys display`, because games often pin the display to 60 Hz while running.
- **Single device tested.** Behaviour on other vendors may differ. Bug reports with device details are welcome.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). For security issues, please use GitHub's private vulnerability reporting, not a public issue (see [SECURITY.md](SECURITY.md)).

## License

Apache License 2.0. See [LICENSE](LICENSE).

The header wordmark uses **Bebas Neue** by Dharma Type, licensed under the SIL Open Font License 1.1. See [licenses/BebasNeue-OFL.txt](licenses/BebasNeue-OFL.txt).

> [!WARNING]
> GameZ is not affiliated with Shizuku, Rikka, Samsung or any game publisher. Changing system settings carries risk, so use it at your own discretion.

<div align="center">
<sub>Built by <a href="https://github.com/Herbertbuilds">Herbert Jantjies</a></sub>
</div>
