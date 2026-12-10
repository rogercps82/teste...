package com.example.features.trips

import kotlin.math.max
import kotlin.math.sqrt

/**
 * Estimativa conservadora para uma viagem:
 * - usa o consumo histórico dos ciclos Tanque Cheio -> Cheio como referência;
 * - separa uma parcela-base de marcha lenta já embutida na média histórica;
 * - substitui essa parcela pelo valor ajustado pela rotação observada;
 * - aplica ao trecho em movimento apenas uma correção pequena e limitada pela distribuição de RPM.
 *
 * Os resultados são estimativas, nunca leituras reais da ECU.
 */
data class TripFuelEstimate(
    val drivingLiters: Double?,
    val idleLiters: Double?,
    val totalLiters: Double?,
    val movingRpmAdjustment: Double,
    val source: String
)

object TripFuelEstimateEngine {
    const val DEFAULT_IDLE_RATE_LPH_AT_850_RPM = 0.65
    const val REFERENCE_IDLE_RPM = 850.0
    const val IDLE_RPM_MIN = 500f
    const val STATIONARY_SPEED_MAX_KMH = 1.0
    const val IDLE_QUALIFICATION_MS = 5_000L
    const val OBD_IDLE_SENSOR_FRESHNESS_MS = 3_000L
    const val GPS_IDLE_SPEED_FRESHNESS_MS = 3_000L

    private const val ETHANOL_VOLUME_FACTOR = 1.18
    private const val DEFAULT_VOLUME_FACTOR = 1.0

    fun estimateIdleRateLitersPerHour(
        rpm: Float,
        fuelType: String?
    ): Double? {
        if (!rpm.isFinite() || rpm < IDLE_RPM_MIN) return null
        val rpmFactor = sqrt(rpm.toDouble() / REFERENCE_IDLE_RPM).coerceIn(0.75, 1.75)
        val fuelFactor = when {
            fuelType?.contains("etanol", ignoreCase = true) == true -> ETHANOL_VOLUME_FACTOR
            else -> DEFAULT_VOLUME_FACTOR
        }
        return DEFAULT_IDLE_RATE_LPH_AT_850_RPM * rpmFactor * fuelFactor
    }

    fun estimateIdleLiters(
        idleTimeMs: Long,
        averageRpm: Double?,
        fuelType: String?
    ): Double? {
        if (idleTimeMs < 0L || averageRpm == null || !averageRpm.isFinite()) return null
        if (idleTimeMs == 0L) return 0.0
        val rate = estimateIdleRateLitersPerHour(averageRpm.toFloat(), fuelType) ?: return null
        return rate * (idleTimeMs / 3_600_000.0)
    }

    fun calculate(
        distanceKm: Double?,
        historicalKmL: Double?,
        idleTimeMs: Long,
        estimatedIdleFuelLiters: Double?,
        rpmEcoTimeMs: Long,
        rpmCruiseTimeMs: Long,
        rpmHighTimeMs: Long,
        fuelType: String?
    ): TripFuelEstimate {
        val validDistance = distanceKm?.takeIf { it.isFinite() && it >= 0.0 }
        val validAverage = historicalKmL?.takeIf { it.isFinite() && it > 0.0 }
        val validIdle = estimatedIdleFuelLiters?.takeIf { it.isFinite() && it >= 0.0 }
        val rpmTotal = (rpmEcoTimeMs.coerceAtLeast(0L) +
            rpmCruiseTimeMs.coerceAtLeast(0L) +
            rpmHighTimeMs.coerceAtLeast(0L)).toDouble()

        val movingAdjustment = if (rpmTotal > 0.0) {
            val weighted = (
                rpmEcoTimeMs.coerceAtLeast(0L) * 0.97 +
                    rpmCruiseTimeMs.coerceAtLeast(0L) * 1.00 +
                    rpmHighTimeMs.coerceAtLeast(0L) * 1.10
                ) / rpmTotal
            weighted.coerceIn(0.95, 1.12)
        } else {
            1.0
        }

        val baselineTripFuel = if (validDistance != null && validAverage != null) {
            validDistance / validAverage
        } else {
            null
        }

        val fuelFactor = if (fuelType?.contains("etanol", ignoreCase = true) == true) {
            ETHANOL_VOLUME_FACTOR
        } else {
            DEFAULT_VOLUME_FACTOR
        }
        // A média real do ciclo já inclui o uso normal em marcha lenta. Subtraímos
        // uma parcela-base a 850 RPM antes de substituí-la pela estimativa observada,
        // evitando somar a marcha lenta duas vezes.
        val baselineIdleFuel = (idleTimeMs.coerceAtLeast(0L) / 3_600_000.0) *
            DEFAULT_IDLE_RATE_LPH_AT_850_RPM * fuelFactor

        val driving = baselineTripFuel?.let {
            max(0.0, it - baselineIdleFuel) * movingAdjustment
        }
        val idle = validIdle
        val total = driving?.plus(idle ?: baselineIdleFuel)

        val source = when {
            driving != null && idle != null -> "HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL"
            driving != null -> "HISTORICAL_CYCLE"
            idle != null -> "RPM_IDLE_MODEL_ONLY"
            else -> "UNAVAILABLE"
        }

        return TripFuelEstimate(
            drivingLiters = driving,
            idleLiters = idle,
            totalLiters = total,
            movingRpmAdjustment = movingAdjustment,
            source = source
        )
    }
}


data class TripIdleTelemetrySnapshot(
    val idleTimeMs: Long = 0L,
    val estimatedIdleFuelLiters: Double = 0.0,
    val averageIdleRpm: Double? = null,
    val rpmEcoTimeMs: Long = 0L,
    val rpmCruiseTimeMs: Long = 0L,
    val rpmHighTimeMs: Long = 0L,
    val hasValidTelemetry: Boolean = false
)

/**
 * Acumula apenas intervalos em que RPM e velocidade estão válidos e recentes.
 * Perda de GPS/OBD interrompe a contagem; nunca é interpretada como parada.
 */
class TripIdleTelemetryTracker {
    private var lastValidTickMs: Long? = null
    private var stationaryCandidateSinceMs: Long? = null
    private var idleQualifiedThroughMs: Long? = null
    private var idleTimeMs = 0L
    private var idleFuelLiters = 0.0
    private var idleRpmWeightedSum = 0.0
    private var idleRpmWeightMs = 0L
    private var ecoTimeMs = 0L
    private var cruiseTimeMs = 0L
    private var highTimeMs = 0L
    private var hasValidTelemetry = false

    @Synchronized
    fun observe(
        nowMs: Long,
        speedKmh: Double?,
        rpm: Float?,
        speedFresh: Boolean,
        rpmFresh: Boolean,
        fuelType: String?
    ): TripIdleTelemetrySnapshot {
        val safeSpeed = speedKmh?.takeIf { it.isFinite() && it >= 0.0 }
        val safeRpm = rpm?.takeIf { it.isFinite() && it >= 0f }
        if (!speedFresh || !rpmFresh || safeSpeed == null || safeRpm == null) {
            lastValidTickMs = null
            stationaryCandidateSinceMs = null
            idleQualifiedThroughMs = null
            return snapshot()
        }
        hasValidTelemetry = true

        val previousTick = lastValidTickMs
        val deltaMs = if (previousTick != null && nowMs > previousTick) {
            (nowMs - previousTick).coerceAtMost(5_000L)
        } else {
            0L
        }
        val stationaryWithEngineOn = safeSpeed <= TripFuelEstimateEngine.STATIONARY_SPEED_MAX_KMH &&
            safeRpm >= TripFuelEstimateEngine.IDLE_RPM_MIN

        if (stationaryWithEngineOn) {
            val candidate = stationaryCandidateSinceMs ?: nowMs.also {
                stationaryCandidateSinceMs = it
            }
            val qualifiedAt = candidate + TripFuelEstimateEngine.IDLE_QUALIFICATION_MS
            if (nowMs >= qualifiedAt) {
                val previousQualified = idleQualifiedThroughMs
                val countedMs = if (previousQualified == null) {
                    0L
                } else {
                    (nowMs - previousQualified).coerceIn(0L, 5_000L)
                }
                if (countedMs > 0L) {
                    val rate = TripFuelEstimateEngine.estimateIdleRateLitersPerHour(safeRpm, fuelType)
                    if (rate != null) {
                        idleTimeMs += countedMs
                        idleFuelLiters += rate * (countedMs / 3_600_000.0)
                        idleRpmWeightedSum += safeRpm.toDouble() * countedMs
                        idleRpmWeightMs += countedMs
                    }
                }
                idleQualifiedThroughMs = nowMs
            }
        } else {
            stationaryCandidateSinceMs = null
            idleQualifiedThroughMs = null
            if (safeSpeed >= 3.0 && safeRpm >= TripFuelEstimateEngine.IDLE_RPM_MIN && deltaMs > 0L) {
                when {
                    safeRpm <= 2_500f -> ecoTimeMs += deltaMs
                    safeRpm <= 3_800f -> cruiseTimeMs += deltaMs
                    else -> highTimeMs += deltaMs
                }
            }
        }

        lastValidTickMs = nowMs
        return snapshot()
    }

    @Synchronized
    fun snapshot(): TripIdleTelemetrySnapshot = TripIdleTelemetrySnapshot(
        idleTimeMs = idleTimeMs,
        estimatedIdleFuelLiters = idleFuelLiters,
        averageIdleRpm = if (idleRpmWeightMs > 0L) idleRpmWeightedSum / idleRpmWeightMs else null,
        rpmEcoTimeMs = ecoTimeMs,
        rpmCruiseTimeMs = cruiseTimeMs,
        rpmHighTimeMs = highTimeMs,
        hasValidTelemetry = hasValidTelemetry
    )

    @Synchronized
    fun reset() {
        lastValidTickMs = null
        stationaryCandidateSinceMs = null
        idleQualifiedThroughMs = null
        idleTimeMs = 0L
        idleFuelLiters = 0.0
        idleRpmWeightedSum = 0.0
        idleRpmWeightMs = 0L
        ecoTimeMs = 0L
        cruiseTimeMs = 0L
        highTimeMs = 0L
        hasValidTelemetry = false
    }
}
