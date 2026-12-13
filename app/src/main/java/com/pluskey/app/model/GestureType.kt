package com.pluskey.app.model

/**
 * Supported physical Plus Key gestures.
 * New gestures (e.g., triple press) can be added here without changing the core UI flow.
 */
enum class GestureType(
    val id: String,
    val title: String,
    val description: String,
) {
    SINGLE_PRESS(
        id = "single_press",
        title = "Single Press",
        description = "Tap the Plus Key once",
    ),
    DOUBLE_PRESS(
        id = "double_press",
        title = "Double Press",
        description = "Tap the Plus Key twice quickly",
    ),
    LONG_PRESS(
        id = "long_press",
        title = "Long Press",
        description = "Press and hold the Plus Key",
    ),
}
