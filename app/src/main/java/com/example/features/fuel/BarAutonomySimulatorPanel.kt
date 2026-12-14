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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.constants.AppConstants
import com.example.core.util.Formatters
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.EnrichedBarSimulationItem
import com.example.domain.model.SaveMeasurementStatus
import com.example.domain.model.SimulationCalibrationStatus
import com.example.ui.charts.CalibrationEvolutionChartPanel
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.SanderoGaugeColors
import com.example.ui.components.SanderoNineBarFuelGauge
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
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
import kotlin.math.roundToInt

private val HistoryDateFormat = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))

/**
 * Seletor compacto de subabas dentro da aba SIMULADOR já existente:
 * - CUSTO / POSTO (simulador comparativo existente, preservado integralmente)
 * - AUTONOMIA POR BARRAS (novo simulador 9 barras do Renault Sandero)
 */
@Composable
internal fun FuelSimulatorSubTabSelector(
    activeSubTab: FuelSimulatorSubTab,
    accentColor: Color,
    onSelectSubTab: (FuelSimulatorSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fuel_simulator_subtab_selector"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FuelSimulatorSubTab.entries.forEach { subTab ->
            val isSelected = activeSubTab == subTab
            AutovexRaisedButton(
                onClick = { onSelectSubTab(subTab) },
                modifier = Modifier.weight(1f),
                isSelected = isSelected,
                accentColor = accentColor,
                cutCornerSize = 7.dp,
                extrudeX = 3.dp,
                extrudeY = 3.5.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                testTag = subTab.testTag
            ) {
                Text(
                    text = subTab.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        color = if (isSelected) TextPrimary else TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Formata litros sem casas decimais desnecessárias (ex.: 45,0 -> "45"; 22,5 -> "22,5").
 */
internal fun formatCleanLiters(value: Double): String {
    if (!value.isFinite()) return "0"
    val roundedInt = value.roundToInt().toDouble()
    return if (abs(value - roundedInt) < 0.05) {
        Formatters.formatNumber(roundedInt, 0)
    } else {
        Formatters.formatNumber(value, 1)
    }
}

/**
 * Subaba "AUTONOMIA POR BARRAS" integrada ao simulador já existente do AUTOVEX 2.0.
 *
 * Exibe:
 * 1. Seletor de combustível separado (nunca mistura Gasolina e Etanol) + capacidade real do tanque.
 * 2. Medidor horizontal de 9 barras verticais (Renault Sandero) em dois níveis de baixo-relevo.
 * 3. Leitura destacada de Autonomia Estimada, Nível X/9, Volume Estimado e Média Histórica real.
 * 4. Botão "SALVAR SIMULAÇÃO" (persistência local isolada, sem alterar Room/ADX/VexFin).
 * 5. Progresso & Confiança da Calibração + Gráfico "EVOLUÇÃO DA CALIBRAÇÃO".
 * 6. Histórico cronológico de simulações por combustível com revisão/associação e exclusão segura.
 */
@Composable
fun BarAutonomySimulatorPanel(
    barState: BarAutonomySimulatorUiState,
    onSelectBars: (Int) -> Unit,
    onSelectFuel: (String) -> Unit,
    onSelectChartFuel: (String) -> Unit,
    onSaveSimulation: () -> Unit,
    onDeleteSimulation: (String) -> Unit,
    onInspectSimulation: (String?) -> Unit,
    onManualAssociate: (simulationId: String, refuelId: Long, justification: String) -> Unit,
    onDissociate: (simulationId: String, justification: String) -> Unit,
    onStartGuidedFullTankRefuel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val calc = barState.calculation
    val fuelSpec = AutovexFuelPalette.forFuelName(calc.fuelName)
    val effectiveAccent = if (calc.isReserveAlert) SanderoGaugeColors.ReserveRedPrimary else fuelSpec.accent
    val effectiveHighlight = if (calc.isReserveAlert) SanderoGaugeColors.ReserveRedHighlight else fuelSpec.glow

    var pendingDeleteItem by remember { mutableStateOf<EnrichedBarSimulationItem?>(null) }

    val inspectedItem = remember(barState.inspectedSimulationId, barState.historyForSelectedFuel) {
        barState.inspectedSimulationId?.let { id ->
            barState.historyForSelectedFuel.firstOrNull { it.record.id == id }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bar_autonomy_simulator_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. PAINEL PRINCIPAL: MEDIDOR 9 BARRAS + ESTIMATIVA DE AUTONOMIA
        AutovexMetallicPanel(
            cutCornerSize = 12.dp,
            hasOrangeBottomGlow = true,
            testTag = "bar_autonomy_gauge_card"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Cabeçalho + capacidade real do tanque
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "Simulador de autonomia por barras",
                            tint = effectiveHighlight,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "AUTONOMIA POR BARRAS",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    letterSpacing = 0.5.sp,
                                    color = TextPrimary
                                )
                            )
                            Text(
                                text = "Medidor de 9 barras • Estimativa interativa",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = TextSecondary
                                )
                            )
                        }
                    }

                    // Badge da capacidade real do veículo
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(6.dp))
                            .background(Color(0xFF17202B))
                            .border(1.dp, fuelSpec.accent.copy(alpha = 0.55f), CutCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("badge_tank_capacity")
                    ) {
                        Column {
                            Text(
                                text = if (calc.isTankCapacityValid) {
                                    "TANQUE ${formatCleanLiters(calc.tankCapacityLiters)} L TOTAL"
                                } else {
                                    "TANQUE N/D"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.4.sp,
                                    color = if (calc.isTankCapacityValid) fuelSpec.glow else StatusAmber
                                )
                            )
                            if (calc.isTankCapacityValid &&
                                calc.tankCapacityLiters == AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY
                            ) {
                                Text(
                                    text = "45 L + 5 L RESERVA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontSize = 8.5.sp,
                                        color = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                // Seletor de combustível (separação estrita sem misturar Gasolina e Etanol)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(calc.availableFuels, key = { ChartsAdvancedAnalytics.fuelKey(it) }) { fuelName ->
                        val fKey = ChartsAdvancedAnalytics.fuelKey(fuelName)
                        val isSelected = fKey == calc.fuelKey
                        val chipAccent = AutovexFuelPalette.forFuelName(fuelName).accent
                        AutovexRaisedButton(
                            onClick = { onSelectFuel(fuelName) },
                            isSelected = isSelected,
                            accentColor = chipAccent,
                            cutCornerSize = 6.dp,
                            extrudeX = 2.5.dp,
                            extrudeY = 3.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            testTag = "bar_sim_fuel_$fKey"
                        ) {
                            Text(
                                text = fuelName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    letterSpacing = 0.4.sp,
                                    color = if (isSelected) TextPrimary else TextSecondary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Medidor horizontal de 9 barras verticais em dois níveis de baixo-relevo
                val calibratedBarLevels = remember(barState.calibrationSummary.levels) {
                    barState.calibrationSummary.levels
                        .filter {
                            it.barLevel in BarAutonomyCalibrationEngine.CALIBRATABLE_BARS_MIN..BarAutonomyCalibrationEngine.CALIBRATABLE_BARS_MAX &&
                                it.isCalibrated
                        }
                        .map { it.barLevel }
                        .toSet()
                }
                SanderoNineBarFuelGauge(
                    selectedBars = calc.selectedBars,
                    fuelAccentColor = fuelSpec.accent,
                    fuelHighlightColor = fuelSpec.glow,
                    onSelectBars = onSelectBars,
                    calibratedBarLevels = calibratedBarLevels
                )

                // Alerta visual de reserva (níveis 1/9 e 2/9)
                if (calc.isReserveAlert) {
                    AutovexInsetField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_bar_reserve_alert"),
                        cutCornerSize = 6.dp,
                        accentColor = SanderoGaugeColors.ReserveRedPrimary,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "Alerta visual de nível baixo estimado",
                                tint = SanderoGaugeColors.ReserveRedHighlight,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (calc.selectedBars == 1 &&
                                    calc.tankCapacityLiters == AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY
                                ) {
                                    "RESERVA ESTIMADA: cerca de 5 L. A indicação é calculada pelas barras e não substitui a boia ou a luz física do painel."
                                } else {
                                    "NÍVEL BAIXO ESTIMADO (${calc.selectedBars}/9): atenção ao abastecimento; a reserva nominal do Sandero é de 5 L."
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    color = SanderoGaugeColors.ReserveRedHighlight,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }

                // DESTAQUE PRINCIPAL: AUTONOMIA ESTIMADA
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 8.dp,
                    accentColor = effectiveAccent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "AUTONOMIA ESTIMADA • ${calc.fuelName.uppercase(Locale("pt", "BR"))}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.6.sp,
                                color = TextSecondary
                            )
                        )
                        val autonomyDisplay = when {
                            !calc.isTankCapacityValid -> "TANQUE NÃO CONFIGURADO"
                            calc.selectedBars == 0 -> "0 km"
                            calc.estimatedAutonomyKm != null -> "~${Formatters.formatNumber(calc.estimatedAutonomyKm, 0)} km"
                            else -> "MÉDIA INDISPONÍVEL"
                        }
                        val isNumericAutonomy = calc.estimatedAutonomyKm != null || calc.selectedBars == 0
                        Text(
                            text = autonomyDisplay,
                            style = if (isNumericAutonomy) {
                                AutovexNumericTypography.autonomyValue.copy(
                                    fontSize = 28.sp,
                                    color = when {
                                        calc.isReserveAlert -> SanderoGaugeColors.ReserveRedHighlight
                                        calc.estimatedAutonomyKm != null -> effectiveHighlight
                                        else -> TextSecondary
                                    }
                                )
                            } else {
                                MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = StatusAmber
                                )
                            },
                            modifier = Modifier.testTag("txt_bar_estimated_autonomy")
                        )
                        Text(
                            text = when {
                                calc.selectedBars == 0 -> "Tanque vazio na simulação (0/9 barras)"
                                calc.isFullTankReferenceLevel -> "Referência de tanque cheio (${formatCleanLiters(calc.tankCapacityLiters)} L)"
                                calc.isUsingCalibratedVolume -> "Calibrado (${calc.levelObservationsCount} obs. real) • Estimativa"
                                calc.isAverageAvailable -> "Estimativa proporcional inicial • Nível pendente"
                                else -> "Histórico de consumo insuficiente para calcular a autonomia."
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        )
                    }
                }

                // BLOCO DE LEITURAS NUMÉRICAS ABAIXO DO MEDIDOR (Nível | Volume | Média)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BarMetricTile(
                        label = "NÍVEL",
                        value = "${calc.selectedBars}/${calc.totalBars}",
                        subValue = when {
                            calc.selectedBars == 1 && calc.tankCapacityLiters == AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY -> "Reserva ~5 L"
                            calc.isReserveAlert -> "Nível baixo"
                            else -> "Barras"
                        },
                        valueColor = if (calc.isReserveAlert) SanderoGaugeColors.ReserveRedHighlight else TextPrimary,
                        accentColor = effectiveAccent,
                        valueTestTag = "txt_bar_selected_level",
                        modifier = Modifier.weight(1f)
                    )
                    BarMetricTile(
                        label = "VOLUME EST.",
                        value = "${formatCleanLiters(calc.activeEstimatedLiters)} L",
                        subValue = when {
                            calc.isFullTankReferenceLevel -> "Tanque cheio"
                            calc.isUsingCalibratedVolume -> "Calibrado"
                            else -> "Proporcional"
                        },
                        valueColor = effectiveHighlight,
                        accentColor = effectiveAccent,
                        valueTestTag = "txt_bar_estimated_volume",
                        modifier = Modifier.weight(1f)
                    )
                    BarMetricTile(
                        label = "MÉDIA REAL",
                        value = if (calc.isAverageAvailable && calc.historicalAvgKmPerLiter != null) {
                            "${Formatters.formatNumber(calc.historicalAvgKmPerLiter, 1)} km/L"
                        } else {
                            "INDISPONÍVEL"
                        },
                        subValue = if (calc.validCyclesCount > 0) {
                            "${calc.validCyclesCount} ciclo(s)"
                        } else {
                            "Sem ciclos"
                        },
                        valueColor = if (calc.isAverageAvailable) StatusGreen else StatusAmber,
                        accentColor = fuelSpec.accent,
                        valueTestTag = "txt_bar_avg_consumption",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Status da calibração e orientação do botão SALVAR MEDIÇÃO
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier
                            .size(14.dp)
                            .padding(top = 1.dp)
                    )
                    Text(
                        text = if (calc.saveMeasurementStatus == SaveMeasurementStatus.CALIBRATION_COMPLETE) {
                            "CALIBRAÇÃO COMPLETA — ${calc.saveMeasurementMessage}"
                        } else {
                            calc.saveMeasurementMessage.ifBlank {
                                "Estimativa matemática baseada nas 9 barras e na média real de ${calc.fuelName}."
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 9.5.sp,
                            color = TextMuted
                        ),
                        modifier = Modifier.testTag("txt_save_measurement_status")
                    )
                }

                // Botão principal: SALVAR MEDIÇÃO (habilitado apenas quando nível 1/9..8/9 estiver pendente)
                val saveButtonText = if (calc.canSaveMeasurement) {
                    "SALVAR MEDIÇÃO (${calc.selectedBars}/9)"
                } else {
                    "SALVAR MEDIÇÃO"
                }
                AutovexIndustrialButton(
                    text = saveButtonText,
                    onClick = onSaveSimulation,
                    enabled = calc.canSaveMeasurement,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    icon = Icons.Filled.Save,
                    accentColor = fuelSpec.accent,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_save_bar_simulation"
                )
            }
        }

        // 2. GUIA INTERATIVO PASSO A PASSO DE CALIBRAÇÃO (CONTAGEM EXPLÍCITA DE TANQUE CHEIO)
        BarCalibrationGuideCard(
            summary = barState.calibrationSummary,
            guidance = barState.guidance,
            isTankCapacityValid = calc.isTankCapacityValid,
            fuelAccent = fuelSpec.accent,
            fuelHighlight = fuelSpec.glow,
            onSelectBars = onSelectBars,
            onSaveSimulation = onSaveSimulation,
            onStartGuidedFullTankRefuel = onStartGuidedFullTankRefuel,
            onInspectSimulation = { simId -> onInspectSimulation(simId) }
        )

        // 3. GRÁFICO EVOLUÇÃO DA CALIBRAÇÃO
        CalibrationEvolutionChartPanel(
            summary = barState.chartCalibrationSummary,
            availableFuels = calc.availableFuels,
            selectedChartFuel = barState.selectedChartFuelName,
            onSelectChartFuel = onSelectChartFuel
        )

        // 4. HISTÓRICO DE SIMULAÇÕES (FILTRADO POR COMBUSTÍVEL, NUNCA MISTURA)
        AutovexMetallicPanel(
            cutCornerSize = 12.dp,
            hasOrangeBottomGlow = false,
            testTag = "panel_bar_simulation_history"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "Histórico de simulações",
                            tint = fuelSpec.glow,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "HISTÓRICO • ${calc.fuelName.uppercase(Locale("pt", "BR"))}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.5.sp,
                                    color = TextPrimary
                                )
                            )
                            Text(
                                text = "${barState.historyForSelectedFuel.size} registro(s) salvo(s) • Somente ${calc.fuelName}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = TextSecondary
                                )
                            )
                        }
                    }
                }

                if (barState.historyForSelectedFuel.isEmpty()) {
                    AutovexInsetField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_bar_simulation_history"),
                        cutCornerSize = 6.dp,
                        accentColor = fuelSpec.accent,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Text(
                            text = "Nenhuma medição salva para ${calc.fuelName}. Selecione um nível pendente (1/9 a 8/9) e toque em \"SALVAR MEDIÇÃO\" para calibrar com seus abastecimentos completos reais.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            )
                        )
                    }
                } else {
                    barState.historyForSelectedFuel.forEach { item ->
                        BarSimulationHistoryCard(
                            item = item,
                            accentColor = fuelSpec.accent,
                            highlightColor = fuelSpec.glow,
                            onInspect = { onInspectSimulation(item.record.id) },
                            onRequestDelete = { pendingDeleteItem = item }
                        )
                    }
                }
            }
        }
    }

    // Modal de inspeção, associação manual (com confirmação e justificativa) e revisão
    if (inspectedItem != null) {
        BarSimulationDetailAndReviewDialog(
            item = inspectedItem,
            candidates = barState.manualCandidatesForInspected,
            onManualAssociate = onManualAssociate,
            onDissociate = onDissociate,
            onDismiss = { onInspectSimulation(null) }
        )
    }

    // Modal de confirmação de exclusão (garantia explícita de não tocar em abastecimentos reais)
    pendingDeleteItem?.let { target ->
        BarSimulationDeleteConfirmationDialog(
            item = target,
            onConfirmDelete = {
                onDeleteSimulation(target.record.id)
                pendingDeleteItem = null
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }
}

@Composable
private fun BarMetricTile(
    label: String,
    value: String,
    subValue: String,
    valueColor: Color,
    accentColor: Color,
    valueTestTag: String,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 6.dp,
        accentColor = accentColor,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.4.sp,
                    color = TextMuted
                ),
                maxLines = 1
            )
            Text(
                text = value,
                style = AutovexNumericTypography.kpiValue.copy(
                    fontSize = 12.5.sp,
                    color = valueColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(valueTestTag)
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 9.sp,
                    color = TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BarSimulationHistoryCard(
    item: EnrichedBarSimulationItem,
    accentColor: Color,
    highlightColor: Color,
    onInspect: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val record = item.record
    val statusColor = when (item.effectiveStatus) {
        SimulationCalibrationStatus.AGUARDANDO -> StatusAmber
        SimulationCalibrationStatus.PARCIALMENTE_CALIBRADA -> highlightColor
        SimulationCalibrationStatus.CALIBRADA -> StatusGreen
    }

    AutovexInsetField(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("bar_sim_history_item_${record.id}"),
        cutCornerSize = 7.dp,
        accentColor = statusColor,
        hasAccentSeam = item.observedLiters != null,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                        imageVector = Icons.Filled.LocalGasStation,
                        contentDescription = null,
                        tint = if (BarAutonomyCalibrationEngine.isReserveAlertLevel(record.selectedBars)) {
                            SanderoGaugeColors.ReserveRedHighlight
                        } else {
                            accentColor
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${record.selectedBars}/9 • ${HistoryDateFormat.format(Date(record.timestampMs))}",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Status pill + ações compactas acessíveis
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(0.8.dp, statusColor.copy(alpha = 0.55f), CutCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = item.effectiveStatus.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.4.sp,
                                color = statusColor
                            ),
                            maxLines = 1
                        )
                    }

                    IconButton(
                        onClick = onInspect,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_inspect_bar_sim_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EditNote,
                            contentDescription = "Revisar ou associar simulação",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_delete_bar_sim_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Excluir simulação",
                            tint = StatusRed.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Linha de volumes: inicial vs observado/calibrado + diferença
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inicial: ${formatCleanLiters(record.initialEstimatedLiters)} L",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                )
                Text(
                    text = if (item.observedLiters != null) {
                        "Obs.: ${formatCleanLiters(item.observedLiters)} L"
                    } else {
                        "AGUARDANDO CALIBRAÇÃO"
                    },
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (item.observedLiters != null) StatusGreen else StatusAmber
                    )
                )
            }

            // Linha secundária: diferença, evolução e autonomia estimada
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val deltaAndEvo = buildString {
                    item.deltaFromInitialLiters?.let { d ->
                        val sign = if (d >= 0.0) "+" else "-"
                        append("Dif.: $sign${Formatters.formatNumber(abs(d), 1)} L")
                    }
                    item.evolutionFromPreviousLiters?.let { e ->
                        val sign = if (e >= 0.0) "+" else "-"
                        if (isNotEmpty()) append(" • ")
                        append("Evol.: $sign${Formatters.formatNumber(abs(e), 1)} L")
                    }
                }.ifBlank { "Toque para revisar/associar" }

                Text(
                    text = deltaAndEvo,
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = record.estimatedAutonomyKm?.let { "~${Formatters.formatNumber(it, 0)} km" }
                        ?: "Média N/D",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.5.sp,
                        color = highlightColor
                    )
                )
            }
        }
    }
}
