package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.example.core.constants.AppConstants
import com.example.core.ocr.TollTicketOcrProcessor
import com.example.core.pdf.PdfTextExtractor
import com.example.database.AutovexDatabase
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.domain.model.TollAnalyticsEngine
import com.example.domain.model.TollBatchReimburseResult
import com.example.domain.model.TollDocumentStatus
import com.example.domain.model.TollImportDocumentDraft
import com.example.domain.model.TollPaymentMethod
import com.example.domain.model.VeloeTollParser
import com.example.domain.repository.TollRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TollRepositoryImpl(
    private val context: Context,
    private val database: AutovexDatabase
) : TollRepository {

    private val tollDao = database.tollDao()
    private val writeMutex = Mutex()
    private val localeBr = Locale.forLanguageTag("pt-BR")

    private val permanentPdfDir: File
        get() = File(context.filesDir, "autovex_toll_pdfs").apply {
            if (!exists()) mkdirs()
        }

    override fun getAllBatches(): Flow<List<TollImportBatchEntity>> = tollDao.getAllBatches()

    override fun getAllEntries(): Flow<List<TollEntryEntity>> = tollDao.getAllEntries()

    override fun getEntriesForBatch(batchId: Long): Flow<List<TollEntryEntity>> = tollDao.getEntriesForBatch(batchId)

    override fun getAllReimbursementHistory(): Flow<List<TollReimbursementHistoryEntity>> =
        tollDao.getAllReimbursementHistory()

    override suspend fun getAllBatchesSync(): List<TollImportBatchEntity> = tollDao.getAllBatchesListSync()

    override suspend fun getAllEntriesSync(): List<TollEntryEntity> = tollDao.getAllEntriesListSync()

    override suspend fun extractDraftFromUri(
        uri: Uri,
        existingBatches: List<TollImportBatchEntity>,
        existingEntries: List<TollEntryEntity>,
        batchIndexOffset: Int
    ): TollImportDocumentDraft = withContext(Dispatchers.IO) {
        val fileName = PdfTextExtractor.resolveDisplayName(context, uri)
        val extractionResult = PdfTextExtractor.extractFromUri(context, uri)
        extractionResult.fold(
            onSuccess = { extraction ->
                VeloeTollParser.buildDocumentDraft(
                    extraction = extraction,
                    sourceUriString = uri.toString(),
                    existingBatches = existingBatches,
                    existingEntries = existingEntries,
                    batchIndexOffset = batchIndexOffset
                )
            },
            onFailure = { err ->
                val now = System.currentTimeMillis()
                TollImportDocumentDraft(
                    sourceFileName = fileName,
                    sourceUriString = uri.toString(),
                    batchCode = "ERR-${now}-${batchIndexOffset}",
                    weekStartMs = now,
                    weekEndMs = now,
                    weekLabel = "Falha na leitura",
                    status = TollDocumentStatus.FAILED_READ,
                    errorMessage = err.message ?: "Não foi possível ler o arquivo PDF."
                )
            }
        )
    }

    override suspend fun saveDocumentDraft(draft: TollImportDocumentDraft): Result<Long> =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                var copiedPermanentFile: File? = null
                try {
                    val selectedPassages = draft.selectedPassages
                    if (selectedPassages.isEmpty()) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Nenhuma passagem selecionada para salvar em '${draft.sourceFileName}'.")
                        )
                    }

                    selectedPassages.forEach { p ->
                        require(p.concessionaire.trim().isNotEmpty()) {
                            "Informe a concessionária em todas as passagens selecionadas."
                        }
                        require(p.amount.isFinite() && p.amount > 0.0) {
                            "Todas as passagens devem possuir valor maior que zero."
                        }
                    }

                    // Garante código de lote único mesmo em salvamentos consecutivos rápidos
                    var resolvedBatchCode = draft.batchCode
                    val existingCodes = tollDao.getAllBatchesListSync().map { it.batchCode }.toSet()
                    if (resolvedBatchCode in existingCodes) {
                        var suffix = 2
                        while ("${draft.batchCode}-$suffix" in existingCodes) {
                            suffix++
                        }
                        resolvedBatchCode = "${draft.batchCode}-$suffix"
                    }

                    val tempFile = draft.tempCachedPdfPath.takeIf { it.isNotBlank() }?.let(::File)
                    if (tempFile != null && tempFile.exists() && tempFile.length() > 0L) {
                        val safeName = draft.sourceFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        copiedPermanentFile = File(permanentPdfDir, "${resolvedBatchCode}_$safeName")
                        tempFile.copyTo(copiedPermanentFile, overwrite = true)
                    }

                    val minTs = selectedPassages.minOfOrNull { it.passageTimestamp } ?: draft.weekStartMs
                    val maxTs = selectedPassages.maxOfOrNull { it.passageTimestamp } ?: draft.weekEndMs
                    val resolvedWeekLabel = formatWeekLabel(minTs, maxTs)
                    val now = System.currentTimeMillis()

                    val importNotes = buildList {
                        if (draft.unparsedLines.isNotEmpty()) {
                            add("${draft.unparsedLines.size} linha(s) não interpretada(s) na extração")
                        }
                        if (draft.duplicateCount > 0) {
                            add("${draft.duplicateCount} possível(is) duplicata(s) sinalizada(s)")
                        }
                    }.joinToString(" • ")

                    val batchEntity = TollImportBatchEntity(
                        vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                        batchCode = resolvedBatchCode,
                        sourceFileName = draft.sourceFileName,
                        sourceFileSha256 = draft.fileSha256,
                        storedPdfPath = copiedPermanentFile?.absolutePath.orEmpty(),
                        weekStartMs = minTs,
                        weekEndMs = maxTs,
                        weekLabel = resolvedWeekLabel,
                        pageCount = draft.pageCount.coerceAtLeast(1),
                        importedAt = now,
                        notes = "",
                        reportedTotalAmount = draft.reportedTotalAmount,
                        reportedTotalLabel = draft.reportedTotalLabel,
                        unparsedLinesCount = draft.unparsedLines.size,
                        duplicateWarningsCount = draft.duplicateCount,
                        importIssueNotes = importNotes
                    )

                    val entryEntities = selectedPassages.map { item ->
                        TollEntryEntity(
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            batchId = 0L,
                            batchCode = resolvedBatchCode,
                            sourcePdfName = draft.sourceFileName,
                            passageTimestamp = item.passageTimestamp,
                            dateText = item.dateText.trim(),
                            timeText = item.timeText.trim(),
                            concessionaire = item.concessionaire.trim(),
                            highway = item.highway.trim().ifBlank { "Não informada" },
                            municipality = item.municipality.trim().ifBlank { "Não informado" },
                            amount = TollAnalyticsEngine.roundMoney(item.amount),
                            isPaid = item.isPaid,
                            isReimbursable = item.isReimbursable,
                            isReimbursed = item.isReimbursed,
                            reimbursedAt = if (item.isReimbursed) now else null,
                            createdAt = now,
                            updatedAt = now
                        )
                    }

                    val batchId = database.withTransaction {
                        tollDao.insertBatchWithEntries(batchEntity, entryEntities)
                    }

                    // Remove rascunho temporário somente após transação bem-sucedida
                    tempFile?.takeIf { it.exists() }?.delete()

                    // Associação retroativa automática com deslocamentos profissionais concluídos (pelo passageTimestamp)
                    TripRepositoryImpl(database).reassociateTollsRetroactively()

                    Result.success(batchId)
                } catch (e: Exception) {
                    copiedPermanentFile?.takeIf { it.exists() }?.delete()
                    Result.failure(e)
                }
            }
        }

    override suspend fun saveManualTollEntry(
        dateText: String,
        timeText: String,
        highway: String,
        plaza: String,
        concessionaire: String,
        amount: Double,
        paymentMethod: String,
        tripId: Long?,
        isReimbursable: Boolean
    ): Result<Long> = writeMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val normDate = VeloeTollParser.normalizeDateText(dateText)
                val normTime = VeloeTollParser.normalizeTimeText(timeText)
                val passageTs = VeloeTollParser.parsePassageTimestamp(normDate, normTime)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Data ou horário inválido. Utilize o formato dd/MM/aaaa e HH:mm.")
                    )

                val trimmedHighway = highway.trim()
                val trimmedPlaza = plaza.trim()
                val trimmedConc = concessionaire.trim()
                val resolvedPayment = TollPaymentMethod.fromLabel(paymentMethod)?.label
                    ?: paymentMethod.trim().ifBlank {
                        return@withContext Result.failure(
                            IllegalArgumentException("Selecione a forma de pagamento.")
                        )
                    }

                require(trimmedHighway.isNotEmpty() || trimmedPlaza.isNotEmpty() || trimmedConc.isNotEmpty()) {
                    "Informe rodovia, praça de pedágio ou concessionária."
                }
                require(trimmedConc.isNotEmpty()) {
                    "Informe a concessionária."
                }
                require(amount.isFinite() && amount > 0.0) {
                    "O valor pago deve ser maior que zero."
                }

                if (tripId != null) {
                    val trip = database.tripDao().getByIdSync(tripId)
                        ?: return@withContext Result.failure(
                            IllegalArgumentException("Deslocamento selecionado não encontrado.")
                        )
                    val endTs = trip.endTimestamp
                    if (trip.purpose != "TRABALHO" || endTs == null || trip.endOdometer == null) {
                        return@withContext Result.failure(
                            IllegalStateException("Somente deslocamentos profissionais concluídos podem ser vinculados.")
                        )
                    }
                    if (passageTs !in trip.startTimestamp..endTs) {
                        return@withContext Result.failure(
                            IllegalStateException("A data/horário do pedágio não corresponde ao período deste deslocamento.")
                        )
                    }
                }

                val now = System.currentTimeMillis()
                val entry = TollEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    batchId = null,
                    batchCode = "",
                    sourcePdfName = "",
                    passageTimestamp = passageTs,
                    dateText = normDate,
                    timeText = normTime,
                    concessionaire = trimmedConc,
                    highway = trimmedHighway.ifBlank { "Não informada" },
                    municipality = "",
                    plaza = trimmedPlaza,
                    paymentMethod = resolvedPayment,
                    entryOrigin = "MANUAL",
                    amount = TollAnalyticsEngine.roundMoney(amount),
                    isPaid = true,
                    isReimbursable = isReimbursable,
                    isReimbursed = false,
                    reimbursedAt = null,
                    tripId = tripId,
                    createdAt = now,
                    updatedAt = now
                )

                val insertedId = database.withTransaction {
                    tollDao.insertEntry(entry)
                }

                if (tripId != null) {
                    RevenueRepositoryImpl(database).syncTripReimbursements(tripId)
                }

                Result.success(insertedId)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun updateTollEntry(entry: TollEntryEntity): Result<Unit> =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    require(entry.concessionaire.trim().isNotEmpty()) {
                        "Informe a concessionária."
                    }
                    require(entry.amount.isFinite() && entry.amount > 0.0) {
                        "O valor do pedágio deve ser maior que zero."
                    }
                    var existingOrigin = "VELOE_IMPORT"
                    var oldTripId: Long? = null
                    var newTripId: Long? = entry.tripId

                    database.withTransaction {
                        val existing = tollDao.getEntryById(entry.id)
                            ?: throw IllegalArgumentException("Passagem não encontrada.")
                        existingOrigin = existing.entryOrigin
                        oldTripId = existing.tripId

                        if (existingOrigin == "MANUAL" && newTripId != null) {
                            val trip = database.tripDao().getByIdSync(newTripId!!)
                                ?: throw IllegalArgumentException("Deslocamento selecionado não encontrado.")
                            val endTs = trip.endTimestamp
                            if (trip.purpose != "TRABALHO" || endTs == null || trip.endOdometer == null ||
                                entry.passageTimestamp !in trip.startTimestamp..endTs
                            ) {
                                throw IllegalStateException("A passagem não pertence ao período deste deslocamento profissional.")
                            }
                        } else if (existingOrigin != "MANUAL") {
                            newTripId = existing.tripId
                        }

                        val now = System.currentTimeMillis()
                        val effectiveReimbursed = entry.isReimbursable && entry.isReimbursed
                        val resolvedReimbursedAt = when {
                            !existing.isReimbursed && effectiveReimbursed -> now
                            existing.isReimbursed && !effectiveReimbursed -> null
                            else -> existing.reimbursedAt
                        }
                        val trimmedConc = entry.concessionaire.trim()
                        val roundedAmount = TollAnalyticsEngine.roundMoney(entry.amount)

                        tollDao.updateEntry(
                            existing.copy(
                                passageTimestamp = entry.passageTimestamp,
                                dateText = entry.dateText.trim(),
                                timeText = entry.timeText.trim(),
                                concessionaire = trimmedConc,
                                highway = entry.highway.trim().ifBlank { "Não informada" },
                                municipality = if (existingOrigin == "MANUAL") {
                                    entry.municipality.trim()
                                } else {
                                    entry.municipality.trim().ifBlank { "Não informado" }
                                },
                                plaza = entry.plaza.trim(),
                                paymentMethod = entry.paymentMethod.trim(),
                                amount = roundedAmount,
                                isPaid = entry.isPaid,
                                isReimbursable = entry.isReimbursable,
                                isReimbursed = effectiveReimbursed,
                                reimbursedAt = resolvedReimbursedAt,
                                tripId = newTripId,
                                updatedAt = now
                            )
                        )

                        if (existing.isReimbursed != effectiveReimbursed) {
                            tollDao.insertReimbursementHistory(
                                TollReimbursementHistoryEntity(
                                    vehicleId = existing.vehicleId,
                                    batchId = existing.batchId,
                                    tollEntryId = existing.id,
                                    batchCode = existing.batchCode,
                                    sourcePdfName = existing.sourcePdfName,
                                    passageDateText = entry.dateText.trim(),
                                    passageTimeText = entry.timeText.trim(),
                                    concessionaire = trimmedConc,
                                    amount = roundedAmount,
                                    previousReimbursed = existing.isReimbursed,
                                    newReimbursed = effectiveReimbursed,
                                    operationType = "INDIVIDUAL",
                                    changedAt = now
                                )
                            )
                        }
                    }

                    if (existingOrigin == "MANUAL") {
                        val revenueRepo = RevenueRepositoryImpl(database)
                        oldTripId?.let { revenueRepo.syncTripReimbursements(it) }
                        if (newTripId != null && newTripId != oldTripId) {
                            revenueRepo.syncTripReimbursements(newTripId!!)
                        }
                    } else {
                        TripRepositoryImpl(database).reassociateTollsRetroactively()
                    }
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override suspend fun toggleReimbursedStatus(entry: TollEntryEntity): Result<Unit> =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    database.withTransaction {
                        val existing = tollDao.getEntryById(entry.id)
                            ?: throw IllegalArgumentException("Passagem não encontrada.")
                        if (!existing.isReimbursable) {
                            throw IllegalStateException("Esta passagem está marcada como não reembolsável.")
                        }
                        val now = System.currentTimeMillis()
                        val newReimbursed = !existing.isReimbursed
                        val newReimbursedAt = if (newReimbursed) now else null
                        tollDao.updateEntry(
                            existing.copy(
                                isReimbursed = newReimbursed,
                                reimbursedAt = newReimbursedAt,
                                updatedAt = now
                            )
                        )
                        tollDao.insertReimbursementHistory(
                            TollReimbursementHistoryEntity(
                                vehicleId = existing.vehicleId,
                                batchId = existing.batchId,
                                tollEntryId = existing.id,
                                batchCode = existing.batchCode,
                                sourcePdfName = existing.sourcePdfName,
                                passageDateText = existing.dateText,
                                passageTimeText = existing.timeText,
                                concessionaire = existing.concessionaire,
                                amount = existing.amount,
                                previousReimbursed = existing.isReimbursed,
                                newReimbursed = newReimbursed,
                                operationType = "INDIVIDUAL",
                                changedAt = now
                            )
                        )
                    }
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override suspend fun markBatchPendingReimbursed(batchId: Long): Result<TollBatchReimburseResult> =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val result = database.withTransaction {
                        val batch = tollDao.getBatchById(batchId)
                            ?: throw IllegalArgumentException("Lote de pedágio não encontrado.")
                        val batchEntries = tollDao.getEntriesForBatchSync(batchId)
                        val pendingEntries = batchEntries.filter { it.isReimbursable && !it.isReimbursed }
                        if (pendingEntries.isEmpty()) {
                            return@withTransaction TollBatchReimburseResult(
                                batchId = batchId,
                                batchCode = batch.batchCode,
                                updatedCount = 0,
                                updatedAmount = 0.0
                            )
                        }
                        val now = System.currentTimeMillis()
                        val pendingAmount = TollAnalyticsEngine.sumMoney(pendingEntries.map { it.amount })
                        val updatedRows = tollDao.markPendingEntriesReimbursedByBatch(
                            batchId = batchId,
                            updatedAt = now
                        )
                        val historyItems = pendingEntries.map { p ->
                            TollReimbursementHistoryEntity(
                                vehicleId = p.vehicleId,
                                batchId = p.batchId,
                                tollEntryId = p.id,
                                batchCode = p.batchCode,
                                sourcePdfName = p.sourcePdfName,
                                passageDateText = p.dateText,
                                passageTimeText = p.timeText,
                                concessionaire = p.concessionaire,
                                amount = p.amount,
                                previousReimbursed = false,
                                newReimbursed = true,
                                operationType = "BATCH",
                                changedAt = now
                            )
                        }
                        if (historyItems.isNotEmpty()) {
                            tollDao.insertReimbursementHistoryList(historyItems)
                        }
                        TollBatchReimburseResult(
                            batchId = batchId,
                            batchCode = batch.batchCode,
                            updatedCount = updatedRows,
                            updatedAmount = pendingAmount
                        )
                    }
                    Result.success(result)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override suspend fun deleteTollEntry(entryId: Long): Result<Unit> =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val existing = tollDao.getEntryById(entryId)
                    database.withTransaction {
                        tollDao.deleteEntryById(entryId)
                    }
                    if (existing?.entryOrigin == "MANUAL") {
                        existing.tripId?.let { RevenueRepositoryImpl(database).syncTripReimbursements(it) }
                    } else {
                        TripRepositoryImpl(database).reassociateTollsRetroactively()
                    }
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override suspend fun deleteTollBatch(batchId: Long): Result<Unit> =
        writeMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    val batch = tollDao.getBatchById(batchId)
                    database.withTransaction {
                        tollDao.deleteBatchById(batchId)
                    }
                    if (batch != null && batch.storedPdfPath.isNotBlank()) {
                        runCatching {
                            val file = File(batch.storedPdfPath)
                            if (file.exists()) file.delete()
                        }
                    }
                    TripRepositoryImpl(database).reassociateTollsRetroactively()
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override fun cleanupTempFiles(drafts: List<TollImportDocumentDraft>) {
        drafts.forEach { draft ->
            if (draft.tempCachedPdfPath.isNotBlank()) {
                runCatching {
                    val file = File(draft.tempCachedPdfPath)
                    if (file.exists()) file.delete()
                }
            }
        }
    }

    override fun cleanupOcrTempFiles() {
        TollTicketOcrProcessor.cleanupAllTempOcrFiles(context)
    }

    override fun resolveStoredPdfUri(batch: TollImportBatchEntity): Uri? {
        if (batch.storedPdfPath.isBlank()) return null
        val file = File(batch.storedPdfPath)
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }.getOrNull()
    }

    private fun formatWeekLabel(startMs: Long, endMs: Long): String {
        val shortFmt = SimpleDateFormat("dd/MM", localeBr)
        val fullFmt = SimpleDateFormat("dd/MM/yyyy", localeBr)
        val s = shortFmt.format(Date(startMs))
        val e = fullFmt.format(Date(endMs))
        return if (s == e.take(5)) "Sem. $e" else "Sem. $s – $e"
    }
}
