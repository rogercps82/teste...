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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import com.example.core.util.Formatters
import com.example.database.entity.RevenueEntryEntity
import com.example.ui.components.Autovex3DTile
import com.example.ui.components.AutovexCompactCardIconAction
import com.example.ui.components.AutovexGlassActionButton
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
                                                text = "${eligibleIds.size} reembolso(s) pendente(s)",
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
                                            text = Formatters.formatCurrency(uiState.selectedReimbursementsTotalAmount),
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .opticalLiquidGlassSurface(cornerRadius = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MonetizationOn,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Nenhuma receita encontrada",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Reembolsos de viagens e pedágios aparecem automaticamente aqui.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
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
        AlertDialog(
            onDismissRequest = { deleteTargetRevenue = null },
            containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
            modifier = Modifier.testTag("dialog_confirm_delete_revenue"),
            title = {
                Text(
                    text = "CONFIRMAR EXCLUSÃO",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            },
            text = {
                Text(
                    text = "Deseja excluir o lançamento \"${rev.description}\" (${Formatters.formatCurrency(rev.totalAmount)})?",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            },
            confirmButton = {
                AutovexGlassActionButton(
                    text = "EXCLUIR",
                    onClick = {
                        onDeleteRevenue(rev.id)
                        deleteTargetRevenue = null
                    },
                    accentColor = StatusRed,
                    isPrimary = true,
                    testTag = "btn_confirm_delete_revenue"
                )
            },
            dismissButton = {
                AutovexGlassActionButton(
                    text = "CANCELAR",
                    onClick = { deleteTargetRevenue = null },
                    accentColor = Color(0xFF9EADBD),
                    testTag = "btn_cancel_delete_revenue"
                )
            }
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
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted),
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
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TextMuted),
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
                            touchWidth = 22.dp,
                            touchHeight = 34.dp,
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
                            fontSize = 9.5.sp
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
                                    fontSize = 9.5.sp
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
                                fontSize = 9.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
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
                                touchWidth = 30.dp,
                                touchHeight = 32.dp,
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
                            touchWidth = 30.dp,
                            touchHeight = 32.dp,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        title = {
            Text(
                text = "NOVA RECEITA / GANHO MANUAL",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = TextPrimary, fontSize = 11.5.sp)
                }

                AutovexGlassTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição *") },
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )

                AutovexGlassTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Valor Total (R$) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )

                AutovexGlassTextField(
                    value = payer,
                    onValueChange = { payer = it },
                    label = { Text("Pagador / Empresa") },
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "SALVAR",
                accentColor = fuelTheme.primary,
                isPrimary = true,
                onClick = {
                    val desc = description.trim()
                    val amount = amountText.replace(",", ".").toDoubleOrNull()
                    if (desc.isBlank()) {
                        errorMessage = "Informe a descrição."
                        return@AutovexGlassActionButton
                    }
                    if (amount == null || amount <= 0.0) {
                        errorMessage = "Informe um valor válido."
                        return@AutovexGlassActionButton
                    }
                    onConfirm("MANUAL_REVENUE", desc, amount, System.currentTimeMillis(), payer, notes)
                }
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                accentColor = Color(0xFF9EADBD)
            )
        }
    )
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        title = {
            Text(
                text = "REGISTRAR RECEBIMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = TextPrimary, fontSize = 11.5.sp)
                }
                Text(
                    text = "${revenue.description}\nTotal: ${Formatters.formatCurrency(revenue.totalAmount)} • Pendente: ${Formatters.formatCurrency(remaining)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )

                AutovexGlassTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Valor Recebido (R$) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "REGISTRAR",
                accentColor = fuelTheme.primary,
                isPrimary = true,
                onClick = {
                    val amount = amountText.replace(",", ".").toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        errorMessage = "Informe um valor válido."
                        return@AutovexGlassActionButton
                    }
                    onConfirm(amount, System.currentTimeMillis(), notes)
                }
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                accentColor = TextMuted
            )
        }
    )
}

@Composable
private fun RevenueDetailDialog(
    revenue: RevenueEntryEntity,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        title = {
            Text(
                text = "DETALHES DA RECEITA",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Categoria:", revenue.category)
                DetailRow("Descrição:", revenue.description)
                DetailRow("Valor Total:", Formatters.formatCurrency(revenue.totalAmount))
                DetailRow("Recebido:", Formatters.formatCurrency(revenue.receivedAmount))
                DetailRow("Pendente:", Formatters.formatCurrency((revenue.totalAmount - revenue.receivedAmount).coerceAtLeast(0.0)))
                DetailRow("Status:", revenue.status)
                DetailRow("Data:", Formatters.formatDate(revenue.referenceDate))
                if (revenue.payer.isNotBlank()) DetailRow("Pagador:", revenue.payer)
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary,
                isPrimary = true
            )
        }
    )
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
