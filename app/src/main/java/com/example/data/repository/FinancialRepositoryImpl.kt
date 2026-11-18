package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import com.example.database.entity.FinancialEntryEntity
import com.example.domain.repository.FinancialRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FinancialRepositoryImpl(
    private val database: AutovexDatabase
) : FinancialRepository {

    private val financialDao = database.financialDao()
    private val writeMutex = Mutex()

    override fun getAllEntries(): Flow<List<FinancialEntryEntity>> = financialDao.getAll()

    override fun getManualEntries(): Flow<List<FinancialEntryEntity>> = financialDao.getManualEntries()

    override suspend fun addManualExpense(
        category: String,
        description: String,
        amount: Double,
        timestamp: Long,
        isPaid: Boolean,
        dueDate: Long?,
        notes: String
    ): Long = writeMutex.withLock {
        val cleanCategory = category.trim().uppercase()
        require(cleanCategory.isNotEmpty() && cleanCategory != "TOLL" && cleanCategory != "PEDAGIO") {
            "Categoria de despesa inválida."
        }
        val cleanDesc = description.trim()
        require(cleanDesc.isNotEmpty()) { "Informe uma descrição para a despesa." }
        require(amount.isFinite() && amount > 0.0) { "O valor da despesa deve ser maior que zero." }

        database.withTransaction {
            financialDao.insert(
                FinancialEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    timestamp = timestamp,
                    category = cleanCategory,
                    description = cleanDesc,
                    amount = amount,
                    isPaid = isPaid,
                    dueDate = dueDate,
                    notes = notes.trim(),
                    linkedMaintenanceId = null
                )
            )
        }
    }

    override suspend fun updateManualExpense(entry: FinancialEntryEntity) = writeMutex.withLock {
        val cleanCategory = entry.category.trim().uppercase()
        require(cleanCategory.isNotEmpty() && cleanCategory != "TOLL" && cleanCategory != "PEDAGIO") {
            "Categoria de despesa inválida."
        }
        val cleanDesc = entry.description.trim()
        require(cleanDesc.isNotEmpty()) { "Informe uma descrição para a despesa." }
        require(entry.amount.isFinite() && entry.amount > 0.0) { "O valor da despesa deve ser maior que zero." }

        database.withTransaction {
            val current = financialDao.getById(entry.id)
                ?: throw IllegalArgumentException("Despesa não encontrada.")
            if (current.linkedMaintenanceId != null) {
                throw IllegalStateException("Despesas vinculadas à manutenção devem ser editadas no módulo de Manutenção.")
            }
            financialDao.update(
                entry.copy(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = cleanCategory,
                    description = cleanDesc,
                    notes = entry.notes.trim(),
                    linkedMaintenanceId = null
                )
            )
        }
    }

    override suspend fun deleteManualExpense(id: Long) = writeMutex.withLock {
        database.withTransaction {
            val current = financialDao.getById(id) ?: return@withTransaction
            if (current.linkedMaintenanceId != null) {
                throw IllegalStateException("Despesas vinculadas à manutenção devem ser excluídas no módulo de Manutenção.")
            }
            financialDao.deleteById(id)
        }
    }
}
