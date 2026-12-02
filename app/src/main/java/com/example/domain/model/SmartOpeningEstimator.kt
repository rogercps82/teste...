package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import java.text.Normalizer
import java.util.Locale

enum class OpeningFuelVisualTheme {
    ETANOL,
    GASOLINA,
    DIESEL,
    GNV,
    NEUTRAL
}

enum class OpeningFuelCategory(val displayName: String) {
    GASOLINA("Gasolina"),
    ETANOL("Etanol"),
    DIESEL("Diesel"),
    GNV("GNV"),
    OTHER("Outros")
}

data class ResolvedFuelIdentity(
    val displayName: String,
    val category: OpeningFuelCategory,
    val canonicalKey: String
)

enum class OpeningCycleStatus {
    ACTIVE,
    NO_ACTIVE_CYCLE,
    EMPTY_HISTORY
}

enum class OpeningEstimateUnavailableReason {
    INSUFFICIENT_HISTORY,
    WAITING_CURRENT_CYCLE_DATA,
    MIXED_FUEL_CURRENT_CYCLE
}

sealed class OpeningEstimateState {
    data class Available(
        val historicalAvgKmPerLiter: Double,
        val pureCyclesCount: Int,
        val accumulatedLiters: Double,
        val currentOdometerKm: Double,
        val estimatedRemainingDistanceKm: Double,
        val estimatedFinalOdometerKm: Double
    ) : OpeningEstimateState()

    data class Unavailable(
        val message: String,
        val detail: String? = null,
        val reason: OpeningEstimateUnavailableReason = OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY
    ) : OpeningEstimateState()

    data class Loading(
        val message: String = SmartOpeningTelemetry.MSG_ESTIMATE_LOADING
    ) : OpeningEstimateState()

    data class Error(
        val message: String = SmartOpeningTelemetry.MSG_ESTIMATE_ERROR,
        val detail: String? = null
    ) : OpeningEstimateState()
}

data class DiscardedCycleDiagnostic(
    val cycleNumber: Int,
    val fuelsInvolved: List<String>,
    val reason: String
)

data class OpeningEstimateDiagnostic(
    val totalEntriesFound: Int = 0,
    val totalCyclesFound: Int = 0,
    val completedCyclesCount: Int = 0,
    val validMatchingCyclesCount: Int = 0,
    val discardedCyclesCount: Int = 0,
    val discardedCycles: List<DiscardedCycleDiagnostic> = emptyList(),
    val activeCycleFuel: String? = null,
    val activeCycleFuelCategory: OpeningFuelCategory? = null,
    val historicalCycleFuels: List<String> = emptyList(),
    val historicalAvgKmPerLiter: Double? = null,
    val accumulatedLiters: Double? = null,
    val usedOdometerKm: Double? = null,
    val failureReason: String? = null
)

sealed class SmartOpeningConsumptionEvaluation {
    data class Available(
        val fuelName: String,
        val classification: EfficiencyClassification,
        val historicalAvgKmPerLiter: Double,
        val recentAvgKmPerLiter: Double,
        val evolutionDeltaPercent: Double?,
        val validCyclesCount: Int,
        val trendLabel: String,
        val trendSummary: String,
        val explanation: String
    ) : SmartOpeningConsumptionEvaluation()

    data class Unavailable(
        val message: String = SmartOpeningTelemetry.MSG_CONSUMPTION_EVAL_UNAVAILABLE,
        val detail: String? = null
    ) : SmartOpeningConsumptionEvaluation()
}

sealed class OpeningEfficiencyGaugeState {
    abstract val scaleMaxKmL: Double

    data class ValidMeasurement(
        val kmPerLiter: Double,
        val fuelName: String,
        val cycleNumber: Int,
        val distanceKm: Double,
        val totalLiters: Double,
        override val scaleMaxKmL: Double
    ) : OpeningEfficiencyGaugeState()

    data class OngoingMeasurement(
        val lastCycleKmPerLiter: Double,
        val fuelName: String,
        val referenceCycleNumber: Int,
        val referenceDistanceKm: Double,
        val referenceTotalLiters: Double,
        val activeFuelName: String,
        override val scaleMaxKmL: Double
    ) : OpeningEfficiencyGaugeState()

    data class InsufficientData(
        val fuelName: String? = null,
        val reasonLabel: String = SmartOpeningTelemetry.SPEEDOMETER_AWAITING_LABEL,
        val detail: String = SmartOpeningTelemetry.SPEEDOMETER_AWAITING_DETAIL,
        override val scaleMaxKmL: Double = 20.0
    ) : OpeningEfficiencyGaugeState()
}

data class SmartOpeningTelemetry(
    val vehicleDisplayName: String? = null,
    val cycleStatus: OpeningCycleStatus = OpeningCycleStatus.EMPTY_HISTORY,
    val isMeasurementActive: Boolean = false,
    val statusLabel: String = STATUS_NO_ACTIVE_MEASUREMENT,
    val activeFuelType: String? = null,
    val visualTheme: OpeningFuelVisualTheme = OpeningFuelVisualTheme.NEUTRAL,
    val isMixedFuelCycle: Boolean = false,
    val cycleStartDateMs: Long? = null,
    val cycleStartOdometerKm: Double? = null,
    val accumulatedLiters: Double? = null,
    val partialFillsCount: Int = 0,
    val currentOdometerKm: Double? = null,
    val estimateState: OpeningEstimateState = OpeningEstimateState.Unavailable(
        message = MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE,
        reason = OpeningEstimateUnavailableReason.WAITING_CURRENT_CYCLE_DATA
    ),
    val consumptionEvaluation: SmartOpeningConsumptionEvaluation = SmartOpeningConsumptionEvaluation.Unavailable(),
    val efficiencyGaugeState: OpeningEfficiencyGaugeState = OpeningEfficiencyGaugeState.InsufficientData(),
    val disclaimer: String = DISCLAIMER_TEXT,
    val diagnostic: OpeningEstimateDiagnostic = OpeningEstimateDiagnostic()
) {
    companion object {
        const val STATUS_MEASURING = "STATUS: EM MEDIÇÃO"
        const val STATUS_NO_ACTIVE_MEASUREMENT = "STATUS: SEM MEDIÇÃO ATIVA"

        // Estado B — Histórico insuficiente
        const val MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY =
            "Histórico insuficiente para estimar a quilometragem final."

        // Estado C — Ciclo atual sem dados suficientes
        const val MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE =
            "Aguardando dados do ciclo atual."

        // Estado D — Dados sendo carregados
        const val MSG_ESTIMATE_LOADING =
            "Carregando dados para projeção..."

        // Estado E — Erro de leitura
        const val MSG_ESTIMATE_ERROR =
            "Não foi possível carregar os dados da estimativa."

        // Aliases semânticos preservados para compatibilidade e clareza
        const val MSG_ESTIMATE_UNAVAILABLE_EMPTY_HISTORY =
            MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY
        const val MSG_ESTIMATE_UNAVAILABLE_INVALID_HISTORY =
            MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY
        const val MSG_ESTIMATE_UNAVAILABLE_NO_ACTIVE_CYCLE =
            MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE
        const val MSG_ESTIMATE_UNAVAILABLE_WAITING_LITERS =
            MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE
        const val MSG_ESTIMATE_UNAVAILABLE_INVALID_ODOMETER =
            MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE
        const val MSG_ESTIMATE_UNAVAILABLE_MIXED_FUEL =
            "Estimativa indisponível — ciclo atual possui mistura de combustíveis."

        const val MSG_CONSUMPTION_EVAL_UNAVAILABLE =
            "AVALIAÇÃO INDISPONÍVEL — AGUARDANDO CICLOS COMPLETOS."
        const val SPEEDOMETER_AWAITING_LABEL = "AGUARDANDO MEDIÇÃO VÁLIDA"
        const val SPEEDOMETER_AWAITING_DETAIL =
            "Registre um ciclo completo entre dois tanques cheios para medir a eficiência em km/L."
        const val DISCLAIMER_TEXT =
            "Estimativa baseada no consumo médio histórico deste combustível. A quilometragem real poderá variar."
    }
}

/**
 * Avaliador determinístico e 100% offline da Tela de Abertura Inteligente.
 *
 * Princípios obrigatórios:
 * - Nunca modifica odômetro, lançamentos de combustível, ciclos ou histórico.
 * - Utiliza exclusivamente dados reais já persistidos no Room.
 * - Reaproveita FuelCalculationUtils sem recriar lógica paralela de fechamento de ciclo.
 * - Quando não há ciclo ativo, mantém estado neutro sem fallback para o último abastecimento.
 * - Para previsão de quilometragem final do ciclo ATUAL EM ANDAMENTO:
 *   - Nunca exige que o ciclo atual esteja finalizado.
 *   - Utiliza todos os ciclos históricos completos, válidos e homogêneos do mesmo combustível
 *     (exigindo >= 1 ciclo histórico válido do mesmo combustível, sem misturar Gasolina, Etanol,
 *     Diesel e GNV).
 *   - Fórmula: KM ESTIMADO = ODÔMETRO ATUAL + (LITROS ACUMULADOS NO CICLO ATUAL × MÉDIA HISTÓRICA).
 */
object SmartOpeningEstimator {

    const val MIN_PURE_CYCLES_REQUIRED = 1

    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun resolveFuelIdentity(rawFuelType: String?): ResolvedFuelIdentity? {
        val trimmed = rawFuelType?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        val asciiLower = normalizeAscii(trimmed)
        if (asciiLower.isEmpty() || asciiLower.contains("misto")) return null

        return when {
            asciiLower.contains("gasolina") -> ResolvedFuelIdentity(
                displayName = trimmed,
                category = OpeningFuelCategory.GASOLINA,
                canonicalKey = "gasolina"
            )
            asciiLower.contains("etanol") || asciiLower.contains("alcool") -> ResolvedFuelIdentity(
                displayName = trimmed,
                category = OpeningFuelCategory.ETANOL,
                canonicalKey = "etanol"
            )
            asciiLower.contains("diesel") -> ResolvedFuelIdentity(
                displayName = trimmed,
                category = OpeningFuelCategory.DIESEL,
                canonicalKey = "diesel"
            )
            asciiLower.contains("gnv") || asciiLower.contains("gas natural") -> ResolvedFuelIdentity(
                displayName = trimmed,
                category = OpeningFuelCategory.GNV,
                canonicalKey = "gnv"
            )
            else -> ResolvedFuelIdentity(
                displayName = trimmed,
                category = OpeningFuelCategory.OTHER,
                canonicalKey = "custom:$asciiLower"
            )
        }
    }

    private fun normalizeAscii(value: String): String {
        val decomposed = Normalizer.normalize(value.lowercase(localeBr), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun evaluate(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>
    ): SmartOpeningTelemetry {
        val vehicleName = vehicle?.let {
            val base = listOf(it.brand.trim(), it.model.trim())
                .filter { part -> part.isNotEmpty() }
                .joinToString(" ")
            base.ifEmpty { null }
        }

        val validVehicleOdometer = vehicle?.currentOdometer?.takeIf {
            it.isFinite() && it >= 0.0
        }

        if (fuelEntries.isEmpty()) {
            return SmartOpeningTelemetry(
                vehicleDisplayName = vehicleName,
                cycleStatus = OpeningCycleStatus.EMPTY_HISTORY,
                isMeasurementActive = false,
                statusLabel = SmartOpeningTelemetry.STATUS_NO_ACTIVE_MEASUREMENT,
                activeFuelType = null,
                visualTheme = OpeningFuelVisualTheme.NEUTRAL,
                isMixedFuelCycle = false,
                cycleStartDateMs = null,
                cycleStartOdometerKm = null,
                accumulatedLiters = null,
                partialFillsCount = 0,
                currentOdometerKm = validVehicleOdometer,
                estimateState = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
                    detail = "Nenhum abastecimento registrado ainda. Registre ciclos completos no Cockpit para projetar a quilometragem final.",
                    reason = OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY
                ),
                efficiencyGaugeState = OpeningEfficiencyGaugeState.InsufficientData(),
                diagnostic = OpeningEstimateDiagnostic(
                    totalEntriesFound = 0,
                    totalCyclesFound = 0,
                    completedCyclesCount = 0,
                    validMatchingCyclesCount = 0,
                    discardedCyclesCount = 0,
                    usedOdometerKm = validVehicleOdometer,
                    failureReason = "EMPTY_FUEL_HISTORY"
                )
            )
        }

        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val active = analysis.activeCycle
        val measurement = FuelCalculationUtils.buildAutomaticMeasurementStatus(
            entries = fuelEntries,
            currentVehicleOdometer = validVehicleOdometer ?: 0.0
        )

        if (active == null || !measurement.isActive) {
            return SmartOpeningTelemetry(
                vehicleDisplayName = vehicleName,
                cycleStatus = OpeningCycleStatus.NO_ACTIVE_CYCLE,
                isMeasurementActive = false,
                statusLabel = SmartOpeningTelemetry.STATUS_NO_ACTIVE_MEASUREMENT,
                activeFuelType = null,
                visualTheme = OpeningFuelVisualTheme.NEUTRAL,
                isMixedFuelCycle = false,
                cycleStartDateMs = null,
                cycleStartOdometerKm = null,
                accumulatedLiters = null,
                partialFillsCount = 0,
                currentOdometerKm = validVehicleOdometer,
                estimateState = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE,
                    detail = "Nenhum ciclo de medição ativo. Registre um abastecimento com Tanque Cheio para iniciar.",
                    reason = OpeningEstimateUnavailableReason.WAITING_CURRENT_CYCLE_DATA
                ),
                efficiencyGaugeState = OpeningEfficiencyGaugeState.InsufficientData(),
                diagnostic = OpeningEstimateDiagnostic(
                    totalEntriesFound = fuelEntries.size,
                    totalCyclesFound = analysis.completedCycles.size,
                    completedCyclesCount = analysis.completedCycles.size,
                    validMatchingCyclesCount = 0,
                    discardedCyclesCount = analysis.completedCycles.size,
                    usedOdometerKm = validVehicleOdometer,
                    failureReason = "NO_ACTIVE_CYCLE"
                )
            )
        }

        val activeCycleEntries = listOf(active.referenceFullTank) + active.partialEntries
        val distinctCanonicalFuels = linkedMapOf<String, ResolvedFuelIdentity>()
        val distinctExactFuelNames = linkedMapOf<String, String>()
        var hasExplicitMixedFuelEntry = false

        activeCycleEntries.forEach { entry ->
            val rawTrimmed = entry.fuelType.trim()
            if (rawTrimmed.isNotEmpty()) {
                val asciiLower = normalizeAscii(rawTrimmed)
                if (asciiLower.contains("misto")) {
                    hasExplicitMixedFuelEntry = true
                }
                val identity = resolveFuelIdentity(rawTrimmed)
                if (identity != null) {
                    distinctCanonicalFuels.putIfAbsent(identity.canonicalKey, identity)
                    val normalizedExact = ChartsAdvancedAnalytics.normalizeFuelName(rawTrimmed)
                    distinctExactFuelNames.putIfAbsent(
                        ChartsAdvancedAnalytics.fuelKey(normalizedExact),
                        normalizedExact
                    )
                }
            }
        }

        val isMixedFuel = hasExplicitMixedFuelEntry || distinctCanonicalFuels.size > 1
        val activeFuelIdentity = if (!isMixedFuel && distinctCanonicalFuels.size == 1) {
            distinctCanonicalFuels.values.first()
        } else {
            null
        }

        val resolvedFuelName = when {
            isMixedFuel -> measurement.activeFuelType
                ?: "Misto (${distinctCanonicalFuels.values.joinToString(" + ") { it.displayName }})"
            distinctExactFuelNames.size == 1 -> distinctExactFuelNames.values.first()
            activeFuelIdentity != null -> activeFuelIdentity.category.displayName
            else -> null
        }

        val visualTheme = if (isMixedFuel || resolvedFuelName == null) {
            OpeningFuelVisualTheme.NEUTRAL
        } else {
            resolveVisualTheme(resolvedFuelName)
        }

        val startDateMs = active.referenceFullTank.timestamp.takeIf { it > 0L }
        val startOdometerKm = active.referenceFullTank.odometer.takeIf { it.isFinite() && it >= 0.0 }
        val accumulatedLiters = active.accumulatedPartialLiters.takeIf { it.isFinite() && it >= 0.0 }

        val estimateOutcome = computeEstimateState(
            totalEntriesCount = fuelEntries.size,
            completedCycles = analysis.completedCycles,
            activeFuelName = resolvedFuelName,
            activeFuelIdentity = activeFuelIdentity,
            isMixedFuel = isMixedFuel,
            accumulatedLiters = accumulatedLiters,
            currentOdometerKm = validVehicleOdometer,
            startOdometerKm = startOdometerKm
        )

        val consumptionEvaluation = computeConsumptionEvaluation(
            fuelEntries = fuelEntries,
            activeFuelName = resolvedFuelName,
            isMixedFuel = isMixedFuel
        )

        val efficiencyGaugeState = computeEfficiencyGaugeState(
            activeCycle = active,
            pureMatchingCycles = estimateOutcome.pureMatchingCycles,
            activeFuelName = resolvedFuelName,
            isMixedFuel = isMixedFuel,
            currentOdometerKm = validVehicleOdometer
        )

        return SmartOpeningTelemetry(
            vehicleDisplayName = vehicleName,
            cycleStatus = OpeningCycleStatus.ACTIVE,
            isMeasurementActive = true,
            statusLabel = SmartOpeningTelemetry.STATUS_MEASURING,
            activeFuelType = resolvedFuelName,
            visualTheme = visualTheme,
            isMixedFuelCycle = isMixedFuel,
            cycleStartDateMs = startDateMs,
            cycleStartOdometerKm = startOdometerKm,
            accumulatedLiters = accumulatedLiters,
            partialFillsCount = active.partialEntries.size,
            currentOdometerKm = validVehicleOdometer,
            estimateState = estimateOutcome.state,
            consumptionEvaluation = consumptionEvaluation,
            efficiencyGaugeState = efficiencyGaugeState,
            diagnostic = estimateOutcome.diagnostic
        )
    }

    internal fun resolveSpeedometerScaleMaxKmL(observedMaxKmL: Double?): Double {
        val safeMax = observedMaxKmL?.takeIf { it.isFinite() && it > 0.0 } ?: return 20.0
        val padded = safeMax * 1.18
        val stepped = kotlin.math.ceil(padded / 5.0) * 5.0
        return stepped.coerceAtLeast(20.0)
    }

    private fun computeEfficiencyGaugeState(
        activeCycle: ActiveFuelCycleProgress,
        pureMatchingCycles: List<FuelConsumptionCycle>,
        activeFuelName: String?,
        isMixedFuel: Boolean,
        currentOdometerKm: Double?
    ): OpeningEfficiencyGaugeState {
        if (isMixedFuel) {
            return OpeningEfficiencyGaugeState.InsufficientData(
                fuelName = activeFuelName,
                detail = "Ciclo atual com mistura de combustíveis distintos. A medição em km/L exige ciclo exclusivo de um combustível."
            )
        }
        if (activeFuelName.isNullOrBlank()) {
            return OpeningEfficiencyGaugeState.InsufficientData()
        }
        if (pureMatchingCycles.isEmpty()) {
            return OpeningEfficiencyGaugeState.InsufficientData(
                fuelName = activeFuelName,
                detail = "Ainda não há ciclo completo exclusivo de $activeFuelName entre dois tanques cheios."
            )
        }

        val latestCycle = pureMatchingCycles.last()
        val maxObservedKmL = pureMatchingCycles.maxOfOrNull { it.kmPerLiter } ?: latestCycle.kmPerLiter
        val scaleMaxKmL = resolveSpeedometerScaleMaxKmL(maxObservedKmL)

        // Quando o tanque cheio recém-registrado fechou o último ciclo válido e ainda não há
        // parciais nem deslocamento registrado no novo ciclo aberto, exibe a medição válida do ciclo recém-concluído.
        val closedByCurrentReference = latestCycle.endEntry.id == activeCycle.referenceFullTank.id &&
            latestCycle.endEntry.odometer == activeCycle.referenceFullTank.odometer
        val hasOpenCycleProgress = activeCycle.partialEntries.isNotEmpty() ||
            (currentOdometerKm != null && currentOdometerKm > activeCycle.referenceFullTank.odometer)

        return if (closedByCurrentReference && !hasOpenCycleProgress) {
            OpeningEfficiencyGaugeState.ValidMeasurement(
                kmPerLiter = latestCycle.kmPerLiter,
                fuelName = activeFuelName,
                cycleNumber = latestCycle.cycleNumber,
                distanceKm = latestCycle.distanceKm,
                totalLiters = latestCycle.totalLiters,
                scaleMaxKmL = scaleMaxKmL
            )
        } else {
            OpeningEfficiencyGaugeState.OngoingMeasurement(
                lastCycleKmPerLiter = latestCycle.kmPerLiter,
                fuelName = activeFuelName,
                referenceCycleNumber = latestCycle.cycleNumber,
                referenceDistanceKm = latestCycle.distanceKm,
                referenceTotalLiters = latestCycle.totalLiters,
                activeFuelName = activeFuelName,
                scaleMaxKmL = scaleMaxKmL
            )
        }
    }

    private fun computeConsumptionEvaluation(
        fuelEntries: List<FuelEntryEntity>,
        activeFuelName: String?,
        isMixedFuel: Boolean
    ): SmartOpeningConsumptionEvaluation {
        if (isMixedFuel) {
            return SmartOpeningConsumptionEvaluation.Unavailable(
                message = SmartOpeningTelemetry.MSG_CONSUMPTION_EVAL_UNAVAILABLE,
                detail = "Ciclo atual com mistura de combustíveis. A avaliação de consumo exige ciclos puros de um único combustível."
            )
        }
        if (activeFuelName.isNullOrBlank()) {
            return SmartOpeningConsumptionEvaluation.Unavailable(
                message = SmartOpeningTelemetry.MSG_CONSUMPTION_EVAL_UNAVAILABLE,
                detail = "Combustível do ciclo ativo não identificado."
            )
        }

        val evaluation = VehicleEfficiencyIndexEngine.evaluateSingleFuel(
            fuelEntries = fuelEntries,
            fuelName = activeFuelName
        )

        if (!evaluation.isSampleReliable ||
            evaluation.classification == EfficiencyClassification.INSUFFICIENT_DATA ||
            evaluation.historicalAvgKmPerLiter == null ||
            evaluation.recentAvgKmPerLiter == null
        ) {
            return SmartOpeningConsumptionEvaluation.Unavailable(
                message = SmartOpeningTelemetry.MSG_CONSUMPTION_EVAL_UNAVAILABLE,
                detail = "${evaluation.fuelName}: ${evaluation.validCyclesCount}/${evaluation.minimumCyclesRequired} ciclos completos exclusivos."
            )
        }

        return SmartOpeningConsumptionEvaluation.Available(
            fuelName = evaluation.fuelName,
            classification = evaluation.classification,
            historicalAvgKmPerLiter = evaluation.historicalAvgKmPerLiter,
            recentAvgKmPerLiter = evaluation.recentAvgKmPerLiter,
            evolutionDeltaPercent = evaluation.evolutionDeltaPercent,
            validCyclesCount = evaluation.validCyclesCount,
            trendLabel = evaluation.trendLabel,
            trendSummary = evaluation.trendSummary,
            explanation = evaluation.explanation
        )
    }

    fun resolveVisualTheme(fuelType: String?): OpeningFuelVisualTheme {
        val normalized = fuelType?.trim()?.lowercase(localeBr).orEmpty()
        if (normalized.isEmpty()) return OpeningFuelVisualTheme.NEUTRAL
        return when {
            normalized.contains("misto") -> OpeningFuelVisualTheme.NEUTRAL
            normalized.contains("etanol") ||
                normalized.contains("álcool") ||
                normalized.contains("alcool") -> OpeningFuelVisualTheme.ETANOL
            normalized.contains("gasolina") -> OpeningFuelVisualTheme.GASOLINA
            normalized.contains("diesel") -> OpeningFuelVisualTheme.DIESEL
            normalized.contains("gnv") ||
                normalized.contains("gás natural") ||
                normalized.contains("gas natural") -> OpeningFuelVisualTheme.GNV
            else -> OpeningFuelVisualTheme.NEUTRAL
        }
    }

    private data class EstimateOutcome(
        val state: OpeningEstimateState,
        val diagnostic: OpeningEstimateDiagnostic,
        val pureMatchingCycles: List<FuelConsumptionCycle> = emptyList()
    )

    private fun computeEstimateState(
        totalEntriesCount: Int,
        completedCycles: List<FuelConsumptionCycle>,
        activeFuelName: String?,
        activeFuelIdentity: ResolvedFuelIdentity?,
        isMixedFuel: Boolean,
        accumulatedLiters: Double?,
        currentOdometerKm: Double?,
        startOdometerKm: Double?
    ): EstimateOutcome {
        val totalCyclesFound = completedCycles.size + 1 // ciclos históricos completos + ciclo ativo atual
        val historicalCycleFuels = mutableListOf<String>()
        val pureMatchingCycles = mutableListOf<FuelConsumptionCycle>()
        val discardedCycles = mutableListOf<DiscardedCycleDiagnostic>()

        completedCycles.forEach { cycle ->
            val cycleEntries = listOf(cycle.startEntry) + cycle.partialEntries + listOf(cycle.endEntry)
            val involvedIdentities = linkedMapOf<String, ResolvedFuelIdentity>()
            val rawFuelLabels = linkedSetOf<String>()
            var hasExplicitMixedOrUnknown = false

            cycleEntries.forEach { entry ->
                val raw = entry.fuelType.trim()
                if (raw.isNotEmpty()) rawFuelLabels.add(raw)
                val identity = resolveFuelIdentity(raw)
                if (identity == null) {
                    hasExplicitMixedOrUnknown = true
                } else {
                    involvedIdentities.putIfAbsent(identity.canonicalKey, identity)
                }
            }

            val cycleFuelSummary = when {
                rawFuelLabels.isEmpty() -> "Não informado"
                involvedIdentities.size == 1 && !hasExplicitMixedOrUnknown ->
                    involvedIdentities.values.first().displayName
                else -> "Misto (${rawFuelLabels.joinToString(" + ")})"
            }
            historicalCycleFuels.add(cycleFuelSummary)

            val discardReason = when {
                !cycle.startEntry.isFullTank || !cycle.endEntry.isFullTank ->
                    "INCOMPLETE_CYCLE_NOT_CLOSED_BY_FULL_TANK"
                !cycle.distanceKm.isFinite() || cycle.distanceKm <= 0.0 ->
                    "INVALID_CYCLE_DISTANCE"
                !cycle.totalLiters.isFinite() || cycle.totalLiters <= 0.0 ->
                    "INVALID_CYCLE_LITERS"
                !cycle.kmPerLiter.isFinite() || cycle.kmPerLiter <= 0.0 ->
                    "INVALID_CYCLE_CONSUMPTION"
                hasExplicitMixedOrUnknown || involvedIdentities.size != 1 ->
                    "MIXED_OR_UNKNOWN_FUEL_IN_CYCLE"
                activeFuelIdentity == null ->
                    "ACTIVE_CYCLE_FUEL_UNAVAILABLE"
                involvedIdentities.keys.first() != activeFuelIdentity.canonicalKey ->
                    "DIFFERENT_FUEL_TYPE"
                else -> null
            }

            if (discardReason != null) {
                discardedCycles.add(
                    DiscardedCycleDiagnostic(
                        cycleNumber = cycle.cycleNumber,
                        fuelsInvolved = rawFuelLabels.toList(),
                        reason = discardReason
                    )
                )
            } else {
                pureMatchingCycles.add(cycle)
            }
        }

        val totalDistanceKm = pureMatchingCycles.sumOf { it.distanceKm }
        val totalLiters = pureMatchingCycles.sumOf { it.totalLiters }
        val historicalAvgKmPerLiter = if (pureMatchingCycles.isNotEmpty() && totalLiters > 0.0) {
            (totalDistanceKm / totalLiters).takeIf { it.isFinite() && it > 0.0 }
        } else {
            null
        }

        fun buildDiagnostic(failureReason: String?): OpeningEstimateDiagnostic = OpeningEstimateDiagnostic(
            totalEntriesFound = totalEntriesCount,
            totalCyclesFound = totalCyclesFound,
            completedCyclesCount = completedCycles.size,
            validMatchingCyclesCount = pureMatchingCycles.size,
            discardedCyclesCount = discardedCycles.size,
            discardedCycles = discardedCycles,
            activeCycleFuel = activeFuelName,
            activeCycleFuelCategory = activeFuelIdentity?.category,
            historicalCycleFuels = historicalCycleFuels,
            historicalAvgKmPerLiter = historicalAvgKmPerLiter,
            accumulatedLiters = accumulatedLiters,
            usedOdometerKm = currentOdometerKm,
            failureReason = failureReason
        )

        if (isMixedFuel) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_MIXED_FUEL,
                    detail = "A projeção é suspensa quando há mistura de combustíveis distintos no mesmo ciclo para não distorcer a média.",
                    reason = OpeningEstimateUnavailableReason.MIXED_FUEL_CURRENT_CYCLE
                ),
                diagnostic = buildDiagnostic("ACTIVE_CYCLE_MIXED_FUEL"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        if (activeFuelIdentity == null || activeFuelName.isNullOrBlank()) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE,
                    detail = "Combustível do ciclo atual não identificado.",
                    reason = OpeningEstimateUnavailableReason.WAITING_CURRENT_CYCLE_DATA
                ),
                diagnostic = buildDiagnostic("ACTIVE_FUEL_NOT_IDENTIFIED"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        if (currentOdometerKm == null || !currentOdometerKm.isFinite() || currentOdometerKm <= 0.0 ||
            (startOdometerKm != null && currentOdometerKm < startOdometerKm)
        ) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE,
                    detail = "Odômetro atual ausente ou inferior ao início do ciclo. Verifique a quilometragem no Cockpit.",
                    reason = OpeningEstimateUnavailableReason.WAITING_CURRENT_CYCLE_DATA
                ),
                diagnostic = buildDiagnostic("INVALID_OR_MISSING_CURRENT_ODOMETER"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        if (pureMatchingCycles.size < MIN_PURE_CYCLES_REQUIRED) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
                    detail = "Nenhum ciclo histórico completo e válido encontrado para $activeFuelName.",
                    reason = OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY
                ),
                diagnostic = buildDiagnostic("INSUFFICIENT_MATCHING_HISTORICAL_CYCLES"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        if (historicalAvgKmPerLiter == null) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
                    detail = "Histórico de consumo inválido para $activeFuelName.",
                    reason = OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY
                ),
                diagnostic = buildDiagnostic("INVALID_HISTORICAL_AVERAGE"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        if (accumulatedLiters == null || !accumulatedLiters.isFinite() || accumulatedLiters <= 0.0) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_WAITING_CURRENT_CYCLE,
                    detail = "Ciclo em andamento aguardando abastecimentos parciais para acumular litros.",
                    reason = OpeningEstimateUnavailableReason.WAITING_CURRENT_CYCLE_DATA
                ),
                diagnostic = buildDiagnostic("NO_ACCUMULATED_LITERS_IN_CURRENT_CYCLE"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        val estimatedRemainingDistanceKm = accumulatedLiters * historicalAvgKmPerLiter
        val estimatedFinalOdometerKm = currentOdometerKm + estimatedRemainingDistanceKm
        if (!estimatedRemainingDistanceKm.isFinite() ||
            !estimatedFinalOdometerKm.isFinite() ||
            estimatedRemainingDistanceKm <= 0.0 ||
            estimatedFinalOdometerKm < currentOdometerKm
        ) {
            return EstimateOutcome(
                state = OpeningEstimateState.Unavailable(
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
                    detail = "Não foi possível projetar a quilometragem final com os valores atuais.",
                    reason = OpeningEstimateUnavailableReason.INSUFFICIENT_HISTORY
                ),
                diagnostic = buildDiagnostic("NON_FINITE_PROJECTION_RESULT"),
                pureMatchingCycles = pureMatchingCycles
            )
        }

        return EstimateOutcome(
            state = OpeningEstimateState.Available(
                historicalAvgKmPerLiter = historicalAvgKmPerLiter,
                pureCyclesCount = pureMatchingCycles.size,
                accumulatedLiters = accumulatedLiters,
                currentOdometerKm = currentOdometerKm,
                estimatedRemainingDistanceKm = estimatedRemainingDistanceKm,
                estimatedFinalOdometerKm = estimatedFinalOdometerKm
            ),
            diagnostic = buildDiagnostic(failureReason = null),
            pureMatchingCycles = pureMatchingCycles
        )
    }
}
