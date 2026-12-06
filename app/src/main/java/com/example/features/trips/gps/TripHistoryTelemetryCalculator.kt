package com.example.features.trips.gps

import com.example.database.entity.TripHistoryTelemetry

/**
 * Consolida as métricas reais do GPS com a distância total do odômetro no encerramento.
 * Não cria pontos GPS nem soma duas vezes a distância do mesmo trecho.
 */
object TripHistoryTelemetryCalculator {
    fun capture(
        snapshot: TripGpsLiveSnapshot?,
        tripId: Long,
        startOdometer: Double?,
        endOdometer: Double,
        endTimestamp: Long
    ): TripHistoryTelemetry {
        val gps = snapshot?.takeIf { it.tripId == tripId }
        val odometerDistance = if (
            startOdometer != null &&
            startOdometer.isFinite() &&
            endOdometer.isFinite() &&
            endOdometer >= startOdometer
        ) (endOdometer - startOdometer).coerceAtLeast(0.0) else null

        val lastFix = gps?.lastFixTimestampMs
        val currentSignalLost = lastFix != null &&
            endTimestamp - lastFix > TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS
        val hasGap = gps?.hasUnmeasuredGpsGap == true || currentSignalLost
        val rawGpsDistance = gps?.distanceKm?.takeIf { it.isFinite() && it >= 0.0 }
        val hasGpsMeasurement = gps?.distanceStartedAtMs != null &&
            ((rawGpsDistance ?: 0.0) >= 0.01 || hasGap)
        val gpsDistance = rawGpsDistance?.takeIf { hasGpsMeasurement }

        val recoveredDistance = when {
            odometerDistance == null -> null
            !hasGpsMeasurement -> odometerDistance
            hasGap && gpsDistance != null -> (odometerDistance - gpsDistance).coerceAtLeast(0.0)
            else -> 0.0
        }

        return TripHistoryTelemetry(
            gpsDistanceKm = gpsDistance,
            gpsMaxSpeedKmh = gps?.maxSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 },
            gpsMovingTimeMs = gps?.computeEffectiveMovingTimeMs(endTimestamp),
            gpsStoppedTimeMs = gps?.computeEffectiveStoppedTimeMs(endTimestamp),
            odometerRecoveredDistanceKm = recoveredDistance,
            gpsLastFixTimestampMs = lastFix,
            gpsLossDetectedAtMs = gps?.gpsLossDetectedAtMs
                ?: lastFix?.takeIf { currentSignalLost }?.plus(TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS),
            hasUnmeasuredGpsGap = gps?.let { hasGap },
            distanceSource = when {
                !hasGpsMeasurement -> "ODOMETER_ONLY"
                hasGap -> "GPS_PLUS_ODOMETER_RECOVERY"
                else -> "GPS"
            }
        )
    }
}
