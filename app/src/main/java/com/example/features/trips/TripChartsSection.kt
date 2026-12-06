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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.ChevronRight
import com.example.core.util.Formatters
import com.example.domain.model.MileageReconciliationResult
import com.example.domain.model.ReconciledMileageInterval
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
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.components.opticalLiquidGlassInset
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint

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
    val fuelTheme = LocalFuelVisualTheme.current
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
                    accent = fuelTheme.primary,
                    onClick = { onSelectPeriod(period) },
                    testTag = "filter_period_${period.name.lowercase()}"
                )
            }
            if (filterState.period == TripPeriodFilter.CUSTOM) {
                FilterPill(
                    label = ReconciledMileageDetailHelper.formatPeriodLabel(filterState),
                    selected = true,
                    accent = fuelTheme.primary,
                    onClick = { onSelectPeriod(TripPeriodFilter.CUSTOM) },
                    testTag = "filter_period_custom"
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
                    accent = fuelTheme.primary,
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
                    accent = fuelTheme.primary,
                    onClick = { onSelectFinancialStatus(fin) },
                    testTag = "filter_fin_${fin.name.lowercase()}"
                )
            }
            TripTollFilter.entries.forEach { toll ->
                FilterPill(
                    label = toll.label,
                    selected = filterState.tollFilter == toll,
                    accent = fuelTheme.primary,
                    onClick = { onSelectTollFilter(toll) },
                    testTag = "filter_toll_${toll.name.lowercase()}"
                )
            }
            if (filterState.hasActiveFilters) {
                Box(
                    modifier = Modifier
                        .opticalLiquidGlassChip(
                            isSelected = true,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 12.dp
                        )
                        .clickable(onClick = onClearFilters)
                        .testTag("btn_clear_trip_filters")
                ) {
                    Text(
                        text = "Limpar filtros",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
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
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .autovexPressScale(interactionSource)
            .opticalLiquidGlassChip(
                isSelected = selected,
                accentColor = accent,
                cornerRadius = 12.dp
            )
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
                color = if (selected) TextPrimary else TextSecondary,
                fontSize = 10.sp
            ),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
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
    var activeReconciledSheet by remember { mutableStateOf<ReconciledMileageSheetTarget?>(null) }
    var parentReconciledSheet by remember { mutableStateOf<ReconciledMileageSheetTarget?>(null) }

    val groupTabs = listOf(
        "1. KM & Trechos",
        "2. Cidades",
        "3. Rotas",
        "4. Operacional",
        "5. Financeiro",
        "6. Comparativos",
        "7. GPS & Tempos"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("section_trip_charts"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val motionEnabled = LocalMotionEnabled.current
        val fuelTheme = LocalFuelVisualTheme.current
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
                Box(
                    modifier = Modifier
                        .autovexPressScale(tabInteraction)
                        .opticalLiquidGlassChip(
                            isSelected = active,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 14.dp
                        )
                        .clickable(
                            interactionSource = tabInteraction,
                            indication = ripple(color = fuelTheme.primary.copy(alpha = 0.4f))
                        ) { selectedGroupIndex = idx }
                        .testTag("chip_chart_group_$idx")
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (active) TextPrimary else TextSecondary,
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
                0 -> Group1KmAndTripsCard(
                    bundle = bundle,
                    reconciliation = uiState.filteredMileageReconciliation,
                    filterState = uiState.filterState,
                    selected = uiState.selectedChartDetailBar,
                    onSelect = onSelectChartBar,
                    onOpenPersonalDetail = {
                        parentReconciledSheet = null
                        activeReconciledSheet = ReconciledMileageSheetTarget.Personal
                    },
                    onOpenWorkDetail = {
                        parentReconciledSheet = null
                        activeReconciledSheet = ReconciledMileageSheetTarget.Work
                    },
                    onOpenIntervalDetail = { intervalIndex ->
                        parentReconciledSheet = null
                        activeReconciledSheet = ReconciledMileageSheetTarget.Interval(intervalIndex)
                    }
                )
                1 -> Group2CitiesCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                2 -> Group3RoutesCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                3 -> Group4OperationalCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                4 -> Group5FinancialCard(bundle, uiState.selectedChartDetailBar, onSelectChartBar)
                5 -> Group6ComparisonsCard(bundle)
                6 -> Group7GpsTelemetryCard(bundle)
            }
        }

        activeReconciledSheet?.let { sheetTarget ->
            ReconciledMileageDetailSheetHost(
                target = sheetTarget,
                reconciliation = uiState.filteredMileageReconciliation,
                filterState = uiState.filterState,
                enrichedById = enrichedById,
                canNavigateBackToParent = parentReconciledSheet != null,
                onNavigateBackToParent = {
                    activeReconciledSheet = parentReconciledSheet
                    parentReconciledSheet = null
                },
                onSelectInterval = { intervalIndex ->
                    if (sheetTarget is ReconciledMileageSheetTarget.Personal ||
                        sheetTarget is ReconciledMileageSheetTarget.Work
                    ) {
                        parentReconciledSheet = sheetTarget
                    }
                    activeReconciledSheet = ReconciledMileageSheetTarget.Interval(intervalIndex)
                },
                onOpenTripDetail = { item ->
                    activeReconciledSheet = null
                    parentReconciledSheet = null
                    onOpenTripDetail(item)
                },
                onDismiss = {
                    activeReconciledSheet = null
                    parentReconciledSheet = null
                }
            )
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
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
                        )
                        AutovexGlassActionButton(
                            text = "FECHAR",
                            onClick = { onSelectChartBar(null) },
                            accentColor = fuelTheme.primary,
                            minHeight = 44.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (bar.subtitle.isNotBlank()) {
                        Text(bar.subtitle, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                    }
                    Text(
                        text = "${contributing.size} deslocamento(s) vinculado(s) — toque para ver detalhes:",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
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
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontSize = 11.sp),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${Formatters.formatNumber(item.distanceKm, 1)} km",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = OrbitronFontFamily, fontFeatureSettings = "tnum", color = TextPrimary, fontWeight = FontWeight.Bold),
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
    reconciliation: MileageReconciliationResult?,
    filterState: TripFilterState,
    selected: TripChartBarItem?,
    onSelect: (TripChartBarItem) -> Unit,
    onOpenPersonalDetail: () -> Unit,
    onOpenWorkDetail: () -> Unit,
    onOpenIntervalDetail: (Int) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val workColor = fuelTheme.primary
    val personalColor = Color(0xFFDCE8F8)

    val hasReconciled = reconciliation != null && reconciliation.hasReliableBaseline
    val usingReconciled = hasReconciled &&
        bundle.hasReconciledBaseline &&
        bundle.reconciledTotalKm != null &&
        bundle.reconciledWorkKm != null &&
        bundle.reconciledPersonalKm != null

    val displayTotalKm = if (usingReconciled) reconciliation!!.totalKm else bundle.totalKm
    val displayWorkKm = if (usingReconciled) reconciliation!!.workKm else bundle.workKm
    val displayPersonalKm = if (usingReconciled) reconciliation!!.personalKm else bundle.personalKm

    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_km_trips") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.BarChart, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        text = "1. QUILOMETRAGEM E DESLOCAMENTOS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }
                Text(
                    text = ReconciledMileageDetailHelper.formatPeriodLabel(filterState),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 9.5.sp
                    ),
                    modifier = Modifier.testTag("chart_group1_period_label")
                )
            }

            // Donut Cinematográfico + Split Trabalho vs Pessoal Automático (Interativo)
            val totalKmText = rememberAnimatedCounterText(displayTotalKm) { Formatters.formatNumber(it, 1) }
            val workKmText = rememberAnimatedCounterText(displayWorkKm) { Formatters.formatNumber(it, 1) }
            val personalKmText = rememberAnimatedCounterText(displayPersonalKm) { Formatters.formatNumber(it, 1) }
            val donutSegments = remember(displayWorkKm, displayPersonalKm, workColor, usingReconciled) {
                listOf(
                    CinematicDonutSegment("work", "Trabalho", displayWorkKm.coerceAtLeast(0.0), workColor),
                    CinematicDonutSegment("personal", if (usingReconciled) "Pessoal Automático" else "Pessoal", displayPersonalKm.coerceAtLeast(0.0), personalColor)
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
                    size = 80.dp,
                    strokeWidth = 11.dp,
                    selectedKey = selectedSplitKey,
                    onSegmentTap = { seg ->
                        selectedSplitKey = seg.key
                        if (seg.key == "work") {
                            onOpenWorkDetail()
                        } else if (seg.key == "personal") {
                            onOpenPersonalDetail()
                        }
                    },
                    modifier = Modifier.testTag("chart_group1_reconciled_donut"),
                    centerContent = {
                        Text(
                            text = "${bundle.totalTrips}x",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OxaniumFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = TextPrimary
                            )
                        )
                    }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (usingReconciled) {
                            "$totalKmText km reconc. (${bundle.totalTrips} viag. reg.)"
                        } else {
                            "$totalKmText km reg. (${bundle.totalTrips} viag.)"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        ),
                        modifier = Modifier.testTag("chart_group1_total_km")
                    )

                    val workInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selectedSplitKey == "work") {
                            workColor.copy(alpha = 0.22f)
                        } else {
                            blendDarkCrystalTint(workColor, mix = 0.16f, alpha = 0.56f)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            if (selectedSplitKey == "work") workColor else workColor.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .autovexPressScale(workInteraction)
                            .clickable(
                                interactionSource = workInteraction,
                                indication = ripple(color = workColor.copy(alpha = 0.35f))
                            ) {
                                selectedSplitKey = "work"
                                onOpenWorkDetail()
                            }
                            .testTag("chart_group1_work_segment_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(workColor))
                                Text(
                                    text = if (usingReconciled) {
                                        "Trabalho: $workKmText km (${reconciliation!!.validWorkTripsCount} desl.)"
                                    } else {
                                        "Profissional (reg.): $workKmText km"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (selectedSplitKey == "work") TextPrimary else TextSecondary,
                                        fontWeight = if (selectedSplitKey == "work") FontWeight.Black else FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.testTag("chart_group1_work_km")
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "Abrir detalhamento de Trabalho",
                                tint = workColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    val personalInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selectedSplitKey == "personal") {
                            personalColor.copy(alpha = 0.20f)
                        } else {
                            blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.56f)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            if (selectedSplitKey == "personal") personalColor else personalColor.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .autovexPressScale(personalInteraction)
                            .clickable(
                                interactionSource = personalInteraction,
                                indication = ripple(color = personalColor.copy(alpha = 0.35f))
                            ) {
                                selectedSplitKey = "personal"
                                onOpenPersonalDetail()
                            }
                            .testTag("chart_group1_personal_segment_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(personalColor))
                                Text(
                                    text = if (usingReconciled) {
                                        "Pessoal automático: $personalKmText km"
                                    } else {
                                        "Pessoal (reg.): $personalKmText km"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (selectedSplitKey == "personal") TextPrimary else TextSecondary,
                                        fontWeight = if (selectedSplitKey == "personal") FontWeight.Black else FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.testTag("chart_group1_personal_km")
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "Abrir detalhamento Pessoal",
                                tint = personalColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (usingReconciled && reconciliation!!.explicitPersonalTripsCount > 0) {
                        Text(
                            text = "Inclui ${reconciliation.explicitPersonalTripsCount} viag. pessoal(is) reg. (${Formatters.formatNumber(reconciliation.explicitPersonalTripsKm, 1)} km), sem soma dupla.",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp),
                            modifier = Modifier.testTag("chart_group1_explicit_personal_note")
                        )
                    }
                }
            }

            if (!usingReconciled) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFB300).copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, Color(0xFFFFB300).copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onOpenPersonalDetail() }
                        .testTag("chart_group1_no_baseline")
                ) {
                    Text(
                        text = "Sem baseline confiável de odômetro no período — exibindo apenas deslocamentos explicitamente registrados. Toque para detalhes.",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFFB300), fontSize = 10.sp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            } else {
                Text(
                    text = "Toque em Trabalho, Pessoal ou em um intervalo reconciliado para consultar a composição.",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp)
                )
            }

            if (usingReconciled && reconciliation != null && reconciliation.intervals.isNotEmpty()) {
                ReconciledIntervalsCompactSelector(
                    intervals = reconciliation.intervals,
                    workColor = workColor,
                    personalColor = personalColor,
                    onSelectInterval = onOpenIntervalDetail
                )
            }

            if (bundle.kmByDayOrMonthBars.isEmpty()) {
                EmptyChartNotice("Nenhum deslocamento concluído no período para o gráfico diário.")
            } else {
                InteractiveHorizontalBarList(
                    items = bundle.kmByDayOrMonthBars,
                    selectedKey = selected?.key,
                    barColor = fuelTheme.primary,
                    valueFormatter = { "${Formatters.formatNumber(it.value, 1)} km" },
                    onBarClick = onSelect
                )
            }
        }
    }
}

@Composable
private fun ReconciledIntervalsCompactSelector(
    intervals: List<ReconciledMileageInterval>,
    workColor: Color,
    personalColor: Color,
    onSelectInterval: (Int) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var showAll by remember(intervals.size) { mutableStateOf(false) }
    val visibleIntervals = if (showAll || intervals.size <= 3) intervals else intervals.takeLast(3)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reconciled_intervals_selector"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "INTERVALOS RECONCILIADOS (${intervals.size})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary,
                    fontSize = 9.5.sp
                )
            )
            if (intervals.size > 3) {
                AutovexGlassActionButton(
                    text = if (showAll) "RECOLHER" else "VER TODOS (${intervals.size})",
                    onClick = { showAll = !showAll },
                    accentColor = fuelTheme.primary,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    testTag = "btn_toggle_all_reconciled_intervals"
                )
            }
        }

        visibleIntervals.forEach { interval ->
            val interaction = remember(interval.index) { MutableInteractionSource() }
            val workFraction = if (interval.totalKm > 0.0) {
                (interval.workKm / interval.totalKm).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            val personalFraction = (1f - workFraction).coerceIn(0f, 1f)

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.16f, alpha = 0.62f),
                border = BorderStroke(
                    0.8.dp,
                    if (interval.isOpenCurrentInterval) {
                        Color(0xFFFFB300).copy(alpha = 0.55f)
                    } else {
                        fuelTheme.highlight.copy(alpha = 0.35f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .autovexPressScale(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = ripple(color = fuelTheme.primary.copy(alpha = 0.35f))
                    ) { onSelectInterval(interval.index) }
                    .testTag("reconciled_interval_item_${interval.index}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                append("#${interval.index} • ")
                                append(ReconciledMileageDetailHelper.formatOdometerOrUnavailable(interval.startOdometer))
                                append(" → ")
                                append(ReconciledMileageDetailHelper.formatOdometerOrUnavailable(interval.endOdometer))
                                if (interval.isOpenCurrentInterval) append(" • Em andamento")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = "Inspecionar intervalo ${interval.index}",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.35f))
                    ) {
                        if (workFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(workFraction)
                                    .height(6.dp)
                                    .background(workColor)
                            )
                        }
                        if (personalFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(personalFraction)
                                    .height(6.dp)
                                    .background(personalColor)
                            )
                        }
                    }

                    Text(
                        text = "Total ${Formatters.formatNumber(interval.totalKm, 1)} km • Trab. ${Formatters.formatNumber(interval.workKm, 1)} km • Pess. ${Formatters.formatNumber(interval.personalKm, 1)} km",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 9.5.sp
                        )
                    )
                }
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
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_cities") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.LocationCity, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Text("2. CIDADES ATENDIDAS (NORMALIZADAS)", style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary))
            }
            if (bundle.citiesBars.isEmpty()) {
                EmptyChartNotice("Sem destinos concluídos para ranquear cidades atendidas.")
            } else {
                InteractiveHorizontalBarList(
                    items = bundle.citiesBars.take(10),
                    selectedKey = selected?.key,
                    barColor = fuelTheme.highlight,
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
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_routes") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Route, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Text("3. ROTAS E TRAJETOS", style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary))
            }
            val estNote = bundle.estimatedFuelCostPerKm?.let {
                "Combustível por rota é estimativa baseada no histórico (${Formatters.formatCurrency(it)}/km, pedágios excluídos)."
            } ?: "Estimativa de combustível indisponível (necessário ao menos 2 abastecimentos)."
            Text(estNote, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp))

            if (bundle.routesBars.isEmpty()) {
                EmptyChartNotice("Sem trajetos concluídos nos filtros selecionados.")
            } else {
                InteractiveHorizontalBarList(
                    items = bundle.routesBars.take(10),
                    selectedKey = selected?.key,
                    barColor = fuelTheme.primary,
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
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_operational") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Text("4. DESEMPENHO OPERACIONAL", style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary))
            }
            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 8.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Calculado apenas sobre durações reais registradas (sem tempo parado simulado).",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                    )
                    TripDetailLine("Duração Média:", bundle.avgDurationMinutes?.let { TripAnalyticsEngine.formatDuration(it.toLong()) } ?: "—")
                    TripDetailLine("Menor / Maior Duração:", if (bundle.shortestDurationMinutes != null && bundle.longestDurationMinutes != null) "${TripAnalyticsEngine.formatDuration(bundle.shortestDurationMinutes)} / ${TripAnalyticsEngine.formatDuration(bundle.longestDurationMinutes)}" else "—")
                    TripDetailLine("Velocidade Média Registrada:", bundle.avgRecordedSpeedKmh?.let { "${Formatters.formatNumber(it, 1)} km/h" } ?: "—")
                }
            }

            InteractiveHorizontalBarList(
                items = bundle.timeWindowBars,
                selectedKey = selected?.key,
                barColor = fuelTheme.primary,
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
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(modifier = Modifier.fillMaxWidth(), testTag = "chart_group_financial") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val expectedKmText = rememberAnimatedCounterText(bundle.expectedKmTotal) { Formatters.formatCurrency(it) }
            val expectedTollsText = rememberAnimatedCounterText(bundle.expectedTollsTotal) { Formatters.formatCurrency(it) }
            val receivedText = rememberAnimatedCounterText(bundle.receivedTotal) { Formatters.formatCurrency(it) }
            val pendingText = rememberAnimatedCounterText(bundle.pendingTotal) { Formatters.formatCurrency(it) }

            Text(
                text = "5. ANÁLISE FINANCEIRA DE VIAGENS",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
            )
            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 8.dp,
                accentColor = fuelTheme.primary,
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
                barColor = fuelTheme.primary,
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
                Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                Text("6. COMPARATIVOS E EVOLUÇÃO", style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary))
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
                            Text(comp.title, style = MaterialTheme.typography.labelMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                            if (comp.isCurrentPartial) {
                                Text("Parcial em curso", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold))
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
                            Text(note, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp))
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
    val fuelTheme = LocalFuelVisualTheme.current
    val maxVal = items.maxOfOrNull { it.value }?.coerceAtLeast(1.0) ?: 1.0
    val revealKey = remember(items) { items.map { "${it.key}:${it.value}" } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { idx, item ->
            val isSelected = selectedKey == item.key
            val fraction = (item.value / maxVal).toFloat().coerceIn(0f, 1f)
            val interactionSource = remember(item.key) { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) barColor.copy(alpha = 0.22f) else blendDarkCrystalTint(fuelTheme.primary, 0.20f, alpha = 0.65f),
                border = BorderStroke(1.dp, if (isSelected) barColor else fuelTheme.highlight.copy(alpha = 0.35f)),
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
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = valueFormatter(item),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = OrbitronFontFamily, fontFeatureSettings = "tnum", color = TextPrimary, fontWeight = FontWeight.Bold)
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
                        Text(item.subtitle, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp))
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
            .opticalLiquidGlassInset(cornerRadius = 12.dp)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
    }
}


@Composable
private fun Group7GpsTelemetryCard(bundle: TripChartsBundle) {
    val hoursMoving = bundle.totalGpsMovingTimeMs / 3_600_000.0
    val hoursStopped = bundle.totalGpsStoppedTimeMs / 3_600_000.0
    fun duration(ms: Long): String {
        val totalMinutes = (ms.coerceAtLeast(0L) / 60_000L)
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (hours > 0L) "${hours}h ${minutes}min" else "${minutes}min"
    }
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        hasOrangeBottomGlow = true,
        testTag = "chart_group_gps_telemetry"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "7. GPS, DISTÂNCIA E TEMPO DE VIAGEM",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                "Dados realmente registrados durante os deslocamentos. Viagens antigas sem essas medições não entram nos totais.",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryMetric("DISTÂNCIA GPS", "${Formatters.formatNumber(bundle.gpsMeasuredDistanceKm, 1)} km")
                TelemetryMetric("RECUPERADO PELO ODÔMETRO", "${Formatters.formatNumber(bundle.odometerRecoveredDistanceKm, 1)} km")
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryMetric("VELOCIDADE MÁXIMA MÉDIA", bundle.avgGpsMaxSpeedKmh?.let { "${Formatters.formatNumber(it, 1)} km/h" } ?: "—")
                TelemetryMetric("VIAGENS COM GPS", bundle.gpsTelemetryTripsCount.toString())
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TelemetryMetric("TEMPO EM MOVIMENTO", duration(bundle.totalGpsMovingTimeMs))
                TelemetryMetric("TEMPO PARADO", duration(bundle.totalGpsStoppedTimeMs))
            }
            Text(
                "Viagens com falha de sinal GPS: ${bundle.gpsGapTripsCount}",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
            )
        }
    }
}

@Composable
private fun TelemetryMetric(label: String, value: String) {
    Column(modifier = Modifier.width(150.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.sp))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
    }
}
