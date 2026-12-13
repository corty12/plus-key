package com.pluskey.app.model

/**
 * User configuration persisted locally on the device.
 */
data class PlusKeyConfig(
    val singlePressAction: KeyAction = KeyAction.defaultFor(GestureType.SINGLE_PRESS),
    val doublePressAction: KeyAction = KeyAction.defaultFor(GestureType.DOUBLE_PRESS),
    val longPressAction: KeyAction = KeyAction.defaultFor(GestureType.LONG_PRESS),
    val doublePressWindowMs: Long = DEFAULT_DOUBLE_PRESS_WINDOW_MS,
    val longPressThresholdMs: Long = DEFAULT_LONG_PRESS_THRESHOLD_MS,
    val hapticFeedbackEnabled: Boolean = true,
    val keyMatchPattern: String = DEFAULT_KEY_MATCH_PATTERN,
    val requireSystemUid: Boolean = true,
    val stockKeyDisabledConfirmed: Boolean = false,
) {
    fun actionFor(gesture: GestureType): KeyAction = when (gesture) {
        GestureType.SINGLE_PRESS -> singlePressAction
        GestureType.DOUBLE_PRESS -> doublePressAction
        GestureType.LONG_PRESS -> longPressAction
    }

    fun withAction(gesture: GestureType, action: KeyAction): PlusKeyConfig = when (gesture) {
        GestureType.SINGLE_PRESS -> copy(singlePressAction = action)
        GestureType.DOUBLE_PRESS -> copy(doublePressAction = action)
        GestureType.LONG_PRESS -> copy(longPressAction = action)
    }

    companion object {
        const val DEFAULT_DOUBLE_PRESS_WINDOW_MS = 320L
        const val DEFAULT_LONG_PRESS_THRESHOLD_MS = 450L
        const val MIN_DOUBLE_PRESS_WINDOW_MS = 180L
        const val MAX_DOUBLE_PRESS_WINDOW_MS = 600L
        const val MIN_LONG_PRESS_THRESHOLD_MS = 280L
        const val MAX_LONG_PRESS_THRESHOLD_MS = 1000L

        /**
         * Matches ColorOS 16 / 17 and OxygenOS Plus Key hardware logcat events on OnePlus 15
         * (KEYCODE_ACTION_BUTTON_CLICK / scanCode=735).
         */
        const val DEFAULT_KEY_MATCH_PATTERN = "KEYCODE_ACTION_BUTTON_CLICK|scanCode=735"
    }
}
