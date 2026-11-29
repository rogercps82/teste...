package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow

enum class SimulationCalibrationStatus(val label: String) {
    AGUARDANDO("Aguardando calibração"),
    PARCIALMENTE_CALIBRADA("Parcialmente calibrada"),
    CALIBRADA("Calibrada")
}

enum class CalibrationConfidenceStatus(val label: String) {
    INICIAL("INICIAL"),
    EM_APRENDIZADO("EM APRENDIZADO"),
    CALIBRACAO_CONSOLIDADA("CALIBRAÇÃO CONSOLIDADA")
}

enum class CalibrationAssociationMode {
    NONE,
    AUTOMATIC,
    MANUAL
}

data class CalibrationRevisionRecord(
    val timestampMs: Long,
    val action: String,
    val previousRefuelId: Long?,
    val newRefuelId: Long?,
    val justification: String
)

data class BarAutonomySimulationRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestampMs: Long,
    val fuelName: String,
    val fuelKey: String,
    val selectedBars: Int,
    val tankCapacityLiters: Double,
    val initialEstimatedLiters: Double,
    val avgConsumptionKmPerLiter: Double?,
    val estimatedAutonomyKm: Double?,
    val status: SimulationCalibrationStatus = SimulationCalibrationStatus.AGUARDANDO,
    val associatedRefuelId: Long? = null,
    val associatedRefuelTimestampMs: Long? = null,
    val associatedRefuelLiters: Double? = null,
    val observedLiters: Double? = null,
    val associationMode: CalibrationAssociationMode = CalibrationAssociationMode.NONE,
    val associationJustification: String? = null,
    val blockAutoAssociation: Boolean = false,
    val revisionHistory: List<CalibrationRevisionRecord> = emptyList()
)

data class EnrichedBarSimulationItem(
    val record: BarAutonomySimulationRecord,
    val effectiveStatus: SimulationCalibrationStatus,
    val observedLiters: Double?,
    val deltaFromInitialLiters: Double?,
    val evolutionFromPreviousLiters: Double?,
    val levelCalibratedLiters: Double?,
    val levelObservationsCount: Int,
    val associatedRefuelSummary: String?
)

data class BarLevelCalibration(
    val barLevel: Int,
    val initialEstimatedLiters: Double,
    val learnedLiters: Double?,
    val deltaFromInitialLiters: Double?,
    val validObservationsCount: Int,
    val outlierCount: Int,
    val spreadLiters: Double?,
    val isConsolidated: Boolean
)

data class FuelCalibrationSummary(
    val fuelName: String,
    val fuelKey: String,
    val tankCapacityLiters: Double,
    val confidenceStatus: CalibrationConfidenceStatus,
    val totalValidObservations: Int,
    val calibratedLevelsCount: Int,
    val levels: List<BarLevelCalibration>,
    val statusExplanation: String
)

data class RefuelAssociationCandidate(
    val fuelEntry: FuelEntryEntity,
    val observedRemainingLiters: Double,
    val deltaFromInitialLiters: Double,
    val elapsedHours: Double,
    val isEligibleForManual: Boolean,
    val warningNote: String? = null
)

data class BarAutonomyCalculationResult(
    val selectedBars: Int,
    val totalBars: Int = BarAutonomyCalibrationEngine.TOTAL_BARS,
    val fuelName: String,
    val fuelKey: String,
    val tankCapacityLiters: Double,
    val isTankCapacityValid: Boolean,
    val initialEstimatedLiters: Double,
    val learnedEstimatedLiters: Double?,
    val activeEstimatedLiters: Double,
    val isUsingCalibratedVolume: Boolean,
    val levelObservationsCount: Int,
    val historicalAvgKmPerLiter: Double?,
    val validCyclesCount: Int,
    val isAverageAvailable: Boolean,
    val estimatedAutonomyKm: Double?,
    val isReserveAlert: Boolean,
    val availableFuels: List<String>
)

data class AutoAssociationResult(
    val updatedRecords: List<BarAutonomySimulationRecord>,
    val newlyAssociatedIds: Set<String>
)

enum class CalibrationWizardStep(val stepNumber: Int, val shortTitle: String) {
    STEP_1_SELECT_AND_SAVE(1, "Salvar barras"),
    STEP_2_REFUEL_FULL_TANK(2, "Tanque Cheio"),
    STEP_3_CONSOLIDATE_LEVELS(3, "Consolidar"),
    STEP_4_FULLY_CALIBRATED(4, "Calibrado")
}

data class BarCalibrationGuidance(
    val fuelName: String = FuelTypeCatalog.GASOLINA_COMUM,
    val activeStep: CalibrationWizardStep = CalibrationWizardStep.STEP_1_SELECT_AND_SAVE,
    val completedFullTankObservations: Int = 0,
    val requiredTotalObservations: Int = BarAutonomyCalibrationEngine.MIN_TOTAL_OBS_CONSOLIDATED,
    val remainingObservationsForConsolidation: Int = BarAutonomyCalibrationEngine.MIN_TOTAL_OBS_CONSOLIDATED,
    val calibratedLevelsCount: Int = 0,
    val requiredDistinctLevels: Int = BarAutonomyCalibrationEngine.MIN_LEVELS_CONSOLIDATED,
    val remainingDistinctLevelsForConsolidation: Int = BarAutonomyCalibrationEngine.MIN_LEVELS_CONSOLIDATED,
    val minimumRemainingFullTankEntries: Int = BarAutonomyCalibrationEngine.MIN_TOTAL_OBS_CONSOLIDATED,
    val pendingSimulationsCount: Int = 0,
    val latestPendingSimulationId: String? = null,
    val hasAmbiguousPendingSimulations: Boolean = false,
    val suggestedNextBarLevel: Int = 4,
    val selectedBarLevel: Int = 4,
    val selectedLevelObservations: Int = 0,
    val selectedLevelRemainingToConsolidate: Int = BarAutonomyCalibrationEngine.MIN_OBSERVATIONS_LEVEL_CONSOLIDATED,
    val overallProgressFraction: Float = 0f,
    val isFullyCalibrated: Boolean = false
)

/**
 * Motor determinístico do Simulador de Autonomia por 9 Barras (Renault Sandero)
 * e aprendizado progressivo por abastecimentos reais completos.
 *
 * Princípios invioláveis:
 * - Somente leitura sobre abastecimentos reais e cadastro de veículo; nunca grava no Room/ADX/VexFin.
 * - Separação estrita por combustível (nunca mistura médias nem calibrações de Gasolina e Etanol).
 * - Nunca fabrica médias de consumo ou pontos de calibração para níveis sem evidência real.
 * - Proteção total contra divisão por zero, NaN, infinito e valores físicos inválidos.
 */
object BarAutonomyCalibrationEngine {

    const val TOTAL_BARS = 9
    const val RESERVE_MAX_BARS = 2
    const val AUTO_ASSOCIATION_MAX_WINDOW_MS = 6L * 60L * 60L * 1000L // 6 horas
    const val MANUAL_ASSOCIATION_MAX_WINDOW_MS = 14L * 24L * 60L * 60L * 1000L // 14 dias
    const val SAME_MINUTE_CLOCK_TOLERANCE_MS = 60_000L // tolerância de arredondamento do seletor de hora (segundos = 00)
    const val MIN_OBSERVATIONS_LEVEL_CONSOLIDATED = 3
    const val MIN_LEVELS_CONSOLIDATED = 3
    const val MIN_TOTAL_OBS_CONSOLIDATED = 6
    const val MAX_STORED_SIMULATIONS = 120

    fun isReserveAlertLevel(bars: Int): Boolean {
        val clamped = bars.coerceIn(0, TOTAL_BARS)
        return clamped in 1..RESERVE_MAX_BARS
    }

    fun calculateInitialVolumeLiters(
        selectedBars: Int,
        tankCapacityLiters: Double
    ): Double {
        if (!tankCapacityLiters.isFinite() || tankCapacityLiters <= 0.0) return 0.0
        val clamped = selectedBars.coerceIn(0, TOTAL_BARS)
        if (clamped == 0) return 0.0
        return (tankCapacityLiters * (clamped.toDouble() / TOTAL_BARS.toDouble()))
            .coerceIn(0.0, tankCapacityLiters)
    }

    fun calculateAutonomyKm(
        estimatedLiters: Double,
        avgConsumptionKmPerLiter: Double?
    ): Double? {
        if (!estimatedLiters.isFinite() || estimatedLiters < 0.0) return null
        if (estimatedLiters == 0.0) return 0.0
        if (avgConsumptionKmPerLiter == null ||
            !avgConsumptionKmPerLiter.isFinite() ||
            avgConsumptionKmPerLiter <= 0.0
        ) {
            return null
        }
        val km = estimatedLiters * avgConsumptionKmPerLiter
        return km.takeIf { it.isFinite() && it >= 0.0 }
    }

    /**
     * Resolve os combustíveis disponíveis para seleção (sempre oferecendo Gasolina Comum e Etanol,
     * mais eventuais outros combustíveis presentes no histórico real ou simulações salvas).
     */
    fun resolveAvailableFuels(
        fuelEntries: List<FuelEntryEntity>,
        savedRecords: List<BarAutonomySimulationRecord>
    ): List<String> {
        val byKey = linkedMapOf<String, String>()
        listOf(
            FuelTypeCatalog.GASOLINA_COMUM,
            FuelTypeCatalog.ETANOL
        ).forEach { preset ->
            byKey[ChartsAdvancedAnalytics.fuelKey(preset)] = preset
        }
        fuelEntries
            .filter { it.deletedAt == null }
            .forEach { entry ->
                val normalized = ChartsAdvancedAnalytics.normalizeFuelName(entry.fuelType)
                if (normalized.isNotBlank()) {
                    byKey.putIfAbsent(ChartsAdvancedAnalytics.fuelKey(normalized), normalized)
                }
            }
        savedRecords.forEach { rec ->
            val normalized = ChartsAdvancedAnalytics.normalizeFuelName(rec.fuelName)
            if (normalized.isNotBlank()) {
                byKey.putIfAbsent(ChartsAdvancedAnalytics.fuelKey(normalized), normalized)
            }
        }
        return byKey.values.toList()
    }

    fun evaluateCurrentSimulation(
        selectedBars: Int,
        selectedFuelName: String,
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        savedRecords: List<BarAutonomySimulationRecord>
    ): Pair<BarAutonomyCalculationResult, FuelCalibrationSummary> {
        val activeEntries = fuelEntries.filter { it.deletedAt == null }
        val normalizedFuel = ChartsAdvancedAnalytics.normalizeFuelName(selectedFuelName)
            .ifBlank { FuelTypeCatalog.GASOLINA_COMUM }
        val fuelKey = ChartsAdvancedAnalytics.fuelKey(normalizedFuel)
        val clampedBars = selectedBars.coerceIn(0, TOTAL_BARS)

        val tankCapacity = vehicle?.tankCapacityLiters?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val isTankValid = tankCapacity > 0.0

        val baselines = FuelSmartSimulatorEngine.extractFuelBaselines(activeEntries)
        val baseline = baselines.firstOrNull { it.fuelKey == fuelKey }
        val historicalAvg = baseline?.historicalAvgKmPerLiter
            ?.takeIf { it.isFinite() && it > 0.0 }
        val validCyclesCount = baseline?.validCyclesCount ?: 0

        val calibrationSummary = buildFuelCalibrationSummary(
            fuelName = normalizedFuel,
            fuelKey = fuelKey,
            tankCapacityLiters = tankCapacity,
            savedRecords = savedRecords
        )

        val initialLiters = calculateInitialVolumeLiters(clampedBars, tankCapacity)
        val levelCal = if (clampedBars in 1..TOTAL_BARS) {
            calibrationSummary.levels.firstOrNull { it.barLevel == clampedBars }
        } else {
            null
        }
        val learnedLiters = if (isTankValid && levelCal != null && levelCal.validObservationsCount > 0) {
            levelCal.learnedLiters
        } else {
            null
        }
        val activeLiters = when {
            !isTankValid -> 0.0
            clampedBars == 0 -> 0.0
            learnedLiters != null -> learnedLiters
            else -> initialLiters
        }

        val estimatedAutonomyKm = when {
            !isTankValid -> null
            clampedBars == 0 -> 0.0
            else -> calculateAutonomyKm(activeLiters, historicalAvg)
        }

        val availableFuels = resolveAvailableFuels(activeEntries, savedRecords)

        val calculation = BarAutonomyCalculationResult(
            selectedBars = clampedBars,
            fuelName = normalizedFuel,
            fuelKey = fuelKey,
            tankCapacityLiters = tankCapacity,
            isTankCapacityValid = isTankValid,
            initialEstimatedLiters = initialLiters,
            learnedEstimatedLiters = learnedLiters,
            activeEstimatedLiters = activeLiters,
            isUsingCalibratedVolume = learnedLiters != null,
            levelObservationsCount = levelCal?.validObservationsCount ?: 0,
            historicalAvgKmPerLiter = historicalAvg,
            validCyclesCount = validCyclesCount,
            isAverageAvailable = historicalAvg != null,
            estimatedAutonomyKm = estimatedAutonomyKm,
            isReserveAlert = isReserveAlertLevel(clampedBars),
            availableFuels = availableFuels
        )

        return calculation to calibrationSummary
    }

    /**
     * Cria um novo registro de simulação salvo a partir do estado atual calculado.
     */
    fun createSimulationRecord(
        calc: BarAutonomyCalculationResult,
        timestampMs: Long = System.currentTimeMillis(),
        id: String = UUID.randomUUID().toString()
    ): BarAutonomySimulationRecord {
        return BarAutonomySimulationRecord(
            id = id,
            timestampMs = timestampMs,
            fuelName = calc.fuelName,
            fuelKey = calc.fuelKey,
            selectedBars = calc.selectedBars.coerceIn(0, TOTAL_BARS),
            tankCapacityLiters = calc.tankCapacityLiters,
            initialEstimatedLiters = calc.initialEstimatedLiters,
            avgConsumptionKmPerLiter = calc.historicalAvgKmPerLiter,
            estimatedAutonomyKm = calc.estimatedAutonomyKm,
            status = SimulationCalibrationStatus.AGUARDANDO
        )
    }

    /**
     * Avalia associação automática estrita entre simulações aguardando calibração
     * e abastecimentos reais completos posteriores.
     *
     * Rejeita automaticamente em caso de:
     * - abastecimento parcial (isFullTank == false) ou deletado;
     * - divergência de combustível;
     * - janela temporal > 6h ou cronologia invertida;
     * - qualquer abastecimento intermediário entre a simulação e o abastecimento candidato;
     * - simulações concorrentes disputando o mesmo abastecimento ou ocorridas no intervalo;
     * - volume físico resultante fora de [0, capacidade] ou incompatível nos extremos (0/9 e 9/9);
     * - bloqueio explícito após revisão/desvinculação manual.
     */
    fun reconcileAutoAssociations(
        savedRecords: List<BarAutonomySimulationRecord>,
        fuelEntries: List<FuelEntryEntity>
    ): AutoAssociationResult {
        val activeRefuels = fuelEntries
            .filter { it.deletedAt == null && it.liters.isFinite() && it.liters > 0.0 }
            .sortedBy { it.timestamp }
        val activeRefuelsById = activeRefuels.associateBy { it.id }

        // Primeiro, limpa referências a abastecimentos reais que foram removidos pelo usuário
        val sanitized = savedRecords.map { rec ->
            val refId = rec.associatedRefuelId
            if (refId != null && refId !in activeRefuelsById) {
                rec.copy(
                    status = SimulationCalibrationStatus.AGUARDANDO,
                    associatedRefuelId = null,
                    associatedRefuelTimestampMs = null,
                    associatedRefuelLiters = null,
                    observedLiters = null,
                    associationMode = CalibrationAssociationMode.NONE,
                    associationJustification = null
                )
            } else {
                rec
            }
        }

        val alreadyUsedRefuelIds = sanitized
            .mapNotNull { it.associatedRefuelId }
            .toMutableSet()

        // Procura pares (simulação -> abastecimento completo) estritamente inequívocos
        val candidatePairs = mutableListOf<Pair<BarAutonomySimulationRecord, FuelEntryEntity>>()

        sanitized
            .filter { rec ->
                rec.associatedRefuelId == null &&
                    !rec.blockAutoAssociation &&
                    rec.selectedBars in 1..TOTAL_BARS &&
                    rec.tankCapacityLiters.isFinite() &&
                    rec.tankCapacityLiters > 0.0
            }
            .sortedBy { it.timestampMs }
            .forEach { sim ->
                // Primeiro abastecimento real (de qualquer tipo/parcial) após a simulação
                // (com tolerância de 60s apenas para timestamps arredondados no minuto pelo seletor de hora)
                val earliestAllowedRefuelTs = sim.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS
                val subsequentRefuels = activeRefuels.filter { it.timestamp >= earliestAllowedRefuelTs }
                val firstSubsequent = subsequentRefuels.firstOrNull() ?: return@forEach

                // Se o primeiro abastecimento posterior não for elegível, há abastecimento intermediário ou parcial -> rejeita
                if (!firstSubsequent.isFullTank) return@forEach
                if (firstSubsequent.id in alreadyUsedRefuelIds) return@forEach

                val elapsed = firstSubsequent.timestamp - sim.timestampMs
                if (elapsed < -SAME_MINUTE_CLOCK_TOLERANCE_MS || elapsed > AUTO_ASSOCIATION_MAX_WINDOW_MS) return@forEach

                val refuelKey = ChartsAdvancedAnalytics.fuelKey(
                    ChartsAdvancedAnalytics.normalizeFuelName(firstSubsequent.fuelType)
                )
                if (refuelKey != sim.fuelKey) return@forEach

                // Verifica se houve qualquer outra simulação concorrente DO MESMO COMBUSTÍVEL
                // disputando a mesma janela deste abastecimento (ambiguidade simétrica)
                val refuelWindowStart = firstSubsequent.timestamp - AUTO_ASSOCIATION_MAX_WINDOW_MS
                val hasCompetingSimInWindow = sanitized.any { other ->
                    other.id != sim.id &&
                        other.fuelKey == sim.fuelKey &&
                        other.associatedRefuelId == null &&
                        other.timestampMs >= refuelWindowStart &&
                        other.timestampMs <= firstSubsequent.timestamp + SAME_MINUTE_CLOCK_TOLERANCE_MS &&
                        activeRefuels.none { r ->
                            r.id != firstSubsequent.id &&
                                r.timestamp >= other.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS &&
                                r.timestamp <= firstSubsequent.timestamp
                        }
                }
                if (hasCompetingSimInWindow) return@forEach

                val observed = computeObservedRemainingVolume(
                    tankCapacityLiters = sim.tankCapacityLiters,
                    refuelLiters = firstSubsequent.liters,
                    selectedBars = sim.selectedBars
                ) ?: return@forEach

                // Confirma que não houve abastecimento intermediário estritamente entre sim e firstSubsequent
                val hasIntermediate = activeRefuels.any { other ->
                    other.id != firstSubsequent.id &&
                        other.timestamp >= earliestAllowedRefuelTs &&
                        other.timestamp <= firstSubsequent.timestamp
                }
                if (hasIntermediate) return@forEach

                if (observed.isFinite()) {
                    candidatePairs.add(sim to firstSubsequent)
                }
            }

        // Rejeita ambiguidades quando duas ou mais simulações competem pelo mesmo abastecimento real
        val simsPerRefuel = candidatePairs.groupBy { it.second.id }
        val unambiguousBySimId = mutableMapOf<String, FuelEntryEntity>()
        simsPerRefuel.forEach { (_, pairs) ->
            if (pairs.size == 1) {
                val (sim, refuel) = pairs.first()
                unambiguousBySimId[sim.id] = refuel
            }
        }

        val newlyAssociatedIds = mutableSetOf<String>()
        val updated = sanitized.map { rec ->
            val matchedRefuel = unambiguousBySimId[rec.id]
            if (matchedRefuel != null) {
                val observed = computeObservedRemainingVolume(
                    tankCapacityLiters = rec.tankCapacityLiters,
                    refuelLiters = matchedRefuel.liters,
                    selectedBars = rec.selectedBars
                )
                if (observed != null) {
                    newlyAssociatedIds.add(rec.id)
                    rec.copy(
                        associatedRefuelId = matchedRefuel.id,
                        associatedRefuelTimestampMs = matchedRefuel.timestamp,
                        associatedRefuelLiters = matchedRefuel.liters,
                        observedLiters = observed,
                        associationMode = CalibrationAssociationMode.AUTOMATIC,
                        associationJustification = "Associação automática inequívoca com abastecimento completo posterior."
                    )
                } else {
                    rec
                }
            } else {
                rec
            }
        }

        // Atualiza status final (AGUARDANDO / PARCIALMENTE_CALIBRADA / CALIBRADA) conforme consolidação do nível
        val finalized = applyCalibrationStatuses(updated)
        return AutoAssociationResult(
            updatedRecords = finalized,
            newlyAssociatedIds = newlyAssociatedIds
        )
    }

    /**
     * Lista abastecimentos reais elegíveis para associação manual explícita a uma simulação.
     * Exige: abastecimento real não deletado, tanque cheio (isFullTank == true), mesmo combustível,
     * data posterior à simulação e volume observado fisicamente válido.
     */
    fun findManualAssociationCandidates(
        simulation: BarAutonomySimulationRecord,
        fuelEntries: List<FuelEntryEntity>,
        allSavedRecords: List<BarAutonomySimulationRecord>
    ): List<RefuelAssociationCandidate> {
        if (!simulation.tankCapacityLiters.isFinite() || simulation.tankCapacityLiters <= 0.0) {
            return emptyList()
        }
        val usedByOtherSim = allSavedRecords
            .filter { it.id != simulation.id }
            .mapNotNull { it.associatedRefuelId }
            .toSet()

        val activeEntries = fuelEntries
            .filter { it.deletedAt == null }
            .sortedBy { it.timestamp }

        return activeEntries.mapNotNull { entry ->
            if (!entry.isFullTank) return@mapNotNull null
            if (entry.id in usedByOtherSim) return@mapNotNull null
            if (entry.timestamp < simulation.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS) return@mapNotNull null

            val elapsedMs = (entry.timestamp - simulation.timestampMs).coerceAtLeast(0L)
            if (elapsedMs > MANUAL_ASSOCIATION_MAX_WINDOW_MS) return@mapNotNull null

            val entryFuelKey = ChartsAdvancedAnalytics.fuelKey(
                ChartsAdvancedAnalytics.normalizeFuelName(entry.fuelType)
            )
            if (entryFuelKey != simulation.fuelKey) return@mapNotNull null

            val observed = computeObservedRemainingVolume(
                tankCapacityLiters = simulation.tankCapacityLiters,
                refuelLiters = entry.liters,
                selectedBars = simulation.selectedBars,
                strictExtremesCheck = false
            ) ?: return@mapNotNull null

            val hasIntermediateRefuel = activeEntries.any { other ->
                other.id != entry.id &&
                    other.timestamp >= simulation.timestampMs &&
                    other.timestamp < entry.timestamp
            }

            val elapsedHours = elapsedMs / 3_600_000.0
            val warning = when {
                hasIntermediateRefuel -> "Há abastecimento intermediário no período — não recomendado."
                elapsedHours > 6.0 -> "Intervalo de ${String.format(java.util.Locale.US, "%.1f", elapsedHours)}h entre leitura e tanque cheio; confirme que não houve consumo relevante no intervalo."
                else -> null
            }

            RefuelAssociationCandidate(
                fuelEntry = entry,
                observedRemainingLiters = observed,
                deltaFromInitialLiters = observed - simulation.initialEstimatedLiters,
                elapsedHours = elapsedHours,
                isEligibleForManual = !hasIntermediateRefuel,
                warningNote = warning
            )
        }
    }

    /**
     * Executa associação manual explícita com validação e trilha de auditoria.
     */
    fun applyManualAssociation(
        savedRecords: List<BarAutonomySimulationRecord>,
        simulationId: String,
        refuel: FuelEntryEntity,
        justification: String,
        allFuelEntries: List<FuelEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): Result<List<BarAutonomySimulationRecord>> {
        val cleanJustification = justification.trim()
        if (cleanJustification.length < 5) {
            return Result.failure(IllegalArgumentException("Informe uma justificativa clara (mínimo 5 caracteres)."))
        }
        val target = savedRecords.firstOrNull { it.id == simulationId }
            ?: return Result.failure(IllegalArgumentException("Simulação não encontrada."))

        if (refuel.deletedAt != null || !refuel.isFullTank) {
            return Result.failure(IllegalArgumentException("Apenas abastecimentos reais de tanque cheio confirmados podem calibrar."))
        }
        if (refuel.timestamp < target.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS) {
            return Result.failure(IllegalArgumentException("O abastecimento precisa ser posterior à simulação."))
        }
        val refuelKey = ChartsAdvancedAnalytics.fuelKey(ChartsAdvancedAnalytics.normalizeFuelName(refuel.fuelType))
        if (refuelKey != target.fuelKey) {
            return Result.failure(IllegalArgumentException("Combustível do abastecimento diverge da simulação."))
        }
        val usedByAnother = savedRecords.any { it.id != simulationId && it.associatedRefuelId == refuel.id }
        if (usedByAnother) {
            return Result.failure(IllegalArgumentException("Este abastecimento já está associado a outra simulação."))
        }
        val hasIntermediate = allFuelEntries.any { other ->
            other.deletedAt == null &&
                other.id != refuel.id &&
                other.timestamp >= target.timestampMs &&
                other.timestamp < refuel.timestamp
        }
        if (hasIntermediate) {
            return Result.failure(IllegalArgumentException("Há abastecimento intermediário antes deste tanque cheio; associação bloqueada."))
        }
        val observed = computeObservedRemainingVolume(
            tankCapacityLiters = target.tankCapacityLiters,
            refuelLiters = refuel.liters,
            selectedBars = target.selectedBars,
            strictExtremesCheck = false
        ) ?: return Result.failure(IllegalArgumentException("Volume abastecido incompatível com a capacidade cadastrada do tanque."))

        val revision = CalibrationRevisionRecord(
            timestampMs = nowMs,
            action = if (target.associatedRefuelId == null) "ASSOCIACAO_MANUAL" else "REVISAO_ASSOCIACAO",
            previousRefuelId = target.associatedRefuelId,
            newRefuelId = refuel.id,
            justification = cleanJustification
        )

        val updated = savedRecords.map { rec ->
            if (rec.id == simulationId) {
                rec.copy(
                    associatedRefuelId = refuel.id,
                    associatedRefuelTimestampMs = refuel.timestamp,
                    associatedRefuelLiters = refuel.liters,
                    observedLiters = observed,
                    associationMode = CalibrationAssociationMode.MANUAL,
                    associationJustification = cleanJustification,
                    blockAutoAssociation = false,
                    revisionHistory = rec.revisionHistory + revision
                )
            } else {
                rec
            }
        }
        return Result.success(applyCalibrationStatuses(updated))
    }

    /**
     * Remove a associação de calibração de uma simulação (mantendo rastreabilidade na trilha de revisão
     * e impedindo que a associação automática refaça o vínculo rejeitado).
     */
    fun dissociateCalibration(
        savedRecords: List<BarAutonomySimulationRecord>,
        simulationId: String,
        justification: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<List<BarAutonomySimulationRecord>> {
        val cleanJustification = justification.trim()
        if (cleanJustification.length < 5) {
            return Result.failure(IllegalArgumentException("Informe o motivo da desvinculação (mínimo 5 caracteres)."))
        }
        val target = savedRecords.firstOrNull { it.id == simulationId }
            ?: return Result.failure(IllegalArgumentException("Simulação não encontrada."))

        val revision = CalibrationRevisionRecord(
            timestampMs = nowMs,
            action = "DESVINCULACAO_MANUAL",
            previousRefuelId = target.associatedRefuelId,
            newRefuelId = null,
            justification = cleanJustification
        )
        val updated = savedRecords.map { rec ->
            if (rec.id == simulationId) {
                rec.copy(
                    status = SimulationCalibrationStatus.AGUARDANDO,
                    associatedRefuelId = null,
                    associatedRefuelTimestampMs = null,
                    associatedRefuelLiters = null,
                    observedLiters = null,
                    associationMode = CalibrationAssociationMode.NONE,
                    associationJustification = null,
                    blockAutoAssociation = true,
                    revisionHistory = rec.revisionHistory + revision
                )
            } else {
                rec
            }
        }
        return Result.success(applyCalibrationStatuses(updated))
    }

    /**
     * Calcula o volume remanescente observado fisicamente no tanque antes de um abastecimento completo:
     * volume_observado = capacidade_do_tanque - litros_abastecidos_ate_completar
     */
    fun computeObservedRemainingVolume(
        tankCapacityLiters: Double,
        refuelLiters: Double,
        selectedBars: Int,
        strictExtremesCheck: Boolean = true
    ): Double? {
        if (!tankCapacityLiters.isFinite() || tankCapacityLiters <= 0.0) return null
        if (!refuelLiters.isFinite() || refuelLiters <= 0.0) return null
        if (refuelLiters > tankCapacityLiters + 0.5) return null

        val observed = (tankCapacityLiters - refuelLiters).coerceIn(0.0, tankCapacityLiters)
        if (!observed.isFinite()) return null

        if (strictExtremesCheck) {
            if (selectedBars == 0 && observed > tankCapacityLiters * 0.25) return null
            if (selectedBars == TOTAL_BARS && refuelLiters > tankCapacityLiters * 0.30) return null
        }
        return observed
    }

    /**
     * Constrói o resumo de calibração progressiva independente para um combustível específico:
     * - Acumula todas as observações válidas por nível (1..9).
     * - Aplica média ponderada robusta (peso temporal 0.85^idade × peso anti-outlier Huber/MAD)
     *   preservando observações anteriores sem saltos por leitura isolada.
     * - Aplica regressão isotônica (PAVA) exclusivamente sobre os níveis observados para evitar
     *   inversões incoerentes entre níveis consecutivos, sem jamais inventar pontos não observados.
     */
    fun buildFuelCalibrationSummary(
        fuelName: String,
        fuelKey: String,
        tankCapacityLiters: Double,
        savedRecords: List<BarAutonomySimulationRecord>
    ): FuelCalibrationSummary {
        val safeTank = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val fuelRecords = savedRecords
            .filter { it.fuelKey == fuelKey && it.observedLiters != null && it.selectedBars in 1..TOTAL_BARS }
            .sortedBy { it.timestampMs }

        val obsByLevel = fuelRecords.groupBy { it.selectedBars }

        val rawObservedLevels = mutableListOf<RawLevelStats>()
        for (level in 1..TOTAL_BARS) {
            val recs = obsByLevel[level].orEmpty()
            val values = recs.mapNotNull { r ->
                r.observedLiters?.takeIf { it.isFinite() && it >= 0.0 && (safeTank <= 0.0 || it <= safeTank) }
            }
            if (values.isNotEmpty()) {
                val (mean, outliers, spread) = computeRobustWeightedMean(values, safeTank)
                rawObservedLevels.add(
                    RawLevelStats(
                        level = level,
                        robustMean = mean,
                        count = values.size,
                        outlierCount = outliers,
                        spread = spread
                    )
                )
            }
        }

        // Regressão isotônica ponderada (PAVA) somente sobre os níveis com observação real
        val monotonicMap = applyWeightedPava(rawObservedLevels, safeTank)

        val spreadTolerance = if (safeTank > 0.0) (safeTank * 0.10).coerceAtLeast(2.5) else 3.5

        val levels = (1..TOTAL_BARS).map { level ->
            val initial = calculateInitialVolumeLiters(level, safeTank)
            val raw = rawObservedLevels.firstOrNull { it.level == level }
            val learned = monotonicMap[level]
            val delta = if (learned != null) learned - initial else null
            val isLevelConsolidated = raw != null &&
                raw.count >= MIN_OBSERVATIONS_LEVEL_CONSOLIDATED &&
                raw.spread <= spreadTolerance
            BarLevelCalibration(
                barLevel = level,
                initialEstimatedLiters = initial,
                learnedLiters = learned,
                deltaFromInitialLiters = delta,
                validObservationsCount = raw?.count ?: 0,
                outlierCount = raw?.outlierCount ?: 0,
                spreadLiters = raw?.spread,
                isConsolidated = isLevelConsolidated
            )
        }

        val totalValidObs = levels.sumOf { it.validObservationsCount }
        val calibratedLevels = levels.filter { it.validObservationsCount > 0 }
        val calibratedLevelsCount = calibratedLevels.size
        val maxSpread = calibratedLevels.mapNotNull { it.spreadLiters }.maxOrNull() ?: 0.0
        val consolidatedLevelsCount = calibratedLevels.count { it.isConsolidated }

        val confidenceStatus = when {
            totalValidObs == 0 -> CalibrationConfidenceStatus.INICIAL
            calibratedLevelsCount >= MIN_LEVELS_CONSOLIDATED &&
                totalValidObs >= MIN_TOTAL_OBS_CONSOLIDATED &&
                (consolidatedLevelsCount >= 1 || maxSpread <= spreadTolerance) ->
                CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA
            else -> CalibrationConfidenceStatus.EM_APRENDIZADO
        }

        val explanation = when (confidenceStatus) {
            CalibrationConfidenceStatus.INICIAL ->
                "Sem observações reais vinculadas para $fuelName. Usando aproximação inicial proporcional de 9 barras."
            CalibrationConfidenceStatus.EM_APRENDIZADO ->
                "$totalValidObs observação(ões) real(is) válida(s) em $calibratedLevelsCount/9 nível(is). Continue salvando leituras antes de completar o tanque para consolidar a curva."
            CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA ->
                "$totalValidObs observações reais consistentes distribuídas em $calibratedLevelsCount/9 níveis de barra para $fuelName."
        }

        return FuelCalibrationSummary(
            fuelName = fuelName,
            fuelKey = fuelKey,
            tankCapacityLiters = safeTank,
            confidenceStatus = confidenceStatus,
            totalValidObservations = totalValidObs,
            calibratedLevelsCount = calibratedLevelsCount,
            levels = levels,
            statusExplanation = explanation
        )
    }

    /**
     * Constrói o estado determinístico do guia interativo passo a passo de calibração,
     * calculando exatamente quantos registros de "Tanque Cheio" ainda faltam para
     * atingir a calibração consolidada (mínimo 6 observações reais válidas em >= 3 níveis).
     */
    fun buildCalibrationGuidance(
        summary: FuelCalibrationSummary,
        historyForFuel: List<EnrichedBarSimulationItem>,
        selectedBars: Int
    ): BarCalibrationGuidance {
        val clampedBars = selectedBars.coerceIn(0, TOTAL_BARS)
        val totalObs = summary.totalValidObservations.coerceAtLeast(0)
        val calLevels = summary.calibratedLevelsCount.coerceAtLeast(0)

        val remainingObs = (MIN_TOTAL_OBS_CONSOLIDATED - totalObs).coerceAtLeast(0)
        val remainingLevels = (MIN_LEVELS_CONSOLIDATED - calLevels).coerceAtLeast(0)
        val isConsolidated = summary.confidenceStatus == CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA

        // Se já atingiu contagem mínima mas a dispersão ainda impede consolidação, falta pelo menos 1 leitura consistente
        val minRemainingFullTanks = when {
            isConsolidated -> 0
            remainingObs == 0 && remainingLevels == 0 -> 1
            else -> maxOf(remainingObs, remainingLevels)
        }

        val pendingItems = historyForFuel.filter {
            it.record.associatedRefuelId == null && it.record.selectedBars in 1..TOTAL_BARS
        }
        val pendingCount = pendingItems.size
        val latestPendingId = pendingItems.maxByOrNull { it.record.timestampMs }?.record?.id

        val activeStep = when {
            isConsolidated -> CalibrationWizardStep.STEP_4_FULLY_CALIBRATED
            pendingCount > 0 -> CalibrationWizardStep.STEP_2_REFUEL_FULL_TANK
            totalObs > 0 -> CalibrationWizardStep.STEP_3_CONSOLIDATE_LEVELS
            else -> CalibrationWizardStep.STEP_1_SELECT_AND_SAVE
        }

        // Ordem recomendada de cobertura de níveis para acelerar a curva do tanque (baixo, médio, alto)
        val recommendedPriority = listOf(4, 2, 6, 3, 5, 7, 1, 8, 9)
        val obsByLevel = summary.levels.associate { it.barLevel to it.validObservationsCount }
        val suggestedLevel = recommendedPriority.firstOrNull { (obsByLevel[it] ?: 0) == 0 }
            ?: recommendedPriority.minByOrNull { obsByLevel[it] ?: 0 }
            ?: 4

        val selectedLevelObs = if (clampedBars in 1..TOTAL_BARS) {
            obsByLevel[clampedBars] ?: 0
        } else {
            0
        }
        val selectedLevelRemaining = (MIN_OBSERVATIONS_LEVEL_CONSOLIDATED - selectedLevelObs).coerceAtLeast(0)

        val obsProgress = (totalObs.toFloat() / MIN_TOTAL_OBS_CONSOLIDATED.toFloat()).coerceIn(0f, 1f)
        val levelProgress = (calLevels.toFloat() / MIN_LEVELS_CONSOLIDATED.toFloat()).coerceIn(0f, 1f)
        val combinedProgress = if (isConsolidated) {
            1f
        } else {
            ((obsProgress * 0.65f) + (levelProgress * 0.35f)).coerceIn(0f, 0.96f)
        }

        return BarCalibrationGuidance(
            fuelName = summary.fuelName,
            activeStep = activeStep,
            completedFullTankObservations = totalObs,
            requiredTotalObservations = MIN_TOTAL_OBS_CONSOLIDATED,
            remainingObservationsForConsolidation = remainingObs,
            calibratedLevelsCount = calLevels,
            requiredDistinctLevels = MIN_LEVELS_CONSOLIDATED,
            remainingDistinctLevelsForConsolidation = remainingLevels,
            minimumRemainingFullTankEntries = minRemainingFullTanks,
            pendingSimulationsCount = pendingCount,
            latestPendingSimulationId = latestPendingId,
            hasAmbiguousPendingSimulations = pendingCount >= 2,
            suggestedNextBarLevel = suggestedLevel,
            selectedBarLevel = clampedBars,
            selectedLevelObservations = selectedLevelObs,
            selectedLevelRemainingToConsolidate = selectedLevelRemaining,
            overallProgressFraction = combinedProgress,
            isFullyCalibrated = isConsolidated
        )
    }

    /**
     * Calcula média ponderada robusta com atenuação temporal leve e controle de discrepantes (MAD/Huber).
     * Retorna Triple(médiaRobusta, quantidadeOutliers, dispersãoMAD).
     */
    internal fun computeRobustWeightedMean(
        chronologicalValues: List<Double>,
        tankCapacityLiters: Double
    ): Triple<Double, Int, Double> {
        val safeCap = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: 50.0
        if (chronologicalValues.isEmpty()) return Triple(0.0, 0, 0.0)
        if (chronologicalValues.size == 1) {
            return Triple(chronologicalValues.first().coerceIn(0.0, safeCap), 0, 0.0)
        }

        val sorted = chronologicalValues.sorted()
        val median = computeMedian(sorted)
        val absDevs = chronologicalValues.map { abs(it - median) }.sorted()
        val mad = computeMedian(absDevs)
        val robustSigma = maxOf(1.4826 * mad, safeCap * 0.045)
        val outlierThreshold = maxOf(2.2 * robustSigma, safeCap * 0.14)

        var weightedSum = 0.0
        var totalWeight = 0.0
        var outlierCount = 0
        val n = chronologicalValues.size

        chronologicalValues.forEachIndexed { idx, value ->
            val age = (n - 1 - idx).coerceAtLeast(0)
            val recencyWeight = 0.88.pow(age.toDouble())
            val deviation = abs(value - median)
            val isOutlier = n >= 3 && deviation > outlierThreshold
            if (isOutlier) outlierCount++

            // Controle robusto de outliers: leitura discrepante isolada nunca sequestra a curva
            val robustWeight = if (isOutlier) {
                0.12
            } else {
                val ratio = deviation / (1.8 * robustSigma)
                1.0 / (1.0 + ratio * ratio)
            }

            val finalWeight = recencyWeight * robustWeight
            weightedSum += value * finalWeight
            totalWeight += finalWeight
        }

        val result = if (totalWeight > 0.0) (weightedSum / totalWeight) else median
        return Triple(result.coerceIn(0.0, safeCap), outlierCount, mad)
    }

    private fun computeMedian(sorted: List<Double>): Double {
        if (sorted.isEmpty()) return 0.0
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    private data class RawLevelStats(
        val level: Int,
        val robustMean: Double,
        val count: Int,
        val outlierCount: Int,
        val spread: Double
    )

    private data class PavaBlock(
        val levels: MutableList<Int>,
        var weightedSum: Double,
        var weight: Double
    ) {
        val mean: Double get() = if (weight > 0.0) weightedSum / weight else 0.0
    }

    private fun applyWeightedPava(
        observedStats: List<RawLevelStats>,
        tankCapacityLiters: Double
    ): Map<Int, Double> {
        if (observedStats.isEmpty()) return emptyMap()
        val blocks = mutableListOf<PavaBlock>()

        observedStats.forEach { item ->
            val w = item.count.toDouble().coerceAtLeast(1.0)
            blocks.add(PavaBlock(mutableListOf(item.level), item.robustMean * w, w))

            while (blocks.size >= 2 && blocks[blocks.size - 2].mean > blocks[blocks.size - 1].mean) {
                val last = blocks.removeAt(blocks.size - 1)
                val prev = blocks.last()
                prev.levels.addAll(last.levels)
                prev.weightedSum += last.weightedSum
                prev.weight += last.weight
            }
        }

        val out = linkedMapOf<Int, Double>()
        blocks.forEach { block ->
            val clampedMean = if (tankCapacityLiters > 0.0) {
                block.mean.coerceIn(0.0, tankCapacityLiters)
            } else {
                block.mean.coerceAtLeast(0.0)
            }
            block.levels.forEach { lvl -> out[lvl] = clampedMean }
        }
        return out
    }

    fun applyCalibrationStatuses(
        records: List<BarAutonomySimulationRecord>
    ): List<BarAutonomySimulationRecord> {
        val fuelKeys = records.map { it.fuelKey }.distinct()
        val summariesByKey = fuelKeys.associateWith { key ->
            val sample = records.first { it.fuelKey == key }
            buildFuelCalibrationSummary(
                fuelName = sample.fuelName,
                fuelKey = key,
                tankCapacityLiters = sample.tankCapacityLiters,
                savedRecords = records
            )
        }

        return records.map { rec ->
            if (rec.observedLiters == null || rec.associatedRefuelId == null) {
                rec.copy(status = SimulationCalibrationStatus.AGUARDANDO)
            } else {
                val summary = summariesByKey[rec.fuelKey]
                val levelCal = summary?.levels?.firstOrNull { it.barLevel == rec.selectedBars }
                val newStatus = if (levelCal?.isConsolidated == true) {
                    SimulationCalibrationStatus.CALIBRADA
                } else {
                    SimulationCalibrationStatus.PARCIALMENTE_CALIBRADA
                }
                rec.copy(status = newStatus)
            }
        }
    }

    /**
     * Constrói a lista enriquecida de histórico cronológico para um combustível específico
     * (nunca mistura registros de gasolina e etanol).
     */
    fun buildEnrichedHistoryForFuel(
        fuelKey: String,
        savedRecords: List<BarAutonomySimulationRecord>,
        calibrationSummary: FuelCalibrationSummary,
        fuelEntries: List<FuelEntryEntity>
    ): List<EnrichedBarSimulationItem> {
        val entriesById = fuelEntries.filter { it.deletedAt == null }.associateBy { it.id }
        val fuelRecordsChrono = savedRecords
            .filter { it.fuelKey == fuelKey }
            .sortedBy { it.timestampMs }

        val previousObsByLevel = mutableMapOf<Int, Double>()
        val enrichedAsc = fuelRecordsChrono.map { rec ->
            val levelCal = calibrationSummary.levels.firstOrNull { it.barLevel == rec.selectedBars }
            val obs = rec.observedLiters
            val deltaInitial = if (obs != null) obs - rec.initialEstimatedLiters else null
            val evolutionPrev = if (obs != null) {
                val prev = previousObsByLevel[rec.selectedBars]
                previousObsByLevel[rec.selectedBars] = obs
                if (prev != null) obs - prev else null
            } else {
                null
            }
            val refuel = rec.associatedRefuelId?.let { entriesById[it] }
            val refuelSummary = refuel?.let {
                "Tanque cheio • ${String.format(java.util.Locale.US, "%.1f", it.liters)} L"
            } ?: rec.associatedRefuelLiters?.let {
                "Tanque cheio • ${String.format(java.util.Locale.US, "%.1f", it)} L"
            }
            val effectiveStatus = when {
                obs == null || rec.associatedRefuelId == null -> SimulationCalibrationStatus.AGUARDANDO
                levelCal?.isConsolidated == true -> SimulationCalibrationStatus.CALIBRADA
                else -> SimulationCalibrationStatus.PARCIALMENTE_CALIBRADA
            }
            EnrichedBarSimulationItem(
                record = rec,
                effectiveStatus = effectiveStatus,
                observedLiters = obs,
                deltaFromInitialLiters = deltaInitial,
                evolutionFromPreviousLiters = evolutionPrev,
                levelCalibratedLiters = levelCal?.learnedLiters,
                levelObservationsCount = levelCal?.validObservationsCount ?: 0,
                associatedRefuelSummary = refuelSummary
            )
        }
        return enrichedAsc.sortedByDescending { it.record.timestampMs }
    }

    // --- SERIALIZAÇÃO JSON ISOLADA PARA DATASTORE ---

    fun encodeRecordsToJson(records: List<BarAutonomySimulationRecord>): String {
        val trimmed = records
            .sortedByDescending { it.timestampMs }
            .take(MAX_STORED_SIMULATIONS)
        val arr = JSONArray()
        trimmed.forEach { rec ->
            val obj = JSONObject().apply {
                put("id", rec.id)
                put("timestampMs", rec.timestampMs)
                put("fuelName", rec.fuelName)
                put("fuelKey", rec.fuelKey)
                put("selectedBars", rec.selectedBars)
                put("tankCapacityLiters", rec.tankCapacityLiters)
                put("initialEstimatedLiters", rec.initialEstimatedLiters)
                if (rec.avgConsumptionKmPerLiter != null && rec.avgConsumptionKmPerLiter.isFinite()) {
                    put("avgConsumptionKmPerLiter", rec.avgConsumptionKmPerLiter)
                }
                if (rec.estimatedAutonomyKm != null && rec.estimatedAutonomyKm.isFinite()) {
                    put("estimatedAutonomyKm", rec.estimatedAutonomyKm)
                }
                put("status", rec.status.name)
                rec.associatedRefuelId?.let { put("associatedRefuelId", it) }
                rec.associatedRefuelTimestampMs?.let { put("associatedRefuelTimestampMs", it) }
                rec.associatedRefuelLiters?.takeIf { it.isFinite() }?.let { put("associatedRefuelLiters", it) }
                rec.observedLiters?.takeIf { it.isFinite() }?.let { put("observedLiters", it) }
                put("associationMode", rec.associationMode.name)
                rec.associationJustification?.let { put("associationJustification", it) }
                put("blockAutoAssociation", rec.blockAutoAssociation)
                val revArr = JSONArray()
                rec.revisionHistory.forEach { rev ->
                    revArr.put(
                        JSONObject().apply {
                            put("timestampMs", rev.timestampMs)
                            put("action", rev.action)
                            rev.previousRefuelId?.let { put("previousRefuelId", it) }
                            rev.newRefuelId?.let { put("newRefuelId", it) }
                            put("justification", rev.justification)
                        }
                    )
                }
                put("revisionHistory", revArr)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeRecordsFromJson(raw: String?): List<BarAutonomySimulationRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<BarAutonomySimulationRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val ts = obj.optLong("timestampMs", 0L)
                val fuelName = obj.optString("fuelName", "").trim()
                val fuelKey = obj.optString("fuelKey", ChartsAdvancedAnalytics.fuelKey(fuelName)).trim()
                val bars = obj.optInt("selectedBars", -1)
                val tank = obj.optDouble("tankCapacityLiters", Double.NaN)
                val initialL = obj.optDouble("initialEstimatedLiters", Double.NaN)
                if (id.isBlank() || ts <= 0L || fuelName.isBlank() || bars !in 0..TOTAL_BARS || !tank.isFinite() || !initialL.isFinite()) {
                    continue
                }
                val avgKmL = if (obj.has("avgConsumptionKmPerLiter") && !obj.isNull("avgConsumptionKmPerLiter")) {
                    obj.optDouble("avgConsumptionKmPerLiter", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                } else null
                val autonomy = if (obj.has("estimatedAutonomyKm") && !obj.isNull("estimatedAutonomyKm")) {
                    obj.optDouble("estimatedAutonomyKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
                } else null
                val status = runCatching {
                    SimulationCalibrationStatus.valueOf(obj.optString("status", SimulationCalibrationStatus.AGUARDANDO.name))
                }.getOrDefault(SimulationCalibrationStatus.AGUARDANDO)
                val assocId = if (obj.has("associatedRefuelId") && !obj.isNull("associatedRefuelId")) {
                    obj.optLong("associatedRefuelId", -1L).takeIf { it > 0L }
                } else null
                val assocTs = if (obj.has("associatedRefuelTimestampMs") && !obj.isNull("associatedRefuelTimestampMs")) {
                    obj.optLong("associatedRefuelTimestampMs", -1L).takeIf { it > 0L }
                } else null
                val assocLiters = if (obj.has("associatedRefuelLiters") && !obj.isNull("associatedRefuelLiters")) {
                    obj.optDouble("associatedRefuelLiters", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
                } else null
                val observed = if (obj.has("observedLiters") && !obj.isNull("observedLiters")) {
                    obj.optDouble("observedLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 }
                } else null
                val assocMode = runCatching {
                    CalibrationAssociationMode.valueOf(obj.optString("associationMode", CalibrationAssociationMode.NONE.name))
                }.getOrDefault(CalibrationAssociationMode.NONE)
                val justification = if (obj.has("associationJustification") && !obj.isNull("associationJustification")) {
                    obj.optString("associationJustification", "").takeIf { it.isNotBlank() }
                } else null
                val blockAuto = obj.optBoolean("blockAutoAssociation", false)

                val revisions = mutableListOf<CalibrationRevisionRecord>()
                val revArr = obj.optJSONArray("revisionHistory")
                if (revArr != null) {
                    for (j in 0 until revArr.length()) {
                        val rObj = revArr.optJSONObject(j) ?: continue
                        val rTs = rObj.optLong("timestampMs", 0L)
                        val rAction = rObj.optString("action", "")
                        val rJust = rObj.optString("justification", "")
                        if (rTs > 0L && rAction.isNotBlank()) {
                            revisions.add(
                                CalibrationRevisionRecord(
                                    timestampMs = rTs,
                                    action = rAction,
                                    previousRefuelId = if (rObj.has("previousRefuelId") && !rObj.isNull("previousRefuelId")) {
                                        rObj.optLong("previousRefuelId", -1L).takeIf { it > 0L }
                                    } else null,
                                    newRefuelId = if (rObj.has("newRefuelId") && !rObj.isNull("newRefuelId")) {
                                        rObj.optLong("newRefuelId", -1L).takeIf { it > 0L }
                                    } else null,
                                    justification = rJust
                                )
                            )
                        }
                    }
                }

                list.add(
                    BarAutonomySimulationRecord(
                        id = id,
                        timestampMs = ts,
                        fuelName = fuelName,
                        fuelKey = fuelKey,
                        selectedBars = bars,
                        tankCapacityLiters = tank,
                        initialEstimatedLiters = initialL,
                        avgConsumptionKmPerLiter = avgKmL,
                        estimatedAutonomyKm = autonomy,
                        status = status,
                        associatedRefuelId = assocId,
                        associatedRefuelTimestampMs = assocTs,
                        associatedRefuelLiters = assocLiters,
                        observedLiters = observed,
                        associationMode = assocMode,
                        associationJustification = justification,
                        blockAutoAssociation = blockAuto,
                        revisionHistory = revisions
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
