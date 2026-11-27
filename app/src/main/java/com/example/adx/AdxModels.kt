package com.example.adx

import com.example.database.entity.AdxPackageHistoryEntity
import java.io.File

/**
 * Constantes e modelos de domínio do protocolo ADX 1.0 (Transmissor AUTOVEX -> VexFin).
 */
object AdxProtocol {
    const val PROTOCOL_VERSION = "1.0"
    const val PROFILE_FINANCIAL_CORE = "FINANCIAL_CORE"
    const val SOURCE_APP_AUTOVEX = "AUTOVEX_2_0"
    const val DESTINATION_APP_VEXFIN = "VEXFIN"

    const val ROOT_DIGEST_ALGORITHM = "ADX_ROOT_V1"
    const val HASH_ALGORITHM = "SHA-256"
    const val SIGNATURE_ALGORITHM = "ECDSA_P256_SHA256"

    const val LOCAL_KEYSTORE_ALIAS = "autovex_adx_signing_ec_p256_v1"

    const val ROLE_LOCAL_AUTOVEX = "LOCAL_AUTOVEX"
    const val ROLE_PEER_VEXFIN = "PEER_VEXFIN"

    const val SYNC_TYPE_FULL = "FULL"
    const val SYNC_TYPE_INCREMENTAL = "INCREMENTAL"

    const val OP_CREATE = "CREATE"
    const val OP_UPDATE = "UPDATE"
    const val OP_DELETE = "DELETE"

    const val ACK_PENDING = "PENDING"
    const val ACK_EXPORTED = "EXPORTED"
    const val ACK_CONFIRMED = "CONFIRMED"
    const val ACK_DUPLICATE = "DUPLICATE"
    const val ACK_SUPERSEDED = "SUPERSEDED"
    const val ACK_REJECTED = "REJECTED"
    const val ACK_CONFLICT = "CONFLICT"

    const val PKG_STATUS_GENERATED = "GENERATED"
    const val PKG_STATUS_SHARED = "SHARED"
    const val PKG_STATUS_RECEIPT_RECEIVED = "RECEIPT_RECEIVED"
    const val PKG_STATUS_CONFIRMED = "CONFIRMED"
    const val PKG_STATUS_PARTIAL_ACK = "PARTIAL_ACK"
    const val PKG_STATUS_REJECTED = "REJECTED"

    const val MAX_RECEIPT_BYTES = 5 * 1024 * 1024 // 5 MB

    /**
     * Exatamente as 12 entidades autorizadas no perfil FINANCIAL_CORE.
     * `measurement_entries` e `alert_records` são estritamente excluídas.
     */
    const val ENTITY_VEHICLES = "vehicles"
    const val ENTITY_FUEL_ENTRIES = "fuel_entries"
    const val ENTITY_FINANCIAL_ENTRIES = "financial_entries"
    const val ENTITY_MAINTENANCE_ENTRIES = "maintenance_entries"
    const val ENTITY_MAINTENANCE_PLANS = "maintenance_plans"
    const val ENTITY_TRIP_ENTRIES = "trip_entries"
    const val ENTITY_TOLL_IMPORT_BATCHES = "toll_import_batches"
    const val ENTITY_TOLL_ENTRIES = "toll_entries"
    const val ENTITY_TOLL_REIMBURSEMENT_HISTORY = "toll_reimbursement_history"
    const val ENTITY_REVENUE_ENTRIES = "revenue_entries"
    const val ENTITY_REVENUE_PAYMENTS = "revenue_payments"
    const val ENTITY_KM_RATE_CONFIGS = "km_rate_configs"

    val FINANCIAL_CORE_ENTITIES: List<String> = listOf(
        ENTITY_VEHICLES,
        ENTITY_KM_RATE_CONFIGS,
        ENTITY_MAINTENANCE_PLANS,
        ENTITY_TRIP_ENTRIES,
        ENTITY_TOLL_IMPORT_BATCHES,
        ENTITY_TOLL_ENTRIES,
        ENTITY_TOLL_REIMBURSEMENT_HISTORY,
        ENTITY_FUEL_ENTRIES,
        ENTITY_MAINTENANCE_ENTRIES,
        ENTITY_FINANCIAL_ENTRIES,
        ENTITY_REVENUE_ENTRIES,
        ENTITY_REVENUE_PAYMENTS
    )

    val FINANCIAL_CORE_ENTITY_SET: Set<String> = FINANCIAL_CORE_ENTITIES.toSet()

    val TERMINAL_ACK_STATUSES: Set<String> = setOf(
        ACK_CONFIRMED,
        ACK_DUPLICATE,
        ACK_SUPERSEDED
    )

    val UNRESOLVED_ACK_STATUSES: Set<String> = setOf(
        ACK_PENDING,
        ACK_EXPORTED,
        ACK_REJECTED,
        ACK_CONFLICT
    )

    fun isTerminalAckStatus(status: String): Boolean = status in TERMINAL_ACK_STATUSES

    fun isFinancialCoreEntity(entityType: String): Boolean = entityType in FINANCIAL_CORE_ENTITY_SET
}

data class AdxLocalIdentity(
    val keyId: String,
    val publicKeySpkiBase64: String,
    val fingerprintSha256: String,
    val formattedFingerprint: String,
    val keystoreAlias: String
)

data class AdxExportResult(
    val packageHistory: AdxPackageHistoryEntity,
    val packageFile: File,
    val rootDigest: String,
    val signatureBase64: String
)

data class AdxReceiptProcessResult(
    val receiptId: String,
    val packageId: String,
    val overallStatus: String,
    val previousConfirmedCursor: Long,
    val newConfirmedCursor: Long,
    val acceptedCount: Int,
    val duplicateCount: Int,
    val supersededCount: Int,
    val rejectedCount: Int,
    val conflictCount: Int,
    val diagnosticSummary: String
)

data class AdxAttachmentItem(
    val syncUuid: String,
    val ownerEntityType: String,
    val ownerSyncUuid: String,
    val relativePath: String,
    val contentType: String,
    val byteSize: Long,
    val sha256Hex: String,
    val data: ByteArray
)

