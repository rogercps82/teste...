package com.example.features.trips

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TripCostAnalyticsTest {

    @Test
    fun calculatesFuelTollsIdleCostAndCostPerKmWithoutDoubleCountingIdle() {
        val trip = trip(id = 3L, purpose = "PESSOAL", start = 250L, end = 300L)
        val result = TripCostAnalyticsEngine.calculate(
            trip = trip,
            distanceKm = 20.0,
            fuelType = "GASOLINA",
            estimatedFuelLiters = 8.0,
            idleFuelLiters = 1.2,
            idleTimeMs = 12L * 60_000L,
            fuelEntries = listOf(fuel(price = 5.70, timestamp = 100L)),
            tollEntries = listOf(toll(tripId = 3L, amount = 12.0)),
            historicalTrips = emptyList()
        )

        assertEquals(45.60, result.fuelCost!!, 0.001)
        assertEquals(6.84, result.idleFuelCost!!, 0.001)
        assertEquals(12.0, result.tollCost, 0.001)
        assertEquals(57.60, result.totalCost!!, 0.001)
        assertEquals(2.88, result.costPerKm!!, 0.001)
        assertEquals(12L * 60_000L, result.idleTimeMs)
    }

    @Test
    fun comparesSameRouteAcrossSimilarTripsAndPersonalWorkModalities() {
        val current = trip(id = 3L, origin = "Sao Paulo", destination = "Campinas", purpose = "PESSOAL", start = 250L, end = 300L)
        val previousPersonal = trip(
            id = 1L, origin = "São Paulo", destination = "Campinas", purpose = "PESSOAL",
            start = 80L, end = 200L, startOdo = 1000.0, endOdo = 1010.0,
            estimatedLiters = 5.0
        )
        val previousWork = trip(
            id = 2L, origin = "Sao Paulo", destination = "Campinas", purpose = "TRABALHO",
            start = 80L, end = 210L, startOdo = 2000.0, endOdo = 2010.0,
            estimatedLiters = 6.0
        )
        val result = TripCostAnalyticsEngine.calculate(
            trip = current,
            distanceKm = 20.0,
            fuelType = "GASOLINA",
            estimatedFuelLiters = 8.0,
            idleFuelLiters = 1.0,
            idleTimeMs = null,
            fuelEntries = listOf(fuel(price = 5.70, timestamp = 50L)),
            tollEntries = emptyList(),
            historicalTrips = listOf(previousPersonal, previousWork)
        )

        assertEquals(1, result.similarTripsCount)
        assertEquals(2.85, result.averageSimilarCostPerKm!!, 0.001)
        assertEquals(1, result.oppositePurposeTripsCount)
        assertEquals(3.42, result.averageOppositePurposeCostPerKm!!, 0.001)
        assertEquals(-0.54, result.differenceVsOtherPurposePerKm!!, 0.001)
    }

    @Test
    fun doesNotInventFuelCostWhenNoCompatiblePriceExists() {
        val result = TripCostAnalyticsEngine.calculate(
            trip = trip(id = 3L, purpose = "WORK", start = 100L, end = 200L),
            distanceKm = 10.0,
            fuelType = "ETANOL",
            estimatedFuelLiters = 4.0,
            idleFuelLiters = 0.5,
            idleTimeMs = 5L * 60_000L,
            fuelEntries = listOf(fuel(price = 5.70, fuelType = "GASOLINA", timestamp = 50L)),
            tollEntries = listOf(toll(tripId = 3L, amount = 7.0)),
            historicalTrips = emptyList()
        )

        assertNull(result.fuelPricePerLiter)
        assertNull(result.fuelCost)
        assertNull(result.totalCost)
        assertNull(result.costPerKm)
        assertEquals(7.0, result.tollCost, 0.001)
        assertEquals(false, result.isFuelCostComplete)
    }

    @Test
    fun efficiencyIndexIncludesDrivingSmoothnessAndReliableIdleTime() {
        val samples = listOf(
            TripTelemetrySample(1_000L, 1, speedKmh = 10.0),
            TripTelemetrySample(3_000L, 3, speedKmh = 35.0),
            TripTelemetrySample(5_000L, 5, speedKmh = 62.0),
            TripTelemetrySample(7_000L, 7, speedKmh = 65.0)
        )
        val score = TripPerformanceAnalyticsEngine.computePerformanceScore(
            movingTimeMs = 8L * 60_000L,
            stoppedTimeMs = 2L * 60_000L,
            avgEngineLoadPct = 42.0,
            engineLoadDistribution = EngineLoadDistribution(lightPct = 40.0, moderatePct = 50.0, highPct = 10.0),
            rpmDistribution = RpmBandDistribution(ecoPct = 50.0, cruisePct = 40.0, sportPct = 10.0),
            avgInstantKmL = 13.0,
            maxCoolantTempC = 88,
            avgSpeedKmh = 48.0,
            maxSpeedKmh = 65.0,
            samples = samples,
            idleTimeMs = 2L * 60_000L,
            totalDurationMs = 10L * 60_000L
        )

        val keys = score.dimensions.map { it.key }.toSet()
        kotlin.test.assertTrue("driving_smoothness" in keys)
        kotlin.test.assertTrue("idle_efficiency" in keys)
        kotlin.test.assertNotNull(score.overallScore).also { kotlin.test.assertTrue(it in 0..100) }
    }

    private fun trip(
        id: Long,
        origin: String = "Origem",
        destination: String = "Destino",
        purpose: String,
        start: Long,
        end: Long,
        startOdo: Double = 100.0,
        endOdo: Double? = 120.0,
        estimatedLiters: Double? = null
    ) = TripEntryEntity(
        id = id,
        startTimestamp = start,
        endTimestamp = end,
        origin = origin,
        destination = destination,
        startOdometer = startOdo,
        endOdometer = endOdo,
        purpose = purpose,
        estimatedTotalFuelLiters = estimatedLiters
    )

    private fun fuel(
        price: Double,
        timestamp: Long,
        fuelType: String = "GASOLINA"
    ) = FuelEntryEntity(
        timestamp = timestamp,
        odometer = 100.0,
        liters = 10.0,
        pricePerLiter = price,
        totalPrice = price * 10.0,
        fuelType = fuelType
    )

    private fun toll(tripId: Long, amount: Double) = TollEntryEntity(
        passageTimestamp = 150L,
        dateText = "01/01/2026",
        timeText = "10:00",
        concessionaire = "Concessionária",
        highway = "Rodovia",
        municipality = "Município",
        amount = amount,
        tripId = tripId
    )
    @Test
    fun rejectsNonFiniteFuelAndIdleCostProductsInsteadOfPublishingInfinity() {
        val result = TripCostAnalyticsEngine.calculate(
            trip = trip(id = 9L, purpose = "PESSOAL", start = 250L, end = 300L),
            distanceKm = 20.0,
            fuelType = "GASOLINA",
            estimatedFuelLiters = Double.MAX_VALUE,
            idleFuelLiters = Double.MAX_VALUE,
            idleTimeMs = Long.MAX_VALUE,
            fuelEntries = listOf(fuel(price = 5.70, timestamp = 100L)),
            tollEntries = emptyList(),
            historicalTrips = emptyList()
        )

        assertNull(result.fuelCost)
        assertNull(result.idleFuelCost)
        assertNull(result.totalCost)
        assertNull(result.costPerKm)
        assertEquals(false, result.isFuelCostComplete)
    }

    @Test
    fun tollCostSaturatesAtFiniteMaximumWhenAggregateWouldOverflow() {
        val result = TripCostAnalyticsEngine.calculate(
            trip = trip(id = 10L, purpose = "PESSOAL", start = 250L, end = 300L),
            distanceKm = 20.0,
            fuelType = "GASOLINA",
            estimatedFuelLiters = Double.MAX_VALUE / 5.70,
            idleFuelLiters = null,
            idleTimeMs = null,
            fuelEntries = listOf(fuel(price = 5.70, timestamp = 100L)),
            tollEntries = listOf(
                toll(tripId = 10L, amount = Double.MAX_VALUE),
                toll(tripId = 10L, amount = Double.MAX_VALUE)
            ),
            historicalTrips = emptyList()
        )

        assertEquals(Double.MAX_VALUE, result.tollCost, 0.0)
        assertNull(result.totalCost)
        assertNull(result.costPerKm)
    }

    @Test
    fun doesNotReportZeroFuelCostWhenTripFuelEstimateIsUnavailable() {
        val result = TripCostAnalyticsEngine.calculate(
            trip = trip(id = 11L, purpose = "PESSOAL", start = 250L, end = 300L),
            distanceKm = 20.0,
            fuelType = "GASOLINA",
            estimatedFuelLiters = null,
            idleFuelLiters = null,
            idleTimeMs = null,
            fuelEntries = listOf(fuel(price = 5.70, timestamp = 100L)),
            tollEntries = emptyList(),
            historicalTrips = emptyList()
        )

        assertEquals(0.0, result.fuelLiters, 0.001)
        assertNull(result.fuelCost)
        assertNull(result.totalCost)
        assertNull(result.costPerKm)
        assertEquals(false, result.isFuelCostComplete)
    }

}
