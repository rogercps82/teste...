package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.database.entity.AdxConsumedReceiptEntity
import com.example.database.entity.AdxCursorStateEntity
import com.example.database.entity.AdxOutboxItemEntity
import com.example.database.entity.AdxPackageHistoryEntity
import com.example.database.entity.AdxPairingKeyEntity
import com.example.database.entity.AdxTombstoneEntity
import com.example.database.entity.AdxTxLogEntity
import kotlinx.coroutines.flow.Flow

data class AdxTxLogSummary(
    val totalCount: Int = 0,
    val maxChangeSeq: Long? = null,
    val minChangeSeq: Long? = null,
    val latestTimestampMs: Long? = null,
    val earliestTimestampMs: Long? = null
)

@Dao
interface AdxDao {

    // --- Tx Log ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTxLog(entry: AdxTxLogEntity): Long

    @Query("SELECT * FROM adx_tx_log ORDER BY changeSeq ASC")
    suspend fun getAllTxLogsSync(): List<AdxTxLogEntity>

    @Query("SELECT MAX(changeSeq) FROM adx_tx_log")
    suspend fun getMaxChangeSeqSync(): Long?

    @Query("SELECT MAX(createdAt) FROM adx_tx_log")
    suspend fun getMaxTxTimestampSync(): Long?

    @Query("SELECT MIN(createdAt) FROM adx_tx_log")
    suspend fun getMinTxTimestampSync(): Long?

    @Query("SELECT COUNT(*) FROM adx_tx_log")
    suspend fun getTxLogCountSync(): Int

    @Query("SELECT COUNT(*) FROM adx_tx_log WHERE changeSeq > :afterSeq")
    suspend fun countTxAfterSeqSync(afterSeq: Long): Int

    @Query("SELECT COUNT(*) FROM adx_tx_log WHERE createdAt > :afterTimestamp")
    suspend fun countTxAfterTimestampSync(afterTimestamp: Long): Int

    @Query(
        """
        SELECT
            COUNT(*) AS totalCount,
            MAX(changeSeq) AS maxChangeSeq,
            MIN(changeSeq) AS minChangeSeq,
            MAX(createdAt) AS latestTimestampMs,
            MIN(createdAt) AS earliestTimestampMs
        FROM adx_tx_log
        """
    )
    fun observeTxLogSummary(): Flow<AdxTxLogSummary>

    @Query("DELETE FROM adx_tx_log")
    suspend fun clearAllTxLog()

    // --- Outbox ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOutboxItem(item: AdxOutboxItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOutboxItems(items: List<AdxOutboxItemEntity>)

    @Update
    suspend fun updateOutboxItem(item: AdxOutboxItemEntity)

    @Query("SELECT * FROM adx_outbox_items ORDER BY changeSeq ASC, id ASC")
    suspend fun getAllOutboxItemsSync(): List<AdxOutboxItemEntity>

    @Query("SELECT * FROM adx_outbox_items ORDER BY changeSeq ASC, id ASC")
    fun observeAllOutboxItems(): Flow<List<AdxOutboxItemEntity>>

    @Query("SELECT * FROM adx_outbox_items WHERE ackStatus = :status ORDER BY changeSeq ASC, id ASC")
    suspend fun getOutboxItemsByStatusSync(status: String): List<AdxOutboxItemEntity>

    @Query("SELECT * FROM adx_outbox_items WHERE ackStatus NOT IN ('CONFIRMED', 'DUPLICATE', 'SUPERSEDED') ORDER BY changeSeq ASC, id ASC")
    suspend fun getUnconfirmedOutboxItemsSync(): List<AdxOutboxItemEntity>

    @Query("SELECT * FROM adx_outbox_items WHERE ackStatus IN ('PENDING', 'EXPORTED') ORDER BY changeSeq ASC, id ASC")
    suspend fun getExportableOutboxItemsSync(): List<AdxOutboxItemEntity>

    @Query("SELECT * FROM adx_outbox_items WHERE ackStatus IN ('REJECTED', 'CONFLICT') ORDER BY changeSeq ASC, id ASC")
    fun observeProblematicOutboxItems(): Flow<List<AdxOutboxItemEntity>>

    @Query("SELECT * FROM adx_outbox_items WHERE changeId = :changeId LIMIT 1")
    suspend fun getOutboxItemByChangeId(changeId: String): AdxOutboxItemEntity?

    @Query("SELECT * FROM adx_outbox_items WHERE packageIdLastSent = :packageId ORDER BY changeSeq ASC, id ASC")
    suspend fun getOutboxItemsForPackageSync(packageId: String): List<AdxOutboxItemEntity>

    @Query("SELECT * FROM adx_outbox_items WHERE changeSeq > :afterSeq ORDER BY changeSeq ASC, id ASC")
    suspend fun getOutboxItemsAfterSeqSync(afterSeq: Long): List<AdxOutboxItemEntity>

    @Query("SELECT MAX(recordVersion) FROM adx_outbox_items WHERE entityType = :entityType AND entitySyncUuid = :entitySyncUuid")
    suspend fun getMaxRecordVersionSync(entityType: String, entitySyncUuid: String): Int?

    @Query(
        """
        UPDATE adx_outbox_items
        SET ackStatus = 'EXPORTED', packageIdLastSent = :packageId
        WHERE changeId IN (:changeIds) AND ackStatus IN ('PENDING', 'EXPORTED', 'REJECTED', 'CONFLICT')
        """
    )
    suspend fun markOutboxItemsExported(changeIds: List<String>, packageId: String)

    @Query(
        """
        UPDATE adx_outbox_items
        SET ackStatus = :ackStatus,
            ackCode = :ackCode,
            ackMessage = :ackMessage,
            ackedAt = :ackedAt
        WHERE changeId = :changeId
        """
    )
    suspend fun updateOutboxAckByChangeId(
        changeId: String,
        ackStatus: String,
        ackCode: String?,
        ackMessage: String?,
        ackedAt: Long
    )

    @Query(
        """
        UPDATE adx_outbox_items
        SET ackStatus = 'PENDING',
            ackCode = NULL,
            ackMessage = NULL
        WHERE ackStatus IN ('REJECTED', 'CONFLICT')
        """
    )
    suspend fun requeueRejectedAndConflictItems(): Int

    @Query("SELECT COUNT(*) FROM adx_outbox_items WHERE ackStatus NOT IN ('CONFIRMED', 'DUPLICATE', 'SUPERSEDED')")
    fun observePendingOutboxCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM adx_outbox_items WHERE ackStatus IN ('REJECTED', 'CONFLICT')")
    fun observeProblematicOutboxCount(): Flow<Int>

    @Query("DELETE FROM adx_outbox_items")
    suspend fun clearAllOutboxItems()

    // --- Tombstones ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTombstone(item: AdxTombstoneEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTombstones(items: List<AdxTombstoneEntity>)

    @Query("SELECT * FROM adx_tombstones ORDER BY changeSeq ASC, id ASC")
    suspend fun getAllTombstonesSync(): List<AdxTombstoneEntity>

    @Query("SELECT * FROM adx_tombstones WHERE changeId IN (:changeIds) ORDER BY changeSeq ASC, id ASC")
    suspend fun getTombstonesByChangeIdsSync(changeIds: List<String>): List<AdxTombstoneEntity>

    @Query("DELETE FROM adx_tombstones")
    suspend fun clearAllTombstones()

    // --- Cursor State Singleton ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCursorState(state: AdxCursorStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCursorStateIfAbsent(state: AdxCursorStateEntity)

    @Query("SELECT * FROM adx_cursor_state WHERE id = 1")
    suspend fun getCursorState(): AdxCursorStateEntity?

    @Query("SELECT * FROM adx_cursor_state WHERE id = 1")
    fun observeCursorState(): Flow<AdxCursorStateEntity?>

    // --- Package History ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPackageHistory(pkg: AdxPackageHistoryEntity)

    @Update
    suspend fun updatePackageHistory(pkg: AdxPackageHistoryEntity)

    @Query("SELECT * FROM adx_packages WHERE packageId = :packageId LIMIT 1")
    suspend fun getPackageById(packageId: String): AdxPackageHistoryEntity?

    @Query("SELECT * FROM adx_packages ORDER BY createdAt DESC")
    suspend fun getAllPackagesSync(): List<AdxPackageHistoryEntity>

    @Query("SELECT * FROM adx_packages ORDER BY createdAt DESC")
    fun observeAllPackages(): Flow<List<AdxPackageHistoryEntity>>

    @Query("UPDATE adx_packages SET status = :status, sharedAt = :sharedAt WHERE packageId = :packageId AND status = 'GENERATED'")
    suspend fun markPackageShared(packageId: String, status: String, sharedAt: Long)

    @Query("DELETE FROM adx_packages")
    suspend fun clearAllPackages()

    // --- Consumed Receipts ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertConsumedReceipt(receipt: AdxConsumedReceiptEntity)

    @Query("SELECT * FROM adx_consumed_receipts WHERE receiptId = :receiptId")
    suspend fun getConsumedReceiptById(receiptId: String): AdxConsumedReceiptEntity?

    @Query("SELECT * FROM adx_consumed_receipts ORDER BY consumedAt DESC")
    suspend fun getAllConsumedReceiptsSync(): List<AdxConsumedReceiptEntity>

    @Query("SELECT * FROM adx_consumed_receipts ORDER BY consumedAt DESC")
    fun observeAllConsumedReceipts(): Flow<List<AdxConsumedReceiptEntity>>

    @Query("DELETE FROM adx_consumed_receipts")
    suspend fun clearAllConsumedReceipts()

    // --- Pairing Keys ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPairingKey(key: AdxPairingKeyEntity)

    @Query("SELECT * FROM adx_pairing_keys ORDER BY pairedAt DESC")
    suspend fun getAllPairingKeysSync(): List<AdxPairingKeyEntity>

    @Query("SELECT * FROM adx_pairing_keys ORDER BY pairedAt DESC")
    fun observeAllPairingKeys(): Flow<List<AdxPairingKeyEntity>>

    @Query("SELECT * FROM adx_pairing_keys WHERE revokedAt IS NULL ORDER BY pairedAt DESC")
    suspend fun getActivePairingKeysSync(): List<AdxPairingKeyEntity>

    @Query("SELECT * FROM adx_pairing_keys WHERE role = :role AND revokedAt IS NULL ORDER BY pairedAt DESC LIMIT 1")
    suspend fun getActivePairingKeyByRoleSync(role: String): AdxPairingKeyEntity?

    @Query("SELECT * FROM adx_pairing_keys WHERE role = :role AND revokedAt IS NULL ORDER BY pairedAt DESC LIMIT 1")
    fun observeActivePairingKeyByRole(role: String): Flow<AdxPairingKeyEntity?>

    @Query("SELECT * FROM adx_pairing_keys WHERE fingerprintSha256 = :fingerprint AND revokedAt IS NULL LIMIT 1")
    suspend fun getActivePairingKeyByFingerprintSync(fingerprint: String): AdxPairingKeyEntity?

    @Query("SELECT * FROM adx_pairing_keys WHERE keyId = :keyId")
    suspend fun getPairingKeyById(keyId: String): AdxPairingKeyEntity?

    @Query("UPDATE adx_pairing_keys SET revokedAt = :revokedAt WHERE keyId = :keyId AND revokedAt IS NULL")
    suspend fun revokePairingKey(keyId: String, revokedAt: Long)

    @Query("DELETE FROM adx_pairing_keys")
    suspend fun clearAllPairingKeys()

    /**
     * Limpa exclusivamente o estado transitório de sincronização ao restaurar backup portátil,
     * preservando chaves de pareamento [adx_pairing_keys] e rotacionando a época de sincronização.
     */
    @Transaction
    suspend fun resetTransientSyncStateForRestore(
        deviceInstanceUuidFallback: String,
        newSyncEpochUuid: String
    ) {
        val current = getCursorState()
        val preservedDeviceUuid = current?.deviceInstanceUuid
            ?.takeIf { it.isNotBlank() }
            ?: deviceInstanceUuidFallback

        clearAllConsumedReceipts()
        clearAllPackages()
        clearAllTombstones()
        clearAllOutboxItems()
        clearAllTxLog()

        upsertCursorState(
            AdxCursorStateEntity(
                id = 1,
                deviceInstanceUuid = preservedDeviceUuid,
                syncEpochUuid = newSyncEpochUuid,
                lastConfirmedChangeSeq = 0L,
                lastExportedChangeSeq = 0L,
                lastFullExportAt = null,
                lastIncrementalExportAt = null,
                lastReceiptAt = null
            )
        )
    }
}
