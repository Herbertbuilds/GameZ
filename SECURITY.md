# Security policy

GameZ is a local-only app: it has no `INTERNET` permission, no analytics, and
no account system. Everything it does happens on your device.

## Reporting a vulnerability

Please do **not** open a public issue for security problems.

Use GitHub's private vulnerability reporting on this repository
(**Security → Report a vulnerability**). Include:

- what the issue is and whom it affects
- steps to reproduce
- the affected version (`versionName`) and Android version
- logs if relevant

You can expect an acknowledgement within a few days.

## What GameZ can do on your behalf

GameZ asks Shizuku for a shell (`uid 2000`) user service and runs the commands
needed to change the settings you enable. That code path is deliberately
small: `ShellUserService` receives a command string from the app process and
executes it through `/system/bin/sh`. Treat the Shizuku grant as equivalent to
giving this app an ADB shell.

The app never sends commands anywhere; there is no network code at all.

## Out of scope

- Settings that the device or vendor ignores or overwrites (reported as bugs,
  not vulnerabilities)
- Device firmware or Shizuku itself — report those to their maintainers
- Issues that require the attacker to already have physical access to an
  unlocked device with Shizuku granted
