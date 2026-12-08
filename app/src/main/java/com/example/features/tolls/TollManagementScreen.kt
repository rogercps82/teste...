package com.example.features.tolls

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import com.example.ui.components.rememberAutovexAnimatedNumericText
import com.example.ui.components.AutovexDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TollChartCategory
import com.example.domain.model.TollPassageDraft
import com.example.domain.model.TollPassageOriginInfo
import com.example.domain.model.TollPaymentMethod
import com.example.domain.model.TollPeriodFilter
import com.example.domain.model.TollReportReimbursementStatus
import com.example.domain.model.TollUnparsedLine
import com.example.domain.model.TollViewMode
import com.example.domain.model.TollWeeklySummary
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.AutovexScreenHeader
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint
import java.io.File

@Composable
fun TollManagementScreen(
    uiState: TollManagementUiState,
    onProcessPdfUris: (List<Uri>) -> Unit,
    onSelectPreviewDraft: (String) -> Unit,
    onRemovePreviewDraft: (String) -> Unit,
    onToggleDraftPassage: (String, String) -> Unit,
    onEditDraftPassage: (String, String, String, String, String, String, String, String, Boolean, Boolean) -> Unit,
    onRecoverUnparsedLine: (String, String, String, String, String, String, String, String) -> Unit,
    onDismissUnparsedLine: (String, String) -> Unit,
    onSaveSingleDraft: (String) -> Unit,
    onSaveAllDrafts: () -> Unit,
    onCancelImport: () -> Unit,
    onSetViewMode: (TollViewMode) -> Unit,
    onSelectWeeklyBatch: (Long) -> Unit,
    onSelectChartCategory: (TollChartCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectPeriodFilter: (TollPeriodFilter) -> Unit,
    onSetCustomDateRange: (Long, Long) -> Unit,
    onSelectConcessionaire: (String?) -> Unit,
    onSelectHighway: (String?) -> Unit,
    onSelectMunicipality: (String?) -> Unit,
    onApplyAmountRange: (String, String) -> Unit,
    onClearFilters: () -> Unit,
    onUpdateSavedEntry: (TollEntryEntity, String, String, String, String, String, String, Boolean, Boolean, Boolean) -> Unit,
    onToggleReimbursed: (TollEntryEntity) -> Unit,
    onDeleteSavedEntry: (Long) -> Unit,
    onDeleteBatch: (Long) -> Unit,
    onResolveStoredPdfUri: (TollImportBatchEntity) -> Uri?,
    onNotifyMessage: (String?, String?) -> Unit,
    onDismissMessage: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onMarkBatchReimbursed: (Long) -> Unit = {},
    onSelectCompareMonths: (String?, String?) -> Unit = { _, _ -> },
    onCancelDuplicatePdf: (String) -> Unit = {},
    onProceedDuplicatePdf: (String) -> Unit = {},
    onResolvePassageOrigin: (TollEntryEntity) -> TollPassageOriginInfo? = { null },
    onOpenManualTollDialog: () -> Unit = {},
    onDismissManualTollDialog: () -> Unit = {},
    onManualDateChanged: (String) -> Unit = {},
    onManualTimeChanged: (String) -> Unit = {},
    onManualHighwayChanged: (String) -> Unit = {},
    onManualPlazaChanged: (String) -> Unit = {},
    onManualConcessionaireChanged: (String) -> Unit = {},
    onManualAmountChanged: (String) -> Unit = {},
    onManualPaymentMethodChanged: (TollPaymentMethod) -> Unit = {},
    onManualTripSelected: (Long?) -> Unit = {},
    onManualReimbursableChanged: (Boolean) -> Unit = {},
    onProcessManualTicketOcr: (Uri, File?) -> Unit = { _, _ -> },
    onSubmitManualToll: () -> Unit = {},
    onDismissManualDuplicateDialog: () -> Unit = {},
    onConfirmSaveManualDespiteDuplicate: () -> Unit = {},
    onUpdateSavedManualEntry: (
        entry: TollEntryEntity,
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        municipality: String,
        plaza: String,
        paymentMethod: String,
        amountRaw: String,
        isPaid: Boolean,
        isReimbursable: Boolean,
        isReimbursed: Boolean,
        tripId: Long?
    ) -> Unit = { entry, d, t, c, h, m, _, _, a, p, r1, r2, _ ->
        onUpdateSavedEntry(entry, d, t, c, h, m, a, p, r1, r2)
    },
    onShowOcrDetails: () -> Unit = {},
    onDismissOcrDetails: () -> Unit = {},
    onOpenAssociateTripDialog: (TollEntryEntity) -> Unit = {},
    onDismissAssociateTripDialog: () -> Unit = {},
    onAssociationSearchQueryChanged: (String) -> Unit = {},
    onToggleShowOnlySuggestionsInAssociation: (Boolean) -> Unit = {},
    onSelectTripForAssociation: (Long) -> Unit = {},
    onRequestConfirmTripAssociation: () -> Unit = {},
    onCancelConfirmTripAssociation: () -> Unit = {},
    onConfirmTripAssociation: () -> Unit = {}
) {
    BackHandler(onBack = onNavigateBack)

    val fuelTheme = LocalFuelVisualTheme.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var editingDraftTarget by remember { mutableStateOf<Pair<String, TollPassageDraft>?>(null) }
    var recoveringUnparsedTarget by remember { mutableStateOf<Pair<String, TollUnparsedLine>?>(null) }
    var editingSavedEntry by remember { mutableStateOf<TollEntryEntity?>(null) }
    var entryToDelete by remember { mutableStateOf<TollEntryEntity?>(null) }
    var batchToDelete by remember { mutableStateOf<TollWeeklySummary?>(null) }
    var batchToMarkReimbursed by remember { mutableStateOf<TollWeeklySummary?>(null) }
    var passageOriginToInspect by remember { mutableStateOf<TollPassageOriginInfo?>(null) }
    var showCustomStartPicker by remember { mutableStateOf(false) }
    var showCustomEndPicker by remember { mutableStateOf(false) }
    var missingPdfDialogBatch by remember { mutableStateOf<TollImportBatchEntity?>(null) }

    val singlePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onProcessPdfUris(listOf(uri))
    }

    val multiPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onProcessPdfUris(uris)
    }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    fun openStoredPdf(batch: TollImportBatchEntity) {
        val uri = onResolveStoredPdfUri(batch)
        if (uri == null) {
            missingPdfDialogBatch = batch
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(viewIntent, "Abrir extrato Veloe (PDF)"))
        } catch (_: ActivityNotFoundException) {
            onNotifyMessage(null, "Nenhum leitor de PDF encontrado no aparelho para abrir '${batch.sourceFileName}'.")
        } catch (e: Exception) {
            onNotifyMessage(null, e.message ?: "Não foi possível abrir o PDF salvo.")
        }
    }

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("toll_management_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                AutovexScreenHeader(
                    title = "GESTÃO DE PEDÁGIOS",
                    subtitle = "Extratos Veloe PDF • 100% Offline • Reembolsáveis",
                    icon = Icons.Filled.ReceiptLong,
                    onNavigateBack = onNavigateBack,
                    accentColor = fuelTheme.primary,
                    backTestTag = "btn_back_tolls",
                    headerTestTag = "toll_header_panel"
                )

                if (uiState.isLoading) {
                    AutovexLoadingState(
                        message = "CARREGANDO PEDÁGIOS",
                        subtitle = "Sincronizando passagens, extratos e conciliação...",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val allFlaggedIds = remember(uiState.analyticsReport.auditOverview) {
                        uiState.analyticsReport.auditOverview.reportAudits
                            .flatMap { it.flaggedEntryIds }
                            .toSet()
                    }
                    val tripsById = remember(uiState.allTrips) {
                        uiState.allTrips.associateBy { it.id }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp)
                            .testTag("toll_scroll_container"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            TollPdfImportControlCard(
                                isExtracting = uiState.isExtractingPdfs,
                                onImportSingle = { singlePdfLauncher.launch(arrayOf("application/pdf")) },
                                onImportMultiple = { multiPdfLauncher.launch(arrayOf("application/pdf")) },
                                onOpenManualEntry = onOpenManualTollDialog
                            )
                        }

                        item {
                            TollSmartReimbursementDashboardPanel(
                                dashboard = uiState.analyticsReport.smartDashboard,
                                hasActiveFilters = uiState.filterState.hasActiveFilters
                            )
                        }

                        if (uiState.importDrafts.isNotEmpty()) {
                            item {
                                TollImportPreviewSection(
                                    drafts = uiState.importDrafts,
                                    activeDraftId = uiState.activePreviewDraftId,
                                    summary = uiState.multiImportSummary,
                                    isSaving = uiState.isSavingImport,
                                    onSelectDraft = onSelectPreviewDraft,
                                    onRemoveDraft = onRemovePreviewDraft,
                                    onTogglePassageSelected = onToggleDraftPassage,
                                    onEditDraftPassage = { draftId, passage ->
                                        editingDraftTarget = draftId to passage
                                    },
                                    onRecoverUnparsedLine = { draftId, line ->
                                        recoveringUnparsedTarget = draftId to line
                                    },
                                    onDismissUnparsedLine = onDismissUnparsedLine,
                                    onSaveSingleDraft = onSaveSingleDraft,
                                    onSaveAllDrafts = onSaveAllDrafts,
                                    onCancelAll = onCancelImport
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TollViewModeButton(
                                    label = TollViewMode.WEEKLY.label,
                                    selected = uiState.viewMode == TollViewMode.WEEKLY,
                                    accent = fuelTheme.primary,
                                    onClick = { onSetViewMode(TollViewMode.WEEKLY) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "tab_toll_weekly"
                                )
                                TollViewModeButton(
                                    label = TollViewMode.CONSOLIDATED.label,
                                    selected = uiState.viewMode == TollViewMode.CONSOLIDATED,
                                    accent = fuelTheme.highlight,
                                    onClick = { onSetViewMode(TollViewMode.CONSOLIDATED) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "tab_toll_consolidated"
                                )
                            }
                        }

                        if (uiState.viewMode == TollViewMode.WEEKLY) {
                            val manualEntries = uiState.filteredEntries.filter { it.entryOrigin == "MANUAL" }
                            if (uiState.weeklySummaries.isEmpty() && manualEntries.isEmpty()) {
                                item {
                                    TollEmptyHistoryPanel(
                                        title = "Nenhuma passagem de pedágio registrada",
                                        subtitle = "Importe extratos Veloe em PDF ou adicione passagens manualmente (com ou sem leitura OCR do ticket) acima."
                                    )
                                }
                            } else {
                                if (uiState.weeklySummaries.isNotEmpty()) {
                                    item {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(uiState.weeklySummaries, key = { it.batch.id }) { summary ->
                                                val selected = summary.batch.id == uiState.selectedBatchId
                                                TollFilterChip(
                                                    label = "${summary.batch.weekLabel} (${summary.passagesCount})",
                                                    selected = selected,
                                                    accent = fuelTheme.primary,
                                                    onClick = { onSelectWeeklyBatch(summary.batch.id) },
                                                    testTag = "chip_batch_${summary.batch.id}"
                                                )
                                            }
                                        }
                                    }

                                    uiState.selectedWeeklySummary?.let { weekly ->
                                        item {
                                            AnimatedContent(
                                                targetState = weekly,
                                                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                                                label = "weekly_summary_anim"
                                            ) { currentWeekly ->
                                                TollWeeklySummaryCard(
                                                    summary = currentWeekly,
                                                    isOperating = uiState.isOperating,
                                                    onOpenPdf = { openStoredPdf(currentWeekly.batch) },
                                                    onDeleteBatch = { batchToDelete = currentWeekly },
                                                    onRequestBatchReimburse = { batchToMarkReimbursed = currentWeekly }
                                                )
                                            }
                                        }

                                        items(weekly.entries, key = { "weekly_${it.id}" }) { entry ->
                                            TollSavedPassageCard(
                                                entry = entry,
                                                linkedTrip = entry.tripId?.let { tripsById[it] },
                                                isFlaggedInAudit = entry.id in allFlaggedIds,
                                                onShowOrigin = { passageOriginToInspect = onResolvePassageOrigin(entry) },
                                                onAssociateTrip = { onOpenAssociateTripDialog(entry) },
                                                onEdit = { editingSavedEntry = entry },
                                                onDelete = { entryToDelete = entry },
                                                onToggleReimbursed = { onToggleReimbursed(entry) }
                                            )
                                        }
                                    }
                                }

                                if (manualEntries.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "LANÇAMENTOS MANUAIS (${manualEntries.size})",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = RajdhaniFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                letterSpacing = 0.8.sp
                                            ),
                                            modifier = Modifier.testTag("header_manual_toll_entries")
                                        )
                                    }
                                    items(manualEntries, key = { "weekly_manual_${it.id}" }) { entry ->
                                        TollSavedPassageCard(
                                            entry = entry,
                                            linkedTrip = entry.tripId?.let { tripsById[it] },
                                            isFlaggedInAudit = entry.id in allFlaggedIds,
                                            onShowOrigin = { passageOriginToInspect = onResolvePassageOrigin(entry) },
                                            onAssociateTrip = { onOpenAssociateTripDialog(entry) },
                                            onEdit = { editingSavedEntry = entry },
                                            onDelete = { entryToDelete = entry },
                                            onToggleReimbursed = { onToggleReimbursed(entry) }
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                TollConsolidatedSummaryCard(
                                    summary = uiState.analyticsReport.consolidated,
                                    hasActiveFilters = uiState.filterState.hasActiveFilters
                                )
                            }

                            item {
                                TollFiltersPanel(
                                    filterState = uiState.filterState,
                                    report = uiState.analyticsReport,
                                    onSearchQueryChange = onSearchQueryChange,
                                    onSelectPeriod = onSelectPeriodFilter,
                                    onPickCustomStart = { showCustomStartPicker = true },
                                    onPickCustomEnd = { showCustomEndPicker = true },
                                    onSelectConcessionaire = onSelectConcessionaire,
                                    onSelectHighway = onSelectHighway,
                                    onSelectMunicipality = onSelectMunicipality,
                                    onApplyAmountRange = onApplyAmountRange,
                                    onClearFilters = onClearFilters
                                )
                            }

                            item {
                                TollAuditOverviewPanel(
                                    overview = uiState.analyticsReport.auditOverview,
                                    onSelectBatch = { batchId ->
                                        onSelectWeeklyBatch(batchId)
                                        onSetViewMode(TollViewMode.WEEKLY)
                                    }
                                )
                            }

                            item {
                                TollMonthlyComparisonPanel(
                                    rows = uiState.analyticsReport.monthlyComparisons,
                                    twoMonthsComparison = uiState.twoMonthsComparison,
                                    onSelectCompareMonths = onSelectCompareMonths
                                )
                            }

                            item {
                                TollAnalyticsChartsPanel(
                                    selectedCategory = uiState.selectedChartCategory,
                                    report = uiState.analyticsReport,
                                    onSelectCategory = onSelectChartCategory
                                )
                            }

                            if (uiState.filteredEntries.isEmpty()) {
                                item {
                                    TollEmptyHistoryPanel(
                                        title = "Nenhuma passagem encontrada neste filtro",
                                        subtitle = "Importe extratos PDF da Veloe ou ajuste os filtros combináveis acima."
                                    )
                                }
                            } else {
                                item {
                                    Text(
                                        text = "HISTÓRICO INDIVIDUAL (${uiState.filteredEntries.size} PASSAGENS)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            color = TextMuted,
                                            letterSpacing = 0.8.sp
                                        )
                                    )
                                }
                                items(uiState.filteredEntries, key = { "hist_${it.id}" }) { entry ->
                                    TollSavedPassageCard(
                                        entry = entry,
                                        linkedTrip = entry.tripId?.let { tripsById[it] },
                                        isFlaggedInAudit = entry.id in allFlaggedIds,
                                        onShowOrigin = { passageOriginToInspect = onResolvePassageOrigin(entry) },
                                        onAssociateTrip = { onOpenAssociateTripDialog(entry) },
                                        onEdit = { editingSavedEntry = entry },
                                        onDelete = { entryToDelete = entry },
                                        onToggleReimbursed = { onToggleReimbursed(entry) }
                                    )
                                }
                            }
                        }

                        item {
                            TollReimbursementHistoryPanel(history = uiState.reimbursementHistory)
                        }

                        item { Spacer(modifier = Modifier.height(26.dp)) }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }

    // Editor de passagem na prévia
    editingDraftTarget?.let { (draftId, passage) ->
        TollPassageEditorDialog(
            title = "EDITAR PASSAGEM NA PRÉVIA",
            initialDateText = passage.dateText,
            initialTimeText = passage.timeText,
            initialConcessionaire = passage.concessionaire,
            initialHighway = passage.highway,
            initialMunicipality = passage.municipality,
            initialAmountRaw = Formatters.formatNumber(passage.amount, 2).replace(".", ""),
            initialIsPaid = passage.isPaid,
            initialIsReimbursable = passage.isReimbursable,
            onDismiss = { editingDraftTarget = null },
            onConfirm = { date, time, conc, hw, muni, amountRaw, paid, reimbursable, _ ->
                onEditDraftPassage(draftId, passage.draftItemId, date, time, conc, hw, muni, amountRaw, paid, reimbursable)
                editingDraftTarget = null
            }
        )
    }

    // Recuperação manual de linha incompleta
    recoveringUnparsedTarget?.let { (draftId, unparsed) ->
        TollPassageEditorDialog(
            title = "RECUPERAR LINHA DO PDF (PÁG. ${unparsed.pageNumber})",
            initialDateText = unparsed.partialDateText,
            initialTimeText = unparsed.partialTimeText,
            initialConcessionaire = unparsed.partialConcessionaire,
            initialHighway = unparsed.partialHighway,
            initialMunicipality = unparsed.partialMunicipality,
            initialAmountRaw = unparsed.partialAmount?.let { Formatters.formatNumber(it, 2).replace(".", "") }.orEmpty(),
            initialIsPaid = true,
            initialIsReimbursable = true,
            onDismiss = { recoveringUnparsedTarget = null },
            onConfirm = { date, time, conc, hw, muni, amountRaw, _, _, _ ->
                onRecoverUnparsedLine(draftId, unparsed.id, date, time, conc, hw, muni, amountRaw)
                recoveringUnparsedTarget = null
            }
        )
    }

    // Editor de passagem já salva no Room
    editingSavedEntry?.let { entry ->
        val isManual = entry.entryOrigin == "MANUAL"
        TollPassageEditorDialog(
            title = if (isManual) "EDITAR PEDÁGIO MANUAL" else "EDITAR PASSAGEM SALVA",
            initialDateText = entry.dateText,
            initialTimeText = entry.timeText,
            initialConcessionaire = entry.concessionaire,
            initialHighway = entry.highway,
            initialMunicipality = entry.municipality,
            initialAmountRaw = Formatters.formatNumber(entry.amount, 2).replace(".", ""),
            initialIsPaid = entry.isPaid,
            initialIsReimbursable = entry.isReimbursable,
            showReimbursedToggle = true,
            initialIsReimbursed = entry.isReimbursed,
            isManualOrigin = isManual,
            initialPlaza = entry.plaza,
            initialPaymentMethod = entry.paymentMethod,
            initialTripId = entry.tripId,
            finishedWorkTrips = uiState.finishedWorkTrips,
            onDismiss = { editingSavedEntry = null },
            onConfirmWithManualExtras = { date, time, conc, hw, muni, plaza, payment, amountRaw, paid, reimbursable, reimbursed, tripId ->
                onUpdateSavedManualEntry(
                    entry,
                    date,
                    time,
                    conc,
                    hw,
                    muni,
                    plaza,
                    payment,
                    amountRaw,
                    paid,
                    reimbursable,
                    reimbursed,
                    tripId
                )
                editingSavedEntry = null
            },
            onConfirm = { date, time, conc, hw, muni, amountRaw, paid, reimbursable, reimbursed ->
                onUpdateSavedEntry(entry, date, time, conc, hw, muni, amountRaw, paid, reimbursable, reimbursed)
                editingSavedEntry = null
            }
        )
    }

    if (uiState.manualEntryState.isOpen) {
        TollManualEntryDialog(
            state = uiState.manualEntryState,
            onDismiss = onDismissManualTollDialog,
            onDateChanged = onManualDateChanged,
            onTimeChanged = onManualTimeChanged,
            onHighwayChanged = onManualHighwayChanged,
            onPlazaChanged = onManualPlazaChanged,
            onConcessionaireChanged = onManualConcessionaireChanged,
            onAmountChanged = onManualAmountChanged,
            onPaymentMethodChanged = onManualPaymentMethodChanged,
            onTripSelected = onManualTripSelected,
            onReimbursableChanged = onManualReimbursableChanged,
            onProcessTicketOcr = onProcessManualTicketOcr,
            onNotifyError = { err -> onNotifyMessage(null, err) },
            onSubmit = onSubmitManualToll,
            onShowOcrDetails = onShowOcrDetails,
            onDismissOcrDetails = onDismissOcrDetails
        )
    }

    if (uiState.pendingManualDuplicateConflicts.isNotEmpty()) {
        TollManualDuplicateDialog(
            conflicts = uiState.pendingManualDuplicateConflicts,
            onCancel = onDismissManualDuplicateDialog,
            onConfirmSaveAnyway = onConfirmSaveManualDespiteDuplicate
        )
    }

    // Confirmação de exclusão de passagem
    entryToDelete?.let { target ->
        AutovexDialog(
            onDismissRequest = { entryToDelete = null },
            title = "EXCLUIR PASSAGEM",
            icon = Icons.Filled.Delete,
            message = "Remover '${target.concessionaire}' (${target.dateText} • ${Formatters.formatCurrency(target.amount)})?",
            confirmText = "EXCLUIR",
            onConfirm = {
                onDeleteSavedEntry(target.id)
                entryToDelete = null
            },
            dismissText = "CANCELAR",
            onDismiss = { entryToDelete = null },
            accentColor = fuelTheme.primary,
            confirmAccentColor = StatusRed,
            confirmButtonTestTag = "btn_confirm_delete_toll_entry"
        )
    }

    // Confirmação detalhada de exclusão de relatório/lote inteiro
    batchToDelete?.let { summary ->
        TollDeleteBatchConfirmDialog(
            summary = summary,
            onDismiss = { batchToDelete = null },
            onConfirmDelete = {
                onDeleteBatch(summary.batch.id)
                batchToDelete = null
            }
        )
    }

    // Proteção contra PDF duplicado
    uiState.activeDuplicatePdfPrompt?.let { prompt ->
        TollDuplicatePdfDialog(
            prompt = prompt,
            onCancelDuplicate = { onCancelDuplicatePdf(prompt.draftId) },
            onProceedAnyway = { onProceedDuplicatePdf(prompt.draftId) }
        )
    }

    // Origem da passagem salva
    passageOriginToInspect?.let { origin ->
        val linkedTrip = origin.entry.tripId?.let { id ->
            uiState.allTrips.firstOrNull { it.id == id }
        }
        TollPassageOriginDialog(
            origin = origin,
            onDismiss = { passageOriginToInspect = null },
            linkedTrip = linkedTrip,
            onAssociateTrip = if (origin.entry.tripId == null) {
                {
                    val target = origin.entry
                    passageOriginToInspect = null
                    onOpenAssociateTripDialog(target)
                }
            } else {
                null
            }
        )
    }

    if (uiState.tripAssociationState.isOpen && !uiState.tripAssociationState.isConfirmStep) {
        TollAssociateTripDialog(
            state = uiState.tripAssociationState,
            onDismiss = onDismissAssociateTripDialog,
            onSearchQueryChange = onAssociationSearchQueryChanged,
            onToggleShowOnlySuggestions = onToggleShowOnlySuggestionsInAssociation,
            onSelectTrip = onSelectTripForAssociation,
            onRequestConfirm = onRequestConfirmTripAssociation
        )
    }

    if (uiState.tripAssociationState.isOpen && uiState.tripAssociationState.isConfirmStep) {
        TollConfirmTripAssociationDialog(
            state = uiState.tripAssociationState,
            onBack = onCancelConfirmTripAssociation,
            onDismiss = onDismissAssociateTripDialog,
            onConfirm = onConfirmTripAssociation
        )
    }

    // Confirmação de marcação de reembolso em lote por PDF/relatório
    batchToMarkReimbursed?.let { target ->
        AutovexDialog(
            onDismissRequest = { batchToMarkReimbursed = null },
            title = "REEMBOLSO EM LOTE",
            icon = Icons.Filled.CheckCircle,
            confirmText = "CONFIRMAR REEMBOLSO",
            onConfirm = {
                onMarkBatchReimbursed(target.batch.id)
                batchToMarkReimbursed = null
            },
            dismissText = "CANCELAR",
            onDismiss = { batchToMarkReimbursed = null },
            accentColor = StatusGreen,
            confirmAccentColor = StatusGreen,
            testTag = "dialog_confirm_batch_reimburse",
            confirmButtonTestTag = "btn_confirm_batch_reimburse",
            dismissButtonTestTag = "btn_cancel_batch_reimburse"
        ) {
            Text(
                "Confirma marcar todas as passagens pendentes deste relatório como reembolso pago?",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold)
            )
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = StatusGreen,
                hasAccentSeam = true,
                contentPadding = PaddingValues(10.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Relatório/PDF: ${target.batch.sourceFileName}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Lote: ${target.batch.batchCode} (${target.batch.weekLabel})",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                    )
                    Text(
                        text = "Passagens pendentes a atualizar: ${target.pendingReimbursementCount} de ${target.passagesCount}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                    )
                    if (target.reimbursedCount > 0) {
                        Text(
                            text = "Já reembolsadas (preservadas): ${target.reimbursedCount}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                        )
                    }
                    Text(
                        text = rememberAutovexAnimatedNumericText("Valor total correspondente: ${Formatters.formatCurrency(target.pendingReimbursementAmount)}"),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    missingPdfDialogBatch?.let { batch ->
        AutovexDialog(
            onDismissRequest = { missingPdfDialogBatch = null },
            title = "PDF ORIGINAL INDISPONÍVEL",
            icon = Icons.Filled.PictureAsPdf,
            message = "O arquivo '${batch.sourceFileName}' (lote ${batch.batchCode}) não possui cópia PDF local armazenada neste aparelho (ex.: lote restaurado apenas via backup JSON).",
            confirmText = "OK",
            onConfirm = { missingPdfDialogBatch = null },
            dismissText = null,
            onDismiss = null,
            accentColor = fuelTheme.primary
        )
    }

    if (showCustomStartPicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.filterState.customStartMs ?: System.currentTimeMillis(),
            onDismiss = { showCustomStartPicker = false },
            onDateSelected = { start ->
                showCustomStartPicker = false
                onSetCustomDateRange(start, uiState.filterState.customEndMs ?: System.currentTimeMillis())
            }
        )
    }

    if (showCustomEndPicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.filterState.customEndMs ?: System.currentTimeMillis(),
            onDismiss = { showCustomEndPicker = false },
            onDateSelected = { end ->
                showCustomEndPicker = false
                onSetCustomDateRange(uiState.filterState.customStartMs ?: (end - 7L * 86_400_000L), end)
            }
        )
    }
}

@Composable
private fun TollPdfImportControlCard(
    isExtracting: Boolean,
    onImportSingle: () -> Unit,
    onImportMultiple: () -> Unit,
    onOpenManualEntry: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "toll_import_control_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "IMPORTAÇÃO VELOE (PDF) & LANÇAMENTO MANUAL",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Leitura local de PDF/OCR • Prévia e edição antes de salvar",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                    )
                }
            }

            if (isExtracting) {
                LinearProgressIndicator(
                    color = fuelTheme.primary,
                    trackColor = blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutovexIndustrialButton(
                    text = "IMPORTAR 1 PDF",
                    icon = Icons.Filled.FileOpen,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    enabled = !isExtracting,
                    onClick = onImportSingle,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_import_single_pdf"
                )
                AutovexIndustrialButton(
                    text = "MÚLTIPLOS PDFs",
                    icon = Icons.Filled.FolderCopy,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    enabled = !isExtracting,
                    onClick = onImportMultiple,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_import_multiple_pdfs"
                )
            }

            AutovexIndustrialButton(
                text = "ADICIONAR PASSAGEM MANUALMENTE",
                icon = Icons.Filled.Add,
                type = IndustrialButtonType.STEEL_SECONDARY,
                enabled = !isExtracting,
                onClick = onOpenManualEntry,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_add_manual_toll"
            )
        }
    }
}

@Composable
private fun TollViewModeButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    AutovexRaisedButton(
        onClick = onClick,
        isSelected = selected,
        accentColor = accent,
        cutCornerSize = 6.dp,
        extrudeX = 3.dp,
        extrudeY = 4.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
        modifier = modifier,
        testTag = testTag
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                color = if (selected) TextPrimary else TextSecondary,
                fontSize = 10.5.sp
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TollWeeklySummaryCard(
    summary: TollWeeklySummary,
    isOperating: Boolean,
    onOpenPdf: () -> Unit,
    onDeleteBatch: () -> Unit,
    onRequestBatchReimburse: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val statusColor = when (summary.reimbursementStatus) {
        TollReportReimbursementStatus.FULLY_REIMBURSED -> StatusGreen
        TollReportReimbursementStatus.PARTIALLY_REIMBURSED -> fuelTheme.primary
        TollReportReimbursementStatus.AWAITING_REIMBURSEMENT -> StatusAmber
        TollReportReimbursementStatus.NOT_REIMBURSABLE -> TextMuted
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = "toll_weekly_summary_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = summary.batch.weekLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = rememberAutovexAnimatedNumericText(Formatters.formatCurrency(summary.totalAmount)),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Lote ${summary.batch.batchCode} • ${summary.batch.sourceFileName} • Importado em ${Formatters.formatDate(summary.batch.importedAt)}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AutovexGlassIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "Excluir lote",
                    onClick = onDeleteBatch,
                    tint = TextPrimary,
                    accentColor = StatusRed,
                    size = 40.dp,
                    testTag = "btn_delete_batch_${summary.batch.id}"
                )
            }

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = statusColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                testTag = "badge_batch_reimbursement_status"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = summary.reimbursementStatus.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = rememberAutovexAnimatedNumericText("${Formatters.formatNumber(summary.reimbursedPercentByValue, 1)}% (${summary.reimbursedCount}/${summary.reimbursableCount}) • Pend: ${Formatters.formatCurrency(summary.pendingReimbursementAmount)}"),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TollKpiBox("Passagens", "${summary.passagesCount}", fuelTheme.highlight, Modifier.weight(1f))
                TollKpiBox("Média", Formatters.formatCurrency(summary.averageAmount), fuelTheme.primary, Modifier.weight(1.1f))
                TollKpiBox("Concess.", "${summary.distinctConcessionairesCount}", fuelTheme.secondary, Modifier.weight(0.9f))
            }

            summary.auditSummary?.let { audit ->
                TollBatchAuditBanner(audit = audit)
            }

            AutovexIndustrialButton(
                text = "MARCAR RELATÓRIO COMO REEMBOLSADO",
                icon = Icons.Filled.CheckCircle,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = summary.pendingReimbursementCount > 0 && !isOperating,
                onClick = onRequestBatchReimburse,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_mark_report_reimbursed"
            )

            AutovexIndustrialButton(
                text = "ABRIR PDF ORIGINAL (${summary.batch.pageCount} PÁG.)",
                icon = Icons.Filled.Description,
                type = IndustrialButtonType.STEEL_SECONDARY,
                onClick = onOpenPdf,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_open_original_pdf"
            )
        }
    }
}

@Composable
private fun TollSavedPassageCard(
    entry: TollEntryEntity,
    linkedTrip: TripEntryEntity? = null,
    isFlaggedInAudit: Boolean = false,
    onShowOrigin: () -> Unit = {},
    onAssociateTrip: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleReimbursed: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val reimbColor = when {
        !entry.isReimbursable -> TextMuted
        entry.isReimbursed -> StatusGreen
        else -> StatusAmber
    }
    val reimbLabel = when {
        !entry.isReimbursable -> "NÃO REEMB."
        entry.isReimbursed -> "REEMBOLSADO"
        else -> "A REEMBOLSAR"
    }

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "toll_entry_card_${entry.id}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.concessionaire,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 13.5.sp
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = rememberAutovexAnimatedNumericText(Formatters.formatCurrency(entry.amount)),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }

            val isManual = entry.entryOrigin == "MANUAL"
            val subtitleParts = listOfNotNull(
                entry.dateText,
                entry.timeText,
                entry.highway.takeIf { it.isNotBlank() && it != "Não informada" },
                entry.plaza.takeIf { it.isNotBlank() },
                entry.municipality.takeIf { it.isNotBlank() && it != "Não informado" }
            ).joinToString(" • ")

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                accentColor = reimbColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    text = subtitleParts,
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.5.sp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (isManual) {
                        val manualOriginText = buildString {
                            append("MANUAL")
                            if (entry.paymentMethod.isNotBlank()) {
                                append(" • ${entry.paymentMethod}")
                            }
                            if (entry.tripId != null) {
                                append(" • Viagem vinculada")
                            }
                        }
                        Text(
                            text = manualOriginText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("txt_manual_origin_${entry.id}")
                        )
                    } else {
                        Text(
                            text = "${entry.batchCode} • ${entry.sourcePdfName}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (entry.tripId != null) {
                        val tripBadgeText = if (linkedTrip != null) {
                            "Viagem: ${linkedTrip.origin} → ${linkedTrip.destination} • ${Formatters.formatShortDate(linkedTrip.startTimestamp)} ${Formatters.formatTimeOnly(linkedTrip.startTimestamp)}"
                        } else {
                            "Viagem vinculada"
                        }
                        Text(
                            text = tripBadgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = StatusGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("txt_toll_trip_status_${entry.id}")
                        )
                    } else {
                        Text(
                            text = "Sem viagem vinculada",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = StatusAmber,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            modifier = Modifier.testTag("txt_toll_trip_status_${entry.id}")
                        )
                    }
                    if (entry.isReimbursable && entry.isReimbursed) {
                        val dateLabel = entry.reimbursedAt?.let {
                            "Reembolsado em ${Formatters.formatDate(it)}"
                        } ?: "Data de reembolso: Não registrada"
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (entry.reimbursedAt != null) TextSecondary else TextMuted,
                                fontSize = 10.sp
                            ),
                            modifier = Modifier.testTag("txt_reimbursed_at_${entry.id}")
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(
                                    enabled = entry.isReimbursable,
                                    onClick = onToggleReimbursed
                                )
                                .testTag("btn_toggle_reimbursed_${entry.id}"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Surface(
                                color = reimbColor.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, reimbColor.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (entry.isReimbursed) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = reimbLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = TextPrimary
                                        )
                                    )
                                }
                            }
                        }
                        if (isFlaggedInAudit) {
                            Surface(
                                color = StatusAmber.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "REVISAR",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = TextPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Info,
                        contentDescription = "Ver origem da passagem",
                        onClick = onShowOrigin,
                        tint = TextPrimary,
                        accentColor = Color(0xFF9EADBD),
                        size = 38.dp,
                        testTag = "btn_origin_toll_${entry.id}"
                    )
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Edit,
                        contentDescription = "Editar passagem",
                        onClick = onEdit,
                        tint = TextPrimary,
                        accentColor = fuelTheme.primary,
                        size = 38.dp,
                        testTag = "btn_edit_toll_${entry.id}"
                    )
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Delete,
                        contentDescription = "Excluir passagem",
                        onClick = onDelete,
                        tint = TextPrimary,
                        accentColor = StatusRed,
                        size = 38.dp,
                        testTag = "btn_delete_toll_${entry.id}"
                    )
                }
            }

            if (entry.tripId == null) {
                AutovexIndustrialButton(
                    text = "ASSOCIAR VIAGEM",
                    icon = Icons.Filled.Link,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    accentColor = fuelTheme.primary,
                    height = 48.dp,
                    onClick = onAssociateTrip,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_associate_trip_${entry.id}"
                )
            }
        }
    }
}

@Composable
private fun TollEmptyHistoryPanel(
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .opticalLiquidGlassSurface(cornerRadius = 16.dp)
            .testTag("toll_empty_state")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(30.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 11.sp))
        }
    }
}
