package com.example.features.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timeline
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.CalendarDayActivityType
import com.example.domain.model.CalendarDayCell
import com.example.domain.model.CockpitIntelligenceSnapshot
import com.example.domain.model.ComparisonWindowMode
import com.example.domain.model.EfficiencyTrendInsight
import com.example.domain.model.EfficiencyTrendStatus
import com.example.domain.model.EquivalentPeriodComparison
import com.example.domain.model.IntelligenceFuelScope
import com.example.domain.model.MonthlySpendProjection
import com.example.domain.model.MonthlyUsageCalendar
import com.example.domain.model.SpendProjectionStatus
import com.example.domain.model.UnusualVariationAlert
import com.example.domain.model.UnusualVariationReport
import com.example.domain.model.VariationSeverity
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.CinematicPoint
import com.example.ui.charts.CrystalGlassInspectorPanel
import com.example.ui.charts.CrystalInspectorMetric
import com.example.ui.charts.CrystalPeriodComparisonCard
import com.example.ui.charts.MetricPolarity
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.drawMachinedRecessedCavity
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Módulo visual nativo **Intelligence Analytics** integrado ao Cockpit do AUTOVEX 2.0.
 *
 * Apresenta análises visuais transparentes 100% baseadas em dados reais do Room,
 * acompanhando dinamicamente a identidade cromática do combustível ativo (`fuelTheme`):
 * 1. Projeção de gastos mensais
 * 2. Tendência de eficiência (ciclos fechados homogêneos)
 * 3. Comparativo inteligente entre períodos equivalentes
 * 4. Calendário visual interativo de utilização
 * 5. Detecção de variações incomuns (com justificativa expansível e sem diagnósticos mecânicos)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CockpitIntelligenceSection(
    snapshot: CockpitIntelligenceSnapshot,
    fuelTheme: AnimatedFuelVisualTheme,
    onSelectComparisonMode: (ComparisonWindowMode) -> Unit,
    onSelectFuelScope: (IntelligenceFuelScope) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("section_cockpit_intelligence_analytics"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabeçalho da seção Intelligence Analytics + filtros de escopo reais
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "INTELLIGENCE ANALYTICS",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                letterSpacing = 0.75.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Projeções, tendências e padrões reais do veículo",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Chips de escopo (Combustível Ativo vs Todos) quando houver combustível ativo identificado
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IntelligenceFilterChip(
                    label = "Todos os Combustíveis",
                    selected = snapshot.fuelScope == IntelligenceFuelScope.ALL_FUELS,
                    accentColor = fuelTheme.primary,
                    highlightColor = fuelTheme.highlight,
                    onClick = { onSelectFuelScope(IntelligenceFuelScope.ALL_FUELS) },
                    testTag = "chip_intelligence_scope_all"
                )
                if (snapshot.activeFuelCategory != null) {
                    IntelligenceFilterChip(
                        label = "Somente ${snapshot.activeFuelCategory}",
                        selected = snapshot.fuelScope == IntelligenceFuelScope.ACTIVE_FUEL_ONLY,
                        accentColor = fuelTheme.primary,
                        highlightColor = fuelTheme.highlight,
                        onClick = { onSelectFuelScope(IntelligenceFuelScope.ACTIVE_FUEL_ONLY) },
                        testTag = "chip_intelligence_scope_active_fuel"
                    )
                }
            }
        }

        // 3.1 Projeção de Gastos Mensais
        MonthlySpendProjectionCard(
            projection = snapshot.spendProjection,
            fuelTheme = fuelTheme
        )

        // 3.2 Tendência de Eficiência
        EfficiencyTrendCard(
            trend = snapshot.efficiencyTrend,
            fuelTheme = fuelTheme
        )

        // 3.3 Comparativo Inteligente entre Períodos
        EquivalentPeriodComparisonCard(
            comparison = snapshot.periodComparison,
            fuelTheme = fuelTheme,
            onSelectMode = onSelectComparisonMode
        )

        // 3.4 Calendário Visual de Utilização
        MonthlyUsageCalendarCard(
            calendar = snapshot.usageCalendar,
            fuelTheme = fuelTheme
        )

        // 3.5 Detecção de Variações Incomuns
        UnusualVariationsCard(
            report = snapshot.unusualVariations,
            fuelTheme = fuelTheme
        )
    }
}

@Composable
private fun IntelligenceFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    highlightColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .opticalLiquidGlassChip(
                isSelected = selected,
                accentColor = accentColor,
                cornerRadius = 6.dp
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(highlightColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 10.5.sp,
                    color = if (selected) Color.White else TextSecondary
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun MonthlySpendProjectionCard(
    projection: MonthlySpendProjection,
    fuelTheme: AnimatedFuelVisualTheme
) {
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = fuelTheme.primary,
        testTag = "card_intelligence_spend_projection"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column {
                        Text(
                            text = "PROJEÇÃO DE GASTOS MENSAIS",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                letterSpacing = 0.55.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${projection.monthLabel} • Dia ${projection.daysElapsed} de ${projection.daysInMonth}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.8.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = fuelTheme.primary,
                                isFocused = true,
                                accentIntensity = 0.65f
                            )
                        }
                ) {
                    Text(
                        text = if (projection.status == SpendProjectionStatus.AVAILABLE) "ESTIMATIVA" else "PARCIAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 0.4.sp,
                            color = Color.White
                        ),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            if (projection.status == SpendProjectionStatus.AVAILABLE && projection.projectedMonthTotal != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectionKpiBox(
                        label = "Gasto Atual",
                        value = Formatters.formatCurrency(projection.spentSoFar),
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f),
                        testTag = "projection_spent_so_far"
                    )
                    ProjectionKpiBox(
                        label = "Projeção Mês",
                        value = Formatters.formatCurrency(projection.projectedMonthTotal),
                        accent = fuelTheme.highlight,
                        modifier = Modifier.weight(1f),
                        testTag = "projection_month_total"
                    )
                    ProjectionKpiBox(
                        label = "Restante Est.",
                        value = Formatters.formatCurrency(projection.remainingEstimated ?: 0.0),
                        accent = fuelTheme.secondary,
                        modifier = Modifier.weight(1f),
                        testTag = "projection_remaining_estimated"
                    )
                }

                // Progresso visual gasto atual vs projeção estimada
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Progresso no mês (${projection.daysElapsed}/${projection.daysInMonth} dias)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                color = TextSecondary
                            )
                        )
                        Text(
                            text = "${Formatters.formatNumber(projection.spendToProjectedFraction * 100.0, 0)}% do projetado",
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = fuelTheme.highlight
                            )
                        )
                    }
                    AutovexCinematicHorizontalBar(
                        fraction = projection.spendToProjectedFraction.coerceIn(0.05f, 1f),
                        color = fuelTheme.primary,
                        index = 0,
                        totalCount = 1,
                        revealKey = "proj_${projection.spentSoFar}_${projection.projectedMonthTotal}",
                        isHighlighted = true,
                        height = 9.dp
                    )
                }

                // Curva cristalina acumulada até a projeção de fechamento
                if (projection.evolutionPoints.size >= 2) {
                    val chartPoints = remember(projection.evolutionPoints) {
                        projection.evolutionPoints.map { pt ->
                            CinematicPoint(
                                label = pt.label,
                                value = pt.cumulativeAmount,
                                subtitle = pt.detail
                            )
                        }
                    }
                    AutovexCinematicLineChart(
                        points = chartPoints,
                        accentColor = fuelTheme.primary,
                        valueFormatter = { Formatters.formatCurrency(it) },
                        height = 112.dp,
                        referenceValue = projection.spentSoFar,
                        referenceLabel = "Gasto atual",
                        canvasTestTag = "chart_intelligence_spend_projection"
                    )
                }

                IntelligenceDisclaimerBox(
                    text = projection.methodologyDisclaimer,
                    accentColor = fuelTheme.primary
                )
            } else {
                // Estado transparente de dados insuficientes ou sem lançamentos no mês
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (projection.spentSoFar > 0.0) {
                            Text(
                                text = "Gasto registrado até agora: ${Formatters.formatCurrency(projection.spentSoFar)}",
                                style = AutovexNumericTypography.tabularAmount.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TextPrimary
                                )
                            )
                        }
                        Text(
                            text = projection.methodologyDisclaimer,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.5.sp,
                                color = TextSecondary,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectionKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    testTag: String
) {
    AutovexInsetField(
        modifier = modifier.testTag(testTag),
        cutCornerSize = 7.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    color = TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = AutovexNumericTypography.kpiValue.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = TextPrimary,
                    shadow = null
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EfficiencyTrendCard(
    trend: EfficiencyTrendInsight,
    fuelTheme: AnimatedFuelVisualTheme
) {
    val statusColor = when (trend.status) {
        EfficiencyTrendStatus.IMPROVING -> StatusGreen
        EfficiencyTrendStatus.WORSENING -> Color(0xFFFF6B5E)
        EfficiencyTrendStatus.STABLE -> fuelTheme.highlight
        EfficiencyTrendStatus.INSUFFICIENT_DATA -> TextMuted
    }
    val statusIcon = when (trend.status) {
        EfficiencyTrendStatus.IMPROVING -> Icons.AutoMirrored.Filled.TrendingUp
        EfficiencyTrendStatus.WORSENING -> Icons.AutoMirrored.Filled.TrendingDown
        EfficiencyTrendStatus.STABLE -> Icons.AutoMirrored.Filled.TrendingFlat
        EfficiencyTrendStatus.INSUFFICIENT_DATA -> Icons.Filled.Info
    }

    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = fuelTheme.primary,
        testTag = "card_intelligence_efficiency_trend"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Insights,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column {
                        Text(
                            text = "TENDÊNCIA DE EFICIÊNCIA",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                letterSpacing = 0.55.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = trend.fuelFamilyLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.8.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = statusColor,
                                isFocused = true,
                                accentIntensity = 0.65f
                            )
                        }
                        .padding(horizontal = 7.dp, vertical = 3.5.dp)
                        .testTag("badge_efficiency_trend_status"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = trend.status.displayLabel,
                        tint = statusColor,
                        modifier = Modifier.size(13.dp)
                    )
                    val deltaText = trend.deltaPercent?.let { d ->
                        val sign = if (d >= 0.0) "+" else ""
                        "$sign${Formatters.formatNumber(d, 1)}%"
                    } ?: "SEM BASE"
                    Text(
                        text = deltaText,
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = Color.White
                        )
                    )
                }
            }

            // Indicador explícito da classificação da tendência
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(7.dp))
                    .drawBehind {
                        drawMachinedRecessedCavity(
                            cutPx = 7.dp.toPx(),
                            accentColor = statusColor,
                            isFocused = false,
                            accentIntensity = 0.45f
                        )
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = trend.status.displayLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = statusColor
                        )
                    )
                    Text(
                        text = trend.explanation,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 10.2.sp,
                            color = TextSecondary,
                            lineHeight = 14.5.sp
                        )
                    )
                }
            }

            if (trend.recentAvgKmL != null && trend.baselineAvgKmL != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectionKpiBox(
                        label = "Recente (${trend.recentCyclesCount} ciclo(s))",
                        value = "${Formatters.formatNumber(trend.recentAvgKmL, 2)} km/L",
                        accent = statusColor,
                        modifier = Modifier.weight(1f),
                        testTag = "efficiency_recent_kml"
                    )
                    ProjectionKpiBox(
                        label = "Base (${trend.baselineCyclesCount} ciclo(s))",
                        value = "${Formatters.formatNumber(trend.baselineAvgKmL, 2)} km/L",
                        accent = fuelTheme.secondary,
                        modifier = Modifier.weight(1f),
                        testTag = "efficiency_baseline_kml"
                    )
                }
            }

            if (trend.cyclePoints.size >= 2) {
                val points = remember(trend.cyclePoints) {
                    trend.cyclePoints.map { pt ->
                        CinematicPoint(
                            label = pt.label,
                            value = pt.kmPerLiter,
                            subtitle = "${Formatters.formatNumber(pt.distanceKm, 0)} km • ${Formatters.formatNumber(pt.liters, 1)} L (${pt.fuelFamily})"
                        )
                    }
                }
                AutovexCinematicLineChart(
                    points = points,
                    accentColor = fuelTheme.primary,
                    valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
                    height = 118.dp,
                    referenceValue = trend.baselineAvgKmL,
                    referenceLabel = "Base anterior",
                    canvasTestTag = "chart_intelligence_efficiency_trend"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EquivalentPeriodComparisonCard(
    comparison: EquivalentPeriodComparison,
    fuelTheme: AnimatedFuelVisualTheme,
    onSelectMode: (ComparisonWindowMode) -> Unit
) {
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = fuelTheme.primary,
        testTag = "card_intelligence_period_comparison"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CompareArrows,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column {
                        Text(
                            text = "COMPARATIVO ENTRE PERÍODOS",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                letterSpacing = 0.55.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Janela normalizada de ${comparison.durationDays} dia(s) equivalentes",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.8.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Seletor de janela equivalente
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ComparisonWindowMode.entries.forEach { mode ->
                    IntelligenceFilterChip(
                        label = mode.shortLabel,
                        selected = comparison.mode == mode,
                        accentColor = fuelTheme.primary,
                        highlightColor = fuelTheme.highlight,
                        onClick = { onSelectMode(mode) },
                        testTag = "chip_comparison_mode_${mode.name.lowercase()}"
                    )
                }
            }

            val cur = comparison.currentPeriod
            val prev = comparison.previousPeriod

            if (!comparison.hasComparableData) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Text(
                        text = comparison.methodologyNote,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 10.5.sp,
                            color = TextSecondary,
                            lineHeight = 15.sp
                        )
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cur.fuelSpent != null || prev.fuelSpent != null) {
                        CrystalPeriodComparisonCard(
                            metricTitle = "Gasto com Combustível",
                            periodALabel = cur.label,
                            periodBLabel = prev.label,
                            valueA = cur.fuelSpent,
                            valueB = prev.fuelSpent,
                            polarity = MetricPolarity.LOWER_IS_BETTER,
                            valueFormatter = { Formatters.formatCurrency(it) },
                            testTag = "comparison_metric_fuel_spent"
                        )
                    }
                    if (cur.liters != null || prev.liters != null) {
                        CrystalPeriodComparisonCard(
                            metricTitle = "Litros Abastecidos",
                            periodALabel = cur.label,
                            periodBLabel = prev.label,
                            valueA = cur.liters,
                            valueB = prev.liters,
                            polarity = MetricPolarity.NEUTRAL,
                            valueFormatter = { "${Formatters.formatNumber(it, 1)} L" },
                            testTag = "comparison_metric_liters"
                        )
                    }
                    if (cur.kmDriven != null || prev.kmDriven != null) {
                        CrystalPeriodComparisonCard(
                            metricTitle = "Quilometragem Percorrida",
                            periodALabel = cur.label,
                            periodBLabel = prev.label,
                            valueA = cur.kmDriven,
                            valueB = prev.kmDriven,
                            polarity = MetricPolarity.NEUTRAL,
                            valueFormatter = { "${Formatters.formatNumber(it, 1)} km" },
                            testTag = "comparison_metric_km"
                        )
                    }
                    if (cur.avgKmPerLiter != null || prev.avgKmPerLiter != null) {
                        CrystalPeriodComparisonCard(
                            metricTitle = "Consumo Médio (km/L)",
                            periodALabel = cur.label,
                            periodBLabel = prev.label,
                            valueA = cur.avgKmPerLiter,
                            valueB = prev.avgKmPerLiter,
                            polarity = MetricPolarity.HIGHER_IS_BETTER,
                            valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
                            testTag = "comparison_metric_kml"
                        )
                    }
                }
                IntelligenceDisclaimerBox(
                    text = comparison.methodologyNote,
                    accentColor = fuelTheme.primary
                )
            }
        }
    }
}

@Composable
private fun MonthlyUsageCalendarCard(
    calendar: MonthlyUsageCalendar,
    fuelTheme: AnimatedFuelVisualTheme
) {
    var selectedDayNumber by remember(calendar.year, calendar.monthNumber) {
        mutableStateOf<Int?>(null)
    }
    val selectedCell = remember(calendar.days, selectedDayNumber) {
        selectedDayNumber?.let { day -> calendar.days.firstOrNull { it.dayOfMonth == day } }
    }

    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = fuelTheme.primary,
        testTag = "card_intelligence_usage_calendar"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column {
                        Text(
                            text = "CALENDÁRIO DE UTILIZAÇÃO",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                letterSpacing = 0.55.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${calendar.monthTitle} • ${calendar.activeDaysCount} dia(s) com atividade",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.8.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Cabeçalho compacto dos dias da semana
            val weekDays = listOf("D", "S", "T", "Q", "Q", "S", "S")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weekDays.forEach { dayLetter ->
                    Text(
                        text = dayLetter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TextMuted
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Grade mensal 7 colunas (sem LazyGrid aninhado dentro de LazyColumn)
            val totalSlots = calendar.firstDayOfWeekColumn + calendar.days.size
            val rowCount = (totalSlots + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (rowIdx in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (colIdx in 0 until 7) {
                            val slotIndex = rowIdx * 7 + colIdx
                            val dayIndex = slotIndex - calendar.firstDayOfWeekColumn
                            val cell = calendar.days.getOrNull(dayIndex)
                            if (cell == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                )
                            } else {
                                UsageCalendarDayTile(
                                    cell = cell,
                                    isSelected = selectedDayNumber == cell.dayOfMonth,
                                    fuelTheme = fuelTheme,
                                    onClick = {
                                        selectedDayNumber = if (selectedDayNumber == cell.dayOfMonth) {
                                            null
                                        } else {
                                            cell.dayOfMonth
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Legenda clara e discreta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendItem(
                    label = "Abastecimento (${calendar.refuelDaysCount})",
                    color = fuelTheme.primary
                )
                CalendarLegendItem(
                    label = "Deslocamento (${calendar.tripDaysCount})",
                    color = fuelTheme.highlight
                )
                CalendarLegendItem(
                    label = "Sem atividade",
                    color = Color(0xFF283447)
                )
            }

            // Painel de inspeção somente leitura ao selecionar um dia
            AnimatedVisibility(
                visible = selectedCell != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                selectedCell?.let { day ->
                    val summaryMetrics = buildList {
                        if (day.refuelCount > 0) {
                            add(
                                CrystalInspectorMetric(
                                    label = "Abastecimentos",
                                    value = "${day.refuelCount} (${Formatters.formatNumber(day.fuelLiters, 1)} L)",
                                    accentColor = fuelTheme.primary
                                )
                            )
                        }
                        if (day.tripCount > 0) {
                            add(
                                CrystalInspectorMetric(
                                    label = "Deslocamentos",
                                    value = "${day.tripCount} (${Formatters.formatNumber(day.tripKm, 1)} km)",
                                    accentColor = fuelTheme.highlight
                                )
                            )
                        }
                    }
                    val primaryReadout = when {
                        day.fuelSpent > 0.0 -> Formatters.formatCurrency(day.fuelSpent)
                        day.tripKm > 0.0 -> "${Formatters.formatNumber(day.tripKm, 1)} km"
                        day.records.isNotEmpty() -> "${day.records.size} reg."
                        else -> "Sem uso"
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CrystalGlassInspectorPanel(
                            title = "DIA ${day.dateLabel}",
                            primaryValue = primaryReadout,
                            subtitle = if (day.records.isEmpty()) {
                                "Nenhum abastecimento ou deslocamento registrado nesta data."
                            } else {
                                "${day.records.size} registro(s) real(is) encontrado(s) no histórico."
                            },
                            accentColor = fuelTheme.primary,
                            metrics = summaryMetrics,
                            testTag = "calendar_selected_day_inspector"
                        )
                        day.records.forEach { rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CutCornerShape(6.dp))
                                    .drawBehind {
                                        drawMachinedRecessedCavity(
                                            cutPx = 6.dp.toPx(),
                                            accentColor = fuelTheme.primary,
                                            isFocused = false,
                                            accentIntensity = 0.35f
                                        )
                                    }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${rec.timeLabel} • ${rec.category}: ${rec.title}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            color = TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (rec.subtitle.isNotBlank()) {
                                        Text(
                                            text = rec.subtitle,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = InterFontFamily,
                                                fontWeight = FontWeight.Normal,
                                                fontSize = 9.2.sp,
                                                color = TextSecondary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = rec.valueText,
                                    style = AutovexNumericTypography.tabularAmount.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = fuelTheme.highlight
                                    ),
                                    maxLines = 1,
                                    softWrap = false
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
private fun UsageCalendarDayTile(
    cell: CalendarDayCell,
    isSelected: Boolean,
    fuelTheme: AnimatedFuelVisualTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (cell.activityType) {
        CalendarDayActivityType.NONE -> {
            if (cell.isFuture) Color(0xFF0A101C).copy(alpha = 0.45f)
            else Color(0xFF101929).copy(alpha = 0.72f)
        }
        CalendarDayActivityType.TRIP_ONLY -> {
            fuelTheme.secondary.copy(alpha = (0.22f + cell.intensityFraction * 0.46f).coerceIn(0.22f, 0.72f))
        }
        CalendarDayActivityType.REFUEL_ONLY -> {
            fuelTheme.primary.copy(alpha = (0.28f + cell.intensityFraction * 0.52f).coerceIn(0.28f, 0.82f))
        }
        CalendarDayActivityType.BOTH -> {
            fuelTheme.primary.copy(alpha = (0.44f + cell.intensityFraction * 0.44f).coerceIn(0.44f, 0.90f))
        }
    }

    val borderColor = when {
        isSelected -> Color.White
        cell.isToday -> fuelTheme.highlight
        cell.activityType != CalendarDayActivityType.NONE -> fuelTheme.primary.copy(alpha = 0.55f)
        else -> Color.White.copy(alpha = 0.08f)
    }

    val cdActivity = when (cell.activityType) {
        CalendarDayActivityType.BOTH -> "abastecimento e deslocamento"
        CalendarDayActivityType.REFUEL_ONLY -> "abastecimento"
        CalendarDayActivityType.TRIP_ONLY -> "deslocamento"
        CalendarDayActivityType.NONE -> "sem atividade"
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CutCornerShape(5.dp))
            .background(bgColor)
            .border(
                width = if (isSelected || cell.isToday) 1.3.dp else 0.7.dp,
                color = borderColor,
                shape = CutCornerShape(5.dp)
            )
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Dia ${cell.dayOfMonth}, $cdActivity"
            }
            .testTag("calendar_day_${cell.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${cell.dayOfMonth}",
                style = AutovexNumericTypography.tabularAmount.copy(
                    fontWeight = if (cell.isToday || cell.activityType != CalendarDayActivityType.NONE) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Normal
                    },
                    fontSize = 10.sp,
                    color = when {
                        cell.isFuture -> TextMuted.copy(alpha = 0.55f)
                        cell.activityType != CalendarDayActivityType.NONE -> Color.White
                        else -> TextSecondary
                    }
                )
            )
            if (cell.activityType != CalendarDayActivityType.NONE) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cell.refuelCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                    if (cell.tripCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(fuelTheme.highlight)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.2.sp,
                color = TextSecondary
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun UnusualVariationsCard(
    report: UnusualVariationReport,
    fuelTheme: AnimatedFuelVisualTheme
) {
    var expandedAlertId by remember { mutableStateOf<String?>(null) }

    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = fuelTheme.primary,
        testTag = "card_intelligence_unusual_variations"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column {
                        Text(
                            text = "DETECÇÃO DE VARIAÇÕES INCOMUNS",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary,
                                letterSpacing = 0.55.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = report.statusMessage,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.8.sp,
                                color = TextSecondary
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!report.hasSufficientHistory) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Histórico insuficiente para análise estatística. Continue registrando abastecimentos e deslocamentos para construir a linha de base real do veículo.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.3.sp,
                                color = TextSecondary,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            } else if (report.alerts.isEmpty()) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 8.dp,
                    accentColor = StatusGreen,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = StatusGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Nenhuma variação atípica identificada frente à média histórica registrada.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.5.sp,
                                color = TextPrimary,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.alerts.forEach { alert ->
                        val isExpanded = expandedAlertId == alert.id
                        UnusualVariationAlertItem(
                            alert = alert,
                            isExpanded = isExpanded,
                            fuelTheme = fuelTheme,
                            onToggle = {
                                expandedAlertId = if (isExpanded) null else alert.id
                            }
                        )
                    }
                }
                IntelligenceDisclaimerBox(
                    text = "Indicadores estatísticos baseados no histórico real registrado. Não representam diagnóstico mecânico.",
                    accentColor = fuelTheme.primary
                )
            }
        }
    }
}

@Composable
private fun UnusualVariationAlertItem(
    alert: UnusualVariationAlert,
    isExpanded: Boolean,
    fuelTheme: AnimatedFuelVisualTheme,
    onToggle: () -> Unit
) {
    val badgeColor = when (alert.severity) {
        VariationSeverity.ATTENTION -> Color(0xFFFF8A4C)
        VariationSeverity.INFO -> fuelTheme.highlight
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(7.dp))
            .drawBehind {
                drawMachinedRecessedCavity(
                    cutPx = 7.dp.toPx(),
                    accentColor = badgeColor,
                    isFocused = isExpanded,
                    accentIntensity = 0.55f
                )
            }
            .clickable(onClick = onToggle)
            .testTag("variation_alert_${alert.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = alert.headline,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = alert.summary,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 10.sp,
                            color = TextSecondary,
                            lineHeight = 14.5.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    cutPx = 4.dp.toPx(),
                                    accentColor = badgeColor,
                                    isFocused = true,
                                    accentIntensity = 0.72f
                                )
                            }
                    ) {
                        Text(
                            text = alert.deltaBadge,
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) "Ocultar detalhes" else "Ver justificativa dos dados",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(5.dp))
                        .background(Color(0xFF06080D))
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag("variation_alert_details_${alert.id}"),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "DADOS QUE JUSTIFICAM O INDICADOR:",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.45.sp,
                            color = badgeColor
                        )
                    )
                    alert.justificationDetails.forEach { detail ->
                        Text(
                            text = "• $detail",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 9.8.sp,
                                color = TextPrimary,
                                lineHeight = 14.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelligenceDisclaimerBox(
    text: String,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(6.dp))
            .drawBehind {
                drawMachinedRecessedCavity(
                    cutPx = 6.dp.toPx(),
                    accentColor = accentColor,
                    isFocused = false,
                    accentIntensity = 0.28f
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 9.3.sp,
                color = TextSecondary,
                lineHeight = 13.5.sp
            )
        )
    }
}
