package com.example.features.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.TollEntryEntity
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.GeneralPerformanceReport
import com.example.domain.model.GeneralPerformanceReportEngine
import com.example.domain.model.GeneralReportComparisonMode
import com.example.domain.model.GeneralReportPeriod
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
private const val SIXTY_DAYS_MS = 60L * 24L * 60L * 60L * 1000L

private data class ReportControls(
    val period: GeneralReportPeriod = GeneralReportPeriod.LAST_30_DAYS,
    val customAStartMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val customAEndMs: Long = System.currentTimeMillis(),
    val fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val compareMode: GeneralReportComparisonMode = GeneralReportComparisonMode.EQUIVALENT_PREVIOUS,
    val periodB: GeneralReportPeriod = GeneralReportPeriod.LAST_90_DAYS,
    val customBStartMs: Long = System.currentTimeMillis() - SIXTY_DAYS_MS,
    val customBEndMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS
)

private data class ReportCoreData(
    val vehicle: Vehicle?,
    val fuel: List<FuelEntryEntity>,
    val maint: List<MaintenanceEntryEntity>,
    val plans: List<MaintenancePlanEntity>
)

private data class ReportFinanceAndTolls(
    val financial: List<FinancialEntryEntity>,
    val tolls: List<TollEntryEntity>
)

private data class ReportAllData(
    val vehicle: Vehicle?,
    val fuel: List<FuelEntryEntity>,
    val maint: List<MaintenanceEntryEntity>,
    val plans: List<MaintenancePlanEntity>,
    val financial: List<FinancialEntryEntity>,
    val tolls: List<TollEntryEntity>
)

data class GeneralPerformanceReportUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val selectedPeriod: GeneralReportPeriod = GeneralReportPeriod.LAST_30_DAYS,
    val customAStartMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val customAEndMs: Long = System.currentTimeMillis(),
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val compareMode: GeneralReportComparisonMode = GeneralReportComparisonMode.EQUIVALENT_PREVIOUS,
    val selectedPeriodB: GeneralReportPeriod = GeneralReportPeriod.LAST_90_DAYS,
    val customBStartMs: Long = System.currentTimeMillis() - SIXTY_DAYS_MS,
    val customBEndMs: Long = System.currentTimeMillis() - THIRTY_DAYS_MS,
    val report: GeneralPerformanceReport = GeneralPerformanceReport()
)

class GeneralPerformanceReportViewModel(
    vehicleRepository: VehicleRepository,
    fuelRepository: FuelRepository,
    maintenanceRepository: MaintenanceRepository,
    financialRepository: FinancialRepository,
    tollRepository: TollRepository
) : ViewModel() {

    private val _controls = MutableStateFlow(ReportControls())

    private val coreFlow = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        maintenanceRepository.getAllHistory(),
        maintenanceRepository.getAllPlans()
    ) { vehicle, fuel, maint, plans ->
        ReportCoreData(vehicle, fuel, maint, plans)
    }

    private val financeTollsFlow = combine(
        financialRepository.getAllEntries(),
        tollRepository.getAllEntries()
    ) { financial, tolls ->
        ReportFinanceAndTolls(financial, tolls)
    }

    private val dataFlow = combine(coreFlow, financeTollsFlow) { core, extra ->
        ReportAllData(
            vehicle = core.vehicle,
            fuel = core.fuel,
            maint = core.maint,
            plans = core.plans,
            financial = extra.financial,
            tolls = extra.tolls
        )
    }

    val uiState: StateFlow<GeneralPerformanceReportUiState> = combine(
        dataFlow,
        _controls
    ) { data, controls ->
        val report = GeneralPerformanceReportEngine.evaluate(
            vehicle = data.vehicle,
            fuelEntries = data.fuel,
            maintenanceEntries = data.maint,
            maintenancePlans = data.plans,
            financialEntries = data.financial,
            tollEntries = data.tolls,
            period = controls.period,
            customAStartMs = controls.customAStartMs,
            customAEndMs = controls.customAEndMs,
            fuelFilter = controls.fuelFilter,
            compareMode = controls.compareMode,
            periodB = controls.periodB,
            customBStartMs = controls.customBStartMs,
            customBEndMs = controls.customBEndMs
        )

        GeneralPerformanceReportUiState(
            isLoading = false,
            vehicle = data.vehicle,
            selectedPeriod = controls.period,
            customAStartMs = controls.customAStartMs,
            customAEndMs = controls.customAEndMs,
            selectedFuelFilter = controls.fuelFilter,
            compareMode = controls.compareMode,
            selectedPeriodB = controls.periodB,
            customBStartMs = controls.customBStartMs,
            customBEndMs = controls.customBEndMs,
            report = report
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GeneralPerformanceReportUiState(isLoading = true)
    )

    fun selectPeriod(period: GeneralReportPeriod) {
        _controls.update { it.copy(period = period) }
    }

    fun setCustomARange(startMs: Long, endMs: Long) {
        _controls.update {
            it.copy(
                period = GeneralReportPeriod.CUSTOM,
                customAStartMs = minOf(startMs, endMs),
                customAEndMs = maxOf(startMs, endMs)
            )
        }
    }

    fun selectFuelFilter(fuel: String) {
        val normalized = if (ChartsAdvancedAnalytics.isAllFilter(fuel)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuel)
        }
        _controls.update { it.copy(fuelFilter = normalized) }
    }

    fun selectComparisonMode(mode: GeneralReportComparisonMode) {
        _controls.update { it.copy(compareMode = mode) }
    }

    fun selectPeriodB(periodB: GeneralReportPeriod) {
        _controls.update { it.copy(periodB = periodB) }
    }

    fun setCustomBRange(startMs: Long, endMs: Long) {
        _controls.update {
            it.copy(
                compareMode = GeneralReportComparisonMode.CUSTOM_PAIR,
                periodB = GeneralReportPeriod.CUSTOM,
                customBStartMs = minOf(startMs, endMs),
                customBEndMs = maxOf(startMs, endMs)
            )
        }
    }

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val financialRepository: FinancialRepository,
        private val tollRepository: TollRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GeneralPerformanceReportViewModel(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                financialRepository = financialRepository,
                tollRepository = tollRepository
            ) as T
        }
    }
}
