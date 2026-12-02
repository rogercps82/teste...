package com.example.features.trips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.util.Formatters
import com.example.database.entity.RevenueEntryEntity
import com.example.domain.model.AmbiguousTollAlert
import com.example.domain.model.BatchReimbursementPolicy
import com.example.ui.components.AutovexCompactCardIconAction
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMachinedCheckbox
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexReimbursementCategoryIcon
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.components.formatCompactReimbursementCategoryLabel
import com.example.ui.components.formatCompactReimbursementTitle
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun TripReimbursementsSection(
    uiState: TripUiState,
    onRecordPayment: (revenueId: Long, amount: Double, notes: String) -> Unit,
    onDeletePayment: (paymentId: Long) -> Unit,
    onAssignAmbiguousToll: (tollId: Long, tripId: Long?) -> Unit,
    onSyncTollsRetroactively: () -> Unit,
    onToggleReimbursementSelection: (revenueId: Long) -> Unit = {},
    onToggleSelectAllReimbursements: () -> Unit = {},
    onConfirmBatchPayment: (notes: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var paymentDialogTarget by remember { mutableStateOf<RevenueEntryEntity?>(null) }
    var showBatchConfirmDialog by remember { mutableStateOf(false) }
    var ambiguousDialogTarget by remember { mutableStateOf<AmbiguousTollAlert?>(null) }

    val summary = uiState.reimbursementSummary
    val tripRevs = uiState.tripRevenues
    val revIdsSet = remember(tripRevs) { tripRevs.map { it.id }.toSet() }
    val tripPayments = remember(uiState.allPayments, revIdsSet) {
        uiState.allPayments.filter { it.revenueId in revIdsSet }
    }

    val eligibleIds = uiState.eligibleBatchReimbursementIds
    val selectedIds = uiState.selectedReimbursementIds
    val selectedCount = selectedIds.size
    val allEligibleSelected = eligibleIds.isNotEmpty() && selectedIds.size == eligibleIds.size

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("section_trip_reimbursements"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Indicadores executivos de Reembolso
        AutovexMetallicPanel(
            modifier = Modifier.fillMaxWidth(),
            hasOrangeBottomGlow = true,
            testTag = "panel_reimbursement_kpis"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CENTRAL DE REEMBOLSOS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    AutovexGlassActionButton(
                        text = "SINCRONIZAR",
                        icon = Icons.Filled.Sync,
                        onClick = onSyncTollsRetroactively,
                        accentColor = fuelTheme.primary,
                        minHeight = 36.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (summary != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReimbKpiBox(
                            label = "Previsto KM",
                            value = Formatters.formatCurrency(summary.expectedKmAmount),
                            accent = ElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                        ReimbKpiBox(
                            label = "Previsto Pedágios",
                            value = Formatters.formatCurrency(summary.expectedTollsAmount),
                            accent = StatusAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReimbKpiBox("Total Recebido", Formatters.formatCurrency(summary.totalReceivedAmount), StatusGreen, Modifier.weight(1f))
                        ReimbKpiBox("Saldo Pendente", Formatters.formatCurrency(summary.totalPendingAmount), StatusAmber, Modifier.weight(1f))
                    }

                    val progress = (summary.recoveryPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Recuperação: ${Formatters.formatNumber(summary.recoveryPercent, 1)}% (${Formatters.formatCurrency(summary.totalExpectedAmount)})",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.sp)
                            )
                            Text(
                                text = "Pend: ${summary.pendingCount} • Solic: ${summary.requestedCount} • Parc: ${summary.partialCount} • Rec: ${summary.receivedCount}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = StatusGreen,
                            trackColor = blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                    }
                }
            }
        }

        // Alerta de pedágios ambíguos (múltiplos deslocamentos profissionais no mesmo horário)
        if (uiState.ambiguousTolls.isNotEmpty()) {
            AutovexMetallicPanel(
                modifier = Modifier.fillMaxWidth(),
                testTag = "panel_ambiguous_tolls"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "PEDÁGIOS COM MÚLTIPLOS DESLOCAMENTOS (${uiState.ambiguousTolls.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
                        )
                    }
                    uiState.ambiguousTolls.forEach { alert ->
                        AutovexInsetField(
                            cutCornerSize = 0.dp,
                            cornerRadius = 8.dp,
                            accentColor = fuelTheme.primary,
                            hasAccentSeam = true,
                            contentPadding = PaddingValues(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { ambiguousDialogTarget = alert }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${alert.toll.dateText} ${alert.toll.timeText} • ${alert.toll.concessionaire}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${alert.candidateTrips.size} viagens compatíveis — toque para escolher vínculo",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatCurrency(alert.toll.amount),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = OrbitronFontFamily, fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold, color = TextPrimary),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lançamentos de Reembolso (KM + Pedágio) com seleção em lote + baixa individual preservada
        AutovexMetallicPanel(
            modifier = Modifier.fillMaxWidth(),
            testTag = "panel_reimbursement_entries"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "REEMBOLSOS POR DESLOCAMENTO & CATEGORIA (${tripRevs.size})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )

                // Cabeçalho de recebimento em lote (apenas quando há reembolsos elegíveis pendentes)
                if (eligibleIds.isNotEmpty()) {
                    AutovexInsetField(
                        cutCornerSize = 8.dp,
                        cornerRadius = 0.dp,
                        accentColor = if (selectedCount > 0) fuelTheme.primary else ElectricBlue,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panel_batch_reimbursement_controls")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(enabled = !uiState.isProcessingBatchPayment) {
                                            onToggleSelectAllReimbursements()
                                        }
                                ) {
                                    AutovexMachinedCheckbox(
                                        checked = allEligibleSelected,
                                        onCheckedChange = onToggleSelectAllReimbursements,
                                        accentColor = fuelTheme.primary,
                                        contentDescriptionText = "Selecionar todos os reembolsos pendentes",
                                        enabled = !uiState.isProcessingBatchPayment,
                                        visualSize = 16.dp,
                                        touchWidth = 24.dp,
                                        touchHeight = 34.dp,
                                        testTag = "checkbox_select_all_reimbursements"
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column {
                                        Text(
                                            text = "Selecionar todos",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                        )
                                        Text(
                                            text = "${eligibleIds.size} pendente(s) elegível(is)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$selectedCount selecionado(s)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selectedCount > 0) fuelTheme.highlight else TextSecondary,
                                            fontSize = 10.5.sp
                                        ),
                                        modifier = Modifier.testTag("text_batch_selected_count")
                                    )
                                    Text(
                                        text = Formatters.formatCurrency(uiState.selectedReimbursementsTotalAmount),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = OxaniumFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = TextPrimary,
                                            fontSize = 14.sp
                                        ),
                                        modifier = Modifier.testTag("text_batch_selected_total")
                                    )
                                }
                            }

                            AutovexIndustrialButton(
                                text = if (uiState.isProcessingBatchPayment) "PROCESSANDO..." else "REGISTRAR RECEBIMENTO",
                                icon = Icons.Filled.CheckCircle,
                                onClick = { showBatchConfirmDialog = true },
                                enabled = selectedCount > 0 && !uiState.isProcessingBatchPayment,
                                type = IndustrialButtonType.ORANGE_PRIMARY,
                                height = 44.dp,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_batch_register_payment"
                            )
                        }
                    }
                }

                if (tripRevs.isEmpty()) {
                    Text(
                        text = "Conclua um deslocamento profissional para gerar lançamentos de reembolso de KM e pedágios.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                } else {
                    tripRevs.forEach { rev ->
                        val pending = BatchReimbursementPolicy.pendingAmount(rev)
                        val isEligible = rev.id in eligibleIds
                        val isSelected = rev.id in selectedIds
                        val isKm = rev.category == "KM_REIMBURSEMENT"
                        val categoryLabel = formatCompactReimbursementCategoryLabel(rev.category)
                        val displayTitle = formatCompactReimbursementTitle(rev.description, rev.category)
                        val statusColor = when (rev.status) {
                            "RECEBIDA" -> StatusGreen
                            "PARCIALMENTE_RECEBIDA" -> fuelTheme.primary
                            else -> StatusAmber
                        }
                        val iconTag = if (isKm) {
                            "icon_reimbursement_km_${rev.id}"
                        } else {
                            "icon_reimbursement_toll_${rev.id}"
                        }

                        AutovexInsetField(
                            cutCornerSize = 8.dp,
                            cornerRadius = 0.dp,
                            accentColor = if (isSelected) fuelTheme.primary else statusColor,
                            hasAccentSeam = isSelected,
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 7.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_reimbursement_${rev.id}")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                // 1. Conjunto auxiliar compacto (checkbox + ícone próximos) + campo amplo de rota
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isEligible) {
                                            AutovexMachinedCheckbox(
                                                checked = isSelected,
                                                onCheckedChange = { onToggleReimbursementSelection(rev.id) },
                                                accentColor = fuelTheme.primary,
                                                contentDescriptionText = "Selecionar $categoryLabel ${rev.description}",
                                                enabled = !uiState.isProcessingBatchPayment,
                                                visualSize = 16.dp,
                                                touchWidth = 22.dp,
                                                touchHeight = 34.dp,
                                                testTag = "checkbox_reimbursement_${rev.id}"
                                            )
                                        }

                                        AutovexReimbursementCategoryIcon(
                                            category = rev.category,
                                            size = 20.dp,
                                            testTag = iconTag,
                                            modifier = if (isEligible) {
                                                Modifier.clickable(enabled = !uiState.isProcessingBatchPayment) {
                                                    onToggleReimbursementSelection(rev.id)
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = displayTitle,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp,
                                                lineHeight = 15.5.sp
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "$categoryLabel • ${Formatters.formatShortDate(rev.referenceDate)}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = OrbitronFontFamily,
                                                    fontFeatureSettings = "tnum",
                                                    color = TextSecondary,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 9.5.sp
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when (rev.status) {
                                                    "PARCIALMENTE_RECEBIDA" -> "PARCIAL"
                                                    else -> rev.status.replace("_", " ")
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = statusColor,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.5.sp
                                                ),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                // 2. Valores financeiros e ação individual preservada
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = if (pending > BatchReimbursementPolicy.MIN_PENDING_THRESHOLD) {
                                                "Pendente: ${Formatters.formatCurrency(pending)}"
                                            } else {
                                                "Recebido: ${Formatters.formatCurrency(rev.receivedAmount)}"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = OrbitronFontFamily,
                                                fontFeatureSettings = "tnum",
                                                color = if (pending > BatchReimbursementPolicy.MIN_PENDING_THRESHOLD) TextPrimary else StatusGreen,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = "Prev. ${Formatters.formatCurrency(rev.totalAmount)} • Rec. ${Formatters.formatCurrency(rev.receivedAmount)}",
                                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (pending > BatchReimbursementPolicy.MIN_PENDING_THRESHOLD) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        AutovexIndustrialButton(
                                            text = "RECEBER",
                                            icon = Icons.Filled.AttachMoney,
                                            onClick = { paymentDialogTarget = rev },
                                            enabled = !uiState.isProcessingBatchPayment,
                                            type = IndustrialButtonType.ORANGE_PRIMARY,
                                            height = 34.dp,
                                            testTag = "btn_record_payment_${rev.id}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Histórico de Recebimentos (Pagamentos parciais/totais com opção de estorno discreta)
        AutovexMetallicPanel(
            modifier = Modifier.fillMaxWidth(),
            testTag = "panel_reimbursement_payments_history"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HISTÓRICO DE RECEBIMENTOS (${tripPayments.size})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                if (tripPayments.isEmpty()) {
                    Text(
                        text = "Nenhum recebimento parcial ou integral registrado até o momento.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                } else {
                    val revMap = tripRevs.associateBy { it.id }
                    tripPayments.forEach { pay ->
                        val rev = revMap[pay.revenueId]
                        AutovexInsetField(
                            cutCornerSize = 0.dp,
                            cornerRadius = 8.dp,
                            contentPadding = PaddingValues(horizontal = 7.dp, vertical = 7.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (rev != null) {
                                        AutovexReimbursementCategoryIcon(
                                            category = rev.category,
                                            size = 20.dp
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (rev != null) {
                                                formatCompactReimbursementTitle(rev.description, rev.category)
                                            } else {
                                                "Reembolso #${pay.revenueId}"
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.formatDate(pay.paymentDate)} • ${Formatters.formatCurrency(pay.amount)}" +
                                                if (pay.notes.isNotBlank()) " • ${pay.notes}" else "",
                                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(3.dp))
                                AutovexCompactCardIconAction(
                                    icon = Icons.Outlined.Delete,
                                    contentDescriptionText = "Estornar recebimento",
                                    onClick = { onDeletePayment(pay.id) },
                                    tint = Color(0xFFE29B9B),
                                    accentColor = Color(0xFFFF5252),
                                    visualSize = 24.dp,
                                    touchWidth = 30.dp,
                                    touchHeight = 32.dp,
                                    iconSize = 14.dp,
                                    testTag = "btn_delete_payment_${pay.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Diálogo de confirmação explícita para recebimento em lote
    if (showBatchConfirmDialog && selectedCount > 0) {
        var batchNotes by remember(selectedIds) { mutableStateOf("Recebimento em lote") }
        val totalFormatted = Formatters.formatCurrency(uiState.selectedReimbursementsTotalAmount)
        val countLabel = if (selectedCount == 1) "1 reembolso selecionado" else "$selectedCount reembolsos selecionados"

        AlertDialog(
            onDismissRequest = {
                if (!uiState.isProcessingBatchPayment) showBatchConfirmDialog = false
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .testTag("dialog_confirm_batch_payment"),
            title = {
                Text(
                    text = "CONFIRMAR RECEBIMENTO EM LOTE",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AutovexInsetField(
                        cutCornerSize = 6.dp,
                        cornerRadius = 0.dp,
                        accentColor = fuelTheme.primary,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.testTag("dialog_batch_count")
                            )
                            Text(
                                text = "Total a receber: $totalFormatted",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = OxaniumFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.testTag("dialog_batch_total")
                            )
                        }
                    }
                    Text(
                        text = "Será registrado apenas o saldo pendente de cada item selecionado, preservando integralmente recebimentos parciais anteriores e vínculos financeiros.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                    )
                    AutovexGlassTextField(
                        value = batchNotes,
                        onValueChange = { batchNotes = it },
                        label = { Text("Observação do lote (opcional)") },
                        singleLine = true,
                        accentColor = fuelTheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_batch_payment_notes")
                    )
                }
            },
            confirmButton = {
                AutovexGlassActionButton(
                    text = if (uiState.isProcessingBatchPayment) "PROCESSANDO..." else "CONFIRMAR",
                    onClick = {
                        showBatchConfirmDialog = false
                        onConfirmBatchPayment(batchNotes)
                    },
                    enabled = !uiState.isProcessingBatchPayment && selectedCount > 0,
                    accentColor = fuelTheme.primary,
                    isPrimary = true,
                    testTag = "btn_confirm_batch_payment"
                )
            },
            dismissButton = {
                AutovexGlassActionButton(
                    text = "CANCELAR",
                    onClick = { showBatchConfirmDialog = false },
                    enabled = !uiState.isProcessingBatchPayment,
                    accentColor = Color(0xFF9EADBD),
                    testTag = "btn_cancel_batch_payment"
                )
            }
        )
    }

    // Diálogo de recebimento individual (preservado integralmente)
    paymentDialogTarget?.let { rev ->
        val pending = (rev.totalAmount - rev.receivedAmount).coerceAtLeast(0.0)
        var amountText by remember(rev.id) { mutableStateOf(String.format(Locale.US, "%.2f", pending)) }
        var notesText by remember(rev.id) { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { paymentDialogTarget = null },
            containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
            title = {
                Text(
                    text = "REGISTRAR RECEBIMENTO",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = TextPrimary, fontSize = 11.5.sp)
                    }
                    Text(
                        text = "${rev.description}\nSaldo pendente: ${Formatters.formatCurrency(pending)}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    AutovexGlassTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            errorMsg = null
                        },
                        label = { Text("Valor recebido (R$) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        accentColor = fuelTheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_payment_amount")
                    )
                    AutovexGlassTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Observação (opcional)") },
                        singleLine = true,
                        accentColor = fuelTheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                AutovexGlassActionButton(
                    text = "CONFIRMAR",
                    onClick = {
                        val amt = amountText.replace(",", ".").toDoubleOrNull()
                        if (amt == null || !amt.isFinite() || amt <= 0.0) {
                            errorMsg = "Informe um valor maior que zero."
                            return@AutovexGlassActionButton
                        }
                        if (amt > pending + 0.01) {
                            errorMsg = "Valor não pode exceder o saldo pendente (${Formatters.formatCurrency(pending)})."
                            return@AutovexGlassActionButton
                        }
                        onRecordPayment(rev.id, amt, notesText)
                        paymentDialogTarget = null
                    },
                    accentColor = fuelTheme.primary,
                    isPrimary = true,
                    testTag = "btn_confirm_record_payment"
                )
            },
            dismissButton = {
                AutovexGlassActionButton(
                    text = "CANCELAR",
                    onClick = { paymentDialogTarget = null },
                    accentColor = Color(0xFF9EADBD)
                )
            }
        )
    }

    ambiguousDialogTarget?.let { alert ->
        AlertDialog(
            onDismissRequest = { ambiguousDialogTarget = null },
            containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
            title = {
                Text(
                    text = "VINCULAR PEDÁGIO AMBÍGUO",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${alert.toll.dateText} ${alert.toll.timeText} • ${alert.toll.concessionaire} (${Formatters.formatCurrency(alert.toll.amount)})\nEscolha o deslocamento correspondente:",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                    )
                    alert.candidateTrips.forEach { trip ->
                        AutovexInsetField(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onAssignAmbiguousToll(alert.toll.id, trip.id)
                                    ambiguousDialogTarget = null
                                },
                            cutCornerSize = 0.dp,
                            cornerRadius = 8.dp,
                            accentColor = fuelTheme.primary,
                            hasAccentSeam = true,
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text("${trip.origin} ➔ ${trip.destination}", style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                                Text(
                                    text = "${Formatters.formatDate(trip.startTimestamp)} – ${trip.endTimestamp?.let { Formatters.formatDate(it) } ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AutovexGlassActionButton(
                    text = "FECHAR",
                    onClick = { ambiguousDialogTarget = null },
                    accentColor = Color(0xFF9EADBD)
                )
            }
        )
    }
}

@Composable
private fun ReimbKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        cutCornerSize = 8.dp,
        cornerRadius = 0.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = 13.5.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
