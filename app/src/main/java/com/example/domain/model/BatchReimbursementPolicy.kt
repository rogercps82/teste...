package com.example.domain.model

import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.TripEntryEntity
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Resultado consolidado da operação transacional de recebimento em lote.
 */
data class BatchPaymentResult(
    val processedCount: Int,
    val skippedCount: Int,
    val totalPaidAmount: Double
)

/**
 * Política centralizada de elegibilidade e cálculo exato de saldo pendente para
 * recebimento em lote de reembolsos (KM e Pedágio), compartilhada entre UI, ViewModels
 * e camada de persistência transacional.
 */
object BatchReimbursementPolicy {

    const val MIN_PENDING_THRESHOLD: Double = 0.01

    val REIMBURSEMENT_CATEGORIES: Set<String> = setOf(
        "KM_REIMBURSEMENT",
        "TOLL_REIMBURSEMENT"
    )

    fun isReimbursementCategory(category: String): Boolean =
        category in REIMBURSEMENT_CATEGORIES

    fun isPersonalTrip(trip: TripEntryEntity?): Boolean =
        trip != null && !trip.purpose.equals("TRABALHO", ignoreCase = true)

    /**
     * Calcula o saldo efetivamente pendente com precisão decimal em centavos,
     * preservando recebimentos parciais já persistidos.
     */
    fun pendingAmount(
        revenue: RevenueEntryEntity,
        actualPaymentsSum: Double? = null
    ): Double {
        if (revenue.deletedAt != null) return 0.0
        if (revenue.status == "CANCELADA" || revenue.status == "RECEBIDA") return 0.0
        if (!revenue.totalAmount.isFinite() || revenue.totalAmount <= 0.001) return 0.0

        val persistedReceived = if (actualPaymentsSum != null && actualPaymentsSum.isFinite()) {
            maxOf(actualPaymentsSum, revenue.receivedAmount.coerceAtLeast(0.0))
        } else {
            revenue.receivedAmount.coerceAtLeast(0.0)
        }

        val pendingBd = BigDecimal.valueOf(revenue.totalAmount)
            .subtract(BigDecimal.valueOf(persistedReceived))
            .setScale(2, RoundingMode.HALF_UP)

        val pending = pendingBd.toDouble()
        return if (pending > MIN_PENDING_THRESHOLD) pending else 0.0
    }

    /**
     * Regra única de elegibilidade:
     * - Apenas registros ativos (não excluídos, não CANCELADA, não RECEBIDA).
     * - Nunca registros vinculados a deslocamentos PESSOAIS.
     * - Saldo efetivamente pendente > R$ 0,01.
     */
    fun isEligibleForBatchReceipt(
        revenue: RevenueEntryEntity,
        linkedTrip: TripEntryEntity? = null,
        actualPaymentsSum: Double? = null,
        requireReimbursementCategory: Boolean = false
    ): Boolean {
        if (requireReimbursementCategory && !isReimbursementCategory(revenue.category)) {
            return false
        }
        if (isPersonalTrip(linkedTrip)) {
            return false
        }
        return pendingAmount(revenue, actualPaymentsSum) > MIN_PENDING_THRESHOLD
    }

    /**
     * Soma exata em centavos (via BigDecimal) dos saldos pendentes de todos os itens
     * elegíveis selecionados.
     */
    fun sumSelectedPendingAmount(
        revenues: List<RevenueEntryEntity>,
        selectedIds: Set<Long>,
        tripsById: Map<Long, TripEntryEntity> = emptyMap(),
        requireReimbursementCategory: Boolean = false
    ): Double {
        if (selectedIds.isEmpty()) return 0.0
        var total = BigDecimal.ZERO
        for (rev in revenues) {
            if (rev.id !in selectedIds) continue
            val linkedTrip = rev.tripId?.let { tripsById[it] }
            if (!isEligibleForBatchReceipt(rev, linkedTrip, requireReimbursementCategory = requireReimbursementCategory)) {
                continue
            }
            val pending = pendingAmount(rev)
            if (pending > MIN_PENDING_THRESHOLD) {
                total = total.add(BigDecimal.valueOf(pending))
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP).toDouble()
    }
}
