package com.example.adx

import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.entity.AdxOutboxItemEntity
import com.example.database.entity.AdxTombstoneEntity
import com.example.database.entity.AdxTxLogEntity

data class AdxMutationEvent(
    val entityType: String,
    val entitySyncUuid: String,
    val operation: String,
    val payloadJson: AdxJsonValue.Obj? = null,
    val parentEntityType: String? = null,
    val parentSyncUuid: String? = null,
    val cascadeDepth: Int = 0
)

/**
 * Gravador transacional atômico do Outbox e Tombstones do protocolo ADX 1.0.
 *
 * Deve ser invocado dentro da mesma transação Room (`database.withTransaction`) que executa
 * a mutação na entidade de domínio, garantindo atomicidade, `changeSequence` monotônico,
 * `changeId` persistente único, `recordVersion` crescente por entidade e zero duplicação.
 */
object AdxOutboxRecorder {

    /**
     * Registra um conjunto coeso de mutações financeiras sob um único `changeSeq` monotônico.
     * Coalesce eventos redundantes para o mesmo `(entityType, entitySyncUuid)` dentro da mesma
     * transação (ex.: `CREATE` + `UPDATE` no mesmo tx -> `CREATE` com payload final).
     */
    suspend fun recordMutationsInCurrentTx(
        database: AutovexDatabase,
        txOrigin: String,
        events: List<AdxMutationEvent>,
        timestampMillis: Long = System.currentTimeMillis()
    ): Long? {
        val validEvents = events.filter {
            AdxProtocol.isFinancialCoreEntity(it.entityType) && it.entitySyncUuid.isNotBlank()
        }
        if (validEvents.isEmpty()) return null

        val coalesced = coalesceWithinTransaction(validEvents)
        if (coalesced.isEmpty()) return null

        val adxDao = database.adxDao()
        val changeSeq = adxDao.insertTxLog(
            AdxTxLogEntity(
                txOrigin = txOrigin,
                createdAt = timestampMillis,
                txStatus = "COMMITTED"
            )
        )

        val outboxItems = ArrayList<AdxOutboxItemEntity>(coalesced.size)
        val tombstones = ArrayList<AdxTombstoneEntity>()

        for (event in coalesced) {
            val changeId = SyncUuidGenerator.newUuid()
            val prevVersion = adxDao.getMaxRecordVersionSync(event.entityType, event.entitySyncUuid) ?: 0
            val nextVersion = prevVersion + 1

            if (event.operation == AdxProtocol.OP_DELETE) {
                val tombstoneCanonicalObj = AdxCanonicalJson.obj {
                    put("cascadeDepth", event.cascadeDepth)
                    put("changeId", changeId)
                    put("changeSequence", changeSeq)
                    put("deletedAt", timestampMillis)
                    put("entitySyncUuid", event.entitySyncUuid)
                    put("entityType", event.entityType)
                    put("parentEntityType", event.parentEntityType)
                    put("parentSyncUuid", event.parentSyncUuid)
                }
                val tombstoneCanonical = AdxCanonicalJson.serialize(tombstoneCanonicalObj)
                val digest = AdxCryptoManager.sha256HexUtf8(tombstoneCanonical)

                outboxItems.add(
                    AdxOutboxItemEntity(
                        changeId = changeId,
                        changeSeq = changeSeq,
                        entityType = event.entityType,
                        entitySyncUuid = event.entitySyncUuid,
                        operation = AdxProtocol.OP_DELETE,
                        recordVersion = nextVersion,
                        itemDigestSha256 = digest,
                        payloadCanonicalJson = null,
                        changedAt = timestampMillis,
                        ackStatus = AdxProtocol.ACK_PENDING
                    )
                )
                tombstones.add(
                    AdxTombstoneEntity(
                        changeId = changeId,
                        changeSeq = changeSeq,
                        entityType = event.entityType,
                        entitySyncUuid = event.entitySyncUuid,
                        parentEntityType = event.parentEntityType,
                        parentSyncUuid = event.parentSyncUuid,
                        cascadeDepth = event.cascadeDepth,
                        deletedAt = timestampMillis,
                        itemDigestSha256 = digest
                    )
                )
            } else {
                val payloadObj = event.payloadJson ?: AdxCanonicalJson.obj {
                    put("entityType", event.entityType)
                    put("syncUuid", event.entitySyncUuid)
                    put("updatedAt", timestampMillis)
                }
                val canonical = AdxCanonicalJson.serialize(payloadObj)
                val digest = AdxCryptoManager.sha256HexUtf8(canonical)
                outboxItems.add(
                    AdxOutboxItemEntity(
                        changeId = changeId,
                        changeSeq = changeSeq,
                        entityType = event.entityType,
                        entitySyncUuid = event.entitySyncUuid,
                        operation = event.operation,
                        recordVersion = nextVersion,
                        itemDigestSha256 = digest,
                        payloadCanonicalJson = canonical,
                        changedAt = timestampMillis,
                        ackStatus = AdxProtocol.ACK_PENDING
                    )
                )
            }
        }

        if (outboxItems.isNotEmpty()) {
            adxDao.insertOutboxItems(outboxItems)
        }
        if (tombstones.isNotEmpty()) {
            adxDao.insertTombstones(tombstones)
        }
        return changeSeq
    }

    suspend fun recordSingleMutationInCurrentTx(
        database: AutovexDatabase,
        txOrigin: String,
        entityType: String,
        entitySyncUuid: String,
        operation: String,
        payloadJson: AdxJsonValue.Obj? = null,
        parentEntityType: String? = null,
        parentSyncUuid: String? = null,
        cascadeDepth: Int = 0,
        timestampMillis: Long = System.currentTimeMillis()
    ): Long? {
        return recordMutationsInCurrentTx(
            database = database,
            txOrigin = txOrigin,
            events = listOf(
                AdxMutationEvent(
                    entityType = entityType,
                    entitySyncUuid = entitySyncUuid,
                    operation = operation,
                    payloadJson = payloadJson,
                    parentEntityType = parentEntityType,
                    parentSyncUuid = parentSyncUuid,
                    cascadeDepth = cascadeDepth
                )
            ),
            timestampMillis = timestampMillis
        )
    }

    private fun coalesceWithinTransaction(events: List<AdxMutationEvent>): List<AdxMutationEvent> {
        val merged = LinkedHashMap<Pair<String, String>, AdxMutationEvent>()
        for (ev in events) {
            val key = ev.entityType to ev.entitySyncUuid
            val prev = merged[key]
            if (prev == null) {
                merged[key] = ev
            } else {
                merged[key] = when {
                    prev.operation == AdxProtocol.OP_CREATE && ev.operation == AdxProtocol.OP_UPDATE ->
                        ev.copy(operation = AdxProtocol.OP_CREATE)
                    prev.operation == AdxProtocol.OP_CREATE && ev.operation == AdxProtocol.OP_DELETE ->
                        ev // mantém tombstone se deletado na mesma tx
                    ev.operation == AdxProtocol.OP_DELETE -> ev
                    else -> ev
                }
            }
        }
        return merged.values.toList()
    }
}
