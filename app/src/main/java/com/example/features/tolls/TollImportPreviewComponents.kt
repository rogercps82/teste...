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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TitaniumCard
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
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = IndustrialOrange
                        )
                    )
                    Text(
                        text = "${summary.totalSelectedPassages} selecionada(s) • ${Formatters.formatCurrency(summary.totalSelectedAmount)}" +
                            if (summary.totalDuplicatesDetected > 0) " • ${summary.totalDuplicatesDetected} duplicada(s)" else "",
                        style = MaterialTheme.typography.labelSmall.copy(color = NeonCyan, fontSize = 10.5.sp)
                    )
                }
                TextButton(
                    onClick = onCancelAll,
                    enabled = !isSaving,
                    modifier = Modifier.testTag("btn_cancel_toll_import")
                ) {
                    Text("CANCELAR", color = StatusRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            if (summary.failedFilesCount > 0 || summary.totalUnparsedLines > 0) {
                Surface(
                    color = StatusAmber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = buildString {
                                if (summary.failedFilesCount > 0) {
                                    append("${summary.failedFilesCount} arquivo(s) sem leitura válida. ")
                                }
                                if (summary.totalUnparsedLines > 0) {
                                    append("${summary.totalUnparsedLines} linha(s) incompleta(s) aguardando revisão/recuperação.")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFFD88A), fontSize = 10.5.sp)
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
                    Surface(
                        color = if (selected) statusColor.copy(alpha = 0.18f) else Color(0xFF10151D),
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) statusColor else Color(0xFF334154)),
                        modifier = Modifier
                            .testTag("preview_file_chip_${doc.sourceFileName}")
                            .clickable { onSelectDraft(doc.draftId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = statusColor, modifier = Modifier.size(14.dp))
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
                                    style = MaterialTheme.typography.labelSmall.copy(color = statusColor, fontSize = 9.sp)
                                )
                            }
                            IconButton(
                                onClick = { onRemoveDraft(doc.draftId) },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("btn_remove_draft_${doc.sourceFileName}")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remover arquivo", tint = TextMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            if (activeDraft != null) {
                Surface(
                    color = Color(0xFF10151D),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF283444)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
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
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = NeonCyan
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
                                color = recColor.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, recColor.copy(alpha = 0.4f)),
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
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp,
                                            color = recColor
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
                                    color = if (activeDraft.canSave) StatusAmber else StatusRed,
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
                        color = Color(0xFF23180F),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.55f)),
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
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusAmber
                                    )
                                )
                                Text(
                                    text = if (showUnparsedExpanded) "OCULTAR" else "REVISAR",
                                    style = MaterialTheme.typography.labelSmall.copy(color = NeonCyan, fontSize = 10.sp)
                                )
                            }

                            AnimatedVisibility(
                                visible = showUnparsedExpanded,
                                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    activeDraft.unparsedLines.forEach { line ->
                                        Surface(
                                            color = Color(0xFF141820),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, Color(0xFF3E3024))
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Pág. ${line.pageNumber}, Linha ${line.lineNumber} • ${line.reason}",
                                                    style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontSize = 10.sp)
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
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    TextButton(
                                                        onClick = { onDismissUnparsedLine(activeDraft.draftId, line.id) }
                                                    ) {
                                                        Text("DESCARTAR", color = TextMuted, fontSize = 10.sp)
                                                    }
                                                    TextButton(
                                                        onClick = { onRecoverUnparsedLine(activeDraft.draftId, line) },
                                                        modifier = Modifier.testTag("btn_recover_unparsed_${line.lineNumber}")
                                                    ) {
                                                        Icon(Icons.Filled.Build, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(13.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("RECUPERAR / EDITAR", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                                    }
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
    val isDuplicate = passage.duplicateStatus != TollDuplicateStatus.NONE
    val borderColor by animateColorAsState(
        targetValue = when {
            !passage.isSelectedToSave -> Color(0xFF28313E)
            isDuplicate -> StatusAmber
            else -> NeonCyan.copy(alpha = 0.5f)
        },
        animationSpec = tween(220),
        label = "draft_card_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (passage.isSelectedToSave) Color(0xFF131923) else Color(0xFF0E1218),
        animationSpec = tween(220),
        label = "draft_card_bg"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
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
                            checkedColor = IndustrialOrange,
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
                                fontFamily = FontFamily.Monospace,
                                color = NeonCyan,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Formatters.formatCurrency(passage.amount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = if (passage.isSelectedToSave) IndustrialOrange else TextMuted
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
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                        .testTag("btn_edit_draft_passage_$index")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar passagem na prévia", tint = NeonCyan, modifier = Modifier.size(16.dp))
                }
            }

            if (isDuplicate) {
                Surface(
                    color = StatusAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${passage.duplicateStatus.label}: ${passage.duplicateNote.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall.copy(color = StatusAmber, fontSize = 9.5.sp),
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

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = IndustrialOrange,
        unfocusedBorderColor = Color(0xFF3A4858),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = IndustrialOrange,
        unfocusedLabelColor = TextMuted
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TitaniumCard,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = IndustrialOrange
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            if (isManualOrigin) selectedTripId = null
                        },
                        label = { Text("Data (dd/MM/aaaa)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("input_toll_date")
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = {
                            timeText = it
                            if (isManualOrigin) selectedTripId = null
                        },
                        label = { Text("Horário (HH:mm)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("input_toll_time")
                    )
                }
                OutlinedTextField(
                    value = concessionaire,
                    onValueChange = { concessionaire = it },
                    label = { Text(if (isManualOrigin) "Concessionária *" else "Concessionária (exata do PDF) *") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_toll_concessionaire")
                )
                OutlinedTextField(
                    value = highway,
                    onValueChange = { highway = it },
                    label = { Text("Rodovia") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_toll_highway")
                )
                if (isManualOrigin) {
                    OutlinedTextField(
                        value = plaza,
                        onValueChange = { plaza = it },
                        label = { Text("Praça de pedágio") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_toll_plaza")
                    )
                } else {
                    OutlinedTextField(
                        value = municipality,
                        onValueChange = { municipality = it },
                        label = { Text("Município") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_toll_municipality")
                    )
                }
                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { amountRaw = it },
                    label = { Text("Valor (R$) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_toll_amount")
                )

                if (isManualOrigin) {
                    Text("Forma de pagamento", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.domain.model.TollPaymentMethod.entries.forEach { method ->
                            val selected = paymentMethod == method
                            Surface(
                                onClick = { paymentMethod = method },
                                color = if (selected) IndustrialOrange.copy(alpha = 0.22f) else Color(0xFF141A23),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) IndustrialOrange else Color(0xFF334154)
                                )
                            ) {
                                Text(
                                    text = method.label,
                                    color = if (selected) IndustrialOrange else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Text("Deslocamento correspondente", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Surface(
                        onClick = { selectedTripId = null },
                        color = if (selectedTripId == null) NeonCyan.copy(alpha = 0.14f) else Color(0xFF141A23),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (selectedTripId == null) NeonCyan else Color(0xFF334154)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selectedTripId == null) "✓ Sem vínculo" else "Sem vínculo",
                            color = if (selectedTripId == null) NeonCyan else TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    matchingTrips.forEach { trip ->
                        val selected = selectedTripId == trip.id
                        Surface(
                            onClick = { selectedTripId = trip.id },
                            color = if (selected) StatusGreen.copy(alpha = 0.14f) else Color(0xFF141A23),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (selected) StatusGreen else Color(0xFF334154)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (selected) "✓ " else "") + "${trip.origin} → ${trip.destination}",
                                color = if (selected) StatusGreen else TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isPaid,
                        onCheckedChange = { isPaid = it },
                        colors = CheckboxDefaults.colors(checkedColor = StatusGreen)
                    )
                    Text("Passagem paga", color = TextPrimary, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isReimbursable,
                        onCheckedChange = { isReimbursable = it },
                        colors = CheckboxDefaults.colors(checkedColor = NeonCyan)
                    )
                    Text("Reembolsável pela empresa", color = TextPrimary, fontSize = 12.sp)
                }
                if (showReimbursedToggle && isReimbursable) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isReimbursed,
                            onCheckedChange = { isReimbursed = it },
                            colors = CheckboxDefaults.colors(checkedColor = IndustrialOrange)
                        )
                        Text("Reembolso já recebido", color = TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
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
                modifier = Modifier.testTag("btn_save_toll_editor")
            ) {
                Text("SALVAR", color = IndustrialOrange, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = TextMuted)
            }
        }
    )
}
