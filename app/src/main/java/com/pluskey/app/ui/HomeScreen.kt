package com.pluskey.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pluskey.app.adb.WirelessAdbStatus
import com.pluskey.app.model.EventRecord
import com.pluskey.app.model.GestureType
import com.pluskey.app.model.KeyAction
import com.pluskey.app.model.PlusKeyConfig
import com.pluskey.app.service.ServiceStatus
import com.pluskey.app.util.SetupStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    config: PlusKeyConfig,
    setupStatus: SetupStatus,
    serviceStatus: ServiceStatus,
    wirelessAdbStatus: WirelessAdbStatus,
    recentEvents: List<EventRecord>,
    isTorchOn: Boolean,
    adbCommand: String,
    snackbarHostState: SnackbarHostState,
    isPackageInstalled: (String) -> Boolean,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditGesture: (GestureType) -> Unit,
    onTestGesture: (GestureType) -> Unit,
    onToggleStockKeyConfirmed: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onStartWirelessAdbSetup: () -> Unit,
    onCancelWirelessAdbSetup: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onSubmitManualWirelessCode: (Int, String) -> Unit,
    onCopyAdbCommand: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onClearEvents: () -> Unit,
) {
    var setupExpanded by remember(setupStatus.isFullyConfigured) {
        mutableStateOf(!setupStatus.isFullyConfigured)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Plus Key",
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "OnePlus 15 · ColorOS 17",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings & Diagnostics",
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ServiceStatusCard(
                    serviceStatus = serviceStatus,
                    canStart = setupStatus.canStartListener,
                    onStart = onStartService,
                    onStop = onStopService,
                )
            }

            item {
                SetupChecklistCard(
                    setupStatus = setupStatus,
                    wirelessAdbStatus = wirelessAdbStatus,
                    adbCommand = adbCommand,
                    expanded = setupExpanded,
                    onToggleExpanded = { setupExpanded = !setupExpanded },
                    onToggleStockKeyConfirmed = onToggleStockKeyConfirmed,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onRequestNotifications = onRequestNotifications,
                    onOpenOverlaySettings = onOpenOverlaySettings,
                    onOpenAppInfo = onOpenAppInfo,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onStartWirelessAdbSetup = onStartWirelessAdbSetup,
                    onCancelWirelessAdbSetup = onCancelWirelessAdbSetup,
                    onOpenDeveloperOptions = onOpenDeveloperOptions,
                    onSubmitManualWirelessCode = onSubmitManualWirelessCode,
                    onCopyAdbCommand = onCopyAdbCommand,
                    onRefreshPermissions = onRefreshPermissions,
                )
            }

            item {
                Text(
                    text = "GESTURE MAPPINGS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }

            GestureType.entries.forEach { gesture ->
                item(key = gesture.id) {
                    val action = config.actionFor(gesture)
                    val warningNote = if (action is KeyAction.LaunchApp && !isPackageInstalled(action.packageName)) {
                        "Not installed yet — tap to pick another app"
                    } else {
                        null
                    }
                    GestureMappingCard(
                        gesture = gesture,
                        action = action,
                        isTorchOn = isTorchOn,
                        warningNote = warningNote,
                        onClick = { onEditGesture(gesture) },
                        onTest = { onTestGesture(gesture) },
                    )
                }
            }

            if (recentEvents.isNotEmpty()) {
                item {
                    RecentActivityCard(
                        events = recentEvents.take(6),
                        onClear = onClearEvents,
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ServiceStatusCard(
    serviceStatus: ServiceStatus,
    canStart: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val isActive = serviceStatus is ServiceStatus.Listening || serviceStatus is ServiceStatus.Starting
    val statusColor = when (serviceStatus) {
        is ServiceStatus.Listening -> Color(0xFF22C55E)
        is ServiceStatus.Starting -> Color(0xFFF59E0B)
        is ServiceStatus.Error -> MaterialTheme.colorScheme.error
        is ServiceStatus.Stopped -> MaterialTheme.colorScheme.outline
    }

    val title = when (serviceStatus) {
        is ServiceStatus.Listening -> "Active & Listening"
        is ServiceStatus.Starting -> "Starting Listener…"
        is ServiceStatus.Error -> "Attention Needed"
        is ServiceStatus.Stopped -> if (canStart) "Listener Paused" else "Complete Setup First"
    }

    val subtitle = when (serviceStatus) {
        is ServiceStatus.Listening -> {
            if (serviceStatus.lastSummary != null) {
                "Presses: ${serviceStatus.pressCount} · Last: ${serviceStatus.lastSummary}"
            } else {
                "Press your Plus Key anytime to trigger your shortcuts."
            }
        }
        is ServiceStatus.Starting -> "Approve Android's one-time log access prompt if shown."
        is ServiceStatus.Error -> serviceStatus.message
        is ServiceStatus.Stopped -> {
            if (canStart) {
                "Tap Start to listen for Plus Key presses."
            } else {
                "Grant READ_LOGS and Notifications below to activate."
            }
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (isActive) {
                    FilledTonalButton(
                        onClick = onStop,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop")
                    }
                } else {
                    Button(
                        onClick = onStart,
                        enabled = canStart,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (serviceStatus is ServiceStatus.Error) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun SetupChecklistCard(
    setupStatus: SetupStatus,
    wirelessAdbStatus: WirelessAdbStatus,
    adbCommand: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleStockKeyConfirmed: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onStartWirelessAdbSetup: () -> Unit,
    onCancelWirelessAdbSetup: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onSubmitManualWirelessCode: (Int, String) -> Unit,
    onCopyAdbCommand: () -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    var showPcAdbCommand by remember { mutableStateOf(false) }
    var showManualCodeEntry by remember { mutableStateOf(false) }
    var manualPortInput by remember { mutableStateOf("") }
    var manualCodeInput by remember { mutableStateOf("") }

    val completedSteps = listOf(
        setupStatus.stockKeyDisabledConfirmed,
        setupStatus.hasNotificationPermission,
        setupStatus.hasOverlayPermission,
        setupStatus.isBatteryOptimizationIgnored,
        setupStatus.hasReadLogsPermission,
    ).count { it }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (setupStatus.isFullyConfigured) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.WarningAmber
                    },
                    contentDescription = null,
                    tint = if (setupStatus.isFullyConfigured) {
                        Color(0xFF22C55E)
                    } else {
                        Color(0xFFF59E0B)
                    },
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (setupStatus.isFullyConfigured) {
                            "One-Time Setup Complete"
                        } else {
                            "Quick Setup ($completedSteps/5)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "No root and no Accessibility Service required",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider()

                    // Step 1: Stock Plus Key = Do nothing
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = setupStatus.stockKeyDisabledConfirmed,
                            onCheckedChange = onToggleStockKeyConfirmed,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "1. Set stock Plus Key to \"Do nothing\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "In Settings → Plus Key, choose Do nothing so Mind Space doesn't fire at the same time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onOpenSystemSettings) {
                            Text("Settings")
                        }
                    }

                    // Step 2: Notifications
                    SetupStepRow(
                        done = setupStatus.hasNotificationPermission,
                        title = "2. Allow Notifications",
                        description = "Required for Wireless Debugging pairing prompt and background listener.",
                        buttonLabel = "Allow",
                        onAction = onRequestNotifications,
                    )

                    // Step 3: Overlay permission (+ Restricted Settings App Info shortcut)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SetupStepRow(
                            done = setupStatus.hasOverlayPermission,
                            title = "3. Display Over Other Apps",
                            description = "Lets Plus Key open Google Assistant & Antigravity from the background.",
                            buttonLabel = "Enable",
                            onAction = onOpenOverlaySettings,
                        )
                        if (!setupStatus.hasOverlayPermission) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 30.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Greyed out? Open App Info → ⋮ menu → Allow restricted settings.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onOpenAppInfo) {
                                    Text("App Info")
                                }
                            }
                        }
                    }

                    // Step 4: Battery optimization
                    SetupStepRow(
                        done = setupStatus.isBatteryOptimizationIgnored,
                        title = "4. Unrestricted Battery",
                        description = "Prevents ColorOS from killing the listener in the background.",
                        buttonLabel = "Allow",
                        onAction = onOpenBatterySettings,
                    )

                    // Step 5: READ_LOGS via Wireless Debugging (No PC) or USB ADB
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (setupStatus.hasReadLogsPermission) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (setupStatus.hasReadLogsPermission) {
                                    Color(0xFF22C55E)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "5. Grant Log Reading Permission (One-Time)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (setupStatus.hasReadLogsPermission) {
                                        "Granted! Survives reboots and same-key updates."
                                    } else {
                                        "Grant directly from this phone via Wireless Debugging (no PC needed), or use USB ADB."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (!setupStatus.hasReadLogsPermission) {
                            val isWirelessActive = wirelessAdbStatus is WirelessAdbStatus.Searching ||
                                wirelessAdbStatus is WirelessAdbStatus.PairingFound ||
                                wirelessAdbStatus is WirelessAdbStatus.Working

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "On-Device Setup (No PC)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "1. Connect to Wi-Fi and enable Developer options → Disable permission monitoring.\n" +
                                            "2. Tap Start Wireless Setup below.\n" +
                                            "3. Turn ON Wireless debugging → tap Pair device with pairing code.\n" +
                                            "4. Pull down the notification and enter the 6-digit code.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )

                                    when (wirelessAdbStatus) {
                                        is WirelessAdbStatus.Searching -> {
                                            Text(
                                                text = "Searching for Wireless Debugging pairing dialog…",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        is WirelessAdbStatus.PairingFound -> {
                                            Text(
                                                text = "Pairing service found (port ${wirelessAdbStatus.port}). Pull down the notification to enter the 6-digit code.",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFF22C55E),
                                            )
                                        }
                                        is WirelessAdbStatus.Working -> {
                                            Text(
                                                text = wirelessAdbStatus.message,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        is WirelessAdbStatus.Success -> {
                                            Text(
                                                text = wirelessAdbStatus.message,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFF22C55E),
                                            )
                                        }
                                        is WirelessAdbStatus.Error -> {
                                            Text(
                                                text = wirelessAdbStatus.message,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                        is WirelessAdbStatus.Idle -> Unit
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (isWirelessActive) {
                                            Button(onClick = onOpenDeveloperOptions) {
                                                Text("Developer Options")
                                            }
                                            OutlinedButton(onClick = onCancelWirelessAdbSetup) {
                                                Text("Cancel")
                                            }
                                        } else {
                                            Button(onClick = onStartWirelessAdbSetup) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Wifi,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Start Wireless Setup")
                                            }
                                        }
                                    }

                                    TextButton(
                                        onClick = { showManualCodeEntry = !showManualCodeEntry },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                    ) {
                                        Text(
                                            if (showManualCodeEntry) {
                                                "Hide manual port & code entry"
                                            } else {
                                                "Using split-screen? Enter port & code manually"
                                            },
                                        )
                                    }

                                    AnimatedVisibility(visible = showManualCodeEntry) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedTextField(
                                                    value = manualPortInput,
                                                    onValueChange = { manualPortInput = it.filter(Char::isDigit).take(5) },
                                                    label = { Text("Pairing port") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                OutlinedTextField(
                                                    value = manualCodeInput,
                                                    onValueChange = { manualCodeInput = it.filter(Char::isDigit).take(6) },
                                                    label = { Text("6-digit code") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = {
                                                    val parsedPort = manualPortInput.toIntOrNull() ?: -1
                                                    onSubmitManualWirelessCode(parsedPort, manualCodeInput)
                                                },
                                                enabled = manualCodeInput.length == 6 &&
                                                    (manualPortInput.toIntOrNull() ?: 0) > 0,
                                            ) {
                                                Text("Pair & Grant READ_LOGS")
                                            }
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { showPcAdbCommand = !showPcAdbCommand }) {
                                    Text(
                                        if (showPcAdbCommand) {
                                            "Hide PC ADB Command"
                                        } else {
                                            "Or Use PC (USB ADB)"
                                        },
                                    )
                                }
                                TextButton(onClick = onRefreshPermissions) {
                                    Text("Check Again")
                                }
                            }

                            AnimatedVisibility(visible = showPcAdbCommand) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = adbCommand,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                    OutlinedButton(onClick = onCopyAdbCommand) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy Command")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStepRow(
    done: Boolean,
    title: String,
    description: String,
    buttonLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!done) {
            TextButton(onClick = onAction) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
private fun GestureMappingCard(
    gesture: GestureType,
    action: KeyAction,
    isTorchOn: Boolean,
    warningNote: String?,
    onClick: () -> Unit,
    onTest: () -> Unit,
) {
    val icon: ImageVector = when (action) {
        is KeyAction.GoogleAssistant -> Icons.Rounded.Mic
        is KeyAction.ToggleFlashlight -> if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
        is KeyAction.LaunchApp -> {
            if (action.packageName == KeyAction.ANTIGRAVITY_PACKAGE) {
                Icons.Rounded.RocketLaunch
            } else {
                Icons.Rounded.Apps
            }
        }
        is KeyAction.None -> Icons.Rounded.Block
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = gesture.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (action is KeyAction.ToggleFlashlight && isTorchOn) {
                        "${action.displayTitle} (ON)"
                    } else {
                        action.displayTitle
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (warningNote != null) {
                    Text(
                        text = warningNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF59E0B),
                    )
                } else {
                    Text(
                        text = action.displaySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (action !is KeyAction.None) {
                FilledTonalIconButton(onClick = onTest) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Test ${action.displayTitle}",
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentActivityCard(
    events: List<EventRecord>,
    onClear: () -> Unit,
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onClear,
                    colors = ButtonDefaults.textButtonColors(),
                ) {
                    Text("Clear")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            events.forEachIndexed { index, record ->
                if (index > 0) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = timeFormatter.format(Date(record.timestampMs)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${record.gesture.title} → ${record.actionTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = record.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (record.success) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
