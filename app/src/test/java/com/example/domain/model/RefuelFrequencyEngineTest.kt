package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RefuelFrequencyEngineTest {

    private val dayMs = RefuelFrequencyEngine.DAY_MS

    private fun dateMs(year: Int, month: Int, day: Int, hour: Int = 10, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun fuel(
        id: Long,
        timestamp: Long,
        odometer: Double = 10000.0 + id * 300.0,
        liters: Double = 40.0,
        totalPrice: Double = 240.0,
        fuelType: String = FuelTypeCatalog.GASOLINA_COMUM,
        isFullTank: Boolean = true,
        deletedAt: Long? = null,
        syncUuid: String = "sync-$id"
    ): FuelEntryEntity {
        val ppl = if (liters > 0.0) totalPrice / liters else 0.0
        return FuelEntryEntity(
            id = id,
            vehicleId = 1,
            timestamp = timestamp,
            odometer = odometer,
            liters = liters,
            pricePerLiter = ppl,
            totalPrice = totalPrice,
            fuelType = fuelType,
            gasStation = "Posto #$id",
            isFullTank = isFullTank,
            syncUuid = syncUuid,
            deletedAt = deletedAt
        )
    }

    @Test
    fun t01_ordersChronologicallyAndCalculatesConsecutiveIntervalsAccurately() {
        val t1 = dateMs(2026, 9, 1)
        val t2 = t1 + 5L * dayMs
        val t3 = t2 + 9L * dayMs
        val t4 = t3 + 6L * dayMs

        // Entrada propositalmente fora de ordem cronológica
        val unordered = listOf(
            fuel(3, t3, odometer = 10900.0, liters = 38.0, totalPrice = 228.0),
            fuel(1, t1, odometer = 10000.0, liters = 40.0, totalPrice = 240.0),
            fuel(4, t4, odometer = 11350.0, liters = 35.0, totalPrice = 210.0),
            fuel(2, t2, odometer = 10420.0, liters = 36.0, totalPrice = 216.0)
        )

        val report = RefuelFrequencyEngine.analyze(unordered)

        assertTrue(report.hasEnoughIntervals)
        assertEquals(4, report.validEntriesCount)
        assertEquals(3, report.validIntervalsCount)
        assertEquals(listOf(5.0, 9.0, 6.0), report.intervals.map { it.daysBetween })
        assertEquals(listOf(1L, 2L, 3L), report.intervals.map { it.previousEntryId })
        assertEquals(listOf(2L, 3L, 4L), report.intervals.map { it.nextEntryId })
        assertEquals(listOf(36.0, 38.0, 35.0), report.intervals.map { it.nextLiters })
        assertEquals(listOf(216.0, 228.0, 210.0), report.intervals.map { it.nextTotalPrice })
    }

    @Test
    fun t02_calculatesMeanMedianMinMaxAndDistributionCorrectly() {
        val base = dateMs(2026, 8, 1)
        // Intervalos: 3, 7, 10, 20, 35 -> média = 15.0, mediana = 10.0, min = 3.0, max = 35.0
        val entries = listOf(
            fuel(1, base, odometer = 10000.0),
            fuel(2, base + 3L * dayMs, odometer = 10200.0),
            fuel(3, base + 10L * dayMs, odometer = 10600.0),
            fuel(4, base + 20L * dayMs, odometer = 11100.0),
            fuel(5, base + 40L * dayMs, odometer = 11900.0),
            fuel(6, base + 75L * dayMs, odometer = 13000.0)
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(5, report.validIntervalsCount)
        assertEquals(15.0, report.averageDays!!, 0.01)
        assertEquals(10.0, report.medianDays!!, 0.01)
        assertEquals(3.0, report.minDays!!, 0.01)
        assertEquals(35.0, report.maxDays!!, 0.01)

        val byKey = report.distribution.associateBy { it.key }
        assertEquals(1, byKey["0_3"]!!.count)
        assertEquals(1, byKey["4_7"]!!.count)
        assertEquals(1, byKey["8_14"]!!.count)
        assertEquals(1, byKey["15_30"]!!.count)
        assertEquals(1, byKey["31_plus"]!!.count)
    }

    @Test
    fun t03_computesExactMedianForBothOddAndEvenObservationCounts() {
        val base = dateMs(2026, 7, 1)

        // Quantidade ÍMPAR de intervalos: [4, 6, 14] -> mediana = 6.0
        val oddEntries = listOf(
            fuel(1, base, odometer = 10000.0),
            fuel(2, base + 4L * dayMs, odometer = 10300.0),
            fuel(3, base + 10L * dayMs, odometer = 10700.0),
            fuel(4, base + 24L * dayMs, odometer = 11200.0)
        )
        val oddReport = RefuelFrequencyEngine.analyze(oddEntries)
        assertEquals(3, oddReport.validIntervalsCount)
        assertEquals(6.0, oddReport.medianDays!!, 0.01)

        // Quantidade PAR de intervalos: [4, 6, 10, 20] -> mediana = (6 + 10) / 2 = 8.0
        val evenEntries = listOf(
            fuel(1, base, odometer = 10000.0),
            fuel(2, base + 4L * dayMs, odometer = 10300.0),
            fuel(3, base + 10L * dayMs, odometer = 10700.0),
            fuel(4, base + 20L * dayMs, odometer = 11300.0),
            fuel(5, base + 40L * dayMs, odometer = 12100.0)
        )
        val evenReport = RefuelFrequencyEngine.analyze(evenEntries)
        assertEquals(4, evenReport.validIntervalsCount)
        assertEquals(8.0, evenReport.medianDays!!, 0.01)
    }

    @Test
    fun t04_groupsIntervalsByFamilyAndSubtypeAndDoesNotAssignUnreliableFuelClassifications() {
        val base = dateMs(2026, 8, 1)
        val entries = listOf(
            fuel(1, base, odometer = 20000.0, fuelType = FuelTypeCatalog.GASOLINA_COMUM),
            fuel(2, base + 6L * dayMs, odometer = 20400.0, fuelType = FuelTypeCatalog.GASOLINA_COMUM),      // +6d Gasolina Comum
            fuel(3, base + 14L * dayMs, odometer = 20850.0, fuelType = FuelTypeCatalog.GASOLINA_ADITIVADA), // +8d Gasolina Aditivada
            fuel(4, base + 19L * dayMs, odometer = 21200.0, fuelType = FuelTypeCatalog.ETANOL),             // +5d Etanol
            fuel(5, base + 29L * dayMs, odometer = 21900.0, fuelType = FuelTypeCatalog.DIESEL_S10),         // +10d Diesel S10
            fuel(6, base + 41L * dayMs, odometer = 22600.0, fuelType = FuelTypeCatalog.DIESEL_S500),        // +12d Diesel S500
            fuel(7, base + 45L * dayMs, odometer = 22900.0, fuelType = FuelTypeCatalog.GNV),                // +4d GNV
            fuel(8, base + 52L * dayMs, odometer = 23300.0, fuelType = "Biodiesel B20"),                    // +7d Outros
            fuel(9, base + 58L * dayMs, odometer = 23600.0, fuelType = "1.0 Flex")                          // +6d não confiável -> não atribuir
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(8, report.validIntervalsCount)
        assertEquals(1, report.unclassifiedFuelIntervalsCount)

        val gasolina = report.familyStatsFor(FuelFamily.GASOLINA)!!
        assertEquals(2, gasolina.intervalCount)
        assertEquals(7.0, gasolina.averageDays!!, 0.01)
        assertEquals(7.0, gasolina.medianDays!!, 0.01)
        assertEquals(1, report.subtypeStatsFor(FuelSubtype.GASOLINA_COMUM)!!.intervalCount)
        assertEquals(1, report.subtypeStatsFor(FuelSubtype.GASOLINA_ADITIVADA)!!.intervalCount)

        val diesel = report.familyStatsFor(FuelFamily.DIESEL)!!
        assertEquals(2, diesel.intervalCount)
        assertEquals(11.0, diesel.averageDays!!, 0.01)
        assertEquals(1, report.subtypeStatsFor(FuelSubtype.DIESEL_S10)!!.intervalCount)
        assertEquals(1, report.subtypeStatsFor(FuelSubtype.DIESEL_S500)!!.intervalCount)

        assertEquals(1, report.familyStatsFor(FuelFamily.ETANOL)!!.intervalCount)
        assertEquals(1, report.familyStatsFor(FuelFamily.GNV)!!.intervalCount)
        assertEquals(1, report.familyStatsFor(FuelFamily.OUTROS)!!.intervalCount)

        // O intervalo 9 ("1.0 Flex") não foi atribuído a nenhuma família nem fabricado como Gasolina Comum
        val totalAttributed = report.familyStats.sumOf { it.intervalCount }
        assertEquals(7, totalAttributed)
        assertNull(report.intervals.last().nextFuelFamily)
        assertNull(report.intervals.last().nextFuelSubtype)
    }

    @Test
    fun t05_includesPartialRefuelsInTemporalAnalysisWithoutConvertingToConsumptionCycles() {
        val base = dateMs(2026, 9, 1)
        val entries = listOf(
            fuel(1, base, odometer = 30000.0, isFullTank = true),
            fuel(2, base + 4L * dayMs, odometer = 30180.0, liters = 15.0, totalPrice = 90.0, isFullTank = false),
            fuel(3, base + 9L * dayMs, odometer = 30390.0, liters = 18.0, totalPrice = 108.0, isFullTank = false),
            fuel(4, base + 15L * dayMs, odometer = 30650.0, liters = 20.0, totalPrice = 120.0, isFullTank = false)
        )

        val report = RefuelFrequencyEngine.analyze(entries)
        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries)

        // Análise temporal inclui todos os 3 parciais e calcula 3 intervalos (4d, 5d, 6d)
        assertEquals(4, report.validEntriesCount)
        assertEquals(1, report.fullTankEntriesCount)
        assertEquals(3, report.partialEntriesCount)
        assertEquals(3, report.validIntervalsCount)
        assertEquals(5.0, report.averageDays!!, 0.01)
        assertEquals(5.0, report.medianDays!!, 0.01)

        // Regra de ciclos de consumo permanece intacta: nenhum parcial virou ciclo fechado
        assertEquals(0, cycles.completedCycles.size)
    }

    @Test
    fun t06_excludesSoftDeletedEntriesWithDeletedAtNotNull() {
        val base = dateMs(2026, 9, 1)
        val entries = listOf(
            fuel(1, base, odometer = 40000.0, deletedAt = null),
            fuel(2, base + 3L * dayMs, odometer = 40200.0, deletedAt = base + 4L * dayMs),
            fuel(3, base + 10L * dayMs, odometer = 40600.0, deletedAt = null),
            fuel(4, base + 14L * dayMs, odometer = 40900.0, deletedAt = base + 15L * dayMs)
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(2, report.deletedEntriesExcludedCount)
        assertEquals(2, report.validEntriesCount)
        assertEquals(1, report.validIntervalsCount)
        assertEquals(10.0, report.intervals.single().daysBetween, 0.01)
        assertEquals(1L, report.intervals.single().previousEntryId)
        assertEquals(3L, report.intervals.single().nextEntryId)
    }

    @Test
    fun t07_deduplicatesEntriesByIdWithoutDoubleCountingIntervals() {
        val base = dateMs(2026, 9, 1)
        val e1 = fuel(10, base, odometer = 50000.0)
        val e1Dup = fuel(10, base, odometer = 50000.0)
        val e2 = fuel(11, base + 7L * dayMs, odometer = 50400.0)
        val e2Dup = fuel(11, base + 7L * dayMs, odometer = 50400.0)
        val e3 = fuel(12, base + 14L * dayMs, odometer = 50800.0)

        val report = RefuelFrequencyEngine.analyze(listOf(e1, e1Dup, e2, e2Dup, e3))

        assertEquals(2, report.duplicateEntriesExcludedCount)
        assertEquals(3, report.validEntriesCount)
        assertEquals(2, report.validIntervalsCount)
        assertEquals(listOf(7.0, 7.0), report.intervals.map { it.daysBetween })
    }

    @Test
    fun t08_handlesEqualDatesAsZeroIntervalRejectsInvalidDatesAndNeverProducesNegativeIntervals() {
        val base = dateMs(2026, 9, 10)
        val entries = listOf(
            fuel(1, 0L, odometer = 10000.0),                        // Data inválida (0)
            fuel(2, -5000L, odometer = 10100.0),                    // Data inválida (negativa)
            fuel(3, 100_000L, odometer = 10200.0),                  // Data inválida (1970)
            fuel(4, base, odometer = 10300.0),                      // Válido
            fuel(5, base, odometer = 10320.0),                      // Mesma data/hora -> intervalo 0.0
            fuel(6, base + 6L * dayMs, odometer = 10700.0),         // +6 dias
            fuel(7, base + 10L * dayMs, odometer = 10900.0, liters = 0.0) // Litros inválidos -> excluído
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(4, report.invalidEntriesExcludedCount)
        assertEquals(3, report.validEntriesCount)
        assertEquals(2, report.validIntervalsCount)
        assertTrue(report.intervals.all { it.daysBetween >= 0.0 && it.elapsedMs >= 0L })
        assertEquals(0.0, report.intervals[0].daysBetween, 0.001)
        assertTrue(report.intervals[0].isSameDayOrZero)
        assertEquals(6.0, report.intervals[1].daysBetween, 0.001)
    }

    @Test
    fun t09_calculatesReliableOdometerDistanceAndRejectsMissingEqualOrRegressiveOdometers() {
        val base = dateMs(2026, 9, 1)
        val entries = listOf(
            fuel(1, base, odometer = 10000.0),
            fuel(2, base + 5L * dayMs, odometer = 10450.0),  // Válido: +450 km
            fuel(3, base + 10L * dayMs, odometer = 10450.0), // Igual -> rejeitado
            fuel(4, base + 15L * dayMs, odometer = 10300.0), // Regressivo -> rejeitado
            fuel(5, base + 20L * dayMs, odometer = 0.0),     // Ausente -> rejeitado
            fuel(6, base + 25L * dayMs, odometer = 11000.0), // Anterior ausente -> rejeitado
            fuel(7, base + 30L * dayMs, odometer = 11550.0)  // Válido: +550 km
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(6, report.validIntervalsCount)
        assertEquals(IntervalOdometerStatus.VALID, report.intervals[0].odometerStatus)
        assertEquals(450.0, report.intervals[0].distanceKm!!, 0.1)

        assertEquals(IntervalOdometerStatus.EQUAL_ODOMETER, report.intervals[1].odometerStatus)
        assertNull(report.intervals[1].distanceKm)

        assertEquals(IntervalOdometerStatus.REGRESSIVE_ODOMETER, report.intervals[2].odometerStatus)
        assertNull(report.intervals[2].distanceKm)

        assertEquals(IntervalOdometerStatus.MISSING_ODOMETER, report.intervals[3].odometerStatus)
        assertNull(report.intervals[3].distanceKm)

        assertEquals(IntervalOdometerStatus.MISSING_ODOMETER, report.intervals[4].odometerStatus)
        assertNull(report.intervals[4].distanceKm)

        assertEquals(IntervalOdometerStatus.VALID, report.intervals[5].odometerStatus)
        assertEquals(550.0, report.intervals[5].distanceKm!!, 0.1)

        val dist = report.distanceSummary
        assertEquals(2, dist.reliableIntervalsCount)
        assertEquals(4, dist.unreliableIntervalsCount)
        assertEquals(2, dist.missingOdometerCount)
        assertEquals(1, dist.equalOdometerCount)
        assertEquals(1, dist.regressiveOdometerCount)
        assertEquals(500.0, dist.averageDistanceKm!!, 0.1)
        assertEquals(500.0, dist.medianDistanceKm!!, 0.1)
        assertEquals(450.0, dist.minDistanceKm!!, 0.1)
        assertEquals(550.0, dist.maxDistanceKm!!, 0.1)
        assertEquals(1000.0, dist.totalReliableDistanceKm, 0.1)
    }

    @Test
    fun t10_computesMonthlyFrequencyCountsTotalsAndPerMonthIntervals() {
        val entries = listOf(
            fuel(1, dateMs(2026, 8, 5), odometer = 10000.0, liters = 40.0, totalPrice = 240.0, isFullTank = true),
            fuel(2, dateMs(2026, 8, 20), odometer = 10450.0, liters = 20.0, totalPrice = 120.0, isFullTank = false),
            fuel(3, dateMs(2026, 9, 4), odometer = 10900.0, liters = 42.0, totalPrice = 252.0, isFullTank = true),
            fuel(4, dateMs(2026, 9, 14), odometer = 11300.0, liters = 38.0, totalPrice = 228.0, isFullTank = true),
            fuel(5, dateMs(2026, 9, 24), odometer = 11700.0, liters = 35.0, totalPrice = 210.0, isFullTank = true),
            fuel(6, dateMs(2026, 10, 8), odometer = 12150.0, liters = 40.0, totalPrice = 240.0, isFullTank = true)
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(3, report.monthsObservedCount)
        assertEquals(2.0, report.averageRefuelsPerMonth!!, 0.01)
        assertEquals(listOf("2026-08", "2026-09", "2026-10"), report.monthlyFrequencies.map { it.monthKey })

        val aug = report.monthlyFrequencies[0]
        assertEquals(2, aug.refuelCount)
        assertEquals(1, aug.fullTankCount)
        assertEquals(1, aug.partialCount)
        assertEquals(60.0, aug.totalLiters, 0.01)
        assertEquals(360.0, aug.totalSpent, 0.01)
        assertEquals(1, aug.intervalsEndingInMonthCount)

        val sep = report.monthlyFrequencies[1]
        assertEquals(3, sep.refuelCount)
        assertEquals(3, sep.intervalsEndingInMonthCount)
        assertEquals(3, report.intervalsForMonth("2026-09").size)
    }

    @Test
    fun t11_forecastReportsInsufficientAndDoesNotFabricateWindowWithFewerThanThreeIntervals() {
        val base = dateMs(2026, 10, 1)
        // Apenas 3 abastecimentos = 2 intervalos (< 3 intervalos mínimos)
        val entries = listOf(
            fuel(1, base, odometer = 10000.0),
            fuel(2, base + 7L * dayMs, odometer = 10400.0),
            fuel(3, base + 14L * dayMs, odometer = 10800.0)
        )

        val report = RefuelFrequencyEngine.analyze(entries)

        assertEquals(2, report.validIntervalsCount)
        assertFalse(report.nextWindowForecast.isAvailable)
        assertEquals(RefuelForecastConfidence.INSUFFICIENT, report.nextWindowForecast.confidence)
        assertEquals(2, report.nextWindowForecast.intervalsUsedCount)
        assertNull(report.nextWindowForecast.estimatedStartDateMs)
        assertNull(report.nextWindowForecast.estimatedCenterDateMs)
        assertNull(report.nextWindowForecast.estimatedEndDateMs)
    }

    @Test
    fun t12_forecastComputesModerateHighAndLowConfidenceAccordingToCountAndDispersion() {
        val base = dateMs(2026, 6, 1)

        // Caso A: 4 intervalos consistentes (~7 dias) -> confiança MODERATE
        val moderateEntries = listOf(
            fuel(1, base),
            fuel(2, base + 7L * dayMs),
            fuel(3, base + 15L * dayMs),
            fuel(4, base + 22L * dayMs),
            fuel(5, base + 29L * dayMs)
        )
        val moderateReport = RefuelFrequencyEngine.analyze(moderateEntries)
        val modForecast = moderateReport.nextWindowForecast
        assertTrue(modForecast.isAvailable)
        assertEquals(RefuelForecastConfidence.MODERATE, modForecast.confidence)
        assertEquals(4, modForecast.intervalsUsedCount)
        assertNotNull(modForecast.estimatedStartDateMs)
        assertNotNull(modForecast.estimatedCenterDateMs)
        assertNotNull(modForecast.estimatedEndDateMs)
        assertTrue(modForecast.estimatedStartDateMs!! <= modForecast.estimatedCenterDateMs!!)
        assertTrue(modForecast.estimatedCenterDateMs!! <= modForecast.estimatedEndDateMs!!)

        // Caso B: 7 intervalos muito consistentes (~7 dias) -> confiança HIGH
        val highEntries = listOf(
            fuel(1, base),
            fuel(2, base + 7L * dayMs),
            fuel(3, base + 14L * dayMs),
            fuel(4, base + 21L * dayMs),
            fuel(5, base + 29L * dayMs),
            fuel(6, base + 36L * dayMs),
            fuel(7, base + 43L * dayMs),
            fuel(8, base + 50L * dayMs)
        )
        val highReport = RefuelFrequencyEngine.analyze(highEntries)
        val highForecast = highReport.nextWindowForecast
        assertTrue(highForecast.isAvailable)
        assertEquals(RefuelForecastConfidence.HIGH, highForecast.confidence)
        assertEquals(7, highForecast.intervalsUsedCount)
        assertEquals(7.0, highForecast.estimatedCenterDays!!, 0.2)

        // Caso C: 6 intervalos altamente dispersos (1d, 25d, 2d, 30d, 1d, 28d) -> confiança LOW (nunca HIGH)
        val erraticEntries = listOf(
            fuel(1, base),
            fuel(2, base + 1L * dayMs),
            fuel(3, base + 26L * dayMs),
            fuel(4, base + 28L * dayMs),
            fuel(5, base + 58L * dayMs),
            fuel(6, base + 59L * dayMs),
            fuel(7, base + 87L * dayMs)
        )
        val erraticReport = RefuelFrequencyEngine.analyze(erraticEntries)
        assertTrue(erraticReport.nextWindowForecast.isAvailable)
        assertEquals(RefuelForecastConfidence.LOW, erraticReport.nextWindowForecast.confidence)
    }

    @Test
    fun t13_respectsFuelAndChartPeriodFiltersWithoutPullingOutsideRecords() {
        val now = dateMs(2026, 11, 26, 12, 0)
        val entries = listOf(
            // Fora de 30d (80 e 60 dias atrás)
            fuel(1, now - 80L * dayMs, odometer = 10000.0),
            fuel(2, now - 60L * dayMs, odometer = 10500.0),
            // Dentro de 30d (apenas 1 registro no recorte de 7d, 3 registros no recorte de 30d)
            fuel(3, now - 20L * dayMs, odometer = 11000.0),
            fuel(4, now - 10L * dayMs, odometer = 11400.0),
            fuel(5, now - 2L * dayMs, odometer = 11800.0)
        )

        // Em 7 dias há apenas 1 registro -> não completa com registros de 10/20 dias atrás!
        val chart7d = RefuelFrequencyEngine.analyzeForChartPeriod(
            entries = entries,
            chartPeriod = ChartPeriodFilter.LAST_7_DAYS,
            nowMs = now
        )
        assertEquals(1, chart7d.validEntriesCount)
        assertEquals(0, chart7d.validIntervalsCount)
        assertFalse(chart7d.hasEnoughIntervals)
        assertFalse(chart7d.nextWindowForecast.isAvailable)

        // Em 30 dias há 3 registros (ids 3, 4, 5) -> 2 intervalos (10d e 8d)
        val fuel30d = RefuelFrequencyEngine.analyzeForFuelPeriod(
            entries = entries,
            periodFilter = FuelPeriodFilter.LAST_30_DAYS,
            nowMs = now
        )
        assertEquals(3, fuel30d.validEntriesCount)
        assertEquals(2, fuel30d.validIntervalsCount)
        assertEquals(listOf(10.0, 8.0), fuel30d.intervals.map { it.daysBetween })
        assertEquals(9.0, fuel30d.averageDays!!, 0.01)

        // Intervalo customizado pegando apenas ids 1 e 2 (entre -85d e -50d)
        val custom = RefuelFrequencyEngine.analyzeForFuelPeriod(
            entries = entries,
            periodFilter = FuelPeriodFilter.ALL,
            customStartMs = now - 85L * dayMs,
            customEndMs = now - 50L * dayMs,
            customPeriodLabel = "Recorte Antigo",
            nowMs = now
        )
        assertEquals("Recorte Antigo", custom.periodLabel)
        assertEquals(2, custom.validEntriesCount)
        assertEquals(1, custom.validIntervalsCount)
        assertEquals(20.0, custom.intervals.single().daysBetween, 0.01)
    }

    @Test
    fun t14_doesNotFabricateDataWhenEmptySingleRecordOrAllInvalid() {
        val emptyReport = RefuelFrequencyEngine.analyze(emptyList())
        assertFalse(emptyReport.hasEnoughIntervals)
        assertEquals(0, emptyReport.validEntriesCount)
        assertEquals(0, emptyReport.validIntervalsCount)
        assertNull(emptyReport.averageDays)
        assertNull(emptyReport.medianDays)
        assertNull(emptyReport.minDays)
        assertNull(emptyReport.maxDays)
        assertNull(emptyReport.averageRefuelsPerMonth)
        assertFalse(emptyReport.nextWindowForecast.isAvailable)
        assertEquals(RefuelForecastConfidence.INSUFFICIENT, emptyReport.nextWindowForecast.confidence)

        val singleReport = RefuelFrequencyEngine.analyze(
            listOf(fuel(1, dateMs(2026, 11, 20), odometer = 15000.0))
        )
        assertFalse(singleReport.hasEnoughIntervals)
        assertEquals(1, singleReport.validEntriesCount)
        assertEquals(0, singleReport.validIntervalsCount)
        assertNull(singleReport.averageDays)
        assertNull(singleReport.medianDays)
        assertNotNull(singleReport.insufficientDataMessage)
        assertFalse(singleReport.nextWindowForecast.isAvailable)

        val allInvalid = RefuelFrequencyEngine.analyze(
            listOf(
                fuel(1, 0L, liters = 30.0),
                fuel(2, dateMs(2026, 11, 21), liters = Double.NaN),
                fuel(3, dateMs(2026, 11, 22), totalPrice = -10.0)
            )
        )
        assertEquals(3, allInvalid.invalidEntriesExcludedCount)
        assertEquals(0, allInvalid.validEntriesCount)
        assertFalse(allInvalid.hasEnoughIntervals)
    }
}
