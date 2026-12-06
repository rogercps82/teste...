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
