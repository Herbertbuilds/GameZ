package dev.herbert.gamez

/** Everything a toggle needs to run in: the current game plus user choices. */
data class ToggleContext(
    val packageName: String,
    val uid: Int,
    val brightnessLevel: Int = 255,
    val maxRefreshRate: String = "90.0",
)

data class SettingWrite(val ns: String, val key: String, val value: (ToggleContext) -> String) {
    val snapshotKey: String get() = "settings:$ns:$key"
}

data class ExtraRead(val name: String, val cmd: (ToggleContext) -> String) {
    fun snapshotKey(toggleId: String): String = "extra:$toggleId:$name"
}

class ToggleDef(
    val id: String,
    val title: String,
    val desc: String,
    val category: String,
    val defaultOn: Boolean = false,
    val experimental: Boolean = false,
    val settings: List<SettingWrite> = emptyList(),
    val extraReads: List<ExtraRead> = emptyList(),
    val applyCmds: (ToggleContext) -> List<String> = { emptyList() },
    /** Receives the snapshot map captured before apply (keys as in SnapshotStore). */
    val revertCmds: (ToggleContext, Map<String, String>) -> List<String> = { _, _ -> emptyList() },
    /**
     * Restore order on session end: higher runs first, so a display-size change
     * snaps back before the smaller settings are put back one by one.
     */
    val restorePriority: Int = 0,
)

object Categories {
    const val PERFORMANCE = "Performance"
    const val DISPLAY = "Display"
    const val POWER = "Power & battery"
    const val NETWORK = "Network & radios"
    const val NOTIFICATIONS = "Notifications"
    const val DEVELOPER = "Developer options"
    const val GAME = "Game-specific (per game)"
    val ORDER = listOf(PERFORMANCE, DISPLAY, POWER, NETWORK, NOTIFICATIONS, DEVELOPER, GAME)
}

private fun sw(ns: String, key: String, value: String) = SettingWrite(ns, key) { value }
private fun swc(ns: String, key: String, value: (ToggleContext) -> String) = SettingWrite(ns, key, value)

/** "pkg current mode: standard, available ..." -> "standard" */
fun parseGameMode(listModesOut: String): String =
    Regex("""current mode:\s*(\w+)""").find(listModesOut)?.groupValues?.get(1) ?: "standard"

fun parseCustomScaling(listConfigsOut: String): String? =
    Regex("""Game Mode:4,Scaling:([0-9.]+)""").find(listConfigsOut)?.groupValues?.get(1)

fun parseCustomFps(listConfigsOut: String): String? =
    Regex("""Game Mode:4,Scaling:[0-9.]+,Use Angle:\w+,Fps:([0-9]*)""").find(listConfigsOut)
        ?.groupValues?.get(1)?.takeIf { it.isNotEmpty() && it != "0" }

/** AppOps get output may mention several modes; the applicable one is mentioned last. */
fun parseAppOpMode(out: String): String {
    val modes = listOf("allow", "ignore", "deny", "default")
    return modes.maxByOrNull { out.lastIndexOf(it) }
        ?.takeIf { out.lastIndexOf(it) >= 0 } ?: "default"
}

object ToggleRegistry {
    val all: List<ToggleDef> = listOf(

        // ---------- Performance ----------
        ToggleDef(
            id = "animations_off",
            title = "Animations off",
            desc = "Window, transition and animator scales to 0 — removes UI lag between screens.",
            category = Categories.PERFORMANCE,
            defaultOn = true,
            settings = listOf(
                sw("global", "window_animation_scale", "0"),
                sw("global", "transition_animation_scale", "0"),
                sw("global", "animator_duration_scale", "0"),
            ),
        ),
        ToggleDef(
            id = "battery_saver_off",
            title = "Battery Saver off",
            desc = "Low-power mode off (also clears the sticky flag) so the CPU/GPU are not capped.",
            category = Categories.PERFORMANCE,
            defaultOn = true,
            settings = listOf(
                sw("global", "low_power", "0"),
                sw("global", "low_power_sticky", "0"),
            ),
        ),
        ToggleDef(
            id = "free_ram",
            title = "Free RAM on game start",
            desc = "Closes cached background apps once when the session starts, freeing memory for the game. Apps reload when you go back.",
            category = Categories.PERFORMANCE,
            applyCmds = { listOf("am kill-all") },
        ),
        ToggleDef(
            id = "samsung_cpu_boost",
            title = "Samsung CPU responsiveness",
            desc = "Samsung's hidden enhanced-CPU-responsiveness flag. Plausible latency win, unproven; previous value restored after.",
            category = Categories.PERFORMANCE,
            experimental = true,
            extraReads = listOf(
                ExtraRead("enh") { "settings get global sem_enhanced_cpu_responsiveness" },
                ExtraRead("enh_typo") { "settings get global sem_enchanced_cpu_responsiveness" },
            ),
            applyCmds = {
                listOf(
                    "settings put global sem_enhanced_cpu_responsiveness 1",
                    "settings put global sem_enchanced_cpu_responsiveness 1",
                )
            },
            revertCmds = { _, snap ->
                val full = snap["extra:samsung_cpu_boost:enh"]?.trim()
                val legacy = snap["extra:samsung_cpu_boost:enh_typo"]?.trim()
                listOf(
                    if (full.isNullOrBlank() || full == "null") "settings delete global sem_enhanced_cpu_responsiveness"
                    else "settings put global sem_enhanced_cpu_responsiveness $full",
                    if (legacy.isNullOrBlank() || legacy == "null") "settings delete global sem_enchanced_cpu_responsiveness"
                    else "settings put global sem_enchanced_cpu_responsiveness $legacy",
                )
            },
        ),
        ToggleDef(
            id = "thermal_unlock",
            title = "Thermal throttle unlock",
            desc = "Reports no thermal pressure so the phone stops downclocking when warm. Real sustained FPS gain, but it runs hotter — use with care.",
            category = Categories.PERFORMANCE,
            experimental = true,
            applyCmds = { listOf("cmd thermalservice override-status 0") },
            revertCmds = { _, _ -> listOf("cmd thermalservice reset") },
        ),

        // ---------- Display ----------
        ToggleDef(
            id = "manual_brightness",
            title = "Max manual brightness",
            desc = "Auto-brightness off, manual level from the slider in the main app (default max).",
            category = Categories.DISPLAY,
            defaultOn = true,
            settings = listOf(
                sw("system", "screen_brightness_mode", "0"),
                swc("system", "screen_brightness") { it.brightnessLevel.toString() },
            ),
        ),
        ToggleDef(
            id = "refresh_max",
            title = "Refresh rate: maximum",
            desc = "Peak and minimum refresh rate set to the highest rate this screen supports.",
            category = Categories.DISPLAY,
            defaultOn = true,
            settings = listOf(
                swc("system", "peak_refresh_rate") { it.maxRefreshRate },
                swc("system", "min_refresh_rate") { it.maxRefreshRate },
            ),
        ),
        ToggleDef(
            id = "show_fps",
            title = "Show FPS",
            desc = "Small frame-rate counter in the corner while a game runs. Reads the frames actually presented by the display, so it shows the real in-game FPS.",
            category = Categories.DISPLAY,
            defaultOn = false,
        ),
        ToggleDef(
            id = "rotation_lock_landscape",
            title = "Lock rotation to landscape",
            desc = "Accelerometer rotation off, user rotation forced to landscape while gaming.",
            category = Categories.DISPLAY,
            defaultOn = true,
            settings = listOf(
                sw("system", "user_rotation", "1"),
                sw("system", "accelerometer_rotation", "0"),
            ),
        ),
        ToggleDef(
            id = "disable_window_blurs",
            title = "Disable window blurs",
            desc = "Developer option: no background blur rendering behind windows.",
            category = Categories.DISPLAY,
            settings = listOf(sw("global", "disable_window_blurs", "1")),
        ),
        ToggleDef(
            id = "immersive_nav",
            title = "Immersive navigation bar",
            desc = "Hide the navigation bar in games (policy_control). Swipe from the edge to reveal.",
            category = Categories.DISPLAY,
            experimental = true,
            settings = listOf(sw("global", "policy_control", "immersive.navigation=*")),
        ),
        ToggleDef(
            id = "screen_timeout_long",
            title = "Screen timeout 30 min",
            desc = "Raises the screen timeout to 30 minutes if it is shorter (never lowers a longer setting).",
            category = Categories.DISPLAY,
            extraReads = listOf(ExtraRead("current") { "settings get system screen_off_timeout" }),
            applyCmds = {
                listOf(
                    "cur=\$(settings get system screen_off_timeout); " +
                        "case \"\$cur\" in ''|null) cur=30000;; esac; " +
                        "[ \"\$cur\" -lt 1800000 ] && settings put system screen_off_timeout 1800000; true"
                )
            },
            revertCmds = { _, snap ->
                val previous = snap["extra:screen_timeout_long:current"]?.trim()
                if (previous.isNullOrBlank() || previous == "null") {
                    listOf("settings delete system screen_off_timeout")
                } else {
                    listOf("settings put system screen_off_timeout $previous")
                }
            },
        ),
        ToggleDef(
            id = "stay_awake_charging",
            title = "Stay awake while charging",
            desc = "Developer option: screen never sleeps on AC/USB power while gaming.",
            category = Categories.DISPLAY,
            settings = listOf(sw("system", "stay_on_while_plugged_in", "3")),
        ),
        ToggleDef(
            id = "render_resolution_540p",
            title = "Render at 540p",
            desc = "Renders at 540x1200 (75%) and upscales — big FPS gain in GPU-bound games. Density is scaled too, so the UI keeps its normal size. Restoring the display on exit can make the phone lag for a second.",
            category = Categories.DISPLAY,
            experimental = true,
            restorePriority = 10,
            extraReads = listOf(
                ExtraRead("size") { "wm size" },
                ExtraRead("density") { "wm density" },
            ),
            applyCmds = { listOf("wm size 540x1200", "wm density 169") },
            revertCmds = { _, snap ->
                val sizeOut = snap["extra:render_resolution_540p:size"].orEmpty()
                val densityOut = snap["extra:render_resolution_540p:density"].orEmpty()
                val previousSize = Regex("""Override size:\s*(\d+x\d+)""")
                    .find(sizeOut)?.groupValues?.get(1)
                val previousDensity = Regex("""Override density:\s*(\d+)""")
                    .find(densityOut)?.groupValues?.get(1)
                listOf(
                    if (previousSize != null) "wm size $previousSize" else "wm size reset",
                    if (previousDensity != null) "wm density $previousDensity" else "wm density reset",
                )
            },
        ),

        // ---------- Power & battery ----------
        ToggleDef(
            id = "adaptive_battery_off",
            title = "Adaptive Battery off",
            desc = "Stops the system throttling apps it predicts you will not use.",
            category = Categories.POWER,
            settings = listOf(sw("global", "adaptive_battery_management_enabled", "0")),
        ),
        ToggleDef(
            id = "cached_freezer_off",
            title = "Cached-apps freezer off",
            desc = "Freezer disabled: cached apps are not frozen (more RAM use, fewer restarts).",
            category = Categories.POWER,
            settings = listOf(sw("global", "cached_apps_freezer", "disabled")),
        ),
        ToggleDef(
            id = "data_saver_off",
            title = "Data Saver off",
            desc = "Background data restriction off so game services are not starved.",
            category = Categories.POWER,
            settings = listOf(sw("global", "restrict_background_data", "0")),
        ),

        // ---------- Network & radios ----------
        ToggleDef(
            id = "wifi_on",
            title = "Wi-Fi on",
            desc = "Enables Wi-Fi (restores its previous state). Leave off if mobile data is faster — this can pick a worse network.",
            category = Categories.NETWORK,
            extraReads = listOf(ExtraRead("wifi_on") { "settings get global wifi_on" }),
            applyCmds = { listOf("cmd wifi set-wifi-enabled enabled") },
            revertCmds = { _, snap ->
                val was = snap["extra:wifi_on:wifi_on"]?.trim()
                listOf("cmd wifi set-wifi-enabled ${if (was == "1") "enabled" else "disabled"}")
            },
        ),
        ToggleDef(
            id = "mobile_data_off",
            title = "Mobile data off",
            desc = "Forces data onto Wi-Fi and stops 4G/5G radio switching mid-game. Risky for online games if Wi-Fi drops.",
            category = Categories.NETWORK,
            extraReads = listOf(ExtraRead("mobile_data") { "settings get global mobile_data" }),
            applyCmds = { listOf("svc data disable") },
            revertCmds = { _, snap ->
                val was = snap["extra:mobile_data_off:mobile_data"]?.trim()
                listOf("svc data ${if (was == "1") "enable" else "disable"}")
            },
        ),

        // ---------- Notifications ----------
        ToggleDef(
            id = "dnd_on",
            title = "Do Not Disturb",
            desc = "Interruptions off (alarms-only profile) so popups/callers cannot break play.",
            category = Categories.NOTIFICATIONS,
            defaultOn = true,
            extraReads = listOf(ExtraRead("zen") { "settings get global zen_mode" }),
            applyCmds = { listOf("cmd notification set_dnd alarms") },
            revertCmds = { _, snap ->
                // zen_mode: 0 off, 1 priority, 2 none, 3 alarms
                val previous = snap["extra:dnd_on:zen"]?.trim()
                val target = when (previous) {
                    "1" -> "priority"
                    "2" -> "none"
                    "3" -> "alarms"
                    else -> "all"
                }
                listOf("cmd notification set_dnd $target")
            },
        ),
        ToggleDef(
            id = "heads_up_off",
            title = "Heads-up popups off",
            desc = "Notification banners do not slide over the game.",
            category = Categories.NOTIFICATIONS,
            defaultOn = true,
            settings = listOf(sw("global", "heads_up_notifications_enabled", "0")),
        ),

        // ---------- Developer options ----------
        ToggleDef(
            id = "disable_hw_overlays",
            title = "Disable HW overlays",
            desc = "Developer option: every window composed by the GPU. Can help some games, costs battery.",
            category = Categories.DEVELOPER,
            experimental = true,
            settings = listOf(sw("secure", "disable_hw_overlays", "1")),
        ),
        ToggleDef(
            id = "msaa_4x",
            title = "4x MSAA in OpenGL games",
            desc = "Developer option: force 4x anti-aliasing in OpenGL ES games (may cost FPS).",
            category = Categories.DEVELOPER,
            experimental = true,
            settings = listOf(sw("global", "enable_msaa", "1")),
        ),
        ToggleDef(
            id = "fixed_performance_mode",
            title = "Fixed performance mode",
            desc = "Developer/PowerManager fixed-performance mode for sustained frame pacing.",
            category = Categories.DEVELOPER,
            experimental = true,
            applyCmds = { listOf("cmd power set-fixed-performance-mode-enabled true") },
            revertCmds = { _, _ -> listOf("cmd power set-fixed-performance-mode-enabled false") },
        ),

        // ---------- Game-specific ----------
        ToggleDef(
            id = "game_mode_performance",
            title = "Android Game Mode: Performance",
            desc = "cmd game performance mode for this game where the game/device supports it; your previous mode is restored after.",
            category = Categories.GAME,
            defaultOn = true,
            extraReads = listOf(ExtraRead("modes") { "cmd game list-modes ${it.packageName}" }),
            applyCmds = { listOf("cmd game mode performance ${it.packageName}") },
            revertCmds = { ctx, snap ->
                val prev = parseGameMode(snap["extra:game_mode_performance:modes"].orEmpty())
                listOf("cmd game mode $prev ${ctx.packageName}")
            },
        ),
        ToggleDef(
            id = "render_scale_80",
            title = "Render scale 80%",
            desc = "Experimental: custom Game Mode downscales rendering to 80% for more FPS. Overrides Game Mode: Performance while on.",
            category = Categories.GAME,
            experimental = true,
            extraReads = listOf(
                ExtraRead("modes") { "cmd game list-modes ${it.packageName}" },
                ExtraRead("configs") { "cmd game list-configs ${it.packageName}" },
            ),
            applyCmds = { listOf("cmd game set --downscale 0.8 ${it.packageName}") },
            revertCmds = { ctx, snap ->
                val prev = parseGameMode(snap["extra:render_scale_80:modes"].orEmpty())
                if (prev == "custom") {
                    val configs = snap["extra:render_scale_80:configs"].orEmpty()
                    val scaling = parseCustomScaling(configs) ?: "1.0"
                    val fps = parseCustomFps(configs)
                    val parts = mutableListOf("cmd game set --downscale $scaling")
                    if (fps != null) parts.add("--fps $fps")
                    parts.add(ctx.packageName)
                    listOf(parts.joinToString(" "))
                } else {
                    listOf(
                        "cmd game reset ${ctx.packageName}",
                        "cmd game mode $prev ${ctx.packageName}",
                    )
                }
            },
        ),
        ToggleDef(
            id = "game_battery_unrestricted",
            title = "Game: battery unrestricted",
            desc = "Whitelists this game from Doze/battery optimisation and allows its background running.",
            category = Categories.GAME,
            defaultOn = true,
            extraReads = listOf(
                ExtraRead("whitelist") { "cmd deviceidle whitelist" },
                ExtraRead("run_bg") { "cmd appops get ${it.packageName} RUN_IN_BACKGROUND" },
                ExtraRead("run_any_bg") { "cmd appops get ${it.packageName} RUN_ANY_IN_BACKGROUND" },
                ExtraRead("start_fg") { "cmd appops get ${it.packageName} START_FOREGROUND" },
            ),
            applyCmds = { ctx ->
                listOf(
                    "cmd deviceidle whitelist +${ctx.packageName}",
                    "cmd appops set ${ctx.packageName} RUN_IN_BACKGROUND allow",
                    "cmd appops set ${ctx.packageName} RUN_ANY_IN_BACKGROUND allow",
                    "cmd appops set ${ctx.packageName} START_FOREGROUND allow",
                )
            },
            revertCmds = { ctx, snap ->
                val cmds = mutableListOf<String>()
                val wl = snap["extra:game_battery_unrestricted:whitelist"].orEmpty()
                // Entries look like "user,jp.konami.pesam,10218" — substring, not token, match.
                if (!wl.contains(ctx.packageName)) {
                    cmds.add("cmd deviceidle whitelist -${ctx.packageName}")
                }
                fun opCmd(extraName: String, op: String) {
                    val mode = parseAppOpMode(snap["extra:game_battery_unrestricted:$extraName"].orEmpty())
                    cmds.add("cmd appops set ${ctx.packageName} $op $mode")
                }
                opCmd("run_bg", "RUN_IN_BACKGROUND")
                opCmd("run_any_bg", "RUN_ANY_IN_BACKGROUND")
                opCmd("start_fg", "START_FOREGROUND")
                cmds
            },
        ),
        ToggleDef(
            id = "angle_driver",
            title = "ANGLE graphics driver (per game)",
            desc = "Experimental: routes this game through ANGLE (Vulkan-translated GL). Takes effect on next game launch; may break some games.",
            category = Categories.GAME,
            experimental = true,
            settings = listOf(
                swc("secure", "angle_gl_driver_selection_pkgs") { "${it.packageName}:angle" },
                sw("secure", "angle_gl_driver_selection_values", "angle"),
            ),
        ),
    )

    private val byIdMap: Map<String, ToggleDef> = all.associateBy { it.id }

    fun byId(id: String): ToggleDef? = byIdMap[id]

    fun defaultOnIds(): Set<String> = all.filter { it.defaultOn }.map { it.id }.toSet()

    fun forCategory(category: String): List<ToggleDef> = all.filter { it.category == category }
}
