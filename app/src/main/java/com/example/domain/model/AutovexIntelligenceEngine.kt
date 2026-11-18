package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

enum class DiagnosticSeverity(val label: String) {
    INSUFFICIENT_DATA("Dados insuficientes"),
    NORMAL("Estabilidade"),
    ATTENTION("Atenção"),
    ALERT("Alerta de rendimento")
}

enum class DiagnosticPeriodFilter(val label: String) {
    ALL("Todo histórico"),
    LAST_30_DAYS("Últimos 30 dias"),
    LAST_90_DAYS("Últimos 90 dias"),
    LAST_180_DAYS("Últimos 180 dias"),
    CURRENT_YEAR("Ano atual")
}

enum class DiagnosticTrendType(val label: String) {
    PROGRESSIVE_IMPROVEMENT("Melhora progressiva"),
    STABLE("Estabilidade"),
    PROGRESSIVE_DROP("Queda progressiva"),
    PROGRESSIVE_COST_INCREASE("Aumento progressivo de custo/km"),
    ISOLATED_OSCILLATION("Oscilação isolada sem tendência"),
    INSUFFICIENT_DATA("Dados insuficientes")
}

data class DiagnosticCycleSnapshot(
    val cycleNumber: Int,
    val endTimestamp: Long,
    val fuelName: String,
    val stationName: String,
    val distanceKm: Double,
    val totalLiters: Double,
    val totalCost: Double,
    val kmPerLiter: Double,
    val costPerKm: Double,
    val avgPricePerLiter: Double,
    val isRecentWindow: Boolean
)

data class DiagnosticFinding(
    val id: String,
    val title: String,
    val description: String,
    val recommendation: String,
    val severity: DiagnosticSeverity,
    val fuelName: String = "",
    val observedResultText: String = "",
    val historicalReferenceText: String = "",
    val percentDifference: Double? = null,
    val cyclesUsedCount: Int = 0,
    val periodLabel: String = DiagnosticPeriodFilter.ALL.label,
    val triggerReason: String = "",
    val isPositive: Boolean = false,
    val dataBasisCycles: List<DiagnosticCycleSnapshot> = emptyList()
)

data class ConsumptionDiagnosticReport(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val selectedPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val periodLabel: String = DiagnosticPeriodFilter.ALL.label,
    val availableFuels: List<String> = emptyList(),
    val analyzedCyclesCount: Int = 0,
    val excludedMixedCyclesCount: Int = 0,
    val openPartialEntriesCount: Int = 0,
    val minimumCyclesRequired: Int = AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC,
    val historicalAvgKmPerLiter: Double? = null,
    val recentAvgKmPerLiter: Double? = null,
    val deltaPercent: Double? = null,
    val historicalAvgCostPerKm: Double? = null,
    val recentAvgCostPerKm: Double? = null,
    val costDeltaPercent: Double? = null,
    val historicalAvgPricePerLiter: Double? = null,
    val recentAvgPricePerLiter: Double? = null,
    val priceDeltaPercent: Double? = null,
    val variationCoefficientPercent: Double? = null,
    val trendType: DiagnosticTrendType = DiagnosticTrendType.INSUFFICIENT_DATA,
    val trendSummary: String = "",
    val severity: DiagnosticSeverity = DiagnosticSeverity.INSUFFICIENT_DATA,
    val isPositiveTrend: Boolean = false,
    val summaryTitle: String = "Dados insuficientes para diagnóstico",
    val summaryDescription: String = "",
    val findings: List<DiagnosticFinding> = emptyList(),
    val perFuelReports: List<ConsumptionDiagnosticReport> = emptyList(),
    val comparativeSummary: String? = null,
    val cycleSnapshots: List<DiagnosticCycleSnapshot> = emptyList()
)

enum class FinancialExpenseCategory(val id: String, val label: String) {
    IPVA("IPVA", "IPVA"),
    SEGURO("SEGURO", "Seguro"),
    LICENCIAMENTO("LICENCIAMENTO", "Licenciamento"),
    ESTACIONAMENTO("ESTACIONAMENTO", "Estacionamento"),
    MULTA("MULTA", "Multa"),
    ACESSORIO("ACESSORIO", "Acessório"),
    SERVICO_GERAL("SERVICO_GERAL", "Serviço Geral"),
    OUTROS("OUTROS", "Outros");

    companion object {
        fun fromId(raw: String?): FinancialExpenseCategory {
            val upper = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return when (upper) {
                "TAX", "IPVA" -> IPVA
                "INSURANCE", "SEGURO" -> SEGURO
                "LICENSING", "LICENCIAMENTO" -> LICENCIAMENTO
                "PARKING", "ESTACIONAMENTO" -> ESTACIONAMENTO
                "FINE", "MULTA" -> MULTA
                "ACCESSORY", "ACESSORIO" -> ACESSORIO
                "SERVICO_GERAL" -> SERVICO_GERAL
                else -> OUTROS
            }
        }
    }
}

data class CategorySpendBreakdown(
    val categoryId: String,
    val label: String,
    val totalAmount: Double,
    val entriesCount: Int,
    val sharePercent: Double
)

data class MonthlyRealCostRow(
    val monthKey: String,
    val label: String,
    val fuelCost: Double,
    val maintenanceCost: Double,
    val otherCost: Double
) {
    val totalCost: Double get() = fuelCost + maintenanceCost + otherCost
}

data class VehicleRealCostReport(
    val fuelTotal: Double = 0.0,
    val maintenanceTotal: Double = 0.0,
    val otherManualTotal: Double = 0.0,
    val otherManualPaidTotal: Double = 0.0,
    val otherManualPendingTotal: Double = 0.0,
    val totalVehicleCost: Double = 0.0,
    val drivenKm: Double = 0.0,
    val realCostPerKm: Double? = null,
    val fuelSharePercent: Double = 0.0,
    val maintenanceSharePercent: Double = 0.0,
    val otherSharePercent: Double = 0.0,
    val categoryBreakdown: List<CategorySpendBreakdown> = emptyList(),
    val monthlyConsolidated: List<MonthlyRealCostRow> = emptyList(),
    val current30DaysTotal: Double = 0.0,
    val previous30DaysTotal: Double = 0.0,
    val period30DaysDeltaPercent: Double? = null
)

enum class ForecastConfidence(val label: String) {
    ALTA("Alta confiança"),
    MEDIA("Confiança média"),
    BAIXA("Baixa confiança (1 ciclo)"),
    INDISPONIVEL("Indisponível")
}

data class FuelAutonomyEstimate(
    val fuelName: String,
    val validCyclesCount: Int,
    val avgKmPerLiter: Double,
    val recentKmPerLiter: Double,
    val avgPricePerLiter: Double?,
    val fullTankRangeKm: Double?,
    val recentFullTankRangeKm: Double?,
    val estimatedLitersForTargetTrip: Double?,
    val estimatedCostForTargetTrip: Double?,
    val confidence: ForecastConfidence
)

data class AutonomyForecastReport(
    val tankCapacityLiters: Double = 0.0,
    val isTankConfigured: Boolean = false,
    val targetDistanceKm: Double = 300.0,
    val overallAvgKmPerLiter: Double? = null,
    val overallFullTankRangeKm: Double? = null,
    val overallEstimatedLitersForTrip: Double? = null,
    val fuelEstimates: List<FuelAutonomyEstimate> = emptyList(),
    val transparencyNotes: List<String> = emptyList()
)

enum class EvolutionEventCategory(val label: String) {
    ALL("Todos"),
    FUEL_CYCLE("Consumo"),
    MAINTENANCE("Manutenção"),
    FINANCIAL("Financeiro")
}

enum class EvolutionSentiment {
    POSITIVE,
    NEUTRAL,
    NEGATIVE
}

data class EvolutionTimelineEvent(
    val id: String,
    val timestamp: Long,
    val category: EvolutionEventCategory,
    val title: String,
    val subtitle: String,
    val highlightMetric: String,
    val sentiment: EvolutionSentiment = EvolutionSentiment.NEUTRAL
)

enum class EvolutionShiftStatus(val label: String) {
    IMPROVED("Melhora recente"),
    STABLE("Estabilidade"),
    WORSE("Piora recente"),
    INSUFFICIENT("Amostra insuficiente")
}

data class VehicleEvolutionReport(
    val shiftStatus: EvolutionShiftStatus = EvolutionShiftStatus.INSUFFICIENT,
    val recent30dKmL: Double? = null,
    val previous30dKmL: Double? = null,
    val kmLShiftPercent: Double? = null,
    val recent30dCostPerKm: Double? = null,
    val previous30dCostPerKm: Double? = null,
    val timelineEvents: List<EvolutionTimelineEvent> = emptyList()
)

data class VehiclePerformanceReport(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val availableFuels: List<String> = emptyList(),
    val consumptionSeries: List<ChartDataPoint> = emptyList(),
    val historicalAvgKmL: Double? = null,
    val costPerKmSeries: List<ChartDataPoint> = emptyList(),
    val historicalAvgCostPerKm: Double? = null,
    val fuelComparison: FuelComparisonReport = FuelComparisonReport(),
    val periodRows: List<PeriodComparisonRow> = emptyList(),
    val insights: List<String> = emptyList()
)

enum class AlertCategory(val id: String, val label: String) {
    MAINTENANCE("MAINTENANCE", "Manutenção"),
    CONSUMPTION("CONSUMPTION", "Consumo"),
    COST("COST", "Custo"),
    AUTONOMY("AUTONOMY", "Autonomia")
}

enum class AlertSeverity(val id: String, val label: String) {
    INFO("INFO", "Informativo"),
    ATTENTION("ATTENTION", "Atenção"),
    CRITICAL("CRITICAL", "Crítico")
}

data class AlertEvaluationCandidate(
    val alertKey: String,
    val category: AlertCategory,
    val severity: AlertSeverity,
    val title: String,
    val description: String,
    val recommendation: String,
    val observedValue: String? = null,
    val referenceValue: String? = null,
    val differencePercent: Double? = null,
    val relatedFuel: String? = null,
    val relatedKm: Double? = null,
    val analyzedPeriod: String? = null,
    val targetModuleRoute: String? = null
)

/**
 * Motor determinístico e 100% offline de inteligência veicular do AUTOVEX 2.0.
 *
 * Princípios inegociáveis:
 * - Usa exclusivamente dados reais gravados no banco Room.
 * - Zero regras fixas arbitrárias (como regra dos 70%) e zero diagnósticos mecânicos fictícios.
 * - Respeita amostra mínima (>= 3 ciclos fechados para diagnóstico estatístico).
 * - Nunca estima combustível restante atual no tanque — autonomia utiliza apenas a capacidade total configurada.
 * - Impede dupla contagem financeira filtrando despesas manuais (`linkedMaintenanceId == null`).
 */
object AutovexIntelligenceEngine {

    /** Mínimo de ciclos fechados puros de um mesmo combustível para habilitar diagnóstico e tendência. */
    const val MIN_CYCLES_FOR_DIAGNOSTIC = 3

    /** Mínimo de ciclos fechados para comparar janela recente (>= 2 ciclos) contra referência histórica (>= 2 ciclos). */
    const val MIN_CYCLES_FOR_HISTORICAL_COMPARISON = 4

    /** Quantidade mínima de ciclos consecutivos para caracterizar tendência progressiva. */
    const val MIN_TREND_CONSECUTIVE_CYCLES = 3

    /** Queda/ganho percentual expressivo de rendimento (km/L) entre janela recente e referência histórica. */
    const val SIGNIFICANT_CONSUMPTION_DELTA_PERCENT = 10.0

    /** Variação percentual moderada de rendimento (km/L) merecedora de monitoramento. */
    const val MODERATE_CONSUMPTION_DELTA_PERCENT = 6.0

    /** Variação percentual relevante no custo por quilômetro (R$/km). */
    const val COST_PER_KM_SPIKE_PERCENT = 12.0

    /** Limiar mínimo de variação de preço/L ou eficiência para atribuir causa ao aumento de R$/km. */
    const val CAUSE_INFLUENCE_MIN_PERCENT = 5.0

    /** Variação progressiva mínima ao longo de >= 3 ciclos consecutivos para classificar tendência direcional. */
    const val PROGRESSIVE_TREND_MIN_PERCENT = 5.0

    /** Coeficiente de variação (CV) mínimo que indica dispersão elevada entre ciclos. */
    const val HIGH_VARIATION_CV_PERCENT = 15.0

    /** Desvio percentual mínimo em um único ciclo para caracterizar pico/vale isolado frente à mediana. */
    const val ISOLATED_OUTLIER_DELTA_PERCENT = 12.0

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun evaluateConsumptionDiagnostic(
        fuelEntries: List<FuelEntryEntity>,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
        nowMs: Long = System.currentTimeMillis()
    ): ConsumptionDiagnosticReport {
        val options = ChartsAdvancedAnalytics.extractFilterOptions(fuelEntries)
        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val openPartialCount = fullAnalysis.activeCycle?.partialEntries?.size ?: 0
        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuelFilter)

        val dateRange = resolveDiagnosticRange(periodFilter, nowMs)
        val scopedCompletedCycles = fullAnalysis.completedCycles
            .asSequence()
            .filter { cycle ->
                dateRange == null || cycle.endEntry.timestamp in dateRange.startMs..dateRange.endMs
            }
            .sortedWith(
                compareBy<FuelConsumptionCycle>(
                    { it.endEntry.timestamp },
                    { it.endEntry.odometer },
                    { it.cycleNumber }
                )
            )
            .toList()

        val periodLabel = buildDiagnosticPeriodLabel(periodFilter, dateRange, scopedCompletedCycles)
        val mixedCyclesCount = scopedCompletedCycles.count { ChartsAdvancedAnalytics.attributeCycle(it).isMixedFuel }

        val pureCyclesByFuelKey = linkedMapOf<String, MutableList<FuelConsumptionCycle>>()
        val fuelDisplayByKey = linkedMapOf<String, String>()
        scopedCompletedCycles.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            if (!attr.isMixedFuel) {
                fuelDisplayByKey.putIfAbsent(attr.fuelKey, attr.fuelName)
                pureCyclesByFuelKey.getOrPut(attr.fuelKey) { mutableListOf() }.add(cycle)
            }
        }

        if (!isAll) {
            val fKey = ChartsAdvancedAnalytics.fuelKey(fuelFilter)
            val displayFuel = fuelDisplayByKey[fKey] ?: ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)
            val singleCycles = pureCyclesByFuelKey[fKey].orEmpty()
            val singleReport = evaluateSingleFuelDiagnostic(
                fuelName = displayFuel,
                pureCycles = singleCycles,
                availableFuels = options.fuelsWithData,
                selectedFuelFilter = displayFuel,
                periodFilter = periodFilter,
                periodLabel = periodLabel,
                excludedMixedCyclesCount = mixedCyclesCount,
                openPartialEntriesCount = openPartialCount
            )
            return singleReport.copy(
                perFuelReports = listOf(singleReport)
            )
        }

        // Modo "TODOS": avalia cada combustível estritamente em separado (nunca mistura médias de combustíveis distintos).
        val targetFuelKeys = linkedSetOf<String>().apply {
            addAll(pureCyclesByFuelKey.keys)
            options.fuelsWithData.forEach { add(ChartsAdvancedAnalytics.fuelKey(it)) }
        }

        if (targetFuelKeys.isEmpty()) {
            return ConsumptionDiagnosticReport(
                selectedFuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                selectedPeriodFilter = periodFilter,
                periodLabel = periodLabel,
                availableFuels = options.fuelsWithData,
                analyzedCyclesCount = 0,
                excludedMixedCyclesCount = mixedCyclesCount,
                openPartialEntriesCount = openPartialCount,
                trendType = DiagnosticTrendType.INSUFFICIENT_DATA,
                trendSummary = "Sem ciclos fechados no período selecionado.",
                severity = DiagnosticSeverity.INSUFFICIENT_DATA,
                summaryTitle = "Dados insuficientes para diagnóstico",
                summaryDescription = buildInsufficientSummaryText(
                    fuelScopeLabel = "no histórico do veículo",
                    currentPureCount = 0,
                    excludedMixedCyclesCount = mixedCyclesCount,
                    openPartialEntriesCount = openPartialCount,
                    periodLabel = periodLabel
                )
            )
        }

        val perFuelReports = targetFuelKeys.map { fKey ->
            val displayFuel = options.fuelsWithData.firstOrNull {
                ChartsAdvancedAnalytics.fuelKey(it) == fKey
            } ?: fuelDisplayByKey[fKey] ?: fKey
            evaluateSingleFuelDiagnostic(
                fuelName = displayFuel,
                pureCycles = pureCyclesByFuelKey[fKey].orEmpty(),
                availableFuels = options.fuelsWithData,
                selectedFuelFilter = displayFuel,
                periodFilter = periodFilter,
                periodLabel = periodLabel,
                excludedMixedCyclesCount = mixedCyclesCount,
                openPartialEntriesCount = openPartialCount
            )
        }.sortedWith(
            compareByDescending<ConsumptionDiagnosticReport> { it.analyzedCyclesCount }
                .thenBy { it.selectedFuelFilter }
        )

        if (perFuelReports.size == 1) {
            val single = perFuelReports.first()
            return single.copy(
                selectedFuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                perFuelReports = perFuelReports
            )
        }

        val sufficientReports = perFuelReports.filter { it.severity != DiagnosticSeverity.INSUFFICIENT_DATA }
        val totalPureCycles = perFuelReports.sumOf { it.analyzedCyclesCount }
        val allFindings = sufficientReports
            .flatMap { it.findings }
            .sortedWith(
                compareBy<DiagnosticFinding>(
                    { severityRank(it.severity) },
                    { if (it.isPositive) 1 else 0 },
                    { it.fuelName }
                )
            )

        val overallSeverity = when {
            sufficientReports.isEmpty() -> DiagnosticSeverity.INSUFFICIENT_DATA
            sufficientReports.any { it.severity == DiagnosticSeverity.ALERT } -> DiagnosticSeverity.ALERT
            sufficientReports.any { it.severity == DiagnosticSeverity.ATTENTION } -> DiagnosticSeverity.ATTENTION
            else -> DiagnosticSeverity.NORMAL
        }

        val anyPositiveTrend = overallSeverity == DiagnosticSeverity.NORMAL &&
            sufficientReports.any { it.isPositiveTrend }

        val overallTrend = when {
            sufficientReports.isEmpty() -> DiagnosticTrendType.INSUFFICIENT_DATA
            sufficientReports.any { it.trendType == DiagnosticTrendType.PROGRESSIVE_DROP } -> DiagnosticTrendType.PROGRESSIVE_DROP
            sufficientReports.any { it.trendType == DiagnosticTrendType.PROGRESSIVE_COST_INCREASE } -> DiagnosticTrendType.PROGRESSIVE_COST_INCREASE
            sufficientReports.any { it.trendType == DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT } -> DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT
            sufficientReports.any { it.trendType == DiagnosticTrendType.ISOLATED_OSCILLATION } -> DiagnosticTrendType.ISOLATED_OSCILLATION
            else -> DiagnosticTrendType.STABLE
        }

        val comparativeSummary = buildMultiFuelComparativeSummary(sufficientReports)

        val summaryTitle = when {
            overallSeverity == DiagnosticSeverity.INSUFFICIENT_DATA -> "Dados insuficientes por combustível"
            overallSeverity == DiagnosticSeverity.ALERT -> "Alerta estatístico detectado"
            overallSeverity == DiagnosticSeverity.ATTENTION -> "Ponto de atenção identificado"
            anyPositiveTrend -> "Tendência positiva de rendimento"
            else -> "Comportamento estável por combustível"
        }

        val summaryDescription = if (sufficientReports.isEmpty()) {
            "Nenhum combustível atingiu isoladamente o mínimo de $MIN_CYCLES_FOR_DIAGNOSTIC ciclos fechados puros no período ($periodLabel). " +
                "Combustíveis diferentes nunca são misturados na mesma referência."
        } else {
            val fuelSummaries = sufficientReports.joinToString(" | ") { rep ->
                val avgStr = rep.historicalAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"
                "${rep.selectedFuelFilter}: $avgStr (${rep.analyzedCyclesCount}c)"
            }
            "Avaliação independente por combustível em $periodLabel • $fuelSummaries"
        }

        return ConsumptionDiagnosticReport(
            selectedFuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
            selectedPeriodFilter = periodFilter,
            periodLabel = periodLabel,
            availableFuels = options.fuelsWithData,
            analyzedCyclesCount = totalPureCycles,
            excludedMixedCyclesCount = mixedCyclesCount,
            openPartialEntriesCount = openPartialCount,
            historicalAvgKmPerLiter = null, // Nunca mistura médias de combustíveis diferentes em uma única média global
            recentAvgKmPerLiter = null,
            deltaPercent = null,
            historicalAvgCostPerKm = null,
            recentAvgCostPerKm = null,
            costDeltaPercent = null,
            variationCoefficientPercent = null,
            trendType = overallTrend,
            trendSummary = sufficientReports.joinToString(" • ") { "${it.selectedFuelFilter}: ${it.trendType.label}" }
                .ifEmpty { DiagnosticTrendType.INSUFFICIENT_DATA.label },
            severity = overallSeverity,
            isPositiveTrend = anyPositiveTrend,
            summaryTitle = summaryTitle,
            summaryDescription = summaryDescription,
            findings = allFindings,
            perFuelReports = perFuelReports,
            comparativeSummary = comparativeSummary,
            cycleSnapshots = perFuelReports.flatMap { it.cycleSnapshots }
        )
    }

    private fun evaluateSingleFuelDiagnostic(
        fuelName: String,
        pureCycles: List<FuelConsumptionCycle>,
        availableFuels: List<String>,
        selectedFuelFilter: String,
        periodFilter: DiagnosticPeriodFilter,
        periodLabel: String,
        excludedMixedCyclesCount: Int,
        openPartialEntriesCount: Int
    ): ConsumptionDiagnosticReport {
        val ordered = pureCycles.sortedWith(
            compareBy<FuelConsumptionCycle>(
                { it.endEntry.timestamp },
                { it.endEntry.odometer },
                { it.cycleNumber }
            )
        )

        if (ordered.size < MIN_CYCLES_FOR_DIAGNOSTIC) {
            return ConsumptionDiagnosticReport(
                selectedFuelFilter = selectedFuelFilter,
                selectedPeriodFilter = periodFilter,
                periodLabel = periodLabel,
                availableFuels = availableFuels,
                analyzedCyclesCount = ordered.size,
                excludedMixedCyclesCount = excludedMixedCyclesCount,
                openPartialEntriesCount = openPartialEntriesCount,
                trendType = DiagnosticTrendType.INSUFFICIENT_DATA,
                trendSummary = "Necessários ao menos $MIN_CYCLES_FOR_DIAGNOSTIC ciclos completos de $fuelName.",
                severity = DiagnosticSeverity.INSUFFICIENT_DATA,
                summaryTitle = "Dados insuficientes para $fuelName",
                summaryDescription = buildInsufficientSummaryText(
                    fuelScopeLabel = "para $fuelName",
                    currentPureCount = ordered.size,
                    excludedMixedCyclesCount = excludedMixedCyclesCount,
                    openPartialEntriesCount = openPartialEntriesCount,
                    periodLabel = periodLabel
                ),
                findings = emptyList(),
                cycleSnapshots = ordered.map { cycle -> toDiagnosticSnapshot(cycle, fuelName, isRecentWindow = false) }
            )
        }

        // Médias ponderadas globais por litros/distância do próprio combustível
        val totalDist = ordered.sumOf { it.distanceKm }
        val totalLiters = ordered.sumOf { it.totalLiters }
        val totalCost = ordered.sumOf { it.totalCost }
        val histAvgKmL = if (totalLiters > 0.0) totalDist / totalLiters else 0.0
        val histAvgCostKm = if (totalDist > 0.0) totalCost / totalDist else 0.0
        val histAvgPriceL = if (totalLiters > 0.0) totalCost / totalLiters else 0.0

        // Separação janela recente vs referência anterior comparável (>= 2 ciclos recentes quando N >= 4)
        val recentWindowCount = if (ordered.size >= MIN_CYCLES_FOR_HISTORICAL_COMPARISON) {
            (ordered.size / 3).coerceAtLeast(2).coerceAtMost(ordered.size - 2)
        } else {
            1
        }
        val recentCycles = ordered.takeLast(recentWindowCount)
        val baselineCycles = ordered.dropLast(recentWindowCount).ifEmpty { ordered }
        val recentCycleIds = recentCycles.map { it.cycleNumber }.toSet()

        val recentKmL = recentCycles.sumOf { it.distanceKm } /
            recentCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        val baselineKmL = baselineCycles.sumOf { it.distanceKm } /
            baselineCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        val deltaKmLPct = if (baselineKmL > 0.0) ((recentKmL - baselineKmL) / baselineKmL) * 100.0 else 0.0

        val recentCostKm = recentCycles.sumOf { it.totalCost } /
            recentCycles.sumOf { it.distanceKm }.coerceAtLeast(1e-9)
        val baselineCostKm = baselineCycles.sumOf { it.totalCost } /
            baselineCycles.sumOf { it.distanceKm }.coerceAtLeast(1e-9)
        val deltaCostPct = if (baselineCostKm > 0.0) ((recentCostKm - baselineCostKm) / baselineCostKm) * 100.0 else 0.0

        val recentPriceL = recentCycles.sumOf { it.totalCost } /
            recentCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        val baselinePriceL = baselineCycles.sumOf { it.totalCost } /
            baselineCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        val deltaPricePct = if (baselinePriceL > 0.0) ((recentPriceL - baselinePriceL) / baselinePriceL) * 100.0 else 0.0

        val kmLValues = ordered.map { it.kmPerLiter }
        val meanCycleKmL = kmLValues.average()
        val variance = kmLValues.map { (it - meanCycleKmL) * (it - meanCycleKmL) }.average()
        val cvPercent = if (meanCycleKmL > 0.0) (sqrt(variance) / meanCycleKmL) * 100.0 else 0.0
        val medianKmL = computeMedian(kmLValues)

        val outlierCyclesCount = ordered.count { cycle ->
            medianKmL > 0.0 && abs(((cycle.kmPerLiter - medianKmL) / medianKmL) * 100.0) >= ISOLATED_OUTLIER_DELTA_PERCENT
        }
        val outlierCycle = ordered.maxByOrNull { cycle ->
            if (medianKmL > 0.0) abs((cycle.kmPerLiter - medianKmL) / medianKmL) else 0.0
        } ?: ordered.last()
        val outlierDiffVsMedianPct = if (medianKmL > 0.0) {
            ((outlierCycle.kmPerLiter - medianKmL) / medianKmL) * 100.0
        } else 0.0

        val recentOutliersCount = recentCycles.count { cycle ->
            medianKmL > 0.0 && abs(((cycle.kmPerLiter - medianKmL) / medianKmL) * 100.0) >= ISOLATED_OUTLIER_DELTA_PERCENT
        }
        val nonOutlierBaselineCycles = if (outlierCyclesCount == 1 && recentOutliersCount == 0 && baselineCycles.size >= 3) {
            baselineCycles.filter { cycle ->
                medianKmL <= 0.0 || abs(((cycle.kmPerLiter - medianKmL) / medianKmL) * 100.0) < ISOLATED_OUTLIER_DELTA_PERCENT
            }
        } else {
            emptyList()
        }
        val hasSingleBaselineOutlierOnly = nonOutlierBaselineCycles.size >= 2 &&
            nonOutlierBaselineCycles.size == baselineCycles.size - 1

        val effectiveBaselineKmL = if (hasSingleBaselineOutlierOnly) {
            nonOutlierBaselineCycles.sumOf { it.distanceKm } /
                nonOutlierBaselineCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        } else {
            baselineKmL
        }
        val effectiveDeltaKmLPct = if (effectiveBaselineKmL > 0.0) {
            ((recentKmL - effectiveBaselineKmL) / effectiveBaselineKmL) * 100.0
        } else 0.0

        val effectiveBaselineCostKm = if (hasSingleBaselineOutlierOnly) {
            nonOutlierBaselineCycles.sumOf { it.totalCost } /
                nonOutlierBaselineCycles.sumOf { it.distanceKm }.coerceAtLeast(1e-9)
        } else {
            baselineCostKm
        }
        val effectiveDeltaCostPct = if (effectiveBaselineCostKm > 0.0) {
            ((recentCostKm - effectiveBaselineCostKm) / effectiveBaselineCostKm) * 100.0
        } else 0.0

        val effectiveBaselinePriceL = if (hasSingleBaselineOutlierOnly) {
            nonOutlierBaselineCycles.sumOf { it.totalCost } /
                nonOutlierBaselineCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        } else {
            baselinePriceL
        }
        val effectiveDeltaPricePct = if (effectiveBaselinePriceL > 0.0) {
            ((recentPriceL - effectiveBaselinePriceL) / effectiveBaselinePriceL) * 100.0
        } else 0.0

        val snapshots = ordered.map { cycle ->
            toDiagnosticSnapshot(cycle, fuelName, isRecentWindow = recentCycleIds.contains(cycle.cycleNumber))
        }

        // Avaliação de tendências cronológicas (>= 3 últimos ciclos consecutivos)
        val lastThree = ordered.takeLast(MIN_TREND_CONSECUTIVE_CYCLES)
        val lastThreeKmL = lastThree.map { it.kmPerLiter }
        val lastThreeMean = lastThreeKmL.average()
        val lastThreeVar = lastThreeKmL.map { (it - lastThreeMean) * (it - lastThreeMean) }.average()
        val lastThreeCvPercent = if (lastThreeMean > 0.0) (sqrt(lastThreeVar) / lastThreeMean) * 100.0 else 0.0
        val lastThreeOutlierCount = lastThree.count { cycle ->
            medianKmL > 0.0 && abs(((cycle.kmPerLiter - medianKmL) / medianKmL) * 100.0) >= ISOLATED_OUTLIER_DELTA_PERCENT
        }
        val hasOngoingInstability = lastThreeCvPercent >= 6.0 || lastThreeOutlierCount >= 1

        val kmLProgressiveDropPct = ((lastThree[2].kmPerLiter - lastThree[0].kmPerLiter) /
            lastThree[0].kmPerLiter.coerceAtLeast(1e-9)) * 100.0
        val isProgressiveDrop = lastThree[0].kmPerLiter > lastThree[1].kmPerLiter &&
            lastThree[1].kmPerLiter > lastThree[2].kmPerLiter &&
            kmLProgressiveDropPct <= -PROGRESSIVE_TREND_MIN_PERCENT

        val kmLProgressiveGainPct = ((lastThree[2].kmPerLiter - lastThree[0].kmPerLiter) /
            lastThree[0].kmPerLiter.coerceAtLeast(1e-9)) * 100.0
        val isProgressiveImprovement = lastThree[0].kmPerLiter < lastThree[1].kmPerLiter &&
            lastThree[1].kmPerLiter < lastThree[2].kmPerLiter &&
            kmLProgressiveGainPct >= PROGRESSIVE_TREND_MIN_PERCENT

        val costProgressiveUpPct = ((lastThree[2].costPerKm - lastThree[0].costPerKm) /
            lastThree[0].costPerKm.coerceAtLeast(1e-9)) * 100.0
        val isProgressiveCostIncrease = lastThree[0].costPerKm < lastThree[1].costPerKm &&
            lastThree[1].costPerKm < lastThree[2].costPerKm &&
            costProgressiveUpPct >= PROGRESSIVE_TREND_MIN_PERCENT

        // Verificação anti-falso-alerta para oscilação isolada (1 único ciclo fora do padrão sem confirmação)
        val degradedRecentCyclesCount = recentCycles.count { cycle ->
            effectiveBaselineKmL > 0.0 && ((cycle.kmPerLiter - effectiveBaselineKmL) / effectiveBaselineKmL) * 100.0 <= -MODERATE_CONSUMPTION_DELTA_PERCENT
        }
        val improvedRecentCyclesCount = recentCycles.count { cycle ->
            effectiveBaselineKmL > 0.0 && ((cycle.kmPerLiter - effectiveBaselineKmL) / effectiveBaselineKmL) * 100.0 >= MODERATE_CONSUMPTION_DELTA_PERCENT
        }

        val hasSustainedRecentDrop = ordered.size >= MIN_CYCLES_FOR_HISTORICAL_COMPARISON && degradedRecentCyclesCount >= 2
        val hasSustainedRecentGain = ordered.size >= MIN_CYCLES_FOR_HISTORICAL_COMPARISON && improvedRecentCyclesCount >= 2

        val isIsolatedOscillationOnly = !isProgressiveDrop &&
            !isProgressiveImprovement &&
            !isProgressiveCostIncrease &&
            !hasSustainedRecentDrop &&
            !hasSustainedRecentGain &&
            (outlierCyclesCount == 1 || (cvPercent >= HIGH_VARIATION_CV_PERCENT && outlierCyclesCount <= 1))

        val findings = mutableListOf<DiagnosticFinding>()

        // 1. Tendência progressiva de queda (km/L recuando por 3 ciclos consecutivos)
        if (isProgressiveDrop) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_progressive_drop",
                    title = "Tendência de queda progressiva em $fuelName",
                    description = "O rendimento recuou consecutivamente nos últimos 3 ciclos fechados: de ${Formatters.formatNumber(lastThree[0].kmPerLiter, 2)} para ${Formatters.formatNumber(lastThree[2].kmPerLiter, 2)} km/L (${Formatters.formatSignedPercent(kmLProgressiveDropPct)}).",
                    recommendation = "Acompanhe os próximos ciclos completos deste combustível, observe mudanças de trajeto ou posto e revise o plano preventivo em Manutenção se o padrão persistir.",
                    severity = DiagnosticSeverity.ALERT,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(lastThree[2].kmPerLiter, 2)} km/L (último ciclo)",
                    historicalReferenceText = "${Formatters.formatNumber(lastThree[0].kmPerLiter, 2)} km/L (início da sequência)",
                    percentDifference = kmLProgressiveDropPct,
                    cyclesUsedCount = lastThree.size,
                    periodLabel = periodLabel,
                    triggerReason = "Queda consecutiva em 3 ciclos completos de $fuelName acima do limiar mínimo de ${Formatters.formatNumber(PROGRESSIVE_TREND_MIN_PERCENT, 0)}%.",
                    isPositive = false,
                    dataBasisCycles = snapshots.takeLast(MIN_TREND_CONSECUTIVE_CYCLES)
                )
            )
        }

        // 2. Comparativo sustentado vs referência histórica (sem gerar falso alerta para 1 único ciclo isolado)
        if (hasSustainedRecentDrop && effectiveDeltaKmLPct <= -SIGNIFICANT_CONSUMPTION_DELTA_PERCENT) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_sharp_drop",
                    title = "Consumo abaixo da média histórica em $fuelName",
                    description = "A janela recente (${Formatters.formatNumber(recentKmL, 2)} km/L) está ${Formatters.formatNumber(abs(effectiveDeltaKmLPct), 1)}% abaixo da referência anterior (${Formatters.formatNumber(effectiveBaselineKmL, 2)} km/L).",
                    recommendation = "Compare os postos utilizados em Gráficos > Postos e registre os próximos ciclos completos com Tanque Cheio para confirmar o padrão.",
                    severity = DiagnosticSeverity.ALERT,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(recentKmL, 2)} km/L (${recentCycles.size} ciclos recentes)",
                    historicalReferenceText = "${Formatters.formatNumber(effectiveBaselineKmL, 2)} km/L (${baselineCycles.size} ciclos base)",
                    percentDifference = effectiveDeltaKmLPct,
                    cyclesUsedCount = ordered.size,
                    periodLabel = periodLabel,
                    triggerReason = "Redução sustentada igual ou superior a ${Formatters.formatNumber(SIGNIFICANT_CONSUMPTION_DELTA_PERCENT, 0)}% em $recentWindowCount ciclos recentes de $fuelName.",
                    isPositive = false,
                    dataBasisCycles = snapshots
                )
            )
        } else if (hasSustainedRecentDrop && effectiveDeltaKmLPct <= -MODERATE_CONSUMPTION_DELTA_PERCENT) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_mild_drop",
                    title = "Redução moderada de rendimento em $fuelName",
                    description = "Os ciclos recentes (${Formatters.formatNumber(recentKmL, 2)} km/L) estão ${Formatters.formatNumber(abs(effectiveDeltaKmLPct), 1)}% abaixo da base anterior (${Formatters.formatNumber(effectiveBaselineKmL, 2)} km/L).",
                    recommendation = "Monitore se a diferença se mantém no próximo ciclo fechado com $fuelName.",
                    severity = DiagnosticSeverity.ATTENTION,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(recentKmL, 2)} km/L",
                    historicalReferenceText = "${Formatters.formatNumber(effectiveBaselineKmL, 2)} km/L",
                    percentDifference = effectiveDeltaKmLPct,
                    cyclesUsedCount = ordered.size,
                    periodLabel = periodLabel,
                    triggerReason = "Desvio moderado entre ${Formatters.formatNumber(MODERATE_CONSUMPTION_DELTA_PERCENT, 0)}% e ${Formatters.formatNumber(SIGNIFICANT_CONSUMPTION_DELTA_PERCENT, 0)}% confirmado em ciclos recentes.",
                    isPositive = false,
                    dataBasisCycles = snapshots
                )
            )
        } else if ((hasSustainedRecentGain || isProgressiveImprovement) && effectiveDeltaKmLPct >= MODERATE_CONSUMPTION_DELTA_PERCENT) {
            val isSignificantGain = effectiveDeltaKmLPct >= SIGNIFICANT_CONSUMPTION_DELTA_PERCENT
            findings.add(
                DiagnosticFinding(
                    id = if (isSignificantGain) "diag_above_average" else "diag_efficiency_gain",
                    title = if (isSignificantGain) {
                        "Consumo ${Formatters.formatNumber(effectiveDeltaKmLPct, 1)}% acima da média histórica em $fuelName"
                    } else {
                        "Rendimento acima da referência em $fuelName"
                    },
                    description = "A média recente (${Formatters.formatNumber(recentKmL, 2)} km/L) superou em ${Formatters.formatSignedPercent(effectiveDeltaKmLPct)} a linha de base anterior deste veículo (${Formatters.formatNumber(effectiveBaselineKmL, 2)} km/L).",
                    recommendation = "Mantenha o registro consistente dos abastecimentos e consulte em Gráficos > Postos quais pontos sustentaram esse rendimento.",
                    severity = DiagnosticSeverity.NORMAL,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(recentKmL, 2)} km/L",
                    historicalReferenceText = "${Formatters.formatNumber(effectiveBaselineKmL, 2)} km/L",
                    percentDifference = effectiveDeltaKmLPct,
                    cyclesUsedCount = ordered.size,
                    periodLabel = periodLabel,
                    triggerReason = "Ganho consistente de eficiência em $fuelName superior a +${Formatters.formatNumber(MODERATE_CONSUMPTION_DELTA_PERCENT, 0)}% frente à própria base histórica.",
                    isPositive = true,
                    dataBasisCycles = snapshots
                )
            )
        }

        // 3. Melhora progressiva em >= 3 ciclos consecutivos (mesmo quando N == 3)
        if (isProgressiveImprovement && findings.none { it.id == "diag_above_average" || it.id == "diag_efficiency_gain" }) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_progressive_improvement",
                    title = "Tendência de melhora progressiva em $fuelName",
                    description = "O consumo evoluiu por 3 ciclos consecutivos de ${Formatters.formatNumber(lastThree[0].kmPerLiter, 2)} para ${Formatters.formatNumber(lastThree[2].kmPerLiter, 2)} km/L (${Formatters.formatSignedPercent(kmLProgressiveGainPct)}).",
                    recommendation = "Preserve os hábitos recentes de trajeto e combustível para consolidar a nova referência.",
                    severity = DiagnosticSeverity.NORMAL,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(lastThree[2].kmPerLiter, 2)} km/L (último ciclo)",
                    historicalReferenceText = "${Formatters.formatNumber(lastThree[0].kmPerLiter, 2)} km/L (início da sequência)",
                    percentDifference = kmLProgressiveGainPct,
                    cyclesUsedCount = lastThree.size,
                    periodLabel = periodLabel,
                    triggerReason = "Crescimento monotônico de km/L por 3 ciclos completos consecutivos (>= +${Formatters.formatNumber(PROGRESSIVE_TREND_MIN_PERCENT, 0)}%).",
                    isPositive = true,
                    dataBasisCycles = snapshots.takeLast(MIN_TREND_CONSECUTIVE_CYCLES)
                )
            )
        }

        // 4. Alta no custo por km diferenciando causa: preço na bomba vs queda de eficiência vs fator combinado
        val costPerKmShifted = ordered.size >= MIN_CYCLES_FOR_HISTORICAL_COMPARISON &&
            effectiveDeltaCostPct >= COST_PER_KM_SPIKE_PERCENT &&
            recentCycles.count {
                effectiveBaselineCostKm > 0.0 && ((it.costPerKm - effectiveBaselineCostKm) / effectiveBaselineCostKm) * 100.0 >= COST_PER_KM_SPIKE_PERCENT * 0.7
            } >= 2

        if (costPerKmShifted || isProgressiveCostIncrease) {
            val isPurePriceHike = effectiveDeltaPricePct >= CAUSE_INFLUENCE_MIN_PERCENT &&
                effectiveDeltaKmLPct > -CAUSE_INFLUENCE_MIN_PERCENT &&
                !isProgressiveDrop
            val isPureEfficiencyDrop = effectiveDeltaKmLPct <= -CAUSE_INFLUENCE_MIN_PERCENT &&
                effectiveDeltaPricePct < CAUSE_INFLUENCE_MIN_PERCENT
            val isCombined = effectiveDeltaPricePct >= CAUSE_INFLUENCE_MIN_PERCENT &&
                effectiveDeltaKmLPct <= -CAUSE_INFLUENCE_MIN_PERCENT

            val triggerReasonText: String
            val costDescription: String
            val costTitle: String

            when {
                isPurePriceHike -> {
                    costTitle = "Alta de R$/km por preço na bomba em $fuelName"
                    val effectivePct = if (costPerKmShifted) effectiveDeltaCostPct else costProgressiveUpPct
                    val refCost = if (costPerKmShifted) effectiveBaselineCostKm else lastThree[0].costPerKm
                    val obsCost = if (costPerKmShifted) recentCostKm else lastThree[2].costPerKm
                    costDescription = "O custo subiu para R$ ${Formatters.formatNumber(obsCost, 2)}/km (${Formatters.formatSignedPercent(effectivePct)} frente a R$ ${Formatters.formatNumber(refCost, 2)}/km), impulsionado pelo aumento no preço do litro (${Formatters.formatSignedPercent(effectiveDeltaPricePct)}). O rendimento do veículo permaneceu estável (${Formatters.formatNumber(recentKmL, 2)} km/L), sem indício de maior consumo de combustível."
                    triggerReasonText = "Custo/km elevado exclusivamente pela variação do preço por litro na bomba, com eficiência km/L preservada."
                }
                isCombined -> {
                    costTitle = "Alta de R$/km por fator combinado em $fuelName"
                    val effectivePct = if (costPerKmShifted) effectiveDeltaCostPct else costProgressiveUpPct
                    val refCost = if (costPerKmShifted) effectiveBaselineCostKm else lastThree[0].costPerKm
                    val obsCost = if (costPerKmShifted) recentCostKm else lastThree[2].costPerKm
                    costDescription = "O custo subiu para R$ ${Formatters.formatNumber(obsCost, 2)}/km (${Formatters.formatSignedPercent(effectivePct)} frente a R$ ${Formatters.formatNumber(refCost, 2)}/km), combinando alta de ${Formatters.formatSignedPercent(effectiveDeltaPricePct)} no preço/L e recuo de ${Formatters.formatSignedPercent(effectiveDeltaKmLPct)} no rendimento em km/L."
                    triggerReasonText = "Aumento simultâneo do preço do combustível na bomba e redução de rendimento km/L."
                }
                isPureEfficiencyDrop -> {
                    costTitle = "Alta de R$/km por queda de eficiência em $fuelName"
                    val effectivePct = if (costPerKmShifted) effectiveDeltaCostPct else costProgressiveUpPct
                    val refCost = if (costPerKmShifted) effectiveBaselineCostKm else lastThree[0].costPerKm
                    val obsCost = if (costPerKmShifted) recentCostKm else lastThree[2].costPerKm
                    costDescription = "Mesmo com o preço/L estável (${Formatters.formatSignedPercent(effectiveDeltaPricePct)}), o custo por km subiu para R$ ${Formatters.formatNumber(obsCost, 2)}/km (${Formatters.formatSignedPercent(effectivePct)} frente a R$ ${Formatters.formatNumber(refCost, 2)}/km) em razão da redução no rendimento (${Formatters.formatSignedPercent(effectiveDeltaKmLPct)} em km/L)."
                    triggerReasonText = "Preço por litro estável com aumento de custo/km decorrente do menor rendimento em km/L."
                }
                else -> {
                    costTitle = if (isProgressiveCostIncrease) {
                        "Aumento progressivo do custo/km em $fuelName"
                    } else {
                        "Elevação do custo por quilômetro em $fuelName"
                    }
                    val effectivePct = if (costPerKmShifted) effectiveDeltaCostPct else costProgressiveUpPct
                    val refCost = if (costPerKmShifted) effectiveBaselineCostKm else lastThree[0].costPerKm
                    val obsCost = if (costPerKmShifted) recentCostKm else lastThree[2].costPerKm
                    costDescription = "O custo por km avançou para R$ ${Formatters.formatNumber(obsCost, 2)}/km (${Formatters.formatSignedPercent(effectivePct)} frente a R$ ${Formatters.formatNumber(refCost, 2)}/km)."
                    triggerReasonText = "Elevação relevante do custo por quilômetro nos ciclos recentes analisados."
                }
            }

            val observedCostStr = if (costPerKmShifted) {
                "R$ ${Formatters.formatNumber(recentCostKm, 2)}/km (preço R$ ${Formatters.formatNumber(recentPriceL, 2)}/L)"
            } else {
                "R$ ${Formatters.formatNumber(lastThree[2].costPerKm, 2)}/km"
            }
            val refCostStr = if (costPerKmShifted) {
                "R$ ${Formatters.formatNumber(effectiveBaselineCostKm, 2)}/km (preço R$ ${Formatters.formatNumber(effectiveBaselinePriceL, 2)}/L)"
            } else {
                "R$ ${Formatters.formatNumber(lastThree[0].costPerKm, 2)}/km"
            }

            findings.add(
                DiagnosticFinding(
                    id = if (!costPerKmShifted && isProgressiveCostIncrease) "diag_progressive_cost_up" else "diag_cost_km_spike",
                    title = costTitle,
                    description = costDescription,
                    recommendation = if (isPurePriceHike) {
                        "Compare os preços por litro entre postos e avalie a rentabilidade real (R$/km) de alternativas em Gráficos > Comparativo."
                    } else {
                        "Acompanhe os próximos ciclos completos e utilize Gráficos > Comparativo e Postos para identificar o menor R$/km real."
                    },
                    severity = DiagnosticSeverity.ATTENTION,
                    fuelName = fuelName,
                    observedResultText = observedCostStr,
                    historicalReferenceText = refCostStr,
                    percentDifference = if (costPerKmShifted) effectiveDeltaCostPct else costProgressiveUpPct,
                    cyclesUsedCount = if (costPerKmShifted) ordered.size else lastThree.size,
                    periodLabel = periodLabel,
                    triggerReason = triggerReasonText,
                    isPositive = false,
                    dataBasisCycles = snapshots
                )
            )
        }

        // 5. Oscilação isolada vs dispersão recorrente (somente se a instabilidade persistir nos ciclos mais recentes)
        if (isIsolatedOscillationOnly) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_isolated_oscillation",
                    title = "Oscilação pontual sem tendência em $fuelName",
                    description = "Foi observada variação pontual no ciclo #${outlierCycle.cycleNumber} (${Formatters.formatNumber(outlierCycle.kmPerLiter, 2)} km/L, ${Formatters.formatSignedPercent(outlierDiffVsMedianPct)} frente à mediana histórica de ${Formatters.formatNumber(medianKmL, 2)} km/L), mas sem repetição consecutiva que caracterize tendência ou alerta.",
                    recommendation = "Nenhuma ação corretiva necessária no momento; continue registrando ciclos completos para confirmar a manutenção na linha de base.",
                    severity = DiagnosticSeverity.NORMAL,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(outlierCycle.kmPerLiter, 2)} km/L (ciclo #${outlierCycle.cycleNumber})",
                    historicalReferenceText = "${Formatters.formatNumber(medianKmL, 2)} km/L (mediana histórica)",
                    percentDifference = effectiveDeltaKmLPct,
                    cyclesUsedCount = ordered.size,
                    periodLabel = periodLabel,
                    triggerReason = "Desvio pontual em ciclo isolado; a política estatística evita alertas falsos até confirmação em ciclos consecutivos.",
                    isPositive = false,
                    dataBasisCycles = snapshots
                )
            )
        } else if (cvPercent >= HIGH_VARIATION_CV_PERCENT && outlierCyclesCount >= 2 && hasOngoingInstability && !isProgressiveDrop && !isProgressiveImprovement) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_oscillation",
                    title = "Oscilação recorrente entre ciclos em $fuelName",
                    description = "Coeficiente de variação de ${Formatters.formatNumber(cvPercent, 1)}% com múltiplos ciclos distantes da mediana (${Formatters.formatNumber(medianKmL, 2)} km/L) indica alternância relevante de trajeto, carga ou abastecimento.",
                    recommendation = "Use Gráficos > Postos e compare os ciclos individuais para identificar em quais contextos o rendimento oscila mais.",
                    severity = DiagnosticSeverity.ATTENTION,
                    fuelName = fuelName,
                    observedResultText = "CV ${Formatters.formatNumber(cvPercent, 1)}% (${Formatters.formatNumber(recentKmL, 2)} km/L recente)",
                    historicalReferenceText = "${Formatters.formatNumber(histAvgKmL, 2)} km/L (mediana ${Formatters.formatNumber(medianKmL, 2)})",
                    percentDifference = effectiveDeltaKmLPct,
                    cyclesUsedCount = ordered.size,
                    periodLabel = periodLabel,
                    triggerReason = "Coeficiente de variação acima de ${Formatters.formatNumber(HIGH_VARIATION_CV_PERCENT, 0)}% em $outlierCyclesCount ciclos distintos com variação ainda presente nos ciclos recentes.",
                    isPositive = false,
                    dataBasisCycles = snapshots
                )
            )
        }

        if (findings.isEmpty()) {
            findings.add(
                DiagnosticFinding(
                    id = "diag_stable",
                    title = "Consumo estável dentro do padrão histórico ($fuelName)",
                    description = "A média recente (${Formatters.formatNumber(recentKmL, 2)} km/L) permanece alinhada à referência histórica (${Formatters.formatNumber(histAvgKmL, 2)} km/L), com baixa dispersão (CV ${Formatters.formatNumber(cvPercent, 1)}%).",
                    recommendation = "Continue registrando com Tanque Cheio para preservar a confiabilidade estatística dos ciclos.",
                    severity = DiagnosticSeverity.NORMAL,
                    fuelName = fuelName,
                    observedResultText = "${Formatters.formatNumber(recentKmL, 2)} km/L",
                    historicalReferenceText = "${Formatters.formatNumber(histAvgKmL, 2)} km/L",
                    percentDifference = effectiveDeltaKmLPct,
                    cyclesUsedCount = ordered.size,
                    periodLabel = periodLabel,
                    triggerReason = "Variação entre janela recente e referência histórica dentro da faixa de normalidade estatística.",
                    isPositive = false,
                    dataBasisCycles = snapshots
                )
            )
        }

        val sortedFindings = findings.sortedWith(
            compareBy<DiagnosticFinding>({ severityRank(it.severity) }, { if (it.isPositive) 1 else 0 })
        )

        val overallSeverity = when {
            sortedFindings.any { it.severity == DiagnosticSeverity.ALERT } -> DiagnosticSeverity.ALERT
            sortedFindings.any { it.severity == DiagnosticSeverity.ATTENTION } -> DiagnosticSeverity.ATTENTION
            else -> DiagnosticSeverity.NORMAL
        }

        val trendType = when {
            isProgressiveDrop -> DiagnosticTrendType.PROGRESSIVE_DROP
            isProgressiveImprovement -> DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT
            isProgressiveCostIncrease -> DiagnosticTrendType.PROGRESSIVE_COST_INCREASE
            isIsolatedOscillationOnly || (outlierCyclesCount == 1 && !hasSustainedRecentDrop && !hasSustainedRecentGain) ->
                DiagnosticTrendType.ISOLATED_OSCILLATION
            else -> DiagnosticTrendType.STABLE
        }

        val isPositiveTrend = overallSeverity == DiagnosticSeverity.NORMAL &&
            (trendType == DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT ||
                sortedFindings.any { it.isPositive })

        val summaryTitle = when {
            overallSeverity == DiagnosticSeverity.ALERT -> "Alerta estatístico em $fuelName"
            overallSeverity == DiagnosticSeverity.ATTENTION -> "Atenção estatística em $fuelName"
            isPositiveTrend -> "Tendência positiva em $fuelName"
            else -> "Consumo e custo estáveis em $fuelName"
        }

        val trendSummary = when (trendType) {
            DiagnosticTrendType.PROGRESSIVE_DROP ->
                "Queda contínua nos últimos 3 ciclos (${Formatters.formatNumber(lastThree[0].kmPerLiter, 2)} → ${Formatters.formatNumber(lastThree[2].kmPerLiter, 2)} km/L)."
            DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT ->
                "Melhora progressiva nos últimos 3 ciclos (${Formatters.formatNumber(lastThree[0].kmPerLiter, 2)} → ${Formatters.formatNumber(lastThree[2].kmPerLiter, 2)} km/L)."
            DiagnosticTrendType.PROGRESSIVE_COST_INCREASE ->
                "Elevação progressiva do custo/km nos últimos 3 ciclos (R$ ${Formatters.formatNumber(lastThree[0].costPerKm, 2)} → R$ ${Formatters.formatNumber(lastThree[2].costPerKm, 2)}/km)."
            DiagnosticTrendType.ISOLATED_OSCILLATION ->
                "Oscilação pontual sem repetição consecutiva que configure tendência."
            DiagnosticTrendType.STABLE ->
                "Série histórica consistente em ${ordered.size} ciclos (CV ${Formatters.formatNumber(cvPercent, 1)}%)."
            DiagnosticTrendType.INSUFFICIENT_DATA ->
                "Amostra insuficiente para tendência."
        }

        val excludedSuffix = buildExclusionNotes(excludedMixedCyclesCount, openPartialEntriesCount)
        val summaryDescription = "Análise sobre ${ordered.size} ciclo(s) completo(s) de $fuelName ($periodLabel). " +
            "Média histórica: ${Formatters.formatNumber(histAvgKmL, 2)} km/L • Custo médio: R$ ${Formatters.formatNumber(histAvgCostKm, 2)}/km.$excludedSuffix"

        return ConsumptionDiagnosticReport(
            selectedFuelFilter = selectedFuelFilter,
            selectedPeriodFilter = periodFilter,
            periodLabel = periodLabel,
            availableFuels = availableFuels,
            analyzedCyclesCount = ordered.size,
            excludedMixedCyclesCount = excludedMixedCyclesCount,
            openPartialEntriesCount = openPartialEntriesCount,
            historicalAvgKmPerLiter = histAvgKmL,
            recentAvgKmPerLiter = recentKmL,
            deltaPercent = effectiveDeltaKmLPct,
            historicalAvgCostPerKm = histAvgCostKm,
            recentAvgCostPerKm = recentCostKm,
            costDeltaPercent = effectiveDeltaCostPct,
            historicalAvgPricePerLiter = histAvgPriceL,
            recentAvgPricePerLiter = recentPriceL,
            priceDeltaPercent = effectiveDeltaPricePct,
            variationCoefficientPercent = cvPercent,
            trendType = trendType,
            trendSummary = trendSummary,
            severity = overallSeverity,
            isPositiveTrend = isPositiveTrend,
            summaryTitle = summaryTitle,
            summaryDescription = summaryDescription,
            findings = sortedFindings,
            cycleSnapshots = snapshots
        )
    }

    private fun severityRank(severity: DiagnosticSeverity): Int = when (severity) {
        DiagnosticSeverity.ALERT -> 0
        DiagnosticSeverity.ATTENTION -> 1
        DiagnosticSeverity.NORMAL -> 2
        DiagnosticSeverity.INSUFFICIENT_DATA -> 3
    }

    private fun computeMedian(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        } else {
            sorted[mid]
        }
    }

    private fun resolveDiagnosticRange(
        periodFilter: DiagnosticPeriodFilter,
        nowMs: Long
    ): ChartDateRange? = when (periodFilter) {
        DiagnosticPeriodFilter.ALL -> null
        DiagnosticPeriodFilter.LAST_30_DAYS -> ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = nowMs)
        DiagnosticPeriodFilter.LAST_90_DAYS -> ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_90_DAYS, nowMs = nowMs)
        DiagnosticPeriodFilter.LAST_180_DAYS -> ChartDateRange(nowMs - 179L * DAY_MS, nowMs)
        DiagnosticPeriodFilter.CURRENT_YEAR -> ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.CURRENT_YEAR, nowMs = nowMs)
    }

    private fun buildDiagnosticPeriodLabel(
        periodFilter: DiagnosticPeriodFilter,
        range: ChartDateRange?,
        cycles: List<FuelConsumptionCycle>
    ): String {
        return if (range != null) {
            "${periodFilter.label} (${Formatters.formatShortDate(range.startMs)} a ${Formatters.formatShortDate(range.endMs)})"
        } else if (cycles.isNotEmpty()) {
            val firstTs = cycles.minOf { it.endEntry.timestamp }
            val lastTs = cycles.maxOf { it.endEntry.timestamp }
            "Todo histórico (${Formatters.formatShortDate(firstTs)} a ${Formatters.formatShortDate(lastTs)})"
        } else {
            periodFilter.label
        }
    }

    private fun buildInsufficientSummaryText(
        fuelScopeLabel: String,
        currentPureCount: Int,
        excludedMixedCyclesCount: Int,
        openPartialEntriesCount: Int,
        periodLabel: String
    ): String {
        val missing = (MIN_CYCLES_FOR_DIAGNOSTIC - currentPureCount).coerceAtLeast(1)
        val notes = buildExclusionNotes(excludedMixedCyclesCount, openPartialEntriesCount)
        return "Identificados $currentPureCount ciclo(s) completo(s) $fuelScopeLabel em $periodLabel. " +
            "Complete mais $missing ciclo(s) fechado(s) exclusivo(s) (Tanque Cheio → Tanque Cheio) para liberar o diagnóstico estatístico.$notes"
    }

    private fun buildExclusionNotes(
        excludedMixedCyclesCount: Int,
        openPartialEntriesCount: Int
    ): String {
        val parts = mutableListOf<String>()
        if (excludedMixedCyclesCount > 0) {
            parts.add("$excludedMixedCyclesCount ciclo(s) com mistura de combustíveis excluído(s)")
        }
        if (openPartialEntriesCount > 0) {
            parts.add("$openPartialEntriesCount abastecimento(s) de ciclo em aberto ignorado(s)")
        }
        return if (parts.isEmpty()) "" else " (${parts.joinToString(" • ")})."
    }

    private fun buildMultiFuelComparativeSummary(
        sufficientReports: List<ConsumptionDiagnosticReport>
    ): String? {
        if (sufficientReports.size < 2) return null
        val lowestCost = sufficientReports
            .filter { it.historicalAvgCostPerKm != null }
            .minByOrNull { it.historicalAvgCostPerKm ?: Double.MAX_VALUE }
            ?: return null
        return "Combustível mais econômico no custo por km: ${lowestCost.selectedFuelFilter} " +
            "(R$ ${Formatters.formatNumber(lowestCost.historicalAvgCostPerKm!!, 2)}/km em ${lowestCost.analyzedCyclesCount} ciclos). " +
            "Cada combustível é diagnosticado exclusivamente frente ao seu próprio histórico."
    }

    private fun toDiagnosticSnapshot(
        cycle: FuelConsumptionCycle,
        fuelName: String,
        isRecentWindow: Boolean
    ): DiagnosticCycleSnapshot {
        val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
        val pricePerLiter = if (cycle.totalLiters > 0.0) cycle.totalCost / cycle.totalLiters else 0.0
        return DiagnosticCycleSnapshot(
            cycleNumber = cycle.cycleNumber,
            endTimestamp = cycle.endEntry.timestamp,
            fuelName = fuelName,
            stationName = attr.stationDisplayLabel,
            distanceKm = cycle.distanceKm,
            totalLiters = cycle.totalLiters,
            totalCost = cycle.totalCost,
            kmPerLiter = cycle.kmPerLiter,
            costPerKm = cycle.costPerKm,
            avgPricePerLiter = pricePerLiter,
            isRecentWindow = isRecentWindow
        )
    }

    fun calculateRealVehicleCost(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): VehicleRealCostReport {
        val fuelTotal = fuelEntries.sumOf { it.totalPrice }
        val maintenanceTotal = maintenanceEntries.sumOf { it.cost }

        // Despesas financeiras manuais puras (exclui registros gerados automaticamente pela manutenção para zero dupla contagem)
        val manualFinancial = financialEntries.filter { entry ->
            entry.linkedMaintenanceId == null &&
                !entry.category.equals("TOLL", ignoreCase = true) &&
                !entry.category.equals("PEDAGIO", ignoreCase = true)
        }

        val otherTotal = manualFinancial.sumOf { it.amount }
        val otherPaid = manualFinancial.filter { it.isPaid }.sumOf { it.amount }
        val otherPending = manualFinancial.filter { !it.isPaid }.sumOf { it.amount }
        val grandTotal = fuelTotal + maintenanceTotal + otherTotal

        val drivenKm = if (vehicle != null) {
            (vehicle.currentOdometer - vehicle.initialOdometer).coerceAtLeast(0.0)
        } else 0.0

        val realCostPerKm = if (drivenKm > 0.0 && grandTotal > 0.0) grandTotal / drivenKm else null

        val fuelShare = if (grandTotal > 0.0) (fuelTotal / grandTotal) * 100.0 else 0.0
        val maintShare = if (grandTotal > 0.0) (maintenanceTotal / grandTotal) * 100.0 else 0.0
        val otherShare = if (grandTotal > 0.0) (otherTotal / grandTotal) * 100.0 else 0.0

        val categoryBreakdown = manualFinancial
            .groupBy { FinancialExpenseCategory.fromId(it.category) }
            .entries
            .map { (cat, items) ->
                val sum = items.sumOf { it.amount }
                CategorySpendBreakdown(
                    categoryId = cat.id,
                    label = cat.label,
                    totalAmount = sum,
                    entriesCount = items.size,
                    sharePercent = if (otherTotal > 0.0) (sum / otherTotal) * 100.0 else 0.0
                )
            }
            .sortedByDescending { it.totalAmount }

        val monthKeyFmt = SimpleDateFormat("yyyy-MM", localeBr)
        val monthLabelFmt = SimpleDateFormat("MMM/yy", localeBr)
        val monthlyMap = linkedMapOf<String, Triple<Double, Double, Double>>()
        val monthlyLabels = mutableMapOf<String, String>()

        fun registerMonth(ts: Long): String {
            val date = Date(ts)
            val key = monthKeyFmt.format(date)
            if (!monthlyMap.containsKey(key)) {
                monthlyMap[key] = Triple(0.0, 0.0, 0.0)
                monthlyLabels[key] = monthLabelFmt.format(date).replaceFirstChar { it.uppercase(localeBr) }
            }
            return key
        }

        fuelEntries.forEach {
            val k = registerMonth(it.timestamp)
            val cur = monthlyMap[k]!!
            monthlyMap[k] = cur.copy(first = cur.first + it.totalPrice)
        }
        maintenanceEntries.forEach {
            val k = registerMonth(it.timestamp)
            val cur = monthlyMap[k]!!
            monthlyMap[k] = cur.copy(second = cur.second + it.cost)
        }
        manualFinancial.forEach {
            val k = registerMonth(it.timestamp)
            val cur = monthlyMap[k]!!
            monthlyMap[k] = cur.copy(third = cur.third + it.amount)
        }

        val monthlyConsolidated = monthlyMap.entries
            .sortedByDescending { it.key }
            .map { (k, values) ->
                MonthlyRealCostRow(
                    monthKey = k,
                    label = monthlyLabels[k] ?: k,
                    fuelCost = values.first,
                    maintenanceCost = values.second,
                    otherCost = values.third
                )
            }

        val start30 = nowMs - 30L * DAY_MS
        val start60 = nowMs - 60L * DAY_MS

        fun sumInWindow(start: Long, end: Long): Double {
            val f = fuelEntries.filter { it.timestamp in start..end }.sumOf { it.totalPrice }
            val m = maintenanceEntries.filter { it.timestamp in start..end }.sumOf { it.cost }
            val o = manualFinancial.filter { it.timestamp in start..end }.sumOf { it.amount }
            return f + m + o
        }

        val current30Total = sumInWindow(start30, nowMs)
        val prev30Total = sumInWindow(start60, start30 - 1L)
        val delta30Pct = if (prev30Total > 0.0) ((current30Total - prev30Total) / prev30Total) * 100.0 else null

        return VehicleRealCostReport(
            fuelTotal = fuelTotal,
            maintenanceTotal = maintenanceTotal,
            otherManualTotal = otherTotal,
            otherManualPaidTotal = otherPaid,
            otherManualPendingTotal = otherPending,
            totalVehicleCost = grandTotal,
            drivenKm = drivenKm,
            realCostPerKm = realCostPerKm,
            fuelSharePercent = fuelShare,
            maintenanceSharePercent = maintShare,
            otherSharePercent = otherShare,
            categoryBreakdown = categoryBreakdown,
            monthlyConsolidated = monthlyConsolidated,
            current30DaysTotal = current30Total,
            previous30DaysTotal = prev30Total,
            period30DaysDeltaPercent = delta30Pct
        )
    }

    fun evaluateRealVehicleCostAnalysis(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): RealCostAnalysisReport = RealVehicleCostEngine.evaluate(
        fuelEntries = fuelEntries,
        maintenanceEntries = maintenanceEntries,
        financialEntries = financialEntries,
        periodFilter = periodFilter,
        customStartMs = customStartMs,
        customEndMs = customEndMs,
        nowMs = nowMs
    )

    fun evaluateAutonomySimulation(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
        litersRaw: String = "",
        distanceRaw: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): AutonomySimulationReport = AutonomySimulationEngine.evaluate(
        vehicle = vehicle,
        fuelEntries = fuelEntries,
        fuelFilter = fuelFilter,
        periodFilter = periodFilter,
        litersRaw = litersRaw,
        distanceRaw = distanceRaw,
        nowMs = nowMs
    )

    fun buildAutonomyForecast(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        targetDistanceKm: Double = 300.0
    ): AutonomyForecastReport {
        val tankCap = vehicle?.tankCapacityLiters ?: 0.0
        val isTankValid = tankCap.isFinite() && tankCap > 0.0
        val sanitizedDistance = targetDistanceKm.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val completedCycles = fullAnalysis.completedCycles.sortedBy { it.endEntry.timestamp }

        val overallAvgKmL = fullAnalysis.overallRealKmL
        val overallFullRange = if (isTankValid && overallAvgKmL != null) tankCap * overallAvgKmL else null
        val overallTripLiters = if (sanitizedDistance > 0.0 && overallAvgKmL != null && overallAvgKmL > 0.0) {
            sanitizedDistance / overallAvgKmL
        } else null

        val cleanCyclesByFuel = linkedMapOf<String, MutableList<FuelConsumptionCycle>>()
        val fuelDisplayByKey = linkedMapOf<String, String>()
        completedCycles.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            if (!attr.isMixedFuel) {
                fuelDisplayByKey.putIfAbsent(attr.fuelKey, attr.fuelName)
                cleanCyclesByFuel.getOrPut(attr.fuelKey) { mutableListOf() }.add(cycle)
            }
        }

        val estimates = cleanCyclesByFuel.entries.map { (fKey, cycles) ->
            val fuelName = fuelDisplayByKey[fKey] ?: fKey
            val ordered = cycles.sortedBy { it.endEntry.timestamp }
            val avgKmL = ordered.sumOf { it.distanceKm } / ordered.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
            val recentSubset = ordered.takeLast(3)
            val recentKmL = recentSubset.sumOf { it.distanceKm } / recentSubset.sumOf { it.totalLiters }.coerceAtLeast(1e-9)

            val entriesOfFuel = fuelEntries.filter { ChartsAdvancedAnalytics.fuelKey(it.fuelType) == fKey }
            val avgPrice = FuelCalculationUtils.calculateAveragePricePerLiter(entriesOfFuel)

            val confidence = when {
                ordered.size >= 5 -> ForecastConfidence.ALTA
                ordered.size >= 2 -> ForecastConfidence.MEDIA
                ordered.size == 1 -> ForecastConfidence.BAIXA
                else -> ForecastConfidence.INDISPONIVEL
            }

            val tripLiters = if (sanitizedDistance > 0.0 && avgKmL > 0.0) sanitizedDistance / avgKmL else null
            val tripCost = if (tripLiters != null && avgPrice != null) tripLiters * avgPrice else null

            FuelAutonomyEstimate(
                fuelName = fuelName,
                validCyclesCount = ordered.size,
                avgKmPerLiter = avgKmL,
                recentKmPerLiter = recentKmL,
                avgPricePerLiter = avgPrice,
                fullTankRangeKm = if (isTankValid) tankCap * avgKmL else null,
                recentFullTankRangeKm = if (isTankValid) tankCap * recentKmL else null,
                estimatedLitersForTargetTrip = tripLiters,
                estimatedCostForTargetTrip = tripCost,
                confidence = confidence
            )
        }.sortedByDescending { it.validCyclesCount }

        val notes = buildList {
            if (!isTankValid) {
                add("Capacidade do tanque não configurada no perfil do veículo. Configure para calcular autonomia de tanque cheio.")
            } else {
                add("Autonomia calculada exclusivamente para tanque cheio (${Formatters.formatLiters(tankCap)}) usando médias reais deste veículo — o aplicativo nunca estima litros restantes atuais no tanque.")
            }
            if (completedCycles.isEmpty()) {
                add("Nenhum ciclo fechado (Tanque Cheio → Tanque Cheio) disponível ainda para estimar autonomia.")
            }
        }

        return AutonomyForecastReport(
            tankCapacityLiters = if (isTankValid) tankCap else 0.0,
            isTankConfigured = isTankValid,
            targetDistanceKm = sanitizedDistance,
            overallAvgKmPerLiter = overallAvgKmL,
            overallFullTankRangeKm = overallFullRange,
            overallEstimatedLitersForTrip = overallTripLiters,
            fuelEstimates = estimates,
            transparencyNotes = notes
        )
    }

    fun buildVehicleEvolutionReport(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): VehicleEvolutionReport {
        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val cycles = analysis.completedCycles.sortedBy { it.endEntry.timestamp }

        // Médias históricas puras por combustível para avaliar ganho/perda em cada ciclo
        val histAvgByFuelKey = cycles
            .groupBy { ChartsAdvancedAnalytics.attributeCycle(it) }
            .filterKeys { !it.isMixedFuel }
            .mapKeys { it.key.fuelKey }
            .mapValues { (_, list) ->
                list.sumOf { it.distanceKm } / list.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
            }

        val events = mutableListOf<EvolutionTimelineEvent>()

        cycles.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            val baseline = if (!attr.isMixedFuel) histAvgByFuelKey[attr.fuelKey] else analysis.overallRealKmL
            val deltaPct = if (baseline != null && baseline > 0.0) {
                ((cycle.kmPerLiter - baseline) / baseline) * 100.0
            } else null

            val sentiment = when {
                deltaPct == null -> EvolutionSentiment.NEUTRAL
                deltaPct >= 3.0 -> EvolutionSentiment.POSITIVE
                deltaPct <= -5.0 -> EvolutionSentiment.NEGATIVE
                else -> EvolutionSentiment.NEUTRAL
            }
            val deltaSuffix = deltaPct?.let {
                " (${if (it >= 0) "+" else ""}${Formatters.formatNumber(it, 1)}% vs média)"
            } ?: ""

            events.add(
                EvolutionTimelineEvent(
                    id = "evo_cycle_${cycle.cycleNumber}_${cycle.endEntry.id}",
                    timestamp = cycle.endEntry.timestamp,
                    category = EvolutionEventCategory.FUEL_CYCLE,
                    title = "Ciclo #${cycle.cycleNumber} • ${attr.fuelDisplayLabel}",
                    subtitle = "${Formatters.formatNumber(cycle.distanceKm, 0)} km • ${Formatters.formatLiters(cycle.totalLiters)} • R$ ${Formatters.formatNumber(cycle.costPerKm, 2)}/km$deltaSuffix",
                    highlightMetric = "${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L",
                    sentiment = sentiment
                )
            )
        }

        maintenanceEntries.forEach { m ->
            val workshopInfo = m.workshop.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
            events.add(
                EvolutionTimelineEvent(
                    id = "evo_maint_${m.id}",
                    timestamp = m.timestamp,
                    category = EvolutionEventCategory.MAINTENANCE,
                    title = "Manutenção: ${m.title}",
                    subtitle = "${Formatters.formatNumber(m.odometer, 0)} km$workshopInfo",
                    highlightMetric = Formatters.formatCurrency(m.cost),
                    sentiment = EvolutionSentiment.NEUTRAL
                )
            )
        }

        financialEntries
            .filter { it.linkedMaintenanceId == null && !it.category.equals("TOLL", true) && !it.category.equals("PEDAGIO", true) }
            .forEach { f ->
                val catLabel = FinancialExpenseCategory.fromId(f.category).label
                val statusLabel = if (f.isPaid) "Pago" else "Pendente"
                events.add(
                    EvolutionTimelineEvent(
                        id = "evo_fin_${f.id}",
                        timestamp = f.timestamp,
                        category = EvolutionEventCategory.FINANCIAL,
                        title = "$catLabel: ${f.description}",
                        subtitle = statusLabel,
                        highlightMetric = Formatters.formatCurrency(f.amount),
                        sentiment = if (f.isPaid) EvolutionSentiment.NEUTRAL else EvolutionSentiment.NEGATIVE
                    )
                )
            }

        val start30 = nowMs - 30L * DAY_MS
        val start60 = nowMs - 60L * DAY_MS
        val recentCycles = cycles.filter { it.endEntry.timestamp in start30..nowMs }
        val prevCycles = cycles.filter { it.endEntry.timestamp in start60 until start30 }

        val recentKmL = recentCycles.takeIf { it.isNotEmpty() }?.let { list ->
            list.sumOf { it.distanceKm } / list.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        }
        val prevKmL = prevCycles.takeIf { it.isNotEmpty() }?.let { list ->
            list.sumOf { it.distanceKm } / list.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        }
        val recentCostKm = recentCycles.takeIf { it.isNotEmpty() }?.let { list ->
            list.sumOf { it.totalCost } / list.sumOf { it.distanceKm }.coerceAtLeast(1e-9)
        }
        val prevCostKm = prevCycles.takeIf { it.isNotEmpty() }?.let { list ->
            list.sumOf { it.totalCost } / list.sumOf { it.distanceKm }.coerceAtLeast(1e-9)
        }

        val shiftPct = if (recentKmL != null && prevKmL != null && prevKmL > 0.0) {
            ((recentKmL - prevKmL) / prevKmL) * 100.0
        } else null

        val shiftStatus = when {
            shiftPct == null -> EvolutionShiftStatus.INSUFFICIENT
            shiftPct >= 3.0 -> EvolutionShiftStatus.IMPROVED
            shiftPct <= -3.0 -> EvolutionShiftStatus.WORSE
            else -> EvolutionShiftStatus.STABLE
        }

        return VehicleEvolutionReport(
            shiftStatus = shiftStatus,
            recent30dKmL = recentKmL,
            previous30dKmL = prevKmL,
            kmLShiftPercent = shiftPct,
            recent30dCostPerKm = recentCostKm,
            previous30dCostPerKm = prevCostKm,
            timelineEvents = events.sortedByDescending { it.timestamp }
        )
    }

    fun evaluateVehicleEvolutionHistory(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        compareMode: EvolutionCompareMode = EvolutionCompareMode.EQUIVALENT_PREVIOUS,
        periodBFilter: RealCostPeriodFilter = RealCostPeriodFilter.LAST_30_DAYS,
        customBStartMs: Long? = null,
        customBEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): VehicleEvolutionHistoryReport = VehicleEvolutionHistoryEngine.evaluate(
        vehicle = vehicle,
        fuelEntries = fuelEntries,
        maintenanceEntries = maintenanceEntries,
        financialEntries = financialEntries,
        periodFilter = periodFilter,
        customStartMs = customStartMs,
        customEndMs = customEndMs,
        fuelFilter = fuelFilter,
        compareMode = compareMode,
        periodBFilter = periodBFilter,
        customBStartMs = customBStartMs,
        customBEndMs = customBEndMs,
        nowMs = nowMs
    )

    fun buildVehiclePerformanceReport(
        fuelEntries: List<FuelEntryEntity>,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        nowMs: Long = System.currentTimeMillis()
    ): VehiclePerformanceReport {
        val options = ChartsAdvancedAnalytics.extractFilterOptions(fuelEntries)
        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuelFilter)
        val dayFmt = SimpleDateFormat("dd/MM", localeBr)

        val scopedCycles = fullAnalysis.completedCycles
            .filter { cycle ->
                if (isAll) true else {
                    val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
                    !attr.isMixedFuel && attr.fuelKey == ChartsAdvancedAnalytics.fuelKey(fuelFilter)
                }
            }
            .sortedBy { it.endEntry.timestamp }

        val consumptionSeries = scopedCycles.map { cycle ->
            ChartDataPoint(
                timestamp = cycle.endEntry.timestamp,
                label = dayFmt.format(Date(cycle.endEntry.timestamp)),
                value = cycle.kmPerLiter,
                secondaryLabel = "Ciclo #${cycle.cycleNumber}"
            )
        }
        val costPerKmSeries = scopedCycles.map { cycle ->
            ChartDataPoint(
                timestamp = cycle.endEntry.timestamp,
                label = dayFmt.format(Date(cycle.endEntry.timestamp)),
                value = cycle.costPerKm,
                secondaryLabel = "Ciclo #${cycle.cycleNumber}"
            )
        }

        val totDist = scopedCycles.sumOf { it.distanceKm }
        val totLiters = scopedCycles.sumOf { it.totalLiters }
        val totCost = scopedCycles.sumOf { it.totalCost }
        val avgKmL = if (scopedCycles.isNotEmpty() && totLiters > 0.0) totDist / totLiters else null
        val avgCostKm = if (scopedCycles.isNotEmpty() && totDist > 0.0) totCost / totDist else null

        val fuelComparison = ChartsAdvancedAnalytics.buildFuelComparisonReport(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            selectedFuels = options.fuelsWithData,
            range = ChartDateRange(0L, Long.MAX_VALUE),
            stationFilter = ChartsAdvancedAnalytics.FILTER_ALL
        )

        val periodReport = ChartsAdvancedAnalytics.buildPeriodComparisonReport(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            fuelFilter = fuelFilter,
            stationFilter = ChartsAdvancedAnalytics.FILTER_ALL,
            nowMs = nowMs
        )

        val insights = buildList {
            if (scopedCycles.size >= 2 && avgKmL != null && avgCostKm != null) {
                val best = scopedCycles.maxByOrNull { it.kmPerLiter }
                val worst = scopedCycles.minByOrNull { it.kmPerLiter }
                add("Média real consolidada: ${Formatters.formatNumber(avgKmL, 2)} km/L e R$ ${Formatters.formatNumber(avgCostKm, 2)}/km em ${scopedCycles.size} ciclo(s) fechado(s).")
                if (best != null && worst != null && best.cycleNumber != worst.cycleNumber) {
                    add("Amplitude de consumo: melhor ciclo #${best.cycleNumber} (${Formatters.formatNumber(best.kmPerLiter, 2)} km/L) vs menor ciclo #${worst.cycleNumber} (${Formatters.formatNumber(worst.kmPerLiter, 2)} km/L).")
                }
            } else {
                add("Complete ao menos 2 ciclos fechados (Tanque Cheio → Tanque Cheio) para gerar interpretação estatística de desempenho.")
            }

            if (fuelComparison.bestEconomicFuelName != null && fuelComparison.hasDefinitiveWinnerSample) {
                add("Maior rentabilidade real comprovada: ${fuelComparison.bestEconomicFuelName} pelo menor R$/km medido no veículo.")
            }
        }

        return VehiclePerformanceReport(
            selectedFuelFilter = fuelFilter,
            availableFuels = options.fuelsWithData,
            consumptionSeries = consumptionSeries,
            historicalAvgKmL = avgKmL,
            costPerKmSeries = costPerKmSeries,
            historicalAvgCostPerKm = avgCostKm,
            fuelComparison = fuelComparison,
            periodRows = periodReport.rows.filter { it.periodKey != ChartPeriodFilter.CUSTOM.name },
            insights = insights
        )
    }

    fun evaluateSmartAlerts(
        vehicle: Vehicle?,
        plans: List<MaintenancePlanEntity>,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<AlertEvaluationCandidate> {
        val result = mutableListOf<AlertEvaluationCandidate>()
        val currentKm = vehicle?.currentOdometer ?: 0.0

        // 1. Alertas de Manutenção Preventiva
        plans.forEach { plan ->
            val snapshot = MaintenanceDomainUtils.evaluatePlanStatus(plan, currentKm, nowMs)
            if (snapshot.status == MaintenanceDueStatus.OVERDUE || snapshot.status == MaintenanceDueStatus.UPCOMING) {
                val alertKey = "MAINT_${MaintenanceDomainUtils.buildAlertKey(snapshot)}"
                val severity = if (snapshot.status == MaintenanceDueStatus.OVERDUE) {
                    AlertSeverity.CRITICAL
                } else {
                    AlertSeverity.ATTENTION
                }
                val title = if (snapshot.status == MaintenanceDueStatus.OVERDUE) {
                    "Manutenção vencida: ${plan.name}"
                } else {
                    "Manutenção próxima: ${plan.name}"
                }
                val kmDesc = snapshot.kmRemaining?.let { rem ->
                    if (rem <= 0.0) "Vencida há ${Formatters.formatNumber(-rem, 0)} km"
                    else "Faltam ${Formatters.formatNumber(rem, 0)} km"
                }
                val dateDesc = snapshot.daysRemaining?.let { days ->
                    when {
                        days < 0 -> "Vencida há ${-days} dia(s)"
                        days == 0 -> "Vence hoje"
                        else -> "Faltam $days dia(s)"
                    }
                }
                val criterionLabel = when (snapshot.criterion) {
                    MaintenanceCriterion.KM -> "Critério: KM"
                    MaintenanceCriterion.DATE -> "Critério: Data"
                    MaintenanceCriterion.BOTH -> "Critério: KM e Data"
                    MaintenanceCriterion.NONE -> "Critério: Nenhum"
                }
                val desc = listOfNotNull(criterionLabel, kmDesc, dateDesc).joinToString(" • ").ifEmpty { snapshot.status.label }

                val obsKmDate = buildList {
                    if (currentKm > 0.0) add("${Formatters.formatNumber(currentKm, 0)} km")
                    add(Formatters.formatShortDate(nowMs))
                }.joinToString(" / ")

                val refKmDate = buildList {
                    plan.nextDueKm?.let { add("${Formatters.formatNumber(it, 0)} km") }
                    plan.nextDueDate?.let { add(Formatters.formatShortDate(it)) }
                }.joinToString(" / ").ifEmpty { "Plano preventivo" }

                result.add(
                    AlertEvaluationCandidate(
                        alertKey = alertKey,
                        category = AlertCategory.MAINTENANCE,
                        severity = severity,
                        title = title,
                        description = desc,
                        recommendation = "Acesse Manutenção para confirmar a realização ou atualizar o plano preventivo.",
                        observedValue = obsKmDate,
                        referenceValue = refKmDate,
                        differencePercent = snapshot.kmRemaining?.let { -it },
                        relatedFuel = null,
                        relatedKm = currentKm,
                        analyzedPeriod = "Status atual do veículo",
                        targetModuleRoute = "manutencao"
                    )
                )
            }
        }

        // 2. Alertas de Consumo (Diagnóstico independente por combustível, chave estável anti-duplicação)
        val diag = evaluateConsumptionDiagnostic(
            fuelEntries = fuelEntries,
            fuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
            periodFilter = DiagnosticPeriodFilter.ALL,
            nowMs = nowMs
        )
        diag.perFuelReports.forEach { fuelReport ->
            if (fuelReport.severity == DiagnosticSeverity.ALERT || fuelReport.severity == DiagnosticSeverity.ATTENTION) {
                val mainFinding = fuelReport.findings.firstOrNull { it.severity == fuelReport.severity }
                    ?: fuelReport.findings.firstOrNull {
                        it.severity == DiagnosticSeverity.ALERT || it.severity == DiagnosticSeverity.ATTENTION
                    }
                if (mainFinding != null) {
                    val fuelSlug = ChartsUiSectionTagHelper.slug(fuelReport.selectedFuelFilter)
                    val sev = if (mainFinding.severity == DiagnosticSeverity.ALERT) {
                        AlertSeverity.CRITICAL
                    } else {
                        AlertSeverity.ATTENTION
                    }
                    val obsKmL = mainFinding.observedResultText.ifBlank {
                        fuelReport.recentAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" }
                    }
                    val refKmL = mainFinding.historicalReferenceText.ifBlank {
                        fuelReport.historicalAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" }
                    }
                    val lastOdometer = fuelReport.cycleSnapshots.lastOrNull()?.let { snapshot ->
                        fuelEntries.find { it.timestamp == snapshot.endTimestamp }?.odometer
                    } ?: currentKm

                    result.add(
                        AlertEvaluationCandidate(
                            alertKey = "CONS_${fuelSlug}_${mainFinding.id}",
                            category = AlertCategory.CONSUMPTION,
                            severity = sev,
                            title = mainFinding.title,
                            description = mainFinding.description,
                            recommendation = mainFinding.recommendation,
                            observedValue = obsKmL,
                            referenceValue = refKmL,
                            differencePercent = mainFinding.percentDifference ?: fuelReport.deltaPercent,
                            relatedFuel = fuelReport.selectedFuelFilter,
                            relatedKm = lastOdometer,
                            analyzedPeriod = mainFinding.periodLabel.ifBlank { "Histórico do veículo (${fuelReport.analyzedCyclesCount} ciclos)" },
                            targetModuleRoute = "inteligencia"
                        )
                    )
                }
            }
        }

        // 3. Alertas de Custo / Despesas Pendentes / Custo por km
        val realCost = calculateRealVehicleCost(vehicle, fuelEntries, maintenanceEntries, financialEntries, nowMs)
        val monthRows = realCost.monthlyConsolidated
        if (monthRows.size >= 2) {
            val latestMonth = monthRows.first()
            val prevMonths = monthRows.drop(1)
            val prevAvg = prevMonths.map { it.totalCost }.average()
            if (prevAvg > 0.0 && latestMonth.totalCost >= prevAvg * 1.25) {
                val pct = ((latestMonth.totalCost - prevAvg) / prevAvg) * 100.0
                result.add(
                    AlertEvaluationCandidate(
                        alertKey = "COST_SPIKE_${latestMonth.monthKey}",
                        category = AlertCategory.COST,
                        severity = AlertSeverity.ATTENTION,
                        title = "Custo mensal elevado em ${latestMonth.label}",
                        description = "Gasto de ${Formatters.formatCurrency(latestMonth.totalCost)} está +${Formatters.formatNumber(pct, 0)}% acima da média dos meses anteriores (${Formatters.formatCurrency(prevAvg)}).",
                        recommendation = "Revise os lançamentos em Financeiro e comparativo por combustível.",
                        observedValue = Formatters.formatCurrency(latestMonth.totalCost),
                        referenceValue = Formatters.formatCurrency(prevAvg),
                        differencePercent = pct,
                        relatedFuel = null,
                        relatedKm = null,
                        analyzedPeriod = latestMonth.label,
                        targetModuleRoute = "financeiro"
                    )
                )
            }
        }

        // Alerta de aumento relevante do custo por km nos ciclos recentes
        val fullCycleAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val completedCycles = fullCycleAnalysis.completedCycles
        if (completedCycles.size >= 3) {
            val avgCostKm = completedCycles.map { it.costPerKm }.average()
            val lastCycle = completedCycles.last()
            if (avgCostKm > 0.0 && lastCycle.costPerKm >= avgCostKm * 1.25) {
                val pct = ((lastCycle.costPerKm - avgCostKm) / avgCostKm) * 100.0
                val fuelAttr = ChartsAdvancedAnalytics.attributeCycle(lastCycle)
                val fuelName = if (fuelAttr.isMixedFuel) "Misto" else fuelAttr.fuelName
                result.add(
                    AlertEvaluationCandidate(
                        alertKey = "COST_KM_SPIKE_${lastCycle.cycleNumber}",
                        category = AlertCategory.COST,
                        severity = AlertSeverity.ATTENTION,
                        title = "Custo por km elevado no ciclo #${lastCycle.cycleNumber}",
                        description = "Custo de R$ ${Formatters.formatNumber(lastCycle.costPerKm, 2)}/km está +${Formatters.formatNumber(pct, 0)}% acima da média histórica (R$ ${Formatters.formatNumber(avgCostKm, 2)}/km).",
                        recommendation = "Verifique o preço pago por litro ou alteração no consumo do veículo.",
                        observedValue = "R$ ${Formatters.formatNumber(lastCycle.costPerKm, 2)}/km",
                        referenceValue = "R$ ${Formatters.formatNumber(avgCostKm, 2)}/km",
                        differencePercent = pct,
                        relatedFuel = fuelName,
                        relatedKm = lastCycle.endEntry.odometer,
                        analyzedPeriod = "Ciclo #${lastCycle.cycleNumber} vs média histórica",
                        targetModuleRoute = "inteligencia"
                    )
                )
            }
        }

        financialEntries
            .filter { !it.isPaid && it.dueDate != null && it.dueDate <= nowMs + 7L * DAY_MS }
            .forEach { expense ->
                val overdue = (expense.dueDate ?: Long.MAX_VALUE) < nowMs
                val diffDays = ((expense.dueDate ?: nowMs) - nowMs) / DAY_MS
                result.add(
                    AlertEvaluationCandidate(
                        alertKey = "COST_DUE_${expense.id}_${expense.dueDate}",
                        category = AlertCategory.COST,
                        severity = if (overdue) AlertSeverity.CRITICAL else AlertSeverity.ATTENTION,
                        title = if (overdue) "Despesa vencida: ${expense.description}" else "Despesa próxima do vencimento: ${expense.description}",
                        description = "${FinancialExpenseCategory.fromId(expense.category).label} • ${Formatters.formatCurrency(expense.amount)} • Venc. ${Formatters.formatShortDate(expense.dueDate ?: nowMs)}",
                        recommendation = "Marque como paga ou ajuste a data em Financeiro.",
                        observedValue = Formatters.formatCurrency(expense.amount),
                        referenceValue = "Vencimento: ${Formatters.formatShortDate(expense.dueDate ?: nowMs)}",
                        differencePercent = diffDays.toDouble(),
                        relatedFuel = null,
                        relatedKm = null,
                        analyzedPeriod = "Vencimento em ${Formatters.formatShortDate(expense.dueDate ?: nowMs)}",
                        targetModuleRoute = "financeiro"
                    )
                )
            }

        // 4. Alertas de Autonomia / Configuração Base
        if (vehicle != null && (!vehicle.tankCapacityLiters.isFinite() || vehicle.tankCapacityLiters <= 0.0)) {
            result.add(
                AlertEvaluationCandidate(
                    alertKey = "AUTO_NO_TANK_CAP",
                    category = AlertCategory.AUTONOMY,
                    severity = AlertSeverity.ATTENTION,
                    title = "Capacidade do tanque não configurada",
                    description = "Sem a capacidade do tanque em litros não é possível estimar autonomia de tanque cheio nem validar abastecimentos.",
                    recommendation = "Configure a capacidade do tanque na aba Veículo.",
                    observedValue = "Não configurada",
                    referenceValue = "Capacidade em Litros (L)",
                    targetModuleRoute = "vehicle_profile"
                )
            )
        } else if (fuelEntries.isNotEmpty() && FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries).completedCycles.isEmpty()) {
            result.add(
                AlertEvaluationCandidate(
                    alertKey = "AUTO_WAITING_FIRST_CYCLE",
                    category = AlertCategory.AUTONOMY,
                    severity = AlertSeverity.INFO,
                    title = "Previsão de autonomia aguardando ciclo fechado",
                    description = "Registre ao menos um ciclo completo (Tanque Cheio → Tanque Cheio) para calcular a autonomia média real.",
                    recommendation = "Ao abastecer, marque Tanque Cheio para fechar a referência.",
                    observedValue = "0 ciclos fechados",
                    referenceValue = "1 ciclo fechado (Tanque Cheio)",
                    targetModuleRoute = "abastecer"
                )
            )
        }

        return result
    }
}
