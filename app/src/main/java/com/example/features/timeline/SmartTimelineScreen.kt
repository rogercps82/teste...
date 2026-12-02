package com.example.features.timeline

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.RealCostPeriodFilter
import com.example.domain.model.SmartTimelineEvent
import com.example.domain.model.SmartTimelineFilterType
import com.example.domain.model.SmartTimelineSentiment
import com.example.domain.model.SmartTimelineSortOrder
import com.example.features.charts.FilterChipButton
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint

private enum class TimelineDateTarget {
    START,
    END
}

@Composable
fun SmartTimelineScreen(
    uiState: SmartTimelineUiState,
    onToggleSortOrder: () -> Unit,
    onToggleTypeFilter: (SmartTimelineFilterType) -> Unit,
    onClearTypeFilters: () -> Unit,
    onSelectPeriodFilter: (RealCostPeriodFilter) -> Unit,
    onSetCustomDateRange: (Long, Long) -> Unit,
    onSelectFuelFilter: (String) -> Unit,
    onSelectFinancialCategoryFilter: (String) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onToggleAdvancedFilters: () -> Unit,
    onClearAllFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenEventDetail: (SmartTimelineEvent) -> Unit,
    onDismissEventDetail: () -> Unit,
    onNavigateToModule: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    var activeDateTarget by remember { mutableStateOf<TimelineDateTarget?>(null) }

    val hasAnyFilter = uiState.selectedTypes.isNotEmpty() ||
        uiState.periodFilter != RealCostPeriodFilter.ALL ||
        !ChartsAdvancedAnalytics.isAllFilter(uiState.fuelFilter) ||
        !ChartsAdvancedAnalytics.isAllFilter(uiState.financialCategoryFilter) ||
        uiState.searchQuery.isNotBlank()

    val fuelTheme = LocalFuelVisualTheme.current
    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("smart_timeline_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Cabeçalho
            AutovexMetallicPanel(
                cutCornerSize = 0.dp,
                hasOrangeBottomGlow = true,
                hasRivets = false,
                testTag = "smart_timeline_header_panel"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutovexGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        onClick = onNavigateBack,
                        tint = TextPrimary,
                        accentColor = fuelTheme.primary,
                        size = 42.dp,
                        testTag = "btn_back_smart_timeline"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LINHA DO TEMPO INTELIGENTE",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.vehicle?.let { "${it.brand} ${it.model} • Histórico consolidado offline" }
                                ?: "Histórico cronológico consolidado",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = "Linha do tempo",
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "CARREGANDO LINHA DO TEMPO",
                    subtitle = "Ordenando histórico cronológico offline...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .testTag("smart_timeline_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "tl_controls_top") {
                        Spacer(modifier = Modifier.height(2.dp))
                        TimelineFilterControlsPanel(
                            uiState = uiState,
                            hasAnyFilter = hasAnyFilter,
                            onSearchQueryChanged = onSearchQueryChanged,
                            onToggleSortOrder = onToggleSortOrder,
                            onToggleTypeFilter = onToggleTypeFilter,
                            onClearTypeFilters = onClearTypeFilters,
                            onToggleAdvancedFilters = onToggleAdvancedFilters,
                            onSelectPeriodFilter = onSelectPeriodFilter,
                            onPickDate = { activeDateTarget = it },
                            onSelectFuelFilter = onSelectFuelFilter,
                            onSelectFinancialCategoryFilter = onSelectFinancialCategoryFilter,
                            onClearAllFilters = onClearAllFilters
                        )
                    }

                    if (uiState.report.unknownReimbursementDatesCount > 0 && uiState.periodFilter == RealCostPeriodFilter.ALL) {
                        item(key = "tl_unknown_reimb_notice") {
                            AutovexInsetField(
                                cutCornerSize = 0.dp,
                                cornerRadius = 8.dp,
                                accentColor = fuelTheme.primary,
                                hasAccentSeam = true,
                                contentPadding = PaddingValues(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${uiState.report.unknownReimbursementDatesCount} reembolso(s) antigo(s) sem timestamp salvo aparecem sinalizados como \"Data não registrada\", sem alteração artificial de data.",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            color = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.visibleEvents.isEmpty()) {
                        item(key = "tl_empty_state") {
                            TimelineEmptyPanel(
                                hasAnyFilter = hasAnyFilter,
                                onlyOdometerSelected = uiState.selectedTypes == setOf(SmartTimelineFilterType.ODOMETER) &&
                                    !uiState.report.hasManualOdometerHistory,
                                onClearAllFilters = onClearAllFilters
                            )
                        }
                    } else {
                        items(
                            items = uiState.visibleEvents,
                            key = { it.id }
                        ) { event ->
                            TimelineEventRowCard(
                                event = event,
                                onClick = { onOpenEventDetail(event) }
                            )
                        }

                        if (uiState.hasMoreEvents) {
                            item(key = "tl_load_more") {
                                AutovexIndustrialButton(
                                    text = "CARREGAR MAIS (${uiState.remainingEventsCount} RESTANTE(S))",
                                    type = IndustrialButtonType.STEEL_SECONDARY,
                                    onClick = onLoadMore,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "btn_smart_timeline_load_more"
                                )
                            }
                        }
                    }

                    item(key = "tl_bottom_spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    uiState.selectedEventForDetail?.let { event ->
        TimelineEventDetailDialog(
            event = event,
            onDismiss = onDismissEventDetail,
            onNavigateToOrigin = {
                val route = event.originRoute
                onDismissEventDetail()
                onNavigateToModule(route)
            }
        )
    }

    activeDateTarget?.let { target ->
        val initialMs = if (target == TimelineDateTarget.START) {
            uiState.customStartMs
        } else {
            uiState.customEndMs
        }
        AutovexDatePickerDialog(
            initialTimestampMs = initialMs,
            onDismiss = { activeDateTarget = null },
            onDateSelected = { pickedMs ->
                if (target == TimelineDateTarget.START) {
                    onSetCustomDateRange(pickedMs, uiState.customEndMs)
                } else {
                    onSetCustomDateRange(uiState.customStartMs, pickedMs)
                }
                activeDateTarget = null
            }
        )
    }
}

@Composable
private fun TimelineFilterControlsPanel(
    uiState: SmartTimelineUiState,
    hasAnyFilter: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onToggleSortOrder: () -> Unit,
    onToggleTypeFilter: (SmartTimelineFilterType) -> Unit,
    onClearTypeFilters: () -> Unit,
    onToggleAdvancedFilters: () -> Unit,
    onSelectPeriodFilter: (RealCostPeriodFilter) -> Unit,
    onPickDate: (TimelineDateTarget) -> Unit,
    onSelectFuelFilter: (String) -> Unit,
    onSelectFinancialCategoryFilter: (String) -> Unit,
    onClearAllFilters: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "smart_timeline_filters_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Campo de busca offline em baixo relevo sem cor na borda
            AutovexInsetSearchField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = "Buscar combustível, serviço, categoria, pedágio...",
                testTag = "input_timeline_search",
                clearButtonTestTag = "btn_timeline_clear_search"
            )

            // Ordenação + Filtros avançados + Limpar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexInsetField(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleSortOrder)
                        .testTag("btn_timeline_sort_toggle"),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ORDEM",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, color = TextMuted)
                            )
                            Text(
                                text = uiState.sortOrder.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 10.5.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = "Alternar ordenação",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .opticalLiquidGlassChip(
                            isSelected = uiState.showAdvancedFilters,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 14.dp
                        )
                        .clickable(onClick = onToggleAdvancedFilters)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("btn_timeline_advanced_filters"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = "Filtros avançados",
                        tint = if (uiState.showAdvancedFilters) TextPrimary else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "FILTROS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.5.sp
                        )
                    )
                }
            }

            // Chips combináveis de Tipo de Evento
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("timeline_type_chips_row")
            ) {
                item(key = "tl_type_all") {
                    FilterChipButton(
                        label = "Todos (${uiState.report.countsByType.values.sum()})",
                        isSelected = uiState.selectedTypes.isEmpty(),
                        accentColor = fuelTheme.primary,
                        testTag = "timeline_type_all",
                        onClick = onClearTypeFilters
                    )
                }
                items(SmartTimelineFilterType.entries, key = { it.name }) { type ->
                    val count = uiState.report.countsByType[type] ?: 0
                    FilterChipButton(
                        label = "${type.label} ($count)",
                        isSelected = type in uiState.selectedTypes,
                        accentColor = fuelTheme.primary,
                        testTag = "timeline_type_${type.name.lowercase()}",
                        onClick = { onToggleTypeFilter(type) }
                    )
                }
            }

            // Filtros expandíveis: Período, Combustível e Categoria Financeira
            AnimatedVisibility(visible = uiState.showAdvancedFilters) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    Text(
                        text = "PERÍODO (${uiState.report.periodLabel})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontSize = 9.5.sp,
                            color = TextMuted
                        )
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RealCostPeriodFilter.entries) { period ->
                            FilterChipButton(
                                label = period.label,
                                isSelected = uiState.periodFilter == period,
                                accentColor = fuelTheme.primary,
                                testTag = "timeline_period_${period.name.lowercase()}",
                                onClick = { onSelectPeriodFilter(period) }
                            )
                        }
                    }

                    if (uiState.periodFilter == RealCostPeriodFilter.CUSTOM) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TimelineDateChip(
                                label = "Data inicial",
                                dateText = Formatters.formatShortDate(uiState.customStartMs),
                                onClick = { onPickDate(TimelineDateTarget.START) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_timeline_custom_start")
                            )
                            TimelineDateChip(
                                label = "Data final",
                                dateText = Formatters.formatShortDate(uiState.customEndMs),
                                onClick = { onPickDate(TimelineDateTarget.END) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_timeline_custom_end")
                            )
                        }
                    }

                    if (uiState.report.availableFuels.isNotEmpty()) {
                        Text(
                            text = "COMBUSTÍVEL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontSize = 9.5.sp,
                                color = TextMuted
                            )
                        )
                        val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + uiState.report.availableFuels
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(fuelChoices) { fuel ->
                                val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                                val selected = if (isAll) {
                                    ChartsAdvancedAnalytics.isAllFilter(uiState.fuelFilter)
                                } else {
                                    ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(uiState.fuelFilter)
                                }
                                val chipAccent = if (isAll) fuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent
                                FilterChipButton(
                                    label = if (isAll) "Todos" else fuel,
                                    isSelected = selected,
                                    accentColor = chipAccent,
                                    testTag = "timeline_fuel_${ChartsUiSectionTagHelper.slug(fuel)}",
                                    onClick = { onSelectFuelFilter(fuel) }
                                )
                            }
                        }
                    }

                    if (uiState.report.availableFinancialCategories.isNotEmpty()) {
                        Text(
                            text = "CATEGORIA FINANCEIRA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontSize = 9.5.sp,
                                color = TextMuted
                            )
                        )
                        val catChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL to "Todas") +
                            uiState.report.availableFinancialCategories.map { it.id to it.label }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(catChoices) { (id, label) ->
                                val selected = if (ChartsAdvancedAnalytics.isAllFilter(id)) {
                                    ChartsAdvancedAnalytics.isAllFilter(uiState.financialCategoryFilter)
                                } else {
                                    id == uiState.financialCategoryFilter
                                }
                                FilterChipButton(
                                    label = label,
                                    isSelected = selected,
                                    accentColor = fuelTheme.primary,
                                    testTag = "timeline_fincat_${id.lowercase()}",
                                    onClick = { onSelectFinancialCategoryFilter(id) }
                                )
                            }
                        }
                    }
                }
            }

            // Resumo de contagem + limpar todos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Exibindo ${uiState.visibleEvents.size} de ${uiState.report.filteredEvents.size} evento(s)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                )
                if (hasAnyFilter) {
                    Text(
                        text = "Limpar filtros",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = TextPrimary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .clickable(onClick = onClearAllFilters)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("btn_timeline_clear_all")
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineDateChip(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexInsetField(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        cutCornerSize = 0.dp,
        cornerRadius = 6.dp,
        accentColor = fuelTheme.primary,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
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
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Icon(Icons.Filled.CalendarToday, contentDescription = label, tint = TextPrimary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TimelineEventRowCard(
    event: SmartTimelineEvent,
    onClick: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accent = when (event.filterType) {
        SmartTimelineFilterType.FUEL -> fuelTheme.primary
        SmartTimelineFilterType.CYCLES -> fuelTheme.highlight
        SmartTimelineFilterType.MAINTENANCE -> if (event.sentiment == SmartTimelineSentiment.WARNING) Color(0xFFFF5252) else Color(0xFFFFB800)
        SmartTimelineFilterType.ODOMETER -> Color(0xFF9EB4CC)
        SmartTimelineFilterType.FINANCIAL -> Color(0xFFFFB800)
        SmartTimelineFilterType.TOLLS -> StatusGreen
        SmartTimelineFilterType.REIMBURSEMENTS -> fuelTheme.primary
    }
    val icon: ImageVector = when (event.filterType) {
        SmartTimelineFilterType.FUEL -> Icons.Filled.LocalGasStation
        SmartTimelineFilterType.CYCLES -> Icons.Filled.Speed
        SmartTimelineFilterType.MAINTENANCE -> Icons.Filled.Build
        SmartTimelineFilterType.ODOMETER -> Icons.Filled.Speed
        SmartTimelineFilterType.FINANCIAL -> Icons.Filled.MonetizationOn
        SmartTimelineFilterType.TOLLS -> Icons.Filled.ReceiptLong
        SmartTimelineFilterType.REIMBURSEMENTS -> Icons.Filled.CheckCircle
    }

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "timeline_card_${event.id}",
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Marcador lateral com ícone da categoria
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = event.filterType.label,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = event.displayDateText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 9.5.sp,
                            color = TextSecondary
                        )
                    )
                    if (event.badgeText.equals("CORRETIVA", ignoreCase = true)) {
                        com.example.ui.components.AutovexCorrectiveBadge(label = event.badgeText)
                    } else {
                        Surface(
                            color = Color(0x2EFFFFFF),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = event.badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = event.subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = event.metricValue,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = TextPrimary
                    )
                )
                event.secondaryMetric?.let { sec ->
                    Text(
                        text = sec,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 9.5.sp,
                            color = TextMuted
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineEmptyPanel(
    hasAnyFilter: Boolean,
    onlyOdometerSelected: Boolean,
    onClearAllFilters: () -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "timeline_empty_panel"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = when {
                    onlyOdometerSelected -> "Nenhuma alteração manual de odômetro registrada"
                    hasAnyFilter -> "Nenhum evento encontrado para os filtros atuais"
                    else -> "Nenhum evento operacional registrado"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = when {
                    onlyOdometerSelected ->
                        "As leituras de odômetro vinculadas a abastecimentos e manutenções aparecem nos respectivos eventos. Alterações manuais confirmadas no Cockpit ou Perfil passarão a constar aqui."
                    hasAnyFilter ->
                        "Ajuste a busca ou limpe os filtros selecionados para visualizar os acontecimentos registrados no veículo."
                    else ->
                        "Registre abastecimentos, manutenções, despesas financeiras ou extratos de pedágio para acompanhar toda a história cronológica do veículo."
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
            )
            if (hasAnyFilter) {
                AutovexIndustrialButton(
                    text = "LIMPAR FILTROS",
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onClearAllFilters,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_timeline_empty_clear"
                )
            }
        }
    }
}

@Composable
private fun TimelineEventDetailDialog(
    event: SmartTimelineEvent,
    onDismiss: () -> Unit,
    onNavigateToOrigin: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (event.badgeText.equals("CORRETIVA", ignoreCase = true)) {
                    com.example.ui.components.AutovexCorrectiveBadge(label = event.badgeText)
                } else {
                    Text(
                        text = event.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                    )
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                event.detailRows.forEach { row ->
                    AutovexInsetField(
                        cutCornerSize = 0.dp,
                        cornerRadius = 6.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = row.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontSize = 9.sp,
                                    color = TextMuted
                                )
                            )
                            Text(
                                text = row.value,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = event.originButtonLabel.uppercase(),
                type = IndustrialButtonType.ORANGE_PRIMARY,
                onClick = onNavigateToOrigin,
                testTag = "btn_timeline_open_origin"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary,
                testTag = "btn_timeline_close_detail"
            )
        }
    )
}
