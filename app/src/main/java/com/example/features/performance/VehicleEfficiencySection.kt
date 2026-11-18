package com.example.features.performance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.EfficiencyClassification
import com.example.domain.model.FuelEfficiencyEvaluation
import com.example.domain.model.VehicleEfficiencyIndexReport
import com.example.ui.animations.rememberAutovexAnimatedDouble
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.components.Autovex3DTile
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun VehicleEfficiencySection(
    efficiencyReport: VehicleEfficiencyIndexReport,
    onNavigateToDiagnostic: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "perf_efficiency_index_panel",
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        contentDescription = "Índice de Eficiência",
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "ÍNDICE DE EFICIÊNCIA",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary,
                                fontSize = 13.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Comportamento do consumo real isolado por combustível",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = NeonCyan,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (efficiencyReport.evaluationsByFuel.isEmpty()) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = SteelHighlight,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = SteelHighlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Dados insuficientes: conclua ao menos 3 ciclos fechados (Tanque Cheio → Tanque Cheio) de um mesmo combustível para avaliar a eficiência.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            ),
                            modifier = Modifier.testTag("perf_efficiency_empty_msg")
                        )
                    }
                }
            } else {
                efficiencyReport.evaluationsByFuel.forEach { eval ->
                    FuelEfficiencyEvaluationCard(
                        evaluation = eval,
                        onNavigateToDiagnostic = onNavigateToDiagnostic
                    )
                }
            }

            if (efficiencyReport.excludedMixedCyclesCount > 0) {
                Text(
                    text = "${efficiencyReport.excludedMixedCyclesCount} ciclo(s) com mistura de combustíveis foram isolados e excluídos do cálculo de eficiência.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 10.5.sp
                    )
                )
            }

            Text(
                text = efficiencyReport.methodologyNote,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 14.5.sp
                )
            )
        }
    }
}

@Composable
private fun FuelEfficiencyEvaluationCard(
    evaluation: FuelEfficiencyEvaluation,
    onNavigateToDiagnostic: () -> Unit
) {
    val (accentColor, trendIcon) = efficiencyVisuals(evaluation.classification)
    val fuelSpec = AutovexFuelPalette.forFuelName(evaluation.fuelName)
    val fuelSlug = ChartsUiSectionTagHelper.slug(evaluation.fuelName)

    Autovex3DTile(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_efficiency_card_$fuelSlug"),
        cutCornerSize = 10.dp,
        extrudeX = 4.dp,
        extrudeY = 5.dp,
        accentColor = accentColor,
        hasWarmBottomGlow = true,
        contentPadding = 12.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                        imageVector = trendIcon,
                        contentDescription = evaluation.classification.label,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(fuelSpec.accent)
                            )
                            Text(
                                text = evaluation.fuelName.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${evaluation.validCyclesCount}/${evaluation.minimumCyclesRequired}+ ciclos puros • ${evaluation.periodLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextMuted,
                                fontSize = 9.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = evaluation.classification.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = accentColor
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("perf_efficiency_class_$fuelSlug")
                    )
                }
            }

            if (evaluation.isSampleReliable && evaluation.scoreBreakdown != null) {
                val breakdown = evaluation.scoreBreakdown
                val animatedScore = rememberAutovexAnimatedDouble(breakdown.score.toDouble())
                    .roundToInt()
                    .coerceIn(0, 100)

                // Indicador 0-100 transparente com preenchimento cinematográfico
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ÍNDICE NUMÉRICO (0–100)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = TextSecondary,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$animatedScore/100",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = accentColor,
                                fontSize = 16.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("perf_efficiency_score_$fuelSlug")
                        )
                    }

                    AutovexCinematicHorizontalBar(
                        fraction = (breakdown.score / 100f).coerceIn(0.05f, 1f),
                        color = accentColor,
                        revealKey = "${evaluation.fuelName}:${breakdown.score}",
                        isHighlighted = true,
                        height = 8.dp
                    )

                    Text(
                        text = breakdown.formulaDescription,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    )
                }

                // Médias comparadas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EfficiencyMiniMetric(
                        label = "Média histórica",
                        value = evaluation.historicalAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    EfficiencyMiniMetric(
                        label = "Recente",
                        value = evaluation.recentAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    EfficiencyMiniMetric(
                        label = "Variação",
                        value = evaluation.evolutionDeltaPercent?.let { Formatters.formatSignedPercent(it) } ?: "--",
                        accent = accentColor,
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                accentColor = accentColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = evaluation.explanation,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    )

                    if (evaluation.recommendation.isNotBlank()) {
                        Text(
                            text = evaluation.recommendation,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = accentColor,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            }

            if (evaluation.classification == EfficiencyClassification.WORSENING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onNavigateToDiagnostic,
                        modifier = Modifier.testTag("btn_efficiency_go_diagnostic_$fuelSlug")
                    ) {
                        Text(
                            text = "VER NO DIAGNÓSTICO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = IndustrialOrange
                            )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Abrir Diagnóstico",
                            tint = IndustrialOrange,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EfficiencyMiniMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val valueFontSize = if (value.length >= 11) 9.5.sp else 11.sp
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 5.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 6.dp)
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextMuted,
                    fontSize = 9.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    fontSize = valueFontSize
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun efficiencyVisuals(classification: EfficiencyClassification): Pair<Color, ImageVector> =
    when (classification) {
        EfficiencyClassification.IMPROVING -> StatusGreen to Icons.AutoMirrored.Filled.TrendingUp
        EfficiencyClassification.STABLE -> NeonCyan to Icons.AutoMirrored.Filled.TrendingFlat
        EfficiencyClassification.WORSENING -> StatusRed to Icons.AutoMirrored.Filled.TrendingDown
        EfficiencyClassification.INSUFFICIENT_DATA -> SteelHighlight to Icons.Filled.Info
    }
