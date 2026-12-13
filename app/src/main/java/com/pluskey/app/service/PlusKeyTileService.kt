package com.pluskey.app.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.pluskey.app.MainActivity

/**
 * Quick Settings tile for toggling Plus Key listening or quickly re-arming after a reboot.
 */
class PlusKeyTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val isActive = ListenerState.status.value is ServiceStatus.Listening ||
            ListenerState.status.value is ServiceStatus.Starting

        if (isActive) {
            PlusKeyListenerService.stop(this)
            refreshTile()
        } else {
            // Android 13+ requires an Activity in the foreground to display the one-time
            // logcat access confirmation dialog, so launch MainActivity with auto-start.
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_AUTO_START, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    2001,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = ListenerState.status.value
        tile.state = when (status) {
            is ServiceStatus.Listening, is ServiceStatus.Starting -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.subtitle = when (status) {
            is ServiceStatus.Listening -> "Active"
            is ServiceStatus.Starting -> "Starting"
            is ServiceStatus.Error -> "Needs Attention"
            is ServiceStatus.Stopped -> "Paused"
        }
        tile.updateTile()
    }
}
