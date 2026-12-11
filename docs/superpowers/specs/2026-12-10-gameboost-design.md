# GameZ design

Intent: a phone gaming booster for the owner's Samsung SM-A075F (Android 17)
that shows a sidebar while a chosen game is in the foreground. The sidebar
toggles Shizuku-powered performance options live. Leaving the game restores
every changed setting to its pre-session value.

Approach chosen (A): UsageStats foreground detection in a foreground service
+ TYPE_APPLICATION_OVERLAY sidebar + Shizuku shell (`settings`, `svc`, `cmd`)
for changes. Rejected: AccessibilityService detection (intrusive, fragile),
manual-launch-only (misses Home-button exits).

Snapshot/restore rule: before a toggle is applied for the first time in a
session, current values (`settings get`, `"null"` = key absent) are persisted
with commit(). Reverting a toggle restores exactly those (deleting keys that
were absent). Exiting a watched game (non-game foreground for 3 s debounce;
direct game-to-game switch restores then reapplies) restores all active
toggles and clears the snapshot. Service destroy / task-removed also restore.
An emergency Restore button in the main app restores from the persisted
snapshot even after process death.

Toggles are editable as the starting profile in the main app and live in the
sidebar. Full set in the plan. No root-only promises: CPU/GPU overclock and
thermal changes are not possible via Shizuku shell and are excluded, as are
USB-debugging toggles (would break the control channel mid-game).

Detection fallback: if UsageStats permission is missing, `dumpsys activity
activities` topResumedActivity via Shizuku, throttled.
