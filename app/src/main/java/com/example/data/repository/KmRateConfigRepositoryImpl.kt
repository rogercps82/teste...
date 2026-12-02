package com.example.data.repository

import androidx.room.withTransaction
import com.example.adx.AdxCanonicalJson
import com.example.adx.AdxJsonValue
import com.example.adx.AdxOutboxRecorder
import com.example.adx.AdxProtocol
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.database.entity.KmRateConfigEntity
import com.example.domain.repository.KmRateConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Repositório oficial de `km_rate_configs` (entidade FINANCIAL_CORE do ADX 1.0).
 * Todas as mutações gravam transacionalmente em `adx_tx_log` e `adx_outbox_items` via [AdxOutboxRecorder].
 */
class KmRateConfigRepositoryImpl(
    private val database: AutovexDatabase
) : KmRateConfigRepository {

    private val kmRateDao = database.kmRateConfigDao()
    private val writeMutex = Mutex()

    override fun getAllActiveRates(): Flow<List<KmRateConfigEntity>> = kmRateDao.getAllActive()

    override suspend fun getAllRatesSync(): List<KmRateConfigEntity> = kmRateDao.getAllListSync()

    override suspend fun getEffectiveRateForTimestamp(timestamp: Long): KmRateConfigEntity? {
        return kmRateDao.getEffectiveRateForTimestamp(AppConstants.SINGLE_VEHICLE_ID, timestamp)
    }

    override suspend fun saveRateConfig(config: KmRateConfigEntity): Long = writeMutex.withLock {
        require(config.ratePerKm.isFinite() && config.ratePerKm > 0.0) {
            "A tarifa por km deve ser maior que zero."
        }
        require(config.effectiveFrom > 0L) {
            "A data inicial de vigência da tarifa é inválida."
        }
        if (config.effectiveTo != null) {
            require(config.effectiveTo >= config.effectiveFrom) {
                "A data final de vigência não pode ser anterior à data inicial."
            }
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = if (config.id > 0L) kmRateDao.getById(config.id) else null
            val resolvedUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                ?: config.syncUuid.takeIf { it.isNotBlank() }
                ?: SyncUuidGenerator.newUuid()
            val resolvedStrategy = existing?.syncUuidStrategy?.takeIf { SyncUuidStrategy.isValid(it) }
                ?: config.syncUuidStrategy.takeIf { SyncUuidStrategy.isValid(it) }
                ?: SyncUuidStrategy.PERSISTED_UUID_V4

            val sanitized = config.copy(
                id = existing?.id ?: config.id,
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                syncUuid = resolvedUuid,
                syncUuidStrategy = resolvedStrategy,
                notes = config.notes.trim(),
                createdAt = existing?.createdAt ?: config.createdAt,
                updatedAt = now,
                deletedAt = existing?.deletedAt ?: config.deletedAt
            )

            val savedId = if (existing == null) {
                kmRateDao.insert(sanitized)
            } else {
                kmRateDao.update(sanitized)
                sanitized.id
            }

            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = if (existing == null) "REPOSITORY_KM_RATE_CREATE" else "REPOSITORY_KM_RATE_UPDATE",
                entityType = AdxProtocol.ENTITY_KM_RATE_CONFIGS,
                entitySyncUuid = sanitized.syncUuid,
                operation = if (existing == null) AdxProtocol.OP_CREATE else AdxProtocol.OP_UPDATE,
                payloadJson = ratePayload(sanitized),
                timestampMillis = now
            )

            savedId
        }
    }

    override suspend fun deleteRateConfig(id: Long): Boolean = writeMutex.withLock {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = kmRateDao.getById(id) ?: return@withTransaction false
            if (existing.deletedAt != null) return@withTransaction false

            val softDeleted = existing.copy(
                updatedAt = now,
                deletedAt = now
            )
            kmRateDao.update(softDeleted)

            if (softDeleted.syncUuid.isNotBlank()) {
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_KM_RATE_DELETE",
                    entityType = AdxProtocol.ENTITY_KM_RATE_CONFIGS,
                    entitySyncUuid = softDeleted.syncUuid,
                    operation = AdxProtocol.OP_DELETE,
                    payloadJson = ratePayload(softDeleted),
                    timestampMillis = now
                )
            }
            true
        }
    }

    private fun ratePayload(entity: KmRateConfigEntity): AdxJsonValue.Obj = AdxCanonicalJson.obj {
        put("syncUuid", entity.syncUuid)
        putDecimal("ratePerKm", entity.ratePerKm)
        put("effectiveFrom", entity.effectiveFrom)
        put("effectiveTo", entity.effectiveTo)
        put("notes", entity.notes)
        put("updatedAt", entity.updatedAt)
        put("deletedAt", entity.deletedAt)
    }
}
