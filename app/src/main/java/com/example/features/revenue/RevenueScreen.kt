package com.example.features.revenue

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Receipt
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import com.example.core.util.Formatters
import com.example.database.entity.RevenueEntryEntity
import com.example.ui.components.rememberAutovexAnimatedNumericText
import com.example.ui.components.Autovex3DTile
import com.example.ui.components.AutovexCompactCardIconAction
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexEmptyState
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMachinedCheckbox
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexReimbursementCategoryIcon
import com.example.ui.components.formatCompactReimbursementCategoryLabel
import com.example.ui.components.formatCompactReimbursementTitle
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.InterFontFamily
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
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassSurface
import java.util.Locale

@Composable
fun RevenueScreen(
    uiState: RevenueUiState,
    onSaveManualRevenue: (id: Long?, category: String, description: String, totalAmount: Double, referenceDate: Long, payer: String, notes: String) -> Unit,
    onRecordPayment: (revenueId: Long, amount: Double, paymentDate: Long, notes: String) -> Unit,
    onDeleteRevenue: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    onToggleReimbursementSelection: (revenueId: Long) -> Unit = {},
    onToggleSelectAllReimbursements: () -> Unit = {},
    onConfirmBatchPayment: (notes: String) -> Unit = {},
    onClearMessages: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showBatchConfirmDialog by remember { mutableStateOf(false) }
    var paymentTargetRevenue by remember { mutableStateOf<RevenueEntryEntity?>(null) }
    var detailRevenueTarget by remember { mutableStateOf<RevenueEntryEntity?>(null) }
    var deleteTargetRevenue by remember { mutableStateOf<RevenueEntryEntity?>(null) }

    val eligibleIds = uiState.eligibleBatchReimbursementIds
    val selectedIds = uiState.selectedReimbursementIds
    val selectedCount = selectedIds.size
    val allEligibleSelected = eligibleIds.isNotEmpty() && selectedIds.size == eligibleIds.size

    AutovexHudBackground(modifier = modifier) {
        if (uiState.isLoading) {
            AutovexLoadingState(
                message = "CARREGANDO RECEITAS",
                subtitle = "Consolidando reembolsos, recebimentos e pendências...",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("revenue_screen_scroll"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Cabeçalho
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AutovexGlassIconButton(
                                icon = Icons.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                onClick = onNavigateBack,
                                tint = TextPrimary,
                                size = 48.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "MÓDULO RECEITAS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.0.sp,
                                        color = TextPrimary
                                    )
                                )
                                Text(
                                    text = "Reembolsos, Ganhos & Entradas Financeiras",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        color = TextSecondary
                                    )
                                )
                            }
                        }

                        AutovexIndustrialButton(
                            text = "+ RECEITA",
                            onClick = { showAddDialog = true },
                            type = IndustrialButtonType.ORANGE_PRIMARY,
                            height = 40.dp,
                            testTag = "btn_add_manual_revenue"
                        )
                    }
                }

                // Feedback de sucesso/erro
                val feedbackMsg = uiState.errorMessage ?: uiState.successMessage
                if (!feedbackMsg.isNullOrBlank()) {
                    item {
                        val isError = uiState.errorMessage != null
                        val accent = if (isError) StatusRed else StatusGreen
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .testTag("banner_revenue_feedback")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = feedbackMsg,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearMessages, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Fechar aviso", tint = TextPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // 2. Painel de Indicadores Financeiros
                item {
                    RevenueSummaryCard(
                        uiState = uiState,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 3. Recebimento em lote de reembolsos pendentes
                if (eligibleIds.isNotEmpty()) {
                    item {
                        AutovexMetallicPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            testTag = "panel_revenue_batch_controls"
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
                                            touchWidth = 48.dp,
                                            touchHeight = 48.dp,
                                            testTag = "checkbox_select_all_reimbursements"
                                        )
                                        Column {
                                            Text(
                                                text = "Selecionar todos",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPrimary
                                                )
                                            )
                                            Text(
                                                text = rememberAutovexAnimatedNumericText("${eligibleIds.size} reembolso(s) pendente(s)"),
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
                                                fontFamily = OrbitronFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold,
                                                color = if (selectedCount > 0) fuelTheme.highlight else TextSecondary,
                                                fontSize = 10.5.sp
                                            ),
                                            modifier = Modifier.testTag("text_batch_selected_count")
                                        )
                                        Text(
                                            text = rememberAutovexAnimatedNumericText(Formatters.formatCurrency(uiState.selectedReimbursementsTotalAmount)),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = OxaniumFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TextPrimary,
                                                fontSize = 14.5.sp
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
                }

                // 4. Lista de Receitas
                item {
                    Text(
                        text = "LANÇAMENTOS DE RECEITAS E REEMBOLSOS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = TextPrimary,
                            letterSpacing = 0.8.sp
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                if (uiState.revenues.isEmpty()) {
                    item {
                        AutovexEmptyState(
                            title = "Nenhuma receita encontrada",
                            message = "Reembolsos de viagens e pedágios aparecem automaticamente aqui.",
                            icon = Icons.Filled.MonetizationOn,
                            accentColor = fuelTheme.primary,
                            testTag = "revenue_empty_state",
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                } else {
                    items(uiState.revenues, key = { it.id }) { revenue ->
                        val isEligible = revenue.id in eligibleIds
                        val isSelected = revenue.id in selectedIds
                        RevenueItemCard(
                            revenue = revenue,
                            isBatchEligible = isEligible,
                            isBatchSelected = isSelected,
                            isProcessingBatch = uiState.isProcessingBatchPayment,
                            onToggleBatchSelection = { onToggleReimbursementSelection(revenue.id) },
                            onClick = { detailRevenueTarget = revenue },
                            onPayClick = { paymentTargetRevenue = revenue },
                            onDelete = { deleteTargetRevenue = revenue },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(30.dp))
                }
            }
        }
    }

    if (showBatchConfirmDialog && selectedCount > 0) {
        var batchNotes by remember(selectedIds) { mutableStateOf("Recebimento em lote") }
        val totalFormatted = Formatters.formatCurrency(uiState.selectedReimbursementsTotalAmount)
        val countLabel = if (selectedCount == 1) "1 reembolso selecionado" else "$selectedCount reembolsos selecionados"

        AutovexDialog(
            onDismissRequest = {
                if (!uiState.isProcessingBatchPayment) showBatchConfirmDialog = false
            },
            title = "CONFIRMAR RECEBIMENTO EM LOTE",
            icon = Icons.Filled.CheckCircle,
            confirmText = if (uiState.isProcessingBatchPayment) "PROCESSANDO..." else "CONFIRMAR",
            onConfirm = {
                showBatchConfirmDialog = false
                onConfirmBatchPayment(batchNotes)
            },
            confirmEnabled = !uiState.isProcessingBatchPayment && selectedCount > 0,
            confirmLoading = uiState.isProcessingBatchPayment,
            dismissText = "CANCELAR",
            onDismiss = {
                if (!uiState.isProcessingBatchPayment) showBatchConfirmDialog = false
            },
            dismissEnabled = !uiState.isProcessingBatchPayment,
            dismissOnBackPress = !uiState.isProcessingBatchPayment,
            dismissOnClickOutside = !uiState.isProcessingBatchPayment,
            accentColor = fuelTheme.primary,
            testTag = "dialog_confirm_batch_payment",
            confirmButtonTestTag = "btn_confirm_batch_payment",
            dismissButtonTestTag = "btn_cancel_batch_payment"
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
                            fontFamily = InterFontFamily,
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.testTag("dialog_batch_count")
                    )
                    Text(
                        text = "Total a receber: $totalFormatted",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        modifier = Modifier.testTag("dialog_batch_total")
                    )
                }
            }
            Text(
                text = "Será registrado apenas o saldo pendente de cada reembolso selecionado, preservando integralmente recebimentos parciais anteriores.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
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
    }

    if (showAddDialog) {
        ManualRevenueDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { cat, desc, amount, date, payer, notes ->
                onSaveManualRevenue(null, cat, desc, amount, date, payer, notes)
                showAddDialog = false
            }
        )
    }

    paymentTargetRevenue?.let { rev ->
        RecordPaymentDialog(
            revenue = rev,
            onDismiss = { paymentTargetRevenue = null },
            onConfirm = { amount, date, notes ->
                onRecordPayment(rev.id, amount, date, notes)
                paymentTargetRevenue = null
            }
        )
    }

    detailRevenueTarget?.let { rev ->
        RevenueDetailDialog(
            revenue = rev,
            onDismiss = { detailRevenueTarget = null }
        )
    }

    deleteTargetRevenue?.let { rev ->
        AutovexDialog(
            onDismissRequest = { deleteTargetRevenue = null },
            title = "CONFIRMAR EXCLUSÃO",
            icon = Icons.Filled.Delete,
            message = "Deseja excluir o lançamento \"${rev.description}\" (${Formatters.formatCurrency(rev.totalAmount)})?",
            confirmText = "EXCLUIR",
            onConfirm = {
                onDeleteRevenue(rev.id)
                deleteTargetRevenue = null
            },
            dismissText = "CANCELAR",
            onDismiss = { deleteTargetRevenue = null },
            accentColor = fuelTheme.primary,
            confirmAccentColor = StatusRed,
            testTag = "dialog_confirm_delete_revenue",
            confirmButtonTestTag = "btn_confirm_delete_revenue",
            dismissButtonTestTag = "btn_cancel_delete_revenue"
        )
    }
}

@Composable
private fun RevenueSummaryCard(
    uiState: RevenueUiState,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        testTag = "panel_revenue_summary"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "PAINEL FINANCEIRO DE ENTRADAS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = TextPrimary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RevenueMetricBox(
                    label = "Recebido Efetivo",
                    value = Formatters.formatCurrency(uiState.totalReceived),
                    subtext = "${uiState.receivedCount} quitadas",
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                val receivableSubtext = if (uiState.requestedCount > 0) {
                    "${uiState.pendingCount} pend. • ${uiState.requestedCount} solic."
                } else {
                    "${uiState.pendingCount} pendentes"
                }
                RevenueMetricBox(
                    label = "A Receber (Pendente)",
                    value = Formatters.formatCurrency(uiState.totalReceivable),
                    subtext = receivableSubtext,
                    accent = StatusAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RevenueMetricBox(
                    label = "Reembolso KM",
                    value = Formatters.formatCurrency(uiState.kmReimbursementTotal),
                    subtext = "Automático",
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                RevenueMetricBox(
                    label = "Reembolso Pedágios",
                    value = Formatters.formatCurrency(uiState.tollReimbursementTotal),
                    subtext = "Extratos Veloe",
                    accent = StatusAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RevenueMetricBox(
                    label = "Outras Receitas",
                    value = Formatters.formatCurrency(uiState.manualRevenueTotal),
                    subtext = "Manuais",
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                RevenueMetricBox(
                    label = "Recuperação",
                    value = String.format(Locale.US, "%.1f%%", uiState.recoveryPercentage),
                    subtext = "Taxa de recebimento",
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RevenueMetricBox(
    label: String,
    value: String,
    subtext: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalFuelVisualTheme.current.primary
) {
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp)
    ) {
        val valueFontSize = when {
            value.length >= 13 -> 11.sp
            value.length >= 10 -> 12.sp
            else -> 13.5.sp
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, color = TextMuted),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = valueFontSize,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = TextMuted),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RevenueFilterRow(
    selectedCategory: String,
    selectedStatus: String,
    modifier: Modifier = Modifier
) {
    // Simplified indicator or filter selector
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Filtrar por Categoria / Status",
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
    }
}

@Composable
private fun RevenueItemCard(
    revenue: RevenueEntryEntity,
    isBatchEligible: Boolean,
    isBatchSelected: Boolean,
    isProcessingBatch: Boolean,
    onToggleBatchSelection: () -> Unit,
    onClick: () -> Unit,
    onPayClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val isReceived = revenue.status == "RECEBIDA"
    val isPartial = revenue.status == "PARCIALMENTE_RECEBIDA"
    val isRequested = revenue.status == "SOLICITADO"
    val isCancelled = revenue.status == "CANCELADA"
    val accent = when {
        isBatchSelected -> fuelTheme.primary
        isReceived -> StatusGreen
        isPartial -> fuelTheme.primary
        isRequested -> fuelTheme.highlight
        isCancelled -> TextMuted
        else -> StatusAmber
    }
    val remaining = if (isCancelled) 0.0 else (revenue.totalAmount - revenue.receivedAmount).coerceAtLeast(0.0)
    val categoryIconTag = when (revenue.category) {
        "KM_REIMBURSEMENT" -> "icon_reimbursement_km_${revenue.id}"
        "TOLL_REIMBURSEMENT" -> "icon_reimbursement_toll_${revenue.id}"
        else -> "icon_revenue_manual_${revenue.id}"
    }
    val categoryLabel = formatCompactReimbursementCategoryLabel(revenue.category)
    val displayTitle = formatCompactReimbursementTitle(revenue.description, revenue.category)

    Autovex3DTile(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("card_revenue_${revenue.id}"),
        cutCornerSize = 10.dp,
        extrudeX = 3.5.dp,
        extrudeY = 4.5.dp,
        accentColor = accent,
        hasWarmBottomGlow = true,
        contentPadding = 7.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 1. Conjunto auxiliar compacto (checkbox + ícone próximos) + campo de rota predominante e amplo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isBatchEligible) {
                        AutovexMachinedCheckbox(
                            checked = isBatchSelected,
                            onCheckedChange = onToggleBatchSelection,
                            accentColor = fuelTheme.primary,
                            contentDescriptionText = "Selecionar ${revenue.description}",
                            enabled = !isProcessingBatch,
                            visualSize = 16.dp,
                            touchWidth = 48.dp,
                            touchHeight = 48.dp,
                            testTag = "checkbox_reimbursement_${revenue.id}"
                        )
                    }

                    AutovexReimbursementCategoryIcon(
                        category = revenue.category,
                        size = 20.dp,
                        testTag = categoryIconTag,
                        modifier = if (isBatchEligible) {
                            Modifier.clickable(enabled = !isProcessingBatch) {
                                onToggleBatchSelection()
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
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 15.5.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$categoryLabel • ${Formatters.formatShortDate(revenue.referenceDate)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            color = TextSecondary,
                            fontSize = 10.sp
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Valor do reembolso, situação do recebimento e ações compactas (sem aumentar altura do card)
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = accent,
                hasAccentSeam = false,
                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        val compactStatus = when (revenue.status) {
                            "PARCIALMENTE_RECEBIDA" -> "PARCIAL"
                            else -> revenue.status.replace("_", " ")
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    remaining > 0.01 -> "Restam ${Formatters.formatCurrency(remaining)}"
                                    isReceived -> "Recebido ${Formatters.formatCurrency(revenue.receivedAmount)}"
                                    else -> "Total ${Formatters.formatCurrency(revenue.totalAmount)}"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    color = if (isReceived) StatusGreen else TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = compactStatus,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = if (remaining > 0.01) {
                                "Total ${Formatters.formatCurrency(revenue.totalAmount)} • Rec. ${Formatters.formatCurrency(revenue.receivedAmount)}"
                            } else {
                                "Total previsto: ${Formatters.formatCurrency(revenue.totalAmount)}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (!isReceived && !isCancelled) {
                            AutovexCompactCardIconAction(
                                icon = Icons.Filled.Payment,
                                contentDescriptionText = "Registrar Pagamento",
                                onClick = onPayClick,
                                tint = TextPrimary,
                                accentColor = fuelTheme.primary,
                                enabled = !isProcessingBatch,
                                visualSize = 24.dp,
                                touchWidth = 48.dp,
                                touchHeight = 48.dp,
                                iconSize = 14.dp,
                                testTag = "btn_pay_revenue_${revenue.id}"
                            )
                        }
                        AutovexCompactCardIconAction(
                            icon = Icons.Outlined.Delete,
                            contentDescriptionText = "Excluir",
                            onClick = onDelete,
                            tint = Color(0xFFD6A0A0),
                            accentColor = StatusRed,
                            enabled = !isProcessingBatch,
                            visualSize = 24.dp,
                            touchWidth = 48.dp,
                            touchHeight = 48.dp,
                            iconSize = 14.dp,
                            testTag = "btn_delete_revenue_${revenue.id}"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualRevenueDialog(
    onDismiss: () -> Unit,
    onConfirm: (category: String, description: String, amount: Double, referenceDate: Long, payer: String, notes: String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var payer by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "NOVA RECEITA / GANHO MANUAL",
        icon = Icons.Filled.MonetizationOn,
        confirmText = "SALVAR",
        onConfirm = {
            val desc = description.trim()
            val amount = amountText.replace(",", ".").toDoubleOrNull()
            if (desc.isBlank()) {
                errorMessage = "Informe a descrição."
                return@AutovexDialog
            }
            if (amount == null || amount <= 0.0) {
                errorMessage = "Informe um valor válido."
                return@AutovexDialog
            }
            onConfirm("MANUAL_REVENUE", desc, amount, System.currentTimeMillis(), payer, notes)
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_manual_revenue",
        confirmButtonTestTag = "btn_save_manual_revenue",
        dismissButtonTestTag = "btn_cancel_manual_revenue"
    ) {
        if (errorMessage != null) {
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                cornerRadius = 6.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontSize = 11.5.sp
                    ),
                    modifier = Modifier.testTag("manual_revenue_error_text")
                )
            }
        }

        AutovexGlassTextField(
            value = description,
            onValueChange = {
                description = it
                errorMessage = null
            },
            label = { Text("Descrição *") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_manual_revenue_description")
        )

        AutovexGlassTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                errorMessage = null
            },
            label = { Text("Valor Total (R$) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_manual_revenue_amount")
        )

        AutovexGlassTextField(
            value = payer,
            onValueChange = { payer = it },
            label = { Text("Pagador / Empresa") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_manual_revenue_payer")
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    revenue: RevenueEntryEntity,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, paymentDate: Long, notes: String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val remaining = (revenue.totalAmount - revenue.receivedAmount).coerceAtLeast(0.0)
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", remaining)) }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "REGISTRAR RECEBIMENTO",
        icon = Icons.Filled.Payment,
        confirmText = "REGISTRAR",
        onConfirm = {
            val amount = amountText.replace(",", ".").toDoubleOrNull()
            if (amount == null || amount <= 0.0) {
                errorMessage = "Informe um valor válido."
                return@AutovexDialog
            }
            onConfirm(amount, System.currentTimeMillis(), notes)
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_record_revenue_payment",
        confirmButtonTestTag = "btn_confirm_record_revenue_payment",
        dismissButtonTestTag = "btn_cancel_record_revenue_payment"
    ) {
        if (errorMessage != null) {
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                cornerRadius = 6.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontSize = 11.5.sp
                    ),
                    modifier = Modifier.testTag("record_revenue_payment_error_text")
                )
            }
        }
        Text(
            text = rememberAutovexAnimatedNumericText("${revenue.description}\nTotal: ${Formatters.formatCurrency(revenue.totalAmount)} • Pendente: ${Formatters.formatCurrency(remaining)}"),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                color = TextSecondary
            )
        )

        AutovexGlassTextField(
            value = amountText,
            onValueChange = {
                amountText = it
                errorMessage = null
            },
            label = { Text("Valor Recebido (R$) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_revenue_payment_amount")
        )
    }
}

@Composable
private fun RevenueDetailDialog(
    revenue: RevenueEntryEntity,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "DETALHES DA RECEITA",
        icon = Icons.Filled.Receipt,
        confirmText = "FECHAR",
        onConfirm = onDismiss,
        dismissText = null,
        onDismiss = null,
        accentColor = fuelTheme.primary,
        testTag = "dialog_revenue_detail"
    ) {
        DetailRow("Categoria:", revenue.category)
        DetailRow("Descrição:", revenue.description)
        DetailRow("Valor Total:", Formatters.formatCurrency(revenue.totalAmount))
        DetailRow("Recebido:", Formatters.formatCurrency(revenue.receivedAmount))
        DetailRow("Pendente:", Formatters.formatCurrency((revenue.totalAmount - revenue.receivedAmount).coerceAtLeast(0.0)))
        DetailRow("Status:", revenue.status)
        DetailRow("Data:", Formatters.formatDate(revenue.referenceDate))
        if (revenue.payer.isNotBlank()) DetailRow("Pagador:", revenue.payer)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
        Text(text = value, style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
    }
}
