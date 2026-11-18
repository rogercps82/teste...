package com.example.domain.repository

import android.net.Uri
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.domain.model.TollBatchReimburseResult
import com.example.domain.model.TollImportDocumentDraft
import kotlinx.coroutines.flow.Flow

interface TollRepository {
    fun getAllBatches(): Flow<List<TollImportBatchEntity>>
    fun getAllEntries(): Flow<List<TollEntryEntity>>
    fun getEntriesForBatch(batchId: Long): Flow<List<TollEntryEntity>>
    fun getAllReimbursementHistory(): Flow<List<TollReimbursementHistoryEntity>>

    suspend fun getAllBatchesSync(): List<TollImportBatchEntity>
    suspend fun getAllEntriesSync(): List<TollEntryEntity>

    suspend fun extractDraftFromUri(
        uri: Uri,
        existingBatches: List<TollImportBatchEntity>,
        existingEntries: List<TollEntryEntity>,
        batchIndexOffset: Int = 0
    ): TollImportDocumentDraft

    suspend fun saveDocumentDraft(draft: TollImportDocumentDraft): Result<Long>
    suspend fun saveManualTollEntry(
        dateText: String,
        timeText: String,
        highway: String,
        plaza: String,
        concessionaire: String,
        amount: Double,
        paymentMethod: String,
        tripId: Long?,
        isReimbursable: Boolean = true
    ): Result<Long>
    suspend fun updateTollEntry(entry: TollEntryEntity): Result<Unit>
    suspend fun toggleReimbursedStatus(entry: TollEntryEntity): Result<Unit>
    suspend fun markBatchPendingReimbursed(batchId: Long): Result<TollBatchReimburseResult>
    suspend fun deleteTollEntry(entryId: Long): Result<Unit>
    suspend fun deleteTollBatch(batchId: Long): Result<Unit>
    fun cleanupTempFiles(drafts: List<TollImportDocumentDraft>)
    fun cleanupOcrTempFiles()
    fun resolveStoredPdfUri(batch: TollImportBatchEntity): Uri?
}
