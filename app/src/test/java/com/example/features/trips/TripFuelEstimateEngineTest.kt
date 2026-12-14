package com.example.features.trips

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripFuelEstimateEngineTest {

    @Test
    fun calculate_replacesBaselineIdleShareInsteadOfDoubleCountingIt() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = 120.0,
            historicalKmL = 12.0,
            idleTimeMs = 3_600_000L,
            estimatedIdleFuelLiters = 0.8,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina Comum"
        )

        assertEquals(9.35, estimate.drivingLiters!!, 0.001)
        assertEquals(0.8, estimate.idleLiters!!, 0.001)
        assertEquals(10.15, estimate.totalLiters!!, 0.001)
    }

    @Test
    fun calculate_highRpmShareAppliesOnlyBoundedMovingCorrection() {
        val eco = TripFuelEstimateEngine.calculate(
            distanceKm = 100.0,
            historicalKmL = 12.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = 0.0,
            rpmEcoTimeMs = 60_000L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina"
        )
        val high = TripFuelEstimateEngine.calculate(
            distanceKm = 100.0,
            historicalKmL = 12.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = 0.0,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 60_000L,
            fuelType = "Gasolina"
        )

        assertTrue(high.movingRpmAdjustment > eco.movingRpmAdjustment)
        assertTrue(high.movingRpmAdjustment <= 1.12)
    }

    @Test
    fun calculate_rpmDurationAggregationDoesNotOverflowLongBeforeWeighting() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = 100.0,
            historicalKmL = 12.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = 0.0,
            rpmEcoTimeMs = Long.MAX_VALUE,
            rpmCruiseTimeMs = Long.MAX_VALUE,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina"
        )

        assertEquals(0.985, estimate.movingRpmAdjustment, 0.000001)
    }

    @Test
    fun idleRate_increasesSublinearlyWithRpmAndAccountsForEthanol() {
        val baseline = TripFuelEstimateEngine.estimateIdleRateLitersPerHour(850f, "Gasolina")!!
        val highRpm = TripFuelEstimateEngine.estimateIdleRateLitersPerHour(1_700f, "Gasolina")!!
        val ethanol = TripFuelEstimateEngine.estimateIdleRateLitersPerHour(850f, "Etanol")!!

        assertTrue(highRpm > baseline)
        assertTrue(ethanol > baseline)
        assertTrue(highRpm < baseline * 2.0)
    }

    @Test
    fun calculate_withoutHistoricalAverageDoesNotInventDrivingOrTotalLiters() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = 80.0,
            historicalKmL = null,
            idleTimeMs = 600_000L,
            estimatedIdleFuelLiters = 0.12,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina"
        )

        assertNull(estimate.drivingLiters)
        assertEquals(0.12, estimate.idleLiters!!, 0.001)
        assertNull(estimate.totalLiters)
        assertEquals("RPM_IDLE_MODEL_ONLY", estimate.source)
    }
    @Test
    fun calculateCombinesObdMeasuredSegmentsWithHistoricalFallbackWithoutDoubleCounting() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = 100.0,
            historicalKmL = 10.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = 0.0,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina",
            obdMovingFuelLiters = 5.0,
            obdMovingDistanceKm = 40.0
        )

        assertEquals(5.0, estimate.obdMovingFuelLiters, 0.001)
        assertEquals(40.0, estimate.obdMovingDistanceKm, 0.001)
        assertEquals(11.0, estimate.drivingLiters!!, 0.001)
        assertEquals(11.0, estimate.totalLiters!!, 0.001)
        assertEquals("OBD_INSTANT_PLUS_HISTORICAL_FALLBACK", estimate.source)
    }

    @Test
    fun calculateCapsObdCoveredDistanceToTripDistance() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = 100.0,
            historicalKmL = 10.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = 0.0,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina",
            obdMovingFuelLiters = 15.0,
            obdMovingDistanceKm = 120.0
        )

        assertEquals(12.5, estimate.drivingLiters!!, 0.001)
        assertEquals(100.0, estimate.obdMovingDistanceKm, 0.001)
        assertEquals(12.5, estimate.totalLiters!!, 0.001)
    }

}

class TripIdleTelemetryTrackerTest {

    @Test
    fun countsIdleOnlyAfterFiveContinuousSecondsWithFreshRpmAndSpeed() {
        val tracker = TripIdleTelemetryTracker()

        tracker.observe(0L, 0.0, 850f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(3_000L, 0.0, 850f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(5_000L, 0.0, 850f, speedFresh = false, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(10_000L, 0.0, 850f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(15_000L, 0.0, 850f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(16_000L, 0.0, 850f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")

        val result = tracker.snapshot()
        assertEquals(1_000L, result.idleTimeMs)
        assertTrue(result.estimatedIdleFuelLiters > 0.0)
        assertTrue(result.hasValidTelemetry)
    }

    @Test
    fun engineOffAtZeroRpmIsNotIdle() {
        val tracker = TripIdleTelemetryTracker()
        tracker.observe(0L, 0.0, 0f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(10_000L, 0.0, 0f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")

        assertEquals(0L, tracker.snapshot().idleTimeMs)
        assertEquals(0.0, tracker.snapshot().estimatedIdleFuelLiters, 0.0001)
    }

    @Test
    fun movingHighRpmIsRecordedInItsOwnTimeBand() {
        val tracker = TripIdleTelemetryTracker()
        tracker.observe(0L, 40.0, 4_200f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")
        tracker.observe(1_000L, 40.0, 4_200f, speedFresh = true, rpmFresh = true, fuelType = "Gasolina")

        val result = tracker.snapshot()
        assertEquals(1_000L, result.rpmHighTimeMs)
        assertEquals(0L, result.idleTimeMs)
    }
    @Test
    fun calculate_doesNotExposeInfiniteTotalWhenDrivingAndIdleEstimatesOverflowTogether() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = Double.MAX_VALUE,
            historicalKmL = 1.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = Double.MAX_VALUE,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina"
        )

        assertEquals(Double.MAX_VALUE, estimate.drivingLiters!!, 0.0)
        assertNull(estimate.totalLiters)
    }

    @Test
    fun estimateIdleLiters_rejectsNonFiniteRpmConvertedFromDouble() {
        assertNull(
            TripFuelEstimateEngine.estimateIdleLiters(
                idleTimeMs = 60_000L,
                averageRpm = Double.MAX_VALUE,
                fuelType = "Gasolina"
            )
        )
    }

    @Test
    fun calculate_rejectsInfiniteCombinedObdAndHistoricalDrivingFuel() {
        val estimate = TripFuelEstimateEngine.calculate(
            distanceKm = Double.MAX_VALUE,
            historicalKmL = 1.0,
            idleTimeMs = 0L,
            estimatedIdleFuelLiters = 0.0,
            rpmEcoTimeMs = 0L,
            rpmCruiseTimeMs = 0L,
            rpmHighTimeMs = 0L,
            fuelType = "Gasolina",
            obdMovingFuelLiters = Double.MAX_VALUE,
            obdMovingDistanceKm = 1.0
        )

        assertNull(estimate.drivingLiters)
        assertNull(estimate.totalLiters)
    }

}
