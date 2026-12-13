package com.pluskey.app.adb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.pluskey.app.MainActivity
import com.pluskey.app.R
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Short-lived foreground service that discovers the phone's own Wireless Debugging
 * pairing service via mDNS, prompts for the 6-digit code in a Direct Reply notification
 * (so the user never leaves the Developer Options pairing dialog), pairs, grants
 * `READ_LOGS`, and immediately shuts itself down.
 */
class WirelessAdbSetupService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var pairingMdns: AdbMdns? = null
    private var connectMdns: AdbMdns? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    @Volatile
    private var discoveredPairHost: String? = null

    @Volatile
    private var discoveredPairPort: Int = -1

    @Volatile
    private var discoveredConnectHost: String? = null

    @Volatile
    private var discoveredConnectPort: Int = -1

    @Volatile
    private var isExecutingGrant: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                WirelessAdbState.reset()
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            ACTION_SUBMIT_CODE -> {
                val replyCode = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_PAIRING_CODE)
                    ?.toString()
                    ?: intent.getStringExtra(EXTRA_PAIRING_CODE)
                val overridePort = intent.getIntExtra(EXTRA_PAIRING_PORT, -1)
                handleSubmittedCode(replyCode.orEmpty(), overridePort)
                return START_NOT_STICKY
            }
            else -> {
                startDiscovery()
                return START_NOT_STICKY
            }
        }
    }

    override fun onDestroy() {
        stopDiscovery()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startDiscovery() {
        stopDiscovery()
        discoveredPairHost = null
        discoveredPairPort = -1
        discoveredConnectHost = null
        discoveredConnectPort = -1
        isExecutingGrant = false

        WirelessAdbState.update(WirelessAdbStatus.Searching)
        startForegroundSafely(buildSearchingNotification())

        acquireMulticastLock()

        connectMdns = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_CONNECT) { hostAddress, port ->
            if (hostAddress != null && port > 0) {
                discoveredConnectHost = hostAddress.hostAddress
                discoveredConnectPort = port
            }
        }.also { it.start() }

        pairingMdns = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { hostAddress, port ->
            if (isExecutingGrant) return@AdbMdns
            if (hostAddress != null && port > 0) {
                val host = hostAddress.hostAddress ?: "127.0.0.1"
                discoveredPairHost = host
                discoveredPairPort = port
                WirelessAdbState.update(WirelessAdbStatus.PairingFound(host, port))
                notifyManager(buildEnterCodeNotification(port))
            } else {
                discoveredPairHost = null
                discoveredPairPort = -1
                WirelessAdbState.update(WirelessAdbStatus.Searching)
                notifyManager(buildSearchingNotification())
            }
        }.also { it.start() }
    }

    private fun handleSubmittedCode(rawCode: String, overridePort: Int) {
        if (isExecutingGrant) return
        val host = discoveredPairHost ?: "127.0.0.1"
        val port = if (overridePort > 0) overridePort else discoveredPairPort

        if (port <= 0) {
            val msg = "Pairing service not found yet. Open Wireless debugging → Pair device with pairing code."
            WirelessAdbState.update(WirelessAdbStatus.Error(msg))
            notifyManager(buildResultNotification("Pairing Not Ready", msg, success = false))
            return
        }

        isExecutingGrant = true
        WirelessAdbState.update(WirelessAdbStatus.Working("Pairing with Wireless Debugging…"))
        startForegroundSafely(buildWorkingNotification("Pairing with Wireless Debugging…"))

        serviceScope.launch {
            val manager = try {
                EphemeralAdbConnectionManager.create()
            } catch (t: Throwable) {
                isExecutingGrant = false
                val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                val err = "Could not create temporary pairing key: $detail"
                WirelessAdbState.update(WirelessAdbStatus.Error(err))
                notifyManager(buildResultNotification("Setup Failed", err, success = false))
                return@launch
            }

            val result = try {
                manager.grantReadLogs(
                    context = applicationContext,
                    pairHost = host,
                    pairPort = port,
                    pairingCode = rawCode,
                    connectHost = discoveredConnectHost,
                    connectPort = discoveredConnectPort.takeIf { it > 0 },
                    onProgress = { step ->
                        WirelessAdbState.update(WirelessAdbStatus.Working(step))
                        notifyManager(buildWorkingNotification(step))
                    },
                )
            } catch (t: Throwable) {
                val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                Result.failure(IllegalStateException("Wireless ADB failed: $detail", t))
            }

            isExecutingGrant = false
            result.fold(
                onSuccess = { message ->
                    WirelessAdbState.update(WirelessAdbStatus.Success(message))
                    stopDiscovery()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    notifyManager(
                        buildResultNotification("Plus Key Ready!", message, success = true),
                        id = RESULT_NOTIFICATION_ID,
                    )
                    stopSelf()
                },
                onFailure = { error ->
                    val message = error.message ?: "Wireless debugging pairing failed."
                    WirelessAdbState.update(WirelessAdbStatus.Error(message))
                    // Keep scanning so the user can retry immediately if needed.
                    if (discoveredPairPort > 0) {
                        notifyManager(buildEnterCodeNotification(discoveredPairPort, errorHint = message))
                    } else {
                        notifyManager(buildResultNotification("Setup Failed", message, success = false))
                    }
                },
            )
        }
    }

    private fun stopDiscovery() {
        try {
            pairingMdns?.stop()
        } catch (_: Exception) {
            // Ignore NSD stop exceptions.
        } finally {
            pairingMdns = null
        }

        try {
            connectMdns?.stop()
        } catch (_: Exception) {
            // Ignore NSD stop exceptions.
        } finally {
            connectMdns = null
        }

        releaseMulticastLock()
    }

    private fun stopSelfCleanly() {
        stopDiscovery()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireMulticastLock() {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiManager?.createMulticastLock("PlusKeyWirelessAdb")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
            // Best-effort multicast lock.
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
            // Ignore release errors.
        } finally {
            multicastLock = null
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
            "Wireless Debugging Setup",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Prompts for the 6-digit Wireless Debugging pairing code during one-time setup."
        }
        manager.createNotificationChannel(channel)
    }

    private fun notifyManager(notification: Notification, id: Int = NOTIFICATION_ID) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(id, notification)
    }

    private fun buildSearchingNotification(): Notification {
        val cancelIntent = PendingIntent.getService(
            this,
            4001,
            Intent(this, WirelessAdbSetupService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_plus_key)
            .setContentTitle("Waiting for Wireless Debugging…")
            .setContentText("Open Developer options → Wireless debugging → Pair device with pairing code.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "1. Turn ON \"Disable permission monitoring\" in Developer options.\n" +
                        "2. Turn ON \"Wireless debugging\".\n" +
                        "3. Tap \"Pair device with pairing code\" — this notification will ask for the 6 digits.",
                ),
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "Cancel", cancelIntent)
            .build()
    }

    private fun buildEnterCodeNotification(port: Int, errorHint: String? = null): Notification {
        val remoteInput = RemoteInput.Builder(KEY_PAIRING_CODE)
            .setLabel("6-digit pairing code")
            .build()

        val submitIntent = Intent(this, WirelessAdbSetupService::class.java).apply {
            action = ACTION_SUBMIT_CODE
            putExtra(EXTRA_PAIRING_PORT, port)
        }
        val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        val replyPendingIntent = PendingIntent.getForegroundService(this, 4002, submitIntent, replyFlags)

        val replyAction = NotificationCompat.Action.Builder(
            R.drawable.ic_tile_plus_key,
            "Enter 6-digit code",
            replyPendingIntent,
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()

        val cancelIntent = PendingIntent.getService(
            this,
            4003,
            Intent(this, WirelessAdbSetupService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val body = errorHint ?: "Tap \"Enter 6-digit code\" below and type the code shown on your screen."

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_plus_key)
            .setContentTitle("Pairing service found (port $port)")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(replyAction)
            .addAction(0, "Cancel", cancelIntent)
            .build()
    }

    private fun buildWorkingNotification(message: String): Notification {
        val cancelIntent = PendingIntent.getService(
            this,
            4005,
            Intent(this, WirelessAdbSetupService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_plus_key)
            .setContentTitle("Setting up Plus Key…")
            .setContentText(message)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Cancel", cancelIntent)
            .build()
    }

    private fun buildResultNotification(title: String, message: String, success: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            4004,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_plus_key)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setOngoing(!success)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "plus_key_wireless_setup_channel"
        private const val NOTIFICATION_ID = 2001
        private const val RESULT_NOTIFICATION_ID = 2002

        const val KEY_PAIRING_CODE = "key_wireless_pairing_code"
        const val ACTION_START = "com.pluskey.app.adb.START"
        const val ACTION_CANCEL = "com.pluskey.app.adb.CANCEL"
        const val ACTION_SUBMIT_CODE = "com.pluskey.app.adb.SUBMIT_CODE"
        const val EXTRA_PAIRING_CODE = "extra_pairing_code"
        const val EXTRA_PAIRING_PORT = "extra_pairing_port"

        fun start(context: Context) {
            val intent = Intent(context, WirelessAdbSetupService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, WirelessAdbSetupService::class.java).setAction(ACTION_CANCEL)
            context.startService(intent)
        }

        fun submitManualCode(context: Context, port: Int, code: String) {
            val intent = Intent(context, WirelessAdbSetupService::class.java).apply {
                action = ACTION_SUBMIT_CODE
                putExtra(EXTRA_PAIRING_PORT, port)
                putExtra(EXTRA_PAIRING_CODE, code)
            }
            context.startForegroundService(intent)
        }
    }
}
