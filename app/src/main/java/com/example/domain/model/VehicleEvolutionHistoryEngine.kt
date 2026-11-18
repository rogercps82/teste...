package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class EvolutionHistoryFilter(val label: String) {
    ALL("Todos"),
    FUEL_ENTRY("Abastecimentos"),
    FUEL_CYCLE("Ciclos"),
    MAINTENANCE("Manutenção"),
    FINANCIAL("Despesas"),
    INDICATOR("Indicadores")
}

enum class EvolutionTimelineType(val label: String) {
    FUEL_ENTRY("Abastecimento"),
    FUEL_CYCLE("Ciclo de Consumo"),
    MAINT_PREVENTIVE("Manutenção Preventiva"),
    MAINT_CORRECTIVE("Serviço Corretivo"),
    MAINT_OTHER("Outro Serviço"),
    FINANCIAL("Despesa"),
    INDICATOR_SHIFT("Variação de Indicador"),
    ODOMETER_MILESTONE("Marco de Odômetro")
}

data class VehicleEvolutionTimelineItem(
    val id: String,
    val timestamp: Long,
    val odometerKm: Double?,
    val deltaFromStartKm: Double?,
    val type: EvolutionTimelineType,
    val filterCategory: EvolutionHistoryFilter,
    val title: String,
    val description: String,
    val metricValue: String,
    val statusBadge: String? = null,
    val sentiment: EvolutionSentiment = EvolutionSentiment.NEUTRAL
)

enum class ConsumptionTrendDirection(val label: String) {
    IMPROVED("Melhora"),
    STABLE("Estabilidade"),
    WORSE("Piora"),
    INSUFFICIENT("Dados insuficientes")
}

data class FuelConsumptionEvolutionPoint(
    val cycleNumber: Int,
    val timestamp: Long,
    val label: String,
    val kmPerLiter: Double,
    val pricePerLiter: Double,
    val costPerKm: Double,
    val distanceKm: Double
)

data class FuelConsumptionEvolutionSeries(
    val fuelName: String,
    val fuelKey: String,
    val validCyclesCount: Int,
    val historicalAvgKmPerLiter: Double?,
    val periodAvgKmPerLiter: Double?,
    val firstHalfAvgKmPerLiter: Double?,
    val secondHalfAvgKmPerLiter: Double?,
    val halfShiftPercent: Double?,
    val trendDirection: ConsumptionTrendDirection,
    val trendExplanation: String,
    val points: List<FuelConsumptionEvolutionPoint> = emptyList()
)

data class EvolutionCostPerKmSummary(
    val periodCostPerKm: Double?,
    val accumulatedCostPerKm: Double?,
    val periodDrivenKm: Double,
    val hasReliableCostPerKm: Boolean,
    val unavailableReason: String?,
    val monthlyCostPerKmPoints: List<MonthlyCostEvolutionPoint> = emptyList(),
    val monthsWithoutReliableKmCount: Int = 0,
    val highestCostMonth: MonthlyCostEvolutionPoint? = null,
    val lowestCostMonth: MonthlyCostEvolutionPoint? = null,
    val costPerKmDeltaVsPreviousPercent: Double? = null,
    val priceVsEfficiencyNote: String? = null
)

data class EvolutionSpendingSummary(
    val periodTotalPaid: Double,
    val periodPendingTotal: Double,
    val periodPendingCount: Int,
    val linkedMirrorsExcludedCount: Int,
    val monthlyPoints: List<MonthlyCostEvolutionPoint> = emptyList(),
    val categorySlices: List<CostCategorySlice> = emptyList(),
    val highestSpendMonth: MonthlyCostEvolutionPoint? = null,
    val lowestSpendMonth: MonthlyCostEvolutionPoint? = null,
    val totalSpendDeltaVsPreviousPercent: Double? = null,
    val previousEquivalentTotalPaid: Double = 0.0,
    val previousEquivalentHasData: Boolean = false
)

enum class EvolutionCompareMode(val label: String) {
    EQUIVALENT_PREVIOUS("Período anterior equivalente"),
    CUSTOM_PAIR("Comparar dois períodos")
}

data class PeriodFuelConsumptionDelta(
    val fuelName: String,
    val periodAAvgKmL: Double?,
    val periodACyclesCount: Int,
    val periodBAvgKmL: Double?,
    val periodBCyclesCount: Int,
    val deltaPercent: Double?,
    val isComparable: Boolean,
    val note: String
)

data class PeriodCategorySpendDelta(
    val key: String,
    val label: String,
    val periodAAmount: Double,
    val periodBAmount: Double,
    val deltaAmount: Double,
    val deltaPercent: Double?
)

data class PeriodEvolutionComparison(
    val title: String,
    val periodALabel: String,
    val periodBLabel: String,
    val isComparable: Boolean,
    val compatibilityNotes: List<String> = emptyList(),
    val periodAPaidTotal: Double = 0.0,
    val periodBPaidTotal: Double = 0.0,
    val spendDeltaPercent: Double? = null,
    val periodAPendingTotal: Double = 0.0,
    val periodBPendingTotal: Double = 0.0,
    val periodACostPerKm: Double? = null,
    val periodBCostPerKm: Double? = null,
    val costPerKmDeltaPercent: Double? = null,
    val periodADrivenKm: Double = 0.0,
    val periodBDrivenKm: Double = 0.0,
    val drivenKmDeltaPercent: Double? = null,
    val periodACompletedCycles: Int = 0,
    val periodBCompletedCycles: Int = 0,
    val fuelComparisons: List<PeriodFuelConsumptionDelta> = emptyList(),
    val categoryDeltas: List<PeriodCategorySpendDelta> = emptyList()
)

data class EvolutionInterpretation(
    val id: String,
    val title: String,
    val description: String,
    val basisNote: String,
    val sentiment: EvolutionSentiment = EvolutionSentiment.NEUTRAL
)

data class VehicleEvolutionHistoryReport(
    val selectedPeriodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val periodLabel: String = RealCostPeriodFilter.ALL.label,
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val availableFuels: List<String> = emptyList(),
    val compareMode: EvolutionCompareMode = EvolutionCompareMode.EQUIVALENT_PREVIOUS,
    val periodBFilter: RealCostPeriodFilter = RealCostPeriodFilter.LAST_30_DAYS,
    val startOdometerKm: Double? = null,
    val endOdometerKm: Double? = null,
    val totalTrackedOdometerGainKm: Double = 0.0,
    val excludedMixedCyclesCount: Int = 0,
    val openPartialEntriesCount: Int = 0,
    val consumptionEvolutionByFuel: List<FuelConsumptionEvolutionSeries> = emptyList(),
    val costPerKmSummary: EvolutionCostPerKmSummary = EvolutionCostPerKmSummary(null, null, 0.0, false, null),
    val spendingSummary: EvolutionSpendingSummary = EvolutionSpendingSummary(0.0, 0.0, 0, 0),
    val periodComparison: PeriodEvolutionComparison? = null,
    val interpretations: List<EvolutionInterpretation> = emptyList(),
    val timelineItems: List<VehicleEvolutionTimelineItem> = emptyList()
)

/**
 * Motor determinístico da Etapa 8: Histórico de Evolução do Veículo.
 *
 * Regras estruturais:
 * - Reutiliza integralmente FuelCalculationUtils, ChartsAdvancedAnalytics e RealVehicleCostEngine.
 * - Nunca mistura combustíveis distintos numa mesma média histórica de consumo.
 * - Exclui ciclos mistos e lançamentos parciais em aberto das comparações individuais de consumo.
 * - Preserva integralmente a contabilidade de gastos da Etapa 6 (somente pagos, sem espelhos duplicados, pendentes separados).
 * - Nunca inventa acontecimentos, quilometragem ou conclusões sem amostra estatística mínima.
 */
object VehicleEvolutionHistoryEngine {

    const val MIN_CYCLES_FOR_CONSUMPTION_EVAL = ChartsAdvancedAnalytics.MIN_CYCLES_FOR_RANKING // 2
    const val MIN_CYCLES_FOR_TREND_SPLIT = 4 // >= 2 ciclos por metade
    const val CONSUMPTION_SHIFT_THRESHOLD_PERCENT = 3.0
    const val SIGNIFICANT_CYCLE_SHIFT_PERCENT = 8.0
    const val SIGNIFICANT_MONTH_COST_KM_SHIFT_PERCENT = 20.0
    const val ODOMETER_MILESTONE_STEP_KM = 5000.0
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun evaluate(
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
    ): VehicleEvolutionHistoryReport {
        val options = ChartsAdvancedAnalytics.extractFilterOptions(fuelEntries)
        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val openPartialCount = fullAnalysis.activeCycle?.partialEntries?.size ?: 0

        // Reutiliza integralmente RealVehicleCostEngine para janela selecionada (Etapa 6)
        val costReport = RealVehicleCostEngine.evaluate(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            financialEntries = financialEntries,
            periodFilter = periodFilter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )
        val rangeA = costReport.dateRange

        fun inRangeA(ts: Long): Boolean = rangeA == null || ts in rangeA.startMs..rangeA.endMs

        // 1. Evolução de consumo por combustível (sem misturar combustíveis, sem mistos/parciais)
        val allCompleted = fullAnalysis.completedCycles.sortedWith(
            compareBy<FuelConsumptionCycle>({ it.endEntry.timestamp }, { it.endEntry.odometer }, { it.cycleNumber })
        )
        val scopedCompleted = allCompleted.filter { inRangeA(it.endEntry.timestamp) }
        val excludedMixedCount = scopedCompleted.count { ChartsAdvancedAnalytics.attributeCycle(it).isMixedFuel }

        val pureCyclesAllByFuel = linkedMapOf<String, MutableList<FuelConsumptionCycle>>()
        val fuelDisplayByKey = linkedMapOf<String, String>()
        allCompleted.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            if (!attr.isMixedFuel) {
                fuelDisplayByKey.putIfAbsent(attr.fuelKey, attr.fuelName)
                pureCyclesAllByFuel.getOrPut(attr.fuelKey) { mutableListOf() }.add(cycle)
            }
        }
        options.fuelsWithData.forEach { fName ->
            fuelDisplayByKey.putIfAbsent(ChartsAdvancedAnalytics.fuelKey(fName), fName)
        }

        val isAllFuel = ChartsAdvancedAnalytics.isAllFilter(fuelFilter)
        val selectedFuelKey = if (isAllFuel) null else ChartsAdvancedAnalytics.fuelKey(fuelFilter)
        val targetFuelKeys = if (selectedFuelKey != null) {
            listOf(selectedFuelKey)
        } else {
            fuelDisplayByKey.keys.toList()
        }

        val dayFmt = SimpleDateFormat("dd/MM", localeBr)
        val consumptionSeries = targetFuelKeys.map { fKey ->
            val displayName = fuelDisplayByKey[fKey] ?: ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)
            val histPure = pureCyclesAllByFuel[fKey].orEmpty()
            val scopedPure = histPure.filter { inRangeA(it.endEntry.timestamp) }

            val histAvg = histPure.takeIf { it.isNotEmpty() }?.let { list ->
                val liters = list.sumOf { it.totalLiters }
                if (liters > 0.0) list.sumOf { it.distanceKm } / liters else null
            }
            val periodAvg = scopedPure.takeIf { it.isNotEmpty() }?.let { list ->
                val liters = list.sumOf { it.totalLiters }
                if (liters > 0.0) list.sumOf { it.distanceKm } / liters else null
            }

            var firstHalfAvg: Double? = null
            var secondHalfAvg: Double? = null
            var halfShiftPct: Double? = null
            val direction: ConsumptionTrendDirection
            val explanation: String

            if (scopedPure.size < MIN_CYCLES_FOR_CONSUMPTION_EVAL) {
                direction = ConsumptionTrendDirection.INSUFFICIENT
                explanation = "Necessários ao menos $MIN_CYCLES_FOR_CONSUMPTION_EVAL ciclos fechados homogêneos de $displayName no período (encontrado(s): ${scopedPure.size})."
            } else if (scopedPure.size < MIN_CYCLES_FOR_TREND_SPLIT) {
                // Com 2 ou 3 ciclos no período, só avalia em relação à média histórica global se houver >= 4 ciclos no histórico total e delta claro
                if (histPure.size >= MIN_CYCLES_FOR_TREND_SPLIT && periodAvg != null && histAvg != null && histAvg > 0.0 && rangeA != null) {
                    val deltaVsHist = ((periodAvg - histAvg) / histAvg) * 100.0
                    halfShiftPct = deltaVsHist
                    direction = when {
                        deltaVsHist >= CONSUMPTION_SHIFT_THRESHOLD_PERCENT -> ConsumptionTrendDirection.IMPROVED
                        deltaVsHist <= -CONSUMPTION_SHIFT_THRESHOLD_PERCENT -> ConsumptionTrendDirection.WORSE
                        else -> ConsumptionTrendDirection.STABLE
                    }
                    explanation = when (direction) {
                        ConsumptionTrendDirection.IMPROVED ->
                            "$displayName rendeu ${Formatters.formatSignedPercent(deltaVsHist)} acima da média histórica do veículo (${Formatters.formatNumber(histAvg, 2)} km/L)."
                        ConsumptionTrendDirection.WORSE ->
                            "$displayName rendeu ${Formatters.formatSignedPercent(deltaVsHist)} abaixo da média histórica do veículo (${Formatters.formatNumber(histAvg, 2)} km/L)."
                        else ->
                            "$displayName manteve estabilidade (${Formatters.formatSignedPercent(deltaVsHist)}) frente à média histórica (${Formatters.formatNumber(histAvg, 2)} km/L)."
                    }
                } else {
                    direction = ConsumptionTrendDirection.INSUFFICIENT
                    explanation = "Amostra de ${scopedPure.size} ciclo(s) completo(s) de $displayName; são necessários ao menos $MIN_CYCLES_FOR_TREND_SPLIT ciclos no recorte para comparar metade inicial e final."
                }
            } else {
                val mid = scopedPure.size / 2
                val firstHalf = scopedPure.subList(0, mid)
                val secondHalf = scopedPure.subList(mid, scopedPure.size)
                val fhAvg = firstHalf.sumOf { it.distanceKm } / firstHalf.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
                val shAvg = secondHalf.sumOf { it.distanceKm } / secondHalf.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
                firstHalfAvg = fhAvg
                secondHalfAvg = shAvg
                val shift = if (fhAvg > 0.0) ((shAvg - fhAvg) / fhAvg) * 100.0 else 0.0
                halfShiftPct = shift
                direction = when {
                    shift >= CONSUMPTION_SHIFT_THRESHOLD_PERCENT -> ConsumptionTrendDirection.IMPROVED
                    shift <= -CONSUMPTION_SHIFT_THRESHOLD_PERCENT -> ConsumptionTrendDirection.WORSE
                    else -> ConsumptionTrendDirection.STABLE
                }
                explanation = when (direction) {
                    ConsumptionTrendDirection.IMPROVED ->
                        "Evolução positiva de ${Formatters.formatSignedPercent(shift)} (${Formatters.formatNumber(fhAvg, 2)} → ${Formatters.formatNumber(shAvg, 2)} km/L em ${scopedPure.size} ciclos)."
                    ConsumptionTrendDirection.WORSE ->
                        "Redução de ${Formatters.formatSignedPercent(shift)} (${Formatters.formatNumber(fhAvg, 2)} → ${Formatters.formatNumber(shAvg, 2)} km/L em ${scopedPure.size} ciclos)."
                    else ->
                        "Comportamento estável (${Formatters.formatSignedPercent(shift)} entre início e fim do recorte em ${scopedPure.size} ciclos)."
                }
            }

            val points = scopedPure.map { c ->
                val avgPrice = if (c.totalLiters > 0.0) c.totalCost / c.totalLiters else c.endEntry.pricePerLiter
                FuelConsumptionEvolutionPoint(
                    cycleNumber = c.cycleNumber,
                    timestamp = c.endEntry.timestamp,
                    label = dayFmt.format(Date(c.endEntry.timestamp)),
                    kmPerLiter = c.kmPerLiter,
                    pricePerLiter = avgPrice,
                    costPerKm = c.costPerKm,
                    distanceKm = c.distanceKm
                )
            }

            FuelConsumptionEvolutionSeries(
                fuelName = displayName,
                fuelKey = fKey,
                validCyclesCount = scopedPure.size,
                historicalAvgKmPerLiter = histAvg,
                periodAvgKmPerLiter = periodAvg,
                firstHalfAvgKmPerLiter = firstHalfAvg,
                secondHalfAvgKmPerLiter = secondHalfAvg,
                halfShiftPercent = halfShiftPct,
                trendDirection = direction,
                trendExplanation = explanation,
                points = points
            )
        }.sortedWith(compareByDescending<FuelConsumptionEvolutionSeries> { it.validCyclesCount }.thenBy { it.fuelName })

        // 2. Evolução do Custo Real por km (100% derivado do RealVehicleCostEngine - Etapa 6)
        val monthlyWithCostKm = costReport.monthlyEvolution.filter { it.monthCostPerKm != null && (it.monthDrivenKm ?: 0.0) > 0.0 }
        val monthsWithoutKm = costReport.monthlyEvolution.count { it.monthCostPerKm == null }
        val highestCostMonth = if (monthlyWithCostKm.size >= 2) monthlyWithCostKm.maxByOrNull { it.monthCostPerKm!! } else null
        val lowestCostMonth = if (monthlyWithCostKm.size >= 2) monthlyWithCostKm.minByOrNull { it.monthCostPerKm!! } else null

        val scopedPureForPriceEff = consumptionSeries.maxByOrNull { it.validCyclesCount }
        val priceVsEffNote = buildPriceVsEfficiencyNote(scopedPureForPriceEff)

        val costPerKmSummary = EvolutionCostPerKmSummary(
            periodCostPerKm = costReport.periodCostPerKm,
            accumulatedCostPerKm = costReport.accumulatedCostPerKm,
            periodDrivenKm = costReport.periodDrivenKm,
            hasReliableCostPerKm = costReport.periodHasSufficientData,
            unavailableReason = costReport.periodInsufficientReason,
            monthlyCostPerKmPoints = monthlyWithCostKm,
            monthsWithoutReliableKmCount = monthsWithoutKm,
            highestCostMonth = highestCostMonth,
            lowestCostMonth = lowestCostMonth,
            costPerKmDeltaVsPreviousPercent = costReport.periodComparison?.costPerKmDeltaPercent,
            priceVsEfficiencyNote = priceVsEffNote
        )

        // 3. Evolução dos Gastos Mensais e Categorias (Etapa 6 - apenas pagos, pendentes separados)
        val nonZeroMonths = costReport.monthlyEvolution.filter { it.totalPaid > 0.0 }
        val highestSpendMonth = nonZeroMonths.maxByOrNull { it.totalPaid }
        val lowestSpendMonth = if (nonZeroMonths.size >= 2) nonZeroMonths.minByOrNull { it.totalPaid } else null
        val spendingSummary = EvolutionSpendingSummary(
            periodTotalPaid = costReport.periodTotalPaid,
            periodPendingTotal = costReport.periodPendingTotal,
            periodPendingCount = costReport.periodPendingCount,
            linkedMirrorsExcludedCount = costReport.linkedMaintenanceMirrorsExcludedCount,
            monthlyPoints = costReport.monthlyEvolution,
            categorySlices = costReport.granularCategories,
            highestSpendMonth = highestSpendMonth,
            lowestSpendMonth = lowestSpendMonth,
            totalSpendDeltaVsPreviousPercent = costReport.periodComparison?.deltaPercent,
            previousEquivalentTotalPaid = costReport.periodComparison?.previousTotalPaid ?: 0.0,
            previousEquivalentHasData = costReport.periodComparison?.previousHasData ?: false
        )

        // 4. Comparação entre Períodos (Equivalente ou Seleção Manual A vs B)
        val periodComparison = buildPeriodEvolutionComparison(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            financialEntries = financialEntries,
            allPureCyclesByFuel = pureCyclesAllByFuel,
            fuelDisplayByKey = fuelDisplayByKey,
            periodAFilter = periodFilter,
            costReportA = costReport,
            compareMode = compareMode,
            periodBFilter = periodBFilter,
            customBStartMs = customBStartMs,
            customBEndMs = customBEndMs,
            selectedFuelKey = selectedFuelKey,
            nowMs = nowMs
        )

        // 5. Linha do Tempo Cronológica Integrada + Marcos de Odômetro e Mudanças de Indicadores
        val (startOdo, endOdo, odoGain, timelineItems) = buildTimelineAndOdometer(
            vehicle = vehicle,
            fuelEntries = fuelEntries.filter { inRangeA(it.timestamp) && (selectedFuelKey == null || ChartsAdvancedAnalytics.fuelKey(it.fuelType) == selectedFuelKey) },
            maintenanceEntries = maintenanceEntries.filter { inRangeA(it.timestamp) },
            financialEntries = financialEntries.filter { inRangeA(it.timestamp) },
            scopedCompletedCycles = scopedCompleted.filter {
                if (selectedFuelKey == null) true
                else {
                    val attr = ChartsAdvancedAnalytics.attributeCycle(it)
                    !attr.isMixedFuel && attr.fuelKey == selectedFuelKey
                }
            },
            pureCyclesByFuel = pureCyclesAllByFuel,
            monthlyEvolution = costReport.monthlyEvolution
        )

        // 6. Interpretações Objetivas (sem diagnósticos mecânicos e sem repetir alertas Etapa 5)
        val interpretations = buildInterpretations(
            periodLabel = costReport.periodLabel,
            consumptionSeries = consumptionSeries,
            costPerKmSummary = costPerKmSummary,
            spendingSummary = spendingSummary,
            comparison = periodComparison
        )

        return VehicleEvolutionHistoryReport(
            selectedPeriodFilter = periodFilter,
            periodLabel = costReport.periodLabel,
            selectedFuelFilter = if (isAllFuel) ChartsAdvancedAnalytics.FILTER_ALL else ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter),
            availableFuels = options.fuelsWithData,
            compareMode = compareMode,
            periodBFilter = periodBFilter,
            startOdometerKm = startOdo,
            endOdometerKm = endOdo,
            totalTrackedOdometerGainKm = odoGain,
            excludedMixedCyclesCount = excludedMixedCount,
            openPartialEntriesCount = openPartialCount,
            consumptionEvolutionByFuel = consumptionSeries,
            costPerKmSummary = costPerKmSummary,
            spendingSummary = spendingSummary,
            periodComparison = periodComparison,
            interpretations = interpretations,
            timelineItems = timelineItems
        )
    }

    private fun buildPriceVsEfficiencyNote(series: FuelConsumptionEvolutionSeries?): String? {
        if (series == null || series.points.size < 3) return null
        val validPricePoints = series.points.filter { it.pricePerLiter > 0.0 }
        if (validPricePoints.size < 3) return null
        val mid = validPricePoints.size / 2
        val early = validPricePoints.subList(0, mid)
        val late = validPricePoints.subList(mid, validPricePoints.size)
        val earlyPrice = early.map { it.pricePerLiter }.average()
        val latePrice = late.map { it.pricePerLiter }.average()
        val earlyKmL = early.map { it.kmPerLiter }.average()
        val lateKmL = late.map { it.kmPerLiter }.average()
        if (earlyPrice <= 0.0 || earlyKmL <= 0.0) return null

        val priceDeltaPct = ((latePrice - earlyPrice) / earlyPrice) * 100.0
        val kmLDeltaPct = ((lateKmL - earlyKmL) / earlyKmL) * 100.0

        return when {
            priceDeltaPct >= 5.0 && abs(kmLDeltaPct) < 3.0 ->
                "Em ${series.fuelName}, o preço médio pago subiu ${Formatters.formatSignedPercent(priceDeltaPct)} enquanto o consumo permaneceu estável (${Formatters.formatSignedPercent(kmLDeltaPct)}), pressionando o R$/km por fator de preço."
            priceDeltaPct <= -5.0 && abs(kmLDeltaPct) < 3.0 ->
                "Em ${series.fuelName}, o preço médio caiu ${Formatters.formatSignedPercent(priceDeltaPct)} com consumo estável (${Formatters.formatSignedPercent(kmLDeltaPct)}), aliviando o custo por km."
            abs(priceDeltaPct) < 3.0 && kmLDeltaPct <= -5.0 ->
                "Em ${series.fuelName}, o preço médio permaneceu estável (${Formatters.formatSignedPercent(priceDeltaPct)}), mas o rendimento caiu ${Formatters.formatSignedPercent(kmLDeltaPct)}, elevando o R$/km de combustível."
            abs(priceDeltaPct) < 3.0 && kmLDeltaPct >= 5.0 ->
                "Em ${series.fuelName}, o preço médio permaneceu estável (${Formatters.formatSignedPercent(priceDeltaPct)}) e a melhora de ${Formatters.formatSignedPercent(kmLDeltaPct)} no consumo reduziu o R$/km."
            else ->
                "Em ${series.fuelName} (${validPricePoints.size} ciclos com preço), o preço médio variou ${Formatters.formatSignedPercent(priceDeltaPct)} e o consumo ${Formatters.formatSignedPercent(kmLDeltaPct)} entre início e fim do recorte."
        }
    }

    private fun buildPeriodEvolutionComparison(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        allPureCyclesByFuel: Map<String, List<FuelConsumptionCycle>>,
        fuelDisplayByKey: Map<String, String>,
        periodAFilter: RealCostPeriodFilter,
        costReportA: RealCostAnalysisReport,
        compareMode: EvolutionCompareMode,
        periodBFilter: RealCostPeriodFilter,
        customBStartMs: Long?,
        customBEndMs: Long?,
        selectedFuelKey: String?,
        nowMs: Long
    ): PeriodEvolutionComparison? {
        val rangeA: ChartDateRange
        val costA: RealCostAnalysisReport
        val rangeB: ChartDateRange?
        val costB: RealCostAnalysisReport
        val labelA: String
        val labelB: String
        val title: String

        if (compareMode == EvolutionCompareMode.EQUIVALENT_PREVIOUS) {
            when (periodAFilter) {
                RealCostPeriodFilter.ALL -> {
                    val cur30 = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = nowMs)
                    val prev30 = ChartDateRange(cur30.startMs - 30L * DAY_MS, cur30.startMs - 1L)
                    rangeA = cur30
                    rangeB = prev30
                    costA = RealVehicleCostEngine.evaluate(
                        fuelEntries, maintenanceEntries, financialEntries,
                        RealCostPeriodFilter.CUSTOM, cur30.startMs, cur30.endMs, nowMs
                    )
                    costB = RealVehicleCostEngine.evaluate(
                        fuelEntries, maintenanceEntries, financialEntries,
                        RealCostPeriodFilter.CUSTOM, prev30.startMs, prev30.endMs, nowMs
                    )
                    title = "Últimos 30 dias vs 30 dias anteriores"
                    labelA = "30d atuais (${Formatters.formatShortDate(cur30.startMs)}–${Formatters.formatShortDate(cur30.endMs)})"
                    labelB = "30d anteriores (${Formatters.formatShortDate(prev30.startMs)}–${Formatters.formatShortDate(prev30.endMs)})"
                }
                RealCostPeriodFilter.CURRENT_YEAR -> {
                    val cur = costReportA.dateRange ?: return null
                    val calStart = Calendar.getInstance().apply { timeInMillis = cur.startMs; add(Calendar.YEAR, -1) }.timeInMillis
                    val calEnd = Calendar.getInstance().apply { timeInMillis = cur.endMs; add(Calendar.YEAR, -1) }.timeInMillis
                    val prevYearRange = ChartDateRange(calStart, calEnd)
                    rangeA = cur
                    rangeB = prevYearRange
                    costA = costReportA
                    costB = RealVehicleCostEngine.evaluate(
                        fuelEntries, maintenanceEntries, financialEntries,
                        RealCostPeriodFilter.CUSTOM, prevYearRange.startMs, prevYearRange.endMs, nowMs
                    )
                    title = "Ano atual vs mesmo período do ano anterior"
                    labelA = "Ano atual"
                    labelB = "Ano anterior equivalente"
                }
                else -> {
                    val cur = costReportA.dateRange ?: return null
                    val spanMs = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                    val prev = ChartDateRange(cur.startMs - spanMs, cur.startMs - 1L)
                    rangeA = cur
                    rangeB = prev
                    costA = costReportA
                    costB = RealVehicleCostEngine.evaluate(
                        fuelEntries, maintenanceEntries, financialEntries,
                        RealCostPeriodFilter.CUSTOM, prev.startMs, prev.endMs, nowMs
                    )
                    title = "${periodAFilter.label} vs período anterior equivalente"
                    labelA = "${periodAFilter.label} (${Formatters.formatShortDate(cur.startMs)}–${Formatters.formatShortDate(cur.endMs)})"
                    labelB = "Anterior (${Formatters.formatShortDate(prev.startMs)}–${Formatters.formatShortDate(prev.endMs)})"
                }
            }
        } else {
            val resolvedA = costReportA.dateRange
            rangeA = resolvedA ?: ChartDateRange(0L, nowMs)
            costA = costReportA
            costB = RealVehicleCostEngine.evaluate(
                fuelEntries, maintenanceEntries, financialEntries,
                periodBFilter, customBStartMs, customBEndMs, nowMs
            )
            rangeB = costB.dateRange
            title = "Comparação selecionada: ${periodAFilter.label} vs ${periodBFilter.label}"
            labelA = costA.periodLabel
            labelB = costB.periodLabel
        }

        val allCompleted = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries).completedCycles
        val cyclesA = allCompleted.filter {
            (costReportA.dateRange == null && compareMode == EvolutionCompareMode.CUSTOM_PAIR) ||
                it.endEntry.timestamp in rangeA.startMs..rangeA.endMs
        }
        val cyclesB = allCompleted.filter {
            rangeB == null || it.endEntry.timestamp in rangeB.startMs..rangeB.endMs
        }

        val targetFuelKeys = if (selectedFuelKey != null) listOf(selectedFuelKey) else fuelDisplayByKey.keys.toList()
        val fuelDeltas = targetFuelKeys.map { fKey ->
            val name = fuelDisplayByKey[fKey] ?: fKey
            val pureAll = allPureCyclesByFuel[fKey].orEmpty()
            val pureA = pureAll.filter {
                (costReportA.dateRange == null && compareMode == EvolutionCompareMode.CUSTOM_PAIR) ||
                    it.endEntry.timestamp in rangeA.startMs..rangeA.endMs
            }
            val pureB = pureAll.filter {
                rangeB == null || it.endEntry.timestamp in rangeB.startMs..rangeB.endMs
            }
            val avgA = pureA.takeIf { it.isNotEmpty() }?.let { l ->
                l.sumOf { it.distanceKm } / l.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
            }
            val avgB = pureB.takeIf { it.isNotEmpty() }?.let { l ->
                l.sumOf { it.distanceKm } / l.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
            }
            val comparableFuel = pureA.size >= MIN_CYCLES_FOR_CONSUMPTION_EVAL &&
                pureB.size >= MIN_CYCLES_FOR_CONSUMPTION_EVAL &&
                avgA != null && avgB != null && avgB > 0.0
            val deltaPct = if (comparableFuel) ((avgA!! - avgB!!) / avgB) * 100.0 else null
            val note = if (comparableFuel) {
                "Comparação válida (${pureA.size} vs ${pureB.size} ciclos)."
            } else {
                "Amostra insuficiente para comparar (exige ≥ $MIN_CYCLES_FOR_CONSUMPTION_EVAL ciclos em cada período)."
            }
            PeriodFuelConsumptionDelta(
                fuelName = name,
                periodAAvgKmL = avgA,
                periodACyclesCount = pureA.size,
                periodBAvgKmL = avgB,
                periodBCyclesCount = pureB.size,
                deltaPercent = deltaPct,
                isComparable = comparableFuel,
                note = note
            )
        }

        val categoryDeltas = listOf(
            buildCatDelta("FUEL", "Combustível", costA.periodFuelPaid, costB.periodFuelPaid),
            buildCatDelta("PREVENTIVE", "Manut. Preventiva", costA.periodPreventiveMaintenancePaid, costB.periodPreventiveMaintenancePaid),
            buildCatDelta("CORRECTIVE", "Manut. Corretiva", costA.periodCorrectiveMaintenancePaid, costB.periodCorrectiveMaintenancePaid),
            buildCatDelta("OTHER_SERV", "Outros Serviços", costA.periodOtherServicesMaintenancePaid, costB.periodOtherServicesMaintenancePaid),
            buildCatDelta("OTHER_FIN", "Outras Despesas", costA.periodOtherManualPaid, costB.periodOtherManualPaid)
        ).filter { it.periodAAmount > 0.0 || it.periodBAmount > 0.0 }

        val compatibilityNotes = mutableListOf<String>()
        val hasBData = costB.periodTotalPaid > 0.0 || cyclesB.isNotEmpty() || costB.periodDrivenKm > 0.0
        val hasAData = costA.periodTotalPaid > 0.0 || cyclesA.isNotEmpty() || costA.periodDrivenKm > 0.0
        if (!hasBData) {
            compatibilityNotes.add("Período de referência ($labelB) não possui registros suficientes para comparação percentual.")
        }
        if (compareMode == EvolutionCompareMode.CUSTOM_PAIR && costA.dateRange != null && costB.dateRange != null) {
            val daysA = ((costA.dateRange.endMs - costA.dateRange.startMs) / DAY_MS).coerceAtLeast(1L)
            val daysB = ((costB.dateRange.endMs - costB.dateRange.startMs) / DAY_MS).coerceAtLeast(1L)
            if (maxOf(daysA, daysB) > minOf(daysA, daysB) * 2L) {
                compatibilityNotes.add("Atenção: os períodos comparados têm durações distintas ($daysA dia(s) vs $daysB dia(s)).")
            }
        }

        val spendDeltaPct = if (costB.periodTotalPaid > 0.0) {
            ((costA.periodTotalPaid - costB.periodTotalPaid) / costB.periodTotalPaid) * 100.0
        } else null
        val costKmDeltaPct = if (costA.periodCostPerKm != null && costB.periodCostPerKm != null && costB.periodCostPerKm > 0.0) {
            ((costA.periodCostPerKm - costB.periodCostPerKm) / costB.periodCostPerKm) * 100.0
        } else null
        val drivenKmDeltaPct = if (costA.periodDrivenKm > 0.0 && costB.periodDrivenKm > 0.0) {
            ((costA.periodDrivenKm - costB.periodDrivenKm) / costB.periodDrivenKm) * 100.0
        } else null

        return PeriodEvolutionComparison(
            title = title,
            periodALabel = labelA,
            periodBLabel = labelB,
            isComparable = hasAData && hasBData,
            compatibilityNotes = compatibilityNotes,
            periodAPaidTotal = costA.periodTotalPaid,
            periodBPaidTotal = costB.periodTotalPaid,
            spendDeltaPercent = spendDeltaPct,
            periodAPendingTotal = costA.periodPendingTotal,
            periodBPendingTotal = costB.periodPendingTotal,
            periodACostPerKm = costA.periodCostPerKm,
            periodBCostPerKm = costB.periodCostPerKm,
            costPerKmDeltaPercent = costKmDeltaPct,
            periodADrivenKm = costA.periodDrivenKm,
            periodBDrivenKm = costB.periodDrivenKm,
            drivenKmDeltaPercent = drivenKmDeltaPct,
            periodACompletedCycles = cyclesA.size,
            periodBCompletedCycles = cyclesB.size,
            fuelComparisons = fuelDeltas,
            categoryDeltas = categoryDeltas
        )
    }

    private fun buildCatDelta(
        key: String,
        label: String,
        a: Double,
        b: Double
    ): PeriodCategorySpendDelta = PeriodCategorySpendDelta(
        key = key,
        label = label,
        periodAAmount = a,
        periodBAmount = b,
        deltaAmount = a - b,
        deltaPercent = if (b > 0.0) ((a - b) / b) * 100.0 else null
    )

    private data class TimelineBuildResult(
        val startOdo: Double?,
        val endOdo: Double?,
        val odoGain: Double,
        val items: List<VehicleEvolutionTimelineItem>
    )

    private fun buildTimelineAndOdometer(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        scopedCompletedCycles: List<FuelConsumptionCycle>,
        pureCyclesByFuel: Map<String, List<FuelConsumptionCycle>>,
        monthlyEvolution: List<MonthlyCostEvolutionPoint>
    ): TimelineBuildResult {
        val odometerReadings = buildList {
            fuelEntries.filter { it.odometer.isFinite() && it.odometer >= 0.0 }.forEach { add(it.timestamp to it.odometer) }
            maintenanceEntries.filter { it.isCompleted && it.odometer.isFinite() && it.odometer > 0.0 }.forEach { add(it.timestamp to it.odometer) }
        }.sortedWith(compareBy<Pair<Long, Double>>({ it.first }, { it.second }))

        val startOdo = odometerReadings.firstOrNull()?.second ?: vehicle?.initialOdometer
        val endOdo = odometerReadings.lastOrNull()?.second ?: vehicle?.currentOdometer
        val odoGain = if (startOdo != null && endOdo != null && endOdo > startOdo) endOdo - startOdo else 0.0

        val histAvgByFuelKey = pureCyclesByFuel.mapValues { (_, list) ->
            list.sumOf { it.distanceKm } / list.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        }

        val items = mutableListOf<VehicleEvolutionTimelineItem>()

        // 1. Abastecimentos individuais
        fuelEntries.forEach { f ->
            val stationInfo = f.gasStation.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
            val tankTag = if (f.isFullTank) "Tanque cheio" else "Parcial"
            val odoDelta = startOdo?.let { (f.odometer - it).coerceAtLeast(0.0) }
            items.add(
                VehicleEvolutionTimelineItem(
                    id = "tl_fuel_${f.id}",
                    timestamp = f.timestamp,
                    odometerKm = f.odometer.takeIf { it.isFinite() && it >= 0.0 },
                    deltaFromStartKm = odoDelta,
                    type = EvolutionTimelineType.FUEL_ENTRY,
                    filterCategory = EvolutionHistoryFilter.FUEL_ENTRY,
                    title = "Abastecimento • ${f.fuelType}$stationInfo",
                    description = "${Formatters.formatLiters(f.liters)} a ${Formatters.formatCurrency(f.pricePerLiter)}/L • $tankTag",
                    metricValue = Formatters.formatCurrency(f.totalPrice),
                    statusBadge = tankTag.uppercase(localeBr),
                    sentiment = EvolutionSentiment.NEUTRAL
                )
            )
        }

        // 2. Ciclos completos + detecção de variações relevantes de consumo
        scopedCompletedCycles.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            val baseline = if (!attr.isMixedFuel) histAvgByFuelKey[attr.fuelKey] else null
            val deltaPct = if (baseline != null && baseline > 0.0) {
                ((cycle.kmPerLiter - baseline) / baseline) * 100.0
            } else null
            val sentiment = when {
                deltaPct == null -> EvolutionSentiment.NEUTRAL
                deltaPct >= 3.0 -> EvolutionSentiment.POSITIVE
                deltaPct <= -5.0 -> EvolutionSentiment.NEGATIVE
                else -> EvolutionSentiment.NEUTRAL
            }
            val deltaSuffix = deltaPct?.let { " (${Formatters.formatSignedPercent(it)} vs média)" } ?: ""
            val odoDelta = startOdo?.let { (cycle.endEntry.odometer - it).coerceAtLeast(0.0) }

            items.add(
                VehicleEvolutionTimelineItem(
                    id = "tl_cycle_${cycle.cycleNumber}_${cycle.endEntry.id}",
                    timestamp = cycle.endEntry.timestamp,
                    odometerKm = cycle.endEntry.odometer,
                    deltaFromStartKm = odoDelta,
                    type = EvolutionTimelineType.FUEL_CYCLE,
                    filterCategory = EvolutionHistoryFilter.FUEL_CYCLE,
                    title = "Ciclo #${cycle.cycleNumber} • ${attr.fuelDisplayLabel}",
                    description = "${Formatters.formatNumber(cycle.distanceKm, 0)} km • ${Formatters.formatLiters(cycle.totalLiters)} • R$ ${Formatters.formatNumber(cycle.costPerKm, 2)}/km$deltaSuffix",
                    metricValue = "${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L",
                    statusBadge = if (attr.isMixedFuel) "MISTO" else "PURO",
                    sentiment = sentiment
                )
            )

            // Evento de alteração relevante no indicador de consumo (somente ciclo puro com base >= 2 ciclos)
            val pureCountForFuel = pureCyclesByFuel[attr.fuelKey]?.size ?: 0
            if (!attr.isMixedFuel && pureCountForFuel >= MIN_CYCLES_FOR_CONSUMPTION_EVAL &&
                deltaPct != null && abs(deltaPct) >= SIGNIFICANT_CYCLE_SHIFT_PERCENT && baseline != null
            ) {
                val improved = deltaPct > 0.0
                items.add(
                    VehicleEvolutionTimelineItem(
                        id = "tl_ind_cycle_${cycle.cycleNumber}_${cycle.endEntry.id}",
                        timestamp = cycle.endEntry.timestamp - 1L,
                        odometerKm = cycle.endEntry.odometer,
                        deltaFromStartKm = odoDelta,
                        type = EvolutionTimelineType.INDICATOR_SHIFT,
                        filterCategory = EvolutionHistoryFilter.INDICATOR,
                        title = if (improved) "Ganho de eficiência em ${attr.fuelName}" else "Variação relevante em ${attr.fuelName}",
                        description = "Ciclo #${cycle.cycleNumber} atingiu ${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L frente à média histórica de ${Formatters.formatNumber(baseline, 2)} km/L.",
                        metricValue = Formatters.formatSignedPercent(deltaPct),
                        statusBadge = "CONSUMO",
                        sentiment = if (improved) EvolutionSentiment.POSITIVE else EvolutionSentiment.NEGATIVE
                    )
                )
            }
        }

        // 3. Manutenções preventivas e corretivas realizadas
        maintenanceEntries
            .filter { it.isCompleted }
            .forEach { m ->
                val upperType = m.serviceType.trim().uppercase(localeBr)
                val tlType = when (upperType) {
                    "PREVENTIVE" -> EvolutionTimelineType.MAINT_PREVENTIVE
                    "CORRECTIVE" -> EvolutionTimelineType.MAINT_CORRECTIVE
                    else -> EvolutionTimelineType.MAINT_OTHER
                }
                val workshopInfo = m.workshop.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                val odoDelta = startOdo?.let { (m.odometer - it).coerceAtLeast(0.0) }
                items.add(
                    VehicleEvolutionTimelineItem(
                        id = "tl_maint_${m.id}",
                        timestamp = m.timestamp,
                        odometerKm = m.odometer.takeIf { it.isFinite() && it > 0.0 },
                        deltaFromStartKm = odoDelta,
                        type = tlType,
                        filterCategory = EvolutionHistoryFilter.MAINTENANCE,
                        title = "${tlType.label}: ${m.title}",
                        description = "Concluída$workshopInfo",
                        metricValue = Formatters.formatCurrency(m.cost),
                        statusBadge = when (upperType) {
                            "PREVENTIVE" -> "PREVENTIVA"
                            "CORRECTIVE" -> "CORRETIVA"
                            else -> "SERVIÇO"
                        },
                        sentiment = EvolutionSentiment.NEUTRAL
                    )
                )
            }

        // 4. Outras despesas registradas (exclui espelhos linkedMaintenanceId != null e TOLL/PEDAGIO legados)
        financialEntries
            .filter {
                it.linkedMaintenanceId == null &&
                    !it.category.equals("TOLL", ignoreCase = true) &&
                    !it.category.equals("PEDAGIO", ignoreCase = true)
            }
            .forEach { f ->
                val catLabel = FinancialExpenseCategory.fromId(f.category).label
                val statusLabel = if (f.isPaid) "PAGO" else "PENDENTE"
                items.add(
                    VehicleEvolutionTimelineItem(
                        id = "tl_fin_${f.id}",
                        timestamp = f.timestamp,
                        odometerKm = null,
                        deltaFromStartKm = null,
                        type = EvolutionTimelineType.FINANCIAL,
                        filterCategory = EvolutionHistoryFilter.FINANCIAL,
                        title = "$catLabel: ${f.description}",
                        description = if (f.isPaid) "Despesa paga contabilizada no custo real" else "Lançamento pendente (fora do custo pago)",
                        metricValue = Formatters.formatCurrency(f.amount),
                        statusBadge = statusLabel,
                        sentiment = if (f.isPaid) EvolutionSentiment.NEUTRAL else EvolutionSentiment.NEGATIVE
                    )
                )
            }

        // 5. Alterações relevantes no custo/km mensal consecutivo
        val reliableMonths = monthlyEvolution.filter { it.monthCostPerKm != null && (it.monthDrivenKm ?: 0.0) > 0.0 }
        for (i in 1 until reliableMonths.size) {
            val prev = reliableMonths[i - 1]
            val cur = reliableMonths[i]
            val prevVal = prev.monthCostPerKm ?: continue
            val curVal = cur.monthCostPerKm ?: continue
            if (prevVal > 0.0) {
                val deltaPct = ((curVal - prevVal) / prevVal) * 100.0
                if (abs(deltaPct) >= SIGNIFICANT_MONTH_COST_KM_SHIFT_PERCENT) {
                    val monthEndTs = parseMonthEndTimestamp(cur.monthKey) ?: continue
                    val cheaper = deltaPct < 0.0
                    items.add(
                        VehicleEvolutionTimelineItem(
                            id = "tl_ind_cost_${cur.monthKey}",
                            timestamp = monthEndTs,
                            odometerKm = null,
                            deltaFromStartKm = null,
                            type = EvolutionTimelineType.INDICATOR_SHIFT,
                            filterCategory = EvolutionHistoryFilter.INDICATOR,
                            title = if (cheaper) "Redução no R$/km em ${cur.label}" else "Alta no R$/km em ${cur.label}",
                            description = "Custo real passou de R$ ${Formatters.formatNumber(prevVal, 2)}/km (${prev.label}) para R$ ${Formatters.formatNumber(curVal, 2)}/km.",
                            metricValue = Formatters.formatSignedPercent(deltaPct),
                            statusBadge = "CUSTO/KM",
                            sentiment = if (cheaper) EvolutionSentiment.POSITIVE else EvolutionSentiment.NEGATIVE
                        )
                    )
                }
            }
        }

        // 6. Marcos reais de odômetro a cada 5.000 km cruzados entre registros reais
        if (odometerReadings.size >= 2) {
            var nextMilestone = (((odometerReadings.first().second / ODOMETER_MILESTONE_STEP_KM).toLong()) + 1L) * ODOMETER_MILESTONE_STEP_KM
            odometerReadings.forEach { (ts, odo) ->
                if (odo >= nextMilestone) {
                    val crossed = ((odo / ODOMETER_MILESTONE_STEP_KM).toLong()) * ODOMETER_MILESTONE_STEP_KM
                    items.add(
                        VehicleEvolutionTimelineItem(
                            id = "tl_odo_${crossed.toLong()}",
                            timestamp = ts + 1L,
                            odometerKm = odo,
                            deltaFromStartKm = startOdo?.let { (odo - it).coerceAtLeast(0.0) },
                            type = EvolutionTimelineType.ODOMETER_MILESTONE,
                            filterCategory = EvolutionHistoryFilter.INDICATOR,
                            title = "Marco de odômetro: ${Formatters.formatNumber(crossed, 0)} km",
                            description = "Veículo ultrapassou ${Formatters.formatNumber(crossed, 0)} km reais registrados.",
                            metricValue = "${Formatters.formatNumber(odo, 0)} km",
                            statusBadge = "ODÔMETRO",
                            sentiment = EvolutionSentiment.NEUTRAL
                        )
                    )
                    nextMilestone = crossed + ODOMETER_MILESTONE_STEP_KM
                }
            }
        }

        val sorted = items.sortedWith(
            compareByDescending<VehicleEvolutionTimelineItem> { it.timestamp }
                .thenByDescending { it.odometerKm ?: -1.0 }
                .thenBy { it.id }
        )

        return TimelineBuildResult(startOdo, endOdo, odoGain, sorted)
    }

    private fun parseMonthEndTimestamp(monthKey: String): Long? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM", localeBr)
            val date = fmt.parse(monthKey) ?: return null
            val cal = Calendar.getInstance().apply {
                time = date
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 0)
            }
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }

    private fun buildInterpretations(
        periodLabel: String,
        consumptionSeries: List<FuelConsumptionEvolutionSeries>,
        costPerKmSummary: EvolutionCostPerKmSummary,
        spendingSummary: EvolutionSpendingSummary,
        comparison: PeriodEvolutionComparison?
    ): List<EvolutionInterpretation> {
        val list = mutableListOf<EvolutionInterpretation>()

        // 1. Consumo por combustível (somente quando há amostra suficiente)
        val evaluatedConsumption = consumptionSeries.filter { it.trendDirection != ConsumptionTrendDirection.INSUFFICIENT }
        if (evaluatedConsumption.isNotEmpty()) {
            evaluatedConsumption.forEach { s ->
                val sentiment = when (s.trendDirection) {
                    ConsumptionTrendDirection.IMPROVED -> EvolutionSentiment.POSITIVE
                    ConsumptionTrendDirection.WORSE -> EvolutionSentiment.NEGATIVE
                    else -> EvolutionSentiment.NEUTRAL
                }
                val title = when (s.trendDirection) {
                    ConsumptionTrendDirection.IMPROVED -> "Consumo com ${s.fuelName} apresentou melhora"
                    ConsumptionTrendDirection.WORSE -> "Consumo com ${s.fuelName} apresentou piora"
                    else -> "Consumo com ${s.fuelName} permaneceu relativamente estável"
                }
                val pctText = s.halfShiftPercent?.let { " (${Formatters.formatSignedPercent(it)})" } ?: ""
                list.add(
                    EvolutionInterpretation(
                        id = "interp_cons_${s.fuelKey}",
                        title = title,
                        description = "${s.trendExplanation}$pctText".trim(),
                        basisNote = "Base: ${s.validCyclesCount} ciclo(s) completo(s) homogêneo(s) em $periodLabel.",
                        sentiment = sentiment
                    )
                )
            }
        } else {
            list.add(
                EvolutionInterpretation(
                    id = "interp_cons_insufficient",
                    title = "Consumo sem dados suficientes para tendência",
                    description = "Não existem ciclos completos homogêneos suficientes em $periodLabel para concluir melhora ou piora de consumo sem distorção.",
                    basisNote = "Exige ao menos $MIN_CYCLES_FOR_TREND_SPLIT ciclos puros do mesmo combustível no recorte (ou comparação entre períodos com ≥ $MIN_CYCLES_FOR_CONSUMPTION_EVAL ciclos cada).",
                    sentiment = EvolutionSentiment.NEUTRAL
                )
            )
        }

        // 2. Custo real por km
        if (costPerKmSummary.hasReliableCostPerKm && costPerKmSummary.periodCostPerKm != null) {
            val deltaKm = costPerKmSummary.costPerKmDeltaVsPreviousPercent
            val (title, sentiment) = when {
                deltaKm == null -> "Custo real/km apurado em $periodLabel" to EvolutionSentiment.NEUTRAL
                deltaKm >= 5.0 -> "Custo por quilômetro aumentou frente ao período anterior" to EvolutionSentiment.NEGATIVE
                deltaKm <= -5.0 -> "Custo por quilômetro reduziu frente ao período anterior" to EvolutionSentiment.POSITIVE
                else -> "Custo por quilômetro manteve estabilidade" to EvolutionSentiment.NEUTRAL
            }
            val deltaDesc = deltaKm?.let { " Variação de ${Formatters.formatSignedPercent(it)} em relação à janela comparada." } ?: ""
            list.add(
                EvolutionInterpretation(
                    id = "interp_cost_km",
                    title = title,
                    description = "Custo real consolidado de R$ ${Formatters.formatNumber(costPerKmSummary.periodCostPerKm, 2)}/km sobre ${Formatters.formatNumber(costPerKmSummary.periodDrivenKm, 0)} km medidos.$deltaDesc",
                    basisNote = "Referência: metodologia Etapa 6 (somente gastos pagos dentro da janela de odômetro).",
                    sentiment = sentiment
                )
            )
        } else {
            list.add(
                EvolutionInterpretation(
                    id = "interp_cost_km_insufficient",
                    title = "Custo por km indisponível no recorte",
                    description = costPerKmSummary.unavailableReason ?: "Não existem leituras suficientes de odômetro para apurar custo real/km em $periodLabel.",
                    basisNote = "Requer ≥ 2 leituras compatíveis de odômetro e gastos pagos associados.",
                    sentiment = EvolutionSentiment.NEUTRAL
                )
            )
        }

        // 3. Manutenção vs meses anteriores
        val months = spendingSummary.monthlyPoints
        if (months.size >= 2) {
            val latest = months.last()
            val prevMonths = months.dropLast(1)
            val avgPrevMaint = prevMonths.map { it.totalMaintenancePaid }.average()
            if (avgPrevMaint > 0.0 && latest.totalMaintenancePaid > avgPrevMaint * 1.25) {
                val pct = ((latest.totalMaintenancePaid - avgPrevMaint) / avgPrevMaint) * 100.0
                list.add(
                    EvolutionInterpretation(
                        id = "interp_maint_spike",
                        title = "Gastos com manutenção foram superiores aos meses anteriores",
                        description = "Em ${latest.label}, manutenções concluídas somaram ${Formatters.formatCurrency(latest.totalMaintenancePaid)} (${Formatters.formatSignedPercent(pct)} frente à média anterior de ${Formatters.formatCurrency(avgPrevMaint)}).",
                        basisNote = "Base: ${months.size} meses com despesas pagas em $periodLabel.",
                        sentiment = EvolutionSentiment.NEGATIVE
                    )
                )
            }
        }

        // 4. Comparação direta quando válida
        if (comparison != null && !comparison.isComparable && comparison.compatibilityNotes.isNotEmpty()) {
            list.add(
                EvolutionInterpretation(
                    id = "interp_cmp_note",
                    title = "Limitação na comparação de períodos",
                    description = comparison.compatibilityNotes.first(),
                    basisNote = comparison.title,
                    sentiment = EvolutionSentiment.NEUTRAL
                )
            )
        }

        return list
    }
}
