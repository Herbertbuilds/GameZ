# Changelog

## Unreleased

- New app header wordmark: condensed caps with an orange Z, a slanted orange
  stripe and a monospace "SHIZUKU · SYSTEM BOOST" subline, replacing the
  orange bolt tile. Uses Bebas Neue (SIL OFL, see `licenses/`).

## 1.1.0 — 2026-12-13

- The floating orange pill is gone. The in-game panel now opens by swiping in
  from a slim orange grabber at the right edge, so nothing else floats over the
  game. The strip only takes touches in its narrow column.
- The "Hide sidebar in games" switch was removed — the edge strip is discreet
  enough to always stay available.
- The in-game panel is sized from the current display rotation, so the restore
  button and switches stay on screen in landscape.
- The panel is anchored to the right edge it slides out from.
- New **Show FPS** toggle: a small, non-interactive frame-rate counter in the
  corner while a watched game runs. It counts frames the display actually
  presented (SurfaceFlinger per-layer TimeStats), so it reflects real in-game
  FPS rather than a target rate.
- Display settings are restored first when a game closes, so the resolution
  snaps back before the smaller tweaks. "Render at 540p" now warns that the
  switch back can lag the phone for a second.

## 1.0.0 — 2026-12-11

First public release.

- Material 3 Expressive UI (Permissions, Toggles, Games) and launcher icon.
- Shizuku-driven boost engine with snapshot/restore for every setting.
- 27 toggles across performance, display, battery, network, notifications,
  developer, and per-game categories.
- In-game floating pill and panel; optional "Hide sidebar in games".
- Games tab lists only games, with a search and "Add game" picker.
- Auto-start on launch and after reboot; Quick Settings tile.
- Emergency restore for leftover sessions.
