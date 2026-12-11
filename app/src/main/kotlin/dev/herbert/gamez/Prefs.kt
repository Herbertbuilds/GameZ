package dev.herbert.gamez

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("gameboost", Context.MODE_PRIVATE)

    var watchedPackages: Set<String>
        get() = sp.getStringSet(KEY_WATCHED, emptySet()).orEmpty().toSet()
        set(v) { sp.edit().putStringSet(KEY_WATCHED, v).putBoolean(KEY_WATCHED_INIT, true).commit() }

    val watchedInitialized: Boolean get() = sp.getBoolean(KEY_WATCHED_INIT, false)

    fun seedWatched(pkgs: Set<String>) {
        if (!watchedInitialized) watchedPackages = pkgs
    }

    var defaultToggleIds: Set<String>
        get() {
            if (!sp.getBoolean(KEY_TOGGLES_INIT, false)) {
                val seeded = ToggleRegistry.defaultOnIds()
                sp.edit().putStringSet(KEY_DEFAULT_TOGGLES, seeded)
                    .putBoolean(KEY_TOGGLES_INIT, true).commit()
                return seeded
            }
            // Drop ids from toggles that no longer exist (removed in updates).
            return sp.getStringSet(KEY_DEFAULT_TOGGLES, emptySet()).orEmpty()
                .filter { ToggleRegistry.byId(it) != null }
                .toSet()
        }
        set(v) { sp.edit().putStringSet(KEY_DEFAULT_TOGGLES, v).putBoolean(KEY_TOGGLES_INIT, true).commit() }

    var brightnessLevel: Int
        get() = sp.getInt(KEY_BRIGHTNESS, 255).coerceIn(10, 255)
        set(v) { sp.edit().putInt(KEY_BRIGHTNESS, v.coerceIn(10, 255)).commit() }

    /** When true, the floating edge pill and panel are not shown during games. */
    var sidebarHidden: Boolean
        get() = sp.getBoolean(KEY_SIDEBAR_HIDDEN, false)
        set(v) { sp.edit().putBoolean(KEY_SIDEBAR_HIDDEN, v).commit() }

    /** How long a non-game app must stay foreground before boosts revert. */
    var debounceMs: Long
        get() = sp.getLong(KEY_DEBOUNCE, 3_000L)
        set(v) { sp.edit().putLong(KEY_DEBOUNCE, v).commit() }

    companion object {
        private const val KEY_WATCHED = "watched"
        private const val KEY_WATCHED_INIT = "watched_init"
        private const val KEY_DEFAULT_TOGGLES = "default_toggles"
        private const val KEY_TOGGLES_INIT = "toggles_init"
        private const val KEY_BRIGHTNESS = "brightness"
        private const val KEY_DEBOUNCE = "debounce_ms"
        private const val KEY_SIDEBAR_HIDDEN = "sidebar_hidden"
    }
}

/**
 * Persisted pre-session values. Written with commit() before a toggle is
 * applied, so a process death mid-game still leaves a restorable snapshot.
 * Value "null" means the setting key did not exist (restore = delete).
 */
class SnapshotStore(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("snapshot", Context.MODE_PRIVATE)

    fun all(): Map<String, String> =
        sp.all.filterKeys { it.startsWith("settings:") || it.startsWith("extra:") }
            .mapValues { it.value.toString() }

    fun get(key: String): String? = sp.getString(key, null)

    fun putAll(values: Map<String, String>) {
        val e = sp.edit()
        values.forEach { (k, v) -> e.putString(k, v) }
        e.commit()
    }

    fun removeKeys(keys: Collection<String>) {
        val e = sp.edit()
        keys.forEach { e.remove(it) }
        e.commit()
    }

    var activeToggleIds: Set<String>
        get() = sp.getStringSet(KEY_ACTIVE, emptySet()).orEmpty().toSet()
        set(v) { sp.edit().putStringSet(KEY_ACTIVE, v).commit() }

    fun addActive(id: String) { activeToggleIds = activeToggleIds + id }
    fun removeActive(id: String) { activeToggleIds = activeToggleIds - id }

    fun saveLastContext(ctx: ToggleContext) {
        sp.edit()
            .putString(KEY_LAST_PKG, ctx.packageName)
            .putInt(KEY_LAST_UID, ctx.uid)
            .putInt(KEY_LAST_BRIGHTNESS, ctx.brightnessLevel)
            .putString(KEY_LAST_REFRESH, ctx.maxRefreshRate)
            .commit()
    }

    fun lastContext(): ToggleContext? {
        val pkg = sp.getString(KEY_LAST_PKG, null) ?: return null
        return ToggleContext(
            packageName = pkg,
            uid = sp.getInt(KEY_LAST_UID, 0),
            brightnessLevel = sp.getInt(KEY_LAST_BRIGHTNESS, 255),
            maxRefreshRate = sp.getString(KEY_LAST_REFRESH, "90.0") ?: "90.0",
        )
    }

    fun clearAll() { sp.edit().clear().commit() }

    companion object {
        private const val KEY_ACTIVE = "active_ids"
        private const val KEY_LAST_PKG = "last_pkg"
        private const val KEY_LAST_UID = "last_uid"
        private const val KEY_LAST_BRIGHTNESS = "last_brightness"
        private const val KEY_LAST_REFRESH = "last_refresh"
    }
}
