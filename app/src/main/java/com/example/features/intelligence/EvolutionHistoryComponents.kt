package com.example.features.intelligence

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.ConsumptionTrendDirection
import com.example.domain.model.EvolutionCompareMode
import com.example.domain.model.EvolutionCostPerKmSummary
import com.example.domain.model.EvolutionHistoryFilter
import com.example.domain.model.EvolutionInterpretation
import com.example.domain.model.EvolutionSentiment
import com.example.domain.model.EvolutionSpendingSummary
import com.example.domain.model.FuelConsumptionEvolutionPoint
import com.example.domain.model.FuelConsumptionEvolutionSeries
import com.example.domain.model.MonthlyCostEvolutionPoint
import com.example.domain.model.PeriodEvolutionComparison
import com.example.domain.model.RealCostPeriodFilter
import com.example.domain.model.VehicleEvolutionTimelineItem
import com.example.features.charts.FilterChipButton
import com.example.features.charts.SummaryBadgeCard
import com.example.ui.animations.rememberChartRevealProgress
import com.example.ui.charts.draw3DElevatedLineRail
import com.example.ui.charts.draw3DFloorStage
import com.example.ui.charts.draw3DSphericalNode
import com.example.ui.charts.draw3DStackedColumn
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal enum class EvolutionDateTarget {
    PERIOD_A_START,
    PERIOD_A_END,
    PERIOD_B_START,
    PERIOD_B_END
}

private val ColorFuel = IndustrialOrange
private val ColorPreventive = NeonCyan
private val ColorCorrective = Color(0xFFFF5252)
private val ColorOtherServ = Color(0xFFFFB800)
private val ColorOtherFin = Color(0xFF8B9DC3)

internal fun LazyListScope.evolutionHistoryTabItems(
    uiState: VehicleIntelligenceUiState,
    onSelectEvolutionPeriod: (RealCostPeriodFilter) -> Unit,
    onPickEvolutionDate: (EvolutionDateTarget) -> Unit,
    onSelectEvolutionFuel: (String) -> Unit,
    onSelectEvolutionCompareMode: (EvolutionCompareMode) -> Unit,
    onSelectEvolutionPeriodB: (RealCostPeriodFilter) -> Unit,
    onSelectEvolutionHistoryFilter: (EvolutionHistoryFilter) -> Unit,
    onOpenFullTimeline: () -> Unit = {}
) {
    val report = uiState.evolutionHistory
    val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + report.availableFuels

    // 1. Cabeçalho & Filtros de Período / Combustível + Evolução de Odômetro
    item(key = "evo_header_controls") {
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "evolution_summary_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HISTÓRICO DE EVOLUÇÃO DO VEÍCULO",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = IndustrialOrange
                            )
                        )
                        Text(
                            text = report.periodLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = NeonCyan
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = NeonCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "OFICINA OFFLINE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = NeonCyan
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Odômetro rastreado no recorte
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBadgeCard(
                        label = "ODÔMETRO INÍCIO → FIM",
                        value = if (report.startOdometerKm != null && report.endOdometerKm != null) {
                            "${Formatters.formatNumber(report.startOdometerKm, 0)} → ${Formatters.formatNumber(report.endOdometerKm, 0)} km"
                        } else "--",
                        accent = NeonCyan,
                        modifier = Modifier.weight(1.4f)
                    )
                    SummaryBadgeCard(
                        label = "KM NO RECORTE",
                        value = "${Formatters.formatNumber(report.totalTrackedOdometerGainKm, 0)} km",
                        accent = IndustrialOrange,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "PERÍODO ANALISADO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RealCostPeriodFilter.entries) { period ->
                        FilterChipButton(
                            label = period.label,
                            isSelected = uiState.evolutionPeriodFilter == period,
                            accentColor = IndustrialOrange,
                            testTag = "evo_period_${period.name.lowercase()}",
                            onClick = { onSelectEvolutionPeriod(period) }
                        )
                    }
                }

                if (uiState.evolutionPeriodFilter == RealCostPeriodFilter.CUSTOM) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EvolutionDateChipButton(
                            label = "Início (A)",
                            dateText = Formatters.formatShortDate(uiState.evolutionCustomStartMs),
                            onClick = { onPickEvolutionDate(EvolutionDateTarget.PERIOD_A_START) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_evo_custom_a_start")
                        )
                        EvolutionDateChipButton(
                            label = "Fim (A)",
                            dateText = Formatters.formatShortDate(uiState.evolutionCustomEndMs),
                            onClick = { onPickEvolutionDate(EvolutionDateTarget.PERIOD_A_END) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_evo_custom_a_end")
                        )
                    }
                }

                if (report.availableFuels.isNotEmpty()) {
                    Text(
                        text = "COMBUSTÍVEL (SEPARAÇÃO ISOLADA)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = TextMuted
                        )
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(fuelChoices) { fuel ->
                            val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                            val selected = if (isAll) {
                                ChartsAdvancedAnalytics.isAllFilter(report.selectedFuelFilter)
                            } else {
                                ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(report.selectedFuelFilter)
                            }
                            FilterChipButton(
                                label = if (isAll) "Todos" else fuel,
                                isSelected = selected,
                                accentColor = NeonCyan,
                                testTag = "evo_fuel_${ChartsUiSectionTagHelper.slug(fuel)}",
                                onClick = { onSelectEvolutionFuel(fuel) }
                            )
                        }
                    }
                }

                if (report.excludedMixedCyclesCount > 0 || report.openPartialEntriesCount > 0) {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = NeonCyan,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Integridade de consumo: ${report.excludedMixedCyclesCount} ciclo(s) misto(s) excluído(s) e ${report.openPartialEntriesCount} parcial(is) em aberto ignorado(s).",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFB5C4D4))
                            )
                        }
                    }
                }
            }
        }
    }

    // 2. Interpretação Objetiva da Evolução
    item(key = "evo_interpretations") {
        EvolutionInterpretationsCard(interpretations = report.interpretations)
    }

    // 3. Evolução do Consumo por Combustível (sem misturar combustíveis!)
    item(key = "evo_consumption_section") {
        EvolutionConsumptionSection(seriesList = report.consumptionEvolutionByFuel)
    }

    // 4. Evolução do Custo Real por km (Etapa 6)
    item(key = "evo_cost_per_km_section") {
        EvolutionCostPerKmCard(summary = report.costPerKmSummary)
    }

    // 5. Evolução dos Gastos Mensais (Etapa 6)
    item(key = "evo_spending_section") {
        EvolutionSpendingCard(summary = report.spendingSummary)
    }

    // 6. Comparação entre Períodos
    item(key = "evo_period_comparison") {
        EvolutionPeriodComparisonCard(
            compareMode = uiState.evolutionCompareMode,
            periodBFilter = uiState.evolutionPeriodBFilter,
            customBStartMs = uiState.evolutionCompareBStartMs,
            customBEndMs = uiState.evolutionCompareBEndMs,
            comparison = report.periodComparison,
            onSelectCompareMode = onSelectEvolutionCompareMode,
            onSelectPeriodB = onSelectEvolutionPeriodB,
            onPickBStart = { onPickEvolutionDate(EvolutionDateTarget.PERIOD_B_START) },
            onPickBEnd = { onPickEvolutionDate(EvolutionDateTarget.PERIOD_B_END) }
        )
    }

    // 7. Cabeçalho + Filtros da Linha do Tempo Cronológica Integrada
    item(key = "evo_timeline_header") {
        AutovexMetallicPanel(
            cutCornerSize = 8.dp,
            hasOrangeBottomGlow = false,
            testTag = "evolution_timeline_filter_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Timeline, contentDescription = null, tint = IndustrialOrange, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LINHA DO TEMPO CRONOLÓGICA",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                    }
                    Text(
                        text = "${uiState.filteredEvolutionHistoryItems.size} evento(s)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = NeonCyan,
                            fontSize = 10.sp
                        )
                    )
                }

                AutovexRaisedButton(
                    onClick = onOpenFullTimeline,
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = IndustrialOrange,
                    cutCornerSize = 8.dp,
                    extrudeX = 3.dp,
                    extrudeY = 4.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    testTag = "btn_evo_open_smart_timeline"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Linha do Tempo Inteligente (Busca & Pedágios)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.5.sp
                            ),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ABRIR ➔",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = IndustrialOrange,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EvolutionHistoryFilter.entries) { filter ->
                        FilterChipButton(
                            label = filter.label,
                            isSelected = uiState.evolutionHistoryFilter == filter,
                            accentColor = NeonCyan,
                            testTag = "evo_hist_filter_${filter.name.lowercase()}",
                            onClick = { onSelectEvolutionHistoryFilter(filter) }
                        )
                    }
                }
            }
        }
    }

    if (uiState.filteredEvolutionHistoryItems.isEmpty()) {
        item(key = "evo_timeline_empty") {
            AutovexMetallicPanel(
                cutCornerSize = 8.dp,
                hasOrangeBottomGlow = false,
                testTag = "evolution_empty_panel"
            ) {
                Text(
                    text = "Nenhum acontecimento registrado neste filtro/período. Registre abastecimentos, manutenções ou despesas para construir o histórico cronológico.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)
                )
            }
        }
    } else {
        items(uiState.filteredEvolutionHistoryItems, key = { it.id }) { event ->
            EvolutionTimelineItemCard(event = event)
        }
    }
}

@Composable
private fun EvolutionDateChipButton(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier,
        accentColor = NeonCyan,
        cutCornerSize = 6.dp,
        extrudeX = 3.dp,
        extrudeY = 4.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TextMuted))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Icon(Icons.Filled.CalendarToday, contentDescription = label, tint = IndustrialOrange, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun EvolutionInterpretationsCard(interpretations: List<EvolutionInterpretation>) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "evo_interpretations_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Speed, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "INTERPRETAÇÃO HISTÓRICA",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }

            interpretations.forEach { item ->
                val accent = when (item.sentiment) {
                    EvolutionSentiment.POSITIVE -> StatusGreen
                    EvolutionSentiment.NEGATIVE -> Color(0xFFFF7A00)
                    EvolutionSentiment.NEUTRAL -> NeonCyan
                }
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = accent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        )
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = Color(0xFFDCE5F0))
                        )
                        Text(
                            text = item.basisNote,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EvolutionConsumptionSection(seriesList: List<FuelConsumptionEvolutionSeries>) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "evo_consumption_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, tint = IndustrialOrange, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "EVOLUÇÃO DO CONSUMO (KM/L ISOLADO)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }

            if (seriesList.isEmpty()) {
                Text(
                    text = "Complete ciclos de tanque cheio para visualizar a evolução histórica de consumo por combustível.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            } else {
                seriesList.forEachIndexed { idx, series ->
                    if (idx > 0) HorizontalDivider(color = Color(0xFF202A38))
                    val dirColor = when (series.trendDirection) {
                        ConsumptionTrendDirection.IMPROVED -> StatusGreen
                        ConsumptionTrendDirection.WORSE -> Color(0xFFFF5252)
                        ConsumptionTrendDirection.STABLE -> NeonCyan
                        ConsumptionTrendDirection.INSUFFICIENT -> Color(0xFFFFB800)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("evo_fuel_series_${ChartsUiSectionTagHelper.slug(series.fuelName)}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = series.fuelName.uppercase(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    )
                                )
                                val histStr = series.historicalAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"
                                val perStr = series.periodAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"
                                Text(
                                    text = "Média recorte: $perStr • Média histórica: $histStr (${series.validCyclesCount} ciclo(s))",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                                )
                            }
                            Surface(
                                color = dirColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(4.dp),
                                border = BorderStroke(1.dp, dirColor)
                            ) {
                                Text(
                                    text = series.trendDirection.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = dirColor
                                    ),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (series.points.size >= 2) {
                            FuelConsumptionTrendChart(
                                points = series.points,
                                historicalAvg = series.historicalAvgKmPerLiter,
                                lineColor = dirColor
                            )
                        } else {
                            Text(
                                text = "Gráfico de linha exige ao menos 2 ciclos fechados homogêneos de ${series.fuelName} no período.",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                            )
                        }

                        Text(
                            text = series.trendExplanation,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = Color(0xFFC8D5E3))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelConsumptionTrendChart(
    points: List<FuelConsumptionEvolutionPoint>,
    historicalAvg: Double?,
    lineColor: Color
) {
    val values = points.map { it.kmPerLiter }
    val allVals = values + listOfNotNull(historicalAvg)
    val minVal = (allVals.minOrNull() ?: 0.0) * 0.92
    val maxVal = ((allVals.maxOrNull() ?: 1.0) * 1.08).coerceAtLeast(minVal + 0.5)
    val range = (maxVal - minVal).coerceAtLeast(0.1)

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = points.map { "${it.label}:${it.kmPerLiter}" } + historicalAvg,
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    val cachedPath = remember { Path() }
    val cachedFill = remember { Path() }
    val cachedReveal = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF0C1118))
            .padding(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(115.dp)
        ) {
            val padX = 12f
            val padY = 12f
            val stageDepth = 7f
            val w = (size.width - 2 * padX).coerceAtLeast(1f)
            val floorY = size.height - padY
            val h = (floorY - stageDepth - padY).coerceAtLeast(1f)

            draw3DFloorStage(
                left = padX,
                top = padY,
                right = padX + w,
                bottom = floorY,
                floorDepth = stageDepth
            )

            // Linha de referência da média histórica
            if (historicalAvg != null) {
                val yAvg = padY + h - (((historicalAvg - minVal) / range).toFloat().coerceIn(0f, 1f) * h)
                drawLine(
                    color = Color(0xFF7589A3),
                    start = Offset(padX, yAvg),
                    end = Offset(padX + w, yAvg),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            val coords = points.mapIndexed { idx, p ->
                val x = if (points.size == 1) padX + w / 2f else padX + (idx.toFloat() / (points.size - 1)) * w
                val y = padY + h - (((p.kmPerLiter - minVal) / range).toFloat().coerceIn(0f, 1f) * h)
                Offset(x, y)
            }
            if (coords.isNotEmpty()) {
                val effectiveReveal = if (motionEnabled) reveal else 1f
                if (coords.size >= 2) {
                    cachedPath.reset()
                    cachedFill.reset()
                    cachedFill.moveTo(coords.first().x, floorY - stageDepth * 0.25f)
                    coords.forEachIndexed { i, pt ->
                        if (i == 0) cachedPath.moveTo(pt.x, pt.y) else cachedPath.lineTo(pt.x, pt.y)
                        cachedFill.lineTo(pt.x, pt.y)
                    }
                    cachedFill.lineTo(coords.last().x, floorY - stageDepth * 0.25f)
                    cachedFill.close()

                    val clipRight = padX + w * effectiveReveal
                    clipRect(left = 0f, top = 0f, right = clipRight.coerceAtMost(size.width), bottom = size.height) {
                        drawPath(
                            path = cachedFill,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent),
                                startY = padY,
                                endY = floorY
                            )
                        )
                    }

                    cachedMeasure.setPath(cachedPath, false)
                    val totalLen = cachedMeasure.length
                    if (totalLen > 0f) {
                        cachedReveal.reset()
                        cachedMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), cachedReveal, true)
                        draw3DElevatedLineRail(revealPath = cachedReveal, accentColor = lineColor, strokeScale = 0.92f)
                    }
                }
                coords.forEachIndexed { idx, pt ->
                    val threshold = if (coords.size <= 1) 0f else idx.toFloat() / (coords.size - 1)
                    val nodeScale = if (!motionEnabled || effectiveReveal >= 0.99f) 1f else {
                        ((effectiveReveal - threshold) / 0.14f).coerceIn(0f, 1f)
                    }
                    if (nodeScale > 0.08f) {
                        draw3DSphericalNode(center = pt, accentColor = lineColor, radius = 4.2f * nodeScale)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${points.first().label}: ${Formatters.formatNumber(points.first().kmPerLiter, 2)} km/L",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
            )
            Text(
                text = "Linha tracejada: média histórica",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = Color(0xFF7D8EA3))
            )
            Text(
                text = "${points.last().label}: ${Formatters.formatNumber(points.last().kmPerLiter, 2)} km/L",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = lineColor, fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun EvolutionCostPerKmCard(summary: EvolutionCostPerKmSummary) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "evo_cost_per_km_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "EVOLUÇÃO DO CUSTO REAL POR KM (ETAPA 6)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = IndustrialOrange
                )
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "R$/KM NO RECORTE",
                    value = summary.periodCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                    accent = IndustrialOrange,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "R$/KM ACUMULADO",
                    value = summary.accumulatedCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!summary.hasReliableCostPerKm && summary.unavailableReason != null) {
                Text(
                    text = summary.unavailableReason,
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFFD180), fontSize = 11.sp)
                )
            }

            val pts = summary.monthlyCostPerKmPoints
            if (pts.size >= 2) {
                MonthlyCostPerKmChart(points = pts)
            } else {
                Text(
                    text = "Necessários ao menos 2 meses com quilometragem confiável para exibir curva mensal de R$/km.",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                )
            }

            if (summary.highestCostMonth != null && summary.lowestCostMonth != null) {
                val hi = summary.highestCostMonth
                val lo = summary.lowestCostMonth
                Text(
                    text = "Maior R$/km: ${hi.label} (R$ ${Formatters.formatNumber(hi.monthCostPerKm ?: 0.0, 2)}/km) • Menor: ${lo.label} (R$ ${Formatters.formatNumber(lo.monthCostPerKm ?: 0.0, 2)}/km)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = Color(0xFFD6E2EE))
                )
            }

            if (summary.monthsWithoutReliableKmCount > 0) {
                Text(
                    text = "${summary.monthsWithoutReliableKmCount} mês(es) omitido(s) do gráfico por ausência de intervalo confiável de odômetro.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                )
            }

            if (summary.priceVsEfficiencyNote != null) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = summary.priceVsEfficiencyNote,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFB5C4D4))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyCostPerKmChart(points: List<MonthlyCostEvolutionPoint>) {
    val vals = points.mapNotNull { it.monthCostPerKm }
    val minV = (vals.minOrNull() ?: 0.0) * 0.85
    val maxV = ((vals.maxOrNull() ?: 1.0) * 1.15).coerceAtLeast(minV + 0.1)
    val span = (maxV - minV).coerceAtLeast(0.05)

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = points.map { "${it.label}:${it.monthCostPerKm}" },
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    val cachedPath = remember { Path() }
    val cachedFill = remember { Path() }
    val cachedReveal = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF0C1118))
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
            val padX = 12f
            val padY = 10f
            val stageDepth = 6.5f
            val w = (size.width - 2 * padX).coerceAtLeast(1f)
            val floorY = size.height - padY
            val h = (floorY - stageDepth - padY).coerceAtLeast(1f)

            draw3DFloorStage(
                left = padX,
                top = padY,
                right = padX + w,
                bottom = floorY,
                floorDepth = stageDepth
            )

            val coords = points.mapIndexed { idx, p ->
                val v = p.monthCostPerKm ?: 0.0
                val x = if (points.size == 1) padX + w / 2f else padX + (idx.toFloat() / (points.size - 1)) * w
                val y = padY + h - (((v - minV) / span).toFloat().coerceIn(0f, 1f) * h)
                Offset(x, y)
            }
            if (coords.isNotEmpty()) {
                val effectiveReveal = if (motionEnabled) reveal else 1f
                if (coords.size >= 2) {
                    cachedPath.reset()
                    cachedFill.reset()
                    cachedFill.moveTo(coords.first().x, floorY - stageDepth * 0.25f)
                    coords.forEachIndexed { idx, pt ->
                        if (idx == 0) cachedPath.moveTo(pt.x, pt.y) else cachedPath.lineTo(pt.x, pt.y)
                        cachedFill.lineTo(pt.x, pt.y)
                    }
                    cachedFill.lineTo(coords.last().x, floorY - stageDepth * 0.25f)
                    cachedFill.close()

                    val clipRight = padX + w * effectiveReveal
                    clipRect(left = 0f, top = 0f, right = clipRight.coerceAtMost(size.width), bottom = size.height) {
                        drawPath(
                            path = cachedFill,
                            brush = Brush.verticalGradient(
                                colors = listOf(IndustrialOrange.copy(alpha = 0.28f), Color.Transparent),
                                startY = padY,
                                endY = floorY
                            )
                        )
                    }

                    cachedMeasure.setPath(cachedPath, false)
                    val totalLen = cachedMeasure.length
                    if (totalLen > 0f) {
                        cachedReveal.reset()
                        cachedMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), cachedReveal, true)
                        draw3DElevatedLineRail(revealPath = cachedReveal, accentColor = IndustrialOrange, strokeScale = 0.90f)
                    }
                }
                coords.forEachIndexed { idx, pt ->
                    val threshold = if (coords.size <= 1) 0f else idx.toFloat() / (coords.size - 1)
                    val nodeScale = if (!motionEnabled || effectiveReveal >= 0.99f) 1f else {
                        ((effectiveReveal - threshold) / 0.14f).coerceIn(0f, 1f)
                    }
                    if (nodeScale > 0.08f) {
                        draw3DSphericalNode(center = pt, accentColor = NeonCyan, radius = 4.2f * nodeScale)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "${points.first().label}: R$ ${Formatters.formatNumber(points.first().monthCostPerKm ?: 0.0, 2)}/km",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
            )
            Text(
                text = "${points.last().label}: R$ ${Formatters.formatNumber(points.last().monthCostPerKm ?: 0.0, 2)}/km",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = IndustrialOrange, fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun EvolutionSpendingCard(summary: EvolutionSpendingSummary) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "evo_spending_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "EVOLUÇÃO DOS GASTOS MENSAIS (PAGOS)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = NeonCyan
                )
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "TOTAL PAGO NO RECORTE",
                    value = Formatters.formatCurrency(summary.periodTotalPaid),
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "PENDENTES SEPARADOS",
                    value = Formatters.formatCurrency(summary.periodPendingTotal),
                    accent = Color(0xFFFFB800),
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.monthlyPoints.isNotEmpty()) {
                val maxMonth = summary.monthlyPoints.maxOf { it.totalPaid }.coerceAtLeast(1.0)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0C1118))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val visibleMonths = summary.monthlyPoints.takeLast(8)
                    val motionEnabled = LocalMotionEnabled.current
                    val spendReveal = rememberChartRevealProgress(
                        revealKey = visibleMonths.map { "${it.label}:${it.totalPaid}" },
                        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
                    )
                    Canvas(modifier = Modifier.fillMaxWidth().height(108.dp)) {
                        val depthX = 5.5f
                        val depthY = 4.5f
                        val leftPad = 8f
                        val rightPad = 8f + depthX
                        val topPad = 6f + depthY
                        val bottomPad = 8f
                        val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                        val bottom = size.height - bottomPad

                        draw3DFloorStage(
                            left = leftPad,
                            top = topPad - depthY * 0.4f,
                            right = size.width - rightPad + depthX,
                            bottom = bottom,
                            floorDepth = 6.5f
                        )

                        val barCount = visibleMonths.size.coerceAtLeast(1)
                        val slotW = usableW / barCount
                        val barW = (slotW * 0.50f).coerceAtLeast(7f)
                        val effectiveReveal = if (motionEnabled) spendReveal else 1f
                        visibleMonths.forEachIndexed { idx, m ->
                            val x = leftPad + idx * slotW + (slotW - barW - depthX * 0.4f) / 2f
                            val delayStart = if (barCount <= 1) 0f else (idx.toFloat() / (barCount - 1)) * 0.35f
                            val barScale = if (!motionEnabled || effectiveReveal >= 0.999f) 1f else {
                                ((effectiveReveal - delayStart) / (1f - delayStart).coerceAtLeast(0.35f)).coerceIn(0f, 1f)
                            }
                            val segments = listOf(
                                m.fuelPaid to ColorFuel,
                                m.preventiveMaintenancePaid to ColorPreventive,
                                m.correctiveMaintenancePaid to ColorCorrective,
                                m.otherServicesMaintenancePaid to ColorOtherServ,
                                m.otherManualPaid to ColorOtherFin
                            )
                            draw3DStackedColumn(
                                left = x,
                                barW = barW,
                                baseBottom = bottom,
                                minTop = topPad,
                                usableH = usableH,
                                segments = segments,
                                maxBar = maxMonth,
                                barScale = barScale,
                                depthX = depthX,
                                depthY = depthY
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        visibleMonths.forEach { m ->
                            Text(
                                text = m.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, color = TextMuted)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LegendDot(ColorFuel, "Comb.")
                        LegendDot(ColorPreventive, "Prev.")
                        LegendDot(ColorCorrective, "Corret.")
                        LegendDot(ColorOtherServ, "Serv.")
                        LegendDot(ColorOtherFin, "Outras")
                    }
                }
            } else {
                Text(
                    text = "Nenhum gasto pago registrado neste recorte.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            }

            if (summary.highestSpendMonth != null) {
                val hi = summary.highestSpendMonth
                val lowNote = summary.lowestSpendMonth?.let { " • Menor: ${it.label} (${Formatters.formatCurrency(it.totalPaid)})" } ?: ""
                Text(
                    text = "Maior despesa mensal: ${hi.label} (${Formatters.formatCurrency(hi.totalPaid)})$lowNote",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = Color(0xFFDCE5F0))
                )
            }

            if (summary.categorySlices.isNotEmpty()) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        summary.categorySlices.forEach { slice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${slice.label} (${slice.entriesCount})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                                )
                                Text(
                                    text = "${Formatters.formatCurrency(slice.amount)} (${Formatters.formatNumber(slice.sharePercent, 1)}%)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = TextPrimary
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            if (summary.linkedMirrorsExcludedCount > 0 || summary.periodPendingCount > 0) {
                Text(
                    text = "Sem dupla contagem (${summary.linkedMirrorsExcludedCount} espelho(s) de manutenção filtrado(s)) • ${summary.periodPendingCount} pendente(s) fora do total pago.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, color = TextSecondary))
    }
}

@Composable
private fun EvolutionPeriodComparisonCard(
    compareMode: EvolutionCompareMode,
    periodBFilter: RealCostPeriodFilter,
    customBStartMs: Long,
    customBEndMs: Long,
    comparison: PeriodEvolutionComparison?,
    onSelectCompareMode: (EvolutionCompareMode) -> Unit,
    onSelectPeriodB: (RealCostPeriodFilter) -> Unit,
    onPickBStart: () -> Unit,
    onPickBEnd: () -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "evo_comparison_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = IndustrialOrange, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "COMPARAÇÃO ENTRE PERÍODOS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EvolutionCompareMode.entries) { mode ->
                    FilterChipButton(
                        label = mode.label,
                        isSelected = compareMode == mode,
                        accentColor = IndustrialOrange,
                        testTag = "evo_cmp_mode_${mode.name.lowercase()}",
                        onClick = { onSelectCompareMode(mode) }
                    )
                }
            }

            if (compareMode == EvolutionCompareMode.CUSTOM_PAIR) {
                Text(
                    text = "PERÍODO B DE REFERÊNCIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RealCostPeriodFilter.entries) { p ->
                        FilterChipButton(
                            label = p.label,
                            isSelected = periodBFilter == p,
                            accentColor = NeonCyan,
                            testTag = "evo_period_b_${p.name.lowercase()}",
                            onClick = { onSelectPeriodB(p) }
                        )
                    }
                }
                if (periodBFilter == RealCostPeriodFilter.CUSTOM) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EvolutionDateChipButton(
                            label = "Início (B)",
                            dateText = Formatters.formatShortDate(customBStartMs),
                            onClick = onPickBStart,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_evo_custom_b_start")
                        )
                        EvolutionDateChipButton(
                            label = "Fim (B)",
                            dateText = Formatters.formatShortDate(customBEndMs),
                            onClick = onPickBEnd,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_evo_custom_b_end")
                        )
                    }
                }
            }

            if (comparison == null) {
                Text(
                    text = "Selecione os períodos para visualizar o comparativo detalhado.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            } else {
                Text(
                    text = comparison.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan
                    )
                )
                Text(
                    text = "A: ${comparison.periodALabel}\nB: ${comparison.periodBLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                )

                comparison.compatibilityNotes.forEach { note ->
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = Color(0xFFFFB800),
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFFFB800), modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = note, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFFFD180)))
                        }
                    }
                }

                // Métricas gerais A vs B
                ComparisonMetricRow(
                    label = "Gasto pago total",
                    valueA = Formatters.formatCurrency(comparison.periodAPaidTotal),
                    valueB = Formatters.formatCurrency(comparison.periodBPaidTotal),
                    deltaPct = comparison.spendDeltaPercent
                )
                ComparisonMetricRow(
                    label = "Custo real / km",
                    valueA = comparison.periodACostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                    valueB = comparison.periodBCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                    deltaPct = comparison.costPerKmDeltaPercent
                )
                ComparisonMetricRow(
                    label = "Distância percorrida",
                    valueA = "${Formatters.formatNumber(comparison.periodADrivenKm, 0)} km",
                    valueB = "${Formatters.formatNumber(comparison.periodBDrivenKm, 0)} km",
                    deltaPct = comparison.drivenKmDeltaPercent
                )
                ComparisonMetricRow(
                    label = "Ciclos completos",
                    valueA = "${comparison.periodACompletedCycles} ciclo(s)",
                    valueB = "${comparison.periodBCompletedCycles} ciclo(s)",
                    deltaPct = null
                )

                if (comparison.fuelComparisons.isNotEmpty()) {
                    HorizontalDivider(color = Color(0xFF202A38))
                    Text(
                        text = "CONSUMO POR COMBUSTÍVEL (A vs B)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = IndustrialOrange
                        )
                    )
                    comparison.fuelComparisons.forEach { fc ->
                        ComparisonMetricRow(
                            label = "${fc.fuelName} (${fc.periodACyclesCount}c vs ${fc.periodBCyclesCount}c)",
                            valueA = fc.periodAAvgKmL?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                            valueB = fc.periodBAvgKmL?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                            deltaPct = fc.deltaPercent
                        )
                        if (!fc.isComparable) {
                            Text(
                                text = fc.note,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TextMuted)
                            )
                        }
                    }
                }

                if (comparison.categoryDeltas.isNotEmpty()) {
                    HorizontalDivider(color = Color(0xFF202A38))
                    Text(
                        text = "GASTOS PAGOS POR CATEGORIA (A vs B)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = NeonCyan
                        )
                    )
                    comparison.categoryDeltas.forEach { cd ->
                        ComparisonMetricRow(
                            label = cd.label,
                            valueA = Formatters.formatCurrency(cd.periodAAmount),
                            valueB = Formatters.formatCurrency(cd.periodBAmount),
                            deltaPct = cd.deltaPercent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonMetricRow(
    label: String,
    valueA: String,
    valueB: String,
    deltaPct: Double?
) {
    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 4.dp,
        accentColor = if (deltaPct != null) NeonCyan else Color(0xFF56677B),
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.3f)) {
                Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary))
                Text(
                    text = "A: $valueA  •  B: $valueB",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
            val deltaText = deltaPct?.let { Formatters.formatSignedPercent(it) } ?: "--"
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.5.sp,
                    color = if (deltaPct != null) NeonCyan else TextMuted
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun EvolutionTimelineItemCard(event: VehicleEvolutionTimelineItem) {
    val accent = when (event.sentiment) {
        EvolutionSentiment.POSITIVE -> StatusGreen
        EvolutionSentiment.NEGATIVE -> Color(0xFFFF7A00)
        EvolutionSentiment.NEUTRAL -> NeonCyan
    }
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "evo_event_${event.id}"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${Formatters.formatShortDate(event.timestamp)} • ${event.type.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = accent
                        )
                    )
                    event.statusBadge?.let { badge ->
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(3.dp),
                            border = BorderStroke(0.5.dp, accent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 8.5.sp,
                                    color = accent
                                ),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 12.5.sp
                    )
                )
                val odoStr = event.odometerKm?.let { odo ->
                    val gain = event.deltaFromStartKm?.takeIf { it > 0.0 }?.let { " (+${Formatters.formatNumber(it, 0)} km)" } ?: ""
                    "${Formatters.formatNumber(odo, 0)} km$gain • "
                } ?: ""
                Text(
                    text = "$odoStr${event.description}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = event.metricValue,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = accent
                )
            )
        }
    }
}
