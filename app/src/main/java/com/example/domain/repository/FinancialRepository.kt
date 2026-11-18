package com.example.domain.repository

import com.example.database.entity.FinancialEntryEntity
import kotlinx.coroutines.flow.Flow

interface FinancialRepository {
    fun getAllEntries(): Flow<List<FinancialEntryEntity>>
    fun getManualEntries(): Flow<List<FinancialEntryEntity>>
    suspend fun addManualExpense(
        category: String,
        description: String,
        amount: Double,
        timestamp: Long,
        isPaid: Boolean,
        dueDate: Long?,
        notes: String
    ): Long
    suspend fun updateManualExpense(entry: FinancialEntryEntity)
    suspend fun deleteManualExpense(id: Long)
}
