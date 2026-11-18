package com.example.features.trips

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripChartBarItem
import com.example.domain.model.TripChartsBundle
import com.example.domain.model.TripEnrichedItem
import com.example.domain.model.TripFilterState
import com.example.domain.model.TripFinancialStatusFilter
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.TripPurposeFilter
import com.example.domain.model.TripTollFilter
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.charts.AutovexCinematicDonutChart
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.CinematicDonutSegment
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalMotionEnabled

@Composable
fun TripCombinedFilterBar(
    filterState: TripFilterState,
    showSearch: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectPeriod: (TripPeriodFilter) -> Unit,
    onSelectPurpose: (TripPurposeFilter) -> Unit,
    onSelectFinancialStatus: (TripFinancialStatusFilter) -> Unit,
    onSelectTollFilter: (TripTollFilter) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "trip_combined_filter_bar"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showSearch) {
                AutovexInsetSearchField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Buscar por origem, destino, cidade ou nota",
                    testTag = "input_trip_search",
                    clearButtonTestTag = "btn_trip_clear_search"
                )
            }

        // Períodos
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                TripPeriodFilter.ALL,
                TripPeriodFilter.DAY,
                TripPeriodFilter.WEEK,
                TripPeriodFilter.MONTH,
                TripPeriodFilter.YEAR
            ).forEach { period ->
                FilterPill(
                    label = period.label,
                    selected = filterState.period == period,
                    accent = Color(0xFFFF7A00),
                    onClick = { onSelectPeriod(period) },
                    testTag = "filter_period_${period.name.lowercase()}"
                )
            }
        }

        // Finalidade + Status + Pedágio + Limpar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TripPurposeFilter.entries.forEach { purpose ->
                FilterPill(
                    label = purpose.label,
                    selected = filterState.purpose == purpose,
                    accent = Color(0xFF00E5FF),
                    onClick = { onSelectPurpose(purpose) },
                    testTag = "filter_purpose_${purpose.name.lowercase()}"
                )
            }
            listOf(
                TripFinancialStatusFilter.ALL,
                TripFinancialStatusFilter.RECEBIDA,
                TripFinancialStatusFilter.PARCIALMENTE_RECEBIDA,
                TripFinancialStatusFilter.PENDENTE
            ).forEach { fin ->
                FilterPill(
                    label = fin.label,
                    selected = filterState.financialStatus == fin,
                    accent = Color(0xFF4CAF50),
                    onClick = { onSelectFinancialStatus(fin) },
                    testTag = "filter_fin_${fin.name.lowercase()}"
                )
            }
            TripTollFilter.entries.forEach { toll ->
                FilterPill(
                    label = toll.label,
                    selected = filterState.tollFilter == toll,
                    accent = Color(0xFFFFB300),
                    onClick = { onSelectTollFilter(toll) },
                    testTag = "filter_toll_${toll.name.lowercase()}"
                )
            }
            if (filterState.hasActiveFilters) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFF5252).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color(0xFFFF5252)),
                    modifier = Modifier
                        .clickable(onClick = onClearFilters)
                        .testTag("btn_clear_trip_filters")
                ) {
                    Text(
                        text = "Limpar filtros",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF131922),
        animationSpec = if (motionEnabled) tween(AutovexMotionTokens.CHIP_STATE_MS) else snap(),
        label = "trip_pill_bg"
    )
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, if (selected) accent else Color(0xFF283444)),
        modifier = Modifier
            .autovexPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent.copy(alpha = 0.45f)),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else Color(0xFFA9B9CA),
                fontSize = 10.sp
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun TripChartsSection(
    uiState: TripUiState,
    onSelectChartBar: (TripChartBarItem?) -> Unit,
    onOpenTripDetail: (TripEnrichedItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val bundle = uiState.chartsBundle ?: return
    val enrichedById = remember(uiState.enrichedTrips) { uiState.enrichedTrips.associateBy { it.trip.id } }
    var selectedGroupIndex by remember { mutableStateOf(0) }

    val groupTabs = listOf(
        "1. KM & Trechos",
        "2. Cidades",
        "3. Rotas",
        "4. Operacional",
        "5. Financeiro",
        "6. Comparativos"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("section_trip_charts"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val motionEnabled = LocalMotionEnabled.current
        // Navegação rápida dos 6 grupos analíticos
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            groupTabs.forEachIndexed { idx, title ->
                val active = selectedGroupIndex == idx
                val tabInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp),
                    color = if (active) Color(0xFF00E5FF) else Color(0xFF141B24),
                    border = BorderStroke(1.dp, if (active) Color(0xFF00E5FF) else Color(0xFF2A3848)),
                    modifier = Modifier
                        .autovexPressScale(tabInteraction)
                        .clickable(
                            interactionSource = tabInteraction,
                            indication = ripple(color = Color(0xFF00E5FF).copy(alpha = 0.4f))
                        ) { selectedGroupIndex = idx }
                        .testTag("chip_chart_group_$idx")
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.Black else Color(0xFFB7C5D6),
                            fontSize = 10.sp
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Transição inteligente entre os 6 grupos analíticos
        AnimatedContent(
            targetState = selectedGroupIndex,
            transitionSpec = {
                if (motionEnabled) {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                } else {
                    EnterTransition.None togetherWith ExitTransition.None
                }
            },
            label = "trip_chart_group_transition"
        ) { groupIndex ->
            when (groupIndex) {
                0 -> Group1KmAndTripsCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                1 -> Group2CitiesCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                2 -> Group3RoutesCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                3 -> Group4OperationalCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                4 -> Group5FinancialCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                5 -> Group6ComparisonsCard(bundle)
            }
        }

        // Painel interativo de detalhamento do item clicado no gráfico -> abre deslocamentos correspondentes
        uiState.selectedChartDetailBar?.let { bar ->
            val contributing = bar.tripIds.mapNotNull { enrichedById[it] }
            AutovexMetallicPanel(
                modifier = Modifier.fillMaxWidth(),
                hasOrangeBottomGlow = true,
                testTag = "panel_chart_bar_detail"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "SELEÇÃO: ${bar.label.uppercase()}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFF00E5FF))
                        )
                        TextButton(onClick = { onSelectChartBar(null) }) {
                            Text("FECHAR", fontSize = 10.sp, color = Color(0xFF9EAEC2))
                        }
                    }
                    if (bar.subtitle.isNotBlank()) {
                        Text(bar.subtitle, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFDCE6F2)))
                    }
                    Text(
                        text = "${contributing.size} deslocamento(s) vinculado(s) — toque para ver detalhes:",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8))
                    )
                    contributing.take(8).forEach { item ->
                        AutovexInsetField(
                            cutCornerSize = 0.dp,
                            cornerRadius = 6.dp,
                            contentPadding = PaddingValues(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTripDetail(item) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${Formatters.formatShortDate(item.trip.startTimestamp)} • ${item.originCity} ➔ ${item.destinationCity}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontSize = 11.sp),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${Formatters.formatNumber(item.distanceKm, 1)} km",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = Color(0xFFFF9900)),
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
private fun Group1KmAndTripsCard(
    bundle: TripChartsBundle,
    selected: TripChartBarItem?,
    onSelect: (TripChartBarItem) -> Unit
) {
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_km_trips") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.BarChart, contentDescription = null, tint = Color(0xFFFF7A00), modifier = Modifier.size(16.dp))
                Text("1. QUILOMETRAGEM E DESLOCAMENTOS", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFFFF9900)))
            }

            // Donut Cinematográfico + Split Profissional vs Pessoal
            val totalKmText = rememberAnimatedCounterText(bundle.totalKm) { Formatters.formatNumber(it, 1) }
            val workKmText = rememberAnimatedCounterText(bundle.workKm) { Formatters.formatNumber(it, 1) }
            val personalKmText = rememberAnimatedCounterText(bundle.personalKm) { Formatters.formatNumber(it, 1) }
            val donutSegments = remember(bundle.workKm, bundle.personalKm) {
                listOf(
                    CinematicDonutSegment("work", "Profissional", bundle.workKm.coerceAtLeast(0.0), Color(0xFFFF7A00)),
                    CinematicDonutSegment("personal", "Pessoal", bundle.personalKm.coerceAtLeast(0.0), Color(0xFF00E5FF))
                )
            }
            var selectedSplitKey by remember { mutableStateOf<String?>(null) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexCinematicDonutChart(
                    segments = donutSegments,
                    size = 76.dp,
                    strokeWidth = 11.dp,
                    selectedKey = selectedSplitKey,
                    onSegmentTap = { seg ->
                        selectedSplitKey = if (selectedSplitKey == seg.key) null else seg.key
                    },
                    centerContent = {
                        Text(
                            text = "${bundle.totalTrips}x",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp,
                                color = Color(0xFFF1F5FA)
                            )
                        )
                    }
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$totalKmText km totais (${bundle.totalTrips} viag.)", style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFFF1F5FA)))
                    Text("• Profissional: $workKmText km", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFF7A00), fontWeight = if (selectedSplitKey == "work") FontWeight.Black else FontWeight.Normal))
                    Text("• Pessoal: $personalKmText km", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF00E5FF), fontWeight = if (selectedSplitKey == "personal") FontWeight.Black else FontWeight.Normal))
                }
            }

            if (bundle.kmByDayOrMonthBars.isEmpty()) {
                EmptyChartNotice("Nenhum deslocamento concluído no período para o gráfico diário.")
            } else {
                InteractiveHorizontalBarList(
                    items = bundle.kmByDayOrMonthBars,
                    selectedKey = selected?.key,
                    barColor = Color(0xFFFF7A00),
                    valueFormatter = { "${Formatters.formatNumber(it.value, 1)} km" },
                    onBarClick = onSelect
                )
            }
        }
    }
}

@Composable
private fun Group2CitiesCard(
    bundle: TripChartsBundle,
    selected: TripChartBarItem?,
    onSelect: (TripChartBarItem) -> Unit
) {
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_cities") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.LocationCity, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                Text("2. CIDADES ATENDIDAS (NORMALIZADAS)", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFF00E5FF)))
            }
            if (bundle.citiesBars.isEmpty()) {
                EmptyChartNotice("Sem destinos concluídos para ranquear cidades atendidas.")
            } else {
                InteractiveHorizontalBarList(
                    items = bundle.citiesBars.take(10),
                    selectedKey = selected?.key,
                    barColor = Color(0xFF00E5FF),
                    valueFormatter = { "${it.count}x • ${Formatters.formatNumber(it.value, 0)} km" },
                    onBarClick = onSelect
                )
            }
        }
    }
}

@Composable
private fun Group3RoutesCard(
    bundle: TripChartsBundle,
    selected: TripChartBarItem?,
    onSelect: (TripChartBarItem) -> Unit
) {
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_routes") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Route, contentDescription = null, tint = Color(0xFFFF9900), modifier = Modifier.size(16.dp))
                Text("3. ROTAS E TRAJETOS", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFFFF9900)))
            }
            val estNote = bundle.estimatedFuelCostPerKm?.let {
                "Combustível por rota é estimativa baseada no histórico (${Formatters.formatCurrency(it)}/km, pedágios excluídos)."
            } ?: "Estimativa de combustível indisponível (necessário ao menos 2 abastecimentos)."
            Text(estNote, style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp))

            if (bundle.routesBars.isEmpty()) {
                EmptyChartNotice("Sem trajetos concluídos nos filtros selecionados.")
            } else {
                InteractiveHorizontalBarList(
                    items = bundle.routesBars.take(10),
                    selectedKey = selected?.key,
                    barColor = Color(0xFFFF9900),
                    valueFormatter = { "${Formatters.formatNumber(it.value, 1)} km" },
                    onBarClick = onSelect
                )
            }
        }
    }
}

@Composable
private fun Group4OperationalCard(
    bundle: TripChartsBundle,
    selected: TripChartBarItem?,
    onSelect: (TripChartBarItem) -> Unit
) {
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_operational") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(16.dp))
                Text("4. DESEMPENHO OPERACIONAL", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFF4CAF50)))
            }
            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 8.dp,
                accentColor = Color(0xFF4CAF50),
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Calculado apenas sobre durações reais registradas (sem tempo parado simulado).",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp)
                    )
                    TripDetailLine("Duração Média:", bundle.avgDurationMinutes?.let { TripAnalyticsEngine.formatDuration(it.toLong()) } ?: "—")
                    TripDetailLine("Menor / Maior Duração:", if (bundle.shortestDurationMinutes != null && bundle.longestDurationMinutes != null) "${TripAnalyticsEngine.formatDuration(bundle.shortestDurationMinutes)} / ${TripAnalyticsEngine.formatDuration(bundle.longestDurationMinutes)}" else "—")
                    TripDetailLine("Velocidade Média Registrada:", bundle.avgRecordedSpeedKmh?.let { "${Formatters.formatNumber(it, 1)} km/h" } ?: "—")
                }
            }

            InteractiveHorizontalBarList(
                items = bundle.timeWindowBars,
                selectedKey = selected?.key,
                barColor = Color(0xFF4CAF50),
                valueFormatter = { "${it.count} viag." },
                onBarClick = onSelect
            )
        }
    }
}

@Composable
private fun Group5FinancialCard(
    bundle: TripChartsBundle,
    selected: TripChartBarItem?,
    onSelect: (TripChartBarItem) -> Unit
) {
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_financial") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val expectedKmText = rememberAnimatedCounterText(bundle.expectedKmTotal) { Formatters.formatCurrency(it) }
            val expectedTollsText = rememberAnimatedCounterText(bundle.expectedTollsTotal) { Formatters.formatCurrency(it) }
            val receivedText = rememberAnimatedCounterText(bundle.receivedTotal) { Formatters.formatCurrency(it) }
            val pendingText = rememberAnimatedCounterText(bundle.pendingTotal) { Formatters.formatCurrency(it) }

            Text(
                text = "5. ANÁLISE FINANCEIRA DE VIAGENS",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFF00E5FF))
            )
            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 8.dp,
                accentColor = Color(0xFF00E5FF),
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TripDetailLine("Reembolso KM Previsto:", expectedKmText)
                    TripDetailLine("Pedágios Previstos:", expectedTollsText)
                    TripDetailLine("Total Recebido:", receivedText)
                    TripDetailLine("Saldo Pendente:", pendingText)
                    TripDetailLine(
                        "Custo Combustível / KM (sem pedágios):",
                        bundle.estimatedFuelCostPerKm?.let { "${Formatters.formatCurrency(it)}/km" } ?: "Dados insuficientes"
                    )
                }
            }

            InteractiveHorizontalBarList(
                items = bundle.financialStatusBars,
                selectedKey = selected?.key,
                barColor = Color(0xFF00E5FF),
                valueFormatter = { Formatters.formatCurrency(it.value) },
                onBarClick = onSelect
            )
        }
    }
}

@Composable
private fun Group6ComparisonsCard(bundle: TripChartsBundle) {
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_comparisons") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = Color(0xFFFF7A00), modifier = Modifier.size(16.dp))
                Text("6. COMPARATIVOS E EVOLUÇÃO", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFFFF9900)))
            }
            bundle.comparisons.forEach { comp ->
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(comp.title, style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold))
                            if (comp.isCurrentPartial) {
                                Text("Parcial em curso", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFFB300), fontSize = 9.sp))
                            }
                        }
                        TripDetailLine(
                            "${comp.currentLabel} vs ${comp.previousLabel} (KM):",
                            "${Formatters.formatNumber(comp.currentKm, 1)} vs ${Formatters.formatNumber(comp.previousKm, 1)} km" +
                                (comp.deltaKmPercent?.let { " (${Formatters.formatSignedPercent(it)})" } ?: "")
                        )
                        TripDetailLine(
                            "Deslocamentos:",
                            "${comp.currentTrips} vs ${comp.previousTrips}"
                        )
                        TripDetailLine(
                            "Previsto Financeiro:",
                            "${Formatters.formatCurrency(comp.currentExpected)} vs ${Formatters.formatCurrency(comp.previousExpected)}"
                        )
                        comp.emptyComparisonNote?.let { note ->
                            Text(note, style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveHorizontalBarList(
    items: List<TripChartBarItem>,
    selectedKey: String?,
    barColor: Color,
    valueFormatter: (TripChartBarItem) -> String,
    onBarClick: (TripChartBarItem) -> Unit
) {
    val maxVal = items.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val revealKey = remember(items) { items.map { "${it.key}:${it.value}" } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { idx, item ->
            val isSelected = selectedKey == item.key
            val fraction = (item.value / maxVal).toFloat().coerceIn(0f, 1f)
            val interactionSource = remember(item.key) { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (isSelected) barColor.copy(alpha = 0.14f) else Color(0xFF0E131B),
                border = BorderStroke(1.dp, if (isSelected) barColor else Color(0xFF202C3D)),
                modifier = Modifier
                    .fillMaxWidth()
                    .autovexPressScale(interactionSource)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = barColor.copy(alpha = 0.35f))
                    ) { onBarClick(item) }
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = valueFormatter(item),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = barColor, fontWeight = FontWeight.Bold)
                        )
                    }
                    AutovexCinematicHorizontalBar(
                        fraction = fraction,
                        color = barColor,
                        index = idx,
                        totalCount = items.size,
                        revealKey = revealKey,
                        isHighlighted = isSelected,
                        height = 8.dp
                    )
                    if (item.subtitle.isNotBlank()) {
                        Text(item.subtitle, style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChartNotice(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F141C))
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF8FA2B8)))
    }
}
