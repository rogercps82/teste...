package com.example.features.fuel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.util.Formatters
import com.example.domain.model.CalibrationAssociationMode
import com.example.domain.model.EnrichedBarSimulationItem
import com.example.domain.model.RefuelAssociationCandidate
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.IndustrialButtonType
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val DialogDateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))

@Composable
internal fun BarSimulationDetailAndReviewDialog(
    item: EnrichedBarSimulationItem,
    candidates: List<RefuelAssociationCandidate>,
    onManualAssociate: (simulationId: String, refuelId: Long, justification: String) -> Unit,
    onDissociate: (simulationId: String, justification: String) -> Unit,
    onDismiss: () -> Unit
) {
    val record = item.record
    val fuelSpec = AutovexFuelPalette.forFuelName(record.fuelName)
    var selectedCandidateId by remember(record.id) { mutableStateOf<Long?>(null) }
    var showDissociateForm by remember(record.id) { mutableStateOf(false) }
    var justificationText by remember(record.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 420.dp)
            .testTag("dialog_bar_simulation_review"),
        shape = CutCornerShape(12.dp),
        containerColor = Color(0xFF141A22),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "SIMULAÇÃO ${record.selectedBars}/9 • ${record.fuelName.uppercase(Locale("pt", "BR"))}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.4.sp,
                        color = TextPrimary
                    )
                )
                Text(
                    text = "${DialogDateTimeFormat.format(Date(record.timestampMs))} • ${item.effectiveStatus.label}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Resumo numérico inicial vs calibrado
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = fuelSpec.accent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReviewMetricLine(
                            label = "Volume inicial (proporcional)",
                            value = "${formatCleanLiters(record.initialEstimatedLiters)} L"
                        )
                        ReviewMetricLine(
                            label = "Volume observado real",
                            value = item.observedLiters?.let { "${formatCleanLiters(it)} L" } ?: "AGUARDANDO CALIBRAÇÃO",
                            valueColor = if (item.observedLiters != null) StatusGreen else StatusAmber
                        )
                        item.deltaFromInitialLiters?.let { delta ->
                            val sign = if (delta >= 0.0) "+" else "-"
                            ReviewMetricLine(
                                label = "Diferença vs. inicial",
                                value = "$sign${Formatters.formatNumber(abs(delta), 1)} L",
                                valueColor = fuelSpec.glow
                            )
                        }
                        item.evolutionFromPreviousLiters?.let { evo ->
                            val sign = if (evo >= 0.0) "+" else "-"
                            ReviewMetricLine(
                                label = "Evolução vs. observação anterior",
                                value = "$sign${Formatters.formatNumber(abs(evo), 1)} L"
                            )
                        }
                        item.levelCalibratedLiters?.let { calibrated ->
                            ReviewMetricLine(
                                label = "Calibrado atual (${record.selectedBars}/9)",
                                value = "${formatCleanLiters(calibrated)} L (n=${item.levelObservationsCount})"
                            )
                        }
                        ReviewMetricLine(
                            label = "Autonomia estimada salva",
                            value = record.estimatedAutonomyKm?.let { "~${Formatters.formatNumber(it, 0)} km" }
                                ?: "MÉDIA INDISPONÍVEL"
                        )
                        if (item.associatedRefuelSummary != null) {
                            val modeTag = when (record.associationMode) {
                                CalibrationAssociationMode.AUTOMATIC -> "Automática"
                                CalibrationAssociationMode.MANUAL -> "Manual"
                                CalibrationAssociationMode.NONE -> "Sem vínculo"
                            }
                            ReviewMetricLine(
                                label = "Vínculo ($modeTag)",
                                value = item.associatedRefuelSummary
                            )
                        }
                    }
                }

                // Ação de revisão/desvinculação com justificativa obrigatória
                if (record.associatedRefuelId != null) {
                    if (!showDissociateForm) {
                        AutovexRaisedButton(
                            onClick = {
                                showDissociateForm = true
                                selectedCandidateId = null
                                justificationText = ""
                            },
                            accentColor = StatusAmber,
                            cutCornerSize = 6.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            testTag = "btn_open_dissociate_bar_sim"
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LinkOff,
                                    contentDescription = "Desvincular calibração",
                                    tint = StatusAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = "DESVINCULAR / REVISAR CALIBRAÇÃO",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        letterSpacing = 0.5.sp,
                                        color = TextPrimary
                                    )
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Informe o motivo da desvinculação (mín. 5 caracteres). A alteração ficará registrada no histórico de revisão:",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    color = StatusAmber
                                )
                            )
                            AutovexGlassTextField(
                                value = justificationText,
                                onValueChange = { justificationText = it },
                                label = { Text("Justificativa obrigatória") },
                                placeholder = { Text("Ex.: Abastecimento foi de outra viagem") },
                                singleLine = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_dissociate_justification")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { showDissociateForm = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancelar", color = TextSecondary)
                                }
                                AutovexIndustrialButton(
                                    text = "CONFIRMAR",
                                    onClick = {
                                        onDissociate(record.id, justificationText.trim())
                                        showDissociateForm = false
                                        justificationText = ""
                                    },
                                    enabled = justificationText.trim().length >= 5,
                                    type = IndustrialButtonType.ORANGE_PRIMARY,
                                    accentColor = StatusRed,
                                    height = 42.dp,
                                    modifier = Modifier.weight(1f),
                                    testTag = "btn_confirm_dissociate_bar_sim"
                                )
                            }
                        }
                    }
                }

                // Associação manual assistida (somente com abastecimentos reais completos elegíveis)
                HorizontalDivider(color = Color(0xFF283340))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = "Associação manual",
                        tint = fuelSpec.glow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "ASSOCIAÇÃO MANUAL A ABASTECIMENTO REAL",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.4.sp,
                            color = TextPrimary
                        )
                    )
                }

                if (candidates.isEmpty()) {
                    Text(
                        text = "Nenhum abastecimento completo posterior elegível encontrado para ${record.fuelName}. Apenas tanques cheios reais e coerentes são aceitos.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            color = TextMuted
                        )
                    )
                } else {
                    candidates.take(5).forEach { candidate ->
                        val isPicked = selectedCandidateId == candidate.fuelEntry.id
                        val station = candidate.fuelEntry.gasStation.ifBlank { "Posto não informado" }
                        AutovexRaisedButton(
                            onClick = {
                                selectedCandidateId = candidate.fuelEntry.id
                                showDissociateForm = false
                            },
                            isSelected = isPicked,
                            accentColor = fuelSpec.accent,
                            cutCornerSize = 6.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            testTag = "candidate_refuel_${candidate.fuelEntry.id}"
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${DialogDateTimeFormat.format(Date(candidate.fuelEntry.timestamp))} • $station",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            color = TextPrimary
                                        )
                                    )
                                }
                                Text(
                                    text = "Abast.: ${Formatters.formatNumber(candidate.fuelEntry.liters, 1)} L • Obs. restante: ${formatCleanLiters(candidate.observedRemainingLiters)} L (+${Formatters.formatNumber(candidate.elapsedHours, 1)}h)",
                                    style = AutovexNumericTypography.tabularAmount.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TextSecondary
                                    )
                                )
                                candidate.warningNote?.let { note ->
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            color = StatusAmber
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (selectedCandidateId != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        AutovexGlassTextField(
                            value = justificationText,
                            onValueChange = { justificationText = it },
                            label = { Text("Justificativa obrigatória da associação manual") },
                            placeholder = { Text("Ex.: Enchi o tanque no dia seguinte após registrar 4/9") },
                            singleLine = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_manual_associate_justification")
                        )
                        AutovexIndustrialButton(
                            text = "CONFIRMAR ASSOCIAÇÃO MANUAL",
                            onClick = {
                                val targetId = selectedCandidateId ?: return@AutovexIndustrialButton
                                onManualAssociate(record.id, targetId, justificationText.trim())
                                selectedCandidateId = null
                                justificationText = ""
                            },
                            enabled = justificationText.trim().length >= 5,
                            type = IndustrialButtonType.ORANGE_PRIMARY,
                            accentColor = fuelSpec.accent,
                            height = 44.dp,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "btn_confirm_manual_associate"
                        )
                    }
                }

                // Trilha de auditoria / revisão (se houver)
                if (record.revisionHistory.isNotEmpty()) {
                    HorizontalDivider(color = Color(0xFF283340))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "Histórico de revisão",
                            tint = TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "HISTÓRICO DE REVISÕES (${record.revisionHistory.size})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 0.4.sp,
                                color = TextSecondary
                            )
                        )
                    }
                    record.revisionHistory.reversed().forEach { rev ->
                        Text(
                            text = "• ${DialogDateTimeFormat.format(Date(rev.timestampMs))} [${rev.action}]: ${rev.justification}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_bar_simulation_review")
            ) {
                Text(
                    text = "FECHAR",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        }
    )
}

@Composable
private fun ReviewMetricLine(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                color = TextSecondary
            )
        )
        Text(
            text = value,
            style = AutovexNumericTypography.tabularAmount.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = valueColor
            )
        )
    }
}

@Composable
internal fun BarSimulationDeleteConfirmationDialog(
    item: EnrichedBarSimulationItem,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.90f)
            .widthIn(max = 400.dp)
            .testTag("dialog_delete_bar_simulation"),
        shape = CutCornerShape(12.dp),
        containerColor = Color(0xFF141A22),
        icon = {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Excluir simulação",
                tint = StatusRed,
                modifier = Modifier.size(26.dp)
            )
        },
        title = {
            Text(
                text = "EXCLUIR SIMULAÇÃO ${item.record.selectedBars}/9?",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Esta ação remove apenas o registro isolado do histórico do simulador (${item.record.fuelName}, ${DialogDateTimeFormat.format(Date(item.record.timestampMs))}).",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = StatusGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Nenhum abastecimento real, hodômetro ou dado financeiro será alterado ou excluído.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = StatusGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "EXCLUIR",
                onClick = onConfirmDelete,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                accentColor = StatusRed,
                height = 42.dp,
                testTag = "btn_confirm_delete_bar_simulation"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_delete_bar_simulation")
            ) {
                Text("CANCELAR", color = TextSecondary)
            }
        }
    )
}
