package com.example.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.backup.BackupFreshnessDataLoader
import com.example.core.datastore.PreferencesManager
import com.example.database.dao.AdxDao
import com.example.database.dao.AlertDao
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.AutovexIntelligenceEngine
import com.example.domain.model.BackupFreshnessReport
import com.example.domain.model.ChartsDomainUtils
import com.example.domain.model.CockpitIntelligenceAnalytics
import com.example.domain.model.CockpitIntelligenceSnapshot
import com.example.domain.model.CockpitMiniChartsData
import com.example.domain.model.ComparisonWindowMode
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.FuelConsumptionCycle
import com.example.domain.model.IntelligenceFuelScope
import com.example.domain.model.MaintenanceCockpitSummary
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.model.SmartOpeningEstimator
import com.example.domain.model.SmartOpeningTelemetry
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleTelemetry
import com.example.domain.repository.FinancialRepository
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.TripRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DashboardUiState(
    val isLoading: Boolean = false,
    val vehicle: Vehicle? = null,
    val telemetry: VehicleTelemetry = VehicleTelemetry(),
    val lastFuelEntry: FuelEntryEntity? = null,
    val automaticMeasurement: AutomaticMeasurementStatus = AutomaticMeasurementStatus(),
    val openingTelemetry: SmartOpeningTelemetry = SmartOpeningTelemetry(),
    val latestCompletedCycle: FuelConsumptionCycle? = null,
    val miniCharts: CockpitMiniChartsData = CockpitMiniChartsData(),
    val maintenanceSummary: MaintenanceCockpitSummary = MaintenanceCockpitSummary(),
    val totalAccumulatedSpent: Double = 0.0,
    val activeAlertsCount: Int = 0,
    val intelligence: CockpitIntelligenceSnapshot = CockpitIntelligenceSnapshot(),
    val backupFreshness: BackupFreshnessReport? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
) {
    val isMeasuringActive: Boolean get() = automaticMeasurement.isActive
}

class DashboardViewModel(
    private val repository: VehicleRepository,
    private val fuelRepository: FuelRepository,
    private val maintenanceRepository: MaintenanceRepository,
    private val preferencesManager: PreferencesManager? = null,
    private val onMaintenanceUpdated: () -> Unit = {},
    private val financialRepository: FinancialRepository? = null,
    private val alertDao: AlertDao? = null,
    private val tripRepository: TripRepository? = null,
    private val adxDao: AdxDao? = null
) : ViewModel() {

    private val _messageFlow = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val _isSubmitting = MutableStateFlow(false)
    private val _intelligenceComparisonMode = MutableStateFlow(ComparisonWindowMode.MONTH_TO_DATE)
    private val _intelligenceFuelScope = MutableStateFlow(IntelligenceFuelScope.ALL_FUELS)
    private val writeMutex = Mutex()

    private val vehicleCoreFlow = combine(
        repository.getVehicleFlow(),
        repository.getTelemetryFlow(),
        repository.getLastFuelEntryFlow(),
        fuelRepository.getAllEntries()
    ) { vehicle, telemetry, lastFuel, fuelEntries ->
        VehicleBundle(
            vehicle = vehicle,
            telemetry = telemetry,
            lastFuel = lastFuel,
            fuelEntries = fuelEntries
        )
    }

    private val intelligenceInputsFlow = combine(
        tripRepository?.getAllTrips() ?: flowOf(emptyList()),
        _intelligenceComparisonMode,
        _intelligenceFuelScope
    ) { trips, mode, scope ->
        IntelligenceInputBundle(
            trips = trips,
            comparisonMode = mode,
            fuelScope = scope
        )
    }

    private val secondaryFlow = combine(
        maintenanceRepository.getAllPlans(),
        maintenanceRepository.getAllHistory(),
        financialRepository?.getAllEntries() ?: flowOf(emptyList()),
        alertDao?.getActiveCount() ?: flowOf(-1),
        combine(_messageFlow, _isSubmitting) { m, s -> m to s }
    ) { plans, maintenanceHistory, financialEntries, persistedActiveAlerts, (messages, submitting) ->
        SecondaryBundle(
            plans = plans,
            maintenanceHistory = maintenanceHistory,
            financialEntries = financialEntries,
            persistedActiveAlerts = persistedActiveAlerts,
            messages = messages,
            isSubmitting = submitting
        )
    }

    private val backupFreshnessFlow = preferencesManager?.let { prefs ->
        BackupFreshnessDataLoader.observe(
            preferencesManager = prefs,
            adxDao = adxDao
        )
    } ?: flowOf(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        vehicleCoreFlow,
        secondaryFlow,
        intelligenceInputsFlow,
        backupFreshnessFlow
    ) { vehicleBundle, secondary, intelligenceInput, backupFreshness ->
        val vehicle = vehicleBundle.vehicle
        val telemetry = vehicleBundle.telemetry
        val fuelEntries = vehicleBundle.fuelEntries
        val currentKm = vehicle?.currentOdometer ?: 0.0

        val cyclesAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val automaticMeasurement = FuelCalculationUtils.buildAutomaticMeasurementStatus(
            entries = fuelEntries,
            currentVehicleOdometer = currentKm
        )
        val openingTelemetry = SmartOpeningEstimator.evaluate(vehicle, fuelEntries)
        val miniCharts = ChartsDomainUtils.buildCockpitMiniCharts(
            fuelEntries = fuelEntries,
            maintenanceEntries = secondary.maintenanceHistory
        )
        val maintenanceSummary = MaintenanceDomainUtils.buildCockpitSummary(
            plans = secondary.plans,
            currentVehicleKm = currentKm
        )
        val totalAccumulatedSpent = telemetry.totalFuelSpent + telemetry.totalExpensesSpent
        val activeAlertsCount = if (secondary.persistedActiveAlerts >= 0) {
            secondary.persistedActiveAlerts
        } else if (vehicle != null) {
            AutovexIntelligenceEngine.evaluateSmartAlerts(
                vehicle = vehicle,
                plans = secondary.plans,
                fuelEntries = fuelEntries,
                maintenanceEntries = secondary.maintenanceHistory,
                financialEntries = secondary.financialEntries
            ).size
        } else {
            0
        }

        val activeFuelForIntelligence = automaticMeasurement.activeFuelType
            ?.takeIf { automaticMeasurement.isActive }
            ?: vehicleBundle.lastFuel?.fuelType

        val intelligenceSnapshot = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = fuelEntries,
            tripEntries = intelligenceInput.trips,
            activeFuelType = activeFuelForIntelligence,
            fuelScope = intelligenceInput.fuelScope,
            comparisonMode = intelligenceInput.comparisonMode
        )

        DashboardUiState(
            isLoading = false,
            vehicle = vehicle,
            telemetry = telemetry,
            lastFuelEntry = vehicleBundle.lastFuel,
            automaticMeasurement = automaticMeasurement,
            openingTelemetry = openingTelemetry,
            latestCompletedCycle = cyclesAnalysis.completedCycles.lastOrNull(),
            miniCharts = miniCharts,
            maintenanceSummary = maintenanceSummary,
            totalAccumulatedSpent = totalAccumulatedSpent,
            activeAlertsCount = activeAlertsCount,
            intelligence = intelligenceSnapshot,
            backupFreshness = backupFreshness,
            isSubmitting = secondary.isSubmitting,
            errorMessage = secondary.messages.first,
            successMessage = secondary.messages.second
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardUiState(isLoading = true)
        )

    init {
        viewModelScope.launch {
            repository.ensureDefaultVehicleCreated()
            maintenanceRepository.ensureDefaultPlansExist()
        }
    }

    fun updateOdometer(newKm: Double) {
        if (_isSubmitting.value) return
        val currentVehicle = uiState.value.vehicle
        if (!newKm.isFinite() || newKm < 0.0) {
            _messageFlow.value = "Informe uma quilometragem válida." to null
            return
        }
        if (currentVehicle != null && newKm < currentVehicle.currentOdometer) {
            _messageFlow.value = "O novo odômetro não pode ser menor que o atual (${currentVehicle.currentOdometer} km)." to null
            return
        }

        val prevKm = currentVehicle?.currentOdometer
        viewModelScope.launch {
            writeMutex.withLock {
                _isSubmitting.value = true
                try {
                    repository.updateOdometer(newKm)
                    if (prevKm != null && kotlin.math.abs(newKm - prevKm) > 0.001) {
                        preferencesManager?.recordManualOdometerChange(
                            previousKm = prevKm,
                            newKm = newKm,
                            source = "COCKPIT"
                        )
                    }
                    onMaintenanceUpdated()
                    _messageFlow.value = null to "Odômetro atualizado para $newKm km com sucesso!"
                } catch (e: Exception) {
                    _messageFlow.value = "Erro ao atualizar odômetro: ${e.message}" to null
                } finally {
                    _isSubmitting.value = false
                }
            }
        }
    }

    fun quickFuel(
        odometer: Double,
        liters: Double,
        pricePerLiter: Double,
        fuelType: String,
        isFullTank: Boolean = true
    ) {
        if (_isSubmitting.value) return
        val vehicle = uiState.value.vehicle ?: return
        val totalPrice = FuelCalculationUtils.roundDecimal(liters * pricePerLiter, 2)
        val validation = FuelCalculationUtils.validateFuelEntry(
            odometer = odometer,
            liters = liters,
            pricePerLiter = pricePerLiter,
            totalPrice = totalPrice,
            fuelType = fuelType,
            lastKnownOdometer = vehicle.currentOdometer,
            isEditMode = false,
            tankCapacityLiters = vehicle.tankCapacityLiters
        )
        if (validation is FuelCalculationUtils.ValidationResult.Error) {
            _messageFlow.value = validation.message to null
            return
        }

        viewModelScope.launch {
            writeMutex.withLock {
                _isSubmitting.value = true
                try {
                    fuelRepository.addFuelEntry(
                        FuelEntryEntity(
                            vehicleId = vehicle.id,
                            timestamp = System.currentTimeMillis(),
                            odometer = odometer,
                            liters = liters,
                            pricePerLiter = pricePerLiter,
                            totalPrice = totalPrice,
                            fuelType = fuelType.trim(),
                            gasStation = "",
                            isFullTank = isFullTank,
                            notes = "Abastecimento rápido pelo Cockpit"
                        )
                    )
                    onMaintenanceUpdated()
                    _messageFlow.value = null to "Abastecimento de ${String.format("%.2f", liters)} L gravado no Room!"
                } catch (e: Exception) {
                    _messageFlow.value = (e.message ?: "Erro ao salvar abastecimento.") to null
                } finally {
                    _isSubmitting.value = false
                }
            }
        }
    }

    fun confirmMaintenanceFromCockpit(
        planId: Long,
        completedKm: Double,
        paidValue: Double?,
        workshop: String,
        notes: String
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            writeMutex.withLock {
                _isSubmitting.value = true
                try {
                    maintenanceRepository.confirmMaintenanceCompletion(
                        planId = planId,
                        completedDate = System.currentTimeMillis(),
                        completedKm = completedKm,
                        paidValue = paidValue,
                        workshop = workshop,
                        notes = notes
                    )
                    onMaintenanceUpdated()
                    _messageFlow.value = null to "Manutenção confirmada e próxima revisão recalculada!"
                } catch (e: Exception) {
                    _messageFlow.value = (e.message ?: "Erro ao confirmar manutenção.") to null
                } finally {
                    _isSubmitting.value = false
                }
            }
        }
    }

    fun selectIntelligenceComparisonMode(mode: ComparisonWindowMode) {
        _intelligenceComparisonMode.value = mode
    }

    fun selectIntelligenceFuelScope(scope: IntelligenceFuelScope) {
        _intelligenceFuelScope.value = scope
    }

    fun clearMessages() {
        _messageFlow.value = null to null
    }

    private data class VehicleBundle(
        val vehicle: Vehicle?,
        val telemetry: VehicleTelemetry,
        val lastFuel: FuelEntryEntity?,
        val fuelEntries: List<FuelEntryEntity>
    )

    private data class IntelligenceInputBundle(
        val trips: List<TripEntryEntity>,
        val comparisonMode: ComparisonWindowMode,
        val fuelScope: IntelligenceFuelScope
    )

    private data class SecondaryBundle(
        val plans: List<MaintenancePlanEntity>,
        val maintenanceHistory: List<MaintenanceEntryEntity>,
        val financialEntries: List<FinancialEntryEntity>,
        val persistedActiveAlerts: Int,
        val messages: Pair<String?, String?>,
        val isSubmitting: Boolean
    )

    class Factory(
        private val repository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val preferencesManager: PreferencesManager? = null,
        private val onMaintenanceUpdated: () -> Unit = {},
        private val financialRepository: FinancialRepository? = null,
        private val alertDao: AlertDao? = null,
        private val tripRepository: TripRepository? = null,
        private val adxDao: AdxDao? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(
                repository = repository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                preferencesManager = preferencesManager,
                onMaintenanceUpdated = onMaintenanceUpdated,
                financialRepository = financialRepository,
                alertDao = alertDao,
                tripRepository = tripRepository,
                adxDao = adxDao
            ) as T
        }
    }
}
