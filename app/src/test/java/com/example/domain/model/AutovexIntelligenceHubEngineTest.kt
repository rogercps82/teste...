package com.example.domain.model

import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.TripEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Testes direcionados da Etapa 2-G: Central Unificada AUTOVEX Intelligence.
 *
 * Cobre integralmente os 9 cenários obrigatórios:
 * 1. Integração fiel aos motores existentes.
 * 2. Dados insuficientes.
 * 3. Confiança dos insights (Alta, Moderada, Baixa, Insuficiente).
 * 4. Comparações históricas e entre períodos equivalentes.
 * 5. Impacto financeiro estimado em R$ (queda e melhora de consumo, somente ciclos fechados).
 * 6. Separação isolada por combustível (sem mistura e sem ciclos mistos).
 * 7. Ausência de duplicidade de custos (espelhos linkedMaintenanceId e pedágio legado).
 * 8. Ausência de dados artificiais, exclusão de deletedAt e zero diagnósticos mecânicos.
 * 9. Tratamento resiliente de valores ausentes, inválidos, NaN e datas/odômetros inconsistentes.
 */
class AutovexIntelligenceHubEngineTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val fixedNowMs = 1_760_000_000_000L // Data determinística válida (2025)

    private fun sampleVehicle(
        initialKm: Double = 10_000.0,
        currentKm: Double = 12_800.0
    ) = Vehicle(
        id = 1L,
        brand = "AUTOVEX",
        model = "Sedan",
        year = 2024,
        plate = "AVX-2026",
        tankCapacityLiters = 50.0,
        initialOdometer = initialKm,
        currentOdometer = currentKm
    )

    private fun fuel(
        id: Long,
        daysAgo: Int,
        odometer: Double,
        liters: Double,
        pricePerLiter: Double,
        fuelType: String = FuelTypeCatalog.GASOLINA_COMUM,
        isFullTank: Boolean = true,
        deletedAt: Long? = null
    ) = FuelEntryEntity(
        id = id,
        timestamp = fixedNowMs - daysAgo * dayMs,
        odometer = odometer,
        liters = liters,
        pricePerLiter = pricePerLiter,
        totalPrice = liters * pricePerLiter,
        fuelType = fuelType,
        gasStation = "Posto Central",
        isFullTank = isFullTank,
        deletedAt = deletedAt
    )

    private fun workTrip(
        id: Long,
        daysAgo: Int,
        startOdo: Double,
        endOdo: Double,
        purpose: String = "TRABALHO",
        deletedAt: Long? = null
    ) = TripEntryEntity(
        id = id,
        purpose = purpose,
        origin = "Base",
        destination = "Cliente",
        startTimestamp = fixedNowMs - daysAgo * dayMs - 3_600_000L,
        endTimestamp = fixedNowMs - daysAgo * dayMs,
        startOdometer = startOdo,
        endOdometer = endOdo,
        deletedAt = deletedAt
    )

    // 1. Integração fiel com todos os motores existentes
    @Test
    fun integratesExistingEnginesWithoutRecalculatingOrDiverging() {
        val vehicle = sampleVehicle(initialKm = 10_000.0, currentKm = 12_600.0)
        // 5 ciclos fechados puros de Gasolina Comum (6 tanques cheios a cada 7 dias, 500 km cada)
        val fuels = listOf(
            fuel(1, daysAgo = 40, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(2, daysAgo = 33, odometer = 10_500.0, liters = 40.0, pricePerLiter = 6.00), // 12.5 km/L
            fuel(3, daysAgo = 26, odometer = 11_000.0, liters = 40.0, pricePerLiter = 6.00), // 12.5 km/L
            fuel(4, daysAgo = 19, odometer = 11_500.0, liters = 40.0, pricePerLiter = 6.00), // 12.5 km/L
            fuel(5, daysAgo = 12, odometer = 12_000.0, liters = 40.0, pricePerLiter = 6.00), // 12.5 km/L
            fuel(6, daysAgo = 5, odometer = 12_500.0, liters = 40.0, pricePerLiter = 6.00)   // 12.5 km/L
        )
        val trips = listOf(
            workTrip(10, daysAgo = 20, startOdo = 11_000.0, endOdo = 11_400.0),
            workTrip(11, daysAgo = 10, startOdo = 12_000.0, endOdo = 12_200.0)
        )
        val maint = listOf(
            MaintenanceEntryEntity(
                id = 20,
                timestamp = fixedNowMs - 15 * dayMs,
                odometer = 11_800.0,
                title = "Troca de óleo",
                serviceType = "PREVENTIVE",
                cost = 350.0,
                isCompleted = true
            )
        )
        val plans = listOf(
            MaintenancePlanEntity(
                id = 30,
                itemKey = "ENGINE_OIL",
                name = "Troca de óleo do motor",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 10_000.0,
                lastMaintenanceKm = 11_800.0,
                nextDueKm = 21_800.0
            )
        )
        val financials = listOf(
            FinancialEntryEntity(
                id = 40,
                timestamp = fixedNowMs - 8 * dayMs,
                category = "INSURANCE",
                description = "Parcela Seguro",
                amount = 250.0,
                isPaid = true
            )
        )

        val hub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = vehicle,
            fuelEntries = fuels,
            tripEntries = trips,
            maintenanceEntries = maint,
            maintenancePlans = plans,
            financialEntries = financials,
            periodFilter = DiagnosticPeriodFilter.ALL,
            nowMs = fixedNowMs
        )

        // Compara diretamente com saídas diretas dos motores originais
        val directDiag = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = fuels,
            periodFilter = DiagnosticPeriodFilter.ALL,
            nowMs = fixedNowMs
        )
        val directStats = FuelRefuelStatsEngine.consolidate(entries = fuels, periodLabel = DiagnosticPeriodFilter.ALL.label)
        val directFreq = RefuelFrequencyEngine.analyze(entries = fuels, periodLabel = DiagnosticPeriodFilter.ALL.label)
        val directReconcile = MileageReconciliationEngine.reconcile(vehicle, fuels, trips, maint)
        val directCosts = RealVehicleCostEngine.evaluate(fuels, maint, financials, RealCostPeriodFilter.ALL, nowMs = fixedNowMs)

        assertEquals(6, hub.insights.size)
        assertEquals(directDiag.analyzedCyclesCount, hub.diagnosticSummary.analyzedCyclesCount)
        assertEquals(directStats.totalRefuelsCount, hub.refuelStats.totalRefuelsCount)
        assertEquals(directFreq.validIntervalsCount, hub.refuelFrequency.validIntervalsCount)
        assertEquals(directReconcile.totalKm, hub.reconciledMileage.totalKm, 1e-4)
        assertEquals(directReconcile.workKm, hub.reconciledMileage.workKm, 1e-4)
        assertEquals(directReconcile.personalKm, hub.reconciledMileage.personalKm, 1e-4)
        assertEquals(directCosts.periodTotalPaid, hub.realCostReport.periodTotalPaid, 1e-4)
        assertEquals(1, hub.maintenanceConfiguredPlansCount)
        assertEquals(0, hub.maintenanceOverdueCount)
        assertEquals(1, hub.maintenanceCompletedInPeriodCount)
        assertEquals(350.0, hub.maintenanceTotalSpentInPeriod, 1e-4)

        // Todos os 6 insights possuem os 5 campos obrigatórios preenchidos
        hub.insights.forEach { card ->
            assertTrue("Conclusão vazia em ${card.id}", card.conclusion.isNotBlank())
            assertTrue("Dados utilizados vazios em ${card.id}", card.dataUsed.isNotBlank())
            assertTrue("Comparação vazia em ${card.id}", card.comparison.isNotBlank())
            assertTrue("Motivo confiança vazio em ${card.id}", card.confidenceReason.isNotBlank())
            assertTrue("Recomendação vazia em ${card.id}", card.recommendation.isNotBlank())
        }
    }

    // 2. Dados insuficientes: vazio e amostra abaixo do mínimo estatístico
    @Test
    fun insufficientDataProducesHonestInsufficientInsightsWithoutFabricatedConclusions() {
        val emptyHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = null,
            fuelEntries = emptyList(),
            tripEntries = emptyList(),
            maintenanceEntries = emptyList(),
            maintenancePlans = emptyList(),
            financialEntries = emptyList(),
            nowMs = fixedNowMs
        )

        assertEquals(HubInsightConfidence.INSUFFICIENT, emptyHub.overallConfidence)
        assertTrue(emptyHub.consumptionFinancialImpacts.isEmpty())
        assertTrue(emptyHub.insights.all { it.confidence == HubInsightConfidence.INSUFFICIENT })

        // Apenas 2 ciclos fechados (< MIN_CYCLES_FOR_DIAGNOSTIC = 3)
        val lowSampleFuel = listOf(
            fuel(1, daysAgo = 20, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(2, daysAgo = 10, odometer = 10_480.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(3, daysAgo = 2, odometer = 10_960.0, liters = 40.0, pricePerLiter = 6.00)
        )
        val lowHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 10_960.0),
            fuelEntries = lowSampleFuel,
            nowMs = fixedNowMs
        )

        val consumptionInsight = lowHub.insights.first { it.category == HubInsightCategory.CONSUMPTION }
        assertEquals(HubInsightConfidence.INSUFFICIENT, consumptionInsight.confidence)
        assertEquals(HubInsightTone.INSUFFICIENT, consumptionInsight.tone)
        assertTrue(lowHub.consumptionFinancialImpacts.isEmpty())
    }

    // 3. Confiança dos insights: Alta, Moderada, Baixa e Insuficiente
    @Test
    fun insightConfidenceReflectsSampleSizeAndConsistency() {
        // 7 abastecimentos (6 ciclos fechados constantes -> confiança ALTA)
        val stableFuels = (0..6).map { idx ->
            fuel(
                id = idx.toLong() + 1L,
                daysAgo = (6 - idx) * 7 + 1,
                odometer = 10_000.0 + idx * 500.0,
                liters = 40.0,
                pricePerLiter = 6.00
            )
        }
        val highHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 13_000.0),
            fuelEntries = stableFuels,
            nowMs = fixedNowMs
        )
        val highConsumption = highHub.insights.first { it.category == HubInsightCategory.CONSUMPTION }
        val highFrequency = highHub.insights.first { it.category == HubInsightCategory.FREQUENCY }
        val highMileage = highHub.insights.first { it.category == HubInsightCategory.MILEAGE }
        assertEquals(HubInsightConfidence.HIGH, highConsumption.confidence)
        assertEquals(HubInsightConfidence.HIGH, highFrequency.confidence)
        assertEquals(HubInsightConfidence.HIGH, highMileage.confidence)

        // 4 ciclos fechados estáveis (5 tanques cheios) -> confiança MODERADA no consumo
        val moderateFuels = (0..4).map { idx ->
            fuel(
                id = idx.toLong() + 1L,
                daysAgo = (4 - idx) * 7 + 1,
                odometer = 10_000.0 + idx * 500.0,
                liters = 40.0,
                pricePerLiter = 6.00
            )
        }
        val moderateHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 12_000.0),
            fuelEntries = moderateFuels,
            nowMs = fixedNowMs
        )
        val moderateConsumption = moderateHub.insights.first { it.category == HubInsightCategory.CONSUMPTION }
        assertEquals(HubInsightConfidence.MODERATE, moderateConsumption.confidence)

        // 3 ciclos fechados (abaixo de 4) -> confiança BAIXA no consumo
        val lowCyclesFuels = (0..3).map { idx ->
            fuel(
                id = idx.toLong() + 1L,
                daysAgo = (3 - idx) * 7 + 1,
                odometer = 10_000.0 + idx * 500.0,
                liters = 40.0,
                pricePerLiter = 6.00
            )
        }
        val lowHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 11_500.0),
            fuelEntries = lowCyclesFuels,
            nowMs = fixedNowMs
        )
        val lowConsumption = lowHub.insights.first { it.category == HubInsightCategory.CONSUMPTION }
        assertEquals(HubInsightConfidence.LOW, lowConsumption.confidence)
    }

    // 4. Comparações históricas e entre períodos equivalentes
    @Test
    fun historicalAndEquivalentPeriodComparisonsPopulateForCostsMaintenanceAndEvolution() {
        // Registros espalhados nos últimos 60 dias para comparar 30d atuais vs 30d anteriores
        val fuels = listOf(
            fuel(1, daysAgo = 55, odometer = 10_000.0, liters = 40.0, pricePerLiter = 5.50),
            fuel(2, daysAgo = 45, odometer = 10_500.0, liters = 40.0, pricePerLiter = 5.50),
            fuel(3, daysAgo = 35, odometer = 11_000.0, liters = 40.0, pricePerLiter = 5.50),
            fuel(4, daysAgo = 20, odometer = 11_500.0, liters = 40.0, pricePerLiter = 6.20),
            fuel(5, daysAgo = 10, odometer = 12_000.0, liters = 40.0, pricePerLiter = 6.20),
            fuel(6, daysAgo = 2, odometer = 12_500.0, liters = 40.0, pricePerLiter = 6.20)
        )
        val maint = listOf(
            MaintenanceEntryEntity(
                id = 1,
                timestamp = fixedNowMs - 40 * dayMs,
                odometer = 10_800.0,
                title = "Filtro de ar",
                serviceType = "PREVENTIVE",
                cost = 120.0,
                isCompleted = true
            ),
            MaintenanceEntryEntity(
                id = 2,
                timestamp = fixedNowMs - 12 * dayMs,
                odometer = 11_900.0,
                title = "Alinhamento",
                serviceType = "PREVENTIVE",
                cost = 200.0,
                isCompleted = true
            )
        )

        val hub30d = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 12_500.0),
            fuelEntries = fuels,
            maintenanceEntries = maint,
            periodFilter = DiagnosticPeriodFilter.LAST_30_DAYS,
            nowMs = fixedNowMs
        )

        val costInsight = hub30d.insights.first { it.category == HubInsightCategory.COSTS }
        val maintInsight = hub30d.insights.first { it.category == HubInsightCategory.MAINTENANCE }

        assertNotNull(hub30d.realCostReport.periodComparison)
        assertTrue(hub30d.realCostReport.periodComparison!!.previousHasData)
        assertTrue(costInsight.comparison.contains("vs."))
        assertTrue(maintInsight.comparison.contains("Período anterior equivalente"))
    }

    // 5. Impacto financeiro estimado em R$: queda gera custo extra, melhora gera economia; parciais ignorados como ciclos
    @Test
    fun consumptionFinancialImpactCalculatesExtraCostOnDropAndSavingsOnGainUsingOnlyClosedCycles() {
        // Cenário A: Queda de rendimento (referência 12.5 km/L -> recente 10.0 km/L, preço real R$ 6,00/L)
        // Baseline (3 ciclos): 500 km / 40 L = 12.5 km/L
        // Recente (2 ciclos): 400 km / 40 L = 10.0 km/L (total recente = 800 km, 80 L, R$ 480,00)
        // Litros esperados a 12.5 km/L para 800 km = 64 L -> +16 L extras * R$ 6,00 = +R$ 96,00
        // Por 1.000 km: (1000/10 - 1000/12.5) * 6 = (100 - 80) * 6 = +R$ 120,00
        val dropFuels = listOf(
            fuel(1, daysAgo = 50, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(2, daysAgo = 42, odometer = 10_500.0, liters = 40.0, pricePerLiter = 6.00), // 12.5
            fuel(3, daysAgo = 34, odometer = 11_000.0, liters = 40.0, pricePerLiter = 6.00), // 12.5
            fuel(4, daysAgo = 26, odometer = 11_500.0, liters = 40.0, pricePerLiter = 6.00), // 12.5
            fuel(5, daysAgo = 18, odometer = 11_900.0, liters = 40.0, pricePerLiter = 6.00), // 10.0 (recente)
            fuel(6, daysAgo = 10, odometer = 12_300.0, liters = 40.0, pricePerLiter = 6.00), // 10.0 (recente)
            // Abastecimento parcial em aberto após o último ciclo fechado — NÃO deve virar ciclo nem alterar o impacto!
            fuel(7, daysAgo = 3, odometer = 12_450.0, liters = 25.0, pricePerLiter = 7.50, isFullTank = false)
        )

        val dropHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 12_500.0),
            fuelEntries = dropFuels,
            nowMs = fixedNowMs
        )

        assertEquals(1, dropHub.consumptionFinancialImpacts.size)
        val dropImpact = dropHub.consumptionFinancialImpacts.first()
        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, dropImpact.fuelName)
        assertEquals(FuelFamily.GASOLINA, dropImpact.family)
        assertEquals(5, dropImpact.cyclesUsedCount) // Parcial #7 não entrou como ciclo
        assertEquals(12.5, dropImpact.baselineKmPerLiter, 1e-3)
        assertEquals(10.0, dropImpact.recentKmPerLiter, 1e-3)
        assertEquals(6.00, dropImpact.recentAvgPricePerLiter, 1e-3) // Preço R$ 7,50 do parcial não contaminou
        assertTrue(dropImpact.isAboveBaselineSpend)
        assertFalse(dropImpact.isSaving)
        assertEquals(16.0, dropImpact.extraLitersInRecentWindow, 1e-2)
        assertEquals(96.0, dropImpact.efficiencyImpactReais, 1e-2)
        assertEquals(120.0, dropImpact.efficiencyImpactPer1000KmReais, 1e-2)

        // Cenário B: Melhora de rendimento (referência 10.0 km/L -> recente 12.5 km/L, preço real R$ 6,00/L)
        // Recente (2 ciclos): 1000 km / 80 L = 12.5 km/L; esperado a 10.0 km/L = 100 L -> -20 L * 6 = -R$ 120,00
        val gainFuels = listOf(
            fuel(1, daysAgo = 50, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(2, daysAgo = 42, odometer = 10_400.0, liters = 40.0, pricePerLiter = 6.00), // 10.0
            fuel(3, daysAgo = 34, odometer = 10_800.0, liters = 40.0, pricePerLiter = 6.00), // 10.0
            fuel(4, daysAgo = 26, odometer = 11_200.0, liters = 40.0, pricePerLiter = 6.00), // 10.0
            fuel(5, daysAgo = 18, odometer = 11_700.0, liters = 40.0, pricePerLiter = 6.00), // 12.5 (recente)
            fuel(6, daysAgo = 10, odometer = 12_200.0, liters = 40.0, pricePerLiter = 6.00)  // 12.5 (recente)
        )

        val gainHub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 12_200.0),
            fuelEntries = gainFuels,
            nowMs = fixedNowMs
        )

        assertEquals(1, gainHub.consumptionFinancialImpacts.size)
        val gainImpact = gainHub.consumptionFinancialImpacts.first()
        assertTrue(gainImpact.isSaving)
        assertFalse(gainImpact.isAboveBaselineSpend)
        assertEquals(-20.0, gainImpact.extraLitersInRecentWindow, 1e-2)
        assertEquals(-120.0, gainImpact.efficiencyImpactReais, 1e-2)
        assertEquals(-120.0, gainImpact.efficiencyImpactPer1000KmReais, 1e-2)
    }

    // 6. Separação por combustível: Gasolina Comum vs. Etanol nunca misturados; ciclo misto isolado
    @Test
    fun separatesFuelsStrictlyAndExcludesMixedCyclesFromFinancialImpact() {
        val mixedHistory = listOf(
            // Bloco Gasolina Comum: 4 ciclos puros (referência 12.5 km/L -> recente 10.0 km/L)
            fuel(1, daysAgo = 90, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00, fuelType = FuelTypeCatalog.GASOLINA_COMUM),
            fuel(2, daysAgo = 82, odometer = 10_500.0, liters = 40.0, pricePerLiter = 6.00, fuelType = FuelTypeCatalog.GASOLINA_COMUM),
            fuel(3, daysAgo = 74, odometer = 11_000.0, liters = 40.0, pricePerLiter = 6.00, fuelType = FuelTypeCatalog.GASOLINA_COMUM),
            fuel(4, daysAgo = 66, odometer = 11_400.0, liters = 40.0, pricePerLiter = 6.00, fuelType = FuelTypeCatalog.GASOLINA_COMUM),
            fuel(5, daysAgo = 58, odometer = 11_800.0, liters = 40.0, pricePerLiter = 6.00, fuelType = FuelTypeCatalog.GASOLINA_COMUM),
            // Transição para Etanol (ciclo 5->6 com parcial de Gasolina no meio = ciclo MISTO, deve ser excluído)
            fuel(6, daysAgo = 52, odometer = 11_950.0, liters = 15.0, pricePerLiter = 6.00, fuelType = FuelTypeCatalog.GASOLINA_COMUM, isFullTank = false),
            fuel(7, daysAgo = 48, odometer = 12_150.0, liters = 30.0, pricePerLiter = 4.00, fuelType = FuelTypeCatalog.ETANOL, isFullTank = true),
            // Bloco Etanol: 4 ciclos puros (referência 8.0 km/L -> recente 9.0 km/L)
            fuel(8, daysAgo = 40, odometer = 12_470.0, liters = 40.0, pricePerLiter = 4.00, fuelType = FuelTypeCatalog.ETANOL),
            fuel(9, daysAgo = 32, odometer = 12_790.0, liters = 40.0, pricePerLiter = 4.00, fuelType = FuelTypeCatalog.ETANOL),
            fuel(10, daysAgo = 24, odometer = 13_150.0, liters = 40.0, pricePerLiter = 4.00, fuelType = FuelTypeCatalog.ETANOL),
            fuel(11, daysAgo = 16, odometer = 13_510.0, liters = 40.0, pricePerLiter = 4.00, fuelType = FuelTypeCatalog.ETANOL)
        )

        val hub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 13_510.0),
            fuelEntries = mixedHistory,
            nowMs = fixedNowMs
        )

        assertEquals(2, hub.consumptionFinancialImpacts.size)
        val gasImpact = hub.consumptionFinancialImpacts.firstOrNull { it.family == FuelFamily.GASOLINA }
        val ethImpact = hub.consumptionFinancialImpacts.firstOrNull { it.family == FuelFamily.ETANOL }
        assertNotNull(gasImpact)
        assertNotNull(ethImpact)

        // Gasolina teve queda -> gasto extra; Etanol teve melhora -> economia; sem contaminação cruzada!
        assertTrue(gasImpact!!.isAboveBaselineSpend)
        assertEquals(6.00, gasImpact.recentAvgPricePerLiter, 1e-3)

        assertTrue(ethImpact!!.isSaving)
        assertEquals(4.00, ethImpact.recentAvgPricePerLiter, 1e-3)
        assertTrue(hub.diagnosticSummary.excludedMixedCyclesCount >= 1)
    }

    // 7. Ausência de duplicidade de custos: linkedMaintenanceId != null e pedágio legado excluídos
    @Test
    fun preventsCostDoubleCountingForLinkedMaintenanceMirrorsAndLegacyToll() {
        val fuels = listOf(
            fuel(1, daysAgo = 25, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00), // R$ 240
            fuel(2, daysAgo = 10, odometer = 10_500.0, liters = 40.0, pricePerLiter = 6.00)  // R$ 240 -> total comb = R$ 480
        )
        val maint = listOf(
            MaintenanceEntryEntity(
                id = 50,
                timestamp = fixedNowMs - 15 * dayMs,
                odometer = 10_250.0,
                title = "Revisão Freios",
                serviceType = "PREVENTIVE",
                cost = 500.0,
                isCompleted = true
            )
        )
        val financials = listOf(
            // Espelho automático da manutenção #50 — NÃO pode ser somado novamente!
            FinancialEntryEntity(
                id = 100,
                timestamp = fixedNowMs - 15 * dayMs,
                category = "SERVICO_GERAL",
                description = "Espelho Revisão Freios",
                amount = 500.0,
                isPaid = true,
                linkedMaintenanceId = 50L
            ),
            // Categoria legada de pedágio — excluída pela regra da Etapa 6
            FinancialEntryEntity(
                id = 101,
                timestamp = fixedNowMs - 12 * dayMs,
                category = "TOLL",
                description = "Pedágio Legado",
                amount = 45.0,
                isPaid = true
            ),
            // Despesa manual legítima
            FinancialEntryEntity(
                id = 102,
                timestamp = fixedNowMs - 11 * dayMs,
                category = "PARKING",
                description = "Estacionamento",
                amount = 100.0,
                isPaid = true
            )
        )

        val hub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 10_500.0),
            fuelEntries = fuels,
            maintenanceEntries = maint,
            financialEntries = financials,
            nowMs = fixedNowMs
        )

        // Total real deve ser 480 (comb) + 500 (manut) + 100 (estacionamento) = 1.080,00 (nunca 1.580 ou 1.625)
        assertEquals(1_080.0, hub.realCostReport.periodTotalPaid, 1e-2)
        assertEquals(1, hub.linkedMaintenanceMirrorsExcludedCount)
        val costInsight = hub.insights.first { it.category == HubInsightCategory.COSTS }
        assertTrue(costInsight.dataUsed.contains("dupla contagem"))
    }

    // 8. Ausência de dados artificiais, exclusão de deletedAt != null e zero diagnósticos mecânicos
    @Test
    fun excludesSoftDeletedRecordsAndNeverMakesMechanicalDefectClaims() {
        val fuels = listOf(
            fuel(1, daysAgo = 50, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(2, daysAgo = 42, odometer = 10_500.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(3, daysAgo = 34, odometer = 11_000.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(4, daysAgo = 26, odometer = 11_500.0, liters = 40.0, pricePerLiter = 6.00),
            fuel(5, daysAgo = 18, odometer = 11_860.0, liters = 40.0, pricePerLiter = 6.00), // queda brusca 9.0 km/L
            fuel(6, daysAgo = 10, odometer = 12_220.0, liters = 40.0, pricePerLiter = 6.00), // queda brusca 9.0 km/L
            // Registro removido logicamente — deve ser excluído de todos os motores
            fuel(7, daysAgo = 4, odometer = 12_800.0, liters = 45.0, pricePerLiter = 9.99, deletedAt = fixedNowMs - dayMs)
        )
        val trips = listOf(
            workTrip(10, daysAgo = 15, startOdo = 11_500.0, endOdo = 11_700.0, deletedAt = fixedNowMs - dayMs)
        )

        val hub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = sampleVehicle(10_000.0, 12_220.0),
            fuelEntries = fuels,
            tripEntries = trips,
            nowMs = fixedNowMs
        )

        assertEquals(1, hub.deletedFuelExcludedCount)
        assertEquals(1, hub.deletedTripsExcludedCount)
        assertEquals(6, hub.refuelStats.totalRefuelsCount)
        assertEquals(0.0, hub.reconciledMileage.workKm, 1e-4) // Viagem deletada ignorada

        // Garante que nenhuma string afirma defeito mecânico
        val forbiddenMechanicalClaims = listOf(
            "defeito mecânico confirmado",
            "motor com defeito",
            "bico entupido confirmado",
            "vela queimada",
            "troque o motor",
            "pane garantida"
        )
        val allText = buildString {
            append(hub.overallHeadline).append(' ').append(hub.overallSummary).append(' ')
            hub.insights.forEach {
                append(it.conclusion).append(' ')
                append(it.recommendation).append(' ')
                append(it.comparison).append(' ')
            }
            hub.consumptionFinancialImpacts.forEach {
                append(it.summaryText).append(' ').append(it.methodologyNote).append(' ')
            }
        }.lowercase()

        forbiddenMechanicalClaims.forEach { forbidden ->
            assertFalse("Texto não pode afirmar diagnóstico mecânico: $forbidden", allText.contains(forbidden))
        }
    }

    // 9. Tratamento resiliente de valores ausentes ou inválidos (NaN, odômetro regressivo/zero, datas inválidas, categoria "1.0 Flex")
    @Test
    fun handlesInvalidAndMissingValuesGracefullyWithoutCrashingOrInventingData() {
        val corruptedFuels = listOf(
            // Categoria inválida "1.0 Flex"
            fuel(1, daysAgo = 30, odometer = 10_000.0, liters = 40.0, pricePerLiter = 6.00, fuelType = "1.0 Flex"),
            // Categoria vazia ""
            fuel(2, daysAgo = 25, odometer = 10_400.0, liters = 40.0, pricePerLiter = 6.00, fuelType = ""),
            // NaN em litros e preço
            FuelEntryEntity(
                id = 3,
                timestamp = fixedNowMs - 20 * dayMs,
                odometer = Double.NaN,
                liters = Double.NaN,
                pricePerLiter = Double.NaN,
                totalPrice = Double.NaN,
                fuelType = FuelTypeCatalog.GASOLINA_COMUM,
                isFullTank = true
            ),
            // Data inválida (timestamp = 0)
            FuelEntryEntity(
                id = 4,
                timestamp = 0L,
                odometer = 10_600.0,
                liters = 35.0,
                pricePerLiter = 6.00,
                totalPrice = 210.0,
                fuelType = FuelTypeCatalog.GASOLINA_COMUM,
                isFullTank = true
            ),
            // Odômetro regressivo
            fuel(5, daysAgo = 10, odometer = 10_500.0, liters = 30.0, pricePerLiter = 6.00),
            fuel(6, daysAgo = 5, odometer = 9_900.0, liters = 30.0, pricePerLiter = 6.00)
        )

        val invalidMaintenance = listOf(
            MaintenanceEntryEntity(
                id = 1,
                timestamp = 0L,
                odometer = -100.0,
                title = "Registro corrompido",
                serviceType = "PREVENTIVE",
                cost = Double.NaN,
                isCompleted = true
            )
        )

        val hub = AutovexIntelligenceHubEngine.evaluate(
            vehicle = null,
            fuelEntries = corruptedFuels,
            maintenanceEntries = invalidMaintenance,
            nowMs = fixedNowMs
        )

        assertEquals(6, hub.insights.size)
        assertTrue(hub.consumptionFinancialImpacts.isEmpty())
        assertTrue(hub.refuelStats.invalidEntriesExcludedCount >= 3)
        assertEquals(0, hub.maintenanceCompletedInPeriodCount)
        assertEquals(0.0, hub.maintenanceTotalSpentInPeriod, 1e-6)
        assertTrue(hub.realCostReport.periodTotalPaid.isFinite())
    }
}
