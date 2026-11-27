package com.example.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Registro estrutural de transações locais rastreadas pelo protocolo ADX 1.0 (Room v12+).
 * Cada transação gera um `changeSeq` estritamente monotônico.
 */
@Entity(
    tableName = "adx_tx_log",
    indices = [
        Index(value = ["txStatus"]),
        Index(value = ["createdAt"])
    ]
)
data class AdxTxLogEntity(
    @PrimaryKey(autoGenerate = true) val changeSeq: Long = 0L,
    val txOrigin: String,
    val createdAt: Long,
    val txStatus: String
)

/**
 * Fila transacional de saída (Outbox) do protocolo ADX 1.0 associada ao log de transações.
 * Persiste `changeId` (UUID v4 único), `changeSeq` monotônico, `recordVersion`, digest SHA-256
 * e estado individual de confirmação (`PENDING`, `EXPORTED`, `CONFIRMED`, `DUPLICATE`,
 * `SUPERSEDED`, `REJECTED`, `CONFLICT`).
 */
@Entity(
    tableName = "adx_outbox_items",
    foreignKeys = [
        ForeignKey(
            entity = AdxTxLogEntity::class,
            parentColumns = ["changeSeq"],
            childColumns = ["changeSeq"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["changeId"], unique = true),
        Index(value = ["changeSeq"]),
        Index(value = ["entityType", "entitySyncUuid"]),
        Index(value = ["ackStatus"]),
        Index(value = ["packageIdLastSent"])
    ]
)
data class AdxOutboxItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val changeId: String,
    val changeSeq: Long,
    val entityType: String,
    val entitySyncUuid: String,
    val operation: String,
    @ColumnInfo(defaultValue = "1") val recordVersion: Int = 1,
    val itemDigestSha256: String,
    val payloadCanonicalJson: String? = null,
    @ColumnInfo(defaultValue = "0") val changedAt: Long = 0L,
    @ColumnInfo(defaultValue = "'PENDING'") val ackStatus: String = "PENDING",
    val ackCode: String? = null,
    val ackMessage: String? = null,
    val ackedAt: Long? = null,
    val packageIdLastSent: String? = null
)

/**
 * Registro permanente de tombstones de exclusão e cascata referencial no protocolo ADX 1.0.
 */
@Entity(
    tableName = "adx_tombstones",
    foreignKeys = [
        ForeignKey(
            entity = AdxTxLogEntity::class,
            parentColumns = ["changeSeq"],
            childColumns = ["changeSeq"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["changeSeq", "entityType", "entitySyncUuid"], unique = true),
        Index(value = ["entityType", "entitySyncUuid"]),
        Index(value = ["changeId"])
    ]
)
data class AdxTombstoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val changeId: String,
    val changeSeq: Long,
    val entityType: String,
    val entitySyncUuid: String,
    val parentEntityType: String? = null,
    val parentSyncUuid: String? = null,
    @ColumnInfo(defaultValue = "0") val cascadeDepth: Int = 0,
    val deletedAt: Long,
    val itemDigestSha256: String
)

/**
 * Singleton de estado de cursor e época de sincronização do dispositivo local (id = 1).
 * Nunca reutiliza `KEY_LAST_BACKUP_TIMESTAMP` do backup portátil.
 */
@Entity(tableName = "adx_cursor_state")
data class AdxCursorStateEntity(
    @PrimaryKey val id: Int = 1,
    val deviceInstanceUuid: String,
    val syncEpochUuid: String,
    @ColumnInfo(defaultValue = "0") val lastConfirmedChangeSeq: Long = 0L,
    @ColumnInfo(defaultValue = "0") val lastExportedChangeSeq: Long = 0L,
    val lastFullExportAt: Long? = null,
    val lastIncrementalExportAt: Long? = null,
    val lastReceiptAt: Long? = null
)

/**
 * Histórico persistente de pacotes `.adx` gerados pelo transmissor AUTOVEX.
 * Usado para rastreamento de estado (`GENERATED`, `SHARED`, `RECEIPT_RECEIVED`, `CONFIRMED`,
 * `PARTIAL_ACK`, `REJECTED`), compartilhamento e validação estrita de `packageId`,
 * `traceId` e `rootDigest` na chegada de `.adxreceipt.json`.
 */
@Entity(
    tableName = "adx_packages",
    indices = [
        Index(value = ["traceId"], unique = true),
        Index(value = ["createdAt"]),
        Index(value = ["status"])
    ]
)
data class AdxPackageHistoryEntity(
    @PrimaryKey val packageId: String,
    val traceId: String,
    val syncType: String,
    val protocolVersion: String,
    val profile: String,
    val syncEpochUuid: String,
    val rootDigest: String,
    val zipFileSha256: String,
    val fileName: String,
    val filePath: String,
    val cursorStart: Long,
    val cursorEnd: Long,
    val itemCount: Int,
    val tombstoneCount: Int,
    val status: String,
    val createdAt: Long,
    val sharedAt: Long? = null,
    val validatedAt: Long? = null,
    val diagnosticMessage: String? = null
)

/**
 * Registro de recibos `.adxreceipt.json` já consumidos para garantir idempotência,
 * histórico operacional e proteção contra replay.
 */
@Entity(
    tableName = "adx_consumed_receipts",
    indices = [
        Index(value = ["packageId"]),
        Index(value = ["consumedAt"])
    ]
)
data class AdxConsumedReceiptEntity(
    @PrimaryKey val receiptId: String,
    val packageId: String,
    @ColumnInfo(defaultValue = "''") val traceId: String = "",
    val peerDeviceUuid: String,
    val peerKeyFingerprint: String,
    val receiptRootSha256: String,
    @ColumnInfo(defaultValue = "'CONFIRMED'") val overallStatus: String = "CONFIRMED",
    @ColumnInfo(defaultValue = "0") val confirmedCursor: Long = 0L,
    @ColumnInfo(defaultValue = "0") val acceptedCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val duplicateCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val supersededCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val rejectedCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val conflictCount: Int = 0,
    @ColumnInfo(defaultValue = "''") val diagnosticSummary: String = "",
    val consumedAt: Long
)

/**
 * Chaves públicas e referências de pareamento ECDSA P-256 do protocolo ADX 1.0.
 */
@Entity(
    tableName = "adx_pairing_keys",
    indices = [
        Index(value = ["fingerprintSha256"], unique = true)
    ]
)
data class AdxPairingKeyEntity(
    @PrimaryKey val keyId: String,
    val role: String,
    @ColumnInfo(defaultValue = "''") val peerAppName: String = "",
    val algorithm: String,
    val publicKeySpkiBase64: String,
    val fingerprintSha256: String,
    val keystoreAlias: String? = null,
    val pairedAt: Long,
    val revokedAt: Long? = null
)
