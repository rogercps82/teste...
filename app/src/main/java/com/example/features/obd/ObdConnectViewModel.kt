package com.example.features.obd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.StateFlow

class ObdConnectViewModel(
    private val coordinator: ObdConnectionCoordinator
) : ViewModel() {

    val uiState: StateFlow<ObdLiveSnapshot> = coordinator.snapshot

    fun refreshDevicesAndPermissions() {
        coordinator.refreshAvailabilityAndPairedDevices()
    }

    fun startSearch() {
        coordinator.startDeviceSearch()
    }

    fun stopSearch() {
        coordinator.stopDeviceSearch()
    }

    fun selectDevice(device: ObdBluetoothDeviceItem) {
        coordinator.selectDevice(device)
    }

    fun connect(device: ObdBluetoothDeviceItem? = null) {
        coordinator.connect(device)
    }

    fun disconnect() {
        coordinator.disconnect(userInitiated = true)
    }

    fun reconnect() {
        coordinator.reconnectLastOrSelected()
    }

    fun refreshDiagnosticsReadOnly() {
        coordinator.refreshDiagnosticsReadOnly()
    }

    fun clearDtcCodes() {
        coordinator.clearDtcCodes()
    }

    fun evaluateSensorFreshness() {
        coordinator.evaluateSensorFreshness()
    }

    class Factory(
        private val coordinator: ObdConnectionCoordinator
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ObdConnectViewModel::class.java)) {
                return ObdConnectViewModel(coordinator) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
