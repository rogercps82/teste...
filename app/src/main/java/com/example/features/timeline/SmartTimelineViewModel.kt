package com.example.features.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.ManualOdometerChangeRecord
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.RealCostPeriodFilter
import com.example.domain.model.SmartTimelineEngine
import com.example.domain.model.SmartTimelineEvent
import com.example.domain.model.SmartTimelineFilterType
import com.example.domain.model.SmartTimelineQuery
import com.example.domain.model.SmartTimelineReport
import com.example.domain.model.SmartTimelineSortOrder
import com.example.domain.model.Vehicle
import com.example.domain.repository.FinancialRepository
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.TollRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val PAGE_SIZE = 30
private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L

private data class TimelineDataBundle(
    val vehicle: Vehicle?,
    val fuelEntries: List<FuelEntryEntity>,
    val maintenanceEntries: List<MaintenanceEntryEntity>,
    val financialEntries: List<FinancialEntryEntity>,
    val tollEntries: List<TollEntryEntity>,
    val tollBatches: List<TollImportBatchEntity>,
    val tollReimbursementHistory: List<TollReimbursementHistoryEntity>,
    val odometerHistory: List<ManualOdometerChangeRecord>
)

private data class TimelineControlState(
    val sortOrder: SmartTimelineSortOrder = SmartTimelineSortOrder.NEWEST_FIRST,
    val selectedTypes: Set<SmartTimelineFilterType> = emptySet(),
    val periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val customStartMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val customEndMs: Long = System.currentTimeMillis(),
    val fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val financialCategoryFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val searchQuery: String = "",
    val visibleLimit: Int = PAGE_SIZE,
    val showAdvancedFilters: Boolean = false,
    val selectedEventForDetail: SmartTimelineEvent? = null
)

data class SmartTimelineUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val sortOrder: SmartTimelineSortOrder = SmartTimelineSortOrder.NEWEST_FIRST,
    val selectedTypes: Set<SmartTimelineFilterType> = emptySet(),
    val periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val customStartMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val customEndMs: Long = System.currentTimeMillis(),
    val fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val financialCategoryFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val searchQuery: String = "",
    val showAdvancedFilters: Boolean = false,
    val report: SmartTimelineReport = SmartTimelineReport(),
    val visibleEvents: List<SmartTimelineEvent> = emptyList(),
    val hasMoreEvents: Boolean = false,
    val remainingEventsCount: Int = 0,
    val selectedEventForDetail: SmartTimelineEvent? = null
)

class SmartTimelineViewModel(
    vehicleRepository: VehicleRepository,
    fuelRepository: FuelRepository,
    maintenanceRepository: MaintenanceRepository,
    financialRepository: FinancialRepository,
    tollRepository: TollRepository,
    preferencesManager: PreferencesManager? = null
) : ViewModel() {

    private val _controls = MutableStateFlow(TimelineControlState())

    private val coreDataFlow = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        maintenanceRepository.getAllHistory(),
        financialRepository.getAllEntries()
    ) { vehicle, fuel, maintenance, financial ->
        CoreBundle(vehicle, fuel, maintenance, financial)
    }

    private val tollAndPrefsFlow = combine(
        tollRepository.getAllEntries(),
        tollRepository.getAllBatches(),
        tollRepository.getAllReimbursementHistory(),
        preferencesManager?.manualOdometerHistory ?: flowOf(emptyList())
    ) { tollEntries, tollBatches, tollHistory, odoHistory ->
        TollAndOdoBundle(tollEntries, tollBatches, tollHistory, odoHistory)
    }

    private val dataFlow = combine(coreDataFlow, tollAndPrefsFlow) { core, extra ->
        TimelineDataBundle(
            vehicle = core.vehicle,
            fuelEntries = core.fuel,
            maintenanceEntries = core.maintenance,
            financialEntries = core.financial,
            tollEntries = extra.tollEntries,
            tollBatches = extra.tollBatches,
            tollReimbursementHistory = extra.tollHistory,
            odometerHistory = extra.odoHistory
        )
    }

    val uiState: StateFlow<SmartTimelineUiState> = combine(
        dataFlow,
        _controls
    ) { data, controls ->
        val report = SmartTimelineEngine.build(
            fuelEntries = data.fuelEntries,
            maintenanceEntries = data.maintenanceEntries,
            financialEntries = data.financialEntries,
            tollEntries = data.tollEntries,
            tollBatches = data.tollBatches,
            tollReimbursementHistory = data.tollReimbursementHistory,
            manualOdometerHistory = data.odometerHistory,
            query = SmartTimelineQuery(
                sortOrder = controls.sortOrder,
                selectedTypes = controls.selectedTypes,
                periodFilter = controls.periodFilter,
                customStartMs = controls.customStartMs,
                customEndMs = controls.customEndMs,
                fuelFilter = controls.fuelFilter,
                financialCategoryFilter = controls.financialCategoryFilter,
                searchQuery = controls.searchQuery
            )
        )

        val totalMatched = report.filteredEvents.size
        val limit = controls.visibleLimit.coerceAtLeast(PAGE_SIZE)
        val visible = report.filteredEvents.take(limit)
        val remaining = (totalMatched - visible.size).coerceAtLeast(0)

        SmartTimelineUiState(
            isLoading = false,
            vehicle = data.vehicle,
            sortOrder = controls.sortOrder,
            selectedTypes = controls.selectedTypes,
            periodFilter = controls.periodFilter,
            customStartMs = controls.customStartMs,
            customEndMs = controls.customEndMs,
            fuelFilter = controls.fuelFilter,
            financialCategoryFilter = controls.financialCategoryFilter,
            searchQuery = controls.searchQuery,
            showAdvancedFilters = controls.showAdvancedFilters,
            report = report,
            visibleEvents = visible,
            hasMoreEvents = remaining > 0,
            remainingEventsCount = remaining,
            selectedEventForDetail = controls.selectedEventForDetail
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SmartTimelineUiState(isLoading = true)
    )

    fun toggleSortOrder() {
        _controls.update { cur ->
            val next = if (cur.sortOrder == SmartTimelineSortOrder.NEWEST_FIRST) {
                SmartTimelineSortOrder.OLDEST_FIRST
            } else {
                SmartTimelineSortOrder.NEWEST_FIRST
            }
            cur.copy(sortOrder = next, visibleLimit = PAGE_SIZE)
        }
    }

    fun toggleTypeFilter(type: SmartTimelineFilterType) {
        _controls.update { cur ->
            val nextSet = cur.selectedTypes.toMutableSet()
            if (!nextSet.add(type)) {
                nextSet.remove(type)
            }
            cur.copy(selectedTypes = nextSet, visibleLimit = PAGE_SIZE)
        }
    }

    fun clearTypeFilters() {
        _controls.update { it.copy(selectedTypes = emptySet(), visibleLimit = PAGE_SIZE) }
    }

    fun selectPeriodFilter(period: RealCostPeriodFilter) {
        _controls.update { it.copy(periodFilter = period, visibleLimit = PAGE_SIZE) }
    }

    fun setCustomDateRange(startMs: Long, endMs: Long) {
        _controls.update {
            it.copy(
                periodFilter = RealCostPeriodFilter.CUSTOM,
                customStartMs = minOf(startMs, endMs),
                customEndMs = maxOf(startMs, endMs),
                visibleLimit = PAGE_SIZE
            )
        }
    }

    fun selectFuelFilter(fuel: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuel)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuel)
        }
        _controls.update {
            it.copy(
                fuelFilter = normalized,
                financialCategoryFilter = if (normalized == ChartsAdvancedAnalytics.FILTER_ALL) it.financialCategoryFilter else ChartsAdvancedAnalytics.FILTER_ALL,
                visibleLimit = PAGE_SIZE
            )
        }
    }

    fun selectFinancialCategoryFilter(categoryId: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(categoryId)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            categoryId
        }
        _controls.update {
            it.copy(
                financialCategoryFilter = normalized,
                fuelFilter = if (normalized == ChartsAdvancedAnalytics.FILTER_ALL) it.fuelFilter else ChartsAdvancedAnalytics.FILTER_ALL,
                visibleLimit = PAGE_SIZE
            )
        }
    }

    fun setSearchQuery(query: String) {
        _controls.update { it.copy(searchQuery = query, visibleLimit = PAGE_SIZE) }
    }

    fun toggleAdvancedFilters() {
        _controls.update { it.copy(showAdvancedFilters = !it.showAdvancedFilters) }
    }

    fun clearAllFilters() {
        _controls.update {
            it.copy(
                selectedTypes = emptySet(),
                periodFilter = RealCostPeriodFilter.ALL,
                fuelFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                financialCategoryFilter = ChartsAdvancedAnalytics.FILTER_ALL,
                searchQuery = "",
                visibleLimit = PAGE_SIZE
            )
        }
    }

    fun loadMoreEvents() {
        _controls.update { it.copy(visibleLimit = it.visibleLimit + PAGE_SIZE) }
    }

    fun openEventDetail(event: SmartTimelineEvent) {
        _controls.update { it.copy(selectedEventForDetail = event) }
    }

    fun dismissEventDetail() {
        _controls.update { it.copy(selectedEventForDetail = null) }
    }

    private data class CoreBundle(
        val vehicle: Vehicle?,
        val fuel: List<FuelEntryEntity>,
        val maintenance: List<MaintenanceEntryEntity>,
        val financial: List<FinancialEntryEntity>
    )

    private data class TollAndOdoBundle(
        val tollEntries: List<TollEntryEntity>,
        val tollBatches: List<TollImportBatchEntity>,
        val tollHistory: List<TollReimbursementHistoryEntity>,
        val odoHistory: List<ManualOdometerChangeRecord>
    )

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val financialRepository: FinancialRepository,
        private val tollRepository: TollRepository,
        private val preferencesManager: PreferencesManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SmartTimelineViewModel(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                financialRepository = financialRepository,
                tollRepository = tollRepository,
                preferencesManager = preferencesManager
            ) as T
        }
    }
}
