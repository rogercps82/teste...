package com.example.features.tolls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.TollAnalyticsReport
import com.example.domain.model.TollChartCategory
import com.example.domain.model.TollChartPoint
import com.example.domain.model.TollConsolidatedSummary
import com.example.domain.model.TollFilterState
import com.example.domain.model.TollPeriodComparisonReport
import com.example.domain.model.TollPeriodFilter
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.animations.rememberAutovexAnimatedDouble
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.CinematicPoint
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint

@Composable
internal fun TollConsolidatedSummaryCard(
    summary: TollConsolidatedSummary,
    hasActiveFilters: Boolean
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val animatedFilteredTotal = rememberAutovexAnimatedDouble(summary.filteredTotalAmount)
    val animatedAvg = rememberAutovexAnimatedDouble(summary.filteredAverageAmount)
    val animatedAccumulatedText = rememberAnimatedCounterText(summary.totalAccumulatedAmount) {
        Formatters.formatCurrency(it)
    }
    val reimbursableText = rememberAnimatedCounterText(summary.reimbursableTotalAmount) {
        Formatters.formatCurrency(it)
    }
    val reimbursedText = rememberAnimatedCounterText(summary.reimbursedTotalAmount) {
        Formatters.formatCurrency(it)
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = "toll_consolidated_summary_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (hasActiveFilters) "TOTAL NO RECORTE FILTRADO" else "TOTAL ACUMULADO DE PEDÁGIOS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = TextSecondary,
                            fontSize = 9.5.sp
                        )
                    )
                    Text(
                        text = Formatters.formatCurrency(animatedFilteredTotal),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        ),
                        modifier = Modifier.testTag("txt_toll_total_amount")
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "ACUMULADO HISTÓRICO",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp)
                    )
                    Text(
                        text = animatedAccumulatedText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TollKpiBox(
                    label = "Passagens",
                    value = "${summary.filteredPassagesCount}",
                    accent = fuelTheme.highlight,
                    modifier = Modifier.weight(1f)
                )
                TollKpiBox(
                    label = "Média/Pass.",
                    value = Formatters.formatCurrency(animatedAvg),
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1.2f)
                )
                TollKpiBox(
                    label = "Concess./Mun.",
                    value = "${summary.distinctConcessionairesCount} / ${summary.distinctMunicipalitiesCount}",
                    accent = fuelTheme.secondary,
                    modifier = Modifier.weight(1.1f)
                )
            }

            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 6.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Reembolsável: $reimbursableText",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Reembolsado: $reimbursedText",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun TollKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val valueFontSize = when {
        value.length >= 13 -> 9.5.sp
        value.length >= 10 -> 10.5.sp
        else -> 11.5.sp
    }
    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 0.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 7.dp),
        modifier = modifier
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = valueFontSize
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun TollFiltersPanel(
    filterState: TollFilterState,
    report: TollAnalyticsReport,
    onSearchQueryChange: (String) -> Unit,
    onSelectPeriod: (TollPeriodFilter) -> Unit,
    onPickCustomStart: () -> Unit,
    onPickCustomEnd: () -> Unit,
    onSelectConcessionaire: (String?) -> Unit,
    onSelectHighway: (String?) -> Unit,
    onSelectMunicipality: (String?) -> Unit,
    onApplyAmountRange: (String, String) -> Unit,
    onClearFilters: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var expanded by remember { mutableStateOf(false) }
    var minInput by remember(filterState.minAmount) {
        mutableStateOf(filterState.minAmount?.let { Formatters.formatNumber(it, 2).replace(".", "") } ?: "")
    }
    var maxInput by remember(filterState.maxAmount) {
        mutableStateOf(filterState.maxAmount?.let { Formatters.formatNumber(it, 2).replace(".", "") } ?: "")
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "toll_filters_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AutovexInsetSearchField(
                value = filterState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = "Buscar concessionária, município ou rodovia",
                testTag = "input_toll_search",
                clearButtonTestTag = "btn_toll_clear_search"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .opticalLiquidGlassChip(
                            isSelected = expanded || filterState.hasActiveFilters,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 14.dp
                        )
                        .clickable { expanded = !expanded }
                        .testTag("btn_toggle_toll_filters")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.FilterList, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (expanded) "OCULTAR FILTROS" else "FILTROS COMBINÁVEIS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }
                }
                if (filterState.hasActiveFilters) {
                    AutovexGlassActionButton(
                        text = "LIMPAR FILTROS",
                        onClick = {
                            minInput = ""
                            maxInput = ""
                            onClearFilters()
                        },
                        accentColor = fuelTheme.primary,
                        minHeight = 36.dp,
                        testTag = "btn_clear_toll_filters"
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PERÍODO", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TollPeriodFilter.entries) { period ->
                            TollFilterChip(
                                label = period.label,
                                selected = filterState.periodFilter == period,
                                accent = fuelTheme.primary,
                                onClick = { onSelectPeriod(period) },
                                testTag = "toll_period_${period.name.lowercase()}"
                            )
                        }
                    }

                    if (filterState.periodFilter == TollPeriodFilter.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutovexInsetField(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onPickCustomStart),
                                cutCornerSize = 0.dp,
                                cornerRadius = 6.dp,
                                accentColor = fuelTheme.primary,
                                hasAccentSeam = false,
                                contentPadding = PaddingValues(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Início: ${Formatters.formatShortDate(filterState.customStartMs ?: System.currentTimeMillis())}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary)
                                    )
                                    Icon(Icons.Filled.CalendarToday, contentDescription = "Selecionar data inicial", tint = TextPrimary, modifier = Modifier.size(14.dp))
                                }
                            }
                            AutovexInsetField(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onPickCustomEnd),
                                cutCornerSize = 0.dp,
                                cornerRadius = 6.dp,
                                accentColor = fuelTheme.primary,
                                hasAccentSeam = false,
                                contentPadding = PaddingValues(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Fim: ${Formatters.formatShortDate(filterState.customEndMs ?: System.currentTimeMillis())}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary)
                                    )
                                    Icon(Icons.Filled.CalendarToday, contentDescription = "Selecionar data final", tint = TextPrimary, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    if (report.availableConcessionaires.isNotEmpty()) {
                        Text("CONCESSIONÁRIA", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                TollFilterChip(
                                    label = "Todas",
                                    selected = filterState.selectedConcessionaire == null,
                                    accent = fuelTheme.primary,
                                    onClick = { onSelectConcessionaire(null) }
                                )
                            }
                            items(report.availableConcessionaires) { conc ->
                                TollFilterChip(
                                    label = conc,
                                    selected = filterState.selectedConcessionaire == conc,
                                    accent = fuelTheme.primary,
                                    onClick = { onSelectConcessionaire(conc) }
                                )
                            }
                        }
                    }

                    if (report.availableHighways.isNotEmpty()) {
                        Text("RODOVIA", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                TollFilterChip(
                                    label = "Todas",
                                    selected = filterState.selectedHighway == null,
                                    accent = fuelTheme.highlight,
                                    onClick = { onSelectHighway(null) }
                                )
                            }
                            items(report.availableHighways) { hw ->
                                TollFilterChip(
                                    label = hw,
                                    selected = filterState.selectedHighway == hw,
                                    accent = fuelTheme.highlight,
                                    onClick = { onSelectHighway(hw) }
                                )
                            }
                        }
                    }

                    if (report.availableMunicipalities.isNotEmpty()) {
                        Text("MUNICÍPIO", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                TollFilterChip(
                                    label = "Todos",
                                    selected = filterState.selectedMunicipality == null,
                                    accent = fuelTheme.secondary,
                                    onClick = { onSelectMunicipality(null) }
                                )
                            }
                            items(report.availableMunicipalities) { muni ->
                                TollFilterChip(
                                    label = muni,
                                    selected = filterState.selectedMunicipality == muni,
                                    accent = fuelTheme.secondary,
                                    onClick = { onSelectMunicipality(muni) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutovexGlassTextField(
                            value = minInput,
                            onValueChange = {
                                minInput = it
                                onApplyAmountRange(it, maxInput)
                            },
                            label = { Text("Valor mín. R$") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            accentColor = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AutovexGlassTextField(
                            value = maxInput,
                            onValueChange = {
                                maxInput = it
                                onApplyAmountRange(minInput, it)
                            },
                            label = { Text("Valor máx. R$") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            accentColor = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TollAnalyticsChartsPanel(
    selectedCategory: TollChartCategory,
    report: TollAnalyticsReport,
    onSelectCategory: (TollChartCategory) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "toll_analytics_charts_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.BarChart, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ANÁLISE GRÁFICA DE PEDÁGIOS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TollChartCategory.entries) { cat ->
                    TollFilterChip(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        accent = if (cat == TollChartCategory.EVOLUTION || cat == TollChartCategory.PERIOD_COMPARE) fuelTheme.primary else fuelTheme.highlight,
                        onClick = { onSelectCategory(cat) },
                        testTag = "toll_chart_tab_${cat.name.lowercase()}"
                    )
                }
            }

            val motionEnabled = LocalMotionEnabled.current
            AnimatedContent(
                targetState = selectedCategory,
                transitionSpec = {
                    if (motionEnabled) {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "toll_chart_transition"
            ) { category ->
                when (category) {
                    TollChartCategory.BY_DAY -> TollHorizontalBarSeries(
                        title = "Gasto por Dia",
                        points = report.dailySpendSeries.takeLast(14),
                        barColor = fuelTheme.highlight,
                        valueFormatter = { Formatters.formatCurrency(it.amount) }
                    )
                    TollChartCategory.BY_WEEK -> TollHorizontalBarSeries(
                        title = "Gasto por Semana",
                        points = report.weeklySpendSeries.takeLast(12),
                        barColor = fuelTheme.primary,
                        valueFormatter = { Formatters.formatCurrency(it.amount) }
                    )
                    TollChartCategory.BY_MONTH -> TollHorizontalBarSeries(
                        title = "Gasto por Mês",
                        points = report.monthlySpendSeries.takeLast(12),
                        barColor = fuelTheme.secondary,
                        valueFormatter = { Formatters.formatCurrency(it.amount) }
                    )
                    TollChartCategory.BY_CONCESSIONAIRE -> TollHorizontalBarSeries(
                        title = "Gasto por Concessionária",
                        points = report.spendByConcessionaire.take(10),
                        barColor = fuelTheme.primary,
                        valueFormatter = { "${Formatters.formatCurrency(it.amount)} (${it.count}x)" }
                    )
                    TollChartCategory.BY_MUNICIPALITY -> TollHorizontalBarSeries(
                        title = "Gasto por Município",
                        points = report.spendByMunicipality.take(10),
                        barColor = fuelTheme.highlight,
                        valueFormatter = { "${Formatters.formatCurrency(it.amount)} (${it.count}x)" }
                    )
                    TollChartCategory.PASSAGE_COUNT -> TollHorizontalBarSeries(
                        title = "Quantidade de Passagens por Período",
                        points = report.passageCountByPeriod.takeLast(12),
                        barColor = fuelTheme.secondary,
                        useCountAsMetric = true,
                        valueFormatter = { "${it.count} pass. (${Formatters.formatCurrency(it.amount)})" }
                    )
                    TollChartCategory.EVOLUTION -> TollEvolutionLineChart(points = report.historicalEvolutionSeries)
                    TollChartCategory.PERIOD_COMPARE -> TollPeriodComparisonCard(comparison = report.periodComparison)
                }
            }
        }
    }
}

@Composable
private fun TollHorizontalBarSeries(
    title: String,
    points: List<TollChartPoint>,
    barColor: Color,
    useCountAsMetric: Boolean = false,
    valueFormatter: (TollChartPoint) -> String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                color = TextMuted,
                fontSize = 9.5.sp
            )
        )
        if (points.isEmpty()) {
            TollChartEmptyState()
        } else {
            val maxVal = points.maxOf { if (useCountAsMetric) it.count.toDouble() else it.amount }.coerceAtLeast(1.0)
            val revealKey = remember(points, useCountAsMetric) {
                points.map { "${it.key}:${if (useCountAsMetric) it.count else it.amount}" }
            }
            points.forEachIndexed { idx, point ->
                val rawFraction = ((if (useCountAsMetric) point.count.toDouble() else point.amount) / maxVal)
                    .toFloat()
                    .coerceIn(0.04f, 1f)

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = point.label,
                            style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = valueFormatter(point),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.5.sp
                            )
                        )
                    }
                    AutovexCinematicHorizontalBar(
                        fraction = rawFraction,
                        color = barColor,
                        index = idx,
                        totalCount = points.size,
                        revealKey = revealKey,
                        height = 8.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun TollEvolutionLineChart(points: List<TollChartPoint>) {
    val fuelTheme = LocalFuelVisualTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "EVOLUÇÃO HISTÓRICA ACUMULADA",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                color = TextSecondary,
                fontSize = 9.5.sp
            )
        )
        if (points.size < 2) {
            if (points.isEmpty()) {
                TollChartEmptyState()
            } else {
                Text(
                    text = "Apenas 1 período mensal (${points.first().label}: ${Formatters.formatCurrency(points.first().amount)}). Importe mais semanas para visualizar a curva evolutiva.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                )
            }
        } else {
            val cinematicPoints = remember(points) {
                points.map {
                    CinematicPoint(
                        label = it.label,
                        value = it.cumulativeAmount,
                        subtitle = "${it.count} passagem(ns) • ${Formatters.formatCurrency(it.amount)} no mês"
                    )
                }
            }
            AutovexCinematicLineChart(
                points = cinematicPoints,
                accentColor = fuelTheme.primary,
                valueFormatter = { Formatters.formatCurrency(it) },
                height = 140.dp,
                showAxes = true,
                interactiveTooltip = true
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${points.first().label}: ${Formatters.formatCurrency(points.first().cumulativeAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                )
                Text(
                    text = "${points.last().label}: ${Formatters.formatCurrency(points.last().cumulativeAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                )
            }
        }
    }
}

@Composable
private fun TollPeriodComparisonCard(comparison: TollPeriodComparisonReport?) {
    if (comparison == null) {
        TollChartEmptyState()
        return
    }
    val fuelTheme = LocalFuelVisualTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = comparison.comparisonTitle.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TollKpiBox(
                label = "Período Atual",
                value = "${Formatters.formatCurrency(comparison.currentAmount)} (${comparison.currentCount}x)",
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
            TollKpiBox(
                label = "Período Anterior",
                value = if (comparison.previousHasData) {
                    "${Formatters.formatCurrency(comparison.previousAmount)} (${comparison.previousCount}x)"
                } else {
                    "Sem registros"
                },
                accent = TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }
        if (comparison.previousHasData) {
            val pctLabel = comparison.deltaPercent?.let { " (${Formatters.formatSignedPercent(it)})" }.orEmpty()
            Text(
                text = "Variação: ${Formatters.formatCurrency(comparison.deltaAmount)}$pctLabel • ${comparison.deltaCount} passagem(ns)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        }
    }
}

@Composable
private fun TollChartEmptyState() {
    val fuelTheme = LocalFuelVisualTheme.current
    Surface(
        color = blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.65f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, fuelTheme.primary.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("toll_chart_empty_state")
    ) {
        Text(
            text = "Sem dados reais neste recorte para gerar o gráfico.",
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp),
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
internal fun TollFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .autovexPressScale(interactionSource)
            .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
            .opticalLiquidGlassChip(
                isSelected = selected,
                accentColor = accent,
                cornerRadius = 14.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent.copy(alpha = 0.45f)),
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Color.White else TextSecondary,
                fontSize = 10.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
