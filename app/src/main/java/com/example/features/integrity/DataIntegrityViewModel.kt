package com.example.features.integrity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.domain.model.DataIntegrityEngine
import com.example.domain.model.DataIntegrityReport
import com.example.domain.model.IntegrityCategory
import com.example.domain.model.IntegrityFinding
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.Vehicle
import com.example.domain.repository.FinancialRepository
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.MeasurementRepository
import com.example.domain.repository.TollRepository
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DataIntegrityUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val report: DataIntegrityReport = DataIntegrityReport(),
    val selectedCategoryFilter: IntegrityCategory? = null,
    val selectedStatusFilter: IntegrityStatus? = null,
    val filteredFindings: List<IntegrityFinding> = emptyList(),
    val selectedFindingForDetail: IntegrityFinding? = null
)

private data class CoreAuditSnapshot(
    val vehicle: Vehicle?,
    val fuelEntries: List<FuelEntryEntity>,
    val maintenanceEntries: List<MaintenanceEntryEntity>,
    val maintenancePlans: List<MaintenancePlanEntity>
)

private data class FinancialAuditSnapshot(
    val financialEntries: List<FinancialEntryEntity>,
    val measurements: List<MeasurementEntity>,
    val tollBatches: List<TollImportBatchEntity>,
    val tollEntries: List<TollEntryEntity>
)

private data class IntegrityFilterSelection(
    val category: IntegrityCategory? = null,
    val status: IntegrityStatus? = null,
    val detailFindingId: String? = null,
    val refreshTick: Long = System.currentTimeMillis()
)

/**
 * ViewModel exclusivamente de leitura da Central de Integridade dos Dados.
 * Não possui operações de escrita, exclusão ou alteração automática no Room ou backups.
 */
class DataIntegrityViewModel(
    vehicleRepository: VehicleRepository,
    fuelRepository: FuelRepository,
    maintenanceRepository: MaintenanceRepository,
    financialRepository: FinancialRepository,
    measurementRepository: MeasurementRepository,
    tollRepository: TollRepository
) : ViewModel() {

    private val _filterState = MutableStateFlow(IntegrityFilterSelection())

    private val coreSnapshotFlow = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        maintenanceRepository.getAllHistory(),
        maintenanceRepository.getAllPlans()
    ) { vehicle, fuels, maintHistory, maintPlans ->
        CoreAuditSnapshot(
            vehicle = vehicle,
            fuelEntries = fuels,
            maintenanceEntries = maintHistory,
            maintenancePlans = maintPlans
        )
    }

    private val financialSnapshotFlow = combine(
        financialRepository.getAllEntries(),
        measurementRepository.getAllMeasurements(),
        tollRepository.getAllBatches(),
        tollRepository.getAllEntries()
    ) { financials, measurements, batches, tolls ->
        FinancialAuditSnapshot(
            financialEntries = financials,
            measurements = measurements,
            tollBatches = batches,
            tollEntries = tolls
        )
    }

    val uiState: StateFlow<DataIntegrityUiState> = combine(
        coreSnapshotFlow,
        financialSnapshotFlow,
        _filterState
    ) { core, fin, filter ->
        val report = DataIntegrityEngine.evaluate(
            vehicle = core.vehicle,
            fuelEntries = core.fuelEntries,
            maintenanceEntries = core.maintenanceEntries,
            maintenancePlans = core.maintenancePlans,
            financialEntries = fin.financialEntries,
            measurements = fin.measurements,
            tollBatches = fin.tollBatches,
            tollEntries = fin.tollEntries,
            nowMs = filter.refreshTick
        )

        val filtered = report.findings.filter { finding ->
            val matchesCategory = filter.category == null || finding.category == filter.category
            val matchesStatus = filter.status == null || finding.status == filter.status
            matchesCategory && matchesStatus
        }

        val detailFinding = filter.detailFindingId?.let { id ->
            report.findings.firstOrNull { it.id == id }
        }

        DataIntegrityUiState(
            isLoading = false,
            vehicle = core.vehicle,
            report = report,
            selectedCategoryFilter = filter.category,
            selectedStatusFilter = filter.status,
            filteredFindings = filtered,
            selectedFindingForDetail = detailFinding
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DataIntegrityUiState(isLoading = true)
    )

    fun selectCategoryFilter(category: IntegrityCategory?) {
        _filterState.value = _filterState.value.copy(
            category = if (_filterState.value.category == category) null else category
        )
    }

    fun selectStatusFilter(status: IntegrityStatus?) {
        _filterState.value = _filterState.value.copy(
            status = if (_filterState.value.status == status) null else status
        )
    }

    fun clearFilters() {
        _filterState.value = _filterState.value.copy(category = null, status = null)
    }

    fun openFindingDetail(finding: IntegrityFinding) {
        _filterState.value = _filterState.value.copy(detailFindingId = finding.id)
    }

    fun dismissFindingDetail() {
        _filterState.value = _filterState.value.copy(detailFindingId = null)
    }

    fun refreshAudit() {
        _filterState.value = _filterState.value.copy(refreshTick = System.currentTimeMillis())
    }

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val financialRepository: FinancialRepository,
        private val measurementRepository: MeasurementRepository,
        private val tollRepository: TollRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DataIntegrityViewModel::class.java)) {
                return DataIntegrityViewModel(
                    vehicleRepository = vehicleRepository,
                    fuelRepository = fuelRepository,
                    maintenanceRepository = maintenanceRepository,
                    financialRepository = financialRepository,
                    measurementRepository = measurementRepository,
                    tollRepository = tollRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
