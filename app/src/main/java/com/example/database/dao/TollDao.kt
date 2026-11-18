package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TollDao {

    @Query("SELECT * FROM toll_import_batches ORDER BY weekEndMs DESC, importedAt DESC")
    fun getAllBatches(): Flow<List<TollImportBatchEntity>>

    @Query("SELECT * FROM toll_entries ORDER BY passageTimestamp DESC, id DESC")
    fun getAllEntries(): Flow<List<TollEntryEntity>>

    @Query("SELECT * FROM toll_entries WHERE batchId = :batchId ORDER BY passageTimestamp DESC, id DESC")
    fun getEntriesForBatch(batchId: Long): Flow<List<TollEntryEntity>>

    @Query("SELECT * FROM toll_reimbursement_history ORDER BY changedAt DESC, id DESC")
    fun getAllReimbursementHistory(): Flow<List<TollReimbursementHistoryEntity>>

    @Query("SELECT * FROM toll_reimbursement_history ORDER BY changedAt DESC, id DESC")
    suspend fun getAllReimbursementHistoryListSync(): List<TollReimbursementHistoryEntity>

    @Query("SELECT * FROM toll_import_batches ORDER BY weekEndMs DESC, importedAt DESC")
    suspend fun getAllBatchesListSync(): List<TollImportBatchEntity>

    @Query("SELECT * FROM toll_entries ORDER BY passageTimestamp DESC, id DESC")
    suspend fun getAllEntriesListSync(): List<TollEntryEntity>

    @Query("SELECT * FROM toll_import_batches WHERE id = :batchId LIMIT 1")
    suspend fun getBatchById(batchId: Long): TollImportBatchEntity?

    @Query("SELECT * FROM toll_entries WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: Long): TollEntryEntity?

    @Query("SELECT COUNT(*) FROM toll_import_batches")
    suspend fun getBatchCountSync(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: TollImportBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatches(batches: List<TollImportBatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<TollEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: TollEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReimbursementHistory(item: TollReimbursementHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReimbursementHistoryList(items: List<TollReimbursementHistoryEntity>)

    @Update
    suspend fun updateBatch(batch: TollImportBatchEntity)

    @Update
    suspend fun updateEntry(entry: TollEntryEntity)

    @Query("SELECT * FROM toll_entries WHERE batchId = :batchId ORDER BY passageTimestamp DESC, id DESC")
    suspend fun getEntriesForBatchSync(batchId: Long): List<TollEntryEntity>

    @Query(
        """
        UPDATE toll_entries
        SET isReimbursed = 1, reimbursedAt = :updatedAt, updatedAt = :updatedAt
        WHERE batchId = :batchId AND isReimbursable = 1 AND isReimbursed = 0
        """
    )
    suspend fun markPendingEntriesReimbursedByBatch(batchId: Long, updatedAt: Long): Int

    @Query("DELETE FROM toll_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("DELETE FROM toll_import_batches WHERE id = :batchId")
    suspend fun deleteBatchById(batchId: Long)

    @Query("DELETE FROM toll_reimbursement_history")
    suspend fun clearAllReimbursementHistory()

    @Query("DELETE FROM toll_entries")
    suspend fun clearAllEntries()

    @Query("DELETE FROM toll_import_batches")
    suspend fun clearAllBatches()

    @Transaction
    suspend fun insertBatchWithEntries(
        batch: TollImportBatchEntity,
        entries: List<TollEntryEntity>
    ): Long {
        val batchId = insertBatch(batch)
        if (entries.isNotEmpty()) {
            insertEntries(
                entries.map {
                    it.copy(
                        batchId = batchId,
                        batchCode = batch.batchCode,
                        sourcePdfName = batch.sourceFileName
                    )
                }
            )
        }
        return batchId
    }
}
