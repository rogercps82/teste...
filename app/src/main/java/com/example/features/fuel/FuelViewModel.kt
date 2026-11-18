package com.example.features.fuel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsDomainUtils
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelSmartSimulatorEngine
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

class FuelViewModel(
    private val fuelRepository: FuelRepository,
    private val vehicleRepository: VehicleRepository,
    @Suppress("unused") private val preferencesManager: PreferencesManager? = null,
    private val onFuelUpdated: () -> Unit = {}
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

    init {
        viewModelScope.launch {
            combine(
                fuelRepository.getAllEntries(),
                vehicleRepository.getVehicleFlow()
            ) { entries, vehicle ->
                Pair(entries, vehicle)
            }.collect { (entries, vehicle) ->
                val cyclesAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(entries)
                val cycleKmLMap = cyclesAnalysis.cycleKmLByEntryId
                val overallRealKmL = cyclesAnalysis.overallRealKmL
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

                val lastEntry = entries.maxByOrNull { it.timestamp }

                _uiState.update { currentState ->
                    val filtered = applyFilters(
                        entries = entries,
                        period = currentState.selectedPeriodFilter,
                        fuelType = currentState.selectedFuelTypeFilter
                    )

                    val updatedFormOdometer = if (currentState.formOdometerStr.isBlank() && !currentState.isEditing) {
                        if (currentOdometer > 0) String.format(Locale.US, "%.0f", currentOdometer) else ""
                    } else {
                        currentState.formOdometerStr
                    }

                    val defaultFuelType = if (
                        currentState.formFuelType.isBlank() ||
                        currentState.formFuelType.equals("1.0 Flex", ignoreCase = true)
                    ) {
                        FuelTypeCatalog.resolveFormDefault(vehicle?.fuelType)
                    } else {
                        currentState.formFuelType
                    }

                    val updatedSimulator = recomputeSimulator(entries, currentState.simulator)

                    currentState.copy(
                        vehicle = vehicle,
                        allEntries = entries,
                        filteredEntries = filtered,
                        cycleKmLMap = cycleKmLMap,
                        completedCycles = cyclesAnalysis.completedCycles,
                        activeCycle = cyclesAnalysis.activeCycle,
                        automaticMeasurement = automaticMeasurement,
                        miniCharts = miniCharts,
                        totalSpent = totalSpent,
                        monthSpent = monthSpent,
                        monthLiters = monthLiters,
                        realKmL = overallRealKmL,
                        costPerKm = costPerKm,
                        cycleCostPerKm = cyclesAnalysis.overallCycleCostPerKm,
                        totalDistanceKm = totalDistanceKm,
                        avgPricePerLiter = avgPricePerLiter,
                        lastEntry = lastEntry,
                        simulator = updatedSimulator,
                        formOdometerStr = updatedFormOdometer,
                        formFuelType = defaultFuelType
                    )
                }
            }
        }
    }

    private fun recomputeSimulator(
        entries: List<FuelEntryEntity>,
        simState: FuelSimulatorUiState
    ): FuelSimulatorUiState {
        val report = FuelSmartSimulatorEngine.simulate(
            fuelEntries = entries,
            fuelPricesRawByKey = simState.fuelPricesRawByKey,
            desiredLitersRaw = simState.desiredLitersRaw,
            desiredDistanceRaw = simState.desiredDistanceRaw,
            intendedFuelName = simState.intendedFuelName
        )
        return simState.copy(report = report)
    }

    private fun applyFilters(
        entries: List<FuelEntryEntity>,
        period: FuelPeriodFilter,
        fuelType: String
    ): List<FuelEntryEntity> {
        val periodFiltered = FuelCalculationUtils.filterByPeriod(entries, period)
        return FuelCalculationUtils.filterByFuelType(periodFiltered, fuelType)
    }

    fun selectTab(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun setPeriodFilter(period: FuelPeriodFilter) {
        _uiState.update { currentState ->
            val filtered = applyFilters(currentState.allEntries, period, currentState.selectedFuelTypeFilter)
            currentState.copy(
                selectedPeriodFilter = period,
                filteredEntries = filtered
            )
        }
    }

    fun setFuelTypeFilter(fuelType: String) {
        _uiState.update { currentState ->
            val filtered = applyFilters(currentState.allEntries, currentState.selectedPeriodFilter, fuelType)
            currentState.copy(
                selectedFuelTypeFilter = fuelType,
                filteredEntries = filtered
            )
        }
    }

    // --- FORM INPUT HANDLERS ---

    fun onFormDateTimeChanged(timestampMs: Long) {
        _uiState.update { it.copy(formDateTimeMs = timestampMs, formErrorMessage = null) }
    }

    fun onFormFuelTypeChanged(fuelType: String) {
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

    fun onFormOdometerChanged(odometerStr: String) {
        _uiState.update { it.copy(formOdometerStr = odometerStr, formErrorMessage = null) }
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
        val odometer = parseBrDouble(state.formOdometerStr)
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
                    val entry = FuelEntryEntity(
                        id = if (current.isEditing) current.editingEntryId else 0L,
                        vehicleId = 1L,
                        timestamp = current.formDateTimeMs,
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
                    resetForm()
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

    fun resetForm() {
        val currentOdometer = _uiState.value.vehicle?.currentOdometer ?: 0.0
        val vehicleFuelType = FuelTypeCatalog.resolveFormDefault(_uiState.value.vehicle?.fuelType)

        _uiState.update { currentState ->
            currentState.copy(
                isEditing = false,
                editingEntryId = 0L,
                formDateTimeMs = System.currentTimeMillis(),
                formFuelType = vehicleFuelType,
                formCustomFuelType = "",
                formGasStation = "",
                formOdometerStr = if (currentOdometer > 0) String.format(Locale.US, "%.0f", currentOdometer) else "",
                formLitersStr = "",
                formPricePerLiterStr = "",
                formTotalPriceStr = "",
                formIsFullTank = true,
                formNotes = "",
                formErrorMessage = null
            )
        }
    }

    fun editEntry(entry: FuelEntryEntity) {
        val isStandard = FuelTypeCatalog.isStandardPreset(entry.fuelType)
        _uiState.update { currentState ->
            currentState.copy(
                isEditing = true,
                editingEntryId = entry.id,
                formDateTimeMs = entry.timestamp,
                formFuelType = if (isStandard) entry.fuelType else FuelTypeCatalog.OUTROS,
                formCustomFuelType = if (isStandard) "" else entry.fuelType,
                formGasStation = entry.gasStation,
                formOdometerStr = String.format(Locale.US, "%.0f", entry.odometer),
                formLitersStr = String.format(Locale.US, "%.2f", entry.liters),
                formPricePerLiterStr = String.format(Locale.US, "%.2f", entry.pricePerLiter),
                formTotalPriceStr = String.format(Locale.US, "%.2f", entry.totalPrice),
                formIsFullTank = entry.isFullTank,
                formNotes = entry.notes,
                formErrorMessage = null,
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

    // --- SIMULATOR INPUT HANDLERS (100% TEMPORÁRIO, ZERO PERSISTÊNCIA) ---

    fun onSimulatorPriceChanged(fuelNameOrKey: String, priceRaw: String) {
        val normalizedKey = ChartsAdvancedAnalytics.fuelKey(fuelNameOrKey)
        _uiState.update { currentState ->
            val updatedPrices = currentState.simulator.fuelPricesRawByKey.toMutableMap().apply {
                this[normalizedKey] = priceRaw
            }
            val nextSim = recomputeSimulator(
                currentState.allEntries,
                currentState.simulator.copy(fuelPricesRawByKey = updatedPrices)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onSimulatorDesiredLitersChanged(litersRaw: String) {
        _uiState.update { currentState ->
            val nextSim = recomputeSimulator(
                currentState.allEntries,
                currentState.simulator.copy(desiredLitersRaw = litersRaw)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onSimulatorDesiredDistanceChanged(distanceRaw: String) {
        _uiState.update { currentState ->
            val nextSim = recomputeSimulator(
                currentState.allEntries,
                currentState.simulator.copy(desiredDistanceRaw = distanceRaw)
            )
            currentState.copy(simulator = nextSim)
        }
    }

    fun onSimulatorIntendedFuelChanged(fuelName: String) {
        _uiState.update { currentState ->
            val nextSim = recomputeSimulator(
                currentState.allEntries,
                currentState.simulator.copy(intendedFuelName = fuelName)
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
            val fresh = recomputeSimulator(currentState.allEntries, FuelSimulatorUiState())
            currentState.copy(simulator = fresh)
        }
    }
}
