package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class RealCostPeriodFilter(val label: String) {
    ALL("Todo histórico"),
    LAST_30_DAYS("30 dias"),
    LAST_90_DAYS("90 dias"),
    LAST_180_DAYS("180 dias"),
    CURRENT_YEAR("Ano atual"),
    CUSTOM("Personalizado")
}

enum class CostCategoryGroup(val label: String) {
    FUEL("Combustível"),
    MAINTENANCE("Manutenção e Serviços"),
    OTHER("Outras Despesas")
}

data class CostCategorySlice(
    val key: String,
    val label: String,
    val amount: Double,
    val sharePercent: Double,
    val entriesCount: Int,
    val group: CostCategoryGroup
)

enum class UnassociatedReason(val label: String) {
    NO_RELIABLE_ODOMETER_IN_PERIOD("Período sem distância compatível apurada (< 2 leituras de odômetro)"),
    BEFORE_FIRST_ODOMETER("Anterior à primeira leitura de odômetro no recorte"),
    AFTER_LAST_ODOMETER("Posterior à última leitura de odômetro no recorte"),
    PENDING_PAYMENT("Lançamento financeiro pendente (ainda não pago)"),
    INCOMPLETE_MAINTENANCE("Serviço de manutenção ainda não concluído")
}

data class UnassociatedExpenseItem(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val amount: Double,
    val timestamp: Long,
    val isPaid: Boolean,
    val reason: UnassociatedReason
)

data class MonthlyCostEvolutionPoint(
    val monthKey: String,
    val label: String,
    val fuelPaid: Double,
    val preventiveMaintenancePaid: Double,
    val correctiveMaintenancePaid: Double,
    val otherServicesMaintenancePaid: Double,
    val otherManualPaid: Double,
    val totalPaid: Double,
    val cumulativePaid: Double,
    val monthDrivenKm: Double?,
    val monthCostPerKm: Double?
) {
    val totalMaintenancePaid: Double
        get() = preventiveMaintenancePaid + correctiveMaintenancePaid + otherServicesMaintenancePaid
}

data class RealCostPeriodComparison(
    val comparisonTitle: String,
    val currentTotalPaid: Double,
    val previousTotalPaid: Double,
    val deltaAmount: Double,
    val deltaPercent: Double?,
    val currentCostPerKm: Double?,
    val previousCostPerKm: Double?,
    val costPerKmDeltaPercent: Double?,
    val previousHasData: Boolean
)

data class RealCostAnalysisReport(
    val periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
    val periodLabel: String = RealCostPeriodFilter.ALL.label,
    val dateRange: ChartDateRange? = null,
    // 1. Acumulado desde o início confiável do histórico
    val accumulatedPaidTotal: Double = 0.0,
    val accumulatedAssociatedPaidTotal: Double = 0.0,
    val accumulatedDrivenKm: Double = 0.0,
    val accumulatedOdometerPointsCount: Int = 0,
    val accumulatedCostPerKm: Double? = null,
    val accumulatedPendingTotal: Double = 0.0,
    val accumulatedHasSufficientData: Boolean = false,
    val accumulatedInsufficientReason: String? = null,
    // 2. Custo no período selecionado e R$/km
    val periodTotalPaid: Double = 0.0,
    val periodAssociatedPaidTotal: Double = 0.0,
    val periodDrivenKm: Double = 0.0,
    val periodOdometerPointsCount: Int = 0,
    val periodCostPerKm: Double? = null,
    val periodHasSufficientData: Boolean = false,
    val periodInsufficientReason: String? = null,
    val periodFuelPaid: Double = 0.0,
    val periodMaintenancePaid: Double = 0.0,
    val periodPreventiveMaintenancePaid: Double = 0.0,
    val periodCorrectiveMaintenancePaid: Double = 0.0,
    val periodOtherServicesMaintenancePaid: Double = 0.0,
    val periodOtherManualPaid: Double = 0.0,
    val fuelSharePercent: Double = 0.0,
    val maintenanceSharePercent: Double = 0.0,
    val otherSharePercent: Double = 0.0,
    val granularCategories: List<CostCategorySlice> = emptyList(),
    val topCostCategory: CostCategorySlice? = null,
    // 3. Gastos sem associação segura à quilometragem e pendentes
    val unassociatedPaidTotal: Double = 0.0,
    val unassociatedPaidCount: Int = 0,
    val periodPendingTotal: Double = 0.0,
    val periodPendingCount: Int = 0,
    val unassociatedItems: List<UnassociatedExpenseItem> = emptyList(),
    // 4. Consolidação mensal e comparativo
    val monthlyEvolution: List<MonthlyCostEvolutionPoint> = emptyList(),
    val periodComparison: RealCostPeriodComparison? = null,
    // 5. Integridade e metodologia
    val linkedMaintenanceMirrorsExcludedCount: Int = 0,
    val methodologyNotes: List<String> = emptyList()
)

/**
 * Motor determinístico da Etapa 6: Custo Real do Veículo por Quilômetro.
 *
 * Princípios financeiros e estatísticos:
 * - Considera apenas valores efetivamente pagos (abastecimentos, manutenções concluídas e lançamentos financeiros pagos).
 * - Exclui integralmente lançamentos espelho (`linkedMaintenanceId != null`) e categoria legada de pedágio (`TOLL`/`PEDAGIO`),
 *   evitando qualquer dupla contagem.
 * - Separa explicitamente:
 *   1) Custo acumulado desde o início confiável do histórico;
 *   2) Custo por quilômetro no período selecionado (somente sobre gastos dentro de intervalo compatível de odômetro);
 *   3) Gastos pagos fora da janela de odômetro confiável ou lançamentos ainda pendentes.
 * - Nunca fabrica quilometragem nem exibe R$/km definitivo quando não houver distância compatível suficiente.
 */
object RealVehicleCostEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private val localeBr = Locale.forLanguageTag("pt-BR")

    private data class OdometerAnchor(
        val timestamp: Long,
        val odometer: Double
    )

    private data class PeriodWindowEval(
        val paidTotal: Double,
        val associatedPaidTotal: Double,
        val drivenKm: Double,
        val anchorsCount: Int,
        val costPerKm: Double?,
        val hasSufficientData: Boolean,
        val insufficientReason: String?,
        val minAnchorTs: Long?,
        val maxAnchorTs: Long?,
        val paidFuel: Double,
        val paidMaintenance: Double,
        val paidPreventive: Double,
        val paidCorrective: Double,
        val paidOtherServices: Double,
        val paidOtherManual: Double,
        val pendingTotal: Double,
        val pendingCount: Int,
        val unassociatedPaidTotal: Double,
        val unassociatedPaidCount: Int,
        val unassociatedItems: List<UnassociatedExpenseItem>,
        val granularCategories: List<CostCategorySlice>
    )

    fun evaluate(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>,
        periodFilter: RealCostPeriodFilter = RealCostPeriodFilter.ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): RealCostAnalysisReport {
        // Soft-deleted records remain in Room for synchronization/audit, but must never
        // contribute to live consumption, cost totals, odometer anchors, or category shares.
        val validFuel = fuelEntries.filter {
            it.deletedAt == null && it.totalPrice.isFinite() && it.totalPrice >= 0.0
        }
        val completedMaint = maintenanceEntries.filter {
            it.deletedAt == null && it.isCompleted && it.cost.isFinite() && it.cost >= 0.0
        }
        val incompleteMaint = maintenanceEntries.filter {
            it.deletedAt == null && !it.isCompleted && it.cost.isFinite() && it.cost > 0.0
        }

        val activeFinancial = financialEntries.filter { it.deletedAt == null }
        val linkedMirrorsCount = activeFinancial.count { it.linkedMaintenanceId != null }
        val pureManual = activeFinancial.filter { entry ->
            entry.linkedMaintenanceId == null &&
                !entry.category.equals("TOLL", ignoreCase = true) &&
                !entry.category.equals("PEDAGIO", ignoreCase = true) &&
                entry.amount.isFinite() &&
                entry.amount >= 0.0
        }

        // 1. Apuração acumulada global (desde o início confiável do histórico)
        val globalEval = evaluateWindow(
            fuelEntries = validFuel,
            completedMaint = completedMaint,
            incompleteMaint = incompleteMaint,
            pureManual = pureManual,
            range = null
        )

        // 2. Apuração do período selecionado
        val resolvedRange = resolveRange(periodFilter, customStartMs, customEndMs, nowMs)
        val periodEval = if (resolvedRange == null) {
            globalEval
        } else {
            evaluateWindow(
                fuelEntries = validFuel,
                completedMaint = completedMaint,
                incompleteMaint = incompleteMaint,
                pureManual = pureManual,
                range = resolvedRange
            )
        }

        val periodLabel = buildPeriodLabel(
            filter = periodFilter,
            range = resolvedRange,
            fuelEntries = validFuel,
            maintenanceEntries = completedMaint,
            financialEntries = pureManual
        )

        val totalPaidPeriod = periodEval.paidTotal
        val fuelShare = if (totalPaidPeriod > 0.0) (periodEval.paidFuel / totalPaidPeriod) * 100.0 else 0.0
        val maintShare = if (totalPaidPeriod > 0.0) (periodEval.paidMaintenance / totalPaidPeriod) * 100.0 else 0.0
        val otherShare = if (totalPaidPeriod > 0.0) (periodEval.paidOtherManual / totalPaidPeriod) * 100.0 else 0.0

        // 3. Consolidação mensal (apenas valores efetivamente pagos dentro do período)
        val monthlyEvolution = buildMonthlyEvolution(
            fuelEntries = validFuel.filter { resolvedRange == null || it.timestamp in resolvedRange.startMs..resolvedRange.endMs },
            completedMaint = completedMaint.filter { resolvedRange == null || it.timestamp in resolvedRange.startMs..resolvedRange.endMs },
            paidManual = pureManual.filter { it.isPaid && (resolvedRange == null || it.timestamp in resolvedRange.startMs..resolvedRange.endMs) }
        )

        // 4. Comparação entre períodos equivalentes
        val comparison = buildPeriodComparison(
            periodFilter = periodFilter,
            currentRange = resolvedRange,
            nowMs = nowMs,
            fuelEntries = validFuel,
            completedMaint = completedMaint,
            incompleteMaint = incompleteMaint,
            pureManual = pureManual,
            currentEval = periodEval
        )

        val methodologyNotes = buildList {
            add("Cálculo baseado exclusivamente em valores efetivamente pagos: abastecimentos, manutenções concluídas e lançamentos financeiros marcados como pagos.")
            if (linkedMirrorsCount > 0) {
                add("$linkedMirrorsCount registro(s) financeiro(s) espelho(s) vinculado(s) a manutenções foram filtrados para garantir zero dupla contagem.")
            }
            if (periodEval.hasSufficientData) {
                add("Custo real/km apurado sobre ${Formatters.formatNumber(periodEval.drivenKm, 0)} km reais percorridos entre ${periodEval.anchorsCount} leituras compatíveis de odômetro.")
            } else if (periodEval.insufficientReason != null) {
                add(periodEval.insufficientReason)
            }
            if (periodEval.unassociatedPaidCount > 0) {
                add("${periodEval.unassociatedPaidCount} gasto(s) pago(s) (${Formatters.formatCurrency(periodEval.unassociatedPaidTotal)}) não puderam ser associados com segurança a um intervalo de odômetro e não distorcem o R$/km.")
            }
            if (periodEval.pendingCount > 0) {
                add("${periodEval.pendingCount} lançamento(s) pendente(s) (${Formatters.formatCurrency(periodEval.pendingTotal)}) permanecem separados até a efetivação do pagamento.")
            }
        }

        return RealCostAnalysisReport(
            periodFilter = periodFilter,
            periodLabel = periodLabel,
            dateRange = resolvedRange,
            accumulatedPaidTotal = globalEval.paidTotal,
            accumulatedAssociatedPaidTotal = globalEval.associatedPaidTotal,
            accumulatedDrivenKm = globalEval.drivenKm,
            accumulatedOdometerPointsCount = globalEval.anchorsCount,
            accumulatedCostPerKm = globalEval.costPerKm,
            accumulatedPendingTotal = globalEval.pendingTotal,
            accumulatedHasSufficientData = globalEval.hasSufficientData,
            accumulatedInsufficientReason = globalEval.insufficientReason,
            periodTotalPaid = periodEval.paidTotal,
            periodAssociatedPaidTotal = periodEval.associatedPaidTotal,
            periodDrivenKm = periodEval.drivenKm,
            periodOdometerPointsCount = periodEval.anchorsCount,
            periodCostPerKm = periodEval.costPerKm,
            periodHasSufficientData = periodEval.hasSufficientData,
            periodInsufficientReason = periodEval.insufficientReason,
            periodFuelPaid = periodEval.paidFuel,
            periodMaintenancePaid = periodEval.paidMaintenance,
            periodPreventiveMaintenancePaid = periodEval.paidPreventive,
            periodCorrectiveMaintenancePaid = periodEval.paidCorrective,
            periodOtherServicesMaintenancePaid = periodEval.paidOtherServices,
            periodOtherManualPaid = periodEval.paidOtherManual,
            fuelSharePercent = fuelShare,
            maintenanceSharePercent = maintShare,
            otherSharePercent = otherShare,
            granularCategories = periodEval.granularCategories,
            topCostCategory = periodEval.granularCategories.firstOrNull(),
            unassociatedPaidTotal = periodEval.unassociatedPaidTotal,
            unassociatedPaidCount = periodEval.unassociatedPaidCount,
            periodPendingTotal = periodEval.pendingTotal,
            periodPendingCount = periodEval.pendingCount,
            unassociatedItems = periodEval.unassociatedItems.sortedByDescending { it.timestamp },
            monthlyEvolution = monthlyEvolution,
            periodComparison = comparison,
            linkedMaintenanceMirrorsExcludedCount = linkedMirrorsCount,
            methodologyNotes = methodologyNotes
        )
    }

    private fun evaluateWindow(
        fuelEntries: List<FuelEntryEntity>,
        completedMaint: List<MaintenanceEntryEntity>,
        incompleteMaint: List<MaintenanceEntryEntity>,
        pureManual: List<FinancialEntryEntity>,
        range: ChartDateRange?
    ): PeriodWindowEval {
        fun inRange(ts: Long): Boolean = range == null || ts in range.startMs..range.endMs

        val scopedFuel = fuelEntries.filter { inRange(it.timestamp) }
        val scopedMaint = completedMaint.filter { inRange(it.timestamp) }
        val scopedIncompleteMaint = incompleteMaint.filter { inRange(it.timestamp) }
        val scopedManual = pureManual.filter { inRange(it.timestamp) }
        val scopedPaidManual = scopedManual.filter { it.isPaid }
        val scopedPendingManual = scopedManual.filter { !it.isPaid }

        val paidFuel = scopedFuel.sumOf { it.totalPrice }
        var paidPreventive = 0.0
        var paidCorrective = 0.0
        var paidOtherServices = 0.0
        var preventiveCount = 0
        var correctiveCount = 0
        var otherServicesCount = 0

        scopedMaint.forEach { item ->
            when (item.serviceType.trim().uppercase(Locale.ROOT)) {
                "PREVENTIVE" -> {
                    paidPreventive += item.cost
                    preventiveCount++
                }
                "CORRECTIVE" -> {
                    paidCorrective += item.cost
                    correctiveCount++
                }
                else -> {
                    paidOtherServices += item.cost
                    otherServicesCount++
                }
            }
        }
        val paidMaint = paidPreventive + paidCorrective + paidOtherServices
        val paidOtherManual = scopedPaidManual.sumOf { it.amount }
        val paidTotal = paidFuel + paidMaint + paidOtherManual

        // Âncoras cronológicas válidas de odômetro (abastecimentos + manutenções concluídas com odômetro > 0)
        val anchors = buildList {
            scopedFuel.forEach { f ->
                if (f.odometer.isFinite() && f.odometer >= 0.0) {
                    add(OdometerAnchor(timestamp = f.timestamp, odometer = f.odometer))
                }
            }
            scopedMaint.forEach { m ->
                if (m.odometer.isFinite() && m.odometer > 0.0) {
                    add(OdometerAnchor(timestamp = m.timestamp, odometer = m.odometer))
                }
            }
        }.sortedWith(compareBy<OdometerAnchor>({ it.timestamp }, { it.odometer }))

        val minAnchor = anchors.firstOrNull()
        val maxAnchor = anchors.lastOrNull()
        val rawSpan = if (anchors.size >= 2 && minAnchor != null && maxAnchor != null) {
            maxAnchor.odometer - minAnchor.odometer
        } else {
            0.0
        }
        // Endpoint readings alone are insufficient: a rollback in the middle of the
        // chronological series can make the apparent total distance misleading.
        val odometerIsMonotonic = anchors.zipWithNext().all { (previous, next) ->
            next.odometer >= previous.odometer
        }

        val hasReliableSpan = anchors.size >= 2 && rawSpan.isFinite() &&
            rawSpan > 0.0 && odometerIsMonotonic
        val drivenKm = if (hasReliableSpan) rawSpan else 0.0
        val minTs = if (hasReliableSpan) minAnchor?.timestamp else null
        val maxTs = if (hasReliableSpan) maxAnchor?.timestamp else null

        val unassociatedItems = mutableListOf<UnassociatedExpenseItem>()
        var associatedPaidTotal = 0.0
        var unassociatedPaidTotal = 0.0
        var unassociatedPaidCount = 0

        fun classifyPaidExpense(
            id: String,
            title: String,
            categoryLabel: String,
            amount: Double,
            timestamp: Long,
            hasOwnOdometer: Boolean
        ) {
            if (amount <= 0.0) return
            if (!hasReliableSpan || minTs == null || maxTs == null) {
                unassociatedPaidTotal += amount
                unassociatedPaidCount++
                unassociatedItems.add(
                    UnassociatedExpenseItem(
                        id = id,
                        title = title,
                        categoryLabel = categoryLabel,
                        amount = amount,
                        timestamp = timestamp,
                        isPaid = true,
                        reason = UnassociatedReason.NO_RELIABLE_ODOMETER_IN_PERIOD
                    )
                )
            } else if (timestamp < minTs && !hasOwnOdometer) {
                unassociatedPaidTotal += amount
                unassociatedPaidCount++
                unassociatedItems.add(
                    UnassociatedExpenseItem(
                        id = id,
                        title = title,
                        categoryLabel = categoryLabel,
                        amount = amount,
                        timestamp = timestamp,
                        isPaid = true,
                        reason = UnassociatedReason.BEFORE_FIRST_ODOMETER
                    )
                )
            } else if (timestamp > maxTs && !hasOwnOdometer) {
                unassociatedPaidTotal += amount
                unassociatedPaidCount++
                unassociatedItems.add(
                    UnassociatedExpenseItem(
                        id = id,
                        title = title,
                        categoryLabel = categoryLabel,
                        amount = amount,
                        timestamp = timestamp,
                        isPaid = true,
                        reason = UnassociatedReason.AFTER_LAST_ODOMETER
                    )
                )
            } else {
                associatedPaidTotal += amount
            }
        }

        scopedFuel.forEach { fuel ->
            classifyPaidExpense(
                id = "fuel_${fuel.id}",
                title = "Abastecimento • ${fuel.fuelType}",
                categoryLabel = "Combustível",
                amount = fuel.totalPrice,
                timestamp = fuel.timestamp,
                hasOwnOdometer = fuel.odometer.isFinite() && fuel.odometer >= 0.0
            )
        }
        scopedMaint.forEach { maint ->
            val typeLabel = when (maint.serviceType.trim().uppercase(Locale.ROOT)) {
                "PREVENTIVE" -> "Manut. Preventiva"
                "CORRECTIVE" -> "Manut. Corretiva"
                else -> "Serviços"
            }
            classifyPaidExpense(
                id = "maint_${maint.id}",
                title = maint.title,
                categoryLabel = typeLabel,
                amount = maint.cost,
                timestamp = maint.timestamp,
                hasOwnOdometer = maint.odometer.isFinite() && maint.odometer > 0.0
            )
        }
        scopedPaidManual.forEach { fin ->
            classifyPaidExpense(
                id = "fin_${fin.id}",
                title = fin.description,
                categoryLabel = FinancialExpenseCategory.fromId(fin.category).label,
                amount = fin.amount,
                timestamp = fin.timestamp,
                hasOwnOdometer = false
            )
        }

        // Pendentes e manutenções não concluídas são explicitados sem entrar no R$/km pago
        scopedPendingManual.forEach { fin ->
            unassociatedItems.add(
                UnassociatedExpenseItem(
                    id = "fin_pending_${fin.id}",
                    title = fin.description,
                    categoryLabel = FinancialExpenseCategory.fromId(fin.category).label,
                    amount = fin.amount,
                    timestamp = fin.timestamp,
                    isPaid = false,
                    reason = UnassociatedReason.PENDING_PAYMENT
                )
            )
        }
        scopedIncompleteMaint.forEach { maint ->
            unassociatedItems.add(
                UnassociatedExpenseItem(
                    id = "maint_pending_${maint.id}",
                    title = maint.title,
                    categoryLabel = "Manutenção",
                    amount = maint.cost,
                    timestamp = maint.timestamp,
                    isPaid = false,
                    reason = UnassociatedReason.INCOMPLETE_MAINTENANCE
                )
            )
        }

        val pendingTotal = scopedPendingManual.sumOf { it.amount } + scopedIncompleteMaint.sumOf { it.cost }
        val pendingCount = scopedPendingManual.size + scopedIncompleteMaint.size

        val costPerKm = if (hasReliableSpan && drivenKm > 0.0 && associatedPaidTotal > 0.0) {
            associatedPaidTotal / drivenKm
        } else {
            null
        }

        val insufficientReason = when {
            paidTotal <= 0.0 && pendingTotal <= 0.0 ->
                "Nenhum lançamento pago registrado neste período."
            anchors.size < 2 ->
                "Dados insuficientes para R$/km: necessárias ao menos 2 leituras compatíveis de odômetro (abastecimentos ou manutenções concluídas) no período."
            rawSpan <= 0.0 ->
                "Quilometragem apurada no período é nula ou incompatível (odômetro final não supera o inicial)."
            associatedPaidTotal <= 0.0 ->
                "Nenhum gasto pago pôde ser associado com segurança ao intervalo de odômetro do período."
            else -> null
        }

        // Categorias granulares pagas ordenadas por maior impacto
        val slices = buildList {
            if (paidFuel > 0.0) {
                add(
                    CostCategorySlice(
                        key = "FUEL",
                        label = "Combustível",
                        amount = paidFuel,
                        sharePercent = if (paidTotal > 0.0) (paidFuel / paidTotal) * 100.0 else 0.0,
                        entriesCount = scopedFuel.size,
                        group = CostCategoryGroup.FUEL
                    )
                )
            }
            if (paidPreventive > 0.0) {
                add(
                    CostCategorySlice(
                        key = "MAINT_PREVENTIVE",
                        label = "Manutenção Preventiva",
                        amount = paidPreventive,
                        sharePercent = if (paidTotal > 0.0) (paidPreventive / paidTotal) * 100.0 else 0.0,
                        entriesCount = preventiveCount,
                        group = CostCategoryGroup.MAINTENANCE
                    )
                )
            }
            if (paidCorrective > 0.0) {
                add(
                    CostCategorySlice(
                        key = "MAINT_CORRECTIVE",
                        label = "Manutenção Corretiva",
                        amount = paidCorrective,
                        sharePercent = if (paidTotal > 0.0) (paidCorrective / paidTotal) * 100.0 else 0.0,
                        entriesCount = correctiveCount,
                        group = CostCategoryGroup.MAINTENANCE
                    )
                )
            }
            if (paidOtherServices > 0.0) {
                add(
                    CostCategorySlice(
                        key = "MAINT_OTHER",
                        label = "Outros Serviços",
                        amount = paidOtherServices,
                        sharePercent = if (paidTotal > 0.0) (paidOtherServices / paidTotal) * 100.0 else 0.0,
                        entriesCount = otherServicesCount,
                        group = CostCategoryGroup.MAINTENANCE
                    )
                )
            }
            scopedPaidManual
                .groupBy { FinancialExpenseCategory.fromId(it.category) }
                .forEach { (cat, items) ->
                    val sum = items.sumOf { it.amount }
                    if (sum > 0.0) {
                        add(
                            CostCategorySlice(
                                key = cat.id,
                                label = cat.label,
                                amount = sum,
                                sharePercent = if (paidTotal > 0.0) (sum / paidTotal) * 100.0 else 0.0,
                                entriesCount = items.size,
                                group = CostCategoryGroup.OTHER
                            )
                        )
                    }
                }
        }.sortedByDescending { it.amount }

        return PeriodWindowEval(
            paidTotal = paidTotal,
            associatedPaidTotal = associatedPaidTotal,
            drivenKm = drivenKm,
            anchorsCount = anchors.size,
            costPerKm = costPerKm,
            hasSufficientData = costPerKm != null,
            insufficientReason = insufficientReason,
            minAnchorTs = minTs,
            maxAnchorTs = maxTs,
            paidFuel = paidFuel,
            paidMaintenance = paidMaint,
            paidPreventive = paidPreventive,
            paidCorrective = paidCorrective,
            paidOtherServices = paidOtherServices,
            paidOtherManual = paidOtherManual,
            pendingTotal = pendingTotal,
            pendingCount = pendingCount,
            unassociatedPaidTotal = unassociatedPaidTotal,
            unassociatedPaidCount = unassociatedPaidCount,
            unassociatedItems = unassociatedItems,
            granularCategories = slices
        )
    }

    private fun buildMonthlyEvolution(
        fuelEntries: List<FuelEntryEntity>,
        completedMaint: List<MaintenanceEntryEntity>,
        paidManual: List<FinancialEntryEntity>
    ): List<MonthlyCostEvolutionPoint> {
        val monthKeyFmt = SimpleDateFormat("yyyy-MM", localeBr)
        val monthLabelFmt = SimpleDateFormat("MMM/yy", localeBr)

        class Bucket(val label: String) {
            var fuel = 0.0
            var preventive = 0.0
            var corrective = 0.0
            var otherServ = 0.0
            var manual = 0.0
            val anchors = mutableListOf<OdometerAnchor>()
        }

        val buckets = linkedMapOf<String, Bucket>()
        fun getBucket(ts: Long): Bucket {
            val date = Date(ts)
            val key = monthKeyFmt.format(date)
            return buckets.getOrPut(key) {
                val rawLabel = monthLabelFmt.format(date).replaceFirstChar { it.uppercase(localeBr) }
                Bucket(rawLabel)
            }
        }

        fuelEntries.forEach { f ->
            val b = getBucket(f.timestamp)
            b.fuel += f.totalPrice
            if (f.odometer.isFinite() && f.odometer >= 0.0) {
                b.anchors.add(OdometerAnchor(f.timestamp, f.odometer))
            }
        }
        completedMaint.forEach { m ->
            val b = getBucket(m.timestamp)
            when (m.serviceType.trim().uppercase(Locale.ROOT)) {
                "PREVENTIVE" -> b.preventive += m.cost
                "CORRECTIVE" -> b.corrective += m.cost
                else -> b.otherServ += m.cost
            }
            if (m.odometer.isFinite() && m.odometer > 0.0) {
                b.anchors.add(OdometerAnchor(m.timestamp, m.odometer))
            }
        }
        paidManual.forEach { fin ->
            getBucket(fin.timestamp).manual += fin.amount
        }

        var cumulative = 0.0
        return buckets.entries
            .sortedBy { it.key }
            .map { (key, b) ->
                val total = b.fuel + b.preventive + b.corrective + b.otherServ + b.manual
                cumulative += total
                val sortedAnchors = b.anchors.sortedWith(compareBy<OdometerAnchor>({ it.timestamp }, { it.odometer }))
                val monotonic = sortedAnchors.zipWithNext().all { (previous, next) ->
                    next.odometer >= previous.odometer
                }
                val span = if (sortedAnchors.size >= 2 && monotonic) {
                    (sortedAnchors.last().odometer - sortedAnchors.first().odometer)
                        .takeIf { it.isFinite() && it > 0.0 }
                } else null
                val monthCostKm = if (span != null && total > 0.0) total / span else null

                MonthlyCostEvolutionPoint(
                    monthKey = key,
                    label = b.label,
                    fuelPaid = b.fuel,
                    preventiveMaintenancePaid = b.preventive,
                    correctiveMaintenancePaid = b.corrective,
                    otherServicesMaintenancePaid = b.otherServ,
                    otherManualPaid = b.manual,
                    totalPaid = total,
                    cumulativePaid = cumulative,
                    monthDrivenKm = span,
                    monthCostPerKm = monthCostKm
                )
            }
    }

    private fun buildPeriodComparison(
        periodFilter: RealCostPeriodFilter,
        currentRange: ChartDateRange?,
        nowMs: Long,
        fuelEntries: List<FuelEntryEntity>,
        completedMaint: List<MaintenanceEntryEntity>,
        incompleteMaint: List<MaintenanceEntryEntity>,
        pureManual: List<FinancialEntryEntity>,
        currentEval: PeriodWindowEval
    ): RealCostPeriodComparison? {
        val (title, curRange, prevRange) = when (periodFilter) {
            RealCostPeriodFilter.ALL -> {
                val cur30 = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = nowMs)
                val prevStart = cur30.startMs - 30L * DAY_MS
                val prevEnd = cur30.startMs - 1L
                Triple("Últimos 30 dias vs 30 dias anteriores", cur30, ChartDateRange(prevStart, prevEnd))
            }
            RealCostPeriodFilter.LAST_30_DAYS -> {
                val cur = currentRange ?: return null
                val spanMs = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                Triple("30 dias atuais vs 30 dias anteriores", cur, ChartDateRange(cur.startMs - spanMs, cur.startMs - 1L))
            }
            RealCostPeriodFilter.LAST_90_DAYS -> {
                val cur = currentRange ?: return null
                val spanMs = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                Triple("90 dias atuais vs 90 dias anteriores", cur, ChartDateRange(cur.startMs - spanMs, cur.startMs - 1L))
            }
            RealCostPeriodFilter.LAST_180_DAYS -> {
                val cur = currentRange ?: return null
                val spanMs = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                Triple("180 dias atuais vs 180 dias anteriores", cur, ChartDateRange(cur.startMs - spanMs, cur.startMs - 1L))
            }
            RealCostPeriodFilter.CURRENT_YEAR -> {
                val cur = currentRange ?: return null
                val calStart = Calendar.getInstance().apply {
                    timeInMillis = cur.startMs
                    add(Calendar.YEAR, -1)
                }.timeInMillis
                val calEnd = Calendar.getInstance().apply {
                    timeInMillis = cur.endMs
                    add(Calendar.YEAR, -1)
                }.timeInMillis
                Triple("Ano atual vs mesmo período do ano anterior", cur, ChartDateRange(calStart, calEnd))
            }
            RealCostPeriodFilter.CUSTOM -> {
                val cur = currentRange ?: return null
                val spanMs = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                Triple("Período selecionado vs período anterior equivalente", cur, ChartDateRange(cur.startMs - spanMs, cur.startMs - 1L))
            }
        }

        val curComparable = if (periodFilter == RealCostPeriodFilter.ALL) {
            evaluateWindow(fuelEntries, completedMaint, incompleteMaint, pureManual, curRange)
        } else {
            currentEval
        }
        val prevComparable = evaluateWindow(fuelEntries, completedMaint, incompleteMaint, pureManual, prevRange)

        val prevHasData = prevComparable.paidTotal > 0.0
        val deltaAmount = curComparable.paidTotal - prevComparable.paidTotal
        val deltaPercent = if (prevHasData && prevComparable.paidTotal > 0.0) {
            (deltaAmount / prevComparable.paidTotal) * 100.0
        } else null

        val costPerKmDeltaPct = if (
            curComparable.costPerKm != null &&
            prevComparable.costPerKm != null &&
            prevComparable.costPerKm > 0.0
        ) {
            ((curComparable.costPerKm - prevComparable.costPerKm) / prevComparable.costPerKm) * 100.0
        } else null

        return RealCostPeriodComparison(
            comparisonTitle = title,
            currentTotalPaid = curComparable.paidTotal,
            previousTotalPaid = prevComparable.paidTotal,
            deltaAmount = deltaAmount,
            deltaPercent = deltaPercent,
            currentCostPerKm = curComparable.costPerKm,
            previousCostPerKm = prevComparable.costPerKm,
            costPerKmDeltaPercent = costPerKmDeltaPct,
            previousHasData = prevHasData
        )
    }

    fun resolveRange(
        filter: RealCostPeriodFilter,
        customStartMs: Long?,
        customEndMs: Long?,
        nowMs: Long
    ): ChartDateRange? = when (filter) {
        RealCostPeriodFilter.ALL -> null
        RealCostPeriodFilter.LAST_30_DAYS ->
            ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = nowMs)
        RealCostPeriodFilter.LAST_90_DAYS ->
            ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_90_DAYS, nowMs = nowMs)
        RealCostPeriodFilter.LAST_180_DAYS -> {
            val start = ChartsDomainUtils.startOfDay(nowMs - 179L * DAY_MS)
            ChartDateRange(start, ChartsDomainUtils.endOfDay(nowMs))
        }
        RealCostPeriodFilter.CURRENT_YEAR ->
            ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.CURRENT_YEAR, nowMs = nowMs)
        RealCostPeriodFilter.CUSTOM ->
            ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.CUSTOM, customStartMs, customEndMs, nowMs)
    }

    private fun buildPeriodLabel(
        filter: RealCostPeriodFilter,
        range: ChartDateRange?,
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        financialEntries: List<FinancialEntryEntity>
    ): String {
        if (range != null) {
            return "${filter.label} (${Formatters.formatShortDate(range.startMs)} a ${Formatters.formatShortDate(range.endMs)})"
        }
        val allTs = (fuelEntries.map { it.timestamp } +
            maintenanceEntries.map { it.timestamp } +
            financialEntries.map { it.timestamp })
        return if (allTs.isNotEmpty()) {
            "Todo histórico (${Formatters.formatShortDate(allTs.min())} a ${Formatters.formatShortDate(allTs.max())})"
        } else {
            filter.label
        }
    }
}
