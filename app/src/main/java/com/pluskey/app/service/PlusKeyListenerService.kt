package com.pluskey.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import com.pluskey.app.MainActivity
import com.pluskey.app.PlusKeyApplication
import com.pluskey.app.R
import com.pluskey.app.engine.GestureStateMachine
import com.pluskey.app.engine.LogcatKeyParser
import com.pluskey.app.model.EventRecord
import com.pluskey.app.model.GestureType
import com.pluskey.app.model.KeyAction
import com.pluskey.app.util.PermissionChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Lightweight foreground service that streams ColorOS system logs (`logcat -v uid -T 1`),
 * detects OnePlus Plus Key presses, and dispatches single / double / long press actions.
 *
 * Uses zero wake locks and no AccessibilityService so battery impact is minimal and
 * banking / wallet apps remain unaffected.
 */
class PlusKeyListenerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var readerJob: Job? = null

    @Volatile
    private var logcatProcess: Process? = null

    private lateinit var gestureMachine: GestureStateMachine

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        val app = application as PlusKeyApplication
        gestureMachine = GestureStateMachine(
            scope = serviceScope,
            getDoublePressWindowMs = { app.configRepository.config.value.doublePressWindowMs },
            getLongPressThresholdMs = { app.configRepository.config.value.longPressThresholdMs },
            isDoublePressEnabled = {
                app.configRepository.config.value.doublePressAction !is KeyAction.None
            },
            onGestureDetected = { gesture -> handleGesture(gesture) },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopListeningAndSelf()
            return START_NOT_STICKY
        }

        if (!PermissionChecker.hasReadLogs(this)) {
            ListenerState.updateStatus(
                ServiceStatus.Error("READ_LOGS permission is missing. Grant it via ADB first."),
            )
            requestTileRefresh()
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely(buildNotification("Starting Plus Key listener…"))
        ListenerState.updateStatus(ServiceStatus.Starting)
        requestTileRefresh()

        if (readerJob?.isActive != true) {
            readerJob = serviceScope.launch(Dispatchers.IO) {
                runLogcatLoop()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        stopLogcatProcess()
        gestureMachine.reset()
        serviceScope.cancel()
        if (ListenerState.status.value !is ServiceStatus.Error) {
            ListenerState.updateStatus(ServiceStatus.Stopped)
        }
        requestTileRefresh()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun runLogcatLoop() {
        val app = application as PlusKeyApplication
        var consecutiveFastExits = 0

        while (currentCoroutineContext().isActive) {
            val startTime = System.currentTimeMillis()
            var receivedAnyLine = false

            try {
                // `-v uid` includes the numeric UID in each log line so we can verify uid 1000 (system).
                // `-T 1` starts from the latest entry without replaying stale historical key presses.
                val process = ProcessBuilder("logcat", "-v", "uid", "-T", "1")
                    .redirectErrorStream(true)
                    .start()
                logcatProcess = process

                ListenerState.updateStatus(ServiceStatus.Listening())
                updateNotification("Listening for Plus Key presses")
                requestTileRefresh()

                var activePattern = app.configRepository.config.value.keyMatchPattern
                var activeRequireUid = app.configRepository.config.value.requireSystemUid
                var parser = LogcatKeyParser(activePattern, activeRequireUid)

                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (currentCoroutineContext().isActive) {
                        line = reader.readLine() ?: break
                        receivedAnyLine = true

                        // Refresh parser dynamically if user updates key pattern in Settings.
                        val cfg = app.configRepository.config.value
                        if (cfg.keyMatchPattern != activePattern || cfg.requireSystemUid != activeRequireUid) {
                            activePattern = cfg.keyMatchPattern
                            activeRequireUid = cfg.requireSystemUid
                            parser = LogcatKeyParser(activePattern, activeRequireUid)
                        }

                        val parsed = parser.parse(line)
                        if (parsed != null) {
                            gestureMachine.onKeyEvent(parsed)
                        }
                    }
                }

                val exitCode = process.waitFor()
                val elapsed = System.currentTimeMillis() - startTime

                if (!currentCoroutineContext().isActive) break

                if (elapsed < 2_000L && !receivedAnyLine) {
                    consecutiveFastExits += 1
                    if (consecutiveFastExits >= 2) {
                        ListenerState.updateStatus(
                            ServiceStatus.Error(
                                "Log access was denied or ended immediately (exit $exitCode). " +
                                    "Tap Start with Plus Key open and tap Allow on Android's log-access prompt.",
                            ),
                        )
                        requestTileRefresh()
                        stopSelf()
                        return
                    }
                } else {
                    consecutiveFastExits = 0
                }

                delay(1_000L)
            } catch (e: Exception) {
                if (!currentCoroutineContext().isActive) break
                consecutiveFastExits += 1
                if (consecutiveFastExits >= 3) {
                    ListenerState.updateStatus(
                        ServiceStatus.Error(
                            "Listener stopped: ${e.localizedMessage ?: "Unable to read system logs"}",
                        ),
                    )
                    requestTileRefresh()
                    stopSelf()
                    return
                }
                delay(1_500L)
            } finally {
                stopLogcatProcess()
            }
        }
    }

    private fun handleGesture(gesture: GestureType) {
        val app = application as PlusKeyApplication
        val config = app.configRepository.config.value
        val action = config.actionFor(gesture)

        val result = app.actionExecutor.execute(
            action = action,
            gesture = gesture,
            hapticFeedback = config.hapticFeedbackEnabled,
        )

        ListenerState.recordEvent(
            EventRecord(
                timestampMs = System.currentTimeMillis(),
                gesture = gesture,
                actionTitle = action.displayTitle,
                success = result.success,
                detail = result.message,
            ),
        )

        val summary = if (result.success) {
            "Last: ${gesture.title} → ${action.displayTitle}"
        } else {
            "Failed (${gesture.title}): ${result.message}"
        }
        updateNotification(summary)
    }

    private fun stopListeningAndSelf() {
        readerJob?.cancel()
        stopLogcatProcess()
        ListenerState.updateStatus(ServiceStatus.Stopped)
        requestTileRefresh()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopLogcatProcess() {
        try {
            logcatProcess?.destroy()
        } catch (_: Exception) {
            // Ignore cleanup exceptions.
        } finally {
            logcatProcess = null
        }
    }

    private fun startForegroundSafely(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Plus Key Listener",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps the OnePlus Plus Key listener active in the background."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(contentText: String) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PlusKeyListenerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_plus_key)
            .setContentTitle("Plus Key Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun requestTileRefresh() {
        try {
            TileService.requestListeningState(
                this,
                ComponentName(this, PlusKeyTileService::class.java),
            )
        } catch (_: Exception) {
            // Tile may not be added by user yet.
        }
    }

    companion object {
        const val CHANNEL_ID = "plus_key_listener_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.pluskey.app.action.START"
        const val ACTION_STOP = "com.pluskey.app.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, PlusKeyListenerService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PlusKeyListenerService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
