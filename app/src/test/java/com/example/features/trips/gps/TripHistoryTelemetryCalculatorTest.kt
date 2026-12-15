package com.example.features.trips.gps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripHistoryTelemetryCalculatorTest {
    @Test
    fun recoversOnlyTheOdometerDifferenceWhenGpsHasAnUnmeasuredGap() {
        val start = 1_780_000_000_000L
        val snapshot = TripGpsLiveSnapshot(
            tripId = 10L,
            distanceKm = 175.4,
            movingTimeMs = 7_200_000L,
            stoppedTimeMs = 1_200_000L,
            maxSpeedKmh = 92.0,
            distanceStartedAtMs = start + 10_000L,
            lastFixTimestampMs = start + 7_000_000L,
            hasUnmeasuredGpsGap = true,
            gpsLossDetectedAtMs = start + 15_000L
        )

        val result = TripHistoryTelemetryCalculator.capture(
            snapshot = snapshot,
            tripId = 10L,
            startOdometer = 100_000.0,
            endOdometer = 100_192.2,
            endTimestamp = start + 8_400_000L
        )

        assertEquals(175.4, result.gpsDistanceKm!!, 0.001)
        assertEquals(16.8, result.odometerRecoveredDistanceKm!!, 0.001)
        assertEquals("GPS_PLUS_ODOMETER_RECOVERY", result.distanceSource)
        assertTrue(result.hasUnmeasuredGpsGap == true)
        assertEquals(start + 15_000L, result.gpsLossDetectedAtMs)
        assertEquals(7_200_000L, result.gpsMovingTimeMs)
        assertEquals(1_200_000L, result.gpsStoppedTimeMs)
    }

    @Test
    fun doesNotAddOdometerDifferenceWhenGpsCoverageHasNoGap() {
        val start = 1_780_000_000_000L
        val result = TripHistoryTelemetryCalculator.capture(
            snapshot = TripGpsLiveSnapshot(
                tripId = 11L,
                distanceKm = 180.0,
                distanceStartedAtMs = start + 1_000L,
                lastFixTimestampMs = start + 3_500_000L,
                hasUnmeasuredGpsGap = false
            ),
            tripId = 11L,
            startOdometer = 20_000.0,
            endOdometer = 20_192.2,
            endTimestamp = start + 3_600_000L
        )

        assertEquals(180.0, result.gpsDistanceKm!!, 0.001)
        assertEquals(0.0, result.odometerRecoveredDistanceKm!!, 0.001)
        assertEquals("GPS", result.distanceSource)
        assertNull(result.gpsLossDetectedAtMs)
    }

    
    @Test
    fun gpsEnginePersistsFirstSignalLossThresholdAcrossSnapshotRestore() {
        val t0 = 1_780_000_000_000L
        var snapshot = TripGpsLiveSnapshot(tripId = 20L)
        snapshot = TripGpsMetricsEngine.processFix(
            current = snapshot,
            latitude = -23.55,
            longitude = -46.63,
            accuracyMeters = 5f,
            reportedSpeedMps = 0f,
            timestampMs = t0
        )
        snapshot = TripGpsMetricsEngine.processFix(
            current = snapshot,
            latitude = -23.55,
            longitude = -46.63,
            accuracyMeters = 5f,
            reportedSpeedMps = 0f,
            timestampMs = t0 + 20_000L
        )

        assertEquals(t0 + TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS, snapshot.gpsLossDetectedAtMs)
        val restored = TripGpsMetricsEngine.decodeSnapshotJson(
            TripGpsMetricsEngine.encodeSnapshotJson(snapshot)
        )
        assertEquals(snapshot.gpsLossDetectedAtMs, restored?.gpsLossDetectedAtMs)
        assertTrue(restored?.hasUnmeasuredGpsGap == true)
    }


    @Test
    fun gpsRouteSampling_keepsMoreActualFixesThanDistanceAnchorAndPreservesTripStartAndEnd() {
        val startTime = 1_780_000_000_000L
        var snapshot = TripGpsLiveSnapshot(tripId = 31L, trackingStartedAtMs = startTime)
        val startLatitude = -23.55
        val longitude = -46.63

        // 600 localizações reais simuladas, espaçadas em aproximadamente 5,5 m.
        repeat(600) { index ->
            snapshot = TripGpsMetricsEngine.processFix(
                current = snapshot,
                latitude = startLatitude + index * 0.00005,
                longitude = longitude,
                accuracyMeters = 5f,
                reportedSpeedMps = 8f,
                timestampMs = startTime + index * 2_000L
            )
        }

        assertEquals(TripGpsMetricsEngine.MAX_ROUTE_POINTS, snapshot.routePoints.size)
        assertEquals(startLatitude, snapshot.routePoints.first().latitude, 0.000001)
        assertEquals(startLatitude + 599 * 0.00005, snapshot.routePoints.last().latitude, 0.000001)

        val restored = TripGpsMetricsEngine.decodeSnapshotJson(
            TripGpsMetricsEngine.encodeSnapshotJson(snapshot)
        )
        assertEquals(snapshot.routePoints.size, restored?.routePoints?.size)
        assertEquals(snapshot.routePoints.first(), restored?.routePoints?.first())
        assertEquals(snapshot.routePoints.last(), restored?.routePoints?.last())
    }

    @Test
    fun gpsRouteSampling_recordsSlowCurvesWithoutChangingDistanceAnchorThreshold() {
        val startTime = 1_780_000_000_000L
        var snapshot = TripGpsLiveSnapshot(tripId = 32L)
        snapshot = TripGpsMetricsEngine.processFix(
            snapshot, -23.55, -46.63, 5f, 2f, startTime
        )
        snapshot = TripGpsMetricsEngine.processFix(
            snapshot, -23.550035, -46.63, 5f, 2f, startTime + 5_500L
        )

        assertEquals(0.0, snapshot.distanceKm, 0.0001)
        assertEquals(2, snapshot.routePoints.size)
    }


    @Test
    fun gpsRouteGapMarker_isOnlySetWhenActualGpsFixIntervalExceedsSignalLossTimeout() {
        val startTime = 1_780_000_000_000L
        var snapshot = TripGpsLiveSnapshot(tripId = 33L)
        snapshot = TripGpsMetricsEngine.processFix(
            snapshot, -23.55, -46.63, 5f, 0f, startTime
        )
        // GPS continua recebendo fix válido durante uma parada longa; a rota não deve
        // interpretar o intervalo entre pontos amostrados como perda de sinal.
        repeat(15) { index ->
            snapshot = TripGpsMetricsEngine.processFix(
                snapshot, -23.55, -46.63, 5f, 0f, startTime + (index + 1) * 2_000L
            )
        }
        snapshot = TripGpsMetricsEngine.processFix(
            snapshot, -23.5499, -46.63, 5f, 8f, startTime + 32_000L
        )
        assertEquals(false, snapshot.routePoints.last().hasGapBefore)

        // Um intervalo sem nenhum fix válido acima do timeout deve marcar a quebra.
        snapshot = TripGpsMetricsEngine.processFix(
            snapshot, -23.5498, -46.63, 5f, 8f, startTime + 60_000L
        )
        assertEquals(true, snapshot.routePoints.last().hasGapBefore)

        val restored = TripGpsMetricsEngine.decodeSnapshotJson(
            TripGpsMetricsEngine.encodeSnapshotJson(snapshot)
        )
        assertEquals(true, restored?.routePoints?.last()?.hasGapBefore)
    }

    @Test
    fun usesFullOdometerDistanceWhenGpsDidNotMeasureAnySegments() {
        val result = TripHistoryTelemetryCalculator.capture(
            snapshot = null,
            tripId = 12L,
            startOdometer = 50_000.0,
            endOdometer = 50_192.2,
            endTimestamp = 1_780_000_000_000L
        )

        assertNull(result.gpsDistanceKm)
        assertEquals(192.2, result.odometerRecoveredDistanceKm!!, 0.001)
        assertEquals("ODOMETER_ONLY", result.distanceSource)
        assertNull(result.hasUnmeasuredGpsGap)
    }
}
