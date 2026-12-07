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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.autovexMetallicEntrance
import com.example.ui.animations.rememberAutovexAnimatedDouble
import com.example.ui.charts.CrystalBarChart
import com.example.ui.charts.CrystalTrendGraph
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily

enum class TelemetryChartType {
    ORANGE_SPARKLINE,
    CYAN_SPARKLINE,
    ORANGE_BARS,
    NONE
}

/**
 * Card de Telemetria com instrumentação automotiva fiel aos dados reais:
 * - Painel de vidro cristalino 3D com iluminação dinâmica por combustível/categoria.
 * - Mini-gráficos volumétricos 3D em tubos de cristal com líquido luminoso e cápsulas verticais.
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
    accentColor: Color? = null,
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
    val activeThemePrimary = LocalFuelVisualTheme.current.primary
    val resolvedAccent = accentColor ?: activeThemePrimary

    AutovexMetallicPanel(
        modifier = modifier.testTag(testTag).autovexMetallicEntrance(),
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        accentColor = resolvedAccent
    ) {
        val titleFontSize = if (title.length >= 20) 12.5.sp else 13.sp
        val valueFontSize = when {
            resolvedValueText.length >= 14 -> 13.5.sp
            resolvedValueText.length >= 11 -> 14.5.sp
            resolvedValueText.length >= 9 -> 16.sp
            else -> 17.5.sp
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.uppercase(java.util.Locale("pt", "BR")),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = titleFontSize,
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.55.sp,
                        color = AutovexColors.TextPrimary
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
                            .clip(CutCornerShape(6.dp))
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    cutPx = 6.dp.toPx(),
                                    accentColor = resolvedAccent,
                                    isFocused = false,
                                    accentIntensity = 0.65f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 8.dp,
                cornerRadius = 11.dp,
                accentColor = resolvedAccent,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = resolvedValueText,
                        style = AutovexNumericTypography.kpiValue.copy(
                            fontSize = valueFontSize,
                            fontWeight = FontWeight.Bold,
                            color = AutovexColors.TextPrimary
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
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AutovexColors.TextSecondary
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
                Spacer(modifier = Modifier.height(2.dp))
            } else if (sanitizedValues.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .testTag("${testTag}_insufficient_data"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Dados insuficientes para gerar tendência",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.5.sp,
                            color = AutovexColors.TextSecondary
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
                        lineColors = listOf(resolvedAccent, resolvedAccent),
                        nodeColor = resolvedAccent,
                        glowColor = resolvedAccent.copy(alpha = 0.28f),
                        fillColors = listOf(resolvedAccent.copy(alpha = 0.34f), Color.Transparent),
                        scaleColor = resolvedAccent.copy(alpha = 0.24f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .testTag("${testTag}_real_chart")
                    )

                    TelemetryChartType.CYAN_SPARKLINE -> RealSparklineChart(
                        values = sanitizedValues,
                        lineColors = listOf(resolvedAccent, resolvedAccent),
                        nodeColor = resolvedAccent,
                        glowColor = resolvedAccent.copy(alpha = 0.28f),
                        fillColors = listOf(resolvedAccent.copy(alpha = 0.34f), Color.Transparent),
                        scaleColor = resolvedAccent.copy(alpha = 0.24f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .testTag("${testTag}_real_chart")
                    )

                    TelemetryChartType.ORANGE_BARS -> RealSteppedBarsChart(
                        values = sanitizedValues,
                        accentColor = resolvedAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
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
    CrystalTrendGraph(
        values = values,
        accentColor = nodeColor,
        height = 68.dp,
        modifier = modifier
    )
}

@Composable
fun RealSteppedBarsChart(
    values: List<Double>,
    modifier: Modifier = Modifier,
    accentColor: Color = AutovexColors.OrangePrimary
) {
    if (values.size < 2) return
    CrystalBarChart(
        values = values,
        accentColor = accentColor,
        height = 68.dp,
        modifier = modifier
    )
}
