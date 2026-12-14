package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutonomySimulationEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val sampleVehicle = Vehicle(
        id = 1L,
        brand = "AUTOVEX",
        model = "GT",
        year = 2026,
        plate = "AVX-2026",
        tankCapacityLiters = 50.0,
        initialOdometer = 10000.0,
        currentOdometer = 12000.0
    )

    private fun entry(
        id: Long,
        dayOffset: Int,
        odometer: Double,
        liters: Double,
        pricePerLiter: Double,
        fuelType: String,
        isFullTank: Boolean = true,
        nowMs: Long
    ) = FuelEntryEntity(
        id = id,
        timestamp = nowMs - dayOffset * dayMs,
        odometer = odometer,
        liters = liters,
        pricePerLiter = pricePerLiter,
        totalPrice = liters * pricePerLiter,
        fuelType = fuelType,
        isFullTank = isFullTank
    )

    @Test
    fun autonomyCalculation_usesManualLitersAndDesiredDistanceWithoutGuessingTank() {
        val now = 1_750_000_000_000L
        // 5 ciclos consistentes de Gasolina a 12,0 km/L e R$ 6,00/L
        val entries = listOf(
            entry(1, 50, 10000.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(2, 40, 10480.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(3, 30, 10960.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(4, 20, 11440.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(5, 10, 11920.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(6, 2, 12400.0, 40.0, 6.0, "Gasolina Comum", true, now)
        )

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = entries,
            litersRaw = "25",
            distanceRaw = "300",
            nowMs = now
        )

        assertEquals(1, report.fuelSimulations.size)
        val sim = report.fuelSimulations.first()
        assertEquals(5, sim.validCyclesCount)
        assertEquals(AutonomyConfidenceLevel.HIGH, sim.confidence)
        assertEquals(12.0, sim.historicalAvgKmPerLiter!!, 0.001)
        assertEquals(300.0, sim.estimatedAutonomyKm!!, 0.01) // 25 L * 12 km/L
        assertEquals(25.0, sim.estimatedLitersNeeded!!, 0.01) // 300 km / 12 km/L
        assertEquals(6.0, sim.referencePricePerLiter!!, 0.001)
        assertEquals(150.0, sim.estimatedCostForDistance!!, 0.01) // 25 L * R$ 6,00
        assertFalse(sim.isHighVariation)
    }

    @Test
    fun allFilter_evaluatesGasolinaAndEtanolSeparatelyWithoutMixingAverages() {
        val now = 1_750_000_000_000L
        // Gasolina: 1 ciclo @ 14 km/L | Etanol: 1 ciclo @ 10 km/L | Transição mista entre os dois deve ser descartada
        val entries = listOf(
            entry(1, 40, 10000.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(2, 30, 10560.0, 40.0, 6.0, "Gasolina Comum", true, now), // ciclo 14 km/L Gasolina
            entry(3, 20, 10960.0, 40.0, 4.0, "Etanol", true, now),          // ciclo misto (Gasolina -> Etanol), excluído!
            entry(4, 10, 11360.0, 40.0, 4.0, "Etanol", true, now)           // ciclo 10 km/L Etanol
        )

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = entries,
            fuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
            litersRaw = "20",
            distanceRaw = "200",
            nowMs = now
        )

        assertEquals(1, report.excludedMixedCyclesCount)
        assertEquals(2, report.fuelSimulations.size)

        val gas = report.fuelSimulations.first { it.fuelName.contains("Gasolina", ignoreCase = true) }
        val eth = report.fuelSimulations.first { it.fuelName.contains("Etanol", ignoreCase = true) }

        assertEquals(1, gas.validCyclesCount)
        assertEquals(14.0, gas.historicalAvgKmPerLiter!!, 0.001)
        assertEquals(280.0, gas.estimatedAutonomyKm!!, 0.01) // 20 * 14
        assertEquals(14.285, gas.estimatedLitersNeeded!!, 0.01)

        assertEquals(1, eth.validCyclesCount)
        assertEquals(10.0, eth.historicalAvgKmPerLiter!!, 0.001)
        assertEquals(200.0, eth.estimatedAutonomyKm!!, 0.01) // 20 * 10
        assertEquals(20.0, eth.estimatedLitersNeeded!!, 0.01)
        assertEquals(80.0, eth.estimatedCostForDistance!!, 0.01) // 20 * 4.0
    }

    @Test
    fun partialAndOpenEntries_areIgnoredUntilFullTankClosure() {
        val now = 1_750_000_000_000L
        val entries = listOf(
            entry(1, 30, 10000.0, 40.0, 5.8, "Gasolina Comum", true, now),
            entry(2, 20, 10480.0, 40.0, 5.8, "Gasolina Comum", true, now), // 1 ciclo @ 12 km/L
            entry(3, 5, 10680.0, 20.0, 5.9, "Gasolina Comum", false, now)  // parcial aberto!
        )

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = entries,
            litersRaw = "10",
            distanceRaw = "120",
            nowMs = now
        )

        assertEquals(1, report.openPartialEntriesCount)
        val gas = report.fuelSimulations.first()
        assertEquals(1, gas.validCyclesCount)
        assertEquals(12.0, gas.historicalAvgKmPerLiter!!, 0.001)
        assertEquals(120.0, gas.estimatedAutonomyKm!!, 0.01)
    }

    @Test
    fun zeroCompleteCycles_returnsInsufficientDataWithNullEstimates() {
        val now = 1_750_000_000_000L
        val entries = listOf(
            entry(1, 10, 10000.0, 40.0, 5.8, "Gasolina Comum", true, now),
            entry(2, 5, 10200.0, 20.0, 5.9, "Gasolina Comum", false, now)
        )

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = entries,
            litersRaw = "20",
            distanceRaw = "200",
            nowMs = now
        )

        val gas = report.fuelSimulations.first()
        assertEquals(0, gas.validCyclesCount)
        assertEquals(AutonomyConfidenceLevel.INSUFFICIENT_DATA, gas.confidence)
        assertNull(gas.historicalAvgKmPerLiter)
        assertNull(gas.estimatedAutonomyKm)
        assertNull(gas.estimatedLitersNeeded)
        assertNull(gas.estimatedCostForDistance)
        assertNotNull(gas.unavailableReason)
    }

    @Test
    fun highDispersionManyCycles_neverGrantsHighConfidenceAndProvidesRange() {
        val now = 1_750_000_000_000L
        // 6 ciclos alternando drasticamente entre 8 km/L e 16 km/L -> CV muito alto (> 18%)
        val entries = listOf(
            entry(1, 60, 10000.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(2, 50, 10320.0, 40.0, 6.0, "Gasolina Comum", true, now), // 8 km/L
            entry(3, 40, 10960.0, 40.0, 6.0, "Gasolina Comum", true, now), // 16 km/L
            entry(4, 30, 11280.0, 40.0, 6.0, "Gasolina Comum", true, now), // 8 km/L
            entry(5, 20, 11920.0, 40.0, 6.0, "Gasolina Comum", true, now), // 16 km/L
            entry(6, 10, 12240.0, 40.0, 6.0, "Gasolina Comum", true, now), // 8 km/L
            entry(7, 2, 12880.0, 40.0, 6.0, "Gasolina Comum", true, now)   // 16 km/L
        )

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = entries,
            litersRaw = "30",
            distanceRaw = "240",
            nowMs = now
        )

        val gas = report.fuelSimulations.first()
        assertEquals(6, gas.validCyclesCount)
        assertTrue((gas.variationCoefficientPercent ?: 0.0) >= AutonomySimulationEngine.MODERATE_CONFIDENCE_MAX_CV_PERCENT)
        assertEquals(AutonomyConfidenceLevel.LOW, gas.confidence)
        assertTrue(gas.isHighVariation)
        assertNotNull(gas.estimatedRangeMinKm)
        assertNotNull(gas.estimatedRangeMaxKm)
        assertTrue(gas.estimatedRangeMinKm!! < gas.estimatedAutonomyKm!!)
        assertTrue(gas.estimatedRangeMaxKm!! > gas.estimatedAutonomyKm!!)
        assertNotNull(gas.estimatedLitersMin)
        assertNotNull(gas.estimatedLitersMax)
    }

    @Test
    fun missingPriceInPeriod_leavesCostAndPriceNullInsteadOfInventing() {
        val now = 1_750_000_000_000L
        val entries = listOf(
            entry(1, 20, 10000.0, 40.0, 0.0, "Etanol", true, now),
            entry(2, 10, 10400.0, 40.0, 0.0, "Etanol", true, now),
            entry(3, 2, 10800.0, 40.0, 0.0, "Etanol", true, now)
        )

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = entries,
            litersRaw = "20",
            distanceRaw = "200",
            nowMs = now
        )

        val eth = report.fuelSimulations.first()
        assertEquals(20.0, eth.estimatedLitersNeeded!!, 0.01)
        assertNull(eth.referencePricePerLiter)
        assertNull(eth.estimatedCostForDistance)
        assertEquals(0, eth.priceSampleCount)
    }

    @Test
    fun inputValidation_rejectsZeroNegativeNonNumericAndOverLimit() {
        val zeroRes = AutonomySimulationEngine.validateInputs("0", "-10")
        assertNull(zeroRes.litersValue)
        assertNotNull(zeroRes.litersError)
        assertNull(zeroRes.distanceValue)
        assertNotNull(zeroRes.distanceError)

        val textRes = AutonomySimulationEngine.validateInputs("abc", "50000")
        assertNull(textRes.litersValue)
        assertNotNull(textRes.litersError)
        assertNull(textRes.distanceValue)
        assertNotNull(textRes.distanceError)

        val emptyRes = AutonomySimulationEngine.validateInputs("", "")
        assertNull(emptyRes.litersValue)
        assertNull(emptyRes.litersError)
        assertNull(emptyRes.distanceValue)
        assertNull(emptyRes.distanceError)
    }

    @Test
    fun autonomyReferencePriceAndFuelOptions_ignoreSoftDeletedRefuels() {
        val now = 1_750_000_000_000L
        val activeEntries = listOf(
            entry(1, 20, 10000.0, 40.0, 6.0, "Gasolina Comum", true, now),
            entry(2, 10, 10480.0, 40.0, 6.0, "Gasolina Comum", true, now)
        )
        val deletedExpensiveGas = entry(
            3, 1, 10960.0, 40.0, 99.0, "Gasolina Comum", true, now
        ).copy(deletedAt = now - 1L)
        val deletedDiesel = entry(
            4, 1, 10960.0, 40.0, 20.0, "Diesel S10", true, now
        ).copy(deletedAt = now - 1L)

        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = activeEntries + deletedExpensiveGas + deletedDiesel,
            litersRaw = "20",
            distanceRaw = "200",
            nowMs = now
        )

        assertEquals(listOf("Gasolina Comum"), report.availableFuels)
        assertEquals(1, report.fuelSimulations.size)
        val gas = report.fuelSimulations.single()
        assertEquals(6.0, gas.referencePricePerLiter!!, 0.001)
        assertEquals(2, gas.priceSampleCount)
        assertEquals(100.0, gas.estimatedCostForDistance!!, 0.01)
    }

    @Test
    fun autonomyReferencePrice_ignoresOverflowedPriceSamples() {
        val now = 1_750_000_000_000L
        val validStart = entry(1, 20, 10000.0, 40.0, 6.0, "Gasolina Comum", true, now)
        val validEnd = entry(2, 10, 10480.0, 40.0, 6.0, "Gasolina Comum", true, now)
        val overflowedPrice = entry(
            3, 1, 10960.0, 2.0, Double.MAX_VALUE, "Gasolina Comum", true, now
        )
        val report = AutonomySimulationEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = listOf(validStart, validEnd, overflowedPrice),
            litersRaw = "10",
            distanceRaw = "100",
            nowMs = now
        )
        val simulation = report.fuelSimulations.single()
        assertEquals(6.0, simulation.referencePricePerLiter!!, 0.001)
        assertEquals(2, simulation.priceSampleCount)
        assertTrue(simulation.estimatedCostForDistance!!.isFinite())
    }

}
