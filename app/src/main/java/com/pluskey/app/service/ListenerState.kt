package com.pluskey.app.service

import com.pluskey.app.model.EventRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface ServiceStatus {
    data object Stopped : ServiceStatus
    data object Starting : ServiceStatus
    data class Listening(val pressCount: Int = 0, val lastSummary: String? = null) : ServiceStatus
    data class Error(val message: String) : ServiceStatus
}

/**
 * Shared in-process state exposed by [PlusKeyListenerService] to UI and Quick Settings tile.
 */
object ListenerState {
    private const val MAX_RECENT_EVENTS = 25

    private val _status = MutableStateFlow<ServiceStatus>(ServiceStatus.Stopped)
    val status: StateFlow<ServiceStatus> = _status.asStateFlow()

    private val _recentEvents = MutableStateFlow<List<EventRecord>>(emptyList())
    val recentEvents: StateFlow<List<EventRecord>> = _recentEvents.asStateFlow()

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    fun updateStatus(status: ServiceStatus) {
        _status.value = status
    }

    fun recordEvent(record: EventRecord) {
        _recentEvents.update { current ->
            (listOf(record) + current).take(MAX_RECENT_EVENTS)
        }
        val current = _status.value
        val nextCount = if (current is ServiceStatus.Listening) current.pressCount + 1 else 1
        _status.value = ServiceStatus.Listening(
            pressCount = nextCount,
            lastSummary = "${record.gesture.title} → ${record.actionTitle}",
        )
    }

    fun clearEvents() {
        _recentEvents.value = emptyList()
    }

    fun updateTorchState(enabled: Boolean) {
        _isTorchOn.value = enabled
    }
}
