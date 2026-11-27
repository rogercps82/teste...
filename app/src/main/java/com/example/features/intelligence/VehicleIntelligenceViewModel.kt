package com.example.features.intelligence

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.database.dao.AlertDao
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.AutonomyForecastReport
import com.example.domain.model.AutonomySimulationReport
import com.example.domain.model.AutovexIntelligenceEngine
import com.example.domain.model.AutovexIntelligenceHubEngine
import com.example.domain.model.AutovexIntelligenceHubReport
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ConsumptionDiagnosticReport
import com.example.domain.model.ConsumptionFinancialImpact
import com.example.domain.model.DiagnosticPeriodFilter
import com.example.domain.model.EvolutionCompareMode
import com.example.domain.model.EvolutionEventCategory
import com.example.domain.model.EvolutionHistoryFilter
import com.example.domain.model.EvolutionTimelineEvent
import com.example.domain.model.HubInsightCategory
import com.example.domain.model.RealCostPeriodFilter
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleEvolutionHistoryReport
import com.example.domain.model.VehicleEvolutionReport
import com.example.domain.model.VehicleEvolutionTimelineItem
import com.example.domain.repository.FinancialRepository
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.TripRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L

enum class IntelligenceTab(val label: String, val testTag: String) {
    CENTRAL("Central", "intel_tab_central"),
    DIAGNOSTICO("Diagnóstico", "intel_tab_diagnostico"),
    AUTONOMIA("Autonomia", "intel_tab_autonomia"),
    EVOLUCAO("Evolução", "intel_tab_evolucao")
}

private data class IntelligenceControls(
    val selectedTab: IntelligenceTab = IntelligenceTab.CENTRAL,
    val hubPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val hubFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val hubCategoryFilter: HubInsightCategory? = null,
    val diagnosticFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val diagnosticPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val autonomyFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val autonomyPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val litersInput: String = "",
    val tripDistanceInput: String = "300",
    val evolutionCategoryFilter: EvolutionEventCategory = EvolutionEventCategory.ALL,
    val evolutionPeriodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val evolutionCustomStartMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val evolutionCustomEndMs: Long = System.currentTimeMillis(),
    val evolutionFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val evolutionCompareMode: EvolutionCompareMode = EvolutionCompareMode.EQUIVALENT_PREVIOUS,
    val evolutionPeriodBFilter: RealCostPeriodFilter = RealCostPeriodFilter.LAST_30_DAYS,
    val evolutionCompareBStartMs: Long = System.currentTimeMillis() - 2L * THIRTY_DAYS_MS,
    val evolutionCompareBEndMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val evolutionHistoryFilter: EvolutionHistoryFilter = EvolutionHistoryFilter.ALL
)

private data class IntelligenceDataBundle(
    val vehicle: Vehicle?,
    val fuelEntries: List<FuelEntryEntity>,
    val maintenanceEntries: List<MaintenanceEntryEntity>,
    val maintenancePlans: List<MaintenancePlanEntity>,
    val financialEntries: List<FinancialEntryEntity>,
    val tripEntries: List<TripEntryEntity>,
    val alerts: List<AlertRecordEntity>
)

data class VehicleIntelligenceUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val selectedTab: IntelligenceTab = IntelligenceTab.CENTRAL,
    val hubPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val hubFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val hubCategoryFilter: HubInsightCategory? = null,
    val hub: AutovexIntelligenceHubReport = AutovexIntelligenceHubReport(),
    val diagnosticFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val diagnosticPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val diagnosticFinancialImpacts: List<ConsumptionFinancialImpact> = emptyList(),
    val autonomyFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val autonomyPeriodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
    val litersInput: String = "",
    val tripDistanceInput: String = "300",
    val evolutionCategoryFilter: EvolutionEventCategory = EvolutionEventCategory.ALL,
    val evolutionPeriodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val evolutionCustomStartMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val evolutionCustomEndMs: Long = System.currentTimeMillis(),
    val evolutionFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val evolutionCompareMode: EvolutionCompareMode = EvolutionCompareMode.EQUIVALENT_PREVIOUS,
    val evolutionPeriodBFilter: RealCostPeriodFilter = RealCostPeriodFilter.LAST_30_DAYS,
    val evolutionCompareBStartMs: Long = System.currentTimeMillis() - 2L * THIRTY_DAYS_MS,
    val evolutionCompareBEndMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val evolutionHistoryFilter: EvolutionHistoryFilter = EvolutionHistoryFilter.ALL,
    val diagnostic: ConsumptionDiagnosticReport = ConsumptionDiagnosticReport(),
    val activeConsumptionAlerts: List<AlertRecordEntity> = emptyList(),
    val normalizedConsumptionAlerts: List<AlertRecordEntity> = emptyList(),
    val autonomy: AutonomyForecastReport = AutonomyForecastReport(),
    val autonomySimulation: AutonomySimulationReport = AutonomySimulationReport(),
    val evolution: VehicleEvolutionReport = VehicleEvolutionReport(),
    val filteredEvolutionEvents: List<EvolutionTimelineEvent> = emptyList(),
    val evolutionHistory: VehicleEvolutionHistoryReport = VehicleEvolutionHistoryReport(),
    val filteredEvolutionHistoryItems: List<VehicleEvolutionTimelineItem> = emptyList()
)

class VehicleIntelligenceViewModel(
    vehicleRepository: VehicleRepository,
    fuelRepository: FuelRepository,
    maintenanceRepository: MaintenanceRepository,
    financialRepository: FinancialRepository,
    alertDao: AlertDao? = null,
    tripRepository: TripRepository? = null,
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _controls = MutableStateFlow(IntelligenceControls())

    private val coreDataFlow = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        maintenanceRepository.getAllHistory(),
        financialRepository.getAllEntries()
    ) { vehicle, fuel, maintenance, financial ->
        CoreDataSlice(vehicle, fuel, maintenance, financial)
    }

    private val auxiliaryDataFlow = combine(
        maintenanceRepository.getAllPlans(),
        tripRepository?.getAllTrips() ?: flowOf(emptyList()),
        alertDao?.getAll() ?: flowOf(emptyList())
    ) { plans, trips, alerts ->
        AuxiliaryDataSlice(plans, trips, alerts)
    }

    private val dataFlow = combine(coreDataFlow, auxiliaryDataFlow) { core, aux ->
        IntelligenceDataBundle(
            vehicle = core.vehicle,
            fuelEntries = core.fuelEntries,
            maintenanceEntries = core.maintenanceEntries,
            maintenancePlans = aux.maintenancePlans,
            financialEntries = core.financialEntries,
            tripEntries = aux.tripEntries,
            alerts = aux.alerts
        )
    }

    val uiState: StateFlow<VehicleIntelligenceUiState> = combine(
        dataFlow,
        _controls
    ) { data, controls ->
        val activeFuelEntries = data.fuelEntries.filter { it.deletedAt == null }
        val diagnostic = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = activeFuelEntries,
            fuelFilter = controls.diagnosticFuelFilter,
            periodFilter = controls.diagnosticPeriodFilter
        )
        val diagnosticFinancialImpacts = AutovexIntelligenceHubEngine.computeConsumptionFinancialImpacts(diagnostic)

        val parsedTripKm = controls.tripDistanceInput.trim().replace(",", ".").toDoubleOrNull()
            ?.takeIf { it.isFinite() && it > 0.0 } ?: 300.0
        val autonomy = AutovexIntelligenceEngine.buildAutonomyForecast(
            vehicle = data.vehicle,
            fuelEntries = activeFuelEntries,
            targetDistanceKm = parsedTripKm
        )
        val autonomySimulation = AutovexIntelligenceEngine.evaluateAutonomySimulation(
            vehicle = data.vehicle,
            fuelEntries = activeFuelEntries,
            fuelFilter = controls.autonomyFuelFilter,
            periodFilter = controls.autonomyPeriodFilter,
            litersRaw = controls.litersInput,
            distanceRaw = controls.tripDistanceInput
        )
        val evolution = AutovexIntelligenceEngine.buildVehicleEvolutionReport(
            fuelEntries = activeFuelEntries,
            maintenanceEntries = data.maintenanceEntries,
            financialEntries = data.financialEntries
        )
        val filteredEvents = if (controls.evolutionCategoryFilter == EvolutionEventCategory.ALL) {
            evolution.timelineEvents
        } else {
            evolution.timelineEvents.filter { it.category == controls.evolutionCategoryFilter }
        }
        val evolutionHistory = AutovexIntelligenceEngine.evaluateVehicleEvolutionHistory(
            vehicle = data.vehicle,
            fuelEntries = activeFuelEntries,
            maintenanceEntries = data.maintenanceEntries,
            financialEntries = data.financialEntries,
            periodFilter = controls.evolutionPeriodFilter,
            customStartMs = controls.evolutionCustomStartMs,
            customEndMs = controls.evolutionCustomEndMs,
            fuelFilter = controls.evolutionFuelFilter,
            compareMode = controls.evolutionCompareMode,
            periodBFilter = controls.evolutionPeriodBFilter,
            customBStartMs = controls.evolutionCompareBStartMs,
            customBEndMs = controls.evolutionCompareBEndMs
        )
        val filteredHistoryItems = if (controls.evolutionHistoryFilter == EvolutionHistoryFilter.ALL) {
            evolutionHistory.timelineItems
        } else {
            evolutionHistory.timelineItems.filter { it.filterCategory == controls.evolutionHistoryFilter }
        }

        // Reutiliza relatórios já calculados quando filtros da Central coincidem, economizando CPU/RAM
        val reusableDiag = if (
            controls.hubPeriodFilter == controls.diagnosticPeriodFilter &&
            controls.hubFuelFilter == controls.diagnosticFuelFilter
        ) diagnostic else null

        val mappedHubCostPeriod = AutovexIntelligenceHubEngine.mapToRealCostPeriod(controls.hubPeriodFilter)
        val reusableEvo = if (
            controls.evolutionPeriodFilter == mappedHubCostPeriod &&
            controls.evolutionFuelFilter == controls.hubFuelFilter &&
            controls.evolutionCompareMode == EvolutionCompareMode.EQUIVALENT_PREVIOUS
        ) evolutionHistory else null

        val hubReport = AutovexIntelligenceHubEngine.evaluate(
            vehicle = data.vehicle,
            fuelEntries = data.fuelEntries,
            tripEntries = data.tripEntries,
            maintenanceEntries = data.maintenanceEntries,
            maintenancePlans = data.maintenancePlans,
            financialEntries = data.financialEntries,
            periodFilter = controls.hubPeriodFilter,
            fuelFilter = controls.hubFuelFilter,
            precomputedDiagnostic = reusableDiag,
            precomputedEvolutionHistory = reusableEvo
        )

        val consumptionAlerts = data.alerts.filter {
            it.category.equals(AlertCategory.CONSUMPTION.id, ignoreCase = true)
        }

        VehicleIntelligenceUiState(
            isLoading = false,
            vehicle = data.vehicle,
            selectedTab = controls.selectedTab,
            hubPeriodFilter = controls.hubPeriodFilter,
            hubFuelFilter = controls.hubFuelFilter,
            hubCategoryFilter = controls.hubCategoryFilter,
            hub = hubReport,
            diagnosticFuelFilter = controls.diagnosticFuelFilter,
            diagnosticPeriodFilter = controls.diagnosticPeriodFilter,
            diagnosticFinancialImpacts = diagnosticFinancialImpacts,
            autonomyFuelFilter = controls.autonomyFuelFilter,
            autonomyPeriodFilter = controls.autonomyPeriodFilter,
            litersInput = controls.litersInput,
            tripDistanceInput = controls.tripDistanceInput,
            evolutionCategoryFilter = controls.evolutionCategoryFilter,
            evolutionPeriodFilter = controls.evolutionPeriodFilter,
            evolutionCustomStartMs = controls.evolutionCustomStartMs,
            evolutionCustomEndMs = controls.evolutionCustomEndMs,
            evolutionFuelFilter = controls.evolutionFuelFilter,
            evolutionCompareMode = controls.evolutionCompareMode,
            evolutionPeriodBFilter = controls.evolutionPeriodBFilter,
            evolutionCompareBStartMs = controls.evolutionCompareBStartMs,
            evolutionCompareBEndMs = controls.evolutionCompareBEndMs,
            evolutionHistoryFilter = controls.evolutionHistoryFilter,
            diagnostic = diagnostic,
            activeConsumptionAlerts = consumptionAlerts.filter { !it.isResolved },
            normalizedConsumptionAlerts = consumptionAlerts.filter { it.isResolved },
            autonomy = autonomy,
            autonomySimulation = autonomySimulation,
            evolution = evolution,
            filteredEvolutionEvents = filteredEvents,
            evolutionHistory = evolutionHistory,
            filteredEvolutionHistoryItems = filteredHistoryItems
        )
    }
        .flowOn(computationDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = VehicleIntelligenceUiState(isLoading = true)
        )

    fun selectTab(tab: IntelligenceTab) {
        _controls.update { it.copy(selectedTab = tab) }
    }

    fun selectHubPeriod(period: DiagnosticPeriodFilter) {
        _controls.update { it.copy(hubPeriodFilter = period) }
    }

    fun selectHubFuel(fuel: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuel)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuel)
        }
        _controls.update { it.copy(hubFuelFilter = normalized) }
    }

    fun selectHubCategory(category: HubInsightCategory?) {
        _controls.update { it.copy(hubCategoryFilter = category) }
    }

    fun selectDiagnosticFuel(fuel: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuel)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuel)
        }
        _controls.update { it.copy(diagnosticFuelFilter = normalized) }
    }

    fun selectDiagnosticPeriod(period: DiagnosticPeriodFilter) {
        _controls.update { it.copy(diagnosticPeriodFilter = period) }
    }

    fun selectAutonomyFuel(fuel: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuel)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuel)
        }
        _controls.update { it.copy(autonomyFuelFilter = normalized) }
    }

    fun selectAutonomyPeriod(period: DiagnosticPeriodFilter) {
        _controls.update { it.copy(autonomyPeriodFilter = period) }
    }

    fun setSimulationLitersInput(raw: String) {
        _controls.update { it.copy(litersInput = raw) }
    }

    fun setTripDistanceInput(raw: String) {
        _controls.update { it.copy(tripDistanceInput = raw) }
    }

    fun setEvolutionCategoryFilter(category: EvolutionEventCategory) {
        _controls.update { it.copy(evolutionCategoryFilter = category) }
    }

    fun selectEvolutionPeriod(period: RealCostPeriodFilter) {
        _controls.update { it.copy(evolutionPeriodFilter = period) }
    }

    fun setEvolutionCustomRange(startMs: Long, endMs: Long) {
        val orderedStart = minOf(startMs, endMs)
        val orderedEnd = maxOf(startMs, endMs)
        _controls.update {
            it.copy(
                evolutionPeriodFilter = RealCostPeriodFilter.CUSTOM,
                evolutionCustomStartMs = orderedStart,
                evolutionCustomEndMs = orderedEnd
            )
        }
    }

    fun selectEvolutionFuel(fuel: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuel)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuel)
        }
        _controls.update { it.copy(evolutionFuelFilter = normalized) }
    }

    fun selectEvolutionCompareMode(mode: EvolutionCompareMode) {
        _controls.update { it.copy(evolutionCompareMode = mode) }
    }

    fun selectEvolutionPeriodB(period: RealCostPeriodFilter) {
        _controls.update {
            it.copy(
                evolutionCompareMode = EvolutionCompareMode.CUSTOM_PAIR,
                evolutionPeriodBFilter = period
            )
        }
    }

    fun setEvolutionCompareBRange(startMs: Long, endMs: Long) {
        val orderedStart = minOf(startMs, endMs)
        val orderedEnd = maxOf(startMs, endMs)
        _controls.update {
            it.copy(
                evolutionCompareMode = EvolutionCompareMode.CUSTOM_PAIR,
                evolutionPeriodBFilter = RealCostPeriodFilter.CUSTOM,
                evolutionCompareBStartMs = orderedStart,
                evolutionCompareBEndMs = orderedEnd
            )
        }
    }

    fun selectEvolutionHistoryFilter(filter: EvolutionHistoryFilter) {
        _controls.update { it.copy(evolutionHistoryFilter = filter) }
    }

    private data class CoreDataSlice(
        val vehicle: Vehicle?,
        val fuelEntries: List<FuelEntryEntity>,
        val maintenanceEntries: List<MaintenanceEntryEntity>,
        val financialEntries: List<FinancialEntryEntity>
    )

    private data class AuxiliaryDataSlice(
        val maintenancePlans: List<MaintenancePlanEntity>,
        val tripEntries: List<TripEntryEntity>,
        val alerts: List<AlertRecordEntity>
    )

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val financialRepository: FinancialRepository,
        private val alertDao: AlertDao? = null,
        private val tripRepository: TripRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VehicleIntelligenceViewModel(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                financialRepository = financialRepository,
                alertDao = alertDao,
                tripRepository = tripRepository
            ) as T
        }
    }
}
