package com.pluskey.app.adb

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface WirelessAdbStatus {
    data object Idle : WirelessAdbStatus
    data object Searching : WirelessAdbStatus
    data class PairingFound(val host: String, val port: Int) : WirelessAdbStatus
    data class Working(val message: String) : WirelessAdbStatus
    data class Success(val message: String) : WirelessAdbStatus
    data class Error(val message: String) : WirelessAdbStatus
}

object WirelessAdbState {
    private val _status = MutableStateFlow<WirelessAdbStatus>(WirelessAdbStatus.Idle)
    val status: StateFlow<WirelessAdbStatus> = _status.asStateFlow()

    fun update(status: WirelessAdbStatus) {
        _status.value = status
    }

    fun reset() {
        _status.value = WirelessAdbStatus.Idle
    }
}
