package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChartsSectionTab(val label: String, val testTag: String) {
    VISAO_GERAL("Visão Geral", "charts_tab_visao_geral"),
    COMPARATIVO("Comparativo", "charts_tab_comparativo"),
    INDIVIDUAL("Individual", "charts_tab_individual"),
    POSTOS("Postos", "charts_tab_postos"),
    PERIODOS("Períodos", "charts_tab_periodos"),
    RANKINGS("Melhores", "charts_tab_rankings")
}

object ChartsUiSectionTagHelper {
    fun slug(raw: String): String {
        val normalized = java.text.Normalizer.normalize(raw.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return normalized
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "item" }
    }
}

data class CycleAttribution(
    val fuelName: String,
    val fuelKey: String,
    val isMixedFuel: Boolean,
    val involvedFuelKeys: Set<String>,
    val stationName: String,
    val stationKey: String,
    val isMixedStations: Boolean,
    val involvedStationKeys: Set<String>
) {
    val fuelDisplayLabel: String
        get() = if (isMixedFuel) ChartsAdvancedAnalytics.MIXED_FUELS_LABEL else fuelName

    val stationDisplayLabel: String
        get() = if (isMixedStations) ChartsAdvancedAnalytics.MIXED_STATIONS_LABEL else stationName
}

data class ChartsFilterOptions(
    val availableFuels: List<String> = emptyList(),
    val fuelsWithData: List<String> = emptyList(),
    val availableStations: List<String> = emptyList()
)

data class FuelComparisonMetrics(
    val fuelName: String,
    val entriesCount: Int,
    val validCyclesCount: Int,
    val mixedCyclesExcludedCount: Int,
    val totalLiters: Double,
    val totalSpent: Double,
    val avgPricePerLiter: Double?,
    val avgKmPerLiter: Double?,
    val costPerKm: Double?,
    val bestCycleKmPerLiter: Double?,
    val bestCycleCostPerKm: Double?,
    val costDiffVsBestPercent: Double?,
    val priceDiffVsLowestPercent: Double?,
    val kmPerLiterDiffVsBestPercent: Double? = null,
    val isBestEconomic: Boolean = false
)

data class FuelComparisonReport(
    val selectedFuels: List<String> = emptyList(),
    val metrics: List<FuelComparisonMetrics> = emptyList(),
    val bestEconomicFuelName: String? = null,
    val bestConsumptionFuelName: String? = null,
    val lowestPriceFuelName: String? = null,
    val hasDefinitiveWinnerSample: Boolean = false,
    val verdictMessage: String = ""
)

enum class ConsumptionTrend(val label: String) {
    IMPROVING("Em melhora"),
    STABLE("Estável"),
    WORSENING("Em queda"),
    INSUFFICIENT_DATA("Amostra insuficiente")
}

data class CycleVariationPoint(
    val cycleNumber: Int,
    val dateMs: Long,
    val kmPerLiter: Double,
    val costPerKm: Double,
    val deltaKmPerLiter: Double?,
    val deltaPercent: Double?
)

data class StationPeriodPoint(
    val periodLabel: String,
    val avgKmPerLiter: Double,
    val validCyclesCount: Int,
    val costPerKm: Double? = null,
    val avgPricePerLiter: Double? = null
)

data class IndividualFuelAnalysisReport(
    val selectedFuel: String = FuelTypeCatalog.GASOLINA_COMUM,
    val entriesCountInPeriod: Int = 0,
    val validCyclesInPeriod: Int = 0,
    val mixedCyclesInPeriod: Int = 0,
    val periodAvgKmPerLiter: Double? = null,
    val periodCostPerKm: Double? = null,
    val periodAvgPricePerLiter: Double? = null,
    val periodTotalSpent: Double = 0.0,
    val periodTotalLiters: Double = 0.0,
    val historicalEntriesCount: Int = 0,
    val historicalValidCyclesCount: Int = 0,
    val historicalAvgKmPerLiter: Double? = null,
    val historicalCostPerKm: Double? = null,
    val previousPeriodAvgKmPerLiter: Double? = null,
    val previousPeriodCostPerKm: Double? = null,
    val previousPeriodAvgPricePerLiter: Double? = null,
    val vsPreviousPeriodKmLPercent: Double? = null,
    val vsPreviousPeriodCostKmPercent: Double? = null,
    val vsPreviousPeriodPricePercent: Double? = null,
    val vsHistoricalKmLPercent: Double? = null,
    val vsHistoricalCostKmPercent: Double? = null,
    val periodBestCycleKmPerLiter: Double? = null,
    val periodBestCycleDateMs: Long? = null,
    val periodWorstCycleKmPerLiter: Double? = null,
    val periodWorstCycleDateMs: Long? = null,
    val bestCycleKmPerLiter: Double? = null,
    val bestCycleCostPerKm: Double? = null,
    val bestCycleDateMs: Long? = null,
    val worstCycleKmPerLiter: Double? = null,
    val worstCycleCostPerKm: Double? = null,
    val worstCycleDateMs: Long? = null,
    val cycleVariations: List<CycleVariationPoint> = emptyList(),
    val trendStatus: ConsumptionTrend = ConsumptionTrend.INSUFFICIENT_DATA,
    val trendDeltaPercent: Double? = null,
    val hasReliableEvaluation: Boolean = false,
    val evaluationHeadline: String = "",
    val evaluationDetails: List<String> = emptyList(),
    val bestYieldPeriodLabel: String? = null,
    val bestYieldPeriodKmPerLiter: Double? = null,
    val bestYieldPeriodCyclesCount: Int = 0,
    val consumptionPoints: List<ChartDataPoint> = emptyList(),
    val pricePoints: List<ChartDataPoint> = emptyList(),
    val periodSummaries: List<PeriodComparisonRow> = emptyList()
)

data class StationPerformanceMetrics(
    val stationName: String,
    val refuelCount: Int,
    val validCyclesCount: Int,
    val totalLiters: Double,
    val totalSpent: Double,
    val avgPricePerLiter: Double?,
    val avgKmPerLiter: Double?,
    val costPerKm: Double?,
    val bestCycleKmPerLiter: Double?,
    val worstCycleKmPerLiter: Double? = null,
    val periodYieldEvolution: List<StationPeriodPoint> = emptyList(),
    val isBestEfficiency: Boolean = false,
    val isLowestCostPerKm: Boolean = false,
    val isLowestAvgPrice: Boolean = false,
    val reliabilityNote: String = ""
)

data class MixedStationCycleInfo(
    val cycleNumber: Int,
    val endTimestamp: Long,
    val distanceKm: Double,
    val kmPerLiter: Double,
    val involvedStationsLabel: String
)

data class StationComparisonReport(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val selectedStationFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val stations: List<StationPerformanceMetrics> = emptyList(),
    val mixedStationCycles: List<MixedStationCycleInfo> = emptyList(),
    val bestEfficiencyStation: String? = null,
    val lowestCostPerKmStation: String? = null,
    val lowestAvgPriceStation: String? = null,
    val hasSufficientSampleForWinner: Boolean = false,
    val verdictMessage: String = ""
)

data class PeriodComparisonRow(
    val periodKey: String,
    val periodLabel: String,
    val dateRange: ChartDateRange,
    val entriesCount: Int,
    val validCyclesCount: Int,
    val mixedCyclesExcludedCount: Int,
    val totalLiters: Double,
    val totalSpent: Double,
    val avgPricePerLiter: Double?,
    val avgKmPerLiter: Double?,
    val costPerKm: Double?,
    val bestCycleKmPerLiter: Double?
)

data class PeriodDeltaComparison(
    val periodALabel: String,
    val periodBLabel: String,
    val kmPerLiterDeltaAbs: Double?,
    val kmPerLiterDeltaPercent: Double?,
    val costPerKmDeltaAbs: Double?,
    val costPerKmDeltaPercent: Double?,
    val avgPriceDeltaAbs: Double?,
    val avgPriceDeltaPercent: Double?,
    val spentDeltaPercent: Double?
)

data class PeriodComparisonReport(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val rows: List<PeriodComparisonRow> = emptyList(),
    val periodASelection: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
    val periodBSelection: ChartPeriodFilter = ChartPeriodFilter.LAST_90_DAYS,
    val periodARow: PeriodComparisonRow? = null,
    val periodBRow: PeriodComparisonRow? = null,
    val delta: PeriodDeltaComparison? = null,
    val bestPeriodLabel: String? = null
)

data class BestResultRankingCard(
    val id: String,
    val title: String,
    val winnerName: String?,
    val primaryMetricText: String?,
    val secondaryDetailText: String,
    val sampleCount: Int,
    val sampleUnitLabel: String,
    val hasSufficientSample: Boolean,
    val emptyOrInsufficientMessage: String
)

data class BestResultsRankingsReport(
    val lowestCostPerKmFuel: BestResultRankingCard,
    val bestConsumptionFuel: BestResultRankingCard,
    val bestProvenStation: BestResultRankingCard,
    val lowestCostPerKmStation: BestResultRankingCard = ChartsAdvancedAnalytics.emptyStationCostRankingCard(),
    val bestYieldPeriod: BestResultRankingCard,
    val lowestAvgPricePerLiter: BestResultRankingCard
)

data class ChartsAdvancedBundle(
    val filterOptions: ChartsFilterOptions = ChartsFilterOptions(),
    val fuelComparison: FuelComparisonReport = FuelComparisonReport(),
    val individualAnalysis: IndividualFuelAnalysisReport = IndividualFuelAnalysisReport(),
    val stationPerformance: StationComparisonReport = StationComparisonReport(),
    val periodComparison: PeriodComparisonReport = PeriodComparisonReport(),
    val bestResultsRankings: BestResultsRankingsReport = ChartsAdvancedAnalytics.emptyRankingsReport()
)

/**
 * Núcleo analítico avançado para o módulo de Gráficos do AUTOVEX 2.0.
 *
 * Princípios invioláveis:
 * - 100% offline e determinístico sobre os registros reais do veículo.
 * - Nunca utiliza a regra fixa de 70% para declarar rentabilidade.
 * - Nunca declara vencedor apenas pelo menor preço por litro.
 * - Ciclos com múltiplos combustíveis são marcados como CICLO COM COMBUSTÍVEL MISTO.
 * - Ciclos com múltiplos postos (ou mistura com posto não informado) são marcados como
 *   CICLO COM POSTOS MISTOS e nunca atribuídos integralmente a um único posto.
 * - Registros sem posto são classificados explicitamente como POSTO NÃO INFORMADO.
 * - Rankings exigem amostra mínima (>= 2 ciclos válidos ou >= 2 abastecimentos para preço/L);
 *   caso contrário retornam "DADOS INSUFICIENTES PARA CLASSIFICAÇÃO.".
 */
object ChartsAdvancedAnalytics {

    const val FILTER_ALL = "TODOS"
    const val UNKNOWN_STATION_LABEL = "POSTO NÃO INFORMADO"
    const val MIXED_STATIONS_LABEL = "CICLO COM POSTOS MISTOS"
    const val MIXED_FUELS_LABEL = "CICLO COM COMBUSTÍVEL MISTO"
    const val INSUFFICIENT_RANKING_DATA = "DADOS INSUFICIENTES PARA CLASSIFICAÇÃO."
    const val MIN_CYCLES_FOR_RANKING = 2
    const val MIN_ENTRIES_FOR_PRICE_RANKING = 2

    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun isAllFilter(value: String?): Boolean =
        value.isNullOrBlank() || value.trim().equals(FILTER_ALL, ignoreCase = true)

    fun normalizeFuelName(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        return cleaned.ifEmpty { FuelTypeCatalog.GASOLINA_COMUM }
    }

    fun fuelKey(raw: String?): String = normalizeFuelName(raw).lowercase(localeBr)

    fun matchesFuel(entryFuel: String?, filterFuel: String): Boolean {
        if (isAllFilter(filterFuel)) return true
        return fuelKey(entryFuel) == fuelKey(filterFuel)
    }

    fun normalizeStationName(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        return cleaned.ifEmpty { UNKNOWN_STATION_LABEL }
    }

    fun stationKey(raw: String?): String = normalizeStationName(raw).lowercase(localeBr)

    fun matchesStation(entryStation: String?, filterStation: String): Boolean {
        if (isAllFilter(filterStation)) return true
        return stationKey(entryStation) == stationKey(filterStation)
    }

    fun attributeCycle(cycle: FuelConsumptionCycle): CycleAttribution {
        val cycleEntries = listOf(cycle.startEntry) + cycle.partialEntries + listOf(cycle.endEntry)

        val fuelNamesByKey = linkedMapOf<String, String>()
        val stationNamesByKey = linkedMapOf<String, String>()

        cycleEntries.forEach { entry ->
            val fName = normalizeFuelName(entry.fuelType)
            val fKey = fuelKey(fName)
            fuelNamesByKey.putIfAbsent(fKey, fName)

            val sName = normalizeStationName(entry.gasStation)
            val sKey = stationKey(sName)
            stationNamesByKey.putIfAbsent(sKey, sName)
        }

        val isMixedFuel = fuelNamesByKey.size > 1
        val isMixedStations = stationNamesByKey.size > 1

        val singleFuel = if (!isMixedFuel) fuelNamesByKey.values.first() else MIXED_FUELS_LABEL
        val singleStation = if (!isMixedStations) stationNamesByKey.values.first() else MIXED_STATIONS_LABEL

        return CycleAttribution(
            fuelName = singleFuel,
            fuelKey = if (!isMixedFuel) fuelNamesByKey.keys.first() else MIXED_FUELS_LABEL.lowercase(localeBr),
            isMixedFuel = isMixedFuel,
            involvedFuelKeys = fuelNamesByKey.keys.toSet(),
            stationName = singleStation,
            stationKey = if (!isMixedStations) stationNamesByKey.keys.first() else MIXED_STATIONS_LABEL.lowercase(localeBr),
            isMixedStations = isMixedStations,
            involvedStationKeys = stationNamesByKey.keys.toSet()
        )
    }

    fun extractFilterOptions(entries: List<FuelEntryEntity>): ChartsFilterOptions {
        val catalogFuels = FuelTypeCatalog.selectorOptions
            .filterNot { it.equals(FuelTypeCatalog.OUTROS, ignoreCase = true) }

        val dataFuelMap = linkedMapOf<String, String>()
        val stationMap = linkedMapOf<String, String>()

        entries.sortedByDescending { it.timestamp }.forEach { entry ->
            val fName = normalizeFuelName(entry.fuelType)
            val fKey = fuelKey(fName)
            if (fKey != "1.0 flex" && !fName.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
                dataFuelMap.putIfAbsent(fKey, fName)
            }

            val sName = normalizeStationName(entry.gasStation)
            stationMap.putIfAbsent(stationKey(sName), sName)
        }

        val orderedFuels = mutableListOf<String>()
        val seenFuelKeys = mutableSetOf<String>()

        // Primeiro combustíveis realmente usados nos dados, preservando ordem intuitiva
        dataFuelMap.forEach { (key, display) ->
            if (seenFuelKeys.add(key)) {
                orderedFuels.add(display)
            }
        }
        // Em seguida catálogo padrão restante
        catalogFuels.forEach { preset ->
            val key = fuelKey(preset)
            if (seenFuelKeys.add(key)) {
                orderedFuels.add(preset)
            }
        }

        val unknownKey = stationKey(UNKNOWN_STATION_LABEL)
        val knownStations = stationMap
            .filterKeys { it != unknownKey }
            .values
            .sortedBy { it.lowercase(localeBr) }
        val orderedStations = if (stationMap.containsKey(unknownKey)) {
            knownStations + UNKNOWN_STATION_LABEL
        } else {
            knownStations
        }

        return ChartsFilterOptions(
            availableFuels = orderedFuels,
            fuelsWithData = dataFuelMap.values.toList(),
            availableStations = orderedStations
        )
    }

    fun buildAdvancedBundle(
        fuelEntries: List<FuelEntryEntity>,
        globalPeriodFilter: ChartPeriodFilter,
        globalFuelFilter: String,
        globalStationFilter: String,
        customStartMs: Long?,
        customEndMs: Long?,
        comparisonSelectedFuels: Set<String>,
        individualSelectedFuel: String?,
        stationSectionFuelFilter: String,
        periodSectionFuelFilter: String,
        periodCompareA: ChartPeriodFilter,
        periodCompareB: ChartPeriodFilter,
        nowMs: Long = System.currentTimeMillis()
    ): ChartsAdvancedBundle {
        val options = extractFilterOptions(fuelEntries)
        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val range = ChartsDomainUtils.resolveDateRange(globalPeriodFilter, customStartMs, customEndMs, nowMs)

        val resolvedComparisonFuels = if (comparisonSelectedFuels.isNotEmpty()) {
            comparisonSelectedFuels.toList()
        } else {
            options.fuelsWithData
        }

        val resolvedIndividualFuel = individualSelectedFuel
            ?.takeIf { it.isNotBlank() && !isAllFilter(it) }
            ?: globalFuelFilter.takeIf { it.isNotBlank() && !isAllFilter(it) }
            ?: options.fuelsWithData.firstOrNull()
            ?: FuelTypeCatalog.GASOLINA_COMUM

        val comparisonReport = buildFuelComparisonReport(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            selectedFuels = resolvedComparisonFuels,
            range = range,
            stationFilter = globalStationFilter
        )

        val individualReport = buildIndividualFuelAnalysisReport(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            selectedFuel = resolvedIndividualFuel,
            activeRange = range,
            stationFilter = globalStationFilter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )

        val stationReport = buildStationComparisonReport(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            range = range,
            fuelFilter = stationSectionFuelFilter,
            stationFilter = globalStationFilter
        )

        val periodComparisonReport = buildPeriodComparisonReport(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            fuelFilter = periodSectionFuelFilter,
            stationFilter = globalStationFilter,
            periodA = periodCompareA,
            periodB = periodCompareB,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )

        val rankingsReport = buildBestResultsRankings(
            allEntries = fuelEntries,
            completedCycles = fullAnalysis.completedCycles,
            range = range,
            nowMs = nowMs
        )

        return ChartsAdvancedBundle(
            filterOptions = options,
            fuelComparison = comparisonReport,
            individualAnalysis = individualReport,
            stationPerformance = stationReport,
            periodComparison = periodComparisonReport,
            bestResultsRankings = rankingsReport
        )
    }

    fun buildFuelComparisonReport(
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        selectedFuels: List<String>,
        range: ChartDateRange,
        stationFilter: String = FILTER_ALL
    ): FuelComparisonReport {
        val isAllStations = isAllFilter(stationFilter)
        val distinctSelected = selectedFuels
            .map { normalizeFuelName(it) }
            .distinctBy { fuelKey(it) }

        if (distinctSelected.isEmpty()) {
            return FuelComparisonReport(
                selectedFuels = emptyList(),
                metrics = emptyList(),
                verdictMessage = "Selecione 2 ou mais combustíveis para comparar consumo real, custo por quilômetro e preço médio."
            )
        }

        val entriesInContext = allEntries.filter { entry ->
            entry.timestamp in range.startMs..range.endMs &&
                (isAllStations || matchesStation(entry.gasStation, stationFilter))
        }

        val cyclesInRange = completedCycles.filter { cycle ->
            cycle.endEntry.timestamp in range.startMs..range.endMs
        }

        val rawMetrics = distinctSelected.map { fuel ->
            val fKey = fuelKey(fuel)
            val fuelEntries = entriesInContext.filter { fuelKey(it.fuelType) == fKey }
            val totalLiters = fuelEntries.sumOf { it.liters }
            val totalSpent = fuelEntries.sumOf { it.totalPrice }
            val avgPrice = if (totalLiters > 0.0) totalSpent / totalLiters else null

            var mixedExcluded = 0
            val cleanCycles = cyclesInRange.filter { cycle ->
                val attr = attributeCycle(cycle)
                val stationMatches = if (isAllStations) {
                    true
                } else {
                    !attr.isMixedStations && attr.stationKey == stationKey(stationFilter)
                }

                if (!stationMatches) {
                    false
                } else if (attr.isMixedFuel) {
                    if (attr.involvedFuelKeys.contains(fKey)) {
                        mixedExcluded++
                    }
                    false
                } else {
                    attr.fuelKey == fKey
                }
            }

            val totalCycleDist = cleanCycles.sumOf { it.distanceKm }
            val totalCycleLiters = cleanCycles.sumOf { it.totalLiters }
            val totalCycleCost = cleanCycles.sumOf { it.totalCost }

            val avgKmL = if (cleanCycles.isNotEmpty() && totalCycleLiters > 0.0) {
                totalCycleDist / totalCycleLiters
            } else null

            val costKm = if (cleanCycles.isNotEmpty() && totalCycleDist > 0.0 && totalCycleCost > 0.0) {
                totalCycleCost / totalCycleDist
            } else null

            FuelComparisonMetrics(
                fuelName = fuel,
                entriesCount = fuelEntries.size,
                validCyclesCount = cleanCycles.size,
                mixedCyclesExcludedCount = mixedExcluded,
                totalLiters = totalLiters,
                totalSpent = totalSpent,
                avgPricePerLiter = avgPrice,
                avgKmPerLiter = avgKmL,
                costPerKm = costKm,
                bestCycleKmPerLiter = cleanCycles.maxOfOrNull { it.kmPerLiter },
                bestCycleCostPerKm = cleanCycles.minOfOrNull { it.costPerKm },
                costDiffVsBestPercent = null,
                priceDiffVsLowestPercent = null
            )
        }

        val minCostPerKm = rawMetrics.mapNotNull { it.costPerKm }.minOrNull()
        val minAvgPrice = rawMetrics.mapNotNull { it.avgPricePerLiter }.minOrNull()
        val maxAvgKmPerLiter = rawMetrics.mapNotNull { it.avgKmPerLiter }.maxOrNull()
        val comparableWithCostKm = rawMetrics.filter { it.costPerKm != null }
        val comparableWithKmL = rawMetrics.filter { it.avgKmPerLiter != null }

        val hasDefinitiveSample = comparableWithCostKm.count { it.validCyclesCount >= MIN_CYCLES_FOR_RANKING } >= 2

        val bestEconomicFuelName = if (hasDefinitiveSample && minCostPerKm != null) {
            comparableWithCostKm
                .filter { it.validCyclesCount >= MIN_CYCLES_FOR_RANKING }
                .minByOrNull { it.costPerKm ?: Double.MAX_VALUE }
                ?.fuelName
        } else null

        val bestConsumptionFuelName = if (comparableWithKmL.count { it.validCyclesCount >= MIN_CYCLES_FOR_RANKING } >= 2) {
            comparableWithKmL
                .filter { it.validCyclesCount >= MIN_CYCLES_FOR_RANKING }
                .maxByOrNull { it.avgKmPerLiter ?: Double.MIN_VALUE }
                ?.fuelName
        } else null

        val lowestPriceFuelName = rawMetrics
            .filter { it.avgPricePerLiter != null && it.entriesCount >= MIN_ENTRIES_FOR_PRICE_RANKING }
            .takeIf { it.size >= 2 }
            ?.minByOrNull { it.avgPricePerLiter ?: Double.MAX_VALUE }
            ?.fuelName

        val enrichedMetrics = rawMetrics.map { item ->
            val costDiff = if (minCostPerKm != null && minCostPerKm > 0.0 && item.costPerKm != null) {
                ((item.costPerKm - minCostPerKm) / minCostPerKm) * 100.0
            } else null
            val priceDiff = if (minAvgPrice != null && minAvgPrice > 0.0 && item.avgPricePerLiter != null) {
                ((item.avgPricePerLiter - minAvgPrice) / minAvgPrice) * 100.0
            } else null
            val kmLDiff = if (maxAvgKmPerLiter != null && maxAvgKmPerLiter > 0.0 && item.avgKmPerLiter != null) {
                ((item.avgKmPerLiter - maxAvgKmPerLiter) / maxAvgKmPerLiter) * 100.0
            } else null

            item.copy(
                costDiffVsBestPercent = costDiff,
                priceDiffVsLowestPercent = priceDiff,
                kmPerLiterDiffVsBestPercent = kmLDiff,
                isBestEconomic = bestEconomicFuelName != null && fuelKey(item.fuelName) == fuelKey(bestEconomicFuelName)
            )
        }

        val verdict = when {
            distinctSelected.size < 2 ->
                "Selecione ao menos 2 combustíveis para comparar custo por km (R$/km) e consumo real (km/L)."
            comparableWithCostKm.size < 2 ->
                "Dados insuficientes de ciclos fechados para 2 ou mais combustíveis neste recorte. O AUTOVEX não utiliza a regra fixa de 70% e não proclama vencedor apenas pelo preço por litro."
            hasDefinitiveSample && bestEconomicFuelName != null -> {
                val priceWarning = if (lowestPriceFuelName != null && fuelKey(lowestPriceFuelName) != fuelKey(bestEconomicFuelName)) {
                    " ($lowestPriceFuelName tem menor preço/L, mas $bestEconomicFuelName entregou menor custo por km real)"
                } else ""
                "Resultado econômico baseado em R$/km real em ciclos fechados neste veículo ($bestEconomicFuelName com menor custo/km no recorte)$priceWarning."
            }
            else ->
                "Dados insuficientes para conclusão definitiva: exige ≥ $MIN_CYCLES_FOR_RANKING ciclos fechados homogêneos em ao menos 2 combustíveis comparados."
        }

        return FuelComparisonReport(
            selectedFuels = distinctSelected,
            metrics = enrichedMetrics,
            bestEconomicFuelName = bestEconomicFuelName,
            bestConsumptionFuelName = bestConsumptionFuelName,
            lowestPriceFuelName = lowestPriceFuelName,
            hasDefinitiveWinnerSample = hasDefinitiveSample,
            verdictMessage = verdict
        )
    }

    fun buildIndividualFuelAnalysisReport(
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        selectedFuel: String,
        activeRange: ChartDateRange,
        stationFilter: String = FILTER_ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): IndividualFuelAnalysisReport {
        val fKey = fuelKey(selectedFuel)
        val isAllStations = isAllFilter(stationFilter)
        val dayLabelFormat = SimpleDateFormat("dd/MM", localeBr)

        val historicalEntries = allEntries
            .filter {
                fuelKey(it.fuelType) == fKey &&
                    (isAllStations || matchesStation(it.gasStation, stationFilter))
            }
            .sortedWith(compareBy<FuelEntryEntity>({ it.timestamp }, { it.odometer }, { it.id }))

        val historicalCleanCycles = completedCycles
            .filter { cycle ->
                val attr = attributeCycle(cycle)
                !attr.isMixedFuel && attr.fuelKey == fKey &&
                    (isAllStations || (!attr.isMixedStations && attr.stationKey == stationKey(stationFilter)))
            }
            .sortedBy { it.endEntry.timestamp }

        val periodEntries = historicalEntries.filter { it.timestamp in activeRange.startMs..activeRange.endMs }
        var mixedInPeriod = 0
        val periodCleanCycles = completedCycles
            .filter { it.endEntry.timestamp in activeRange.startMs..activeRange.endMs }
            .filter { cycle ->
                val attr = attributeCycle(cycle)
                val stationMatch = isAllStations || (!attr.isMixedStations && attr.stationKey == stationKey(stationFilter))
                if (!stationMatch) {
                    false
                } else if (attr.isMixedFuel) {
                    if (attr.involvedFuelKeys.contains(fKey)) mixedInPeriod++
                    false
                } else {
                    attr.fuelKey == fKey
                }
            }
            .sortedBy { it.endEntry.timestamp }

        val periodLiters = periodEntries.sumOf { it.liters }
        val periodSpent = periodEntries.sumOf { it.totalPrice }
        val periodAvgPrice = if (periodLiters > 0.0) periodSpent / periodLiters else null

        val periodDist = periodCleanCycles.sumOf { it.distanceKm }
        val periodCycleLiters = periodCleanCycles.sumOf { it.totalLiters }
        val periodCycleCost = periodCleanCycles.sumOf { it.totalCost }

        val periodAvgKmL = if (periodCleanCycles.isNotEmpty() && periodCycleLiters > 0.0) {
            periodDist / periodCycleLiters
        } else null
        val periodCostKm = if (periodCleanCycles.isNotEmpty() && periodDist > 0.0 && periodCycleCost > 0.0) {
            periodCycleCost / periodDist
        } else null

        val histDist = historicalCleanCycles.sumOf { it.distanceKm }
        val histLiters = historicalCleanCycles.sumOf { it.totalLiters }
        val histCost = historicalCleanCycles.sumOf { it.totalCost }
        val histAvgKmL = if (historicalCleanCycles.isNotEmpty() && histLiters > 0.0) {
            histDist / histLiters
        } else null
        val histCostKm = if (historicalCleanCycles.isNotEmpty() && histDist > 0.0 && histCost > 0.0) {
            histCost / histDist
        } else null

        val spanMs = (activeRange.endMs - activeRange.startMs + 1L).coerceAtLeast(24L * 60L * 60L * 1000L)
        val previousRange = ChartDateRange(
            startMs = activeRange.startMs - spanMs,
            endMs = activeRange.startMs - 1L
        )
        val prevRow = computePeriodRow(
            periodKey = "PREVIOUS_EQUIVALENT",
            periodLabel = "Período anterior",
            range = previousRange,
            allEntries = allEntries,
            completedCycles = completedCycles,
            fuelFilter = selectedFuel,
            stationFilter = stationFilter
        )

        val vsPrevKmLPct = computePercentDelta(periodAvgKmL, prevRow.avgKmPerLiter)
        val vsPrevCostKmPct = computePercentDelta(periodCostKm, prevRow.costPerKm)
        val vsPrevPricePct = computePercentDelta(periodAvgPrice, prevRow.avgPricePerLiter)
        val vsHistKmLPct = computePercentDelta(periodAvgKmL, histAvgKmL)
        val vsHistCostKmPct = computePercentDelta(periodCostKm, histCostKm)

        val periodBestCycle = periodCleanCycles.maxByOrNull { it.kmPerLiter }
        val periodWorstCycle = periodCleanCycles.minByOrNull { it.kmPerLiter }
        val bestCycle = historicalCleanCycles.maxByOrNull { it.kmPerLiter }
        val worstCycle = historicalCleanCycles.minByOrNull { it.kmPerLiter }

        val variationSource = if (periodCleanCycles.size >= 2) periodCleanCycles else historicalCleanCycles
        val cycleVariations = variationSource.mapIndexed { index, cycle ->
            val prev = if (index > 0) variationSource[index - 1] else null
            val deltaAbs = prev?.let { cycle.kmPerLiter - it.kmPerLiter }
            val deltaPct = if (prev != null && prev.kmPerLiter > 0.0) {
                ((cycle.kmPerLiter - prev.kmPerLiter) / prev.kmPerLiter) * 100.0
            } else null
            CycleVariationPoint(
                cycleNumber = cycle.cycleNumber,
                dateMs = cycle.endEntry.timestamp,
                kmPerLiter = cycle.kmPerLiter,
                costPerKm = cycle.costPerKm,
                deltaKmPerLiter = deltaAbs,
                deltaPercent = deltaPct
            )
        }

        val trendSource = if (periodCleanCycles.size >= 3) periodCleanCycles else historicalCleanCycles
        val (trendStatus, trendDeltaPercent) = computeConsumptionTrend(trendSource)

        val (hasReliableEval, evalHeadline, evalDetails) = buildFuelEvaluationInterpretation(
            selectedFuel = selectedFuel,
            periodValidCycles = periodCleanCycles.size,
            historicalValidCycles = historicalCleanCycles.size,
            periodAvgKmL = periodAvgKmL,
            histAvgKmL = histAvgKmL,
            vsHistKmLPct = vsHistKmLPct,
            vsPrevKmLPct = vsPrevKmLPct,
            vsPrevCostKmPct = vsPrevCostKmPct,
            vsHistCostKmPct = vsHistCostKmPct,
            trendStatus = trendStatus,
            trendDeltaPercent = trendDeltaPercent
        )

        val periodSummaries = listOf(
            ChartPeriodFilter.LAST_7_DAYS,
            ChartPeriodFilter.LAST_30_DAYS,
            ChartPeriodFilter.LAST_90_DAYS,
            ChartPeriodFilter.CURRENT_YEAR
        ).map { preset ->
            val pRange = ChartsDomainUtils.resolveDateRange(preset, customStartMs, customEndMs, nowMs)
            computePeriodRow(
                periodKey = preset.name,
                periodLabel = preset.label,
                range = pRange,
                allEntries = allEntries,
                completedCycles = completedCycles,
                fuelFilter = selectedFuel,
                stationFilter = stationFilter
            )
        }

        val bestPeriod = periodSummaries
            .filter { it.avgKmPerLiter != null }
            .maxByOrNull { it.avgKmPerLiter ?: Double.MIN_VALUE }

        val consumptionPoints = periodCleanCycles.map { cycle ->
            ChartDataPoint(
                timestamp = cycle.endEntry.timestamp,
                label = dayLabelFormat.format(Date(cycle.endEntry.timestamp)),
                value = cycle.kmPerLiter,
                secondaryLabel = "Ciclo #${cycle.cycleNumber}"
            )
        }

        val pricePoints = periodEntries.map { entry ->
            ChartDataPoint(
                timestamp = entry.timestamp,
                label = dayLabelFormat.format(Date(entry.timestamp)),
                value = entry.pricePerLiter,
                secondaryLabel = normalizeStationName(entry.gasStation)
            )
        }

        return IndividualFuelAnalysisReport(
            selectedFuel = selectedFuel,
            entriesCountInPeriod = periodEntries.size,
            validCyclesInPeriod = periodCleanCycles.size,
            mixedCyclesInPeriod = mixedInPeriod,
            periodAvgKmPerLiter = periodAvgKmL,
            periodCostPerKm = periodCostKm,
            periodAvgPricePerLiter = periodAvgPrice,
            periodTotalSpent = periodSpent,
            periodTotalLiters = periodLiters,
            historicalEntriesCount = historicalEntries.size,
            historicalValidCyclesCount = historicalCleanCycles.size,
            historicalAvgKmPerLiter = histAvgKmL,
            historicalCostPerKm = histCostKm,
            previousPeriodAvgKmPerLiter = prevRow.avgKmPerLiter,
            previousPeriodCostPerKm = prevRow.costPerKm,
            previousPeriodAvgPricePerLiter = prevRow.avgPricePerLiter,
            vsPreviousPeriodKmLPercent = vsPrevKmLPct,
            vsPreviousPeriodCostKmPercent = vsPrevCostKmPct,
            vsPreviousPeriodPricePercent = vsPrevPricePct,
            vsHistoricalKmLPercent = vsHistKmLPct,
            vsHistoricalCostKmPercent = vsHistCostKmPct,
            periodBestCycleKmPerLiter = periodBestCycle?.kmPerLiter,
            periodBestCycleDateMs = periodBestCycle?.endEntry?.timestamp,
            periodWorstCycleKmPerLiter = periodWorstCycle?.kmPerLiter,
            periodWorstCycleDateMs = periodWorstCycle?.endEntry?.timestamp,
            bestCycleKmPerLiter = bestCycle?.kmPerLiter,
            bestCycleCostPerKm = bestCycle?.costPerKm,
            bestCycleDateMs = bestCycle?.endEntry?.timestamp,
            worstCycleKmPerLiter = worstCycle?.kmPerLiter,
            worstCycleCostPerKm = worstCycle?.costPerKm,
            worstCycleDateMs = worstCycle?.endEntry?.timestamp,
            cycleVariations = cycleVariations,
            trendStatus = trendStatus,
            trendDeltaPercent = trendDeltaPercent,
            hasReliableEvaluation = hasReliableEval,
            evaluationHeadline = evalHeadline,
            evaluationDetails = evalDetails,
            bestYieldPeriodLabel = bestPeriod?.periodLabel,
            bestYieldPeriodKmPerLiter = bestPeriod?.avgKmPerLiter,
            bestYieldPeriodCyclesCount = bestPeriod?.validCyclesCount ?: 0,
            consumptionPoints = consumptionPoints,
            pricePoints = pricePoints,
            periodSummaries = periodSummaries
        )
    }

    private fun computePercentDelta(current: Double?, baseline: Double?): Double? {
        if (current == null || baseline == null || !current.isFinite() || !baseline.isFinite() || baseline <= 0.0) {
            return null
        }
        return ((current - baseline) / baseline) * 100.0
    }

    private fun formatSignedPercent(value: Double?): String {
        if (value == null || !value.isFinite()) return "--"
        val sign = if (value >= 0.0) "+" else ""
        return "$sign%.1f%%".format(localeBr, value)
    }

    private fun buildFuelEvaluationInterpretation(
        selectedFuel: String,
        periodValidCycles: Int,
        historicalValidCycles: Int,
        periodAvgKmL: Double?,
        histAvgKmL: Double?,
        vsHistKmLPct: Double?,
        vsPrevKmLPct: Double?,
        vsPrevCostKmPct: Double?,
        vsHistCostKmPct: Double?,
        trendStatus: ConsumptionTrend,
        trendDeltaPercent: Double?
    ): Triple<Boolean, String, List<String>> {
        val hasEnoughData = periodValidCycles >= MIN_CYCLES_FOR_RANKING ||
            (historicalValidCycles >= MIN_CYCLES_FOR_RANKING && periodAvgKmL != null)
        if (!hasEnoughData) {
            val details = buildList {
                add("Registros atuais de $selectedFuel: $periodValidCycles ciclo(s) puro(s) no período e $historicalValidCycles no histórico.")
                add("Complete ao menos $MIN_CYCLES_FOR_RANKING ciclos fechados homogêneos (Tanque Cheio) com $selectedFuel para avaliação confiável.")
            }
            return Triple(false, "Dados insuficientes para uma conclusão confiável", details)
        }

        val details = mutableListOf<String>()
        if (vsHistKmLPct != null && histAvgKmL != null && periodAvgKmL != null) {
            val histFormatted = "%.2f".format(localeBr, histAvgKmL)
            when {
                vsHistKmLPct >= 3.0 -> details.add("Consumo acima da média histórica (${formatSignedPercent(vsHistKmLPct)} frente a $histFormatted km/L).")
                vsHistKmLPct <= -3.0 -> details.add("Consumo abaixo da média histórica (${formatSignedPercent(vsHistKmLPct)} frente a $histFormatted km/L).")
                else -> details.add("Rendimento estável em relação à média histórica (${formatSignedPercent(vsHistKmLPct)}).")
            }
        }

        if (vsPrevKmLPct != null) {
            when {
                vsPrevKmLPct >= 3.0 -> details.add("Ganho de rendimento em relação ao período anterior (${formatSignedPercent(vsPrevKmLPct)}).")
                vsPrevKmLPct <= -3.0 -> details.add("Queda de rendimento em relação ao período anterior (${formatSignedPercent(vsPrevKmLPct)}).")
                else -> details.add("Consumo próximo ao período anterior (${formatSignedPercent(vsPrevKmLPct)}).")
            }
        }

        when (trendStatus) {
            ConsumptionTrend.IMPROVING ->
                details.add("Melhora progressiva nos ciclos recentes (${formatSignedPercent(trendDeltaPercent)}).")
            ConsumptionTrend.WORSENING ->
                details.add("Piora progressiva nos ciclos recentes (${formatSignedPercent(trendDeltaPercent)}).")
            ConsumptionTrend.STABLE ->
                details.add("Rendimento estável entre os ciclos avaliados (${formatSignedPercent(trendDeltaPercent)}).")
            ConsumptionTrend.INSUFFICIENT_DATA -> Unit
        }

        if (vsPrevCostKmPct != null) {
            when {
                vsPrevCostKmPct >= 3.0 -> details.add("Aumento do custo por quilômetro (${formatSignedPercent(vsPrevCostKmPct)} vs período anterior).")
                vsPrevCostKmPct <= -3.0 -> details.add("Redução do custo por quilômetro (${formatSignedPercent(vsPrevCostKmPct)} vs período anterior).")
                else -> details.add("Custo por quilômetro estável vs período anterior (${formatSignedPercent(vsPrevCostKmPct)}).")
            }
        } else if (vsHistCostKmPct != null) {
            when {
                vsHistCostKmPct >= 3.0 -> details.add("Aumento do custo por quilômetro frente ao histórico (${formatSignedPercent(vsHistCostKmPct)}).")
                vsHistCostKmPct <= -3.0 -> details.add("Redução do custo por quilômetro frente ao histórico (${formatSignedPercent(vsHistCostKmPct)}).")
            }
        }

        val headline = when {
            vsHistKmLPct != null && vsHistKmLPct >= 3.0 -> "Consumo acima da média histórica"
            vsHistKmLPct != null && vsHistKmLPct <= -3.0 -> "Consumo abaixo da média histórica"
            trendStatus == ConsumptionTrend.IMPROVING -> "Melhora progressiva no rendimento"
            trendStatus == ConsumptionTrend.WORSENING -> "Piora progressiva no rendimento"
            vsPrevCostKmPct != null && vsPrevCostKmPct >= 3.0 -> "Aumento do custo por quilômetro"
            else -> "Rendimento estável"
        }

        return Triple(true, headline, details)
    }

    fun computeConsumptionTrend(cycles: List<FuelConsumptionCycle>): Pair<ConsumptionTrend, Double?> {
        if (cycles.size < 3) return ConsumptionTrend.INSUFFICIENT_DATA to null
        val ordered = cycles.sortedBy { it.endEntry.timestamp }
        val splitIndex = ordered.size / 2
        val early = ordered.take(splitIndex)
        val recent = ordered.drop(splitIndex)
        val earlyLiters = early.sumOf { it.totalLiters }
        val recentLiters = recent.sumOf { it.totalLiters }
        if (earlyLiters <= 0.0 || recentLiters <= 0.0) return ConsumptionTrend.INSUFFICIENT_DATA to null
        val earlyKmL = early.sumOf { it.distanceKm } / earlyLiters
        val recentKmL = recent.sumOf { it.distanceKm } / recentLiters
        if (earlyKmL <= 0.0) return ConsumptionTrend.INSUFFICIENT_DATA to null
        val deltaPct = ((recentKmL - earlyKmL) / earlyKmL) * 100.0
        val trend = when {
            deltaPct >= 3.0 -> ConsumptionTrend.IMPROVING
            deltaPct <= -3.0 -> ConsumptionTrend.WORSENING
            else -> ConsumptionTrend.STABLE
        }
        return trend to deltaPct
    }

    fun buildStationComparisonReport(
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        range: ChartDateRange,
        fuelFilter: String = FILTER_ALL,
        stationFilter: String = FILTER_ALL
    ): StationComparisonReport {
        val isAllFuels = isAllFilter(fuelFilter)
        val isAllStations = isAllFilter(stationFilter)
        val targetStationKey = stationKey(stationFilter)

        val filteredEntries = allEntries.filter { entry ->
            entry.timestamp in range.startMs..range.endMs &&
                (isAllFuels || matchesFuel(entry.fuelType, fuelFilter)) &&
                (isAllStations || matchesStation(entry.gasStation, stationFilter))
        }

        val cyclesInRange = completedCycles.filter { cycle ->
            cycle.endEntry.timestamp in range.startMs..range.endMs
        }

        val stationDisplayByKey = linkedMapOf<String, String>()
        allEntries.forEach { entry ->
            val name = normalizeStationName(entry.gasStation)
            stationDisplayByKey.putIfAbsent(stationKey(name), name)
        }

        val mixedStationCyclesList = mutableListOf<MixedStationCycleInfo>()
        val cleanCyclesByStationKey = mutableMapOf<String, MutableList<FuelConsumptionCycle>>()

        cyclesInRange.forEach { cycle ->
            val attr = attributeCycle(cycle)
            val fuelPass = if (isAllFuels) {
                true
            } else {
                !attr.isMixedFuel && attr.fuelKey == fuelKey(fuelFilter)
            }

            if (fuelPass) {
                if (attr.isMixedStations) {
                    if (isAllStations || attr.involvedStationKeys.contains(targetStationKey)) {
                        val involvedLabels = attr.involvedStationKeys.joinToString(" + ") { key ->
                            stationDisplayByKey[key] ?: if (key == stationKey(UNKNOWN_STATION_LABEL)) {
                                UNKNOWN_STATION_LABEL
                            } else {
                                key.replaceFirstChar { ch -> ch.uppercase(localeBr) }
                            }
                        }
                        mixedStationCyclesList.add(
                            MixedStationCycleInfo(
                                cycleNumber = cycle.cycleNumber,
                                endTimestamp = cycle.endEntry.timestamp,
                                distanceKm = cycle.distanceKm,
                                kmPerLiter = cycle.kmPerLiter,
                                involvedStationsLabel = involvedLabels
                            )
                        )
                    }
                } else if (isAllStations || attr.stationKey == targetStationKey) {
                    cleanCyclesByStationKey.getOrPut(attr.stationKey) { mutableListOf() }.add(cycle)
                }
            }
        }

        val entriesByStationKey = filteredEntries.groupBy { stationKey(it.gasStation) }

        val stationMetricsRaw = entriesByStationKey.entries.map { (sKey, entries) ->
            val displayName = stationDisplayByKey[sKey] ?: normalizeStationName(entries.firstOrNull()?.gasStation)
            val totalLiters = entries.sumOf { it.liters }
            val totalSpent = entries.sumOf { it.totalPrice }
            val avgPrice = if (totalLiters > 0.0) totalSpent / totalLiters else null

            val cleanCycles = cleanCyclesByStationKey[sKey].orEmpty().sortedBy { it.endEntry.timestamp }
            val cycleDist = cleanCycles.sumOf { it.distanceKm }
            val cycleLiters = cleanCycles.sumOf { it.totalLiters }
            val cycleCost = cleanCycles.sumOf { it.totalCost }

            val avgKmL = if (cleanCycles.isNotEmpty() && cycleLiters > 0.0) cycleDist / cycleLiters else null
            val costKm = if (cleanCycles.isNotEmpty() && cycleDist > 0.0 && cycleCost > 0.0) cycleCost / cycleDist else null

            val stationMonthKeyFmt = SimpleDateFormat("yyyy-MM", localeBr)
            val stationMonthLabelFmt = SimpleDateFormat("MMM/yy", localeBr)
            val byMonth = cleanCycles.groupBy { stationMonthKeyFmt.format(Date(it.endEntry.timestamp)) }
            val periodEvolution = if (cleanCycles.size >= 2) {
                if (byMonth.size >= 2) {
                    byMonth.entries.sortedBy { it.key }.mapNotNull { (_, monthCycles) ->
                        val liters = monthCycles.sumOf { it.totalLiters }
                        val dist = monthCycles.sumOf { it.distanceKm }
                        val cost = monthCycles.sumOf { it.totalCost }
                        if (liters <= 0.0) null else StationPeriodPoint(
                            periodLabel = stationMonthLabelFmt.format(Date(monthCycles.first().endEntry.timestamp))
                                .replaceFirstChar { it.uppercase(localeBr) },
                            avgKmPerLiter = dist / liters,
                            validCyclesCount = monthCycles.size,
                            costPerKm = if (dist > 0.0 && cost > 0.0) cost / dist else null,
                            avgPricePerLiter = cost / liters
                        )
                    }
                } else {
                    cleanCycles.map { cycle ->
                        StationPeriodPoint(
                            periodLabel = "Ciclo #${cycle.cycleNumber}",
                            avgKmPerLiter = cycle.kmPerLiter,
                            validCyclesCount = 1,
                            costPerKm = cycle.costPerKm,
                            avgPricePerLiter = if (cycle.totalLiters > 0.0) cycle.totalCost / cycle.totalLiters else null
                        )
                    }
                }
            } else {
                emptyList()
            }

            val reliabilityNote = when {
                cleanCycles.isEmpty() ->
                    "Sem rendimento individual comprovado: nenhum ciclo completo foi iniciado e finalizado exclusivamente neste posto."
                cleanCycles.size < MIN_CYCLES_FOR_RANKING ->
                    "Amostra preliminar (${cleanCycles.size} ciclo puro): complete ≥ $MIN_CYCLES_FOR_RANKING ciclos exclusivos neste posto para validação."
                else ->
                    "Rendimento comprovado com ${cleanCycles.size} ciclos puros exclusivos neste posto."
            }

            StationPerformanceMetrics(
                stationName = displayName,
                refuelCount = entries.size,
                validCyclesCount = cleanCycles.size,
                totalLiters = totalLiters,
                totalSpent = totalSpent,
                avgPricePerLiter = avgPrice,
                avgKmPerLiter = avgKmL,
                costPerKm = costKm,
                bestCycleKmPerLiter = cleanCycles.maxOfOrNull { it.kmPerLiter },
                worstCycleKmPerLiter = cleanCycles.minOfOrNull { it.kmPerLiter },
                periodYieldEvolution = periodEvolution,
                reliabilityNote = reliabilityNote
            )
        }.sortedWith(
            compareByDescending<StationPerformanceMetrics> { it.validCyclesCount }
                .thenByDescending { it.avgKmPerLiter ?: -1.0 }
                .thenByDescending { it.refuelCount }
        )

        val qualifiedForEfficiency = stationMetricsRaw.filter {
            it.validCyclesCount >= MIN_CYCLES_FOR_RANKING && it.avgKmPerLiter != null
        }
        val qualifiedForCostKm = stationMetricsRaw.filter {
            it.validCyclesCount >= MIN_CYCLES_FOR_RANKING && it.costPerKm != null
        }
        val qualifiedForPrice = stationMetricsRaw.filter {
            it.refuelCount >= MIN_ENTRIES_FOR_PRICE_RANKING && it.avgPricePerLiter != null
        }

        val bestEffStation = qualifiedForEfficiency
            .maxByOrNull { it.avgKmPerLiter ?: Double.MIN_VALUE }
            ?.stationName

        val lowestCostStation = qualifiedForCostKm
            .minByOrNull { it.costPerKm ?: Double.MAX_VALUE }
            ?.stationName

        val lowestPriceStation = qualifiedForPrice
            .minByOrNull { it.avgPricePerLiter ?: Double.MAX_VALUE }
            ?.stationName

        val finalMetrics = stationMetricsRaw.map { item ->
            item.copy(
                isBestEfficiency = bestEffStation != null && stationKey(item.stationName) == stationKey(bestEffStation),
                isLowestCostPerKm = lowestCostStation != null && stationKey(item.stationName) == stationKey(lowestCostStation),
                isLowestAvgPrice = lowestPriceStation != null && stationKey(item.stationName) == stationKey(lowestPriceStation)
            )
        }

        val hasSufficientWinner = qualifiedForCostKm.isNotEmpty()
        val verdictMessage = when {
            stationMetricsRaw.isEmpty() ->
                "Nenhum abastecimento encontrado para os filtros de período, combustível e posto selecionados."
            !isAllStations ->
                "Análise dedicada ao posto ${stationMetricsRaw.first().stationName} (${stationMetricsRaw.first().validCyclesCount} ciclo(s) puro(s)). Selecione 'Todos os postos' para comparar entre postos."
            qualifiedForCostKm.isEmpty() ->
                "Dados insuficientes para classificação confiável entre postos (exige ≥ $MIN_CYCLES_FOR_RANKING ciclos fechados exclusivos no mesmo posto). Ciclos com postos mistos nunca são atribuídos."
            qualifiedForCostKm.size == 1 && stationMetricsRaw.size > 1 ->
                "Apenas ${qualifiedForCostKm.first().stationName} possui ≥ $MIN_CYCLES_FOR_RANKING ciclos puros no recorte; demais postos permanecem sem classificação de rendimento."
            lowestPriceStation != null && lowestCostStation != null && stationKey(lowestPriceStation) != stationKey(lowestCostStation) ->
                "$lowestCostStation entrega o menor custo real por km (R$/km), enquanto $lowestPriceStation tem apenas o menor preço/L na bomba."
            else ->
                "Classificação validada entre ${qualifiedForCostKm.size} posto(s) com ≥ $MIN_CYCLES_FOR_RANKING ciclos exclusivos cada."
        }

        return StationComparisonReport(
            selectedFuelFilter = fuelFilter,
            selectedStationFilter = stationFilter,
            stations = finalMetrics,
            mixedStationCycles = mixedStationCyclesList,
            bestEfficiencyStation = bestEffStation,
            lowestCostPerKmStation = lowestCostStation,
            lowestAvgPriceStation = lowestPriceStation,
            hasSufficientSampleForWinner = hasSufficientWinner,
            verdictMessage = verdictMessage
        )
    }

    fun buildPeriodComparisonReport(
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        fuelFilter: String = FILTER_ALL,
        stationFilter: String = FILTER_ALL,
        periodA: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
        periodB: ChartPeriodFilter = ChartPeriodFilter.LAST_90_DAYS,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): PeriodComparisonReport {
        val presets = listOf(
            ChartPeriodFilter.LAST_7_DAYS,
            ChartPeriodFilter.LAST_30_DAYS,
            ChartPeriodFilter.LAST_90_DAYS,
            ChartPeriodFilter.CURRENT_YEAR,
            ChartPeriodFilter.CUSTOM
        )

        val rowsByFilter = presets.associateWith { filter ->
            val range = ChartsDomainUtils.resolveDateRange(filter, customStartMs, customEndMs, nowMs)
            computePeriodRow(
                periodKey = filter.name,
                periodLabel = filter.label,
                range = range,
                allEntries = allEntries,
                completedCycles = completedCycles,
                fuelFilter = fuelFilter,
                stationFilter = stationFilter
            )
        }

        val rows = presets.mapNotNull { rowsByFilter[it] }
        val rowA = rowsByFilter[periodA]
        val rowB = rowsByFilter[periodB]

        val delta = if (rowA != null && rowB != null) {
            val kmLAbs = if (rowA.avgKmPerLiter != null && rowB.avgKmPerLiter != null) {
                rowA.avgKmPerLiter - rowB.avgKmPerLiter
            } else null
            val kmLPct = if (kmLAbs != null && (rowB.avgKmPerLiter ?: 0.0) > 0.0) {
                (kmLAbs / rowB.avgKmPerLiter!!) * 100.0
            } else null

            val costAbs = if (rowA.costPerKm != null && rowB.costPerKm != null) {
                rowA.costPerKm - rowB.costPerKm
            } else null
            val costPct = if (costAbs != null && (rowB.costPerKm ?: 0.0) > 0.0) {
                (costAbs / rowB.costPerKm!!) * 100.0
            } else null

            val priceAbs = if (rowA.avgPricePerLiter != null && rowB.avgPricePerLiter != null) {
                rowA.avgPricePerLiter - rowB.avgPricePerLiter
            } else null
            val pricePct = if (priceAbs != null && (rowB.avgPricePerLiter ?: 0.0) > 0.0) {
                (priceAbs / rowB.avgPricePerLiter!!) * 100.0
            } else null

            val spentPct = if (rowB.totalSpent > 0.0) {
                ((rowA.totalSpent - rowB.totalSpent) / rowB.totalSpent) * 100.0
            } else null

            PeriodDeltaComparison(
                periodALabel = rowA.periodLabel,
                periodBLabel = rowB.periodLabel,
                kmPerLiterDeltaAbs = kmLAbs,
                kmPerLiterDeltaPercent = kmLPct,
                costPerKmDeltaAbs = costAbs,
                costPerKmDeltaPercent = costPct,
                avgPriceDeltaAbs = priceAbs,
                avgPriceDeltaPercent = pricePct,
                spentDeltaPercent = spentPct
            )
        } else null

        val bestPeriod = rows
            .filter { it.avgKmPerLiter != null && it.validCyclesCount >= 1 }
            .maxWithOrNull(
                compareBy<PeriodComparisonRow> { it.avgKmPerLiter ?: 0.0 }
                    .thenBy { it.validCyclesCount }
            )?.periodLabel

        return PeriodComparisonReport(
            selectedFuelFilter = fuelFilter,
            rows = rows,
            periodASelection = periodA,
            periodBSelection = periodB,
            periodARow = rowA,
            periodBRow = rowB,
            delta = delta,
            bestPeriodLabel = bestPeriod
        )
    }

    private fun computePeriodRow(
        periodKey: String,
        periodLabel: String,
        range: ChartDateRange,
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        fuelFilter: String,
        stationFilter: String
    ): PeriodComparisonRow {
        val isAllFuels = isAllFilter(fuelFilter)
        val isAllStations = isAllFilter(stationFilter)

        val entries = allEntries.filter { entry ->
            entry.timestamp in range.startMs..range.endMs &&
                (isAllFuels || matchesFuel(entry.fuelType, fuelFilter)) &&
                (isAllStations || matchesStation(entry.gasStation, stationFilter))
        }

        var mixedExcluded = 0
        val cleanCycles = completedCycles
            .filter { it.endEntry.timestamp in range.startMs..range.endMs }
            .filter { cycle ->
                val attr = attributeCycle(cycle)
                val fuelOk = if (isAllFuels) {
                    true
                } else if (attr.isMixedFuel) {
                    if (attr.involvedFuelKeys.contains(fuelKey(fuelFilter))) mixedExcluded++
                    false
                } else {
                    attr.fuelKey == fuelKey(fuelFilter)
                }

                val stationOk = if (isAllStations) {
                    true
                } else if (attr.isMixedStations) {
                    false
                } else {
                    attr.stationKey == stationKey(stationFilter)
                }

                fuelOk && stationOk
            }

        val totalLiters = entries.sumOf { it.liters }
        val totalSpent = entries.sumOf { it.totalPrice }
        val avgPrice = if (totalLiters > 0.0) totalSpent / totalLiters else null

        val cDist = cleanCycles.sumOf { it.distanceKm }
        val cLiters = cleanCycles.sumOf { it.totalLiters }
        val cCost = cleanCycles.sumOf { it.totalCost }

        val avgKmL = if (cleanCycles.isNotEmpty() && cLiters > 0.0) cDist / cLiters else null
        val costKm = if (cleanCycles.isNotEmpty() && cDist > 0.0 && cCost > 0.0) cCost / cDist else null

        return PeriodComparisonRow(
            periodKey = periodKey,
            periodLabel = periodLabel,
            dateRange = range,
            entriesCount = entries.size,
            validCyclesCount = cleanCycles.size,
            mixedCyclesExcludedCount = mixedExcluded,
            totalLiters = totalLiters,
            totalSpent = totalSpent,
            avgPricePerLiter = avgPrice,
            avgKmPerLiter = avgKmL,
            costPerKm = costKm,
            bestCycleKmPerLiter = cleanCycles.maxOfOrNull { it.kmPerLiter }
        )
    }

    fun buildBestResultsRankings(
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        range: ChartDateRange,
        nowMs: Long = System.currentTimeMillis()
    ): BestResultsRankingsReport {
        val fuelsPresent = extractFilterOptions(allEntries).fuelsWithData
        val fuelMetrics = buildFuelComparisonReport(
            allEntries = allEntries,
            completedCycles = completedCycles,
            selectedFuels = fuelsPresent,
            range = range,
            stationFilter = FILTER_ALL
        ).metrics

        val qualifiedFuelConsumption = fuelMetrics.filter {
            it.validCyclesCount >= MIN_CYCLES_FOR_RANKING && it.avgKmPerLiter != null && it.costPerKm != null
        }

        // 1. Combustível com menor custo por km
        val lowestCostFuel = qualifiedFuelConsumption.minByOrNull { it.costPerKm ?: Double.MAX_VALUE }
        val lowestCostFuelCard = if (lowestCostFuel != null && lowestCostFuel.costPerKm != null) {
            BestResultRankingCard(
                id = "ranking_lowest_cost_fuel",
                title = "Combustível com menor custo por km",
                winnerName = lowestCostFuel.fuelName,
                primaryMetricText = "R$ %.2f/km".format(localeBr, lowestCostFuel.costPerKm),
                secondaryDetailText = if (qualifiedFuelConsumption.size >= 2) {
                    "Comparado entre ${qualifiedFuelConsumption.size} combustíveis com ≥ $MIN_CYCLES_FOR_RANKING ciclos válidos."
                } else {
                    "Único combustível com ≥ $MIN_CYCLES_FOR_RANKING ciclos válidos no período."
                },
                sampleCount = lowestCostFuel.validCyclesCount,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        } else {
            BestResultRankingCard(
                id = "ranking_lowest_cost_fuel",
                title = "Combustível com menor custo por km",
                winnerName = null,
                primaryMetricText = null,
                secondaryDetailText = "Exige ao menos $MIN_CYCLES_FOR_RANKING ciclos completos homogêneos.",
                sampleCount = fuelMetrics.maxOfOrNull { it.validCyclesCount } ?: 0,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = false,
                emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
            )
        }

        // 2. Combustível com melhor consumo médio (km/L)
        val bestKmLFuel = qualifiedFuelConsumption.maxByOrNull { it.avgKmPerLiter ?: Double.MIN_VALUE }
        val bestKmLFuelCard = if (bestKmLFuel != null && bestKmLFuel.avgKmPerLiter != null) {
            BestResultRankingCard(
                id = "ranking_best_kml_fuel",
                title = "Combustível com melhor consumo médio",
                winnerName = bestKmLFuel.fuelName,
                primaryMetricText = "%.2f km/L".format(localeBr, bestKmLFuel.avgKmPerLiter),
                secondaryDetailText = "Rendimento médio real apurado em ciclos fechados homogêneos.",
                sampleCount = bestKmLFuel.validCyclesCount,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        } else {
            BestResultRankingCard(
                id = "ranking_best_kml_fuel",
                title = "Combustível com melhor consumo médio",
                winnerName = null,
                primaryMetricText = null,
                secondaryDetailText = "Exige ao menos $MIN_CYCLES_FOR_RANKING ciclos completos homogêneos.",
                sampleCount = fuelMetrics.maxOfOrNull { it.validCyclesCount } ?: 0,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = false,
                emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
            )
        }

        // 3. Posto com melhor rendimento comprovado e posto com menor custo/km
        val stationReport = buildStationComparisonReport(
            allEntries = allEntries,
            completedCycles = completedCycles,
            range = range,
            fuelFilter = FILTER_ALL,
            stationFilter = FILTER_ALL
        )
        val qualifiedStations = stationReport.stations.filter {
            it.validCyclesCount >= MIN_CYCLES_FOR_RANKING && it.avgKmPerLiter != null
        }
        val bestStation = qualifiedStations.maxByOrNull { it.avgKmPerLiter ?: Double.MIN_VALUE }
        val bestStationCard = if (bestStation != null && bestStation.avgKmPerLiter != null) {
            BestResultRankingCard(
                id = "ranking_best_station",
                title = "Posto com melhor rendimento comprovado",
                winnerName = bestStation.stationName,
                primaryMetricText = "%.2f km/L".format(localeBr, bestStation.avgKmPerLiter),
                secondaryDetailText = "Ciclos puros no posto (ciclos com postos mistos são excluídos).",
                sampleCount = bestStation.validCyclesCount,
                sampleUnitLabel = "ciclos puros",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        } else {
            BestResultRankingCard(
                id = "ranking_best_station",
                title = "Posto com melhor rendimento comprovado",
                winnerName = null,
                primaryMetricText = null,
                secondaryDetailText = "Exige ≥ $MIN_CYCLES_FOR_RANKING ciclos completos no mesmo posto.",
                sampleCount = stationReport.stations.maxOfOrNull { it.validCyclesCount } ?: 0,
                sampleUnitLabel = "ciclos puros",
                hasSufficientSample = false,
                emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
            )
        }

        val qualifiedStationCost = stationReport.stations.filter {
            it.validCyclesCount >= MIN_CYCLES_FOR_RANKING && it.costPerKm != null
        }
        val lowestCostStation = qualifiedStationCost.minByOrNull { it.costPerKm ?: Double.MAX_VALUE }
        val lowestCostStationCard = if (lowestCostStation != null && lowestCostStation.costPerKm != null) {
            BestResultRankingCard(
                id = "ranking_lowest_cost_station",
                title = "Posto com menor custo por km",
                winnerName = lowestCostStation.stationName,
                primaryMetricText = "R$ %.2f/km".format(localeBr, lowestCostStation.costPerKm),
                secondaryDetailText = "Menor R$/km real em ciclos fechados exclusivos do posto.",
                sampleCount = lowestCostStation.validCyclesCount,
                sampleUnitLabel = "ciclos puros",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        } else {
            BestResultRankingCard(
                id = "ranking_lowest_cost_station",
                title = "Posto com menor custo por km",
                winnerName = null,
                primaryMetricText = null,
                secondaryDetailText = "Exige ≥ $MIN_CYCLES_FOR_RANKING ciclos completos no mesmo posto.",
                sampleCount = stationReport.stations.maxOfOrNull { it.validCyclesCount } ?: 0,
                sampleUnitLabel = "ciclos puros",
                hasSufficientSample = false,
                emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
            )
        }

        // 4. Período com melhor rendimento (avalia meses distintos primeiro; senão janelas com >= 2 ciclos)
        val bestPeriodCard = evaluateBestPeriodCard(allEntries, completedCycles, nowMs)

        // 5. Menor preço médio por litro
        val qualifiedPriceFuels = fuelMetrics.filter {
            it.entriesCount >= MIN_ENTRIES_FOR_PRICE_RANKING && it.avgPricePerLiter != null
        }
        val lowestPriceFuel = qualifiedPriceFuels.minByOrNull { it.avgPricePerLiter ?: Double.MAX_VALUE }
        val lowestPriceCard = if (lowestPriceFuel != null && lowestPriceFuel.avgPricePerLiter != null) {
            BestResultRankingCard(
                id = "ranking_lowest_price",
                title = "Menor preço médio por litro",
                winnerName = lowestPriceFuel.fuelName,
                primaryMetricText = "R$ %.2f/L".format(localeBr, lowestPriceFuel.avgPricePerLiter),
                secondaryDetailText = "Menor preço na bomba (não implica automaticamente menor R$/km).",
                sampleCount = lowestPriceFuel.entriesCount,
                sampleUnitLabel = "abastecimentos",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        } else {
            BestResultRankingCard(
                id = "ranking_lowest_price",
                title = "Menor preço médio por litro",
                winnerName = null,
                primaryMetricText = null,
                secondaryDetailText = "Exige ≥ $MIN_ENTRIES_FOR_PRICE_RANKING abastecimentos válidos no período.",
                sampleCount = fuelMetrics.maxOfOrNull { it.entriesCount } ?: 0,
                sampleUnitLabel = "abastecimentos",
                hasSufficientSample = false,
                emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
            )
        }

        return BestResultsRankingsReport(
            lowestCostPerKmFuel = lowestCostFuelCard,
            bestConsumptionFuel = bestKmLFuelCard,
            bestProvenStation = bestStationCard,
            lowestCostPerKmStation = lowestCostStationCard,
            bestYieldPeriod = bestPeriodCard,
            lowestAvgPricePerLiter = lowestPriceCard
        )
    }

    private fun evaluateBestPeriodCard(
        allEntries: List<FuelEntryEntity>,
        completedCycles: List<FuelConsumptionCycle>,
        nowMs: Long
    ): BestResultRankingCard {
        val monthFormat = SimpleDateFormat("MMM/yy", localeBr)
        val monthKeyFormat = SimpleDateFormat("yyyy-MM", localeBr)

        val cyclesByMonth = completedCycles.groupBy { monthKeyFormat.format(Date(it.endEntry.timestamp)) }
        val qualifiedMonths = cyclesByMonth.entries.mapNotNull { (_, cycles) ->
            if (cycles.size < MIN_CYCLES_FOR_RANKING) return@mapNotNull null
            val dist = cycles.sumOf { it.distanceKm }
            val liters = cycles.sumOf { it.totalLiters }
            if (liters <= 0.0) return@mapNotNull null
            val label = monthFormat.format(Date(cycles.first().endEntry.timestamp))
                .replaceFirstChar { it.uppercase(localeBr) }
            Triple(label, dist / liters, cycles.size)
        }

        val bestMonth = qualifiedMonths.maxByOrNull { it.second }
        if (bestMonth != null) {
            return BestResultRankingCard(
                id = "ranking_best_period",
                title = "Período com melhor rendimento",
                winnerName = bestMonth.first,
                primaryMetricText = "%.2f km/L".format(localeBr, bestMonth.second),
                secondaryDetailText = "Mês com melhor rendimento médio comprovado.",
                sampleCount = bestMonth.third,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        }

        val presetCandidates = listOf(
            ChartPeriodFilter.LAST_7_DAYS,
            ChartPeriodFilter.LAST_30_DAYS,
            ChartPeriodFilter.LAST_90_DAYS,
            ChartPeriodFilter.CURRENT_YEAR
        ).mapNotNull { filter ->
            val r = ChartsDomainUtils.resolveDateRange(filter, null, null, nowMs)
            val row = computePeriodRow(filter.name, filter.label, r, allEntries, completedCycles, FILTER_ALL, FILTER_ALL)
            if (row.validCyclesCount >= MIN_CYCLES_FOR_RANKING && row.avgKmPerLiter != null) row else null
        }

        val bestPreset = presetCandidates.maxByOrNull { it.avgKmPerLiter ?: Double.MIN_VALUE }
        return if (bestPreset != null && bestPreset.avgKmPerLiter != null) {
            BestResultRankingCard(
                id = "ranking_best_period",
                title = "Período com melhor rendimento",
                winnerName = bestPreset.periodLabel,
                primaryMetricText = "%.2f km/L".format(localeBr, bestPreset.avgKmPerLiter),
                secondaryDetailText = "Janela temporal com maior rendimento médio real.",
                sampleCount = bestPreset.validCyclesCount,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = true,
                emptyOrInsufficientMessage = ""
            )
        } else {
            BestResultRankingCard(
                id = "ranking_best_period",
                title = "Período com melhor rendimento",
                winnerName = null,
                primaryMetricText = null,
                secondaryDetailText = "Exige ao menos $MIN_CYCLES_FOR_RANKING ciclos completos no mesmo período.",
                sampleCount = completedCycles.size,
                sampleUnitLabel = "ciclos válidos",
                hasSufficientSample = false,
                emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
            )
        }
    }

    fun emptyStationCostRankingCard() = BestResultRankingCard(
        id = "ranking_lowest_cost_station",
        title = "Posto com menor custo por km",
        winnerName = null,
        primaryMetricText = null,
        secondaryDetailText = "",
        sampleCount = 0,
        sampleUnitLabel = "ciclos puros",
        hasSufficientSample = false,
        emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
    )

    fun emptyRankingsReport(): BestResultsRankingsReport {
        fun emptyCard(id: String, title: String, unit: String) = BestResultRankingCard(
            id = id,
            title = title,
            winnerName = null,
            primaryMetricText = null,
            secondaryDetailText = "",
            sampleCount = 0,
            sampleUnitLabel = unit,
            hasSufficientSample = false,
            emptyOrInsufficientMessage = INSUFFICIENT_RANKING_DATA
        )
        return BestResultsRankingsReport(
            lowestCostPerKmFuel = emptyCard("ranking_lowest_cost_fuel", "Combustível com menor custo por km", "ciclos válidos"),
            bestConsumptionFuel = emptyCard("ranking_best_kml_fuel", "Combustível com melhor consumo médio", "ciclos válidos"),
            bestProvenStation = emptyCard("ranking_best_station", "Posto com melhor rendimento comprovado", "ciclos puros"),
            lowestCostPerKmStation = emptyStationCostRankingCard(),
            bestYieldPeriod = emptyCard("ranking_best_period", "Período com melhor rendimento", "ciclos válidos"),
            lowestAvgPricePerLiter = emptyCard("ranking_lowest_price", "Menor preço médio por litro", "abastecimentos")
        )
    }
}
