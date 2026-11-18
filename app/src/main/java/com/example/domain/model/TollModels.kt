package com.example.domain.model

import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import java.util.UUID

enum class TollDuplicateStatus(val label: String) {
    NONE("Novo"),
    INTRA_PDF("Duplicado no mesmo PDF"),
    EXISTING_DB("Já cadastrado no histórico")
}

enum class TollDocumentStatus(val label: String) {
    READY("Pronto para salvar"),
    WARNING_UNPARSED("Com linhas pendentes de revisão"),
    WARNING_DUPLICATE_FILE("Arquivo já importado anteriormente"),
    FAILED_IMAGE_ONLY("PDF sem texto extraível (imagem/escaneado — sem OCR local)"),
    FAILED_NO_PASSAGES("Nenhuma passagem de pedágio identificada"),
    FAILED_READ("Falha na leitura do PDF")
}

/**
 * Linha incompleta ou não interpretada automaticamente durante a leitura do PDF.
 * Exibida ao usuário com trecho original e campos parciais para recuperação manual.
 */
data class TollUnparsedLine(
    val id: String = UUID.randomUUID().toString(),
    val pageNumber: Int,
    val lineNumber: Int,
    val rawText: String,
    val reason: String,
    val partialDateText: String = "",
    val partialTimeText: String = "",
    val partialConcessionaire: String = "",
    val partialHighway: String = "",
    val partialMunicipality: String = "",
    val partialAmount: Double? = null
)

/**
 * Rascunho editável de uma passagem identificada antes da persistência no Room.
 * Contém estritamente os campos permitidos.
 */
data class TollPassageDraft(
    val draftItemId: String = UUID.randomUUID().toString(),
    val pageNumber: Int = 1,
    val passageTimestamp: Long,
    val dateText: String,
    val timeText: String,
    val concessionaire: String,
    val highway: String,
    val municipality: String,
    val amount: Double,
    val sourcePdfName: String,
    val isPaid: Boolean = true,
    val isReimbursable: Boolean = true,
    val isReimbursed: Boolean = false,
    val duplicateStatus: TollDuplicateStatus = TollDuplicateStatus.NONE,
    val duplicateNote: String? = null,
    val isSelectedToSave: Boolean = true,
    val isManuallyEdited: Boolean = false
)

/**
 * Rascunho de importação de um único arquivo PDF selecionado.
 */
data class TollImportDocumentDraft(
    val draftId: String = UUID.randomUUID().toString(),
    val sourceFileName: String,
    val sourceUriString: String = "",
    val fileSha256: String = "",
    val tempCachedPdfPath: String = "",
    val pageCount: Int = 0,
    val batchCode: String,
    val weekStartMs: Long,
    val weekEndMs: Long,
    val weekLabel: String,
    val status: TollDocumentStatus,
    val errorMessage: String? = null,
    val passages: List<TollPassageDraft> = emptyList(),
    val unparsedLines: List<TollUnparsedLine> = emptyList(),
    val existingBatchConflictCode: String? = null,
    val reportedTotalAmount: Double? = null,
    val reportedTotalLabel: String? = null
) {
    val selectedPassages: List<TollPassageDraft>
        get() = passages.filter { it.isSelectedToSave }

    val selectedTotalAmount: Double
        get() = selectedPassages.sumOf { it.amount }

    val duplicateCount: Int
        get() = passages.count { it.duplicateStatus != TollDuplicateStatus.NONE }

    val canSave: Boolean
        get() = selectedPassages.isNotEmpty() &&
            status != TollDocumentStatus.FAILED_IMAGE_ONLY &&
            status != TollDocumentStatus.FAILED_READ
}

data class TollMultiImportSummary(
    val totalFiles: Int = 0,
    val readyFilesCount: Int = 0,
    val failedFilesCount: Int = 0,
    val totalIdentifiedPassages: Int = 0,
    val totalSelectedPassages: Int = 0,
    val totalSelectedAmount: Double = 0.0,
    val totalDuplicatesDetected: Int = 0,
    val totalUnparsedLines: Int = 0
)

enum class TollViewMode(val label: String) {
    WEEKLY("VISÃO SEMANAL"),
    CONSOLIDATED("HISTÓRICO CONSOLIDADO")
}

enum class TollPeriodFilter(val label: String) {
    ALL("Todo histórico"),
    LAST_7_DAYS("7 dias"),
    LAST_30_DAYS("30 dias"),
    LAST_90_DAYS("90 dias"),
    CURRENT_YEAR("Ano atual"),
    CUSTOM("Personalizado")
}

enum class TollChartCategory(val label: String) {
    BY_DAY("Por Dia"),
    BY_WEEK("Por Semana"),
    BY_MONTH("Por Mês"),
    BY_CONCESSIONAIRE("Concessionária"),
    BY_MUNICIPALITY("Município"),
    PASSAGE_COUNT("Qtd. Passagens"),
    EVOLUTION("Evolução"),
    PERIOD_COMPARE("Comparativo")
}

data class TollFilterState(
    val searchQuery: String = "",
    val periodFilter: TollPeriodFilter = TollPeriodFilter.ALL,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null,
    val selectedConcessionaire: String? = null,
    val selectedHighway: String? = null,
    val selectedMunicipality: String? = null,
    val minAmount: Double? = null,
    val maxAmount: Double? = null
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            periodFilter != TollPeriodFilter.ALL ||
            selectedConcessionaire != null ||
            selectedHighway != null ||
            selectedMunicipality != null ||
            minAmount != null ||
            maxAmount != null
}

enum class TollReportReimbursementStatus(val label: String) {
    AWAITING_REIMBURSEMENT("Aguardando reembolso"),
    PARTIALLY_REIMBURSED("Parcialmente reembolsado"),
    FULLY_REIMBURSED("Totalmente reembolsado"),
    NOT_REIMBURSABLE("Não reembolsável")
}

data class TollBatchReimburseResult(
    val batchId: Long,
    val batchCode: String,
    val updatedCount: Int,
    val updatedAmount: Double
)

data class TollReportAuditSummary(
    val batchId: Long,
    val batchCode: String,
    val sourceFileName: String,
    val weekLabel: String,
    val reconciliationAvailable: Boolean,
    val reportedTotalAmount: Double?,
    val reportedTotalLabel: String?,
    val calculatedTotalAmount: Double,
    val differenceAmount: Double,
    val matchesPdfTotal: Boolean,
    val duplicateEntriesCount: Int,
    val incompleteFieldsCount: Int,
    val unparsedLinesCount: Int,
    val hasAnyInconsistency: Boolean,
    val inconsistencyReasons: List<String> = emptyList(),
    val flaggedEntryIds: Set<Long> = emptySet()
)

data class TollAuditOverview(
    val reportAudits: List<TollReportAuditSummary> = emptyList(),
    val reportsWithIssuesCount: Int = 0,
    val reportsMatchedCount: Int = 0,
    val reportsUnavailableCount: Int = 0,
    val totalDivergenceAmount: Double = 0.0
)

data class TollSmartReimbursementDashboard(
    val paidTotalAmount: Double = 0.0,
    val reimbursableTotalAmount: Double = 0.0,
    val reimbursedTotalAmount: Double = 0.0,
    val pendingReimbursementAmount: Double = 0.0,
    val reimbursedPercentByValue: Double = 0.0,
    val passagesCount: Int = 0,
    val reimbursableCount: Int = 0,
    val reimbursedCount: Int = 0,
    val pendingCount: Int = 0,
    val totalReportsCount: Int = 0,
    val fullyReimbursedReportsCount: Int = 0,
    val partiallyReimbursedReportsCount: Int = 0,
    val awaitingReimbursementReportsCount: Int = 0,
    val notReimbursableReportsCount: Int = 0
)

data class TollMonthlyComparisonRow(
    val monthKey: String,
    val monthLabel: String,
    val spentAmount: Double,
    val reimbursedAmount: Double,
    val pendingAmount: Double,
    val nonReimbursableAmount: Double,
    val passageCount: Int,
    val reimbursableCount: Int,
    val reimbursedPercentByValue: Double,
    val previousMonthDeltaAmount: Double? = null,
    val previousMonthDeltaPercent: Double? = null
)

data class TollTwoMonthsComparison(
    val monthA: TollMonthlyComparisonRow,
    val monthB: TollMonthlyComparisonRow,
    val spentDeltaAmount: Double,
    val spentDeltaPercent: Double?,
    val reimbursedDeltaAmount: Double,
    val pendingDeltaAmount: Double,
    val passageCountDelta: Int
)

data class TollDuplicatePdfPrompt(
    val draftId: String,
    val incomingFileName: String,
    val existingBatchCode: String,
    val existingFileName: String,
    val existingImportedAt: Long,
    val existingWeekLabel: String,
    val existingPassagesCount: Int,
    val matchReason: String
)

data class TollPassageOriginInfo(
    val entry: TollEntryEntity,
    val sourcePdfName: String,
    val batchCode: String,
    val importedAt: Long?,
    val periodLabel: String
)

data class TollWeeklySummary(
    val batch: TollImportBatchEntity,
    val entries: List<TollEntryEntity>,
    val totalAmount: Double,
    val passagesCount: Int,
    val averageAmount: Double,
    val distinctConcessionairesCount: Int,
    val distinctMunicipalitiesCount: Int,
    val reimbursedAmount: Double,
    val pendingReimbursementAmount: Double,
    val reimbursableAmount: Double = entries.filter { it.isReimbursable }.sumOf { it.amount },
    val reimbursedPercentByValue: Double = 0.0,
    val reimbursableCount: Int = entries.count { it.isReimbursable },
    val reimbursedCount: Int = entries.count { it.isReimbursable && it.isReimbursed },
    val pendingReimbursementCount: Int = entries.count { it.isReimbursable && !it.isReimbursed },
    val reimbursementStatus: TollReportReimbursementStatus = computeReportReimbursementStatus(
        reimbursableCount = entries.count { it.isReimbursable },
        reimbursedCount = entries.count { it.isReimbursable && it.isReimbursed },
        pendingCount = entries.count { it.isReimbursable && !it.isReimbursed }
    ),
    val auditSummary: TollReportAuditSummary? = null
)

internal fun computeReportReimbursementStatus(
    reimbursableCount: Int,
    reimbursedCount: Int,
    pendingCount: Int
): TollReportReimbursementStatus = when {
    reimbursableCount <= 0 -> TollReportReimbursementStatus.NOT_REIMBURSABLE
    reimbursedCount <= 0 -> TollReportReimbursementStatus.AWAITING_REIMBURSEMENT
    pendingCount <= 0 -> TollReportReimbursementStatus.FULLY_REIMBURSED
    else -> TollReportReimbursementStatus.PARTIALLY_REIMBURSED
}

data class TollConsolidatedSummary(
    val totalAccumulatedAmount: Double = 0.0,
    val totalPassagesCount: Int = 0,
    val averagePassageAmount: Double = 0.0,
    val filteredTotalAmount: Double = 0.0,
    val filteredPassagesCount: Int = 0,
    val filteredAverageAmount: Double = 0.0,
    val distinctConcessionairesCount: Int = 0,
    val distinctMunicipalitiesCount: Int = 0,
    val distinctBatchesCount: Int = 0,
    val paidTotalAmount: Double = 0.0,
    val reimbursableTotalAmount: Double = 0.0,
    val reimbursedTotalAmount: Double = 0.0,
    val pendingReimbursementAmount: Double = 0.0
)

data class TollChartPoint(
    val key: String,
    val label: String,
    val amount: Double,
    val count: Int,
    val cumulativeAmount: Double = 0.0
)

data class TollPeriodComparisonReport(
    val comparisonTitle: String,
    val currentAmount: Double,
    val previousAmount: Double,
    val deltaAmount: Double,
    val deltaPercent: Double?,
    val currentCount: Int,
    val previousCount: Int,
    val deltaCount: Int,
    val previousHasData: Boolean
)

data class TollAnalyticsReport(
    val consolidated: TollConsolidatedSummary = TollConsolidatedSummary(),
    val smartDashboard: TollSmartReimbursementDashboard = TollSmartReimbursementDashboard(),
    val auditOverview: TollAuditOverview = TollAuditOverview(),
    val monthlyComparisons: List<TollMonthlyComparisonRow> = emptyList(),
    val dailySpendSeries: List<TollChartPoint> = emptyList(),
    val weeklySpendSeries: List<TollChartPoint> = emptyList(),
    val monthlySpendSeries: List<TollChartPoint> = emptyList(),
    val spendByConcessionaire: List<TollChartPoint> = emptyList(),
    val spendByMunicipality: List<TollChartPoint> = emptyList(),
    val passageCountByPeriod: List<TollChartPoint> = emptyList(),
    val historicalEvolutionSeries: List<TollChartPoint> = emptyList(),
    val periodComparison: TollPeriodComparisonReport? = null,
    val availableConcessionaires: List<String> = emptyList(),
    val availableHighways: List<String> = emptyList(),
    val availableMunicipalities: List<String> = emptyList()
)

data class ReimbursableTollsSummary(
    val totalCount: Int = 0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val reimbursableAmount: Double = 0.0,
    val reimbursedAmount: Double = 0.0,
    val pendingReimbursementAmount: Double = 0.0,
    val reimbursedPercentByValue: Double = 0.0,
    val recentEntries: List<TollEntryEntity> = emptyList()
)
