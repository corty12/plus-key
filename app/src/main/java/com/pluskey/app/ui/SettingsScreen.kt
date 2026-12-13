package com.pluskey.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pluskey.app.BuildConfig
import com.pluskey.app.diagnostics.CapturedLogLine
import com.pluskey.app.model.PlusKeyConfig
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    config: PlusKeyConfig,
    hasReadLogs: Boolean,
    isCapturing: Boolean,
    capturedLines: List<CapturedLogLine>,
    onBack: () -> Unit,
    onUpdateDoublePressWindow: (Long) -> Unit,
    onUpdateLongPressThreshold: (Long) -> Unit,
    onToggleHapticFeedback: (Boolean) -> Unit,
    onUpdateKeyPattern: (String) -> Unit,
    onToggleRequireSystemUid: (Boolean) -> Unit,
    onStartCapture: () -> Unit,
    onStopCapture: () -> Unit,
    onResetDefaults: () -> Unit,
) {
    var patternInput by remember(config.keyMatchPattern) {
        mutableStateOf(config.keyMatchPattern)
    }

    DisposableEffect(Unit) {
        onDispose {
            onStopCapture()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings & Diagnostics", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Gesture Timing & Feedback",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Double-press window", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${config.doublePressWindowMs} ms",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = config.doublePressWindowMs.toFloat(),
                                onValueChange = { onUpdateDoublePressWindow(it.roundToLong()) },
                                valueRange = PlusKeyConfig.MIN_DOUBLE_PRESS_WINDOW_MS.toFloat()..
                                    PlusKeyConfig.MAX_DOUBLE_PRESS_WINDOW_MS.toFloat(),
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Long-press duration", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${config.longPressThresholdMs} ms",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = config.longPressThresholdMs.toFloat(),
                                onValueChange = { onUpdateLongPressThreshold(it.roundToLong()) },
                                valueRange = PlusKeyConfig.MIN_LONG_PRESS_THRESHOLD_MS.toFloat()..
                                    PlusKeyConfig.MAX_LONG_PRESS_THRESHOLD_MS.toFloat(),
                            )
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Haptic feedback",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "Vibrate subtly when a Plus Key gesture triggers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = config.hapticFeedbackEnabled,
                                onCheckedChange = onToggleHapticFeedback,
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Plus Key Logcat Detector",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Pre-configured for OnePlus 15 on ColorOS 16/17. Use the live capture below if a firmware update changes the key code.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value = patternInput,
                            onValueChange = { patternInput = it },
                            label = { Text("Logcat match pattern (regex)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onUpdateKeyPattern(patternInput) },
                                enabled = patternInput.trim() != config.keyMatchPattern,
                            ) {
                                Text("Save Pattern")
                            }
                            TextButton(
                                onClick = {
                                    patternInput = PlusKeyConfig.DEFAULT_KEY_MATCH_PATTERN
                                    onUpdateKeyPattern(PlusKeyConfig.DEFAULT_KEY_MATCH_PATTERN)
                                },
                            ) {
                                Text("OnePlus 15 Default")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Require system UID (1000)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "Prevents third-party apps from spoofing fake log lines",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = config.requireSystemUid,
                                onCheckedChange = onToggleRequireSystemUid,
                            )
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Live Key Capture",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = if (hasReadLogs) {
                                        "Start capture, press your Plus Key twice, then tap a line to adopt its pattern."
                                    } else {
                                        "Grant READ_LOGS on the home screen to use live capture."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isCapturing) {
                                OutlinedButton(onClick = onStopCapture) {
                                    Text("Stop")
                                }
                            } else {
                                Button(
                                    onClick = onStartCapture,
                                    enabled = hasReadLogs,
                                ) {
                                    Text("Capture")
                                }
                            }
                        }
                    }
                }
            }

            if (capturedLines.isNotEmpty()) {
                item {
                    Text(
                        text = "CAPTURED KEY LOGS (TAP TO USE PATTERN)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                items(capturedLines.take(15)) { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                patternInput = entry.suggestedPattern
                                onUpdateKeyPattern(entry.suggestedPattern)
                                onStopCapture()
                            },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Pattern: ${entry.suggestedPattern}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.rawLine,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reset Mappings & Settings",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Restores 1-tap Assistant, 2-tap Antigravity, Long-press Flashlight.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onResetDefaults) {
                            Text("Reset")
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Plus Key v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}
