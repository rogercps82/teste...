package com.example.features.financial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.domain.model.AutovexIntelligenceEngine
import com.example.domain.model.FinancialExpenseCategory
import com.example.domain.model.RealCostAnalysisReport
import com.example.domain.model.RealCostPeriodFilter
import com.example.domain.model.ReimbursableTollsSummary
import com.example.domain.model.TollAnalyticsEngine
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleRealCostReport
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
import kotlinx.coroutines.launch

enum class FinancialFilterMode(val label: String) {
    ALL("Todas"),
    PAID("Pagas"),
    PENDING("Pendentes")
}

data class FinancialUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    val report: VehicleRealCostReport = VehicleRealCostReport(),
    val realCostAnalysis: RealCostAnalysisReport = RealCostAnalysisReport(),
    val periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val customStartMs: Long = System.currentTimeMillis() - 29L * 24L * 60L * 60L * 1000L,
    val customEndMs: Long = System.currentTimeMillis(),
    val manualExpenses: List<FinancialEntryEntity> = emptyList(),
    val linkedMaintenanceExpensesCount: Int = 0,
    val filterMode: FinancialFilterMode = FinancialFilterMode.ALL,
    val categoryFilter: String = "TODAS",
    val isSubmitting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val reimbursableTolls: ReimbursableTollsSummary = ReimbursableTollsSummary()
)

class FinancialViewModel(
    private val vehicleRepository: VehicleRepository,
    private val fuelRepository: FuelRepository,
    private val maintenanceRepository: MaintenanceRepository,
    private val financialRepository: FinancialRepository,
    private val onFinancialUpdated: () -> Unit = {},
    private val tollRepository: TollRepository? = null
) : ViewModel() {

    private val initialNow = System.currentTimeMillis()
    private val _filterMode = MutableStateFlow(FinancialFilterMode.ALL)
    private val _categoryFilter = MutableStateFlow("TODAS")
    private val _periodFilter = MutableStateFlow(RealCostPeriodFilter.ALL)
    private val _customRange = MutableStateFlow((initialNow - 29L * 24L * 60L * 60L * 1000L) to initialNow)
    private val _isSubmitting = MutableStateFlow(false)
    private val _messages = MutableStateFlow<Pair<String?, String?>>(null to null)

    private val coreDataFlow = combine(
        vehicleRepository.getVehicleFlow(),
        fuelRepository.getAllEntries(),
        maintenanceRepository.getAllHistory(),
        financialRepository.getAllEntries(),
        tollRepository?.getAllEntries() ?: flowOf(emptyList())
    ) { vehicle, fuel, maintenance, financial, tolls ->
        CoreFinancialData(vehicle, fuel, maintenance, financial, tolls)
    }

    private val periodParamsFlow = combine(_periodFilter, _customRange) { period, custom ->
        period to custom
    }

    private val filterParamsFlow = combine(_filterMode, _categoryFilter, periodParamsFlow) { mode, cat, periodPair ->
        FilterParams(mode, cat, periodPair.first, periodPair.second.first, periodPair.second.second)
    }

    val uiState: StateFlow<FinancialUiState> = combine(
        coreDataFlow,
        filterParamsFlow,
        _isSubmitting,
        _messages
    ) { core, filters, submitting, msgs ->
        val report = AutovexIntelligenceEngine.calculateRealVehicleCost(
            vehicle = core.vehicle,
            fuelEntries = core.fuelEntries,
            maintenanceEntries = core.maintenanceEntries,
            financialEntries = core.financialEntries
        )

        val realCostAnalysis = AutovexIntelligenceEngine.evaluateRealVehicleCostAnalysis(
            fuelEntries = core.fuelEntries,
            maintenanceEntries = core.maintenanceEntries,
            financialEntries = core.financialEntries,
            periodFilter = filters.periodFilter,
            customStartMs = filters.customStartMs,
            customEndMs = filters.customEndMs
        )

        val pureManual = core.financialEntries.filter { entry ->
            entry.linkedMaintenanceId == null &&
                !entry.category.equals("TOLL", ignoreCase = true) &&
                !entry.category.equals("PEDAGIO", ignoreCase = true)
        }

        val filteredManual = pureManual.filter { item ->
            val modePass = when (filters.mode) {
                FinancialFilterMode.ALL -> true
                FinancialFilterMode.PAID -> item.isPaid
                FinancialFilterMode.PENDING -> !item.isPaid
            }
            val catPass = filters.categoryFilter == "TODAS" ||
                FinancialExpenseCategory.fromId(item.category).id == filters.categoryFilter
            modePass && catPass
        }.sortedByDescending { it.timestamp }

        val reimbursableTolls = TollAnalyticsEngine.buildReimbursableSummary(core.tollEntries)

        FinancialUiState(
            isLoading = false,
            vehicle = core.vehicle,
            report = report,
            realCostAnalysis = realCostAnalysis,
            periodFilter = filters.periodFilter,
            customStartMs = filters.customStartMs,
            customEndMs = filters.customEndMs,
            manualExpenses = filteredManual,
            linkedMaintenanceExpensesCount = core.financialEntries.count { it.linkedMaintenanceId != null },
            filterMode = filters.mode,
            categoryFilter = filters.categoryFilter,
            isSubmitting = submitting,
            statusMessage = msgs.first,
            errorMessage = msgs.second,
            reimbursableTolls = reimbursableTolls
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FinancialUiState(isLoading = true)
    )

    fun setFilterMode(mode: FinancialFilterMode) {
        _filterMode.value = mode
    }

    fun setCategoryFilter(category: String) {
        _categoryFilter.value = category
    }

    fun setPeriodFilter(period: RealCostPeriodFilter) {
        _periodFilter.value = period
    }

    fun setCustomDateRange(startMs: Long, endMs: Long) {
        _customRange.value = minOf(startMs, endMs) to maxOf(startMs, endMs)
        _periodFilter.value = RealCostPeriodFilter.CUSTOM
    }

    fun saveManualExpense(
        editingEntry: FinancialEntryEntity?,
        category: FinancialExpenseCategory,
        description: String,
        amountRaw: String,
        timestampMs: Long,
        isPaid: Boolean,
        dueDateMs: Long?,
        notes: String
    ) {
        if (_isSubmitting.value) return
        val amount = amountRaw.trim().replace(",", ".").toDoubleOrNull()
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            _messages.value = null to "Informe um valor válido maior que zero."
            return
        }
        if (description.trim().isEmpty()) {
            _messages.value = null to "Informe a descrição da despesa."
            return
        }

        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                if (editingEntry == null) {
                    financialRepository.addManualExpense(
                        category = category.id,
                        description = description,
                        amount = amount,
                        timestamp = timestampMs,
                        isPaid = isPaid,
                        dueDate = if (isPaid) null else dueDateMs,
                        notes = notes
                    )
                    _messages.value = "Despesa '${description.trim()}' registrada com sucesso!" to null
                } else {
                    financialRepository.updateManualExpense(
                        editingEntry.copy(
                            category = category.id,
                            description = description,
                            amount = amount,
                            timestamp = timestampMs,
                            isPaid = isPaid,
                            dueDate = if (isPaid) null else dueDateMs,
                            notes = notes
                        )
                    )
                    _messages.value = "Despesa atualizada com sucesso!" to null
                }
                onFinancialUpdated()
            } catch (e: Exception) {
                _messages.value = null to (e.message ?: "Erro ao salvar despesa.")
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteManualExpense(id: Long) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                financialRepository.deleteManualExpense(id)
                _messages.value = "Despesa removida do histórico." to null
                onFinancialUpdated()
            } catch (e: Exception) {
                _messages.value = null to (e.message ?: "Erro ao excluir despesa.")
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun togglePaidStatus(entry: FinancialEntryEntity) {
        if (_isSubmitting.value || entry.linkedMaintenanceId != null) return
        _isSubmitting.value = true
        viewModelScope.launch {
            try {
                financialRepository.updateManualExpense(entry.copy(isPaid = !entry.isPaid))
                _messages.value = (if (!entry.isPaid) "Despesa marcada como paga." else "Despesa marcada como pendente.") to null
                onFinancialUpdated()
            } catch (e: Exception) {
                _messages.value = null to (e.message ?: "Erro ao atualizar status.")
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun toggleTollReimbursed(entry: TollEntryEntity) {
        val repo = tollRepository ?: return
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        viewModelScope.launch {
            val res = repo.toggleReimbursedStatus(entry)
            _messages.value = res.fold(
                onSuccess = {
                    val label = if (!entry.isReimbursed) "Pedágio marcado como reembolsado." else "Pedágio marcado como a reembolsar."
                    label to null
                },
                onFailure = { null to (it.message ?: "Erro ao atualizar reembolso do pedágio.") }
            )
            _isSubmitting.value = false
        }
    }

    fun clearMessages() {
        _messages.value = null to null
    }

    private data class CoreFinancialData(
        val vehicle: Vehicle?,
        val fuelEntries: List<com.example.database.entity.FuelEntryEntity>,
        val maintenanceEntries: List<com.example.database.entity.MaintenanceEntryEntity>,
        val financialEntries: List<FinancialEntryEntity>,
        val tollEntries: List<TollEntryEntity> = emptyList()
    )

    private data class FilterParams(
        val mode: FinancialFilterMode,
        val categoryFilter: String,
        val periodFilter: RealCostPeriodFilter,
        val customStartMs: Long,
        val customEndMs: Long
    )

    class Factory(
        private val vehicleRepository: VehicleRepository,
        private val fuelRepository: FuelRepository,
        private val maintenanceRepository: MaintenanceRepository,
        private val financialRepository: FinancialRepository,
        private val onFinancialUpdated: () -> Unit = {},
        private val tollRepository: TollRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FinancialViewModel(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                financialRepository = financialRepository,
                onFinancialUpdated = onFinancialUpdated,
                tollRepository = tollRepository
            ) as T
        }
    }
}
