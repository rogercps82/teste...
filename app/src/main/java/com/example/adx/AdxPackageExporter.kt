package com.example.adx

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.entity.AdxCursorStateEntity
import com.example.database.entity.AdxOutboxItemEntity
import com.example.database.entity.AdxPackageHistoryEntity
import com.example.database.entity.AdxTombstoneEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TreeMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Gerador oficial de pacotes `.adx` (FULL e INCREMENTAL) do protocolo ADX 1.0.
 *
 * Garantias:
 * - Estrutura ZIP UTF-8 canônica determinística (`manifest.json`, `integrity.json`,
 *   `entities/<entity_type>.json`, `relationships/links.json`, `deletions/tombstones.json`).
 * - Exatamente as 12 entidades `FINANCIAL_CORE` (`measurement_entries` e `alert_records` excluídas).
 * - Assinatura ECDSA P-256 sobre `ADX_ROOT_V1|protocolVersion|packageId|sourceApp|destinationApp|syncType|rootDigest`.
 * - Armazenamento exclusivo no diretório privado `filesDir/adx_packages/` + compartilhamento via `FileProvider`.
 * - NUNCA avança `lastConfirmedChangeSeq` ao gerar ou compartilhar um pacote.
 */
class AdxPackageExporter(
    private val context: Context,
    private val database: AutovexDatabase,
    private val keyProvider: AdxKeyProvider = AndroidKeyStoreAdxKeyProvider(),
    private val pairingManager: AdxPairingManager = AdxPairingManager(database, keyProvider),
    private val outputDirOverride: File? = null
) {
    private val adxDao = database.adxDao()

    val packagesDir: File
        get() = (outputDirOverride ?: File(context.filesDir, "adx_packages")).apply {
            if (!exists()) mkdirs()
        }

    suspend fun exportFullPackage(
        attachments: List<AdxAttachmentItem> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AdxExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val localIdentity = pairingManager.ensureLocalIdentity()
            val cursorState = ensureCursorState()
            val snapshot = AdxFinancialMapper.loadSnapshot(database)
            val allMapped = AdxFinancialMapper.mapAllEntities(snapshot)
            val allTombstones = adxDao.getAllTombstonesSync()
            val pendingOutbox = adxDao.getUnconfirmedOutboxItemsSync()
            val maxSeq = adxDao.getMaxChangeSeqSync() ?: cursorState.lastConfirmedChangeSeq
            val cursorStart = cursorState.lastConfirmedChangeSeq
            val cursorEnd = maxOf(maxSeq, pendingOutbox.maxOfOrNull { it.changeSeq } ?: cursorStart)

            val activeUuidsByEntity = TreeMap<String, List<String>>()
            for (entityType in AdxProtocol.FINANCIAL_CORE_ENTITIES) {
                val records = allMapped[entityType].orEmpty()
                activeUuidsByEntity[entityType] = records.mapNotNull { obj ->
                    (obj.entries["syncUuid"] as? AdxJsonValue.Str)?.value
                }.sorted()
            }

            val links = AdxFinancialMapper.extractRelationshipLinks(snapshot, includedByType = null)

            buildAndPersistPackage(
                syncType = AdxProtocol.SYNC_TYPE_FULL,
                localIdentity = localIdentity,
                cursorState = cursorState,
                cursorStart = cursorStart,
                cursorEnd = cursorEnd,
                mappedEntities = allMapped,
                activeUuidsByEntity = activeUuidsByEntity,
                links = links,
                tombstones = allTombstones,
                includedOutboxItems = pendingOutbox,
                attachments = attachments,
                nowMillis = nowMillis
            )
        }
    }

    suspend fun exportIncrementalPackage(
        attachments: List<AdxAttachmentItem> = emptyList(),
        includeRejectedAndConflicts: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AdxExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val localIdentity = pairingManager.ensureLocalIdentity()
            val cursorState = ensureCursorState()

            val candidateOutbox = if (includeRejectedAndConflicts) {
                adxDao.getUnconfirmedOutboxItemsSync()
            } else {
                adxDao.getExportableOutboxItemsSync()
            }

            if (candidateOutbox.isEmpty()) {
                val problematicCount = adxDao.getUnconfirmedOutboxItemsSync()
                    .count { it.ackStatus == AdxProtocol.ACK_REJECTED || it.ackStatus == AdxProtocol.ACK_CONFLICT }
                if (problematicCount > 0) {
                    throw IllegalStateException(
                        "Há $problematicCount alteração(ões) rejeitada(s) ou em conflito aguardando correção/reenfileiramento antes de gerar novo pacote INCREMENTAL."
                    )
                }
                throw IllegalStateException("Não há alterações pendentes no outbox para gerar pacote INCREMENTAL.")
            }

            val snapshot = AdxFinancialMapper.loadSnapshot(database)
            val allMapped = AdxFinancialMapper.mapAllEntities(snapshot)

            // Coleta último estado ativo de cada entidade alterada (CREATE/UPDATE) preservando dependências
            val includedUpsertUuids = mutableMapOf<String, MutableSet<String>>()
            val deleteChangeIds = mutableListOf<String>()

            for (item in candidateOutbox) {
                if (item.operation == AdxProtocol.OP_DELETE) {
                    deleteChangeIds.add(item.changeId)
                    includedUpsertUuids[item.entityType]?.remove(item.entitySyncUuid)
                } else {
                    includedUpsertUuids
                        .getOrPut(item.entityType) { mutableSetOf() }
                        .add(item.entitySyncUuid)
                }
            }

            // Se uma receita de KM_REIMBURSEMENT, pagamento de receita ou pedágio vinculado mudou, garante que a viagem vinculada
            // também siga consistente no pacote incremental se existir.
            val touchedTripUuids = mutableSetOf<String>()
            includedUpsertUuids[AdxProtocol.ENTITY_REVENUE_ENTRIES]?.forEach { revUuid ->
                snapshot.revenueEntries.firstOrNull { it.syncUuid == revUuid }?.tripId?.let { tripId ->
                    snapshot.tripUuidById[tripId]?.let { touchedTripUuids.add(it) }
                }
            }
            includedUpsertUuids[AdxProtocol.ENTITY_REVENUE_PAYMENTS]?.forEach { payUuid ->
                val payment = snapshot.revenuePayments.firstOrNull { it.syncUuid == payUuid }
                val rev = payment?.let { p -> snapshot.revenueEntries.firstOrNull { it.id == p.revenueId } }
                rev?.tripId?.let { tripId ->
                    snapshot.tripUuidById[tripId]?.let { touchedTripUuids.add(it) }
                }
            }
            includedUpsertUuids[AdxProtocol.ENTITY_TOLL_ENTRIES]?.forEach { tollUuid ->
                snapshot.tollEntries.firstOrNull { it.syncUuid == tollUuid }?.tripId?.let { tripId ->
                    snapshot.tripUuidById[tripId]?.let { touchedTripUuids.add(it) }
                }
            }
            if (touchedTripUuids.isNotEmpty()) {
                includedUpsertUuids
                    .getOrPut(AdxProtocol.ENTITY_TRIP_ENTRIES) { mutableSetOf() }
                    .addAll(touchedTripUuids)
            }

            val incrementalEntities = linkedMapOf<String, List<AdxJsonValue.Obj>>()
            for (entityType in AdxProtocol.FINANCIAL_CORE_ENTITIES) {
                val wanted = includedUpsertUuids[entityType].orEmpty()
                val filtered = if (wanted.isEmpty()) {
                    emptyList()
                } else {
                    allMapped[entityType].orEmpty().filter { obj ->
                        val uuid = (obj.entries["syncUuid"] as? AdxJsonValue.Str)?.value
                        uuid != null && uuid in wanted
                    }
                }
                incrementalEntities[entityType] = filtered
            }

            val tombstones = if (deleteChangeIds.isEmpty()) {
                emptyList()
            } else {
                adxDao.getTombstonesByChangeIdsSync(deleteChangeIds)
            }

            val links = AdxFinancialMapper.extractRelationshipLinks(
                snapshot = snapshot,
                includedByType = includedUpsertUuids
            )

            val cursorStart = cursorState.lastConfirmedChangeSeq
            val cursorEnd = candidateOutbox.maxOf { it.changeSeq }

            buildAndPersistPackage(
                syncType = AdxProtocol.SYNC_TYPE_INCREMENTAL,
                localIdentity = localIdentity,
                cursorState = cursorState,
                cursorStart = cursorStart,
                cursorEnd = cursorEnd,
                mappedEntities = incrementalEntities,
                activeUuidsByEntity = null,
                links = links,
                tombstones = tombstones,
                includedOutboxItems = candidateOutbox,
                attachments = attachments,
                nowMillis = nowMillis
            )
        }
    }

    suspend fun markPackageShared(packageId: String, sharedAtMillis: Long = System.currentTimeMillis()) {
        adxDao.markPackageShared(
            packageId = packageId,
            status = AdxProtocol.PKG_STATUS_SHARED,
            sharedAt = sharedAtMillis
        )
    }

    fun resolvePackageShareUri(pkg: AdxPackageHistoryEntity): Uri? {
        if (pkg.filePath.isBlank()) return null
        val file = File(pkg.filePath)
        val canonicalDir = packagesDir.canonicalFile
        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return null
        if (!canonicalFile.path.startsWith(canonicalDir.path + File.separator)) {
            return null
        }
        if (!canonicalFile.exists() || canonicalFile.length() == 0L) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalFile
            )
        }.getOrNull()
    }

    private suspend fun buildAndPersistPackage(
        syncType: String,
        localIdentity: AdxLocalIdentity,
        cursorState: AdxCursorStateEntity,
        cursorStart: Long,
        cursorEnd: Long,
        mappedEntities: Map<String, List<AdxJsonValue.Obj>>,
        activeUuidsByEntity: Map<String, List<String>>?,
        links: List<AdxRelationshipLink>,
        tombstones: List<AdxTombstoneEntity>,
        includedOutboxItems: List<AdxOutboxItemEntity>,
        attachments: List<AdxAttachmentItem>,
        nowMillis: Long
    ): AdxExportResult {
        val packageId = SyncUuidGenerator.newUuid()
        val traceId = SyncUuidGenerator.newUuid()

        val zipEntries = TreeMap<String, ByteArray>()

        // 1. entities/<entity_type>.json (exatamente 12 arquivos FINANCIAL_CORE)
        var totalEntityRecordCount = 0
        for (entityType in AdxProtocol.FINANCIAL_CORE_ENTITIES) {
            val records = mappedEntities[entityType].orEmpty()
            totalEntityRecordCount += records.size
            val entityDoc = AdxCanonicalJson.obj {
                put("entityType", entityType)
                put("recordCount", records.size)
                putArray("records", records)
            }
            zipEntries["entities/$entityType.json"] = AdxCanonicalJson.serializeToUtf8Bytes(entityDoc)
        }

        // 2. relationships/links.json
        val linksDoc = AdxCanonicalJson.obj {
            put("linkCount", links.size)
            putArray("links", links.map { it.toJson() })
        }
        zipEntries["relationships/links.json"] = AdxCanonicalJson.serializeToUtf8Bytes(linksDoc)

        // 3. deletions/tombstones.json
        val sortedTombstones = tombstones.sortedWith(
            compareBy<AdxTombstoneEntity>({ it.changeSeq }, { it.entityType }, { it.entitySyncUuid })
        )
        val tombstonesDoc = AdxCanonicalJson.obj {
            put("tombstoneCount", sortedTombstones.size)
            putArray(
                "tombstones",
                sortedTombstones.map { t ->
                    AdxCanonicalJson.obj {
                        put("cascadeDepth", t.cascadeDepth)
                        put("changeId", t.changeId)
                        put("changeSequence", t.changeSeq)
                        put("deletedAt", t.deletedAt)
                        put("entitySyncUuid", t.entitySyncUuid)
                        put("entityType", t.entityType)
                        put("itemDigestSha256", t.itemDigestSha256)
                        put("parentEntityType", t.parentEntityType)
                        put("parentSyncUuid", t.parentSyncUuid)
                    }
                }
            )
        }
        zipEntries["deletions/tombstones.json"] = AdxCanonicalJson.serializeToUtf8Bytes(tombstonesDoc)

        // 3.5 attachments/index.json and physical files
        val attachmentObjects = attachments.map { att ->
            AdxCanonicalJson.obj {
                put("syncUuid", att.syncUuid)
                put("ownerEntityType", att.ownerEntityType)
                put("ownerSyncUuid", att.ownerSyncUuid)
                put("relativePath", att.relativePath)
                put("contentType", att.contentType)
                put("byteSize", att.byteSize)
                put("sha256Hex", att.sha256Hex)
            }
        }
        val attachmentsIndexDoc = AdxCanonicalJson.obj {
            put("attachmentCount", attachments.size)
            putArray("attachments", attachmentObjects)
        }
        zipEntries["attachments/index.json"] = AdxCanonicalJson.serializeToUtf8Bytes(attachmentsIndexDoc)

        for (att in attachments) {
            require(!att.relativePath.contains("..") && !att.relativePath.startsWith("/")) {
                "Caminho de anexo inseguro: ${att.relativePath}"
            }
            require(att.relativePath.startsWith("attachments/")) {
                "Caminho de anexo deve iniciar com 'attachments/': ${att.relativePath}"
            }
            val computedHash = AdxCryptoManager.sha256Hex(att.data)
            require(computedHash.equals(att.sha256Hex, ignoreCase = true)) {
                "Hash SHA-256 declarado para o anexo ${att.relativePath} (${att.sha256Hex}) diverge do hash calculado ($computedHash)."
            }
            zipEntries[att.relativePath] = att.data
        }

        // 4. manifest.json
        val sortedChanges = includedOutboxItems.sortedWith(
            compareBy<AdxOutboxItemEntity>({ it.changeSeq }, { it.id })
        )
        val manifestDoc = AdxCanonicalJson.obj {
            put("protocol_version", AdxProtocol.PROTOCOL_VERSION)
            put("protocolVersion", AdxProtocol.PROTOCOL_VERSION)
            put("profile", AdxProtocol.PROFILE_FINANCIAL_CORE)
            put("package_id", packageId)
            put("packageId", packageId)
            put("trace_id", traceId)
            put("traceId", traceId)
            put("source_app", AdxProtocol.SOURCE_APP_AUTOVEX)
            put("sourceApp", AdxProtocol.SOURCE_APP_AUTOVEX)
            put("destination_app", AdxProtocol.DESTINATION_APP_VEXFIN)
            put("destinationApp", AdxProtocol.DESTINATION_APP_VEXFIN)
            put("device_instance_uuid", cursorState.deviceInstanceUuid)
            put("deviceInstanceUuid", cursorState.deviceInstanceUuid)
            put("sync_epoch_uuid", cursorState.syncEpochUuid)
            put("syncEpochUuid", cursorState.syncEpochUuid)
            put("sync_type", syncType)
            put("syncType", syncType)
            put("created_at_millis", nowMillis)
            put("createdAtMillis", nowMillis)
            put("cursor_start", cursorStart)
            put("cursorStart", cursorStart)
            put("cursor_end", cursorEnd)
            put("cursorEnd", cursorEnd)
            put("implies_deletions_by_omission", false)
            put("impliesDeletionsByOmission", false)
            putStringArray("entity_types", AdxProtocol.FINANCIAL_CORE_ENTITIES)
            putStringArray("entityTypes", AdxProtocol.FINANCIAL_CORE_ENTITIES)
            putObject("counts") {
                for (entityType in AdxProtocol.FINANCIAL_CORE_ENTITIES) {
                    put(entityType, mappedEntities[entityType].orEmpty().size)
                }
                put("links", links.size)
                put("tombstones", sortedTombstones.size)
                put("changes", sortedChanges.size)
                put("attachments", attachments.size)
            }
            if (activeUuidsByEntity != null) {
                putObject("active_uuids") {
                    for ((entityType, uuids) in activeUuidsByEntity) {
                        putStringArray(entityType, uuids)
                    }
                }
                putObject("activeUuids") {
                    for ((entityType, uuids) in activeUuidsByEntity) {
                        putStringArray(entityType, uuids)
                    }
                }
            }
            putArray(
                "changes",
                sortedChanges.map { ch ->
                    AdxCanonicalJson.obj {
                        put("change_id", ch.changeId)
                        put("changeId", ch.changeId)
                        put("change_sequence", ch.changeSeq)
                        put("changeSequence", ch.changeSeq)
                        put("changed_at", ch.changedAt)
                        put("changedAt", ch.changedAt)
                        put("entity_sync_uuid", ch.entitySyncUuid)
                        put("entitySyncUuid", ch.entitySyncUuid)
                        put("entity_type", ch.entityType)
                        put("entityType", ch.entityType)
                        put("item_digest_sha256", ch.itemDigestSha256)
                        put("itemDigestSha256", ch.itemDigestSha256)
                        put("operation", ch.operation)
                        put("record_version", ch.recordVersion)
                        put("recordVersion", ch.recordVersion)
                    }
                }
            )
        }
        zipEntries["manifest.json"] = AdxCanonicalJson.serializeToUtf8Bytes(manifestDoc)

        // 5. integrity.json (SHA-256 por arquivo + ADX_ROOT_V1 + assinatura ECDSA P-256)
        val fileDigests = TreeMap<String, String>()
        for ((path, bytes) in zipEntries) {
            fileDigests[path] = AdxCryptoManager.sha256Hex(bytes)
        }
        val rootDigest = AdxCryptoManager.computeAdxRootV1Digest(fileDigests)
        val signingPayload = AdxCryptoManager.buildPackageSigningPayload(
            protocolVersion = AdxProtocol.PROTOCOL_VERSION,
            packageId = packageId,
            sourceApp = AdxProtocol.SOURCE_APP_AUTOVEX,
            destinationApp = AdxProtocol.DESTINATION_APP_VEXFIN,
            syncType = syncType,
            rootDigest = rootDigest
        )
        val rawSignature = keyProvider.signPayload(
            alias = localIdentity.keystoreAlias,
            payloadBytes = signingPayload.toByteArray(Charsets.UTF_8)
        )
        val signatureBase64 = AdxCryptoManager.encodeBase64(rawSignature)

        val integrityDoc = AdxCanonicalJson.obj {
            put("digest_algorithm", AdxProtocol.HASH_ALGORITHM)
            put("digestAlgorithm", AdxProtocol.HASH_ALGORITHM)
            put("root_algorithm", AdxProtocol.ROOT_DIGEST_ALGORITHM)
            put("rootAlgorithm", AdxProtocol.ROOT_DIGEST_ALGORITHM)
            put("root_digest", rootDigest)
            put("rootDigest", rootDigest)
            putObject("files") {
                for ((path, digest) in fileDigests) {
                    put(path, digest)
                }
            }
            putObject("signature") {
                put("algorithm", AdxProtocol.SIGNATURE_ALGORITHM)
                put("signing_payload", signingPayload)
                put("signingPayload", signingPayload)
                put("signer_app", AdxProtocol.SOURCE_APP_AUTOVEX)
                put("signerApp", AdxProtocol.SOURCE_APP_AUTOVEX)
                put("signer_key_id", localIdentity.keyId)
                put("signerKeyId", localIdentity.keyId)
                put("signer_public_key_spki_base64", localIdentity.publicKeySpkiBase64)
                put("signerPublicKeySpkiBase64", localIdentity.publicKeySpkiBase64)
                put("signer_fingerprint_sha256", localIdentity.fingerprintSha256)
                put("signerFingerprintSha256", localIdentity.fingerprintSha256)
                put("signature_base64", signatureBase64)
                put("signatureBase64", signatureBase64)
            }
        }
        zipEntries["integrity.json"] = AdxCanonicalJson.serializeToUtf8Bytes(integrityDoc)

        // 6. Gravação atômica do ZIP .adx em diretório privado
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMillis))
        val shortPkg = packageId.take(8)
        val fileName = "autovex_${syncType.lowercase(Locale.US)}_${stamp}_${shortPkg}.adx"
        val targetFile = File(packagesDir, fileName)
        val tempFile = File(packagesDir, "$fileName.tmp")

        val zipBytes = buildDeterministicZipBytes(zipEntries, nowMillis)
        val zipFileSha256 = AdxCryptoManager.sha256Hex(zipBytes)

        FileOutputStream(tempFile).use { fos ->
            fos.write(zipBytes)
            fos.fd.sync()
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        val itemCount = if (syncType == AdxProtocol.SYNC_TYPE_FULL) {
            totalEntityRecordCount
        } else {
            sortedChanges.size
        }

        val packageEntity = AdxPackageHistoryEntity(
            packageId = packageId,
            traceId = traceId,
            syncType = syncType,
            protocolVersion = AdxProtocol.PROTOCOL_VERSION,
            profile = AdxProtocol.PROFILE_FINANCIAL_CORE,
            syncEpochUuid = cursorState.syncEpochUuid,
            rootDigest = rootDigest,
            zipFileSha256 = zipFileSha256,
            fileName = fileName,
            filePath = targetFile.absolutePath,
            cursorStart = cursorStart,
            cursorEnd = cursorEnd,
            itemCount = itemCount,
            tombstoneCount = sortedTombstones.size,
            status = AdxProtocol.PKG_STATUS_GENERATED,
            createdAt = nowMillis,
            sharedAt = null,
            validatedAt = null,
            diagnosticMessage = null
        )

        // 7. Persiste histórico do pacote e marca outbox como EXPORTED (NUNCA confirma cursor!)
        database.withTransaction {
            adxDao.insertPackageHistory(packageEntity)
            if (sortedChanges.isNotEmpty()) {
                sortedChanges.map { it.changeId }.chunked(500).forEach { chunk ->
                    adxDao.markOutboxItemsExported(chunk, packageId)
                }
            }
            val latestCursor = adxDao.getCursorState() ?: cursorState
            adxDao.upsertCursorState(
                latestCursor.copy(
                    lastExportedChangeSeq = maxOf(latestCursor.lastExportedChangeSeq, cursorEnd),
                    lastFullExportAt = if (syncType == AdxProtocol.SYNC_TYPE_FULL) nowMillis else latestCursor.lastFullExportAt,
                    lastIncrementalExportAt = if (syncType == AdxProtocol.SYNC_TYPE_INCREMENTAL) nowMillis else latestCursor.lastIncrementalExportAt
                )
            )
        }

        return AdxExportResult(
            packageHistory = packageEntity,
            packageFile = targetFile,
            rootDigest = rootDigest,
            signatureBase64 = signatureBase64
        )
    }

    private fun buildDeterministicZipBytes(
        entries: TreeMap<String, ByteArray>,
        entryTimeMillis: Long
    ): ByteArray {
        val baos = ByteArrayOutputStream(8192)
        ZipOutputStream(baos).use { zos ->
            for ((path, content) in entries) {
                require(!path.contains("..") && !path.startsWith("/")) {
                    "Caminho inseguro detectado ao montar pacote ADX: $path"
                }
                val entry = ZipEntry(path).apply {
                    time = entryTimeMillis
                }
                zos.putNextEntry(entry)
                zos.write(content)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private suspend fun ensureCursorState(): AdxCursorStateEntity {
        val existing = adxDao.getCursorState()
        if (existing != null) return existing
        val deviceUuid = SyncUuidGenerator.newUuid()
        var epochUuid = SyncUuidGenerator.newUuid()
        while (epochUuid == deviceUuid) {
            epochUuid = SyncUuidGenerator.newUuid()
        }
        val created = AdxCursorStateEntity(
            id = 1,
            deviceInstanceUuid = deviceUuid,
            syncEpochUuid = epochUuid,
            lastConfirmedChangeSeq = 0L,
            lastExportedChangeSeq = 0L
        )
        adxDao.insertCursorStateIfAbsent(created)
        return adxDao.getCursorState() ?: created
    }

    suspend fun exportErrorDiagnosticReport(
        nowMillis: Long = System.currentTimeMillis()
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cursor = adxDao.getCursorState()
            val problematic = adxDao.getUnconfirmedOutboxItemsSync()
                .filter { it.ackStatus == AdxProtocol.ACK_REJECTED || it.ackStatus == AdxProtocol.ACK_CONFLICT || it.ackStatus == AdxProtocol.ACK_PENDING }
            val packages = adxDao.getAllPackagesSync()
            val receipts = adxDao.getAllConsumedReceiptsSync()
            val localIdentity = runCatching { pairingManager.ensureLocalIdentity() }.getOrNull()
            val vexFinKey = adxDao.getActivePairingKeyByRoleSync(AdxProtocol.ROLE_PEER_VEXFIN)

            val doc = AdxCanonicalJson.obj {
                put("reportType", "AUTOVEX_ADX_ERROR_DIAGNOSTIC_REPORT")
                put("protocolVersion", AdxProtocol.PROTOCOL_VERSION)
                put("createdAtMillis", nowMillis)
                putObject("cursorState") {
                    put("lastConfirmedChangeSeq", cursor?.lastConfirmedChangeSeq ?: 0L)
                    put("lastExportedChangeSeq", cursor?.lastExportedChangeSeq ?: 0L)
                    put("deviceInstanceUuid", cursor?.deviceInstanceUuid ?: "")
                    put("syncEpochUuid", cursor?.syncEpochUuid ?: "")
                }
                putObject("identity") {
                    put("localKeyId", localIdentity?.keyId ?: "")
                    put("localFingerprint", localIdentity?.fingerprintSha256 ?: "")
                    put("vexFinPaired", vexFinKey != null)
                    put("vexFinFingerprint", vexFinKey?.fingerprintSha256 ?: "")
                }
                putArray(
                    "problematicOutboxItems",
                    problematic.map { item ->
                        AdxCanonicalJson.obj {
                            put("changeId", item.changeId)
                            put("changeSequence", item.changeSeq)
                            put("entityType", item.entityType)
                            put("entitySyncUuid", item.entitySyncUuid)
                            put("operation", item.operation)
                            put("ackStatus", item.ackStatus)
                            put("ackCode", item.ackCode ?: "")
                            put("ackMessage", item.ackMessage ?: "")
                        }
                    }
                )
                putArray(
                    "recentPackages",
                    packages.take(10).map { pkg ->
                        AdxCanonicalJson.obj {
                            put("packageId", pkg.packageId)
                            put("syncType", pkg.syncType)
                            put("status", pkg.status)
                            put("createdAt", pkg.createdAt)
                            put("diagnosticMessage", pkg.diagnosticMessage ?: "")
                        }
                    }
                )
                putArray(
                    "recentReceipts",
                    receipts.take(10).map { rcpt ->
                        AdxCanonicalJson.obj {
                            put("receiptId", rcpt.receiptId)
                            put("packageId", rcpt.packageId)
                            put("overallStatus", rcpt.overallStatus)
                            put("confirmedCursor", rcpt.confirmedCursor)
                            put("rejectedCount", rcpt.rejectedCount)
                            put("conflictCount", rcpt.conflictCount)
                            put("diagnosticSummary", rcpt.diagnosticSummary ?: "")
                        }
                    }
                )
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMillis))
            val file = File(packagesDir, "autovex_adx_error_report_$stamp.json")
            file.writeBytes(AdxCanonicalJson.serializeToUtf8Bytes(doc))
            file
        }
    }

    fun resolveDiagnosticFileShareUri(file: File): Uri? {
        val canonicalDir = packagesDir.canonicalFile
        val canonicalFile = runCatching { file.canonicalFile }.getOrNull() ?: return null
        if (!canonicalFile.path.startsWith(canonicalDir.path + File.separator)) {
            return null
        }
        if (!canonicalFile.exists() || canonicalFile.length() == 0L) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalFile
            )
        }.getOrNull()
    }
}
