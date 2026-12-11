package dev.herbert.gamez

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile that starts/stops the GameZ watcher service without
 * opening the app. The tile state mirrors [GameService.isRunning] whenever the
 * shade is pulled down.
 */
class GameZTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (GameService.isRunning) {
            startService(Intent(this, GameService::class.java).setAction(GameService.ACTION_STOP))
        } else {
            startForegroundService(Intent(this, GameService::class.java))
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tile.state = if (GameService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "GameZ"
        tile.updateTile()
    }
}
