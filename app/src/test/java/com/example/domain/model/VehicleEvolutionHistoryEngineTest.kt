package com.example.domain.model

import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleEvolutionHistoryEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val sampleVehicle = Vehicle(
        id = 1L,
        brand = "AUTOVEX",
        model = "GT",
        year = 2026,
        plate = "AVX-2026",
        tankCapacityLiters = 50.0,
        initialOdometer = 10000.0,
        currentOdometer = 18000.0
    )

    @Test
    fun consumptionEvolution_separatesFuelsExcludesMixedAndOpenAndDetectsImprovement() {
        val now = 1_750_000_000_000L
        // Gasolina: 2 primeiros ciclos @ 10 km/L, 2 últimos ciclos @ 12 km/L (+20% -> IMPROVED)
        // Ciclo misto no meio (Gasolina -> Etanol) + Etanol: 2 ciclos estáveis @ 9 km/L -> INSUFFICIENT para split (<4)
        // Parcial aberto no final ignorado
        val fuels = listOf(
            FuelEntryEntity(id = 1, timestamp = now - 80 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2, timestamp = now - 70 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true), // 10
            FuelEntryEntity(id = 3, timestamp = now - 60 * dayMs, odometer = 10800.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true), // 10
            FuelEntryEntity(id = 4, timestamp = now - 50 * dayMs, odometer = 11280.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true), // 12
            FuelEntryEntity(id = 5, timestamp = now - 40 * dayMs, odometer = 11760.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true), // 12
            // Mistura (Gasolina -> Etanol): excluída das médias puras
            FuelEntryEntity(id = 6, timestamp = now - 30 * dayMs, odometer = 12120.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", isFullTank = true),
            // Etanol: 2 ciclos @ 9 km/L
            FuelEntryEntity(id = 7, timestamp = now - 20 * dayMs, odometer = 12480.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", isFullTank = true),
            FuelEntryEntity(id = 8, timestamp = now - 10 * dayMs, odometer = 12840.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", isFullTank = true),
            // Parcial aberto
            FuelEntryEntity(id = 9, timestamp = now - 2 * dayMs, odometer = 13000.0, liters = 15.0, pricePerLiter = 4.1, totalPrice = 61.5, fuelType = "Etanol", isFullTank = false)
        )

        val report = VehicleEvolutionHistoryEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = fuels,
            maintenanceEntries = emptyList(),
            financialEntries = emptyList(),
            nowMs = now
        )

        assertEquals(1, report.excludedMixedCyclesCount)
        assertEquals(1, report.openPartialEntriesCount)
        assertEquals(2, report.consumptionEvolutionByFuel.size)

        val gas = report.consumptionEvolutionByFuel.first { it.fuelName.contains("Gasolina", ignoreCase = true) }
        assertEquals(4, gas.validCyclesCount)
        assertEquals(ConsumptionTrendDirection.IMPROVED, gas.trendDirection)
        assertEquals(10.0, gas.firstHalfAvgKmPerLiter!!, 0.01)
        assertEquals(12.0, gas.secondHalfAvgKmPerLiter!!, 0.01)
        assertEquals(20.0, gas.halfShiftPercent!!, 0.1)

        val eth = report.consumptionEvolutionByFuel.first { it.fuelName.contains("Etanol", ignoreCase = true) }
        assertEquals(2, eth.validCyclesCount)
        assertEquals(9.0, eth.periodAvgKmPerLiter!!, 0.01)
        assertEquals(ConsumptionTrendDirection.INSUFFICIENT, eth.trendDirection)
        assertTrue(report.interpretations.any { it.title.contains("melhora", ignoreCase = true) })
    }

    @Test
    fun costAndSpending_matchesStage6PreventsMirrorDoubleCountAndSeparatesPending() {
        val now = 1_750_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(id = 1, timestamp = now - 45 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2, timestamp = now - 10 * dayMs, odometer = 10500.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 10, timestamp = now - 35 * dayMs, odometer = 10150.0, title = "Troca de óleo", serviceType = "PREVENTIVE", cost = 300.0, isCompleted = true),
            MaintenanceEntryEntity(id = 11, timestamp = now - 5 * dayMs, odometer = 10520.0, title = "Pastilha freio", serviceType = "CORRECTIVE", cost = 200.0, isCompleted = true),
            MaintenanceEntryEntity(id = 12, timestamp = now - 2 * dayMs, odometer = 10530.0, title = "Suspensão futura", serviceType = "CORRECTIVE", cost = 500.0, isCompleted = false)
        )
        val financials = listOf(
            // Espelho vinculado à manutenção #10 -> NÃO pode duplicar!
            FinancialEntryEntity(id = 20, timestamp = now - 35 * dayMs, category = "SERVICO_GERAL", description = "Espelho óleo", amount = 300.0, isPaid = true, linkedMaintenanceId = 10L),
            FinancialEntryEntity(id = 21, timestamp = now - 20 * dayMs, category = "SEGURO", description = "Seguro", amount = 260.0, isPaid = true, linkedMaintenanceId = null),
            FinancialEntryEntity(id = 22, timestamp = now - 3 * dayMs, category = "IPVA", description = "Parcela IPVA", amount = 400.0, isPaid = false, linkedMaintenanceId = null)
        )

        val stage6 = RealVehicleCostEngine.evaluate(fuels, maints, financials, RealCostPeriodFilter.ALL, nowMs = now)
        val stage8 = VehicleEvolutionHistoryEngine.evaluate(sampleVehicle, fuels, maints, financials, RealCostPeriodFilter.ALL, nowMs = now)

        assertEquals(stage6.periodTotalPaid, stage8.spendingSummary.periodTotalPaid, 0.001)
        assertEquals(1240.0, stage8.spendingSummary.periodTotalPaid, 0.01) // 480 + 300 + 200 + 260
        assertEquals(stage6.periodPendingTotal, stage8.spendingSummary.periodPendingTotal, 0.001)
        assertEquals(900.0, stage8.spendingSummary.periodPendingTotal, 0.01) // 500 inacabada + 400 pendente
        assertEquals(1, stage8.spendingSummary.linkedMirrorsExcludedCount)
        assertEquals(stage6.periodCostPerKm!!, stage8.costPerKmSummary.periodCostPerKm!!, 0.0001)
        assertTrue(stage8.costPerKmSummary.hasReliableCostPerKm)
    }

    @Test
    fun timeline_maintainsStrictChronologicalOrderAndIncludesOdometerMilestones() {
        val now = 1_750_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(id = 1, timestamp = now - 30 * dayMs, odometer = 14800.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2, timestamp = now - 10 * dayMs, odometer = 15280.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 3, timestamp = now - 20 * dayMs, odometer = 15050.0, title = "Revisão 15k", serviceType = "PREVENTIVE", cost = 350.0, isCompleted = true)
        )
        val financials = listOf(
            FinancialEntryEntity(id = 4, timestamp = now - 5 * dayMs, category = "LICENCIAMENTO", description = "CRLV", amount = 150.0, isPaid = true)
        )

        val report = VehicleEvolutionHistoryEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = fuels,
            maintenanceEntries = maints,
            financialEntries = financials,
            nowMs = now
        )

        // Verifica ordenação decrescente estrita de timestamps na linha do tempo
        val timestamps = report.timelineItems.map { it.timestamp }
        for (i in 1 until timestamps.size) {
            assertTrue(timestamps[i - 1] >= timestamps[i])
        }

        assertTrue(report.timelineItems.any { it.type == EvolutionTimelineType.ODOMETER_MILESTONE && it.title.contains("15.000") })
        assertTrue(report.timelineItems.any { it.type == EvolutionTimelineType.MAINT_PREVENTIVE })
        assertTrue(report.timelineItems.any { it.type == EvolutionTimelineType.FUEL_CYCLE })
        assertTrue(report.timelineItems.any { it.type == EvolutionTimelineType.FINANCIAL })
        assertEquals(480.0, report.totalTrackedOdometerGainKm, 0.01)
    }

    @Test
    fun twoPeriodComparison_handlesValidComparisonAndInsufficientReferenceData() {
        val now = 1_750_000_000_000L
        val fuels = listOf(
            // Período B (31..60 dias atrás): 2 ciclos @ 10 km/L, R$ 500
            FuelEntryEntity(id = 1, timestamp = now - 58 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2, timestamp = now - 48 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3, timestamp = now - 35 * dayMs, odometer = 10800.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Período A (últimos 30 dias): 2 ciclos @ 12 km/L, R$ 480
            FuelEntryEntity(id = 4, timestamp = now - 20 * dayMs, odometer = 11280.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5, timestamp = now - 5 * dayMs, odometer = 11760.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = VehicleEvolutionHistoryEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = fuels,
            maintenanceEntries = emptyList(),
            financialEntries = emptyList(),
            periodFilter = RealCostPeriodFilter.LAST_30_DAYS,
            compareMode = EvolutionCompareMode.CUSTOM_PAIR,
            periodBFilter = RealCostPeriodFilter.CUSTOM,
            customBStartMs = now - 60 * dayMs,
            customBEndMs = now - 31 * dayMs,
            nowMs = now
        )

        val cmp = report.periodComparison
        assertNotNull(cmp)
        assertTrue(cmp!!.isComparable)
        assertEquals(2, cmp.periodACompletedCycles)
        assertEquals(2, cmp.periodBCompletedCycles)
        val gasCmp = cmp.fuelComparisons.first()
        assertTrue(gasCmp.isComparable)
        assertEquals(12.0, gasCmp.periodAAvgKmL!!, 0.01)
        assertEquals(10.0, gasCmp.periodBAvgKmL!!, 0.01)
        assertEquals(20.0, gasCmp.deltaPercent!!, 0.1)

        // Agora comparar com um período B completamente vazio -> sinaliza incompatibilidade e delta nulo
        val emptyB = VehicleEvolutionHistoryEngine.evaluate(
            vehicle = sampleVehicle,
            fuelEntries = fuels,
            maintenanceEntries = emptyList(),
            financialEntries = emptyList(),
            periodFilter = RealCostPeriodFilter.LAST_30_DAYS,
            compareMode = EvolutionCompareMode.CUSTOM_PAIR,
            periodBFilter = RealCostPeriodFilter.CUSTOM,
            customBStartMs = now - 360 * dayMs,
            customBEndMs = now - 330 * dayMs,
            nowMs = now
        )
        assertFalse(emptyB.periodComparison!!.isComparable)
        assertNull(emptyB.periodComparison!!.spendDeltaPercent)
        assertNull(emptyB.periodComparison!!.costPerKmDeltaPercent)
        assertTrue(emptyB.periodComparison!!.compatibilityNotes.isNotEmpty())
    }
}
