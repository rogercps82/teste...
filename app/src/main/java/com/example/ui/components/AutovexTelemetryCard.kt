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
import com.example.ui.animations.rememberAutovexAnimatedDouble
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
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

private data class AnimatedNumericDisplay(
    val prefix: String,
    val suffix: String,
    val target: Double,
    val decimals: Int,
    val useGrouping: Boolean
) {
    fun format(value: Double): String {
        val pattern = (if (useGrouping) "#,##0" else "0") +
            if (decimals > 0) "." + "0".repeat(decimals) else ""
        val formatter = DecimalFormat(pattern, DecimalFormatSymbols(Locale("pt", "BR")))
        return prefix + formatter.format(value) + suffix
    }
}

/** Detecta somente KPIs numéricos; rótulos, estados e valores indisponíveis permanecem intactos. */
@Composable
internal fun rememberAutovexAnimatedNumericText(value: String): String {
    val parsedDisplay = remember(value) { parseAnimatedDisplay(value) }
    val animatedValue = rememberAutovexAnimatedDouble(
        targetValue = parsedDisplay?.target ?: 0.0,
        durationMs = 1800,
        startFromZeroOnFirstMount = parsedDisplay != null
    )
    return parsedDisplay?.format(animatedValue) ?: value
}

private fun parseAnimatedDisplay(text: String): AnimatedNumericDisplay? {
    val match = Regex("""^(\s*[^0-9+\-]*)([+\-]?\d[\d.,]*)(.*)$""").matchEntire(text)
        ?: return null
    val raw = match.groupValues[2]
    val comma = raw.lastIndexOf(',')
    val dot = raw.lastIndexOf('.')
    val decimalSeparator = when {
        comma >= 0 && dot >= 0 -> if (comma > dot) ',' else '.'
        comma >= 0 -> if (raw.length - comma - 1 in 1..2) ',' else null
        dot >= 0 -> if (raw.length - dot - 1 in 1..2) '.' else null
        else -> null
    }
    val groupingSeparator = when (decimalSeparator) {
        ',' -> '.'
        '.' -> ','
        else -> if (comma >= 0) ',' else if (dot >= 0) '.' else null
    }
    val normalized = buildString {
        raw.forEach { char ->
            when {
                char == groupingSeparator -> Unit
                char == decimalSeparator -> append('.')
                else -> append(char)
            }
        }
    }
    val number = normalized.toDoubleOrNull() ?: return null
    val decimals = decimalSeparator?.let { raw.length - raw.lastIndexOf(it) - 1 } ?: 0
    val grouped = groupingSeparator != null && raw.contains(groupingSeparator)
    return AnimatedNumericDisplay(
        prefix = match.groupValues[1],
        suffix = match.groupValues[3],
        target = number,
        decimals = decimals,
        useGrouping = grouped
    )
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
    val activeThemePrimary = LocalFuelVisualTheme.current.primary
    val resolvedAccent = accentColor ?: activeThemePrimary

    AutovexMetallicPanel(
        modifier = modifier.testTag(testTag),
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        accentColor = resolvedAccent
    ) {
        val automaticAnimatedValue = rememberAutovexAnimatedNumericText(value)
        val customAnimatedTarget = animatedTargetValue?.takeIf { it.isFinite() && animatedFormatter != null }
        val customAnimatedValue = rememberAutovexAnimatedDouble(
            targetValue = customAnimatedTarget ?: 0.0,
            durationMs = 1800,
            startFromZeroOnFirstMount = customAnimatedTarget != null
        )
        val resolvedValueText = if (customAnimatedTarget != null) {
            animatedFormatter?.invoke(customAnimatedValue) ?: value
        } else {
            automaticAnimatedValue
        }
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
