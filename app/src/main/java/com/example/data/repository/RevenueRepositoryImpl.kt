package com.example.data.repository

import com.example.database.AutovexDatabase
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.domain.repository.RevenueRepository
import kotlinx.coroutines.flow.Flow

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

            val existing = id?.let { revenueDao.getRevenueById(it) }
            val received = existing?.receivedAmount ?: 0.0
            val status = when {
                received <= 0.0 -> "PENDENTE"
                received < totalAmount -> "PARCIALMENTE_RECEBIDA"
                else -> "RECEBIDA"
            }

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
                updatedAt = System.currentTimeMillis()
            )

            val savedId = revenueDao.insertRevenue(entry)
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
            val revenue = revenueDao.getRevenueById(revenueId)
                ?: return Result.failure(IllegalArgumentException("Receita não encontrada."))
            if (!amount.isFinite() || amount <= 0.0) {
                return Result.failure(IllegalArgumentException("O valor do pagamento deve ser maior que zero."))
            }

            val newReceived = revenue.receivedAmount + amount
            if (newReceived > revenue.totalAmount + 0.01) {
                return Result.failure(IllegalArgumentException("O valor recebido (R$ ${String.format("%.2f", newReceived)}) não pode ultrapassar o valor total previsto (R$ ${String.format("%.2f", revenue.totalAmount)})."))
            }

            val payment = RevenuePaymentEntity(
                revenueId = revenueId,
                amount = amount,
                paymentDate = paymentDate,
                notes = notes.trim()
            )
            revenueDao.insertPayment(payment)

            val finalReceived = newReceived.coerceAtMost(revenue.totalAmount)
            val status = when {
                finalReceived <= 0.0 -> "PENDENTE"
                finalReceived < revenue.totalAmount -> "PARCIALMENTE_RECEBIDA"
                else -> "RECEBIDA"
            }

            val updatedRevenue = revenue.copy(
                receivedAmount = finalReceived,
                status = status,
                updatedAt = System.currentTimeMillis()
            )
            revenueDao.updateRevenue(updatedRevenue)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteRevenue(id: Long): Result<Unit> {
        return try {
            revenueDao.deletePaymentsForRevenue(id)
            revenueDao.deleteRevenue(id)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteRevenuesForTrip(tripId: Long): Result<Unit> {
        return try {
            val revenues = revenueDao.getRevenuesForTrip(tripId)
            revenues.forEach { rev ->
                revenueDao.deletePaymentsForRevenue(rev.id)
                revenueDao.deleteRevenue(rev.id)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deletePayment(paymentId: Long): Result<Unit> {
        return try {
            val payment = revenueDao.getPaymentById(paymentId)
                ?: return Result.failure(IllegalArgumentException("Pagamento não encontrado."))
            revenueDao.deletePayment(paymentId)

            val revenue = revenueDao.getRevenueById(payment.revenueId)
            if (revenue != null) {
                val remaining = revenueDao.getPaymentsForRevenueSync(revenue.id)
                val recalculatedReceived = remaining.sumOf { it.amount }
                    .coerceAtLeast(0.0)
                    .coerceAtMost(revenue.totalAmount)
                val status = when {
                    recalculatedReceived <= 0.001 -> "PENDENTE"
                    recalculatedReceived + 0.01 < revenue.totalAmount -> "PARCIALMENTE_RECEBIDA"
                    else -> "RECEBIDA"
                }
                revenueDao.updateRevenue(
                    revenue.copy(
                        receivedAmount = recalculatedReceived,
                        status = status,
                        updatedAt = System.currentTimeMillis()
                    )
                )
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
            val trip = tripDao.getByIdSync(tripId) ?: return Result.success(Unit)
            val existingRevenues = revenueDao.getRevenuesForTrip(tripId)

            if (trip.purpose != "TRABALHO" || trip.endOdometer == null) {
                // Remove professional revenues if trip is personal or incomplete
                for (rev in existingRevenues) {
                    revenueDao.deletePaymentsForRevenue(rev.id)
                    revenueDao.deleteRevenue(rev.id)
                }
                return Result.success(Unit)
            }

            val distance = (trip.endOdometer - trip.startOdometer).coerceAtLeast(0.0)
            val kmAmount = distance * trip.ratePerKm

            // 1. KM Reimbursement Revenue
            val kmRevExisting = existingRevenues.find { it.category == "KM_REIMBURSEMENT" }
            if (kmAmount > 0.0) {
                if (kmRevExisting != null) {
                    val clampedReceived = kmRevExisting.receivedAmount.coerceAtLeast(0.0).coerceAtMost(kmAmount)
                    val status = when {
                        clampedReceived <= 0.001 -> "PENDENTE"
                        clampedReceived + 0.01 < kmAmount -> "PARCIALMENTE_RECEBIDA"
                        else -> "RECEBIDA"
                    }
                    revenueDao.updateRevenue(
                        kmRevExisting.copy(
                            description = "Reembolso KM: ${trip.origin} ➔ ${trip.destination} (${String.format("%.1f", distance)} km)",
                            totalAmount = kmAmount,
                            receivedAmount = clampedReceived,
                            status = status,
                            referenceDate = trip.startTimestamp,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else {
                    revenueDao.insertRevenue(
                        RevenueEntryEntity(
                            vehicleId = trip.vehicleId,
                            category = "KM_REIMBURSEMENT",
                            description = "Reembolso KM: ${trip.origin} ➔ ${trip.destination} (${String.format("%.1f", distance)} km)",
                            totalAmount = kmAmount,
                            receivedAmount = 0.0,
                            status = "PENDENTE",
                            referenceDate = trip.startTimestamp,
                            payer = "Empresa / Contratante",
                            notes = "Gerado automaticamente pelo Módulo Viagens",
                            tripId = trip.id
                        )
                    )
                }
            } else if (kmRevExisting != null) {
                revenueDao.deletePaymentsForRevenue(kmRevExisting.id)
                revenueDao.deleteRevenue(kmRevExisting.id)
            }

            // 2. Toll Reimbursement Revenue (find associated reimbursable tolls for this trip)
            val allTolls = tollDao.getAllEntriesListSync()
            val tripTolls = allTolls.filter { it.tripId == trip.id && it.isReimbursable }
            val tollTotalAmount = tripTolls.sumOf { it.amount }

            val tollRevExisting = existingRevenues.find { it.category == "TOLL_REIMBURSEMENT" }
            if (tollTotalAmount > 0.0) {
                if (tollRevExisting != null) {
                    val clampedReceived = tollRevExisting.receivedAmount.coerceAtLeast(0.0).coerceAtMost(tollTotalAmount)
                    val status = when {
                        clampedReceived <= 0.001 -> "PENDENTE"
                        clampedReceived + 0.01 < tollTotalAmount -> "PARCIALMENTE_RECEBIDA"
                        else -> "RECEBIDA"
                    }
                    revenueDao.updateRevenue(
                        tollRevExisting.copy(
                            description = "Reembolso Pedágios: ${trip.origin} ➔ ${trip.destination} (${tripTolls.size} passagens)",
                            totalAmount = tollTotalAmount,
                            receivedAmount = clampedReceived,
                            status = status,
                            referenceDate = trip.startTimestamp,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else {
                    revenueDao.insertRevenue(
                        RevenueEntryEntity(
                            vehicleId = trip.vehicleId,
                            category = "TOLL_REIMBURSEMENT",
                            description = "Reembolso Pedágios: ${trip.origin} ➔ ${trip.destination} (${tripTolls.size} passagens)",
                            totalAmount = tollTotalAmount,
                            receivedAmount = 0.0,
                            status = "PENDENTE",
                            referenceDate = trip.startTimestamp,
                            payer = "Empresa / Contratante",
                            notes = "Gerado automaticamente por passagens de pedágio vinculadas",
                            tripId = trip.id
                        )
                    )
                }
            } else if (tollRevExisting != null) {
                revenueDao.deletePaymentsForRevenue(tollRevExisting.id)
                revenueDao.deleteRevenue(tollRevExisting.id)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
