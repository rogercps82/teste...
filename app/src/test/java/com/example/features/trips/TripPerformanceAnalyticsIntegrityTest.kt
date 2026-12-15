package com.example.features.trips

import com.example.database.entity.TripEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TripPerformanceAnalyticsIntegrityTest {

    @Test
    fun performanceScore_handlesLongDurationAdditionWithoutOverflow() {
        val result = TripPerformanceAnalyticsEngine.computePerformanceScore(
            movingTimeMs = Long.MAX_VALUE,
            stoppedTimeMs = Long.MAX_VALUE,
            avgEngineLoadPct = null,
            engineLoadDistribution = EngineLoadDistribution(),
            rpmDistribution = RpmBandDistribution(),
            avgInstantKmL = null,
            maxCoolantTempC = null,
            avgSpeedKmh = null,
            maxSpeedKmh = null
        )

        val fluidity = result.dimensions.singleOrNull { it.key == "fluidity" }
        assertNotNull(fluidity)
        assertEquals(50, fluidity!!.score)
    }

    @Test
    fun generalOverview_ignoresTripsWithInvalidOdometerOrReversedTime() {
        val valid = TripEntryEntity(
            id = 1L,
            startTimestamp = 1_000L,
            endTimestamp = 3_601_000L,
            origin = "A",
            destination = "B",
            startOdometer = 10_000.0,
            endOdometer = 10_100.0
        )
        val invalidOdometer = TripEntryEntity(
            id = 2L,
            startTimestamp = 1_000L,
            endTimestamp = 3_601_000L,
            origin = "B",
            destination = "C",
            startOdometer = Double.NaN,
            endOdometer = 11_000.0
        )
        val reversedTime = TripEntryEntity(
            id = 3L,
            startTimestamp = 5_000L,
            endTimestamp = 4_000L,
            origin = "C",
            destination = "D",
            startOdometer = 11_000.0,
            endOdometer = 11_100.0
        )
        val softDeleted = TripEntryEntity(
            id = 4L,
            startTimestamp = 1_000L,
            endTimestamp = 3_601_000L,
            origin = "D",
            destination = "E",
            startOdometer = 12_000.0,
            endOdometer = 12_500.0,
            deletedAt = 4_000L
        )

        val result = TripPerformanceAnalyticsEngine.buildGeneralOverview(
            listOf(valid, invalidOdometer, reversedTime, softDeleted)
        )

        assertEquals(1, result.completedTripsCount)
        assertEquals(100.0, result.totalDistanceKm, 0.001)
        assertEquals(3_600_000L, result.totalDurationMs)
        assertEquals(1, result.recentPoints.size)
        assertEquals(100.0, result.overallAvgSpeedKmh!!, 0.001)
    }

    @Test
    fun generalOverview_saturatesAggregateDurationInsteadOfWrappingNegative() {
        val veryLong = TripEntryEntity(
            id = 1L,
            startTimestamp = 0L,
            endTimestamp = Long.MAX_VALUE,
            origin = "A",
            destination = "B",
            startOdometer = 0.0,
            endOdometer = 100.0
        )
        val second = TripEntryEntity(
            id = 2L,
            startTimestamp = 0L,
            endTimestamp = 100L,
            origin = "B",
            destination = "C",
            startOdometer = 100.0,
            endOdometer = 200.0
        )

        val result = TripPerformanceAnalyticsEngine.buildGeneralOverview(listOf(veryLong, second))

        assertEquals(2, result.completedTripsCount)
        assertEquals(200.0, result.totalDistanceKm, 0.001)
        assertEquals(Long.MAX_VALUE, result.totalDurationMs)
        assertNull(result.bestAvgSpeedKmh?.takeIf { !it.isFinite() })
    }

    @Test
    fun fuelEfficiencyHistory_keepsFuelAndPurposeDimensionsForInteractiveFiltering() {
        val current = TripEntryEntity(
            id = 30L,
            startTimestamp = 30_000L,
            origin = "Centro",
            destination = "Casa",
            startOdometer = 20_000.0,
            purpose = "PESSOAL",
            fuelTypeAtStart = "GASOLINA"
        )
        val comparable = TripEntryEntity(
            id = 10L,
            startTimestamp = 10_000L,
            endTimestamp = 20_000L,
            origin = "Casa",
            destination = "Centro",
            startOdometer = 19_900.0,
            endOdometer = 20_000.0,
            purpose = "PESSOAL",
            fuelTypeAtStart = "GASOLINA",
            estimatedTotalFuelLiters = 8.0,
            fuelEstimateMethod = "HISTORICAL_CYCLE"
        )
        val differentFuel = comparable.copy(
            id = 11L,
            fuelTypeAtStart = "ETANOL",
            estimatedTotalFuelLiters = 10.0
        )
        val differentPurpose = comparable.copy(
            id = 12L,
            purpose = "TRABALHO"
        )
        val missingFuelData = comparable.copy(
            id = 13L,
            estimatedTotalFuelLiters = null
        )

        val result = TripPerformanceAnalyticsEngine.buildFuelEfficiencyHistory(
            currentTrip = current,
            currentDistanceKm = 60.0,
            currentFuelLiters = 6.0,
            currentEstimateMethod = "OBD_INSTANT_PLUS_HISTORICAL_FALLBACK",
            historicalTrips = listOf(comparable, differentFuel, differentPurpose, missingFuelData)
        )

        assertEquals(4, result.size)
        assertEquals(12.5, result.first().averageKmL, 0.001)
        assertEquals(10L, result.first().tripId)
        assertEquals("ETANOL", result[1].fuelType)
        assertEquals("TRABALHO", result[2].purpose)
        assertEquals(10.0, result.last().averageKmL, 0.001)
        assertEquals(30L, result.last().tripId)
        assertEquals(true, result.last().isCurrentTrip)
    }

    @Test
    fun fuelEfficiencyHistory_doesNotInventConsumptionWithoutFuelLiters() {
        val current = TripEntryEntity(
            id = 31L,
            origin = "A",
            destination = "B",
            startOdometer = 100.0,
            fuelTypeAtStart = "ETANOL"
        )

        val result = TripPerformanceAnalyticsEngine.buildFuelEfficiencyHistory(
            currentTrip = current,
            currentDistanceKm = 50.0,
            currentFuelLiters = null,
            currentEstimateMethod = "UNAVAILABLE",
            historicalTrips = emptyList()
        )

        assertEquals(0, result.size)
    }

    @Test
    fun aggregateSession_ignoresOutOfRangeTelemetryValues() {
        val result = TripPerformanceAnalyticsEngine.aggregateSession(
            tripId = null,
            sessionStartedAtMs = 1_000L,
            samples = listOf(
                TripTelemetrySample(
                    timestampMs = 2_000L,
                    elapsedSec = 1,
                    speedKmh = 500.0,
                    rpm = 30_000f,
                    coolantTempC = 999,
                    instantConsumptionKmL = 1_000.0
                )
            )
        )

        assertNull(result.maxSpeedKmh)
        assertNull(result.avgSpeedKmh)
        assertNull(result.maxRpm)
        assertNull(result.maxCoolantTempC)
        assertNull(result.avgInstantConsumptionKmL)
    }

}
