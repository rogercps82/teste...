package com.example.features.performance

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.features.charts.ComparisonBarDatum
import com.example.features.charts.FilterChipButton
import com.example.features.charts.HorizontalComparisonBarsPanel
import com.example.features.charts.LineChartPanel
import com.example.features.charts.SummaryBadgeCard
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.DynamicFuelThemeStrip
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.rememberAnimatedFuelTheme

@Composable
fun VehiclePerformanceScreen(
    uiState: VehiclePerformanceUiState,
    onSelectFuelFilter: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToIntelligence: () -> Unit = {},
    onNavigateToGeneralReport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val globalFuelTheme = LocalFuelVisualTheme.current
    val perfTargetTheme = if (ChartsAdvancedAnalytics.isAllFilter(uiState.report.selectedFuelFilter)) {
        globalFuelTheme.source
    } else {
        FuelVisualTheme.fromFuelName(uiState.report.selectedFuelFilter)
    }
    val perfFuelTheme = rememberAnimatedFuelTheme(perfTargetTheme)

    CompositionLocalProvider(LocalFuelVisualTheme provides perfFuelTheme) {
    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("performance_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("performance_header_panel")
            ) {
                DynamicFuelThemeStrip(
                    fuelTheme = perfFuelTheme,
                    title = "DESEMPENHO DO VEÍCULO",
                    subtitle = uiState.vehicle?.let { "${it.brand} ${it.model} • Eficiência & Rentabilidade" }
                        ?: "Eficiência & Rentabilidade Real",
                    height = 104.dp,
                    testTag = "performance_screen_dynamic_artwork",
                    fadeTopEdge = false,
                    leadingContent = {
                        AutovexGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            onClick = onNavigateBack,
                            tint = TextPrimary,
                            accentColor = perfFuelTheme.primary,
                            size = 42.dp,
                            testTag = "btn_back_performance"
                        )
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = "Desempenho",
                            tint = perfFuelTheme.highlight,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                )
            }

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "CALCULANDO EFICIÊNCIA",
                    subtitle = "Analisando ciclos fechados e rentabilidade por combustível...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val report = uiState.report
                val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + report.availableFuels

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                        .testTag("performance_scroll_container"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    item {
                        AutovexMetallicPanel(
                            cutCornerSize = 10.dp,
                            hasOrangeBottomGlow = false,
                            testTag = "performance_summary_panel"
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(fuelChoices) { fuel ->
                                        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                                        val isSelected = if (isAll) {
                                            ChartsAdvancedAnalytics.isAllFilter(report.selectedFuelFilter)
                                        } else {
                                            ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(report.selectedFuelFilter)
                                        }
                                        FilterChipButton(
                                            label = if (isAll) "Todos" else fuel,
                                            isSelected = isSelected,
                                            accentColor = if (isAll) perfFuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent,
                                            testTag = "perf_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                                            onClick = { onSelectFuelFilter(fuel) }
                                        )
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SummaryBadgeCard(
                                        label = "CONSUMO HISTÓRICO",
                                        value = report.historicalAvgKmL?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                                        accent = perfFuelTheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryBadgeCard(
                                        label = "CUSTO / KM HIST.",
                                        value = report.historicalAvgCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                                        accent = perfFuelTheme.highlight,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                AutovexInsetField(
                                    modifier = Modifier.fillMaxWidth(),
                                    cutCornerSize = 6.dp,
                                    accentColor = perfFuelTheme.primary,
                                    hasAccentSeam = true,
                                    contentPadding = PaddingValues(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "INTERPRETAÇÃO ESTATÍSTICA",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = RajdhaniFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                                color = TextPrimary
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        report.insights.forEach { insight ->
                                            Text(
                                                text = "• $insight",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    color = TextSecondary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 0. Índice de Eficiência do Veículo (por combustível, sem defeito mecânico)
                    item {
                        VehicleEfficiencySection(
                            efficiencyReport = uiState.efficiencyReport,
                            onNavigateToDiagnostic = onNavigateToIntelligence
                        )
                    }

                    item {
                        AutovexRaisedButton(
                            onClick = onNavigateToGeneralReport,
                            accentColor = perfFuelTheme.primary,
                            cutCornerSize = 7.dp,
                            extrudeX = 3.5.dp,
                            extrudeY = 4.5.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "btn_perf_open_general_report"
                        ) {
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
                                        imageVector = Icons.Filled.Assessment,
                                        contentDescription = "Relatório Geral de Desempenho",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "ABRIR RELATÓRIO GERAL DE DESEMPENHO",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = RajdhaniFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = TextPrimary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Consolidação financeira, consumo, manutenção, pedágios e comparação",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.5.sp,
                                                color = TextSecondary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ABRIR ➔",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // 1. Evolução do consumo
                    item {
                        LineChartPanel(
                            title = "1. EVOLUÇÃO DO CONSUMO (KM/L)",
                            subtitle = "Curva real entre ciclos fechados de tanque cheio",
                            icon = Icons.Filled.Speed,
                            accentColor = perfFuelTheme.primary,
                            points = report.consumptionSeries,
                            valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
                            legendText = "km/L por ciclo",
                            emptyMessage = "Complete ao menos 2 ciclos fechados (Tanque Cheio → Tanque Cheio) para traçar a evolução.",
                            testTag = "perf_chart_consumption"
                        )
                    }

                    // 2. Comparativo entre combustíveis
                    item {
                        val compBars = report.fuelComparison.metrics
                            .filter { it.costPerKm != null }
                            .map {
                                ComparisonBarDatum(
                                    label = it.fuelName,
                                    value = it.costPerKm!!,
                                    formattedValue = "R$ ${Formatters.formatNumber(it.costPerKm, 2)}/km",
                                    isHighlighted = it.isBestEconomic,
                                    subtitle = "${it.avgKmPerLiter?.let { kml -> Formatters.formatNumber(kml, 2) } ?: "--"} km/L • ${it.validCyclesCount} ciclo(s)"
                                )
                            }
                        HorizontalComparisonBarsPanel(
                            title = "2. COMPARATIVO ENTRE COMBUSTÍVEIS (R$/KM)",
                            subtitle = "Rentabilidade real medida sem regra fixa de 70%",
                            icon = Icons.AutoMirrored.Filled.CompareArrows,
                            baseColor = perfFuelTheme.secondary,
                            highlightColor = perfFuelTheme.primary,
                            bars = compBars,
                            legendLabel = "Menor R$/km",
                            emptyMessage = "Complete ciclos homogêneos para comparar combustíveis reais deste veículo.",
                            testTag = "perf_chart_fuel_compare"
                        )
                    }

                    // 3. Evolução do custo por km
                    item {
                        LineChartPanel(
                            title = "3. EVOLUÇÃO DO CUSTO POR KM (R$/KM)",
                            subtitle = "Custo real pago por quilômetro rodado em cada ciclo",
                            icon = Icons.Filled.AttachMoney,
                            accentColor = perfFuelTheme.highlight,
                            points = report.costPerKmSeries,
                            valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}" },
                            legendText = "R$/km por ciclo",
                            emptyMessage = "Complete ao menos 2 ciclos fechados para visualizar a curva de custo por km.",
                            testTag = "perf_chart_cost_km"
                        )
                    }

                    // 4. Desempenho por período
                    item {
                        val periodBars = report.periodRows
                            .filter { it.avgKmPerLiter != null }
                            .map {
                                ComparisonBarDatum(
                                    label = it.periodLabel,
                                    value = it.avgKmPerLiter!!,
                                    formattedValue = "${Formatters.formatNumber(it.avgKmPerLiter, 2)} km/L",
                                    isHighlighted = false,
                                    subtitle = "R$ ${Formatters.formatNumber(it.costPerKm ?: 0.0, 2)}/km • ${it.validCyclesCount} ciclo(s)"
                                )
                            }
                        HorizontalComparisonBarsPanel(
                            title = "4. DESEMPENHO POR PERÍODO",
                            subtitle = "Rendimento médio real nas janelas de 7, 30, 90 dias e Ano",
                            icon = Icons.Filled.CalendarToday,
                            baseColor = perfFuelTheme.secondary,
                            highlightColor = perfFuelTheme.primary,
                            bars = periodBars,
                            legendLabel = "Média do período",
                            emptyMessage = "Sem ciclos fechados disponíveis nas janelas de período.",
                            testTag = "perf_chart_periods"
                        )
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
    }
}
