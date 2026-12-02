package com.example.features.fuel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.example.core.util.Formatters
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.ActiveFuelCycleProgress
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.FuelConsumptionCycle
import com.example.domain.model.FuelFamily
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.domain.model.FuelTypeCatalog
import com.example.ui.animations.autovexPressScale
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.AutovexTelemetryCard
import com.example.ui.components.AutovexTimePickerDialog
import com.example.ui.components.DynamicFuelThemeStrip
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.TelemetryChartType
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.components.autovexPremiumButtonCornerDp
import com.example.ui.components.autovexPremiumCapTranslationXPx
import com.example.ui.components.autovexPremiumCapTranslationYPx
import com.example.ui.components.drawPremiumIndustrialButton3D
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.rememberAnimatedFuelTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatNumber(value: Double, decimals: Int): String {
    val pattern = if (decimals == 0) "#,##0" else "#,##0." + "0".repeat(decimals)
    val symbols = java.text.DecimalFormatSymbols(Locale("pt", "BR"))
    return java.text.DecimalFormat(pattern, symbols).format(value)
}

@Composable
fun FuelScreen(
    uiState: FuelUiState,
    onSelectTab: (Int) -> Unit,
    onFormDateTimeChanged: (Long) -> Unit = {},
    onFormFuelTypeChanged: (String) -> Unit,
    onFormCustomFuelTypeChanged: (String) -> Unit = {},
    onFormGasStationChanged: (String) -> Unit,
    onFormOdometerChanged: (String) -> Unit,
    onFormLitersChanged: (String) -> Unit,
    onFormPricePerLiterChanged: (String) -> Unit,
    onFormTotalPriceChanged: (String) -> Unit,
    onFormIsFullTankChanged: (Boolean) -> Unit,
    onFormNotesChanged: (String) -> Unit,
    onSaveEntry: () -> Unit,
    onResetForm: () -> Unit,
    onEditEntry: (FuelEntryEntity) -> Unit,
    onConfirmDelete: (FuelEntryEntity) -> Unit,
    onCancelDelete: () -> Unit,
    onExecuteDelete: () -> Unit,
    onShowDetail: (FuelEntryEntity) -> Unit,
    onDismissDetail: () -> Unit,
    onSetPeriodFilter: (FuelPeriodFilter) -> Unit,
    onSetFuelTypeFilter: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onDismissUserMessage: () -> Unit,
    onSimulatorPriceChanged: (String, String) -> Unit = { _, _ -> },
    onSimulatorDesiredLitersChanged: (String) -> Unit = {},
    onSimulatorDesiredDistanceChanged: (String) -> Unit = {},
    onSimulatorIntendedFuelChanged: (String) -> Unit = {},
    onToggleSimulatorAdditionalFuels: () -> Unit = {},
    onResetSimulator: () -> Unit = {},
    onSelectSimulatorSubTab: (FuelSimulatorSubTab) -> Unit = {},
    onSelectBarLevel: (Int) -> Unit = {},
    onSelectBarFuel: (String) -> Unit = {},
    onSelectCalibrationChartFuel: (String) -> Unit = {},
    onSaveBarSimulation: () -> Unit = {},
    onDeleteBarSimulation: (String) -> Unit = {},
    onInspectBarSimulation: (String?) -> Unit = {},
    onManuallyAssociateBarSimulation: (String, Long, String) -> Unit = { _, _, _ -> },
    onDissociateBarSimulation: (String, String) -> Unit = { _, _ -> },
    onStartGuidedFullTankRefuel: () -> Unit = {},
    onNavigateToSmartTimeline: () -> Unit = {},
    onConsumeCockpitOdometerTransfer: (Long) -> Unit = {},
    onOpenFilteredHistory: (String) -> Unit = { onSetFuelTypeFilter(it) },
    onClearHistoryFilters: () -> Unit = {
        onSetFuelTypeFilter(FuelRefuelStatsEngine.FILTER_ALL)
        onSetPeriodFilter(FuelPeriodFilter.ALL)
    },
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val globalFuelTheme = LocalFuelVisualTheme.current
    val effectiveFormFuel = if (
        uiState.formFuelType.equals(FuelTypeCatalog.OUTROS, ignoreCase = true) &&
        uiState.formCustomFuelType.isNotBlank()
    ) {
        uiState.formCustomFuelType.trim()
    } else {
        uiState.formFuelType
    }
    val formFuelTheme = rememberAnimatedFuelTheme(
        targetTheme = FuelVisualTheme.fromFuelName(
            fuelName = effectiveFormFuel,
            isActive = true
        )
    )
    val lastOrActiveFuelName = uiState.lastEntry?.fuelType
        ?.takeIf { it.isNotBlank() }
        ?: uiState.automaticMeasurement.activeFuelType?.takeIf { uiState.automaticMeasurement.isActive }
    val historyFuelTheme = rememberAnimatedFuelTheme(
        targetTheme = if (lastOrActiveFuelName != null) {
            FuelVisualTheme.fromFuelName(fuelName = lastOrActiveFuelName, isActive = true)
        } else {
            globalFuelTheme.source
        }
    )
    val barSimulatorFuelTheme = rememberAnimatedFuelTheme(
        targetTheme = FuelVisualTheme.fromFuelName(
            fuelName = uiState.simulator.barAutonomy.selectedFuelName,
            isActive = true
        )
    )
    val selectedFuelTheme = when {
        uiState.selectedTab == 0 -> formFuelTheme
        uiState.selectedTab == 2 && uiState.simulator.activeSubTab == FuelSimulatorSubTab.BAR_AUTONOMY -> barSimulatorFuelTheme
        else -> historyFuelTheme
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onDismissUserMessage()
        }
    }

    LaunchedEffect(uiState.pendingCockpitOdometerTransfer?.transferId) {
        uiState.pendingCockpitOdometerTransfer?.let { transfer ->
            onConsumeCockpitOdometerTransfer(transfer.transferId)
        }
    }

    CompositionLocalProvider(LocalFuelVisualTheme provides selectedFuelTheme) {
    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("fuel_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val orbTopCenter = Offset(w * 0.56f, h * 0.24f)
                    val orbTopR = maxOf(w * 0.46f, 120.dp.toPx())
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to selectedFuelTheme.primary.copy(alpha = 0.20f),
                                0.46f to selectedFuelTheme.secondary.copy(alpha = 0.09f),
                                1.0f to Color.Transparent
                            ),
                            center = orbTopCenter,
                            radius = orbTopR
                        ),
                        radius = orbTopR,
                        center = orbTopCenter
                    )

                    val orbMidCenter = Offset(w * 0.24f, h * 0.42f)
                    val orbMidR = maxOf(w * 0.42f, 108.dp.toPx())
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to selectedFuelTheme.highlight.copy(alpha = 0.14f),
                                0.48f to selectedFuelTheme.primary.copy(alpha = 0.06f),
                                1.0f to Color.Transparent
                            ),
                            center = orbMidCenter,
                            radius = orbMidR
                        ),
                        radius = orbMidR,
                        center = orbMidCenter
                    )

                    val orbFormCenter = Offset(w * 0.68f, h * 0.62f)
                    val orbFormR = maxOf(w * 0.38f, 100.dp.toPx())
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to selectedFuelTheme.secondary.copy(alpha = 0.15f),
                                0.52f to selectedFuelTheme.deepAmbient.copy(alpha = 0.05f),
                                1.0f to Color.Transparent
                            ),
                            center = orbFormCenter,
                            radius = orbFormR
                        ),
                        radius = orbFormR,
                        center = orbFormCenter
                    )
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Cabeçalho integrado ao background com arte dinâmica do combustível (100% largura, sem card)
                FuelHeaderPanel(
                    fuelTheme = selectedFuelTheme,
                    title = if (uiState.selectedTab == 0) {
                        "ABASTECIMENTO • ${effectiveFormFuel.uppercase()}"
                    } else {
                        lastOrActiveFuelName?.let { "ÚLTIMO ABASTECIMENTO • ${it.uppercase()}" }
                            ?: "MÓDULO DE COMBUSTÍVEL"
                    },
                    subtitle = uiState.vehicle?.let {
                        "${it.brand} ${it.model} • ${Formatters.formatNumber(it.currentOdometer, 0)} km"
                    } ?: "Telemetria e histórico offline",
                    onNavigateBack = onNavigateBack
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                        .testTag("fuel_scroll_container"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    // Resumo de Telemetria de Combustível (6 Indicadores Reais)
                    item {
                        FuelTelemetryGrid(
                            uiState = uiState,
                            fuelTheme = selectedFuelTheme
                        )
                    }

                    // Chaves de Aba (ABASTECER vs HISTÓRICO)
                    item {
                        FuelTabSelector(
                            selectedTab = uiState.selectedTab,
                            onSelectTab = onSelectTab,
                            historyCount = uiState.allEntries.size,
                            accentColor = selectedFuelTheme.primary
                        )
                    }

                    if (uiState.selectedTab == 0) {
                        // FORMULÁRIO DE ABASTECIMENTO
                        item {
                            FuelFormCard(
                                uiState = uiState,
                                fuelTheme = selectedFuelTheme,
                                onFormDateTimeChanged = onFormDateTimeChanged,
                                onFuelTypeChanged = onFormFuelTypeChanged,
                                onCustomFuelTypeChanged = onFormCustomFuelTypeChanged,
                                onGasStationChanged = onFormGasStationChanged,
                                onOdometerChanged = onFormOdometerChanged,
                                onLitersChanged = onFormLitersChanged,
                                onPricePerLiterChanged = onFormPricePerLiterChanged,
                                onTotalPriceChanged = onFormTotalPriceChanged,
                                onIsFullTankChanged = onFormIsFullTankChanged,
                                onNotesChanged = onFormNotesChanged,
                                onSaveEntry = onSaveEntry,
                                onResetForm = onResetForm
                            )
                        }

                        // RESUMO DA MEDIÇÃO AUTOMÁTICA E CICLOS ENCERRADOS
                        item {
                            FuelConsumptionCyclesPanel(
                                automaticMeasurement = uiState.automaticMeasurement,
                                activeCycle = uiState.activeCycle,
                                completedCycles = uiState.completedCycles
                            )
                        }
                    } else if (uiState.selectedTab == 1) {
                        // PAINEL DE CICLOS DE CONSUMO REAL
                        item {
                            FuelConsumptionCyclesPanel(
                                automaticMeasurement = uiState.automaticMeasurement,
                                activeCycle = uiState.activeCycle,
                                completedCycles = uiState.completedCycles
                            )
                        }

                        item {
                            AutovexRaisedButton(
                                onClick = onNavigateToSmartTimeline,
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = selectedFuelTheme.primary,
                                cutCornerSize = 8.dp,
                                extrudeX = 3.5.dp,
                                extrudeY = 4.5.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                testTag = "btn_fuel_open_smart_timeline"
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
                                            imageVector = Icons.Filled.Timeline,
                                            contentDescription = "Linha do Tempo Inteligente",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "LINHA DO TEMPO INTELIGENTE",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = RajdhaniFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    letterSpacing = 0.5.sp,
                                                    color = TextPrimary
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Histórico unificado: abastecimentos, ciclos, manutenção e pedágios",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.5.sp,
                                                    color = TextSecondary
                                                )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ABRIR ➔",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            fontSize = 10.5.sp,
                                            letterSpacing = 0.4.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // ESTATÍSTICAS DE ABASTECIMENTO POR COMBUSTÍVEL E FAMÍLIA (ETAPA 2-E)
                        item(key = "fuel_stats_by_type") {
                            FuelStatsByTypeSection(
                                report = uiState.refuelStats,
                                activeFuelFilter = uiState.selectedFuelTypeFilter,
                                onSelectFuelCategory = { filterToken -> onOpenFilteredHistory(filterToken) },
                                onClearFilter = onClearHistoryFilters
                            )
                        }

                        // ANÁLISE TEMPORAL E FREQUÊNCIA DE ABASTECIMENTOS (ETAPA 2-F)
                        item(key = "fuel_temporal_frequency") {
                            RefuelTemporalFrequencySection(
                                report = uiState.refuelFrequency,
                                sectionTestTag = "fuel_refuel_temporal_frequency_section"
                            )
                        }

                        // HISTÓRICO DE ABASTECIMENTOS
                        item {
                            FuelFilterBar(
                                selectedPeriod = uiState.selectedPeriodFilter,
                                selectedFuelType = uiState.selectedFuelTypeFilter,
                                customPeriodLabel = uiState.customPeriodLabel,
                                onSetPeriodFilter = onSetPeriodFilter,
                                onSetFuelTypeFilter = onSetFuelTypeFilter,
                                onClearFilters = onClearHistoryFilters
                            )
                        }

                        if (uiState.filteredEntries.isEmpty()) {
                            item {
                                EmptyFuelHistoryCard()
                            }
                        } else {
                            items(
                                items = uiState.filteredEntries,
                                key = { it.id }
                            ) { entry ->
                                val cycleKmL = uiState.cycleKmLMap[entry.id]
                                FuelHistoryItemCard(
                                    entry = entry,
                                    cycleKmL = cycleKmL,
                                    onShowDetail = { onShowDetail(entry) },
                                    onEdit = { onEditEntry(entry) },
                                    onDelete = { onConfirmDelete(entry) }
                                )
                            }
                        }
                    } else {
                        // SUBABAS DO SIMULADOR EXISTENTE: CUSTO / POSTO vs. AUTONOMIA POR BARRAS
                        item {
                            FuelSimulatorSubTabSelector(
                                activeSubTab = uiState.simulator.activeSubTab,
                                accentColor = selectedFuelTheme.primary,
                                onSelectSubTab = onSelectSimulatorSubTab
                            )
                        }

                        if (uiState.simulator.activeSubTab == FuelSimulatorSubTab.COST_COMPARISON) {
                            // SIMULADOR INTELIGENTE DE ABASTECIMENTO (TEMPORÁRIO E OFFLINE)
                            item {
                                FuelSmartSimulatorPanel(
                                    simulatorState = uiState.simulator,
                                    onPriceChanged = onSimulatorPriceChanged,
                                    onDesiredLitersChanged = onSimulatorDesiredLitersChanged,
                                    onDesiredDistanceChanged = onSimulatorDesiredDistanceChanged,
                                    onIntendedFuelChanged = onSimulatorIntendedFuelChanged,
                                    onToggleAdditionalFuels = onToggleSimulatorAdditionalFuels,
                                    onResetSimulator = onResetSimulator
                                )
                            }
                        } else {
                            // SUBABA AUTONOMIA POR BARRAS (MEDIDOR 9 BARRAS SANDERO + CALIBRAÇÃO ISOLADA)
                            item {
                                BarAutonomySimulatorPanel(
                                    barState = uiState.simulator.barAutonomy,
                                    onSelectBars = onSelectBarLevel,
                                    onSelectFuel = onSelectBarFuel,
                                    onSelectChartFuel = onSelectCalibrationChartFuel,
                                    onSaveSimulation = onSaveBarSimulation,
                                    onDeleteSimulation = onDeleteBarSimulation,
                                    onInspectSimulation = onInspectBarSimulation,
                                    onManualAssociate = onManuallyAssociateBarSimulation,
                                    onDissociate = onDissociateBarSimulation,
                                    onStartGuidedFullTankRefuel = onStartGuidedFullTankRefuel
                                )
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(88.dp))
                    }
                }
            }

            // Modal de Confirmação de Exclusão
            if (uiState.entryToDelete != null) {
                DeleteConfirmationDialog(
                    entry = uiState.entryToDelete,
                    isDeleting = uiState.isDeleting,
                    onConfirm = onExecuteDelete,
                    onDismiss = onCancelDelete
                )
            }

            // Modal de Consulta de Detalhes
            if (uiState.entryToDetail != null) {
                val detailEntry = uiState.entryToDetail
                val detailKmL = uiState.cycleKmLMap[detailEntry.id]
                FuelDetailModal(
                    entry = detailEntry,
                    cycleKmL = detailKmL,
                    onDismiss = onDismissDetail
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }
    }
}

@Composable
private fun FuelHeaderPanel(
    fuelTheme: AnimatedFuelVisualTheme,
    title: String,
    subtitle: String,
    onNavigateBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_header_panel")
    ) {
        DynamicFuelThemeStrip(
            fuelTheme = fuelTheme,
            title = title,
            subtitle = subtitle,
            height = 104.dp,
            testTag = "fuel_screen_dynamic_artwork",
            fadeTopEdge = false,
            leadingContent = {
                AutovexGlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    onClick = onNavigateBack,
                    tint = TextPrimary,
                    accentColor = fuelTheme.primary,
                    size = 42.dp,
                    testTag = "btn_back_fuel"
                )
            }
        )
    }
}

@Composable
private fun FuelTelemetryGrid(
    uiState: FuelUiState,
    fuelTheme: AnimatedFuelVisualTheme
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AutovexTelemetryCard(
                title = "Total Gasto",
                value = Formatters.formatCurrency(uiState.totalSpent),
                unit = null,
                icon = null,
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.accumulatedSpentSeries,
                testTag = "fuel_card_total_spent",
                modifier = Modifier.weight(1f)
            )

            AutovexTelemetryCard(
                title = "Litros no Mês",
                value = Formatters.formatNumber(uiState.monthLiters, 1),
                unit = "L",
                icon = null,
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
                chartType = TelemetryChartType.ORANGE_BARS,
                chartValues = uiState.miniCharts.monthFuelLitersSeries,
                testTag = "fuel_card_month_liters",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val realKmLStr = uiState.realKmL?.let { Formatters.formatNumber(it, 1) } ?: "--"
            AutovexTelemetryCard(
                title = "Consumo Médio",
                value = realKmLStr,
                unit = if (uiState.realKmL != null) "km/L" else null,
                icon = null,
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
                chartType = TelemetryChartType.CYAN_SPARKLINE,
                chartValues = uiState.miniCharts.consumptionKmLSeries,
                testTag = "fuel_card_real_kml",
                modifier = Modifier.weight(1f)
            )

            val costPerKmStr = uiState.costPerKm?.let { Formatters.formatCurrency(it) } ?: "--"
            AutovexTelemetryCard(
                title = "Custo por Km",
                value = costPerKmStr,
                unit = if (uiState.costPerKm != null) "R$/km" else null,
                icon = null,
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.costPerKmSeries,
                testTag = "fuel_card_cost_per_km",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AutovexTelemetryCard(
                title = "Distância Total",
                value = Formatters.formatNumber(uiState.totalDistanceKm, 0),
                unit = "km",
                icon = null,
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
                chartType = TelemetryChartType.CYAN_SPARKLINE,
                chartValues = uiState.miniCharts.odometerSeries,
                testTag = "fuel_card_distance",
                modifier = Modifier.weight(1f)
            )

            val avgPriceStr = uiState.avgPricePerLiter?.let { Formatters.formatCurrency(it) } ?: "--"
            AutovexTelemetryCard(
                title = "Preço Médio/L",
                value = avgPriceStr,
                unit = if (uiState.avgPricePerLiter != null) "/L" else null,
                icon = null,
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
                chartType = TelemetryChartType.ORANGE_BARS,
                chartValues = uiState.miniCharts.pricePerLiterSeries,
                testTag = "fuel_card_avg_price",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FuelTabSelector(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    historyCount: Int,
    accentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FuelModeTabButton(
            label = "ABASTECER",
            isSelected = selectedTab == 0,
            accentColor = accentColor,
            onClick = { onSelectTab(0) },
            testTag = "fuel_tab_register",
            modifier = Modifier.weight(1f)
        )
        FuelModeTabButton(
            label = "HISTÓRICO ($historyCount)",
            isSelected = selectedTab == 1,
            accentColor = accentColor,
            onClick = { onSelectTab(1) },
            testTag = "fuel_tab_history",
            modifier = Modifier.weight(1.08f)
        )
        FuelModeTabButton(
            label = "SIMULADOR",
            isSelected = selectedTab == 2,
            accentColor = accentColor,
            onClick = { onSelectTab(2) },
            testTag = "fuel_tab_simulator",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FuelModeTabButton(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val cornerDp = autovexPremiumButtonCornerDp(7.dp, isCompact = true)
    val pillShape = androidx.compose.foundation.shape.CutCornerShape(cornerDp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
            .drawBehind {
                drawPremiumIndustrialButton3D(
                    topLeft = Offset.Zero,
                    buttonSize = size,
                    cornerRadiusDp = cornerDp,
                    accentColor = accentColor,
                    isPrimary = false,
                    isSelected = isSelected,
                    enabled = true
                )
            }
            .clip(pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            modifier = Modifier.graphicsLayer {
                translationY = autovexPremiumCapTranslationYPx(0f, this)
            },
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 11.5.sp,
                letterSpacing = 0.5.sp,
                color = if (isSelected) TextPrimary else TextSecondary
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FuelFormCard(
    uiState: FuelUiState,
    fuelTheme: AnimatedFuelVisualTheme,
    onFormDateTimeChanged: (Long) -> Unit,
    onFuelTypeChanged: (String) -> Unit,
    onCustomFuelTypeChanged: (String) -> Unit,
    onGasStationChanged: (String) -> Unit,
    onOdometerChanged: (String) -> Unit,
    onLitersChanged: (String) -> Unit,
    onPricePerLiterChanged: (String) -> Unit,
    onTotalPriceChanged: (String) -> Unit,
    onIsFullTankChanged: (Boolean) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSaveEntry: () -> Unit,
    onResetForm: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val dateOnlyStr = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
        .format(Date(uiState.formDateTimeMs))
    val timeOnlyStr = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
        .format(Date(uiState.formDateTimeMs))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_form_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Banner discreto quando em modo de edição
        if (uiState.isEditing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .opticalLiquidGlassSurface(cornerRadius = 12.dp, accentColor = fuelTheme.primary)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "EDITANDO ABASTECIMENTO",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = TextPrimary
                    )
                )
            }
        }

        // Linha flutuante de DATA e HORA em vidro óptico translúcido
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fuel_datetime_selector"),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1.08f)
                    .defaultMinSize(minHeight = 52.dp)
                    .opticalLiquidGlassChip(isSelected = false, accentColor = fuelTheme.primary, cornerRadius = 14.dp)
                    .clickable(enabled = !uiState.isSubmitting) { showDatePicker = true }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("fuel_date_btn"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = "Selecionar data do abastecimento",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "DATA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = dateOnlyStr,
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(0.92f)
                    .defaultMinSize(minHeight = 52.dp)
                    .opticalLiquidGlassChip(isSelected = false, accentColor = fuelTheme.primary, cornerRadius = 14.dp)
                    .clickable(enabled = !uiState.isSubmitting) { showTimePicker = true }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("fuel_time_btn"),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessTime,
                        contentDescription = "Selecionar hora do abastecimento",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "HORA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = timeOnlyStr,
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Seleção de Tipo de Combustível em cápsulas de vidro cristalino 3D sem cortes horizontais/verticais
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "COMBUSTÍVEL",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = TextPrimary
                )
            )
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fuel_type_selector_row"),
                contentPadding = PaddingValues(start = 2.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(FuelTypeCatalog.selectorOptions) { fuel ->
                    val isSelected = uiState.formFuelType.equals(fuel, ignoreCase = true)
                    val chipFuelAccent = FuelVisualTheme.fromFuelName(fuel).primary
                    FuelLiquidGlassCapsule(
                        label = fuel,
                        isSelected = isSelected,
                        selectedAccent = chipFuelAccent,
                        enabled = !uiState.isSubmitting,
                        onClick = { onFuelTypeChanged(fuel) },
                        testTag = "fuel_chip_${fuel.lowercase().replace(" ", "_")}"
                    )
                }
            }
        }

        // Painel de Vidro Óptico para os demais campos do registro de abastecimento
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .opticalLiquidGlassSurface(cornerRadius = 20.dp, accentColor = fuelTheme.primary)
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (uiState.formFuelType.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
                    CustomMetallicTextField(
                        value = uiState.formCustomFuelType,
                        onValueChange = onCustomFuelTypeChanged,
                        label = "Especificar Combustível",
                        placeholder = "Ex: Gasolina Podium, Biodiesel B20",
                        modifier = Modifier.testTag("fuel_custom_type_input")
                    )
                }

                // Posto de Combustível (Opcional)
                CustomMetallicTextField(
                    value = uiState.formGasStation,
                    onValueChange = onGasStationChanged,
                    label = "Nome do Posto (Opcional)",
                    placeholder = "Ex: Posto Shell Central",
                    modifier = Modifier.testTag("fuel_station_input")
                )

                // Odômetro Atual
                CustomMetallicTextField(
                    value = uiState.formOdometerStr,
                    onValueChange = onOdometerChanged,
                    label = "Odômetro Atual (km)",
                    placeholder = "Ex: 25.430",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.testTag("fuel_odometer_input")
                )

                // Quantidade de Litros & Preço por Litro
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomMetallicTextField(
                        value = uiState.formLitersStr,
                        onValueChange = onLitersChanged,
                        label = "Litros (L)",
                        placeholder = "Ex: 40.0",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fuel_liters_input")
                    )

                    CustomMetallicTextField(
                        value = uiState.formPricePerLiterStr,
                        onValueChange = onPricePerLiterChanged,
                        label = "Preço por Litro (R$/L)",
                        placeholder = "Ex: 5.59",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fuel_price_input")
                    )
                }

                val tankCapacity = uiState.vehicle?.tankCapacityLiters
                Text(
                    text = if (tankCapacity != null && tankCapacity > 0.0) {
                        "Limite por abastecimento: ${formatNumber(tankCapacity, 1)} L (capacidade configurada do tanque)."
                    } else {
                        "Atenção: configure a capacidade do tanque no perfil do veículo para liberar registros."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = if (tankCapacity != null && tankCapacity > 0.0) TextSecondary else TextPrimary
                    )
                )

                // Valor Total (Calculado ou Editado)
                CustomMetallicTextField(
                    value = uiState.formTotalPriceStr,
                    onValueChange = onTotalPriceChanged,
                    label = "Valor Total (R$)",
                    placeholder = "Ex: 223.60",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.testTag("fuel_total_input")
                )

                // Tipo de Abastecimento (Tanque Cheio vs Parcial) + texto explicativo obrigatório
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TIPO DE ABASTECIMENTO",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.5.sp,
                                color = TextPrimary
                            )
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FuelLiquidGlassCapsule(
                                label = "Tanque Cheio",
                                isSelected = uiState.formIsFullTank,
                                selectedAccent = fuelTheme.primary,
                                enabled = !uiState.isSubmitting,
                                onClick = { onIsFullTankChanged(true) },
                                testTag = "fuel_toggle_full_tank"
                            )

                            FuelLiquidGlassCapsule(
                                label = "Parcial",
                                isSelected = !uiState.formIsFullTank,
                                selectedAccent = fuelTheme.primary,
                                enabled = !uiState.isSubmitting,
                                onClick = { onIsFullTankChanged(false) },
                                testTag = "fuel_toggle_partial_tank"
                            )
                        }
                    }

                    Text(
                        text = "Marque somente quando completar o tanque.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            color = TextSecondary
                        )
                    )
                }

                // Observações Opcionais
                CustomMetallicTextField(
                    value = uiState.formNotes,
                    onValueChange = onNotesChanged,
                    label = "Observações (Opcional)",
                    placeholder = "Ex: Aditivo stp, calibragem 32 psi",
                    modifier = Modifier.testTag("fuel_notes_input")
                )

                // Mensagem de Erro de Validação (se houver)
                AnimatedVisibility(visible = uiState.formErrorMessage != null) {
                    uiState.formErrorMessage?.let { err ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x38FF3300))
                                .border(1.dp, Color(0xCCFF5533), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Botões de Ação
                val hasRequiredFields = uiState.formOdometerStr.isNotBlank() &&
                    uiState.formLitersStr.isNotBlank() &&
                    uiState.formPricePerLiterStr.isNotBlank() &&
                    uiState.formTotalPriceStr.isNotBlank() &&
                    (!uiState.formFuelType.equals(FuelTypeCatalog.OUTROS, ignoreCase = true) ||
                        uiState.formCustomFuelType.isNotBlank())

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutovexIndustrialButton(
                        text = if (uiState.isEditing) "ATUALIZAR" else "SALVAR ABASTECIMENTO",
                        icon = Icons.Filled.CheckCircle,
                        type = IndustrialButtonType.ORANGE_PRIMARY,
                        accentColor = fuelTheme.primary,
                        enabled = hasRequiredFields && !uiState.isSubmitting,
                        isLoading = uiState.isSubmitting,
                        onClick = onSaveEntry,
                        modifier = Modifier.weight(1f),
                        testTag = "fuel_save_btn"
                    )

                    if (uiState.isEditing) {
                        AutovexIndustrialButton(
                            text = "CANCELAR",
                            type = IndustrialButtonType.STEEL_SECONDARY,
                            enabled = !uiState.isSubmitting,
                            onClick = onResetForm,
                            modifier = Modifier.weight(0.75f),
                            testTag = "fuel_cancel_edit_btn"
                        )
                    } else {
                        AutovexIndustrialButton(
                            text = "LIMPAR",
                            type = IndustrialButtonType.STEEL_SECONDARY,
                            enabled = !uiState.isSubmitting,
                            onClick = onResetForm,
                            modifier = Modifier.weight(0.55f),
                            testTag = "fuel_clear_btn"
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.formDateTimeMs,
            onDismiss = { showDatePicker = false },
            onDateSelected = { updatedMs ->
                onFormDateTimeChanged(updatedMs)
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        AutovexTimePickerDialog(
            initialTimestampMs = uiState.formDateTimeMs,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { updatedMs ->
                onFormDateTimeChanged(updatedMs)
                showTimePicker = false
            }
        )
    }
}

@Composable
private fun FuelConsumptionCyclesPanel(
    automaticMeasurement: AutomaticMeasurementStatus,
    activeCycle: ActiveFuelCycleProgress?,
    completedCycles: List<FuelConsumptionCycle>
) {
    val parentFuelTheme = LocalFuelVisualTheme.current
    val cycleFuelTheme = rememberAnimatedFuelTheme(
        targetTheme = if (automaticMeasurement.isActive && !automaticMeasurement.activeFuelType.isNullOrBlank()) {
            FuelVisualTheme.fromFuelName(
                fuelName = automaticMeasurement.activeFuelType,
                isActive = true
            )
        } else {
            parentFuelTheme.source
        }
    )

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        accentColor = cycleFuelTheme.primary,
        testTag = "fuel_cycles_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MEDIÇÃO AUTOMÁTICA & CICLOS REAIS",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.4.sp,
                        color = TextPrimary
                    )
                )
                Text(
                    text = "${completedCycles.size} concluído(s)",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary
                    )
                )
            }

            // Status Automático da Medição (recuperado do Room)
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = if (automaticMeasurement.isActive) cycleFuelTheme.primary else cycleFuelTheme.highlight,
                hasAccentSeam = true,
                contentPadding = PaddingValues(10.dp),
                testTag = "fuel_measurement_status_card"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = automaticMeasurement.statusBadgeText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.5.sp,
                                color = TextPrimary
                            )
                        )
                        if (automaticMeasurement.isActive && activeCycle != null) {
                            Text(
                                text = "${activeCycle.partialEntries.size} parcial(is)",
                                style = AutovexNumericTypography.tabularAmount.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextSecondary
                                )
                            )
                        }
                    }

                    if (automaticMeasurement.isActive && activeCycle != null) {
                        val refDateStr = automaticMeasurement.referenceStartDateMs?.let {
                            SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(it))
                        } ?: "--"
                        val fuelLabel = automaticMeasurement.activeFuelType ?: activeCycle.referenceFullTank.fuelType
                        Text(
                            text = "Combustível em medição: $fuelLabel",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 11.sp
                            ),
                            modifier = Modifier.testTag("fuel_measurement_active_fuel")
                        )
                        Text(
                            text = "Início do ciclo: $refDateStr • Ref.: ${Formatters.formatNumber(activeCycle.referenceFullTank.odometer, 0)} km • Distância atual: ${Formatters.formatNumber(automaticMeasurement.currentCalculableDistanceKm, 0)} km",
                            style = AutovexNumericTypography.tabularAmount.copy(
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal
                            )
                        )
                    }

                    Text(
                        text = automaticMeasurement.guidanceMessage,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    )
                }
            }

            // Ciclo Ativo
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = cycleFuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp)
            ) {
                if (activeCycle == null) {
                    Text(
                        text = "Registre um abastecimento com Tanque Cheio para iniciar a referência do próximo ciclo real.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    )
                } else {
                    val fuelLabel = automaticMeasurement.activeFuelType ?: activeCycle.referenceFullTank.fuelType
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "CICLO ATIVO • $fuelLabel • Ref. ${Formatters.formatNumber(activeCycle.referenceFullTank.odometer, 0)} km",
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = TextPrimary
                            )
                        )
                        val partialCount = activeCycle.partialEntries.size
                        Text(
                            text = if (partialCount == 0) {
                                "Nenhum abastecimento parcial acumulado ainda. O próximo Tanque Cheio fechará este ciclo."
                            } else {
                                "$partialCount parcial(is) acumulado(s): ${Formatters.formatNumber(activeCycle.accumulatedPartialLiters, 2)} L • ${Formatters.formatCurrency(activeCycle.accumulatedPartialCost)}"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.5.sp
                            )
                        )
                    }
                }
            }

            // Ciclos Concluídos Preservados
            if (completedCycles.isNotEmpty()) {
                completedCycles.asReversed().forEach { cycle ->
                    val startDate = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
                        .format(Date(cycle.startEntry.timestamp))
                    val endDate = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
                        .format(Date(cycle.endEntry.timestamp))

                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = cycleFuelTheme.primary,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CICLO #${cycle.cycleNumber} • $startDate → $endDate",
                                    style = AutovexNumericTypography.tabularAmount.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = TextPrimary
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L",
                                    style = AutovexNumericTypography.kpiValue.copy(
                                        fontSize = 12.5.sp,
                                        color = TextPrimary
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = "${Formatters.formatNumber(cycle.distanceKm, 0)} km rodados • ${Formatters.formatNumber(cycle.totalLiters, 2)} L • ${Formatters.formatCurrency(cycle.totalCost)} (${Formatters.formatCurrency(cycle.costPerKm)}/km)",
                                style = AutovexNumericTypography.tabularAmount.copy(
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelLiquidGlassCapsule(
    label: String,
    isSelected: Boolean,
    selectedAccent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current
    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) {
            spring(stiffness = 780f, dampingRatio = 0.68f)
        } else {
            snap()
        },
        label = "fuel_capsule_press"
    )

    val cornerDp = autovexPremiumButtonCornerDp(7.dp, isCompact = true)
    val chipShape = androidx.compose.foundation.shape.CutCornerShape(cornerDp)
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag(testTag)
            .drawBehind {
                drawPremiumIndustrialButton3D(
                    topLeft = Offset.Zero,
                    buttonSize = size,
                    cornerRadiusDp = cornerDp,
                    accentColor = selectedAccent,
                    isPrimary = false,
                    isSelected = isSelected,
                    enabled = enabled,
                    pressProgress = pressProgress
                )
            }
            .clip(chipShape)
            .clickable(
                interactionSource = interactionSource,
                indication = if (enabled) ripple(color = Color.White) else null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            modifier = Modifier.graphicsLayer {
                translationX = autovexPremiumCapTranslationXPx(pressProgress, this)
                translationY = autovexPremiumCapTranslationYPx(pressProgress, this)
            },
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp,
                color = if (isSelected) TextPrimary else Color(0xEBFFFFFF)
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CustomMetallicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexGlassTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, color = TextSecondary)) },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall.copy(color = TextMuted)) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        accentColor = fuelTheme.primary,
        cornerRadius = 14.dp,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun FuelFilterBar(
    selectedPeriod: FuelPeriodFilter,
    selectedFuelType: String,
    customPeriodLabel: String? = null,
    onSetPeriodFilter: (FuelPeriodFilter) -> Unit,
    onSetFuelTypeFilter: (String) -> Unit,
    onClearFilters: () -> Unit = {}
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val hasActiveFilter = !FuelRefuelStatsEngine.isAllFilter(selectedFuelType) ||
        selectedPeriod != FuelPeriodFilter.ALL ||
        !customPeriodLabel.isNullOrBlank()
    val activeFuelDisplay = FuelRefuelStatsEngine.filterLabelForDisplay(selectedFuelType)

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "fuel_filter_bar"
    ) {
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
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = "Filtros",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasActiveFilter) {
                            "FILTRO: ${activeFuelDisplay.uppercase()}"
                        } else {
                            "FILTRAR HISTÓRICO"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 0.5.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasActiveFilter) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fuelTheme.primary.copy(alpha = 0.22f))
                            .border(1.dp, fuelTheme.highlight.copy(alpha = 0.72f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearFilters)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("btn_fuel_filter_clear"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = "Limpar filtros do histórico",
                            tint = TextPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Limpar",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }
                }
            }

            if (!customPeriodLabel.isNullOrBlank()) {
                Text(
                    text = "Período preservado dos gráficos: $customPeriodLabel",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = fuelTheme.highlight
                    ),
                    modifier = Modifier.testTag("fuel_filter_custom_period_badge")
                )
            }

            // Filtro por Período
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(FuelPeriodFilter.values()) { period ->
                    val isSelected = customPeriodLabel.isNullOrBlank() && selectedPeriod == period
                    Box(
                        modifier = Modifier
                            .opticalLiquidGlassChip(
                                isSelected = isSelected,
                                accentColor = fuelTheme.primary,
                                cornerRadius = 12.dp
                            )
                            .clickable { onSetPeriodFilter(period) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                        )
                    }
                }
            }

            // Filtro por Família e Combustível Específico
            val filterOptions: List<Pair<String, String>> = listOf(
                FuelRefuelStatsEngine.FILTER_ALL to "TODOS",
                FuelFamily.GASOLINA.filterToken to "Família Gasolina",
                FuelFamily.DIESEL.filterToken to "Família Diesel"
            ) + FuelTypeCatalog.selectorOptions.map { it to it }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("fuel_filter_category_row")
            ) {
                items(filterOptions) { (token, label) ->
                    val isSelected = when {
                        FuelRefuelStatsEngine.isAllFilter(token) ->
                            FuelRefuelStatsEngine.isAllFilter(selectedFuelType)
                        FuelRefuelStatsEngine.resolveFamilyFilter(token) != null ->
                            FuelRefuelStatsEngine.resolveFamilyFilter(selectedFuelType) ==
                                FuelRefuelStatsEngine.resolveFamilyFilter(token)
                        else ->
                            selectedFuelType.equals(token, ignoreCase = true)
                    }
                    val chipAccent = when {
                        FuelRefuelStatsEngine.isAllFilter(token) -> fuelTheme.primary
                        token == FuelFamily.GASOLINA.filterToken -> FuelVisualTheme.fromFuelName(FuelTypeCatalog.GASOLINA_COMUM).primary
                        token == FuelFamily.DIESEL.filterToken -> FuelVisualTheme.fromFuelName(FuelTypeCatalog.DIESEL_S10).primary
                        else -> FuelVisualTheme.fromFuelName(token).primary
                    }
                    Box(
                        modifier = Modifier
                            .opticalLiquidGlassChip(
                                isSelected = isSelected,
                                accentColor = chipAccent,
                                cornerRadius = 12.dp
                            )
                            .clickable { onSetFuelTypeFilter(token) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("fuel_filter_chip_${token.lowercase().replace(":", "_").replace(" ", "_")}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FuelHistoryItemCard(
    entry: FuelEntryEntity,
    cycleKmL: Double?,
    onShowDetail: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val entryAccent = FuelVisualTheme.fromFuelName(entry.fuelType).primary
    val dateStr = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault()).format(Date(entry.timestamp))

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = entry.isFullTank,
        accentColor = fuelTheme.primary,
        testTag = "fuel_history_item_${entry.id}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Linha Superior: Data, Posto e Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateStr,
                        style = AutovexNumericTypography.tabularAmount.copy(
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    if (entry.gasStation.isNotBlank()) {
                        Text(
                            text = entry.gasStation,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Badge Tanque Cheio/Parcial
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(entryAccent.copy(alpha = 0.24f))
                            .border(1.dp, entryAccent.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (entry.isFullTank) "CHEIO" else "PARCIAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                    }

                    // Badge Consumo Real km/L (se disponível)
                    if (cycleKmL != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(fuelTheme.primary.copy(alpha = 0.24f))
                                .border(1.dp, fuelTheme.highlight.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${Formatters.formatNumber(cycleKmL, 1)} km/L",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }
            }

            // Valores de Abastecimento em cavidade rebaixada
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${entry.fuelType} • ${Formatters.formatNumber(entry.liters, 2)} L",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.formatCurrency(entry.pricePerLiter)}/L • ${Formatters.formatNumber(entry.odometer, 0)} km",
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Formatters.formatCurrency(entry.totalPrice),
                        style = AutovexNumericTypography.kpiValue.copy(
                            fontSize = 15.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Linha de Ações (Detalhes, Editar, Excluir) em botões de vidro 3D alto-relevo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexGlassActionButton(
                    text = "DETALHES",
                    icon = Icons.Filled.Info,
                    accentColor = fuelTheme.primary,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = onShowDetail
                )
                AutovexGlassActionButton(
                    text = "EDITAR",
                    icon = Icons.Filled.Edit,
                    accentColor = fuelTheme.primary,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = onEdit
                )
                AutovexGlassActionButton(
                    text = "EXCLUIR",
                    icon = Icons.Filled.Delete,
                    accentColor = Color(0xFFFF6B7A),
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun EmptyFuelHistoryCard() {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "empty_fuel_history_card"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.LocalGasStation,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Nenhum abastecimento encontrado",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Cadastre um novo abastecimento para iniciar o cálculo de consumo real.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            )
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    entry: FuelEntryEntity,
    isDeleting: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(entry.timestamp))

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = {
            Text(
                text = "EXCLUIR ABASTECIMENTO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        },
        text = {
            Text(
                text = "Deseja realmente excluir o abastecimento de ${Formatters.formatCurrency(entry.totalPrice)} (${Formatters.formatNumber(entry.liters, 1)} L) realizado em $dateStr?\n\nEsta ação não poderá ser desfeita.",
                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
            )
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "CONFIRMAR",
                type = IndustrialButtonType.ORANGE_PRIMARY,
                accentColor = Color(0xFFFF5252),
                enabled = !isDeleting,
                isLoading = isDeleting,
                onClick = onConfirm,
                height = 42.dp,
                testTag = "fuel_confirm_delete_btn"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                enabled = !isDeleting,
                accentColor = fuelTheme.highlight
            )
        },
        containerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun FuelDetailModal(
    entry: FuelEntryEntity,
    cycleKmL: Double?,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(entry.timestamp))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocalGasStation,
                    contentDescription = null,
                    tint = fuelTheme.highlight,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "DETALHES DO ABASTECIMENTO",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.4.sp,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow(label = "Data e Hora", value = dateStr)
                DetailRow(label = "Combustível", value = entry.fuelType)
                DetailRow(label = "Posto", value = entry.gasStation.ifBlank { "Não informado" })
                DetailRow(label = "Quilometragem", value = "${Formatters.formatNumber(entry.odometer, 0)} km")
                DetailRow(label = "Litros Abastecidos", value = "${Formatters.formatNumber(entry.liters, 2)} L")
                DetailRow(label = "Preço por Litro", value = Formatters.formatCurrency(entry.pricePerLiter))
                DetailRow(label = "Valor Total Gasto", value = Formatters.formatCurrency(entry.totalPrice))
                DetailRow(label = "Tipo de Tanque", value = if (entry.isFullTank) "Tanque Cheio" else "Abastecimento Parcial")
                DetailRow(
                    label = "Consumo Real do Ciclo",
                    value = cycleKmL?.let { "${Formatters.formatNumber(it, 1)} km/L" } ?: "Insuficiente (Aguardando novo Tanque Cheio)"
                )
                if (entry.notes.isNotBlank()) {
                    DetailRow(label = "Observações", value = entry.notes)
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary,
                isPrimary = true
            )
        },
        containerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
        Text(
            text = value,
            style = AutovexNumericTypography.tabularAmount.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )
    }
}
