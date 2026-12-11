package dev.herbert.gamez

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** Restarts the watcher after a reboot once the required permissions exist. */
class GameZBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!Settings.canDrawOverlays(context) || !hasUsageAccess(context)) return
        if (GameService.isRunning) return
        try {
            context.startForegroundService(Intent(context, GameService::class.java))
        } catch (_: Exception) {
            // Background start may be refused on some OEM builds; the tile and
            // the app both still start it manually.
        }
    }
}
