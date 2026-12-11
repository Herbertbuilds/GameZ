package dev.herbert.gamez

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BoostEngine.init(this)
        // Start the watcher on launch once the user has granted what it needs.
        if (Settings.canDrawOverlays(this) && hasUsageAccess(this)) {
            try {
                startForegroundService(Intent(this, GameService::class.java))
            } catch (_: Exception) {
            }
        }
        setContent { GameZScreen() }
    }
}

private data class AppEntry(
    val pkg: String,
    val label: String,
    val isGame: Boolean,
    val icon: Bitmap,
)

private data class ShizukuCardData(
    val title: String,
    val description: String,
    val buttonText: String,
    val buttonAction: String,
    val isPrimary: Boolean,
    val badgeText: String,
    val badgeColor: androidx.compose.ui.graphics.Color,
)

private enum class Tab { Boost, Permissions, Apps }

internal fun hasUsageAccess(context: Context): Boolean = try {
    val appOps = context.getSystemService(AppOpsManager::class.java)
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
        )
    }
    mode == AppOpsManager.MODE_ALLOWED
} catch (e: Exception) {
    false
}

private fun drawableToBitmap(context: Context, pkg: String): Bitmap {
    val size = 96
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    try {
        val drawable = context.packageManager.getApplicationIcon(pkg)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bmp))
    } catch (e: Exception) {
    }
    return bmp
}

private fun loadApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val result = mutableListOf<AppEntry>()
    for (info in pm.getInstalledApplications(0)) {
        if (pm.getLaunchIntentForPackage(info.packageName) == null) continue
        val label = info.loadLabel(pm).toString()
        @Suppress("DEPRECATION")
        val isGame = info.category == ApplicationInfo.CATEGORY_GAME
        result.add(AppEntry(info.packageName, label, isGame, drawableToBitmap(context, info.packageName)))
    }
    return result.sortedWith(compareByDescending<AppEntry> { it.isGame }.thenBy { it.label.lowercase() })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameZScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var revision by remember { mutableIntStateOf(0) }
    fun bumpDelayed() {
        mainHandler.postDelayed({ revision++ }, 400)
    }

    // Refresh status every time the app returns to the foreground.
    DisposableEffect(context) {
        val activity = context as? ComponentActivity
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    // Shizuku permission result -> refresh status.
    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { _, _ -> revision++ }
        BoostEngine.addPermissionListener(listener)
        onDispose { BoostEngine.removePermissionListener(listener) }
    }

    val shizukuStatus = remember(revision) { BoostEngine.status(context) }
    val canOverlay = remember(revision) { Settings.canDrawOverlays(context) }
    val usageAllowed = remember(revision) { hasUsageAccess(context) }
    val notifAllowed = remember(revision) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }
    val serviceRunning = remember(revision) { GameService.isRunning }

    var shellInfo by remember { mutableStateOf("") }
    LaunchedEffect(shizukuStatus) {
        if (shizukuStatus == ShizukuStatus.GRANTED) {
            Thread {
                val bound = BoostEngine.ensureBoundBlocking(6_000)
                val text = if (bound) "Shell service connected"
                else "Shell service connecting… open a game or wait a moment"
                mainHandler.post { shellInfo = text }
            }.start()
        }
    }

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var watched by remember { mutableStateOf(prefs.watchedPackages) }
    LaunchedEffect(Unit) {
        Thread {
            val loaded = loadApps(context)
            val detectedGames = loaded.filter { it.isGame }.map { it.pkg }.toSet()
            prefs.seedWatched(detectedGames)
            val seed = prefs.watchedPackages
            mainHandler.post {
                apps = loaded
                watched = seed
            }
        }.start()
    }

    var defaultIds by remember { mutableStateOf(prefs.defaultToggleIds) }
    var brightness by remember { mutableIntStateOf(prefs.brightnessLevel) }
    var sidebarHidden by remember { mutableStateOf(prefs.sidebarHidden) }
    var search by remember { mutableStateOf("") }
    var restoreMessage by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(Tab.Permissions) }
    val listState = remember(tab) { LazyListState() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { revision++ }

    // Pit-lane telemetry palette: orange is reserved for boost/actions,
    // cyan for live status/data, everything else stays quiet slate.
    // Theme is now provided by GameZTheme (see Theme.kt)
    GameZTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { inner ->
          Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    "GameZ",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.5f).sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    "Boost your games. Restore when you leave.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        StatusPillsRow(
                            shizukuStatus = shizukuStatus,
                            canOverlay = canOverlay,
                            usageAllowed = usageAllowed,
                            serviceRunning = serviceRunning,
                            watchedCount = watched.size,
                        )
                    }
                }

                if (tab == Tab.Permissions) {
                // ===== Permissions Tab: Entity Screen Cards =====
                item { PermissionsTab(
                    shizukuStatus = shizukuStatus,
                    shellInfo = shellInfo,
                    canOverlay = canOverlay,
                    usageAllowed = usageAllowed,
                    notifAllowed = notifAllowed,
                    serviceRunning = serviceRunning,
                    sidebarHidden = sidebarHidden,
                    onSidebarHiddenChange = {
                        sidebarHidden = it
                        prefs.sidebarHidden = it
                    },
                    onShizukuAction = { action ->
                        when (action) {
                            "download" -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                            "open" -> pmLaunch(context, "moe.shizuku.privileged.api")
                            "grant" -> BoostEngine.requestPermission()
                        }
                    },
                    onOverlayClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            )
                        )
                    },
                    onUsageClick = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onGrantUsageViaShizuku = {
                        Thread {
                            BoostEngine.grantUsageAccessViaShizuku(context)
                            mainHandler.post { revision++ }
                        }.start()
                    },
                    onNotifClick = {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onServiceStart = {
                        context.startForegroundService(GameService.startIntent(context))
                        bumpDelayed()
                    },
                    onServiceStop = {
                        context.startService(Intent(context, GameService::class.java).setAction(GameService.ACTION_STOP))
                        bumpDelayed()
                    },
                    onEmergencyRestore = {
                        Thread {
                            val out = BoostEngine.restoreAllPersisted(context)
                            val first = out.lines().map { it.trim() }
                                .firstOrNull { it.isNotBlank() } ?: "Done"
                            mainHandler.post {
                                restoreMessage = first
                                revision++
                            }
                        }.start()
                    },
                    restoreMessage = restoreMessage,
                )
                } // end Permissions tab
                }

                if (tab == Tab.Apps) {
                item { AppsTab(
                    apps = apps,
                    watched = watched,
                    search = search,
                    onSearchChange = { search = it },
                    onToggle = { pkg, isWatched ->
                        watched = if (isWatched) watched + pkg else watched - pkg
                        prefs.watchedPackages = watched
                    },
                )
                } // end Apps tab
                }

                if (tab == Tab.Boost) {
                item { BoostTab(
                    defaultIds = defaultIds,
                    brightness = brightness,
                    onToggle = { id, isOn ->
                        defaultIds = if (isOn) defaultIds + id else defaultIds - id
                        prefs.defaultToggleIds = defaultIds
                    },
                    onBrightnessChange = { brightness = it; prefs.brightnessLevel = brightness },
                )
                } // end Boost tab
                }
            }
            Box(
                Modifier.fillMaxSize().padding(bottom = 18.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                BottomPillNav(tab) { tab = it }
            }
          }
        }
    }
}

// ===== Permissions Tab Composable Functions =====

@Composable
private fun PermissionsTab(
    shizukuStatus: ShizukuStatus,
    shellInfo: String,
    canOverlay: Boolean,
    usageAllowed: Boolean,
    notifAllowed: Boolean,
    serviceRunning: Boolean,
    sidebarHidden: Boolean,
    onSidebarHiddenChange: (Boolean) -> Unit,
    onShizukuAction: (String) -> Unit,
    onOverlayClick: () -> Unit,
    onUsageClick: () -> Unit,
    onGrantUsageViaShizuku: () -> Unit,
    onNotifClick: () -> Unit,
    onServiceStart: () -> Unit,
    onServiceStop: () -> Unit,
    onEmergencyRestore: () -> Unit,
    restoreMessage: String,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShizukuCard(status = shizukuStatus, shellInfo = shellInfo, onAction = onShizukuAction)
        PermissionsCard(canOverlay = canOverlay, usageAllowed = usageAllowed, notifAllowed = notifAllowed,
            onOverlayClick = onOverlayClick, onUsageClick = onUsageClick,
            onGrantUsageViaShizuku = onGrantUsageViaShizuku, onNotifClick = onNotifClick,
            shizukuGranted = shizukuStatus == ShizukuStatus.GRANTED)
        ServiceCard(serviceRunning = serviceRunning, shizukuGranted = shizukuStatus == ShizukuStatus.GRANTED,
            canOverlay = canOverlay, sidebarHidden = sidebarHidden,
            onSidebarHiddenChange = onSidebarHiddenChange,
            onStart = onServiceStart, onStop = onServiceStop)
        EmergencyRestoreCard(onRestore = onEmergencyRestore, message = restoreMessage)
    }
}

@Composable
private fun ShizukuCard(
    status: ShizukuStatus,
    shellInfo: String,
    onAction: (String) -> Unit,
) {
    val cardData = when (status) {
        ShizukuStatus.NOT_INSTALLED -> ShizukuCardData("Shizuku", "Shizuku is not installed. It is required to change system settings without root.", "Get Shizuku", "download", true, "Not installed", MaterialTheme.colorScheme.error)
        ShizukuStatus.NOT_RUNNING -> ShizukuCardData("Shizuku", "Shizuku is installed but not running. Open Shizuku and tap Start (wireless debugging), then come back.", "Open Shizuku", "open", true, "Not running", MaterialTheme.colorScheme.outline)
        ShizukuStatus.DENIED -> ShizukuCardData("Shizuku", "GameZ is not authorised in Shizuku yet.", "Allow GameZ in Shizuku", "grant", true, "Denied", MaterialTheme.colorScheme.error)
        ShizukuStatus.GRANTED -> ShizukuCardData("Shizuku", "Authorised", "", "", false, "Granted ✓", MaterialTheme.colorScheme.tertiary)
    }
    val title = cardData.title
    val description = cardData.description
    val buttonText = cardData.buttonText
    val buttonAction = cardData.buttonAction
    val isPrimary = cardData.isPrimary
    val badgeText = cardData.badgeText
    val badgeColor = cardData.badgeColor

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp).padding(end = 12.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(50.dp),
                        color = badgeColor.copy(alpha = 0.15f),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text(
                            badgeText,
                            color = badgeColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                if (isPrimary) {
                    Button(
                        onClick = { onAction(buttonAction) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(buttonText) }
                }
            }
            if (status == ShizukuStatus.GRANTED && shellInfo.isNotBlank()) {
                Text(shellInfo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PermissionsCard(
    canOverlay: Boolean,
    usageAllowed: Boolean,
    notifAllowed: Boolean,
    onOverlayClick: () -> Unit,
    onUsageClick: () -> Unit,
    onGrantUsageViaShizuku: () -> Unit,
    onNotifClick: () -> Unit,
    shizukuGranted: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Permissions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            PermissionRow(
                icon = Icons.Filled.Bolt,
                title = "Display over apps",
                granted = canOverlay,
                buttonText = "Allow overlay",
                onClick = onOverlayClick,
            )
            PermissionRow(
                icon = Icons.Filled.Tune,
                title = "Usage access",
                granted = usageAllowed,
                buttonText = "Open settings",
                onClick = onUsageClick,
            )
            if (shizukuGranted && !usageAllowed) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onGrantUsageViaShizuku,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Grant usage access via Shizuku") }
                    Text(
                        "Without usage access GameZ falls back to slower polling via Shizuku and still works.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionRow(
                    icon = Icons.Filled.Shield,
                    title = "Notifications",
                    granted = notifAllowed,
                    buttonText = "Allow notifications",
                    onClick = onNotifClick,
                )
            }
        }
    }
}

@Composable
private fun ServiceCard(
    serviceRunning: Boolean,
    shizukuGranted: Boolean,
    canOverlay: Boolean,
    sidebarHidden: Boolean,
    onSidebarHiddenChange: (Boolean) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Sidebar service", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Text(
                if (serviceRunning) "Watching now. Open a watched game and tap the orange edge pill."
                else "Not running. The sidebar only appears while a watched game is in front.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Hide sidebar in games",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "No floating orange pill while you play. Boosts still apply; change toggles from this app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = sidebarHidden,
                    onCheckedChange = onSidebarHiddenChange,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (!serviceRunning) {
                Button(
                    onClick = onStart,
                    enabled = shizukuGranted && canOverlay,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Start watching") }
                if (!shizukuGranted || !canOverlay) {
                    Text(
                        "Grant Shizuku access and overlay permission first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Stop watching (restores settings)") }
            }
        }
    }
}

@Composable
private fun EmergencyRestoreCard(
    onRestore: () -> Unit,
    message: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp).padding(end = 8.dp),
                )
                Text("Emergency restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                "If a session ended badly (crash, Shizuku stopped), this restores every snapshotted setting.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onRestore,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Restore all settings now") }
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ===== Apps Tab Composable =====

@Composable
private fun AppsTab(
    apps: List<AppEntry>,
    watched: Set<String>,
    search: String,
    onSearchChange: (String) -> Unit,
    onToggle: (String, Boolean) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    // Only games are listed: apps Android classifies as games, plus anything
    // the user added by hand from the "Add game" picker.
    val gameApps = remember(apps, watched) {
        apps.filter { it.isGame || it.pkg in watched }
    }
    val filtered = remember(gameApps, search) {
        if (search.isBlank()) gameApps
        else gameApps.filter {
            it.label.contains(search, ignoreCase = true) || it.pkg.contains(search, ignoreCase = true)
        }
    }

    if (showAddDialog) {
        AddGameDialog(
            apps = apps,
            watched = watched,
            onAdd = { pkg -> onToggle(pkg, true) },
            onDismiss = { showAddDialog = false },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = onSearchChange,
            placeholder = { Text("Search your games") },
            leadingIcon = {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Watched games",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "${watched.size} watched",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(50),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    "Add game",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    if (search.isBlank()) "No games watched yet" else "No games match \"$search\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (search.isBlank()) "Use Add game to pick one that Android didn't classify as a game."
                    else "Try a different name or package.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    filtered.forEachIndexed { index, app ->
                        AppListItem(
                            app = app,
                            isWatched = app.pkg in watched,
                            onCheckedChange = { onToggle(app.pkg, it) },
                        )
                        if (index != filtered.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 64.dp),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppListItem(
    app: AppEntry,
    isWatched: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val icon = remember(app.pkg) { app.icon.asImageBitmap() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            icon,
            contentDescription = null,
            modifier = Modifier.size(38.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                app.label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (app.isGame) app.pkg else "Added by hand",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = isWatched,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { this[SemanticsProperties.ContentDescription] = listOf(app.label) },
        )
    }
}

@Composable
private fun AddGameDialog(
    apps: List<AppEntry>,
    watched: Set<String>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val candidates = remember(apps, watched, query) {
        apps.asSequence()
            .filter { it.pkg !in watched }
            .filter {
                query.isBlank() ||
                    it.label.contains(query, ignoreCase = true) ||
                    it.pkg.contains(query, ignoreCase = true)
            }
            .sortedWith(compareByDescending<AppEntry> { it.isGame }.thenBy { it.label.lowercase() })
            .toList()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Add a game",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Pick any installed app. GameZ watches it even when Android doesn't list it as a game.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search all apps") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(candidates, key = { it.pkg }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAdd(app.pkg) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                app.icon.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(32.dp),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    app.pkg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Add ${app.label}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (candidates.isEmpty()) {
                        item {
                            Text(
                                if (query.isBlank()) "Every installed app is already watched."
                                else "No apps match \"$query\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Done", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

// ===== Boost Tab Composable =====

@Composable
private fun BoostTab(
    defaultIds: Set<String>,
    brightness: Int,
    onToggle: (String, Boolean) -> Unit,
    onBrightnessChange: (Int) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Boost options", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Options switched on here start ON when a watched game opens. Tap the orange edge pill in-game to change live.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        for (category in Categories.ORDER) {
            val toggles = ToggleRegistry.forCategory(category)
            if (toggles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(width = 3.dp, height = 14.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
                    )
                    Text(
                        category.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                toggles.forEach { def ->
                    ToggleRow(
                        def = def,
                        isChecked = def.id in defaultIds,
                        brightness = brightness,
                        onToggle = { onToggle(def.id, it) },
                        onBrightnessChange = onBrightnessChange,
                    )
                    Divider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Text(
            "Notes: CPU/GPU overclocking and thermal changes need root and are not offered. " +
                "USB/wireless debugging toggles are excluded on purpose (they would cut the Shizuku control channel). " +
                "Everything GameZ changes is snapshotted first and restored on game exit, on Stop, or via Emergency restore.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToggleRow(
    def: ToggleDef,
    isChecked: Boolean,
    brightness: Int,
    onToggle: (Boolean) -> Unit,
    onBrightnessChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        def.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (def.experimental) {
                        Text(
                            "Experimental",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(50.dp),
                                ),
                        )
                    }
                }
                Text(
                    def.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = isChecked,
                onCheckedChange = onToggle,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
        if (def.id == "manual_brightness" && isChecked) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 0.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Brightness: ${(brightness * 100 / 255)}% ($brightness/255)",
                    style = MaterialTheme.typography.labelMedium, // mono
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = brightness.toFloat(),
                    onValueChange = { onBrightnessChange(it.toInt()) },
                    valueRange = 10f..255f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    buttonText: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp).padding(end = 12.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(
                if (granted) "Granted" else "Missing",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onClick) { Text(buttonText) }
        } else {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun pmLaunch(context: Context, pkg: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
    if (intent != null) context.startActivity(intent)
}

@Composable
private fun BottomPillNav(selected: Tab, onSelect: (Tab) -> Unit) {
    Surface(
        shape = RoundedCornerShape(50.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NavPillItem(Icons.Filled.Tune, "Toggles", selected == Tab.Boost, contentDescription = "Toggles tab") { onSelect(Tab.Boost) }
            NavPillItem(Icons.Filled.Shield, "Permissions", selected == Tab.Permissions, contentDescription = "Permissions tab") { onSelect(Tab.Permissions) }
            NavPillItem(Icons.Filled.SportsEsports, "Games", selected == Tab.Apps, contentDescription = "Games tab") { onSelect(Tab.Apps) }
        }
    }
}

@Composable
private fun NavPillItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
    val bgColor = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50.dp),
        color = bgColor,
        modifier = Modifier
            .semantics {
                this[SemanticsProperties.Selected] = selected
                this[SemanticsProperties.Role] = Role.Tab
                this[SemanticsProperties.ContentDescription] = listOf(contentDescription)
            }
            .heightIn(min = 48.dp), // 48dp touch target
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                label,
                color = tint,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                style = MaterialTheme.typography.labelLarge, // 14sp, mono
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusPillsRow(
    shizukuStatus: ShizukuStatus,
    canOverlay: Boolean,
    usageAllowed: Boolean,
    serviceRunning: Boolean,
    watchedCount: Int,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatusDot("Shizuku", shizukuStatus == ShizukuStatus.GRANTED)
        StatusDot("Overlay", canOverlay)
        StatusDot("Usage", usageAllowed)
        StatusDot("Watching", serviceRunning)
        StatusDot("$watchedCount games", true, neutral = true)
    }
}

@Composable
private fun StatusDot(label: String, ok: Boolean, neutral: Boolean = false) {
    val dotColor = when {
        neutral -> MaterialTheme.colorScheme.secondary
        ok -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val textColor = if (ok || neutral) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape),
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
            )
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, buttonText: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                if (granted) "Granted ✓" else "Missing",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onClick) { Text(buttonText) }
        }
    }
}
