package com.pluskey.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.pluskey.app.adb.WirelessAdbSetupService
import com.pluskey.app.adb.WirelessAdbState
import com.pluskey.app.adb.WirelessAdbStatus
import com.pluskey.app.diagnostics.LogcatCaptureManager
import com.pluskey.app.model.GestureType
import com.pluskey.app.service.ListenerState
import com.pluskey.app.service.PlusKeyListenerService
import com.pluskey.app.ui.ActionPickerSheet
import com.pluskey.app.ui.HomeScreen
import com.pluskey.app.ui.SettingsScreen
import com.pluskey.app.ui.theme.PlusKeyTheme
import com.pluskey.app.util.PermissionChecker
import com.pluskey.app.util.SetupStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val setupStatusFlow = MutableStateFlow(
        SetupStatus(
            hasReadLogsPermission = false,
            hasNotificationPermission = false,
            hasOverlayPermission = false,
            isBatteryOptimizationIgnored = false,
            stockKeyDisabledConfirmed = false,
        ),
    )

    private lateinit var captureManager: LogcatCaptureManager

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PlusKeyApplication
        captureManager = LogcatCaptureManager(lifecycleScope)
        refreshPermissions()

        if (intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true) {
            tryStartListener()
        }

        setContent {
            PlusKeyTheme {
                val config by app.configRepository.config.collectAsStateWithLifecycle()
                val setupStatus by setupStatusFlow.collectAsStateWithLifecycle()
                val serviceStatus by ListenerState.status.collectAsStateWithLifecycle()
                val wirelessAdbStatus by WirelessAdbState.status.collectAsStateWithLifecycle()
                val recentEvents by ListenerState.recentEvents.collectAsStateWithLifecycle()
                val isTorchOn by ListenerState.isTorchOn.collectAsStateWithLifecycle()
                val isCapturing by captureManager.isCapturing.collectAsStateWithLifecycle()
                val capturedLines by captureManager.capturedLines.collectAsStateWithLifecycle()

                var showSettings by remember { mutableStateOf(false) }
                var editingGesture by remember { mutableStateOf<GestureType?>(null) }

                val snackbarHostState = remember { SnackbarHostState() }
                val uiScope = rememberCoroutineScope()
                val adbCommand = remember { PermissionChecker.adbGrantCommand(this@MainActivity) }

                LaunchedEffect(config.stockKeyDisabledConfirmed, wirelessAdbStatus) {
                    refreshPermissions()
                    if (wirelessAdbStatus is WirelessAdbStatus.Success) {
                        snackbarHostState.showSnackbar("READ_LOGS granted! Tap Start to activate Plus Key.")
                    }
                }

                if (showSettings) {
                    SettingsScreen(
                        config = config,
                        hasReadLogs = setupStatus.hasReadLogsPermission,
                        isCapturing = isCapturing,
                        capturedLines = capturedLines,
                        onBack = { showSettings = false },
                        onUpdateDoublePressWindow = app.configRepository::setDoublePressWindowMs,
                        onUpdateLongPressThreshold = app.configRepository::setLongPressThresholdMs,
                        onToggleHapticFeedback = app.configRepository::setHapticFeedbackEnabled,
                        onUpdateKeyPattern = { pattern ->
                            app.configRepository.setKeyMatchPattern(pattern)
                            uiScope.launch {
                                snackbarHostState.showSnackbar("Key pattern updated")
                            }
                        },
                        onToggleRequireSystemUid = app.configRepository::setRequireSystemUid,
                        onStartCapture = { captureManager.startCapture() },
                        onStopCapture = { captureManager.stopCapture() },
                        onResetDefaults = {
                            app.configRepository.resetToDefaults()
                            uiScope.launch {
                                snackbarHostState.showSnackbar("Defaults restored")
                            }
                        },
                    )
                } else {
                    HomeScreen(
                        config = config,
                        setupStatus = setupStatus,
                        serviceStatus = serviceStatus,
                        wirelessAdbStatus = wirelessAdbStatus,
                        recentEvents = recentEvents,
                        isTorchOn = isTorchOn,
                        adbCommand = adbCommand,
                        snackbarHostState = snackbarHostState,
                        isPackageInstalled = app.actionExecutor::isPackageInstalled,
                        onStartService = {
                            if (!tryStartListener()) {
                                uiScope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Grant READ_LOGS and Notifications first.",
                                    )
                                }
                            }
                        },
                        onStopService = { PlusKeyListenerService.stop(this@MainActivity) },
                        onOpenSettings = { showSettings = true },
                        onEditGesture = { gesture -> editingGesture = gesture },
                        onTestGesture = { gesture ->
                            val action = config.actionFor(gesture)
                            val result = app.actionExecutor.execute(
                                action = action,
                                gesture = gesture,
                                hapticFeedback = config.hapticFeedbackEnabled,
                            )
                            uiScope.launch {
                                snackbarHostState.showSnackbar(result.message)
                            }
                        },
                        onToggleStockKeyConfirmed = { confirmed ->
                            app.configRepository.setStockKeyDisabledConfirmed(confirmed)
                            refreshPermissions()
                        },
                        onOpenSystemSettings = {
                            startActivitySafely(PermissionChecker.createSystemSettingsIntent())
                        },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(
                                    Manifest.permission.POST_NOTIFICATIONS,
                                )
                            } else {
                                refreshPermissions()
                            }
                        },
                        onOpenOverlaySettings = {
                            startActivitySafely(
                                PermissionChecker.createOverlaySettingsIntent(this@MainActivity),
                            )
                        },
                        onOpenAppInfo = {
                            startActivitySafely(
                                PermissionChecker.createAppDetailsIntent(this@MainActivity),
                            )
                        },
                        onOpenBatterySettings = {
                            startActivitySafely(
                                PermissionChecker.createBatteryOptimizationIntent(this@MainActivity),
                                fallback = PermissionChecker.createAppDetailsIntent(this@MainActivity),
                            )
                        },
                        onStartWirelessAdbSetup = {
                            if (!PermissionChecker.hasNotifications(this@MainActivity)) {
                                uiScope.launch {
                                    snackbarHostState.showSnackbar(
                                        "Allow Notifications (Step 2) first so Plus Key can show the 6-digit code prompt.",
                                    )
                                }
                            } else {
                                WirelessAdbSetupService.start(this@MainActivity)
                                startActivitySafely(
                                    PermissionChecker.createDeveloperOptionsIntent(),
                                    fallback = PermissionChecker.createSystemSettingsIntent(),
                                )
                            }
                        },
                        onCancelWirelessAdbSetup = {
                            WirelessAdbSetupService.cancel(this@MainActivity)
                        },
                        onOpenDeveloperOptions = {
                            startActivitySafely(
                                PermissionChecker.createDeveloperOptionsIntent(),
                                fallback = PermissionChecker.createSystemSettingsIntent(),
                            )
                        },
                        onSubmitManualWirelessCode = { port, code ->
                            WirelessAdbSetupService.submitManualCode(this@MainActivity, port, code)
                        },
                        onCopyAdbCommand = {
                            val clipboard =
                                getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("Plus Key ADB Command", adbCommand),
                            )
                            uiScope.launch {
                                snackbarHostState.showSnackbar("ADB command copied to clipboard")
                            }
                        },
                        onRefreshPermissions = {
                            refreshPermissions()
                            uiScope.launch {
                                val msg = if (PermissionChecker.hasReadLogs(this@MainActivity)) {
                                    "READ_LOGS granted! You can start the listener now."
                                } else {
                                    "READ_LOGS is still not granted."
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onClearEvents = { ListenerState.clearEvents() },
                    )
                }

                val activeGesture = editingGesture
                if (activeGesture != null) {
                    ActionPickerSheet(
                        gesture = activeGesture,
                        currentAction = config.actionFor(activeGesture),
                        loadInstalledApps = app.actionExecutor::loadLaunchableApps,
                        onSelectAction = { chosen ->
                            app.configRepository.setAction(activeGesture, chosen)
                            editingGesture = null
                        },
                        onDismiss = { editingGesture = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_AUTO_START, false)) {
            refreshPermissions()
            tryStartListener()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    override fun onDestroy() {
        captureManager.stopCapture()
        super.onDestroy()
    }

    private fun refreshPermissions() {
        val app = application as PlusKeyApplication
        setupStatusFlow.value = PermissionChecker.check(
            context = this,
            stockKeyDisabledConfirmed = app.configRepository.config.value.stockKeyDisabledConfirmed,
        )
    }

    private fun tryStartListener(): Boolean {
        refreshPermissions()
        if (!setupStatusFlow.value.canStartListener) {
            return false
        }
        PlusKeyListenerService.start(this)
        return true
    }

    private fun startActivitySafely(primary: Intent, fallback: Intent? = null) {
        try {
            startActivity(primary)
        } catch (_: Exception) {
            if (fallback != null) {
                try {
                    startActivity(fallback)
                } catch (_: Exception) {
                    // Ignore if no settings handler exists.
                }
            }
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "com.pluskey.app.extra.AUTO_START"
    }
}
