package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FuelRefuelStatsEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    private fun fuel(
        id: Long,
        timestamp: Long,
        odometer: Double,
        liters: Double,
        totalPrice: Double,
        fuelType: String,
        isFullTank: Boolean = true,
        deletedAt: Long? = null,
        syncUuid: String = "uuid-$id"
    ): FuelEntryEntity {
        val pricePerLiter = if (liters > 0.0) totalPrice / liters else 0.0
        return FuelEntryEntity(
            id = id,
            vehicleId = 1,
            timestamp = timestamp,
            odometer = odometer,
            liters = liters,
            pricePerLiter = pricePerLiter,
            totalPrice = totalPrice,
            fuelType = fuelType,
            gasStation = "Posto Central",
            isFullTank = isFullTank,
            notes = "",
            syncUuid = syncUuid,
            deletedAt = deletedAt
        )
    }

    @Test
    fun t01_groupsGasolinaComumAndAditivadaIntoGasolinaFamilyKeepingIndividualSubtypes() {
        val base = 1_760_000_000_000L
        val entries = listOf(
            fuel(1, base + 1 * dayMs, 10000.0, 40.0, 240.0, FuelTypeCatalog.GASOLINA_COMUM, true),
            fuel(2, base + 5 * dayMs, 10400.0, 35.0, 210.0, FuelTypeCatalog.GASOLINA_COMUM, true),
            fuel(3, base + 10 * dayMs, 10850.0, 42.0, 273.0, FuelTypeCatalog.GASOLINA_ADITIVADA, true),
            fuel(4, base + 15 * dayMs, 11200.0, 20.0, 130.0, FuelTypeCatalog.GASOLINA_ADITIVADA, false)
        )

        val report = FuelRefuelStatsEngine.consolidate(entries)

        assertEquals(4, report.totalRefuelsCount)
        assertEquals(3, report.fullTankRefuelsCount)
        assertEquals(1, report.partialRefuelsCount)
        assertEquals(137.0, report.totalLiters, 0.01)
        assertEquals(853.0, report.totalSpent, 0.01)

        val gasolinaFamily = report.familyStats(FuelFamily.GASOLINA)
        assertNotNull(gasolinaFamily)
        assertEquals(4, gasolinaFamily!!.refuelCount)
        assertEquals(3, gasolinaFamily.fullTankCount)
        assertEquals(1, gasolinaFamily.partialCount)
        assertEquals(137.0, gasolinaFamily.totalLiters, 0.01)
        assertEquals(853.0, gasolinaFamily.totalSpent, 0.01)
        assertEquals(100.0, gasolinaFamily.shareOfTotalRefuelsPercent, 0.1)

        val comum = report.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!
        val aditivada = report.subtypeStats(FuelSubtype.GASOLINA_ADITIVADA)!!
        assertEquals(2, comum.refuelCount)
        assertEquals(75.0, comum.totalLiters, 0.01)
        assertEquals(450.0, comum.totalSpent, 0.01)
        assertEquals(2, aditivada.refuelCount)
        assertEquals(62.0, aditivada.totalLiters, 0.01)
        assertEquals(403.0, aditivada.totalSpent, 0.01)
        assertEquals(1, aditivada.fullTankCount)
        assertEquals(1, aditivada.partialCount)

        // Filtro por família deve incluir ambos os subtipos de Gasolina
        val filteredFamily = FuelRefuelStatsEngine.filterEntries(entries, FuelFamily.GASOLINA.filterToken)
        assertEquals(4, filteredFamily.size)
        val filteredComum = FuelRefuelStatsEngine.filterEntries(entries, FuelTypeCatalog.GASOLINA_COMUM)
        assertEquals(2, filteredComum.size)
        val filteredAditivada = FuelRefuelStatsEngine.filterEntries(entries, FuelTypeCatalog.GASOLINA_ADITIVADA)
        assertEquals(2, filteredAditivada.size)
    }

    @Test
    fun t02_separatesDieselS10AndS500IntoIndividualSubtypesAndGroupsIntoDieselFamily() {
        val base = 1_760_000_000_000L
        val entries = listOf(
            fuel(1, base + 1 * dayMs, 50000.0, 50.0, 310.0, FuelTypeCatalog.DIESEL_S10, true),
            fuel(2, base + 4 * dayMs, 50600.0, 48.0, 297.6, FuelTypeCatalog.DIESEL_S10, true),
            fuel(3, base + 8 * dayMs, 51100.0, 30.0, 180.0, FuelTypeCatalog.DIESEL_S500, false),
            fuel(4, base + 12 * dayMs, 51650.0, 45.0, 270.0, FuelTypeCatalog.DIESEL_S500, true),
            fuel(5, base + 15 * dayMs, 52000.0, 35.0, 140.0, FuelTypeCatalog.ETANOL, true)
        )

        val report = FuelRefuelStatsEngine.consolidate(entries)

        val dieselFamily = report.familyStats(FuelFamily.DIESEL)!!
        assertEquals(4, dieselFamily.refuelCount)
        assertEquals(3, dieselFamily.fullTankCount)
        assertEquals(1, dieselFamily.partialCount)
        assertEquals(173.0, dieselFamily.totalLiters, 0.01)
        assertEquals(1057.6, dieselFamily.totalSpent, 0.01)

        val s10 = report.subtypeStats(FuelSubtype.DIESEL_S10)!!
        val s500 = report.subtypeStats(FuelSubtype.DIESEL_S500)!!
        assertEquals(2, s10.refuelCount)
        assertEquals(98.0, s10.totalLiters, 0.01)
        assertEquals(607.6, s10.totalSpent, 0.01)
        assertEquals(2, s500.refuelCount)
        assertEquals(75.0, s500.totalLiters, 0.01)
        assertEquals(450.0, s500.totalSpent, 0.01)

        assertEquals(4, FuelRefuelStatsEngine.filterEntries(entries, FuelFamily.DIESEL.filterToken).size)
        assertEquals(2, FuelRefuelStatsEngine.filterEntries(entries, FuelTypeCatalog.DIESEL_S10).size)
        assertEquals(2, FuelRefuelStatsEngine.filterEntries(entries, FuelTypeCatalog.DIESEL_S500).size)
    }

    @Test
    fun t03_includesPartialRefuelsInCountsLitersAndSpentWithoutConvertingIntoClosedCycles() {
        val base = 1_760_000_000_000L
        val entries = listOf(
            // Apenas 1 tanque cheio de início e 3 parciais subsequentes => 0 ciclos fechados
            fuel(1, base + 1 * dayMs, 20000.0, 40.0, 240.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true),
            fuel(2, base + 3 * dayMs, 20200.0, 15.0, 90.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = false),
            fuel(3, base + 6 * dayMs, 20450.0, 12.5, 75.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = false),
            fuel(4, base + 9 * dayMs, 20600.0, 10.0, 42.0, FuelTypeCatalog.ETANOL, isFullTank = false)
        )

        val report = FuelRefuelStatsEngine.consolidate(entries)

        assertEquals(4, report.totalRefuelsCount)
        assertEquals(1, report.fullTankRefuelsCount)
        assertEquals(3, report.partialRefuelsCount)
        assertEquals(77.5, report.totalLiters, 0.01)
        assertEquals(447.0, report.totalSpent, 0.01)
        // Nenhum abastecimento parcial pode virar ciclo fechado
        assertEquals(0, report.closedConsumptionCyclesCount)
        assertEquals(0, report.familyStats(FuelFamily.GASOLINA)!!.closedConsumptionCyclesCount)
        assertEquals(0, report.familyStats(FuelFamily.ETANOL)!!.closedConsumptionCyclesCount)

        val etanol = report.subtypeStats(FuelSubtype.ETANOL)!!
        assertEquals(1, etanol.refuelCount)
        assertEquals(0, etanol.fullTankCount)
        assertEquals(1, etanol.partialCount)
        assertEquals(10.0, etanol.totalLiters, 0.01)
        assertEquals(42.0, etanol.totalSpent, 0.01)
    }

    @Test
    fun t04_excludesSoftDeletedEntriesWithDeletedAtNotNullFromCountsTotalsCyclesAndFilters() {
        val base = 1_760_000_000_000L
        val entries = listOf(
            fuel(1, base + 1 * dayMs, 30000.0, 40.0, 240.0, FuelTypeCatalog.GASOLINA_COMUM, true, deletedAt = null),
            fuel(2, base + 4 * dayMs, 30450.0, 38.0, 228.0, FuelTypeCatalog.GASOLINA_COMUM, true, deletedAt = base + 5 * dayMs),
            fuel(3, base + 7 * dayMs, 30900.0, 30.0, 120.0, FuelTypeCatalog.ETANOL, false, deletedAt = base + 8 * dayMs),
            fuel(4, base + 10 * dayMs, 31200.0, 35.0, 140.0, FuelTypeCatalog.ETANOL, true, deletedAt = null)
        )

        val report = FuelRefuelStatsEngine.consolidate(entries)

        assertEquals(2, report.deletedEntriesExcludedCount)
        assertEquals(2, report.totalRefuelsCount)
        assertEquals(75.0, report.totalLiters, 0.01)
        assertEquals(380.0, report.totalSpent, 0.01)

        // O segundo registro de Gasolina Comum foi excluído logicamente; não pode gerar ciclo fechado de Gasolina Comum
        assertEquals(1, report.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!.refuelCount)
        assertEquals(0, report.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!.closedConsumptionCyclesCount)

        // Histórico filtrado nunca retorna registros com deletedAt != null
        val activeAll = FuelRefuelStatsEngine.filterEntries(entries, FuelRefuelStatsEngine.FILTER_ALL)
        assertEquals(listOf(1L, 4L), activeAll.map { it.id })
        assertTrue(activeAll.all { it.deletedAt == null })
        assertFalse(FuelRefuelStatsEngine.matchesFuelFilter(entries[1], FuelFamily.GASOLINA.filterToken))
    }

    @Test
    fun t05_calculatesAccurateCountsLitersSpentAndDeduplicatesByIdWithoutDoubleCounting() {
        val base = 1_760_000_000_000L
        val e1 = fuel(10, base + 1 * dayMs, 15000.0, 33.33, 199.98, FuelTypeCatalog.GASOLINA_COMUM, true)
        val e1Duplicate = fuel(10, base + 1 * dayMs, 15000.0, 33.33, 199.98, FuelTypeCatalog.GASOLINA_COMUM, true)
        val e2 = fuel(11, base + 5 * dayMs, 15410.0, 22.45, 92.05, FuelTypeCatalog.ETANOL, false)
        val e3 = fuel(12, base + 8 * dayMs, 15720.0, 14.22, 65.41, FuelTypeCatalog.GNV, true)

        val report = FuelRefuelStatsEngine.consolidate(listOf(e1, e1Duplicate, e2, e3))

        assertEquals(3, report.totalRefuelsCount)
        assertEquals(70.0, report.totalLiters, 0.01)
        assertEquals(357.44, report.totalSpent, 0.01)

        val sumFamilyCounts = report.families.sumOf { it.refuelCount }
        val sumSubtypeCounts = report.subtypes.sumOf { it.refuelCount }
        assertEquals(report.totalRefuelsCount, sumFamilyCounts)
        assertEquals(report.totalRefuelsCount, sumSubtypeCounts)
    }

    @Test
    fun t06_separatesRefuelCountFromClosedConsumptionCyclesIncludingMixedCyclesAndNullUnavailable() {
        val base = 1_760_000_000_000L
        val entries = listOf(
            // Ciclo 1: Gasolina Comum -> Gasolina Comum (homogêneo subtipo + família)
            fuel(1, base + 1 * dayMs, 10000.0, 40.0, 240.0, FuelTypeCatalog.GASOLINA_COMUM, true),
            fuel(2, base + 5 * dayMs, 10480.0, 40.0, 240.0, FuelTypeCatalog.GASOLINA_COMUM, true),
            // Ciclo 2: Gasolina Comum -> Parcial Gasolina Aditivada -> Gasolina Aditivada (homogêneo na família Gasolina, misto em subtipo)
            fuel(3, base + 8 * dayMs, 10700.0, 15.0, 97.5, FuelTypeCatalog.GASOLINA_ADITIVADA, false),
            fuel(4, base + 12 * dayMs, 11080.0, 35.0, 227.5, FuelTypeCatalog.GASOLINA_ADITIVADA, true),
            // Ciclo 3: Gasolina Aditivada -> Etanol (misto entre famílias)
            fuel(5, base + 16 * dayMs, 11480.0, 40.0, 160.0, FuelTypeCatalog.ETANOL, true)
        )

        val engineCycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        assertEquals(3, engineCycles.size)

        val report = FuelRefuelStatsEngine.consolidate(entries)
        assertEquals(5, report.totalRefuelsCount)
        assertEquals(3, report.closedConsumptionCyclesCount)
        assertEquals(1, report.mixedFuelClosedCyclesCount)

        // Família Gasolina tem 4 abastecimentos e 2 ciclos fechados pertencentes exclusivamente à família Gasolina
        val gasolinaFamily = report.familyStats(FuelFamily.GASOLINA)!!
        assertEquals(4, gasolinaFamily.refuelCount)
        assertEquals(2, gasolinaFamily.closedConsumptionCyclesCount)

        // Subtipo Gasolina Comum tem 1 ciclo fechado homogêneo; Aditivada tem 0 ciclos homogêneos puros
        assertEquals(1, report.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!.closedConsumptionCyclesCount)
        assertEquals(0, report.subtypeStats(FuelSubtype.GASOLINA_ADITIVADA)!!.closedConsumptionCyclesCount)

        // Quando ciclos de consumo estão indisponíveis, reporta null explicitamente em vez de inventar 0
        val reportWithoutCycles = FuelRefuelStatsEngine.consolidate(
            entries = entries,
            includeConsumptionCycles = false
        )
        assertFalse(reportWithoutCycles.hasConsumptionCycleData)
        assertNull(reportWithoutCycles.closedConsumptionCyclesCount)
        assertNull(reportWithoutCycles.familyStats(FuelFamily.GASOLINA)!!.closedConsumptionCyclesCount)
        assertNull(reportWithoutCycles.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!.closedConsumptionCyclesCount)
    }

    @Test
    fun t07_handlesUnknownCustomFuelsUnderOutrosAndExcludesBlankOrInvalidEntriesWithoutFabricating() {
        val base = 1_760_000_000_000L
        val entries = listOf(
            // Combustíveis customizados/desconhecidos legítimos -> OUTROS
            fuel(1, base + 1 * dayMs, 40000.0, 30.0, 225.0, "Gasolina Podium", true),
            fuel(2, base + 4 * dayMs, 40350.0, 25.0, 175.0, "Biodiesel B20", false),
            // Registros inválidos que NÃO podem ser fabricados como Gasolina Comum
            fuel(3, base + 6 * dayMs, 40500.0, 20.0, 120.0, "", true),
            fuel(4, base + 7 * dayMs, 40650.0, 20.0, 120.0, "1.0 Flex", true),
            fuel(5, base + 8 * dayMs, 40800.0, 0.0, 100.0, FuelTypeCatalog.GASOLINA_COMUM, true),
            fuel(6, base + 9 * dayMs, 40900.0, Double.NaN, 100.0, FuelTypeCatalog.ETANOL, true)
        )

        val report = FuelRefuelStatsEngine.consolidate(entries)

        assertEquals(2, report.totalRefuelsCount)
        assertEquals(4, report.invalidEntriesExcludedCount)
        assertEquals(0, report.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!.refuelCount)

        val outrosFamily = report.familyStats(FuelFamily.OUTROS)!!
        val outrosSubtype = report.subtypeStats(FuelSubtype.OUTROS)!!
        assertEquals(2, outrosFamily.refuelCount)
        assertEquals(55.0, outrosFamily.totalLiters, 0.01)
        assertEquals(400.0, outrosFamily.totalSpent, 0.01)
        assertEquals(listOf("Gasolina Podium", "Biodiesel B20"), outrosSubtype.customFuelLabels)

        assertNull(FuelRefuelStatsEngine.classifyFuelType(""))
        assertNull(FuelRefuelStatsEngine.classifyFuelType("1.0 Flex"))
        assertEquals(FuelSubtype.OUTROS, FuelRefuelStatsEngine.classifyFuelType("Biodiesel B20"))
    }

    @Test
    fun t08_appliesFuelAndChartPeriodFiltersAndCustomRangeWithoutMixingPeriods() {
        val fixedNow = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 26, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val entries = listOf(
            // 120 dias atrás (fora de 30d e 90d)
            fuel(1, fixedNow - 120L * dayMs, 10000.0, 45.0, 270.0, FuelTypeCatalog.GASOLINA_COMUM, true),
            // 50 dias atrás (dentro de 90d, fora de 30d)
            fuel(2, fixedNow - 50L * dayMs, 10500.0, 42.0, 252.0, FuelTypeCatalog.GASOLINA_ADITIVADA, true),
            // 10 dias atrás (dentro de 30d e 90d)
            fuel(3, fixedNow - 10L * dayMs, 10950.0, 35.0, 140.0, FuelTypeCatalog.ETANOL, true),
            // 3 dias atrás (dentro de 7d, 30d e 90d)
            fuel(4, fixedNow - 3L * dayMs, 11300.0, 20.0, 120.0, FuelTypeCatalog.GASOLINA_COMUM, false)
        )

        val report30d = FuelRefuelStatsEngine.consolidateForFuelPeriod(
            entries = entries,
            periodFilter = FuelPeriodFilter.LAST_30_DAYS,
            nowMs = fixedNow
        )
        assertEquals(2, report30d.totalRefuelsCount)
        assertEquals(55.0, report30d.totalLiters, 0.01)
        assertEquals(1, report30d.familyStats(FuelFamily.GASOLINA)!!.refuelCount)
        assertEquals(1, report30d.familyStats(FuelFamily.ETANOL)!!.refuelCount)

        val report90d = FuelRefuelStatsEngine.consolidateForFuelPeriod(
            entries = entries,
            periodFilter = FuelPeriodFilter.LAST_90_DAYS,
            nowMs = fixedNow
        )
        assertEquals(3, report90d.totalRefuelsCount)
        assertEquals(2, report90d.familyStats(FuelFamily.GASOLINA)!!.refuelCount)

        val chart7d = FuelRefuelStatsEngine.consolidateForChartPeriod(
            entries = entries,
            chartPeriod = ChartPeriodFilter.LAST_7_DAYS,
            nowMs = fixedNow
        )
        assertEquals(1, chart7d.totalRefuelsCount)
        assertEquals(20.0, chart7d.totalLiters, 0.01)

        // Intervalo personalizado cobrindo apenas os registros de 60 a 5 dias atrás (ids 2 e 3)
        val customStart = fixedNow - 60L * dayMs
        val customEnd = fixedNow - 5L * dayMs
        val customReport = FuelRefuelStatsEngine.consolidateForFuelPeriod(
            entries = entries,
            periodFilter = FuelPeriodFilter.ALL,
            customStartMs = customStart,
            customEndMs = customEnd,
            customPeriodLabel = "Personalizado",
            nowMs = fixedNow
        )
        assertEquals("Personalizado", customReport.periodLabel)
        assertEquals(2, customReport.totalRefuelsCount)
        assertEquals(77.0, customReport.totalLiters, 0.01)
        assertEquals(1, customReport.subtypeStats(FuelSubtype.GASOLINA_ADITIVADA)!!.refuelCount)
        assertEquals(1, customReport.subtypeStats(FuelSubtype.ETANOL)!!.refuelCount)
        assertEquals(0, customReport.subtypeStats(FuelSubtype.GASOLINA_COMUM)!!.refuelCount)
    }
}
