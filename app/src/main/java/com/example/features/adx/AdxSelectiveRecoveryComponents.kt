package com.example.features.adx

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.adx.AdxSelectiveRecoveryPhase
import com.example.adx.AdxSelectiveRecoveryPreview
import com.example.adx.AdxSelectiveRecoveryResult
import com.example.adx.AdxSelectiveRecoverySpec
import com.example.adx.SelectiveItemDisposition
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexInsetField
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

private val SelAmber = Color(0xFFFFB74D)
private val SelRed = Color(0xFFEF5350)
private val SelCyan = Color(0xFF29B6F6)

@Composable
internal fun AdxSelectiveRecoveryDialog(
    state: SelectiveRecoveryUiState,
    onPickAdxFile: () -> Unit,
    onReanalyze: () -> Unit,
    onConfirmRecovery: () -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val phaseAccent = when (state.phase) {
        AdxSelectiveRecoveryPhase.AWAITING_FILE -> TextSecondary
        AdxSelectiveRecoveryPhase.VALIDATING,
        AdxSelectiveRecoveryPhase.ANALYZING -> SelCyan
        AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION ->
            if (state.preview?.canExecute == true) StatusGreen else SelRed
        AdxSelectiveRecoveryPhase.COMMITTING -> fuelTheme.primary
        AdxSelectiveRecoveryPhase.COMPLETED -> StatusGreen
        AdxSelectiveRecoveryPhase.FAILED -> SelRed
    }

    val isCompleted = state.phase == AdxSelectiveRecoveryPhase.COMPLETED
    val canConfirm = state.phase == AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION &&
        state.preview?.canExecute == true &&
        !state.isWorking

    val confirmLabel = when {
        isCompleted -> "CONCLUIR"
        state.preview?.totalToInsertCount == 0 -> "JÁ RESTAURADO (VERIFICAR)"
        else -> "CONFIRMAR RESTAURAÇÃO PONTUAL"
    }

    AutovexDialog(
        onDismissRequest = { if (!state.isWorking) onDismiss() },
        title = "RECUPERAÇÃO PONTUAL ADX (${AdxSelectiveRecoverySpec.TARGET_DATE_LABEL})",
        icon = Icons.Filled.RestorePage,
        confirmText = confirmLabel,
        onConfirm = if (isCompleted) onDismiss else onConfirmRecovery,
        confirmEnabled = if (isCompleted) !state.isWorking else canConfirm,
        dismissText = if (isCompleted) null else "CANCELAR",
        onDismiss = if (isCompleted) null else {
            { if (!state.isWorking) onDismiss() }
        },
        dismissEnabled = !state.isWorking,
        dismissOnBackPress = !state.isWorking,
        dismissOnClickOutside = !state.isWorking,
        accentColor = phaseAccent,
        confirmAccentColor = if (isCompleted || canConfirm) StatusGreen else fuelTheme.primary,
        testTag = "selective_recovery_dialog",
        confirmButtonTestTag = if (isCompleted) "btn_selective_recovery_done" else "btn_selective_recovery_confirm",
        dismissButtonTestTag = "btn_selective_recovery_cancel"
    ) {
        AutovexInsetField(
            cutCornerSize = 6.dp,
            cornerRadius = 6.dp,
            accentColor = phaseAccent,
            hasAccentSeam = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.phase.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = phaseAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("selective_recovery_phase_label")
                )
                Spacer(modifier = Modifier.width(8.dp))
                AdxStatusChip(
                    label = "ETAPA ${state.phase.stepNumber}/7",
                    accent = phaseAccent
                )
            }
        }

        Text(
            text = "Restaura exclusivamente os 8 registros autorizados de ${AdxSelectiveRecoverySpec.TARGET_DATE_LABEL} (2 viagens, 2 pedágios e 4 receitas) a partir de um pacote ADX 1.0 FULL validado criptograficamente, preservando 100% do histórico existente.",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = TextSecondary
            )
        )

        if (state.isWorking) {
            LinearProgressIndicator(
                color = phaseAccent,
                trackColor = phaseAccent.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selective_recovery_progress")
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
                        text = "PACOTE .ADX SELECIONADO (SOMENTE LEITURA)",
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
                text = if (state.selectedUri == null) "SELECIONAR .ADX FULL" else "OUTRO .ADX",
                onClick = onPickAdxFile,
                enabled = !state.isWorking,
                icon = Icons.Filled.FileOpen,
                isPrimary = state.selectedUri == null,
                modifier = Modifier.weight(1f),
                testTag = "btn_selective_recovery_pick"
            )
            if (state.selectedUri != null) {
                AutovexButton(
                    text = "REANALISAR",
                    onClick = onReanalyze,
                    enabled = !state.isWorking,
                    icon = Icons.Filled.PlayArrow,
                    isPrimary = false,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_selective_recovery_reanalyze"
                )
            }
        }

        state.preview?.let { preview ->
            SelectiveRecoveryPreviewSection(preview = preview)
        }

        state.commitResult?.let { result ->
            SelectiveRecoveryResultSection(result = result)
        }

        if (state.errorDiagnostic != null) {
            Surface(
                color = SelRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SelRed.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selective_recovery_error_box")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = "Erro na recuperação pontual ADX",
                        tint = SelRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = state.errorDiagnostic,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = SelRed
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectiveRecoveryPreviewSection(preview: AdxSelectiveRecoveryPreview) {
    val fuelTheme = LocalFuelVisualTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AutovexInsetField(
            cutCornerSize = 0.dp,
            cornerRadius = 8.dp,
            accentColor = if (preview.canExecute) StatusGreen else SelRed,
            hasAccentSeam = true,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("selective_recovery_preview_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PRÉVIA DRY-RUN • ADX ${preview.packageMetadata.syncType} • ECDSA P-256 VÁLIDO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (preview.canExecute) StatusGreen else SelRed
                    )
                )
                Text(
                    text = "Veículo: ${preview.dependencyCheck.vehicleSummary} • Tarifa: ${preview.dependencyCheck.kmRateConfigSummary} • Lote: ${preview.dependencyCheck.veloeBatchSummary}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectiveMetricChip("VIAGENS NOVAS", preview.tripsToInsertCount.toString(), fuelTheme.primary, Modifier.weight(1f))
                    SelectiveMetricChip("PEDÁGIOS NOVOS", preview.tollsToInsertCount.toString(), SelCyan, Modifier.weight(1f))
                    SelectiveMetricChip("RECEITAS NOVAS", preview.revenuesToInsertCount.toString(), StatusGreen, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectiveMetricChip("IGNORADOS (JÁ EX.)", preview.ignoredExistingCount.toString(), TextSecondary, Modifier.weight(1f))
                    SelectiveMetricChip("CONFLITOS", preview.conflictCount.toString(), if (preview.conflictCount > 0) SelRed else StatusGreen, Modifier.weight(1f))
                    SelectiveMetricChip("FORA ALLOWLIST", preview.ignoredUnlistedRecordsCount.toString(), SelAmber, Modifier.weight(1f))
                }

                Text(
                    text = String.format(
                        Locale.US,
                        "Totais 04/12: %.0f km • Reemb. KM R$ %.2f • Pedágios R$ %.2f • Reemb. Ped. R$ %.2f",
                        preview.expectedTripDistanceKm,
                        preview.expectedKmReimbursementTotal,
                        preview.expectedTollTotal,
                        preview.expectedTollReimbursementTotal
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp,
                        color = TextPrimary
                    )
                )

                preview.itemDiagnostics.forEach { item ->
                    val tagColor = when (item.disposition) {
                        SelectiveItemDisposition.TO_INSERT -> StatusGreen
                        SelectiveItemDisposition.ALREADY_EXISTS_IDENTICAL -> TextSecondary
                        SelectiveItemDisposition.CONFLICT,
                        SelectiveItemDisposition.MISSING_DEPENDENCY -> SelRed
                    }
                    val tagLabel = when (item.disposition) {
                        SelectiveItemDisposition.TO_INSERT -> "INSERIR"
                        SelectiveItemDisposition.ALREADY_EXISTS_IDENTICAL -> "JÁ EXISTE"
                        SelectiveItemDisposition.CONFLICT -> "CONFLITO"
                        SelectiveItemDisposition.MISSING_DEPENDENCY -> "DEP. AUSENTE"
                    }
                    Text(
                        text = "[$tagLabel] ${item.title} (${item.summary})",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 10.sp,
                            color = tagColor
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (preview.blockingErrors.isNotEmpty()) {
            Surface(
                color = SelRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SelRed.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selective_recovery_blocking_errors")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Bloqueios na recuperação pontual",
                            tint = SelRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "BLOQUEIOS / DEPENDÊNCIAS (${preview.blockingErrors.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = SelRed
                            )
                        )
                    }
                    preview.blockingErrors.take(6).forEach { err ->
                        Text(
                            text = "• $err",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = SelRed)
                        )
                    }
                }
            }
        }

        if (preview.warnings.isNotEmpty()) {
            Surface(
                color = SelAmber.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SelAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Alertas da recuperação pontual",
                            tint = SelAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ESCOPO CONTROLADO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = SelAmber
                            )
                        )
                    }
                    preview.warnings.forEach { warn ->
                        Text(
                            text = "• $warn",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = SelAmber)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectiveRecoveryResultSection(result: AdxSelectiveRecoveryResult) {
    Surface(
        color = StatusGreen.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selective_recovery_success_card")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Restauração pontual concluída",
                    tint = StatusGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (result.idempotentNoOp) {
                        "BASE JÁ ÍNTEGRA (NENHUMA INSERÇÃO NECESSÁRIA)"
                    } else {
                        "RESTAURAÇÃO PONTUAL 04/12/2026 CONCLUÍDA"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = StatusGreen
                    )
                )
            }
            Text(
                text = "Inseridos: ${result.insertedTripsCount} viagens • ${result.insertedTollsCount} pedágios • ${result.insertedRevenuesCount} receitas | Ignorados (idênticos): ${result.ignoredExistingCount}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.5.sp,
                    color = TextPrimary
                )
            )
            Text(
                text = String.format(
                    Locale.US,
                    "Total recuperado/validado: %.0f km • KM R$ %.2f • Pedágios R$ %.2f • Receitas R$ %.2f",
                    result.recoveredTripDistanceKm,
                    result.recoveredKmReimbursementTotal,
                    result.recoveredTollTotal,
                    result.recoveredRevenuesTotal
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun SelectiveMetricChip(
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
                    fontSize = 8.5.sp,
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
