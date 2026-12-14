package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.TollEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class GeneralReportPeriod(val label: String) {
    LAST_30_DAYS("30 dias"),
    LAST_90_DAYS("90 dias"),
    LAST_6_MONTHS("6 meses"),
    LAST_12_MONTHS("12 meses"),
    CURRENT_YEAR("Ano atual"),
    ALL("Todo histórico"),
    CUSTOM("Personalizado")
}

enum class GeneralReportComparisonMode(val label: String) {
    EQUIVALENT_PREVIOUS("Período anterior equivalente"),
    CUSTOM_PAIR("Comparar dois períodos")
}

enum class GeneralReportInsightSeverity {
    POSITIVE,
    INFO,
    ATTENTION
}

data class GeneralReportInsight(
    val id: String,
    val title: String,
    val description: String,
    val severity: GeneralReportInsightSeverity
)

data class GeneralReportExecutiveSummary(
    val vehicleLabel: String = "Veículo AUTOVEX",
    val periodLabel: String = GeneralReportPeriod.LAST_30_DAYS.label,
    val startOdometerKm: Double? = null,
    val endOdometerKm: Double? = null,
    val trackedDistanceKm: Double? = null,
    val distanceUnavailableReason: String? = null,
    val operationalTotalPaid: Double = 0.0,
    val operationalCostPerKm: Double? = null,
    val costPerKmUnavailableReason: String? = null,
    val fuelEntriesCount: Int = 0,
    val completedCyclesCount: Int = 0,
    val completedMaintenanceCount: Int = 0,
    val pendingMaintenanceCount: Int = 0,
    val tollsCount: Int = 0,
    val tollsTotalAmount: Double = 0.0,
    val tollsPendingReimbursementAmount: Double = 0.0
)

data class GeneralReportFuelSummary(
    val fuelName: String,
    val fuelKey: String,
    val refuelsCount: Int,
    val totalLiters: Double,
    val totalSpent: Double,
    val avgPricePerLiter: Double?,
    val validCyclesCount: Int,
    val totalCycleDistanceKm: Double,
    val periodAvgKmPerLiter: Double?,
    val avgCycleCostPerKm: Double?,
    val bestCycleKmPerLiter: Double?,
    val worstCycleKmPerLiter: Double?,
    val trendLabel: String,
    val trendSentiment: GeneralReportInsightSeverity,
    val isSampleReliable: Boolean,
    val reliabilityNote: String,
    val cyclePoints: List<ChartDataPoint> = emptyList()
)

data class GeneralReportFuelSection(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val availableFuels: List<String> = emptyList(),
    val fuelSummaries: List<GeneralReportFuelSummary> = emptyList(),
    val totalRefuelsCount: Int = 0,
    val totalLiters: Double = 0.0,
    val totalFuelPaid: Double = 0.0,
    val pureCyclesCount: Int = 0,
    val excludedMixedCyclesCount: Int = 0,
    val openPartialFillsCount: Int = 0
)

data class GeneralReportFinancialSection(
    val periodTotalPaid: Double = 0.0,
    val periodCostPerKm: Double? = null,
    val periodHasSufficientData: Boolean = false,
    val periodInsufficientReason: String? = null,
    val accumulatedTotalPaid: Double = 0.0,
    val accumulatedCostPerKm: Double? = null,
    val accumulatedHasSufficientData: Boolean = false,
    val fuelPaid: Double = 0.0,
    val preventiveMaintenancePaid: Double = 0.0,
    val correctiveMaintenancePaid: Double = 0.0,
    val otherServicesMaintenancePaid: Double = 0.0,
    val otherManualPaid: Double = 0.0,
    val fuelSharePercent: Double = 0.0,
    val maintenanceSharePercent: Double = 0.0,
    val otherSharePercent: Double = 0.0,
    val categorySlices: List<CostCategorySlice> = emptyList(),
    val monthlyEvolution: List<MonthlyCostEvolutionPoint> = emptyList(),
    val unassociatedPaidTotal: Double = 0.0,
    val unassociatedPaidCount: Int = 0,
    val periodPendingTotal: Double = 0.0,
    val periodPendingCount: Int = 0,
    val linkedMirrorsExcludedCount: Int = 0
)

data class GeneralReportMaintenanceItem(
    val id: Long,
    val title: String,
    val categoryLabel: String,
    val timestamp: Long,
    val odometer: Double,
    val cost: Double,
    val isCompleted: Boolean,
    val workshop: String
)

data class GeneralReportMaintenanceSection(
    val completedCount: Int = 0,
    val pendingCount: Int = 0,
    val totalPaid: Double = 0.0,
    val preventivePaid: Double = 0.0,
    val correctivePaid: Double = 0.0,
    val otherServicesPaid: Double = 0.0,
    val monthlySpendPoints: List<ChartDataPoint> = emptyList(),
    val itemsInPeriod: List<GeneralReportMaintenanceItem> = emptyList(),
    val configuredPlansCount: Int = 0,
    val overduePlansCount: Int = 0,
    val upcomingPlansCount: Int = 0,
    val alertPlanSummaries: List<String> = emptyList()
)

data class GeneralReportEfficiencySection(
    val efficiencyReport: VehicleEfficiencyIndexReport = VehicleEfficiencyIndexReport(),
    val mappedDiagnosticPeriodLabel: String = DiagnosticPeriodFilter.ALL.label,
    val usesGlobalBaselineNote: Boolean = false
)

data class GeneralReportTollSection(
    val passagesCount: Int = 0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val reimbursableAmount: Double = 0.0,
    val reimbursedAmount: Double = 0.0,
    val pendingReimbursementAmount: Double = 0.0,
    val nonReimbursableAmount: Double = 0.0,
    val reimbursedPercentByValue: Double = 0.0,
    val monthlyRows: List<TollMonthlyComparisonRow> = emptyList(),
    val separationNote: String =
        "Pedágios e reembolsos são controlados à parte pela data real da passagem e não entram no custo operacional nem no R$/km."
)

data class GeneralReportFuelPeriodDelta(
    val fuelName: String,
    val avgKmLA: Double?,
    val cyclesCountA: Int,
    val avgKmLB: Double?,
    val cyclesCountB: Int,
    val deltaKmL: Double?,
    val deltaPercent: Double?,
    val isComparable: Boolean,
    val statusNote: String
)

data class GeneralReportMetricDelta(
    val label: String,
    val valueAText: String,
    val valueBText: String,
    val deltaText: String,
    val deltaPercentText: String?,
    val isPositiveGood: Boolean,
    val isImprovement: Boolean? = null
)

data class GeneralReportPeriodComparison(
    val title: String,
    val periodALabel: String,
    val periodBLabel: String,
    val metricDeltas: List<GeneralReportMetricDelta> = emptyList(),
    val fuelDeltas: List<GeneralReportFuelPeriodDelta> = emptyList(),
    val compatibilityWarnings: List<String> = emptyList()
)

data class GeneralPerformanceReport(
    val period: GeneralReportPeriod = GeneralReportPeriod.LAST_30_DAYS,
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val compareMode: GeneralReportComparisonMode = GeneralReportComparisonMode.EQUIVALENT_PREVIOUS,
    val periodB: GeneralReportPeriod = GeneralReportPeriod.LAST_90_DAYS,
    val executive: GeneralReportExecutiveSummary = GeneralReportExecutiveSummary(),
    val fuelSection: GeneralReportFuelSection = GeneralReportFuelSection(),
    val financialSection: GeneralReportFinancialSection = GeneralReportFinancialSection(),
    val maintenanceSection: GeneralReportMaintenanceSection = GeneralReportMaintenanceSection(),
    val efficiencySection: GeneralReportEfficiencySection = GeneralReportEfficiencySection(),
    val tollSection: GeneralReportTollSection = GeneralReportTollSection(),
    val comparison: GeneralReportPeriodComparison? = null,
    val insights: List<GeneralReportInsight> = emptyList()
)

/**
 * Motor determinístico e 100% offline do Relatório Geral de Desempenho (Módulo 2).
 *
 * Princípios invioláveis:
 * - Reutiliza integralmente RealVehicleCostEngine, VehicleEfficiencyIndexEngine,
 *   FuelCalculationUtils, ChartsAdvancedAnalytics, MaintenanceDomainUtils e TollAnalyticsEngine.
 * - Mantém combustíveis estritamente separados (sem médias mistas) e exige >= 3 ciclos puros
 *   por combustível para afirmar média/tendência confiável.
 * - Separa pedágios/reembolsos do custo operacional e do R$/km.
 * - Nunca fabrica dados nem substitui ausência de leitura por "0".
 */
object GeneralPerformanceReportEngine {

    const val MIN_CYCLES_RELIABLE = 3
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val TREND_THRESHOLD_PERCENT = 3.0
    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun evaluate(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        maintenancePlans: List<MaintenancePlanEntity>,
        financialEntries: List<FinancialEntryEntity>,
        tollEntries: List<TollEntryEntity>,
        period: GeneralReportPeriod = GeneralReportPeriod.LAST_30_DAYS,
        customAStartMs: Long? = null,
        customAEndMs: Long? = null,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        compareMode: GeneralReportComparisonMode = GeneralReportComparisonMode.EQUIVALENT_PREVIOUS,
        periodB: GeneralReportPeriod = GeneralReportPeriod.LAST_90_DAYS,
        customBStartMs: Long? = null,
        customBEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): GeneralPerformanceReport {
        // Keep every report section aligned with the same active-record set.
        // Soft-deleted entries remain stored for synchronization/audit but must not
        // leak into charts, summaries, comparisons, or executive counts.
        val activeFuelEntries = fuelEntries.filter { it.deletedAt == null }
        val activeMaintenanceEntries = maintenanceEntries.filter { it.deletedAt == null }
        val activeFinancialEntries = financialEntries.filter { it.deletedAt == null }
        val activeTollEntries = tollEntries.filter { it.deletedAt == null }
        val activeMaintenancePlans = maintenancePlans.filter { it.deletedAt == null }

        val rangeA = resolveRange(period, customAStartMs, customAEndMs, nowMs)
        val periodALabel = buildPeriodLabel(
            period, rangeA, activeFuelEntries, activeMaintenanceEntries, activeFinancialEntries, activeTollEntries
        )

        val realCostA = evaluateRealCostForRange(
            fuelEntries = activeFuelEntries,
            maintenanceEntries = activeMaintenanceEntries,
            financialEntries = activeFinancialEntries,
            period = period,
            range = rangeA,
            nowMs = nowMs
        )

        val scopedFuel = activeFuelEntries.filter { rangeA == null || it.timestamp in rangeA.startMs..rangeA.endMs }
        val scopedMaint = activeMaintenanceEntries.filter { rangeA == null || it.timestamp in rangeA.startMs..rangeA.endMs }
        val scopedTolls = activeTollEntries.filter { rangeA == null || it.passageTimestamp in rangeA.startMs..rangeA.endMs }

        val fullCycleAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(activeFuelEntries)
        val availableFuels = ChartsAdvancedAnalytics.extractFilterOptions(activeFuelEntries).fuelsWithData

        val fuelSection = buildFuelSection(
            scopedFuel = scopedFuel,
            allCompletedCycles = fullCycleAnalysis.completedCycles,
            activeCycle = fullCycleAnalysis.activeCycle,
            range = rangeA,
            fuelFilter = fuelFilter,
            availableFuels = availableFuels
        )

        val financialSection = GeneralReportFinancialSection(
            periodTotalPaid = realCostA.periodTotalPaid,
            periodCostPerKm = realCostA.periodCostPerKm,
            periodHasSufficientData = realCostA.periodHasSufficientData,
            periodInsufficientReason = realCostA.periodInsufficientReason,
            accumulatedTotalPaid = realCostA.accumulatedPaidTotal,
            accumulatedCostPerKm = realCostA.accumulatedCostPerKm,
            accumulatedHasSufficientData = realCostA.accumulatedHasSufficientData,
            fuelPaid = realCostA.periodFuelPaid,
            preventiveMaintenancePaid = realCostA.periodPreventiveMaintenancePaid,
            correctiveMaintenancePaid = realCostA.periodCorrectiveMaintenancePaid,
            otherServicesMaintenancePaid = realCostA.periodOtherServicesMaintenancePaid,
            otherManualPaid = realCostA.periodOtherManualPaid,
            fuelSharePercent = realCostA.fuelSharePercent,
            maintenanceSharePercent = realCostA.maintenanceSharePercent,
            otherSharePercent = realCostA.otherSharePercent,
            categorySlices = realCostA.granularCategories,
            monthlyEvolution = realCostA.monthlyEvolution,
            unassociatedPaidTotal = realCostA.unassociatedPaidTotal,
            unassociatedPaidCount = realCostA.unassociatedPaidCount,
            periodPendingTotal = realCostA.periodPendingTotal,
            periodPendingCount = realCostA.periodPendingCount,
            linkedMirrorsExcludedCount = realCostA.linkedMaintenanceMirrorsExcludedCount
        )

        val currentVehicleKm = vehicle?.currentOdometer ?: 0.0
        val maintenanceSection = buildMaintenanceSection(
            scopedMaint = scopedMaint,
            plans = activeMaintenancePlans,
            currentVehicleKm = currentVehicleKm,
            nowMs = nowMs
        )

        val (diagFilter, usesGlobalNote) = mapDiagnosticPeriod(period)
        val efficiencyReport = VehicleEfficiencyIndexEngine.evaluate(
            fuelEntries = activeFuelEntries,
            fuelFilter = fuelFilter,
            periodFilter = diagFilter,
            nowMs = nowMs
        )
        val efficiencySection = GeneralReportEfficiencySection(
            efficiencyReport = efficiencyReport,
            mappedDiagnosticPeriodLabel = diagFilter.label,
            usesGlobalBaselineNote = usesGlobalNote
        )

        val tollSection = buildTollSection(scopedTolls)

        val odoBounds = computeOdometerBounds(scopedFuel, scopedMaint.filter { it.isCompleted })
        val executive = GeneralReportExecutiveSummary(
            vehicleLabel = vehicle?.displayName ?: "Veículo AUTOVEX",
            periodLabel = periodALabel,
            startOdometerKm = odoBounds?.first,
            endOdometerKm = odoBounds?.second,
            trackedDistanceKm = if (realCostA.periodHasSufficientData && realCostA.periodDrivenKm > 0.0) {
                realCostA.periodDrivenKm
            } else {
                null
            },
            distanceUnavailableReason = if (realCostA.periodHasSufficientData && realCostA.periodDrivenKm > 0.0) {
                null
            } else {
                "Sem ao menos 2 leituras compatíveis de odômetro neste período."
            },
            operationalTotalPaid = realCostA.periodTotalPaid,
            operationalCostPerKm = realCostA.periodCostPerKm,
            costPerKmUnavailableReason = realCostA.periodInsufficientReason,
            fuelEntriesCount = scopedFuel.size,
            completedCyclesCount = fuelSection.pureCyclesCount,
            completedMaintenanceCount = maintenanceSection.completedCount,
            pendingMaintenanceCount = maintenanceSection.pendingCount,
            tollsCount = tollSection.passagesCount,
            tollsTotalAmount = tollSection.totalAmount,
            tollsPendingReimbursementAmount = tollSection.pendingReimbursementAmount
        )

        val comparison = buildPeriodComparison(
            fuelEntries = activeFuelEntries,
            maintenanceEntries = activeMaintenanceEntries,
            financialEntries = activeFinancialEntries,
            tollEntries = activeTollEntries,
            allCompletedCycles = fullCycleAnalysis.completedCycles,
            periodA = period,
            rangeA = rangeA,
            periodALabel = periodALabel,
            realCostA = realCostA,
            fuelFilter = fuelFilter,
            compareMode = compareMode,
            periodB = periodB,
            customBStartMs = customBStartMs,
            customBEndMs = customBEndMs,
            nowMs = nowMs
        )

        val insights = buildLocalInsights(
            executive = executive,
            fuelSection = fuelSection,
            financialSection = financialSection,
            maintenanceSection = maintenanceSection,
            tollSection = tollSection,
            comparison = comparison
        )

        return GeneralPerformanceReport(
            period = period,
            selectedFuelFilter = fuelFilter,
            compareMode = compareMode,
            periodB = periodB,
            executive = executive,
            fuelSection = fuelSection,
            financialSection = financialSection,
            maintenanceSection = maintenanceSection,
            efficiencySection = efficiencySection,
            tollSection = tollSection,
            comparison = comparison,
            insights = insights
        )
    }

    private fun evaluateRealCostForRange(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        period: GeneralReportPeriod,
        range: ChartDateRange?,
        nowMs: Long
    ): RealCostAnalysisReport {
        val mapped = when (period) {
            GeneralReportPeriod.ALL -> RealCostPeriodFilter.ALL
            GeneralReportPeriod.LAST_30_DAYS -> RealCostPeriodFilter.LAST_30_DAYS
            GeneralReportPeriod.LAST_90_DAYS -> RealCostPeriodFilter.LAST_90_DAYS
            GeneralReportPeriod.LAST_6_MONTHS -> RealCostPeriodFilter.LAST_180_DAYS
            GeneralReportPeriod.CURRENT_YEAR -> RealCostPeriodFilter.CURRENT_YEAR
            GeneralReportPeriod.LAST_12_MONTHS, GeneralReportPeriod.CUSTOM -> RealCostPeriodFilter.CUSTOM
        }
        return RealVehicleCostEngine.evaluate(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            financialEntries = financialEntries,
            periodFilter = mapped,
            customStartMs = range?.startMs,
            customEndMs = range?.endMs,
            nowMs = nowMs
        )
    }

    private fun buildFuelSection(
        scopedFuel: List<FuelEntryEntity>,
        allCompletedCycles: List<FuelConsumptionCycle>,
        activeCycle: ActiveFuelCycleProgress?,
        range: ChartDateRange?,
        fuelFilter: String,
        availableFuels: List<String>
    ): GeneralReportFuelSection {
        val scopedCycles = allCompletedCycles.filter { range == null || it.endEntry.timestamp in range.startMs..range.endMs }
        val attributed = scopedCycles.map { it to ChartsAdvancedAnalytics.attributeCycle(it) }
        val pureAttributed = attributed.filter { !it.second.isMixedFuel }
        val mixedCyclesCount = attributed.count { it.second.isMixedFuel }

        val targetFuelKeys = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            val fromEntries = scopedFuel.map { ChartsAdvancedAnalytics.fuelKey(it.fuelType) }
            val fromCycles = pureAttributed.map { it.second.fuelKey }
            (fromEntries + fromCycles).distinct()
        } else {
            listOf(ChartsAdvancedAnalytics.fuelKey(fuelFilter))
        }

        val summaries = targetFuelKeys.mapNotNull { fKey ->
            val fuelScopedEntries = scopedFuel.filter { ChartsAdvancedAnalytics.fuelKey(it.fuelType) == fKey }
            val fuelCycles = pureAttributed
                .filter { it.second.fuelKey == fKey }
                .map { it.first }
                .sortedBy { it.endEntry.timestamp }

            if (fuelScopedEntries.isEmpty() && fuelCycles.isEmpty()) return@mapNotNull null

            val displayName = fuelCycles.lastOrNull()?.let { ChartsAdvancedAnalytics.attributeCycle(it).fuelName }
                ?: ChartsAdvancedAnalytics.normalizeFuelName(fuelScopedEntries.lastOrNull()?.fuelType)

            val totalLiters = fuelScopedEntries.sumOf { it.liters }
            val totalSpent = fuelScopedEntries.sumOf { it.totalPrice }
            val avgPrice = if (totalLiters > 0.0) totalSpent / totalLiters else null

            val sumCycleDist = fuelCycles.sumOf { it.distanceKm }
            val sumCycleLiters = fuelCycles.sumOf { it.totalLiters }
            val sumCycleCost = fuelCycles.sumOf { it.totalCost }
            val avgKmL = if (fuelCycles.isNotEmpty() && sumCycleLiters > 0.0) sumCycleDist / sumCycleLiters else null
            val avgCostKm = if (fuelCycles.isNotEmpty() && sumCycleDist > 0.0) sumCycleCost / sumCycleDist else null

            val isReliable = fuelCycles.size >= MIN_CYCLES_RELIABLE
            val (trendLabel, sentiment) = evaluateFuelTrend(fuelCycles)
            val reliabilityNote = when {
                fuelCycles.isEmpty() ->
                    "Sem ciclos fechados (Tanque Cheio → Tanque Cheio) de $displayName neste recorte."
                !isReliable ->
                    "Amostra parcial (${fuelCycles.size}/$MIN_CYCLES_RELIABLE ciclos puros): tendência consolidada exige ao menos $MIN_CYCLES_RELIABLE ciclos."
                else ->
                    "Amostra confiável com ${fuelCycles.size} ciclo(s) homogêneo(s) de $displayName."
            }

            val cyclePoints = fuelCycles.map { cycle ->
                ChartDataPoint(
                    timestamp = cycle.endEntry.timestamp,
                    label = Formatters.formatShortDate(cycle.endEntry.timestamp).take(5),
                    value = cycle.kmPerLiter,
                    secondaryLabel = "Ciclo #${cycle.cycleNumber}"
                )
            }

            GeneralReportFuelSummary(
                fuelName = displayName,
                fuelKey = fKey,
                refuelsCount = fuelScopedEntries.size,
                totalLiters = totalLiters,
                totalSpent = totalSpent,
                avgPricePerLiter = avgPrice,
                validCyclesCount = fuelCycles.size,
                totalCycleDistanceKm = sumCycleDist,
                periodAvgKmPerLiter = avgKmL,
                avgCycleCostPerKm = avgCostKm,
                bestCycleKmPerLiter = fuelCycles.maxOfOrNull { it.kmPerLiter },
                worstCycleKmPerLiter = fuelCycles.minOfOrNull { it.kmPerLiter },
                trendLabel = trendLabel,
                trendSentiment = sentiment,
                isSampleReliable = isReliable,
                reliabilityNote = reliabilityNote,
                cyclePoints = cyclePoints
            )
        }.sortedByDescending { it.totalSpent }

        val visiblePureCount = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            pureAttributed.size
        } else {
            val fKey = ChartsAdvancedAnalytics.fuelKey(fuelFilter)
            pureAttributed.count { it.second.fuelKey == fKey }
        }

        val filteredScopedEntries = scopedFuel.filter {
            ChartsAdvancedAnalytics.matchesFuel(it.fuelType, fuelFilter)
        }

        return GeneralReportFuelSection(
            selectedFuelFilter = fuelFilter,
            availableFuels = availableFuels,
            fuelSummaries = summaries,
            totalRefuelsCount = filteredScopedEntries.size,
            totalLiters = filteredScopedEntries.sumOf { it.liters },
            totalFuelPaid = filteredScopedEntries.sumOf { it.totalPrice },
            pureCyclesCount = visiblePureCount,
            excludedMixedCyclesCount = mixedCyclesCount,
            openPartialFillsCount = activeCycle?.partialEntries?.size ?: 0
        )
    }

    private fun evaluateFuelTrend(cycles: List<FuelConsumptionCycle>): Pair<String, GeneralReportInsightSeverity> {
        if (cycles.size < MIN_CYCLES_RELIABLE) {
            return "Amostra insuficiente (${cycles.size}/$MIN_CYCLES_RELIABLE)" to GeneralReportInsightSeverity.INFO
        }
        val mid = cycles.size / 2
        val firstHalf = cycles.take(mid)
        val secondHalf = cycles.drop(mid)
        val firstAvg = firstHalf.sumOf { it.distanceKm } / firstHalf.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        val secondAvg = secondHalf.sumOf { it.distanceKm } / secondHalf.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        if (firstAvg <= 0.0) {
            return "Consumo estável" to GeneralReportInsightSeverity.INFO
        }
        val deltaPct = ((secondAvg - firstAvg) / firstAvg) * 100.0
        return when {
            deltaPct >= TREND_THRESHOLD_PERCENT ->
                "Consumo melhorando (${Formatters.formatSignedPercent(deltaPct)})" to GeneralReportInsightSeverity.POSITIVE
            deltaPct <= -TREND_THRESHOLD_PERCENT ->
                "Consumo em queda (${Formatters.formatSignedPercent(deltaPct)})" to GeneralReportInsightSeverity.ATTENTION
            else ->
                "Consumo estável (${Formatters.formatSignedPercent(deltaPct)})" to GeneralReportInsightSeverity.INFO
        }
    }

    private fun buildMaintenanceSection(
        scopedMaint: List<MaintenanceEntryEntity>,
        plans: List<MaintenancePlanEntity>,
        currentVehicleKm: Double,
        nowMs: Long
    ): GeneralReportMaintenanceSection {
        val completed = scopedMaint.filter { it.isCompleted }
        val pending = scopedMaint.filter { !it.isCompleted }

        var preventivePaid = 0.0
        var correctivePaid = 0.0
        var otherPaid = 0.0
        completed.forEach { m ->
            when (m.serviceType.trim().uppercase(Locale.ROOT)) {
                "PREVENTIVE" -> preventivePaid += m.cost
                "CORRECTIVE" -> correctivePaid += m.cost
                else -> otherPaid += m.cost
            }
        }

        val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthLabelFmt = SimpleDateFormat("MMM/yy", localeBr)
        val monthlyPoints = completed
            .filter { it.cost > 0.0 }
            .groupBy { monthKeyFmt.format(Date(it.timestamp)) }
            .entries
            .sortedBy { it.key }
            .map { (_, list) ->
                val ts = list.first().timestamp
                ChartDataPoint(
                    timestamp = ts,
                    label = monthLabelFmt.format(Date(ts)).replaceFirstChar { it.uppercase(localeBr) },
                    value = list.sumOf { it.cost },
                    secondaryLabel = "${list.size} serviço(s)"
                )
            }

        val items = scopedMaint
            .sortedByDescending { it.timestamp }
            .map { m ->
                val catLabel = when (m.serviceType.trim().uppercase(Locale.ROOT)) {
                    "PREVENTIVE" -> "Preventiva"
                    "CORRECTIVE" -> "Corretiva"
                    "INSPECTION" -> "Inspeção"
                    "UPGRADE" -> "Upgrade"
                    else -> "Serviço"
                }
                GeneralReportMaintenanceItem(
                    id = m.id,
                    title = m.title,
                    categoryLabel = catLabel,
                    timestamp = m.timestamp,
                    odometer = m.odometer,
                    cost = m.cost,
                    isCompleted = m.isCompleted,
                    workshop = m.workshop.trim().ifBlank { "Oficina não informada" }
                )
            }

        val cockpitPlans = MaintenanceDomainUtils.buildCockpitSummary(plans, currentVehicleKm, nowMs)
        val alertSummaries = cockpitPlans.alertItems.take(4).map { snap ->
            val tag = if (snap.status == MaintenanceDueStatus.OVERDUE) "Vencida" else "Próxima"
            val detail = listOfNotNull(
                snap.kmRemaining?.let {
                    if (it <= 0.0) "há ${Formatters.formatNumber(abs(it), 0)} km" else "faltam ${Formatters.formatNumber(it, 0)} km"
                },
                snap.daysRemaining?.let {
                    if (it <= 0) "há ${abs(it)} dia(s)" else "em $it dia(s)"
                }
            ).joinToString(" • ")
            "$tag: ${snap.plan.name}" + if (detail.isNotBlank()) " ($detail)" else ""
        }

        return GeneralReportMaintenanceSection(
            completedCount = completed.size,
            pendingCount = pending.size,
            totalPaid = preventivePaid + correctivePaid + otherPaid,
            preventivePaid = preventivePaid,
            correctivePaid = correctivePaid,
            otherServicesPaid = otherPaid,
            monthlySpendPoints = monthlyPoints,
            itemsInPeriod = items,
            configuredPlansCount = cockpitPlans.configuredCount,
            overduePlansCount = cockpitPlans.overdueCount,
            upcomingPlansCount = cockpitPlans.upcomingCount,
            alertPlanSummaries = alertSummaries
        )
    }

    private fun buildTollSection(scopedTolls: List<TollEntryEntity>): GeneralReportTollSection {
        val total = TollAnalyticsEngine.sumMoney(scopedTolls.map { it.amount })
        val paid = TollAnalyticsEngine.sumMoney(scopedTolls.filter { it.isPaid }.map { it.amount })
        val reimbursable = TollAnalyticsEngine.sumMoney(scopedTolls.filter { it.isReimbursable }.map { it.amount })
        val reimbursed = TollAnalyticsEngine.sumMoney(scopedTolls.filter { it.isReimbursable && it.isReimbursed }.map { it.amount })
        val pending = TollAnalyticsEngine.sumMoney(scopedTolls.filter { it.isReimbursable && !it.isReimbursed }.map { it.amount })
        val nonReimb = TollAnalyticsEngine.sumMoney(scopedTolls.filter { !it.isReimbursable }.map { it.amount })
        val pct = TollAnalyticsEngine.percentOf(reimbursed, reimbursable)
        val monthlyRows = TollAnalyticsEngine.buildMonthlyComparisons(scopedTolls)

        return GeneralReportTollSection(
            passagesCount = scopedTolls.size,
            totalAmount = total,
            paidAmount = paid,
            reimbursableAmount = reimbursable,
            reimbursedAmount = reimbursed,
            pendingReimbursementAmount = pending,
            nonReimbursableAmount = nonReimb,
            reimbursedPercentByValue = pct,
            monthlyRows = monthlyRows
        )
    }

    private fun buildPeriodComparison(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        tollEntries: List<TollEntryEntity>,
        allCompletedCycles: List<FuelConsumptionCycle>,
        periodA: GeneralReportPeriod,
        rangeA: ChartDateRange?,
        periodALabel: String,
        realCostA: RealCostAnalysisReport,
        fuelFilter: String,
        compareMode: GeneralReportComparisonMode,
        periodB: GeneralReportPeriod,
        customBStartMs: Long?,
        customBEndMs: Long?,
        nowMs: Long
    ): GeneralReportPeriodComparison {
        val warnings = mutableListOf<String>()
        val (title, evalRangeA, evalRealA, evalLabelA, evalRangeB, evalLabelB, evalPeriodB) =
            if (compareMode == GeneralReportComparisonMode.EQUIVALENT_PREVIOUS) {
                if (periodA == GeneralReportPeriod.ALL) {
                    val cur30 = resolveRange(GeneralReportPeriod.LAST_30_DAYS, null, null, nowMs)!!
                    val prev30 = ChartDateRange(cur30.startMs - 30L * DAY_MS, cur30.startMs - 1L)
                    val curReal = evaluateRealCostForRange(
                        fuelEntries, maintenanceEntries, financialEntries,
                        GeneralReportPeriod.LAST_30_DAYS, cur30, nowMs
                    )
                    warnings.add("Como o recorte principal é Todo histórico, a comparação automática usa os Últimos 30 dias frente aos 30 dias anteriores.")
                    ComparisonTarget(
                        title = "Últimos 30 dias vs 30 dias anteriores",
                        rangeA = cur30,
                        realA = curReal,
                        labelA = "Últimos 30 dias (${Formatters.formatShortDate(cur30.startMs)} a ${Formatters.formatShortDate(cur30.endMs)})",
                        rangeB = prev30,
                        labelB = "30 dias anteriores (${Formatters.formatShortDate(prev30.startMs)} a ${Formatters.formatShortDate(prev30.endMs)})",
                        periodB = GeneralReportPeriod.CUSTOM
                    )
                } else {
                    val cur = rangeA!!
                    val prev = if (periodA == GeneralReportPeriod.CURRENT_YEAR) {
                        val s = Calendar.getInstance().apply { timeInMillis = cur.startMs; add(Calendar.YEAR, -1) }.timeInMillis
                        val e = Calendar.getInstance().apply { timeInMillis = cur.endMs; add(Calendar.YEAR, -1) }.timeInMillis
                        ChartDateRange(s, e)
                    } else {
                        val span = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                        ChartDateRange(cur.startMs - span, cur.startMs - 1L)
                    }
                    val bName = if (periodA == GeneralReportPeriod.CURRENT_YEAR) {
                        "Mesmo recorte do ano anterior"
                    } else {
                        "Período anterior equivalente"
                    }
                    ComparisonTarget(
                        title = "${periodA.label} vs período anterior",
                        rangeA = cur,
                        realA = realCostA,
                        labelA = periodALabel,
                        rangeB = prev,
                        labelB = "$bName (${Formatters.formatShortDate(prev.startMs)} a ${Formatters.formatShortDate(prev.endMs)})",
                        periodB = GeneralReportPeriod.CUSTOM
                    )
                }
            } else {
                val rangeBResolved = resolveRange(periodB, customBStartMs, customBEndMs, nowMs)
                val labelB = buildPeriodLabel(periodB, rangeBResolved, fuelEntries, maintenanceEntries, financialEntries, tollEntries)
                ComparisonTarget(
                    title = "${periodA.label} vs ${periodB.label}",
                    rangeA = rangeA,
                    realA = realCostA,
                    labelA = periodALabel,
                    rangeB = rangeBResolved,
                    labelB = labelB,
                    periodB = periodB
                )
            }

        val evalRealB = evaluateRealCostForRange(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            financialEntries = financialEntries,
            period = evalPeriodB,
            range = evalRangeB,
            nowMs = nowMs
        )

        if (evalRangeA != null && evalRangeB != null) {
            val daysA = ((evalRangeA.endMs - evalRangeA.startMs) / DAY_MS) + 1L
            val daysB = ((evalRangeB.endMs - evalRangeB.startMs) / DAY_MS) + 1L
            if (abs(daysA - daysB) > 2L) {
                warnings.add("Os períodos possuem durações diferentes ($daysA dias vs $daysB dias). Compare preferencialmente o R$/km.")
            }
        }

        val tollsA = tollEntries.filter { evalRangeA == null || it.passageTimestamp in evalRangeA.startMs..evalRangeA.endMs }
        val tollsB = tollEntries.filter { evalRangeB == null || it.passageTimestamp in evalRangeB.startMs..evalRangeB.endMs }
        val tollsTotalA = TollAnalyticsEngine.sumMoney(tollsA.map { it.amount })
        val tollsTotalB = TollAnalyticsEngine.sumMoney(tollsB.map { it.amount })

        val kmA = evalRealA.periodDrivenKm.takeIf { evalRealA.periodHasSufficientData && it > 0.0 }
        val kmB = evalRealB.periodDrivenKm.takeIf { evalRealB.periodHasSufficientData && it > 0.0 }

        val deltas = listOf(
            buildCurrencyMetricDelta("Total Operacional Pago", evalRealA.periodTotalPaid, evalRealB.periodTotalPaid, isPositiveGood = false),
            buildCostPerKmDelta(evalRealA.periodCostPerKm, evalRealB.periodCostPerKm),
            buildKmMetricDelta(kmA, kmB),
            buildCurrencyMetricDelta("Combustível", evalRealA.periodFuelPaid, evalRealB.periodFuelPaid, isPositiveGood = false),
            buildCurrencyMetricDelta("Manutenção Paga", evalRealA.periodMaintenancePaid, evalRealB.periodMaintenancePaid, isPositiveGood = false),
            buildCurrencyMetricDelta("Pedágios (separado)", tollsTotalA, tollsTotalB, isPositiveGood = false)
        )

        val cyclesA = allCompletedCycles.filter { evalRangeA == null || it.endEntry.timestamp in evalRangeA.startMs..evalRangeA.endMs }
            .map { it to ChartsAdvancedAnalytics.attributeCycle(it) }
            .filter { !it.second.isMixedFuel }
        val cyclesB = allCompletedCycles.filter { evalRangeB == null || it.endEntry.timestamp in evalRangeB.startMs..evalRangeB.endMs }
            .map { it to ChartsAdvancedAnalytics.attributeCycle(it) }
            .filter { !it.second.isMixedFuel }

        val targetKeys = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            (cyclesA.map { it.second.fuelKey } + cyclesB.map { it.second.fuelKey }).distinct()
        } else {
            listOf(ChartsAdvancedAnalytics.fuelKey(fuelFilter))
        }

        val fuelDeltas = targetKeys.mapNotNull { key ->
            val listA = cyclesA.filter { it.second.fuelKey == key }.map { it.first }
            val listB = cyclesB.filter { it.second.fuelKey == key }.map { it.first }
            if (listA.isEmpty() && listB.isEmpty()) return@mapNotNull null

            val name = cyclesA.firstOrNull { it.second.fuelKey == key }?.second?.fuelName
                ?: cyclesB.firstOrNull { it.second.fuelKey == key }?.second?.fuelName
                ?: fuelFilter

            val avgA = if (listA.isNotEmpty() && listA.sumOf { it.totalLiters } > 0.0) {
                listA.sumOf { it.distanceKm } / listA.sumOf { it.totalLiters }
            } else null
            val avgB = if (listB.isNotEmpty() && listB.sumOf { it.totalLiters } > 0.0) {
                listB.sumOf { it.distanceKm } / listB.sumOf { it.totalLiters }
            } else null

            val comparable = listA.size >= MIN_CYCLES_RELIABLE && listB.size >= MIN_CYCLES_RELIABLE &&
                avgA != null && avgB != null && avgB > 0.0
            val deltaAbs = if (comparable) avgA!! - avgB!! else null
            val deltaPct = if (comparable) (deltaAbs!! / avgB!!) * 100.0 else null

            val note = when {
                listA.size < MIN_CYCLES_RELIABLE || listB.size < MIN_CYCLES_RELIABLE ->
                    "Exige >= $MIN_CYCLES_RELIABLE ciclos puros em ambos os períodos (A: ${listA.size}, B: ${listB.size})."
                deltaPct != null && deltaPct >= TREND_THRESHOLD_PERCENT ->
                    "Rendimento ${Formatters.formatSignedPercent(deltaPct)} superior no Período A."
                deltaPct != null && deltaPct <= -TREND_THRESHOLD_PERCENT ->
                    "Rendimento ${Formatters.formatSignedPercent(deltaPct)} menor no Período A."
                else ->
                    "Rendimento compatível entre os períodos."
            }

            GeneralReportFuelPeriodDelta(
                fuelName = name,
                avgKmLA = avgA,
                cyclesCountA = listA.size,
                avgKmLB = avgB,
                cyclesCountB = listB.size,
                deltaKmL = deltaAbs,
                deltaPercent = deltaPct,
                isComparable = comparable,
                statusNote = note
            )
        }

        return GeneralReportPeriodComparison(
            title = title,
            periodALabel = evalLabelA,
            periodBLabel = evalLabelB,
            metricDeltas = deltas,
            fuelDeltas = fuelDeltas,
            compatibilityWarnings = warnings
        )
    }

    private fun buildCurrencyMetricDelta(
        label: String,
        valA: Double,
        valB: Double,
        isPositiveGood: Boolean
    ): GeneralReportMetricDelta {
        val delta = valA - valB
        val pct = if (valB > 0.0) (delta / valB) * 100.0 else null
        val isImprovement = if (valA == 0.0 && valB == 0.0) null else if (isPositiveGood) delta > 0 else delta < 0
        return GeneralReportMetricDelta(
            label = label,
            valueAText = Formatters.formatCurrency(valA),
            valueBText = if (valB > 0.0) Formatters.formatCurrency(valB) else "Sem registro",
            deltaText = "${if (delta >= 0.0) "+" else ""}${Formatters.formatCurrency(delta)}",
            deltaPercentText = pct?.let { Formatters.formatSignedPercent(it) },
            isPositiveGood = isPositiveGood,
            isImprovement = isImprovement
        )
    }

    private fun buildCostPerKmDelta(costA: Double?, costB: Double?): GeneralReportMetricDelta {
        val delta = if (costA != null && costB != null) costA - costB else null
        val pct = if (delta != null && costB != null && costB > 0.0) (delta / costB) * 100.0 else null
        return GeneralReportMetricDelta(
            label = "Custo Real / km",
            valueAText = costA?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
            valueBText = costB?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
            deltaText = delta?.let { "${if (it >= 0.0) "+" else "-"}R$ ${Formatters.formatNumber(abs(it), 2)}/km" } ?: "--",
            deltaPercentText = pct?.let { Formatters.formatSignedPercent(it) },
            isPositiveGood = false,
            isImprovement = delta?.let { it < 0.0 }
        )
    }

    private fun buildKmMetricDelta(kmA: Double?, kmB: Double?): GeneralReportMetricDelta {
        val delta = if (kmA != null && kmB != null) kmA - kmB else null
        val pct = if (delta != null && kmB != null && kmB > 0.0) (delta / kmB) * 100.0 else null
        return GeneralReportMetricDelta(
            label = "Distância Rastreada",
            valueAText = kmA?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "Indisponível",
            valueBText = kmB?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "Indisponível",
            deltaText = delta?.let { "${if (it >= 0.0) "+" else ""}${Formatters.formatNumber(it, 0)} km" } ?: "--",
            deltaPercentText = pct?.let { Formatters.formatSignedPercent(it) },
            isPositiveGood = true,
            isImprovement = null
        )
    }

    private fun buildLocalInsights(
        executive: GeneralReportExecutiveSummary,
        fuelSection: GeneralReportFuelSection,
        financialSection: GeneralReportFinancialSection,
        maintenanceSection: GeneralReportMaintenanceSection,
        tollSection: GeneralReportTollSection,
        comparison: GeneralReportPeriodComparison?
    ): List<GeneralReportInsight> {
        val result = mutableListOf<GeneralReportInsight>()

        val topSlice = financialSection.categorySlices.firstOrNull()
        if (topSlice != null && financialSection.periodTotalPaid > 0.0) {
            result.add(
                GeneralReportInsight(
                    id = "ins_top_cost",
                    title = "Principal vetor de custo operacional",
                    description = "${topSlice.label} concentrou ${Formatters.formatNumber(topSlice.sharePercent, 1)}% do gasto operacional pago (${Formatters.formatCurrency(topSlice.amount)}).",
                    severity = GeneralReportInsightSeverity.INFO
                )
            )
        } else {
            result.add(
                GeneralReportInsight(
                    id = "ins_no_ops",
                    title = "Sem gastos operacionais pagos no recorte",
                    description = "Nenhum abastecimento, manutenção concluída ou despesa paga foi encontrado neste período.",
                    severity = GeneralReportInsightSeverity.INFO
                )
            )
        }

        fuelSection.fuelSummaries.filter { it.isSampleReliable }.forEach { f ->
            result.add(
                GeneralReportInsight(
                    id = "ins_fuel_${f.fuelKey}",
                    title = "Eficiência com ${f.fuelName}",
                    description = "${f.trendLabel} em ${f.validCyclesCount} ciclo(s) completo(s), média de ${f.periodAvgKmPerLiter?.let { Formatters.formatNumber(it, 2) } ?: "--"} km/L.",
                    severity = f.trendSentiment
                )
            )
        }

        if (fuelSection.fuelSummaries.isNotEmpty() && fuelSection.fuelSummaries.none { it.isSampleReliable }) {
            result.add(
                GeneralReportInsight(
                    id = "ins_fuel_partial",
                    title = "Amostra parcial de consumo",
                    description = "Conclua pelo menos $MIN_CYCLES_RELIABLE ciclos exclusivos de Tanque Cheio por combustível para liberar tendências estatísticas.",
                    severity = GeneralReportInsightSeverity.INFO
                )
            )
        }

        if (maintenanceSection.overduePlansCount > 0 || maintenanceSection.upcomingPlansCount > 0) {
            result.add(
                GeneralReportInsight(
                    id = "ins_maint_alerts",
                    title = "Atenção ao plano preventivo",
                    description = "Há ${maintenanceSection.overduePlansCount} item(ns) vencido(s) e ${maintenanceSection.upcomingPlansCount} próximo(s) do vencimento na Manutenção.",
                    severity = GeneralReportInsightSeverity.ATTENTION
                )
            )
        }

        if (tollSection.pendingReimbursementAmount > 0.0) {
            result.add(
                GeneralReportInsight(
                    id = "ins_tolls_pending",
                    title = "Reembolsos de pedágio em aberto",
                    description = "Existem ${Formatters.formatCurrency(tollSection.pendingReimbursementAmount)} em pedágios reembolsáveis aguardando confirmação no módulo de Pedágios.",
                    severity = GeneralReportInsightSeverity.ATTENTION
                )
            )
        }

        if (executive.operationalCostPerKm == null && executive.costPerKmUnavailableReason != null) {
            result.add(
                GeneralReportInsight(
                    id = "ins_km_unavailable",
                    title = "R$/km indisponível no período",
                    description = executive.costPerKmUnavailableReason,
                    severity = GeneralReportInsightSeverity.INFO
                )
            )
        }

        comparison?.fuelDeltas?.firstOrNull { it.isComparable && it.deltaPercent != null && abs(it.deltaPercent) >= TREND_THRESHOLD_PERCENT }
            ?.let { fd ->
                result.add(
                    GeneralReportInsight(
                        id = "ins_comp_fuel_${fd.fuelName}",
                        title = "Comparação de rendimento (${fd.fuelName})",
                        description = fd.statusNote,
                        severity = if ((fd.deltaPercent ?: 0.0) > 0.0) GeneralReportInsightSeverity.POSITIVE else GeneralReportInsightSeverity.ATTENTION
                    )
                )
            }

        return result
    }

    private fun mapDiagnosticPeriod(period: GeneralReportPeriod): Pair<DiagnosticPeriodFilter, Boolean> = when (period) {
        GeneralReportPeriod.ALL -> DiagnosticPeriodFilter.ALL to false
        GeneralReportPeriod.LAST_30_DAYS -> DiagnosticPeriodFilter.LAST_30_DAYS to false
        GeneralReportPeriod.LAST_90_DAYS -> DiagnosticPeriodFilter.LAST_90_DAYS to false
        GeneralReportPeriod.LAST_6_MONTHS -> DiagnosticPeriodFilter.LAST_180_DAYS to false
        GeneralReportPeriod.CURRENT_YEAR -> DiagnosticPeriodFilter.CURRENT_YEAR to false
        GeneralReportPeriod.LAST_12_MONTHS, GeneralReportPeriod.CUSTOM -> DiagnosticPeriodFilter.ALL to true
    }

    fun resolveRange(
        period: GeneralReportPeriod,
        customStartMs: Long?,
        customEndMs: Long?,
        nowMs: Long
    ): ChartDateRange? = when (period) {
        GeneralReportPeriod.ALL -> null
        GeneralReportPeriod.LAST_30_DAYS ->
            ChartDateRange(ChartsDomainUtils.startOfDay(nowMs - 29L * DAY_MS), ChartsDomainUtils.endOfDay(nowMs))
        GeneralReportPeriod.LAST_90_DAYS ->
            ChartDateRange(ChartsDomainUtils.startOfDay(nowMs - 89L * DAY_MS), ChartsDomainUtils.endOfDay(nowMs))
        GeneralReportPeriod.LAST_6_MONTHS ->
            ChartDateRange(ChartsDomainUtils.startOfDay(nowMs - 179L * DAY_MS), ChartsDomainUtils.endOfDay(nowMs))
        GeneralReportPeriod.LAST_12_MONTHS ->
            ChartDateRange(ChartsDomainUtils.startOfDay(nowMs - 364L * DAY_MS), ChartsDomainUtils.endOfDay(nowMs))
        GeneralReportPeriod.CURRENT_YEAR ->
            ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.CURRENT_YEAR, nowMs = nowMs)
        GeneralReportPeriod.CUSTOM ->
            ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.CUSTOM, customStartMs, customEndMs, nowMs)
    }

    private fun buildPeriodLabel(
        period: GeneralReportPeriod,
        range: ChartDateRange?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        tollEntries: List<TollEntryEntity>
    ): String {
        if (range != null) {
            return "${period.label} (${Formatters.formatShortDate(range.startMs)} a ${Formatters.formatShortDate(range.endMs)})"
        }
        val allTs = fuelEntries.map { it.timestamp } +
            maintenanceEntries.map { it.timestamp } +
            financialEntries.map { it.timestamp } +
            tollEntries.map { it.passageTimestamp }
        return if (allTs.isNotEmpty()) {
            "Todo histórico (${Formatters.formatShortDate(allTs.min())} a ${Formatters.formatShortDate(allTs.max())})"
        } else {
            period.label
        }
    }

    private fun computeOdometerBounds(
        scopedFuel: List<FuelEntryEntity>,
        scopedCompletedMaint: List<MaintenanceEntryEntity>
    ): Pair<Double, Double>? {
        val anchors = buildList {
            scopedFuel.forEach { if (it.odometer.isFinite() && it.odometer >= 0.0) add(it.timestamp to it.odometer) }
            scopedCompletedMaint.forEach { if (it.odometer.isFinite() && it.odometer > 0.0) add(it.timestamp to it.odometer) }
        }.sortedWith(compareBy<Pair<Long, Double>>({ it.first }, { it.second }))
        if (anchors.size < 2) return null
        val start = anchors.first().second
        val end = anchors.last().second
        return if (end > start) start to end else null
    }

    private data class ComparisonTarget(
        val title: String,
        val rangeA: ChartDateRange?,
        val realA: RealCostAnalysisReport,
        val labelA: String,
        val rangeB: ChartDateRange?,
        val labelB: String,
        val periodB: GeneralReportPeriod
    )
}
