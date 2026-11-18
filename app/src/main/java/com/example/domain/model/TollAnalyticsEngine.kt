package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Motor analítico determinístico do módulo Gestão de Pedágios.
 * Utiliza aritmética decimal exata (BigDecimal) em centavos para evitar desvios de ponto flutuante,
 * calcula filtros combináveis, painel inteligente de reembolsos, conferência financeira,
 * comparativo mensal baseado na data real da passagem e séries gráficas reais.
 */
object TollAnalyticsEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private val localeBr = Locale.forLanguageTag("pt-BR")

    private fun toCentsDecimal(value: Double): BigDecimal =
        BigDecimal.valueOf(if (value.isFinite()) value else 0.0).setScale(2, RoundingMode.HALF_UP)

    fun roundMoney(value: Double): Double = toCentsDecimal(value).toDouble()

    fun sumMoney(values: Iterable<Double>): Double {
        var total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        values.forEach { v ->
            total = total.add(toCentsDecimal(v))
        }
        return total.toDouble()
    }

    fun subtractMoney(a: Double, b: Double): Double =
        toCentsDecimal(a).subtract(toCentsDecimal(b)).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun averageMoney(total: Double, count: Int): Double {
        if (count <= 0) return 0.0
        return toCentsDecimal(total)
            .divide(BigDecimal.valueOf(count.toLong()), 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun percentOf(part: Double, total: Double): Double {
        val totalBd = toCentsDecimal(total)
        if (totalBd.compareTo(BigDecimal.ZERO) <= 0) return 0.0
        val partBd = toCentsDecimal(part)
        return partBd.multiply(BigDecimal.valueOf(100))
            .divide(totalBd, 1, RoundingMode.HALF_UP)
            .toDouble()
            .coerceIn(0.0, 100.0)
    }

    private fun signedDeltaPercent(delta: Double, previous: Double): Double? {
        val prevBd = toCentsDecimal(previous)
        if (prevBd.compareTo(BigDecimal.ZERO) <= 0) return null
        return toCentsDecimal(delta)
            .multiply(BigDecimal.valueOf(100))
            .divide(prevBd, 1, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun buildWeeklySummaries(
        batches: List<TollImportBatchEntity>,
        entries: List<TollEntryEntity>
    ): List<TollWeeklySummary> {
        val groupedByBatch = entries.filter { it.batchId != null }.groupBy { it.batchId!! }
        val allSignatureCounts = entries.groupingBy {
            VeloeTollParser.buildSignature(it.dateText, it.timeText, it.concessionaire, it.amount)
        }.eachCount()

        return batches
            .sortedWith(compareByDescending<TollImportBatchEntity> { it.weekEndMs }.thenByDescending { it.importedAt })
            .map { batch ->
                val batchEntries = groupedByBatch[batch.id].orEmpty()
                    .sortedByDescending { it.passageTimestamp }
                val total = sumMoney(batchEntries.map { it.amount })
                val count = batchEntries.size
                val avg = averageMoney(total, count)
                val distinctConcs = batchEntries.map { it.concessionaire.trim() }.filter { it.isNotEmpty() }.distinct().size
                val distinctMunis = batchEntries.map { it.municipality.trim() }.filter { it.isNotEmpty() }.distinct().size
                val reimbursableEntries = batchEntries.filter { it.isReimbursable }
                val reimbursedEntries = reimbursableEntries.filter { it.isReimbursed }
                val pendingEntries = reimbursableEntries.filter { !it.isReimbursed }
                val reimbursableCount = reimbursableEntries.size
                val reimbursedCount = reimbursedEntries.size
                val pendingCount = pendingEntries.size
                val reimbursableAmt = sumMoney(reimbursableEntries.map { it.amount })
                val reimbursedAmt = sumMoney(reimbursedEntries.map { it.amount })
                val pendingAmt = sumMoney(pendingEntries.map { it.amount })
                val pctByValue = percentOf(reimbursedAmt, reimbursableAmt)

                val audit = buildBatchAuditSummary(
                    batch = batch,
                    batchEntries = batchEntries,
                    allSignatureCounts = allSignatureCounts
                )

                TollWeeklySummary(
                    batch = batch,
                    entries = batchEntries,
                    totalAmount = total,
                    passagesCount = count,
                    averageAmount = avg,
                    distinctConcessionairesCount = distinctConcs,
                    distinctMunicipalitiesCount = distinctMunis,
                    reimbursedAmount = reimbursedAmt,
                    pendingReimbursementAmount = pendingAmt,
                    reimbursableAmount = reimbursableAmt,
                    reimbursedPercentByValue = pctByValue,
                    reimbursableCount = reimbursableCount,
                    reimbursedCount = reimbursedCount,
                    pendingReimbursementCount = pendingCount,
                    reimbursementStatus = computeReportReimbursementStatus(
                        reimbursableCount = reimbursableCount,
                        reimbursedCount = reimbursedCount,
                        pendingCount = pendingCount
                    ),
                    auditSummary = audit
                )
            }
    }

    fun buildBatchAuditSummary(
        batch: TollImportBatchEntity,
        batchEntries: List<TollEntryEntity>,
        allSignatureCounts: Map<String, Int>? = null
    ): TollReportAuditSummary {
        val calculatedTotal = sumMoney(batchEntries.map { it.amount })
        val reported = batch.reportedTotalAmount?.let(::roundMoney)
        val reconciliationAvailable = reported != null && reported > 0.0
        val diff = if (reconciliationAvailable) subtractMoney(calculatedTotal, reported!!) else 0.0
        val matchesPdf = reconciliationAvailable && abs(diff) <= 0.01

        val batchSignatureCounts = batchEntries.groupingBy {
            VeloeTollParser.buildSignature(it.dateText, it.timeText, it.concessionaire, it.amount)
        }.eachCount()

        val duplicateFlaggedIds = mutableSetOf<Long>()
        batchEntries.forEach { entry ->
            val sig = VeloeTollParser.buildSignature(entry.dateText, entry.timeText, entry.concessionaire, entry.amount)
            val intraCount = batchSignatureCounts[sig] ?: 0
            val globalCount = allSignatureCounts?.get(sig) ?: intraCount
            if (intraCount > 1 || globalCount > 1) {
                duplicateFlaggedIds.add(entry.id)
            }
        }

        val incompleteFlaggedIds = batchEntries.filter { entry ->
            entry.dateText.isBlank() ||
                entry.timeText.isBlank() ||
                entry.concessionaire.isBlank() ||
                entry.highway.equals("Não informada", ignoreCase = true) ||
                entry.municipality.equals("Não informado", ignoreCase = true) ||
                entry.amount <= 0.0
        }.map { it.id }.toSet()

        val reasons = mutableListOf<String>()
        if (reconciliationAvailable && !matchesPdf) {
            reasons.add(
                "Divergência de ${Formatters.formatCurrency(abs(diff))} entre o total do PDF (${Formatters.formatCurrency(reported!!)}) e a soma das passagens (${Formatters.formatCurrency(calculatedTotal)})."
            )
        }
        if (duplicateFlaggedIds.isNotEmpty()) {
            reasons.add("${duplicateFlaggedIds.size} passagem(ns) com possível duplicidade detectada.")
        }
        if (incompleteFlaggedIds.isNotEmpty()) {
            reasons.add("${incompleteFlaggedIds.size} passagem(ns) com rodovia/município não identificado ou incompleto.")
        }
        if (batch.unparsedLinesCount > 0) {
            reasons.add("${batch.unparsedLinesCount} linha(s) com leitura parcial ou não interpretada na importação.")
        }

        return TollReportAuditSummary(
            batchId = batch.id,
            batchCode = batch.batchCode,
            sourceFileName = batch.sourceFileName,
            weekLabel = batch.weekLabel,
            reconciliationAvailable = reconciliationAvailable,
            reportedTotalAmount = reported,
            reportedTotalLabel = batch.reportedTotalLabel,
            calculatedTotalAmount = calculatedTotal,
            differenceAmount = diff,
            matchesPdfTotal = matchesPdf,
            duplicateEntriesCount = duplicateFlaggedIds.size,
            incompleteFieldsCount = incompleteFlaggedIds.size,
            unparsedLinesCount = batch.unparsedLinesCount,
            hasAnyInconsistency = reasons.isNotEmpty(),
            inconsistencyReasons = reasons,
            flaggedEntryIds = duplicateFlaggedIds + incompleteFlaggedIds
        )
    }

    fun buildAuditOverview(
        batches: List<TollImportBatchEntity>,
        allEntries: List<TollEntryEntity>
    ): TollAuditOverview {
        if (batches.isEmpty()) return TollAuditOverview()
        val summaries = buildWeeklySummaries(batches, allEntries)
        val audits = summaries.mapNotNull { it.auditSummary }
        val totalDiv = sumMoney(
            audits.filter { it.reconciliationAvailable && !it.matchesPdfTotal }
                .map { abs(it.differenceAmount) }
        )
        return TollAuditOverview(
            reportAudits = audits,
            reportsWithIssuesCount = audits.count { it.hasAnyInconsistency },
            reportsMatchedCount = audits.count { it.reconciliationAvailable && it.matchesPdfTotal && !it.hasAnyInconsistency },
            reportsUnavailableCount = audits.count { !it.reconciliationAvailable },
            totalDivergenceAmount = totalDiv
        )
    }

    fun buildSmartDashboard(
        batches: List<TollImportBatchEntity>,
        scopedEntries: List<TollEntryEntity>,
        hasActiveFilters: Boolean
    ): TollSmartReimbursementDashboard {
        val paidAmt = sumMoney(scopedEntries.filter { it.isPaid }.map { it.amount })
        val reimbursableEntries = scopedEntries.filter { it.isReimbursable }
        val reimbursedEntries = reimbursableEntries.filter { it.isReimbursed }
        val pendingEntries = reimbursableEntries.filter { !it.isReimbursed }

        val reimbursableAmt = sumMoney(reimbursableEntries.map { it.amount })
        val reimbursedAmt = sumMoney(reimbursedEntries.map { it.amount })
        val pendingAmt = sumMoney(pendingEntries.map { it.amount })
        val pctByValue = percentOf(reimbursedAmt, reimbursableAmt)

        val entriesByBatch = scopedEntries.filter { it.batchId != null }.groupBy { it.batchId!! }
        val scopedBatches = if (hasActiveFilters) {
            batches.filter { it.id in entriesByBatch.keys }
        } else {
            batches
        }

        var fullCount = 0
        var partialCount = 0
        var awaitingCount = 0
        var nonReimbCount = 0
        scopedBatches.forEach { batch ->
            val batchEntries = entriesByBatch[batch.id].orEmpty()
            val status = computeReportReimbursementStatus(
                reimbursableCount = batchEntries.count { it.isReimbursable },
                reimbursedCount = batchEntries.count { it.isReimbursable && it.isReimbursed },
                pendingCount = batchEntries.count { it.isReimbursable && !it.isReimbursed }
            )
            when (status) {
                TollReportReimbursementStatus.FULLY_REIMBURSED -> fullCount++
                TollReportReimbursementStatus.PARTIALLY_REIMBURSED -> partialCount++
                TollReportReimbursementStatus.AWAITING_REIMBURSEMENT -> awaitingCount++
                TollReportReimbursementStatus.NOT_REIMBURSABLE -> nonReimbCount++
            }
        }

        return TollSmartReimbursementDashboard(
            paidTotalAmount = paidAmt,
            reimbursableTotalAmount = reimbursableAmt,
            reimbursedTotalAmount = reimbursedAmt,
            pendingReimbursementAmount = pendingAmt,
            reimbursedPercentByValue = pctByValue,
            passagesCount = scopedEntries.size,
            reimbursableCount = reimbursableEntries.size,
            reimbursedCount = reimbursedEntries.size,
            pendingCount = pendingEntries.size,
            totalReportsCount = scopedBatches.size,
            fullyReimbursedReportsCount = fullCount,
            partiallyReimbursedReportsCount = partialCount,
            awaitingReimbursementReportsCount = awaitingCount,
            notReimbursableReportsCount = nonReimbCount
        )
    }

    fun buildMonthlyComparisons(entries: List<TollEntryEntity>): List<TollMonthlyComparisonRow> {
        if (entries.isEmpty()) return emptyList()
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("MMM/yy", localeBr)

        // Usa estritamente passageTimestamp (data real da passagem, jamais importedAt)
        val grouped = entries
            .groupBy { keyFmt.format(Date(it.passageTimestamp)) }
            .entries
            .sortedBy { it.key }

        var previousSpent: Double? = null
        return grouped.map { (key, list) ->
            val rawLabel = labelFmt.format(Date(list.first().passageTimestamp))
                .replaceFirstChar { it.uppercase(localeBr) }
            val spent = sumMoney(list.map { it.amount })
            val reimbursableList = list.filter { it.isReimbursable }
            val reimbursableAmt = sumMoney(reimbursableList.map { it.amount })
            val reimbursedAmt = sumMoney(reimbursableList.filter { it.isReimbursed }.map { it.amount })
            val pendingAmt = sumMoney(reimbursableList.filter { !it.isReimbursed }.map { it.amount })
            val nonReimbAmt = sumMoney(list.filter { !it.isReimbursable }.map { it.amount })
            val pct = percentOf(reimbursedAmt, reimbursableAmt)

            val delta = previousSpent?.let { subtractMoney(spent, it) }
            val deltaPct = previousSpent?.let { prev ->
                delta?.let { d -> signedDeltaPercent(d, prev) }
            }
            previousSpent = spent

            TollMonthlyComparisonRow(
                monthKey = key,
                monthLabel = rawLabel,
                spentAmount = spent,
                reimbursedAmount = reimbursedAmt,
                pendingAmount = pendingAmt,
                nonReimbursableAmount = nonReimbAmt,
                passageCount = list.size,
                reimbursableCount = reimbursableList.size,
                reimbursedPercentByValue = pct,
                previousMonthDeltaAmount = delta,
                previousMonthDeltaPercent = deltaPct
            )
        }
    }

    fun compareTwoMonths(
        rows: List<TollMonthlyComparisonRow>,
        monthAKey: String?,
        monthBKey: String?
    ): TollTwoMonthsComparison? {
        if (rows.size < 2) return null
        val monthB = rows.firstOrNull { it.monthKey == monthBKey } ?: rows.last()
        val monthA = rows.firstOrNull { it.monthKey == monthAKey && it.monthKey != monthB.monthKey }
            ?: rows.lastOrNull { it.monthKey != monthB.monthKey }
            ?: return null
        val delta = subtractMoney(monthB.spentAmount, monthA.spentAmount)
        return TollTwoMonthsComparison(
            monthA = monthA,
            monthB = monthB,
            spentDeltaAmount = delta,
            spentDeltaPercent = signedDeltaPercent(delta, monthA.spentAmount),
            reimbursedDeltaAmount = subtractMoney(monthB.reimbursedAmount, monthA.reimbursedAmount),
            pendingDeltaAmount = subtractMoney(monthB.pendingAmount, monthA.pendingAmount),
            passageCountDelta = monthB.passageCount - monthA.passageCount
        )
    }

    fun buildPassageOriginInfo(
        entry: TollEntryEntity,
        batches: List<TollImportBatchEntity>
    ): TollPassageOriginInfo {
        if (entry.entryOrigin == "MANUAL" || entry.batchId == null) {
            return TollPassageOriginInfo(
                entry = entry,
                sourcePdfName = "Lançamento manual",
                batchCode = entry.paymentMethod.ifBlank { "MANUAL" },
                importedAt = entry.createdAt,
                periodLabel = if (entry.plaza.isNotBlank()) "Praça: ${entry.plaza}" else "Registro individual offline"
            )
        }
        val batch = batches.firstOrNull { it.id == entry.batchId }
            ?: batches.firstOrNull { it.batchCode == entry.batchCode }
        return TollPassageOriginInfo(
            entry = entry,
            sourcePdfName = batch?.sourceFileName ?: entry.sourcePdfName,
            batchCode = batch?.batchCode ?: entry.batchCode,
            importedAt = batch?.importedAt,
            periodLabel = batch?.weekLabel ?: "Lote ${entry.batchCode}"
        )
    }

    fun applyFilters(
        entries: List<TollEntryEntity>,
        filterState: TollFilterState,
        nowMs: Long = System.currentTimeMillis()
    ): List<TollEntryEntity> {
        val range = resolvePeriodRange(
            periodFilter = filterState.periodFilter,
            customStartMs = filterState.customStartMs,
            customEndMs = filterState.customEndMs,
            nowMs = nowMs
        )
        val normQuery = normalizeSearch(filterState.searchQuery)

        return entries.filter { entry ->
            val periodPass = range == null || entry.passageTimestamp in range.startMs..range.endMs
            val concPass = filterState.selectedConcessionaire == null ||
                entry.concessionaire.equals(filterState.selectedConcessionaire, ignoreCase = true)
            val hwPass = filterState.selectedHighway == null ||
                entry.highway.equals(filterState.selectedHighway, ignoreCase = true)
            val muniPass = filterState.selectedMunicipality == null ||
                entry.municipality.equals(filterState.selectedMunicipality, ignoreCase = true)
            val minPass = filterState.minAmount == null || entry.amount >= filterState.minAmount
            val maxPass = filterState.maxAmount == null || entry.amount <= filterState.maxAmount
            val originSearchTag = if (entry.entryOrigin == "MANUAL") "manual" else "veloe"
            val searchPass = normQuery.isEmpty() ||
                normalizeSearch(entry.concessionaire).contains(normQuery) ||
                normalizeSearch(entry.municipality).contains(normQuery) ||
                normalizeSearch(entry.highway).contains(normQuery) ||
                normalizeSearch(entry.plaza).contains(normQuery) ||
                normalizeSearch(entry.paymentMethod).contains(normQuery) ||
                normalizeSearch(originSearchTag).contains(normQuery) ||
                normalizeSearch(entry.batchCode).contains(normQuery)

            periodPass && concPass && hwPass && muniPass && minPass && maxPass && searchPass
        }.sortedByDescending { it.passageTimestamp }
    }

    fun evaluateAnalytics(
        allEntries: List<TollEntryEntity>,
        filteredEntries: List<TollEntryEntity>,
        filterState: TollFilterState,
        batches: List<TollImportBatchEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): TollAnalyticsReport {
        val totalAccumulated = sumMoney(allEntries.map { it.amount })
        val totalCount = allEntries.size
        val avgAll = averageMoney(totalAccumulated, totalCount)

        val filteredTotal = sumMoney(filteredEntries.map { it.amount })
        val filteredCount = filteredEntries.size
        val filteredAvg = averageMoney(filteredTotal, filteredCount)

        val distinctConcs = filteredEntries.map { it.concessionaire.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val distinctMunis = filteredEntries.map { it.municipality.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

        val consolidated = TollConsolidatedSummary(
            totalAccumulatedAmount = totalAccumulated,
            totalPassagesCount = totalCount,
            averagePassageAmount = avgAll,
            filteredTotalAmount = filteredTotal,
            filteredPassagesCount = filteredCount,
            filteredAverageAmount = filteredAvg,
            distinctConcessionairesCount = distinctConcs.size,
            distinctMunicipalitiesCount = distinctMunis.size,
            distinctBatchesCount = filteredEntries.mapNotNull { it.batchId }.distinct().size,
            paidTotalAmount = sumMoney(filteredEntries.filter { it.isPaid }.map { it.amount }),
            reimbursableTotalAmount = sumMoney(filteredEntries.filter { it.isReimbursable }.map { it.amount }),
            reimbursedTotalAmount = sumMoney(filteredEntries.filter { it.isReimbursable && it.isReimbursed }.map { it.amount }),
            pendingReimbursementAmount = sumMoney(filteredEntries.filter { it.isReimbursable && !it.isReimbursed }.map { it.amount })
        )

        val smartDashboard = buildSmartDashboard(
            batches = batches,
            scopedEntries = filteredEntries,
            hasActiveFilters = filterState.hasActiveFilters
        )
        val auditOverview = buildAuditOverview(batches = batches, allEntries = allEntries)
        val monthlyComparisons = buildMonthlyComparisons(filteredEntries)

        val dailySeries = buildDailySeries(filteredEntries)
        val weeklySeries = buildWeeklySeries(filteredEntries)
        val monthlySeries = buildMonthlySeries(filteredEntries)
        val byConcessionaire = buildGroupSeries(filteredEntries) { it.concessionaire }
        val byMunicipality = buildGroupSeries(filteredEntries) { it.municipality }
        val passageCountSeries = weeklySeries.ifEmpty { dailySeries }
        val evolutionSeries = buildHistoricalEvolutionSeries(monthlySeries)
        val comparison = buildPeriodComparison(allEntries, filterState, nowMs)

        return TollAnalyticsReport(
            consolidated = consolidated,
            smartDashboard = smartDashboard,
            auditOverview = auditOverview,
            monthlyComparisons = monthlyComparisons,
            dailySpendSeries = dailySeries,
            weeklySpendSeries = weeklySeries,
            monthlySpendSeries = monthlySeries,
            spendByConcessionaire = byConcessionaire,
            spendByMunicipality = byMunicipality,
            passageCountByPeriod = passageCountSeries,
            historicalEvolutionSeries = evolutionSeries,
            periodComparison = comparison,
            availableConcessionaires = allEntries.map { it.concessionaire.trim() }.filter { it.isNotEmpty() }.distinct().sorted(),
            availableHighways = allEntries.map { it.highway.trim() }.filter { it.isNotEmpty() }.distinct().sorted(),
            availableMunicipalities = allEntries.map { it.municipality.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        )
    }

    fun buildReimbursableSummary(entries: List<TollEntryEntity>): ReimbursableTollsSummary {
        if (entries.isEmpty()) return ReimbursableTollsSummary()
        val ordered = entries.sortedByDescending { it.passageTimestamp }
        val reimbursableAmt = sumMoney(ordered.filter { it.isReimbursable }.map { it.amount })
        val reimbursedAmt = sumMoney(ordered.filter { it.isReimbursable && it.isReimbursed }.map { it.amount })
        val pendingAmt = sumMoney(ordered.filter { it.isReimbursable && !it.isReimbursed }.map { it.amount })
        return ReimbursableTollsSummary(
            totalCount = ordered.size,
            totalAmount = sumMoney(ordered.map { it.amount }),
            paidAmount = sumMoney(ordered.filter { it.isPaid }.map { it.amount }),
            reimbursableAmount = reimbursableAmt,
            reimbursedAmount = reimbursedAmt,
            pendingReimbursementAmount = pendingAmt,
            reimbursedPercentByValue = percentOf(reimbursedAmt, reimbursableAmt),
            recentEntries = ordered
        )
    }

    private fun buildDailySeries(entries: List<TollEntryEntity>): List<TollChartPoint> {
        if (entries.isEmpty()) return emptyList()
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("dd/MM", localeBr)
        return entries
            .groupBy { keyFmt.format(Date(it.passageTimestamp)) }
            .entries
            .sortedBy { it.key }
            .map { (key, list) ->
                TollChartPoint(
                    key = key,
                    label = labelFmt.format(Date(list.first().passageTimestamp)),
                    amount = sumMoney(list.map { it.amount }),
                    count = list.size
                )
            }
    }

    private fun buildWeeklySeries(entries: List<TollEntryEntity>): List<TollChartPoint> {
        if (entries.isEmpty()) return emptyList()
        val cal = Calendar.getInstance(localeBr)
        val weekStartKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("dd/MM", localeBr)

        return entries
            .groupBy { entry ->
                cal.timeInMillis = entry.passageTimestamp
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                weekStartKeyFmt.format(cal.time)
            }
            .entries
            .sortedBy { it.key }
            .map { (key, list) ->
                val parsedStart = runCatching { weekStartKeyFmt.parse(key)?.time }.getOrNull() ?: list.first().passageTimestamp
                TollChartPoint(
                    key = key,
                    label = "S ${labelFmt.format(Date(parsedStart))}",
                    amount = sumMoney(list.map { it.amount }),
                    count = list.size
                )
            }
    }

    private fun buildMonthlySeries(entries: List<TollEntryEntity>): List<TollChartPoint> {
        if (entries.isEmpty()) return emptyList()
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("MMM/yy", localeBr)
        return entries
            .groupBy { keyFmt.format(Date(it.passageTimestamp)) }
            .entries
            .sortedBy { it.key }
            .map { (key, list) ->
                val rawLabel = labelFmt.format(Date(list.first().passageTimestamp))
                    .replaceFirstChar { it.uppercase(localeBr) }
                TollChartPoint(
                    key = key,
                    label = rawLabel,
                    amount = sumMoney(list.map { it.amount }),
                    count = list.size
                )
            }
    }

    private fun buildHistoricalEvolutionSeries(monthlySeries: List<TollChartPoint>): List<TollChartPoint> {
        var cumulative = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        return monthlySeries.map { point ->
            cumulative = cumulative.add(toCentsDecimal(point.amount))
            point.copy(cumulativeAmount = cumulative.toDouble())
        }
    }

    private fun buildGroupSeries(
        entries: List<TollEntryEntity>,
        selector: (TollEntryEntity) -> String
    ): List<TollChartPoint> {
        if (entries.isEmpty()) return emptyList()
        return entries
            .groupBy { selector(it).trim().ifBlank { "Não informado" } }
            .entries
            .map { (label, list) ->
                TollChartPoint(
                    key = label,
                    label = label,
                    amount = sumMoney(list.map { it.amount }),
                    count = list.size
                )
            }
            .sortedByDescending { it.amount }
    }

    private fun buildPeriodComparison(
        allEntries: List<TollEntryEntity>,
        filterState: TollFilterState,
        nowMs: Long
    ): TollPeriodComparisonReport? {
        if (allEntries.isEmpty()) return null

        val nonPeriodFiltered = allEntries.filter { entry ->
            val concPass = filterState.selectedConcessionaire == null ||
                entry.concessionaire.equals(filterState.selectedConcessionaire, ignoreCase = true)
            val hwPass = filterState.selectedHighway == null ||
                entry.highway.equals(filterState.selectedHighway, ignoreCase = true)
            val muniPass = filterState.selectedMunicipality == null ||
                entry.municipality.equals(filterState.selectedMunicipality, ignoreCase = true)
            concPass && hwPass && muniPass
        }

        val (title, curRange, prevRange) = when (filterState.periodFilter) {
            TollPeriodFilter.ALL, TollPeriodFilter.LAST_30_DAYS -> {
                val cur = ChartDateRange(startOfDay(nowMs - 29L * DAY_MS), endOfDay(nowMs))
                val prev = ChartDateRange(cur.startMs - 30L * DAY_MS, cur.startMs - 1L)
                Triple("Últimos 30 dias vs 30 dias anteriores", cur, prev)
            }
            TollPeriodFilter.LAST_7_DAYS -> {
                val cur = ChartDateRange(startOfDay(nowMs - 6L * DAY_MS), endOfDay(nowMs))
                val prev = ChartDateRange(cur.startMs - 7L * DAY_MS, cur.startMs - 1L)
                Triple("7 dias atuais vs 7 dias anteriores", cur, prev)
            }
            TollPeriodFilter.LAST_90_DAYS -> {
                val cur = ChartDateRange(startOfDay(nowMs - 89L * DAY_MS), endOfDay(nowMs))
                val prev = ChartDateRange(cur.startMs - 90L * DAY_MS, cur.startMs - 1L)
                Triple("90 dias atuais vs 90 dias anteriores", cur, prev)
            }
            TollPeriodFilter.CURRENT_YEAR -> {
                val calStart = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val cur = ChartDateRange(startOfDay(calStart.timeInMillis), endOfDay(nowMs))
                val prevStart = Calendar.getInstance().apply {
                    timeInMillis = cur.startMs
                    add(Calendar.YEAR, -1)
                }.timeInMillis
                val prevEnd = Calendar.getInstance().apply {
                    timeInMillis = cur.endMs
                    add(Calendar.YEAR, -1)
                }.timeInMillis
                Triple("Ano atual vs mesmo período anterior", cur, ChartDateRange(prevStart, prevEnd))
            }
            TollPeriodFilter.CUSTOM -> {
                val cur = resolvePeriodRange(
                    TollPeriodFilter.CUSTOM,
                    filterState.customStartMs,
                    filterState.customEndMs,
                    nowMs
                ) ?: return null
                val span = (cur.endMs - cur.startMs + 1L).coerceAtLeast(DAY_MS)
                Triple(
                    "Recorte (${Formatters.formatShortDate(cur.startMs)}–${Formatters.formatShortDate(cur.endMs)}) vs anterior",
                    cur,
                    ChartDateRange(cur.startMs - span, cur.startMs - 1L)
                )
            }
        }

        val curList = nonPeriodFiltered.filter { it.passageTimestamp in curRange.startMs..curRange.endMs }
        val prevList = nonPeriodFiltered.filter { it.passageTimestamp in prevRange.startMs..prevRange.endMs }

        val curAmount = sumMoney(curList.map { it.amount })
        val prevAmount = sumMoney(prevList.map { it.amount })
        val delta = subtractMoney(curAmount, prevAmount)
        val pct = if (prevAmount > 0.0) (delta / prevAmount) * 100.0 else null

        return TollPeriodComparisonReport(
            comparisonTitle = title,
            currentAmount = curAmount,
            previousAmount = prevAmount,
            deltaAmount = delta,
            deltaPercent = pct,
            currentCount = curList.size,
            previousCount = prevList.size,
            deltaCount = curList.size - prevList.size,
            previousHasData = prevList.isNotEmpty()
        )
    }

    fun resolvePeriodRange(
        periodFilter: TollPeriodFilter,
        customStartMs: Long?,
        customEndMs: Long?,
        nowMs: Long
    ): ChartDateRange? = when (periodFilter) {
        TollPeriodFilter.ALL -> null
        TollPeriodFilter.LAST_7_DAYS -> ChartDateRange(startOfDay(nowMs - 6L * DAY_MS), endOfDay(nowMs))
        TollPeriodFilter.LAST_30_DAYS -> ChartDateRange(startOfDay(nowMs - 29L * DAY_MS), endOfDay(nowMs))
        TollPeriodFilter.LAST_90_DAYS -> ChartDateRange(startOfDay(nowMs - 89L * DAY_MS), endOfDay(nowMs))
        TollPeriodFilter.CURRENT_YEAR -> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.MONTH, Calendar.JANUARY)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            ChartDateRange(startOfDay(cal.timeInMillis), endOfDay(nowMs))
        }
        TollPeriodFilter.CUSTOM -> {
            val s = customStartMs ?: (nowMs - 29L * DAY_MS)
            val e = customEndMs ?: nowMs
            ChartDateRange(startOfDay(minOf(s, e)), endOfDay(maxOf(s, e)))
        }
    }

    private fun startOfDay(ts: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun endOfDay(ts: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    private fun normalizeSearch(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(localeBr), Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    }
}
