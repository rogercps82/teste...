package com.example.features.charts

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartPeriodFilter
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsSectionTab
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.features.fuel.FuelStatsByTypeSection
import com.example.features.fuel.RefuelTemporalFrequencySection
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.DynamicFuelThemeStrip
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.rememberAnimatedFuelTheme

@Composable
fun ChartsScreen(
    uiState: ChartsUiState,
    onSelectPeriodFilter: (ChartPeriodFilter) -> Unit,
    onSelectCustomRange: (startMs: Long, endMs: Long) -> Unit,
    onNavigateBack: () -> Unit,
    onSelectSection: (ChartsSectionTab) -> Unit = {},
    onSelectFuelFilter: (String) -> Unit = {},
    onSelectStationFilter: (String) -> Unit = {},
    onClearCombinedFilters: () -> Unit = {},
    onToggleComparisonFuel: (String) -> Unit = {},
    onSelectIndividualFuel: (String) -> Unit = {},
    onSelectStationSectionFuel: (String) -> Unit = {},
    onSelectPeriodSectionFuel: (String) -> Unit = {},
    onSelectPeriodCompareTargets: (ChartPeriodFilter, ChartPeriodFilter) -> Unit = { _, _ -> },
    onNavigateToGeneralReport: () -> Unit = {},
    onOpenFilteredFuelHistory: (
        fuelFilter: String,
        periodFilter: FuelPeriodFilter,
        customStartMs: Long?,
        customEndMs: Long?,
        periodLabel: String?
    ) -> Unit = { _, _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val globalFuelTheme = LocalFuelVisualTheme.current
    val chartsFuelTheme = if (!ChartsAdvancedAnalytics.isAllFilter(uiState.selectedFuelFilter)) {
        rememberAnimatedFuelTheme(FuelVisualTheme.fromFuelName(uiState.selectedFuelFilter))
    } else {
        globalFuelTheme
    }

    CompositionLocalProvider(LocalFuelVisualTheme provides chartsFuelTheme) {
    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("charts_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChartsHeaderPanel(
                title = if (!ChartsAdvancedAnalytics.isAllFilter(uiState.selectedFuelFilter)) {
                    "GRÁFICOS • ${uiState.selectedFuelFilter.uppercase()}"
                } else {
                    "GRÁFICOS & RENTABILIDADE"
                },
                subtitle = "${uiState.vehicle?.let { "${it.brand} ${it.model}" } ?: "Veículo AUTOVEX"} • ${uiState.selectedSection.label} • ${uiState.selectedFilter.label}",
                fuelTheme = chartsFuelTheme,
                onNavigateBack = onNavigateBack
            )

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "CONSOLIDANDO GRÁFICOS",
                    subtitle = "Processando ciclos homogêneos, postos e custos reais...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    ChartsSectionSelectorRow(
                        selectedSection = uiState.selectedSection,
                        accentColor = chartsFuelTheme.primary,
                        onSelectSection = onSelectSection
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .testTag("charts_scroll_container"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    item {
                        ChartsCombinedFilterBar(
                            uiState = uiState,
                            onSelectFilter = onSelectPeriodFilter,
                            onSelectFuelFilter = onSelectFuelFilter,
                            onSelectStationFilter = onSelectStationFilter,
                            onClearCombinedFilters = onClearCombinedFilters,
                            onPickStartDate = { showStartDatePicker = true },
                            onPickEndDate = { showEndDatePicker = true }
                        )
                    }

                    item {
                        AutovexRaisedButton(
                            onClick = onNavigateToGeneralReport,
                            accentColor = chartsFuelTheme.primary,
                            cutCornerSize = 7.dp,
                            extrudeX = 3.5.dp,
                            extrudeY = 4.5.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "btn_charts_open_general_report"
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
                                            text = "RELATÓRIO GERAL DE DESEMPENHO",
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
                                            text = "Consumo, custo real/km, manutenção, eficiência e comparação entre períodos",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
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

                    when (uiState.selectedSection) {
                        ChartsSectionTab.VISAO_GERAL -> {
                            item {
                                PeriodSummaryStrip(
                                    uiState = uiState,
                                    fuelTheme = chartsFuelTheme
                                )
                            }
                            item(key = "charts_fuel_stats_by_type") {
                                FuelStatsByTypeSection(
                                    report = uiState.refuelStats,
                                    activeFuelFilter = FuelRefuelStatsEngine.FILTER_ALL,
                                    onSelectFuelCategory = { fuelFilter ->
                                        val mappedPeriod = FuelRefuelStatsEngine.mapChartPeriodToFuelPeriod(uiState.selectedFilter)
                                        val needsExactCustomBounds = uiState.selectedFilter == ChartPeriodFilter.LAST_7_DAYS ||
                                            uiState.selectedFilter == ChartPeriodFilter.CUSTOM
                                        onOpenFilteredFuelHistory(
                                            fuelFilter,
                                            mappedPeriod,
                                            if (needsExactCustomBounds) uiState.report.dateRange.startMs else null,
                                            if (needsExactCustomBounds) uiState.report.dateRange.endMs else null,
                                            if (needsExactCustomBounds) uiState.selectedFilter.label else null
                                        )
                                    },
                                    sectionTestTag = "charts_fuel_stats_by_type_section"
                                )
                            }
                            item(key = "charts_refuel_temporal_frequency") {
                                RefuelTemporalFrequencySection(
                                    report = uiState.refuelFrequency,
                                    sectionTestTag = "charts_refuel_temporal_frequency_section"
                                )
                            }
                            if (uiState.report.excludedMixedFuelCyclesCount > 0 || uiState.report.excludedMixedStationCyclesCount > 0) {
                                item {
                                    MixedCyclesFilterBanner(
                                        excludedFuel = uiState.report.excludedMixedFuelCyclesCount,
                                        excludedStation = uiState.report.excludedMixedStationCyclesCount
                                    )
                                }
                            }
                            item {
                                LineChartPanel(
                                    title = "EVOLUÇÃO DO CONSUMO MÉDIO (KM/L)",
                                    subtitle = "Exclusivo de ciclos completos homogêneos no recorte",
                                    icon = Icons.Filled.Speed,
                                    accentColor = chartsFuelTheme.primary,
                                    points = uiState.report.consumptionKmLPoints,
                                    valueFormatter = { "${Formatters.formatNumber(it, 1)} km/L" },
                                    legendText = "Consumo real (km/L) por ciclo concluído",
                                    emptyMessage = "Complete ao menos 2 ciclos reais homogêneos (Tanque Cheio) neste recorte para visualizar a evolução.",
                                    testTag = "chart_consumption_kml"
                                )
                            }
                            item {
                                LineChartPanel(
                                    title = "EVOLUÇÃO DOS GASTOS COM COMBUSTÍVEL",
                                    subtitle = "Valores pagos por abastecimento no recorte selecionado",
                                    icon = Icons.Filled.LocalGasStation,
                                    accentColor = chartsFuelTheme.primary,
                                    points = uiState.report.fuelSpendPoints,
                                    valueFormatter = { Formatters.formatCurrency(it) },
                                    legendText = "Total por abastecimento (R$)",
                                    emptyMessage = "Dados insuficientes neste recorte (mínimo 2 abastecimentos).",
                                    testTag = "chart_fuel_spend"
                                )
                            }
                            item {
                                LineChartPanel(
                                    title = "EVOLUÇÃO DO PREÇO POR LITRO",
                                    subtitle = "Variação real do valor pago por litro",
                                    icon = Icons.AutoMirrored.Filled.ShowChart,
                                    accentColor = chartsFuelTheme.primary,
                                    points = uiState.report.pricePerLiterPoints,
                                    valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}/L" },
                                    legendText = "Preço unitário por litro (R$/L)",
                                    emptyMessage = "Dados insuficientes neste recorte (mínimo 2 abastecimentos).",
                                    testTag = "chart_price_per_liter"
                                )
                            }
                            item {
                                LineChartPanel(
                                    title = "EVOLUÇÃO DO CUSTO POR QUILÔMETRO",
                                    subtitle = "Custo real de combustível por km em ciclos completos",
                                    icon = Icons.Filled.Speed,
                                    accentColor = chartsFuelTheme.primary,
                                    points = uiState.report.costPerKmPoints,
                                    valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}/km" },
                                    legendText = "Custo por km rodado (R$/km)",
                                    emptyMessage = "Complete ao menos 2 ciclos reais homogêneos neste recorte para comparar o custo por km.",
                                    testTag = "chart_cost_per_km"
                                )
                            }
                            item {
                                MonthlyComparisonChartPanel(
                                    points = uiState.report.monthlyComparisonPoints,
                                    testTag = "chart_monthly_comparison"
                                )
                            }
                            item {
                                BarSeriesChartPanel(
                                    title = "GASTOS COM MANUTENÇÃO",
                                    subtitle = "Despesas reais registradas com serviços e revisões",
                                    icon = Icons.Filled.Build,
                                    accentColor = chartsFuelTheme.primary,
                                    points = uiState.report.maintenanceSpendPoints,
                                    valueFormatter = { Formatters.formatCurrency(it) },
                                    legendText = "Valor pago por manutenção (R$)",
                                    emptyMessage = "Nenhuma manutenção com valor registrado neste período.",
                                    testTag = "chart_maintenance_spend"
                                )
                            }
                        }

                        ChartsSectionTab.COMPARATIVO -> {
                            fuelComparisonSectionItems(
                                uiState = uiState,
                                onToggleComparisonFuel = onToggleComparisonFuel
                            )
                        }

                        ChartsSectionTab.INDIVIDUAL -> {
                            individualFuelSectionItems(
                                uiState = uiState,
                                onSelectIndividualFuel = onSelectIndividualFuel
                            )
                        }

                        ChartsSectionTab.POSTOS -> {
                            stationPerformanceSectionItems(
                                uiState = uiState,
                                onSelectStationSectionFuel = onSelectStationSectionFuel
                            )
                        }

                        ChartsSectionTab.PERIODOS -> {
                            periodComparisonSectionItems(
                                uiState = uiState,
                                onSelectPeriodSectionFuel = onSelectPeriodSectionFuel,
                                onSelectPeriodCompareTargets = onSelectPeriodCompareTargets
                            )
                        }

                        ChartsSectionTab.RANKINGS -> {
                            bestResultsRankingsSectionItems(uiState = uiState)
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showStartDatePicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.customStartDateMs,
            onDismiss = { showStartDatePicker = false },
            onDateSelected = { selectedStart ->
                showStartDatePicker = false
                onSelectCustomRange(selectedStart, uiState.customEndDateMs)
            }
        )
    }

    if (showEndDatePicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.customEndDateMs,
            onDismiss = { showEndDatePicker = false },
            onDateSelected = { selectedEnd ->
                showEndDatePicker = false
                onSelectCustomRange(uiState.customStartDateMs, selectedEnd)
            }
        )
    }
    }
}

@Composable
private fun ChartsHeaderPanel(
    title: String,
    subtitle: String,
    fuelTheme: AnimatedFuelVisualTheme,
    onNavigateBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("charts_header_panel")
    ) {
        DynamicFuelThemeStrip(
            fuelTheme = fuelTheme,
            title = title,
            subtitle = subtitle,
            height = 104.dp,
            testTag = "charts_screen_dynamic_artwork",
            fadeTopEdge = false,
            leadingContent = {
                AutovexGlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    onClick = onNavigateBack,
                    tint = TextPrimary,
                    accentColor = fuelTheme.primary,
                    size = 42.dp,
                    testTag = "btn_back_charts"
                )
            },
            trailingContent = {
                Icon(
                    imageVector = Icons.Filled.InsertChart,
                    contentDescription = "Gráficos",
                    tint = fuelTheme.highlight,
                    modifier = Modifier.size(26.dp)
                )
            }
        )
    }
}

@Composable
private fun ChartsCombinedFilterBar(
    uiState: ChartsUiState,
    onSelectFilter: (ChartPeriodFilter) -> Unit,
    onSelectFuelFilter: (String) -> Unit,
    onSelectStationFilter: (String) -> Unit,
    onClearCombinedFilters: () -> Unit,
    onPickStartDate: () -> Unit,
    onPickEndDate: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val options = uiState.advanced.filterOptions
    val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + options.availableFuels
    val stationChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + options.availableStations
    val hasActiveSubFilters = !ChartsAdvancedAnalytics.isAllFilter(uiState.selectedFuelFilter) ||
        !ChartsAdvancedAnalytics.isAllFilter(uiState.selectedStationFilter)

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "charts_period_filter_bar"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FILTROS COMBINADOS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = TextPrimary
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${Formatters.formatShortDate(uiState.report.dateRange.startMs)} — ${Formatters.formatShortDate(uiState.report.dateRange.endMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 10.sp,
                            color = TextSecondary
                        )
                    )
                    if (hasActiveSubFilters) {
                        Row(
                            modifier = Modifier
                                .testTag("btn_clear_combined_filters")
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fuelTheme.primary.copy(alpha = 0.22f))
                                .border(1.dp, fuelTheme.highlight.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onClearCombinedFilters)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = "Limpar filtros",
                                tint = TextPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Limpar",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextPrimary)
                            )
                        }
                    }
                }
            }

            // 1. Período
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("charts_filter_chips_row")
            ) {
                items(ChartPeriodFilter.entries) { filter ->
                    FilterChipButton(
                        label = filter.label,
                        isSelected = uiState.selectedFilter == filter,
                        accentColor = fuelTheme.primary,
                        testTag = "chart_filter_${filter.name.lowercase()}",
                        onClick = { onSelectFilter(filter) }
                    )
                }
            }

            if (uiState.selectedFilter == ChartPeriodFilter.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateRangeButton(
                        label = "Data Inicial",
                        dateText = Formatters.formatShortDate(uiState.customStartDateMs),
                        onClick = onPickStartDate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_custom_start_date")
                    )
                    DateRangeButton(
                        label = "Data Final",
                        dateText = Formatters.formatShortDate(uiState.customEndDateMs),
                        onClick = onPickEndDate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_custom_end_date")
                    )
                }
            }

            // 2. Combustível
            Text(
                text = "COMBUSTÍVEL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("charts_fuel_filter_row")
            ) {
                items(fuelChoices) { fuel ->
                    val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                    val isSelected = if (isAll) {
                        ChartsAdvancedAnalytics.isAllFilter(uiState.selectedFuelFilter)
                    } else {
                        ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(uiState.selectedFuelFilter)
                    }
                    val chipAccent = if (isAll) fuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent
                    FilterChipButton(
                        label = if (isAll) "Todos" else fuel,
                        isSelected = isSelected,
                        accentColor = chipAccent,
                        testTag = "chart_fuel_filter_${ChartsUiSectionTagHelper.slug(fuel)}",
                        onClick = { onSelectFuelFilter(fuel) }
                    )
                }
            }

            // 3. Posto
            Text(
                text = "POSTO DE ABASTECIMENTO",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("charts_station_filter_row")
            ) {
                items(stationChoices) { station ->
                    val isAll = ChartsAdvancedAnalytics.isAllFilter(station)
                    val isSelected = if (isAll) {
                        ChartsAdvancedAnalytics.isAllFilter(uiState.selectedStationFilter)
                    } else {
                        ChartsAdvancedAnalytics.stationKey(station) == ChartsAdvancedAnalytics.stationKey(uiState.selectedStationFilter)
                    }
                    FilterChipButton(
                        label = if (isAll) "Todos os postos" else station,
                        isSelected = isSelected,
                        accentColor = fuelTheme.primary,
                        testTag = "chart_station_filter_${ChartsUiSectionTagHelper.slug(station)}",
                        onClick = { onSelectStationFilter(station) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartsSectionSelectorRow(
    selectedSection: ChartsSectionTab,
    accentColor: Color,
    onSelectSection: (ChartsSectionTab) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("charts_section_tabs_row")
    ) {
        items(ChartsSectionTab.entries) { section ->
            FilterChipButton(
                label = section.label,
                isSelected = selectedSection == section,
                accentColor = accentColor,
                testTag = section.testTag,
                onClick = { onSelectSection(section) }
            )
        }
    }
}

@Composable
private fun DateRangeButton(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        accentColor = fuelTheme.primary,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Icon(
                imageVector = Icons.Filled.CalendarToday,
                contentDescription = label,
                tint = TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PeriodSummaryStrip(
    uiState: ChartsUiState,
    fuelTheme: AnimatedFuelVisualTheme
) {
    val report = uiState.report
    val realKmLText = rememberAnimatedCounterText(
        targetValue = report.periodRealKmL,
        nullFallback = "--"
    ) { "${Formatters.formatNumber(it, 1)} km/L" }
    val fuelSpentText = rememberAnimatedCounterText(
        targetValue = report.periodTotalFuelSpent
    ) { Formatters.formatCurrency(it) }
    val maintSpentText = rememberAnimatedCounterText(
        targetValue = report.periodTotalMaintenanceSpent
    ) { Formatters.formatCurrency(it) }
    val avgPriceText = rememberAnimatedCounterText(
        targetValue = report.periodAvgPricePerLiter,
        nullFallback = "--"
    ) { "R$ ${Formatters.formatNumber(it, 2)}" }
    val avgCostKmText = rememberAnimatedCounterText(
        targetValue = report.periodAvgCostPerKm,
        nullFallback = "--"
    ) { "R$ ${Formatters.formatNumber(it, 2)}" }
    val totalLitersText = rememberAnimatedCounterText(
        targetValue = report.periodTotalLiters
    ) { Formatters.formatNumber(it, 1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("charts_period_summary"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryBadgeCard(
                label = "CONSUMO REAL",
                value = realKmLText,
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
            SummaryBadgeCard(
                label = "COMBUSTÍVEL",
                value = fuelSpentText,
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
            SummaryBadgeCard(
                label = "MANUTENÇÃO",
                value = maintSpentText,
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryBadgeCard(
                label = "PREÇO MÉDIO/L",
                value = avgPriceText,
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
            SummaryBadgeCard(
                label = "CUSTO / KM",
                value = avgCostKmText,
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
            SummaryBadgeCard(
                label = "VOLUME / CICLOS",
                value = "${totalLitersText}L • ${report.periodCompletedCyclesCount}c",
                accent = fuelTheme.primary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MixedCyclesFilterBanner(
    excludedFuel: Int,
    excludedStation: Int
) {
    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 6.dp,
        accentColor = Color(0xFFFF9900),
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp),
        testTag = "charts_mixed_filter_banner"
    ) {
        val parts = buildList {
            if (excludedFuel > 0) add("$excludedFuel ciclo(s) com combustível misto")
            if (excludedStation > 0) add("$excludedStation ciclo(s) com postos mistos")
        }.joinToString(" e ")
        Text(
            text = "Transparência: $parts excluído(s) do cálculo de km/L e R$/km deste filtro para não atribuir resultados mistos.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
        )
    }
}
