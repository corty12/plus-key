package com.pluskey.app.model

/**
 * Record of a triggered gesture for the in-app activity log.
 */
data class EventRecord(
    val timestampMs: Long,
    val gesture: GestureType,
    val actionTitle: String,
    val success: Boolean,
    val detail: String,
)
