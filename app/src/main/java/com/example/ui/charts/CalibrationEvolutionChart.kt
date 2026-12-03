package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarLevelCalibration
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.FuelCalibrationSummary
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Seção visual EVOLUÇÃO DA CALIBRAÇÃO:
 * - Moldura metálica em alto-relevo (Sport Dark Brushed Steel) + área de plotagem em baixo-relevo.
 * - Eixo horizontal: níveis de 1 a 9 barras.
 * - Eixo vertical: volume em litros (0 até capacidade do tanque).
 * - Série 1 (tracejada metálica): estimativa inicial proporcional.
 * - Série 2 (sólida com marcadores 3D): volume observado/calibrado APENAS para níveis com dados reais.
 *   Nunca fabrica, interpola ou desenha pontos calibrados para níveis sem observações reais.
 */
@Composable
fun CalibrationEvolutionChartPanel(
    summary: FuelCalibrationSummary,
    availableFuels: List<String>,
    selectedChartFuel: String,
    onSelectChartFuel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelSpec = AutovexFuelPalette.forFuelName(selectedChartFuel)
    val accentColor = fuelSpec.accent
    val highlightColor = fuelSpec.glow
    val initialLineColor = Color(0xFFB4C3D4)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }
    val gridDash = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f) }

    var inspectedLevel by remember(summary.fuelKey, summary.totalValidObservations) {
        mutableStateOf(
            summary.levels.lastOrNull { it.validObservationsCount > 0 }?.barLevel
        )
    }

    val calibratedLevels = remember(summary.levels) {
        summary.levels.filter { it.validObservationsCount > 0 && it.learnedLiters != null }
    }
    val maxLiters = summary.tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: 45.0

    AutovexMetallicPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("panel_calibration_evolution_chart"),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = calibratedLevels.isNotEmpty()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Cabeçalho da seção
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
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = "Evolução da calibração",
                        tint = highlightColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "EVOLUÇÃO DA CALIBRAÇÃO",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Inicial proporcional vs. observado real (${summary.calibratedLevelsCount}/9 níveis)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        )
                    }
                }
            }

            // Filtro por combustível (Gasolina / Etanol / outros sem misturar)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(availableFuels, key = { ChartsAdvancedAnalytics.fuelKey(it) }) { fuelName ->
                    val isSelected = ChartsAdvancedAnalytics.fuelKey(fuelName) == ChartsAdvancedAnalytics.fuelKey(selectedChartFuel)
                    val chipAccent = AutovexFuelPalette.forFuelName(fuelName).accent
                    AutovexRaisedButton(
                        onClick = { onSelectChartFuel(fuelName) },
                        isSelected = isSelected,
                        accentColor = chipAccent,
                        cutCornerSize = 6.dp,
                        extrudeX = 2.5.dp,
                        extrudeY = 3.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        testTag = "chart_cal_fuel_${ChartsAdvancedAnalytics.fuelKey(fuelName)}"
                    ) {
                        Text(
                            text = fuelName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                color = if (isSelected) TextPrimary else TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Legenda clara
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Canvas(modifier = Modifier.size(width = 18.dp, height = 6.dp)) {
                        drawLine(
                            color = initialLineColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
                        )
                    }
                    Text(
                        text = "Inicial (L)",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Canvas(modifier = Modifier.size(width = 18.dp, height = 8.dp)) {
                        drawLine(
                            color = accentColor,
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = highlightColor,
                            radius = 3.dp.toPx(),
                            center = Offset(size.width / 2f, size.height / 2f)
                        )
                    }
                    Text(
                        text = "Calibrado real (${calibratedLevels.size} pts)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = if (calibratedLevels.isNotEmpty()) TextPrimary else TextMuted,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("txt_chart_calibrated_points_count")
                    )
                }
            }

            // Área de plotagem 3D em baixo-relevo (Sport Dark Brushed Steel)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rótulos do eixo Y (Litros)
                Column(
                    modifier = Modifier
                        .width(34.dp)
                        .height(164.dp)
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "${maxLiters.roundToInt()}L",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp,
                            color = TextSecondary
                        )
                    )
                    Text(
                        text = "${(maxLiters / 2.0).roundToInt()}L",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    )
                    Text(
                        text = "0L",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(164.dp)
                        .semantics {
                            stateDescription = "CALIBRATED_POINTS:${calibratedLevels.size}"
                        }
                        .pointerInput(summary.levels) {
                            detectTapGestures { tapOffset ->
                                val plotLeft = 14.dp.toPx()
                                val plotRight = size.width - 14.dp.toPx()
                                val plotW = (plotRight - plotLeft).coerceAtLeast(1f)
                                val frac = ((tapOffset.x - plotLeft) / plotW).coerceIn(0f, 1f)
                                val lvl = (1 + (frac * (BarAutonomyCalibrationEngine.TOTAL_BARS - 1)).roundToInt())
                                    .coerceIn(1, BarAutonomyCalibrationEngine.TOTAL_BARS)
                                inspectedLevel = lvl
                            }
                        }
                        .testTag("canvas_calibration_evolution")
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 20f || h <= 20f) return@Canvas

                    val padL = 14.dp.toPx()
                    val padR = 14.dp.toPx()
                    val padT = 14.dp.toPx()
                    val padB = 16.dp.toPx()
                    val plotW = (w - padL - padR).coerceAtLeast(10f)
                    val plotH = (h - padT - padB).coerceAtLeast(10f)

                    // Leito técnico automotivo em baixo-relevo (mesma infraestrutura dos gráficos do AUTOVEX)
                    drawSportInstrumentPlotBed(
                        plotLeft = padL,
                        plotTop = padT,
                        plotRight = w - padR,
                        plotBottom = h - padB,
                        accentColor = accentColor,
                        dashEffect = gridDash,
                        showAxesLines = true,
                        showGrid = true,
                        cutPx = 8.dp.toPx()
                    )

                    fun xForLevel(level: Int): Float {
                        val frac = (level - 1).toFloat() / (BarAutonomyCalibrationEngine.TOTAL_BARS - 1).toFloat()
                        return padL + plotW * frac
                    }

                    fun yForLiters(liters: Double): Float {
                        val frac = (liters / maxLiters).coerceIn(0.0, 1.0).toFloat()
                        return (h - padB) - plotH * frac
                    }

                    // 1. Linha de referência tracejada: estimativa inicial proporcional (níveis 1..9)
                    val initialPath = Path()
                    summary.levels.forEachIndexed { idx, lvl ->
                        val pt = Offset(xForLevel(lvl.barLevel), yForLiters(lvl.initialEstimatedLiters))
                        if (idx == 0) initialPath.moveTo(pt.x, pt.y) else initialPath.lineTo(pt.x, pt.y)
                    }
                    drawPath(
                        path = initialPath,
                        color = initialLineColor.copy(alpha = 0.72f),
                        style = Stroke(width = 1.6.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
                    )

                    // Marcadores sutis da linha inicial + anel vazio na base para níveis ainda sem calibração
                    summary.levels.forEach { lvl ->
                        val x = xForLevel(lvl.barLevel)
                        val yInit = yForLiters(lvl.initialEstimatedLiters)
                        drawCircle(
                            color = initialLineColor.copy(alpha = 0.55f),
                            radius = 2.dp.toPx(),
                            center = Offset(x, yInit)
                        )
                        if (lvl.validObservationsCount == 0 || lvl.learnedLiters == null) {
                            // Marcação explícita de nível ainda não calibrado (não inventa ponto!)
                            drawCircle(
                                color = Color(0x668899AA),
                                radius = 2.4.dp.toPx(),
                                center = Offset(x, h - padB),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    // 2. Linha calibrada real: conecta SOMENTE níveis consecutivos com observações reais
                    // (nunca interpola através de níveis sem dados reais!)
                    val learnedByLevel = summary.levels
                        .filter { it.validObservationsCount > 0 && it.learnedLiters != null }
                        .associateBy { it.barLevel }

                    var runStart: Int? = null
                    val runPath = Path()
                    val runFillPath = Path()

                    fun flushRun(startLevel: Int, endLevel: Int) {
                        if (endLevel > startLevel) {
                            // Degradê sutil abaixo do trecho calibrado real
                            val endX = xForLevel(endLevel)
                            val startX = xForLevel(startLevel)
                            runFillPath.lineTo(endX, h - padB)
                            runFillPath.lineTo(startX, h - padB)
                            runFillPath.close()
                            drawPath(
                                path = runFillPath,
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to accentColor.copy(alpha = 0.24f),
                                        1.0f to Color.Transparent
                                    ),
                                    startY = padT,
                                    endY = h - padB
                                )
                            )
                            drawVolumetricCrystalConduit(
                                revealPath = runPath,
                                accentColor = accentColor,
                                tubeWidthPx = 2.6.dp.toPx()
                            )
                        }
                        runPath.reset()
                        runFillPath.reset()
                    }

                    var lastRunEnd = 0
                    for (lvl in 1..BarAutonomyCalibrationEngine.TOTAL_BARS) {
                        val item = learnedByLevel[lvl]
                        if (item?.learnedLiters != null) {
                            val pt = Offset(xForLevel(lvl), yForLiters(item.learnedLiters))
                            if (runStart == null) {
                                runStart = lvl
                                runPath.moveTo(pt.x, pt.y)
                                runFillPath.moveTo(pt.x, pt.y)
                            } else {
                                runPath.lineTo(pt.x, pt.y)
                                runFillPath.lineTo(pt.x, pt.y)
                            }
                            lastRunEnd = lvl
                        } else if (runStart != null) {
                            flushRun(runStart, lastRunEnd)
                            runStart = null
                        }
                    }
                    if (runStart != null) {
                        flushRun(runStart, lastRunEnd)
                    }

                    // 3. Marcadores 3D metálicos EXCLUSIVAMENTE nos níveis com observações reais válidas
                    learnedByLevel.values.forEach { item ->
                        val learned = item.learnedLiters ?: return@forEach
                        val center = Offset(xForLevel(item.barLevel), yForLiters(learned))
                        val isInspected = inspectedLevel == item.barLevel
                        // Guia vertical entre inicial e calibrado para evidenciar a diferença real
                        val initY = yForLiters(item.initialEstimatedLiters)
                        drawLine(
                            color = highlightColor.copy(alpha = 0.42f),
                            start = Offset(center.x, initY),
                            end = center,
                            strokeWidth = 1.dp.toPx()
                        )
                        drawCrystalMeasurementNode(
                            center = center,
                            accentColor = accentColor,
                            radius = if (isInspected) 5.2.dp.toPx() else 4.dp.toPx(),
                            isHighlighted = isInspected
                        )
                    }
                }
            }

            // Eixo X (1..9 barras) + contagem de observações por nível (clicável para inspecionar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 38.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                summary.levels.forEach { lvl ->
                    val hasObs = lvl.validObservationsCount > 0
                    val isSelected = inspectedLevel == lvl.barLevel
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { inspectedLevel = lvl.barLevel }
                            .padding(vertical = 2.dp)
                            .testTag("chart_level_badge_${lvl.barLevel}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${lvl.barLevel}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OxaniumFontFamily,
                                fontWeight = if (isSelected || hasObs) FontWeight.ExtraBold else FontWeight.Medium,
                                fontSize = 10.sp,
                                color = when {
                                    isSelected -> highlightColor
                                    hasObs -> TextPrimary
                                    else -> TextMuted
                                }
                            )
                        )
                        Text(
                            text = if (hasObs) "n=${lvl.validObservationsCount}" else "—",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = if (hasObs) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp,
                                color = if (hasObs) accentColor else TextMuted
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Detalhe comparativo do nível selecionado ou mensagem educativa quando ainda não há pontos reais
            val inspectedData = inspectedLevel?.let { lvl ->
                summary.levels.firstOrNull { it.barLevel == lvl }
            }
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chart_calibration_inspector"),
                cutCornerSize = 6.dp,
                accentColor = accentColor,
                hasAccentSeam = calibratedLevels.isNotEmpty(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (calibratedLevels.isEmpty() && inspectedData == null) {
                    Text(
                        text = "Nenhum nível calibrado para ${summary.fuelName}. Nenhum ponto calibrado é desenhado sem evidência real de abastecimento completo.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 10.5.sp
                        )
                    )
                } else if (inspectedData != null) {
                    CalibrationLevelInspectorRow(
                        level = inspectedData,
                        accentColor = highlightColor
                    )
                }
            }
        }
    }
}

@Composable
private fun CalibrationLevelInspectorRow(
    level: BarLevelCalibration,
    accentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "NÍVEL ${level.barLevel}/9 BARRAS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TextPrimary
                )
            )
            Text(
                text = if (level.validObservationsCount > 0) {
                    "${level.validObservationsCount} observação(ões) real(is)"
                } else {
                    "Não calibrado"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = if (level.validObservationsCount > 0) accentColor else TextMuted
                )
            )
        }

        if (level.learnedLiters != null && level.validObservationsCount > 0) {
            val delta = level.deltaFromInitialLiters ?: 0.0
            val sign = if (delta >= 0.0) "+" else "-"
            Text(
                text = "Inicial: ${Formatters.formatNumber(level.initialEstimatedLiters, 1)} L • Calibrado: ${Formatters.formatNumber(level.learnedLiters, 1)} L • Dif.: $sign${Formatters.formatNumber(abs(delta), 1)} L",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )
        } else {
            Text(
                text = "Estimativa inicial: ${Formatters.formatNumber(level.initialEstimatedLiters, 1)} L • Aguardando abastecimento real completo para calibrar este nível.",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )
        }
    }
}
