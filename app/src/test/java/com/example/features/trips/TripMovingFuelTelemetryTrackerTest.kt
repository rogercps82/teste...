package com.example.features.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripMovingFuelTelemetryTrackerTest {

    @Test
    fun integratesFuelFromTwoFreshObdSamplesUsingSpeedAndElapsedTime() {
        val tracker = TripMovingFuelTelemetryTracker()
        tracker.observe(1_000L, 1_000L, 60.0, 12.0, sensorsFresh = true)
        val result = tracker.observe(2_000L, 2_000L, 60.0, 12.0, sensorsFresh = true)

        assertEquals(60.0 / 3_600.0, result.obdMovingDistanceKm, 0.000001)
        assertEquals((60.0 / 3_600.0) / 12.0, result.obdMovingFuelLiters, 0.000001)
        assertEquals(1, result.obdSampleCount)
    }

    @Test
    fun staleOrRepeatedObdSamplesAreNotIntegrated() {
        val tracker = TripMovingFuelTelemetryTracker()
        tracker.observe(1_000L, 1_000L, 60.0, 12.0, sensorsFresh = true)
        tracker.observe(2_000L, 1_000L, 60.0, 12.0, sensorsFresh = true)
        val result = tracker.observe(3_000L, 3_000L, 60.0, null, sensorsFresh = false)

        assertEquals(0.0, result.obdMovingDistanceKm, 0.000001)
        assertEquals(0.0, result.obdMovingFuelLiters, 0.000001)
        assertEquals(0, result.obdSampleCount)
    }

    @Test
    fun longSamplingGapDoesNotExtrapolateFuel() {
        val tracker = TripMovingFuelTelemetryTracker()
        tracker.observe(1_000L, 1_000L, 60.0, 12.0, sensorsFresh = true)
        val result = tracker.observe(8_000L, 8_000L, 60.0, 12.0, sensorsFresh = true)

        assertEquals(0.0, result.obdMovingDistanceKm, 0.000001)
        assertEquals(0.0, result.obdMovingFuelLiters, 0.000001)
    }

    @Test
    fun abruptInstantConsumptionChangesAreSmoothedAndBounded() {
        val tracker = TripMovingFuelTelemetryTracker()
        tracker.observe(1_000L, 1_000L, 60.0, 12.0, sensorsFresh = true)
        val result = tracker.observe(2_000L, 2_000L, 60.0, 4.0, sensorsFresh = true)

        assertTrue(result.obdMovingFuelLiters > 0.0)
        assertTrue(result.obdMovingFuelLiters < (60.0 / 3_600.0) / 4.0)
    }
}
