package com.example.ui.components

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.rememberAutovexAnimatedDouble
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.AutovexCinematicVerticalBarChart
import com.example.ui.charts.CinematicPoint
import com.example.ui.theme.AutovexColors

enum class TelemetryChartType {
    ORANGE_SPARKLINE,
    CYAN_SPARKLINE,
    ORANGE_BARS,
    NONE
}

/**
 * Card de Telemetria com instrumentação automotiva fiel aos dados reais:
 * - Painel chanfrado usinado com textura de metal escovado.
 * - Mini-gráficos cinematográficos gerados exclusivamente a partir de séries reais do Room.
 * - Contador numérico fluido opcional respeitando formatação brasileira (pt-BR).
 */
@Composable
fun AutovexTelemetryCard(
    title: String,
    value: String,
    unit: String? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconColor: Color = Color(0xFFFFB800),
    badgeWidget: (@Composable () -> Unit)? = null,
    chartType: TelemetryChartType = TelemetryChartType.ORANGE_SPARKLINE,
    chartValues: List<Double> = emptyList(),
    animatedTargetValue: Double? = null,
    animatedFormatter: ((Double) -> String)? = null,
    testTag: String = "telemetry_card"
) {
    val sanitizedValues = remember(chartValues) { chartValues.filter { it.isFinite() } }
    val resolvedValueText = if (animatedTargetValue != null && animatedTargetValue.isFinite() && animatedFormatter != null) {
        val animatedVal = rememberAutovexAnimatedDouble(targetValue = animatedTargetValue)
        animatedFormatter(animatedVal)
    } else {
        value
    }

    AutovexMetallicPanel(
        modifier = modifier.testTag(testTag),
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true
    ) {
        val titleFontSize = if (title.length >= 20) 10.5.sp else 11.sp
        val valueFontSize = when {
            resolvedValueText.length >= 14 -> 12.sp
            resolvedValueText.length >= 11 -> 13.5.sp
            resolvedValueText.length >= 9 -> 15.sp
            else -> 16.5.sp
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = titleFontSize,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFC6D3E2)
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (badgeWidget != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    badgeWidget()
                } else if (icon != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF332512), Color(0xFF1C150C), Color(0xFF100D08))
                                )
                            )
                            .border(
                                1.3.dp,
                                Brush.linearGradient(
                                    listOf(Color(0xFFFFD54F), Color(0xFFFF9900), Color(0xFF8A5500))
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = iconColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = iconColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = resolvedValueText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = valueFontSize,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFF2F6FA)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!unit.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = AutovexColors.OrangeSoft
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (chartType == TelemetryChartType.NONE) {
                Spacer(modifier = Modifier.height(4.dp))
            } else if (sanitizedValues.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .testTag("${testTag}_insufficient_data"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Dados insuficientes para gerar tendência",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            color = Color(0xFF7D8FA4)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                when (chartType) {
                    TelemetryChartType.ORANGE_SPARKLINE -> RealSparklineChart(
                        values = sanitizedValues,
                        lineColors = listOf(Color(0xFFFF9933), AutovexColors.OrangePrimary, AutovexColors.WarningAmber),
                        nodeColor = Color(0xFFFF8800),
                        glowColor = Color(0x40FF6600),
                        fillColors = listOf(Color(0x50FF6600), Color(0x10FF6600), Color.Transparent),
                        scaleColor = Color(0x35FF6600),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .testTag("${testTag}_real_chart")
                    )

                    TelemetryChartType.CYAN_SPARKLINE -> RealSparklineChart(
                        values = sanitizedValues,
                        lineColors = listOf(AutovexColors.CyanNeon, Color(0xFF66EFFF), Color(0xFF00B4D8)),
                        nodeColor = AutovexColors.CyanNeon,
                        glowColor = Color(0x3500E5FF),
                        fillColors = listOf(Color(0x4500E5FF), Color(0x0800E5FF), Color.Transparent),
                        scaleColor = Color(0x3500E5FF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .testTag("${testTag}_real_chart")
                    )

                    TelemetryChartType.ORANGE_BARS -> RealSteppedBarsChart(
                        values = sanitizedValues,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .testTag("${testTag}_real_chart")
                    )

                    TelemetryChartType.NONE -> Unit
                }
            }
        }
    }
}

@Composable
fun RealSparklineChart(
    values: List<Double>,
    lineColors: List<Color>,
    nodeColor: Color,
    glowColor: Color,
    fillColors: List<Color>,
    scaleColor: Color,
    modifier: Modifier = Modifier
) {
    if (values.size < 2) return
    val points = remember(values) {
        values.mapIndexed { idx, v -> CinematicPoint(label = "#${idx + 1}", value = v) }
    }
    AutovexCinematicLineChart(
        points = points,
        accentColor = nodeColor,
        valueFormatter = { it.toString() },
        height = 36.dp,
        showAxes = false,
        interactiveTooltip = false,
        modifier = modifier
    )
}

@Composable
fun RealSteppedBarsChart(
    values: List<Double>,
    modifier: Modifier = Modifier
) {
    if (values.size < 2) return
    val points = remember(values) {
        values.mapIndexed { idx, v -> CinematicPoint(label = "#${idx + 1}", value = v) }
    }
    AutovexCinematicVerticalBarChart(
        points = points,
        accentColor = AutovexColors.OrangePrimary,
        valueFormatter = { it.toString() },
        height = 36.dp,
        showAxes = false,
        modifier = modifier
    )
}
