package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    private fun buildFourPureEthanolCyclesPlusActive(
        activePartialLiters: Double = 20.0
    ): List<FuelEntryEntity> {
        // 4 ciclos fechados de Etanol a exatos 8.0 km/L:
        // Ciclo 1: 80.000 -> 80.320 (40 L) => 8 km/L
        // Ciclo 2: 80.320 -> 80.640 (40 L) => 8 km/L
        // Ciclo 3: 80.640 -> 80.960 (40 L) => 8 km/L
        // Ciclo 4: 80.960 -> 81.280 (40 L) => 8 km/L (este full tank abre o ciclo ativo #5!)
        // Ciclo ativo em andamento: iniciado em 81.280 + abastecimento parcial de 20 L em 84.800
        return listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L),
            entry(id = 3, odometer = 80_640.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_200_000_000L),
            entry(id = 4, odometer = 80_960.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_300_000_000L),
            entry(id = 5, odometer = 81_280.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_400_000_000L),
            entry(id = 6, odometer = 84_800.0, liters = activePartialLiters, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_500_000_000L)
        )
    }

    @Test
    fun scenario1_fourCompleteValidHistoricalCyclesOfSameFuel_computesExactFinalOdometer() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        val entries = buildFourPureEthanolCyclesPlusActive(activePartialLiters = 20.0)

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertEquals(OpeningCycleStatus.ACTIVE, result.cycleStatus)
        assertEquals(SmartOpeningTelemetry.STATUS_MEASURING, result.statusLabel)
        assertEquals("Etanol", result.activeFuelType)
        assertEquals(OpeningFuelVisualTheme.ETANOL, result.visualTheme)
        assertEquals(1_700_400_000_000L, result.cycleStartDateMs)
        assertEquals(81_280.0, result.cycleStartOdometerKm ?: 0.0, 0.001)
        assertEquals(20.0, result.accumulatedLiters ?: 0.0, 0.001)
        assertEquals(85_000.0, result.currentOdometerKm ?: 0.0, 0.001)

        val estimate = result.estimateState as OpeningEstimateState.Available
        assertEquals(8.0, estimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(4, estimate.pureCyclesCount)
        assertEquals(20.0, estimate.accumulatedLiters, 0.0001)
        assertEquals(85_000.0, estimate.currentOdometerKm, 0.0001)
        assertEquals(160.0, estimate.estimatedRemainingDistanceKm, 0.0001)
        assertEquals(85_160.0, estimate.estimatedFinalOdometerKm, 0.0001)
        assertEquals(SmartOpeningTelemetry.DISCLAIMER_TEXT, result.disclaimer)

        // Diagnóstico técnico completo
        assertEquals(6, result.diagnostic.totalEntriesFound)
        assertEquals(5, result.diagnostic.totalCyclesFound)
        assertEquals(4, result.diagnostic.completedCyclesCount)
        assertEquals(4, result.diagnostic.validMatchingCyclesCount)
        assertEquals(0, result.diagnostic.discardedCyclesCount)
        assertEquals(OpeningFuelCategory.ETANOL, result.diagnostic.activeCycleFuelCategory)
        assertEquals(8.0, result.diagnostic.historicalAvgKmPerLiter ?: 0.0, 0.0001)
        assertNull(result.diagnostic.failureReason)
    }

    @Test
    fun scenario1b_fourGasolineCyclesAcrossComumAndAditivadaSubtypes_areRecognizedAsSameFuel() {
        val vehicle = testVehicle(currentOdometer = 90_000.0)
        // 4 ciclos completos de Gasolina (alternando Comum e Aditivada) a 12.0 km/L + ciclo ativo em andamento
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 2, odometer = 80_480.0, liters = 40.0, fuelType = "Gasolina Aditivada", isFullTank = true),
            entry(id = 3, odometer = 80_960.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 4, odometer = 81_440.0, liters = 40.0, fuelType = "Gasolina Aditivada", isFullTank = true),
            entry(id = 5, odometer = 81_920.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 6, odometer = 89_800.0, liters = 15.0, fuelType = "Gasolina Aditivada", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertFalse(result.isMixedFuelCycle)
        assertEquals(OpeningFuelVisualTheme.GASOLINA, result.visualTheme)
        val estimate = result.estimateState as OpeningEstimateState.Available
        assertEquals(4, estimate.pureCyclesCount)
        assertEquals(12.0, estimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(180.0, estimate.estimatedRemainingDistanceKm, 0.0001)
        assertEquals(90_180.0, estimate.estimatedFinalOdometerKm, 0.0001)
        assertEquals(0, result.diagnostic.discardedCyclesCount)
    }

    @Test
    fun scenario2_currentCycleInProgressWithSingleHistoricalCycle_calculatesWithoutRequiringFinalization() {
        val vehicle = testVehicle(currentOdometer = 82_000.0)
        // Apenas 1 ciclo histórico completo de Diesel S10 (12.0 km/L) + ciclo atual EM ANDAMENTO com 25 L parciais
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 50.0, fuelType = "Diesel S10", isFullTank = true),
            entry(id = 2, odometer = 80_600.0, liters = 50.0, fuelType = "Diesel S10", isFullTank = true),
            entry(id = 3, odometer = 81_800.0, liters = 25.0, fuelType = "Diesel S10", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertEquals(OpeningFuelVisualTheme.DIESEL, result.visualTheme)
        val estimate = result.estimateState as OpeningEstimateState.Available
        assertEquals(1, estimate.pureCyclesCount)
        assertEquals(12.0, estimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(300.0, estimate.estimatedRemainingDistanceKm, 0.0001)
        assertEquals(82_300.0, estimate.estimatedFinalOdometerKm, 0.0001)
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
    fun scenario3_differentFuelsNeverMix_usesOnlyMatchingFuelHistory() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        // 3 ciclos completos de Gasolina Comum (12 km/L), 1 ciclo misto na troca, e 2 ciclos completos de Etanol (8 km/L)
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 2, odometer = 80_480.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 3, odometer = 80_960.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 4, odometer = 81_440.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Transição para Etanol (ciclo 4->5 é misto Gasolina+Etanol e deve ser descartado!)
            entry(id = 5, odometer = 81_800.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            // 2 ciclos puros de Etanol a exatos 8.0 km/L
            entry(id = 6, odometer = 82_120.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 7, odometer = 82_440.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            // Ciclo atual ativo de Etanol com 20 L acumulados
            entry(id = 8, odometer = 84_800.0, liters = 20.0, fuelType = "Etanol", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertEquals("Etanol", result.activeFuelType)
        assertEquals(OpeningFuelVisualTheme.ETANOL, result.visualTheme)

        val estimate = result.estimateState as OpeningEstimateState.Available
        assertEquals(2, estimate.pureCyclesCount)
        assertEquals(8.0, estimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(85_160.0, estimate.estimatedFinalOdometerKm, 0.0001)
        assertEquals(4, result.diagnostic.discardedCyclesCount)
    }

    @Test
    fun scenario3b_ethanolActiveWithOnlyGasolineHistory_returnsInsufficientHistory() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        // 3 ciclos completos de Gasolina Comum, mas ciclo ativo atual é de Etanol (0 ciclos de Etanol)
        val entries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 2, odometer = 80_480.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 3, odometer = 80_960.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 4, odometer = 81_440.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 5, odometer = 81_800.0, liters = 35.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 6, odometer = 81_950.0, liters = 20.0, fuelType = "Etanol", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        assertTrue(result.isMeasurementActive)
        assertEquals("Etanol", result.activeFuelType)
        assertEquals(OpeningFuelVisualTheme.ETANOL, result.visualTheme)
        val unavailable = result.estimateState as OpeningEstimateState.Unavailable
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
            unavailable.message
        )
        assertEquals(OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY, unavailable.reason)
        assertEquals(0, result.diagnostic.validMatchingCyclesCount)
    }

    @Test
    fun scenario4_mixedAndIncompleteCycles_areDiscardedAndOnlyValidPureCyclesUsed() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        // Entrada pré-referência incompleta (id 0) -> ignorada pelo ciclo
        // Ciclo 1: puro Etanol (80.000 -> 80.320, 40L => 8 km/L) -> VÁLIDO
        // Ciclo 2: MISTO (start Etanol, parcial Gasolina, end Etanol => 15 km/L) -> DESCARTADO!
        // Ciclo 3: puro Etanol (80.920 -> 81.240, 40L => 8 km/L) -> VÁLIDO
        // Ciclo ativo: puro Etanol com 20 L parciais
        val entries = listOf(
            entry(id = 0, odometer = 79_800.0, liters = 15.0, fuelType = "Etanol", isFullTank = false),
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 3, odometer = 80_500.0, liters = 10.0, fuelType = "Gasolina Comum", isFullTank = false),
            entry(id = 4, odometer = 80_920.0, liters = 30.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 5, odometer = 81_240.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 6, odometer = 84_800.0, liters = 20.0, fuelType = "Etanol", isFullTank = false)
        )

        val result = SmartOpeningEstimator.evaluate(vehicle, entries)

        val estimate = result.estimateState as OpeningEstimateState.Available
        assertEquals(2, estimate.pureCyclesCount)
        // Média deve ser exatamente 8.0 km/L (se o ciclo misto de 15 km/L tivesse entrado, daria ~10.33 km/L!)
        assertEquals(8.0, estimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(85_160.0, estimate.estimatedFinalOdometerKm, 0.0001)

        assertEquals(1, result.diagnostic.discardedCyclesCount)
        assertEquals("MIXED_OR_UNKNOWN_FUEL_IN_CYCLE", result.diagnostic.discardedCycles.first().reason)
    }

    @Test
    fun scenario5_emptyFuelHistory_displaysExactInsufficientHistoryMessage() {
        val vehicle = testVehicle(currentOdometer = 50_000.0)
        val result = SmartOpeningEstimator.evaluate(vehicle, emptyList())

        assertFalse(result.isMeasurementActive)
        assertEquals(OpeningCycleStatus.EMPTY_HISTORY, result.cycleStatus)
        assertEquals(SmartOpeningTelemetry.STATUS_NO_ACTIVE_MEASUREMENT, result.statusLabel)
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, result.visualTheme)
        assertNull(result.activeFuelType)
        assertEquals(50_000.0, result.currentOdometerKm ?: 0.0, 0.001)

        val unavailable = result.estimateState as OpeningEstimateState.Unavailable
        assertEquals(
            "Histórico insuficiente para estimar a quilometragem final.",
            unavailable.message
        )
        assertEquals(OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY, unavailable.reason)
        assertEquals("EMPTY_FUEL_HISTORY", result.diagnostic.failureReason)
    }

    @Test
    fun noActiveCycle_showsNeutralStateAndWaitingCurrentCycleMessage() {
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
        val unavailable = result.estimateState as OpeningEstimateState.Unavailable
        assertEquals("Aguardando dados do ciclo atual.", unavailable.message)
        assertEquals(OpeningEstimateUnavailableReason.WAITING_CURRENT_CYCLE_DATA, unavailable.reason)
    }

    @Test
    fun scenario6_missingOrInvalidCurrentOdometer_blocksCalculation() {
        val entriesValid = buildFourPureEthanolCyclesPlusActive(activePartialLiters = 20.0)

        // Veículo ausente (null)
        val nullVehicleResult = SmartOpeningEstimator.evaluate(null, entriesValid)
        assertTrue(nullVehicleResult.estimateState is OpeningEstimateState.Unavailable)
        assertEquals("INVALID_OR_MISSING_CURRENT_ODOMETER", nullVehicleResult.diagnostic.failureReason)

        // Odômetro zero
        val zeroOdoResult = SmartOpeningEstimator.evaluate(testVehicle(0.0), entriesValid)
        assertTrue(zeroOdoResult.estimateState is OpeningEstimateState.Unavailable)

        // Odômetro negativo
        val negativeOdoResult = SmartOpeningEstimator.evaluate(testVehicle(-100.0), entriesValid)
        assertTrue(negativeOdoResult.estimateState is OpeningEstimateState.Unavailable)

        // Odômetro menor que início do ciclo (81.280)
        val inconsistentOdometerResult = SmartOpeningEstimator.evaluate(testVehicle(80_500.0), entriesValid)
        assertTrue(inconsistentOdometerResult.estimateState is OpeningEstimateState.Unavailable)
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE,
            (inconsistentOdometerResult.estimateState as OpeningEstimateState.Unavailable).message
        )

        // Odômetro NaN
        val nanOdometerResult = SmartOpeningEstimator.evaluate(testVehicle(Double.NaN), entriesValid)
        assertTrue(nanOdometerResult.estimateState is OpeningEstimateState.Unavailable)

        // Zero litros acumulados no ciclo atual -> Estado C (Aguardando dados do ciclo atual)
        val entriesZeroLiters = buildFourPureEthanolCyclesPlusActive(activePartialLiters = 0.0)
        val zeroLitersResult = SmartOpeningEstimator.evaluate(testVehicle(85_000.0), entriesZeroLiters)
        val zeroLitersState = zeroLitersResult.estimateState as OpeningEstimateState.Unavailable
        assertEquals("Aguardando dados do ciclo atual.", zeroLitersState.message)
        assertEquals("NO_ACCUMULATED_LITERS_IN_CURRENT_CYCLE", zeroLitersResult.diagnostic.failureReason)
    }

    @Test
    fun scenario7_addingMoreLitersInActiveCycle_recalculatesProjectionAccurately() {
        val vehicle = testVehicle(currentOdometer = 85_000.0)
        val initialEntries = buildFourPureEthanolCyclesPlusActive(activePartialLiters = 20.0)
        val initialResult = SmartOpeningEstimator.evaluate(vehicle, initialEntries)
        val initialEstimate = initialResult.estimateState as OpeningEstimateState.Available
        assertEquals(85_160.0, initialEstimate.estimatedFinalOdometerKm, 0.0001)

        val updatedEntries = initialEntries + entry(
            id = 7,
            odometer = 84_950.0,
            liters = 10.0,
            fuelType = "Etanol",
            isFullTank = false,
            timestamp = 1_700_550_000_000L
        )
        val updatedResult = SmartOpeningEstimator.evaluate(vehicle, updatedEntries)
        val updatedEstimate = updatedResult.estimateState as OpeningEstimateState.Available
        assertEquals(30.0, updatedEstimate.accumulatedLiters, 0.0001)
        assertEquals(240.0, updatedEstimate.estimatedRemainingDistanceKm, 0.0001)
        assertEquals(85_240.0, updatedEstimate.estimatedFinalOdometerKm, 0.0001)
    }

    @Test
    fun scenario8_finalizingNewCycle_recalculatesHistoricalAverage() {
        val baseEntries = buildFourPureEthanolCyclesPlusActive(activePartialLiters = 20.0)
        // Antes: 4 ciclos de 320 km / 40 L = 1280 km / 160 L = 8.0 km/L
        val before = SmartOpeningEstimator.evaluate(testVehicle(85_000.0), baseEntries)
        assertEquals(8.0, (before.estimateState as OpeningEstimateState.Available).historicalAvgKmPerLiter, 0.0001)

        // Finaliza o ciclo 5 em 81.680 km (distância 400 km, total 20L parcial + 20L full = 40L => 10 km/L!)
        // e inicia o ciclo 6 com parcial de 20 L em 82.000 km
        val afterFinalizingEntries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L),
            entry(id = 3, odometer = 80_640.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_200_000_000L),
            entry(id = 4, odometer = 80_960.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_300_000_000L),
            entry(id = 5, odometer = 81_280.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_400_000_000L),
            entry(id = 6, odometer = 81_480.0, liters = 20.0, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_500_000_000L),
            entry(id = 7, odometer = 81_680.0, liters = 20.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_600_000_000L),
            entry(id = 8, odometer = 81_900.0, liters = 20.0, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_700_000_000L)
        )

        // Novo histórico: 5 ciclos = (1280 + 400) / (160 + 40) = 1680 / 200 = 8.4 km/L
        // Projeção: 82.000 + (20 * 8.4) = 82.168 km
        val after = SmartOpeningEstimator.evaluate(testVehicle(82_000.0), afterFinalizingEntries)
        val afterEstimate = after.estimateState as OpeningEstimateState.Available
        assertEquals(5, afterEstimate.pureCyclesCount)
        assertEquals(8.4, afterEstimate.historicalAvgKmPerLiter, 0.0001)
        assertEquals(168.0, afterEstimate.estimatedRemainingDistanceKm, 0.0001)
        assertEquals(82_168.0, afterEstimate.estimatedFinalOdometerKm, 0.0001)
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
        val unavailable = result.estimateState as OpeningEstimateState.Unavailable
        assertEquals(
            SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_MIXED_FUEL,
            unavailable.message
        )
        assertEquals(OpeningEstimateUnavailableReason.MIXED_FUEL_CURRENT_CYCLE, unavailable.reason)
        assertNotNull(result.diagnostic.failureReason)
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
        val entries = buildFourPureEthanolCyclesPlusActive(activePartialLiters = 20.0)
        val snapshotBefore = entries.toList()

        SmartOpeningEstimator.evaluate(vehicle, entries)

        assertEquals(85_000.0, vehicle.currentOdometer, 0.0)
        assertEquals(snapshotBefore, entries)
    }

    @Test
    fun efficiencyGaugeState_returnsInsufficientDataOnEmptyOrMixedOrSwitchedFuelWithoutHistory() {
        val emptyResult = SmartOpeningEstimator.evaluate(testVehicle(80_000.0), emptyList())
        assertTrue(emptyResult.efficiencyGaugeState is OpeningEfficiencyGaugeState.InsufficientData)

        // Apenas tanque cheio inicial sem ciclo completo
        val singleFullTank = SmartOpeningEstimator.evaluate(
            testVehicle(80_100.0),
            listOf(entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true))
        )
        val insufficientSingle = singleFullTank.efficiencyGaugeState as OpeningEfficiencyGaugeState.InsufficientData
        assertEquals("Gasolina Comum", insufficientSingle.fuelName)

        // Trocou para Etanol tendo apenas histórico de Gasolina -> nunca mistura combustíveis
        val switchedEntries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 2, odometer = 80_480.0, liters = 40.0, fuelType = "Gasolina Comum", isFullTank = true),
            entry(id = 3, odometer = 80_900.0, liters = 35.0, fuelType = "Etanol", isFullTank = true)
        )
        val switchedResult = SmartOpeningEstimator.evaluate(testVehicle(80_950.0), switchedEntries)
        val insufficientSwitched = switchedResult.efficiencyGaugeState as OpeningEfficiencyGaugeState.InsufficientData
        assertEquals("Etanol", insufficientSwitched.fuelName)

        // Ciclo atual misto -> suspende leitura em km/L
        val mixedActive = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true),
            entry(id = 3, odometer = 80_500.0, liters = 15.0, fuelType = "Gasolina Comum", isFullTank = false)
        )
        val mixedResult = SmartOpeningEstimator.evaluate(testVehicle(80_600.0), mixedActive)
        assertTrue(mixedResult.efficiencyGaugeState is OpeningEfficiencyGaugeState.InsufficientData)
    }

    @Test
    fun efficiencyGaugeState_distinguishesValidClosedCycleFromOngoingCycleAndReactsOnNewFullTank() {
        // Ciclo 1 concluído exatamente em 80.320 km (8,0 km/L), odômetro ainda igual ao fechamento -> ValidMeasurement
        val justClosedEntries = listOf(
            entry(id = 1, odometer = 80_000.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
            entry(id = 2, odometer = 80_320.0, liters = 40.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L)
        )
        val validResult = SmartOpeningEstimator.evaluate(testVehicle(80_320.0), justClosedEntries)
        val validGauge = validResult.efficiencyGaugeState as OpeningEfficiencyGaugeState.ValidMeasurement
        assertEquals(8.0, validGauge.kmPerLiter, 0.0001)
        assertEquals(1, validGauge.cycleNumber)
        assertEquals("Etanol", validGauge.fuelName)
        assertEquals(20.0, validGauge.scaleMaxKmL, 0.0001)

        // Usuário rodou além de 80.320 ou inseriu parcial no ciclo 2 -> OngoingMeasurement referenciando Ciclo #1
        val ongoingEntries = justClosedEntries + entry(
            id = 3,
            odometer = 80_500.0,
            liters = 15.0,
            fuelType = "Etanol",
            isFullTank = false,
            timestamp = 1_700_200_000_000L
        )
        val ongoingResult = SmartOpeningEstimator.evaluate(testVehicle(80_550.0), ongoingEntries)
        val ongoingGauge = ongoingResult.efficiencyGaugeState as OpeningEfficiencyGaugeState.OngoingMeasurement
        assertEquals(8.0, ongoingGauge.lastCycleKmPerLiter, 0.0001)
        assertEquals(1, ongoingGauge.referenceCycleNumber)
        assertEquals("Etanol", ongoingGauge.fuelName)

        // Fecha ciclo 2 com tanque cheio em 80.720 km (distância 400 km / (15 + 25 = 40 L) = 10,0 km/L!)
        val newlyClosedEntries = ongoingEntries + entry(
            id = 4,
            odometer = 80_720.0,
            liters = 25.0,
            fuelType = "Etanol",
            isFullTank = true,
            timestamp = 1_700_300_000_000L
        )
        val updatedValidResult = SmartOpeningEstimator.evaluate(testVehicle(80_720.0), newlyClosedEntries)
        val updatedGauge = updatedValidResult.efficiencyGaugeState as OpeningEfficiencyGaugeState.ValidMeasurement
        assertEquals(10.0, updatedGauge.kmPerLiter, 0.0001)
        assertEquals(2, updatedGauge.cycleNumber)
    }

    @Test
    fun resolveSpeedometerScaleMaxKmL_adaptsLinearCeilingWithoutDistortion() {
        assertEquals(20.0, SmartOpeningEstimator.resolveSpeedometerScaleMaxKmL(null), 0.0001)
        assertEquals(20.0, SmartOpeningEstimator.resolveSpeedometerScaleMaxKmL(10.0), 0.0001)
        assertEquals(25.0, SmartOpeningEstimator.resolveSpeedometerScaleMaxKmL(19.5), 0.0001)
        assertEquals(30.0, SmartOpeningEstimator.resolveSpeedometerScaleMaxKmL(23.5), 0.0001)
        assertEquals(35.0, SmartOpeningEstimator.resolveSpeedometerScaleMaxKmL(27.0), 0.0001)
    }
}
