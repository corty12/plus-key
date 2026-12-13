package com.pluskey.app.model

/**
 * Extensible set of actions that can be assigned to any Plus Key gesture.
 */
sealed interface KeyAction {
    val typeId: String
    val displayTitle: String
    val displaySubtitle: String

    data object None : KeyAction {
        override val typeId: String = TYPE_NONE
        override val displayTitle: String = "Do Nothing"
        override val displaySubtitle: String = "Ignore this gesture"
    }

    data object GoogleAssistant : KeyAction {
        override val typeId: String = TYPE_GOOGLE_ASSISTANT
        override val displayTitle: String = "Google Assistant"
        override val displaySubtitle: String = "Open Google Assistant or Gemini"
    }

    data object ToggleFlashlight : KeyAction {
        override val typeId: String = TYPE_TOGGLE_FLASHLIGHT
        override val displayTitle: String = "Toggle Flashlight"
        override val displaySubtitle: String = "Turn the rear camera torch on or off"
    }

    data class LaunchApp(
        val packageName: String,
        val appLabel: String,
    ) : KeyAction {
        override val typeId: String = TYPE_LAUNCH_APP
        override val displayTitle: String = appLabel.ifBlank { packageName }
        override val displaySubtitle: String = "Open app ($packageName)"
    }

    companion object {
        const val TYPE_NONE = "none"
        const val TYPE_GOOGLE_ASSISTANT = "google_assistant"
        const val TYPE_TOGGLE_FLASHLIGHT = "toggle_flashlight"
        const val TYPE_LAUNCH_APP = "launch_app"

        const val ANTIGRAVITY_PACKAGE = "com.google.android.apps.antigravity"
        const val ANTIGRAVITY_LABEL = "Antigravity"

        fun defaultAntigravityAction(): LaunchApp = LaunchApp(
            packageName = ANTIGRAVITY_PACKAGE,
            appLabel = ANTIGRAVITY_LABEL,
        )

        fun defaultFor(gesture: GestureType): KeyAction = when (gesture) {
            GestureType.SINGLE_PRESS -> GoogleAssistant
            GestureType.DOUBLE_PRESS -> defaultAntigravityAction()
            GestureType.LONG_PRESS -> ToggleFlashlight
        }
    }
}
