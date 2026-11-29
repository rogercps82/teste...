package com.example.features.fuel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarCalibrationGuidance
import com.example.domain.model.CalibrationConfidenceStatus
import com.example.domain.model.CalibrationWizardStep
import com.example.domain.model.FuelCalibrationSummary
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.IndustrialButtonType
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Guia Interativo Passo a Passo de Calibração (Sport Dark Brushed Steel):
 * - Exibe explicitamente quantos abastecimentos "Tanque Cheio" ainda faltam para calibrar totalmente.
 * - Acompanha em tempo real o progresso de observações (X/6) e níveis distintos (Y/3).
 * - Permite navegar interativamente entre os 3 passos e acionar diretamente:
 *   (1) Salvar leitura das barras, (2) Ir para ABASTECER com Tanque Cheio pré-selecionado,
 *   (3) Tocar em qualquer barra (1..9) na matriz para preparar a próxima leitura.
 */
@Composable
internal fun BarCalibrationGuideCard(
    summary: FuelCalibrationSummary,
    guidance: BarCalibrationGuidance,
    isTankCapacityValid: Boolean,
    fuelAccent: Color,
    fuelHighlight: Color,
    onSelectBars: (Int) -> Unit,
    onSaveSimulation: () -> Unit,
    onStartGuidedFullTankRefuel: () -> Unit,
    onInspectSimulation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val recommendedTab = when (guidance.activeStep) {
        CalibrationWizardStep.STEP_1_SELECT_AND_SAVE -> 1
        CalibrationWizardStep.STEP_2_REFUEL_FULL_TANK -> 2
        CalibrationWizardStep.STEP_3_CONSOLIDATE_LEVELS,
        CalibrationWizardStep.STEP_4_FULLY_CALIBRATED -> 3
    }
    var viewedStep by remember(summary.fuelKey) { mutableIntStateOf(recommendedTab) }
    LaunchedEffect(recommendedTab, summary.fuelKey) {
        viewedStep = recommendedTab
    }

    val badgeColor = when (summary.confidenceStatus) {
        CalibrationConfidenceStatus.INICIAL -> TextSecondary
        CalibrationConfidenceStatus.EM_APRENDIZADO -> StatusAmber
        CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA -> StatusGreen
    }

    AutovexMetallicPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("panel_calibration_confidence"),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = !guidance.isFullyCalibrated
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 1. Cabeçalho + selo de confiança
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
                    Icon(
                        imageVector = if (guidance.isFullyCalibrated) Icons.Filled.CheckCircle else Icons.Filled.Tune,
                        contentDescription = "Guia de calibração passo a passo",
                        tint = if (guidance.isFullyCalibrated) StatusGreen else fuelHighlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "GUIA DE CALIBRAÇÃO • ${summary.fuelName.uppercase(Locale("pt", "BR"))}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Passo a passo para calibrar as 9 barras",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                color = TextSecondary
                            )
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(1.dp, badgeColor.copy(alpha = 0.65f), CutCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("badge_calibration_confidence")
                ) {
                    Text(
                        text = summary.confidenceStatus.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 9.sp,
                            color = badgeColor
                        )
                    )
                }
            }

            // 2. Painel de contagem explícita de quantos "Tanque Cheio" ainda faltam
            val remaining = guidance.minimumRemainingFullTankEntries
            val remainingHeadline = when {
                guidance.isFullyCalibrated ->
                    "SISTEMA CALIBRADO • 0 \"Tanque Cheio\" pendentes"
                remaining == 1 ->
                    "Falta 1 registro de \"Tanque Cheio\" para calibrar"
                else ->
                    "Faltam $remaining registros de \"Tanque Cheio\" para calibrar"
            }

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 7.dp,
                accentColor = if (guidance.isFullyCalibrated) StatusGreen else fuelAccent,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = remainingHeadline,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = if (guidance.isFullyCalibrated) StatusGreen else fuelHighlight
                        ),
                        modifier = Modifier.testTag("txt_calibration_remaining_full_tanks")
                    )

                    // Barra segmentada de 6 slots (meta mínima de 6 Tanques Cheios válidos)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calibration_progress_segments"),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val filledSlots = guidance.completedFullTankObservations
                            .coerceAtMost(guidance.requiredTotalObservations)
                        for (slot in 1..guidance.requiredTotalObservations) {
                            val isDone = slot <= filledSlots
                            val slotColor = when {
                                isDone && guidance.isFullyCalibrated -> StatusGreen
                                isDone -> fuelAccent
                                else -> Color(0xFF1D2631)
                            }
                            val slotBorder = when {
                                isDone && guidance.isFullyCalibrated -> StatusGreen.copy(alpha = 0.85f)
                                isDone -> fuelHighlight.copy(alpha = 0.75f)
                                else -> Color(0xFF334152)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(slotColor)
                                    .border(0.75.dp, slotBorder, CutCornerShape(2.dp))
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tanque Cheio reais: ${guidance.completedFullTankObservations}/${guidance.requiredTotalObservations}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = TextPrimary
                            ),
                            modifier = Modifier.testTag("txt_calibration_obs_count")
                        )
                        Text(
                            text = "Níveis distintos: ${guidance.calibratedLevelsCount}/${guidance.requiredDistinctLevels} mín.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = if (guidance.remainingDistinctLevelsForConsolidation == 0) StatusGreen else fuelHighlight
                            ),
                            modifier = Modifier.testTag("txt_calibration_levels_count")
                        )
                    }
                }
            }

            // 3. Seletor interativo dos 3 passos da calibração
            val step1Done = guidance.pendingSimulationsCount > 0 || guidance.completedFullTankObservations > 0
            val step2Done = guidance.completedFullTankObservations > 0 && guidance.pendingSimulationsCount == 0
            val step3Done = guidance.isFullyCalibrated

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CalibrationStepTabButton(
                    stepNumber = 1,
                    title = "1. Barras",
                    isSelected = viewedStep == 1,
                    isCompleted = step1Done,
                    accentColor = fuelAccent,
                    onClick = { viewedStep = 1 },
                    testTag = "btn_guide_step_1",
                    modifier = Modifier.weight(1f)
                )
                CalibrationStepTabButton(
                    stepNumber = 2,
                    title = "2. Tanque Cheio",
                    isSelected = viewedStep == 2,
                    isCompleted = step2Done,
                    accentColor = fuelAccent,
                    onClick = { viewedStep = 2 },
                    testTag = "btn_guide_step_2",
                    modifier = Modifier.weight(1f)
                )
                CalibrationStepTabButton(
                    stepNumber = 3,
                    title = "3. Consolidar",
                    isSelected = viewedStep == 3,
                    isCompleted = step3Done,
                    accentColor = fuelAccent,
                    onClick = { viewedStep = 3 },
                    testTag = "btn_guide_step_3",
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. Conteúdo interativo do passo selecionado
            when (viewedStep) {
                1 -> Step1SelectAndSaveContent(
                    guidance = guidance,
                    isTankCapacityValid = isTankCapacityValid,
                    fuelAccent = fuelAccent,
                    fuelHighlight = fuelHighlight,
                    onSelectBars = onSelectBars,
                    onSaveSimulation = onSaveSimulation,
                    onAdvanceToStep2 = { viewedStep = 2 }
                )

                2 -> Step2FullTankRefuelContent(
                    guidance = guidance,
                    fuelAccent = fuelAccent,
                    fuelHighlight = fuelHighlight,
                    onStartGuidedFullTankRefuel = onStartGuidedFullTankRefuel,
                    onInspectLatestPending = {
                        guidance.latestPendingSimulationId?.let(onInspectSimulation)
                    }
                )

                else -> Step3ConsolidateMatrixContent(
                    summary = summary,
                    guidance = guidance,
                    fuelAccent = fuelAccent,
                    fuelHighlight = fuelHighlight,
                    onSelectBars = { level ->
                        onSelectBars(level)
                        viewedStep = 1
                    }
                )
            }
        }
    }
}

@Composable
private fun CalibrationStepTabButton(
    stepNumber: Int,
    title: String,
    isSelected: Boolean,
    isCompleted: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier,
        isSelected = isSelected,
        accentColor = if (isCompleted) StatusGreen else accentColor,
        cutCornerSize = 6.dp,
        extrudeX = 2.dp,
        extrudeY = 2.5.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp),
        testTag = testTag
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Passo $stepNumber concluído",
                    tint = StatusGreen,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                    fontSize = 9.5.sp,
                    color = when {
                        isSelected -> TextPrimary
                        isCompleted -> StatusGreen
                        else -> TextSecondary
                    }
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Step1SelectAndSaveContent(
    guidance: BarCalibrationGuidance,
    isTankCapacityValid: Boolean,
    fuelAccent: Color,
    fuelHighlight: Color,
    onSelectBars: (Int) -> Unit,
    onSaveSimulation: () -> Unit,
    onAdvanceToStep2: () -> Unit
) {
    AutovexInsetField(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calibration_step_1_content"),
        cutCornerSize = 6.dp,
        accentColor = fuelAccent,
        hasAccentSeam = false,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "PASSO 1 DE 3 — SALVE A LEITURA ANTES DE ABASTECER",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    color = fuelHighlight
                )
            )
            Text(
                text = if (guidance.selectedBarLevel == 0) {
                    "O nível 0/9 não calibra. Toque em uma barra entre 1/9 e 9/9 (sugestão: ${guidance.suggestedNextBarLevel}/9) e salve a leitura antes de encher o tanque."
                } else {
                    "Com o painel marcando ${guidance.selectedBarLevel}/9 de ${guidance.fuelName}, salve 1 leitura aqui antes de abastecer. Evite salvar várias leituras seguidas para o mesmo abastecimento."
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            )

            if (guidance.selectedBarLevel == 0) {
                AutovexIndustrialButton(
                    text = "SELECIONAR ${guidance.suggestedNextBarLevel}/9 BARRAS",
                    onClick = { onSelectBars(guidance.suggestedNextBarLevel) },
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    accentColor = fuelAccent,
                    height = 44.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_guide_select_suggested_bar"
                )
            } else {
                AutovexIndustrialButton(
                    text = "SALVAR LEITURA ${guidance.selectedBarLevel}/9 AGORA",
                    onClick = {
                        onSaveSimulation()
                        onAdvanceToStep2()
                    },
                    enabled = isTankCapacityValid,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    icon = Icons.Filled.Save,
                    accentColor = fuelAccent,
                    height = 44.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_guide_save_reading"
                )
            }
        }
    }
}

@Composable
private fun Step2FullTankRefuelContent(
    guidance: BarCalibrationGuidance,
    fuelAccent: Color,
    fuelHighlight: Color,
    onStartGuidedFullTankRefuel: () -> Unit,
    onInspectLatestPending: () -> Unit
) {
    AutovexInsetField(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calibration_step_2_content"),
        cutCornerSize = 6.dp,
        accentColor = if (guidance.hasAmbiguousPendingSimulations) StatusAmber else fuelAccent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "PASSO 2 DE 3 — REGISTRE O \"TANQUE CHEIO\" REAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    color = fuelHighlight
                )
            )

            when {
                guidance.hasAmbiguousPendingSimulations -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Atenção: simulações concorrentes",
                            tint = StatusAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Há ${guidance.pendingSimulationsCount} simulações pendentes para ${guidance.fuelName}. Por segurança contra ambiguidade, a associação automática pausa quando várias leituras disputam o mesmo tanque cheio. Revise ou associe manualmente no histórico.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = StatusAmber
                            )
                        )
                    }
                    AutovexRaisedButton(
                        onClick = onInspectLatestPending,
                        accentColor = StatusAmber,
                        cutCornerSize = 6.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        testTag = "btn_guide_review_pending"
                    ) {
                        Text(
                            text = "REVISAR / ASSOCIAR MANUALMENTE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }
                }

                guidance.pendingSimulationsCount == 1 -> {
                    Text(
                        text = "Leitura pronta! Agora registre 1 abastecimento real marcado como \"Tanque cheio\" com ${guidance.fuelName} em até 6 horas (sem abastecimento parcial no meio). A calibração acontece automaticamente ao salvar.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            color = StatusGreen
                        )
                    )
                }

                else -> {
                    Text(
                        text = "Depois de salvar uma leitura no Passo 1, vá em ABASTECER e registre um abastecimento real de \"Tanque cheio\" com ${guidance.fuelName} em até 6h para que o app calcule automaticamente o volume real restante.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            color = TextSecondary
                        )
                    )
                }
            }

            AutovexIndustrialButton(
                text = "IR PARA ABASTECER (TANQUE CHEIO)",
                onClick = onStartGuidedFullTankRefuel,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                icon = Icons.Filled.LocalGasStation,
                accentColor = fuelAccent,
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_guide_go_to_refuel"
            )
        }
    }
}

@Composable
private fun Step3ConsolidateMatrixContent(
    summary: FuelCalibrationSummary,
    guidance: BarCalibrationGuidance,
    fuelAccent: Color,
    fuelHighlight: Color,
    onSelectBars: (Int) -> Unit
) {
    AutovexInsetField(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calibration_step_3_content"),
        cutCornerSize = 6.dp,
        accentColor = if (guidance.isFullyCalibrated) StatusGreen else fuelAccent,
        hasAccentSeam = guidance.isFullyCalibrated,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (guidance.isFullyCalibrated) {
                    "PASSO 3 DE 3 — CALIBRAÇÃO CONSOLIDADA"
                } else {
                    "PASSO 3 DE 3 — COBERTURA DOS 9 NÍVEIS DE BARRAS"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    color = if (guidance.isFullyCalibrated) StatusGreen else fuelHighlight
                )
            )

            val guidanceBody = if (guidance.isFullyCalibrated) {
                "Meta atingida (${guidance.completedFullTankObservations} Tanques Cheios em ${guidance.calibratedLevelsCount} níveis). Cada novo tanque cheio continua refinando automaticamente a precisão do seu medidor."
            } else {
                val levelsHint = if (guidance.remainingDistinctLevelsForConsolidation > 0) {
                    " Inclua pelo menos mais ${guidance.remainingDistinctLevelsForConsolidation} nível(is) diferente(s) — sugestão: ${guidance.suggestedNextBarLevel}/9."
                } else {
                    " Você já cobriu ${guidance.calibratedLevelsCount} níveis; faltam apenas ${guidance.minimumRemainingFullTankEntries} Tanque(s) Cheio(s) para consolidar."
                }
                "Toque em qualquer barra abaixo para preparar a próxima leitura.$levelsHint"
            }

            Text(
                text = guidanceBody,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )

            // Matriz interativa 1..9 mostrando observações por barra (toque prepara leitura)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (level in 1..BarAutonomyCalibrationEngine.TOTAL_BARS) {
                    val cal = summary.levels.firstOrNull { it.barLevel == level }
                    val count = cal?.validObservationsCount ?: 0
                    val isConsolidated = cal?.isConsolidated == true
                    val isSuggested = !guidance.isFullyCalibrated && level == guidance.suggestedNextBarLevel
                    val chipBorder = when {
                        isConsolidated -> StatusGreen
                        count > 0 -> fuelAccent
                        isSuggested -> fuelHighlight
                        else -> Color(0xFF2D3947)
                    }
                    val chipBg = when {
                        isConsolidated -> StatusGreen.copy(alpha = 0.16f)
                        count > 0 -> fuelAccent.copy(alpha = 0.16f)
                        isSuggested -> fuelHighlight.copy(alpha = 0.10f)
                        else -> Color(0xFF10161E)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CutCornerShape(4.dp))
                            .background(chipBg)
                            .border(1.dp, chipBorder, CutCornerShape(4.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = { onSelectBars(level) }
                            )
                            .semantics {
                                contentDescription = "Barra $level de 9: $count observações reais"
                            }
                            .padding(vertical = 7.dp)
                            .testTag("guide_level_chip_$level"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "$level",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                color = if (count > 0 || isSuggested) TextPrimary else TextMuted
                            )
                        )
                        Text(
                            text = if (count > 0) "${count}x" else if (isSuggested) "★" else "·",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                color = when {
                                    isConsolidated -> StatusGreen
                                    count > 0 -> fuelHighlight
                                    isSuggested -> StatusAmber
                                    else -> TextMuted
                                }
                            )
                        )
                    }
                }
            }

            if (!guidance.isFullyCalibrated) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = fuelHighlight,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = " Próximo nível recomendado: ${guidance.suggestedNextBarLevel}/9 (★)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = fuelHighlight
                        )
                    )
                }
            }
        }
    }
}
