package com.pluskey.app.action

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.pluskey.app.model.GestureType
import com.pluskey.app.model.KeyAction
import com.pluskey.app.service.ListenerState

data class ActionResult(
    val success: Boolean,
    val message: String,
)

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

/**
 * Executes configured [KeyAction] items (Google Assistant, Launch App, Toggle Flashlight)
 * and provides haptic feedback and installed-app discovery.
 */
class ActionExecutor(context: Context) {

    private val appContext = context.applicationContext
    private val cameraManager =
        appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    @Volatile
    private var torchEnabled: Boolean = false

    private var cachedTorchCameraId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == getTorchCameraId()) {
                torchEnabled = enabled
                ListenerState.updateTorchState(enabled)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == getTorchCameraId()) {
                torchEnabled = false
                ListenerState.updateTorchState(false)
            }
        }
    }

    init {
        try {
            cameraManager?.registerTorchCallback(
                torchCallback,
                Handler(Looper.getMainLooper()),
            )
        } catch (_: Exception) {
            // Camera service may be unavailable on emulators or restricted devices.
        }
    }

    fun execute(
        action: KeyAction,
        gesture: GestureType,
        hapticFeedback: Boolean,
    ): ActionResult {
        if (action is KeyAction.None) {
            return ActionResult(success = true, message = "No action configured")
        }

        if (hapticFeedback) {
            performHapticFeedback(gesture)
        }

        return when (action) {
            is KeyAction.None -> ActionResult(true, "No action configured")
            is KeyAction.GoogleAssistant -> launchGoogleAssistant()
            is KeyAction.ToggleFlashlight -> toggleFlashlight()
            is KeyAction.LaunchApp -> launchApp(action.packageName, action.appLabel)
        }
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return resolveLaunchablePackage(packageName) != null
    }

    fun resolveLaunchablePackage(packageName: String): String? {
        try {
            if (appContext.packageManager.getLaunchIntentForPackage(packageName) != null) {
                return packageName
            }
        } catch (_: Exception) {
            // Fall through to Antigravity PWA lookup.
        }
        if (packageName == KeyAction.ANTIGRAVITY_PACKAGE) {
            return findInstalledAntigravityPackage()
        }
        return null
    }

    private fun findInstalledAntigravityPackage(): String? {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.equals("Antigravity", ignoreCase = true) ||
                    (pkg.startsWith("org.chromium.webapk.") && label.contains("antigravity", ignoreCase = true))
                ) {
                    pkg
                } else {
                    null
                }
            }
            .firstOrNull()
    }

    fun loadLaunchableApps(): List<InstalledApp> {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        return resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == appContext.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                val icon = try {
                    info.loadIcon(pm)
                } catch (_: Exception) {
                    null
                }
                InstalledApp(packageName = pkg, label = label, icon = icon)
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareByDescending<InstalledApp> {
                    it.packageName == KeyAction.ANTIGRAVITY_PACKAGE ||
                        it.label.contains("antigravity", ignoreCase = true)
                }.thenBy { it.label.lowercase() },
            )
            .toList()
    }

    private fun launchGoogleAssistant(): ActionResult {
        val keyguard = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        val power = appContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val needsWakeOrUnlock = keyguard?.isKeyguardLocked == true || power?.isInteractive == false

        if (needsWakeOrUnlock) {
            return try {
                appContext.startActivity(AssistantTrampolineActivity.createIntent(appContext))
                ActionResult(success = true, message = "Opened Assistant (wake/lockscreen)")
            } catch (e: Exception) {
                ActionResult(
                    success = false,
                    message = "Could not wake screen for Assistant: ${e.localizedMessage}",
                )
            }
        }

        val candidateIntents = buildAssistantCandidateIntents(appContext)
        for (intent in candidateIntents) {
            try {
                appContext.startActivity(intent)
                return ActionResult(success = true, message = "Opened Google Assistant / Gemini")
            } catch (_: Exception) {
                // Try next fallback intent.
            }
        }

        return ActionResult(
            success = false,
            message = "Could not open Google Assistant / Gemini. Ensure Google or Gemini is installed and Display over other apps is enabled.",
        )
    }

    private fun launchApp(packageName: String, appLabel: String): ActionResult {
        val resolvedPackage = resolveLaunchablePackage(packageName)
        val launchIntent = resolvedPackage?.let {
            appContext.packageManager.getLaunchIntentForPackage(it)
        } ?: return ActionResult(
            success = false,
            message = "$appLabel ($packageName) is not installed on this device.",
        )

        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
        )

        return try {
            appContext.startActivity(launchIntent)
            ActionResult(success = true, message = "Opened $appLabel")
        } catch (e: Exception) {
            ActionResult(
                success = false,
                message = "Failed to open $appLabel: ${e.localizedMessage ?: "Permission blocked"}",
            )
        }
    }

    private fun toggleFlashlight(): ActionResult {
        val manager = cameraManager
            ?: return ActionResult(success = false, message = "Camera service unavailable")
        val cameraId = getTorchCameraId()
            ?: return ActionResult(success = false, message = "No flashlight hardware found")

        val nextState = !torchEnabled
        return try {
            manager.setTorchMode(cameraId, nextState)
            torchEnabled = nextState
            ListenerState.updateTorchState(nextState)
            ActionResult(
                success = true,
                message = if (nextState) "Flashlight turned ON" else "Flashlight turned OFF",
            )
        } catch (e: Exception) {
            ActionResult(
                success = false,
                message = "Flashlight error: ${e.localizedMessage ?: "Camera in use"}",
            )
        }
    }

    private fun getTorchCameraId(): String? {
        cachedTorchCameraId?.let { return it }
        val manager = cameraManager ?: return null

        return try {
            var fallbackId: String? = null
            for (id in manager.cameraIdList) {
                val characteristics = manager.getCameraCharacteristics(id)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (!hasFlash) continue
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cachedTorchCameraId = id
                    return id
                }
                if (fallbackId == null) {
                    fallbackId = id
                }
            }
            cachedTorchCameraId = fallbackId
            fallbackId
        } catch (_: Exception) {
            null
        }
    }

    private fun performHapticFeedback(gesture: GestureType) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager =
                    appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            val effect = when (gesture) {
                GestureType.LONG_PRESS -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                GestureType.DOUBLE_PRESS -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                GestureType.SINGLE_PRESS -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            }
            vibrator.vibrate(effect)
        } catch (_: Exception) {
            // Ignore vibration failures on devices without haptic actuators.
        }
    }

    companion object {
        fun buildAssistantCandidateIntents(context: Context): List<Intent> {
            val pm = context.packageManager
            return listOfNotNull(
                Intent("android.intent.action.VOICE_ASSIST").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                pm.getLaunchIntentForPackage("com.google.android.apps.bard")
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                pm.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
