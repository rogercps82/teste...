package com.example.features.revenue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.domain.repository.RevenueRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class RevenueViewModel(
    private val revenueRepository: RevenueRepository
) : ViewModel() {

    private val _revenuesFlow = revenueRepository.getAllRevenues()
    private val _filterState = kotlinx.coroutines.flow.MutableStateFlow(Pair("ALL", "ALL")) // category, status

    val uiState: StateFlow<RevenueUiState> = combine(
        _revenuesFlow,
        _filterState
    ) { revenues, filters ->
        val catFilter = filters.first
        val statusFilter = filters.second

        val filtered = revenues.filter { rev ->
            val matchCat = catFilter == "ALL" || rev.category == catFilter
            val matchStatus = statusFilter == "ALL" || rev.status == statusFilter
            matchCat && matchStatus
        }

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
            isLoading = false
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
        }
    }

    fun deleteRevenue(id: Long) {
        viewModelScope.launch {
            revenueRepository.deleteRevenue(id)
        }
    }

    class Factory(
        private val revenueRepository: RevenueRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(RevenueViewModel::class.java)) {
                return RevenueViewModel(revenueRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
