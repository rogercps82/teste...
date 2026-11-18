package com.example.features.performance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AutovexIntelligenceEngine
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleEfficiencyIndexEngine
import com.example.domain.model.VehicleEfficiencyIndexReport
import com.example.domain.model.VehiclePerformanceReport
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class VehiclePerformanceUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val report: VehiclePerformanceReport = VehiclePerformanceReport(),
    val efficiencyReport: VehicleEfficiencyIndexReport = VehicleEfficiencyIndexReport()
)

class VehiclePerformanceViewModel(
    vehicleRepository: VehicleRepository,
    fuelRepository: FuelRepository
) : ViewModel() {

    private val _selectedFuelFilter = MutableStateFlow(ChartsAdvancedAnalytics.FILTER_ALL)

    val uiState: StateFlow<VehiclePerformanceUiState> = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        _selectedFuelFilter
    ) { vehicle, fuelEntries, fuelFilter ->
        val report = AutovexIntelligenceEngine.buildVehiclePerformanceReport(
            fuelEntries = fuelEntries,
            fuelFilter = fuelFilter
        )
        val efficiencyReport = VehicleEfficiencyIndexEngine.evaluate(
            fuelEntries = fuelEntries,
            fuelFilter = fuelFilter
        )
        VehiclePerformanceUiState(
            isLoading = false,
            vehicle = vehicle,
            report = report,
            efficiencyReport = efficiencyReport
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VehiclePerformanceUiState(isLoading = true)
    )

    fun selectFuelFilter(fuelFilter: String) {
        _selectedFuelFilter.value = if (ChartsAdvancedAnalytics.isAllFilter(fuelFilter)) {
            ChartsAdvancedAnalytics.FILTER_ALL
        } else {
            ChartsAdvancedAnalytics.normalizeFuelName(fuelFilter)
        }
    }

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VehiclePerformanceViewModel(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository
            ) as T
        }
    }
}
