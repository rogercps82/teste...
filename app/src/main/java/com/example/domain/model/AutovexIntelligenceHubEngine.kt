package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.TripEntryEntity
import java.util.Calendar
import kotlin.math.abs

enum class HubInsightCategory(val label: String, val shortLabel: String) {
    CONSUMPTION("Combustível & Consumo", "Consumo"),
    FREQUENCY("Frequência Temporal", "Frequência"),
    MILEAGE("Quilometragem Reconciliada", "Quilometragem"),
    COSTS("Custos Reais", "Custos"),
    MAINTENANCE("Manutenção", "Manutenção"),
    EVOLUTION("Tendências & Evolução", "Evolução")
}

enum class HubInsightConfidence(val label: String) {
    HIGH("Alta"),
    MODERATE("Moderada"),
    LOW("Baixa"),
    INSUFFICIENT("Insuficiente")
}

enum class HubInsightTone {
    POSITIVE,
    NEUTRAL,
    ATTENTION,
    ALERT,
    INSUFFICIENT
}

/**
 * Impacto financeiro estimado (em R$) associado exclusivamente a ciclos fechados válidos
 * de um mesmo combustível, comparando a janela recente com a própria referência histórica
 * do veículo.
 *
 * Regras:
 * - Nunca trata abastecimentos parciais como ciclos fechados.
 * - Nunca mistura combustíveis distintos.
 * - Nunca inventa preços (utiliza apenas preços reais pagos nos ciclos fechados).
 * - Nunca afirma defeito mecânico.
 */
data class ConsumptionFinancialImpact(
    val fuelName: String,
    val family: FuelFamily?,
    val cyclesUsedCount: Int,
    val recentCyclesCount: Int,
    val baselineCyclesCount: Int,
    val recentDistanceKm: Double,
    val baselineKmPerLiter: Double,
    val recentKmPerLiter: Double,
    val kmLDeltaPercent: Double,
    val recentAvgPricePerLiter: Double,
    val baselineCostPerKm: Double,
    val recentCostPerKm: Double,
    val extraLitersInRecentWindow: Double,
    val efficiencyImpactReais: Double,
    val totalCostImpactReais: Double,
    val efficiencyImpactPer1000KmReais: Double,
    val totalImpactPer1000KmReais: Double,
    val isSaving: Boolean,
    val isAboveBaselineSpend: Boolean,
    val confidence: HubInsightConfidence,
    val periodLabel: String,
    val summaryText: String,
    val methodologyNote: String
)

/**
 * Insight estruturado da Central Unificada AUTOVEX Intelligence.
 * Apresenta sempre os 5 blocos obrigatórios:
 * 1. Conclusão
 * 2. Dados utilizados
 * 3. Comparação
 * 4. Confiança
 * 5. Recomendação
 */
data class HubInsightCardModel(
    val id: String,
    val category: HubInsightCategory,
    val title: String,
    val tone: HubInsightTone,
    val headlineMetric: String,
    val conclusion: String,
    val dataUsed: String,
    val comparison: String,
    val confidence: HubInsightConfidence,
    val confidenceReason: String,
    val recommendation: String,
    val supportingMetrics: List<Pair<String, String>> = emptyList()
)

data class AutovexIntelligenceHubReport(
    val periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val periodLabel: String = DiagnosticPeriodFilter.ALL.label,
    val fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val availableFuels: List<String> = emptyList(),
    val overallHeadline: String = "Central AUTOVEX Intelligence",
    val overallSummary: String = "Consolidação estatística baseada exclusivamente nos registros reais do veículo.",
    val overallConfidence: HubInsightConfidence = HubInsightConfidence.INSUFFICIENT,
    val insights: List<HubInsightCardModel> = emptyList(),
    val consumptionFinancialImpacts: List<ConsumptionFinancialImpact> = emptyList(),
    val diagnosticSummary: ConsumptionDiagnosticReport = ConsumptionDiagnosticReport(),
    val refuelStats: FuelRefuelStatsReport = FuelRefuelStatsReport(),
    val refuelFrequency: RefuelFrequencyReport = RefuelFrequencyReport(),
    val reconciledMileage: MileageReconciliationResult = MileageReconciliationResult(),
    val realCostReport: RealCostAnalysisReport = RealCostAnalysisReport(),
    val evolutionHistory: VehicleEvolutionHistoryReport = VehicleEvolutionHistoryReport(),
    val maintenanceOverdueCount: Int = 0,
    val maintenanceUpcomingCount: Int = 0,
    val maintenanceConfiguredPlansCount: Int = 0,
    val maintenanceCompletedInPeriodCount: Int = 0,
    val maintenanceTotalSpentInPeriod: Double = 0.0,
    val deletedFuelExcludedCount: Int = 0,
    val deletedTripsExcludedCount: Int = 0,
    val linkedMaintenanceMirrorsExcludedCount: Int = 0
)

/**
 * Motor puro, determinístico e 100% offline da Central Unificada AUTOVEX Intelligence
 * (AUTOVEX 2.0 — Etapa 2-G).
 *
 * Princípios inegociáveis:
 * - Consome exclusivamente os motores existentes já validados (AutovexIntelligenceEngine,
 *   FuelRefuelStatsEngine, RefuelFrequencyEngine, MileageReconciliationEngine,
 *   RealVehicleCostEngine, MaintenanceDomainUtils, VehicleEvolutionHistoryEngine).
 * - Não recalcula nem altera as regras dos motores de origem.
 * - Não cria viagens, abastecimentos, custos, receitas, reembolsos ou preços artificiais.
 * - Não afirma defeitos mecânicos nem extrapola além da amostra real disponível.
 * - Respeita deletedAt == null e evita dupla contagem financeira (linkedMaintenanceId != null).
 */
object AutovexIntelligenceHubEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val EPS = 1e-6

    fun evaluate(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        tripEntries: List<TripEntryEntity> = emptyList(),
        maintenanceEntries: List<MaintenanceEntryEntity> = emptyList(),
        maintenancePlans: List<MaintenancePlanEntity> = emptyList(),
        financialEntries: List<FinancialEntryEntity> = emptyList(),
        periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        nowMs: Long = System.currentTimeMillis(),
        precomputedDiagnostic: ConsumptionDiagnosticReport? = null,
        precomputedEvolutionHistory: VehicleEvolutionHistoryReport? = null
    ): AutovexIntelligenceHubReport {
        val deletedFuelExcluded = fuelEntries.count { it.deletedAt != null }
        val deletedTripsExcluded = tripEntries.count { it.deletedAt != null }

        val activeFuel = fuelEntries.filter { it.deletedAt == null }
        val activeTrips = tripEntries.filter { it.deletedAt == null }
        val activeMaintenance = maintenanceEntries.filter { it.deletedAt == null }
        val activePlans = maintenancePlans.filter { it.deletedAt == null }
        val activeFinancial = financialEntries.filter { it.deletedAt == null }

        val (rangeStartMs, rangeEndMs) = resolvePeriodBounds(periodFilter, nowMs)
        val mappedRealCostPeriod = mapToRealCostPeriod(periodFilter)

        // 1. Diagnóstico de consumo (reutiliza motor existente)
        val diagnostic = precomputedDiagnostic ?: AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = activeFuel,
            fuelFilter = fuelFilter,
            periodFilter = periodFilter,
            nowMs = nowMs
        )

        // 2. Estatísticas de abastecimentos por combustível e família (Etapa 2-E)
        val refuelStats = FuelRefuelStatsEngine.consolidate(
            entries = fuelEntries,
            periodLabel = periodFilter.label,
            rangeStartMs = rangeStartMs,
            rangeEndMs = rangeEndMs
        )

        // 3. Análise temporal e frequência de abastecimentos (Etapa 2-F)
        val refuelFrequency = RefuelFrequencyEngine.analyze(
            entries = fuelEntries,
            periodLabel = periodFilter.label,
            rangeStartMs = rangeStartMs,
            rangeEndMs = rangeEndMs
        )

        // 4. Quilometragem pessoal e de trabalho reconciliada (Etapas 2-A / 2-B / 2-C)
        val fullReconciliation = MileageReconciliationEngine.reconcile(
            vehicle = vehicle,
            fuelEntries = activeFuel,
            tripEntries = activeTrips,
            maintenanceEntries = activeMaintenance
        )
        val reconciledMileage = if (periodFilter == DiagnosticPeriodFilter.ALL) {
            fullReconciliation
        } else {
            MileageReconciliationEngine.reconcileForPeriod(
                fullResult = fullReconciliation,
                tripEntries = activeTrips,
                rangeStartMs = rangeStartMs,
                rangeEndMs = rangeEndMs
            )
        }

        // 5. Custos reais do veículo sem dupla contagem (Etapa 6)
        val realCostReport = RealVehicleCostEngine.evaluate(
            fuelEntries = activeFuel,
            maintenanceEntries = activeMaintenance,
            financialEntries = activeFinancial,
            periodFilter = mappedRealCostPeriod,
            nowMs = nowMs
        )

        // 6. Evolução histórica do veículo (Etapa 8)
        val evolutionHistory = precomputedEvolutionHistory ?: AutovexIntelligenceEngine.evaluateVehicleEvolutionHistory(
            vehicle = vehicle,
            fuelEntries = activeFuel,
            maintenanceEntries = activeMaintenance,
            financialEntries = activeFinancial,
            periodFilter = mappedRealCostPeriod,
            fuelFilter = fuelFilter,
            compareMode = EvolutionCompareMode.EQUIVALENT_PREVIOUS,
            nowMs = nowMs
        )

        // 7. Manutenção: status de planos preventivos + histórico concluído no período
        val currentOdometer = resolveEffectiveOdometer(vehicle, activeFuel, activeMaintenance)
        val planSnapshots = activePlans.map { plan ->
            MaintenanceDomainUtils.evaluatePlanStatus(
                plan = plan,
                currentVehicleKm = currentOdometer,
                nowMillis = nowMs
            )
        }
        val overduePlans = planSnapshots.filter { it.status == MaintenanceDueStatus.OVERDUE }
        val upcomingPlans = planSnapshots.filter { it.status == MaintenanceDueStatus.UPCOMING }
        val configuredPlans = planSnapshots.filter { it.status != MaintenanceDueStatus.NOT_CONFIGURED }

        val completedMaintenanceAll = activeMaintenance.filter {
            it.isCompleted && it.cost.isFinite() && it.cost >= 0.0 && RefuelFrequencyEngine.isValidTimestamp(it.timestamp)
        }
        val completedMaintenanceInPeriod = completedMaintenanceAll.filter { entry ->
            (rangeStartMs == null || entry.timestamp >= rangeStartMs) &&
                (rangeEndMs == null || entry.timestamp <= rangeEndMs)
        }
        val maintenanceTotalSpentInPeriod = completedMaintenanceInPeriod.sumOf { it.cost }

        // 8. Impacto financeiro estimado do consumo em R$ (isolado por combustível, somente ciclos fechados)
        val consumptionFinancialImpacts = computeConsumptionFinancialImpacts(diagnostic)

        // 9. Construção dos 6 insights estruturados (Conclusão, Dados utilizados, Comparação, Confiança, Recomendação)
        val insights = listOf(
            buildConsumptionInsight(
                diagnostic = diagnostic,
                refuelStats = refuelStats,
                impacts = consumptionFinancialImpacts,
                periodLabel = periodFilter.label
            ),
            buildFrequencyInsight(
                frequency = refuelFrequency,
                periodLabel = periodFilter.label
            ),
            buildMileageInsight(
                reconciliation = reconciledMileage,
                periodLabel = periodFilter.label
            ),
            buildRealCostInsight(
                costReport = realCostReport,
                periodLabel = periodFilter.label
            ),
            buildMaintenanceInsight(
                configuredPlans = configuredPlans,
                overduePlans = overduePlans,
                upcomingPlans = upcomingPlans,
                completedInPeriod = completedMaintenanceInPeriod,
                completedAll = completedMaintenanceAll,
                periodFilter = periodFilter,
                rangeStartMs = rangeStartMs,
                rangeEndMs = rangeEndMs
            ),
            buildEvolutionInsight(
                evolution = evolutionHistory,
                periodLabel = periodFilter.label
            )
        )

        val (overallHeadline, overallSummary, overallConfidence) = buildOverallSummary(
            insights = insights,
            impacts = consumptionFinancialImpacts,
            overdueMaintenanceCount = overduePlans.size,
            periodLabel = periodFilter.label
        )

        val availableFuels = (diagnostic.availableFuels + refuelStats.activeSubtypes.map { it.displayName })
            .distinctBy { ChartsAdvancedAnalytics.fuelKey(it) }
            .sorted()

        return AutovexIntelligenceHubReport(
            periodFilter = periodFilter,
            periodLabel = periodFilter.label,
            fuelFilter = fuelFilter,
            availableFuels = availableFuels,
            overallHeadline = overallHeadline,
            overallSummary = overallSummary,
            overallConfidence = overallConfidence,
            insights = insights,
            consumptionFinancialImpacts = consumptionFinancialImpacts,
            diagnosticSummary = diagnostic,
            refuelStats = refuelStats,
            refuelFrequency = refuelFrequency,
            reconciledMileage = reconciledMileage,
            realCostReport = realCostReport,
            evolutionHistory = evolutionHistory,
            maintenanceOverdueCount = overduePlans.size,
            maintenanceUpcomingCount = upcomingPlans.size,
            maintenanceConfiguredPlansCount = configuredPlans.size,
            maintenanceCompletedInPeriodCount = completedMaintenanceInPeriod.size,
            maintenanceTotalSpentInPeriod = maintenanceTotalSpentInPeriod,
            deletedFuelExcludedCount = deletedFuelExcluded,
            deletedTripsExcludedCount = deletedTripsExcluded,
            linkedMaintenanceMirrorsExcludedCount = realCostReport.linkedMaintenanceMirrorsExcludedCount
        )
    }

    /**
     * Calcula o impacto financeiro estimado em reais (R$) estritamente a partir dos ciclos fechados
     * válidos de cada combustível avaliado em [diagnosticReport].
     *
     * Nunca utiliza parciais em aberto, nunca mistura combustíveis e nunca inventa preços.
     */
    fun computeConsumptionFinancialImpacts(
        diagnosticReport: ConsumptionDiagnosticReport
    ): List<ConsumptionFinancialImpact> {
        val candidateReports = when {
            diagnosticReport.perFuelReports.isNotEmpty() -> diagnosticReport.perFuelReports
            !ChartsAdvancedAnalytics.isAllFilter(diagnosticReport.selectedFuelFilter) -> listOf(diagnosticReport)
            else -> emptyList()
        }

        val impacts = mutableListOf<ConsumptionFinancialImpact>()
        for (fuelReport in candidateReports) {
            if (fuelReport.severity == DiagnosticSeverity.INSUFFICIENT_DATA) continue
            if (fuelReport.analyzedCyclesCount < AutovexIntelligenceEngine.MIN_CYCLES_FOR_HISTORICAL_COMPARISON) continue

            val snapshots = fuelReport.cycleSnapshots.filter { snap ->
                snap.distanceKm.isFinite() && snap.distanceKm > EPS &&
                    snap.totalLiters.isFinite() && snap.totalLiters > EPS &&
                    snap.totalCost.isFinite() && snap.totalCost > EPS &&
                    snap.kmPerLiter.isFinite() && snap.kmPerLiter > EPS
            }
            val recentSnapshots = snapshots.filter { it.isRecentWindow }
            val baselineSnapshots = snapshots.filter { !it.isRecentWindow }

            if (recentSnapshots.size < 2 || baselineSnapshots.size < 2) continue

            val recentDistanceKm = recentSnapshots.sumOf { it.distanceKm }
            val recentLiters = recentSnapshots.sumOf { it.totalLiters }
            val recentTotalCost = recentSnapshots.sumOf { it.totalCost }

            val baselineDistanceKm = baselineSnapshots.sumOf { it.distanceKm }
            val baselineLiters = baselineSnapshots.sumOf { it.totalLiters }
            val baselineTotalCost = baselineSnapshots.sumOf { it.totalCost }

            if (recentDistanceKm <= EPS || recentLiters <= EPS || baselineDistanceKm <= EPS || baselineLiters <= EPS) {
                continue
            }

            val baselineKmL = baselineDistanceKm / baselineLiters
            val recentKmL = recentDistanceKm / recentLiters
            val recentAvgPricePerLiter = recentTotalCost / recentLiters
            val baselineCostPerKm = baselineTotalCost / baselineDistanceKm
            val recentCostPerKm = recentTotalCost / recentDistanceKm

            if (!baselineKmL.isFinite() || baselineKmL <= EPS ||
                !recentKmL.isFinite() || recentKmL <= EPS ||
                !recentAvgPricePerLiter.isFinite() || recentAvgPricePerLiter <= EPS
            ) {
                continue
            }

            val kmLDeltaPercent = ((recentKmL - baselineKmL) / baselineKmL) * 100.0
            val expectedLitersAtBaseline = recentDistanceKm / baselineKmL
            val extraLiters = recentLiters - expectedLitersAtBaseline

            // Impacto isolado da variação de consumo (km/L) valorado ao preço real pago nos ciclos recentes
            val efficiencyImpactReais = extraLiters * recentAvgPricePerLiter
            // Impacto total observado de R$/km (combinando rendimento + variação de preço por litro)
            val totalCostImpactReais = (recentCostPerKm - baselineCostPerKm) * recentDistanceKm

            val efficiencyImpactPer1000Km = ((1000.0 / recentKmL) - (1000.0 / baselineKmL)) * recentAvgPricePerLiter
            val totalImpactPer1000Km = (recentCostPerKm - baselineCostPerKm) * 1000.0

            val isSaving = efficiencyImpactReais < -0.01
            val isAboveBaselineSpend = efficiencyImpactReais > 0.01

            val cv = fuelReport.variationCoefficientPercent
            val confidence = when {
                snapshots.size >= 6 && (cv == null || cv <= 12.0) -> HubInsightConfidence.HIGH
                snapshots.size >= 4 && (cv == null || cv <= 18.0) -> HubInsightConfidence.MODERATE
                else -> HubInsightConfidence.LOW
            }

            val fuelName = fuelReport.selectedFuelFilter
            val family = FuelRefuelStatsEngine.classifyFuelType(fuelName)?.family

            val summaryText = when {
                isAboveBaselineSpend -> {
                    "Nos ${recentSnapshots.size} ciclos fechados recentes com $fuelName " +
                        "(${Formatters.formatNumber(recentDistanceKm, 0)} km), o rendimento de " +
                        "${Formatters.formatNumber(recentKmL, 2)} km/L frente à referência histórica de " +
                        "${Formatters.formatNumber(baselineKmL, 2)} km/L representou cerca de " +
                        "+${Formatters.formatCurrency(abs(efficiencyImpactReais))} " +
                        "(+${Formatters.formatNumber(abs(extraLiters), 1)} L ao preço real médio de " +
                        "${Formatters.formatCurrency(recentAvgPricePerLiter)}/L), equivalente a " +
                        "+${Formatters.formatCurrency(abs(efficiencyImpactPer1000Km))} a cada 1.000 km."
                }
                isSaving -> {
                    "Nos ${recentSnapshots.size} ciclos fechados recentes com $fuelName " +
                        "(${Formatters.formatNumber(recentDistanceKm, 0)} km), o ganho de rendimento para " +
                        "${Formatters.formatNumber(recentKmL, 2)} km/L frente à referência de " +
                        "${Formatters.formatNumber(baselineKmL, 2)} km/L representou economia estimada de " +
                        "${Formatters.formatCurrency(abs(efficiencyImpactReais))} " +
                        "(-${Formatters.formatNumber(abs(extraLiters), 1)} L ao preço real de " +
                        "${Formatters.formatCurrency(recentAvgPricePerLiter)}/L), equivalente a " +
                        "${Formatters.formatCurrency(abs(efficiencyImpactPer1000Km))} a cada 1.000 km."
                }
                else -> {
                    "Nos ${recentSnapshots.size} ciclos fechados recentes com $fuelName, o consumo permaneceu " +
                        "alinhado à referência histórica (${Formatters.formatNumber(recentKmL, 2)} km/L vs. " +
                        "${Formatters.formatNumber(baselineKmL, 2)} km/L), sem impacto financeiro relevante atribuível à eficiência."
                }
            }

            val methodologyNote = "Cálculo estatístico sobre ${snapshots.size} ciclo(s) fechado(s) puro(s) de $fuelName " +
                "(${baselineSnapshots.size} de referência vs. ${recentSnapshots.size} recentes), usando apenas preços reais pagos. " +
                "Abastecimentos parciais em aberto e ciclos mistos não entram nesta conta; não caracteriza diagnóstico mecânico."

            impacts.add(
                ConsumptionFinancialImpact(
                    fuelName = fuelName,
                    family = family,
                    cyclesUsedCount = snapshots.size,
                    recentCyclesCount = recentSnapshots.size,
                    baselineCyclesCount = baselineSnapshots.size,
                    recentDistanceKm = recentDistanceKm,
                    baselineKmPerLiter = baselineKmL,
                    recentKmPerLiter = recentKmL,
                    kmLDeltaPercent = kmLDeltaPercent,
                    recentAvgPricePerLiter = recentAvgPricePerLiter,
                    baselineCostPerKm = baselineCostPerKm,
                    recentCostPerKm = recentCostPerKm,
                    extraLitersInRecentWindow = extraLiters,
                    efficiencyImpactReais = efficiencyImpactReais,
                    totalCostImpactReais = totalCostImpactReais,
                    efficiencyImpactPer1000KmReais = efficiencyImpactPer1000Km,
                    totalImpactPer1000KmReais = totalImpactPer1000Km,
                    isSaving = isSaving,
                    isAboveBaselineSpend = isAboveBaselineSpend,
                    confidence = confidence,
                    periodLabel = fuelReport.periodLabel,
                    summaryText = summaryText,
                    methodologyNote = methodologyNote
                )
            )
        }

        return impacts.sortedByDescending { abs(it.efficiencyImpactReais) }
    }

    private fun buildConsumptionInsight(
        diagnostic: ConsumptionDiagnosticReport,
        refuelStats: FuelRefuelStatsReport,
        impacts: List<ConsumptionFinancialImpact>,
        periodLabel: String
    ): HubInsightCardModel {
        val totalRefuels = refuelStats.totalRefuelsCount
        val closedCycles = diagnostic.analyzedCyclesCount
        val primaryImpact = impacts.firstOrNull()

        if (diagnostic.severity == DiagnosticSeverity.INSUFFICIENT_DATA ||
            closedCycles < AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC
        ) {
            val dataUsed = buildString {
                append("$totalRefuels abastecimento(s) registrado(s) (${refuelStats.fullTankRefuelsCount} completo(s), ${refuelStats.partialRefuelsCount} parcial(is))")
                append(" e $closedCycles ciclo(s) fechado(s) puro(s) no recorte $periodLabel.")
                if (diagnostic.excludedMixedCyclesCount > 0) {
                    append(" ${diagnostic.excludedMixedCyclesCount} ciclo(s) misto(s) isolado(s) foram excluídos da média por combustível.")
                }
            }
            return HubInsightCardModel(
                id = "hub_consumption",
                category = HubInsightCategory.CONSUMPTION,
                title = "Combustível e Ciclos de Consumo",
                tone = HubInsightTone.INSUFFICIENT,
                headlineMetric = "$closedCycles/${AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC} ciclos fechados",
                conclusion = "Ainda não há ciclos fechados suficientes de um mesmo combustível para confirmar tendência de consumo ou impacto financeiro.",
                dataUsed = dataUsed,
                comparison = "Comparação histórica indisponível: são necessários ao menos ${AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC} ciclos fechados puros (e ${AutovexIntelligenceEngine.MIN_CYCLES_FOR_HISTORICAL_COMPARISON} para comparar janela recente vs. referência).",
                confidence = HubInsightConfidence.INSUFFICIENT,
                confidenceReason = "Amostra abaixo do mínimo estatístico de ${AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC} ciclos fechados por combustível; parciais nunca são convertidos em ciclos.",
                recommendation = "Continue registrando abastecimentos completos de forma sequencial mantendo o odômetro atualizado para formar sua referência própria.",
                supportingMetrics = listOf(
                    "Abastecimentos" to "$totalRefuels",
                    "Ciclos fechados" to "$closedCycles",
                    "Litros no período" to Formatters.formatLiters(refuelStats.totalLiters),
                    "Gasto combustível" to Formatters.formatCurrency(refuelStats.totalSpent)
                )
            )
        }

        val tone = when {
            diagnostic.severity == DiagnosticSeverity.ALERT -> HubInsightTone.ALERT
            diagnostic.severity == DiagnosticSeverity.ATTENTION -> HubInsightTone.ATTENTION
            diagnostic.isPositiveTrend -> HubInsightTone.POSITIVE
            else -> HubInsightTone.NEUTRAL
        }

        val confidence = when {
            closedCycles >= 6 && (diagnostic.variationCoefficientPercent == null || diagnostic.variationCoefficientPercent <= 12.0) ->
                HubInsightConfidence.HIGH
            closedCycles >= 4 && (diagnostic.variationCoefficientPercent == null || diagnostic.variationCoefficientPercent <= 18.0) ->
                HubInsightConfidence.MODERATE
            else -> HubInsightConfidence.LOW
        }

        val confidenceReason = when (confidence) {
            HubInsightConfidence.HIGH -> "Base sólida de $closedCycles ciclos fechados puros com baixa dispersão entre medições."
            HubInsightConfidence.MODERATE -> "Base de $closedCycles ciclos fechados puros suficiente para comparação entre janelas, ainda sensível a variações de trajeto."
            HubInsightConfidence.LOW -> "Amostra reduzida ($closedCycles ciclos) ou oscilação elevada entre ciclos (CV ${diagnostic.variationCoefficientPercent?.let { Formatters.formatNumber(it, 1) + "%" } ?: "--"})."
            HubInsightConfidence.INSUFFICIENT -> "Amostra insuficiente."
        }

        val headlineMetric = when {
            primaryImpact != null && primaryImpact.isAboveBaselineSpend ->
                "+${Formatters.formatCurrency(abs(primaryImpact.efficiencyImpactReais))} (${Formatters.formatSignedPercent(primaryImpact.kmLDeltaPercent)})"
            primaryImpact != null && primaryImpact.isSaving ->
                "-${Formatters.formatCurrency(abs(primaryImpact.efficiencyImpactReais))} (${Formatters.formatSignedPercent(primaryImpact.kmLDeltaPercent)})"
            diagnostic.recentAvgKmPerLiter != null ->
                "${Formatters.formatNumber(diagnostic.recentAvgKmPerLiter, 2)} km/L"
            diagnostic.historicalAvgKmPerLiter != null ->
                "${Formatters.formatNumber(diagnostic.historicalAvgKmPerLiter, 2)} km/L"
            else -> "$closedCycles ciclos"
        }

        val conclusion = buildString {
            append(diagnostic.summaryTitle)
            append(". ")
            if (primaryImpact != null) {
                append(primaryImpact.summaryText)
            } else {
                append(diagnostic.summaryDescription)
            }
        }

        val fuelsSummary = refuelStats.activeFamilies.joinToString(", ") {
            "${it.displayName} (${it.refuelCount})"
        }.ifBlank { "sem família classificada" }

        val dataUsed = buildString {
            append("$closedCycles ciclo(s) fechado(s) puro(s) no recorte ${diagnostic.periodLabel}; ")
            append("$totalRefuels abastecimento(s) no total ($fuelsSummary), somando ${Formatters.formatLiters(refuelStats.totalLiters)} e ${Formatters.formatCurrency(refuelStats.totalSpent)}.")
            if (diagnostic.excludedMixedCyclesCount > 0) {
                append(" ${diagnostic.excludedMixedCyclesCount} ciclo(s) misto(s) excluído(s).")
            }
        }

        val comparison = when {
            primaryImpact != null -> {
                "${primaryImpact.fuelName}: recente ${Formatters.formatNumber(primaryImpact.recentKmPerLiter, 2)} km/L vs. " +
                    "referência ${Formatters.formatNumber(primaryImpact.baselineKmPerLiter, 2)} km/L " +
                    "(${Formatters.formatSignedPercent(primaryImpact.kmLDeltaPercent)}). " +
                    "Custo/km: R$ ${Formatters.formatNumber(primaryImpact.recentCostPerKm, 2)} vs. R$ ${Formatters.formatNumber(primaryImpact.baselineCostPerKm, 2)}."
            }
            diagnostic.historicalAvgKmPerLiter != null && diagnostic.recentAvgKmPerLiter != null -> {
                "Média recente de ${Formatters.formatNumber(diagnostic.recentAvgKmPerLiter, 2)} km/L contra média histórica de " +
                    "${Formatters.formatNumber(diagnostic.historicalAvgKmPerLiter, 2)} km/L " +
                    "(${diagnostic.deltaPercent?.let { Formatters.formatSignedPercent(it) } ?: "--"})."
            }
            diagnostic.comparativeSummary != null -> diagnostic.comparativeSummary
            else -> "Tendência observada: ${diagnostic.trendType.label} — ${diagnostic.trendSummary}"
        }

        val recommendation = when (diagnostic.severity) {
            DiagnosticSeverity.ALERT ->
                "Acompanhe os próximos 2 ciclos fechados com o mesmo combustível e observe fatores operacionais (trajeto urbano/rodoviário, ar-condicionado, calibragem de pneus e posto utilizado). Esta leitura é estatística e não confirma falha mecânica."
            DiagnosticSeverity.ATTENTION ->
                "Monitore a evolução nos próximos ciclos fechados comparando posto, preço por litro e perfil de uso antes de concluir mudança de padrão."
            DiagnosticSeverity.NORMAL ->
                if (diagnostic.isPositiveTrend) {
                    "O padrão recente está favorável em relação ao seu histórico; mantenha os registros completos para preservar a referência."
                } else {
                    "O consumo segue estável frente ao histórico próprio; continue mantendo abastecimentos completos e separados por combustível."
                }
            DiagnosticSeverity.INSUFFICIENT_DATA ->
                "Registre ao menos ${AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC} ciclos fechados do mesmo combustível."
        }

        val metrics = mutableListOf<Pair<String, String>>()
        metrics.add("Ciclos fechados" to "$closedCycles")
        metrics.add("Abastecimentos" to "$totalRefuels")
        diagnostic.historicalAvgKmPerLiter?.let {
            metrics.add("Média histórica" to "${Formatters.formatNumber(it, 2)} km/L")
        }
        primaryImpact?.let {
            val sign = if (it.efficiencyImpactPer1000KmReais > 0.01) "+" else if (it.efficiencyImpactPer1000KmReais < -0.01) "-" else ""
            metrics.add("Impacto / 1.000 km" to "$sign${Formatters.formatCurrency(abs(it.efficiencyImpactPer1000KmReais))}")
        }

        return HubInsightCardModel(
            id = "hub_consumption",
            category = HubInsightCategory.CONSUMPTION,
            title = "Combustível e Ciclos de Consumo",
            tone = tone,
            headlineMetric = headlineMetric,
            conclusion = conclusion,
            dataUsed = dataUsed,
            comparison = comparison,
            confidence = confidence,
            confidenceReason = confidenceReason,
            recommendation = recommendation,
            supportingMetrics = metrics
        )
    }

    private fun buildFrequencyInsight(
        frequency: RefuelFrequencyReport,
        periodLabel: String
    ): HubInsightCardModel {
        if (!frequency.hasEnoughIntervals || frequency.averageDays == null || frequency.medianDays == null) {
            return HubInsightCardModel(
                id = "hub_frequency",
                category = HubInsightCategory.FREQUENCY,
                title = "Frequência Temporal de Abastecimentos",
                tone = HubInsightTone.INSUFFICIENT,
                headlineMetric = "${frequency.validEntriesCount} registro(s)",
                conclusion = frequency.insufficientDataMessage
                    ?: "Ainda não há intervalos suficientes entre abastecimentos para traçar o ritmo temporal.",
                dataUsed = "${frequency.validEntriesCount} abastecimento(s) válido(s) no período $periodLabel (${frequency.validIntervalsCount} intervalo(s)).",
                comparison = "Sem intervalos consecutivos suficientes para comparar média, mediana ou frequência mensal.",
                confidence = HubInsightConfidence.INSUFFICIENT,
                confidenceReason = "São necessários ao menos 2 abastecimentos válidos para medir intervalos e 3 intervalos para estimar janela estatística.",
                recommendation = "Mantenha a data e o odômetro de cada abastecimento (completo ou parcial) para acompanhar seu ritmo real de visitas ao posto.",
                supportingMetrics = listOf(
                    "Abastecimentos válidos" to "${frequency.validEntriesCount}",
                    "Intervalos" to "${frequency.validIntervalsCount}"
                )
            )
        }

        val forecast = frequency.nextWindowForecast
        val confidence = when (forecast.confidence) {
            RefuelForecastConfidence.HIGH -> HubInsightConfidence.HIGH
            RefuelForecastConfidence.MODERATE -> HubInsightConfidence.MODERATE
            RefuelForecastConfidence.LOW -> HubInsightConfidence.LOW
            RefuelForecastConfidence.INSUFFICIENT ->
                if (frequency.validIntervalsCount >= 2) HubInsightConfidence.LOW else HubInsightConfidence.INSUFFICIENT
        }

        val avgDays = frequency.averageDays
        val medianDays = frequency.medianDays
        val minDays = frequency.minDays ?: avgDays
        val maxDays = frequency.maxDays ?: avgDays

        val headlineMetric = "A cada ${Formatters.formatNumber(medianDays, 1)} dias (mediana)"

        val conclusion = buildString {
            append("No recorte $periodLabel, você abastece em mediana a cada ${Formatters.formatNumber(medianDays, 1)} dia(s) ")
            append("(média de ${Formatters.formatNumber(avgDays, 1)} dia(s)), ")
            append("com ritmo médio de ${frequency.averageRefuelsPerMonth?.let { Formatters.formatNumber(it, 1) } ?: "--"} abastecimento(s)/mês.")
            if (forecast.isAvailable && forecast.estimatedStartDateMs != null && forecast.estimatedEndDateMs != null) {
                append(" Janela estatística estimada para o próximo registro: ")
                append("${Formatters.formatShortDate(forecast.estimatedStartDateMs)} a ${Formatters.formatShortDate(forecast.estimatedEndDateMs)}.")
            }
        }

        val dataUsed = buildString {
            append("${frequency.validEntriesCount} abastecimento(s) válido(s) (${frequency.fullTankEntriesCount} completo(s), ${frequency.partialEntriesCount} parcial(is)), ")
            append("${frequency.validIntervalsCount} intervalo(s) cronológico(s) em ${frequency.monthsObservedCount} mês(es) observado(s).")
            if (frequency.distanceSummary.reliableIntervalsCount > 0 && frequency.distanceSummary.averageDistanceKm != null) {
                append(" Distância média confiável entre registros: ${Formatters.formatNumber(frequency.distanceSummary.averageDistanceKm, 0)} km (${frequency.distanceSummary.reliableIntervalsCount} intervalo(s)).")
            }
        }

        val familyComparison = if (frequency.activeFamilyStats.size >= 2) {
            frequency.activeFamilyStats.joinToString(" • ") { fam ->
                "${fam.displayName}: ${fam.medianDays?.let { Formatters.formatNumber(it, 1) + "d" } ?: "--"} (${fam.intervalCount} int.)"
            }
        } else {
            "Amplitude observada: mínimo de ${Formatters.formatNumber(minDays, 1)} dia(s) e máximo de ${Formatters.formatNumber(maxDays, 1)} dia(s) entre abastecimentos."
        }

        val confidenceReason = when (confidence) {
            HubInsightConfidence.HIGH -> "Padrão temporal consistente em ${frequency.validIntervalsCount} intervalos com baixa dispersão."
            HubInsightConfidence.MODERATE -> "Frequência observada em ${frequency.validIntervalsCount} intervalos com dispersão moderada."
            HubInsightConfidence.LOW -> "Poucos intervalos (${frequency.validIntervalsCount}) ou alta variação entre datas de abastecimento."
            HubInsightConfidence.INSUFFICIENT -> "Histórico temporal insuficiente."
        }

        val recommendation = if (forecast.isAvailable) {
            "Use a janela estimada apenas como referência estatística de planejamento financeiro; ela não mede o nível atual do tanque nem impõe abastecimento obrigatório."
        } else {
            "Com 3 ou mais intervalos registrados, a central passará a estimar uma janela estatística provável de abastecimento."
        }

        val metrics = mutableListOf(
            "Média" to "${Formatters.formatNumber(avgDays, 1)} dias",
            "Mediana" to "${Formatters.formatNumber(medianDays, 1)} dias",
            "Menor / Maior" to "${Formatters.formatNumber(minDays, 1)}d / ${Formatters.formatNumber(maxDays, 1)}d"
        )
        frequency.distanceSummary.averageDistanceKm?.let { avgKm ->
            metrics.add("Km médio/interv." to "${Formatters.formatNumber(avgKm, 0)} km")
        }

        return HubInsightCardModel(
            id = "hub_frequency",
            category = HubInsightCategory.FREQUENCY,
            title = "Frequência Temporal de Abastecimentos",
            tone = HubInsightTone.NEUTRAL,
            headlineMetric = headlineMetric,
            conclusion = conclusion,
            dataUsed = dataUsed,
            comparison = familyComparison,
            confidence = confidence,
            confidenceReason = confidenceReason,
            recommendation = recommendation,
            supportingMetrics = metrics
        )
    }

    private fun buildMileageInsight(
        reconciliation: MileageReconciliationResult,
        periodLabel: String
    ): HubInsightCardModel {
        if (!reconciliation.hasReliableBaseline || reconciliation.totalKm <= EPS) {
            return HubInsightCardModel(
                id = "hub_mileage",
                category = HubInsightCategory.MILEAGE,
                title = "Quilometragem Pessoal e de Trabalho",
                tone = HubInsightTone.INSUFFICIENT,
                headlineMetric = "Sem base de odômetro",
                conclusion = "Ainda não há ao menos dois marcos crescentes de odômetro no recorte $periodLabel para reconciliar quilometragem pessoal e de trabalho.",
                dataUsed = "${reconciliation.checkpoints.size} marco(s) de odômetro, ${reconciliation.validWorkTripsCount} deslocamento(s) de trabalho finalizado(s).",
                comparison = "Comparação de participação Trabalho vs. Pessoal disponível assim que houver deslocamento apurado entre marcos reais.",
                confidence = HubInsightConfidence.INSUFFICIENT,
                confidenceReason = "Faltam marcos de odômetro suficientes para determinar a distância total percorrida.",
                recommendation = "Mantenha o odômetro atualizado nos abastecimentos e finalize os deslocamentos de trabalho quando aplicável.",
                supportingMetrics = listOf(
                    "Marcos válidos" to "${reconciliation.checkpoints.size}",
                    "Viagens trabalho" to "${reconciliation.validWorkTripsCount}"
                )
            )
        }

        val hasErrorAnomalies = reconciliation.anomalies.any { it.severity == MileageAnomalySeverity.ERROR }
        val hasWarningAnomalies = reconciliation.anomalies.any { it.severity == MileageAnomalySeverity.WARNING }

        val confidence = when {
            hasErrorAnomalies -> HubInsightConfidence.LOW
            hasWarningAnomalies || reconciliation.intervals.size < 2 -> HubInsightConfidence.MODERATE
            else -> HubInsightConfidence.HIGH
        }

        val tone = when {
            hasErrorAnomalies -> HubInsightTone.ATTENTION
            else -> HubInsightTone.NEUTRAL
        }

        val headlineMetric = "${Formatters.formatNumber(reconciliation.totalKm, 0)} km reconciliados"

        val conclusion = buildString {
            append("No recorte $periodLabel, foram reconciliados ${Formatters.formatNumber(reconciliation.totalKm, 1)} km totais: ")
            append("${Formatters.formatNumber(reconciliation.personalKm, 1)} km de uso pessoal automático (${Formatters.formatNumber(reconciliation.personalPercentage, 1)}%) e ")
            append("${Formatters.formatNumber(reconciliation.workKm, 1)} km de trabalho (${Formatters.formatNumber(reconciliation.workPercentage, 1)}%).")
        }

        val dataUsed = buildString {
            append("${reconciliation.intervals.size} intervalo(s) de odômetro (${reconciliation.checkpoints.size} marco(s)), ")
            append("${reconciliation.validWorkTripsCount} deslocamento(s) de trabalho finalizado(s)")
            if (reconciliation.explicitPersonalTripsCount > 0) {
                append(" e ${reconciliation.explicitPersonalTripsCount} viagem(ns) pessoal(is) explícita(s) (${Formatters.formatNumber(reconciliation.explicitPersonalTripsKm, 1)} km, já contidas no pessoal sem soma duplicada).")
            } else {
                append(".")
            }
        }

        val comparison = when {
            reconciliation.workKm <= EPS ->
                "100% da quilometragem do recorte corresponde a uso pessoal automático (nenhum deslocamento de trabalho válido contabilizado no intervalo)."
            reconciliation.personalKm <= EPS ->
                "100% da quilometragem do recorte foi coberta por deslocamentos de trabalho registrados."
            reconciliation.workPercentage > reconciliation.personalPercentage ->
                "O uso de trabalho superou o uso pessoal em ${Formatters.formatNumber(reconciliation.workPercentage - reconciliation.personalPercentage, 1)} pontos percentuais."
            else ->
                "O uso pessoal automático predominou sobre o trabalho em ${Formatters.formatNumber(reconciliation.personalPercentage - reconciliation.workPercentage, 1)} pontos percentuais."
        }

        val confidenceReason = when {
            hasErrorAnomalies -> "${reconciliation.anomalies.size} anomalia(s) detectada(s) em registros de odômetro/viagens; intervalos válidos seguem matematicamente reconciliados."
            hasWarningAnomalies -> "Reconciliação íntegra com ${reconciliation.anomalies.size} aviso(s) informativo(s)/atenção (ex.: viagens em andamento ou sobreposições recortadas)."
            reconciliation.intervals.size < 2 -> "Base válida composta por 1 intervalo de odômetro."
            else -> "Reconciliação exata (trabalho + pessoal = total) sobre ${reconciliation.intervals.size} intervalos sem anomalias."
        }

        val recommendation = when {
            reconciliation.inProgressTripsCount > 0 ->
                "Há ${reconciliation.inProgressTripsCount} viagem(ns) em andamento; finalize-a(s) ao concluir o trajeto para que o trecho de trabalho seja reconciliado."
            hasErrorAnomalies ->
                "Revise os alertas de inconsistência na tela de Viagens para manter os marcos de odômetro sempre crescentes."
            else ->
                "Todo deslocamento sem registro explícito de trabalho já é contabilizado automaticamente como uso pessoal — não é necessário lançar viagens pessoais manualmente."
        }

        return HubInsightCardModel(
            id = "hub_mileage",
            category = HubInsightCategory.MILEAGE,
            title = "Quilometragem Pessoal e de Trabalho",
            tone = tone,
            headlineMetric = headlineMetric,
            conclusion = conclusion,
            dataUsed = dataUsed,
            comparison = comparison,
            confidence = confidence,
            confidenceReason = confidenceReason,
            recommendation = recommendation,
            supportingMetrics = listOf(
                "Total reconciliado" to "${Formatters.formatNumber(reconciliation.totalKm, 0)} km",
                "Pessoal auto" to "${Formatters.formatNumber(reconciliation.personalKm, 0)} km (${Formatters.formatNumber(reconciliation.personalPercentage, 0)}%)",
                "Trabalho" to "${Formatters.formatNumber(reconciliation.workKm, 0)} km (${Formatters.formatNumber(reconciliation.workPercentage, 0)}%)",
                "Viagens trabalho" to "${reconciliation.validWorkTripsCount}"
            )
        )
    }

    private fun buildRealCostInsight(
        costReport: RealCostAnalysisReport,
        periodLabel: String
    ): HubInsightCardModel {
        val totalPaid = costReport.periodTotalPaid
        val costPerKm = costReport.periodCostPerKm

        if (totalPaid <= EPS && costReport.periodPendingTotal <= EPS) {
            return HubInsightCardModel(
                id = "hub_costs",
                category = HubInsightCategory.COSTS,
                title = "Economia e Custos Reais do Veículo",
                tone = HubInsightTone.INSUFFICIENT,
                headlineMetric = "Sem gastos no período",
                conclusion = "Nenhum gasto pago de combustível, manutenção concluída ou despesa financeira foi encontrado no recorte $periodLabel.",
                dataUsed = "0 lançamento(s) pago(s) no recorte $periodLabel.",
                comparison = "Comparação de gastos e R$/km indisponível sem despesas registradas no período.",
                confidence = HubInsightConfidence.INSUFFICIENT,
                confidenceReason = "Não há lançamentos pagos neste período.",
                recommendation = "Registre abastecimentos, manutenções concluídas e despesas pagas para acompanhar o custo real total e o R$/km.",
                supportingMetrics = listOf(
                    "Total pago" to Formatters.formatCurrency(0.0),
                    "R$/km real" to "--"
                )
            )
        }

        val comp = costReport.periodComparison
        val costPerKmDelta = comp?.costPerKmDeltaPercent
        val spendDelta = comp?.deltaPercent

        val tone = when {
            costPerKmDelta != null && costPerKmDelta >= 15.0 -> HubInsightTone.ATTENTION
            costPerKmDelta != null && costPerKmDelta <= -8.0 -> HubInsightTone.POSITIVE
            else -> HubInsightTone.NEUTRAL
        }

        val confidence = when {
            costReport.periodHasSufficientData && costReport.periodOdometerPointsCount >= 4 -> HubInsightConfidence.HIGH
            costReport.periodHasSufficientData -> HubInsightConfidence.MODERATE
            else -> HubInsightConfidence.LOW
        }

        val headlineMetric = costPerKm?.let {
            "R$ ${Formatters.formatNumber(it, 2)}/km"
        } ?: Formatters.formatCurrency(totalPaid)

        val topCatText = costReport.topCostCategory?.let {
            " A maior parcela foi ${it.label} (${Formatters.formatCurrency(it.amount)}, ${Formatters.formatNumber(it.sharePercent, 1)}%)."
        }.orEmpty()

        val conclusion = buildString {
            append("Total pago real no recorte $periodLabel: ${Formatters.formatCurrency(totalPaid)}.")
            if (costPerKm != null && costReport.periodDrivenKm > EPS) {
                append(" Sobre ${Formatters.formatNumber(costReport.periodDrivenKm, 0)} km apurados, o custo real ficou em R$ ${Formatters.formatNumber(costPerKm, 2)}/km.")
            } else if (!costReport.periodInsufficientReason.isNullOrBlank()) {
                append(" Custo por km indisponível: ${costReport.periodInsufficientReason}.")
            }
            append(topCatText)
        }

        val dataUsed = buildString {
            append("Combustível ${Formatters.formatCurrency(costReport.periodFuelPaid)} (${Formatters.formatNumber(costReport.fuelSharePercent, 0)}%), ")
            append("Manutenção ${Formatters.formatCurrency(costReport.periodMaintenancePaid)} (${Formatters.formatNumber(costReport.maintenanceSharePercent, 0)}%), ")
            append("Outras despesas ${Formatters.formatCurrency(costReport.periodOtherManualPaid)} (${Formatters.formatNumber(costReport.otherSharePercent, 0)}%).")
            if (costReport.linkedMaintenanceMirrorsExcludedCount > 0) {
                append(" ${costReport.linkedMaintenanceMirrorsExcludedCount} espelho(s) financeiro(s) de manutenção excluído(s) para evitar dupla contagem.")
            }
            if (costReport.periodPendingTotal > EPS) {
                append(" Pendentes separados: ${Formatters.formatCurrency(costReport.periodPendingTotal)}.")
            }
        }

        val comparison = when {
            comp != null && comp.previousHasData -> {
                val spendPart = spendDelta?.let { Formatters.formatSignedPercent(it) } ?: "--"
                val kmPart = if (comp.currentCostPerKm != null && comp.previousCostPerKm != null && costPerKmDelta != null) {
                    " • R$/km: R$ ${Formatters.formatNumber(comp.currentCostPerKm, 2)} vs. R$ ${Formatters.formatNumber(comp.previousCostPerKm, 2)} (${Formatters.formatSignedPercent(costPerKmDelta)})."
                } else {
                    "."
                }
                "${comp.comparisonTitle}: ${Formatters.formatCurrency(comp.currentTotalPaid)} vs. ${Formatters.formatCurrency(comp.previousTotalPaid)} ($spendPart)$kmPart"
            }
            costReport.accumulatedCostPerKm != null && costPerKm != null -> {
                "Comparado ao acumulado histórico do veículo (R$ ${Formatters.formatNumber(costReport.accumulatedCostPerKm, 2)}/km em ${Formatters.formatNumber(costReport.accumulatedDrivenKm, 0)} km)."
            }
            else -> "Ainda não há período anterior equivalente com gastos pagos para comparação direta."
        }

        val confidenceReason = when (confidence) {
            HubInsightConfidence.HIGH -> "Distância compatível apurada em ${costReport.periodOdometerPointsCount} leituras de odômetro e contabilidade sem duplicidade."
            HubInsightConfidence.MODERATE -> "Gastos reais consolidados com ${costReport.periodOdometerPointsCount} leituras de odômetro no período."
            HubInsightConfidence.LOW -> "Gastos totais reais apurados, porém sem leituras suficientes de odômetro no recorte para firmar R$/km."
            HubInsightConfidence.INSUFFICIENT -> "Sem dados de custo."
        }

        val recommendation = when {
            costReport.unassociatedPaidTotal > EPS ->
                "Há ${Formatters.formatCurrency(costReport.unassociatedPaidTotal)} em gastos pagos fora da janela de odômetro do recorte; mantenha os registros de odômetro contínuos para associar todo o custo ao R$/km."
            costPerKmDelta != null && costPerKmDelta >= 15.0 ->
                "Verifique na decomposição acima se a alta no R$/km decorreu de manutenção pontual, preço de combustível ou redução de quilometragem rodada no período."
            else ->
                "Acompanhe a proporção entre combustível, manutenção e despesas fixas no módulo Financeiro para manter previsibilidade de caixa."
        }

        return HubInsightCardModel(
            id = "hub_costs",
            category = HubInsightCategory.COSTS,
            title = "Economia e Custos Reais do Veículo",
            tone = tone,
            headlineMetric = headlineMetric,
            conclusion = conclusion,
            dataUsed = dataUsed,
            comparison = comparison,
            confidence = confidence,
            confidenceReason = confidenceReason,
            recommendation = recommendation,
            supportingMetrics = listOf(
                "Total pago" to Formatters.formatCurrency(totalPaid),
                "Combustível" to "${Formatters.formatNumber(costReport.fuelSharePercent, 0)}%",
                "Manutenção" to "${Formatters.formatNumber(costReport.maintenanceSharePercent, 0)}%",
                "Outras" to "${Formatters.formatNumber(costReport.otherSharePercent, 0)}%"
            )
        )
    }

    private fun buildMaintenanceInsight(
        configuredPlans: List<MaintenancePlanStatusSnapshot>,
        overduePlans: List<MaintenancePlanStatusSnapshot>,
        upcomingPlans: List<MaintenancePlanStatusSnapshot>,
        completedInPeriod: List<MaintenanceEntryEntity>,
        completedAll: List<MaintenanceEntryEntity>,
        periodFilter: DiagnosticPeriodFilter,
        rangeStartMs: Long?,
        rangeEndMs: Long?
    ): HubInsightCardModel {
        if (configuredPlans.isEmpty() && completedInPeriod.isEmpty() && completedAll.isEmpty()) {
            return HubInsightCardModel(
                id = "hub_maintenance",
                category = HubInsightCategory.MAINTENANCE,
                title = "Manutenção Preventiva e Histórico",
                tone = HubInsightTone.INSUFFICIENT,
                headlineMetric = "Sem registros",
                conclusion = "Nenhum plano preventivo configurado ou serviço concluído foi encontrado até o momento.",
                dataUsed = "0 planos configurados e 0 serviços concluídos.",
                comparison = "Sem histórico anterior de manutenção para comparação.",
                confidence = HubInsightConfidence.INSUFFICIENT,
                confidenceReason = "Não há planos nem registros de manutenção cadastrados.",
                recommendation = "Configure os itens preventivos principais (ex.: óleo e filtros) com os intervalos definidos por você para ativar o acompanhamento por km e data.",
                supportingMetrics = listOf(
                    "Planos ativos" to "0",
                    "Serviços no período" to "0"
                )
            )
        }

        val periodSpent = completedInPeriod.sumOf { it.cost }
        val correctiveCount = completedInPeriod.count {
            it.isCorrective || it.serviceType.equals("CORRECTIVE", ignoreCase = true)
        }
        val preventiveCount = completedInPeriod.size - correctiveCount

        val tone = when {
            overduePlans.isNotEmpty() -> HubInsightTone.ALERT
            upcomingPlans.isNotEmpty() -> HubInsightTone.ATTENTION
            configuredPlans.isNotEmpty() -> HubInsightTone.POSITIVE
            else -> HubInsightTone.NEUTRAL
        }

        val confidence = when {
            configuredPlans.isNotEmpty() && completedAll.isNotEmpty() -> HubInsightConfidence.HIGH
            configuredPlans.isNotEmpty() || completedInPeriod.isNotEmpty() -> HubInsightConfidence.MODERATE
            else -> HubInsightConfidence.LOW
        }

        val headlineMetric = when {
            overduePlans.isNotEmpty() -> "${overduePlans.size} vencida(s)"
            upcomingPlans.isNotEmpty() -> "${upcomingPlans.size} próxima(s)"
            configuredPlans.isNotEmpty() -> "${configuredPlans.size} plano(s) em dia"
            else -> "${completedInPeriod.size} serviço(s) no período"
        }

        val conclusion = buildString {
            when {
                overduePlans.isNotEmpty() -> {
                    val names = overduePlans.take(2).joinToString(", ") { it.plan.name }
                    append("Existem ${overduePlans.size} item(ns) preventivo(s) vencido(s) segundo os critérios configurados ($names).")
                }
                upcomingPlans.isNotEmpty() -> {
                    val names = upcomingPlans.take(2).joinToString(", ") { it.plan.name }
                    append("Todos os planos estão sem atraso, com ${upcomingPlans.size} item(ns) próximo(s) do vencimento ($names).")
                }
                configuredPlans.isNotEmpty() -> {
                    append("Todos os ${configuredPlans.size} plano(s) preventivo(s) configurado(s) estão em dia.")
                }
                else -> {
                    append("Foram registrados ${completedInPeriod.size} serviço(s) concluído(s) no recorte ${periodFilter.label}, mas ainda não há planos preventivos configurados.")
                }
            }
            if (completedInPeriod.isNotEmpty()) {
                append(" No recorte ${periodFilter.label}: ${completedInPeriod.size} serviço(s) concluído(s) somando ${Formatters.formatCurrency(periodSpent)}.")
            }
        }

        val dataUsed = "${configuredPlans.size} plano(s) preventivo(s) configurado(s) (${overduePlans.size} vencido(s), ${upcomingPlans.size} próximo(s)) • " +
            "${completedInPeriod.size} serviço(s) concluído(s) no recorte ($preventiveCount preventivo(s)/revisão, $correctiveCount corretivo(s)), totalizando ${Formatters.formatCurrency(periodSpent)}."

        // Comparação com período anterior equivalente (quando recorte não for ALL)
        val comparison = if (rangeStartMs != null && rangeEndMs != null && rangeEndMs > rangeStartMs) {
            val span = rangeEndMs - rangeStartMs
            val prevStart = rangeStartMs - span
            val prevEntries = completedAll.filter { it.timestamp in prevStart until rangeStartMs }
            if (prevEntries.isNotEmpty()) {
                val prevSpent = prevEntries.sumOf { it.cost }
                "Período anterior equivalente: ${prevEntries.size} serviço(s) somando ${Formatters.formatCurrency(prevSpent)} vs. " +
                    "${completedInPeriod.size} serviço(s) (${Formatters.formatCurrency(periodSpent)}) no período atual."
            } else {
                "Nenhum serviço concluído registrado no período anterior equivalente; histórico total possui ${completedAll.size} serviço(s) (${Formatters.formatCurrency(completedAll.sumOf { it.cost })})."
            }
        } else {
            val totalAllSpent = completedAll.sumOf { it.cost }
            val totalCorrectiveAll = completedAll.count { it.isCorrective || it.serviceType.equals("CORRECTIVE", ignoreCase = true) }
            "Histórico consolidado: ${completedAll.size} serviço(s) concluído(s) (${completedAll.size - totalCorrectiveAll} preventivo(s)/outros, $totalCorrectiveAll corretivo(s)) somando ${Formatters.formatCurrency(totalAllSpent)}."
        }

        val confidenceReason = when (confidence) {
            HubInsightConfidence.HIGH -> "Planos preventivos configurados pelo usuário cruzados com histórico real de serviços e odômetro atual."
            HubInsightConfidence.MODERATE -> "Base parcial (apenas planos configurados ou apenas serviços pontuais registrados)."
            else -> "Poucos registros de manutenção disponíveis."
        }

        val recommendation = when {
            overduePlans.isNotEmpty() ->
                "Verifique os itens vencidos no módulo de Manutenção e registre a execução assim que realizada para atualizar os próximos prazos."
            upcomingPlans.isNotEmpty() ->
                "Programe com antecedência os serviços próximos do vencimento para evitar acúmulo de gastos no mesmo mês."
            configuredPlans.isEmpty() ->
                "Configure intervalos de km ou data nos planos preventivos para receber alertas objetivos antes do vencimento."
            else ->
                "Continue atualizando o odômetro nos abastecimentos para manter o acompanhamento preventivo sempre preciso."
        }

        return HubInsightCardModel(
            id = "hub_maintenance",
            category = HubInsightCategory.MAINTENANCE,
            title = "Manutenção Preventiva e Histórico",
            tone = tone,
            headlineMetric = headlineMetric,
            conclusion = conclusion,
            dataUsed = dataUsed,
            comparison = comparison,
            confidence = confidence,
            confidenceReason = confidenceReason,
            recommendation = recommendation,
            supportingMetrics = listOf(
                "Vencidos" to "${overduePlans.size}",
                "Próximos" to "${upcomingPlans.size}",
                "Concluídos" to "${completedInPeriod.size}",
                "Gasto período" to Formatters.formatCurrency(periodSpent)
            )
        )
    }

    private fun buildEvolutionInsight(
        evolution: VehicleEvolutionHistoryReport,
        periodLabel: String
    ): HubInsightCardModel {
        val fuelSeries = evolution.consumptionEvolutionByFuel.filter {
            it.validCyclesCount >= VehicleEvolutionHistoryEngine.MIN_CYCLES_FOR_CONSUMPTION_EVAL
        }
        val comparisonData = evolution.periodComparison
        val topInterpretation = evolution.interpretations.firstOrNull()

        if (fuelSeries.isEmpty() && !evolution.costPerKmSummary.hasReliableCostPerKm && evolution.timelineItems.isEmpty()) {
            return HubInsightCardModel(
                id = "hub_evolution",
                category = HubInsightCategory.EVOLUTION,
                title = "Tendências e Evolução Histórica",
                tone = HubInsightTone.INSUFFICIENT,
                headlineMetric = "Aguardando histórico",
                conclusion = "Ainda não há séries cronológicas suficientes de consumo ou custo/km no recorte $periodLabel para identificar evolução histórica.",
                dataUsed = "${evolution.timelineItems.size} evento(s) na linha do tempo e ${fuelSeries.size} combustível(is) com série válida.",
                comparison = "Comparação entre períodos equivalente ainda indisponível por falta de registros nos dois recortes.",
                confidence = HubInsightConfidence.INSUFFICIENT,
                confidenceReason = "Poucos ciclos fechados ou eventos cronológicos no período selecionado.",
                recommendation = "Continue alimentando abastecimentos, manutenções e despesas ao longo das próximas semanas para acompanhar a curva de evolução do veículo.",
                supportingMetrics = listOf(
                    "Séries válidas" to "${fuelSeries.size}",
                    "Eventos" to "${evolution.timelineItems.size}"
                )
            )
        }

        val tone = when (topInterpretation?.sentiment) {
            EvolutionSentiment.POSITIVE -> HubInsightTone.POSITIVE
            EvolutionSentiment.NEGATIVE -> HubInsightTone.ATTENTION
            else -> HubInsightTone.NEUTRAL
        }

        val totalCyclesInSeries = fuelSeries.sumOf { it.validCyclesCount }
        val confidence = when {
            totalCyclesInSeries >= 6 && evolution.costPerKmSummary.hasReliableCostPerKm -> HubInsightConfidence.HIGH
            totalCyclesInSeries >= 4 || (comparisonData?.isComparable == true) -> HubInsightConfidence.MODERATE
            else -> HubInsightConfidence.LOW
        }

        val headlineMetric = when {
            evolution.totalTrackedOdometerGainKm > EPS ->
                "+${Formatters.formatNumber(evolution.totalTrackedOdometerGainKm, 0)} km acompanhados"
            fuelSeries.isNotEmpty() ->
                "${fuelSeries.size} série(s) de consumo"
            else ->
                "${evolution.timelineItems.size} evento(s) reais"
        }

        val conclusion = when {
            topInterpretation != null -> "${topInterpretation.title}: ${topInterpretation.description}"
            fuelSeries.isNotEmpty() -> {
                val first = fuelSeries.first()
                "Série histórica de ${first.fuelName} acompanha ${first.validCyclesCount} ciclo(s) fechado(s) com tendência '${first.trendDirection.label}'."
            }
            else -> {
                "Linha do tempo consolidada com ${evolution.timelineItems.size} evento(s) real(is) no recorte $periodLabel."
            }
        }

        val dataUsed = buildString {
            append("${evolution.timelineItems.size} evento(s) cronológico(s), ${fuelSeries.size} combustível(is) avaliado(s) em separado ($totalCyclesInSeries ciclo(s) fechado(s))")
            if (evolution.startOdometerKm != null && evolution.endOdometerKm != null && evolution.totalTrackedOdometerGainKm > EPS) {
                append(", odômetro de ${Formatters.formatNumber(evolution.startOdometerKm, 0)} km até ${Formatters.formatNumber(evolution.endOdometerKm, 0)} km.")
            } else {
                append(".")
            }
        }

        val comparison = when {
            comparisonData != null && comparisonData.isComparable -> {
                val spendDelta = comparisonData.spendDeltaPercent?.let { Formatters.formatSignedPercent(it) } ?: "--"
                val costDelta = comparisonData.costPerKmDeltaPercent?.let { Formatters.formatSignedPercent(it) } ?: "--"
                "${comparisonData.title} (${comparisonData.periodALabel} vs. ${comparisonData.periodBLabel}): " +
                    "gasto pago $spendDelta • R$/km $costDelta."
            }
            fuelSeries.isNotEmpty() -> {
                fuelSeries.joinToString(" • ") { series ->
                    val deltaStr = series.halfShiftPercent?.let { Formatters.formatSignedPercent(it) } ?: series.trendDirection.label
                    "${series.fuelName}: $deltaStr (${series.validCyclesCount}c)"
                }
            }
            else -> "Período anterior equivalente ainda sem amostra compatível para comparação direta."
        }

        val confidenceReason = when (confidence) {
            HubInsightConfidence.HIGH -> "Série contínua com $totalCyclesInSeries ciclos fechados e apuração consistente de custo real/km."
            HubInsightConfidence.MODERATE -> "Base cronológica válida para observar direção, mas ainda em ampliação."
            HubInsightConfidence.LOW -> "Histórico parcial no recorte selecionado; consulte 'Todo histórico' para uma leitura mais ampla."
            HubInsightConfidence.INSUFFICIENT -> "Amostra insuficiente."
        }

        val recommendation = "Use a aba Evolução para inspecionar a linha do tempo completa ou comparar dois períodos personalizados lado a lado."

        val metrics = mutableListOf(
            "Km monitorado" to if (evolution.totalTrackedOdometerGainKm > EPS) "${Formatters.formatNumber(evolution.totalTrackedOdometerGainKm, 0)} km" else "--",
            "Eventos reais" to "${evolution.timelineItems.size}",
            "Séries puras" to "${fuelSeries.size}"
        )
        evolution.costPerKmSummary.periodCostPerKm?.let {
            metrics.add("R$/km período" to "R$ ${Formatters.formatNumber(it, 2)}")
        }

        return HubInsightCardModel(
            id = "hub_evolution",
            category = HubInsightCategory.EVOLUTION,
            title = "Tendências e Evolução Histórica",
            tone = tone,
            headlineMetric = headlineMetric,
            conclusion = conclusion,
            dataUsed = dataUsed,
            comparison = comparison,
            confidence = confidence,
            confidenceReason = confidenceReason,
            recommendation = recommendation,
            supportingMetrics = metrics
        )
    }

    private fun buildOverallSummary(
        insights: List<HubInsightCardModel>,
        impacts: List<ConsumptionFinancialImpact>,
        overdueMaintenanceCount: Int,
        periodLabel: String
    ): Triple<String, String, HubInsightConfidence> {
        val alertCount = insights.count { it.tone == HubInsightTone.ALERT }
        val attentionCount = insights.count { it.tone == HubInsightTone.ATTENTION }
        val sufficientCount = insights.count { it.confidence != HubInsightConfidence.INSUFFICIENT }
        val highOrModerateCount = insights.count {
            it.confidence == HubInsightConfidence.HIGH || it.confidence == HubInsightConfidence.MODERATE
        }

        val overallConfidence = when {
            sufficientCount == 0 -> HubInsightConfidence.INSUFFICIENT
            highOrModerateCount >= 4 && insights.count { it.confidence == HubInsightConfidence.HIGH } >= 2 ->
                HubInsightConfidence.HIGH
            highOrModerateCount >= 2 -> HubInsightConfidence.MODERATE
            else -> HubInsightConfidence.LOW
        }

        val headline = when {
            sufficientCount == 0 -> "Base inicial em construção"
            alertCount > 0 -> "$alertCount ponto(s) de alerta identificados"
            attentionCount > 0 -> "$attentionCount ponto(s) de atenção no período"
            else -> "Operação veicular estável"
        }

        val summary = buildString {
            append("$sufficientCount de ${insights.size} pilares com base estatística ativa no recorte $periodLabel.")
            val topExtraImpact = impacts.firstOrNull { it.isAboveBaselineSpend }
            if (topExtraImpact != null) {
                append(" Impacto estimado de consumo em ${topExtraImpact.fuelName}: +${Formatters.formatCurrency(abs(topExtraImpact.efficiencyImpactReais))} nos ciclos recentes.")
            }
            if (overdueMaintenanceCount > 0) {
                append(" $overdueMaintenanceCount plano(s) de manutenção vencido(s).")
            }
        }

        return Triple(headline, summary, overallConfidence)
    }

    internal fun resolvePeriodBounds(
        periodFilter: DiagnosticPeriodFilter,
        nowMs: Long
    ): Pair<Long?, Long?> {
        return when (periodFilter) {
            DiagnosticPeriodFilter.ALL -> null to null
            DiagnosticPeriodFilter.LAST_30_DAYS -> (nowMs - 30L * DAY_MS) to nowMs
            DiagnosticPeriodFilter.LAST_90_DAYS -> (nowMs - 90L * DAY_MS) to nowMs
            DiagnosticPeriodFilter.LAST_180_DAYS -> (nowMs - 180L * DAY_MS) to nowMs
            DiagnosticPeriodFilter.CURRENT_YEAR -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                cal.timeInMillis to nowMs
            }
        }
    }

    internal fun mapToRealCostPeriod(periodFilter: DiagnosticPeriodFilter): RealCostPeriodFilter {
        return when (periodFilter) {
            DiagnosticPeriodFilter.ALL -> RealCostPeriodFilter.ALL
            DiagnosticPeriodFilter.LAST_30_DAYS -> RealCostPeriodFilter.LAST_30_DAYS
            DiagnosticPeriodFilter.LAST_90_DAYS -> RealCostPeriodFilter.LAST_90_DAYS
            DiagnosticPeriodFilter.LAST_180_DAYS -> RealCostPeriodFilter.LAST_180_DAYS
            DiagnosticPeriodFilter.CURRENT_YEAR -> RealCostPeriodFilter.CURRENT_YEAR
        }
    }

    private fun resolveEffectiveOdometer(
        vehicle: Vehicle?,
        activeFuel: List<FuelEntryEntity>,
        activeMaintenance: List<MaintenanceEntryEntity>
    ): Double {
        val candidates = mutableListOf<Double>()
        vehicle?.currentOdometer?.takeIf { it.isFinite() && it >= 0.0 }?.let { candidates.add(it) }
        activeFuel.mapNotNull { it.odometer.takeIf { o -> o.isFinite() && o >= 0.0 } }
            .maxOrNull()?.let { candidates.add(it) }
        activeMaintenance.filter { it.isCompleted }
            .mapNotNull { it.odometer.takeIf { o -> o.isFinite() && o >= 0.0 } }
            .maxOrNull()?.let { candidates.add(it) }
        return candidates.maxOrNull() ?: 0.0
    }
}
