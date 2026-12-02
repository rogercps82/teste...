package com.example.features.adx

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adx.HistoricalImportCommitResult
import com.example.adx.HistoricalImportDryRunReport
import com.example.adx.HistoricalImportPhase
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val HistAmber = Color(0xFFFFB74D)
private val HistRed = Color(0xFFEF5350)
private val HistCyan = Color(0xFF29B6F6)

@Composable
internal fun HistoricalAdxImportDialog(
    state: HistoricalImportUiState,
    onPickFile: () -> Unit,
    onResimulate: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val phaseAccent = when (state.phase) {
        HistoricalImportPhase.AWAITING_FILE -> TextSecondary
        HistoricalImportPhase.VALIDATING,
        HistoricalImportPhase.CONVERTING,
        HistoricalImportPhase.PREPARING_IDENTITIES,
        HistoricalImportPhase.VERIFYING_RELATIONSHIPS -> HistCyan
        HistoricalImportPhase.READY_FOR_CONFIRMATION -> if (state.dryRunReport?.canConfirm == true) StatusGreen else HistRed
        HistoricalImportPhase.IMPORTING -> fuelTheme.primary
        HistoricalImportPhase.COMPLETED -> StatusGreen
        HistoricalImportPhase.FAILED -> HistRed
    }

    AlertDialog(
        onDismissRequest = { if (!state.isWorking) onDismiss() },
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.97f),
        modifier = Modifier.testTag("historical_import_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "Conversor histórico PORTABLE_SAF",
                            tint = fuelTheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "IMPORTAR BACKUP HISTÓRICO",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }
                    AdxStatusChip(
                        label = "ETAPA ${state.phase.stepNumber}/9",
                        accent = phaseAccent
                    )
                }
                Text(
                    text = "Estado: ${state.phase.label}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = phaseAccent
                    ),
                    modifier = Modifier.testTag("historical_import_phase_label")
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
                Text(
                    text = "Importa backups PORTABLE_SAF v9 (ou v10) via Android SAF, prepara identidades syncUuid no Room v12 sem alterar o arquivo original e habilita exportação imediata pelo Transmissor ADX 1.0.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                )

                if (state.isWorking) {
                    LinearProgressIndicator(
                        color = phaseAccent,
                        trackColor = phaseAccent.copy(alpha = 0.2f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("historical_import_progress")
                    )
                }

                if (state.selectedFileName != null) {
                    AutovexInsetField(
                        cutCornerSize = 0.dp,
                        cornerRadius = 8.dp,
                        accentColor = phaseAccent,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "ARQUIVO SELECIONADO (SOMENTE LEITURA)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    color = TextMuted
                                )
                            )
                            Text(
                                text = state.selectedFileName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutovexButton(
                        text = if (state.selectedUri == null) "SELECIONAR .JSON" else "OUTRO ARQUIVO",
                        onClick = onPickFile,
                        enabled = !state.isWorking,
                        icon = Icons.Filled.FileOpen,
                        isPrimary = state.selectedUri == null,
                        modifier = Modifier.weight(1f),
                        testTag = "btn_historical_select_file"
                    )
                    if (state.selectedUri != null) {
                        AutovexButton(
                            text = "SIMULAR",
                            onClick = onResimulate,
                            enabled = !state.isWorking,
                            icon = Icons.Filled.PlayArrow,
                            isPrimary = false,
                            modifier = Modifier.weight(1f),
                            testTag = "btn_historical_simulate"
                        )
                    }
                }

                state.dryRunReport?.let { report ->
                    HistoricalDryRunSummarySection(report = report)
                }

                state.commitResult?.let { commit ->
                    HistoricalCommitSuccessSection(commit = commit)
                }

                if (state.errorDiagnostic != null) {
                    Surface(
                        color = HistRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HistRed.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("historical_import_error_box")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Erro na importação histórica",
                                tint = HistRed,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = state.errorDiagnostic,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    color = HistRed
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state.phase == HistoricalImportPhase.COMPLETED) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.isWorking,
                    modifier = Modifier.testTag("btn_historical_done")
                ) {
                    Text("CONCLUIR", color = StatusGreen, fontWeight = FontWeight.Bold)
                }
            } else {
                val canConfirm = state.phase == HistoricalImportPhase.READY_FOR_CONFIRMATION &&
                    state.dryRunReport?.canConfirm == true &&
                    !state.isWorking
                TextButton(
                    onClick = onConfirmImport,
                    enabled = canConfirm,
                    modifier = Modifier.testTag("btn_historical_confirm")
                ) {
                    Text(
                        text = "CONFIRMAR IMPORTAÇÃO",
                        color = if (canConfirm) StatusGreen else TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            if (state.phase != HistoricalImportPhase.COMPLETED) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.isWorking,
                    modifier = Modifier.testTag("btn_historical_cancel")
                ) {
                    Text("CANCELAR", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
private fun HistoricalDryRunSummarySection(report: HistoricalImportDryRunReport) {
    val fuelTheme = LocalFuelVisualTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AutovexInsetField(
            cutCornerSize = 0.dp,
            cornerRadius = 8.dp,
            accentColor = if (report.canConfirm) StatusGreen else HistRed,
            hasAccentSeam = true,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("historical_dry_run_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SIMULAÇÃO DRY-RUN • ${report.sourceBackupType} v${report.sourceSchemaVersion}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                Text(
                    text = "Veículo: ${report.vehicleSummary} • SHA-256: ${if (report.sourceIntegrityVerified) "Verificado" else "Ausente no v9 (validado estruturalmente)"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextSecondary)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DryRunMetricChip("LIDOS", report.totalRecordsRead.toString(), HistCyan, Modifier.weight(1f))
                    DryRunMetricChip("ELEGÍVEIS ADX", report.eligibleAdxRecordsCount.toString(), StatusGreen, Modifier.weight(1f))
                    DryRunMetricChip("EXCLUÍDOS", report.excludedLocalRecordsCount.toString(), HistAmber, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DryRunMetricChip("NOVOS", report.newRecordsCount.toString(), fuelTheme.primary, Modifier.weight(1f))
                    DryRunMetricChip("EXISTENTES", report.existingMatchedRecordsCount.toString(), TextSecondary, Modifier.weight(1f))
                    DryRunMetricChip("VÍNCULOS FK", report.associatedRelationshipsCount.toString(), HistCyan, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DryRunMetricChip("UUID PRESERV.", report.syncUuidPreservedCount.toString(), TextPrimary, Modifier.weight(1f))
                    DryRunMetricChip("UUID V4 GERAR", report.syncUuidToGenerateCount.toString(), StatusGreen, Modifier.weight(1f))
                    DryRunMetricChip("PACOTE FULL", report.expectedFullPackageRecordsCount.toString(), StatusGreen, Modifier.weight(1f))
                }

                Text(
                    text = "Viagens: ${report.workTripsCount} Trabalho / ${report.personalTripsCount} Pessoal • Receitas PENDENTE: ${report.pendingRevenuesCount} • Pedágios: ${report.tollBatchesCount} lotes / ${report.tollEntriesCount} passagens / ${report.tollHistoryCount} histórico • Espelhos manutenção: ${report.maintenanceMirrorsCount}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                )

                if (report.excludedLocalRecordsCount > 0) {
                    Text(
                        text = "Excluídos do ADX (mantidos apenas no Room local): ${report.excludedMeasurementCount} medições, ${report.excludedAlertCount} alertas.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = HistAmber
                        )
                    )
                }
            }
        }

        if (report.blockingReasons.isNotEmpty()) {
            Surface(
                color = HistRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, HistRed.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("historical_dry_run_conflicts")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Conflitos bloqueantes",
                            tint = HistRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CONFLITOS BLOQUEANTES (${report.blockingReasons.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = HistRed
                            )
                        )
                    }
                    report.blockingReasons.take(6).forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = HistRed)
                        )
                    }
                }
            }
        }

        if (report.warnings.isNotEmpty()) {
            Surface(
                color = HistAmber.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, HistAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Observações da simulação",
                            tint = HistAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "DIAGNÓSTICO & COMPATIBILIDADE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = HistAmber
                            )
                        )
                    }
                    report.warnings.take(6).forEach { warn ->
                        Text(
                            text = "• $warn",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = HistAmber)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoricalCommitSuccessSection(commit: HistoricalImportCommitResult) {
    Surface(
        color = StatusGreen.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("historical_import_success_card")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Importação histórica concluída",
                    tint = StatusGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "COMMIT ROOM v12 CONCLUÍDO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = StatusGreen
                    )
                )
            }
            Text(
                text = "Inseridos: ${commit.insertedCount} • Reaproveitados: ${commit.reusedExistingCount} • Seeds atualizados: ${commit.updatedSeedCount}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                    color = TextPrimary
                )
            )
            Text(
                text = "UUIDs preservados: ${commit.preservedSyncUuidsCount} • Novos UUIDs v4: ${commit.assignedNewSyncUuidsCount} • Base FINANCIAL_CORE ativa: ${commit.totalActiveFinancialCoreInDb}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )
            Text(
                text = "Próximo passo: gere um pacote FULL (.ADX) para enviar todo o histórico assinado ao VexFin. O cursor confirmado permanece intacto.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = StatusGreen)
            )
        }
    }
}

@Composable
private fun DryRunMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = OxaniumFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
        }
    }
}
