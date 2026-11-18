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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.RevenueEntryEntity
import com.example.ui.components.Autovex3DTile
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import java.util.Locale

@Composable
fun RevenueScreen(
    uiState: RevenueUiState,
    onSaveManualRevenue: (id: Long?, category: String, description: String, totalAmount: Double, referenceDate: Long, payer: String, notes: String) -> Unit,
    onRecordPayment: (revenueId: Long, amount: Double, paymentDate: Long, notes: String) -> Unit,
    onDeleteRevenue: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var paymentTargetRevenue by remember { mutableStateOf<RevenueEntryEntity?>(null) }
    var detailRevenueTarget by remember { mutableStateOf<RevenueEntryEntity?>(null) }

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
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                                    .background(Color(0xFF1D2430))
                                    .border(1.dp, Color(0xFF384656), CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                            ) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar", tint = Color(0xFFFF8800))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "MÓDULO RECEITAS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.2.sp,
                                        color = Color(0xFFF1F5FA)
                                    )
                                )
                                Text(
                                    text = "Reembolsos, Ganhos & Entradas Financeiras",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        color = Color(0xFF9EAEC2)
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

                // 2. Painel de Indicadores Financeiros
                item {
                    RevenueSummaryCard(
                        uiState = uiState,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 3. Filtros de Categoria e Status
                item {
                    RevenueFilterRow(
                        selectedCategory = uiState.filterCategory,
                        selectedStatus = uiState.filterStatus,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 4. Lista de Receitas
                item {
                    Text(
                        text = "LANÇAMENTOS DE RECEITAS E REEMBOLSOS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = Color(0xFFFF9900),
                            letterSpacing = 0.8.sp
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                if (uiState.revenues.isEmpty()) {
                    item {
                        Surface(
                            shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
                            color = Color(0xFF141922),
                            border = BorderStroke(1.dp, Color(0xFF283444)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MonetizationOn,
                                    contentDescription = null,
                                    tint = Color(0xFF6B7A8D),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Nenhuma receita encontrada",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = Color(0xFF9EAEC2),
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Reembolsos de viagens e pedágios aparecem automaticamente aqui.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF6B7A8D)),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(uiState.revenues) { revenue ->
                        RevenueItemCard(
                            revenue = revenue,
                            onClick = { detailRevenueTarget = revenue },
                            onPayClick = { paymentTargetRevenue = revenue },
                            onDelete = { onDeleteRevenue(revenue.id) },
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
}

@Composable
private fun RevenueSummaryCard(
    uiState: RevenueUiState,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        testTag = "panel_revenue_summary"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "PAINEL FINANCEIRO DE ENTRADAS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = Color(0xFFFF9900)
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
                    accent = Color(0xFF00E5FF),
                    modifier = Modifier.weight(1f)
                )
                RevenueMetricBox(
                    label = "A Receber (Pendente)",
                    value = Formatters.formatCurrency(uiState.totalReceivable),
                    subtext = "${uiState.pendingCount} pendentes",
                    accent = Color(0xFFFF7A00),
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
                    modifier = Modifier.weight(1f)
                )
                RevenueMetricBox(
                    label = "Reembolso Pedágios",
                    value = Formatters.formatCurrency(uiState.tollReimbursementTotal),
                    subtext = "Extratos Veloe",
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
                    modifier = Modifier.weight(1f)
                )
                RevenueMetricBox(
                    label = "Recuperação",
                    value = String.format(Locale.US, "%.1f%%", uiState.recoveryPercentage),
                    subtext = "Taxa de recebimento",
                    accent = Color(0xFF4CAF50),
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
    accent: Color = Color(0xFFF1F5FA)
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
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = Color(0xFF9EB0C4)),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = valueFontSize,
                    color = accent
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = Color(0xFF6B7A8D)),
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
            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF9EB0C4))
        )
    }
}

@Composable
private fun RevenueItemCard(
    revenue: RevenueEntryEntity,
    onClick: () -> Unit,
    onPayClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isReceived = revenue.status == "RECEBIDA"
    val isPartial = revenue.status == "PARCIALMENTE_RECEBIDA"
    val accent = when {
        isReceived -> Color(0xFF4CAF50)
        isPartial -> Color(0xFF00E5FF)
        else -> Color(0xFFFF7A00)
    }
    val remaining = (revenue.totalAmount - revenue.receivedAmount).coerceAtLeast(0.0)

    Autovex3DTile(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cutCornerSize = 10.dp,
        extrudeX = 4.5.dp,
        extrudeY = 5.5.dp,
        accentColor = accent,
        hasWarmBottomGlow = true,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonetizationOn,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = revenue.description,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF1F5FA),
                            fontSize = 13.5.sp
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 5.dp,
                        accentColor = accent,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Total: ${Formatters.formatCurrency(revenue.totalAmount)} • Recebido: ${Formatters.formatCurrency(revenue.receivedAmount)}",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4), fontSize = 10.5.sp),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatShortDate(revenue.referenceDate)} • Status: ${revenue.status}" +
                                    if (remaining > 0.0) " (Restam ${Formatters.formatCurrency(remaining)})" else "",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = accent,
                                    fontSize = 9.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isReceived) {
                    IconButton(
                        onClick = onPayClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Payment,
                            contentDescription = "Registrar Pagamento",
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Excluir",
                        tint = Color(0xFF8A99AC),
                        modifier = Modifier.size(16.dp)
                    )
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
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var payer by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "NOVA RECEITA / GANHO MANUAL",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = Color(0xFFFF4444), fontSize = 11.5.sp)
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição *") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF7A00),
                        unfocusedBorderColor = Color(0xFF384656),
                        focusedLabelColor = Color(0xFFFF7A00),
                        unfocusedLabelColor = Color(0xFF9EAEC2),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Valor Total (R$) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF7A00),
                        unfocusedBorderColor = Color(0xFF384656),
                        focusedLabelColor = Color(0xFFFF7A00),
                        unfocusedLabelColor = Color(0xFF9EAEC2),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = payer,
                    onValueChange = { payer = it },
                    label = { Text("Pagador / Empresa") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF7A00),
                        unfocusedBorderColor = Color(0xFF384656),
                        focusedLabelColor = Color(0xFFFF7A00),
                        unfocusedLabelColor = Color(0xFF9EAEC2),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val desc = description.trim()
                    val amount = amountText.replace(",", ".").toDoubleOrNull()
                    if (desc.isBlank()) {
                        errorMessage = "Informe a descrição."
                        return@TextButton
                    }
                    if (amount == null || amount <= 0.0) {
                        errorMessage = "Informe um valor válido."
                        return@TextButton
                    }
                    onConfirm("MANUAL_REVENUE", desc, amount, System.currentTimeMillis(), payer, notes)
                }
            ) {
                Text("SALVAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
private fun RecordPaymentDialog(
    revenue: RevenueEntryEntity,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, paymentDate: Long, notes: String) -> Unit
) {
    val remaining = (revenue.totalAmount - revenue.receivedAmount).coerceAtLeast(0.0)
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", remaining)) }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "REGISTRAR RECEBIMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = Color(0xFFFF4444), fontSize = 11.5.sp)
                }
                Text(
                    text = "${revenue.description}\nTotal: ${Formatters.formatCurrency(revenue.totalAmount)} • Pendente: ${Formatters.formatCurrency(remaining)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4))
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Valor Recebido (R$) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFF7A00),
                        unfocusedBorderColor = Color(0xFF384656),
                        focusedLabelColor = Color(0xFFFF7A00),
                        unfocusedLabelColor = Color(0xFF9EAEC2),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = amountText.replace(",", ".").toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        errorMessage = "Informe um valor válido."
                        return@TextButton
                    }
                    onConfirm(amount, System.currentTimeMillis(), notes)
                }
            ) {
                Text("REGISTRAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
private fun RevenueDetailDialog(
    revenue: RevenueEntryEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "DETALHES DA RECEITA",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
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
            TextButton(onClick = onDismiss) {
                Text("FECHAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4)))
        Text(text = value, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold))
    }
}
