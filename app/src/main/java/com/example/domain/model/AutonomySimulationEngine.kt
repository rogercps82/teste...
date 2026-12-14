package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FuelEntryEntity
import java.util.Date
import kotlin.math.abs
import kotlin.math.sqrt

enum class AutonomyConfidenceLevel(val label: String) {
    HIGH("Confiança alta"),
    MODERATE("Confiança moderada"),
    LOW("Confiança baixa"),
    INSUFFICIENT_DATA("Dados insuficientes")
}

data class AutonomyValidationResult(
    val litersValue: Double?,
    val litersError: String?,
    val distanceValue: Double?,
    val distanceError: String?
)

data class AutonomyFuelSimulation(
    val fuelName: String,
    val validCyclesCount: Int,
    val confidence: AutonomyConfidenceLevel,
    val confidenceReasons: List<String> = emptyList(),
    val historicalAvgKmPerLiter: Double? = null,
    val recentAvgKmPerLiter: Double? = null,
    val recentVsHistoricalDeltaPercent: Double? = null,
    val variationCoefficientPercent: Double? = null,
    val isHighVariation: Boolean = false,
    val historicalPeriodLabel: String = "",
    // Simulação para litros informados pelo usuário
    val inputLiters: Double? = null,
    val estimatedAutonomyKm: Double? = null,
    val estimatedRangeMinKm: Double? = null,
    val estimatedRangeMaxKm: Double? = null,
    // Simulação para distância desejada informada pelo usuário
    val inputDistanceKm: Double? = null,
    val estimatedLitersNeeded: Double? = null,
    val estimatedLitersMin: Double? = null,
    val estimatedLitersMax: Double? = null,
    // Preço de referência e custo estimado
    val referencePricePerLiter: Double? = null,
    val priceSampleCount: Int = 0,
    val pricePeriodLabel: String = "",
    val estimatedCostForDistance: Double? = null,
    val unavailableReason: String? = null
)

data class AutonomySimulationReport(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val selectedPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val periodLabel: String = DiagnosticPeriodFilter.ALL.label,
    val availableFuels: List<String> = emptyList(),
    val tankCapacityLiters: Double = 0.0,
    val isTankConfigured: Boolean = false,
    val validation: AutonomyValidationResult = AutonomyValidationResult(null, null, null, null),
    val excludedMixedCyclesCount: Int = 0,
    val openPartialEntriesCount: Int = 0,
    val fuelSimulations: List<AutonomyFuelSimulation> = emptyList(),
    val transparencyNotes: List<String> = emptyList()
)

/**
 * Motor determinístico da Etapa 7: Previsão Inteligente de Autonomia.
 *
 * Princípios obrigatórios:
 * - Nunca inventa ou presume o nível atual de combustível no tanque.
 * - Utiliza exclusivamente ciclos completos (Tanque Cheio -> Tanque Cheio) e homogêneos do mesmo combustível.
 * - Jamais mistura médias de combustíveis distintos quando o filtro estiver em "Todos".
 * - Classifica a confiabilidade considerando quantidade de ciclos, coeficiente de variação (CV) e desvio recente.
 * - Preços de referência vêm apenas dos lançamentos reais recentes do usuário para aquele combustível/período.
 */
object AutonomySimulationEngine {

    const val MAX_SIMULATED_LITERS = 500.0
    const val MAX_SIMULATED_DISTANCE_KM = 10_000.0
    const val RECENT_PRICE_SAMPLE_LIMIT = 5

    // Limiares estatísticos documentados de confiabilidade
    const val MIN_CYCLES_MODERATE = 3
    const val MIN_CYCLES_HIGH = 5
    const val HIGH_CONFIDENCE_MAX_CV_PERCENT = 10.0
    const val MODERATE_CONFIDENCE_MAX_CV_PERCENT = 18.0
    const val HIGH_VARIATION_RANGE_CV_PERCENT = 12.0
    const val HIGH_CONFIDENCE_MAX_RECENT_SHIFT_PERCENT = 8.0
    const val MODERATE_CONFIDENCE_MAX_RECENT_SHIFT_PERCENT = 18.0

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun validateInputs(
        litersRaw: String,
        distanceRaw: String
    ): AutonomyValidationResult {
        val trimmedLiters = litersRaw.trim()
        var litersVal: Double? = null
        var litersErr: String? = null
        if (trimmedLiters.isNotEmpty()) {
            val parsed = trimmedLiters.replace(",", ".").toDoubleOrNull()
            when {
                parsed == null || !parsed.isFinite() ->
                    litersErr = "Informe um valor numérico válido para litros."
                parsed <= 0.0 ->
                    litersErr = "A quantidade de litros deve ser maior que zero."
                parsed > MAX_SIMULATED_LITERS ->
                    litersErr = "Limite máximo de simulação: ${Formatters.formatNumber(MAX_SIMULATED_LITERS, 0)} L."
                else -> litersVal = parsed
            }
        }

        val trimmedDistance = distanceRaw.trim()
        var distVal: Double? = null
        var distErr: String? = null
        if (trimmedDistance.isNotEmpty()) {
            val parsed = trimmedDistance.replace(",", ".").toDoubleOrNull()
            when {
                parsed == null || !parsed.isFinite() ->
                    distErr = "Informe um valor numérico válido para distância."
                parsed <= 0.0 ->
                    distErr = "A distância desejada deve ser maior que zero."
                parsed > MAX_SIMULATED_DISTANCE_KM ->
                    distErr = "Limite máximo de simulação: ${Formatters.formatNumber(MAX_SIMULATED_DISTANCE_KM, 0)} km."
                else -> distVal = parsed
            }
        }

        return AutonomyValidationResult(
            litersValue = litersVal,
            litersError = litersErr,
            distanceValue = distVal,
            distanceError = distErr
        )
    }

    fun evaluate(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
        litersRaw: String = "",
        distanceRaw: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): AutonomySimulationReport {
        val validation = validateInputs(litersRaw, distanceRaw)
        val tankCap = vehicle?.tankCapacityLiters ?: 0.0
        val isTankValid = tankCap.isFinite() && tankCap > 0.0

        // Soft-deleted records remain available for sync/audit, but never influence
        // fuel choices, consumption cycles, or the real reference price.
        val activeFuelEntries = fuelEntries.filter { it.deletedAt == null }
        val options = ChartsAdvancedAnalytics.extractFilterOptions(activeFuelEntries)
        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(activeFuelEntries)
        val openPartialCount = fullAnalysis.activeCycle?.partialEntries?.size ?: 0
        val dateRange = resolvePeriodRange(periodFilter, nowMs)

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

        val periodLabel = buildPeriodLabel(periodFilter, dateRange, scopedCompletedCycles)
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

        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuelFilter)
        val targetFuelKeys = if (!isAll) {
            listOf(ChartsAdvancedAnalytics.fuelKey(fuelFilter))
        } else {
            linkedSetOf<String>().apply {
                addAll(pureCyclesByFuelKey.keys)
                options.fuelsWithData.forEach { add(ChartsAdvancedAnalytics.fuelKey(it)) }
            }.toList()
        }

        val simulations = targetFuelKeys.map { fKey ->
            val displayFuel = options.fuelsWithData.firstOrNull {
                ChartsAdvancedAnalytics.fuelKey(it) == fKey
            } ?: fuelDisplayByKey[fKey] ?: ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)

            val scopedFuelEntries = activeFuelEntries.filter { entry ->
                ChartsAdvancedAnalytics.fuelKey(entry.fuelType) == fKey &&
                    (dateRange == null || entry.timestamp in dateRange.startMs..dateRange.endMs)
            }

            evaluateFuelSimulation(
                fuelName = displayFuel,
                pureCycles = pureCyclesByFuelKey[fKey].orEmpty(),
                scopedFuelEntries = scopedFuelEntries,
                litersInput = validation.litersValue,
                distanceInput = validation.distanceValue,
                periodLabel = periodLabel,
                mixedCyclesCount = mixedCyclesCount,
                openPartialCount = openPartialCount
            )
        }.sortedWith(
            compareByDescending<AutonomyFuelSimulation> { it.validCyclesCount }
                .thenBy { it.fuelName }
        )

        val notes = buildList {
            add("Simulação 100% offline baseada exclusivamente nos litros informados manualmente por você e no consumo real histórico de ciclos fechados (Tanque Cheio → Tanque Cheio).")
            add("O AUTOVEX não mede nível atual de combustível nem presume tanque cheio após abastecimentos.")
            if (isAll && simulations.size > 1) {
                add("Filtro 'Todos': cada combustível é calculado separadamente sem misturar médias de combustíveis distintos.")
            }
            if (mixedCyclesCount > 0 || openPartialCount > 0) {
                val parts = mutableListOf<String>()
                if (mixedCyclesCount > 0) parts.add("$mixedCyclesCount ciclo(s) misto(s) excluído(s)")
                if (openPartialCount > 0) parts.add("$openPartialCount abastecimento(s) em aberto ignorado(s)")
                add("Integridade da amostra: ${parts.joinToString(" • ")}.")
            }
        }

        return AutonomySimulationReport(
            selectedFuelFilter = if (isAll) ChartsAdvancedAnalytics.FILTER_ALL else ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter),
            selectedPeriodFilter = periodFilter,
            periodLabel = periodLabel,
            availableFuels = options.fuelsWithData,
            tankCapacityLiters = if (isTankValid) tankCap else 0.0,
            isTankConfigured = isTankValid,
            validation = validation,
            excludedMixedCyclesCount = mixedCyclesCount,
            openPartialEntriesCount = openPartialCount,
            fuelSimulations = simulations,
            transparencyNotes = notes
        )
    }

    private fun evaluateFuelSimulation(
        fuelName: String,
        pureCycles: List<FuelConsumptionCycle>,
        scopedFuelEntries: List<FuelEntryEntity>,
        litersInput: Double?,
        distanceInput: Double?,
        periodLabel: String,
        mixedCyclesCount: Int,
        openPartialCount: Int
    ): AutonomyFuelSimulation {
        val ordered = pureCycles.sortedWith(
            compareBy<FuelConsumptionCycle>(
                { it.endEntry.timestamp },
                { it.endEntry.odometer },
                { it.cycleNumber }
            )
        )

        // Preço de referência real: prefere os últimos lançamentos válidos do próprio combustível no período
        val validPriceEntries = scopedFuelEntries
            .filter { entry ->
                if (!entry.pricePerLiter.isFinite() || entry.pricePerLiter <= 0.0 ||
                    !entry.liters.isFinite() || entry.liters <= 0.0
                ) {
                    false
                } else {
                    val effectiveTotal = entry.totalPrice.takeIf { it.isFinite() && it > 0.0 }
                        ?: (entry.liters * entry.pricePerLiter)
                    effectiveTotal.isFinite() && effectiveTotal > 0.0 &&
                        (effectiveTotal / entry.liters).isFinite()
                }
            }
            .sortedWith(
                compareByDescending<FuelEntryEntity> { it.timestamp }
                    .thenByDescending { it.odometer }
                    .thenByDescending { it.id }
            )
            .take(RECENT_PRICE_SAMPLE_LIMIT)

        // Normalize volume weights before summing: a malformed/extreme history must
        // not overflow the weighted average or leak Infinity into autonomy estimates.
        val maxSampleLiters = validPriceEntries.maxOfOrNull { it.liters } ?: 0.0
        val normalizedWeightTotal = if (maxSampleLiters > 0.0) {
            validPriceEntries.sumOf { it.liters / maxSampleLiters }
        } else 0.0
        val refPrice = if (normalizedWeightTotal.isFinite() && normalizedWeightTotal > 0.0) {
            validPriceEntries.sumOf { entry ->
                val effectiveTotal = entry.totalPrice.takeIf { it.isFinite() && it > 0.0 }
                    ?: (entry.liters * entry.pricePerLiter)
                val unitPrice = effectiveTotal / entry.liters
                unitPrice * ((entry.liters / maxSampleLiters) / normalizedWeightTotal)
            }.takeIf { it.isFinite() && it > 0.0 }
        } else null

        val pricePeriodLabel = if (validPriceEntries.isNotEmpty()) {
            val minTs = validPriceEntries.minOf { it.timestamp }
            val maxTs = validPriceEntries.maxOf { it.timestamp }
            if (Formatters.formatShortDate(minTs) == Formatters.formatShortDate(maxTs)) {
                Formatters.formatShortDate(maxTs)
            } else {
                "${Formatters.formatShortDate(minTs)} a ${Formatters.formatShortDate(maxTs)}"
            }
        } else ""

        if (ordered.isEmpty()) {
            val reason = buildString {
                append("Nenhum ciclo completo homogêneo de $fuelName encontrado em $periodLabel.")
                if (mixedCyclesCount > 0 || openPartialCount > 0) {
                    append(" Ciclos em aberto ou com mistura de combustíveis não entram no cálculo.")
                }
            }
            return AutonomyFuelSimulation(
                fuelName = fuelName,
                validCyclesCount = 0,
                confidence = AutonomyConfidenceLevel.INSUFFICIENT_DATA,
                confidenceReasons = listOf("Requer ao menos 1 ciclo completo (Tanque Cheio → Tanque Cheio) de $fuelName para calcular média real."),
                historicalPeriodLabel = periodLabel,
                inputLiters = litersInput,
                inputDistanceKm = distanceInput,
                referencePricePerLiter = refPrice,
                priceSampleCount = validPriceEntries.size,
                pricePeriodLabel = pricePeriodLabel,
                unavailableReason = reason
            )
        }

        val totalDist = ordered.sumOf { it.distanceKm }
        val totalLiters = ordered.sumOf { it.totalLiters }
        val histAvgKmL = if (totalLiters > 0.0 && totalDist > 0.0) totalDist / totalLiters else null

        if (histAvgKmL == null || !histAvgKmL.isFinite() || histAvgKmL <= 0.0) {
            return AutonomyFuelSimulation(
                fuelName = fuelName,
                validCyclesCount = ordered.size,
                confidence = AutonomyConfidenceLevel.INSUFFICIENT_DATA,
                confidenceReasons = listOf("Consumo médio histórico nulo ou inválido neste recorte."),
                historicalPeriodLabel = periodLabel,
                inputLiters = litersInput,
                inputDistanceKm = distanceInput,
                referencePricePerLiter = refPrice,
                priceSampleCount = validPriceEntries.size,
                pricePeriodLabel = pricePeriodLabel,
                unavailableReason = "Consumo histórico inválido para gerar previsão."
            )
        }

        val firstTs = ordered.first().startEntry.timestamp
        val lastTs = ordered.last().endEntry.timestamp
        val cyclePeriodSpanLabel = "${Formatters.formatShortDate(firstTs)} a ${Formatters.formatShortDate(lastTs)}"

        val recentCount = if (ordered.size >= 4) (ordered.size / 3).coerceAtLeast(2) else ordered.size.coerceAtMost(2)
        val recentCycles = ordered.takeLast(recentCount)
        val recentAvgKmL = recentCycles.sumOf { it.distanceKm } /
            recentCycles.sumOf { it.totalLiters }.coerceAtLeast(1e-9)
        val recentShiftPct = ((recentAvgKmL - histAvgKmL) / histAvgKmL) * 100.0

        val kmLValues = ordered.map { it.kmPerLiter }
        val meanCycleKmL = kmLValues.average()
        val stdDevKmL = if (ordered.size >= 2) {
            val variance = kmLValues.map { (it - meanCycleKmL) * (it - meanCycleKmL) }.average()
            sqrt(variance)
        } else 0.0
        val cvPercent = if (ordered.size >= 2 && meanCycleKmL > 0.0) {
            (stdDevKmL / meanCycleKmL) * 100.0
        } else null

        val isHighVariation = ordered.size >= 2 && (
            (cvPercent ?: 0.0) >= HIGH_VARIATION_RANGE_CV_PERCENT ||
                abs(recentShiftPct) >= 10.0
            )

        // Classificação rigorosa de confiança (não depende apenas de N!)
        val confidenceReasons = mutableListOf<String>()
        val confidence = when {
            ordered.size < MIN_CYCLES_MODERATE -> {
                confidenceReasons.add("Amostra pequena (${ordered.size} ciclo(s)); recomendados ao menos $MIN_CYCLES_MODERATE ciclos completos.")
                AutonomyConfidenceLevel.LOW
            }
            (cvPercent ?: 0.0) >= MODERATE_CONFIDENCE_MAX_CV_PERCENT -> {
                confidenceReasons.add("Variação elevada entre ciclos (CV ${Formatters.formatNumber(cvPercent ?: 0.0, 1)}% ≥ ${Formatters.formatNumber(MODERATE_CONFIDENCE_MAX_CV_PERCENT, 0)}%), reduzindo previsibilidade mesmo com ${ordered.size} ciclos.")
                AutonomyConfidenceLevel.LOW
            }
            abs(recentShiftPct) >= MODERATE_CONFIDENCE_MAX_RECENT_SHIFT_PERCENT -> {
                confidenceReasons.add("Consumo recente (${Formatters.formatNumber(recentAvgKmL, 2)} km/L) diverge em ${Formatters.formatSignedPercent(recentShiftPct)} da média histórica.")
                AutonomyConfidenceLevel.LOW
            }
            ordered.size >= MIN_CYCLES_HIGH &&
                (cvPercent ?: 0.0) < HIGH_CONFIDENCE_MAX_CV_PERCENT &&
                abs(recentShiftPct) < HIGH_CONFIDENCE_MAX_RECENT_SHIFT_PERCENT -> {
                confidenceReasons.add("${ordered.size} ciclos completos consistentes (CV ${Formatters.formatNumber(cvPercent ?: 0.0, 1)}% < ${Formatters.formatNumber(HIGH_CONFIDENCE_MAX_CV_PERCENT, 0)}%) e estabilidade recente.")
                AutonomyConfidenceLevel.HIGH
            }
            else -> {
                if (ordered.size < MIN_CYCLES_HIGH) {
                    confidenceReasons.add("Amostra intermediária (${ordered.size} ciclos; confiança alta exige ≥ $MIN_CYCLES_HIGH ciclos estáveis).")
                }
                if ((cvPercent ?: 0.0) >= HIGH_CONFIDENCE_MAX_CV_PERCENT) {
                    confidenceReasons.add("Dispersão moderada entre ciclos (CV ${Formatters.formatNumber(cvPercent ?: 0.0, 1)}%).")
                }
                if (abs(recentShiftPct) >= HIGH_CONFIDENCE_MAX_RECENT_SHIFT_PERCENT) {
                    confidenceReasons.add("Oscilação recente de ${Formatters.formatSignedPercent(recentShiftPct)} frente à média histórica.")
                }
                AutonomyConfidenceLevel.MODERATE
            }
        }

        // Faixa estimada quando houver variação elevada (clampada aos limites observados nos ciclos)
        val minObservedKmL = kmLValues.min()
        val maxObservedKmL = kmLValues.max()
        val bandLowKmL = maxOf(minObservedKmL, histAvgKmL - stdDevKmL).coerceAtLeast(1e-6)
        val bandHighKmL = minOf(maxObservedKmL, histAvgKmL + stdDevKmL).coerceAtLeast(bandLowKmL)

        // Cálculos centrais
        val estAutonomyKm = litersInput?.let { it * histAvgKmL }
        val estRangeMinKm = if (isHighVariation && litersInput != null) litersInput * bandLowKmL else null
        val estRangeMaxKm = if (isHighVariation && litersInput != null) litersInput * bandHighKmL else null

        val estLitersNeeded = distanceInput?.let { it / histAvgKmL }
        val estLitersMin = if (isHighVariation && distanceInput != null) distanceInput / bandHighKmL else null
        val estLitersMax = if (isHighVariation && distanceInput != null) distanceInput / bandLowKmL else null

        val estCostForDist = if (estLitersNeeded != null && refPrice != null) estLitersNeeded * refPrice else null

        return AutonomyFuelSimulation(
            fuelName = fuelName,
            validCyclesCount = ordered.size,
            confidence = confidence,
            confidenceReasons = confidenceReasons,
            historicalAvgKmPerLiter = histAvgKmL,
            recentAvgKmPerLiter = recentAvgKmL,
            recentVsHistoricalDeltaPercent = recentShiftPct,
            variationCoefficientPercent = cvPercent,
            isHighVariation = isHighVariation,
            historicalPeriodLabel = cyclePeriodSpanLabel,
            inputLiters = litersInput,
            estimatedAutonomyKm = estAutonomyKm,
            estimatedRangeMinKm = estRangeMinKm,
            estimatedRangeMaxKm = estRangeMaxKm,
            inputDistanceKm = distanceInput,
            estimatedLitersNeeded = estLitersNeeded,
            estimatedLitersMin = estLitersMin,
            estimatedLitersMax = estLitersMax,
            referencePricePerLiter = refPrice,
            priceSampleCount = validPriceEntries.size,
            pricePeriodLabel = pricePeriodLabel,
            estimatedCostForDistance = estCostForDist
        )
    }

    private fun resolvePeriodRange(
        periodFilter: DiagnosticPeriodFilter,
        nowMs: Long
    ): ChartDateRange? = when (periodFilter) {
        DiagnosticPeriodFilter.ALL -> null
        DiagnosticPeriodFilter.LAST_30_DAYS -> ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = nowMs)
        DiagnosticPeriodFilter.LAST_90_DAYS -> ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_90_DAYS, nowMs = nowMs)
        DiagnosticPeriodFilter.LAST_180_DAYS -> ChartDateRange(ChartsDomainUtils.startOfDay(nowMs - 179L * DAY_MS), ChartsDomainUtils.endOfDay(nowMs))
        DiagnosticPeriodFilter.CURRENT_YEAR -> ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.CURRENT_YEAR, nowMs = nowMs)
    }

    private fun buildPeriodLabel(
        periodFilter: DiagnosticPeriodFilter,
        range: ChartDateRange?,
        cycles: List<FuelConsumptionCycle>
    ): String {
        return if (range != null) {
            "${periodFilter.label} (${Formatters.formatShortDate(range.startMs)} a ${Formatters.formatShortDate(range.endMs)})"
        } else if (cycles.isNotEmpty()) {
            val firstTs = cycles.minOf { it.startEntry.timestamp }
            val lastTs = cycles.maxOf { it.endEntry.timestamp }
            "Todo histórico (${Formatters.formatShortDate(firstTs)} a ${Formatters.formatShortDate(lastTs)})"
        } else {
            periodFilter.label
        }
    }
}
