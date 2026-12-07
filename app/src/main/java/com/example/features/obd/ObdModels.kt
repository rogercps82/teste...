package com.example.features.obd

enum class ObdConnectionState {
    DISCONNECTED,
    PERMISSION_REQUIRED,
    BLUETOOTH_DISABLED,
    SEARCHING_DEVICES,
    CONNECTING,
    INITIALIZING_ECU,
    CONNECTED,
    RECONNECTING,
    ERROR
}

enum class ObdPidSupportStatus {
    UNKNOWN,
    SUPPORTED,
    UNSUPPORTED,
    ERROR
}

enum class ObdDtcSeverity {
    LOW,
    ATTENTION,
    URGENT
}

data class ObdBluetoothDeviceItem(
    val name: String,
    val address: String,
    val isPaired: Boolean,
    val isLikelyObdAdapter: Boolean = false
)

data class ObdDtcInfo(
    val code: String,
    val title: String,
    val meaning: String,
    val relatedSystem: String,
    val vehicleCheckAdvice: String,
    val severity: ObdDtcSeverity,
    val isPending: Boolean = false
)

data class ObdParameterDescriptor(
    val pid: Int?,
    val key: String,
    val label: String,
    val unit: String
)

data class ObdLiveSnapshot(
    val connectionState: ObdConnectionState = ObdConnectionState.DISCONNECTED,
    val selectedDeviceName: String? = null,
    val selectedDeviceAddress: String? = null,
    val protocolName: String? = null,
    val statusMessage: String = "Adaptador ELM327 desconectado.",
    val lastErrorMessage: String? = null,
    val isScanning: Boolean = false,
    val availableDevices: List<ObdBluetoothDeviceItem> = emptyList(),
    val rpm: Float? = null,
    val coolantTempC: Int? = null,
    val vehicleSpeedKmh: Int? = null,
    val engineLoadPct: Double? = null,
    val throttlePositionPct: Double? = null,
    val intakeAirTempC: Int? = null,
    val manifoldPressureKpa: Int? = null,
    val mafGramsPerSec: Double? = null,
    val batteryVoltageV: Double? = null,
    val shortTermFuelTrimPct: Double? = null,
    val longTermFuelTrimPct: Double? = null,
    val instantConsumptionKmL: Double? = null,
    val instantConsumptionSource: String? = null,
    val milActive: Boolean? = null,
    val ecuDtcCount: Int? = null,
    val supportedPids: Map<Int, ObdPidSupportStatus> = emptyMap(),
    val pidLastValidUpdateMs: Map<Int, Long> = emptyMap(),
    val dtcs: List<ObdDtcInfo> = emptyList(),
    val lastDtcReadTimestampMs: Long? = null,
    val lastUpdatedMs: Long? = null
) {
    val isConnected: Boolean
        get() = connectionState == ObdConnectionState.CONNECTED

    val isConnectingOrInitializing: Boolean
        get() = connectionState == ObdConnectionState.CONNECTING ||
            connectionState == ObdConnectionState.INITIALIZING_ECU ||
            connectionState == ObdConnectionState.RECONNECTING

    fun isPidReadingStale(pid: Int, nowMs: Long, staleAfterMs: Long = 12_000L): Boolean {
        val lastValidAt = pidLastValidUpdateMs[pid] ?: return false
        val age = nowMs - lastValidAt
        return age > staleAfterMs || age < 0L
    }

    fun getPidStatus(pid: Int): ObdPidSupportStatus {
        return supportedPids[pid] ?: ObdPidSupportStatus.UNKNOWN
    }
}
