package com.example.features.trips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.domain.model.AmbiguousTollAlert
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import java.util.Locale

@Composable
fun TripReimbursementsSection(
    uiState: TripUiState,
    onRecordPayment: (revenueId: Long, amount: Double, notes: String) -> Unit,
    onDeletePayment: (paymentId: Long) -> Unit,
    onAssignAmbiguousToll: (tollId: Long, tripId: Long?) -> Unit,
    onSyncTollsRetroactively: () -> Unit,
    modifier: Modifier = Modifier
) {
    var paymentDialogTarget by remember { mutableStateOf<RevenueEntryEntity?>(null) }
    var ambiguousDialogTarget by remember { mutableStateOf<AmbiguousTollAlert?>(null) }

    val summary = uiState.reimbursementSummary
    val tripRevs = uiState.tripRevenues
    val revIdsSet = remember(tripRevs) { tripRevs.map { it.id }.toSet() }
    val tripPayments = remember(uiState.allPayments, revIdsSet) {
        uiState.allPayments.filter { it.revenueId in revIdsSet }
    }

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
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFF9900)
                        )
                    )
                    TextButton(onClick = onSyncTollsRetroactively) {
                        Icon(Icons.Filled.Sync, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "SINCRONIZAR PEDÁGIOS",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                        )
                    }
                }

                if (summary != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReimbKpiBox("Previsto KM", Formatters.formatCurrency(summary.expectedKmAmount), Color(0xFFF1F5FA), Modifier.weight(1f))
                        ReimbKpiBox("Previsto Pedágios", Formatters.formatCurrency(summary.expectedTollsAmount), Color(0xFF00E5FF), Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReimbKpiBox("Total Recebido", Formatters.formatCurrency(summary.totalReceivedAmount), Color(0xFF4CAF50), Modifier.weight(1f))
                        ReimbKpiBox("Saldo Pendente", Formatters.formatCurrency(summary.totalPendingAmount), Color(0xFFFFB300), Modifier.weight(1f))
                    }

                    val progress = (summary.recoveryPercent / 100.0).toFloat().coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "Recuperação: ${Formatters.formatNumber(summary.recoveryPercent, 1)}% (${Formatters.formatCurrency(summary.totalExpectedAmount)})",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFDCE6F2), fontSize = 10.sp)
                            )
                            Text(
                                text = "Pend: ${summary.pendingCount} • Parc: ${summary.partialCount} • Rec: ${summary.receivedCount}",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = Color(0xFF4CAF50),
                            trackColor = Color(0xFF1F2A38),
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
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                        Text(
                            text = "PEDÁGIOS COM MÚLTIPLOS DESLOCAMENTOS (${uiState.ambiguousTolls.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFFFB300))
                        )
                    }
                    uiState.ambiguousTolls.forEach { alert ->
                        AutovexInsetField(
                            cutCornerSize = 0.dp,
                            cornerRadius = 8.dp,
                            accentColor = Color(0xFFFFB300),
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
                                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${alert.candidateTrips.size} viagens compatíveis — toque para escolher vínculo",
                                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFFB300), fontSize = 10.sp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatCurrency(alert.toll.amount),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF)),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lançamentos de Reembolso (KM + Pedágio) com baixa parcial/total
        AutovexMetallicPanel(
            modifier = Modifier.fillMaxWidth(),
            testTag = "panel_reimbursement_entries"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "REEMBOLSOS POR DESLOCAMENTO & CATEGORIA (${tripRevs.size})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00E5FF)
                    )
                )

                if (tripRevs.isEmpty()) {
                    Text(
                        text = "Conclua um deslocamento profissional para gerar lançamentos de reembolso de KM e pedágios.",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF8FA2B8))
                    )
                } else {
                    tripRevs.forEach { rev ->
                        val pending = (rev.totalAmount - rev.receivedAmount).coerceAtLeast(0.0)
                        val categoryLabel = if (rev.category == "KM_REIMBURSEMENT") "Reembolso KM" else "Pedágio"
                        val statusColor = when (rev.status) {
                            "RECEBIDA" -> Color(0xFF4CAF50)
                            "PARCIALMENTE_RECEBIDA" -> Color(0xFF00E5FF)
                            else -> Color(0xFFFFB300)
                        }
                        AutovexInsetField(
                            cutCornerSize = 8.dp,
                            cornerRadius = 0.dp,
                            accentColor = statusColor,
                            hasAccentSeam = false,
                            contentPadding = PaddingValues(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = "$categoryLabel • ${Formatters.formatShortDate(rev.referenceDate)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = statusColor, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rev.status.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall.copy(color = statusColor, fontWeight = FontWeight.Bold, fontSize = 9.5.sp),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = rev.description,
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Previsto: ${Formatters.formatCurrency(rev.totalAmount)} • Recebido: ${Formatters.formatCurrency(rev.receivedAmount)}",
                                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF9EB0C4), fontSize = 10.sp)
                                        )
                                        Text(
                                            text = "Pendente: ${Formatters.formatCurrency(pending)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                color = if (pending <= 0.01) Color(0xFF4CAF50) else Color(0xFFFFB300),
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    if (pending > 0.01) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        AutovexIndustrialButton(
                                            text = "RECEBER",
                                            icon = Icons.Filled.AttachMoney,
                                            onClick = { paymentDialogTarget = rev },
                                            type = IndustrialButtonType.ORANGE_PRIMARY,
                                            height = 36.dp,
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

        // Histórico de Recebimentos (Pagamentos parciais/totais com opção de estorno)
        AutovexMetallicPanel(
            modifier = Modifier.fillMaxWidth(),
            testTag = "panel_reimbursement_payments_history"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HISTÓRICO DE RECEBIMENTOS (${tripPayments.size})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4CAF50)
                    )
                )
                if (tripPayments.isEmpty()) {
                    Text(
                        text = "Nenhum recebimento parcial ou integral registrado até o momento.",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF8FA2B8))
                    )
                } else {
                    val revMap = tripRevs.associateBy { it.id }
                    tripPayments.forEach { pay ->
                        val rev = revMap[pay.revenueId]
                        AutovexInsetField(
                            cutCornerSize = 0.dp,
                            cornerRadius = 8.dp,
                            contentPadding = PaddingValues(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rev?.description ?: "Reembolso #${pay.revenueId}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatDate(pay.paymentDate)} • ${Formatters.formatCurrency(pay.amount)}" +
                                            if (pay.notes.isNotBlank()) " • ${pay.notes}" else "",
                                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF4CAF50), fontSize = 10.sp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeletePayment(pay.id) },
                                    modifier = Modifier.testTag("btn_delete_payment_${pay.id}")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Estornar recebimento", tint = Color(0xFF9EAEC2), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    paymentDialogTarget?.let { rev ->
        val pending = (rev.totalAmount - rev.receivedAmount).coerceAtLeast(0.0)
        var amountText by remember(rev.id) { mutableStateOf(String.format(Locale.US, "%.2f", pending)) }
        var notesText by remember(rev.id) { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { paymentDialogTarget = null },
            containerColor = Color(0xFF141922),
            title = {
                Text(
                    text = "REGISTRAR RECEBIMENTO",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFFF9900))
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = Color(0xFFFF5252), fontSize = 11.5.sp)
                    }
                    Text(
                        text = "${rev.description}\nSaldo pendente: ${Formatters.formatCurrency(pending)}",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4))
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            errorMsg = null
                        },
                        label = { Text("Valor recebido (R$) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = tripFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_payment_amount")
                    )
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Observação (opcional)") },
                        singleLine = true,
                        colors = tripFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val amt = amountText.replace(",", ".").toDoubleOrNull()
                        if (amt == null || !amt.isFinite() || amt <= 0.0) {
                            errorMsg = "Informe um valor maior que zero."
                            return@TextButton
                        }
                        if (amt > pending + 0.01) {
                            errorMsg = "Valor não pode exceder o saldo pendente (${Formatters.formatCurrency(pending)})."
                            return@TextButton
                        }
                        onRecordPayment(rev.id, amt, notesText)
                        paymentDialogTarget = null
                    },
                    modifier = Modifier.testTag("btn_confirm_record_payment")
                ) {
                    Text("CONFIRMAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { paymentDialogTarget = null }) {
                    Text("CANCELAR", color = Color(0xFF9EADBD))
                }
            }
        )
    }

    ambiguousDialogTarget?.let { alert ->
        AlertDialog(
            onDismissRequest = { ambiguousDialogTarget = null },
            containerColor = Color(0xFF141922),
            title = {
                Text(
                    text = "VINCULAR PEDÁGIO AMBÍGUO",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFFFB300))
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${alert.toll.dateText} ${alert.toll.timeText} • ${alert.toll.concessionaire} (${Formatters.formatCurrency(alert.toll.amount)})\nEscolha o deslocamento correspondente:",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4))
                    )
                    alert.candidateTrips.forEach { trip ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF10151E),
                            border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssignAmbiguousToll(alert.toll.id, trip.id)
                                    ambiguousDialogTarget = null
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${trip.origin} ➔ ${trip.destination}", style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold))
                                Text(
                                    text = "${Formatters.formatDate(trip.startTimestamp)} – ${trip.endTimestamp?.let { Formatters.formatDate(it) } ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF00E5FF), fontSize = 10.sp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { ambiguousDialogTarget = null }) {
                    Text("FECHAR", color = Color(0xFF9EADBD))
                }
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
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = accent, fontSize = 13.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
