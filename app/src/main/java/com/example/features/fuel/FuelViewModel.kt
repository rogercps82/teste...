package com.example.features.fuel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupManager
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsDomainUtils
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.domain.model.FuelSmartSimulatorEngine
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.RefuelFrequencyEngine
import com.example.domain.model.RefuelFrequencyReport
import com.example.domain.model.Vehicle
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.Locale

class FuelViewModel(
    private val fuelRepository: FuelRepository,
    private val vehicleRepository: VehicleRepository,
    @Suppress("unused") private val preferencesManager: PreferencesManager? = null,
    private val onFuelUpdated: () -> Unit = {},
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    class Factory(
        private val fuelRepository: FuelRepository,
        private val vehicleRepository: VehicleRepository,
        private val preferencesManager: PreferencesManager? = null,
        private val onFuelUpdated: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FuelViewModel(fuelRepository, vehicleRepository, preferencesManager, onFuelUpdated) as T
        }
    }

    private val _uiState = MutableStateFlow(FuelUiState())
    val uiState: StateFlow<FuelUiState> = _uiState.asStateFlow()
    private val writeMutex = Mutex()
    private var lastSyncedEntryId: Long? = null
    private var hasManualFormFuelSelection: Boolean = false
    private var lastSyncedVehicleOdometer: Double? = null
    private var hasManualFormOdometerEdit: Boolean = false
    private var hasManualFormDateTimeEdit: Boolean = false
    private var nextTransferSequenceId: Long = 1L
    private var lastAppliedTransferId: Long? = null
    private var activeTransferredOdometerText: String? = null
    private var hasUserChangedBarSelection: Boolean = false
    private var hasLoadedFuelEntriesFromDb: Boolean = false
    private val barSimulationsWriteMutex = Mutex()

    companion object {
        private val ptBrThousandsRegex = Regex("^\\d{1,3}(\\.\\d{3})+$")
        private val kmSuffixRegex = Regex("(?i)\\s*km$")

        /**
         * Interpreta entradas de odômetro preservando precisão exata:
         * - "25430" -> 25430.0
         * - "25.430" (separador de milhar pt-BR) -> 25430.0
         * - "25.430,5" -> 25430.5
         * - "25430,5" / "25430.5" -> 25430.5
         */
        fun parseOdometerInput(raw: String): Double? {
            val cleaned = raw
                .trim()
                .replace(kmSuffixRegex, "")
                .replace(" ", "")
                .trim()
            if (cleaned.isEmpty()) return null

            val normalized = when {
                cleaned.contains('.') && cleaned.contains(',') -> {
                    cleaned.replace(".", "").replace(",", ".")
                }
                cleaned.contains(',') -> {
                    cleaned.replace(",", ".")
                }
                ptBrThousandsRegex.matches(cleaned) -> {
                    cleaned.replace(".", "")
                }
                else -> cleaned
            }
            return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
        }

        /**
         * Formata o odômetro sem arredondamentos indevidos (preserva decimais quando existirem
         * e evita sufixo ".0" em valores inteiros). Se o usuário digitou um formato válido equivalente
         * (ex.: "25.430" ou "25430,5"), preserva a representação limpa informada.
         */
        fun formatExactOdometer(value: Double, rawPreferred: String? = null): String {
            if (!value.isFinite()) return ""
            val trimmedPreferred = rawPreferred
                ?.trim()
                ?.replace(kmSuffixRegex, "")
                ?.trim()
            if (!trimmedPreferred.isNullOrEmpty()) {
                val parsedPreferred = parseOdometerInput(trimmedPreferred)
                if (parsedPreferred != null && kotlin.math.abs(parsedPreferred - value) < 1e-6) {
                    return trimmedPreferred
                }
            }
            return BigDecimal.valueOf(value)
                .stripTrailingZeros()
                .toPlainString()
        }
    }

    private fun resolvePreferredFormFuel(
        lastEntry: FuelEntryEntity?,
        vehicleFuelType: String?
    ): Pair<String, String> {
        val lastFuel = lastEntry?.fuelType?.trim().orEmpty()
        if (lastFuel.isNotEmpty()) {
            val matchedStandard = FuelTypeCatalog.selectorOptions.firstOrNull {
                !it.equals(FuelTypeCatalog.OUTROS, ignoreCase = true) && it.equals(lastFuel, ignoreCase = true)
            }
            return if (matchedStandard != null) {
                matchedStandard to ""
            } else {
                FuelTypeCatalog.OUTROS to lastFuel
            }
        }
        return FuelTypeCatalog.resolveFormDefault(vehicleFuelType) to ""
    }

    init {
        if (preferencesManager != null) {
            viewModelScope.launch {
                var wasRestoring = false
                BackupManager.isRestoreInProgress.collect { restoring ->
                    if (wasRestoring && !restoring) {
                        // Restauração finalizada: recarrega seleção e histórico já reconciliados pelo BackupManager
                        hasUserChangedBarSelection = false
                        val (savedBars, savedFuel) = runCatching {
                            preferencesManager.barAutonomyLastSelection.first()
                        }.getOrDefault(null to null)
                        val restoredRecords = runCatching {
                            preferencesManager.barAutonomySimulations.first()
                        }.getOrDefault(emptyList())
                        _uiState.update { currentState ->
                            val curBar = currentState.simulator.barAutonomy
                            val nextFuel = savedFuel?.takeIf { it.isNotBlank() } ?: FuelTypeCatalog.GASOLINA_COMUM
                            val nextBars = savedBars?.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS) ?: 4
                            val nextBar = recomputeBarAutonomy(
                                vehicle = currentState.vehicle,
                                entries = currentState.allEntries,
                                barState = curBar.copy(
                                    selectedBars = nextBars,
                                    selectedFuelName = nextFuel,
                                    selectedChartFuelName = nextFuel,
                                    allSavedSimulations = restoredRecords
                                )
                            )
                            currentState.copy(simulator = currentState.simulator.copy(barAutonomy = nextBar))
                        }
                    }
                    wasRestoring = restoring
                }
            }
            viewModelScope.launch {
                val (savedBars, savedFuel) = runCatching {
                    preferencesManager.barAutonomyLastSelection.first()
                }.getOrDefault(null to null)
                if (!hasUserChangedBarSelection && (savedBars != null || !savedFuel.isNullOrBlank())) {
                    _uiState.update { currentState ->
                        val curBar = currentState.simulator.barAutonomy
                        val nextFuel = savedFuel?.takeIf { it.isNotBlank() } ?: curBar.selectedFuelName
                        val nextBars = savedBars?.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS) ?: curBar.selectedBars
                        val nextBar = recomputeBarAutonomy(
                            vehicle = currentState.vehicle,
                            entries = currentState.allEntries,
                            barState = curBar.copy(
                                selectedBars = nextBars,
                                selectedFuelName = nextFuel,
                                selectedChartFuelName = nextFuel
                            )
                        )
                        currentState.copy(simulator = currentState.simulator.copy(barAutonomy = nextBar))
                    }
                }
            }
            viewModelScope.launch {
                preferencesManager.barAutonomySimulations.collect { storedRecords ->
                    val currentSnapshot = _uiState.value
                    val resolvedRecords = if (hasLoadedFuelEntriesFromDb && !BackupManager.isRestoreInProgress.value) {
                        val reconciled = withContext(computationDispatcher) {
                            BarAutonomyCalibrationEngine.reconcileAutoAssociations(
                                savedRecords = storedRecords,
                                fuelEntries = currentSnapshot.allEntries,
                                currentTankCapacityLiters = currentSnapshot.vehicle?.tankCapacityLiters
                            )
                        }
                        if (reconciled.newlyAssociatedIds.isNotEmpty() || reconciled.updatedRecords != storedRecords) {
                            persistBarSimulations(reconciled.updatedRecords)
                        }
                        reconciled.updatedRecords
                    } else {
                        // Room ainda não emitiu os abastecimentos reais ou restauração está em andamento;
                        // preserva vínculos salvos sem reconciliação prematura.
                        storedRecords
                    }
                    _uiState.update { currentState ->
                        val nextBar = recomputeBarAutonomy(
                            vehicle = currentState.vehicle,
                            entries = currentState.allEntries,
                            barState = currentState.simulator.barAutonomy.copy(
                                allSavedSimulations = resolvedRecords
                            )
                        )
                        currentState.copy(simulator = currentState.simulator.copy(barAutonomy = nextBar))
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(
                fuelRepository.getAllEntries(),
                vehicleRepository.getVehicleFlow()
            ) { entries, vehicle ->
                Pair(entries, vehicle)
            }.collect { (rawEntries, vehicle) ->
                hasLoadedFuelEntriesFromDb = true
                val entries = rawEntries.filter { it.deletedAt == null }
                val currentSnapshot = _uiState.value
                val computed = withContext(computationDispatcher) {
                    val cyclesAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(entries)
                    val currentOdometer = vehicle?.currentOdometer ?: 0.0
                    val automaticMeasurement = FuelCalculationUtils.buildAutomaticMeasurementStatus(
                        entries = entries,
                        currentVehicleOdometer = currentOdometer
                    )
                    val miniCharts = ChartsDomainUtils.buildCockpitMiniCharts(
                        fuelEntries = entries,
                        maintenanceEntries = emptyList()
                    )

                    val monthEntries = FuelCalculationUtils.filterByPeriod(
                        entries,
                        FuelPeriodFilter.THIS_MONTH
                    )
                    val monthSpent = monthEntries.sumOf { it.totalPrice }
                    val monthLiters = monthEntries.sumOf { it.liters }

                    val totalSpent = entries.sumOf { it.totalPrice }
                    val avgPricePerLiter = FuelCalculationUtils.calculateAveragePricePerLiter(entries)

                    val initialOdometer = vehicle?.initialOdometer ?: 0.0
                    val totalDistanceKm = (currentOdometer - initialOdometer).coerceAtLeast(0.0)
                    val costPerKm = FuelCalculationUtils.calculateCostPerKm(totalSpent, totalDistanceKm)

                    val lastEntry = entries.maxWithOrNull(
                        compareBy<FuelEntryEntity> { it.timestamp }.thenBy { it.id }
                    )

                    val refuelStats = FuelRefuelStatsEngine.consolidateForFuelPeriod(
                        entries = rawEntries,
                        periodFilter = currentSnapshot.selectedPeriodFilter,
                        customStartMs = currentSnapshot.customPeriodStartMs,
                        customEndMs = currentSnapshot.customPeriodEndMs,
                        customPeriodLabel = currentSnapshot.customPeriodLabel,
                        precomputedCompletedCycles = cyclesAnalysis.completedCycles
                    )

                    val refuelFrequency = RefuelFrequencyEngine.analyzeForFuelPeriod(
                        entries = rawEntries,
                        periodFilter = currentSnapshot.selectedPeriodFilter,
                        customStartMs = currentSnapshot.customPeriodStartMs,
                        customEndMs = currentSnapshot.customPeriodEndMs,
                        customPeriodLabel = currentSnapshot.customPeriodLabel
                    )

                    ComputedFuelSnapshot(
                        cyclesAnalysis = cyclesAnalysis,
                        automaticMeasurement = automaticMeasurement,
                        miniCharts = miniCharts,
                        monthSpent = monthSpent,
                        monthLiters = monthLiters,
                        totalSpent = totalSpent,
                        avgPricePerLiter = avgPricePerLiter,
                        totalDistanceKm = totalDistanceKm,
                        costPerKm = costPerKm,
                        lastEntry = lastEntry,
                        refuelStats = refuelStats,
                        refuelFrequency = refuelFrequency
                    )
                }

                val currentOdometer = vehicle?.currentOdometer ?: 0.0
                val lastEntry = computed.lastEntry
                val lastEntryChanged = lastEntry?.id != lastSyncedEntryId
                if (lastEntryChanged) {
                    lastSyncedEntryId = lastEntry?.id
                    hasManualFormFuelSelection = false
                }
                val vehicleOdometerChanged = vehicle?.currentOdometer != lastSyncedVehicleOdometer
                lastSyncedVehicleOdometer = vehicle?.currentOdometer

                val restoreActive = BackupManager.isRestoreInProgress.value
                val savedBeforeReconcile = _uiState.value.simulator.barAutonomy.allSavedSimulations
                val reconciledBar = if (restoreActive) {
                    com.example.domain.model.AutoAssociationResult(
                        updatedRecords = savedBeforeReconcile,
                        newlyAssociatedIds = emptySet()
                    )
                } else {
                    withContext(computationDispatcher) {
                        BarAutonomyCalibrationEngine.reconcileAutoAssociations(
                            savedRecords = savedBeforeReconcile,
                            fuelEntries = entries,
                            currentTankCapacityLiters = vehicle?.tankCapacityLiters
                        )
                    }
                }

                _uiState.update { currentState ->
                    val filtered = applyFilters(
                        entries = entries,
                        period = currentState.selectedPeriodFilter,
                        fuelType = currentState.selectedFuelTypeFilter,
                        customStartMs = currentState.customPeriodStartMs,
                        customEndMs = currentState.customPeriodEndMs
                    )
                    val periodUnchanged = currentState.selectedPeriodFilter == currentSnapshot.selectedPeriodFilter &&
                        currentState.customPeriodStartMs == currentSnapshot.customPeriodStartMs &&
                        currentState.customPeriodEndMs == currentSnapshot.customPeriodEndMs
                    val alignedRefuelStats = if (periodUnchanged) {
                        computed.refuelStats
                    } else {
                        FuelRefuelStatsEngine.consolidateForFuelPeriod(
                            entries = entries,
                            periodFilter = currentState.selectedPeriodFilter,
                            customStartMs = currentState.customPeriodStartMs,
                            customEndMs = currentState.customPeriodEndMs,
                            customPeriodLabel = currentState.customPeriodLabel,
                            precomputedCompletedCycles = computed.cyclesAnalysis.completedCycles
                        )
                    }
                    val alignedRefuelFrequency = if (periodUnchanged) {
                        computed.refuelFrequency
                    } else {
                        RefuelFrequencyEngine.analyzeForFuelPeriod(
                            entries = entries,
                            periodFilter = currentState.selectedPeriodFilter,
                            customStartMs = currentState.customPeriodStartMs,
                            customEndMs = currentState.customPeriodEndMs,
                            customPeriodLabel = currentState.customPeriodLabel
                        )
                    }

                    val hasActiveCockpitTransfer = currentState.pendingCockpitOdometerTransfer != null ||
                        activeTransferredOdometerText != null
                    val updatedFormOdometer = when {
                        currentState.isEditing -> currentState.formOdometerStr
                        hasManualFormOdometerEdit -> currentState.formOdometerStr
                        hasActiveCockpitTransfer -> currentState.formOdometerStr
                        currentState.formOdometerStr.isBlank() || vehicleOdometerChanged -> {
                            if (currentOdometer > 0.0) formatExactOdometer(currentOdometer) else ""
                        }
                        else -> currentState.formOdometerStr
                    }

                    val (resolvedFuelType, resolvedCustomFuelType) = if (!currentState.isEditing && !hasManualFormFuelSelection) {
                        resolvePreferredFormFuel(
                            lastEntry = lastEntry,
                            vehicleFuelType = vehicle?.fuelType
                        )
                    } else if (
                        currentState.formFuelType.isBlank() ||
                        currentState.formFuelType.equals("1.0 Flex", ignoreCase = true)
                    ) {
                        resolvePreferredFormFuel(
                            lastEntry = lastEntry,
                            vehicleFuelType = vehicle?.fuelType
                        )
                    } else {
                        currentState.formFuelType to currentState.formCustomFuelType
                    }

                    val effectiveSavedRecords = when {
                        restoreActive -> currentState.simulator.barAutonomy.allSavedSimulations
                        currentState.simulator.barAutonomy.allSavedSimulations == savedBeforeReconcile ->
                            reconciledBar.updatedRecords
                        else ->
                            BarAutonomyCalibrationEngine.reconcileAutoAssociations(
                                savedRecords = currentState.simulator.barAutonomy.allSavedSimulations,
                                fuelEntries = entries,
                                currentTankCapacityLiters = vehicle?.tankCapacityLiters
                            ).updatedRecords
                    }

                    val updatedSimulator = recomputeSimulator(
                        entries = entries,
                        vehicle = vehicle,
                        simState = currentState.simulator.copy(
                            barAutonomy = currentState.simulator.barAutonomy.copy(
                                allSavedSimulations = effectiveSavedRecords
                            )
                        )
                    )

                    currentState.copy(
                        vehicle = vehicle,
                        allEntries = entries,
                        filteredEntries = filtered,
                        cycleKmLMap = computed.cyclesAnalysis.cycleKmLByEntryId,
                        completedCycles = computed.cyclesAnalysis.completedCycles,
                        activeCycle = computed.cyclesAnalysis.activeCycle,
                        automaticMeasurement = computed.automaticMeasurement,
                        miniCharts = computed.miniCharts,
                        totalSpent = computed.totalSpent,
                        monthSpent = computed.monthSpent,
                        monthLiters = computed.monthLiters,
                        realKmL = computed.cyclesAnalysis.overallRealKmL,
                        costPerKm = computed.costPerKm,
                        cycleCostPerKm = computed.cyclesAnalysis.overallCycleCostPerKm,
                        totalDistanceKm = computed.totalDistanceKm,
                        avgPricePerLiter = computed.avgPricePerLiter,
                        lastEntry = lastEntry,
                        refuelStats = alignedRefuelStats,
                        refuelFrequency = alignedRefuelFrequency,
                        simulator = updatedSimulator,
                        formOdometerStr = updatedFormOdometer,
                        formFuelType = resolvedFuelType,
                        formCustomFuelType = resolvedCustomFuelType
                    )
                }

                val latestSaved = _uiState.value.simulator.barAutonomy.allSavedSimulations
                if (!restoreActive &&
                    (reconciledBar.newlyAssociatedIds.isNotEmpty() || latestSaved != savedBeforeReconcile)
                ) {
                    persistBarSimulations(latestSaved)
                }
            }
        }
    }

    private data class ComputedFuelSnapshot(
        val cyclesAnalysis: com.example.domain.model.FuelCyclesAnalysis,
        val automaticMeasurement: com.example.domain.model.AutomaticMeasurementStatus,
        val miniCharts: com.example.domain.model.CockpitMiniChartsData,
        val monthSpent: Double,
        val monthLiters: Double,
        val totalSpent: Double,
        val avgPricePerLiter: Double?,
        val totalDistanceKm: Double,
        val costPerKm: Double?,
        val lastEntry: FuelEntryEntity?,
        val refuelStats: com.example.domain.model.FuelRefuelStatsReport,
        val refuelFrequency: RefuelFrequencyReport
    )

    private fun recomputeSimulator(
        entries: List<FuelEntryEntity>,
        vehicle: Vehicle?,
        simState: FuelSimulatorUiState
    ): FuelSimulatorUiState {
        val report = FuelSmartSimulatorEngine.simulate(
            fuelEntries = entries,
            fuelPricesRawByKey = simState.fuelPricesRawByKey,
            desiredLitersRaw = simState.desiredLitersRaw,
            desiredDistanceRaw = simState.desiredDistanceRaw,
            intendedFuelName = simState.intendedFuelName
        )
        val updatedBar = recomputeBarAutonomy(
            vehicle = vehicle,
            entries = entries,
            barState = simState.barAutonomy
        )
        return simState.copy(report = report, barAutonomy = updatedBar)
    }

    private fun recomputeBarAutonomy(
        vehicle: Vehicle?,
        entries: List<FuelEntryEntity>,
        barState: BarAutonomySimulatorUiState
    ): BarAutonomySimulatorUiState {
        val (calc, calSummary) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(
            selectedBars = barState.selectedBars,
            selectedFuelName = barState.selectedFuelName,
            vehicle = vehicle,
            fuelEntries = entries,
            savedRecords = barState.allSavedSimulations
        )
        val normalizedChartFuel = ChartsAdvancedAnalytics.normalizeFuelName(barState.selectedChartFuelName)
            .ifBlank { calc.fuelName }
        val chartFuelKey = ChartsAdvancedAnalytics.fuelKey(normalizedChartFuel)
        val chartSummary = if (chartFuelKey == calSummary.fuelKey) {
            calSummary
        } else {
            BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
                fuelName = normalizedChartFuel,
                fuelKey = chartFuelKey,
                tankCapacityLiters = calc.tankCapacityLiters,
                savedRecords = barState.allSavedSimulations,
                fuelEntries = entries
            )
        }
        val historyForFuel = BarAutonomyCalibrationEngine.buildEnrichedHistoryForFuel(
            fuelKey = calc.fuelKey,
            savedRecords = barState.allSavedSimulations,
            calibrationSummary = calSummary,
            fuelEntries = entries
        )
        val inspectedRec = barState.inspectedSimulationId?.let { id ->
            barState.allSavedSimulations.firstOrNull { it.id == id }
        }
        val manualCandidates = if (inspectedRec != null) {
            BarAutonomyCalibrationEngine.findManualAssociationCandidates(
                simulation = inspectedRec,
                fuelEntries = entries,
                allSavedRecords = barState.allSavedSimulations
            )
        } else {
            emptyList()
        }
        val guidance = BarAutonomyCalibrationEngine.buildCalibrationGuidance(
            summary = calSummary,
            historyForFuel = historyForFuel,
            selectedBars = calc.selectedBars,
            calculation = calc
        )
        return barState.copy(
            selectedBars = calc.selectedBars,
            selectedFuelName = calc.fuelName,
            selectedChartFuelName = normalizedChartFuel,
            calculation = calc,
            calibrationSummary = calSummary,
            chartCalibrationSummary = chartSummary,
            historyForSelectedFuel = historyForFuel,
            guidance = guidance,
            inspectedSimulationId = inspectedRec?.id,
            manualCandidatesForInspected = manualCandidates
        )
    }

    private suspend fun persistBarSimulations(records: List<BarAutonomySimulationRecord>) {
        val prefs = preferencesManager ?: return
        barSimulationsWriteMutex.withLock {
            runCatching { prefs.saveBarAutonomySimulations(records) }
        }
    }

    private fun applyFilters(
        entries: List<FuelEntryEntity>,
        period: FuelPeriodFilter,
        fuelType: String,
        customStartMs: Long? = null,
        customEndMs: Long? = null
    ): List<FuelEntryEntity> {
        return FuelRefuelStatsEngine.filterEntries(
            entries = entries,
            fuelFilter = fuelType,
            periodFilter = period,
            customStartMs = customStartMs,
            customEndMs = customEndMs
        )
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { state ->
            val refreshedTimestamp = if (tabIndex == 0 && !state.isEditing && !hasManualFormDateTimeEdit) {
                System.currentTimeMillis()
            } else {
                state.formDateTimeMs
            }
            state.copy(selectedTab = tabIndex, formDateTimeMs = refreshedTimestamp)
        }
    }

    fun setPeriodFilter(period: FuelPeriodFilter) {
        _uiState.update { currentState ->
            val filtered = applyFilters(
                entries = currentState.allEntries,
                period = period,
                fuelType = currentState.selectedFuelTypeFilter,
                customStartMs = null,
                customEndMs = null
            )
            val updatedStats = FuelRefuelStatsEngine.consolidateForFuelPeriod(
                entries = currentState.allEntries,
                periodFilter = period,
                precomputedCompletedCycles = currentState.completedCycles
            )
            val updatedFrequency = RefuelFrequencyEngine.analyzeForFuelPeriod(
                entries = currentState.allEntries,
                periodFilter = period
            )
            currentState.copy(
                selectedPeriodFilter = period,
                customPeriodStartMs = null,
                customPeriodEndMs = null,
                customPeriodLabel = null,
                filteredEntries = filtered,
                refuelStats = updatedStats,
                refuelFrequency = updatedFrequency
            )
        }
    }

    fun setFuelTypeFilter(fuelType: String) {
        val normalizedFilter = fuelType.trim().ifEmpty { FuelRefuelStatsEngine.FILTER_ALL }
        _uiState.update { currentState ->
            val filtered = applyFilters(
                entries = currentState.allEntries,
                period = currentState.selectedPeriodFilter,
                fuelType = normalizedFilter,
                customStartMs = currentState.customPeriodStartMs,
                customEndMs = currentState.customPeriodEndMs
            )
            currentState.copy(
                selectedFuelTypeFilter = normalizedFilter,
                filteredEntries = filtered
            )
        }
    }

    /**
     * Abre diretamente a aba Histórico de Abastecimentos com o filtro de combustível
     * (família ou subtipo específico) e o período preservados, sem duplicar consultas.
     */
    fun openFilteredHistory(
        fuelFilter: String,
        periodFilter: FuelPeriodFilter = _uiState.value.selectedPeriodFilter,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        customPeriodLabel: String? = null
    ) {
        val normalizedFilter = fuelFilter.trim().ifEmpty { FuelRefuelStatsEngine.FILTER_ALL }
        _uiState.update { currentState ->
            val filtered = applyFilters(
                entries = currentState.allEntries,
                period = periodFilter,
                fuelType = normalizedFilter,
                customStartMs = customStartMs,
                customEndMs = customEndMs
            )
            val updatedStats = FuelRefuelStatsEngine.consolidateForFuelPeriod(
                entries = currentState.allEntries,
                periodFilter = periodFilter,
                customStartMs = customStartMs,
                customEndMs = customEndMs,
                customPeriodLabel = customPeriodLabel,
                precomputedCompletedCycles = currentState.completedCycles
            )
            val updatedFrequency = RefuelFrequencyEngine.analyzeForFuelPeriod(
                entries = currentState.allEntries,
                periodFilter = periodFilter,
                customStartMs = customStartMs,
                customEndMs = customEndMs,
                customPeriodLabel = customPeriodLabel
            )
            currentState.copy(
                selectedTab = 1,
                selectedFuelTypeFilter = normalizedFilter,
                selectedPeriodFilter = periodFilter,
                customPeriodStartMs = customStartMs,
                customPeriodEndMs = customEndMs,
                customPeriodLabel = customPeriodLabel,
                filteredEntries = filtered,
                refuelStats = updatedStats,
                refuelFrequency = updatedFrequency
            )
        }
    }

    fun clearHistoryFilters() {
        _uiState.update { currentState ->
            val filtered = applyFilters(
                entries = currentState.allEntries,
                period = FuelPeriodFilter.ALL,
                fuelType = FuelRefuelStatsEngine.FILTER_ALL,
                customStartMs = null,
                customEndMs = null
            )
            val updatedStats = FuelRefuelStatsEngine.consolidateForFuelPeriod(
                entries = currentState.allEntries,
                periodFilter = FuelPeriodFilter.ALL,
                precomputedCompletedCycles = currentState.completedCycles
            )
            val updatedFrequency = RefuelFrequencyEngine.analyzeForFuelPeriod(
                entries = currentState.allEntries,
                periodFilter = FuelPeriodFilter.ALL
            )
            currentState.copy(
                selectedFuelTypeFilter = FuelRefuelStatsEngine.FILTER_ALL,
                selectedPeriodFilter = FuelPeriodFilter.ALL,
                customPeriodStartMs = null,
                customPeriodEndMs = null,
                customPeriodLabel = null,
                filteredEntries = filtered,
                refuelStats = updatedStats,
                refuelFrequency = updatedFrequency
            )
        }
    }

    // --- FORM INPUT HANDLERS ---

    fun onFormDateTimeChanged(timestampMs: Long) {
        hasManualFormDateTimeEdit = true
        _uiState.update { it.copy(formDateTimeMs = timestampMs, formErrorMessage = null) }
    }

    fun onFormFuelTypeChanged(fuelType: String) {
        hasManualFormFuelSelection = true
        _uiState.update { current ->
            val customCleared = if (fuelType.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
                current.formCustomFuelType
            } else {
                ""
            }
            current.copy(
                formFuelType = fuelType,
                formCustomFuelType = customCleared,
                formErrorMessage = null
            )
        }
    }

    fun onFormCustomFuelTypeChanged(customFuelType: String) {
        _uiState.update { it.copy(formCustomFuelType = customFuelType, formErrorMessage = null) }
    }

    fun onFormGasStationChanged(gasStation: String) {
        _uiState.update { it.copy(formGasStation = gasStation) }
    }

    /**
     * Transfere de forma confiável o KM informado no botão "+ ABASTECER" do Cockpit
     * para o formulário da aba Abastecer, com proteção contra reaplicação em recomposições
     * e contra sobrescrita por cache antigo do veículo.
     */
    fun prepareRefuelFromCockpit(odometerKm: Double, rawInput: String? = null) {
        if (!odometerKm.isFinite() || odometerKm < 0.0) return
        val formatted = formatExactOdometer(odometerKm, rawPreferred = rawInput)
        val transferId = nextTransferSequenceId++
        hasManualFormOdometerEdit = false
        lastAppliedTransferId = transferId
        activeTransferredOdometerText = formatted
        _uiState.update { currentState ->
            currentState.copy(
                selectedTab = 0,
                isEditing = false,
                editingEntryId = 0L,
                formOdometerStr = formatted,
                formErrorMessage = null,
                pendingCockpitOdometerTransfer = PendingCockpitOdometerTransfer(
                    transferId = transferId,
                    odometerValue = odometerKm,
                    displayText = formatted
                )
            )
        }
    }

    /**
     * Marca o evento temporário de transferência como consumido após a tela de Abastecimento
     * receber o valor, mantendo o campo preenchido para a sessão atual do formulário.
     */
    fun consumeCockpitOdometerTransfer(transferId: Long) {
        if (lastAppliedTransferId != transferId && _uiState.value.pendingCockpitOdometerTransfer?.transferId != transferId) {
            return
        }
        _uiState.update { currentState ->
            if (currentState.pendingCockpitOdometerTransfer?.transferId == transferId) {
                currentState.copy(pendingCockpitOdometerTransfer = null)
            } else {
                currentState
            }
        }
    }

    /**
     * Limpa o dado temporário de transferência ao cancelar ou sair do fluxo sem salvar,
     * evitando que um abastecimento posterior herde um KM descartado anteriormente.
     */
    fun clearTransientCockpitTransfer(resetUneditedForm: Boolean = true) {
        val hadActiveTransfer = activeTransferredOdometerText != null ||
            _uiState.value.pendingCockpitOdometerTransfer != null
        activeTransferredOdometerText = null
        _uiState.update { currentState ->
            val currentVehicleOdo = currentState.vehicle?.currentOdometer ?: 0.0
            val shouldRestoreVehicleOdo = resetUneditedForm &&
                hadActiveTransfer &&
                !currentState.isEditing &&
                !hasManualFormOdometerEdit &&
                currentState.formLitersStr.isBlank() &&
                currentState.formPricePerLiterStr.isBlank() &&
                currentState.formTotalPriceStr.isBlank()
            currentState.copy(
                pendingCockpitOdometerTransfer = null,
                formOdometerStr = if (shouldRestoreVehicleOdo) {
                    if (currentVehicleOdo > 0.0) formatExactOdometer(currentVehicleOdo) else ""
                } else {
                    currentState.formOdometerStr
                }
            )
        }
    }

    fun onFormOdometerChanged(odometerStr: String) {
        hasManualFormOdometerEdit = true
        activeTransferredOdometerText = null
        _uiState.update {
            it.copy(
                formOdometerStr = odometerStr,
                formErrorMessage = null,
                pendingCockpitOdometerTransfer = null
            )
        }
    }

    private fun parseBrDouble(raw: String): Double? {
        return raw.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun resolveInstantCapacityError(liters: Double?, tankCapacity: Double?): String? {
        return if (liters != null && liters > 0 && tankCapacity != null) {
            val check = FuelCalculationUtils.validateTankCapacityForSingleFill(liters, tankCapacity)
            (check as? FuelCalculationUtils.ValidationResult.Error)?.message
        } else {
            null
        }
    }

    fun onFormLitersChanged(litersStr: String) {
        _uiState.update { currentState ->
            val liters = parseBrDouble(litersStr)
            val pricePerLiter = parseBrDouble(currentState.formPricePerLiterStr)
            val tankCapacity = currentState.vehicle?.tankCapacityLiters

            val newTotalPrice = if (liters != null && pricePerLiter != null && liters > 0 && pricePerLiter > 0) {
                val rounded = FuelCalculationUtils.roundDecimal(liters * pricePerLiter, 2)
                String.format(Locale.US, "%.2f", rounded)
            } else {
                currentState.formTotalPriceStr
            }

            currentState.copy(
                formLitersStr = litersStr,
                formTotalPriceStr = newTotalPrice,
                formErrorMessage = resolveInstantCapacityError(liters, tankCapacity)
            )
        }
    }

    fun onFormPricePerLiterChanged(priceStr: String) {
        _uiState.update { currentState ->
            val price = parseBrDouble(priceStr)
            val liters = parseBrDouble(currentState.formLitersStr)
            val tankCapacity = currentState.vehicle?.tankCapacityLiters
            val newTotalPrice = if (price != null && liters != null && price > 0 && liters > 0) {
                val rounded = FuelCalculationUtils.roundDecimal(liters * price, 2)
                String.format(Locale.US, "%.2f", rounded)
            } else {
                currentState.formTotalPriceStr
            }

            currentState.copy(
                formPricePerLiterStr = priceStr,
                formTotalPriceStr = newTotalPrice,
                formErrorMessage = resolveInstantCapacityError(liters, tankCapacity)
            )
        }
    }

    fun onFormTotalPriceChanged(totalPriceStr: String) {
        _uiState.update { currentState ->
            val totalPrice = parseBrDouble(totalPriceStr)
            val liters = parseBrDouble(currentState.formLitersStr)
            val tankCapacity = currentState.vehicle?.tankCapacityLiters
            val newPricePerLiter = if (totalPrice != null && liters != null && totalPrice > 0 && liters > 0) {
                val rounded = FuelCalculationUtils.roundDecimal(totalPrice / liters, 2)
                String.format(Locale.US, "%.2f", rounded)
            } else {
                currentState.formPricePerLiterStr
            }

            currentState.copy(
                formTotalPriceStr = totalPriceStr,
                formPricePerLiterStr = newPricePerLiter,
                formErrorMessage = resolveInstantCapacityError(liters, tankCapacity)
            )
        }
    }

    fun onFormIsFullTankChanged(isFullTank: Boolean) {
        _uiState.update { it.copy(formIsFullTank = isFullTank) }
    }

    fun onFormNotesChanged(notes: String) {
        _uiState.update { it.copy(formNotes = notes) }
    }

    private fun resolveEffectiveFuelType(state: FuelUiState): String {
        return if (state.formFuelType.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
            state.formCustomFuelType.trim()
        } else {
            state.formFuelType.trim()
        }
    }

    fun saveFuelEntry() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val effectiveFuelType = resolveEffectiveFuelType(state)
        val odometer = parseOdometerInput(state.formOdometerStr)
        val liters = parseBrDouble(state.formLitersStr)
        val pricePerLiter = parseBrDouble(state.formPricePerLiterStr)
        val totalPrice = parseBrDouble(state.formTotalPriceStr)
        val lastOdometer = state.vehicle?.currentOdometer ?: 0.0
        val tankCapacity = state.vehicle?.tankCapacityLiters

        val validation = FuelCalculationUtils.validateFuelEntry(
            odometer = odometer,
            liters = liters,
            pricePerLiter = pricePerLiter,
            totalPrice = totalPrice,
            fuelType = effectiveFuelType,
            lastKnownOdometer = lastOdometer,
            isEditMode = state.isEditing,
            tankCapacityLiters = tankCapacity ?: -1.0
        )

        if (validation is FuelCalculationUtils.ValidationResult.Error) {
            _uiState.update { it.copy(formErrorMessage = validation.message) }
            return
        }

        viewModelScope.launch {
            writeMutex.withLock {
                val current = _uiState.value
                if (current.isSubmitting) return@withLock
                _uiState.update { it.copy(isSubmitting = true, formErrorMessage = null) }
                try {
                    val effectiveTimestamp = if (!current.isEditing && !hasManualFormDateTimeEdit) {
                        maxOf(current.formDateTimeMs, System.currentTimeMillis())
                    } else {
                        current.formDateTimeMs
                    }
                    val entry = FuelEntryEntity(
                        id = if (current.isEditing) current.editingEntryId else 0L,
                        vehicleId = 1L,
                        timestamp = effectiveTimestamp,
                        odometer = odometer!!,
                        liters = liters!!,
                        pricePerLiter = pricePerLiter!!,
                        totalPrice = totalPrice!!,
                        fuelType = effectiveFuelType,
                        gasStation = current.formGasStation.trim(),
                        isFullTank = current.formIsFullTank,
                        notes = current.formNotes.trim()
                    )

                    if (current.isEditing) {
                        fuelRepository.updateFuelEntry(entry)
                        onFuelUpdated()
                        _uiState.update {
                            it.copy(
                                userMessage = "Abastecimento atualizado com sucesso!",
                                selectedTab = 1
                            )
                        }
                    } else {
                        fuelRepository.addFuelEntry(entry)
                        onFuelUpdated()
                        _uiState.update {
                            it.copy(
                                userMessage = "Abastecimento registrado com sucesso!",
                                selectedTab = 1
                            )
                        }
                    }
                    resetForm(overrideLastFuel = entry.fuelType)
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(formErrorMessage = e.message ?: "Erro ao salvar abastecimento.")
                    }
                } finally {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
            }
        }
    }

    fun resetForm(overrideLastFuel: String? = null) {
        hasManualFormFuelSelection = false
        hasManualFormOdometerEdit = false
        hasManualFormDateTimeEdit = false
        activeTransferredOdometerText = null
        val currentOdometer = _uiState.value.vehicle?.currentOdometer ?: 0.0
        val effectiveLastEntry = if (!overrideLastFuel.isNullOrBlank()) {
            _uiState.value.lastEntry?.copy(fuelType = overrideLastFuel) ?: FuelEntryEntity(
                vehicleId = 1L,
                timestamp = System.currentTimeMillis(),
                odometer = currentOdometer,
                liters = 0.0,
                pricePerLiter = 0.0,
                totalPrice = 0.0,
                fuelType = overrideLastFuel,
                gasStation = "",
                isFullTank = true,
                notes = ""
            )
        } else {
            _uiState.value.lastEntry
        }
        val (preferredFuelType, preferredCustomFuelType) = resolvePreferredFormFuel(
            lastEntry = effectiveLastEntry,
            vehicleFuelType = _uiState.value.vehicle?.fuelType
        )

        _uiState.update { currentState ->
            currentState.copy(
                isEditing = false,
                editingEntryId = 0L,
                formDateTimeMs = System.currentTimeMillis(),
                formFuelType = preferredFuelType,
                formCustomFuelType = preferredCustomFuelType,
                formGasStation = "",
                formOdometerStr = if (currentOdometer > 0.0) formatExactOdometer(currentOdometer) else "",
                formLitersStr = "",
                formPricePerLiterStr = "",
                formTotalPriceStr = "",
                formIsFullTank = true,
                formNotes = "",
                formErrorMessage = null,
                pendingCockpitOdometerTransfer = null
            )
        }
    }

    fun editEntry(entry: FuelEntryEntity) {
        hasManualFormOdometerEdit = false
        hasManualFormDateTimeEdit = false
        activeTransferredOdometerText = null
        val isStandard = FuelTypeCatalog.isStandardPreset(entry.fuelType)
        _uiState.update { currentState ->
            currentState.copy(
                isEditing = true,
                editingEntryId = entry.id,
                formDateTimeMs = entry.timestamp,
                formFuelType = if (isStandard) entry.fuelType else FuelTypeCatalog.OUTROS,
                formCustomFuelType = if (isStandard) "" else entry.fuelType,
                formGasStation = entry.gasStation,
                formOdometerStr = formatExactOdometer(entry.odometer),
                formLitersStr = String.format(Locale.US, "%.2f", entry.liters),
                formPricePerLiterStr = String.format(Locale.US, "%.2f", entry.pricePerLiter),
                formTotalPriceStr = String.format(Locale.US, "%.2f", entry.totalPrice),
                formIsFullTank = entry.isFullTank,
                formNotes = entry.notes,
                formErrorMessage = null,
                pendingCockpitOdometerTransfer = null,
                selectedTab = 0
            )
        }
    }

    fun confirmDelete(entry: FuelEntryEntity) {
        _uiState.update { it.copy(entryToDelete = entry) }
    }

    fun cancelDelete() {
        _uiState.update { it.copy(entryToDelete = null) }
    }

    fun executeDelete() {
        val entry = _uiState.value.entryToDelete ?: return
        if (_uiState.value.isDeleting) return
        viewModelScope.launch {
            writeMutex.withLock {
                _uiState.update { it.copy(isDeleting = true) }
                try {
                    fuelRepository.deleteFuelEntry(entry.id)
                    onFuelUpdated()
                    _uiState.update { currentState ->
                        currentState.copy(
                            entryToDelete = null,
                            userMessage = "Abastecimento excluído com sucesso."
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            entryToDelete = null,
                            userMessage = "Erro ao excluir abastecimento: ${e.message}"
                        )
                    }
                } finally {
                    _uiState.update { it.copy(isDeleting = false) }
                }
            }
        }
    }

    fun showDetail(entry: FuelEntryEntity) {
        _uiState.update { it.copy(entryToDetail = entry) }
    }

    fun dismissDetail() {
        _uiState.update { it.copy(entryToDetail = null) }
    }

    fun clearUserMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    // --- SIMULATOR INPUT HANDLERS (ZERO ALTERAÇÃO EM ABASTECIMENTOS REAIS / ROOM / ADX) ---

    fun onSelectSimulatorSubTab(subTab: FuelSimulatorSubTab) {
        _uiState.update { currentState ->
            currentState.copy(
                simulator = currentState.simulator.copy(activeSubTab = subTab)
            )
        }
    }

    fun onSimulatorPriceChanged(fuelNameOrKey: String, priceRaw: String) {
        val normalizedKey = ChartsAdvancedAnalytics.fuelKey(fuelNameOrKey)
        _uiState.update { currentState ->
            val updatedPrices = currentState.simulator.fuelPricesRawByKey.toMutableMap().apply {
                this[normalizedKey] = priceRaw
            }
            val nextSim = recomputeSimulator(
                entries = currentState.allEntries,
                vehicle = currentState.vehicle,
                simState = currentState.simulator.copy(fuelPricesRawByKey = updatedPrices)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onSimulatorDesiredLitersChanged(litersRaw: String) {
        _uiState.update { currentState ->
            val nextSim = recomputeSimulator(
                entries = currentState.allEntries,
                vehicle = currentState.vehicle,
                simState = currentState.simulator.copy(desiredLitersRaw = litersRaw)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onSimulatorDesiredDistanceChanged(distanceRaw: String) {
        _uiState.update { currentState ->
            val nextSim = recomputeSimulator(
                entries = currentState.allEntries,
                vehicle = currentState.vehicle,
                simState = currentState.simulator.copy(desiredDistanceRaw = distanceRaw)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onSimulatorIntendedFuelChanged(fuelName: String) {
        _uiState.update { currentState ->
            val nextSim = recomputeSimulator(
                entries = currentState.allEntries,
                vehicle = currentState.vehicle,
                simState = currentState.simulator.copy(intendedFuelName = fuelName)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onToggleSimulatorAdditionalFuels() {
        _uiState.update { currentState ->
            currentState.copy(
                simulator = currentState.simulator.copy(
                    showAdditionalFuels = !currentState.simulator.showAdditionalFuels
                )
            )
        }
    }

    fun resetSimulator() {
        _uiState.update { currentState ->
            val preservedBar = currentState.simulator.barAutonomy
            val preservedTab = currentState.simulator.activeSubTab
            val fresh = recomputeSimulator(
                entries = currentState.allEntries,
                vehicle = currentState.vehicle,
                simState = FuelSimulatorUiState(
                    activeSubTab = preservedTab,
                    barAutonomy = preservedBar
                )
            )
            currentState.copy(simulator = fresh)
        }
    }

    // --- SIMULADOR DE AUTONOMIA POR 9 BARRAS + CALIBRAÇÃO ISOLADA ---

    fun onSelectBarLevel(bars: Int) {
        hasUserChangedBarSelection = true
        val clamped = bars.coerceIn(0, BarAutonomyCalibrationEngine.TOTAL_BARS)
        var selectedFuelForSave = FuelTypeCatalog.GASOLINA_COMUM
        _uiState.update { currentState ->
            val nextBar = recomputeBarAutonomy(
                vehicle = currentState.vehicle,
                entries = currentState.allEntries,
                barState = currentState.simulator.barAutonomy.copy(selectedBars = clamped)
            )
            selectedFuelForSave = nextBar.selectedFuelName
            currentState.copy(simulator = currentState.simulator.copy(barAutonomy = nextBar))
        }
        viewModelScope.launch {
            runCatching { preferencesManager?.saveBarAutonomyLastSelection(clamped, selectedFuelForSave) }
        }
    }

    fun onSelectBarFuel(fuelName: String) {
        hasUserChangedBarSelection = true
        val normalized = ChartsAdvancedAnalytics.normalizeFuelName(fuelName)
        var barsForSave = 4
        _uiState.update { currentState ->
            val nextBar = recomputeBarAutonomy(
                vehicle = currentState.vehicle,
                entries = currentState.allEntries,
                barState = currentState.simulator.barAutonomy.copy(
                    selectedFuelName = normalized,
                    selectedChartFuelName = normalized
                )
            )
            barsForSave = nextBar.selectedBars
            currentState.copy(simulator = currentState.simulator.copy(barAutonomy = nextBar))
        }
        viewModelScope.launch {
            runCatching { preferencesManager?.saveBarAutonomyLastSelection(barsForSave, normalized) }
        }
    }

    fun onSelectCalibrationChartFuel(fuelName: String) {
        val normalized = ChartsAdvancedAnalytics.normalizeFuelName(fuelName)
        _uiState.update { currentState ->
            val nextBar = recomputeBarAutonomy(
                vehicle = currentState.vehicle,
                entries = currentState.allEntries,
                barState = currentState.simulator.barAutonomy.copy(selectedChartFuelName = normalized)
            )
            currentState.copy(simulator = currentState.simulator.copy(barAutonomy = nextBar))
        }
    }

    fun onSaveBarSimulation(
        timestampMs: Long = System.currentTimeMillis(),
        odometerKm: Double? = null
    ) {
        val currentState = _uiState.value
        val calc = currentState.simulator.barAutonomy.calculation
        if (!calc.canSaveMeasurement) {
            _uiState.update {
                it.copy(
                    userMessage = calc.saveMeasurementMessage.ifBlank {
                        "Configure a capacidade do tanque do veículo antes de salvar a medição."
                    }
                )
            }
            return
        }

        val effectiveOdometerKm = odometerKm?.takeIf { it.isFinite() && it > 0.0 }
            ?: currentState.vehicle?.currentOdometer?.takeIf { it.isFinite() && it > 0.0 }

        val existingRecords = currentState.simulator.barAutonomy.allSavedSimulations
        if (BarAutonomyCalibrationEngine.isDuplicateSaveAttempt(
                existingRecords = existingRecords,
                fuelKey = calc.fuelKey,
                selectedBars = calc.selectedBars,
                odometerKm = effectiveOdometerKm,
                timestampMs = timestampMs,
                activeFuelEntries = currentState.allEntries
            )
        ) {
            return
        }

        val newRecord = BarAutonomyCalibrationEngine.createSimulationRecord(
            calc = calc,
            timestampMs = timestampMs,
            odometerKm = effectiveOdometerKm
        )
        val combined = listOf(newRecord) + existingRecords
        val reconciled = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = combined,
            fuelEntries = currentState.allEntries,
            currentTankCapacityLiters = currentState.vehicle?.tankCapacityLiters
        )
        _uiState.update { state ->
            val nextBar = recomputeBarAutonomy(
                vehicle = state.vehicle,
                entries = state.allEntries,
                barState = state.simulator.barAutonomy.copy(allSavedSimulations = reconciled.updatedRecords)
            )
            val feedbackMessage = if (nextBar.calibrationSummary.isCalibrationComplete) {
                "CALIBRAÇÃO COMPLETA — Todos os níveis possuem referências reais."
            } else {
                "Medição ${calc.selectedBars}/9 (${calc.fuelName}) salva no histórico isolado."
            }
            state.copy(
                simulator = state.simulator.copy(barAutonomy = nextBar),
                userMessage = feedbackMessage
            )
        }
        viewModelScope.launch {
            persistBarSimulations(reconciled.updatedRecords)
        }
    }

    fun onDeleteBarSimulation(simulationId: String) {
        val currentState = _uiState.value
        val remaining = currentState.simulator.barAutonomy.allSavedSimulations
            .filterNot { it.id == simulationId }
        val updatedStatuses = BarAutonomyCalibrationEngine.applyCalibrationStatuses(
            records = remaining,
            currentTankCapacityLiters = currentState.vehicle?.tankCapacityLiters
        )
        _uiState.update { state ->
            val nextBar = recomputeBarAutonomy(
                vehicle = state.vehicle,
                entries = state.allEntries,
                barState = state.simulator.barAutonomy.copy(
                    allSavedSimulations = updatedStatuses,
                    inspectedSimulationId = if (state.simulator.barAutonomy.inspectedSimulationId == simulationId) {
                        null
                    } else {
                        state.simulator.barAutonomy.inspectedSimulationId
                    }
                )
            )
            state.copy(
                simulator = state.simulator.copy(barAutonomy = nextBar),
                userMessage = "Simulação excluída. Nenhum abastecimento real foi alterado."
            )
        }
        viewModelScope.launch {
            persistBarSimulations(updatedStatuses)
        }
    }

    fun onInspectBarSimulation(simulationId: String?) {
        _uiState.update { state ->
            val nextBar = recomputeBarAutonomy(
                vehicle = state.vehicle,
                entries = state.allEntries,
                barState = state.simulator.barAutonomy.copy(inspectedSimulationId = simulationId)
            )
            state.copy(simulator = state.simulator.copy(barAutonomy = nextBar))
        }
    }

    fun onManuallyAssociateBarSimulation(
        simulationId: String,
        refuelId: Long,
        justification: String
    ) {
        val currentState = _uiState.value
        val refuel = currentState.allEntries.firstOrNull { it.id == refuelId && it.deletedAt == null }
        if (refuel == null) {
            _uiState.update { it.copy(userMessage = "Abastecimento real não encontrado.") }
            return
        }
        val result = BarAutonomyCalibrationEngine.applyManualAssociation(
            savedRecords = currentState.simulator.barAutonomy.allSavedSimulations,
            simulationId = simulationId,
            refuel = refuel,
            justification = justification,
            allFuelEntries = currentState.allEntries
        )
        result.fold(
            onSuccess = { updated ->
                _uiState.update { state ->
                    val nextBar = recomputeBarAutonomy(
                        vehicle = state.vehicle,
                        entries = state.allEntries,
                        barState = state.simulator.barAutonomy.copy(allSavedSimulations = updated)
                    )
                    state.copy(
                        simulator = state.simulator.copy(barAutonomy = nextBar),
                        userMessage = "Associação manual registrada com justificativa."
                    )
                }
                viewModelScope.launch {
                    persistBarSimulations(updated)
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(userMessage = err.message ?: "Não foi possível associar o abastecimento.")
                }
            }
        )
    }

    fun onDissociateBarSimulation(simulationId: String, justification: String) {
        val currentState = _uiState.value
        val result = BarAutonomyCalibrationEngine.dissociateCalibration(
            savedRecords = currentState.simulator.barAutonomy.allSavedSimulations,
            simulationId = simulationId,
            justification = justification
        )
        result.fold(
            onSuccess = { updated ->
                _uiState.update { state ->
                    val nextBar = recomputeBarAutonomy(
                        vehicle = state.vehicle,
                        entries = state.allEntries,
                        barState = state.simulator.barAutonomy.copy(allSavedSimulations = updated)
                    )
                    state.copy(
                        simulator = state.simulator.copy(barAutonomy = nextBar),
                        userMessage = "Vínculo de calibração removido e registrado no histórico de revisão."
                    )
                }
                viewModelScope.launch {
                    persistBarSimulations(updated)
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(userMessage = err.message ?: "Não foi possível desvincular a calibração.")
                }
            }
        )
    }

    /**
     * Atalho guiado do passo a passo de calibração: leva diretamente à aba ABASTECER
     * com o mesmo combustível da simulação, "Tanque cheio" marcado e horário atual atualizado.
     */
    fun onStartGuidedFullTankRefuel() {
        val barFuel = _uiState.value.simulator.barAutonomy.selectedFuelName
        val isStandard = FuelTypeCatalog.isStandardPreset(barFuel)
        hasManualFormFuelSelection = true
        hasManualFormDateTimeEdit = false
        _uiState.update { state ->
            state.copy(
                selectedTab = 0,
                isEditing = false,
                editingEntryId = 0L,
                formFuelType = if (isStandard) barFuel else FuelTypeCatalog.OUTROS,
                formCustomFuelType = if (isStandard) "" else barFuel,
                formIsFullTank = true,
                formDateTimeMs = System.currentTimeMillis(),
                formErrorMessage = null,
                userMessage = "Preencha os litros do Tanque Cheio ($barFuel) e salve para calibrar automaticamente."
            )
        }
    }
}
