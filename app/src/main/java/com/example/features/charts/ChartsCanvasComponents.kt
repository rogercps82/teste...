package com.example.features.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.util.Formatters
import com.example.domain.model.ChartDataPoint
import com.example.domain.model.MonthlySpendComparisonPoint
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.charts.AutovexCinematicGroupedBarChart
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.AutovexCinematicVerticalBarChart
import com.example.ui.charts.CinematicGroupedColumn
import com.example.ui.charts.CinematicPoint
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalMotionEnabled

data class ComparisonBarDatum(
    val label: String,
    val value: Double,
    val formattedValue: String,
    val isHighlighted: Boolean = false,
    val subtitle: String = ""
)

@Composable
internal fun FilterChipButton(
    label: String,
    isSelected: Boolean,
    accentColor: Color = Color(0xFFFF6600),
    testTag: String,
    onClick: () -> Unit
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val chipSpec = if (motionEnabled) tween<Color>(AutovexMotionTokens.CHIP_STATE_MS) else snap()
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accentColor else Color(0xFF384656),
        animationSpec = chipSpec,
        label = "chip_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else Color(0xFFA5B5C7),
        animationSpec = chipSpec,
        label = "chip_text"
    )

    Box(
        modifier = Modifier
            .testTag(testTag)
            .autovexPressScale(interactionSource)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CutCornerShape(6.dp))
            .background(
                if (isSelected) {
                    Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.45f), accentColor))
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFF1F2733), Color(0xFF151B23)))
                }
            )
            .border(
                if (isSelected) 1.5.dp else 1.dp,
                borderColor,
                CutCornerShape(6.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accentColor.copy(alpha = 0.45f)),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textColor
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SummaryBadgeCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)
    ) {
        val valueFontSize = when {
            value.length >= 14 -> 9.sp
            value.length >= 11 -> 10.sp
            else -> 11.5.sp
        }
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF9EADBD)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = valueFontSize,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = accent
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun LineChartPanel(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    points: List<ChartDataPoint>,
    valueFormatter: (Double) -> String,
    legendText: String,
    emptyMessage: String,
    testTag: String
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = accentColor != Color(0xFF00E5FF),
        testTag = testTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartHeader(title = title, subtitle = subtitle, icon = icon, accentColor = accentColor)

            if (points.size < 2) {
                InsufficientChartBox(
                    message = if (points.size == 1) {
                        "Apenas 1 registro no recorte (${points.first().label}: ${valueFormatter(points.first().value)}). São necessários ao menos 2 pontos para traçar evolução."
                    } else {
                        emptyMessage
                    },
                    testTag = "${testTag}_empty"
                )
            } else {
                val minVal = points.minOf { it.value }
                val maxVal = points.maxOf { it.value }
                val midVal = (minVal + maxVal) / 2.0
                val latestVal = points.last().value
                val latestText = rememberAnimatedCounterText(
                    targetValue = latestVal,
                    formatter = valueFormatter
                )
                val cinematicPoints = remember(points) {
                    points.map { CinematicPoint(label = it.label, value = it.value) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendItem(color = accentColor, label = legendText)
                    Text(
                        text = "Atual: $latestText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .height(140.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(valueFormatter(maxVal), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(valueFormatter(midVal), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(valueFormatter(minVal), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    AutovexCinematicLineChart(
                        points = cinematicPoints,
                        accentColor = accentColor,
                        valueFormatter = valueFormatter,
                        modifier = Modifier.weight(1f),
                        height = 140.dp,
                        showAxes = true,
                        interactiveTooltip = true,
                        canvasTestTag = "${testTag}_canvas"
                    )
                }

                XAxisLabelsRow(points = points)
            }
        }
    }
}

@Composable
internal fun BarSeriesChartPanel(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    points: List<ChartDataPoint>,
    valueFormatter: (Double) -> String,
    legendText: String,
    emptyMessage: String,
    testTag: String
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = testTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartHeader(title = title, subtitle = subtitle, icon = icon, accentColor = accentColor)

            if (points.isEmpty()) {
                InsufficientChartBox(message = emptyMessage, testTag = "${testTag}_empty")
            } else {
                val maxVal = points.maxOf { it.value }.coerceAtLeast(1.0)
                val totalVal = points.sumOf { it.value }
                val totalText = rememberAnimatedCounterText(
                    targetValue = totalVal,
                    formatter = valueFormatter
                )
                val cinematicPoints = remember(points) {
                    points.map { CinematicPoint(label = it.label, value = it.value) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendItem(color = accentColor, label = legendText)
                    Text(
                        text = "Total: $totalText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .height(140.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(valueFormatter(maxVal), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(valueFormatter(maxVal / 2.0), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(valueFormatter(0.0), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    AutovexCinematicVerticalBarChart(
                        points = cinematicPoints,
                        accentColor = accentColor,
                        valueFormatter = valueFormatter,
                        modifier = Modifier.weight(1f),
                        height = 140.dp,
                        showAxes = true,
                        canvasTestTag = "${testTag}_canvas"
                    )
                }

                XAxisLabelsRow(points = points)
            }
        }
    }
}

@Composable
internal fun MonthlyComparisonChartPanel(
    points: List<MonthlySpendComparisonPoint>,
    testTag: String
) {
    val fuelColor = Color(0xFFFF7A00)
    val maintColor = Color(0xFF00E5FF)

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = testTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartHeader(
                title = "COMPARATIVO DE GASTOS MENSAIS",
                subtitle = "Combustível filtrado vs Manutenção consolidados por mês",
                icon = Icons.Filled.InsertChart,
                accentColor = fuelColor
            )

            if (points.isEmpty()) {
                InsufficientChartBox(
                    message = "Nenhum gasto de combustível ou manutenção registrado neste recorte.",
                    testTag = "${testTag}_empty"
                )
            } else {
                val maxMonthly = points.maxOf { maxOf(it.fuelSpent, it.maintenanceSpent) }.coerceAtLeast(1.0)
                val groupedColumns = remember(points) {
                    points.map {
                        CinematicGroupedColumn(
                            label = it.label,
                            primaryValue = it.fuelSpent,
                            secondaryValue = it.maintenanceSpent
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendItem(color = fuelColor, label = "Combustível")
                    ChartLegendItem(color = maintColor, label = "Manutenção")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .height(140.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(Formatters.formatCurrency(maxMonthly), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Formatters.formatCurrency(maxMonthly / 2.0), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(Formatters.formatCurrency(0.0), style = axisTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    AutovexCinematicGroupedBarChart(
                        columns = groupedColumns,
                        primaryColor = fuelColor,
                        secondaryColor = maintColor,
                        modifier = Modifier.weight(1f),
                        height = 140.dp,
                        canvasTestTag = "${testTag}_canvas"
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 74.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    val displayedMonths = if (points.size <= 6) points else listOf(points.first(), points[points.size / 2], points.last())
                    displayedMonths.forEach { month ->
                        Text(
                            text = month.label,
                            style = axisTextStyle()
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HorizontalComparisonBarsPanel(
    title: String,
    subtitle: String,
    icon: ImageVector,
    baseColor: Color,
    highlightColor: Color,
    bars: List<ComparisonBarDatum>,
    legendLabel: String,
    emptyMessage: String,
    testTag: String
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = testTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartHeader(title = title, subtitle = subtitle, icon = icon, accentColor = highlightColor)

            if (bars.isEmpty()) {
                InsufficientChartBox(message = emptyMessage, testTag = "${testTag}_empty")
            } else {
                val maxVal = bars.maxOf { it.value }.coerceAtLeast(1e-6)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChartLegendItem(color = highlightColor, label = "$legendLabel (Destaque)")
                    ChartLegendItem(color = baseColor, label = "Demais")
                }

                val revealKey = remember(bars) { bars.map { "${it.label}:${it.value}" } }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTag}_bars"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    bars.forEachIndexed { idx, item ->
                        val ratio = (item.value / maxVal).toFloat().coerceIn(0.04f, 1f)
                        val barColor = if (item.isHighlighted) highlightColor else baseColor

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (item.isHighlighted) FontWeight.Black else FontWeight.SemiBold,
                                        color = if (item.isHighlighted) highlightColor else Color(0xFFDCE5F0)
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.formattedValue,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = barColor
                                    )
                                )
                            }

                            AutovexCinematicHorizontalBar(
                                fraction = ratio,
                                color = barColor,
                                index = idx,
                                totalCount = bars.size,
                                revealKey = revealKey,
                                isHighlighted = item.isHighlighted,
                                height = 14.dp
                            )

                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        color = Color(0xFF8CA0B5)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChartHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    color = Color(0xFFF2F6FA)
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 10.5.sp,
                    color = Color(0xFF9EADBD)
                )
            )
        }
    }
}

@Composable
internal fun ChartLegendItem(
    color: Color,
    label: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                color = Color(0xFFC4D2E1)
            )
        )
    }
}

@Composable
internal fun XAxisLabelsRow(points: List<ChartDataPoint>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 74.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (points.size <= 3) {
            points.forEach { pt ->
                Text(text = pt.label, style = axisTextStyle())
            }
        } else {
            Text(text = points.first().label, style = axisTextStyle())
            Text(text = points[points.size / 2].label, style = axisTextStyle())
            Text(text = points.last().label, style = axisTextStyle())
        }
    }
}

@Composable
internal fun InsufficientChartBox(
    message: String,
    testTag: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF10151E))
            .border(1.dp, Color(0xFF283444), RoundedCornerShape(8.dp))
            .padding(14.dp)
            .testTag(testTag)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(
                color = Color(0xFF8CA0B5),
                fontSize = 11.5.sp
            )
        )
    }
}

@Composable
internal fun axisTextStyle() = MaterialTheme.typography.labelSmall.copy(
    fontSize = 9.sp,
    fontFamily = FontFamily.Monospace,
    color = Color(0xFF9EADBD)
)
