package com.example.adx

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.database.AutovexDatabase
import com.example.database.entity.AdxConsumedReceiptEntity
import com.example.database.entity.AdxOutboxItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

private data class ParsedReceiptItem(
    val changeId: String?,
    val changeSequence: Long?,
    val entityType: String?,
    val entitySyncUuid: String?,
    val normalizedStatus: String,
    val code: String?,
    val message: String?
)

/**
 * Consumidor e validador criptográfico de arquivos `.adxreceipt.json` emitidos pelo VexFin.
 *
 * Garantias de segurança e integridade:
 * - Trata todo arquivo recebido como entrada não confiável (limite de tamanho, validação de esquema).
 * - Exige assinatura ECDSA P-256 válida pertencente a uma chave VexFin ativa e pareada.
 * - Rejeita replay (`receiptId` já consumido), chave desconhecida/revogada, divergência de
 *   `packageId`, `traceId` ou `packageDigest` (`rootDigest`).
 * - Suporta `PARTIAL_ACK` controlado: preserva itens `REJECTED`/`CONFLICT`/`PENDING` com diagnóstico
 *   e avança `lastConfirmedChangeSeq` apenas de forma contínua, sem lacunas.
 */
class AdxReceiptProcessor(
    private val context: Context,
    private val database: AutovexDatabase,
    private val pairingManager: AdxPairingManager
) {
    private val adxDao = database.adxDao()

    suspend fun processReceiptFromUri(
        uri: Uri,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AdxReceiptProcessResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readBoundedBytesFromUri(uri)
            processReceiptBytes(bytes, nowMillis).getOrThrow()
        }
    }

    suspend fun processReceiptBytes(
        rawBytes: ByteArray,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<AdxReceiptProcessResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(rawBytes.isNotEmpty()) { "Arquivo de recibo vazio." }
            require(rawBytes.size <= AdxProtocol.MAX_RECEIPT_BYTES) {
                "Arquivo de recibo excede o limite de segurança de ${AdxProtocol.MAX_RECEIPT_BYTES / (1024 * 1024)} MB."
            }

            val rawText = rawBytes.toString(Charsets.UTF_8)
            val rootJson = runCatching { JSONObject(rawText) }.getOrElse {
                throw IllegalArgumentException("Arquivo .adxreceipt.json malformado: JSON inválido.")
            }

            // 1. Validação estrutural básica
            val protocolVersion = rootJson.optString("protocolVersion", rootJson.optString("protocol_version", "")).trim()
            require(protocolVersion == AdxProtocol.PROTOCOL_VERSION) {
                "Versão de protocolo incompatível no recibo: '$protocolVersion' (esperado '${AdxProtocol.PROTOCOL_VERSION}')."
            }

            val sourceApp = rootJson.optString("sourceApp", rootJson.optString("source_app", "")).trim().uppercase(Locale.US)
            val destinationApp = rootJson.optString("destinationApp", rootJson.optString("destination_app", "")).trim().uppercase(Locale.US)
            require(sourceApp == AdxProtocol.DESTINATION_APP_VEXFIN) {
                "Origem inválida no recibo: '$sourceApp' (esperado '${AdxProtocol.DESTINATION_APP_VEXFIN}')."
            }
            require(destinationApp == AdxProtocol.SOURCE_APP_AUTOVEX) {
                "Destino inválido no recibo: '$destinationApp' (esperado '${AdxProtocol.SOURCE_APP_AUTOVEX}')."
            }

            val receiptId = rootJson.optString("receiptId", rootJson.optString("receipt_id", "")).trim()
            val packageId = rootJson.optString("packageId", rootJson.optString("package_id", "")).trim()
            val traceId = rootJson.optString("traceId", rootJson.optString("trace_id", "")).trim()
            val packageDigestRaw = rootJson.optString(
                "packageDigest",
                rootJson.optString("packageRootSha256", rootJson.optString("rootDigest", ""))
            ).trim()
            val packageDigest = AdxCryptoManager.normalizeFingerprint(packageDigestRaw)
            val peerDeviceUuid = rootJson.optString("peerDeviceUuid", rootJson.optString("peer_device_uuid", "")).trim()
            val rawOverallStatus = rootJson.optString("overallStatus", rootJson.optString("overall_status", "")).trim().uppercase(Locale.US)

            require(receiptId.isNotBlank()) { "Recibo sem receiptId." }
            require(packageId.isNotBlank()) { "Recibo sem packageId." }
            require(traceId.isNotBlank()) { "Recibo sem traceId." }
            require(AdxCryptoManager.isValidSha256Hex(packageDigest)) { "packageDigest SHA-256 inválido no recibo." }
            require(peerDeviceUuid.isNotBlank()) { "Recibo sem peerDeviceUuid." }

            val normalizedOverallStatus = when (rawOverallStatus) {
                "CONFIRMED", "ACCEPTED" -> AdxProtocol.PKG_STATUS_CONFIRMED
                "PARTIAL_ACK", "PARTIAL" -> AdxProtocol.PKG_STATUS_PARTIAL_ACK
                "REJECTED" -> AdxProtocol.PKG_STATUS_REJECTED
                else -> throw IllegalArgumentException("overallStatus inválido no recibo: '$rawOverallStatus'.")
            }

            val confirmedCursor = when {
                rootJson.has("confirmedCursor") -> rootJson.getLong("confirmedCursor")
                rootJson.has("confirmed_cursor") -> rootJson.getLong("confirmed_cursor")
                else -> throw IllegalArgumentException("Recibo sem campo confirmedCursor.")
            }
            require(confirmedCursor >= 0L) { "confirmedCursor negativo é inválido: $confirmedCursor." }

            // 2. Proteção contra replay
            if (adxDao.getConsumedReceiptById(receiptId) != null) {
                throw IllegalStateException("Recibo '$receiptId' já foi processado anteriormente (replay bloqueado).")
            }

            // 3. Correspondência estrita com pacote gerado localmente (packageId, traceId, rootDigest)
            val targetPackage = adxDao.getPackageById(packageId)
                ?: throw IllegalArgumentException("Pacote '$packageId' não encontrado no histórico local do AUTOVEX.")

            require(targetPackage.traceId == traceId) {
                "traceId do recibo não corresponde ao pacote '$packageId'."
            }
            require(AdxCryptoManager.normalizeFingerprint(targetPackage.rootDigest) == packageDigest) {
                "packageDigest do recibo não corresponde ao rootDigest do pacote '$packageId'."
            }

            // 4. Validação criptográfica da assinatura ECDSA P-256 com chave VexFin pareada
            val signatureObj = rootJson.optJSONObject("signature")
                ?: throw IllegalArgumentException("Recibo sem bloco de assinatura criptográfica.")
            val sigAlgorithm = signatureObj.optString("algorithm", "").trim().uppercase(Locale.US)
            require(sigAlgorithm == AdxProtocol.SIGNATURE_ALGORITHM) {
                "Algoritmo de assinatura incompatível no recibo: '$sigAlgorithm'."
            }
            val signerFpRaw = signatureObj.optString(
                "signerFingerprintSha256",
                signatureObj.optString("signer_fingerprint_sha256", "")
            ).trim()
            val signerFingerprint = AdxCryptoManager.normalizeFingerprint(signerFpRaw)
            require(AdxCryptoManager.isValidSha256Hex(signerFingerprint)) {
                "Fingerprint do assinante inválido no recibo."
            }
            val signatureBase64 = signatureObj.optString("signatureBase64", signatureObj.optString("signature_base64", "")).trim()
            require(signatureBase64.isNotBlank()) { "Assinatura Base64 ausente no recibo." }

            val trustedKey = pairingManager.findTrustedVexFinKeyByFingerprint(signerFingerprint)
                ?: throw SecurityException(
                    "Chave pública desconhecida ou revogada no recibo (fingerprint ${signerFingerprint.take(12)}...). Pareie o VexFin antes de importar."
                )

            // Calcula receiptRootSha256 canônico sobre o corpo sem `signature` (e sem `receiptRootSha256` declarado)
            val bodyWithoutSignature = JSONObject(rootJson.toString()).apply {
                remove("signature")
                remove("receiptRootSha256")
                remove("receipt_root_sha256")
            }
            val canonicalBodyBytes = AdxCanonicalJson.serializeToUtf8Bytes(
                AdxCanonicalJson.canonicalizeOrgJson(bodyWithoutSignature)
            )
            val computedReceiptRootSha256 = AdxCryptoManager.sha256Hex(canonicalBodyBytes)

            val declaredReceiptRoot = rootJson.optString(
                "receiptRootSha256",
                rootJson.optString("receipt_root_sha256", "")
            ).trim()
            if (declaredReceiptRoot.isNotEmpty()) {
                require(AdxCryptoManager.normalizeFingerprint(declaredReceiptRoot) == computedReceiptRootSha256) {
                    "Integridade comprometida: receiptRootSha256 do recibo diverge do conteúdo canônico."
                }
            }

            val signingPayload = AdxCryptoManager.buildReceiptSigningPayload(
                protocolVersion = protocolVersion,
                receiptId = receiptId,
                packageId = packageId,
                traceId = traceId,
                packageDigest = packageDigest,
                overallStatus = rawOverallStatus,
                confirmedCursor = confirmedCursor,
                receiptRootSha256 = computedReceiptRootSha256
            )
            val signatureValid = AdxCryptoManager.verifyEcdsaSignature(
                publicKeySpkiBase64 = trustedKey.publicKeySpkiBase64,
                payloadBytes = signingPayload.toByteArray(Charsets.UTF_8),
                signatureBase64 = signatureBase64
            )
            if (!signatureValid) {
                throw SecurityException("Assinatura ECDSA P-256 do recibo é inválida ou o arquivo foi adulterado.")
            }

            // 5. Parse dos itens individuais de confirmação
            val parsedItems = parseReceiptItems(rootJson.optJSONArray("items"))
            val packageDiagnostic = rootJson.optString("diagnosticMessage", rootJson.optString("message", "")).trim()

            // 6. Aplicação transacional atômica e cálculo de cursor contínuo sem lacunas
            database.withTransaction {
                val cursorState = adxDao.getCursorState()
                    ?: throw IllegalStateException("Estado de cursor ADX não inicializado.")
                val previousCursor = cursorState.lastConfirmedChangeSeq
                val packageOutboxItems = adxDao.getOutboxItemsForPackageSync(packageId)

                var acceptedCount = 0
                var duplicateCount = 0
                var supersededCount = 0
                var rejectedCount = 0
                var conflictCount = 0
                val diagnostics = mutableListOf<String>()

                if (packageDiagnostic.isNotBlank()) {
                    diagnostics.add(packageDiagnostic)
                }

                if (normalizedOverallStatus == AdxProtocol.PKG_STATUS_REJECTED && parsedItems.isEmpty()) {
                    for (item in packageOutboxItems) {
                        adxDao.updateOutboxAckByChangeId(
                            changeId = item.changeId,
                            ackStatus = AdxProtocol.ACK_REJECTED,
                            ackCode = "PACKAGE_REJECTED",
                            ackMessage = packageDiagnostic.ifBlank { "Pacote rejeitado pelo VexFin." },
                            ackedAt = nowMillis
                        )
                        rejectedCount++
                    }
                } else {
                    for (recItem in parsedItems) {
                        when (recItem.normalizedStatus) {
                            AdxProtocol.ACK_CONFIRMED -> acceptedCount++
                            AdxProtocol.ACK_DUPLICATE -> duplicateCount++
                            AdxProtocol.ACK_SUPERSEDED -> supersededCount++
                            AdxProtocol.ACK_REJECTED -> {
                                rejectedCount++
                                diagnostics.add(formatItemDiagnostic("REJEITADO", recItem))
                            }
                            AdxProtocol.ACK_CONFLICT -> {
                                conflictCount++
                                diagnostics.add(formatItemDiagnostic("CONFLITO", recItem))
                            }
                        }

                        val matchedOutbox = resolveOutboxMatch(recItem, packageOutboxItems)
                        if (matchedOutbox != null) {
                            adxDao.updateOutboxAckByChangeId(
                                changeId = matchedOutbox.changeId,
                                ackStatus = recItem.normalizedStatus,
                                ackCode = recItem.code,
                                ackMessage = recItem.message,
                                ackedAt = nowMillis
                            )
                        }
                    }

                    // Se pacote CONFIRMED sem lista granular de items (ex.: FULL snapshot aceito integralmente),
                    // confirma os itens que foram explicitamente vinculados a este pacote.
                    if (normalizedOverallStatus == AdxProtocol.PKG_STATUS_CONFIRMED && parsedItems.isEmpty()) {
                        for (item in packageOutboxItems) {
                            adxDao.updateOutboxAckByChangeId(
                                changeId = item.changeId,
                                ackStatus = AdxProtocol.ACK_CONFIRMED,
                                ackCode = "PACKAGE_CONFIRMED",
                                ackMessage = null,
                                ackedAt = nowMillis
                            )
                            acceptedCount++
                        }
                    }
                }

                // Determina o status efetivo do pacote (se houve qualquer REJECTED/CONFLICT, jamais é CONFIRMED total)
                val effectivePackageStatus = when {
                    normalizedOverallStatus == AdxProtocol.PKG_STATUS_REJECTED -> AdxProtocol.PKG_STATUS_REJECTED
                    rejectedCount > 0 || conflictCount > 0 -> AdxProtocol.PKG_STATUS_PARTIAL_ACK
                    normalizedOverallStatus == AdxProtocol.PKG_STATUS_PARTIAL_ACK -> AdxProtocol.PKG_STATUS_PARTIAL_ACK
                    else -> AdxProtocol.PKG_STATUS_CONFIRMED
                }

                // Calcula avanço CONTÍNUO do cursor sem lacunas
                val newConfirmedCursor = if (effectivePackageStatus == AdxProtocol.PKG_STATUS_REJECTED) {
                    previousCursor
                } else {
                    computeContinuousConfirmedCursor(
                        previousCursor = previousCursor,
                        receiptConfirmedCursor = confirmedCursor,
                        packageCursorEnd = targetPackage.cursorEnd,
                        allOutboxAfterPrevious = adxDao.getOutboxItemsAfterSeqSync(previousCursor)
                    )
                }

                adxDao.upsertCursorState(
                    cursorState.copy(
                        lastConfirmedChangeSeq = newConfirmedCursor,
                        lastReceiptAt = nowMillis
                    )
                )

                val summaryText = diagnostics.distinct().take(6).joinToString(" | ").ifBlank {
                    when (effectivePackageStatus) {
                        AdxProtocol.PKG_STATUS_CONFIRMED -> "Pacote confirmado integralmente pelo VexFin."
                        AdxProtocol.PKG_STATUS_PARTIAL_ACK -> "Confirmação parcial: itens rejeitados/em conflito preservados no outbox."
                        else -> "Pacote rejeitado pelo VexFin; cursor mantido."
                    }
                }

                adxDao.updatePackageHistory(
                    targetPackage.copy(
                        status = effectivePackageStatus,
                        validatedAt = nowMillis,
                        diagnosticMessage = summaryText
                    )
                )

                adxDao.insertConsumedReceipt(
                    AdxConsumedReceiptEntity(
                        receiptId = receiptId,
                        packageId = packageId,
                        traceId = traceId,
                        peerDeviceUuid = peerDeviceUuid,
                        peerKeyFingerprint = signerFingerprint,
                        receiptRootSha256 = computedReceiptRootSha256,
                        overallStatus = effectivePackageStatus,
                        confirmedCursor = newConfirmedCursor,
                        acceptedCount = acceptedCount,
                        duplicateCount = duplicateCount,
                        supersededCount = supersededCount,
                        rejectedCount = rejectedCount,
                        conflictCount = conflictCount,
                        diagnosticSummary = summaryText,
                        consumedAt = nowMillis
                    )
                )

                AdxReceiptProcessResult(
                    receiptId = receiptId,
                    packageId = packageId,
                    overallStatus = effectivePackageStatus,
                    previousConfirmedCursor = previousCursor,
                    newConfirmedCursor = newConfirmedCursor,
                    acceptedCount = acceptedCount,
                    duplicateCount = duplicateCount,
                    supersededCount = supersededCount,
                    rejectedCount = rejectedCount,
                    conflictCount = conflictCount,
                    diagnosticSummary = summaryText
                )
            }
        }
    }

    private fun computeContinuousConfirmedCursor(
        previousCursor: Long,
        receiptConfirmedCursor: Long,
        packageCursorEnd: Long,
        allOutboxAfterPrevious: List<AdxOutboxItemEntity>
    ): Long {
        if (allOutboxAfterPrevious.isEmpty()) {
            // Ex.: pacote FULL inicial sem eventos pendentes no outbox após previousCursor
            if (receiptConfirmedCursor <= previousCursor) return previousCursor
            val capped = minOf(receiptConfirmedCursor, packageCursorEnd)
            return maxOf(previousCursor, capped)
        }

        // Cada status terminal em adx_outbox_items só é gravado após validação criptográfica
        // de um recibo assinado pelo VexFin. Avança continuamente sem lacunas, permitindo
        // fechar lacunas quando um item reenfileirado (ex.: seq 2) é confirmado após seq 3 já confirmado.
        val groupedBySeq = allOutboxAfterPrevious
            .groupBy { it.changeSeq }
            .toSortedMap()

        var continuous = previousCursor
        for ((seq, itemsInSeq) in groupedBySeq) {
            val allTerminal = itemsInSeq.all { AdxProtocol.isTerminalAckStatus(it.ackStatus) }
            if (!allTerminal) {
                // Primeira lacuna / rejeição / conflito / pendência: interrompe avanço imediatamente!
                break
            }
            continuous = seq
        }
        return continuous
    }

    private suspend fun resolveOutboxMatch(
        recItem: ParsedReceiptItem,
        packageOutboxItems: List<AdxOutboxItemEntity>
    ): AdxOutboxItemEntity? {
        if (!recItem.changeId.isNullOrBlank()) {
            return packageOutboxItems.firstOrNull { it.changeId == recItem.changeId }
                ?: adxDao.getOutboxItemByChangeId(recItem.changeId)
        }
        if (!recItem.entityType.isNullOrBlank() && !recItem.entitySyncUuid.isNullOrBlank()) {
            return packageOutboxItems.lastOrNull {
                it.entityType == recItem.entityType && it.entitySyncUuid == recItem.entitySyncUuid
            }
        }
        return null
    }

    private fun parseReceiptItems(array: JSONArray?): List<ParsedReceiptItem> {
        if (array == null) return emptyList()
        val list = ArrayList<ParsedReceiptItem>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: throw IllegalArgumentException("Item #$i no recibo não é um objeto JSON válido.")
            val rawStatus = obj.optString("status", "").trim().uppercase(Locale.US)
            val normalizedStatus = when (rawStatus) {
                "ACCEPTED", "CONFIRMED" -> AdxProtocol.ACK_CONFIRMED
                "DUPLICATE" -> AdxProtocol.ACK_DUPLICATE
                "SUPERSEDED" -> AdxProtocol.ACK_SUPERSEDED
                "REJECTED" -> AdxProtocol.ACK_REJECTED
                "CONFLICT" -> AdxProtocol.ACK_CONFLICT
                else -> throw IllegalArgumentException("Status de item inválido no recibo: '$rawStatus'.")
            }
            val changeId = obj.optString("changeId", obj.optString("change_id", "")).trim().ifBlank { null }
            val changeSeq = when {
                obj.has("changeSequence") && !obj.isNull("changeSequence") -> obj.optLong("changeSequence")
                obj.has("change_sequence") && !obj.isNull("change_sequence") -> obj.optLong("change_sequence")
                else -> null
            }
            val entityType = obj.optString("entityType", obj.optString("entity_type", "")).trim().ifBlank { null }
            val entitySyncUuid = obj.optString("entitySyncUuid", obj.optString("entity_sync_uuid", "")).trim().ifBlank { null }
            val code = obj.optString("code", obj.optString("reasonCode", "")).trim().ifBlank { null }
            val message = obj.optString("message", obj.optString("reason", "")).trim().ifBlank { null }

            list.add(
                ParsedReceiptItem(
                    changeId = changeId,
                    changeSequence = changeSeq,
                    entityType = entityType,
                    entitySyncUuid = entitySyncUuid,
                    normalizedStatus = normalizedStatus,
                    code = code,
                    message = message
                )
            )
        }
        return list
    }

    private fun formatItemDiagnostic(label: String, item: ParsedReceiptItem): String {
        val target = listOfNotNull(item.entityType, item.entitySyncUuid?.take(8), item.changeId?.take(8))
            .joinToString(":")
            .ifBlank { "item" }
        val detail = listOfNotNull(item.code, item.message).joinToString(" - ").ifBlank { "sem detalhe" }
        return "$label ($target): $detail"
    }

    private fun readBoundedBytesFromUri(uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Não foi possível abrir o arquivo de recibo selecionado.")
        return input.use { stream ->
            val baos = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                total += read
                if (total > AdxProtocol.MAX_RECEIPT_BYTES) {
                    throw IllegalArgumentException(
                        "Arquivo de recibo excede o limite de segurança de ${AdxProtocol.MAX_RECEIPT_BYTES / (1024 * 1024)} MB."
                    )
                }
                baos.write(buffer, 0, read)
            }
            baos.toByteArray()
        }
    }
}
