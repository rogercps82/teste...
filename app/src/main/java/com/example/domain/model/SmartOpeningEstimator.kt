package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import java.util.Locale

enum class OpeningFuelVisualTheme {
    ETANOL,
    GASOLINA,
    DIESEL,
    GNV,
    NEUTRAL
}

enum class OpeningCycleStatus {
    ACTIVE,
    NO_ACTIVE_CYCLE,
    EMPTY_HISTORY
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
        val detail: String? = null
    ) : OpeningEstimateState()
}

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
        message = MSG_ESTIMATE_UNAVAILABLE_NO_ACTIVE_CYCLE
    ),
    val consumptionEvaluation: SmartOpeningConsumptionEvaluation = SmartOpeningConsumptionEvaluation.Unavailable(),
    val disclaimer: String = DISCLAIMER_TEXT
) {
    companion object {
        const val STATUS_MEASURING = "STATUS: EM MEDIÇÃO"
        const val STATUS_NO_ACTIVE_MEASUREMENT = "STATUS: SEM MEDIÇÃO ATIVA"
        const val MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY =
            "Estimativa indisponível — aguardando histórico suficiente"
        const val MSG_ESTIMATE_UNAVAILABLE_NO_ACTIVE_CYCLE =
            "Estimativa indisponível — nenhum ciclo de medição ativo no momento."
        const val MSG_ESTIMATE_UNAVAILABLE_EMPTY_HISTORY =
            "Estimativa indisponível — nenhum abastecimento registrado ainda."
        const val MSG_ESTIMATE_UNAVAILABLE_WAITING_LITERS =
            "Estimativa indisponível — aguardando registro de litros acumulados no ciclo atual."
        const val MSG_ESTIMATE_UNAVAILABLE_MIXED_FUEL =
            "Estimativa indisponível — ciclo atual possui mistura de combustíveis."
        const val MSG_ESTIMATE_UNAVAILABLE_INVALID_ODOMETER =
            "Estimativa indisponível — odômetro atual inválido ou inconsistente."
        const val MSG_ESTIMATE_UNAVAILABLE_INVALID_HISTORY =
            "Estimativa indisponível — histórico de consumo inválido."
        const val MSG_CONSUMPTION_EVAL_UNAVAILABLE =
            "AVALIAÇÃO INDISPONÍVEL — AGUARDANDO CICLOS COMPLETOS."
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
 * - Reaproveita FuelCalculationUtils e ChartsAdvancedAnalytics sem recriar lógica paralela de ciclo.
 * - Quando não há ciclo ativo, mantém estado neutro sem fallback para o último abastecimento.
 * - Para previsão de quilometragem final, considera exclusivamente ciclos fechados, válidos e
 *   homogêneos (não mistos) do mesmo combustível do ciclo ativo, exigindo o mesmo mínimo histórico
 *   já adotado pelo AUTOVEX (AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC = 3).
 */
object SmartOpeningEstimator {

    const val MIN_PURE_CYCLES_REQUIRED = AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC

    private val localeBr = Locale.forLanguageTag("pt-BR")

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
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_EMPTY_HISTORY,
                    detail = "Registre um abastecimento marcando Tanque Cheio no Cockpit para iniciar a medição automática."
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
                    message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_NO_ACTIVE_CYCLE,
                    detail = "Nenhum ciclo em medição ativa. Registre um abastecimento com Tanque Cheio para iniciar."
                )
            )
        }

        val activeCycleEntries = listOf(active.referenceFullTank) + active.partialEntries
        val distinctFuelsByKey = linkedMapOf<String, String>()
        activeCycleEntries.forEach { entry ->
            val rawTrimmed = entry.fuelType.trim()
            if (rawTrimmed.isNotEmpty()) {
                val normalized = ChartsAdvancedAnalytics.normalizeFuelName(rawTrimmed)
                val key = ChartsAdvancedAnalytics.fuelKey(normalized)
                distinctFuelsByKey.putIfAbsent(key, normalized)
            }
        }

        val isMixedFuel = distinctFuelsByKey.size > 1
        val resolvedFuelName = when {
            distinctFuelsByKey.isEmpty() -> null
            isMixedFuel -> measurement.activeFuelType
                ?: "Misto (${distinctFuelsByKey.values.joinToString(" + ")})"
            else -> distinctFuelsByKey.values.first()
        }
        val activeFuelKey = if (!isMixedFuel && distinctFuelsByKey.size == 1) {
            distinctFuelsByKey.keys.first()
        } else {
            null
        }

        val visualTheme = if (isMixedFuel || resolvedFuelName == null) {
            OpeningFuelVisualTheme.NEUTRAL
        } else {
            resolveVisualTheme(resolvedFuelName)
        }

        val startDateMs = active.referenceFullTank.timestamp.takeIf { it > 0L }
        val startOdometerKm = active.referenceFullTank.odometer.takeIf { it.isFinite() && it >= 0.0 }
        val accumulatedLiters = active.accumulatedPartialLiters.takeIf { it.isFinite() && it >= 0.0 }

        val estimateState = computeEstimateState(
            completedCycles = analysis.completedCycles,
            activeFuelName = resolvedFuelName,
            activeFuelKey = activeFuelKey,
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
            estimateState = estimateState,
            consumptionEvaluation = consumptionEvaluation
        )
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

    private fun computeEstimateState(
        completedCycles: List<FuelConsumptionCycle>,
        activeFuelName: String?,
        activeFuelKey: String?,
        isMixedFuel: Boolean,
        accumulatedLiters: Double?,
        currentOdometerKm: Double?,
        startOdometerKm: Double?
    ): OpeningEstimateState {
        if (isMixedFuel) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_MIXED_FUEL,
                detail = "A projeção é suspensa quando há mais de um combustível no mesmo ciclo para não distorcer a média."
            )
        }

        if (activeFuelKey == null || activeFuelName.isNullOrBlank()) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
                detail = "Combustível do ciclo atual não identificado."
            )
        }

        if (currentOdometerKm == null || currentOdometerKm <= 0.0 ||
            (startOdometerKm != null && currentOdometerKm < startOdometerKm)
        ) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INVALID_ODOMETER,
                detail = "Verifique a quilometragem atual do veículo no Cockpit ou Perfil."
            )
        }

        // Seleciona exclusivamente ciclos fechados, válidos e homogêneos do mesmo combustível
        val pureMatchingCycles = completedCycles.filter { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            !attr.isMixedFuel &&
                attr.fuelKey == activeFuelKey &&
                cycle.distanceKm.isFinite() &&
                cycle.distanceKm > 0.0 &&
                cycle.totalLiters.isFinite() &&
                cycle.totalLiters > 0.0 &&
                cycle.kmPerLiter.isFinite() &&
                cycle.kmPerLiter > 0.0
        }

        if (pureMatchingCycles.size < MIN_PURE_CYCLES_REQUIRED) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INSUFFICIENT_HISTORY,
                detail = "Histórico atual de $activeFuelName: ${pureMatchingCycles.size}/$MIN_PURE_CYCLES_REQUIRED ciclos completos exclusivos."
            )
        }

        val totalDistanceKm = pureMatchingCycles.sumOf { it.distanceKm }
        val totalLiters = pureMatchingCycles.sumOf { it.totalLiters }
        val historicalAvgKmPerLiter = if (totalLiters > 0.0) totalDistanceKm / totalLiters else Double.NaN
        if (!historicalAvgKmPerLiter.isFinite() || historicalAvgKmPerLiter <= 0.0) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INVALID_HISTORY
            )
        }

        if (accumulatedLiters == null || !accumulatedLiters.isFinite() || accumulatedLiters <= 0.0) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_WAITING_LITERS,
                detail = "Ciclo aberto aguardando abastecimentos parciais para projetar a quilometragem final."
            )
        }

        val estimatedRemainingDistanceKm = accumulatedLiters * historicalAvgKmPerLiter
        val estimatedFinalOdometerKm = currentOdometerKm + estimatedRemainingDistanceKm
        if (!estimatedRemainingDistanceKm.isFinite() ||
            !estimatedFinalOdometerKm.isFinite() ||
            estimatedRemainingDistanceKm <= 0.0 ||
            estimatedFinalOdometerKm < currentOdometerKm
        ) {
            return OpeningEstimateState.Unavailable(
                message = SmartOpeningTelemetry.MSG_ESTIMATE_UNAVAILABLE_INVALID_HISTORY
            )
        }

        return OpeningEstimateState.Available(
            historicalAvgKmPerLiter = historicalAvgKmPerLiter,
            pureCyclesCount = pureMatchingCycles.size,
            accumulatedLiters = accumulatedLiters,
            currentOdometerKm = currentOdometerKm,
            estimatedRemainingDistanceKm = estimatedRemainingDistanceKm,
            estimatedFinalOdometerKm = estimatedFinalOdometerKm
        )
    }
}
