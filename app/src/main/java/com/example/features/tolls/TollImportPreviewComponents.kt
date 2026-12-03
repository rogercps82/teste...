package com.example.features.tolls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.TollDocumentStatus
import com.example.domain.model.TollDuplicateStatus
import com.example.domain.model.TollImportDocumentDraft
import com.example.domain.model.TollMultiImportSummary
import com.example.domain.model.TollPassageDraft
import com.example.domain.model.TollUnparsedLine
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint
import kotlin.math.abs

@Composable
internal fun TollImportPreviewSection(
    drafts: List<TollImportDocumentDraft>,
    activeDraftId: String?,
    summary: TollMultiImportSummary,
    isSaving: Boolean,
    onSelectDraft: (String) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onTogglePassageSelected: (draftId: String, itemId: String) -> Unit,
    onEditDraftPassage: (draftId: String, passage: TollPassageDraft) -> Unit,
    onRecoverUnparsedLine: (draftId: String, line: TollUnparsedLine) -> Unit,
    onDismissUnparsedLine: (draftId: String, lineId: String) -> Unit,
    onSaveSingleDraft: (String) -> Unit,
    onSaveAllDrafts: () -> Unit,
    onCancelAll: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val activeDraft = drafts.firstOrNull { it.draftId == activeDraftId } ?: drafts.firstOrNull()
    var showUnparsedExpanded by remember(activeDraft?.draftId) { mutableStateOf(true) }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = "toll_import_preview_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PRÉVIA DE IMPORTAÇÃO LOCAL (${summary.totalFiles} PDF)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "${summary.totalSelectedPassages} selecionada(s) • ${Formatters.formatCurrency(summary.totalSelectedAmount)}" +
                            if (summary.totalDuplicatesDetected > 0) " • ${summary.totalDuplicatesDetected} duplicada(s)" else "",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.5.sp)
                    )
                }
                AutovexGlassActionButton(
                    text = "CANCELAR",
                    onClick = onCancelAll,
                    enabled = !isSaving,
                    accentColor = StatusRed,
                    minHeight = 36.dp,
                    testTag = "btn_cancel_toll_import"
                )
            }

            if (summary.failedFilesCount > 0 || summary.totalUnparsedLines > 0) {
                Surface(
                    color = StatusAmber.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.60f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = buildString {
                                if (summary.failedFilesCount > 0) {
                                    append("${summary.failedFilesCount} arquivo(s) sem leitura válida. ")
                                }
                                if (summary.totalUnparsedLines > 0) {
                                    append("${summary.totalUnparsedLines} linha(s) incompleta(s) aguardando revisão/recuperação.")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.5.sp)
                        )
                    }
                }
            }

            // Seletor horizontal de arquivos quando há 1 ou múltiplos PDFs
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(drafts, key = { it.draftId }) { doc ->
                    val selected = doc.draftId == activeDraft?.draftId
                    val statusColor = when (doc.status) {
                        TollDocumentStatus.READY -> StatusGreen
                        TollDocumentStatus.WARNING_UNPARSED, TollDocumentStatus.WARNING_DUPLICATE_FILE -> StatusAmber
                        else -> StatusRed
                    }
                    Box(
                        modifier = Modifier
                            .testTag("preview_file_chip_${doc.sourceFileName}")
                            .opticalLiquidGlassChip(isSelected = selected, accentColor = statusColor, cornerRadius = 14.dp)
                            .clickable { onSelectDraft(doc.draftId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(14.dp))
                            Column {
                                Text(
                                    text = doc.sourceFileName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontSize = 10.5.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${doc.selectedPassages.size}/${doc.passages.size} • ${doc.pageCount} pág.",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveDraft(doc.draftId) },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("btn_remove_draft_${doc.sourceFileName}")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remover arquivo", tint = TextSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            if (activeDraft != null) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lote: ${activeDraft.batchCode}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                            Text(
                                text = activeDraft.weekLabel,
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                            )
                        }
                        Text(
                            text = "Origem: ${activeDraft.sourceFileName} • ${activeDraft.pageCount} página(s) • ${Formatters.formatCurrency(activeDraft.selectedTotalAmount)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                        )
                        activeDraft.reportedTotalAmount?.let { pdfTotal ->
                            val identifiedSum = activeDraft.passages.sumOf { it.amount }
                            val diff = abs(identifiedSum - pdfTotal)
                            val matchesPdf = diff <= 0.01
                            val recColor = if (matchesPdf) StatusGreen else StatusAmber
                            Surface(
                                color = recColor.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, recColor.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .testTag("toll_pdf_reconciliation_box")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (matchesPdf) {
                                            "CONFERÊNCIA COM TOTAL DO PDF: OK (${Formatters.formatCurrency(pdfTotal)})"
                                        } else {
                                            "TOTAL NO PDF: ${Formatters.formatCurrency(pdfTotal)} • SOMA PASSAGENS: ${Formatters.formatCurrency(identifiedSum)} (DIF. ${Formatters.formatCurrency(diff)})"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                            color = TextPrimary
                                        )
                                    )
                                    Text(
                                        text = "O total do documento é usado somente para conferência e nunca entra como passagem.",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            color = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                        activeDraft.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // Linhas incompletas ou não interpretadas automaticamente
                if (activeDraft.unparsedLines.isNotEmpty()) {
                    Surface(
                        color = Color(0x452A1B0E),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toll_unparsed_panel")
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showUnparsedExpanded = !showUnparsedExpanded },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LINHAS NÃO INTERPRETADAS (${activeDraft.unparsedLines.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                Text(
                                    text = if (showUnparsedExpanded) "OCULTAR" else "REVISAR",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                )
                            }

                            AnimatedVisibility(
                                visible = showUnparsedExpanded,
                                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeDraft.unparsedLines.forEach { line ->
                                        AutovexInsetField(
                                            modifier = Modifier.fillMaxWidth(),
                                            cutCornerSize = 0.dp,
                                            cornerRadius = 6.dp,
                                            accentColor = StatusAmber,
                                            hasAccentSeam = true,
                                            contentPadding = PaddingValues(8.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Pág. ${line.pageNumber}, Linha ${line.lineNumber} • ${line.reason}",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                                )
                                                Text(
                                                    text = line.rawText,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp,
                                                        color = TextSecondary
                                                    ),
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                                ) {
                                                    AutovexGlassActionButton(
                                                        text = "DESCARTAR",
                                                        onClick = { onDismissUnparsedLine(activeDraft.draftId, line.id) },
                                                        accentColor = TextMuted,
                                                        minHeight = 36.dp
                                                    )
                                                    AutovexGlassActionButton(
                                                        text = "RECUPERAR / EDITAR",
                                                        icon = Icons.Filled.Build,
                                                        onClick = { onRecoverUnparsedLine(activeDraft.draftId, line) },
                                                        accentColor = fuelTheme.primary,
                                                        minHeight = 36.dp,
                                                        testTag = "btn_recover_unparsed_${line.lineNumber}"
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Lista individual das passagens identificadas neste PDF
                if (activeDraft.passages.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeDraft.passages.forEachIndexed { idx, passage ->
                            DraftPassageCard(
                                index = idx,
                                passage = passage,
                                onToggleSelected = { onTogglePassageSelected(activeDraft.draftId, passage.draftItemId) },
                                onEdit = { onEditDraftPassage(activeDraft.draftId, passage) }
                            )
                        }
                    }
                }

                // Ações de salvamento (individual por arquivo e lote completo)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (drafts.size > 1 && activeDraft.canSave) {
                        AutovexIndustrialButton(
                            text = "SALVAR ESTE PDF",
                            icon = Icons.Filled.Save,
                            type = IndustrialButtonType.STEEL_SECONDARY,
                            enabled = !isSaving,
                            onClick = { onSaveSingleDraft(activeDraft.draftId) },
                            modifier = Modifier.weight(1f),
                            testTag = "btn_save_single_draft"
                        )
                    }
                    AutovexIndustrialButton(
                        text = if (drafts.size > 1) "SALVAR LOTES (${summary.readyFilesCount})" else "CONFIRMAR E SALVAR (${activeDraft.selectedPassages.size})",
                        icon = Icons.Filled.CheckCircle,
                        type = IndustrialButtonType.ORANGE_PRIMARY,
                        enabled = !isSaving && summary.readyFilesCount > 0,
                        isLoading = isSaving,
                        onClick = onSaveAllDrafts,
                        modifier = Modifier.weight(1.2f),
                        testTag = "btn_confirm_save_toll_drafts"
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftPassageCard(
    index: Int,
    passage: TollPassageDraft,
    onToggleSelected: () -> Unit,
    onEdit: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val isDuplicate = passage.duplicateStatus != TollDuplicateStatus.NONE
    val borderColor by animateColorAsState(
        targetValue = when {
            !passage.isSelectedToSave -> Color(0x45FFFFFF)
            isDuplicate -> StatusAmber
            else -> Color(0x78FFFFFF)
        },
        animationSpec = tween(220),
        label = "draft_card_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (passage.isSelectedToSave) {
            blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.78f)
        } else {
            blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.55f)
        },
        animationSpec = tween(220),
        label = "draft_card_bg"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("draft_passage_card_$index")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Checkbox(
                        checked = passage.isSelectedToSave,
                        onCheckedChange = { onToggleSelected() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = fuelTheme.primary,
                            uncheckedColor = TextMuted
                        ),
                        modifier = Modifier.testTag("chk_draft_passage_$index")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = passage.concessionaire,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (passage.isSelectedToSave) TextPrimary else TextMuted,
                                fontSize = 13.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${passage.dateText} • ${passage.timeText} • Pág. ${passage.pageNumber}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Formatters.formatCurrency(passage.amount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Black,
                        color = if (passage.isSelectedToSave) TextPrimary else TextMuted
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${passage.highway} • ${passage.municipality}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.5.sp),
                    modifier = Modifier.weight(1f)
                )
                AutovexGlassIconButton(
                    icon = Icons.Filled.Edit,
                    contentDescription = "Editar passagem na prévia",
                    onClick = onEdit,
                    tint = TextPrimary,
                    size = 40.dp,
                    testTag = "btn_edit_draft_passage_$index"
                )
            }

            if (isDuplicate) {
                Surface(
                    color = StatusAmber.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "${passage.duplicateStatus.label}: ${passage.duplicateNote.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 9.5.sp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun TollPassageEditorDialog(
    title: String,
    initialDateText: String,
    initialTimeText: String,
    initialConcessionaire: String,
    initialHighway: String,
    initialMunicipality: String,
    initialAmountRaw: String,
    initialIsPaid: Boolean,
    initialIsReimbursable: Boolean,
    showReimbursedToggle: Boolean = false,
    initialIsReimbursed: Boolean = false,
    isManualOrigin: Boolean = false,
    initialPlaza: String = "",
    initialPaymentMethod: String = "",
    initialTripId: Long? = null,
    finishedWorkTrips: List<com.example.database.entity.TripEntryEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirmWithManualExtras: ((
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
    ) -> Unit)? = null,
    onConfirm: (
        dateText: String,
        timeText: String,
        concessionaire: String,
        highway: String,
        municipality: String,
        amountRaw: String,
        isPaid: Boolean,
        isReimbursable: Boolean,
        isReimbursed: Boolean
    ) -> Unit
) {
    var dateText by remember { mutableStateOf(initialDateText) }
    var timeText by remember { mutableStateOf(initialTimeText) }
    var concessionaire by remember { mutableStateOf(initialConcessionaire) }
    var highway by remember { mutableStateOf(initialHighway) }
    var municipality by remember { mutableStateOf(initialMunicipality) }
    var plaza by remember { mutableStateOf(initialPlaza) }
    var paymentMethod by remember {
        mutableStateOf(
            com.example.domain.model.TollPaymentMethod.fromLabel(initialPaymentMethod)
                ?: com.example.domain.model.TollPaymentMethod.DINHEIRO
        )
    }
    var selectedTripId by remember { mutableStateOf(initialTripId) }
    var amountRaw by remember { mutableStateOf(initialAmountRaw) }
    var isPaid by remember { mutableStateOf(initialIsPaid) }
    var isReimbursable by remember { mutableStateOf(initialIsReimbursable) }
    var isReimbursed by remember { mutableStateOf(initialIsReimbursed) }

    val matchingTrips = remember(dateText, timeText, finishedWorkTrips) {
        val normDate = com.example.domain.model.VeloeTollParser.normalizeDateText(dateText)
        val normTime = com.example.domain.model.VeloeTollParser.normalizeTimeText(timeText)
        val ts = com.example.domain.model.VeloeTollParser.parsePassageTimestamp(normDate, normTime)
        if (ts == null) emptyList()
        else finishedWorkTrips.filter {
            it.purpose == "TRABALHO" &&
                it.endTimestamp != null &&
                it.endOdometer != null &&
                ts in it.startTimestamp..it.endTimestamp
        }
    }

    val fuelTheme = LocalFuelVisualTheme.current

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = title,
        icon = Icons.Filled.Edit,
        confirmText = "SALVAR",
        onConfirm = {
            val extrasHandler = onConfirmWithManualExtras
            if (isManualOrigin && extrasHandler != null) {
                extrasHandler(
                    dateText,
                    timeText,
                    concessionaire,
                    highway,
                    municipality,
                    plaza,
                    paymentMethod.label,
                    amountRaw,
                    isPaid,
                    isReimbursable,
                    isReimbursed,
                    selectedTripId
                )
            } else {
                onConfirm(
                    dateText,
                    timeText,
                    concessionaire,
                    highway,
                    municipality,
                    amountRaw,
                    isPaid,
                    isReimbursable,
                    isReimbursed
                )
            }
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_toll_passage_editor",
        confirmButtonTestTag = "btn_save_toll_editor",
        dismissButtonTestTag = "btn_cancel_toll_editor"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutovexGlassTextField(
                value = dateText,
                onValueChange = {
                    dateText = it
                    if (isManualOrigin) selectedTripId = null
                },
                label = { Text("Data (dd/MM/aaaa)") },
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .weight(1.2f)
                    .testTag("input_toll_date")
            )
            AutovexGlassTextField(
                value = timeText,
                onValueChange = {
                    timeText = it
                    if (isManualOrigin) selectedTripId = null
                },
                label = { Text("Horário (HH:mm)") },
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("input_toll_time")
            )
        }
        AutovexGlassTextField(
            value = concessionaire,
            onValueChange = { concessionaire = it },
            label = { Text(if (isManualOrigin) "Concessionária *" else "Concessionária (exata do PDF) *") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_toll_concessionaire")
        )
        AutovexGlassTextField(
            value = highway,
            onValueChange = { highway = it },
            label = { Text("Rodovia") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_toll_highway")
        )
        if (isManualOrigin) {
            AutovexGlassTextField(
                value = plaza,
                onValueChange = { plaza = it },
                label = { Text("Praça de pedágio") },
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_toll_plaza")
            )
        } else {
            AutovexGlassTextField(
                value = municipality,
                onValueChange = { municipality = it },
                label = { Text("Município") },
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_toll_municipality")
            )
        }
        AutovexGlassTextField(
            value = amountRaw,
            onValueChange = { amountRaw = it },
            label = { Text("Valor (R$) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_toll_amount")
        )

        if (isManualOrigin) {
            Text(
                text = "Forma de pagamento",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                com.example.domain.model.TollPaymentMethod.entries.forEach { method ->
                    val selected = paymentMethod == method
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("chip_edit_payment_${method.name}")
                            .opticalLiquidGlassChip(
                                isSelected = selected,
                                accentColor = fuelTheme.primary,
                                cornerRadius = 10.dp
                            )
                            .clickable { paymentMethod = method }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = method.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                color = if (selected) Color.White else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    }
                }
            }

            Text(
                text = "Deslocamento correspondente",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Surface(
                onClick = { selectedTripId = null },
                color = if (selectedTripId == null) fuelTheme.primary.copy(alpha = 0.22f) else blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (selectedTripId == null) fuelTheme.primary else Color(0x55FFFFFF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("edit_trip_option_none")
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (selectedTripId == null) "✓ Sem vínculo" else "Sem vínculo",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            color = if (selectedTripId == null) TextPrimary else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (selectedTripId == null) FontWeight.Bold else FontWeight.Normal
                        )
                    )
                }
            }
            matchingTrips.forEach { trip ->
                val selected = selectedTripId == trip.id
                Surface(
                    onClick = { selectedTripId = trip.id },
                    color = if (selected) StatusGreen.copy(alpha = 0.22f) else blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (selected) StatusGreen else Color(0x55FFFFFF)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("edit_trip_option_${trip.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = (if (selected) "✓ " else "") + "${trip.origin} → ${trip.destination}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                color = if (selected) TextPrimary else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { isPaid = !isPaid },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isPaid,
                onCheckedChange = { isPaid = it },
                colors = CheckboxDefaults.colors(checkedColor = StatusGreen),
                modifier = Modifier.testTag("chk_toll_editor_paid")
            )
            Text(
                text = "Passagem paga",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    fontSize = 12.sp
                )
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { isReimbursable = !isReimbursable },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isReimbursable,
                onCheckedChange = { isReimbursable = it },
                colors = CheckboxDefaults.colors(checkedColor = fuelTheme.primary),
                modifier = Modifier.testTag("chk_toll_editor_reimbursable")
            )
            Text(
                text = "Reembolsável pela empresa",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    fontSize = 12.sp
                )
            )
        }
        if (showReimbursedToggle && isReimbursable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { isReimbursed = !isReimbursed },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isReimbursed,
                    onCheckedChange = { isReimbursed = it },
                    colors = CheckboxDefaults.colors(checkedColor = StatusGreen),
                    modifier = Modifier.testTag("chk_toll_editor_reimbursed")
                )
                Text(
                    text = "Reembolso já recebido",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        fontSize = 12.sp
                    )
                )
            }
        }
    }
}
