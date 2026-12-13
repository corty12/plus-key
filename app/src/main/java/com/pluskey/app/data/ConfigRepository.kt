package com.pluskey.app.data

import android.content.Context
import android.content.SharedPreferences
import com.pluskey.app.model.GestureType
import com.pluskey.app.model.KeyAction
import com.pluskey.app.model.PlusKeyConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists and streams Plus Key settings via SharedPreferences.
 */
class ConfigRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<PlusKeyConfig> = _config.asStateFlow()

    fun setAction(gesture: GestureType, action: KeyAction) {
        val updated = _config.value.withAction(gesture, action)
        saveAction(gesture, action)
        _config.value = updated
    }

    fun setDoublePressWindowMs(valueMs: Long) {
        val clamped = valueMs.coerceIn(
            PlusKeyConfig.MIN_DOUBLE_PRESS_WINDOW_MS,
            PlusKeyConfig.MAX_DOUBLE_PRESS_WINDOW_MS,
        )
        prefs.edit().putLong(KEY_DOUBLE_PRESS_WINDOW_MS, clamped).apply()
        _config.value = _config.value.copy(doublePressWindowMs = clamped)
    }

    fun setLongPressThresholdMs(valueMs: Long) {
        val clamped = valueMs.coerceIn(
            PlusKeyConfig.MIN_LONG_PRESS_THRESHOLD_MS,
            PlusKeyConfig.MAX_LONG_PRESS_THRESHOLD_MS,
        )
        prefs.edit().putLong(KEY_LONG_PRESS_THRESHOLD_MS, clamped).apply()
        _config.value = _config.value.copy(longPressThresholdMs = clamped)
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, enabled).apply()
        _config.value = _config.value.copy(hapticFeedbackEnabled = enabled)
    }

    fun setKeyMatchPattern(pattern: String) {
        val normalized = pattern.trim().ifEmpty { PlusKeyConfig.DEFAULT_KEY_MATCH_PATTERN }
        prefs.edit().putString(KEY_MATCH_PATTERN, normalized).apply()
        _config.value = _config.value.copy(keyMatchPattern = normalized)
    }

    fun setRequireSystemUid(required: Boolean) {
        prefs.edit().putBoolean(KEY_REQUIRE_SYSTEM_UID, required).apply()
        _config.value = _config.value.copy(requireSystemUid = required)
    }

    fun setStockKeyDisabledConfirmed(confirmed: Boolean) {
        prefs.edit().putBoolean(KEY_STOCK_DISABLED_CONFIRMED, confirmed).apply()
        _config.value = _config.value.copy(stockKeyDisabledConfirmed = confirmed)
    }

    fun resetToDefaults() {
        val defaults = PlusKeyConfig(
            stockKeyDisabledConfirmed = _config.value.stockKeyDisabledConfirmed,
        )
        prefs.edit()
            .remove(actionTypeKey(GestureType.SINGLE_PRESS))
            .remove(actionPackageKey(GestureType.SINGLE_PRESS))
            .remove(actionLabelKey(GestureType.SINGLE_PRESS))
            .remove(actionTypeKey(GestureType.DOUBLE_PRESS))
            .remove(actionPackageKey(GestureType.DOUBLE_PRESS))
            .remove(actionLabelKey(GestureType.DOUBLE_PRESS))
            .remove(actionTypeKey(GestureType.LONG_PRESS))
            .remove(actionPackageKey(GestureType.LONG_PRESS))
            .remove(actionLabelKey(GestureType.LONG_PRESS))
            .putLong(KEY_DOUBLE_PRESS_WINDOW_MS, defaults.doublePressWindowMs)
            .putLong(KEY_LONG_PRESS_THRESHOLD_MS, defaults.longPressThresholdMs)
            .putBoolean(KEY_HAPTIC_FEEDBACK, defaults.hapticFeedbackEnabled)
            .putString(KEY_MATCH_PATTERN, defaults.keyMatchPattern)
            .putBoolean(KEY_REQUIRE_SYSTEM_UID, defaults.requireSystemUid)
            .apply()
        _config.value = defaults
    }

    private fun loadConfig(): PlusKeyConfig = PlusKeyConfig(
        singlePressAction = loadAction(GestureType.SINGLE_PRESS),
        doublePressAction = loadAction(GestureType.DOUBLE_PRESS),
        longPressAction = loadAction(GestureType.LONG_PRESS),
        doublePressWindowMs = prefs.getLong(
            KEY_DOUBLE_PRESS_WINDOW_MS,
            PlusKeyConfig.DEFAULT_DOUBLE_PRESS_WINDOW_MS,
        ),
        longPressThresholdMs = prefs.getLong(
            KEY_LONG_PRESS_THRESHOLD_MS,
            PlusKeyConfig.DEFAULT_LONG_PRESS_THRESHOLD_MS,
        ),
        hapticFeedbackEnabled = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
        keyMatchPattern = prefs.getString(
            KEY_MATCH_PATTERN,
            PlusKeyConfig.DEFAULT_KEY_MATCH_PATTERN,
        )?.takeIf { it.isNotBlank() } ?: PlusKeyConfig.DEFAULT_KEY_MATCH_PATTERN,
        requireSystemUid = prefs.getBoolean(KEY_REQUIRE_SYSTEM_UID, true),
        stockKeyDisabledConfirmed = prefs.getBoolean(KEY_STOCK_DISABLED_CONFIRMED, false),
    )

    private fun loadAction(gesture: GestureType): KeyAction {
        val type = prefs.getString(actionTypeKey(gesture), null)
            ?: return KeyAction.defaultFor(gesture)
        return when (type) {
            KeyAction.TYPE_NONE -> KeyAction.None
            KeyAction.TYPE_GOOGLE_ASSISTANT -> KeyAction.GoogleAssistant
            KeyAction.TYPE_TOGGLE_FLASHLIGHT -> KeyAction.ToggleFlashlight
            KeyAction.TYPE_LAUNCH_APP -> {
                val pkg = prefs.getString(actionPackageKey(gesture), "").orEmpty()
                val label = prefs.getString(actionLabelKey(gesture), "").orEmpty()
                if (pkg.isBlank()) {
                    KeyAction.defaultFor(gesture)
                } else {
                    KeyAction.LaunchApp(packageName = pkg, appLabel = label.ifBlank { pkg })
                }
            }
            else -> KeyAction.defaultFor(gesture)
        }
    }

    private fun saveAction(gesture: GestureType, action: KeyAction) {
        val editor = prefs.edit()
        editor.putString(actionTypeKey(gesture), action.typeId)
        if (action is KeyAction.LaunchApp) {
            editor.putString(actionPackageKey(gesture), action.packageName)
            editor.putString(actionLabelKey(gesture), action.appLabel)
        } else {
            editor.remove(actionPackageKey(gesture))
            editor.remove(actionLabelKey(gesture))
        }
        editor.apply()
    }

    private fun actionTypeKey(gesture: GestureType) = "action_${gesture.id}_type"
    private fun actionPackageKey(gesture: GestureType) = "action_${gesture.id}_pkg"
    private fun actionLabelKey(gesture: GestureType) = "action_${gesture.id}_label"

    companion object {
        private const val PREFS_NAME = "plus_key_preferences"
        private const val KEY_DOUBLE_PRESS_WINDOW_MS = "double_press_window_ms"
        private const val KEY_LONG_PRESS_THRESHOLD_MS = "long_press_threshold_ms"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_MATCH_PATTERN = "key_match_pattern"
        private const val KEY_REQUIRE_SYSTEM_UID = "require_system_uid"
        private const val KEY_STOCK_DISABLED_CONFIRMED = "stock_disabled_confirmed"
    }
}
