package dev.herbert.gamez

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.ServiceConnection
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.view.Display
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import rikka.shizuku.Shizuku

enum class ShizukuStatus { NOT_INSTALLED, NOT_RUNNING, DENIED, GRANTED }

object BoostEngine {
    const val REQUEST_CODE = 1001

    private val lock = Any()
    private val bindLock = Any()

    @Volatile private var appContext: Context? = null
    @Volatile private var shellService: IShellService? = null
    @Volatile private var initialized = false
    @Volatile private var bindLatch = CountDownLatch(0)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val svc: IShellService? = binder?.let { IShellService.Stub.asInterface(it) }
            shellService = svc
            bindLatch.countDown()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
        }
    }

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        try {
            Shizuku.addBinderDeadListener { shellService = null }
        } catch (e: Exception) {
        }
        try {
            Shizuku.addBinderReceivedListenerSticky { bindAsync() }
        } catch (e: Exception) {
        }
    }

    private fun userServiceArgs(context: Context): Shizuku.UserServiceArgs =
        Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("service")
            .debuggable((context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
            .version(1)

    fun bindAsync() {
        val ctx = appContext ?: return
        if (shellService != null) return
        try {
            Shizuku.bindUserService(userServiceArgs(ctx), serviceConnection)
        } catch (e: Exception) {
        }
    }

    /** Binds if needed and waits briefly for the callback. Must not be called on the main thread. */
    fun ensureBoundBlocking(timeoutMs: Long = 5_000): Boolean {
        if (shellService != null) return true
        val ctx = appContext ?: return false
        if (status(ctx) != ShizukuStatus.GRANTED) return false
        if (Looper.myLooper() == Looper.getMainLooper()) {
            bindAsync()
            return false
        }
        val latch: CountDownLatch
        synchronized(bindLock) {
            if (shellService != null) return true
            latch = CountDownLatch(1)
            bindLatch = latch
            try {
                Shizuku.bindUserService(userServiceArgs(ctx), serviceConnection)
            } catch (e: Exception) {
                return false
            }
        }
        return try {
            latch.await(timeoutMs, TimeUnit.MILLISECONDS) && shellService != null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    fun isShellBound(): Boolean = shellService != null

    fun status(context: Context): ShizukuStatus {
        val installed = try {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
        if (!installed) return ShizukuStatus.NOT_INSTALLED
        val running = try {
            Shizuku.pingBinder()
        } catch (e: Exception) {
            false
        }
        if (!running) return ShizukuStatus.NOT_RUNNING
        val granted = try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            return ShizukuStatus.NOT_RUNNING
        }
        return if (granted) ShizukuStatus.GRANTED else ShizukuStatus.DENIED
    }

    fun requestPermission() {
        try {
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (e: Exception) {
            // Shizuku not running / binder dead — status UI tells the user what to do.
        }
    }

    fun addPermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.addRequestPermissionResultListener(listener)
        } catch (e: Exception) {
        }
    }

    fun removePermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.removeRequestPermissionResultListener(listener)
        } catch (e: Exception) {
        }
    }

    fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    /** Runs one shell command via the Shizuku user service (shell uid). "" on failure. */
    fun execSync(command: String): String {
        synchronized(lock) {
            repeat(2) {
                val svc = shellService ?: run {
                    ensureBoundBlocking()
                    shellService
                } ?: return ""
                try {
                    return svc.exec(command) ?: ""
                } catch (e: Exception) {
                    // Binder died (Shizuku restarted etc.) — drop and rebind once.
                    shellService = null
                }
            }
            return ""
        }
    }

    fun execEach(commands: List<String>): String =
        commands.joinToString("\n") { execSync(it).trim() }.trim()

    /** Captures current values for every setting/extra read of [def] that is not already captured. */
    fun ensureSnapshot(store: SnapshotStore, def: ToggleDef, ctx: ToggleContext) {
        val values = mutableMapOf<String, String>()
        for (write in def.settings) {
            if (store.get(write.snapshotKey) == null) {
                val out = execSync("settings get ${write.ns} ${write.key}").trim()
                values[write.snapshotKey] = out.ifEmpty { "null" }
            }
        }
        for (read in def.extraReads) {
            val key = read.snapshotKey(def.id)
            if (store.get(key) == null) {
                values[key] = execSync(read.cmd(ctx)).trim()
            }
        }
        if (values.isNotEmpty()) store.putAll(values)
    }

    fun applyToggle(store: SnapshotStore, def: ToggleDef, ctx: ToggleContext): String {
        ensureSnapshot(store, def, ctx)
        store.saveLastContext(ctx)
        store.addActive(def.id)
        val commands = def.settings.map { w ->
            "settings put ${w.ns} ${w.key} ${shellQuote(w.value(ctx))}"
        } + def.applyCmds(ctx)
        return execEach(commands)
    }

    fun revertToggle(store: SnapshotStore, def: ToggleDef, ctx: ToggleContext): String {
        val snapshot = store.all()
        val commands = mutableListOf<String>()
        for (write in def.settings) {
            val saved = snapshot[write.snapshotKey] ?: "null"
            if (saved == "null") {
                commands.add("settings delete ${write.ns} ${write.key}")
            } else {
                commands.add("settings put ${write.ns} ${write.key} ${shellQuote(saved)}")
            }
        }
        commands.addAll(def.revertCmds(ctx, snapshot))
        val out = execEach(commands)
        val keys = def.settings.map { it.snapshotKey } +
            def.extraReads.map { it.snapshotKey(def.id) }
        store.removeKeys(keys)
        store.removeActive(def.id)
        return out
    }

    fun applyAll(store: SnapshotStore, ids: Collection<String>, ctx: ToggleContext): String =
        ids.mapNotNull { ToggleRegistry.byId(it) }
            .joinToString("\n") { applyToggle(store, it, ctx) }

    fun revertAll(store: SnapshotStore, ids: Collection<String>, ctx: ToggleContext): String =
        ids.mapNotNull { ToggleRegistry.byId(it) }
            .sortedByDescending { it.restorePriority }
            .joinToString("\n") { revertToggle(store, it, ctx) }

    /** Restores whatever a previous (possibly dead) session left in the snapshot store. */
    fun restoreAllPersisted(context: Context): String {
        val store = SnapshotStore(context)
        val ids = store.activeToggleIds
        val ctx = store.lastContext()
        if (ctx == null || ids.isEmpty()) {
            store.clearAll()
            return "Nothing to restore."
        }
        val out = revertAll(store, ids, ctx)
        store.clearAll()
        return if (out.isBlank()) "Restored ${ids.size} option(s)." else out
    }

    fun grantUsageAccessViaShizuku(context: Context): String {
        val pkg = context.packageName
        return execSync(
            "pm grant $pkg android.permission.PACKAGE_USAGE_STATS; " +
                "cmd appops set $pkg GET_USAGE_STATS allow; " +
                "cmd appops set $pkg SYSTEM_ALERT_WINDOW allow"
        ).trim()
    }

    fun maxRefreshRateString(context: Context): String {
        // dumpsys reports the panel's full supported range even when a game
        // has pinned the display to a lower mode (in that state
        // Display.getSupportedModes() only reports the current 60Hz mode).
        val out = execSync("dumpsys display | grep -m1 -o 'supportedRefreshRates \\[[^]]*\\]'")
        val rates = Regex("""supportedRefreshRates \[([^\]]*)]""")
            .find(out)?.groupValues?.get(1)
            ?.split(',')
            ?.mapNotNull { it.trim().toFloatOrNull() }
        val maxShell = rates?.maxOrNull()
        if (maxShell != null && maxShell > 0f) return formatRate(maxShell)

        val dm = context.getSystemService(DisplayManager::class.java) ?: return "60.0"
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return "60.0"
        val maxFps: Float = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display.supportedModes.maxOfOrNull { it.refreshRate } ?: display.refreshRate
        } else {
            @Suppress("DEPRECATION") display.refreshRate
        }
        return formatRate(maxFps)
    }

    private fun formatRate(value: Float): String =
        if (value == value.toInt().toFloat()) "${value.toInt()}.0" else value.toString()

}
