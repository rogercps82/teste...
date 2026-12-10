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
    const val IDLE_RPM_MIN = 500.0
    const val STATIONARY_SPEED_MAX_KMH = 1.0
    const val IDLE_QUALIFICATION_MS = 5_000L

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
        val total = if (driving != null && idle != null) driving + idle else null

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
