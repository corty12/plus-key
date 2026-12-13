package com.pluskey.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.pluskey.app.MainActivity
import com.pluskey.app.R
import com.pluskey.app.util.PermissionChecker

/**
 * Android 13+ requires a foreground confirmation prompt whenever an app starts reading
 * system logs after a reboot. This receiver posts a quiet one-tap notification so the
 * user can immediately re-arm Plus Key after restarting their OnePlus 15.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            return
        }
        if (!PermissionChecker.hasReadLogs(context) || !PermissionChecker.hasNotifications(context)) {
            return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            BOOT_CHANNEL_ID,
            "Reboot Reminder",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "One-tap reminder to resume Plus Key after restarting your phone."
        }
        manager.createNotificationChannel(channel)

        val resumeIntent = PendingIntent.getActivity(
            context,
            3001,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_AUTO_START, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, BOOT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_plus_key)
            .setContentTitle("Resume Plus Key")
            .setContentText("Tap to re-enable your Plus Key shortcuts after reboot.")
            .setAutoCancel(true)
            .setContentIntent(resumeIntent)
            .build()

        manager.notify(BOOT_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val BOOT_CHANNEL_ID = "plus_key_boot_channel"
        private const val BOOT_NOTIFICATION_ID = 1002
    }
}
