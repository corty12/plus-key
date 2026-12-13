package com.pluskey.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class SetupStatus(
    val hasReadLogsPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val hasOverlayPermission: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val stockKeyDisabledConfirmed: Boolean,
) {
    val canStartListener: Boolean
        get() = hasReadLogsPermission && hasNotificationPermission

    val isFullyConfigured: Boolean
        get() = hasReadLogsPermission &&
            hasNotificationPermission &&
            hasOverlayPermission &&
            isBatteryOptimizationIgnored &&
            stockKeyDisabledConfirmed
}

object PermissionChecker {

    fun check(context: Context, stockKeyDisabledConfirmed: Boolean): SetupStatus {
        return SetupStatus(
            hasReadLogsPermission = hasReadLogs(context),
            hasNotificationPermission = hasNotifications(context),
            hasOverlayPermission = Settings.canDrawOverlays(context),
            isBatteryOptimizationIgnored = isIgnoringBatteryOptimizations(context),
            stockKeyDisabledConfirmed = stockKeyDisabledConfirmed,
        )
    }

    fun hasReadLogs(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_LOGS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun adbGrantCommand(context: Context): String {
        return "adb shell pm grant ${context.packageName} android.permission.READ_LOGS"
    }

    fun createOverlaySettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createBatteryOptimizationIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createSystemSettingsIntent(): Intent {
        return Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createDeveloperOptionsIntent(): Intent {
        return Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
