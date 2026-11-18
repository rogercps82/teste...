package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartOpeningEstimatorTest {

    private fun testVehicle(currentOdometer: Double = 85_000.0): Vehicle = Vehicle(
        id = 1L,
        brand = "Fiat",
        model = "Pulse",
        year = 2024,
        plate = "ABC1D23",
        fuelType = "Flex",
        tankCapacityLiters = 47.0,
        initialOdometer = 80_000.0,
        currentOdometer = currentOdometer
    )

    private fun entry(
        id: Long,
        odometer: Double,
        liters: Double,
        fuelType: String,
        isFullTank: Boolean,
        timestamp: Long = 1_700_000_000_000L + id * 86_400_000L,
        pricePerLiter: Double = 4.0
    ): FuelEntryEntity = FuelEntryEntity(
        id = id,
        vehicleId = 1L,
        timestamp = timestamp,
        odometer = odometer,
        liters = liters,
        pricePerLiter = pricePerLiter,
        totalPrice = liters * pricePerLiter,
        fuelType = fuelType,
        gasStation = "Posto Teste",
        isFullTank = isFullTank
    )

    private fun buildThreePureEthanolCyclesPlusActive(
        activePartialLiters: Double = 20.0
    ): List<FuelEntryEntity> {
        // 3 ciclos fechados de Etanol a exatos 8.0 km/L:
        // Ciclo 1: 80.000 -> 80.320 (40 L) => 8 km/L
        // Ciclo 2: 80.320 -> 80.640 (40 L) => 8 km/L
        // Ciclo 3: 80.640 -> 80.960 (40 L) => 8 km/L (este full tank abre o ciclo ativo!)
        // Ciclo ativo: iniciado em 80.960 + abastecimento parcial de 20 L em 84.800
        return listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L),
            entry(id = 3, odometer = 80_640.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_200_000_000L),
            entry(id = 4, odometer = 80_960.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_300_000_000L),
            entry(id = 5, odometer = 84_800.0, liters = activePartialLiters, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_400_000_000L)
        )
    }

    @Test
    fun activeCycle_computesExactFinalOdometerFormula_fromFuelHistoricalAverage() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        val entries = buildThreePureEthanolCyclesPlusActive(activePartialLiters = 20.0)

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertEquals(OpeningCycleStatus.ACTIVE, result.cycleStatus)
        assertEquals(SmartOpeningTelemetry.STATUS_MEASURING, result.statusLabel)
        assertEquals("Etanol", result.activeFuelType)
        assertEquals(OpeningFuelVisualTheme.ETANOL, result.visualTheme)
        assertEquals(1_700_300_000_000L, result.cycleStartDateMs)
        assertEquals(80_960.0, result.cycleStartOdometerKm ?: 0.0, 0.001)
        assertEquals(20.0, result.accumulatedLiters ?: 0.0, 0.001)
        assertEquals(85_000.0, result.currentOdometerKm ?: 0.0, 0.001)

        val estimate = result.estimateState as OpeningEstimateState.Available
        assertEquals(8.0, estimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(3, estimate.pureCyclesCount)
        assertEquals(160.0, estimate.estimatedRemainingDistanceKm, 0.0001)
        assertEquals(85_160.0, estimate.estimatedFinalOdometerKm, 0.0001)
        assertEquals(SmartOpeningTelemetry.DISCLAIMER_TEXT, result.disclaimer)
    }

    @Test
    fun accumulatedLiters_usesOnlyActiveCyclePartials_neverPriorCyclesOrTankCapacity() {
        val vehicle = testVehicle(currentOdometer = 85_000.0).copy(tankCapacityLiters = 60.0)
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 35.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 2, odometer = 80_200.0, liters = 15.0, fuelType = "Gasolina Comum", isFullTank = false),
            entry(id = 3, odometer = 80_450.0, liters = 30.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 4, odometer = 80_900.0, liters = 45.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 5, odometer = 81_350.0, liters = 45.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Ciclo ativo aberto no id 5 (45L encerraram o ciclo 3!). Apenas parciais 6 e 7 contam: 12.5 + 7.5 = 20.0 L
            entry(id = 6, odometer = 81_500.0, liters = 12.5, fuelType = "Gasolina Comum", isFullTank = false),
            entry(id = 7, odometer = 81_650.0, liters = 7.5, fuelType = "Gasolina Comum", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertEquals(20.0, result.accumulatedLiters ?: 0.0, 0.0001)
        assertEquals(2, result.partialFillsCount)
        assertEquals(OpeningFuelVisualTheme.GASOLINA, result.visualTheme)
    }

    @Test
    fun differentFuelsNeverMix_ethanolCycleIgnoresGasolineHistory() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        // 3 ciclos completos de Gasolina Comum, mas ciclo ativo atual é de Etanol (0 ciclos de Etanol)
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 2, odometer = 80_480.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 3, odometer = 80_960.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 4, odometer = 81_440.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Abastecimento de Etanol tanque cheio inicia ciclo ativo de Etanol (e fecha o anterior como misto!)
            entry(id = 5, odometer = 81_800.0, liters = 35.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 6, odometer = 81_950.0, liters = 20.0, fuelType = "Etanol", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertEquals("Etanol", result.activeFuelType)
        assertEquals(OpeningFuelVisualTheme.ETANOL, result.visualTheme)
        assertTrue(result.estimateState is OpeningEstimateState.Unavailable)
        val unavailable = result.estimateState as OpeningEstimateState.Unavailable
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
            unavailable.message
        )
    }

    @Test
    fun mixedAndIncompleteCycles_areExcludedFromHistoricalAverage() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        // Ciclo 1: puro Etanol (80.000 -> 80.320, 40L)
        // Ciclo 2: MISTO (start Etanol, parcial Gasolina, end Etanol) -> deve ser excluído!
        // Ciclo 3: puro Etanol (80.640 -> 80.960, 40L)
        // Ciclo ativo: puro Etanol (apenas 2 ciclos puros de Etanol, abaixo do mínimo 3!)
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 3, odometer = 80_450.0, liters = 10.0, fuelType = "Gasolina Comum", isFullTank = false),
            entry(id = 4, odometer = 80_640.0, liters = 30.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 5, odometer = 80_960.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 6, odometer = 81_100.0, liters = 18.0, fuelType = "Etanol", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)
        // Ciclo 1 (1->2) é puro; ciclo 2 (2->4 com parcial 3 gasolina) é misto; ciclo 3 (4->5) é puro => apenas 2 puros (<3)
        assertTrue(result.estimateState is OpeningEstimateState.Unavailable)
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
            (result.estimateState as OpeningEstimateState.Unavailable).message
        )
    }

    @Test
    fun insufficientHistory_displaysExactUnavailableMessage() {
        val vehicle = testVehicle(currentOdometer = 82_000.0)
        // Apenas 2 ciclos fechados de Diesel S10 (< 3) + ciclo ativo com parcial
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 50.0, fuelType = "Diesel S10", isFullTank = true),
            entry(id = 2, odometer = 80_600.0, liters = 50.0, fuelType = "Diesel S10", isFullTank = true),
            entry(id = 3, odometer = 81_200.0, liters = 50.0, fuelType = "Diesel S10", isFullTank = true),
            entry(id = 4, odometer = 81_400.0, liters = 25.0, fuelType = "Diesel S10", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)
        assertEquals(OpeningFuelVisualTheme.DIESEL, result.visualTheme)
        val unavailable = result.estimateState as OpeningEstimateState.Unavailable
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
            unavailable.message
        )
    }

    @Test
    fun noActiveCycle_showsNeutralStateWithoutFallbackToLastFuelEntry() {
        val vehicle = testVehicle(currentOdometer = 81_000.0)
        // Apenas abastecimentos parciais sem nenhum Tanque Cheio -> sem medição ativa
        val entries = listOf(
            entry(id = 1, odometer = 80_200.0, liters = 20.0, fuelType = "Etanol", isFullTank = false),
            entry(id = 2, odometer = 80_500.0, liters = 20.0, fuelType = "Gasolina Comum", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertFalse(result.isMeasurementActive)
        assertEquals(OpeningCycleStatus.NO_ACTIVE_CYCLE, result.cycleStatus)
        assertEquals(SmartOpeningTelemetry.STATUS_NO_ACTIVE_MEASUREMENT, result.statusLabel)
        assertNull(result.activeFuelType)
        assertNull(result.cycleStartDateMs)
        assertNull(result.accumulatedLiters)
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, result.visualTheme)
        assertTrue(result.estimateState is OpeningEstimateState.Unavailable)
    }

    @Test
    fun emptyFuelHistory_showsNeutralEmptyState() {
        val vehicle = testVehicle(currentOdometer = 50_000.0)
        val result = SmartOpeningEstimator.evaluate(vehicle, emptyList())

        assertFalse(result.isMeasurementActive)
        assertEquals(OpeningCycleStatus.EMPTY_HISTORY, result.cycleStatus)
        assertEquals(SmartOpeningTelemetry.STATUS_NO_ACTIVE_MEASUREMENT, result.statusLabel)
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, result.visualTheme)
        assertNull(result.activeFuelType)
        assertEquals(50_000.0, result.currentOdometerKm ?: 0.0, 0.001)
        assertTrue(result.estimateState is OpeningEstimateState.Unavailable)
    }

    @Test
    fun invalidAndInconsistentInputs_blockMisleadingForecast() {
        val entriesZeroLiters = buildThreePureEthanolCyclesPlusActive(activePartialLiters = 0.0)
        val zeroLitersResult = SmartOpeningEstimator.evaluate(testVehicle(85_000.0), entriesZeroLiters)
        assertTrue(zeroLitersResult.estimateState is OpeningEstimateState.Unavailable)

        val entriesValid = buildThreePureEthanolCyclesPlusActive(activePartialLiters = 20.0)
        // Odômetro menor que início do ciclo (80.960)
        val inconsistentOdometerResult = SmartOpeningEstimator.evaluate(testVehicle(80_500.0), entriesValid)
        assertTrue(inconsistentOdometerResult.estimateState is OpeningEstimateState.Unavailable)

        // Odômetro NaN
        val nanOdometerResult = SmartOpeningEstimator.evaluate(testVehicle(Double.NaN), entriesValid)
        assertTrue(nanOdometerResult.estimateState is OpeningEstimateState.Unavailable)
    }

    @Test
    fun activeMixedFuelCycle_fallsBackToNeutralVisualAndSuspendsForecast() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 3, odometer = 80_640.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 4, odometer = 80_960.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            // Parcial de Gasolina dentro do ciclo aberto de Etanol
            entry(id = 5, odometer = 81_200.0, liters = 15.0, fuelType = "Gasolina Comum", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)
        assertTrue(result.isMeasurementActive)
        assertTrue(result.isMixedFuelCycle)
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, result.visualTheme)
        assertTrue(result.estimateState is OpeningEstimateState.Unavailable)
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_MIXED_FUEL,
            (result.estimateState as OpeningEstimateState.Unavailable).message
        )
    }

    @Test
    fun fuelVisualThemeMapping_handlesAllSupportedAndUnsupportedFuels() {
        assertEquals(OpeningFuelVisualTheme.ETANOL, SmartOpeningEstimator.resolveVisualTheme("Etanol"))
        assertEquals(OpeningFuelVisualTheme.GASOLINA, SmartOpeningEstimator.resolveVisualTheme("Gasolina Comum"))
        assertEquals(OpeningFuelVisualTheme.GASOLINA, SmartOpeningEstimator.resolveVisualTheme("Gasolina Aditivada"))
        assertEquals(OpeningFuelVisualTheme.DIESEL, SmartOpeningEstimator.resolveVisualTheme("Diesel S10"))
        assertEquals(OpeningFuelVisualTheme.DIESEL, SmartOpeningEstimator.resolveVisualTheme("Diesel S500"))
        assertEquals(OpeningFuelVisualTheme.GNV, SmartOpeningEstimator.resolveVisualTheme("GNV"))
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, SmartOpeningEstimator.resolveVisualTheme("Outros"))
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, SmartOpeningEstimator.resolveVisualTheme("Misto (Etanol + Gasolina Comum)"))
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, SmartOpeningEstimator.resolveVisualTheme(null))
    }

    @Test
    fun evaluatorIsStrictlyReadOnly_doesNotMutateEntriesOrVehicle() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        val entries = buildThreePureEthanolCyclesPlusActive(activePartialLiters = 20.0)
        val snapshotBefore = entries.toList()

        SmartOpeningEstimator.evaluate(vehicle, entries)

        assertEquals(85_000.0, vehicle.currentOdometer, 0.0)
        assertEquals(snapshotBefore, entries)
    }
}
