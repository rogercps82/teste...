package com.example.features.trips

import com.example.database.entity.TripEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.features.obd.Elm327ProtocolEngine
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsMetricsEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Amostra pontual de telemetria capturada em tempo real (OBD ELM327 e/ou GPS).
 */
data class TripTelemetrySample(
    val timestampMs: Long,
    val elapsedSec: Int,
    val speedKmh: Double? = null,
    val rpm: Float? = null,
    val engineLoadPct: Double? = null,
    val throttlePct: Double? = null,
    val coolantTempC: Int? = null,
    val instantConsumptionKmL: Double? = null
)

/**
 * Distribuição de carga do motor por faixa de esforço (%).
 */
data class EngineLoadDistribution(
    val lightPct: Double = 0.0,    // 0%..35%
    val moderatePct: Double = 0.0, // 36%..70%
    val highPct: Double = 0.0      // > 70%
)

/**
 * Distribuição de rotação do motor (RPM) por faixa operacional.
 */
data class RpmBandDistribution(
    val ecoPct: Double = 0.0,     // <= 2500 RPM
    val cruisePct: Double = 0.0,  // 2501..3800 RPM
    val sportPct: Double = 0.0    // > 3800 RPM
)

/**
 * Dimensão individual que compõe o Índice Geral de Trip Performance (0..100).
 */
data class PerformanceDimensionMetric(
    val key: String,
    val label: String,
    val score: Int,
    val caption: String
)

/**
 * Resultado consolidado do Índice Geral de Trip Performance (calculado apenas sobre métricas reais disponíveis).
 */
data class TripPerformanceScoreBreakdown(
    val overallScore: Int?,
    val ratingLabel: String,
    val dimensions: List<PerformanceDimensionMetric>
)

/**
 * Histórico agregado de desempenho das viagens já concluídas no AUTOVEX.
 */
data class HistoricalTripPerformancePoint(
    val tripId: Long,
    val label: String,
    val routeSubtitle: String,
    val distanceKm: Double,
    val durationMinutes: Double,
    val avgSpeedKmh: Double,
    val purpose: String
)

data class HistoricalTripFuelEfficiencyPoint(
    val tripId: Long,
    val label: String,
    val routeSubtitle: String,
    val distanceKm: Double,
    val fuelLiters: Double,
    val averageKmL: Double,
    val fuelType: String,
    val estimateMethod: String,
    val isCurrentTrip: Boolean = false
)

data class GeneralTripPerformanceOverview(
    val completedTripsCount: Int = 0,
    val overallAvgSpeedKmh: Double? = null,
    val bestAvgSpeedKmh: Double? = null,
    val totalDistanceKm: Double = 0.0,
    val totalDurationMs: Long = 0L,
    val avgTripDurationMs: Long? = null,
    val recentPoints: List<HistoricalTripPerformancePoint> = emptyList()
)

/**
 * Série temporal e métricas agregadas da sessão atual (viagem ativa ou monitoramento OBD livre).
 */
data class TripPerformanceSessionAnalytics(
    val sessionTripId: Long? = null,
    val sessionStartedAtMs: Long? = null,
    val samples: List<TripTelemetrySample> = emptyList(),
    val maxSpeedKmh: Double? = null,
    val avgSpeedKmh: Double? = null,
    val avgEngineLoadPct: Double? = null,
    val maxEngineLoadPct: Double? = null,
    val minEngineLoadPct: Double? = null,
    val engineLoadChangesCount: Int = 0,
    val engineLoadDistribution: EngineLoadDistribution = EngineLoadDistribution(),
    val avgRpm: Double? = null,
    val maxRpm: Float? = null,
    val rpmDistribution: RpmBandDistribution = RpmBandDistribution(),
    val avgCoolantTempC: Double? = null,
    val maxCoolantTempC: Int? = null,
    val avgInstantConsumptionKmL: Double? = null,
    val bestInstantConsumptionKmL: Double? = null,
    val obdMovingTimeMs: Long = 0L,
    val obdStoppedTimeMs: Long = 0L,
    val idleTimeMs: Long = 0L,
    val estimatedIdleFuelLiters: Double = 0.0,
    val obdMovingFuelLiters: Double = 0.0,
    val obdMovingDistanceKm: Double = 0.0,
    val obdInstantFuelSamples: Int = 0,
    val averageIdleRpm: Double? = null,
    val rpmEcoTimeMs: Long = 0L,
    val rpmCruiseTimeMs: Long = 0L,
    val rpmHighTimeMs: Long = 0L,
    val hasIdleTelemetry: Boolean = false,
    val scoreBreakdown: TripPerformanceScoreBreakdown = TripPerformanceScoreBreakdown(
        overallScore = null,
        ratingLabel = "AGUARDANDO DADOS",
        dimensions = emptyList()
    )
) {
    val hasSpeedSeries: Boolean
        get() = samples.count { it.speedKmh != null } >= 2

    val hasEngineLoadSeries: Boolean
        get() = samples.count { it.engineLoadPct != null } >= 2

    val hasRpmSeries: Boolean
        get() = samples.count { it.rpm != null } >= 2

    val hasConsumptionSeries: Boolean
        get() = samples.count { it.instantConsumptionKmL != null } >= 2

    val hasCoolantSeries: Boolean
        get() = samples.count { it.coolantTempC != null } >= 2
}

/**
 * Resumo congelado de uma viagem recém-finalizada para exibição na tela dedicada de Resumo.
 */
data class CompletedTripPerformanceSummary(
    val tripId: Long,
    val origin: String,
    val destination: String,
    val purpose: String,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val startOdometerKm: Double,
    val endOdometerKm: Double,
    val odometerDistanceKm: Double,
    val gpsDistanceKm: Double?,
    val ratePerKm: Double,
    val estimatedReimbursement: Double?,
    val notes: String,
    val totalDurationMs: Long,
    val movingTimeMs: Long?,
    val stoppedTimeMs: Long?,
    val avgSpeedKmh: Double?,
    val maxSpeedKmh: Double?,
    val avgConsumptionKmL: Double?,
    val avgInstantConsumptionKmL: Double?,
    val avgEngineLoadPct: Double?,
    val maxEngineLoadPct: Double?,
    val engineLoadChangesCount: Int,
    val engineLoadDistribution: EngineLoadDistribution,
    val avgRpm: Double?,
    val maxRpm: Float?,
    val rpmDistribution: RpmBandDistribution,
    val maxCoolantTempC: Int?,
    val avgCoolantTempC: Double?,
    val scoreBreakdown: TripPerformanceScoreBreakdown,
    val samples: List<TripTelemetrySample>,
    val usedObdTelemetry: Boolean,
    val usedGpsTelemetry: Boolean,
    val vehicleDisplayName: String,
    val fuelReferenceKmL: Double? = null,
    val autonomyStartKm: Double? = null,
    val autonomyEndKm: Double? = null,
    val estimatedDrivingFuelLiters: Double? = null,
    val idleTimeMs: Long? = null,
    val estimatedIdleFuelLiters: Double? = null,
    val estimatedTotalFuelLiters: Double? = null,
    val fuelTypeAtStart: String? = null,
    val fuelEstimateMethod: String? = null,
    val tripCost: TripCostBreakdown? = null,
    val tripAverageConsumptionKmL: Double? = null,
    val fuelEfficiencyHistory: List<HistoricalTripFuelEfficiencyPoint> = emptyList()
)

/**
 * Gravador leve de série temporal em memória para a sessão atual de Trip Performance
 * (suporta tanto deslocamento ativo quanto monitoramento OBD livre sem deslocamento).
 */
class TripPerformanceTelemetryRecorder(
    private val maxSamples: Int = 120,
    private val minSampleIntervalMs: Long = 2_000L
) {
    private companion object {
        const val SIGNIFICANT_SAMPLE_INTERVAL_MS = 1_000L
        const val MOTION_ANALYTICS_PUBLISH_INTERVAL_MS = 1_000L
    }

    private fun safeAgeMs(nowMs: Long, timestampMs: Long): Long? = try {
        Math.subtractExact(nowMs, timestampMs)
    } catch (_: ArithmeticException) {
        null
    }

    private fun addPositiveDuration(current: Long, delta: Long): Long {
        if (delta <= 0L) return current
        return if (Long.MAX_VALUE - current < delta) Long.MAX_VALUE else current + delta
    }

    private val _sessionAnalytics = MutableStateFlow(TripPerformanceSessionAnalytics())
    val sessionAnalytics: StateFlow<TripPerformanceSessionAnalytics> = _sessionAnalytics.asStateFlow()

    @Volatile
    private var currentTripId: Long? = null

    @Volatile
    private var lastSampleTimestampMs: Long = 0L

    @Volatile
    private var lastMotionTickMs: Long? = null
    private var lastMotionAnalyticsPublishMs: Long = 0L
    private var accumulatedObdMovingTimeMs: Long = 0L
    private var accumulatedObdStoppedTimeMs: Long = 0L
    private val idleTelemetryTracker = TripIdleTelemetryTracker()
    private val movingFuelTelemetryTracker = TripMovingFuelTelemetryTracker()

    @Synchronized
    fun recordObservation(
        activeTrip: TripEntryEntity?,
        gpsSnapshot: TripGpsLiveSnapshot,
        obdSnapshot: ObdLiveSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val targetTripId = activeTrip?.id
        if (targetTripId != currentTripId) {
            currentTripId = targetTripId
            lastSampleTimestampMs = 0L
            lastMotionTickMs = null
            lastMotionAnalyticsPublishMs = 0L
            accumulatedObdMovingTimeMs = 0L
            accumulatedObdStoppedTimeMs = 0L
            idleTelemetryTracker.reset()
            movingFuelTelemetryTracker.reset()
            _sessionAnalytics.value = TripPerformanceSessionAnalytics(
                sessionTripId = targetTripId,
                sessionStartedAtMs = activeTrip?.startTimestamp
            )
        }

        val obdConnected = obdSnapshot.isConnected
        val hasMatchingGps = activeTrip != null &&
            gpsSnapshot.tripId == activeTrip.id &&
            gpsSnapshot.lastFixTimestampMs != null
        val rpmFresh = obdConnected &&
            obdSnapshot.rpm != null &&
            obdSnapshot.isPidFresh(Elm327ProtocolEngine.PID_ENGINE_RPM, nowMillis, TripFuelEstimateEngine.OBD_IDLE_SENSOR_FRESHNESS_MS)
        val obdSpeedFresh = obdConnected &&
            obdSnapshot.vehicleSpeedKmh != null &&
            obdSnapshot.isPidFresh(Elm327ProtocolEngine.PID_VEHICLE_SPEED, nowMillis)
        val gpsFixFresh = hasMatchingGps && gpsSnapshot.lastFixTimestampMs?.let { ts ->
            safeAgeMs(nowMillis, ts)?.let { it in 0L..TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS } == true
        } == true
        val obdSpeedFreshForIdle = obdConnected &&
            obdSnapshot.vehicleSpeedKmh != null &&
            obdSnapshot.isPidFresh(
                Elm327ProtocolEngine.PID_VEHICLE_SPEED,
                nowMillis,
                TripFuelEstimateEngine.OBD_IDLE_SENSOR_FRESHNESS_MS
            )
        val gpsFixFreshForIdle = hasMatchingGps && gpsSnapshot.lastFixTimestampMs?.let { ts ->
            safeAgeMs(nowMillis, ts)?.let { it in 0L..TripFuelEstimateEngine.GPS_IDLE_SPEED_FRESHNESS_MS } == true
        } == true
        val idleSpeedKmh = when {
            obdSpeedFreshForIdle -> obdSnapshot.vehicleSpeedKmh!!.toDouble()
            gpsFixFreshForIdle -> gpsSnapshot.computeEffectiveSpeedKmh(nowMillis)
            else -> null
        }

        val speedKmh: Double? = when {
            obdSpeedFresh -> obdSnapshot.vehicleSpeedKmh!!.toDouble()
            gpsFixFresh -> gpsSnapshot.computeEffectiveSpeedKmh(nowMillis)
            else -> null
        }
        val rpm = if (rpmFresh) obdSnapshot.rpm?.takeIf { it.isFinite() && it >= 0f } else null
        val idleTelemetry = idleTelemetryTracker.observe(
            nowMs = nowMillis,
            speedKmh = idleSpeedKmh,
            rpm = rpm,
            speedFresh = idleSpeedKmh != null,
            rpmFresh = rpm != null,
            fuelType = activeTrip?.fuelTypeAtStart
        )
        val engineLoad = if (
            obdConnected &&
            obdSnapshot.isPidFresh(Elm327ProtocolEngine.PID_ENGINE_LOAD, nowMillis)
        ) obdSnapshot.engineLoadPct?.takeIf { it.isFinite() && it in 0.0..100.0 } else null
        val throttle = if (
            obdConnected &&
            obdSnapshot.isPidFresh(Elm327ProtocolEngine.PID_THROTTLE_POS, nowMillis)
        ) obdSnapshot.throttlePositionPct?.takeIf { it.isFinite() && it in 0.0..100.0 } else null
        val coolant = if (
            obdConnected &&
            obdSnapshot.isPidFresh(Elm327ProtocolEngine.PID_COOLANT_TEMP, nowMillis)
        ) obdSnapshot.coolantTempC else null
        val instantSensorsFresh = obdConnected &&
            obdSnapshot.areInstantConsumptionSensorsFresh(nowMillis)
        val instantKmL = if (instantSensorsFresh) {
            obdSnapshot.instantConsumptionKmL?.takeIf { it.isFinite() && it in 1.0..25.0 }
                ?: Elm327ProtocolEngine.computeReliableInstantConsumptionKmL(
                    speedKmh = obdSnapshot.vehicleSpeedKmh?.toDouble(),
                    mafGramsPerSec = obdSnapshot.mafGramsPerSec,
                    rpm = obdSnapshot.rpm,
                    manifoldPressureKpa = obdSnapshot.manifoldPressureKpa,
                    intakeAirTempC = obdSnapshot.intakeAirTempC,
                    fuelType = activeTrip?.fuelTypeAtStart,
                    shortTermFuelTrimPct = obdSnapshot.shortTermFuelTrimPct
                )?.first
        } else null
        val consumptionSampleTimestamp = listOfNotNull(
            obdSnapshot.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_VEHICLE_SPEED),
            obdSnapshot.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_MAF_FLOW),
            obdSnapshot.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_ENGINE_RPM),
            obdSnapshot.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_INTAKE_MAP),
            obdSnapshot.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP)
        ).maxOrNull()
        val movingFuelTelemetry = if (activeTrip != null) {
            movingFuelTelemetryTracker.observe(
                nowMs = nowMillis,
                sampleTimestampMs = consumptionSampleTimestamp,
                speedKmh = if (obdSpeedFresh) obdSnapshot.vehicleSpeedKmh?.toDouble() else null,
                instantKmL = instantKmL,
                sensorsFresh = instantSensorsFresh
            )
        } else {
            TripMovingFuelTelemetrySnapshot()
        }

        val hasAnySignal = speedKmh != null || rpm != null || engineLoad != null ||
            throttle != null || coolant != null || instantKmL != null

        if (!hasAnySignal) return

        val prev = _sessionAnalytics.value
        val startedAt = prev.sessionStartedAtMs ?: activeTrip?.startTimestamp ?: nowMillis

        // Atualiza tempo em movimento / parado derivado de velocidade OBD (quando GPS não estiver ativo)
        var nextObdMoving = accumulatedObdMovingTimeMs
        var nextObdStopped = accumulatedObdStoppedTimeMs
        if (obdConnected && speedKmh != null) {
            val prevTick = lastMotionTickMs
            if (prevTick != null) {
                val delta = safeAgeMs(nowMillis, prevTick)?.takeIf { it > 0L }?.coerceAtMost(15_000L) ?: 0L
                if (delta > 0L && speedKmh >= TripGpsMetricsEngine.MIN_MOVING_SPEED_KMH) {
                    nextObdMoving = addPositiveDuration(nextObdMoving, delta)
                    accumulatedObdMovingTimeMs = nextObdMoving
                } else if (delta > 0L) {
                    nextObdStopped = addPositiveDuration(nextObdStopped, delta)
                    accumulatedObdStoppedTimeMs = nextObdStopped
                }
            }
            lastMotionTickMs = nowMillis
        }

        val lastRecorded = prev.samples.lastOrNull()
        val elapsedSinceLast = safeAgeMs(nowMillis, lastSampleTimestampMs) ?: Long.MIN_VALUE
        val significantChange = lastRecorded == null ||
            (speedKmh != null && lastRecorded.speedKmh != null && abs(speedKmh - lastRecorded.speedKmh) >= 5.0) ||
            (engineLoad != null && lastRecorded.engineLoadPct != null && abs(engineLoad - lastRecorded.engineLoadPct) >= 10.0) ||
            (rpm != null && lastRecorded.rpm != null && abs(rpm - lastRecorded.rpm) >= 400f)

        val shouldAppend = lastRecorded == null ||
            elapsedSinceLast >= minSampleIntervalMs ||
            (significantChange && elapsedSinceLast >= SIGNIFICANT_SAMPLE_INTERVAL_MS)
        if (!shouldAppend) {
            val motionTimeChanged = nextObdMoving != prev.obdMovingTimeMs ||
                nextObdStopped != prev.obdStoppedTimeMs
            val fuelTelemetryChanged = movingFuelTelemetry.obdMovingFuelLiters != prev.obdMovingFuelLiters ||
                movingFuelTelemetry.obdMovingDistanceKm != prev.obdMovingDistanceKm ||
                movingFuelTelemetry.obdSampleCount != prev.obdInstantFuelSamples
            if (motionTimeChanged || fuelTelemetryChanged) {
                _sessionAnalytics.update {
                    it.copy(
                        obdMovingTimeMs = nextObdMoving,
                        obdStoppedTimeMs = nextObdStopped,
                        idleTimeMs = idleTelemetry.idleTimeMs,
                        estimatedIdleFuelLiters = idleTelemetry.estimatedIdleFuelLiters,
                        obdMovingFuelLiters = movingFuelTelemetry.obdMovingFuelLiters,
                        obdMovingDistanceKm = movingFuelTelemetry.obdMovingDistanceKm,
                        obdInstantFuelSamples = movingFuelTelemetry.obdSampleCount,
                        averageIdleRpm = idleTelemetry.averageIdleRpm,
                        rpmEcoTimeMs = idleTelemetry.rpmEcoTimeMs,
                        rpmCruiseTimeMs = idleTelemetry.rpmCruiseTimeMs,
                        rpmHighTimeMs = idleTelemetry.rpmHighTimeMs,
                        hasIdleTelemetry = idleTelemetry.hasValidTelemetry
                    )
                }
                lastMotionAnalyticsPublishMs = nowMillis
            }
            return
        }

        lastSampleTimestampMs = nowMillis
        lastMotionAnalyticsPublishMs = nowMillis
        val newSample = TripTelemetrySample(
            timestampMs = nowMillis,
            elapsedSec = ((safeAgeMs(nowMillis, startedAt) ?: 0L) / 1000L)
                .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            speedKmh = speedKmh,
            rpm = rpm,
            engineLoadPct = engineLoad,
            throttlePct = throttle,
            coolantTempC = coolant,
            instantConsumptionKmL = instantKmL
        )

        val updatedList = (prev.samples + newSample).let { list ->
            if (list.size > maxSamples) list.takeLast(maxSamples) else list
        }

        val movingTimeForScore = if (hasMatchingGps) {
            gpsSnapshot.computeEffectiveMovingTimeMs(nowMillis)
        } else {
            nextObdMoving
        }
        val stoppedTimeForScore = if (hasMatchingGps) {
            gpsSnapshot.computeEffectiveStoppedTimeMs(nowMillis)
        } else {
            nextObdStopped
        }

        _sessionAnalytics.value = TripPerformanceAnalyticsEngine.aggregateSession(
            tripId = targetTripId,
            sessionStartedAtMs = startedAt,
            samples = updatedList,
            gpsMaxSpeedKmh = if (hasMatchingGps) gpsSnapshot.maxSpeedKmh else null,
            movingTimeMs = movingTimeForScore,
            stoppedTimeMs = stoppedTimeForScore,
            obdMovingTimeMs = nextObdMoving,
            obdStoppedTimeMs = nextObdStopped
        ).copy(
            idleTimeMs = idleTelemetry.idleTimeMs,
            estimatedIdleFuelLiters = idleTelemetry.estimatedIdleFuelLiters,
            obdMovingFuelLiters = movingFuelTelemetry.obdMovingFuelLiters,
            obdMovingDistanceKm = movingFuelTelemetry.obdMovingDistanceKm,
            obdInstantFuelSamples = movingFuelTelemetry.obdSampleCount,
            averageIdleRpm = idleTelemetry.averageIdleRpm,
            rpmEcoTimeMs = idleTelemetry.rpmEcoTimeMs,
            rpmCruiseTimeMs = idleTelemetry.rpmCruiseTimeMs,
            rpmHighTimeMs = idleTelemetry.rpmHighTimeMs,
            hasIdleTelemetry = idleTelemetry.hasValidTelemetry
        )
    }

    @Synchronized
    fun resetSession() {
        currentTripId = null
        lastSampleTimestampMs = 0L
        lastMotionTickMs = null
        lastMotionAnalyticsPublishMs = 0L
        accumulatedObdMovingTimeMs = 0L
        accumulatedObdStoppedTimeMs = 0L
        idleTelemetryTracker.reset()
        movingFuelTelemetryTracker.reset()
        _sessionAnalytics.value = TripPerformanceSessionAnalytics()
    }
}

object TripPerformanceAnalyticsEngine {

    fun aggregateSession(
        tripId: Long?,
        sessionStartedAtMs: Long?,
        samples: List<TripTelemetrySample>,
        gpsMaxSpeedKmh: Double? = null,
        movingTimeMs: Long? = null,
        stoppedTimeMs: Long? = null,
        obdMovingTimeMs: Long = 0L,
        obdStoppedTimeMs: Long = 0L,
        baselineKmL: Double = Sandero10TelemetryPhysics.DEFAULT_BASELINE_KML
    ): TripPerformanceSessionAnalytics {
        val speeds = samples.mapNotNull {
            it.speedKmh?.takeIf { speed -> speed.isFinite() && speed in 0.0..TripGpsMetricsEngine.MAX_VALID_SPEED_KMH }
        }
        val movingSpeeds = speeds.filter { it >= TripGpsMetricsEngine.MIN_MOVING_SPEED_KMH }
        val loads = samples.mapNotNull { it.engineLoadPct?.takeIf { load -> load.isFinite() && load in 0.0..100.0 } }
        val rpms = samples.mapNotNull { it.rpm?.takeIf { rpm -> rpm.isFinite() && rpm in 0f..20_000f } }
        val coolants = samples.mapNotNull { it.coolantTempC?.takeIf { temp -> temp in -40..215 } }
        val consumptions = samples.mapNotNull {
            it.instantConsumptionKmL?.takeIf { consumption -> consumption.isFinite() && consumption in 1.0..25.0 }
        }

        val sampleMaxSpeed = speeds.maxOrNull()
        val maxSpeed = listOfNotNull(sampleMaxSpeed, gpsMaxSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 }).maxOrNull()
        val avgSpeed = when {
            movingSpeeds.isNotEmpty() -> movingSpeeds.average()
            speeds.isNotEmpty() -> speeds.average()
            else -> null
        }

        val avgLoad = loads.takeIf { it.isNotEmpty() }?.average()
        val maxLoad = loads.maxOrNull()
        val minLoad = loads.minOrNull()
        var loadChanges = 0
        for (i in 1 until loads.size) {
            if (abs(loads[i] - loads[i - 1]) >= 10.0) {
                loadChanges++
            }
        }
        val loadDist = if (loads.isNotEmpty()) {
            val total = loads.size.toDouble()
            EngineLoadDistribution(
                lightPct = (loads.count { it <= 35.0 } / total) * 100.0,
                moderatePct = (loads.count { it > 35.0 && it <= 70.0 } / total) * 100.0,
                highPct = (loads.count { it > 70.0 } / total) * 100.0
            )
        } else {
            EngineLoadDistribution()
        }

        val avgRpm = rpms.takeIf { it.isNotEmpty() }?.map { it.toDouble() }?.average()
        val maxRpm = rpms.maxOrNull()
        val rpmDist = if (rpms.isNotEmpty()) {
            val total = rpms.size.toDouble()
            RpmBandDistribution(
                ecoPct = (rpms.count { it <= 2500f } / total) * 100.0,
                cruisePct = (rpms.count { it > 2500f && it <= 3800f } / total) * 100.0,
                sportPct = (rpms.count { it > 3800f } / total) * 100.0
            )
        } else {
            RpmBandDistribution()
        }

        val avgCoolant = coolants.takeIf { it.isNotEmpty() }?.average()
        val maxCoolant = coolants.maxOrNull()
        val avgInstantKmL = consumptions.takeIf { it.isNotEmpty() }?.average()
        val bestInstantKmL = consumptions.maxOrNull()

        val score = computePerformanceScore(
            movingTimeMs = movingTimeMs,
            stoppedTimeMs = stoppedTimeMs,
            avgEngineLoadPct = avgLoad,
            engineLoadDistribution = loadDist,
            rpmDistribution = rpmDist,
            avgInstantKmL = avgInstantKmL,
            baselineKmL = baselineKmL,
            maxCoolantTempC = maxCoolant,
            avgSpeedKmh = avgSpeed,
            maxSpeedKmh = maxSpeed,
            samples = samples
        )

        return TripPerformanceSessionAnalytics(
            sessionTripId = tripId,
            sessionStartedAtMs = sessionStartedAtMs,
            samples = samples,
            maxSpeedKmh = maxSpeed,
            avgSpeedKmh = avgSpeed,
            avgEngineLoadPct = avgLoad,
            maxEngineLoadPct = maxLoad,
            minEngineLoadPct = minLoad,
            engineLoadChangesCount = loadChanges,
            engineLoadDistribution = loadDist,
            avgRpm = avgRpm,
            maxRpm = maxRpm,
            rpmDistribution = rpmDist,
            avgCoolantTempC = avgCoolant,
            maxCoolantTempC = maxCoolant,
            avgInstantConsumptionKmL = avgInstantKmL,
            bestInstantConsumptionKmL = bestInstantKmL,
            obdMovingTimeMs = obdMovingTimeMs,
            obdStoppedTimeMs = obdStoppedTimeMs,
            scoreBreakdown = score
        )
    }

    fun computePerformanceScore(
        movingTimeMs: Long?,
        stoppedTimeMs: Long?,
        avgEngineLoadPct: Double?,
        engineLoadDistribution: EngineLoadDistribution,
        rpmDistribution: RpmBandDistribution,
        avgInstantKmL: Double?,
        baselineKmL: Double = Sandero10TelemetryPhysics.DEFAULT_BASELINE_KML,
        maxCoolantTempC: Int?,
        avgSpeedKmh: Double?,
        maxSpeedKmh: Double?,
        samples: List<TripTelemetrySample> = emptyList(),
        idleTimeMs: Long? = null,
        totalDurationMs: Long? = null
    ): TripPerformanceScoreBreakdown {
        val dims = mutableListOf<PerformanceDimensionMetric>()

        // 1. Fluidez (Tempo em movimento vs tempo parado)
        val safeMovingTime = (movingTimeMs ?: 0L).coerceAtLeast(0L)
        val safeStoppedTime = (stoppedTimeMs ?: 0L).coerceAtLeast(0L)
        // Convert before adding so Long overflow cannot suppress or corrupt the score.
        val totalTracked = safeMovingTime.toDouble() + safeStoppedTime.toDouble()
        if (totalTracked.isFinite() && totalTracked >= 5_000.0 && movingTimeMs != null) {
            val movingRatio = (safeMovingTime.toDouble() / totalTracked).coerceIn(0.0, 1.0)
            val score = (movingRatio * 100.0).roundToInt().coerceIn(0, 100)
            dims += PerformanceDimensionMetric(
                key = "fluidity",
                label = "Fluidez de Tráfego",
                score = score,
                caption = "${score}% em movimento"
            )
        }

        // 2. Carga do Motor (quanto menos tempo acima de 70% de carga e menor esforço excessivo, melhor)
        if (avgEngineLoadPct != null && avgEngineLoadPct.isFinite()) {
            val loadPenalty = (engineLoadDistribution.highPct * 0.7) + ((avgEngineLoadPct - 40.0).coerceAtLeast(0.0) * 0.65)
            val score = (100.0 - loadPenalty).roundToInt().coerceIn(15, 100)
            dims += PerformanceDimensionMetric(
                key = "engine_load",
                label = "Gestão de Carga",
                score = score,
                caption = "Média ${avgEngineLoadPct.roundToInt()}% carga"
            )
        }

        // 3. Faixa de Rotação (RPM econômico + cruzeiro)
        val totalRpmPct = rpmDistribution.ecoPct + rpmDistribution.cruisePct + rpmDistribution.sportPct
        if (totalRpmPct > 0.1) {
            val ecoScore = (rpmDistribution.ecoPct * 1.0 + rpmDistribution.cruisePct * 0.8 + rpmDistribution.sportPct * 0.25)
                .roundToInt()
                .coerceIn(10, 100)
            dims += PerformanceDimensionMetric(
                key = "rpm",
                label = "Eficiência de Giro",
                score = ecoScore,
                caption = "${(rpmDistribution.ecoPct + rpmDistribution.cruisePct).roundToInt()}% em faixa ideal"
            )
        }

        // 4. Consumo Instantâneo
        if (avgInstantKmL != null && avgInstantKmL.isFinite() && avgInstantKmL > 0.0) {
            val safeBase = baselineKmL.takeIf { it.isFinite() && it > 0.0 } ?: Sandero10TelemetryPhysics.DEFAULT_BASELINE_KML
            val ratio = avgInstantKmL / safeBase
            val score = (ratio * 85.0).roundToInt().coerceIn(20, 100)
            dims += PerformanceDimensionMetric(
                key = "consumption",
                label = "Eficiência Consumo",
                score = score,
                caption = "${String.format(java.util.Locale("pt", "BR"), "%.1f", avgInstantKmL)} km/L méd."
            )
        }

        // 5. Estabilidade Térmica
        if (maxCoolantTempC != null) {
            val score = when {
                maxCoolantTempC in 65..94 -> 100
                maxCoolantTempC in 50..64 || maxCoolantTempC in 95..99 -> 82
                maxCoolantTempC < 50 -> 70
                else -> 40
            }
            dims += PerformanceDimensionMetric(
                key = "thermal",
                label = "Saúde Térmica",
                score = score,
                caption = "Pico ${maxCoolantTempC} °C"
            )
        }

        // 6. Regularidade de Velocidade (quando sem OBD completo mas com velocidade média/máxima)
        if (dims.size < 2 && avgSpeedKmh != null && maxSpeedKmh != null && maxSpeedKmh > 5.0) {
            val consistency = ((avgSpeedKmh / maxSpeedKmh) * 100.0).roundToInt().coerceIn(25, 100)
            dims += PerformanceDimensionMetric(
                key = "speed_regularity",
                label = "Regularidade Velocidade",
                score = consistency,
                caption = "Méd ${avgSpeedKmh.roundToInt()} / Máx ${maxSpeedKmh.roundToInt()} km/h"
            )
        }

        // Suavidade de condução: variações fortes entre amostras próximas.
        val speedSamples = samples.mapNotNull { sample ->
            sample.speedKmh?.takeIf { it.isFinite() && it >= 0.0 }?.let { sample.timestampMs to it }
        }.sortedBy { it.first }
        if (speedSamples.size >= 4) {
            var transitions = 0
            var abruptChanges = 0
            for (index in 1 until speedSamples.size) {
                val previous = speedSamples[index - 1]
                val current = speedSamples[index]
                val deltaMs = current.first - previous.first
                if (deltaMs in 1L..10_000L) {
                    transitions++
                    if (kotlin.math.abs(current.second - previous.second) >= 18.0) abruptChanges++
                }
            }
            if (transitions >= 3) {
                val abruptRatio = abruptChanges.toDouble() / transitions.toDouble()
                val score = (100.0 - abruptRatio * 80.0).roundToInt().coerceIn(20, 100)
                dims += PerformanceDimensionMetric(
                    key = "driving_smoothness",
                    label = "Suavidade de Condução",
                    score = score,
                    caption = "Variações bruscas: " + abruptChanges
                )
            }
        }

        // Marcha lenta só pontua quando a telemetria e a duração são confiáveis.
        val trackedDuration = totalDurationMs?.takeIf { it >= 300_000L }
        val reliableIdle = idleTimeMs?.takeIf { it >= 0L }
        if (trackedDuration != null && reliableIdle != null) {
            val idleRatio = (reliableIdle.toDouble() / trackedDuration.toDouble()).coerceIn(0.0, 1.0)
            val score = (100.0 - idleRatio * 160.0).roundToInt().coerceIn(30, 100)
            dims += PerformanceDimensionMetric(
                key = "idle_efficiency",
                label = "Gestão de Marcha Lenta",
                score = score,
                caption = (idleRatio * 100.0).roundToInt().toString() + "% do tempo em marcha lenta"
            )
        }

        val overall = if (dims.isEmpty()) {
            null
        } else {
            dims.map { it.score }.average().roundToInt().coerceIn(0, 100)
        }

        val rating = when {
            overall == null -> "AGUARDANDO DADOS"
            overall >= 85 -> "EXCELENTE"
            overall >= 70 -> "MUITO BOM"
            overall >= 55 -> "EQUILIBRADO"
            else -> "ALTA EXIGÊNCIA"
        }

        return TripPerformanceScoreBreakdown(
            overallScore = overall,
            ratingLabel = rating,
            dimensions = dims
        )
    }

    /**
     * Calcula a visão geral de Trip Performance a partir das viagens concluídas salvas no AUTOVEX.
     */
    fun buildGeneralOverview(trips: List<TripEntryEntity>): GeneralTripPerformanceOverview {
        data class ValidTrip(
            val entity: TripEntryEntity,
            val distanceKm: Double,
            val durationMs: Long
        )

        // Exclude incomplete, reversed, non-finite, or arithmetically invalid records
        // instead of allowing one malformed historical trip to poison every aggregate.
        val completed = trips.mapNotNull { trip ->
            if (trip.deletedAt != null) return@mapNotNull null
            val endTs = trip.endTimestamp ?: return@mapNotNull null
            val endOdo = trip.endOdometer ?: return@mapNotNull null
            if (!trip.startOdometer.isFinite() || trip.startOdometer < 0.0 ||
                !endOdo.isFinite() || endOdo < trip.startOdometer
            ) return@mapNotNull null
            val duration = try {
                Math.subtractExact(endTs, trip.startTimestamp)
            } catch (_: ArithmeticException) {
                return@mapNotNull null
            }
            if (duration < 0L) return@mapNotNull null
            val distance = (endOdo - trip.startOdometer)
            if (!distance.isFinite() || distance < 0.0) return@mapNotNull null
            ValidTrip(trip, distance, duration)
        }.sortedBy { it.entity.startTimestamp }

        if (completed.isEmpty()) return GeneralTripPerformanceOverview()

        val points = completed.mapNotNull { item ->
            val trip = item.entity
            val dist = item.distanceKm
            val durMs = item.durationMs
            if (dist <= 0.0 || durMs < 60_000L) return@mapNotNull null
            val hours = durMs / 3_600_000.0
            val avgSpd = (dist / hours).coerceIn(0.0, TripGpsMetricsEngine.MAX_VALID_SPEED_KMH)
            val shortLabel = java.text.SimpleDateFormat("dd/MM", java.util.Locale("pt", "BR"))
                .format(java.util.Date(trip.startTimestamp))
            HistoricalTripPerformancePoint(
                tripId = trip.id,
                label = shortLabel,
                routeSubtitle = "${trip.origin} ➔ ${trip.destination}",
                distanceKm = dist,
                durationMinutes = durMs / 60_000.0,
                avgSpeedKmh = avgSpd,
                purpose = trip.purpose
            )
        }

        val totalDist = completed.fold(0.0) { total, item ->
            val next = total + item.distanceKm
            if (next.isFinite()) next else Double.MAX_VALUE
        }
        val totalDurMs = completed.fold(0L) { total, item ->
            if (Long.MAX_VALUE - total < item.durationMs) Long.MAX_VALUE
            else total + item.durationMs
        }
        val overallAvgSpeed = if (totalDurMs >= 60_000L && totalDist > 0.0) {
            (totalDist / (totalDurMs / 3_600_000.0)).coerceIn(0.0, TripGpsMetricsEngine.MAX_VALID_SPEED_KMH)
        } else {
            null
        }

        return GeneralTripPerformanceOverview(
            completedTripsCount = completed.size,
            overallAvgSpeedKmh = overallAvgSpeed,
            bestAvgSpeedKmh = points.maxOfOrNull { it.avgSpeedKmh },
            totalDistanceKm = totalDist,
            totalDurationMs = totalDurMs,
            avgTripDurationMs = totalDurMs / completed.size,
            recentPoints = points.takeLast(10)
        )
    }

    /**
     * Histórico comparável de eficiência: somente viagens concluídas com distância e
     * combustível congelado válidos, do mesmo combustível e modalidade. Não usa a
     * média histórica de referência como se fosse o consumo real da viagem.
     */
    fun buildFuelEfficiencyHistory(
        currentTrip: TripEntryEntity,
        currentDistanceKm: Double,
        currentFuelLiters: Double?,
        currentEstimateMethod: String,
        historicalTrips: List<TripEntryEntity>
    ): List<HistoricalTripFuelEfficiencyPoint> {
        fun normalizedFuel(value: String?): String? = value
            ?.trim()
            ?.lowercase(java.util.Locale.ROOT)
            ?.takeIf { it.isNotBlank() }

        val fuelType = normalizedFuel(currentTrip.fuelTypeAtStart) ?: return emptyList()
        val purpose = currentTrip.purpose.trim().lowercase(java.util.Locale.ROOT)
        val historical = historicalTrips.asSequence()
            .filter { it.id != currentTrip.id && it.deletedAt == null }
            .filter { it.purpose.trim().lowercase(java.util.Locale.ROOT) == purpose }
            .filter { normalizedFuel(it.fuelTypeAtStart) == fuelType }
            .mapNotNull { trip ->
                val endOdometer = trip.endOdometer ?: return@mapNotNull null
                val endTimestamp = trip.endTimestamp ?: return@mapNotNull null
                if (!trip.startOdometer.isFinite() || trip.startOdometer < 0.0 ||
                    !endOdometer.isFinite() || endOdometer < trip.startOdometer ||
                    endTimestamp < trip.startTimestamp ||
                    trip.fuelEstimateMethod.equals("UNAVAILABLE", ignoreCase = true)
                ) return@mapNotNull null
                val distance = endOdometer - trip.startOdometer
                val liters = trip.estimatedTotalFuelLiters
                if (!distance.isFinite() || distance <= 0.0 ||
                    liters == null || !liters.isFinite() || liters <= 0.0
                ) return@mapNotNull null
                val kmL = distance / liters
                if (!kmL.isFinite() || kmL <= 0.0) return@mapNotNull null
                HistoricalTripFuelEfficiencyPoint(
                    tripId = trip.id,
                    label = java.text.SimpleDateFormat("dd/MM", java.util.Locale("pt", "BR"))
                        .format(java.util.Date(trip.startTimestamp)),
                    routeSubtitle = "${trip.origin} ➔ ${trip.destination}",
                    distanceKm = distance,
                    fuelLiters = liters,
                    averageKmL = kmL,
                    fuelType = trip.fuelTypeAtStart.orEmpty(),
                    estimateMethod = trip.fuelEstimateMethod ?: "HISTORICAL_ESTIMATE"
                )
            }
            .sortedBy { point ->
                historicalTrips.firstOrNull { it.id == point.tripId }?.startTimestamp ?: 0L
            }
            .toList()
            .takeLast(19)

        val currentLiters = currentFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
        val currentKmL = if (currentDistanceKm.isFinite() && currentDistanceKm > 0.0 && currentLiters != null) {
            (currentDistanceKm / currentLiters).takeIf { it.isFinite() && it > 0.0 }
        } else null
        val currentPoint = if (currentKmL != null && currentLiters != null) {
            HistoricalTripFuelEfficiencyPoint(
                tripId = currentTrip.id,
                label = java.text.SimpleDateFormat("dd/MM", java.util.Locale("pt", "BR"))
                    .format(java.util.Date(currentTrip.startTimestamp)),
                routeSubtitle = "${currentTrip.origin} ➔ ${currentTrip.destination}",
                distanceKm = currentDistanceKm,
                fuelLiters = currentLiters,
                averageKmL = currentKmL,
                fuelType = currentTrip.fuelTypeAtStart.orEmpty(),
                estimateMethod = currentEstimateMethod,
                isCurrentTrip = true
            )
        } else null
        return (historical + listOfNotNull(currentPoint)).takeLast(20)
    }

    /**
     * Monta o resumo completo de uma viagem recém-finalizada para a tela de Resumo.
     */
    fun buildCompletedSummary(
        trip: TripEntryEntity,
        endOdometer: Double,
        endTimestamp: Long,
        telemetry: TripPerformanceLiveTelemetry,
        session: TripPerformanceSessionAnalytics,
        fuelEntries: List<FuelEntryEntity> = emptyList(),
        tollEntries: List<TollEntryEntity> = emptyList(),
        historicalTrips: List<TripEntryEntity> = emptyList()
    ): CompletedTripPerformanceSummary {
        val odoDistance = if (
            trip.startOdometer.isFinite() && trip.startOdometer >= 0.0 &&
            endOdometer.isFinite() && endOdometer >= trip.startOdometer
        ) {
            (endOdometer - trip.startOdometer).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        } else 0.0
        val totalDurationMs = try {
            Math.subtractExact(endTimestamp, trip.startTimestamp).takeIf { it >= 0L } ?: 0L
        } catch (_: ArithmeticException) {
            0L
        }

        val hasMatchingGps = telemetry.gpsSnapshot.tripId == trip.id &&
            telemetry.gpsSnapshot.lastFixTimestampMs != null
        val gpsDistance = telemetry.gpsSnapshot.distanceKm
            .takeIf { hasMatchingGps && it.isFinite() && it > 0.0 }

        val movingTimeMs = when {
            hasMatchingGps -> telemetry.gpsSnapshot.computeEffectiveMovingTimeMs(endTimestamp)
            session.obdMovingTimeMs > 0L || session.obdStoppedTimeMs > 0L -> session.obdMovingTimeMs
            else -> null
        }
        val stoppedTimeMs = when {
            hasMatchingGps -> telemetry.gpsSnapshot.computeEffectiveStoppedTimeMs(endTimestamp)
            session.obdMovingTimeMs > 0L || session.obdStoppedTimeMs > 0L -> session.obdStoppedTimeMs
            else -> null
        }

        val effectiveDistForSpeed = odoDistance.takeIf { it > 0.0 } ?: gpsDistance ?: 0.0
        val avgSpeedKmh = when {
            effectiveDistForSpeed > 0.0 && totalDurationMs >= 30_000L ->
                (effectiveDistForSpeed / (totalDurationMs / 3_600_000.0))
                    .coerceIn(0.0, TripGpsMetricsEngine.MAX_VALID_SPEED_KMH)
            session.avgSpeedKmh != null -> session.avgSpeedKmh
            else -> null
        }

        val maxSpeedKmh = listOfNotNull(
            session.maxSpeedKmh?.takeIf { it.isFinite() && it in 0.0..TripGpsMetricsEngine.MAX_VALID_SPEED_KMH },
            telemetry.gpsSnapshot.maxSpeedKmh?.takeIf {
                hasMatchingGps && it.isFinite() && it in 0.0..TripGpsMetricsEngine.MAX_VALID_SPEED_KMH
            },
            telemetry.obdSnapshot.vehicleSpeedKmh?.takeIf {
                telemetry.obdSnapshot.isConnected &&
                    telemetry.obdSnapshot.isPidFresh(Elm327ProtocolEngine.PID_VEHICLE_SPEED, endTimestamp) &&
                    it in 0..TripGpsMetricsEngine.MAX_VALID_SPEED_KMH.toInt()
            }?.toDouble()
        ).maxOrNull()

        val rawReimbursement = if (
            trip.purpose.equals("TRABALHO", ignoreCase = true) && odoDistance > 0.0 &&
            trip.ratePerKm.isFinite() && trip.ratePerKm >= 0.0
        ) odoDistance * trip.ratePerKm else null
        val estimatedReimbursement = rawReimbursement?.takeIf { it.isFinite() && it >= 0.0 }

        val finalScore = computePerformanceScore(
            movingTimeMs = movingTimeMs,
            stoppedTimeMs = stoppedTimeMs,
            avgEngineLoadPct = session.avgEngineLoadPct,
            engineLoadDistribution = session.engineLoadDistribution,
            rpmDistribution = session.rpmDistribution,
            avgInstantKmL = session.avgInstantConsumptionKmL ?: telemetry.avgConsumptionKmL,
            baselineKmL = telemetry.avgConsumptionKmL ?: Sandero10TelemetryPhysics.DEFAULT_BASELINE_KML,
            maxCoolantTempC = session.maxCoolantTempC,
            avgSpeedKmh = avgSpeedKmh,
            maxSpeedKmh = maxSpeedKmh,
            samples = session.samples,
            idleTimeMs = session.idleTimeMs.takeIf { session.hasIdleTelemetry },
            totalDurationMs = totalDurationMs
        )

        val usedObd = session.samples.any { it.rpm != null || it.engineLoadPct != null || it.coolantTempC != null } ||
            telemetry.obdSnapshot.isConnected
        val fuelTypeAtStart = trip.fuelTypeAtStart ?: telemetry.activeFuelLabel
        val fuelReferenceKmL = trip.fuelReferenceKmL ?: telemetry.avgConsumptionKmL
        val fuelEstimate = TripFuelEstimateEngine.calculate(
            distanceKm = odoDistance,
            historicalKmL = fuelReferenceKmL,
            idleTimeMs = session.idleTimeMs,
            estimatedIdleFuelLiters = session.estimatedIdleFuelLiters.takeIf { session.hasIdleTelemetry },
            rpmEcoTimeMs = session.rpmEcoTimeMs,
            rpmCruiseTimeMs = session.rpmCruiseTimeMs,
            rpmHighTimeMs = session.rpmHighTimeMs,
            fuelType = fuelTypeAtStart,
            obdMovingFuelLiters = session.obdMovingFuelLiters,
            obdMovingDistanceKm = session.obdMovingDistanceKm
        )

        val tripAverageConsumptionKmL = if (odoDistance > 0.0) {
            fuelEstimate.totalLiters?.takeIf { it.isFinite() && it > 0.0 }?.let { (odoDistance / it).takeIf { value -> value.isFinite() } }
        } else null
        val fuelEfficiencyHistory = buildFuelEfficiencyHistory(
            currentTrip = trip.copy(fuelTypeAtStart = fuelTypeAtStart),
            currentDistanceKm = odoDistance,
            currentFuelLiters = fuelEstimate.totalLiters,
            currentEstimateMethod = fuelEstimate.source,
            historicalTrips = historicalTrips
        )

        val tripCost = TripCostAnalyticsEngine.calculate(
            trip = trip,
            distanceKm = odoDistance,
            fuelType = fuelTypeAtStart,
            estimatedFuelLiters = fuelEstimate.totalLiters,
            idleFuelLiters = fuelEstimate.idleLiters,
            idleTimeMs = session.idleTimeMs.takeIf { session.hasIdleTelemetry },
            fuelEntries = fuelEntries,
            tollEntries = tollEntries,
            historicalTrips = historicalTrips
        )

        return CompletedTripPerformanceSummary(
            tripId = trip.id,
            origin = trip.origin,
            destination = trip.destination,
            purpose = trip.purpose,
            startTimestamp = trip.startTimestamp,
            endTimestamp = endTimestamp,
            startOdometerKm = trip.startOdometer,
            endOdometerKm = endOdometer,
            odometerDistanceKm = odoDistance,
            gpsDistanceKm = gpsDistance,
            ratePerKm = trip.ratePerKm,
            estimatedReimbursement = estimatedReimbursement,
            notes = trip.notes,
            totalDurationMs = totalDurationMs,
            movingTimeMs = movingTimeMs,
            stoppedTimeMs = stoppedTimeMs,
            avgSpeedKmh = avgSpeedKmh,
            maxSpeedKmh = maxSpeedKmh,
            avgConsumptionKmL = telemetry.avgConsumptionKmL,
            avgInstantConsumptionKmL = session.avgInstantConsumptionKmL,
            avgEngineLoadPct = session.avgEngineLoadPct,
            maxEngineLoadPct = session.maxEngineLoadPct,
            engineLoadChangesCount = session.engineLoadChangesCount,
            engineLoadDistribution = session.engineLoadDistribution,
            avgRpm = session.avgRpm,
            maxRpm = session.maxRpm,
            rpmDistribution = session.rpmDistribution,
            maxCoolantTempC = session.maxCoolantTempC,
            avgCoolantTempC = session.avgCoolantTempC,
            scoreBreakdown = finalScore,
            samples = session.samples,
            usedObdTelemetry = usedObd,
            usedGpsTelemetry = hasMatchingGps,
            vehicleDisplayName = telemetry.vehicleDisplayName,
            fuelReferenceKmL = fuelReferenceKmL,
            autonomyStartKm = trip.autonomyStartKm,
            autonomyEndKm = telemetry.estimatedAutonomyKm,
            estimatedDrivingFuelLiters = fuelEstimate.drivingLiters,
            idleTimeMs = session.idleTimeMs.takeIf { session.hasIdleTelemetry },
            estimatedIdleFuelLiters = fuelEstimate.idleLiters,
            estimatedTotalFuelLiters = fuelEstimate.totalLiters,
            fuelTypeAtStart = fuelTypeAtStart,
            fuelEstimateMethod = fuelEstimate.source,
            tripCost = tripCost,
            tripAverageConsumptionKmL = tripAverageConsumptionKmL,
            fuelEfficiencyHistory = fuelEfficiencyHistory
        )
    }

    /**
     * Gera série demonstrativa coerente (Sandero 1.0) exclusivamente para o Modo Demonstração Visual.
     */
    fun buildDemoSessionAnalytics(demoState: TripPerformanceDemoState): TripPerformanceSessionAnalytics {
        val baseTs = System.currentTimeMillis() - 1_800_000L
        val speedProfile = listOf(0.0, 24.0, 48.0, 62.0, 42.0, 0.0, 35.0, 74.0, 96.0, 108.0, 88.0, demoState.speedKmh.toDouble())
        val loadProfile = listOf(18.0, 46.0, 62.0, 54.0, 32.0, 16.0, 58.0, 76.0, 68.0, 82.0, 48.0, 44.0)
        val rpmProfile = listOf(880f, 2200f, 2950f, 3200f, 2350f, 860f, 2800f, 3450f, 3650f, 4150f, 3100f, demoState.rpm)
        val tempProfile = listOf(46, 58, 68, 76, 82, 84, 86, 88, 89, 90, 88, demoState.coolantTempC)
        val kmlProfile = listOf(0.0, 9.8, 12.6, 14.8, 13.4, 0.0, 10.9, 13.2, 16.4, 15.1, 17.2, demoState.instantConsumptionKmL)

        val samples = speedProfile.indices.map { idx ->
            val elapsedSec = idx * 150
            TripTelemetrySample(
                timestampMs = baseTs + elapsedSec * 1000L,
                elapsedSec = elapsedSec,
                speedKmh = speedProfile[idx],
                rpm = rpmProfile[idx],
                engineLoadPct = loadProfile[idx],
                throttlePct = (loadProfile[idx] * 0.72).coerceIn(8.0, 88.0),
                coolantTempC = tempProfile[idx],
                instantConsumptionKmL = kmlProfile[idx].takeIf { it > 0.0 }
            )
        }
        return aggregateSession(
            tripId = null,
            sessionStartedAtMs = baseTs,
            samples = samples,
            movingTimeMs = 24L * 60_000L,
            stoppedTimeMs = 6L * 60_000L,
            obdMovingTimeMs = 24L * 60_000L,
            obdStoppedTimeMs = 6L * 60_000L,
            baselineKmL = demoState.demoAvgConsumptionKmL
        )
    }
}
