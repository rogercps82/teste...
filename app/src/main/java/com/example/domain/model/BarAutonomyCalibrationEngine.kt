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
    CALIBRACAO_CONSOLIDADA("CALIBRAÇÃO COMPLETA")
}

enum class SaveMeasurementStatus {
    READY_TO_SAVE,
    LEVEL_ALREADY_CALIBRATED,
    CALIBRATION_COMPLETE,
    FULL_TANK_REFERENCE,
    INVALID_LEVEL,
    INVALID_TANK_CAPACITY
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
    val justification: String,
    val previousRefuelSyncUuid: String? = null,
    val newRefuelSyncUuid: String? = null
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
    val revisionHistory: List<CalibrationRevisionRecord> = emptyList(),
    val odometerKm: Double? = null,
    val associatedRefuelSyncUuid: String? = null,
    val idempotencyKey: String? = null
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
    val isConsolidated: Boolean,
    val isCalibrated: Boolean = validObservationsCount > 0 && learnedLiters != null
)

data class FuelCalibrationSummary(
    val fuelName: String,
    val fuelKey: String,
    val tankCapacityLiters: Double,
    val confidenceStatus: CalibrationConfidenceStatus,
    val totalValidObservations: Int,
    val calibratedLevelsCount: Int,
    val levels: List<BarLevelCalibration>,
    val statusExplanation: String,
    val requiredLevelsCount: Int = BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS,
    val isCalibrationComplete: Boolean = false,
    val hasFullTankConfirmation: Boolean = false,
    val ambiguousPendingCount: Int = 0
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
    val availableFuels: List<String>,
    val canSaveMeasurement: Boolean = false,
    val saveMeasurementStatus: SaveMeasurementStatus = SaveMeasurementStatus.INVALID_TANK_CAPACITY,
    val saveMeasurementMessage: String = "",
    val isFullTankReferenceLevel: Boolean = false,
    val hasFullTankConfirmation: Boolean = false,
    val isSelectedLevelCalibrated: Boolean = false,
    val calibratedLevelsCount: Int = 0,
    val isCalibrationCompleteForFuel: Boolean = false
)

data class AutoAssociationResult(
    val updatedRecords: List<BarAutonomySimulationRecord>,
    val newlyAssociatedIds: Set<String>,
    val ambiguousPendingIds: Set<String> = emptySet()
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
    val requiredTotalObservations: Int = BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS,
    val remainingObservationsForConsolidation: Int = BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS,
    val calibratedLevelsCount: Int = 0,
    val requiredDistinctLevels: Int = BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS,
    val remainingDistinctLevelsForConsolidation: Int = BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS,
    val minimumRemainingFullTankEntries: Int = BarAutonomyCalibrationEngine.REQUIRED_CALIBRATED_LEVELS,
    val pendingSimulationsCount: Int = 0,
    val latestPendingSimulationId: String? = null,
    val hasAmbiguousPendingSimulations: Boolean = false,
    val suggestedNextBarLevel: Int = 4,
    val selectedBarLevel: Int = 4,
    val selectedLevelObservations: Int = 0,
    val selectedLevelRemainingToConsolidate: Int = 1,
    val overallProgressFraction: Float = 0f,
    val isFullyCalibrated: Boolean = false,
    val canSaveSelectedLevel: Boolean = false,
    val saveStatus: SaveMeasurementStatus = SaveMeasurementStatus.INVALID_TANK_CAPACITY,
    val saveStatusMessage: String = ""
)

/**
 * Motor determinístico do Simulador de Autonomia por 9 Barras (Renault Sandero)
 * e aprendizado progressivo por abastecimentos reais completos.
 *
 * Princípios invioláveis:
 * - Somente leitura sobre abastecimentos reais e cadastro de veículo; nunca grava no Room/ADX/VexFin.
 * - Separação estrita por combustível (nunca mistura médias nem calibrações de Gasolina e Etanol).
 * - Validação automática individual dos 8 níveis calibráveis (1/9 até 8/9); barra 9/9 atua como referência de tanque cheio.
 * - Nunca fabrica médias de consumo ou pontos de calibração para níveis sem evidência real.
 * - Proteção total contra divisão por zero, NaN, infinito, duplicidade e valores físicos inválidos.
 */
object BarAutonomyCalibrationEngine {

    const val TOTAL_BARS = 9
    const val CALIBRATABLE_BARS_MIN = 1
    const val CALIBRATABLE_BARS_MAX = 8
    const val REQUIRED_CALIBRATED_LEVELS = 8
    const val RESERVE_MAX_BARS = 2
    const val AUTO_ASSOCIATION_MAX_WINDOW_MS = 6L * 60L * 60L * 1000L // fallback legado sem hodômetro (6 horas)
    const val AUTO_ASSOCIATION_WITH_ODOMETER_MAX_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L // até 7 dias com hodômetro coerente
    const val MAX_AUTO_ASSOCIATION_ODOMETER_DRIFT_KM = 25.0 // deslocamento máximo admissível entre leitura e bomba
    const val ODOMETER_SEQUENCE_TOLERANCE_KM = 0.5
    const val AMBIGUOUS_BURST_WINDOW_MS = 10L * 60L * 1000L // 10 min para detectar leituras concorrentes ambíguas
    const val DUPLICATE_TAP_WINDOW_MS = 15_000L // proteção contra toque duplo / recomposição
    const val TANK_CAPACITY_COMPATIBILITY_TOLERANCE_L = 0.5
    const val MANUAL_ASSOCIATION_MAX_WINDOW_MS = 14L * 24L * 60L * 60L * 1000L // 14 dias
    const val SAME_MINUTE_CLOCK_TOLERANCE_MS = 60_000L // tolerância de arredondamento do seletor de hora (segundos = 00)
    const val MIN_OBSERVATIONS_LEVEL_CONSOLIDATED = 1
    const val MIN_LEVELS_CONSOLIDATED = REQUIRED_CALIBRATED_LEVELS
    const val MIN_TOTAL_OBS_CONSOLIDATED = REQUIRED_CALIBRATED_LEVELS
    const val MAX_STORED_SIMULATIONS = 120
    const val LEGACY_TIMESTAMP_DRIFT_TOLERANCE_MS = 2L * 60L * 60L * 1000L // 2h para correspondência confiável de registros legados sem syncUuid
    const val LEGACY_LITERS_COLLISION_TOLERANCE_L = 2.5 // tolerância máxima de edição/arredondamento em litros para registro legado sem syncUuid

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
            savedRecords = savedRecords,
            fuelEntries = activeEntries
        )

        val initialLiters = calculateInitialVolumeLiters(clampedBars, tankCapacity)
        val isFullTankRefLevel = clampedBars == TOTAL_BARS && isTankValid
        val levelCal = if (clampedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX) {
            calibrationSummary.levels.firstOrNull { it.barLevel == clampedBars }
        } else {
            null
        }
        val learnedLiters = if (isTankValid && levelCal != null && levelCal.isCalibrated) {
            levelCal.learnedLiters
        } else {
            null
        }
        val activeLiters = when {
            !isTankValid -> 0.0
            clampedBars == 0 -> 0.0
            isFullTankRefLevel -> tankCapacity
            learnedLiters != null -> learnedLiters
            else -> initialLiters
        }

        val estimatedAutonomyKm = when {
            !isTankValid -> null
            clampedBars == 0 -> 0.0
            else -> calculateAutonomyKm(activeLiters, historicalAvg)
        }

        val availableFuels = resolveAvailableFuels(activeEntries, savedRecords)
        val isSelectedCalibrated = levelCal?.isCalibrated == true

        val saveStatus = when {
            !isTankValid -> SaveMeasurementStatus.INVALID_TANK_CAPACITY
            calibrationSummary.isCalibrationComplete -> SaveMeasurementStatus.CALIBRATION_COMPLETE
            clampedBars == 0 -> SaveMeasurementStatus.INVALID_LEVEL
            clampedBars == TOTAL_BARS -> SaveMeasurementStatus.FULL_TANK_REFERENCE
            isSelectedCalibrated -> SaveMeasurementStatus.LEVEL_ALREADY_CALIBRATED
            else -> SaveMeasurementStatus.READY_TO_SAVE
        }

        val saveMessage = resolveSaveMeasurementMessage(saveStatus)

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
            availableFuels = availableFuels,
            canSaveMeasurement = saveStatus == SaveMeasurementStatus.READY_TO_SAVE,
            saveMeasurementStatus = saveStatus,
            saveMeasurementMessage = saveMessage,
            isFullTankReferenceLevel = isFullTankRefLevel,
            hasFullTankConfirmation = calibrationSummary.hasFullTankConfirmation,
            isSelectedLevelCalibrated = isSelectedCalibrated,
            calibratedLevelsCount = calibrationSummary.calibratedLevelsCount,
            isCalibrationCompleteForFuel = calibrationSummary.isCalibrationComplete
        )

        return calculation to calibrationSummary
    }

    fun resolveSaveMeasurementMessage(status: SaveMeasurementStatus): String = when (status) {
        SaveMeasurementStatus.READY_TO_SAVE ->
            "Este nível ainda precisa de uma observação válida para completar a calibração."
        SaveMeasurementStatus.LEVEL_ALREADY_CALIBRATED ->
            "Este nível já está calibrado. Não é necessário salvar uma nova medição."
        SaveMeasurementStatus.CALIBRATION_COMPLETE ->
            "Todos os níveis possuem referências reais. Não é necessário salvar novas medições."
        SaveMeasurementStatus.FULL_TANK_REFERENCE ->
            "Nível 9/9 usa a referência de tanque cheio do veículo. Não é necessário salvar medição."
        SaveMeasurementStatus.INVALID_LEVEL ->
            "Nível 0/9 é inválido para calibração. Selecione um nível entre 1/9 e 8/9."
        SaveMeasurementStatus.INVALID_TANK_CAPACITY ->
            "Configure a capacidade do tanque do veículo antes de salvar uma medição."
    }

    /**
     * Gera chave de idempotência para evitar duplicidade por toque duplo ou recomposição.
     */
    fun buildIdempotencyKey(
        fuelKey: String,
        selectedBars: Int,
        odometerKm: Double?,
        timestampMs: Long
    ): String {
        val odoBucket = odometerKm
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { kotlin.math.round(it * 2.0).toLong().toString() }
            ?: "NO_ODO"
        val timeBucket = (timestampMs.coerceAtLeast(0L)) / DUPLICATE_TAP_WINDOW_MS
        return "$fuelKey|$selectedBars|$odoBucket|$timeBucket"
    }

    /**
     * Proteção contra duplicidade por toque duplo, recomposição ou registro pendente repetido
     * na mesma condição de uso (mesmo combustível, mesmo nível e mesmo hodômetro sem abastecimento intermediário).
     * Permite nova observação quando há mudança real de condição de uso (outro hodômetro ou após abastecimento).
     */
    fun isDuplicateSaveAttempt(
        existingRecords: List<BarAutonomySimulationRecord>,
        fuelKey: String,
        selectedBars: Int,
        odometerKm: Double?,
        timestampMs: Long,
        activeFuelEntries: List<FuelEntryEntity> = emptyList()
    ): Boolean {
        val cleanOdo = odometerKm?.takeIf { it.isFinite() && it > 0.0 }
        val candidateKey = buildIdempotencyKey(fuelKey, selectedBars, cleanOdo, timestampMs)
        val validEntries = activeFuelEntries.filter { it.deletedAt == null }

        return existingRecords.any { rec ->
            if (rec.fuelKey != fuelKey || rec.selectedBars != selectedBars) return@any false

            // 1. Toque duplo / recomposição na janela curta (15s) ou mesma chave de idempotência
            if (abs(timestampMs - rec.timestampMs) <= DUPLICATE_TAP_WINDOW_MS) return@any true
            if (rec.idempotencyKey != null && rec.idempotencyKey == candidateKey) return@any true

            // 2. Mesma observação ainda pendente no mesmo hodômetro sem nenhum abastecimento no intervalo
            if (rec.associatedRefuelId == null && cleanOdo != null && rec.odometerKm != null && rec.odometerKm > 0.0) {
                val sameOdometer = abs(cleanOdo - rec.odometerKm) <= ODOMETER_SEQUENCE_TOLERANCE_KM
                if (sameOdometer) {
                    val minTs = minOf(rec.timestampMs, timestampMs)
                    val maxTs = maxOf(rec.timestampMs, timestampMs)
                    val hadRefuelBetween = validEntries.any { entry ->
                        entry.timestamp in minTs..maxTs
                    }
                    if (!hadRefuelBetween) return@any true
                }
            }
            false
        }
    }

    /**
     * Cria um novo registro de simulação salvo a partir do estado atual calculado.
     */
    fun createSimulationRecord(
        calc: BarAutonomyCalculationResult,
        timestampMs: Long = System.currentTimeMillis(),
        id: String = UUID.randomUUID().toString(),
        odometerKm: Double? = null
    ): BarAutonomySimulationRecord {
        val safeOdo = odometerKm?.takeIf { it.isFinite() && it > 0.0 }
        val clampedBars = calc.selectedBars.coerceIn(0, TOTAL_BARS)
        return BarAutonomySimulationRecord(
            id = id,
            timestampMs = timestampMs,
            fuelName = calc.fuelName,
            fuelKey = calc.fuelKey,
            selectedBars = clampedBars,
            tankCapacityLiters = calc.tankCapacityLiters,
            initialEstimatedLiters = calc.initialEstimatedLiters,
            avgConsumptionKmPerLiter = calc.historicalAvgKmPerLiter,
            estimatedAutonomyKm = calc.estimatedAutonomyKm,
            status = SimulationCalibrationStatus.AGUARDANDO,
            odometerKm = safeOdo,
            idempotencyKey = buildIdempotencyKey(calc.fuelKey, clampedBars, safeOdo, timestampMs)
        )
    }

    /**
     * Avalia associação automática flexível e segura entre observações pendentes (níveis 1/9..8/9)
     * e abastecimentos reais completos posteriores.
     *
     * Regras:
     * - Apenas níveis 1/9..8/9 (0/9 é inválido; 9/9 é referência de tanque cheio).
     * - Apenas abastecimentos completos (isFullTank == true), mesmo combustível, sem abastecimento intermediário.
     * - Considera hodômetro + sequência cronológica (não depende apenas de janela fixa de tempo).
     * - Um único abastecimento completo nunca calibra múltiplos níveis: associa somente a observação
     *   válida mais recente quando a progressão é inequívoca (ex.: 6/9 -> 5/9 -> tanque cheio calibra apenas 5/9).
     * - Rejeita ambiguidades reais (leituras conflitantes/rajadas sem progressão confiável) e revalida vínculos
     *   se o abastecimento real foi excluído ou editado.
     */
    fun reconcileAutoAssociations(
        savedRecords: List<BarAutonomySimulationRecord>,
        fuelEntries: List<FuelEntryEntity>,
        currentTankCapacityLiters: Double? = null
    ): AutoAssociationResult {
        val activeRefuels = fuelEntries
            .filter { it.deletedAt == null && it.liters.isFinite() && it.liters > 0.0 }
            .sortedWith(compareBy<FuelEntryEntity> { it.timestamp }.thenBy { it.id })
        val activeRefuelsById = activeRefuels.associateBy { it.id }
        val activeRefuelsBySyncUuid = activeRefuels
            .filter { it.syncUuid.isNotBlank() }
            .associateBy { it.syncUuid.trim().lowercase(java.util.Locale.US) }

        val skipAutoReassociationIds = mutableSetOf<String>()

        // 1. Sanitiza e re-vincula associações existentes priorizando syncUuid (identidade estável entre restaurações)
        val sanitized = savedRecords.map { rec ->
            val rawSyncUuid = rec.associatedRefuelSyncUuid?.trim()?.takeIf { it.isNotBlank() }
            val refId = rec.associatedRefuelId
            if (rawSyncUuid == null && refId == null) {
                return@map rec
            }

            if (rec.selectedBars !in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX) {
                skipAutoReassociationIds.add(rec.id)
                return@map rec.clearAssociation()
            }

            val linkedRefuel: FuelEntryEntity? = if (rawSyncUuid != null) {
                // PRIORIDADE 1 (syncUuid): busca exclusiva por UUID estável.
                // REGRA CRÍTICA: nunca faz fallback para ID numérico local quando o syncUuid não é encontrado.
                activeRefuelsBySyncUuid[rawSyncUuid.lowercase(java.util.Locale.US)]
            } else {
                // PRIORIDADE 2 (legado sem syncUuid): aceita ID local apenas se a correspondência for confiável e livre de colisão.
                val candidate = refId?.let { activeRefuelsById[it] }
                if (candidate != null && isReliableLegacyRefuelMatch(rec, candidate, activeRefuels)) {
                    candidate
                } else {
                    null
                }
            }

            if (linkedRefuel == null) {
                // Evita re-associação automática precipitada no mesmo ciclo (ex.: colisão de ID numérico após restauração)
                skipAutoReassociationIds.add(rec.id)
                return@map rec.clearAssociation()
            }

            val linkedFuelKey = ChartsAdvancedAnalytics.fuelKey(
                ChartsAdvancedAnalytics.normalizeFuelName(linkedRefuel.fuelType)
            )
            if (!linkedRefuel.isFullTank || linkedFuelKey != rec.fuelKey) {
                skipAutoReassociationIds.add(rec.id)
                return@map rec.clearAssociation()
            }

            val recomputedObserved = computeObservedRemainingVolume(
                tankCapacityLiters = rec.tankCapacityLiters,
                refuelLiters = linkedRefuel.liters,
                selectedBars = rec.selectedBars,
                strictExtremesCheck = false
            )
            if (recomputedObserved == null) {
                skipAutoReassociationIds.add(rec.id)
                return@map rec.clearAssociation()
            }

            val resolvedSyncUuid = linkedRefuel.syncUuid.takeIf { it.isNotBlank() } ?: rawSyncUuid
            val idChanged = rec.associatedRefuelId != linkedRefuel.id
            val syncUuidChanged = rec.associatedRefuelSyncUuid != resolvedSyncUuid
            val litersChanged = rec.associatedRefuelLiters == null ||
                abs(linkedRefuel.liters - rec.associatedRefuelLiters) > 0.001
            val tsChanged = rec.associatedRefuelTimestampMs != linkedRefuel.timestamp
            val observedChanged = rec.observedLiters == null ||
                abs(recomputedObserved - rec.observedLiters) > 0.001

            if (idChanged || syncUuidChanged || litersChanged || tsChanged || observedChanged) {
                rec.copy(
                    associatedRefuelId = linkedRefuel.id,
                    associatedRefuelTimestampMs = linkedRefuel.timestamp,
                    associatedRefuelLiters = linkedRefuel.liters,
                    associatedRefuelSyncUuid = resolvedSyncUuid,
                    observedLiters = recomputedObserved
                )
            } else {
                rec
            }
        }

        val alreadyUsedRefuelIds = sanitized
            .mapNotNull { it.associatedRefuelId }
            .toMutableSet()
        val alreadyUsedRefuelUuids = sanitized
            .mapNotNull { it.associatedRefuelSyncUuid?.trim()?.lowercase(java.util.Locale.US)?.takeIf { u -> u.isNotBlank() } }
            .toMutableSet()

        val matchedRefuelBySimId = mutableMapOf<String, FuelEntryEntity>()
        val ambiguousPendingIds = mutableSetOf<String>()

        // 2. Avalia cada abastecimento completo disponível em ordem cronológica (1 abastecimento -> no máximo 1 nível)
        activeRefuels
            .filter { refuel ->
                val normUuid = refuel.syncUuid.trim().lowercase(java.util.Locale.US)
                refuel.isFullTank &&
                    refuel.id !in alreadyUsedRefuelIds &&
                    (normUuid.isBlank() || normUuid !in alreadyUsedRefuelUuids)
            }
            .forEach { refuel ->
                val refuelKey = ChartsAdvancedAnalytics.fuelKey(
                    ChartsAdvancedAnalytics.normalizeFuelName(refuel.fuelType)
                )

                val preRefuelPending = sanitized.filter { sim ->
                    sim.associatedRefuelId == null &&
                        sim.associatedRefuelSyncUuid.isNullOrBlank() &&
                        sim.id !in skipAutoReassociationIds &&
                        sim.id !in matchedRefuelBySimId &&
                        !sim.blockAutoAssociation &&
                        sim.fuelKey == refuelKey &&
                        sim.selectedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX &&
                        sim.tankCapacityLiters.isFinite() &&
                        sim.tankCapacityLiters > 0.0 &&
                        refuel.timestamp >= sim.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS &&
                        activeRefuels.none { other ->
                            other.id != refuel.id &&
                                other.timestamp >= sim.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS &&
                                other.timestamp <= refuel.timestamp
                        }
                }
                if (preRefuelPending.isEmpty()) return@forEach

                val validCandidates = preRefuelPending.filter { sim ->
                    isObservationValidForAutoRefuel(sim, refuel)
                }
                if (validCandidates.isEmpty()) return@forEach

                val winner: BarAutonomySimulationRecord? = if (validCandidates.size == 1) {
                    validCandidates.first()
                } else {
                    val orderedDesc = validCandidates.sortedWith(
                        compareByDescending<BarAutonomySimulationRecord> { it.timestampMs }
                            .thenByDescending { it.odometerKm ?: Double.NEGATIVE_INFINITY }
                    )
                    val latest = orderedDesc[0]
                    val previous = orderedDesc[1]
                    if (isUnambiguousLatestCandidate(latest = latest, previous = previous)) {
                        latest
                    } else {
                        validCandidates.forEach { ambiguousPendingIds.add(it.id) }
                        null
                    }
                }

                if (winner != null) {
                    matchedRefuelBySimId[winner.id] = refuel
                    alreadyUsedRefuelIds.add(refuel.id)
                    refuel.syncUuid.trim().lowercase(java.util.Locale.US)
                        .takeIf { it.isNotBlank() }
                        ?.let { alreadyUsedRefuelUuids.add(it) }
                }
            }

        val newlyAssociatedIds = mutableSetOf<String>()
        val updated = sanitized.map { rec ->
            val matchedRefuel = matchedRefuelBySimId[rec.id]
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
                        associatedRefuelSyncUuid = matchedRefuel.syncUuid.takeIf { it.isNotBlank() },
                        observedLiters = observed,
                        associationMode = CalibrationAssociationMode.AUTOMATIC,
                        associationJustification = "Associação automática confiável com abastecimento completo posterior."
                    )
                } else {
                    rec
                }
            } else {
                rec
            }
        }

        val finalized = applyCalibrationStatuses(updated, currentTankCapacityLiters = currentTankCapacityLiters)
        return AutoAssociationResult(
            updatedRecords = finalized,
            newlyAssociatedIds = newlyAssociatedIds,
            ambiguousPendingIds = ambiguousPendingIds
        )
    }

    /**
     * Valida correspondência confiável para registros legados que não possuem `associatedRefuelSyncUuid`.
     * Verifica combustível, tanque cheio, ordem cronológica, proximidade de data/hora, litros,
     * coerência de hodômetro e ausência de outro abastecimento competidor mais aderente.
     */
    private fun isReliableLegacyRefuelMatch(
        rec: BarAutonomySimulationRecord,
        candidate: FuelEntryEntity,
        activeRefuels: List<FuelEntryEntity>
    ): Boolean {
        if (!candidate.isFullTank) return false
        val candidateFuelKey = ChartsAdvancedAnalytics.fuelKey(
            ChartsAdvancedAnalytics.normalizeFuelName(candidate.fuelType)
        )
        if (candidateFuelKey != rec.fuelKey) return false
        if (candidate.timestamp < rec.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS) return false

        val simOdo = rec.odometerKm?.takeIf { it.isFinite() && it > 0.0 }
        val refOdo = candidate.odometer.takeIf { it.isFinite() && it > 0.0 }
        if (simOdo != null && refOdo != null) {
            if (refOdo < simOdo - ODOMETER_SEQUENCE_TOLERANCE_KM) return false
            if (rec.associationMode != CalibrationAssociationMode.MANUAL &&
                (refOdo - simOdo) > MAX_AUTO_ASSOCIATION_ODOMETER_DRIFT_KM
            ) {
                return false
            }
        }

        val savedTs = rec.associatedRefuelTimestampMs
        val savedLiters = rec.associatedRefuelLiters
        if (savedTs == null && savedLiters == null) {
            // Sem metadados mínimos do abastecimento original para descartar colisão de ID
            return false
        }

        val tsDiffMs = if (savedTs != null) abs(candidate.timestamp - savedTs) else null
        val litersDiff = if (savedLiters != null) abs(candidate.liters - savedLiters) else null

        if (tsDiffMs != null && tsDiffMs > LEGACY_TIMESTAMP_DRIFT_TOLERANCE_MS) {
            return false
        }
        val exactSameTimestamp = tsDiffMs != null && tsDiffMs <= SAME_MINUTE_CLOCK_TOLERANCE_MS
        if (litersDiff != null && litersDiff > LEGACY_LITERS_COLLISION_TOLERANCE_L && !exactSameTimestamp) {
            return false
        }

        // Proteção contra ambiguidade/colisão: se outro abastecimento completo do mesmo combustível
        // tem aderência igual ou superior ao (timestamp, litros) gravados no registro legado, não assume vínculo.
        if (savedTs != null && !exactSameTimestamp) {
            val competingMatch = activeRefuels.any { other ->
                if (other.id == candidate.id || !other.isFullTank) return@any false
                val otherKey = ChartsAdvancedAnalytics.fuelKey(
                    ChartsAdvancedAnalytics.normalizeFuelName(other.fuelType)
                )
                if (otherKey != rec.fuelKey) return@any false
                if (other.timestamp < rec.timestampMs - SAME_MINUTE_CLOCK_TOLERANCE_MS) return@any false
                val otherTsDiff = abs(other.timestamp - savedTs)
                val otherLitersDiff = savedLiters?.let { abs(other.liters - it) } ?: 0.0
                val candidateLitersDiff = litersDiff ?: 0.0
                otherTsDiff <= LEGACY_TIMESTAMP_DRIFT_TOLERANCE_MS &&
                    otherTsDiff <= (tsDiffMs ?: Long.MAX_VALUE) &&
                    otherLitersDiff <= candidateLitersDiff + 0.001
            }
            if (competingMatch) return false
        }

        return true
    }

    private fun BarAutonomySimulationRecord.clearAssociation(): BarAutonomySimulationRecord = copy(
        status = SimulationCalibrationStatus.AGUARDANDO,
        associatedRefuelId = null,
        associatedRefuelTimestampMs = null,
        associatedRefuelLiters = null,
        associatedRefuelSyncUuid = null,
        observedLiters = null,
        associationMode = CalibrationAssociationMode.NONE,
        associationJustification = null
    )

    private fun isObservationValidForAutoRefuel(
        sim: BarAutonomySimulationRecord,
        refuel: FuelEntryEntity
    ): Boolean {
        val elapsedRaw = refuel.timestamp - sim.timestampMs
        if (elapsedRaw < -SAME_MINUTE_CLOCK_TOLERANCE_MS) return false
        val elapsed = elapsedRaw.coerceAtLeast(0L)

        val observed = computeObservedRemainingVolume(
            tankCapacityLiters = sim.tankCapacityLiters,
            refuelLiters = refuel.liters,
            selectedBars = sim.selectedBars
        ) ?: return false
        if (!observed.isFinite()) return false

        val simOdo = sim.odometerKm?.takeIf { it.isFinite() && it > 0.0 }
        val refuelOdo = refuel.odometer.takeIf { it.isFinite() && it > 0.0 }

        return if (simOdo != null && refuelOdo != null) {
            // Com hodômetro disponível: valida sequência física e proximidade de quilometragem
            if (refuelOdo < simOdo - ODOMETER_SEQUENCE_TOLERANCE_KM) return false
            val deltaKm = (refuelOdo - simOdo).coerceAtLeast(0.0)
            deltaKm <= MAX_AUTO_ASSOCIATION_ODOMETER_DRIFT_KM &&
                elapsed <= AUTO_ASSOCIATION_WITH_ODOMETER_MAX_WINDOW_MS
        } else {
            // Compatibilidade com registros legados sem hodômetro: usa janela temporal conservadora sem fabricar km
            elapsed <= AUTO_ASSOCIATION_MAX_WINDOW_MS
        }
    }

    /**
     * Quando existem múltiplas observações válidas antes do mesmo abastecimento completo:
     * aceita somente a mais recente se houver progressão clara e coerente (sem salto para cima
     * no marcador nem rajada ambígua no mesmo momento/hodômetro).
     */
    private fun isUnambiguousLatestCandidate(
        latest: BarAutonomySimulationRecord,
        previous: BarAutonomySimulationRecord
    ): Boolean {
        if (latest.timestampMs <= previous.timestampMs) return false
        // Sem abastecimento intermediário, o nível de barras não pode subir; subida indica leitura ambígua/conflitante
        if (latest.selectedBars > previous.selectedBars) return false

        val latestOdo = latest.odometerKm?.takeIf { it.isFinite() && it > 0.0 }
        val prevOdo = previous.odometerKm?.takeIf { it.isFinite() && it > 0.0 }
        val hasOdometerProgression = latestOdo != null && prevOdo != null &&
            latestOdo > prevOdo + ODOMETER_SEQUENCE_TOLERANCE_KM

        if (hasOdometerProgression) {
            return true
        }

        // Sem progressão de hodômetro (ex.: registros legados ou mesmo hodômetro): exige separação temporal clara e queda real de barra
        val timeDeltaMs = latest.timestampMs - previous.timestampMs
        val hasClearTemporalAndLevelDrop = timeDeltaMs >= AMBIGUOUS_BURST_WINDOW_MS &&
            latest.selectedBars < previous.selectedBars
        val sameOdometerConflict = latestOdo != null && prevOdo != null &&
            abs(latestOdo - prevOdo) <= ODOMETER_SEQUENCE_TOLERANCE_KM &&
            timeDeltaMs < AMBIGUOUS_BURST_WINDOW_MS

        return hasClearTemporalAndLevelDrop && !sameOdometerConflict
    }

    /**
     * Lista abastecimentos reais elegíveis para associação manual explícita a uma simulação (níveis 1/9..8/9).
     * Exige: abastecimento real não deletado, tanque cheio (isFullTank == true), mesmo combustível,
     * data posterior à simulação e volume observado fisicamente válido.
     */
    fun findManualAssociationCandidates(
        simulation: BarAutonomySimulationRecord,
        fuelEntries: List<FuelEntryEntity>,
        allSavedRecords: List<BarAutonomySimulationRecord>
    ): List<RefuelAssociationCandidate> {
        if (simulation.selectedBars !in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX) {
            return emptyList()
        }
        if (!simulation.tankCapacityLiters.isFinite() || simulation.tankCapacityLiters <= 0.0) {
            return emptyList()
        }
        val usedByOtherSimIds = allSavedRecords
            .filter { it.id != simulation.id }
            .mapNotNull { it.associatedRefuelId }
            .toSet()
        val usedByOtherSimUuids = allSavedRecords
            .filter { it.id != simulation.id }
            .mapNotNull { it.associatedRefuelSyncUuid?.trim()?.lowercase(java.util.Locale.US)?.takeIf { u -> u.isNotBlank() } }
            .toSet()

        val activeEntries = fuelEntries
            .filter { it.deletedAt == null }
            .sortedBy { it.timestamp }

        return activeEntries.mapNotNull { entry ->
            if (!entry.isFullTank) return@mapNotNull null
            val entryNormUuid = entry.syncUuid.trim().lowercase(java.util.Locale.US)
            if (entry.id in usedByOtherSimIds || (entryNormUuid.isNotBlank() && entryNormUuid in usedByOtherSimUuids)) {
                return@mapNotNull null
            }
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

            val simOdo = simulation.odometerKm?.takeIf { it.isFinite() && it > 0.0 }
            val refuelOdo = entry.odometer.takeIf { it.isFinite() && it > 0.0 }
            val invertedOdometer = simOdo != null && refuelOdo != null &&
                refuelOdo < simOdo - ODOMETER_SEQUENCE_TOLERANCE_KM
            val deltaKm = if (simOdo != null && refuelOdo != null && !invertedOdometer) {
                (refuelOdo - simOdo).coerceAtLeast(0.0)
            } else {
                null
            }

            val elapsedHours = elapsedMs / 3_600_000.0
            val warning = when {
                hasIntermediateRefuel -> "Há abastecimento intermediário no período — não recomendado."
                invertedOdometer -> "Hodômetro do abastecimento é menor que o da observação — não recomendado."
                deltaKm != null && deltaKm > MAX_AUTO_ASSOCIATION_ODOMETER_DRIFT_KM ->
                    "Deslocamento de ${String.format(java.util.Locale.US, "%.0f", deltaKm)} km após a leitura; confirme que o volume ainda corresponde."
                elapsedHours > 6.0 -> "Intervalo de ${String.format(java.util.Locale.US, "%.1f", elapsedHours)}h entre leitura e tanque cheio; confirme que não houve consumo relevante no intervalo."
                else -> null
            }

            RefuelAssociationCandidate(
                fuelEntry = entry,
                observedRemainingLiters = observed,
                deltaFromInitialLiters = observed - simulation.initialEstimatedLiters,
                elapsedHours = elapsedHours,
                isEligibleForManual = !hasIntermediateRefuel && !invertedOdometer,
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

        if (target.selectedBars !in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX) {
            return Result.failure(IllegalArgumentException("Apenas níveis entre 1/9 e 8/9 aceitam associação de calibração."))
        }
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
        val refuelNormUuid = refuel.syncUuid.trim().lowercase(java.util.Locale.US)
        val usedByAnother = savedRecords.any { other ->
            other.id != simulationId && (
                other.associatedRefuelId == refuel.id ||
                    (refuelNormUuid.isNotBlank() &&
                        other.associatedRefuelSyncUuid?.trim()?.lowercase(java.util.Locale.US) == refuelNormUuid)
                )
        }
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
            action = if (target.associatedRefuelId == null && target.associatedRefuelSyncUuid.isNullOrBlank()) {
                "ASSOCIACAO_MANUAL"
            } else {
                "REVISAO_ASSOCIACAO"
            },
            previousRefuelId = target.associatedRefuelId,
            newRefuelId = refuel.id,
            justification = cleanJustification,
            previousRefuelSyncUuid = target.associatedRefuelSyncUuid,
            newRefuelSyncUuid = refuel.syncUuid.takeIf { it.isNotBlank() }
        )

        val updated = savedRecords.map { rec ->
            if (rec.id == simulationId) {
                rec.copy(
                    associatedRefuelId = refuel.id,
                    associatedRefuelTimestampMs = refuel.timestamp,
                    associatedRefuelLiters = refuel.liters,
                    associatedRefuelSyncUuid = refuel.syncUuid.takeIf { it.isNotBlank() },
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
            justification = cleanJustification,
            previousRefuelSyncUuid = target.associatedRefuelSyncUuid,
            newRefuelSyncUuid = null
        )
        val updated = savedRecords.map { rec ->
            if (rec.id == simulationId) {
                rec.copy(
                    status = SimulationCalibrationStatus.AGUARDANDO,
                    associatedRefuelId = null,
                    associatedRefuelTimestampMs = null,
                    associatedRefuelLiters = null,
                    associatedRefuelSyncUuid = null,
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
     * - Valida individualmente os 8 níveis calibráveis (1/9..8/9).
     * - Barra 9/9 atua como referência de tanque cheio (capacidade atual do veículo) e não entra na contagem 8/8.
     * - Aplica média ponderada robusta (peso temporal 0.88^idade × peso anti-outlier Huber/MAD)
     *   e regressão isotônica ponderada (PAVA) exclusivamente sobre os níveis observados.
     * - Quando todos os 8 níveis (1/9..8/9) possuem referência real válida, conclui automaticamente a calibração.
     */
    fun buildFuelCalibrationSummary(
        fuelName: String,
        fuelKey: String,
        tankCapacityLiters: Double,
        savedRecords: List<BarAutonomySimulationRecord>,
        fuelEntries: List<FuelEntryEntity> = emptyList()
    ): FuelCalibrationSummary {
        val safeTank = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val fuelRecords = savedRecords
            .filter { rec ->
                rec.fuelKey == fuelKey &&
                    rec.observedLiters != null &&
                    rec.associatedRefuelId != null &&
                    rec.selectedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX &&
                    (safeTank <= 0.0 || abs(rec.tankCapacityLiters - safeTank) <= TANK_CAPACITY_COMPATIBILITY_TOLERANCE_L)
            }
            .sortedBy { it.timestampMs }

        val obsByLevel = fuelRecords.groupBy { it.selectedBars }

        val rawObservedLevels = mutableListOf<RawLevelStats>()
        for (level in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX) {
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

        // Regressão isotônica ponderada (PAVA) somente sobre os níveis calibráveis (1..8) com observação real
        val monotonicMap = applyWeightedPava(rawObservedLevels, safeTank)

        val levels = (1..TOTAL_BARS).map { level ->
            val initial = calculateInitialVolumeLiters(level, safeTank)
            if (level == TOTAL_BARS) {
                // Barra 9/9 é referência de tanque cheio (capacidade atual), nunca nível de calibração residual individual
                BarLevelCalibration(
                    barLevel = level,
                    initialEstimatedLiters = initial,
                    learnedLiters = null,
                    deltaFromInitialLiters = null,
                    validObservationsCount = 0,
                    outlierCount = 0,
                    spreadLiters = null,
                    isConsolidated = false,
                    isCalibrated = false
                )
            } else {
                val raw = rawObservedLevels.firstOrNull { it.level == level }
                val learned = monotonicMap[level]
                val delta = if (learned != null) learned - initial else null
                val isLevelCalibrated = raw != null && raw.count >= MIN_OBSERVATIONS_LEVEL_CONSOLIDATED && learned != null
                BarLevelCalibration(
                    barLevel = level,
                    initialEstimatedLiters = initial,
                    learnedLiters = learned,
                    deltaFromInitialLiters = delta,
                    validObservationsCount = raw?.count ?: 0,
                    outlierCount = raw?.outlierCount ?: 0,
                    spreadLiters = raw?.spread,
                    isConsolidated = isLevelCalibrated,
                    isCalibrated = isLevelCalibrated
                )
            }
        }

        val calibratableLevels = levels.filter { it.barLevel in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX }
        val totalValidObs = calibratableLevels.sumOf { it.validObservationsCount }
        val calibratedLevelsCount = calibratableLevels.count { it.isCalibrated }
        val isCalibrationComplete = calibratedLevelsCount == REQUIRED_CALIBRATED_LEVELS

        val hasFullTankConfirmation = fuelEntries.any { entry ->
            entry.deletedAt == null &&
                entry.isFullTank &&
                entry.liters.isFinite() &&
                entry.liters > 0.0 &&
                ChartsAdvancedAnalytics.fuelKey(ChartsAdvancedAnalytics.normalizeFuelName(entry.fuelType)) == fuelKey
        }

        val ambiguousCount = countAmbiguousPendingForFuel(
            fuelKey = fuelKey,
            savedRecords = savedRecords,
            fuelEntries = fuelEntries
        )

        val confidenceStatus = when {
            calibratedLevelsCount == 0 -> CalibrationConfidenceStatus.INICIAL
            isCalibrationComplete -> CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA
            else -> CalibrationConfidenceStatus.EM_APRENDIZADO
        }

        val explanation = when (confidenceStatus) {
            CalibrationConfidenceStatus.INICIAL ->
                "Sem observações reais vinculadas para $fuelName. Usando estimativa proporcional inicial."
            CalibrationConfidenceStatus.EM_APRENDIZADO ->
                "$calibratedLevelsCount/$REQUIRED_CALIBRATED_LEVELS níveis calibrados com referências reais ($totalValidObs observação(ões)) para $fuelName."
            CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA ->
                "Todos os níveis possuem referências reais. Não é necessário salvar novas medições."
        }

        return FuelCalibrationSummary(
            fuelName = fuelName,
            fuelKey = fuelKey,
            tankCapacityLiters = safeTank,
            confidenceStatus = confidenceStatus,
            totalValidObservations = totalValidObs,
            calibratedLevelsCount = calibratedLevelsCount,
            levels = levels,
            statusExplanation = explanation,
            requiredLevelsCount = REQUIRED_CALIBRATED_LEVELS,
            isCalibrationComplete = isCalibrationComplete,
            hasFullTankConfirmation = hasFullTankConfirmation,
            ambiguousPendingCount = ambiguousCount
        )
    }

    private fun countAmbiguousPendingForFuel(
        fuelKey: String,
        savedRecords: List<BarAutonomySimulationRecord>,
        fuelEntries: List<FuelEntryEntity>
    ): Int {
        val pending = savedRecords
            .filter {
                it.fuelKey == fuelKey &&
                    it.associatedRefuelId == null &&
                    !it.blockAutoAssociation &&
                    it.selectedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX
            }
            .sortedBy { it.timestampMs }

        if (pending.size < 2) return 0

        val activeEntries = fuelEntries.filter { it.deletedAt == null }.sortedBy { it.timestamp }
        val ambiguousIds = mutableSetOf<String>()

        for (i in 1 until pending.size) {
            val prev = pending[i - 1]
            val curr = pending[i]
            val hasRefuelBetween = activeEntries.any { r ->
                r.timestamp >= prev.timestampMs && r.timestamp <= curr.timestampMs
            }
            if (!hasRefuelBetween && !isUnambiguousLatestCandidate(latest = curr, previous = prev)) {
                ambiguousIds.add(prev.id)
                ambiguousIds.add(curr.id)
            }
        }
        return ambiguousIds.size
    }

    /**
     * Constrói o estado determinístico do guia interativo passo a passo de calibração,
     * acompanhando a validação individual dos 8 níveis calibráveis (1/9..8/9).
     */
    fun buildCalibrationGuidance(
        summary: FuelCalibrationSummary,
        historyForFuel: List<EnrichedBarSimulationItem>,
        selectedBars: Int,
        calculation: BarAutonomyCalculationResult? = null
    ): BarCalibrationGuidance {
        val clampedBars = selectedBars.coerceIn(0, TOTAL_BARS)
        val totalObs = summary.totalValidObservations.coerceAtLeast(0)
        val calLevels = summary.calibratedLevelsCount.coerceIn(0, REQUIRED_CALIBRATED_LEVELS)

        val remainingLevels = (REQUIRED_CALIBRATED_LEVELS - calLevels).coerceAtLeast(0)
        val isComplete = summary.isCalibrationComplete

        val pendingItems = historyForFuel.filter {
            it.record.associatedRefuelId == null &&
                it.record.selectedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX
        }
        val pendingCount = pendingItems.size
        val latestPendingId = pendingItems.maxByOrNull { it.record.timestampMs }?.record?.id

        val activeStep = when {
            isComplete -> CalibrationWizardStep.STEP_4_FULLY_CALIBRATED
            pendingCount > 0 -> CalibrationWizardStep.STEP_2_REFUEL_FULL_TANK
            calLevels > 0 -> CalibrationWizardStep.STEP_3_CONSOLIDATE_LEVELS
            else -> CalibrationWizardStep.STEP_1_SELECT_AND_SAVE
        }

        // Sugere apenas níveis calibráveis pendentes (1..8) sem exigir ordem obrigatória
        val recommendedPriority = listOf(4, 2, 6, 3, 5, 7, 1, 8)
        val obsByLevel = summary.levels.associate { it.barLevel to it.validObservationsCount }
        val suggestedLevel = recommendedPriority.firstOrNull { (obsByLevel[it] ?: 0) == 0 } ?: 4

        val selectedLevelObs = if (clampedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX) {
            obsByLevel[clampedBars] ?: 0
        } else {
            0
        }
        val selectedLevelRemaining = if (clampedBars in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX && selectedLevelObs == 0) 1 else 0

        val progress = if (isComplete) {
            1f
        } else {
            (calLevels.toFloat() / REQUIRED_CALIBRATED_LEVELS.toFloat()).coerceIn(0f, 0.99f)
        }

        val fallbackSaveStatus = when {
            summary.tankCapacityLiters <= 0.0 -> SaveMeasurementStatus.INVALID_TANK_CAPACITY
            isComplete -> SaveMeasurementStatus.CALIBRATION_COMPLETE
            clampedBars == 0 -> SaveMeasurementStatus.INVALID_LEVEL
            clampedBars == TOTAL_BARS -> SaveMeasurementStatus.FULL_TANK_REFERENCE
            selectedLevelObs > 0 -> SaveMeasurementStatus.LEVEL_ALREADY_CALIBRATED
            else -> SaveMeasurementStatus.READY_TO_SAVE
        }
        val effectiveSaveStatus = calculation?.saveMeasurementStatus ?: fallbackSaveStatus
        val effectiveCanSave = calculation?.canSaveMeasurement ?: (effectiveSaveStatus == SaveMeasurementStatus.READY_TO_SAVE)
        val effectiveSaveMsg = calculation?.saveMeasurementMessage?.ifBlank { null }
            ?: resolveSaveMeasurementMessage(effectiveSaveStatus)

        return BarCalibrationGuidance(
            fuelName = summary.fuelName,
            activeStep = activeStep,
            completedFullTankObservations = totalObs,
            requiredTotalObservations = REQUIRED_CALIBRATED_LEVELS,
            remainingObservationsForConsolidation = remainingLevels,
            calibratedLevelsCount = calLevels,
            requiredDistinctLevels = REQUIRED_CALIBRATED_LEVELS,
            remainingDistinctLevelsForConsolidation = remainingLevels,
            minimumRemainingFullTankEntries = remainingLevels,
            pendingSimulationsCount = pendingCount,
            latestPendingSimulationId = latestPendingId,
            hasAmbiguousPendingSimulations = summary.ambiguousPendingCount > 0,
            suggestedNextBarLevel = suggestedLevel,
            selectedBarLevel = clampedBars,
            selectedLevelObservations = selectedLevelObs,
            selectedLevelRemainingToConsolidate = selectedLevelRemaining,
            overallProgressFraction = progress,
            isFullyCalibrated = isComplete,
            canSaveSelectedLevel = effectiveCanSave,
            saveStatus = effectiveSaveStatus,
            saveStatusMessage = effectiveSaveMsg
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
        records: List<BarAutonomySimulationRecord>,
        currentTankCapacityLiters: Double? = null
    ): List<BarAutonomySimulationRecord> {
        val fuelKeys = records.map { it.fuelKey }.distinct()
        val summariesByKey = fuelKeys.associateWith { key ->
            val sample = records.first { it.fuelKey == key }
            val effectiveTank = currentTankCapacityLiters
                ?.takeIf { it.isFinite() && it > 0.0 }
                ?: sample.tankCapacityLiters
            buildFuelCalibrationSummary(
                fuelName = sample.fuelName,
                fuelKey = key,
                tankCapacityLiters = effectiveTank,
                savedRecords = records
            )
        }

        return records.map { rec ->
            if (rec.observedLiters == null || rec.associatedRefuelId == null ||
                rec.selectedBars !in CALIBRATABLE_BARS_MIN..CALIBRATABLE_BARS_MAX
            ) {
                rec.copy(status = SimulationCalibrationStatus.AGUARDANDO)
            } else {
                val summary = summariesByKey[rec.fuelKey]
                val levelCal = summary?.levels?.firstOrNull { it.barLevel == rec.selectedBars }
                val newStatus = if (levelCal?.isCalibrated == true) {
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
        val activeFuelEntries = fuelEntries.filter { it.deletedAt == null }
        val entriesById = activeFuelEntries.associateBy { it.id }
        val entriesBySyncUuid = activeFuelEntries
            .filter { it.syncUuid.isNotBlank() }
            .associateBy { it.syncUuid.trim().lowercase(java.util.Locale.US) }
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
            val refuel = rec.associatedRefuelSyncUuid?.trim()?.takeIf { it.isNotBlank() }?.let { uuid ->
                entriesBySyncUuid[uuid.lowercase(java.util.Locale.US)]
            } ?: if (rec.associatedRefuelSyncUuid.isNullOrBlank()) {
                rec.associatedRefuelId?.let { entriesById[it] }
            } else {
                null
            }
            val refuelSummary = refuel?.let {
                "Tanque cheio • ${String.format(java.util.Locale.US, "%.1f", it.liters)} L"
            } ?: rec.associatedRefuelLiters?.let {
                "Tanque cheio • ${String.format(java.util.Locale.US, "%.1f", it)} L"
            }
            val effectiveStatus = when {
                obs == null || (rec.associatedRefuelId == null && rec.associatedRefuelSyncUuid.isNullOrBlank()) ->
                    SimulationCalibrationStatus.AGUARDANDO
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
                rec.odometerKm?.takeIf { it.isFinite() && it > 0.0 }?.let { put("odometerKm", it) }
                rec.associatedRefuelSyncUuid?.takeIf { it.isNotBlank() }?.let { put("associatedRefuelSyncUuid", it) }
                rec.idempotencyKey?.takeIf { it.isNotBlank() }?.let { put("idempotencyKey", it) }
                val revArr = JSONArray()
                rec.revisionHistory.forEach { rev ->
                    revArr.put(
                        JSONObject().apply {
                            put("timestampMs", rev.timestampMs)
                            put("action", rev.action)
                            rev.previousRefuelId?.let { put("previousRefuelId", it) }
                            rev.newRefuelId?.let { put("newRefuelId", it) }
                            rev.previousRefuelSyncUuid?.takeIf { it.isNotBlank() }?.let { put("previousRefuelSyncUuid", it) }
                            rev.newRefuelSyncUuid?.takeIf { it.isNotBlank() }?.let { put("newRefuelSyncUuid", it) }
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

    /**
     * Decodificação estrita para validação de backup/restauração: falha explicitamente se o JSON
     * estiver malformado ou contiver registros corrompidos, evitando descarte silencioso.
     */
    fun decodeRecordsFromJsonStrict(raw: String?): Result<List<BarAutonomySimulationRecord>> {
        if (raw.isNullOrBlank()) return Result.success(emptyList())
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<BarAutonomySimulationRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i)
                    ?: return Result.failure(IllegalArgumentException("Registro de calibração #$i inválido (não é objeto JSON)."))
                val parsed = parseRecordJsonObject(obj)
                    ?: return Result.failure(IllegalArgumentException("Registro de calibração #$i corrompido ou com campos obrigatórios inválidos."))
                list.add(parsed)
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Histórico de calibração das 9 barras inválido: ${e.message}", e))
        }
    }

    fun decodeRecordsFromJson(raw: String?): List<BarAutonomySimulationRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<BarAutonomySimulationRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val parsed = parseRecordJsonObject(obj) ?: continue
                list.add(parsed)
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseRecordJsonObject(obj: JSONObject): BarAutonomySimulationRecord? {
        val id = obj.optString("id", "").trim()
        val ts = obj.optLong("timestampMs", 0L)
        val fuelName = obj.optString("fuelName", "").trim()
        val fuelKey = if (obj.has("fuelKey") && !obj.isNull("fuelKey")) {
            obj.optString("fuelKey", "").trim().ifBlank { ChartsAdvancedAnalytics.fuelKey(fuelName) }
        } else {
            ChartsAdvancedAnalytics.fuelKey(fuelName)
        }
        val bars = obj.optInt("selectedBars", -1)
        val tank = obj.optDouble("tankCapacityLiters", Double.NaN)
        val initialL = obj.optDouble("initialEstimatedLiters", Double.NaN)
        if (id.isBlank() || ts <= 0L || fuelName.isBlank() || bars !in 0..TOTAL_BARS || !tank.isFinite() || !initialL.isFinite()) {
            return null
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
        val odometerKm = if (obj.has("odometerKm") && !obj.isNull("odometerKm")) {
            obj.optDouble("odometerKm", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
        } else null
        val assocSyncUuid = if (obj.has("associatedRefuelSyncUuid") && !obj.isNull("associatedRefuelSyncUuid")) {
            obj.optString("associatedRefuelSyncUuid", "").takeIf { it.isNotBlank() }
        } else null
        val idempotencyKey = if (obj.has("idempotencyKey") && !obj.isNull("idempotencyKey")) {
            obj.optString("idempotencyKey", "").takeIf { it.isNotBlank() }
        } else null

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
                            justification = rJust,
                            previousRefuelSyncUuid = if (rObj.has("previousRefuelSyncUuid") && !rObj.isNull("previousRefuelSyncUuid")) {
                                rObj.optString("previousRefuelSyncUuid", "").takeIf { it.isNotBlank() }
                            } else null,
                            newRefuelSyncUuid = if (rObj.has("newRefuelSyncUuid") && !rObj.isNull("newRefuelSyncUuid")) {
                                rObj.optString("newRefuelSyncUuid", "").takeIf { it.isNotBlank() }
                            } else null
                        )
                    )
                }
            }
        }

        return BarAutonomySimulationRecord(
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
            revisionHistory = revisions,
            odometerKm = odometerKm,
            associatedRefuelSyncUuid = assocSyncUuid,
            idempotencyKey = idempotencyKey
        )
    }
}
