package dev.herbert.gamez

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class GameService : Service() {

    companion object {
        const val ACTION_STOP = "dev.herbert.gamez.STOP"
        const val ACTION_RESTORE = "dev.herbert.gamez.RESTORE"
        private const val CHANNEL_ID = "watching"
        private const val NOTIF_ID = 1

        @Volatile var isRunning = false
            private set

        fun startIntent(context: Context): Intent = Intent(context, GameService::class.java)
    }

    private lateinit var prefs: Prefs
    private lateinit var store: SnapshotStore
    private lateinit var wm: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    // --- session state (guarded by stateLock) ---
    private val stateLock = Any()
    private var currentGame: String? = null
    private var currentCtx: ToggleContext? = null
    private var selectedIds: MutableSet<String> = mutableSetOf()
    private var masterOn = false
    private var lastNonGameSince = 0L
    private var statusLine = "Open a watched game"

    // --- polling thread-only state ---
    @Volatile private var loopRunning = false
    private var loopThread: Thread? = null
    private var usageAllowedCached = false
    private var usageCheckedAt = 0L
    private var lastFallbackCheck = 0L

    // --- overlay (main thread only) ---
    private var edgeView: FrameLayout? = null
    private var edgeParams: WindowManager.LayoutParams? = null
    private var edgeAttached = false
    private var panelView: LinearLayout? = null
    private var panelScroll: ScrollView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelAttached = false
    private var panelStatus: TextView? = null
    private var masterSwitch: Switch? = null
    private var updatingUi = false
    private val panelRows = mutableListOf<Pair<String, Switch>>()
    private var shownGame: String? = null

    // --- FPS meter (main thread, backed by a sampling thread) ---
    private var fpsView: TextView? = null
    private var fpsParams: WindowManager.LayoutParams? = null
    private var fpsAttached = false
    private var fpsThread: Thread? = null
    @Volatile private var fpsRunning = false

    // ---------------- lifecycle ----------------

    override fun onCreate() {
        super.onCreate()
        BoostEngine.init(this)
        prefs = Prefs(this)
        store = SnapshotStore(this)
        wm = getSystemService(WindowManager::class.java)
        isRunning = true
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                worker.execute {
                    restoreCurrentSession()
                    mainHandler.post { stopSelf() }
                }
                return START_NOT_STICKY
            }
            ACTION_RESTORE -> {
                var game: String? = null
                var ctx: ToggleContext? = null
                var ids = emptySet<String>()
                synchronized(stateLock) {
                    game = currentGame
                    ctx = currentCtx
                    masterOn = false
                    ids = store.activeToggleIds.toSet()
                }
                val c = ctx ?: store.lastContext()
                if (c != null && ids.isNotEmpty()) {
                    val toRestore = ids
                    worker.execute {
                        BoostEngine.revertAll(store, toRestore, c)
                        setStatus("Boost restored by notification")
                        mainHandler.post { refreshPanel(); updateNotification() }
                    }
                }
                return START_STICKY
            }
            else -> {
                startForegroundCompat("Watching — open a watched game")
                ensureLoop()
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        loopRunning = false
        // Best-effort restore; the persisted snapshot also allows emergency restore later.
        val ctx = synchronized(stateLock) { currentCtx } ?: store.lastContext()
        val ids = store.activeToggleIds.toSet()
        if (ctx != null && ids.isNotEmpty()) {
            worker.execute { BoostEngine.revertAll(store, ids, ctx) }
        }
        mainHandler.post {
            stopFpsMeter()
            hidePanel()
            hideEdge()
        }
        worker.shutdown()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val ctx = synchronized(stateLock) { currentCtx } ?: store.lastContext()
        val ids = store.activeToggleIds.toSet()
        if (ctx != null && ids.isNotEmpty()) {
            worker.execute { BoostEngine.revertAll(store, ids, ctx) }
        }
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------------- session helpers ----------------

    private fun setStatus(text: String) {
        synchronized(stateLock) { statusLine = text }
    }

    private fun makeCtx(pkg: String): ToggleContext {
        val uid = try {
            packageManager.getApplicationInfo(pkg, 0).uid
        } catch (e: Exception) {
            0
        }
        return ToggleContext(
            packageName = pkg,
            uid = uid,
            brightnessLevel = prefs.brightnessLevel,
            maxRefreshRate = BoostEngine.maxRefreshRateString(this),
        )
    }

    private fun restoreCurrentSession() {
        var ctx: ToggleContext? = null
        synchronized(stateLock) {
            ctx = currentCtx
            currentGame = null
            masterOn = false
            lastNonGameSince = 0L
        }
        val c = ctx ?: store.lastContext() ?: return
        val ids = store.activeToggleIds.toSet()
        if (ids.isNotEmpty()) BoostEngine.revertAll(store, ids, c)
        setStatus("Open a watched game")
    }

    // ---------------- foreground detection ----------------

    private fun hasUsageAccess(now: Long): Boolean {
        if (now - usageCheckedAt < 10_000L) return usageAllowedCached
        usageCheckedAt = now
        usageAllowedCached = try {
            val appOps = getSystemService(android.app.AppOpsManager::class.java)
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    packageName,
                )
            }
            mode == android.app.AppOpsManager.MODE_ALLOWED
        } catch (e: Exception) {
            false
        }
        return usageAllowedCached
    }

    private fun foregroundViaUsageStats(now: Long): String? {
        val usm = getSystemService(UsageStatsManager::class.java) ?: return null
        return try {
            val events = usm.queryEvents(now - 20_000L, now) ?: return null
            val event = UsageEvents.Event()
            var last: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                ) {
                    last = event.packageName
                }
            }
            last
        } catch (e: Exception) {
            null
        }
    }

    private fun foregroundViaDumpsys(now: Long): String? {
        if (now - lastFallbackCheck < 2_500L) return null
        lastFallbackCheck = now
        val out = BoostEngine.execSync("dumpsys activity activities | grep -m1 topResumedActivity")
        return Regex("""topResumedActivity=\S+ ([\w.]+)/""").find(out)?.groupValues?.get(1)
    }

    private fun foregroundPackage(now: Long): String? =
        if (hasUsageAccess(now)) foregroundViaUsageStats(now) ?: foregroundViaDumpsys(now)
        else foregroundViaDumpsys(now)

    // ---------------- polling loop ----------------

    private fun ensureLoop() {
        if (loopThread?.isAlive == true) return
        loopRunning = true
        loopThread = Thread({
            while (loopRunning) {
                try {
                    tick()
                } catch (e: Exception) {
                    // Keep watching through transient failures.
                }
                try {
                    Thread.sleep(600)
                } catch (e: InterruptedException) {
                    break
                }
            }
        }, "gameboost-watcher").apply { isDaemon = true; start() }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val fg = foregroundPackage(now) ?: return
        val watched = prefs.watchedPackages

        if (fg in watched) {
            var prevCtx: ToggleContext? = null
            var newCtx: ToggleContext? = null
            var newSelected: Set<String> = emptySet()
            synchronized(stateLock) {
                if (currentGame != fg) {
                    prevCtx = currentCtx
                    newCtx = makeCtx(fg)
                    currentGame = fg
                    currentCtx = newCtx
                    masterOn = true
                    newSelected = prefs.defaultToggleIds
                        .filter { ToggleRegistry.byId(it) != null }.toSet()
                    selectedIds = newSelected.toMutableSet()
                    lastNonGameSince = 0L
                    statusLine = "Boost applied for ${labelFor(fg)}"
                } else {
                    lastNonGameSince = 0L
                }
            }
            val nc = newCtx
            if (nc != null) {
                val toApply = newSelected
                    .mapNotNull { ToggleRegistry.byId(it) }.toList()
                val pc = prevCtx
                worker.execute {
                    if (pc != null) {
                        val prevActive = store.activeToggleIds.toSet()
                        if (prevActive.isNotEmpty()) BoostEngine.revertAll(store, prevActive, pc)
                    }
                    val out = StringBuilder()
                    for (def in toApply) out.append(BoostEngine.applyToggle(store, def, nc)).append('\n')
                    val note = summarize(out.toString(), toApply.size)
                    setStatus(note)
                    mainHandler.post { refreshPanel(); updateNotification() }
                }
                // Samsung's Game Manager rewrites per-game interventions right
                // after a game takes focus, so re-apply the game-specific ones
                // once the session has settled. Idempotent; snapshots already
                // exist, and the guard stops it if the game already left.
                val gameDefs = toApply.filter { it.category == Categories.GAME }
                if (gameDefs.isNotEmpty()) {
                    mainHandler.postDelayed({
                        val stillActive = synchronized(stateLock) { currentGame == nc.packageName }
                        if (stillActive) {
                            worker.execute {
                                for (def in gameDefs) BoostEngine.applyToggle(store, def, nc)
                                mainHandler.post { updateNotification() }
                            }
                        }
                    }, 6_000)
                }
                mainHandler.post { updateNotification() }
            }
        } else {
            var expiredCtx: ToggleContext? = null
            synchronized(stateLock) {
                if (currentGame != null) {
                    if (lastNonGameSince == 0L) {
                        lastNonGameSince = now
                    } else if (now - lastNonGameSince >= prefs.debounceMs) {
                        expiredCtx = currentCtx
                        currentGame = null
                        currentCtx = null
                        masterOn = false
                        selectedIds = mutableSetOf()
                        lastNonGameSince = 0L
                        statusLine = "Open a watched game"
                    }
                }
            }
            val ec = expiredCtx
            if (ec != null) {
                worker.execute {
                    val ids = store.activeToggleIds.toSet()
                    val saved = store.all()
                    if (ids.isNotEmpty()) BoostEngine.revertAll(store, ids, ec)
                    // A landscape game re-enables auto-rotate ~8s after it
                    // closes, overwriting our restore. Re-assert the rotation
                    // snapshot a few times; abort if a new game took focus.
                    if (ids.contains("rotation_lock_landscape")) {
                        val accel = saved["settings:system:accelerometer_rotation"]
                        val rotation = saved["settings:system:user_rotation"]
                        if (accel != null || rotation != null) {
                            Thread({
                                var waited = 0L
                                for (target in longArrayOf(3_000L, 9_000L, 16_000L)) {
                                    try {
                                        Thread.sleep(target - waited)
                                    } catch (e: InterruptedException) {
                                        return@Thread
                                    }
                                    waited = target
                                    val idle = synchronized(stateLock) { currentGame == null }
                                    if (!idle) return@Thread
                                    val cmds = mutableListOf<String>()
                                    if (accel != null) {
                                        cmds.add(
                                            if (accel == "null") "settings delete system accelerometer_rotation"
                                            else "settings put system accelerometer_rotation ${BoostEngine.shellQuote(accel)}"
                                        )
                                    }
                                    if (rotation != null) {
                                        cmds.add(
                                            if (rotation == "null") "settings delete system user_rotation"
                                            else "settings put system user_rotation ${BoostEngine.shellQuote(rotation)}"
                                        )
                                    }
                                    BoostEngine.execEach(cmds)
                                }
                            }, "gamez-rotation-settle").start()
                        }
                    }
                    mainHandler.post { updateNotification() }
                }
                mainHandler.post { updateNotification() }
            }
        }
        mainHandler.post { updateOverlayVisibility() }
    }

    private fun summarize(out: String, count: Int): String {
        val interesting = out.lines().map { it.trim() }.filter { it.isNotBlank() }
        val unsupported = interesting.count { it.contains("not supported", ignoreCase = true) }
        return if (count == 0) "No boost options selected for this game"
        else if (unsupported > 0) "Boost on ($count) — $unsupported not supported by this game/device"
        else "Boost on ($count option${if (count == 1) "" else "s"})"
    }

    private fun labelFor(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    // ---------------- overlay sidebar (main thread) ----------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

    private fun tintSwitch(sw: Switch) {
        sw.trackTintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked),
            ),
            intArrayOf(0xFFFF6B1A.toInt(), 0xFF4A5560.toInt()),
        )
        sw.thumbTintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked),
            ),
            intArrayOf(Color.WHITE, 0xFFCCCCCC.toInt()),
        )
    }

    private fun overlayBackground(color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            setStroke(dp(1), 0x33FFFFFF)
        }

    private fun ensureViews() {
        if (edgeView != null) return

        // Thin invisible touch strip on the right edge with a subtle grabber
        // bar. Swiping inward opens the panel; nothing is drawn over the game
        // the rest of the time.
        edgeView = FrameLayout(this).apply {
            background = ColorDrawable(0x01000000)
            addView(View(context).apply {
                // Slim orange grabber so the strip is easy to find on any game
                // screen, without a big button floating over the game.
                background = overlayBackground(0xFFFF6B1A.toInt(), 3)
                layoutParams = FrameLayout.LayoutParams(dp(6), dp(72), Gravity.CENTER or Gravity.RIGHT)
            })
            setOnTouchListener { _, ev -> onEdgeTouch(ev) }
        }

        panelView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = overlayBackground(0xF2141A22.toInt(), 16)
            setPadding(dp(14), dp(10), dp(14), dp(10))

            val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
            val title = TextView(context).apply {
                text = "GameZ Boost"
                setTextColor(Color.WHITE)
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            masterSwitch = Switch(context).apply {
                tintSwitch(this)
                setOnCheckedChangeListener { _, checked -> if (!updatingUi) onMasterChanged(checked) }
            }
            header.addView(masterSwitch)
            val close = TextView(context).apply {
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(dp(10), dp(6), dp(4), dp(6))
                setOnClickListener { hidePanel() }
            }
            header.addView(close)
            addView(header)

            panelStatus = TextView(context).apply {
                setTextColor(0xFFBBBBBB.toInt())
                textSize = 12f
                setPadding(0, dp(2), 0, dp(6))
            }
            addView(panelStatus)

            val scroll = ScrollView(context)
            val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            var lastCategory: String? = null
            for (def in ToggleRegistry.all) {
                if (def.category != lastCategory) {
                    lastCategory = def.category
                    rows.addView(TextView(context).apply {
                        text = def.category.uppercase()
                        setTextColor(0xFF37C8D9.toInt())
                        textSize = 11f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setPadding(0, dp(10), 0, dp(4))
                    })
                }
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, dp(4))
                }
                val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
                texts.addView(TextView(context).apply {
                    text = def.title + if (def.experimental) "  · experimental" else ""
                    setTextColor(Color.WHITE)
                    textSize = 14f
                })
                texts.addView(TextView(context).apply {
                    text = def.desc
                    setTextColor(0xFF999999.toInt())
                    textSize = 11f
                })
                row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                val sw = Switch(context).apply {
                    tintSwitch(this)
                    val id = def.id
                    setOnCheckedChangeListener { _, checked -> if (!updatingUi) onToggleChanged(id, checked) }
                }
                panelRows.add(def.id to sw)
                row.addView(sw)
                rows.addView(row)
            }
            scroll.addView(rows)
            panelScroll = scroll
            addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.55).toInt(),
            ))

            val restoreBtn = TextView(context).apply {
                text = "Restore all settings now"
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = overlayBackground(0xFF8D2B00.toInt(), 10)
                setPadding(0, dp(10), 0, dp(10))
                setOnClickListener { onRestoreAllPressed() }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(10)
            addView(restoreBtn, lp)
        }
    }

    private fun updateFpsVisibility() {
        val show = synchronized(stateLock) {
            currentGame != null && masterOn && selectedIds.contains("show_fps")
        }
        if (show) startFpsMeter() else stopFpsMeter()
    }

    private fun ensureFpsView(): TextView {
        fpsView?.let { return it }
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = overlayBackground(0xCC101418.toInt(), 10)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            text = "FPS —"
        }
        fpsView = tv
        return tv
    }

    private fun startFpsMeter() {
        if (fpsRunning) return
        if (!Settings.canDrawOverlays(this)) return
        fpsRunning = true
        val tv = ensureFpsView()
        if (!fpsAttached) {
            val params = fpsParams ?: WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = dp(12)
                y = dp(12)
            }.also { fpsParams = it }
            tv.text = "FPS —"
            try {
                wm.addView(tv, params)
                fpsAttached = true
            } catch (e: Exception) {
                fpsRunning = false
                return
            }
        }
        fpsThread = Thread({
            try {
                BoostEngine.execSync("dumpsys SurfaceFlinger --timestats -enable")
            } catch (e: Exception) {
            }
            while (fpsRunning) {
                try {
                    val pkg = synchronized(stateLock) { currentGame }
                    if (pkg == null) break
                    // Start a fresh sampling window for every reading. TimeStats
                    // stops tracking newly created layers once its table is full of
                    // stale ones (a couple of hundred), which left the meter stuck
                    // at 0 FPS after a game recreated its SurfaceView. Clearing
                    // keeps the table tiny so the live layer is always counted.
                    BoostEngine.execSync("dumpsys SurfaceFlinger --timestats -clear")
                    val start = System.nanoTime()
                    try {
                        Thread.sleep(1_000)
                    } catch (e: InterruptedException) {
                        break
                    }
                    val counts = layerFrameCounts(pkg)
                    val seconds = (System.nanoTime() - start) / 1_000_000_000.0
                    // The game can own several layers (old and new activity
                    // instances); the busiest one is the live surface.
                    val frames = counts.values.maxOrNull()
                    val text = when {
                        frames == null -> "0 FPS"
                        seconds > 0.2 -> "${(frames / seconds).roundToInt()} FPS"
                        else -> "FPS —"
                    }
                    mainHandler.post { if (fpsRunning) fpsView?.text = text }
                } catch (e: Exception) {
                }
            }
        }, "gamez-fps").apply { isDaemon = true; start() }
    }

    private fun stopFpsMeter() {
        fpsRunning = false
        fpsThread?.interrupt()
        fpsThread = null
        if (fpsAttached) {
            try { wm.removeView(fpsView) } catch (e: Exception) {}
            fpsAttached = false
        }
    }

    /**
     * Cumulative frames presented per layer for [pkg], read from SurfaceFlinger's
     * per-layer TimeStats. Keeping the parse in awk avoids pulling the whole
     * (very large) dump over the Shizuku bridge every second.
     */
    private fun layerFrameCounts(pkg: String): Map<String, Long> {
        val cmd = "dumpsys SurfaceFlinger --timestats -dump | awk -v p=" +
            BoostEngine.shellQuote(pkg) +
            " '/^layerName = /{n=substr(\$0,13)}" +
            " /^totalFrames = /{if (index(n,p)>0) print n \"|\" \$3}'"
        val out = BoostEngine.execSync(cmd)
        return parseLayerFrameCounts(out)
    }

    private fun updateOverlayVisibility() {
        updateFpsVisibility()
        if (!Settings.canDrawOverlays(this)) {
            hidePanel(); hideEdge(); return
        }
        ensureViews()
        var game: String? = null
        synchronized(stateLock) { game = currentGame }
        if (game != null) {
            if (shownGame != game) {
                shownGame = game
                refreshPanel()
            }
            showEdge()
        } else {
            shownGame = null
            hidePanel()
            hideEdge()
        }
    }

    private fun showEdge() {
        if (edgeAttached) return
        val ev = edgeView!!
        if (edgeParams == null) {
            edgeParams = WindowManager.LayoutParams(
                dp(22), WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.RIGHT
            }
        }
        try {
            wm.addView(ev, edgeParams)
            edgeAttached = true
        } catch (e: Exception) {
        }
    }

    private fun hideEdge() {
        if (!edgeAttached) return
        try { wm.removeView(edgeView) } catch (e: Exception) {}
        edgeAttached = false
    }

    /** Display size in the current rotation, unlike the service's stale resources metrics. */
    private fun screenSize(): Point =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.currentWindowMetrics.bounds
            Point(b.width(), b.height())
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            Point(dm.widthPixels, dm.heightPixels)
        }

    private fun showPanel() {
        if (panelAttached) return
        if (!Settings.canDrawOverlays(this)) return
        ensureViews()
        val pv = panelView!!
        val screen = screenSize()
        val w = screen.x
        val screenH = screen.y
        val panelW = minOf(dp(320), w - dp(16))
        // Keep header, status, restore and hide rows visible; only the list scrolls.
        val chrome = dp(210)
        val scrollH = (screenH - chrome - dp(16)).coerceAtLeast(dp(140))
        panelScroll?.let { sv ->
            val lp = sv.layoutParams
            lp.height = scrollH
            sv.layoutParams = lp
        }
        val panelH = scrollH + chrome
        val py = dp(8).coerceAtMost((screenH - panelH).coerceAtLeast(dp(8)))
        panelParams = WindowManager.LayoutParams(
            panelW, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            // Slide out from the right edge the strip lives on.
            x = (w - panelW - dp(8)).coerceAtLeast(dp(8))
            y = py
        }
        try {
            wm.addView(pv, panelParams)
            panelAttached = true
            refreshPanel()
        } catch (e: Exception) {
        }
    }

    private fun hidePanel() {
        if (!panelAttached) return
        try { wm.removeView(panelView) } catch (e: Exception) {}
        panelAttached = false
    }

    private var edgeDownX = 0f
    private var edgeDownAt = 0L

    /**
     * The strip only reacts to an inward (leftward) swipe, so a tap or a game
     * drag that starts on the edge never opens the panel by accident.
     */
    private fun onEdgeTouch(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                edgeDownX = ev.rawX
                edgeDownAt = ev.eventTime
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = ev.rawX - edgeDownX
                if (!panelAttached && dx <= -dp(24)) showPanel()
                return true
            }
        }
        return true
    }

    private fun refreshPanel() {
        if (panelView == null) return
        var game: String? = null
        var master = false
        var selected: Set<String> = emptySet()
        var status = ""
        synchronized(stateLock) {
            game = currentGame
            master = masterOn
            selected = selectedIds.toSet()
            status = statusLine
        }
        updatingUi = true
        masterSwitch?.isChecked = master
        masterSwitch?.isEnabled = game != null
        for ((id, sw) in panelRows) {
            sw.isChecked = id in selected
            sw.isEnabled = master && game != null
        }
        panelStatus?.text = buildString {
            val g = game
            if (g != null) append(labelFor(g)).append("  •  ")
            append(status)
        }
        updatingUi = false
    }

    private fun onMasterChanged(on: Boolean) {
        var ctx: ToggleContext? = null
        var idsToApply: Set<String> = emptySet()
        synchronized(stateLock) {
            if (currentGame == null) return
            masterOn = on
            ctx = currentCtx
            if (on) idsToApply = selectedIds.toSet()
            statusLine = if (on) "Applying boost…" else "Restoring settings…"
        }
        refreshPanel()
        updateFpsVisibility()
        val c = ctx ?: return
        if (on) {
            val ids = idsToApply
            worker.execute {
                val out = StringBuilder()
                for (id in ids) {
                    ToggleRegistry.byId(id)?.let { out.append(BoostEngine.applyToggle(store, it, c)).append('\n') }
                }
                setStatus(summarize(out.toString(), ids.size))
                mainHandler.post { refreshPanel(); updateNotification() }
            }
        } else {
            worker.execute {
                val ids = store.activeToggleIds.toSet()
                if (ids.isNotEmpty()) BoostEngine.revertAll(store, ids, c)
                setStatus("Boost off — settings restored")
                mainHandler.post { refreshPanel(); updateNotification() }
            }
        }
    }

    private fun onToggleChanged(id: String, checked: Boolean) {
        var ctx: ToggleContext? = null
        synchronized(stateLock) {
            if (currentGame == null || !masterOn) return
            if (checked) selectedIds.add(id) else selectedIds.remove(id)
            ctx = currentCtx
            statusLine = if (checked) "Applying…" else "Restoring…"
        }
        val c = ctx ?: return
        val def = ToggleRegistry.byId(id) ?: return
        refreshPanel()
        updateFpsVisibility()
        worker.execute {
            val out = if (checked) BoostEngine.applyToggle(store, def, c)
            else BoostEngine.revertToggle(store, def, c)
            val text = out.lines().map { it.trim() }.firstOrNull { it.isNotBlank() }
            setStatus(
                when {
                    text == null -> if (checked) "${def.title} on" else "${def.title} off"
                    text.contains("not supported", ignoreCase = true) -> "${def.title}: not supported by this game"
                    else -> "${def.title} ${if (checked) "on" else "off"}"
                }
            )
            mainHandler.post { refreshPanel() }
        }
    }

    private fun onRestoreAllPressed() {
        var ctx: ToggleContext? = null
        synchronized(stateLock) {
            ctx = currentCtx ?: store.lastContext()
            masterOn = false
            statusLine = "Restoring all settings…"
        }
        refreshPanel()
        val c = ctx ?: return
        worker.execute {
            val ids = store.activeToggleIds.toSet()
            if (ids.isNotEmpty()) BoostEngine.revertAll(store, ids, c)
            setStatus("All settings restored")
            mainHandler.post { refreshPanel(); updateNotification() }
        }
    }

    // ---------------- notification ----------------

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Game watching", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows while GameZ watches for your games"
            }
        )
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, GameService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val restoreIntent = PendingIntent.getService(
            this, 1,
            Intent(this, GameService::class.java).setAction(ACTION_RESTORE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("GameZ")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, "Restore settings", restoreIntent).build())
            .addAction(Notification.Action.Builder(null, "Stop watching", stopIntent).build())
            .build()
    }

    private fun startForegroundCompat(text: String) {
        val notif = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotification() {
        var text = "Watching — open a watched game"
        synchronized(stateLock) {
            val g = currentGame
            text = if (g != null) "${labelFor(g)} — $statusLine" else statusLine
        }
        if (!isRunning) return
        try {
            startForegroundCompat(text)
        } catch (e: Exception) {
        }
    }
}

/**
 * Parses lines of the form "layerName|totalFrames" emitted by the SurfaceFlinger
 * awk filter. TimeStats can report the same layer name more than once (the live
 * layer plus stale entries), so keep the largest count per name.
 */
internal fun parseLayerFrameCounts(out: String): Map<String, Long> {
    val counts = HashMap<String, Long>()
    for (line in out.lines()) {
        val sep = line.lastIndexOf('|')
        if (sep <= 0) continue
        val frames = line.substring(sep + 1).trim().toLongOrNull() ?: continue
        val name = line.substring(0, sep)
        val prev = counts[name]
        if (prev == null || frames > prev) counts[name] = frames
    }
    return counts
}
