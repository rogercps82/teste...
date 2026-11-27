package com.example.data.repository

import androidx.room.withTransaction
import com.example.adx.AdxCanonicalJson
import com.example.adx.AdxMutationEvent
import com.example.adx.AdxOutboxRecorder
import com.example.adx.AdxProtocol
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.TollAssociationStatus
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.domain.model.BatchPaymentResult
import com.example.domain.model.BatchReimbursementPolicy
import com.example.domain.repository.RevenueRepository
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

class RevenueRepositoryImpl(private val database: AutovexDatabase) : RevenueRepository {
    private val revenueDao = database.revenueDao()
    private val tripDao = database.tripDao()
    private val tollDao = database.tollDao()

    override fun getAllRevenues(): Flow<List<RevenueEntryEntity>> = revenueDao.getAllRevenues()

    override suspend fun getAllRevenuesSync(): List<RevenueEntryEntity> = revenueDao.getAllRevenuesListSync()

    override suspend fun getRevenueById(id: Long): RevenueEntryEntity? = revenueDao.getRevenueById(id)

    override suspend fun saveManualRevenue(
        id: Long?,
        category: String,
        description: String,
        totalAmount: Double,
        referenceDate: Long,
        payer: String,
        notes: String
    ): Result<Long> {
        return try {
            if (description.isBlank()) {
                return Result.failure(IllegalArgumentException("A descrição da receita é obrigatória."))
            }
            if (!totalAmount.isFinite() || totalAmount <= 0.0) {
                return Result.failure(IllegalArgumentException("O valor total deve ser maior que zero."))
            }

            val savedId = database.withTransaction {
                val existing = id?.let { revenueDao.getRevenueById(it) }
                val existingPayments = id?.let { revenueDao.getPaymentsForRevenueSync(it) } ?: emptyList()
                val paymentSum = if (existingPayments.isNotEmpty()) existingPayments.sumOf { it.amount } else (existing?.receivedAmount ?: 0.0)
                val received = maxOf(paymentSum, existing?.receivedAmount ?: 0.0)
                val status = when {
                    received <= 0.001 -> if (existing?.requestedAt != null || !existing?.requestBatchCode.isNullOrBlank()) "SOLICITADO" else "PENDENTE"
                    received + 0.001 < totalAmount -> "PARCIALMENTE_RECEBIDA"
                    else -> "RECEBIDA"
                }

                val now = System.currentTimeMillis()
                val entry = RevenueEntryEntity(
                    id = id ?: 0L,
                    vehicleId = 1L,
                    category = category.ifBlank { "MANUAL_REVENUE" },
                    description = description.trim(),
                    totalAmount = totalAmount,
                    receivedAmount = received,
                    status = status,
                    referenceDate = referenceDate,
                    payer = payer.trim(),
                    notes = notes.trim(),
                    tripId = existing?.tripId,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    syncUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                        ?: if (id != null && id > 0L) {
                            SyncUuidGenerator.deterministicUuidV5("revenue_entries", id)
                        } else {
                            SyncUuidGenerator.newUuid()
                        },
                    requestedAt = existing?.requestedAt,
                    requestedAmount = existing?.requestedAmount,
                    requestBatchCode = existing?.requestBatchCode,
                    deletedAt = existing?.deletedAt
                )

                val persistedId = revenueDao.insertRevenue(entry)
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_REVENUE_SAVE",
                    entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                    entitySyncUuid = entry.syncUuid,
                    operation = if (existing == null) AdxProtocol.OP_CREATE else AdxProtocol.OP_UPDATE,
                    payloadJson = revenuePayload(entry),
                    timestampMillis = now
                )
                persistedId
            }
            Result.success(savedId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recordPayment(
        revenueId: Long,
        amount: Double,
        paymentDate: Long,
        notes: String
    ): Result<Unit> {
        return try {
            if (!amount.isFinite() || amount <= 0.0) {
                return Result.failure(IllegalArgumentException("O valor do pagamento deve ser maior que zero."))
            }

            database.withTransaction {
                val revenue = revenueDao.getRevenueById(revenueId)
                    ?: throw IllegalArgumentException("Receita não encontrada.")
                if (revenue.status == "CANCELADA" || revenue.deletedAt != null) {
                    throw IllegalStateException("Não é possível registrar recebimento em lançamento cancelado.")
                }

                val now = System.currentTimeMillis()
                val txEvents = mutableListOf<AdxMutationEvent>()
                applyPaymentInCurrentTx(
                    revenue = revenue,
                    amount = amount,
                    paymentDate = paymentDate,
                    notes = notes,
                    now = now,
                    txEvents = txEvents
                )

                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_REVENUE_PAYMENT",
                    events = txEvents,
                    timestampMillis = now
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recordBatchPayments(
        revenueIds: List<Long>,
        paymentDate: Long,
        notes: String
    ): Result<BatchPaymentResult> {
        return try {
            val uniqueIds = revenueIds.distinct()
            if (uniqueIds.isEmpty()) {
                return Result.failure(IllegalArgumentException("Selecione ao menos um reembolso pendente."))
            }

            val normalizedNotes = notes.trim().ifBlank { "Recebimento em lote" }

            val batchResult = database.withTransaction {
                val now = System.currentTimeMillis()
                val txEvents = mutableListOf<AdxMutationEvent>()
                var processedCount = 0
                var skippedCount = 0
                var totalPaid = BigDecimal.ZERO

                for (revenueId in uniqueIds) {
                    val revenue = revenueDao.getRevenueById(revenueId)
                    if (revenue == null) {
                        skippedCount++
                        continue
                    }

                    val linkedTrip = revenue.tripId?.let { tripDao.getByIdSync(it) }
                    val existingPaymentsSum = revenueDao.getPaymentsForRevenueSync(revenueId).sumOf { it.amount }

                    if (!BatchReimbursementPolicy.isEligibleForBatchReceipt(
                            revenue = revenue,
                            linkedTrip = linkedTrip,
                            actualPaymentsSum = existingPaymentsSum
                        )
                    ) {
                        skippedCount++
                        continue
                    }

                    val pendingAmount = BatchReimbursementPolicy.pendingAmount(
                        revenue = revenue,
                        actualPaymentsSum = existingPaymentsSum
                    )
                    if (pendingAmount <= BatchReimbursementPolicy.MIN_PENDING_THRESHOLD) {
                        skippedCount++
                        continue
                    }

                    applyPaymentInCurrentTx(
                        revenue = revenue,
                        amount = pendingAmount,
                        paymentDate = paymentDate,
                        notes = normalizedNotes,
                        now = now,
                        txEvents = txEvents
                    )

                    processedCount++
                    totalPaid = totalPaid.add(BigDecimal.valueOf(pendingAmount))
                }

                if (processedCount == 0) {
                    throw IllegalStateException("Nenhum reembolso selecionado possui saldo pendente elegível para recebimento.")
                }

                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_REVENUE_PAYMENT",
                    events = txEvents,
                    timestampMillis = now
                )

                BatchPaymentResult(
                    processedCount = processedCount,
                    skippedCount = skippedCount,
                    totalPaidAmount = totalPaid.setScale(2, RoundingMode.HALF_UP).toDouble()
                )
            }

            Result.success(batchResult)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Núcleo único de baixa de recebimento compartilhado entre o recebimento individual
     * e o recebimento em lote, sempre executado dentro de uma transação Room ativa.
     */
    private suspend fun applyPaymentInCurrentTx(
        revenue: RevenueEntryEntity,
        amount: Double,
        paymentDate: Long,
        notes: String,
        now: Long,
        txEvents: MutableList<AdxMutationEvent>
    ) {
        val payment = RevenuePaymentEntity(
            revenueId = revenue.id,
            amount = amount,
            paymentDate = paymentDate,
            notes = notes.trim(),
            syncUuid = SyncUuidGenerator.newUuid(),
            createdAt = now,
            updatedAt = now,
            deletedAt = null
        )
        revenueDao.insertPayment(payment)
        txEvents.add(
            AdxMutationEvent(
                entityType = AdxProtocol.ENTITY_REVENUE_PAYMENTS,
                entitySyncUuid = payment.syncUuid,
                operation = AdxProtocol.OP_CREATE,
                payloadJson = paymentPayload(payment)
            )
        )

        val allPayments = revenueDao.getPaymentsForRevenueSync(revenue.id)
        val finalReceived = allPayments.sumOf { it.amount }

        val status = when {
            finalReceived <= 0.001 -> if (revenue.requestedAt != null || !revenue.requestBatchCode.isNullOrBlank()) "SOLICITADO" else "PENDENTE"
            revenue.totalAmount > 0.0 && finalReceived + 0.001 < revenue.totalAmount -> "PARCIALMENTE_RECEBIDA"
            else -> "RECEBIDA"
        }

        val updatedRevenue = revenue.copy(
            receivedAmount = finalReceived,
            status = status,
            updatedAt = now
        )
        revenueDao.updateRevenue(updatedRevenue)
        txEvents.add(
            AdxMutationEvent(
                entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                entitySyncUuid = updatedRevenue.syncUuid,
                operation = AdxProtocol.OP_UPDATE,
                payloadJson = revenuePayload(updatedRevenue)
            )
        )

        if (revenue.category == "TOLL_REIMBURSEMENT" && status == "RECEBIDA" && revenue.tripId != null) {
            val allTolls = tollDao.getAllEntriesListSync()
            val associatedTolls = allTolls.filter {
                it.tripId == revenue.tripId &&
                    it.isReimbursable &&
                    it.associationStatus == TollAssociationStatus.ASSOCIATED
            }
            for (toll in associatedTolls) {
                if (!toll.isReimbursed) {
                    val updatedToll = toll.copy(
                        isReimbursed = true,
                        reimbursedAt = paymentDate,
                        updatedAt = now
                    )
                    tollDao.updateEntry(updatedToll)
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            entitySyncUuid = updatedToll.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = AdxCanonicalJson.obj {
                                put("syncUuid", updatedToll.syncUuid)
                                put("isReimbursed", true)
                                put("reimbursedAt", paymentDate)
                                put("updatedAt", now)
                            }
                        )
                    )
                    val historyItem = TollReimbursementHistoryEntity(
                        vehicleId = toll.vehicleId,
                        batchId = toll.batchId,
                        tollEntryId = toll.id,
                        batchCode = toll.batchCode.ifBlank { "TRIP-${revenue.tripId}" },
                        sourcePdfName = toll.sourcePdfName.ifBlank { "TripSync" },
                        passageDateText = toll.dateText,
                        passageTimeText = toll.timeText,
                        concessionaire = toll.concessionaire,
                        amount = toll.amount,
                        previousReimbursed = false,
                        newReimbursed = true,
                        operationType = "REVENUE_PAYMENT_SYNC",
                        changedAt = now,
                        updatedAt = now
                    )
                    tollDao.insertReimbursementHistory(historyItem)
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY,
                            entitySyncUuid = historyItem.syncUuid,
                            operation = AdxProtocol.OP_CREATE,
                            payloadJson = AdxCanonicalJson.obj {
                                put("syncUuid", historyItem.syncUuid)
                                putCents("amountCents", historyItem.amount)
                                put("newReimbursed", true)
                                put("operationType", historyItem.operationType)
                                put("changedAt", now)
                            }
                        )
                    )
                }
            }
        }
    }

    override suspend fun requestReimbursement(
        revenueId: Long,
        requestedAmount: Double,
        requestBatchCode: String,
        requestedAt: Long
    ): Result<Unit> {
        return try {
            database.withTransaction {
                val revenue = revenueDao.getRevenueById(revenueId)
                    ?: throw IllegalArgumentException("Receita não encontrada.")

                val newStatus = when {
                    revenue.status == "RECEBIDA" -> "RECEBIDA"
                    revenue.status == "CANCELADA" -> "CANCELADA"
                    revenue.receivedAmount > 0.001 -> "PARCIALMENTE_RECEBIDA"
                    else -> "SOLICITADO"
                }

                val now = System.currentTimeMillis()
                val updated = revenue.copy(
                    requestedAt = requestedAt,
                    requestedAmount = requestedAmount,
                    requestBatchCode = requestBatchCode.trim(),
                    status = newStatus,
                    updatedAt = now
                )
                revenueDao.updateRevenue(updated)
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_REVENUE_REQUEST",
                    entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                    entitySyncUuid = updated.syncUuid,
                    operation = AdxProtocol.OP_UPDATE,
                    payloadJson = revenuePayload(updated),
                    timestampMillis = now
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun cancelRevenue(
        revenueId: Long,
        reason: String
    ): Result<Unit> {
        return try {
            database.withTransaction {
                val revenue = revenueDao.getRevenueById(revenueId)
                    ?: throw IllegalArgumentException("Receita não encontrada.")

                val cancelTag = "[Cancelada: ${reason.trim()}]"
                val newNotes = if (revenue.notes.contains("Cancelada")) revenue.notes else "${revenue.notes} $cancelTag".trim()

                val now = System.currentTimeMillis()
                val updated = revenue.copy(
                    status = "CANCELADA",
                    notes = newNotes,
                    updatedAt = now
                )
                revenueDao.updateRevenue(updated)
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_REVENUE_CANCEL",
                    entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                    entitySyncUuid = updated.syncUuid,
                    operation = AdxProtocol.OP_UPDATE,
                    payloadJson = revenuePayload(updated),
                    timestampMillis = now
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteRevenue(id: Long): Result<Unit> {
        return try {
            val revenue = revenueDao.getRevenueById(id)
                ?: return Result.success(Unit)
            val payments = revenueDao.getPaymentsForRevenueSync(id)

            // Se possuir pagamentos históricos, nunca exclui os lançamentos contábeis.
            if (payments.isNotEmpty() || revenue.receivedAmount > 0.0 || revenue.requestedAt != null) {
                cancelRevenue(id, "Exclusão solicitada para receita com histórico contábil. Marcada como cancelada.")
            } else {
                database.withTransaction {
                    val txEvents = mutableListOf<AdxMutationEvent>()
                    revenueDao.deletePaymentsForRevenue(id)
                    revenueDao.deleteRevenue(id)
                    if (revenue.syncUuid.isNotBlank()) {
                        txEvents.add(
                            AdxMutationEvent(
                                entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                entitySyncUuid = revenue.syncUuid,
                                operation = AdxProtocol.OP_DELETE
                            )
                        )
                    }
                    payments.forEach { p ->
                        if (p.syncUuid.isNotBlank()) {
                            txEvents.add(
                                AdxMutationEvent(
                                    entityType = AdxProtocol.ENTITY_REVENUE_PAYMENTS,
                                    entitySyncUuid = p.syncUuid,
                                    operation = AdxProtocol.OP_DELETE,
                                    parentEntityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                    parentSyncUuid = revenue.syncUuid,
                                    cascadeDepth = 1
                                )
                            )
                        }
                    }
                    if (txEvents.isNotEmpty()) {
                        AdxOutboxRecorder.recordMutationsInCurrentTx(
                            database = database,
                            txOrigin = "REPOSITORY_REVENUE_DELETE",
                            events = txEvents
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteRevenuesForTrip(tripId: Long): Result<Unit> {
        return try {
            database.withTransaction {
                val revenues = revenueDao.getRevenuesForTrip(tripId)
                val now = System.currentTimeMillis()
                val txEvents = mutableListOf<AdxMutationEvent>()
                for (rev in revenues) {
                    val payments = revenueDao.getPaymentsForRevenueSync(rev.id)
                    if (payments.isNotEmpty() || rev.receivedAmount > 0.0 || rev.requestedAt != null) {
                        val updated = rev.copy(
                            tripId = null,
                            notes = "${rev.notes} [Deslocamento ID $tripId excluído. Recebimentos históricos preservados]".trim(),
                            updatedAt = now
                        )
                        revenueDao.updateRevenue(updated)
                        txEvents.add(
                            AdxMutationEvent(
                                entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                entitySyncUuid = updated.syncUuid,
                                operation = AdxProtocol.OP_UPDATE,
                                payloadJson = revenuePayload(updated)
                            )
                        )
                    } else {
                        revenueDao.deletePaymentsForRevenue(rev.id)
                        revenueDao.deleteRevenue(rev.id)
                        if (rev.syncUuid.isNotBlank()) {
                            txEvents.add(
                                AdxMutationEvent(
                                    entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                    entitySyncUuid = rev.syncUuid,
                                    operation = AdxProtocol.OP_DELETE
                                )
                            )
                        }
                        payments.forEach { p ->
                            if (p.syncUuid.isNotBlank()) {
                                txEvents.add(
                                    AdxMutationEvent(
                                        entityType = AdxProtocol.ENTITY_REVENUE_PAYMENTS,
                                        entitySyncUuid = p.syncUuid,
                                        operation = AdxProtocol.OP_DELETE,
                                        parentEntityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                        parentSyncUuid = rev.syncUuid,
                                        cascadeDepth = 1
                                    )
                                )
                            }
                        }
                    }
                }
                if (txEvents.isNotEmpty()) {
                    AdxOutboxRecorder.recordMutationsInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_REVENUE_DELETE_FOR_TRIP",
                        events = txEvents,
                        timestampMillis = now
                    )
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deletePayment(paymentId: Long): Result<Unit> {
        return try {
            database.withTransaction {
                val payment = revenueDao.getPaymentById(paymentId)
                    ?: throw IllegalArgumentException("Pagamento não encontrado.")
                val now = System.currentTimeMillis()
                val txEvents = mutableListOf<AdxMutationEvent>()
                revenueDao.deletePayment(paymentId)
                if (payment.syncUuid.isNotBlank()) {
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_REVENUE_PAYMENTS,
                            entitySyncUuid = payment.syncUuid,
                            operation = AdxProtocol.OP_DELETE
                        )
                    )
                }

                val revenue = revenueDao.getRevenueById(payment.revenueId)
                if (revenue != null) {
                    val remaining = revenueDao.getPaymentsForRevenueSync(revenue.id)
                    val recalculatedReceived = remaining.sumOf { it.amount }.coerceAtLeast(0.0)
                    val status = when {
                        recalculatedReceived <= 0.001 -> {
                            if (revenue.requestedAt != null || !revenue.requestBatchCode.isNullOrBlank()) "SOLICITADO"
                            else "PENDENTE"
                        }
                        revenue.totalAmount > 0.0 && recalculatedReceived + 0.001 < revenue.totalAmount -> "PARCIALMENTE_RECEBIDA"
                        else -> "RECEBIDA"
                    }
                    val updatedRevenue = revenue.copy(
                        receivedAmount = recalculatedReceived,
                        status = status,
                        updatedAt = now
                    )
                    revenueDao.updateRevenue(updatedRevenue)
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            entitySyncUuid = updatedRevenue.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = revenuePayload(updatedRevenue)
                        )
                    )
                }
                if (txEvents.isNotEmpty()) {
                    AdxOutboxRecorder.recordMutationsInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_REVENUE_DELETE_PAYMENT",
                        events = txEvents,
                        timestampMillis = now
                    )
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getPaymentsForRevenue(revenueId: Long): Flow<List<RevenuePaymentEntity>> =
        revenueDao.getPaymentsForRevenue(revenueId)

    override fun getAllPayments(): Flow<List<RevenuePaymentEntity>> =
        revenueDao.getAllPayments()

    override suspend fun getAllPaymentsSync(): List<RevenuePaymentEntity> =
        revenueDao.getAllPaymentsSync()

    override suspend fun syncTripReimbursements(tripId: Long): Result<Unit> {
        return try {
            database.withTransaction {
                val trip = tripDao.getByIdSync(tripId) ?: return@withTransaction
                val existingRevenues = revenueDao.getRevenuesForTrip(tripId)
                val now = System.currentTimeMillis()
                val txEvents = mutableListOf<AdxMutationEvent>()

                if (trip.purpose != "TRABALHO" || trip.endOdometer == null) {
                    for (rev in existingRevenues) {
                        val payments = revenueDao.getPaymentsForRevenueSync(rev.id)
                        val paymentSum = if (payments.isNotEmpty()) payments.sumOf { it.amount } else rev.receivedAmount
                        val hasReceipts = payments.isNotEmpty() || paymentSum > 0.001 || rev.requestedAt != null

                        if (hasReceipts) {
                            val preservedNotes = if (!rev.notes.contains("Deslocamento alterado")) {
                                "${rev.notes} [Deslocamento alterado para Pessoal. Recebimentos históricos preservados]".trim()
                            } else rev.notes

                            val status = if (paymentSum > 0.001) "RECEBIDA" else "CANCELADA"
                            val updated = rev.copy(
                                totalAmount = 0.0,
                                receivedAmount = paymentSum,
                                status = status,
                                notes = preservedNotes,
                                updatedAt = now
                            )
                            revenueDao.updateRevenue(updated)
                            txEvents.add(
                                AdxMutationEvent(
                                    entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                    entitySyncUuid = updated.syncUuid,
                                    operation = AdxProtocol.OP_UPDATE,
                                    payloadJson = revenuePayload(updated)
                                )
                            )
                        } else {
                            revenueDao.deletePaymentsForRevenue(rev.id)
                            revenueDao.deleteRevenue(rev.id)
                            if (rev.syncUuid.isNotBlank()) {
                                txEvents.add(
                                    AdxMutationEvent(
                                        entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                        entitySyncUuid = rev.syncUuid,
                                        operation = AdxProtocol.OP_DELETE
                                    )
                                )
                            }
                            payments.forEach { p ->
                                if (p.syncUuid.isNotBlank()) {
                                    txEvents.add(
                                        AdxMutationEvent(
                                            entityType = AdxProtocol.ENTITY_REVENUE_PAYMENTS,
                                            entitySyncUuid = p.syncUuid,
                                            operation = AdxProtocol.OP_DELETE,
                                            parentEntityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                            parentSyncUuid = rev.syncUuid,
                                            cascadeDepth = 1
                                        )
                                    )
                                }
                            }
                        }
                    }
                    if (txEvents.isNotEmpty()) {
                        AdxOutboxRecorder.recordMutationsInCurrentTx(
                            database = database,
                            txOrigin = "REPOSITORY_REVENUE_SYNC_TRIP",
                            events = txEvents,
                            timestampMillis = now
                        )
                    }
                    return@withTransaction
                }

                val distance = (trip.endOdometer - trip.startOdometer).coerceAtLeast(0.0)
                val kmAmount = distance * trip.ratePerKm

                // 1. Reembolso de KM
                val kmRevExisting = existingRevenues.find { it.category == "KM_REIMBURSEMENT" }
                if (kmRevExisting != null) {
                    val payments = revenueDao.getPaymentsForRevenueSync(kmRevExisting.id)
                    val paymentSum = if (payments.isNotEmpty()) payments.sumOf { it.amount } else kmRevExisting.receivedAmount
                    val preservedReceived = maxOf(paymentSum, kmRevExisting.receivedAmount)

                    val status = when {
                        preservedReceived <= 0.001 -> {
                            if (kmRevExisting.requestedAt != null || !kmRevExisting.requestBatchCode.isNullOrBlank()) "SOLICITADO"
                            else "PENDENTE"
                        }
                        kmAmount > 0.0 && preservedReceived + 0.001 < kmAmount -> "PARCIALMENTE_RECEBIDA"
                        else -> "RECEBIDA"
                    }

                    val divergenceTag = if (preservedReceived > kmAmount + 0.01) {
                        val diffStr = String.format(Locale.US, "%.2f", preservedReceived)
                        val kmStr = String.format(Locale.US, "%.2f", kmAmount)
                        " [Divergência: recebido R$ $diffStr excede devido R$ $kmStr]"
                    } else ""
                    val updatedNotes = if (divergenceTag.isNotBlank() && !kmRevExisting.notes.contains("Divergência")) {
                        (kmRevExisting.notes + divergenceTag).trim()
                    } else kmRevExisting.notes

                    val updatedKm = kmRevExisting.copy(
                        description = "Reembolso KM: ${trip.origin} ➔ ${trip.destination} (${String.format(Locale.US, "%.1f", distance)} km)",
                        totalAmount = kmAmount,
                        receivedAmount = preservedReceived,
                        status = status,
                        referenceDate = trip.startTimestamp,
                        notes = updatedNotes,
                        updatedAt = now
                    )
                    revenueDao.updateRevenue(updatedKm)
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            entitySyncUuid = updatedKm.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = revenuePayload(updatedKm)
                        )
                    )
                } else if (kmAmount > 0.0) {
                    val createdKm = RevenueEntryEntity(
                        vehicleId = trip.vehicleId,
                        category = "KM_REIMBURSEMENT",
                        description = "Reembolso KM: ${trip.origin} ➔ ${trip.destination} (${String.format(Locale.US, "%.1f", distance)} km)",
                        totalAmount = kmAmount,
                        receivedAmount = 0.0,
                        status = "PENDENTE",
                        referenceDate = trip.startTimestamp,
                        payer = "Empresa / Contratante",
                        notes = "Gerado automaticamente pelo Módulo Viagens",
                        tripId = trip.id,
                        createdAt = now,
                        updatedAt = now
                    )
                    revenueDao.insertRevenue(createdKm)
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            entitySyncUuid = createdKm.syncUuid,
                            operation = AdxProtocol.OP_CREATE,
                            payloadJson = revenuePayload(createdKm)
                        )
                    )
                }

                // 2. Reembolso de Pedágios
                val allTolls = tollDao.getAllEntriesListSync()
                val eligibleTolls = allTolls.filter {
                    it.tripId == trip.id &&
                        it.isReimbursable &&
                        it.associationStatus == TollAssociationStatus.ASSOCIATED
                }
                val tollTotalAmount = eligibleTolls.sumOf { it.amount }

                val tollRevExisting = existingRevenues.find { it.category == "TOLL_REIMBURSEMENT" }
                if (tollRevExisting != null) {
                    val payments = revenueDao.getPaymentsForRevenueSync(tollRevExisting.id)
                    val paymentSum = if (payments.isNotEmpty()) payments.sumOf { it.amount } else tollRevExisting.receivedAmount
                    val preservedReceived = maxOf(paymentSum, tollRevExisting.receivedAmount)
                    val hasReceipts = payments.isNotEmpty() || preservedReceived > 0.001 || tollRevExisting.requestedAt != null

                    if (tollTotalAmount <= 0.0 && !hasReceipts) {
                        revenueDao.deletePaymentsForRevenue(tollRevExisting.id)
                        revenueDao.deleteRevenue(tollRevExisting.id)
                        if (tollRevExisting.syncUuid.isNotBlank()) {
                            txEvents.add(
                                AdxMutationEvent(
                                    entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                    entitySyncUuid = tollRevExisting.syncUuid,
                                    operation = AdxProtocol.OP_DELETE
                                )
                            )
                        }
                    } else {
                        val status = when {
                            preservedReceived <= 0.001 -> {
                                if (tollRevExisting.requestedAt != null || !tollRevExisting.requestBatchCode.isNullOrBlank()) "SOLICITADO"
                                else "PENDENTE"
                            }
                            tollTotalAmount > 0.0 && preservedReceived + 0.001 < tollTotalAmount -> "PARCIALMENTE_RECEBIDA"
                            else -> "RECEBIDA"
                        }

                        val divergenceTag = if (preservedReceived > tollTotalAmount + 0.01) {
                            val diffStr = String.format(Locale.US, "%.2f", preservedReceived)
                            val tollStr = String.format(Locale.US, "%.2f", tollTotalAmount)
                            " [Divergência: recebido R$ $diffStr excede devido R$ $tollStr]"
                        } else ""
                        val updatedNotes = if (divergenceTag.isNotBlank() && !tollRevExisting.notes.contains("Divergência")) {
                            (tollRevExisting.notes + divergenceTag).trim()
                        } else tollRevExisting.notes

                        val updatedTollRev = tollRevExisting.copy(
                            description = "Reembolso Pedágios: ${trip.origin} ➔ ${trip.destination} (${eligibleTolls.size} passagens)",
                            totalAmount = tollTotalAmount,
                            receivedAmount = preservedReceived,
                            status = status,
                            referenceDate = trip.startTimestamp,
                            notes = updatedNotes,
                            updatedAt = now
                        )
                        revenueDao.updateRevenue(updatedTollRev)
                        txEvents.add(
                            AdxMutationEvent(
                                entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                                entitySyncUuid = updatedTollRev.syncUuid,
                                operation = AdxProtocol.OP_UPDATE,
                                payloadJson = revenuePayload(updatedTollRev)
                            )
                        )
                    }
                } else if (tollTotalAmount > 0.0) {
                    val createdTollRev = RevenueEntryEntity(
                        vehicleId = trip.vehicleId,
                        category = "TOLL_REIMBURSEMENT",
                        description = "Reembolso Pedágios: ${trip.origin} ➔ ${trip.destination} (${eligibleTolls.size} passagens)",
                        totalAmount = tollTotalAmount,
                        receivedAmount = 0.0,
                        status = "PENDENTE",
                        referenceDate = trip.startTimestamp,
                        payer = "Empresa / Contratante",
                        notes = "Gerado automaticamente por passagens de pedágio vinculadas",
                        tripId = trip.id,
                        createdAt = now,
                        updatedAt = now
                    )
                    revenueDao.insertRevenue(createdTollRev)
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            entitySyncUuid = createdTollRev.syncUuid,
                            operation = AdxProtocol.OP_CREATE,
                            payloadJson = revenuePayload(createdTollRev)
                        )
                    )
                }

                if (txEvents.isNotEmpty()) {
                    AdxOutboxRecorder.recordMutationsInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_REVENUE_SYNC_TRIP",
                        events = txEvents,
                        timestampMillis = now
                    )
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun revenuePayload(entry: RevenueEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", entry.syncUuid)
        put("category", entry.category)
        putCents("totalAmountCents", entry.totalAmount)
        putCents("receivedAmountCents", entry.receivedAmount)
        put("status", entry.status)
        put("requestedAt", entry.requestedAt)
        putCents("requestedAmountCents", entry.requestedAmount)
        put("updatedAt", entry.updatedAt)
    }

    private fun paymentPayload(payment: RevenuePaymentEntity) = AdxCanonicalJson.obj {
        put("syncUuid", payment.syncUuid)
        putCents("amountCents", payment.amount)
        put("paymentDate", payment.paymentDate)
        put("updatedAt", payment.updatedAt)
    }
}
