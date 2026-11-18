package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FuelEntryEntity
import kotlin.math.abs

enum class SimulatorReliabilityLevel(val label: String) {
    RELIABLE("Histórico confiável"),
    LOW_SAMPLE("Amostra reduzida"),
    UNAVAILABLE("Histórico indisponível")
}

data class FuelHistoricalBaseline(
    val fuelName: String,
    val fuelKey: String,
    val validCyclesCount: Int,
    val historicalAvgKmPerLiter: Double?,
    val reliability: SimulatorReliabilityLevel,
    val reliabilityNote: String
)

data class SimulatedFuelOptionResult(
    val fuelName: String,
    val fuelKey: String,
    val pricePerLiterInput: Double?,
    val historicalAvgKmPerLiter: Double?,
    val validCyclesCount: Int,
    val reliability: SimulatorReliabilityLevel,
    val reliabilityNote: String,
    val costPerKm: Double? = null,
    val estimatedCostForDistance: Double? = null,
    val estimatedDistanceForLiters: Double? = null,
    val estimatedFillTotalCost: Double? = null,
    val estimatedDistanceForBudget: Double? = null,
    val savingsVsBestPercent: Double? = null,
    val costDifferenceForDistance: Double? = null,
    val isBestEconomicOption: Boolean = false,
    val isIntendedFuel: Boolean = false,
    val isComparable: Boolean = false,
    val unavailableReason: String? = null
)

data class BreakEvenPairInsight(
    val title: String,
    val targetFuelName: String,
    val referenceFuelName: String,
    val breakEvenPricePerLiter: Double,
    val actualRatioPercent: Double,
    val targetEnteredPrice: Double?,
    val explanation: String
)

data class FuelSmartSimulationReport(
    val baselinesByFuel: List<FuelHistoricalBaseline> = emptyList(),
    val results: List<SimulatedFuelOptionResult> = emptyList(),
    val desiredLiters: Double? = null,
    val desiredDistanceKm: Double? = null,
    val referenceBudgetReais: Double? = null,
    val intendedFuelName: String = FuelTypeCatalog.GASOLINA_COMUM,
    val bestOptionFuelName: String? = null,
    val bestOptionSummary: String? = null,
    val breakEvenInsights: List<BreakEvenPairInsight> = emptyList(),
    val transparencyNotes: List<String> = emptyList(),
    val litersError: String? = null,
    val distanceError: String? = null
)

/**
 * Motor determinístico e temporário do Simulador Inteligente de Abastecimento.
 *
 * Princípios invioláveis:
 * - 100% offline e sem gravação de dados (não altera abastecimentos, ciclos, odômetro ou despesas).
 * - Utiliza exclusivamente ciclos completos e homogêneos do próprio combustível, sem jamais misturar
 *   médias entre combustíveis distintos (Gasolina Comum, Aditivada, Etanol, Diesel, GNV, etc.).
 * - Compara por custo real por quilômetro (R$/km), calculando preço de equilíbrio pela razão real
 *   do veículo (nunca aplica regra genérica fixa dos 70%).
 * - Nunca fabrica médias fictícias quando não houver histórico válido para o combustível.
 */
object FuelSmartSimulatorEngine {

    const val MIN_RELIABLE_CYCLES = AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC
    const val DEFAULT_DISTANCE_KM = 100.0

    fun extractFuelBaselines(fuelEntries: List<FuelEntryEntity>): List<FuelHistoricalBaseline> {
        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val pureByKey = linkedMapOf<String, MutableList<FuelConsumptionCycle>>()
        val displayByKey = linkedMapOf<String, String>()

        analysis.completedCycles.forEach { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            if (!attr.isMixedFuel &&
                cycle.distanceKm.isFinite() &&
                cycle.distanceKm > 0.0 &&
                cycle.totalLiters.isFinite() &&
                cycle.totalLiters > 0.0
            ) {
                displayByKey.putIfAbsent(attr.fuelKey, attr.fuelName)
                pureByKey.getOrPut(attr.fuelKey) { mutableListOf() }.add(cycle)
            }
        }

        // Também lista combustíveis presentes no histórico mesmo que ainda tenham 0 ciclos completos
        fuelEntries.forEach { entry ->
            val name = ChartsAdvancedAnalytics.normalizeFuelName(entry.fuelType)
            val key = ChartsAdvancedAnalytics.fuelKey(name)
            displayByKey.putIfAbsent(key, name)
        }

        return displayByKey.entries.map { (key, name) ->
            val cycles = pureByKey[key].orEmpty()
            val avgKmL = if (cycles.isNotEmpty()) {
                val dist = cycles.sumOf { it.distanceKm }
                val lit = cycles.sumOf { it.totalLiters }
                if (lit > 0.0 && dist > 0.0) dist / lit else null
            } else {
                null
            }
            val reliability = when {
                avgKmL == null || cycles.isEmpty() -> SimulatorReliabilityLevel.UNAVAILABLE
                cycles.size < MIN_RELIABLE_CYCLES -> SimulatorReliabilityLevel.LOW_SAMPLE
                else -> SimulatorReliabilityLevel.RELIABLE
            }
            val note = when (reliability) {
                SimulatorReliabilityLevel.RELIABLE ->
                    "${cycles.size} ciclos completos exclusivos (amostra confiável)."
                SimulatorReliabilityLevel.LOW_SAMPLE ->
                    "Amostra parcial: ${cycles.size}/$MIN_RELIABLE_CYCLES ciclos completos (resultado sujeito a variação)."
                SimulatorReliabilityLevel.UNAVAILABLE ->
                    "Sem ciclos fechados exclusivos para calcular média real deste combustível."
            }
            FuelHistoricalBaseline(
                fuelName = name,
                fuelKey = key,
                validCyclesCount = cycles.size,
                historicalAvgKmPerLiter = avgKmL,
                reliability = reliability,
                reliabilityNote = note
            )
        }.sortedWith(
            compareByDescending<FuelHistoricalBaseline> { it.validCyclesCount }
                .thenBy { it.fuelName }
        )
    }

    fun simulate(
        fuelEntries: List<FuelEntryEntity>,
        fuelPricesRawByKey: Map<String, String>,
        desiredLitersRaw: String,
        desiredDistanceRaw: String = "100",
        intendedFuelName: String = FuelTypeCatalog.GASOLINA_COMUM
    ): FuelSmartSimulationReport {
        val baselines = extractFuelBaselines(fuelEntries)
        val baselinesByKey = baselines.associateBy { it.fuelKey }

        val (desiredLiters, litersError) = parsePositiveOptional(
            raw = desiredLitersRaw,
            maxLimit = AutonomySimulationEngine.MAX_SIMULATED_LITERS,
            label = "litros"
        )
        val (parsedDistance, distanceError) = parsePositiveOptional(
            raw = desiredDistanceRaw,
            maxLimit = AutonomySimulationEngine.MAX_SIMULATED_DISTANCE_KM,
            label = "distância"
        )
        val effectiveDistanceKm = if (desiredDistanceRaw.isBlank()) DEFAULT_DISTANCE_KM else parsedDistance

        val candidateFuelNames = linkedMapOf<String, String>()
        // Inclui combustíveis com histórico + combustíveis padrão com preço informado
        baselines.forEach { candidateFuelNames.putIfAbsent(it.fuelKey, it.fuelName) }
        listOf(
            FuelTypeCatalog.GASOLINA_COMUM,
            FuelTypeCatalog.GASOLINA_ADITIVADA,
            FuelTypeCatalog.ETANOL,
            FuelTypeCatalog.DIESEL_S10,
            FuelTypeCatalog.GNV
        ).forEach { preset ->
            val key = ChartsAdvancedAnalytics.fuelKey(preset)
            val hasPrice = parsePrice(fuelPricesRawByKey[key]) != null
            if (hasPrice ||
                preset == FuelTypeCatalog.GASOLINA_COMUM ||
                preset == FuelTypeCatalog.ETANOL
            ) {
                candidateFuelNames.putIfAbsent(key, preset)
            }
        }
        val intendedKey = ChartsAdvancedAnalytics.fuelKey(intendedFuelName)
        candidateFuelNames.putIfAbsent(intendedKey, ChartsAdvancedAnalytics.normalizeFuelName(intendedFuelName))

        val intendedPrice = parsePrice(fuelPricesRawByKey[intendedKey])
        val referenceBudgetReais = if (desiredLiters != null && intendedPrice != null) {
            desiredLiters * intendedPrice
        } else {
            null
        }

        val rawResults = candidateFuelNames.entries.map { (key, name) ->
            val base = baselinesByKey[key]
            val price = parsePrice(fuelPricesRawByKey[key])
            val avg = base?.historicalAvgKmPerLiter
            val cyclesCount = base?.validCyclesCount ?: 0
            val reliability = base?.reliability ?: SimulatorReliabilityLevel.UNAVAILABLE
            val relNote = base?.reliabilityNote ?: "Sem ciclos completos registrados para $name."
            val isIntended = key == intendedKey

            when {
                avg == null || !avg.isFinite() || avg <= 0.0 -> {
                    SimulatedFuelOptionResult(
                        fuelName = name,
                        fuelKey = key,
                        pricePerLiterInput = price,
                        historicalAvgKmPerLiter = null,
                        validCyclesCount = cyclesCount,
                        reliability = SimulatorReliabilityLevel.UNAVAILABLE,
                        reliabilityNote = relNote,
                        isIntendedFuel = isIntended,
                        isComparable = false,
                        unavailableReason = "Histórico insuficiente: nenhum ciclo completo exclusivo de $name registrado no veículo."
                    )
                }
                price == null -> {
                    SimulatedFuelOptionResult(
                        fuelName = name,
                        fuelKey = key,
                        pricePerLiterInput = null,
                        historicalAvgKmPerLiter = avg,
                        validCyclesCount = cyclesCount,
                        reliability = reliability,
                        reliabilityNote = relNote,
                        estimatedDistanceForLiters = desiredLiters?.let { it * avg },
                        isIntendedFuel = isIntended,
                        isComparable = false,
                        unavailableReason = "Informe o preço atual de $name para calcular o custo por km."
                    )
                }
                else -> {
                    val costPerKm = price / avg
                    val distCost = effectiveDistanceKm?.let { it * costPerKm }
                    val distForLiters = desiredLiters?.let { it * avg }
                    val fillTotalCost = desiredLiters?.let { it * price }
                    val distForBudget = referenceBudgetReais?.let { it / costPerKm }
                    SimulatedFuelOptionResult(
                        fuelName = name,
                        fuelKey = key,
                        pricePerLiterInput = price,
                        historicalAvgKmPerLiter = avg,
                        validCyclesCount = cyclesCount,
                        reliability = reliability,
                        reliabilityNote = relNote,
                        costPerKm = costPerKm,
                        estimatedCostForDistance = distCost,
                        estimatedDistanceForLiters = distForLiters,
                        estimatedFillTotalCost = fillTotalCost,
                        estimatedDistanceForBudget = distForBudget,
                        isIntendedFuel = isIntended,
                        isComparable = true
                    )
                }
            }
        }

        val comparable = rawResults.filter { it.isComparable && it.costPerKm != null }
        // Melhor opção só é eleita entre opções comparáveis; se houver pelo menos 2 confiáveis, ou 2 comparáveis
        val reliableComparable = comparable.filter { it.reliability == SimulatorReliabilityLevel.RELIABLE }
        val poolForWinner = if (reliableComparable.size >= 2) reliableComparable else comparable
        val bestOption = poolForWinner.minByOrNull { it.costPerKm!! }

        val enrichedResults = rawResults.map { res ->
            if (!res.isComparable || res.costPerKm == null || bestOption?.costPerKm == null) {
                res
            } else {
                val bestCostKm = bestOption.costPerKm
                val isBest = res.fuelKey == bestOption.fuelKey
                val pctDiff = if (res.costPerKm > 0.0 && bestCostKm > 0.0) {
                    ((res.costPerKm - bestCostKm) / res.costPerKm) * 100.0
                } else 0.0
                val distDiff = if (res.estimatedCostForDistance != null && bestOption.estimatedCostForDistance != null) {
                    res.estimatedCostForDistance - bestOption.estimatedCostForDistance
                } else null
                res.copy(
                    isBestEconomicOption = isBest,
                    savingsVsBestPercent = pctDiff,
                    costDifferenceForDistance = distDiff
                )
            }
        }.sortedWith(
            compareBy<SimulatedFuelOptionResult>(
                { if (it.isComparable) 0 else 1 },
                { it.costPerKm ?: Double.MAX_VALUE },
                { -it.validCyclesCount },
                { it.fuelName }
            )
        )

        val bestSummary = if (bestOption != null && comparable.size >= 2) {
            val runnerUp = comparable.filter { it.fuelKey != bestOption.fuelKey }.minByOrNull { it.costPerKm!! }
            val hasLowSampleWarning = comparable.any { it.reliability == SimulatorReliabilityLevel.LOW_SAMPLE }
            val savingText = runnerUp?.let { second ->
                val diffKm = second.costPerKm!! - bestOption.costPerKm!!
                val pct = if (second.costPerKm > 0.0) (diffKm / second.costPerKm) * 100.0 else 0.0
                "Economia de ${Formatters.formatNumber(pct, 1)}% (${Formatters.formatCurrency(diffKm)}/km) frente a ${second.fuelName}."
            } ?: ""
            val caution = if (hasLowSampleWarning) {
                " Obs.: ao menos um combustível usa amostra inferior a $MIN_RELIABLE_CYCLES ciclos."
            } else ""
            "${bestOption.fuelName} entrega o menor custo real (${Formatters.formatCurrency(bestOption.costPerKm!!)}/km). $savingText$caution"
        } else {
            null
        }

        val breakEvens = buildBreakEvenInsights(comparable)

        val notes = buildList {
            add("Simulação 100% temporária e offline: nenhum abastecimento, ciclo, odômetro ou gasto é gravado no banco.")
            add("Cada combustível utiliza exclusivamente sua própria média histórica de ciclos fechados puros (Tanque Cheio → Tanque Cheio), sem misturar combustíveis e sem regra fixa de 70%.")
            if (referenceBudgetReais != null && desiredLiters != null) {
                add("Valor de referência calculado para ${Formatters.formatLiters(desiredLiters)} de ${ChartsAdvancedAnalytics.normalizeFuelName(intendedFuelName)}: ${Formatters.formatCurrency(referenceBudgetReais)}.")
            }
        }

        return FuelSmartSimulationReport(
            baselinesByFuel = baselines,
            results = enrichedResults,
            desiredLiters = desiredLiters,
            desiredDistanceKm = effectiveDistanceKm,
            referenceBudgetReais = referenceBudgetReais,
            intendedFuelName = ChartsAdvancedAnalytics.normalizeFuelName(intendedFuelName),
            bestOptionFuelName = if (comparable.size >= 2) bestOption?.fuelName else null,
            bestOptionSummary = bestSummary,
            breakEvenInsights = breakEvens,
            transparencyNotes = notes,
            litersError = litersError,
            distanceError = distanceError
        )
    }

    private fun buildBreakEvenInsights(comparable: List<SimulatedFuelOptionResult>): List<BreakEvenPairInsight> {
        if (comparable.size < 2) return emptyList()
        val insights = mutableListOf<BreakEvenPairInsight>()

        val ethanol = comparable.firstOrNull {
            it.fuelKey.contains("etanol") || it.fuelKey.contains("álcool") || it.fuelKey.contains("alcool")
        }
        val gasolines = comparable.filter { it.fuelKey.contains("gasolina") }

        if (ethanol != null && gasolines.isNotEmpty()) {
            gasolines.forEach { gas ->
                val gasAvg = gas.historicalAvgKmPerLiter ?: return@forEach
                val gasPrice = gas.pricePerLiterInput ?: return@forEach
                val ethAvg = ethanol.historicalAvgKmPerLiter ?: return@forEach
                if (gasAvg > 0.0 && ethAvg > 0.0) {
                    val realRatio = ethAvg / gasAvg
                    val breakEvenEthanolPrice = gasPrice * realRatio
                    val ethPrice = ethanol.pricePerLiterInput
                    val statusText = if (ethPrice != null) {
                        val diff = breakEvenEthanolPrice - ethPrice
                        when {
                            abs(diff) < 0.02 -> "Empate técnico de custo por km com a ${gas.fuelName}."
                            diff > 0 -> "Com ${ethanol.fuelName} a ${Formatters.formatCurrency(ethPrice)}/L, há vantagem real até o teto de ${Formatters.formatCurrency(breakEvenEthanolPrice)}/L."
                            else -> "${ethanol.fuelName} precisaria custar até ${Formatters.formatCurrency(breakEvenEthanolPrice)}/L para empatar com a ${gas.fuelName}."
                        }
                    } else ""
                    insights.add(
                        BreakEvenPairInsight(
                            title = "Equilíbrio ${ethanol.fuelName} × ${gas.fuelName}",
                            targetFuelName = ethanol.fuelName,
                            referenceFuelName = gas.fuelName,
                            breakEvenPricePerLiter = breakEvenEthanolPrice,
                            actualRatioPercent = realRatio * 100.0,
                            targetEnteredPrice = ethPrice,
                            explanation = "Razão real medida no seu veículo: ${Formatters.formatNumber(realRatio * 100.0, 1)}% (${Formatters.formatNumber(ethAvg, 2)} ÷ ${Formatters.formatNumber(gasAvg, 2)} km/L). Preço limite do ${ethanol.fuelName}: ${Formatters.formatCurrency(breakEvenEthanolPrice)}/L. $statusText"
                        )
                    )
                }
            }
        }

        // Caso haja comparação entre duas opções quaisquer sem ser Etanol x Gasolina (ex.: Comum x Aditivada ou Diesel x outro)
        if (insights.isEmpty()) {
            val ordered = comparable.sortedBy { it.costPerKm ?: Double.MAX_VALUE }
            val best = ordered[0]
            val second = ordered[1]
            val bestAvg = best.historicalAvgKmPerLiter
            val bestPrice = best.pricePerLiterInput
            val secondAvg = second.historicalAvgKmPerLiter
            if (bestAvg != null && bestAvg > 0.0 && bestPrice != null && secondAvg != null && secondAvg > 0.0) {
                val ratio = secondAvg / bestAvg
                val breakEvenPrice = bestPrice * ratio
                insights.add(
                    BreakEvenPairInsight(
                        title = "Equilíbrio ${second.fuelName} × ${best.fuelName}",
                        targetFuelName = second.fuelName,
                        referenceFuelName = best.fuelName,
                        breakEvenPricePerLiter = breakEvenPrice,
                        actualRatioPercent = ratio * 100.0,
                        targetEnteredPrice = second.pricePerLiterInput,
                        explanation = "Com ${best.fuelName} a ${Formatters.formatCurrency(bestPrice)}/L (${Formatters.formatNumber(bestAvg, 2)} km/L), ${second.fuelName} (${Formatters.formatNumber(secondAvg, 2)} km/L) empata em R$/km a ${Formatters.formatCurrency(breakEvenPrice)}/L."
                    )
                )
            }
        }

        return insights
    }

    private fun parsePrice(raw: String?): Double? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.replace(",", ".").toDoubleOrNull() ?: return null
        return if (parsed.isFinite() && parsed > 0.0 && parsed <= 100.0) parsed else null
    }

    private fun parsePositiveOptional(
        raw: String,
        maxLimit: Double,
        label: String
    ): Pair<Double?, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null to null
        val parsed = trimmed.replace(",", ".").toDoubleOrNull()
        return when {
            parsed == null || !parsed.isFinite() ->
                null to "Informe um valor válido para $label."
            parsed <= 0.0 ->
                null to "O valor de $label deve ser maior que zero."
            parsed > maxLimit ->
                null to "Limite máximo da simulação para $label: ${Formatters.formatNumber(maxLimit, 0)}."
            else -> parsed to null
        }
    }
}
