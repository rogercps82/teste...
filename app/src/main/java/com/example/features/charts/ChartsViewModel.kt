package com.example.features.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.ChartPeriodFilter
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsAdvancedBundle
import com.example.domain.model.ChartsDashboardReport
import com.example.domain.model.ChartsDomainUtils
import com.example.domain.model.ChartsSectionTab
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.domain.model.FuelRefuelStatsReport
import com.example.domain.model.RefuelFrequencyEngine
import com.example.domain.model.RefuelFrequencyReport
import com.example.domain.model.Vehicle
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private data class ChartsControlsState(
    val selectedSection: ChartsSectionTab = ChartsSectionTab.VISAO_GERAL,
    val selectedFilter: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val selectedStationFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val customStartDateMs: Long = ChartsDomainUtils.startOfDay(System.currentTimeMillis() - 29L * 24L * 60L * 60L * 1000L),
    val customEndDateMs: Long = ChartsDomainUtils.endOfDay(System.currentTimeMillis()),
    val comparisonSelectedFuels: Set<String> = emptySet(),
    val individualSelectedFuel: String? = null,
    val stationSectionFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val periodSectionFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val periodCompareA: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
    val periodCompareB: ChartPeriodFilter = ChartPeriodFilter.LAST_90_DAYS
)

data class ChartsUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val selectedSection: ChartsSectionTab = ChartsSectionTab.VISAO_GERAL,
    val selectedFilter: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val selectedStationFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val customStartDateMs: Long = ChartsDomainUtils.startOfDay(System.currentTimeMillis() - 29L * 24L * 60L * 60L * 1000L),
    val customEndDateMs: Long = ChartsDomainUtils.endOfDay(System.currentTimeMillis()),
    val comparisonSelectedFuels: Set<String> = emptySet(),
    val individualSelectedFuel: String? = null,
    val stationSectionFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val periodSectionFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val periodCompareA: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
    val periodCompareB: ChartPeriodFilter = ChartPeriodFilter.LAST_90_DAYS,
    val report: ChartsDashboardReport = ChartsDashboardReport(),
    val advanced: ChartsAdvancedBundle = ChartsAdvancedBundle(),
    val refuelStats: FuelRefuelStatsReport = FuelRefuelStatsReport(),
    val refuelFrequency: RefuelFrequencyReport = RefuelFrequencyReport()
)

class ChartsViewModel(
    fuelRepository: FuelRepository,
    maintenanceRepository: MaintenanceRepository,
    vehicleRepository: VehicleRepository,
    computationDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _controls = MutableStateFlow(ChartsControlsState())

    val uiState: StateFlow<ChartsUiState> = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        maintenanceRepository.getAllHistory(),
        _controls
    ) { vehicle, fuelEntries, maintenanceEntries, controls ->
        val report = ChartsDomainUtils.buildChartsReport(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            filter = controls.selectedFilter,
            customStartMs = controls.customStartDateMs,
            customEndMs = controls.customEndDateMs,
            fuelFilter = controls.selectedFuelFilter,
            stationFilter = controls.selectedStationFilter
        )

        val advanced = ChartsAdvancedAnalytics.buildAdvancedBundle(
            fuelEntries = fuelEntries,
            globalPeriodFilter = controls.selectedFilter,
            globalFuelFilter = controls.selectedFuelFilter,
            globalStationFilter = controls.selectedStationFilter,
            customStartMs = controls.customStartDateMs,
            customEndMs = controls.customEndDateMs,
            comparisonSelectedFuels = controls.comparisonSelectedFuels,
            individualSelectedFuel = controls.individualSelectedFuel,
            stationSectionFuelFilter = controls.stationSectionFuelFilter,
            periodSectionFuelFilter = controls.periodSectionFuelFilter,
            periodCompareA = controls.periodCompareA,
            periodCompareB = controls.periodCompareB
        )

        val refuelStats = FuelRefuelStatsEngine.consolidateForChartPeriod(
            entries = fuelEntries,
            chartPeriod = controls.selectedFilter,
            customStartMs = controls.customStartDateMs,
            customEndMs = controls.customEndDateMs
        )

        val refuelFrequency = RefuelFrequencyEngine.analyzeForChartPeriod(
            entries = fuelEntries,
            chartPeriod = controls.selectedFilter,
            customStartMs = controls.customStartDateMs,
            customEndMs = controls.customEndDateMs
        )

        ChartsUiState(
            isLoading = false,
            vehicle = vehicle,
            selectedSection = controls.selectedSection,
            selectedFilter = controls.selectedFilter,
            selectedFuelFilter = controls.selectedFuelFilter,
            selectedStationFilter = controls.selectedStationFilter,
            customStartDateMs = controls.customStartDateMs,
            customEndDateMs = controls.customEndDateMs,
            comparisonSelectedFuels = advanced.fuelComparison.selectedFuels.toSet(),
            individualSelectedFuel = advanced.individualAnalysis.selectedFuel,
            stationSectionFuelFilter = controls.stationSectionFuelFilter,
            periodSectionFuelFilter = controls.periodSectionFuelFilter,
            periodCompareA = controls.periodCompareA,
            periodCompareB = controls.periodCompareB,
            report = report,
            advanced = advanced,
            refuelStats = refuelStats,
            refuelFrequency = refuelFrequency
        )
    }.flowOn(computationDispatcher).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChartsUiState(isLoading = true)
    )

    fun selectSection(section: ChartsSectionTab) {
        _controls.update { it.copy(selectedSection = section) }
    }

    fun setPeriodFilter(filter: ChartPeriodFilter) {
        _controls.update { it.copy(selectedFilter = filter) }
    }

    fun setCustomDateRange(startMs: Long, endMs: Long) {
        val minTs = minOf(startMs, endMs)
        val maxTs = maxOf(startMs, endMs)
        _controls.update {
            it.copy(
                selectedFilter = ChartPeriodFilter.CUSTOM,
                customStartDateMs = ChartsDomainUtils.startOfDay(minTs),
                customEndDateMs = ChartsDomainUtils.endOfDay(maxTs)
            )
        }
    }

    fun setFuelFilter(fuelFilter: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)
        }
        _controls.update { current ->
            current.copy(
                selectedFuelFilter = normalized,
                individualSelectedFuel = if (normalized == ChartsAdvancedAnalytics.FILTER_ALL) {
                    current.individualSelectedFuel
                } else {
                    normalized
                },
                stationSectionFuelFilter = normalized,
                periodSectionFuelFilter = normalized
            )
        }
    }

    fun setStationFilter(stationFilter: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(stationFilter)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeStationName(stationFilter)
        }
        _controls.update { it.copy(selectedStationFilter = normalized) }
    }

    fun clearCombinedFilters() {
        _controls.update {
            it.copy(
                selectedFilter = ChartPeriodFilter.LAST_30_DAYS,
                selectedFuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                selectedStationFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                stationSectionFuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                periodSectionFuelFilter = ChartsAdvancedAnalytics.FILTER_ALL
            )
        }
    }

    fun toggleComparisonFuel(fuelName: String) {
        val normalized = ChartsAdvancedAnalytics.normalizeFuelName(fuelName)
        val key = ChartsAdvancedAnalytics.fuelKey(normalized)
        _controls.update { current ->
            val baseSet = if (current.comparisonSelectedFuels.isEmpty()) {
                uiState.value.advanced.fuelComparison.selectedFuels.toSet()
            } else {
                current.comparisonSelectedFuels
            }
            val existingMatch = baseSet.firstOrNull { ChartsAdvancedAnalytics.fuelKey(it) == key }
            val updated = if (existingMatch != null) {
                baseSet - existingMatch
            } else {
                baseSet + normalized
            }
            current.copy(comparisonSelectedFuels = updated)
        }
    }

    fun setComparisonFuels(fuels: Set<String>) {
        _controls.update { it.copy(comparisonSelectedFuels = fuels) }
    }

    fun setIndividualFuel(fuelName: String) {
        _controls.update {
            it.copy(individualSelectedFuel = ChartsAdvancedAnalytics.normalizeFuelName(fuelName))
        }
    }

    fun setStationSectionFuel(fuelFilter: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)
        }
        _controls.update { it.copy(stationSectionFuelFilter = normalized) }
    }

    fun setPeriodSectionFuel(fuelFilter: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)
        }
        _controls.update { it.copy(periodSectionFuelFilter = normalized) }
    }

    fun setPeriodCompareTargets(periodA: ChartPeriodFilter, periodB: ChartPeriodFilter) {
        _controls.update {
            it.copy(periodCompareA = periodA, periodCompareB = periodB)
        }
    }

    class Factory(
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val vehicleRepository: VehicleRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChartsViewModel(
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                vehicleRepository = vehicleRepository
            ) as T
        }
    }
}
