# Contributing to GameZ

Thanks for taking a look. GameZ is a small, focused app; the most useful
contributions are bug reports with device details, new toggle ideas that can
be applied and **restored** safely, and fixes for vendor quirks.

## Before you start

- Read `README.md`, especially the safety model: every setting must be
  snapshotted before it is written and restored afterwards.
- A toggle is only acceptable if there is a reliable way to revert it.
  "Apply-only" toggles will not be merged unless they are truly one-shot
  (for example, killing cached background processes).
- Do not add dependencies that require root, telemetry, or the `INTERNET`
  permission.

## Build and test

Requirements: JDK 21, Android SDK 37.2, build-tools 37.0.0.

```bash
./gradlew test            # unit tests, no device needed
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug    # install on a connected device
```

Please run `./gradlew test` before opening a pull request. If you can, also
exercise the toggle on a real device and open/close a game to confirm the
setting is restored.

## Adding a toggle

1. Add a `ToggleDef` in `Toggles.kt`, in the right `Categories` block.
2. Provide either `settings` or `applyCmds` **and** the matching `revertCmds`.
   Use `extraReads` for values that are not simple settings keys.
3. Keep the title short and make the description say what will change and
   what the trade-off is.
4. Mark vendor-specific or risky options `experimental = true` and leave them
   off by default.
5. The registry test checks for duplicate ids and shared setting keys; run
   `./gradlew test`.

## Code style

- Kotlin, 4-space indentation, match the surrounding code.
- UI strings are currently inline (English only).
- Keep edits scoped; do not reformat unrelated files.

## Pull requests

- One topic per PR, with a clear explanation of the device(s) you tested on.
- Mention the Android version, vendor skin, and Shizuku version.
- Screenshots help for UI changes.
