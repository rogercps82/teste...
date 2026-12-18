package com.example.features.trips

import androidx.compose.ui.graphics.Color
import com.example.core.constants.AppConstants
import com.example.core.util.Formatters
import com.example.core.datastore.TripFuelLevelReference
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.FuelCalibrationSummary
import com.example.domain.model.OpeningEfficiencyGaugeState
import com.example.domain.model.OpeningEstimateState
import com.example.domain.model.SmartOpeningConsumptionEvaluation
import com.example.domain.model.SmartOpeningEstimator
import com.example.domain.model.Vehicle
import com.example.features.obd.Elm327ProtocolEngine
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsSignalStatus
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class TripSpeedSource {
    OBD_ELM327,
    GPS,
    NONE
}

enum class CoolantTempBand {
    COLD_BLUE,
    NORMAL_GREEN,
    HOT_RED,
    UNAVAILABLE
}

enum class InstantConsumptionBand {
    HIGH_RED,
    MODERATE_AMBER,
    EFFICIENT_GREEN,
    ECO_CYAN,
    UNAVAILABLE
}

enum class FuelLevelBand {
    RESERVE_RED,
    MEDIUM_AMBER,
    FULL_GREEN,
    UNAVAILABLE
}

data class ClusterDynamicGradientSpec(
    val colors: List<Color>,
    val accentColor: Color
)

/**
 * Regras físicas e de colorização dinâmica para o Renault Sandero 1.0 (tanque de referência 45 L, 5 marchas)
 * utilizadas no Digital Cluster do AUTOVEX.
 */
object Sandero10TelemetryPhysics {
    const val TANK_CAPACITY_LITERS: Double = AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY // fallback legado quando o cadastro não informa a capacidade
    const val SANDERO_10_REFERENCE_TANK_LITERS: Double = 45.0
    const val SANDERO_10_FALLBACK_LITERS_PER_BAR: Double = 5.0
    const val DEFAULT_BASELINE_KML: Double = 13.2
    const val MAX_INSTANT_KML: Double = 25.0

    /**
     * Estima o consumo instantâneo (km/L) de um Sandero 1.0 12V com base em RPM, velocidade e marcha.
     */
    fun estimateInstantConsumptionKmL(
        rpm: Float,
        speedKmh: Int,
        gear: Int
    ): Double {
        if (speedKmh <= 2) return 0.0
        val effectiveGear = gear.coerceIn(1, 7)
        val gearBonus = when (effectiveGear) {
            1 -> 0.52
            2 -> 0.72
            3 -> 0.88
            4 -> 1.00
            else -> 1.08
        }
        val rpmLoad = ((rpm - 1800f) / 6500f).coerceIn(0f, 1.25f)
        val aeroPenalty = ((speedKmh - 85f) / 140f).coerceAtLeast(0f)
        val raw = (18.2 * gearBonus) - (rpmLoad * 9.8) - (aeroPenalty * 4.2)
        val clamped = raw.coerceIn(3.5, 24.0)
        return (clamped * 10.0).roundToInt() / 10.0
    }

    /**
     * Calcula o volume aproximado em litros no tanque de 50 L do Sandero a partir dos 8 blocos do cluster.
     */
    fun calculateFuelLitersFrom8Blocks(
        blocks: Int,
        tankCapacityLiters: Double = TANK_CAPACITY_LITERS
    ): Double {
        val safeCap = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: TANK_CAPACITY_LITERS
        val clamped = blocks.coerceIn(0, 8)
        return (clamped / 8.0) * safeCap
    }

    /**
     * Volume de referência por pauzinho: prioriza exclusivamente observações reais
     * consolidadas do simulador; níveis sem calibração usam 5 L por barra no tanque
     * de referência de 45 L do Sandero 1.0, escalonados à capacidade cadastrada.
     */
    fun litersAtBarLevel(
        barLevel: Int,
        tankCapacityLiters: Double,
        calibration: FuelCalibrationSummary?
    ): Double {
        val capacity = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: SANDERO_10_REFERENCE_TANK_LITERS
        val level = barLevel.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
        if (level == 0) return 0.0
        if (level == BarAutonomyCalibrationEngine.TOTAL_BARS) return capacity
        val calibratedPoints = calibration?.levels
            ?.filter { it.barLevel in 1..8 && it.isCalibrated }
            ?.mapNotNull { item ->
                item.learnedLiters
                    ?.takeIf { it.isFinite() && it >= 0.0 && it <= capacity }
                    ?.let { item.barLevel to it }
            }
            ?.toMap()
            .orEmpty()
        calibratedPoints[level]?.let { return it }

        val lowerAnchor = calibratedPoints.filterKeys { it < level }.maxByOrNull { it.key }
        val upperAnchor = calibratedPoints.filterKeys { it > level }.minByOrNull { it.key }
        val lowerLevel = lowerAnchor?.key ?: 0
        val upperLevel = upperAnchor?.key ?: BarAutonomyCalibrationEngine.TOTAL_BARS
        val lowerLiters = lowerAnchor?.value ?: 0.0
        val upperLiters = upperAnchor?.value ?: capacity
        val fallback = (level * SANDERO_10_FALLBACK_LITERS_PER_BAR) *
            (capacity / SANDERO_10_REFERENCE_TANK_LITERS)

        // A constante nunca pode ultrapassar uma barra calibrada vizinha.
        // Mantém uma pequena separação entre níveis para que a interpolação continue progressiva.
        val minimumGap = capacity / (BarAutonomyCalibrationEngine.TOTAL_BARS * 10.0)
        val minAllowed = lowerLiters + minimumGap * (level - lowerLevel)
        val maxAllowed = upperLiters - minimumGap * (upperLevel - level)
        if (minAllowed <= maxAllowed) {
            return fallback.coerceIn(minAllowed, maxAllowed).coerceIn(0.0, capacity)
        }

        val levelFraction = (level - lowerLevel).toDouble() / (upperLevel - lowerLevel).toDouble()
        return (lowerLiters + (upperLiters - lowerLiters) * levelFraction).coerceIn(0.0, capacity)
    }

    /** Converte litros restantes em barras fracionárias, interpolando entre os volumes calibrados. */
    fun progressiveBarLevel(
        litersRemaining: Double,
        tankCapacityLiters: Double,
        calibration: FuelCalibrationSummary?
    ): Double {
        val capacity = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: return 0.0
        val liters = litersRemaining.takeIf { it.isFinite() }?.coerceIn(0.0, capacity) ?: return 0.0
        if (liters <= 0.0) return 0.0
        if (liters >= capacity) return 9.0
        val points = (0..9).map { level ->
            level to if (level == 0) 0.0 else litersAtBarLevel(level, capacity, calibration)
        }
        val monotonic = points.fold(mutableListOf<Pair<Int, Double>>()) { acc, point ->
            val adjusted = point.first to max(point.second, acc.lastOrNull()?.second ?: 0.0)
            acc.add(adjusted)
            acc
        }
        for (index in 1 until monotonic.size) {
            val (upperBar, upperLiters) = monotonic[index]
            val (lowerBar, lowerLiters) = monotonic[index - 1]
            if (liters <= upperLiters) {
                val span = upperLiters - lowerLiters
                val fraction = if (span > 0.0001) (liters - lowerLiters) / span else 0.0
                return (lowerBar + fraction.coerceIn(0.0, 1.0)).coerceIn(0.0, 9.0)
            }
        }
        return 9.0
    }

    /**
     * Quilometragem consumida desde uma referência de odômetro.
     * Não depende de haver TripEntry: inclui automaticamente deslocamentos PESSOAIS
     * reconciliados, viagens WORK e qualquer outro trecho refletido no hodômetro.
     */
    fun distanceSinceOdometerReference(referenceOdometerKm: Double?, currentOdometerKm: Double?): Double? {
        val reference = referenceOdometerKm?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val current = currentOdometerKm?.takeIf { it.isFinite() && it >= reference } ?: return null
        return current - reference
    }

    /**
     * Reconstrói o nível atual do tanque a partir do último abastecimento de tanque cheio,
     * somando abastecimentos parciais posteriores e descontando a distância pelo consumo histórico.
     * Assim o nível não depende do seletor temporário do simulador e sobrevive a novas viagens/reinícios.
     */
    fun estimateRemainingFuelLitersFromRefuels(
        fuelEntries: List<FuelEntryEntity>,
        currentOdometerKm: Double,
        tankCapacityLiters: Double,
        historicalKmL: Double?,
        fuelType: String?
    ): Double? {
        val capacity = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val currentOdo = currentOdometerKm.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val kmPerLiter = historicalKmL?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val targetFuelKey = fuelType?.takeIf { it.isNotBlank() }?.let(ChartsAdvancedAnalytics::fuelKey)
        val entries = fuelEntries.asSequence()
            .filter { it.deletedAt == null && it.odometer.isFinite() && it.odometer >= 0.0 &&
                it.liters.isFinite() && it.liters > 0.0 && it.odometer <= currentOdo }
            .filter { entry ->
                targetFuelKey == null || ChartsAdvancedAnalytics.fuelKey(entry.fuelType) == targetFuelKey
            }
            .sortedWith(compareBy<FuelEntryEntity> { it.odometer }.thenBy { it.timestamp })
            .toList()
        val lastFullIndex = entries.indexOfLast { it.isFullTank }
        if (lastFullIndex < 0) return null

        var liters = capacity
        var lastOdo = entries[lastFullIndex].odometer
        for (entry in entries.drop(lastFullIndex + 1)) {
            val segmentKm = (entry.odometer - lastOdo).coerceAtLeast(0.0)
            liters = (liters - segmentKm / kmPerLiter).coerceAtLeast(0.0)
            liters = if (entry.isFullTank) capacity else (liters + entry.liters).coerceAtMost(capacity)
            lastOdo = max(lastOdo, entry.odometer)
        }
        val finalDistanceKm = (currentOdo - lastOdo).coerceAtLeast(0.0)
        return (liters - finalDistanceKm / kmPerLiter).coerceIn(0.0, capacity)
    }

    /** Aplica abastecimentos feitos durante a viagem, preservando a queda entre cada parada. */
    fun applyTripRefuelsToRemainingLiters(
        openingLiters: Double,
        tripStartOdometerKm: Double,
        currentOdometerKm: Double,
        tripStartTimestampMs: Long,
        fuelEntries: List<FuelEntryEntity>,
        tankCapacityLiters: Double,
        historicalKmL: Double?,
        fuelType: String?
    ): Double? {
        val capacity = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val kmPerLiter = historicalKmL?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        if (!openingLiters.isFinite() || !tripStartOdometerKm.isFinite() ||
            !currentOdometerKm.isFinite() || currentOdometerKm < tripStartOdometerKm) return null
        val targetFuelKey = fuelType?.takeIf { it.isNotBlank() }?.let(ChartsAdvancedAnalytics::fuelKey)
        val refuels = fuelEntries.asSequence()
            .filter { it.deletedAt == null && it.timestamp >= tripStartTimestampMs &&
                it.odometer.isFinite() && it.odometer in tripStartOdometerKm..currentOdometerKm &&
                it.liters.isFinite() && it.liters > 0.0 }
            .filter { entry -> targetFuelKey == null || ChartsAdvancedAnalytics.fuelKey(entry.fuelType) == targetFuelKey }
            .sortedWith(compareBy<FuelEntryEntity> { it.odometer }.thenBy { it.timestamp })
            .toList()
        var liters = openingLiters.coerceIn(0.0, capacity)
        var lastOdo = tripStartOdometerKm
        for (entry in refuels) {
            liters = (liters - (entry.odometer - lastOdo).coerceAtLeast(0.0) / kmPerLiter).coerceAtLeast(0.0)
            liters = if (entry.isFullTank) capacity else (liters + entry.liters).coerceAtMost(capacity)
            lastOdo = max(lastOdo, entry.odometer)
        }
        return (liters - (currentOdometerKm - lastOdo).coerceAtLeast(0.0) / kmPerLiter)
            .coerceIn(0.0, capacity)
    }

    /**
     * Calcula a autonomia estimada (km) do Sandero 1.0 com base nos litros restantes e consumo médio.
     */
    fun calculateSanderoAutonomyKm(
        litersRemaining: Double,
        referenceKmL: Double = DEFAULT_BASELINE_KML
    ): Double {
        if (!litersRemaining.isFinite() || litersRemaining <= 0.0) return 0.0
        val safeKmL = referenceKmL.takeIf { it.isFinite() && it > 0.0 } ?: DEFAULT_BASELINE_KML
        return (litersRemaining * safeKmL).coerceAtLeast(0.0)
    }

    fun classifyCoolantTemp(tempC: Int?): CoolantTempBand {
        if (tempC == null) return CoolantTempBand.UNAVAILABLE
        return when {
            tempC <= 50 -> CoolantTempBand.COLD_BLUE
            tempC <= 90 -> CoolantTempBand.NORMAL_GREEN
            else -> CoolantTempBand.HOT_RED
        }
    }

    fun resolveCoolantTempGradient(tempC: Int?): ClusterDynamicGradientSpec {
        return when (classifyCoolantTemp(tempC)) {
            CoolantTempBand.COLD_BLUE -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF0047B3), Color(0xFF0099FF), Color(0xFF38BDF8)),
                accentColor = Color(0xFF38BDF8)
            )
            CoolantTempBand.NORMAL_GREEN -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF15803D), Color(0xFF22C55E), Color(0xFF39FF14)),
                accentColor = Color(0xFF39FF14)
            )
            CoolantTempBand.HOT_RED -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFFB71C1C), Color(0xFFFF2A2A), Color(0xFFFF6E40)),
                accentColor = Color(0xFFFF3B3B)
            )
            CoolantTempBand.UNAVAILABLE -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF3A414D), Color(0xFF525B6B)),
                accentColor = Color(0xFF9EA7B5)
            )
        }
    }

    fun classifyInstantConsumption(kmPerLiter: Double?): InstantConsumptionBand {
        if (kmPerLiter == null || !kmPerLiter.isFinite()) return InstantConsumptionBand.UNAVAILABLE
        return when {
            kmPerLiter <= 7.0 -> InstantConsumptionBand.HIGH_RED
            kmPerLiter <= 10.5 -> InstantConsumptionBand.MODERATE_AMBER
            kmPerLiter <= 14.5 -> InstantConsumptionBand.EFFICIENT_GREEN
            else -> InstantConsumptionBand.ECO_CYAN
        }
    }

    fun resolveInstantConsumptionGradient(kmPerLiter: Double?): ClusterDynamicGradientSpec {
        return when (classifyInstantConsumption(kmPerLiter)) {
            InstantConsumptionBand.HIGH_RED -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFFB71C1C), Color(0xFFFF2A2A), Color(0xFFFF5722)),
                accentColor = Color(0xFFFF453A)
            )
            InstantConsumptionBand.MODERATE_AMBER -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFFE65100), Color(0xFFFF781F), Color(0xFFFFB800)),
                accentColor = Color(0xFFFFA726)
            )
            InstantConsumptionBand.EFFICIENT_GREEN -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF15803D), Color(0xFF22E27C), Color(0xFF39FF14)),
                accentColor = Color(0xFF39FF14)
            )
            InstantConsumptionBand.ECO_CYAN -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF00E676), Color(0xFF00D4FF), Color(0xFF1E90FF)),
                accentColor = Color(0xFF00E5FF)
            )
            InstantConsumptionBand.UNAVAILABLE -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF3A414D), Color(0xFF525B6B)),
                accentColor = Color(0xFF9EA7B5)
            )
        }
    }

    fun classifyFuelLevel(litBlocks: Int?): FuelLevelBand {
        if (litBlocks == null) return FuelLevelBand.UNAVAILABLE
        return when {
            litBlocks <= 2 -> FuelLevelBand.RESERVE_RED
            litBlocks <= 4 -> FuelLevelBand.MEDIUM_AMBER
            else -> FuelLevelBand.FULL_GREEN
        }
    }

    fun resolveFuelGradient(litBlocks: Int?): ClusterDynamicGradientSpec {
        return when (classifyFuelLevel(litBlocks)) {
            FuelLevelBand.RESERVE_RED -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFFB71C1C), Color(0xFFFF2A2A), Color(0xFFFF6B4A)),
                accentColor = Color(0xFFFF3B3B)
            )
            FuelLevelBand.MEDIUM_AMBER -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFFE65100), Color(0xFFFF781F), Color(0xFFFFB800)),
                accentColor = Color(0xFFFFA726)
            )
            FuelLevelBand.FULL_GREEN -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF15803D), Color(0xFF22E27C), Color(0xFF39FF14)),
                accentColor = Color(0xFF39FF14)
            )
            FuelLevelBand.UNAVAILABLE -> ClusterDynamicGradientSpec(
                colors = listOf(Color(0xFF3A414D), Color(0xFF525B6B)),
                accentColor = Color(0xFF9EA7B5)
            )
        }
    }
}

/**
 * Telemetria real consolidada exclusivamente a partir de dados já existentes no AUTOVEX
 * (viagem ativa, veículo Sandero 1.0, ciclos de abastecimento e calibração de barras),
 * sem invenção de valores de sensores OBD/GPS.
 */
data class TripPerformanceLiveTelemetry(
    val activeTrip: TripEntryEntity? = null,
    val vehicleDisplayName: String = "Renault Sandero",
    val tankCapacityLiters: Double = Sandero10TelemetryPhysics.TANK_CAPACITY_LITERS,
    val currentOdometerKm: Double? = null,
    val tripDistanceKm: Double? = null,
    val avgConsumptionKmL: Double? = null,
    val instantConsumptionKmL: Double? = null,
    val estimatedAutonomyKm: Double? = null,
    val estimatedFuelLiters: Double? = null,
    val fuelBlocksLit: Int? = null,
    val fuelProgressBars: Double? = null,
    val fuelLevelSource: String? = null,
    val activeFuelLabel: String? = null,
    val gpsSnapshot: TripGpsLiveSnapshot = TripGpsLiveSnapshot(),
    val obdSnapshot: ObdLiveSnapshot = ObdLiveSnapshot()
) {
    val hasActiveTrip: Boolean get() = activeTrip != null

    private fun hasMatchingGpsFixes(): Boolean {
        val trip = activeTrip ?: return false
        return gpsSnapshot.tripId == trip.id && gpsSnapshot.lastFixTimestampMs != null
    }

    fun computeElapsedMs(nowMillis: Long): Long? {
        val trip = activeTrip ?: return null
        return max(0L, nowMillis - trip.startTimestamp)
    }

    fun resolveGpsStatus(nowMillis: Long): TripGpsSignalStatus {
        val trip = activeTrip ?: return TripGpsSignalStatus.INACTIVE
        return if (gpsSnapshot.tripId == trip.id) {
            gpsSnapshot.computeEffectiveStatus(nowMillis)
        } else if (!gpsSnapshot.hasLocationPermission) {
            TripGpsSignalStatus.PERMISSION_REQUIRED
        } else if (!gpsSnapshot.isGpsProviderEnabled) {
            TripGpsSignalStatus.GPS_DISABLED
        } else {
            TripGpsSignalStatus.SEARCHING
        }
    }

    fun resolveRpm(): Float? {
        if (!obdSnapshot.isConnected) return null
        return obdSnapshot.rpm?.takeIf { it.isFinite() && it >= 0f }
    }

    fun resolveCoolantTempC(): Int? {
        if (!obdSnapshot.isConnected) return null
        return obdSnapshot.coolantTempC
    }

    /**
     * Retorna a tensão reportada pela ECU/ELM327. O valor não representa percentual
     * de carga da bateria e pode variar conforme a fonte disponibilizada pelo adaptador.
     */
    fun resolveBatteryVoltageV(): Double? {
        if (!obdSnapshot.isConnected) return null
        return obdSnapshot.batteryVoltageV?.takeIf { it.isFinite() && it in 5.0..20.0 }
    }

    fun resolveGpsSpeedKmh(nowMillis: Long): Int? {
        if (!hasMatchingGpsFixes()) return null
        return gpsSnapshot.computeEffectiveSpeedKmh(nowMillis)?.roundToInt()
    }

    /**
     * Resolve a velocidade única sem duplicidade:
     * prioriza a leitura real da ECU via ELM327 (`010D`), mantendo o GPS como fonte alternativa.
     */
    fun resolveUnifiedSpeedWithSource(nowMillis: Long): Pair<Int?, TripSpeedSource> {
        if (obdSnapshot.isConnected && obdSnapshot.vehicleSpeedKmh != null) {
            return obdSnapshot.vehicleSpeedKmh.coerceIn(0, 255) to TripSpeedSource.OBD_ELM327
        }
        val gpsSpeed = resolveGpsSpeedKmh(nowMillis)
        if (gpsSpeed != null) {
            return gpsSpeed to TripSpeedSource.GPS
        }
        return null to TripSpeedSource.NONE
    }

    fun resolveCurrentSpeedKmh(nowMillis: Long): Int? = resolveUnifiedSpeedWithSource(nowMillis).first

    fun resolveInstantConsumptionWithSource(nowMillis: Long): Pair<Double, String>? {
        if (!obdSnapshot.isConnected) return null
        obdSnapshot.instantConsumptionKmL?.let { kmL ->
            return kmL to (obdSnapshot.instantConsumptionSource ?: "ECU ELM327")
        }
        val speedForCalc = obdSnapshot.vehicleSpeedKmh?.toDouble()
            ?: if (hasMatchingGpsFixes()) gpsSnapshot.computeEffectiveSpeedKmh(nowMillis) else null
        return Elm327ProtocolEngine.computeReliableInstantConsumptionKmL(
            speedKmh = speedForCalc,
            mafGramsPerSec = obdSnapshot.mafGramsPerSec,
            rpm = obdSnapshot.rpm,
            manifoldPressureKpa = obdSnapshot.manifoldPressureKpa,
            intakeAirTempC = obdSnapshot.intakeAirTempC,
            fuelType = activeFuelLabel,
            shortTermFuelTrimPct = obdSnapshot.shortTermFuelTrimPct
        )?.let { (kmL, baseSource) ->
            if (obdSnapshot.vehicleSpeedKmh == null) {
                kmL to "$baseSource + Velocidade GPS"
            } else {
                kmL to baseSource
            }
        }
    }

    fun resolveDisplayDistanceKm(): Double? {
        val trip = activeTrip ?: return null
        if (hasMatchingGpsFixes()) {
            if (gpsSnapshot.distanceKm > 0.0 || (tripDistanceKm ?: 0.0) <= 0.0) {
                return gpsSnapshot.distanceKm
            }
        }
        return tripDistanceKm
    }

    fun resolveMaxSpeedKmh(): Double? {
        if (!hasMatchingGpsFixes()) return null
        return gpsSnapshot.maxSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 }
    }

    fun resolveMovingTimeMs(nowMillis: Long): Long? {
        if (!hasMatchingGpsFixes()) return null
        return gpsSnapshot.computeEffectiveMovingTimeMs(nowMillis)
    }

    fun resolveStoppedTimeMs(nowMillis: Long): Long? {
        if (!hasMatchingGpsFixes()) return null
        return gpsSnapshot.computeEffectiveStoppedTimeMs(nowMillis)
    }

    fun computeAvgSpeedKmh(nowMillis: Long): Double? {
        val trip = activeTrip ?: return null
        val gpsDistanceIsDisplayed = hasMatchingGpsFixes() && gpsSnapshot.distanceKm > 0.0

        if (gpsDistanceIsDisplayed) {
            // A distância GPS começa no primeiro ponto válido, não no início do deslocamento.
            // Se houve perda longa de sinal, parte do percurso pode não ter sido medida:
            // nesse caso não exibimos uma média que pareça representar a viagem inteira.
            if (gpsSnapshot.hasUnmeasuredGpsGap ||
                resolveGpsStatus(nowMillis) != TripGpsSignalStatus.ACTIVE
            ) {
                return null
            }
            val distanceStart = gpsSnapshot.distanceStartedAtMs
                ?: gpsSnapshot.trackingStartedAtMs
                ?: trip.startTimestamp
            val gpsElapsedMs = max(0L, nowMillis - distanceStart)
            return gpsSnapshot.computeAverageSpeedKmh(gpsElapsedMs)
        }

        // Sem distância GPS acumulada, usa apenas a distância do odômetro e o tempo
        // total do deslocamento. As duas fontes nunca são somadas.
        val elapsedMs = computeElapsedMs(nowMillis) ?: return null
        val odometerDistance = tripDistanceKm ?: return null
        if (!odometerDistance.isFinite() || odometerDistance <= 0.0 || elapsedMs < 60_000L) return null
        return (odometerDistance / (elapsedMs / 3_600_000.0))
            .takeIf { it.isFinite() && it <= 260.0 }
    }
}

/**
 * Estado exclusivo do Modo Demonstração/Teste visual baseado em um Renault Sandero 1.0 (50 L).
 */
data class TripPerformanceDemoState(
    val rpm: Float = 3400f,
    val speedKmh: Int = 96,
    val gear: Int = 5, // 0 = N, 1..5/7 = marchas
    val instantConsumptionKmL: Double = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(3400f, 96, 5),
    val coolantTempC: Int = 86,
    val fuelBlocks: Int = 5,
    val autonomyKm: Int = Sandero10TelemetryPhysics.calculateSanderoAutonomyKm(
        Sandero10TelemetryPhysics.calculateFuelLitersFrom8Blocks(5)
    ).roundToInt(),
    val outsideTempC: Int = 22,
    val demoBatteryVoltageV: Double = 14.2,
    val demoDistanceKm: Double = 24.6,
    val demoTimeHours: Double = 0.5,
    val demoAvgSpeedKmh: Double = 49.2,
    val demoAvgConsumptionKmL: Double = 13.2,
    val demoOdometerKm: Double = 231_166.6,
    val demoTripmeterKm: Double = 24.6,
    val isAutoAnimating: Boolean = false
) {
    val gearDisplay: String
        get() = if (gear <= 0) "N" else gear.toString()

    val demoFuelLiters: Double
        get() = Sandero10TelemetryPhysics.calculateFuelLitersFrom8Blocks(fuelBlocks)
}

object TripPerformanceTelemetryBuilder {

    fun build(
        activeTrip: TripEntryEntity?,
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        barLastSelection: Pair<Int?, String?> = null to null,
        barAutonomySimulations: List<BarAutonomySimulationRecord> = emptyList(),
        fuelLevelReference: TripFuelLevelReference? = null,
        sessionAnalytics: TripPerformanceSessionAnalytics = TripPerformanceSessionAnalytics(),
        gpsSnapshot: TripGpsLiveSnapshot = TripGpsLiveSnapshot(),
        obdSnapshot: ObdLiveSnapshot = ObdLiveSnapshot()
    ): TripPerformanceLiveTelemetry {
        val tankCapacity = vehicle?.tankCapacityLiters?.takeIf { it.isFinite() && it > 0.0 }
            ?: Sandero10TelemetryPhysics.TANK_CAPACITY_LITERS
        val currentOdo = vehicle?.currentOdometer?.takeIf { it.isFinite() && it >= 0.0 }
        val tripDistanceKm = if (activeTrip != null && currentOdo != null) {
            (currentOdo - activeTrip.startOdometer).coerceAtLeast(0.0)
        } else {
            null
        }

        val openingTelemetry = SmartOpeningEstimator.evaluate(
            vehicle = vehicle,
            fuelEntries = fuelEntries
        )

        val avgKmL = when (val eval = openingTelemetry.consumptionEvaluation) {
            is SmartOpeningConsumptionEvaluation.Available -> eval.historicalAvgKmPerLiter
            is SmartOpeningConsumptionEvaluation.Unavailable -> when (val gauge = openingTelemetry.efficiencyGaugeState) {
                is OpeningEfficiencyGaugeState.ValidMeasurement -> gauge.kmPerLiter
                is OpeningEfficiencyGaugeState.OngoingMeasurement -> gauge.lastCycleKmPerLiter
                is OpeningEfficiencyGaugeState.InsufficientData -> null
            }
        }?.takeIf { it.isFinite() && it > 0.0 }

        val bars9 = barLastSelection.first?.coerceIn(0, 9)

        val vehicleLabel = vehicle?.let {
            listOf(it.brand, it.model).filter { s -> s.isNotBlank() }.joinToString(" ").ifBlank { "Renault Sandero" }
        } ?: "Renault Sandero"

        val activeFuel = activeTrip?.fuelTypeAtStart?.takeIf { it.isNotBlank() }
            ?: openingTelemetry.activeFuelType?.takeIf { it.isNotBlank() }
            ?: barLastSelection.second?.takeIf { it.isNotBlank() }
            ?: vehicle?.fuelType?.takeIf { it.isNotBlank() }
        val normalizedFuel = activeFuel?.let { ChartsAdvancedAnalytics.normalizeFuelName(it) }
        val calibration = if (normalizedFuel != null) {
            BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
                fuelName = normalizedFuel,
                fuelKey = ChartsAdvancedAnalytics.fuelKey(normalizedFuel),
                tankCapacityLiters = tankCapacity,
                savedRecords = barAutonomySimulations,
                fuelEntries = fuelEntries
            )
        } else null

        val smartOpeningLiters = when (val estimate = openingTelemetry.estimateState) {
            is OpeningEstimateState.Available -> {
                val distance = estimate.estimatedRemainingDistanceKm
                if (distance.isFinite() && distance >= 0.0 && avgKmL != null) distance / avgKmL else null
            }
            else -> null
        }
        val referenceKmL = activeTrip?.fuelReferenceKmL
            ?.takeIf { it.isFinite() && it > 0.0 } ?: avgKmL
        val tripDistanceForFuel = tripDistanceKm?.takeIf { it.isFinite() && it > 0.0 }
            ?: gpsSnapshot.distanceKm.takeIf {
                activeTrip != null && gpsSnapshot.tripId == activeTrip.id && it.isFinite() && it > 0.0
            }
        // A autonomia salva na abertura congela o volume inicial da viagem; mudanças posteriores
        // no seletor do simulador não deslocam artificialmente o nível durante o percurso.
        val refuelBasedOpeningLiters = if (activeTrip == null && currentOdo != null) {
            Sandero10TelemetryPhysics.estimateRemainingFuelLitersFromRefuels(
                fuelEntries = fuelEntries,
                currentOdometerKm = currentOdo,
                tankCapacityLiters = tankCapacity,
                historicalKmL = referenceKmL,
                fuelType = activeFuel
            )
        } else null
        val matchingFuelKey = activeFuel?.takeIf { it.isNotBlank() }?.let(ChartsAdvancedAnalytics::fuelKey)
        val latestMatchingRefuelTimestamp = fuelEntries.asSequence()
            .filter { it.deletedAt == null && it.liters > 0.0 }
            .filter { matchingFuelKey == null || ChartsAdvancedAnalytics.fuelKey(it.fuelType) == matchingFuelKey }
            .maxOfOrNull { it.timestamp } ?: Long.MIN_VALUE
        val manualReferenceIsNewest = fuelLevelReference != null &&
            fuelLevelReference.timestampMs >= latestMatchingRefuelTimestamp
        val manualReferenceLiters = if (activeTrip == null && manualReferenceIsNewest) {
            val referenceLiters = Sandero10TelemetryPhysics.litersAtBarLevel(
                fuelLevelReference!!.bars, tankCapacity, calibration
            )
            val distanceSinceReference = if (currentOdo != null && fuelLevelReference.odometerKm != null) {
                (currentOdo - fuelLevelReference.odometerKm).coerceAtLeast(0.0)
            } else 0.0
            val consumedSinceReference = if (referenceKmL != null && referenceKmL > 0.0) {
                distanceSinceReference / referenceKmL
            } else 0.0
            (referenceLiters - consumedSinceReference).coerceIn(0.0, tankCapacity)
        } else null
        val openingLiters = if (activeTrip != null) {
            referenceKmL?.let { reference ->
                activeTrip.autonomyStartKm
                    ?.takeIf { it.isFinite() && it >= 0.0 }
                    ?.let { (it / reference).coerceIn(0.0, tankCapacity) }
            } ?: bars9?.let { level ->
                Sandero10TelemetryPhysics.litersAtBarLevel(level, tankCapacity, calibration)
            } ?: smartOpeningLiters?.coerceIn(0.0, tankCapacity)
        } else {
            manualReferenceLiters
                ?: refuelBasedOpeningLiters
                ?: bars9?.let { level -> Sandero10TelemetryPhysics.litersAtBarLevel(level, tankCapacity, calibration) }
                ?: smartOpeningLiters?.coerceIn(0.0, tankCapacity)
        }

        val tripFuelEstimate = if (activeTrip != null) {
            TripFuelEstimateEngine.calculate(
                distanceKm = tripDistanceForFuel,
                historicalKmL = referenceKmL,
                idleTimeMs = sessionAnalytics.idleTimeMs,
                estimatedIdleFuelLiters = sessionAnalytics.estimatedIdleFuelLiters.takeIf { sessionAnalytics.hasIdleTelemetry },
                rpmEcoTimeMs = sessionAnalytics.rpmEcoTimeMs,
                rpmCruiseTimeMs = sessionAnalytics.rpmCruiseTimeMs,
                rpmHighTimeMs = sessionAnalytics.rpmHighTimeMs,
                fuelType = activeTrip.fuelTypeAtStart ?: activeFuel,
                obdMovingFuelLiters = sessionAnalytics.obdMovingFuelLiters,
                obdMovingDistanceKm = sessionAnalytics.obdMovingDistanceKm
            )
        } else null
        val consumedLiters = tripFuelEstimate?.totalLiters?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val odometerForFuel = activeTrip?.let { trip ->
            val tripDerivedOdometer = tripDistanceForFuel
                ?.takeIf { it.isFinite() && it >= 0.0 }
                ?.let { trip.startOdometer + it }
            listOfNotNull(currentOdo, tripDerivedOdometer).maxOrNull()
        } ?: currentOdo
        val remainingAfterTripRefuels = if (activeTrip != null && openingLiters != null && odometerForFuel != null) {
            Sandero10TelemetryPhysics.applyTripRefuelsToRemainingLiters(
                openingLiters = openingLiters,
                tripStartOdometerKm = activeTrip.startOdometer,
                currentOdometerKm = odometerForFuel,
                tripStartTimestampMs = activeTrip.startTimestamp,
                fuelEntries = fuelEntries,
                tankCapacityLiters = tankCapacity,
                historicalKmL = referenceKmL,
                fuelType = activeTrip.fuelTypeAtStart ?: activeFuel
            )
        } else null
        val remainingLiters = remainingAfterTripRefuels
            ?: openingLiters?.let { (it - consumedLiters).coerceIn(0.0, tankCapacity) }
        val progressBars = remainingLiters?.let { Sandero10TelemetryPhysics.progressiveBarLevel(it, tankCapacity, calibration) }
        val fuelBlocks9 = progressBars?.roundToInt()?.coerceIn(0, 9)

        val smartAutonomy = when (val estimate = openingTelemetry.estimateState) {
            is OpeningEstimateState.Available -> estimate.estimatedRemainingDistanceKm.takeIf { it.isFinite() && it >= 0.0 }
            else -> null
        }
        val currentAutonomy = if (remainingLiters != null && referenceKmL != null) {
            BarAutonomyCalibrationEngine.calculateAutonomyKm(remainingLiters, referenceKmL)
        } else {
            smartAutonomy
        }

        return TripPerformanceLiveTelemetry(
            activeTrip = activeTrip,
            vehicleDisplayName = vehicleLabel,
            tankCapacityLiters = tankCapacity,
            currentOdometerKm = currentOdo,
            tripDistanceKm = tripDistanceKm,
            avgConsumptionKmL = avgKmL,
            instantConsumptionKmL = obdSnapshot.instantConsumptionKmL?.takeIf { obdSnapshot.isConnected },
            estimatedAutonomyKm = currentAutonomy,
            estimatedFuelLiters = remainingLiters ?: openingLiters,
            fuelBlocksLit = fuelBlocks9,
            fuelProgressBars = progressBars,
            fuelLevelSource = when {
                remainingAfterTripRefuels != null -> "ABASTECIMENTOS + CONSUMO HISTÓRICO"
                manualReferenceLiters != null -> "AJUSTE MANUAL + CONSUMO DESDE O AJUSTE"
                refuelBasedOpeningLiters != null -> "ABASTECIMENTOS + CONSUMO HISTÓRICO"
                activeTrip?.autonomyStartKm != null -> "AUTONOMIA DE PARTIDA + CONSUMO"
                bars9 != null && calibration?.levels?.any { it.isCalibrated } == true -> "CALIBRAÇÃO + ESTIMATIVA 1.0"
                bars9 != null -> "CONSTANTE 1.0 • 5 L/BARRA"
                smartOpeningLiters != null -> "AUTONOMIA HISTÓRICA"
                else -> null
            },
            activeFuelLabel = activeFuel,
            gpsSnapshot = gpsSnapshot,
            obdSnapshot = obdSnapshot
        )
    }

    fun formatDurationHoursPtBr(elapsedMs: Long?): String {
        if (elapsedMs == null) return "--"
        val minutes = elapsedMs / 60_000.0
        val hours = minutes / 60.0
        return if (elapsedMs < 60_000L) {
            "< 1 min"
        } else if (hours < 10.0) {
            String.format(Locale("pt", "BR"), "%.1f h", hours)
        } else {
            String.format(Locale("pt", "BR"), "%.0f h", hours)
        }
    }

    fun formatClockDurationPtBr(elapsedMs: Long?): String {
        if (elapsedMs == null || elapsedMs < 0L) return "--:--"
        val totalSeconds = elapsedMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatCompactDurationPtBr(durationMs: Long?): String {
        if (durationMs == null || durationMs < 0L) return "--"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "${hours}h${String.format(Locale.US, "%02d", minutes)}m"
            minutes > 0L -> "${minutes}m${String.format(Locale.US, "%02d", seconds)}s"
            else -> "${seconds}s"
        }
    }

    fun formatDecimalPtBr(value: Double?, decimals: Int = 1, suffix: String = ""): String {
        if (value == null || !value.isFinite()) return "--"
        val num = Formatters.formatNumber(value, decimals)
        return if (suffix.isEmpty()) num else "$num $suffix"
    }
}
