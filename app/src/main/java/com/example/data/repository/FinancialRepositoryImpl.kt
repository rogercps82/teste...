package com.example.data.repository

import androidx.room.withTransaction
import com.example.adx.AdxCanonicalJson
import com.example.adx.AdxOutboxRecorder
import com.example.adx.AdxProtocol
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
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
            val now = System.currentTimeMillis()
            val newEntry = FinancialEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = timestamp,
                category = cleanCategory,
                description = cleanDesc,
                amount = amount,
                isPaid = isPaid,
                dueDate = dueDate,
                notes = notes.trim(),
                linkedMaintenanceId = null,
                syncUuid = SyncUuidGenerator.newUuid(),
                expenseScope = ExpenseScope.PERSONAL,
                updatedAt = now,
                deletedAt = null
            )
            val insertedId = financialDao.insert(newEntry)
            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_FINANCIAL_CREATE",
                entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                entitySyncUuid = newEntry.syncUuid,
                operation = AdxProtocol.OP_CREATE,
                payloadJson = financialPayload(newEntry),
                timestampMillis = now
            )
            insertedId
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
            val now = System.currentTimeMillis()
            val updated = entry.copy(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                category = cleanCategory,
                description = cleanDesc,
                notes = entry.notes.trim(),
                linkedMaintenanceId = null,
                syncUuid = current.syncUuid.takeIf { it.isNotBlank() }
                    ?: SyncUuidGenerator.ensureUuid(entry.syncUuid, "financial_entries", current.id),
                expenseScope = ExpenseScope.normalize(entry.expenseScope),
                updatedAt = now,
                deletedAt = current.deletedAt
            )
            financialDao.update(updated)
            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_FINANCIAL_UPDATE",
                entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                entitySyncUuid = updated.syncUuid,
                operation = AdxProtocol.OP_UPDATE,
                payloadJson = financialPayload(updated),
                timestampMillis = now
            )
            Unit
        }
    }

    override suspend fun deleteManualExpense(id: Long) = writeMutex.withLock {
        database.withTransaction {
            val current = financialDao.getById(id) ?: return@withTransaction
            if (current.linkedMaintenanceId != null) {
                throw IllegalStateException("Despesas vinculadas à manutenção devem ser excluídas no módulo de Manutenção.")
            }
            financialDao.deleteById(id)
            if (current.syncUuid.isNotBlank()) {
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_FINANCIAL_DELETE",
                    entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                    entitySyncUuid = current.syncUuid,
                    operation = AdxProtocol.OP_DELETE
                )
            }
        }
    }

    private fun financialPayload(entry: FinancialEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", entry.syncUuid)
        put("timestamp", entry.timestamp)
        put("category", entry.category)
        put("description", entry.description)
        putCents("amountCents", entry.amount)
        put("isPaid", entry.isPaid)
        put("expenseScope", entry.expenseScope)
        put("isMaintenanceMirror", entry.linkedMaintenanceId != null)
        put("updatedAt", entry.updatedAt)
    }
}
