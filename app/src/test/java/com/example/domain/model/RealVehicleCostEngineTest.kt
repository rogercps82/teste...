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

class RealVehicleCostEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun evaluate_calculatesAccumulatedCostPerKmBreakdownAndPreventsDoubleCounting() {
        val now = 1_710_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 20 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 5 * dayMs, odometer = 11000.0, liters = 50.0, pricePerLiter = 5.6, totalPrice = 280.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 10L, timestamp = now - 15 * dayMs, odometer = 10400.0, title = "Revisão", serviceType = "PREVENTIVE", cost = 300.0, isCompleted = true),
            MaintenanceEntryEntity(id = 11L, timestamp = now - 10 * dayMs, odometer = 10700.0, title = "Pastilha", serviceType = "CORRECTIVE", cost = 200.0, isCompleted = true),
            MaintenanceEntryEntity(id = 12L, timestamp = now - 8 * dayMs, odometer = 10800.0, title = "Agendada", serviceType = "PREVENTIVE", cost = 999.0, isCompleted = false)
        )
        val financials = listOf(
            // Espelhos automáticos das manutenções -> NÃO devem contar novamente!
            FinancialEntryEntity(id = 20L, timestamp = now - 15 * dayMs, category = "MAINTENANCE", description = "Manutenção: Revisão", amount = 300.0, isPaid = true, linkedMaintenanceId = 10L),
            FinancialEntryEntity(id = 21L, timestamp = now - 10 * dayMs, category = "MAINTENANCE", description = "Manutenção: Pastilha", amount = 200.0, isPaid = true, linkedMaintenanceId = 11L),
            // Despesa manual paga dentro do intervalo de odômetro
            FinancialEntryEntity(id = 22L, timestamp = now - 12 * dayMs, category = "IPVA", description = "Cota IPVA", amount = 500.0, isPaid = true, linkedMaintenanceId = null),
            // Despesa manual pendente (não paga) -> NÃO entra no R$/km pago
            FinancialEntryEntity(id = 23L, timestamp = now - 7 * dayMs, category = "SEGURO", description = "Parcela Seguro", amount = 400.0, isPaid = false, linkedMaintenanceId = null),
            // Pedágio legado -> sempre excluído
            FinancialEntryEntity(id = 24L, timestamp = now - 9 * dayMs, category = "TOLL", description = "Pedágio", amount = 50.0, isPaid = true, linkedMaintenanceId = null)
        )

        val report = RealVehicleCostEngine.evaluate(
            fuelEntries = fuels,
            maintenanceEntries = maints,
            financialEntries = financials,
            periodFilter = RealCostPeriodFilter.ALL,
            nowMs = now
        )

        assertEquals(2, report.linkedMaintenanceMirrorsExcludedCount)
        assertEquals(500.0, report.periodFuelPaid, 0.001)
        assertEquals(500.0, report.periodMaintenancePaid, 0.001)
        assertEquals(300.0, report.periodPreventiveMaintenancePaid, 0.001)
        assertEquals(200.0, report.periodCorrectiveMaintenancePaid, 0.001)
        assertEquals(500.0, report.periodOtherManualPaid, 0.001)
        assertEquals(1500.0, report.periodTotalPaid, 0.001)
        assertEquals(1500.0, report.accumulatedPaidTotal, 0.001)
        assertEquals(1000.0, report.periodDrivenKm, 0.001)
        assertEquals(1.50, report.periodCostPerKm!!, 0.001)
        assertEquals(1.50, report.accumulatedCostPerKm!!, 0.001)
        assertEquals(1399.0, report.periodPendingTotal, 0.001) // 400 pendente + 999 manutenção não concluída
        assertEquals(2, report.periodPendingCount)
        assertEquals(0.0, report.unassociatedPaidTotal, 0.001)
        assertTrue(report.periodHasSufficientData)
        assertNotNull(report.topCostCategory)
        assertEquals(33.33, report.fuelSharePercent, 0.1)
        assertEquals(33.33, report.maintenanceSharePercent, 0.1)
        assertEquals(33.33, report.otherSharePercent, 0.1)
    }

    @Test
    fun evaluate_separatesUnassociatedExpensesOutsideOdometerWindowAndHandlesInsufficientDistance() {
        val now = 1_710_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 20 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 10 * dayMs, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val financials = listOf(
            // Anterior à primeira leitura de odômetro (-20d)
            FinancialEntryEntity(id = 10L, timestamp = now - 40 * dayMs, category = "SEGURO", description = "Seguro antigo", amount = 1200.0, isPaid = true, linkedMaintenanceId = null),
            // Dentro da janela [-20d .. -10d]
            FinancialEntryEntity(id = 11L, timestamp = now - 15 * dayMs, category = "ESTACIONAMENTO", description = "Estac.", amount = 100.0, isPaid = true, linkedMaintenanceId = null),
            // Posterior à última leitura de odômetro (-10d)
            FinancialEntryEntity(id = 12L, timestamp = now - 2 * dayMs, category = "MULTA", description = "Multa recente", amount = 300.0, isPaid = true, linkedMaintenanceId = null)
        )

        val allReport = RealVehicleCostEngine.evaluate(
            fuelEntries = fuels,
            maintenanceEntries = emptyList(),
            financialEntries = financials,
            periodFilter = RealCostPeriodFilter.ALL,
            nowMs = now
        )

        // Apenas Combustível (400) + Estacionamento (100) estão dentro de [10000..10500]
        assertEquals(500.0, allReport.periodDrivenKm, 0.001)
        assertEquals(500.0, allReport.periodAssociatedPaidTotal, 0.001)
        assertEquals(1.00, allReport.periodCostPerKm!!, 0.001)
        // Seguro (1200) + Multa (300) fora do intervalo seguro de odômetro
        assertEquals(1500.0, allReport.unassociatedPaidTotal, 0.001)
        assertEquals(2, allReport.unassociatedPaidCount)
        assertTrue(allReport.unassociatedItems.any { it.reason == UnassociatedReason.BEFORE_FIRST_ODOMETER })
        assertTrue(allReport.unassociatedItems.any { it.reason == UnassociatedReason.AFTER_LAST_ODOMETER })

        // Quando o recorte tem apenas 1 abastecimento (30d com apenas 1 leitura em [-10d] se filtrarmos últimos 12 dias), não fabrica R$/km!
        val shortCustomReport = RealVehicleCostEngine.evaluate(
            fuelEntries = fuels,
            maintenanceEntries = emptyList(),
            financialEntries = financials,
            periodFilter = RealCostPeriodFilter.CUSTOM,
            customStartMs = now - 12 * dayMs,
            customEndMs = now,
            nowMs = now
        )
        assertFalse(shortCustomReport.periodHasSufficientData)
        assertNull(shortCustomReport.periodCostPerKm)
        assertNotNull(shortCustomReport.periodInsufficientReason)
        assertEquals(500.0, shortCustomReport.unassociatedPaidTotal, 0.001) // 200 comb + 300 multa sem 2 leituras
        assertEquals(1.00, shortCustomReport.accumulatedCostPerKm!!, 0.001) // Acumulado global preservado separado!
    }

    @Test
    fun evaluate_periodComparisonAndMonthlyEvolution_computeAccurateDeltasAndTopCategory() {
        val now = 1_710_000_000_000L
        val fuels = listOf(
            // Período anterior [-55d .. -35d]: 500 km, R$ 400
            FuelEntryEntity(id = 1L, timestamp = now - 55 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 35 * dayMs, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Período atual [-20d .. -5d]: 500 km, R$ 600 (+50% vs anterior)
            FuelEntryEntity(id = 3L, timestamp = now - 20 * dayMs, odometer = 10700.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 5 * dayMs, odometer = 11200.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 1L, timestamp = now - 10 * dayMs, odometer = 10900.0, title = "Suspensão", serviceType = "CORRECTIVE", cost = 900.0, isCompleted = true)
        )

        val report30 = RealVehicleCostEngine.evaluate(
            fuelEntries = fuels,
            maintenanceEntries = maints,
            financialEntries = emptyList(),
            periodFilter = RealCostPeriodFilter.LAST_30_DAYS,
            nowMs = now
        )

        assertEquals(1500.0, report30.periodTotalPaid, 0.001)
        assertEquals(3.00, report30.periodCostPerKm!!, 0.001) // 1500 / 500 km
        assertEquals("MAINT_CORRECTIVE", report30.topCostCategory?.key)
        assertEquals(900.0, report30.topCostCategory!!.amount, 0.001)
        assertNotNull(report30.periodComparison)
        assertTrue(report30.periodComparison!!.previousHasData)
        assertEquals(400.0, report30.periodComparison!!.previousTotalPaid, 0.001)
        assertEquals(1100.0, report30.periodComparison!!.deltaAmount, 0.001)
        assertEquals(275.0, report30.periodComparison!!.deltaPercent!!, 0.1)
        assertEquals(0.80, report30.periodComparison!!.previousCostPerKm!!, 0.001) // 400 / 500 km
        assertTrue(report30.monthlyEvolution.isNotEmpty())
        assertEquals(1500.0, report30.monthlyEvolution.last().cumulativePaid, 0.001)
    }

    @Test
    fun evaluate_excludesSoftDeletedFuelMaintenanceAndFinancialRecordsFromEveryTotal() {
        val now = 1_710_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 20 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 10 * dayMs, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 5 * dayMs, odometer = 50000.0, liters = 50.0, pricePerLiter = 5.0, totalPrice = 250.0, fuelType = "Gasolina Comum", isFullTank = true, deletedAt = now - 4 * dayMs)
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 10L, timestamp = now - 15 * dayMs, odometer = 10200.0, title = "Revisão", serviceType = "PREVENTIVE", cost = 100.0, isCompleted = true),
            MaintenanceEntryEntity(id = 11L, timestamp = now - 8 * dayMs, odometer = 10400.0, title = "Registro removido", serviceType = "CORRECTIVE", cost = 900.0, isCompleted = true, deletedAt = now - 7 * dayMs)
        )
        val financials = listOf(
            FinancialEntryEntity(id = 20L, timestamp = now - 12 * dayMs, category = "IPVA", description = "IPVA", amount = 50.0, isPaid = true),
            FinancialEntryEntity(id = 21L, timestamp = now - 6 * dayMs, category = "MULTA", description = "Registro removido", amount = 700.0, isPaid = true, deletedAt = now - 5 * dayMs),
            FinancialEntryEntity(id = 22L, timestamp = now - 6 * dayMs, category = "MAINTENANCE", description = "Espelho removido", amount = 900.0, isPaid = true, linkedMaintenanceId = 11L, deletedAt = now - 5 * dayMs)
        )

        val report = RealVehicleCostEngine.evaluate(
            fuelEntries = fuels,
            maintenanceEntries = maints,
            financialEntries = financials,
            periodFilter = RealCostPeriodFilter.ALL,
            nowMs = now
        )

        assertEquals(0, report.linkedMaintenanceMirrorsExcludedCount)
        assertEquals(400.0, report.periodFuelPaid, 0.001)
        assertEquals(100.0, report.periodMaintenancePaid, 0.001)
        assertEquals(50.0, report.periodOtherManualPaid, 0.001)
        assertEquals(550.0, report.periodTotalPaid, 0.001)
        assertEquals(500.0, report.periodDrivenKm, 0.001)
        assertEquals(1.10, report.periodCostPerKm!!, 0.001)
    }

    @Test
    fun evaluate_rejectsCostPerKmWhenOdometerRollsBackBetweenValidEndpoints() {
        val now = 1_710_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 30 * dayMs, odometer = 10000.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 20 * dayMs, odometer = 11000.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 10 * dayMs, odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 5 * dayMs, odometer = 12000.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina", isFullTank = true)
        )

        val report = RealVehicleCostEngine.evaluate(
            fuelEntries = fuels,
            maintenanceEntries = emptyList(),
            financialEntries = emptyList(),
            periodFilter = RealCostPeriodFilter.ALL,
            nowMs = now
        )

        assertFalse(report.periodHasSufficientData)
        assertNull(report.periodCostPerKm)
        assertNull(report.accumulatedCostPerKm)
        assertTrue(report.monthlyEvolution.all { it.monthCostPerKm == null })
    }

}
