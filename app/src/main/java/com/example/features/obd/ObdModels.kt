package com.example.features.obd

import kotlin.math.max

const val OBD_SENSOR_VALIDITY_TIMEOUT_MS: Long = 12_000L
const val OBD_ATRV_VOLTAGE_TIMESTAMP_KEY: Int = -0x42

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

enum class ObdSensorFreshnessState {
    UPDATED,
    STALE_SIGNAL,
    NO_UPDATE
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
    val pidLastUpdatedMs: Map<Int, Long> = emptyMap(),
    val dtcs: List<ObdDtcInfo> = emptyList(),
    val dtcsBeforeLastClear: List<ObdDtcInfo> = emptyList(),
    val lastDtcReadTimestampMs: Long? = null,
    val lastDtcClearTimestampMs: Long? = null,
    val lastSuccessfulEcuResponseMs: Long? = null,
    val lastUpdatedMs: Long? = null
) {
    val isConnected: Boolean
        get() = connectionState == ObdConnectionState.CONNECTED

    val isConnectingOrInitializing: Boolean
        get() = connectionState == ObdConnectionState.CONNECTING ||
            connectionState == ObdConnectionState.INITIALIZING_ECU ||
            connectionState == ObdConnectionState.RECONNECTING

    fun getPidStatus(pid: Int): ObdPidSupportStatus {
        return supportedPids[pid] ?: ObdPidSupportStatus.UNKNOWN
    }

    fun getPidLastUpdatedMs(pid: Int): Long? = pidLastUpdatedMs[pid]

    fun getVoltageLastUpdatedMs(): Long? {
        val pidTs = pidLastUpdatedMs[Elm327ProtocolEngine.PID_CONTROL_MODULE_VOLTAGE]
        val atrvTs = pidLastUpdatedMs[OBD_ATRV_VOLTAGE_TIMESTAMP_KEY]
        return when {
            pidTs != null && atrvTs != null -> max(pidTs, atrvTs)
            else -> pidTs ?: atrvTs
        }
    }

    fun isTimestampFresh(
        timestampMs: Long?,
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): Boolean {
        if (!isConnected || timestampMs == null) return false
        val age = try {
            Math.subtractExact(nowMs, timestampMs)
        } catch (_: ArithmeticException) {
            return false
        }
        return age in 0L..maxAgeMs
    }

    fun isPidFresh(
        pid: Int,
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): Boolean = isTimestampFresh(pidLastUpdatedMs[pid], nowMs, maxAgeMs)

    fun isVoltageFresh(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): Boolean = isTimestampFresh(getVoltageLastUpdatedMs(), nowMs, maxAgeMs)

    /**
     * Comunicação global com a ECU, independente dos sensores exigidos pelo cálculo de consumo.
     */
    fun getEcuCommunicationFreshnessState(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): ObdSensorFreshnessState {
        if (!isConnected) return ObdSensorFreshnessState.NO_UPDATE
        val timestamp = lastSuccessfulEcuResponseMs
            ?: return ObdSensorFreshnessState.NO_UPDATE
        return if (isTimestampFresh(timestamp, nowMs, maxAgeMs)) {
            ObdSensorFreshnessState.UPDATED
        } else {
            ObdSensorFreshnessState.STALE_SIGNAL
        }
    }

    fun getPidFreshnessState(
        pid: Int,
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): ObdSensorFreshnessState {
        if (!isConnected) return ObdSensorFreshnessState.NO_UPDATE
        val ts = pidLastUpdatedMs[pid] ?: return ObdSensorFreshnessState.NO_UPDATE
        return if (isTimestampFresh(ts, nowMs, maxAgeMs)) {
            ObdSensorFreshnessState.UPDATED
        } else {
            ObdSensorFreshnessState.STALE_SIGNAL
        }
    }

    fun getVoltageFreshnessState(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): ObdSensorFreshnessState {
        if (!isConnected) return ObdSensorFreshnessState.NO_UPDATE
        val ts = getVoltageLastUpdatedMs() ?: return ObdSensorFreshnessState.NO_UPDATE
        return if (isTimestampFresh(ts, nowMs, maxAgeMs)) {
            ObdSensorFreshnessState.UPDATED
        } else {
            ObdSensorFreshnessState.STALE_SIGNAL
        }
    }

    fun getFuelTrimFreshnessState(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): ObdSensorFreshnessState {
        if (!isConnected) return ObdSensorFreshnessState.NO_UPDATE
        val stftFresh = isPidFresh(Elm327ProtocolEngine.PID_STFT_B1, nowMs, maxAgeMs)
        val ltftFresh = isPidFresh(Elm327ProtocolEngine.PID_LTFT_B1, nowMs, maxAgeMs)
        if (stftFresh || ltftFresh) return ObdSensorFreshnessState.UPDATED
        val hadAnyTrim = pidLastUpdatedMs.containsKey(Elm327ProtocolEngine.PID_STFT_B1) ||
            pidLastUpdatedMs.containsKey(Elm327ProtocolEngine.PID_LTFT_B1)
        return if (hadAnyTrim) ObdSensorFreshnessState.STALE_SIGNAL else ObdSensorFreshnessState.NO_UPDATE
    }

    /**
     * Verifica se TODOS os sensores necessários para o cálculo real do consumo instantâneo
     * estão com leituras válidas dentro da janela de 12 segundos.
     */
    fun areInstantConsumptionSensorsFresh(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): Boolean {
        if (!isConnected) return false
        val speedFresh = vehicleSpeedKmh != null &&
            isPidFresh(Elm327ProtocolEngine.PID_VEHICLE_SPEED, nowMs, maxAgeMs)
        if (!speedFresh) return false

        val mafFresh = mafGramsPerSec != null &&
            mafGramsPerSec.isFinite() &&
            mafGramsPerSec > 0.1 &&
            isPidFresh(Elm327ProtocolEngine.PID_MAF_FLOW, nowMs, maxAgeMs)
        if (mafFresh) return true

        val rpmFresh = rpm != null &&
            rpm.isFinite() &&
            isPidFresh(Elm327ProtocolEngine.PID_ENGINE_RPM, nowMs, maxAgeMs)
        val mapFresh = manifoldPressureKpa != null &&
            isPidFresh(Elm327ProtocolEngine.PID_INTAKE_MAP, nowMs, maxAgeMs)
        val iatFresh = intakeAirTempC != null &&
            isPidFresh(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, nowMs, maxAgeMs)

        return rpmFresh && mapFresh && iatFresh
    }

    fun getInstantConsumptionFreshnessState(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): ObdSensorFreshnessState {
        if (!isConnected) return ObdSensorFreshnessState.NO_UPDATE

        // Com velocidade válida abaixo de 3 km/h, o consumo não é calculável por projeto.
        // Isso não representa falha da ECU nem sinal de consumo desatualizado.
        val speedIsFresh = vehicleSpeedKmh != null &&
            isPidFresh(Elm327ProtocolEngine.PID_VEHICLE_SPEED, nowMs, maxAgeMs)
        if (speedIsFresh && vehicleSpeedKmh!! < 3) {
            return ObdSensorFreshnessState.UPDATED
        }

        if (areInstantConsumptionSensorsFresh(nowMs, maxAgeMs)) {
            return ObdSensorFreshnessState.UPDATED
        }
        val requiredPids = if (mafGramsPerSec != null || pidLastUpdatedMs.containsKey(Elm327ProtocolEngine.PID_MAF_FLOW)) {
            listOf(
                Elm327ProtocolEngine.PID_VEHICLE_SPEED,
                Elm327ProtocolEngine.PID_MAF_FLOW
            )
        } else {
            listOf(
                Elm327ProtocolEngine.PID_VEHICLE_SPEED,
                Elm327ProtocolEngine.PID_ENGINE_RPM,
                Elm327ProtocolEngine.PID_INTAKE_MAP,
                Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP
            )
        }
        val anyStaleRequired = requiredPids.any { pid ->
            val ts = pidLastUpdatedMs[pid]
            ts != null && !isTimestampFresh(ts, nowMs, maxAgeMs)
        }
        return if (anyStaleRequired) {
            ObdSensorFreshnessState.STALE_SIGNAL
        } else {
            ObdSensorFreshnessState.NO_UPDATE
        }
    }

    /**
     * Remove valores antigos cuja janela de validade de 12 segundos expirou para impedir
     * exibição de leituras obsoletas como se fossem atuais.
     */
    fun expireStaleSensors(
        nowMs: Long,
        maxAgeMs: Long = OBD_SENSOR_VALIDITY_TIMEOUT_MS
    ): ObdLiveSnapshot {
        val freshRpm = rpm.takeIf { isPidFresh(Elm327ProtocolEngine.PID_ENGINE_RPM, nowMs, maxAgeMs) }
        val freshCoolant = coolantTempC.takeIf { isPidFresh(Elm327ProtocolEngine.PID_COOLANT_TEMP, nowMs, maxAgeMs) }
        val freshSpeed = vehicleSpeedKmh.takeIf { isPidFresh(Elm327ProtocolEngine.PID_VEHICLE_SPEED, nowMs, maxAgeMs) }
        val freshLoad = engineLoadPct.takeIf { isPidFresh(Elm327ProtocolEngine.PID_ENGINE_LOAD, nowMs, maxAgeMs) }
        val freshThrottle = throttlePositionPct.takeIf { isPidFresh(Elm327ProtocolEngine.PID_THROTTLE_POS, nowMs, maxAgeMs) }
        val freshIat = intakeAirTempC.takeIf { isPidFresh(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, nowMs, maxAgeMs) }
        val freshMap = manifoldPressureKpa.takeIf { isPidFresh(Elm327ProtocolEngine.PID_INTAKE_MAP, nowMs, maxAgeMs) }
        val freshMaf = mafGramsPerSec.takeIf { isPidFresh(Elm327ProtocolEngine.PID_MAF_FLOW, nowMs, maxAgeMs) }
        val freshVoltage = batteryVoltageV.takeIf { isVoltageFresh(nowMs, maxAgeMs) }
        val freshStft = shortTermFuelTrimPct.takeIf { isPidFresh(Elm327ProtocolEngine.PID_STFT_B1, nowMs, maxAgeMs) }
        val freshLtft = longTermFuelTrimPct.takeIf { isPidFresh(Elm327ProtocolEngine.PID_LTFT_B1, nowMs, maxAgeMs) }

        val candidate = copy(
            rpm = freshRpm,
            coolantTempC = freshCoolant,
            vehicleSpeedKmh = freshSpeed,
            engineLoadPct = freshLoad,
            throttlePositionPct = freshThrottle,
            intakeAirTempC = freshIat,
            manifoldPressureKpa = freshMap,
            mafGramsPerSec = freshMaf,
            batteryVoltageV = freshVoltage,
            shortTermFuelTrimPct = freshStft,
            longTermFuelTrimPct = freshLtft
        )

        val consumptionSensorsFresh = candidate.areInstantConsumptionSensorsFresh(nowMs, maxAgeMs)
        return candidate.copy(
            instantConsumptionKmL = instantConsumptionKmL.takeIf { consumptionSensorsFresh },
            instantConsumptionSource = instantConsumptionSource.takeIf { consumptionSensorsFresh }
        )
    }
}
