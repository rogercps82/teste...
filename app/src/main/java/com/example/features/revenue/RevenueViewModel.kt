package com.example.features.revenue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.util.Formatters
import com.example.database.entity.RevenueEntryEntity
import com.example.domain.model.BatchReimbursementPolicy
import com.example.domain.repository.RevenueRepository
import com.example.domain.repository.TripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class RevenueUiState(
    val revenues: List<RevenueEntryEntity> = emptyList(),
    val totalReceived: Double = 0.0,
    val totalReceivable: Double = 0.0,
    val kmReimbursementTotal: Double = 0.0,
    val tollReimbursementTotal: Double = 0.0,
    val manualRevenueTotal: Double = 0.0,
    val pendingCount: Int = 0,
    val requestedCount: Int = 0,
    val requestedAmount: Double = 0.0,
    val receivedCount: Int = 0,
    val recoveryPercentage: Double = 0.0,
    val filterCategory: String = "ALL", // "ALL", "KM_REIMBURSEMENT", "TOLL_REIMBURSEMENT", "MANUAL_REVENUE"
    val filterStatus: String = "ALL", // "ALL", "PENDENTE", "SOLICITADO", "PARCIALMENTE_RECEBIDA", "RECEBIDA", "CANCELADA"
    val eligibleBatchReimbursementIds: Set<Long> = emptySet(),
    val selectedReimbursementIds: Set<Long> = emptySet(),
    val selectedReimbursementsTotalAmount: Double = 0.0,
    val isProcessingBatchPayment: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class RevenueViewModel(
    private val revenueRepository: RevenueRepository,
    private val tripRepository: TripRepository? = null
) : ViewModel() {

    private val _revenuesFlow = revenueRepository.getAllRevenues()
    private val _tripsFlow = tripRepository?.getAllTrips() ?: flowOf(emptyList())
    private val _filterState = MutableStateFlow(Pair("ALL", "ALL")) // category, status
    private val _selectedReimbursementIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _isProcessingBatchPayment = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _successMessage = MutableStateFlow<String?>(null)
    private val batchPaymentLock = AtomicBoolean(false)

    val uiState: StateFlow<RevenueUiState> = combine(
        _revenuesFlow,
        _tripsFlow,
        _filterState,
        combine(
            _selectedReimbursementIds,
            _isProcessingBatchPayment,
            _errorMessage,
            _successMessage
        ) { sel, proc, err, succ ->
            listOf(sel, proc, err, succ)
        }
    ) { revenues, trips, filters, batchCtrl ->
        val catFilter = filters.first
        val statusFilter = filters.second
        @Suppress("UNCHECKED_CAST")
        val rawSelectedIds = batchCtrl[0] as Set<Long>
        val isProcessingBatch = batchCtrl[1] as Boolean
        val errMsg = batchCtrl[2] as String?
        val succMsg = batchCtrl[3] as String?

        val filtered = revenues.filter { rev ->
            val matchCat = catFilter == "ALL" || rev.category == catFilter
            val matchStatus = statusFilter == "ALL" || rev.status == statusFilter
            matchCat && matchStatus
        }

        val tripsById = trips.associateBy { it.id }
        val eligibleBatchIds = filtered
            .filter { rev ->
                BatchReimbursementPolicy.isEligibleForBatchReceipt(
                    revenue = rev,
                    linkedTrip = rev.tripId?.let { tripsById[it] },
                    requireReimbursementCategory = true
                )
            }
            .map { it.id }
            .toSet()
        val effectiveSelectedIds = rawSelectedIds.intersect(eligibleBatchIds)
        val selectedBatchTotal = BatchReimbursementPolicy.sumSelectedPendingAmount(
            revenues = filtered,
            selectedIds = effectiveSelectedIds,
            tripsById = tripsById,
            requireReimbursementCategory = true
        )

        val activeRevenues = revenues.filter { it.status != "CANCELADA" }
        val totalReceived = revenues.sumOf { it.receivedAmount.coerceAtLeast(0.0) }
        val totalExpected = activeRevenues.sumOf { it.totalAmount.coerceAtLeast(0.0) }
        val receivable = activeRevenues.sumOf { (it.totalAmount - it.receivedAmount).coerceAtLeast(0.0) }

        val kmTotal = activeRevenues.filter { it.category == "KM_REIMBURSEMENT" }.sumOf { it.totalAmount.coerceAtLeast(0.0) }
        val tollTotal = activeRevenues.filter { it.category == "TOLL_REIMBURSEMENT" }.sumOf { it.totalAmount.coerceAtLeast(0.0) }
        val manualTotal = activeRevenues.filter { it.category == "MANUAL_REVENUE" }.sumOf { it.totalAmount.coerceAtLeast(0.0) }

        val pendingCount = activeRevenues.count { it.status == "PENDENTE" || it.status == "PARCIALMENTE_RECEBIDA" }
        val requestedRevenues = activeRevenues.filter { it.status == "SOLICITADO" }
        val requestedCount = requestedRevenues.size
        val requestedAmount = requestedRevenues.sumOf {
            (it.requestedAmount ?: (it.totalAmount - it.receivedAmount)).coerceAtLeast(0.0)
        }
        val receivedCount = revenues.count { it.status == "RECEBIDA" }

        val recoveryPct = if (totalExpected > 0.0) {
            ((totalReceived / totalExpected) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0

        RevenueUiState(
            revenues = filtered,
            totalReceived = totalReceived,
            totalReceivable = receivable,
            kmReimbursementTotal = kmTotal,
            tollReimbursementTotal = tollTotal,
            manualRevenueTotal = manualTotal,
            pendingCount = pendingCount,
            requestedCount = requestedCount,
            requestedAmount = requestedAmount,
            receivedCount = receivedCount,
            recoveryPercentage = recoveryPct,
            filterCategory = catFilter,
            filterStatus = statusFilter,
            eligibleBatchReimbursementIds = eligibleBatchIds,
            selectedReimbursementIds = effectiveSelectedIds,
            selectedReimbursementsTotalAmount = selectedBatchTotal,
            isProcessingBatchPayment = isProcessingBatch,
            isLoading = false,
            errorMessage = errMsg,
            successMessage = succMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RevenueUiState(isLoading = true)
    )

    fun setCategoryFilter(category: String) {
        val current = _filterState.value
        _filterState.value = current.copy(first = category)
    }

    fun setStatusFilter(status: String) {
        val current = _filterState.value
        _filterState.value = current.copy(second = status)
    }

    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun toggleReimbursementSelection(revenueId: Long) {
        if (_isProcessingBatchPayment.value) return
        val eligible = uiState.value.eligibleBatchReimbursementIds
        if (revenueId !in eligible) return
        val current = _selectedReimbursementIds.value.intersect(eligible)
        _selectedReimbursementIds.value = if (revenueId in current) {
            current - revenueId
        } else {
            current + revenueId
        }
    }

    fun toggleSelectAllEligibleReimbursements() {
        if (_isProcessingBatchPayment.value) return
        val eligible = uiState.value.eligibleBatchReimbursementIds
        if (eligible.isEmpty()) {
            _selectedReimbursementIds.value = emptySet()
            return
        }
        val current = _selectedReimbursementIds.value.intersect(eligible)
        _selectedReimbursementIds.value = if (current.size == eligible.size) {
            emptySet()
        } else {
            eligible
        }
    }

    fun clearReimbursementSelection() {
        if (_isProcessingBatchPayment.value) return
        _selectedReimbursementIds.value = emptySet()
    }

    fun confirmBatchReimbursementPayment(notes: String = "Recebimento em lote") {
        if (!batchPaymentLock.compareAndSet(false, true)) return

        val targetIds = uiState.value.selectedReimbursementIds.toList()
        if (targetIds.isEmpty()) {
            batchPaymentLock.set(false)
            return
        }

        _isProcessingBatchPayment.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            try {
                revenueRepository.recordBatchPayments(
                    revenueIds = targetIds,
                    paymentDate = System.currentTimeMillis(),
                    notes = notes
                ).onSuccess { result ->
                    _selectedReimbursementIds.value = emptySet()
                    val countLabel = if (result.processedCount == 1) "1 reembolso" else "${result.processedCount} reembolsos"
                    _successMessage.value = "Recebimento em lote registrado: $countLabel (${Formatters.formatCurrency(result.totalPaidAmount)})."
                }.onFailure { err ->
                    _errorMessage.value = err.message ?: "Erro ao registrar recebimento em lote."
                }
            } finally {
                _isProcessingBatchPayment.value = false
                batchPaymentLock.set(false)
            }
        }
    }

    fun saveManualRevenue(
        id: Long?,
        category: String,
        description: String,
        totalAmount: Double,
        referenceDate: Long,
        payer: String,
        notes: String
    ) {
        viewModelScope.launch {
            revenueRepository.saveManualRevenue(
                id = id,
                category = category,
                description = description,
                totalAmount = totalAmount,
                referenceDate = referenceDate,
                payer = payer,
                notes = notes
            )
        }
    }

    fun recordPayment(revenueId: Long, amount: Double, paymentDate: Long, notes: String) {
        viewModelScope.launch {
            revenueRepository.recordPayment(revenueId, amount, paymentDate, notes)
                .onSuccess {
                    _selectedReimbursementIds.value = _selectedReimbursementIds.value - revenueId
                    _successMessage.value = "Recebimento registrado."
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Erro ao registrar recebimento."
                }
        }
    }

    fun deleteRevenue(id: Long) {
        viewModelScope.launch {
            revenueRepository.deleteRevenue(id)
                .onSuccess {
                    _selectedReimbursementIds.value = _selectedReimbursementIds.value - id
                }
        }
    }

    class Factory(
        private val revenueRepository: RevenueRepository,
        private val tripRepository: TripRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(RevenueViewModel::class.java)) {
                return RevenueViewModel(revenueRepository, tripRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
