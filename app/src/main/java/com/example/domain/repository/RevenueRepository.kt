package com.example.domain.repository

import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.domain.model.BatchPaymentResult
import kotlinx.coroutines.flow.Flow

interface RevenueRepository {
    fun getAllRevenues(): Flow<List<RevenueEntryEntity>>
    suspend fun getAllRevenuesSync(): List<RevenueEntryEntity>
    suspend fun getRevenueById(id: Long): RevenueEntryEntity?
    suspend fun saveManualRevenue(
        id: Long?,
        category: String,
        description: String,
        totalAmount: Double,
        referenceDate: Long,
        payer: String,
        notes: String
    ): Result<Long>

    suspend fun recordPayment(
        revenueId: Long,
        amount: Double,
        paymentDate: Long,
        notes: String
    ): Result<Unit>

    suspend fun recordBatchPayments(
        revenueIds: List<Long>,
        paymentDate: Long,
        notes: String = "Recebimento em lote"
    ): Result<BatchPaymentResult>

    suspend fun requestReimbursement(
        revenueId: Long,
        requestedAmount: Double,
        requestBatchCode: String,
        requestedAt: Long
    ): Result<Unit>

    suspend fun cancelRevenue(
        revenueId: Long,
        reason: String
    ): Result<Unit>

    suspend fun deleteRevenue(id: Long): Result<Unit>
    suspend fun deleteRevenuesForTrip(tripId: Long): Result<Unit>
    suspend fun deletePayment(paymentId: Long): Result<Unit>
    fun getPaymentsForRevenue(revenueId: Long): Flow<List<RevenuePaymentEntity>>
    fun getAllPayments(): Flow<List<RevenuePaymentEntity>>
    suspend fun getAllPaymentsSync(): List<RevenuePaymentEntity>
    suspend fun syncTripReimbursements(tripId: Long): Result<Unit>
}
