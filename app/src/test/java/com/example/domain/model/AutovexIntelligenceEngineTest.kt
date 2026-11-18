package com.example.domain.model

import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutovexIntelligenceEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun consumptionDiagnostic_requiresMinimum3CompletedCyclesBeforeGeneratingAlerts() {
        val now = 1_710_000_000_000L
        val twoCycles = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 20 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 10 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 2 * dayMs, odometer = 10720.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(twoCycles)
        assertEquals(2, report.analyzedCyclesCount)
        assertEquals(DiagnosticSeverity.INSUFFICIENT_DATA, report.severity)
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun consumptionDiagnostic_detectsProgressiveDropWithoutMechanicalGuesswork() {
        val now = 1_710_000_000_000L
        // Histórico antigo: 14.0 km/L, 14.0 km/L -> recente: 10.0 km/L, 9.5 km/L (~ -30% queda!)
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 15 * dayMs, odometer = 11520.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11900.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries)
        assertEquals(4, report.analyzedCyclesCount)
        assertEquals(DiagnosticSeverity.ALERT, report.severity)
        assertTrue((report.deltaPercent ?: 0.0) < -15.0)
        assertTrue(report.findings.any { it.id.contains("drop") || it.id.contains("oscillation") })
    }

    @Test
    fun calculateRealVehicleCost_preventsDoubleCountingAndExcludesTolls() {
        val now = 1_710_000_000_000L
        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-2026",
            initialOdometer = 10000.0,
            currentOdometer = 12000.0
        )
        val fuels = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 5 * dayMs, odometer = 11000.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 10L, timestamp = now - 4 * dayMs, odometer = 11200.0, title = "Revisão", serviceType = "PREVENTIVE", cost = 500.0)
        )
        val financials = listOf(
            // Registro espelho vinculado à manutenção #10 -> NÃO pode ser somado duas vezes!
            FinancialEntryEntity(id = 20L, timestamp = now - 4 * dayMs, category = "MAINTENANCE", description = "Manutenção: Revisão", amount = 500.0, isPaid = true, linkedMaintenanceId = 10L),
            // Despesa manual real: IPVA
            FinancialEntryEntity(id = 21L, timestamp = now - 3 * dayMs, category = "IPVA", description = "IPVA", amount = 800.0, isPaid = true, linkedMaintenanceId = null),
            // Despesa de pedágio legado não deve entrar nos cálculos manuais
            FinancialEntryEntity(id = 22L, timestamp = now - 2 * dayMs, category = "TOLL", description = "Pedágio proibido", amount = 99.0, isPaid = true, linkedMaintenanceId = null)
        )

        val report = AutovexIntelligenceEngine.calculateRealVehicleCost(
            vehicle = vehicle,
            fuelEntries = fuels,
            maintenanceEntries = maints,
            financialEntries = financials,
            nowMs = now
        )

        assertEquals(300.0, report.fuelTotal, 0.001)
        assertEquals(500.0, report.maintenanceTotal, 0.001)
        assertEquals(800.0, report.otherManualTotal, 0.001)
        assertEquals(1600.0, report.totalVehicleCost, 0.001)
        assertEquals(2000.0, report.drivenKm, 0.001)
        assertEquals(0.80, report.realCostPerKm!!, 0.001)
    }

    @Test
    fun autonomyForecast_usesOnlyFullTankCapacityWithoutGuessingRemainingFuel() {
        val now = 1_710_000_000_000L
        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-2026",
            tankCapacityLiters = 50.0,
            initialOdometer = 10000.0,
            currentOdometer = 10500.0
        )
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 10 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 5 * dayMs, odometer = 10500.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.buildAutonomyForecast(
            vehicle = vehicle,
            fuelEntries = entries,
            targetDistanceKm = 250.0
        )
        assertTrue(report.isTankConfigured)
        assertEquals(10.0, report.overallAvgKmPerLiter!!, 0.001)
        assertEquals(500.0, report.overallFullTankRangeKm!!, 0.001)
        assertEquals(25.0, report.overallEstimatedLitersForTrip!!, 0.001)
        assertEquals(1, report.fuelEstimates.size)
        assertEquals(ForecastConfidence.BAIXA, report.fuelEstimates.first().confidence)
        assertEquals(150.0, report.fuelEstimates.first().estimatedCostForTargetTrip!!, 0.001)

        // Sem tanque configurado -> autonomia de tanque cheio fica nula
        val noTank = AutovexIntelligenceEngine.buildAutonomyForecast(
            vehicle = vehicle.copy(tankCapacityLiters = 0.0),
            fuelEntries = entries
        )
        assertNull(noTank.overallFullTankRangeKm)
        assertNotNull(noTank.overallEstimatedLitersForTrip)
    }

    @Test
    fun vehicleEvolution_unifiesEventsAndDetectsRecentShift() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 55 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 10 km/L nos 30d anteriores
            FuelEntryEntity(id = 3L, timestamp = now - 15 * dayMs, odometer = 10880.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true) // 12 km/L nos últimos 30d
        )
        val maints = listOf(
            MaintenanceEntryEntity(id = 5L, timestamp = now - 10 * dayMs, odometer = 10900.0, title = "Alinhamento", serviceType = "PREVENTIVE", cost = 150.0)
        )
        val fins = listOf(
            FinancialEntryEntity(id = 6L, timestamp = now - 5 * dayMs, category = "SEGURO", description = "Seguro anual", amount = 1200.0, isPaid = true, linkedMaintenanceId = null)
        )

        val evolution = AutovexIntelligenceEngine.buildVehicleEvolutionReport(
            fuelEntries = entries,
            maintenanceEntries = maints,
            financialEntries = fins,
            nowMs = now
        )
        assertEquals(EvolutionShiftStatus.IMPROVED, evolution.shiftStatus)
        assertEquals(12.0, evolution.recent30dKmL!!, 0.001)
        assertEquals(10.0, evolution.previous30dKmL!!, 0.001)
        assertEquals(4, evolution.timelineEvents.size)
    }

    @Test
    fun consumptionDiagnostic_aboveHistoricalAverage_reportsPositiveGain() {
        val now = 1_710_000_000_000L
        // Base histórica: 10.0 km/L (2 ciclos) -> Recente: 12.0 km/L (2 ciclos) (+20%)
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 10800.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 15 * dayMs, odometer = 11280.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11760.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.NORMAL, report.severity)
        assertTrue(report.isPositiveTrend)
        assertEquals(20.0, report.deltaPercent!!, 0.1)
        val positiveFinding = report.findings.first { it.isPositive }
        assertTrue(positiveFinding.id == "diag_above_average" || positiveFinding.id == "diag_efficiency_gain")
        assertEquals(4, positiveFinding.cyclesUsedCount)
        assertEquals(4, positiveFinding.dataBasisCycles.size)
    }

    @Test
    fun consumptionDiagnostic_stableBehavior_reportsStabilityWithoutAlerts() {
        val now = 1_710_000_000_000L
        // 4 ciclos estáveis ao redor de 12.0 km/L (pequena variação normal < 2%)
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 12.0
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 10964.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 12.1
            FuelEntryEntity(id = 4L, timestamp = now - 15 * dayMs, odometer = 11440.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 11.9
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11920.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)  // 12.0
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.NORMAL, report.severity)
        assertEquals(DiagnosticTrendType.STABLE, report.trendType)
        assertEquals("diag_stable", report.findings.first().id)
    }

    @Test
    fun consumptionDiagnostic_progressiveImprovementOver3Cycles_detectedCorrectly() {
        val now = 1_710_000_000_000L
        // Ciclos crescentes: 10.0 -> 11.2 -> 12.5 km/L (+25% progressivo)
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 40 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 30 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 15 * dayMs, odometer = 10848.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 2 * dayMs, odometer = 11348.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.NORMAL, report.severity)
        assertEquals(DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT, report.trendType)
        assertTrue(report.isPositiveTrend)
        assertTrue(report.findings.any { it.isPositive })
    }

    @Test
    fun consumptionDiagnostic_strictFuelSeparation_neverMixesGasolinaAndEtanol() {
        val now = 1_710_000_000_000L
        // 3 ciclos de Gasolina estável em 13.0 km/L + 3 ciclos de Etanol estável em 9.0 km/L
        // Antes do ajuste, "TODOS" misturaria 13.0 vs 9.0 (-30% fake alert!). Agora deve avaliar separado e manter NORMAL!
        val entries = listOf(
            // Gasolina: 3 ciclos @ 13.0 km/L
            FuelEntryEntity(id = 1L, timestamp = now - 70 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 60 * dayMs, odometer = 10520.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 50 * dayMs, odometer = 11040.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 40 * dayMs, odometer = 11560.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Ciclo misto no meio (Gasolina -> Etanol) deve ser excluído de análises individuais
            FuelEntryEntity(id = 5L, timestamp = now - 30 * dayMs, odometer = 11920.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true),
            // Etanol: 3 ciclos @ 9.0 km/L
            FuelEntryEntity(id = 6L, timestamp = now - 20 * dayMs, odometer = 12280.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true),
            FuelEntryEntity(id = 7L, timestamp = now - 10 * dayMs, odometer = 12640.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true),
            FuelEntryEntity(id = 8L, timestamp = now - 2 * dayMs, odometer = 13000.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol Comum", isFullTank = true)
        )

        val reportAll = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, ChartsAdvancedAnalytics.FILTER_ALL, nowMs = now)
        assertEquals(DiagnosticSeverity.NORMAL, reportAll.severity)
        assertNull(reportAll.historicalAvgKmPerLiter) // Nunca mistura médias de combustíveis diferentes
        assertEquals(1, reportAll.excludedMixedCyclesCount)
        assertEquals(2, reportAll.perFuelReports.size)

        val gasRep = reportAll.perFuelReports.first { it.selectedFuelFilter == "Gasolina Comum" }
        val ethRep = reportAll.perFuelReports.first { it.selectedFuelFilter == "Etanol Comum" }
        assertEquals(3, gasRep.analyzedCyclesCount)
        assertEquals(13.0, gasRep.historicalAvgKmPerLiter!!, 0.01)
        assertEquals(DiagnosticSeverity.NORMAL, gasRep.severity)

        assertEquals(3, ethRep.analyzedCyclesCount)
        assertEquals(9.0, ethRep.historicalAvgKmPerLiter!!, 0.01)
        assertEquals(DiagnosticSeverity.NORMAL, ethRep.severity)
    }

    @Test
    fun consumptionDiagnostic_excludesMixedFuelAndIncompleteOpenCycles() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            // 2 ciclos puros de Gasolina (< 3 mínimos)
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Ciclo misto (contém parcial de Etanol + fechamento Gasolina) -> não pode contar como ciclo puro de Gasolina!
            FuelEntryEntity(id = 4L, timestamp = now - 20 * dayMs, odometer = 11200.0, liters = 20.0, pricePerLiter = 4.0, totalPrice = 80.0, fuelType = "Etanol Comum", isFullTank = false),
            FuelEntryEntity(id = 5L, timestamp = now - 10 * dayMs, odometer = 11500.0, liters = 30.0, pricePerLiter = 5.5, totalPrice = 165.0, fuelType = "Gasolina Comum", isFullTank = true),
            // Ciclo em aberto (parcial sem fechar com tanque cheio) -> deve ser ignorado
            FuelEntryEntity(id = 6L, timestamp = now - 1 * dayMs, odometer = 11700.0, liters = 15.0, pricePerLiter = 5.5, totalPrice = 82.5, fuelType = "Gasolina Comum", isFullTank = false)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, "Gasolina Comum", nowMs = now)
        assertEquals(2, report.analyzedCyclesCount)
        assertEquals(1, report.excludedMixedCyclesCount)
        assertEquals(1, report.openPartialEntriesCount)
        assertEquals(DiagnosticSeverity.INSUFFICIENT_DATA, report.severity)
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun consumptionDiagnostic_costPerKmPriceSpikeWithStableKmL_attributesToPumpPriceOnly() {
        val now = 1_710_000_000_000L
        // Consumo constante em 10.0 km/L, mas preço subiu de R$ 5,00/L para R$ 6,50/L (+30%)
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 10800.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 15 * dayMs, odometer = 11200.0, liters = 40.0, pricePerLiter = 6.5, totalPrice = 260.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11600.0, liters = 40.0, pricePerLiter = 6.5, totalPrice = 260.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.ATTENTION, report.severity)
        assertEquals(0.0, report.deltaPercent!!, 0.01)
        assertEquals(30.0, report.costDeltaPercent!!, 0.1)
        assertEquals(30.0, report.priceDeltaPercent!!, 0.1)
        val costFinding = report.findings.first { it.id == "diag_cost_km_spike" || it.id == "diag_progressive_cost_up" }
        assertTrue(costFinding.title.contains("preço na bomba", ignoreCase = true))
        assertTrue(costFinding.description.contains("sem indício de maior consumo", ignoreCase = true))
    }

    @Test
    fun consumptionDiagnostic_costPerKmEfficiencyDropWithStablePrice_attributesToEfficiency() {
        val now = 1_710_000_000_000L
        // Preço constante em R$ 5,00/L, consumo caiu de 12.0 para 9.6 km/L (-20%), R$/km subiu +25%
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 15 * dayMs, odometer = 11344.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11728.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.ALERT, report.severity)
        val costFinding = report.findings.first { it.id == "diag_cost_km_spike" || it.id == "diag_progressive_cost_up" }
        assertTrue(costFinding.title.contains("queda de eficiência", ignoreCase = true))
    }

    @Test
    fun consumptionDiagnostic_costPerKmCombinedPriceAndDrop_attributesBothFactors() {
        val now = 1_710_000_000_000L
        // Base: 12.0 km/L @ R$ 5.00/L -> Recente: 10.0 km/L @ R$ 6.00/L (preço +20% e consumo -16.7%)
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 50 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 30 * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 15 * dayMs, odometer = 11360.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 11760.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        val costFinding = report.findings.first { it.id == "diag_cost_km_spike" || it.id == "diag_progressive_cost_up" }
        assertTrue(costFinding.title.contains("combinado", ignoreCase = true))
        assertTrue(costFinding.description.contains("preço", ignoreCase = true) && costFinding.description.contains("rendimento", ignoreCase = true))
    }

    @Test
    fun consumptionDiagnostic_isolatedSingleCycleOscillation_doesNotTriggerFalseAlertOrTrend() {
        val now = 1_710_000_000_000L
        // 5 ciclos normais @ 12.0 km/L, apenas 1 ciclo isolado em 7.5 km/L no meio -> não deve gerar alerta nem falsa tendência de queda
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 70 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 60 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 12.0
            FuelEntryEntity(id = 3L, timestamp = now - 50 * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 12.0
            FuelEntryEntity(id = 4L, timestamp = now - 40 * dayMs, odometer = 11260.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 7.5 (oscilação isolada!)
            FuelEntryEntity(id = 5L, timestamp = now - 20 * dayMs, odometer = 11740.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 12.0
            FuelEntryEntity(id = 6L, timestamp = now - 10 * dayMs, odometer = 12220.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true), // 12.0
            FuelEntryEntity(id = 7L, timestamp = now - 2 * dayMs, odometer = 12700.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)   // 12.0
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.NORMAL, report.severity)
        assertEquals(DiagnosticTrendType.ISOLATED_OSCILLATION, report.trendType)

        // Também valida na Central de Alertas -> nenhum alerta de consumo deve ser disparado!
        val smartAlerts = AutovexIntelligenceEngine.evaluateSmartAlerts(
            vehicle = null,
            plans = emptyList(),
            fuelEntries = entries,
            maintenanceEntries = emptyList(),
            financialEntries = emptyList(),
            nowMs = now
        )
        assertTrue(smartAlerts.none { it.category == AlertCategory.CONSUMPTION })
    }

    @Test
    fun consumptionDiagnostic_unorderedInputAndPeriodFilter_workDeterministicallyWithoutMechanicalClaims() {
        val now = 1_710_000_000_000L
        // Entradas passadas fora de ordem cronológica:
        // Antigos (> 40d): 14.0, 14.0 km/L; Recentes (< 25d): 14.0, 11.5, 10.0 km/L (queda progressiva)
        val entriesShuffled = listOf(
            FuelEntryEntity(id = 5L, timestamp = now - 2 * dayMs, odometer = 12020.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 60 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 12 * dayMs, odometer = 11620.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 1L, timestamp = now - 70 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 24 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val fullReport = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = entriesShuffled,
            periodFilter = DiagnosticPeriodFilter.ALL,
            nowMs = now
        )
        assertEquals(4, fullReport.analyzedCyclesCount)
        assertEquals(DiagnosticTrendType.PROGRESSIVE_DROP, fullReport.trendType)

        // Garante que nenhuma recomendação ou descrição faz afirmação de defeito mecânico específico
        val combinedText = fullReport.findings.joinToString(" ") { "${it.title} ${it.description} ${it.recommendation}" }
            .lowercase()
        listOf("motor", "velas", "injeção", "bicos", "pneus", "defeito mecânico").forEach { forbidden ->
            assertTrue("Não deve mencionar '$forbidden'", !combinedText.contains(forbidden))
        }

        // Filtro de 30 dias deve considerar apenas os ciclos fechados nos últimos 30 dias (3 ciclos: id 3, 4, 5)
        val report30d = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = entriesShuffled,
            periodFilter = DiagnosticPeriodFilter.LAST_30_DAYS,
            nowMs = now
        )
        assertEquals(3, report30d.analyzedCyclesCount)
    }

    @Test
    fun consumptionDiagnostic_progressiveCostIncreaseOver3Cycles_detectedCorrectly() {
        val now = 1_710_000_000_000L
        // Consumo estável em 12.0 km/L, mas preço por litro sobe em 3 ciclos seguidos: R$ 5.00 -> R$ 5.50 -> R$ 6.20
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 40 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 30 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 15 * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 2 * dayMs, odometer = 11440.0, liters = 40.0, pricePerLiter = 6.2, totalPrice = 248.0, fuelType = "Gasolina Comum", isFullTank = true)
        )

        val report = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(entries, nowMs = now)
        assertEquals(DiagnosticSeverity.ATTENTION, report.severity)
        assertEquals(DiagnosticTrendType.PROGRESSIVE_COST_INCREASE, report.trendType)
        assertTrue(report.findings.any { it.id == "diag_progressive_cost_up" })
    }
}
