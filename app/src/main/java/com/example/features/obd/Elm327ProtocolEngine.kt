package com.example.features.obd

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Motor de protocolo ELM327 / OBD-II estritamente SOMENTE LEITURA.
 *
 * - Suporta respostas com espaços (`ATS1`) ou sem espaços (`ATS0`), múltiplas linhas KWP/ISO9141
 *   e quadros ISO-TP CAN (`0:...`, `1:...`).
 * - Bloqueia qualquer comando de escrita, limpeza de DTCs (`04`), atuação (`08`) ou gravação EEPROM (`ATPP`).
 * - Decodifica bitmaps de PIDs suportados (`0100`, `0120`, `0140`) para jamais presumir suporte pela ECU.
 */
object Elm327ProtocolEngine {

    const val PID_MONITOR_STATUS = 0x01
    const val PID_ENGINE_LOAD = 0x04
    const val PID_COOLANT_TEMP = 0x05
    const val PID_STFT_B1 = 0x06
    const val PID_LTFT_B1 = 0x07
    const val PID_INTAKE_MAP = 0x0B
    const val PID_ENGINE_RPM = 0x0C
    const val PID_VEHICLE_SPEED = 0x0D
    const val PID_INTAKE_AIR_TEMP = 0x0F
    const val PID_MAF_FLOW = 0x10
    const val PID_THROTTLE_POS = 0x11
    const val PID_CONTROL_MODULE_VOLTAGE = 0x42

    val MONITORED_MODE_01_PIDS = listOf(
        PID_MONITOR_STATUS,
        PID_ENGINE_LOAD,
        PID_COOLANT_TEMP,
        PID_STFT_B1,
        PID_LTFT_B1,
        PID_INTAKE_MAP,
        PID_ENGINE_RPM,
        PID_VEHICLE_SPEED,
        PID_INTAKE_AIR_TEMP,
        PID_MAF_FLOW,
        PID_THROTTLE_POS,
        PID_CONTROL_MODULE_VOLTAGE
    )

    private val ALLOWED_AT_COMMANDS = setOf(
        "ATZ", "ATE0", "ATL0", "ATS0", "ATS1", "ATH0", "ATAT1", "ATAT2",
        "ATSP0", "ATSP3", "ATSP4", "ATSP5", "ATSP6",
        "ATDP", "ATDPN", "ATRV", "ATI"
    )

    val INIT_COMMANDS = listOf(
        "ATZ",
        "ATE0",
        "ATL0",
        "ATS0",
        "ATH0",
        "ATAT1",
        "ATSP0"
    )

    private val ERROR_TOKENS = listOf(
        "NO DATA",
        "UNABLE TO CONNECT",
        "BUS INIT: ...ERROR",
        "BUS INIT: ERROR",
        "CAN ERROR",
        "DATA ERROR",
        "BUFFER FULL",
        "STOPPED",
        "ERR"
    )

    fun isCommandAllowedReadOnly(command: String): Boolean {
        val normalized = command.trim().uppercase(Locale.US).replace("\\s+".toRegex(), "")
        if (normalized.isEmpty()) return false
        if (normalized.startsWith("AT")) {
            return normalized in ALLOWED_AT_COMMANDS
        }
        // Somente modos OBD-II de leitura: 01 (dados atuais), 03 (DTC confirmados), 07 (DTC pendentes), 09 (info veículo)
        if (normalized.length < 2 || normalized.length > 6 || !normalized.all { it in '0'..'9' || it in 'A'..'F' }) {
            return false
        }
        val mode = normalized.substring(0, 2)
        return mode == "01" || mode == "03" || mode == "07" || mode == "09"
    }

    fun assertReadOnlyCommand(command: String): String {
        val trimmed = command.trim().uppercase(Locale.US)
        require(isCommandAllowedReadOnly(trimmed)) {
            "Comando bloqueado pela política Somente Leitura do AUTOVEX OBD Connect: $trimmed"
        }
        return trimmed
    }

    /**
     * Autoriza exclusivamente o comando OBD-II Mode 04, chamado apenas pela ação explícita
     * "Apagar códigos" após confirmação do usuário. O comando nunca é aceito pelo canal genérico.
     */
    fun assertClearDtcCommand(command: String): String {
        val normalized = command.trim().uppercase(Locale.US).replace("\\s+".toRegex(), "")
        require(normalized == "04") {
            "Somente o comando OBD-II 04 pode ser usado nesta operação autorizada."
        }
        return "04"
    }

    fun isClearDtcResponseSuccessful(rawResponse: String): Boolean {
        if (hasProtocolError(rawResponse)) return false
        return cleanResponseLines(rawResponse).any { line ->
            line.replace(" ", "").uppercase(Locale.US).startsWith("44")
        }
    }

    fun hasProtocolError(rawResponse: String): Boolean {
        val upper = rawResponse.uppercase(Locale.US)
        return ERROR_TOKENS.any { token -> upper.contains(token) } || upper.trim() == "?"
    }

    fun cleanResponseLines(rawResponse: String): List<String> {
        return rawResponse
            .replace("\r", "\n")
            .split('\n')
            .map { line ->
                line.replace(">", "")
                    .trim()
                    .uppercase(Locale.US)
            }
            .filter { line ->
                line.isNotBlank() &&
                    !line.startsWith("SEARCHING") &&
                    !line.startsWith("BUS INIT") &&
                    !line.startsWith("ELM327")
            }
    }

    /**
     * Extrai os bytes hexadecimais de uma linha ou bloco ISO-TP de resposta OBD-II.
     */
    fun extractHexBytesFromResponse(rawResponse: String): List<Int> {
        if (hasProtocolError(rawResponse)) return emptyList()
        val lines = cleanResponseLines(rawResponse)
        val allBytes = mutableListOf<Int>()
        for (line in lines) {
            val payloadPart = if (line.length > 2 && line[0].isDigit() && line[1] == ':') {
                line.substring(2).trim()
            } else {
                line
            }
            val compactHex = payloadPart.replace(" ", "")
            if (compactHex.length >= 4 && compactHex.length % 2 == 0 &&
                compactHex.all { it in '0'..'9' || it in 'A'..'F' }
            ) {
                for (i in compactHex.indices step 2) {
                    val b = compactHex.substring(i, i + 2).toIntOrNull(16) ?: continue
                    allBytes.add(b)
                }
            }
        }
        return allBytes
    }

    /**
     * Localiza o payload de resposta Mode 01 (`41 <PID> <data...>`) dentro da resposta bruta.
     */
    fun extractMode01PayloadBytes(rawResponse: String, expectedPid: Int): List<Int>? {
        if (hasProtocolError(rawResponse)) return null
        for (line in cleanResponseLines(rawResponse)) {
            val payloadPart = if (line.length > 2 && line[0].isDigit() && line[1] == ':') {
                line.substring(2).trim()
            } else {
                line
            }
            val compact = payloadPart.replace(" ", "")
            if (compact.length < 4 || compact.length % 2 != 0) continue
            if (!compact.all { it in '0'..'9' || it in 'A'..'F' }) continue

            val bytes = (compact.indices step 2).map { idx ->
                compact.substring(idx, idx + 2).toInt(16)
            }
            for (i in 0 until bytes.size - 1) {
                if (bytes[i] == 0x41 && bytes[i + 1] == expectedPid) {
                    return bytes.drop(i + 2)
                }
            }
        }
        return null
    }

    /**
     * Decodifica resposta `0100` / `0120` / `0140` em conjunto de PIDs suportados pela ECU.
     */
    fun decodeSupportedPidsBitmap(rawResponse: String, basePid: Int): Set<Int> {
        val data = extractMode01PayloadBytes(rawResponse, basePid) ?: return emptySet()
        if (data.size < 4) return emptySet()
        val result = mutableSetOf<Int>()
        for (byteIndex in 0 until 4) {
            val byteVal = data[byteIndex]
            for (bitIndex in 0 until 8) {
                val mask = 1 shl (7 - bitIndex)
                if ((byteVal and mask) != 0) {
                    val pidNumber = basePid + 1 + (byteIndex * 8) + bitIndex
                    result.add(pidNumber)
                }
            }
        }
        return result
    }

    fun parseAtRvVoltage(rawResponse: String): Double? {
        if (hasProtocolError(rawResponse)) return null
        val match = Regex("""(\d{1,2}(?:[.,]\d{1,2})?)\s*V?""").find(rawResponse.trim()) ?: return null
        val value = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() && it in 5.0..20.0 }
    }

    fun parseProtocolDescription(rawResponse: String): String? {
        if (hasProtocolError(rawResponse)) return null
        val line = cleanResponseLines(rawResponse).lastOrNull() ?: return null
        return line.removePrefix("AUTO,").trim().takeIf { it.isNotBlank() }
    }

    fun decodeMonitorStatus0101(rawResponse: String): Pair<Boolean, Int>? {
        val data = extractMode01PayloadBytes(rawResponse, PID_MONITOR_STATUS) ?: return null
        if (data.isEmpty()) return null
        val byteA = data[0]
        val milOn = (byteA and 0x80) != 0
        val dtcCount = byteA and 0x7F
        return milOn to dtcCount
    }

    fun decodeRpm(rawResponse: String): Float? {
        val data = extractMode01PayloadBytes(rawResponse, PID_ENGINE_RPM) ?: return null
        if (data.size < 2) return null
        val rpm = ((data[0] * 256) + data[1]) / 4.0f
        return rpm.takeIf { it.isFinite() && it in 0f..12_000f }
    }

    fun decodeCoolantTempC(rawResponse: String): Int? {
        val data = extractMode01PayloadBytes(rawResponse, PID_COOLANT_TEMP) ?: return null
        if (data.isEmpty()) return null
        val temp = data[0] - 40
        return temp.takeIf { it in -40..215 }
    }

    fun decodeVehicleSpeedKmh(rawResponse: String): Int? {
        val data = extractMode01PayloadBytes(rawResponse, PID_VEHICLE_SPEED) ?: return null
        if (data.isEmpty()) return null
        return data[0].coerceIn(0, 255)
    }

    fun decodeEngineLoadPct(rawResponse: String): Double? {
        val data = extractMode01PayloadBytes(rawResponse, PID_ENGINE_LOAD) ?: return null
        if (data.isEmpty()) return null
        return ((data[0] * 100.0) / 255.0).round1()
    }

    fun decodeThrottlePositionPct(rawResponse: String): Double? {
        val data = extractMode01PayloadBytes(rawResponse, PID_THROTTLE_POS) ?: return null
        if (data.isEmpty()) return null
        return ((data[0] * 100.0) / 255.0).round1()
    }

    fun decodeIntakeAirTempC(rawResponse: String): Int? {
        val data = extractMode01PayloadBytes(rawResponse, PID_INTAKE_AIR_TEMP) ?: return null
        if (data.isEmpty()) return null
        val temp = data[0] - 40
        return temp.takeIf { it in -40..215 }
    }

    fun decodeManifoldPressureKpa(rawResponse: String): Int? {
        val data = extractMode01PayloadBytes(rawResponse, PID_INTAKE_MAP) ?: return null
        if (data.isEmpty()) return null
        return data[0].coerceIn(0, 255)
    }

    fun decodeMafGramsPerSec(rawResponse: String): Double? {
        val data = extractMode01PayloadBytes(rawResponse, PID_MAF_FLOW) ?: return null
        if (data.size < 2) return null
        val maf = ((data[0] * 256) + data[1]) / 100.0
        return maf.takeIf { it.isFinite() && it >= 0.0 }?.round2()
    }

    fun decodeFuelTrimPct(rawResponse: String, pid: Int): Double? {
        val data = extractMode01PayloadBytes(rawResponse, pid) ?: return null
        if (data.isEmpty()) return null
        val trim = (data[0] - 128) * (100.0 / 128.0)
        return trim.takeIf { it.isFinite() && it in -100.0..100.0 }?.round1()
    }

    fun decodeControlModuleVoltage(rawResponse: String): Double? {
        val data = extractMode01PayloadBytes(rawResponse, PID_CONTROL_MODULE_VOLTAGE) ?: return null
        if (data.size < 2) return null
        val voltage = ((data[0] * 256) + data[1]) / 1000.0
        return voltage.takeIf { it.isFinite() && it in 5.0..20.0 }?.round2()
    }

    /**
     * Calcula consumo instantâneo (km/L) APENAS quando há dados confiáveis reais da ECU:
     * - Via MAF direto (`0110`), OU
     * - Via Speed-Density para Renault Sandero 1.0 (`010C` RPM + `010B` MAP + `010F` IAT),
     *   sempre exigindo velocidade real em movimento (`>= 3 km/h`).
     */
    fun computeReliableInstantConsumptionKmL(
        speedKmh: Double?,
        mafGramsPerSec: Double?,
        rpm: Float?,
        manifoldPressureKpa: Int?,
        intakeAirTempC: Int?,
        fuelType: String?,
        shortTermFuelTrimPct: Double? = null,
        engineDisplacementLiters: Double = 0.999
    ): Pair<Double, String>? {
        val safeSpeed = speedKmh?.takeIf { it.isFinite() && it >= 3.0 } ?: return null
        val isEthanol = fuelType?.contains("ETANOL", ignoreCase = true) == true
        val afr = if (isEthanol) 9.0 else 14.7
        val fuelDensityKgPerL = if (isEthanol) 0.790 else 0.745

        val airFlowGramsPerSec: Double
        val sourceLabel: String
        if (mafGramsPerSec != null && mafGramsPerSec.isFinite() && mafGramsPerSec > 0.1) {
            airFlowGramsPerSec = mafGramsPerSec
            sourceLabel = "ECU MAF + Velocidade"
        } else {
            val safeRpm = rpm?.takeIf { it.isFinite() && it >= 300f } ?: return null
            val safeMap = manifoldPressureKpa?.takeIf { it in 10..255 } ?: return null
            val safeIatC = intakeAirTempC?.takeIf { it in -30..130 } ?: return null
            val iatKelvin = safeIatC + 273.15
            // Fórmula Speed-Density para motor 4 tempos 1.0 (Renault D4D 999 cm³) com eficiência volumétrica típica ~0.82
            val imap = (safeRpm * safeMap) / iatKelvin
            val volumetricEfficiency = 0.82
            val molarAirMass = 28.97
            val gasConstant = 8.314
            airFlowGramsPerSec = (imap / 120.0) * volumetricEfficiency * engineDisplacementLiters * (molarAirMass / gasConstant)
            sourceLabel = "ECU Speed-Density (MAP+IAT+RPM)"
        }

        if (!airFlowGramsPerSec.isFinite() || airFlowGramsPerSec <= 0.1) return null
        val stftMultiplier = if (shortTermFuelTrimPct != null && shortTermFuelTrimPct.isFinite()) {
            (1.0 + (shortTermFuelTrimPct / 100.0)).coerceIn(0.75, 1.25)
        } else {
            1.0
        }
        val fuelGramsPerSec = (airFlowGramsPerSec / afr) * stftMultiplier
        val litersPerHour = (fuelGramsPerSec * 3.6) / fuelDensityKgPerL
        if (!litersPerHour.isFinite() || litersPerHour <= 0.05) return null

        val kmPerLiter = (safeSpeed / litersPerHour).coerceIn(1.5, 35.0).round1()
        return kmPerLiter to sourceLabel
    }

    /**
     * Decodifica códigos de falha (DTCs) de resposta Mode 03 (prefixo `43`) ou Mode 07 (prefixo `47`).
     * Suporta quadros simples, múltiplas linhas KWP e multi-frame ISO-TP CAN.
     */
    fun decodeDtcCodes(rawResponse: String, isPending: Boolean): List<String> {
        if (hasProtocolError(rawResponse)) return emptyList()
        val expectedHeader = if (isPending) 0x47 else 0x43
        val lines = cleanResponseLines(rawResponse)
        val dtcByteStream = mutableListOf<Int>()

        // Detecta ISO-TP multi-frame (0: 43 ... / 1: ...)
        val hasIsoTpFrames = lines.any { it.length > 2 && it[0].isDigit() && it[1] == ':' }
        if (hasIsoTpFrames) {
            val allIsoBytes = extractHexBytesFromResponse(rawResponse)
            val headerIdx = allIsoBytes.indexOf(expectedHeader)
            if (headerIdx >= 0 && headerIdx + 1 < allIsoBytes.size) {
                // Em ISO-TP Mode 03/07 após 0x43/0x47 vem o byte de contagem seguido de pares DTC e padding 0x00
                val remaining = allIsoBytes.drop(headerIdx + 1)
                val firstAsCount = remaining.first()
                val payload = when {
                    remaining.size % 2 == 1 -> remaining.drop(1)
                    firstAsCount in 0..32 &&
                        remaining.size >= 1 + (firstAsCount * 2) &&
                        remaining.drop(1 + (firstAsCount * 2)).all { it == 0 } ->
                        remaining.drop(1).take(firstAsCount * 2)
                    else -> remaining
                }
                dtcByteStream.addAll(payload)
            }
        } else {
            for (line in lines) {
                val compact = line.replace(" ", "")
                if (compact.length < 4 || compact.length % 2 != 0) continue
                if (!compact.all { it in '0'..'9' || it in 'A'..'F' }) continue
                val bytes = (compact.indices step 2).map { compact.substring(it, it + 2).toInt(16) }
                val idx = bytes.indexOf(expectedHeader)
                if (idx >= 0) {
                    val afterHeader = bytes.drop(idx + 1)
                    // Alguns ECUs KWP/CAN enviam byte de contagem antes dos pares quando ímpar
                    val pairs = if (afterHeader.size % 2 == 1) afterHeader.drop(1) else afterHeader
                    dtcByteStream.addAll(pairs)
                }
            }
        }

        val codes = linkedSetOf<String>()
        var i = 0
        while (i + 1 < dtcByteStream.size) {
            val b1 = dtcByteStream[i]
            val b2 = dtcByteStream[i + 1]
            i += 2
            if (b1 == 0 && b2 == 0) continue
            val prefixChar = when ((b1 ushr 6) and 0x03) {
                0 -> 'P'
                1 -> 'C'
                2 -> 'B'
                else -> 'U'
            }
            val secondDigit = ((b1 ushr 4) and 0x03).toString(16).uppercase(Locale.US)
            val thirdDigit = (b1 and 0x0F).toString(16).uppercase(Locale.US)
            val lastTwo = String.format(Locale.US, "%02X", b2)
            codes.add("$prefixChar$secondDigit$thirdDigit$lastTwo")
        }
        return codes.toList()
    }

    private fun Double.round1(): Double = (this * 10.0).roundToInt() / 10.0
    private fun Double.round2(): Double = (this * 100.0).roundToInt() / 100.0
}
