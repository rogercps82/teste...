package com.example.features.fuel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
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
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelTypeCatalog
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.AutovexTelemetryCard
import com.example.ui.components.AutovexTimePickerDialog
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.TelemetryChartType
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
    onNavigateToSmartTimeline: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onDismissUserMessage()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("fuel_screen"),
        color = Color(0xFF07090C)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header do Módulo
                FuelHeaderPanel(
                    vehicleModel = uiState.vehicle?.let { "${it.brand} ${it.model}" } ?: "Meu Veículo",
                    onNavigateBack = onNavigateBack
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .testTag("fuel_scroll_container"),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Resumo de Telemetria de Combustível (6 Indicadores Reais)
                    item {
                        FuelTelemetryGrid(uiState = uiState)
                    }

                    // Chaves de Aba (ABASTECER vs HISTÓRICO)
                    item {
                        FuelTabSelector(
                            selectedTab = uiState.selectedTab,
                            onSelectTab = onSelectTab,
                            historyCount = uiState.allEntries.size
                        )
                    }

                    if (uiState.selectedTab == 0) {
                        // FORMULÁRIO DE ABASTECIMENTO
                        item {
                            FuelFormCard(
                                uiState = uiState,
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
                                accentColor = Color(0xFF00E5FF),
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
                                            tint = Color(0xFF00E5FF),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "LINHA DO TEMPO INTELIGENTE",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFF3F6FA)
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Histórico unificado: abastecimentos, ciclos, manutenção e pedágios",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.5.sp,
                                                    color = Color(0xFF9EB0C4)
                                                )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ABRIR ➔",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF00E5FF),
                                            fontSize = 10.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // HISTÓRICO DE ABASTECIMENTOS
                        item {
                            FuelFilterBar(
                                selectedPeriod = uiState.selectedPeriodFilter,
                                selectedFuelType = uiState.selectedFuelTypeFilter,
                                onSetPeriodFilter = onSetPeriodFilter,
                                onSetFuelTypeFilter = onSetFuelTypeFilter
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
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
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

@Composable
private fun FuelHeaderPanel(
    vehicleModel: String,
    onNavigateBack: () -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 0.dp,
        hasOrangeBottomGlow = true,
        hasRivets = false,
        testTag = "fuel_header_panel"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color(0xFFFF9900)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MÓDULO DE COMBUSTÍVEL",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFF0F5FA)
                    )
                )
                Text(
                    text = "$vehicleModel • Telemetria Offline",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        color = Color(0xFFFF9900)
                    )
                )
            }
            Icon(
                imageVector = Icons.Filled.LocalGasStation,
                contentDescription = "Combustível",
                tint = Color(0xFFFF9900),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun FuelTelemetryGrid(uiState: FuelUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutovexTelemetryCard(
                title = "Total Gasto",
                value = Formatters.formatCurrency(uiState.totalSpent),
                unit = null,
                icon = Icons.Filled.LocalGasStation,
                iconColor = Color(0xFFFF9900),
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.accumulatedSpentSeries,
                testTag = "fuel_card_total_spent",
                modifier = Modifier.weight(1f)
            )

            AutovexTelemetryCard(
                title = "Litros no Mês",
                value = Formatters.formatNumber(uiState.monthLiters, 1),
                unit = "L",
                icon = Icons.Filled.EvStation,
                iconColor = Color(0xFFFFB800),
                chartType = TelemetryChartType.ORANGE_BARS,
                chartValues = uiState.miniCharts.monthFuelLitersSeries,
                testTag = "fuel_card_month_liters",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val realKmLStr = uiState.realKmL?.let { Formatters.formatNumber(it, 1) } ?: "--"
            AutovexTelemetryCard(
                title = "Consumo Médio",
                value = realKmLStr,
                unit = if (uiState.realKmL != null) "km/L" else null,
                icon = Icons.Filled.Speed,
                iconColor = Color(0xFF00E5FF),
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
                icon = Icons.Filled.LocalGasStation,
                iconColor = Color(0xFFFF9900),
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.costPerKmSeries,
                testTag = "fuel_card_cost_per_km",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutovexTelemetryCard(
                title = "Distância Total",
                value = Formatters.formatNumber(uiState.totalDistanceKm, 0),
                unit = "km",
                icon = Icons.Filled.Speed,
                iconColor = Color(0xFF00E5FF),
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
                icon = Icons.Filled.EvStation,
                iconColor = Color(0xFFFFB800),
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
    historyCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FuelModeTabButton(
            label = "ABASTECER",
            icon = Icons.Filled.AddCircle,
            isSelected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            testTag = "fuel_tab_register",
            modifier = Modifier.weight(1f)
        )
        FuelModeTabButton(
            label = "HISTÓRICO ($historyCount)",
            icon = Icons.Filled.History,
            isSelected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            testTag = "fuel_tab_history",
            modifier = Modifier.weight(1f)
        )
        FuelModeTabButton(
            label = "SIMULADOR",
            icon = Icons.Filled.Calculate,
            isSelected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            testTag = "fuel_tab_simulator",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FuelModeTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val accentColor = if (isSelected) Color(0xFFFF9900) else Color(0xFF00E5FF)
    val contentColor = if (isSelected) Color.White else Color(0xFF9EADBD)
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier,
        isSelected = isSelected,
        accentColor = accentColor,
        cutCornerSize = 6.dp,
        extrudeX = 3.dp,
        extrudeY = 4.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
        testTag = testTag
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) accentColor else contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 9.5.sp,
                    color = contentColor
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FuelFormCard(
    uiState: FuelUiState,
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

    AutovexMetallicPanel(
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = true,
        testTag = "fuel_form_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Título do Formulário + Seletor Editável de Data e Hora
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (uiState.isEditing) "EDITAR ABASTECIMENTO" else "NOVO ABASTECIMENTO",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF9900)
                    )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_datetime_selector"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutovexInsetField(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(enabled = !uiState.isSubmitting) { showDatePicker = true },
                        cutCornerSize = 6.dp,
                        accentColor = Color(0xFFFF9900),
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                        testTag = "fuel_date_btn"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "Selecionar data do abastecimento",
                                tint = Color(0xFFFF9900),
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = "DATA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        color = Color(0xFF8CA0B5)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = dateOnlyStr,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF2F6FA)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    AutovexInsetField(
                        modifier = Modifier
                            .weight(0.8f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(enabled = !uiState.isSubmitting) { showTimePicker = true },
                        cutCornerSize = 6.dp,
                        accentColor = Color(0xFF00E5FF),
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                        testTag = "fuel_time_btn"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccessTime,
                                contentDescription = "Selecionar hora do abastecimento",
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = "HORA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        color = Color(0xFF8CA0B5)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = timeOnlyStr,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF2F6FA)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Seleção de Tipo de Combustível
            Text(
                text = "Combustível",
                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFC4D2E1))
            )
            LazyRow(
                modifier = Modifier.testTag("fuel_type_selector_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(FuelTypeCatalog.selectorOptions) { fuel ->
                    val isSelected = uiState.formFuelType.equals(fuel, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("fuel_chip_${fuel.lowercase().replace(" ", "_")}")
                            .clip(CutCornerShape(6.dp))
                            .background(
                                if (isSelected) Brush.horizontalGradient(
                                    listOf(Color(0xFF803300), Color(0xFFFF6600))
                                ) else Brush.horizontalGradient(
                                    listOf(Color(0xFF222B36), Color(0xFF161C24))
                                )
                            )
                            .border(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) Color(0xFFFF9900) else Color(0xFF384656),
                                CutCornerShape(6.dp)
                            )
                            .clickable(enabled = !uiState.isSubmitting) { onFuelTypeChanged(fuel) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = fuel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else Color(0xFF9EADBD)
                            )
                        )
                    }
                }
            }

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

            // Quilometragem Atual
            CustomMetallicTextField(
                value = uiState.formOdometerStr,
                onValueChange = onOdometerChanged,
                label = "Quilometragem Atual (km)",
                placeholder = "Ex: 231142",
                keyboardType = KeyboardType.Number,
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
                    color = if (tankCapacity != null && tankCapacity > 0.0) Color(0xFF8CA0B5) else Color(0xFFFFB800)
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tipo de Abastecimento",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFC4D2E1))
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (uiState.formIsFullTank) Color(0xFFFF6600) else Color(0xFF1E2632))
                                .border(
                                    1.dp,
                                    if (uiState.formIsFullTank) Color(0xFFFFB800) else Color(0xFF384656),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = !uiState.isSubmitting) { onIsFullTankChanged(true) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("fuel_toggle_full_tank"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tanque Cheio",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.formIsFullTank) Color.White else Color(0xFF8CA0B5)
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (!uiState.formIsFullTank) Color(0xFF00E5FF) else Color(0xFF1E2632))
                                .border(
                                    1.dp,
                                    if (!uiState.formIsFullTank) Color(0xFF66EFFF) else Color(0xFF384656),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable(enabled = !uiState.isSubmitting) { onIsFullTankChanged(false) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("fuel_toggle_partial_tank"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Parcial",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (!uiState.formIsFullTank) Color(0xFF07090C) else Color(0xFF8CA0B5)
                                )
                            )
                        }
                    }
                }

                Text(
                    text = "Marque somente quando completar o tanque.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = Color(0xFF9EADBD)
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
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x35FF3300))
                            .border(1.dp, Color(0xFFFF3300), RoundedCornerShape(6.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFFF8888),
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Botões de Ação Industriais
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
                        modifier = Modifier.weight(0.8f),
                        testTag = "fuel_cancel_edit_btn"
                    )
                } else {
                    AutovexIndustrialButton(
                        text = "LIMPAR",
                        type = IndustrialButtonType.STEEL_SECONDARY,
                        enabled = !uiState.isSubmitting,
                        onClick = onResetForm,
                        modifier = Modifier.weight(0.6f),
                        testTag = "fuel_clear_btn"
                    )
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
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00E5FF)
                    )
                )
                Text(
                    text = "${completedCycles.size} concluído(s)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF9EADBD)
                    )
                )
            }

            // Status Automático da Medição (recuperado do Room)
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = if (automaticMeasurement.isActive) Color(0xFF00E5FF) else Color(0xFFFF8800),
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = if (automaticMeasurement.isActive) Color(0xFF00E5FF) else Color(0xFFFFB800)
                            )
                        )
                        if (automaticMeasurement.isActive && activeCycle != null) {
                            Text(
                                text = "${activeCycle.partialEntries.size} parcial(is)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFFFB800)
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF00E5FF),
                                fontSize = 11.sp
                            ),
                            modifier = Modifier.testTag("fuel_measurement_active_fuel")
                        )
                        Text(
                            text = "Início do ciclo: $refDateStr • Ref.: ${Formatters.formatNumber(activeCycle.referenceFullTank.odometer, 0)} km • Distância atual: ${Formatters.formatNumber(automaticMeasurement.currentCalculableDistanceKm, 0)} km",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFD6E2EE),
                                fontSize = 11.sp
                            )
                        )
                    }

                    Text(
                        text = automaticMeasurement.guidanceMessage,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFF9EADBD),
                            fontSize = 11.5.sp
                        )
                    )
                }
            }

            // Ciclo Ativo
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = Color(0xFF00E5FF),
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp)
            ) {
                if (activeCycle == null) {
                    Text(
                        text = "Registre um abastecimento com Tanque Cheio para iniciar a referência do próximo ciclo real.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFF8CA0B5),
                            fontSize = 11.5.sp
                        )
                    )
                } else {
                    val fuelLabel = automaticMeasurement.activeFuelType ?: activeCycle.referenceFullTank.fuelType
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "CICLO ATIVO • $fuelLabel • Ref. ${Formatters.formatNumber(activeCycle.referenceFullTank.odometer, 0)} km",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFB800)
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
                                color = Color(0xFFD6E2EE),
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
                        accentColor = Color(0xFF00E5FF),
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF2F6FA)
                                    ),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${Formatters.formatNumber(cycle.kmPerLiter, 2)} km/L",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF00E5FF)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = "${Formatters.formatNumber(cycle.distanceKm, 0)} km rodados • ${Formatters.formatNumber(cycle.totalLiters, 2)} L • ${Formatters.formatCurrency(cycle.totalCost)} (${Formatters.formatCurrency(cycle.costPerKm)}/km)",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFF9EADBD),
                                    fontSize = 11.sp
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
private fun CustomMetallicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)) },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF5A6B7E))) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFFFF9900),
            unfocusedBorderColor = Color(0xFF384656),
            focusedContainerColor = Color(0xFF161C24),
            unfocusedContainerColor = Color(0xFF11161E),
            focusedTextColor = Color(0xFFF2F6FA),
            unfocusedTextColor = Color(0xFFD6E2EE),
            focusedLabelColor = Color(0xFFFF9900),
            unfocusedLabelColor = Color(0xFF9EADBD)
        ),
        shape = CutCornerShape(6.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun FuelFilterBar(
    selectedPeriod: FuelPeriodFilter,
    selectedFuelType: String,
    onSetPeriodFilter: (FuelPeriodFilter) -> Unit,
    onSetFuelTypeFilter: (String) -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = "Filtros",
                    tint = Color(0xFFFF9900),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "FILTRAR HISTÓRICO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC4D2E1)
                    )
                )
            }

            // Filtro por Período
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(FuelPeriodFilter.values()) { period ->
                    val isSelected = selectedPeriod == period
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color(0xFFFF6600) else Color(0xFF1E2632))
                            .clickable { onSetPeriodFilter(period) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else Color(0xFF8CA0B5)
                            )
                        )
                    }
                }
            }

            // Filtro por Combustível
            val filterFuelTypes = listOf("TODOS") + FuelTypeCatalog.selectorOptions
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filterFuelTypes) { fuel ->
                    val isSelected = selectedFuelType.equals(fuel, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color(0xFF00E5FF) else Color(0xFF1E2632))
                            .clickable { onSetFuelTypeFilter(fuel) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = fuel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color(0xFF07090C) else Color(0xFF8CA0B5)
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
    val dateStr = SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale.getDefault()).format(Date(entry.timestamp))

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = entry.isFullTank,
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
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFF9900),
                            fontSize = 11.sp
                        )
                    )
                    if (entry.gasStation.isNotBlank()) {
                        Text(
                            text = entry.gasStation,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF2F6FA)
                            )
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Badge Tanque Cheio/Parcial
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (entry.isFullTank) Color(0x35FF6600) else Color(0x3500E5FF))
                            .border(1.dp, if (entry.isFullTank) Color(0xFFFF6600) else Color(0xFF00E5FF), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (entry.isFullTank) "CHEIO" else "PARCIAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.isFullTank) Color(0xFFFF9900) else Color(0xFF00E5FF)
                            )
                        )
                    }

                    // Badge Consumo Real km/L (se disponível)
                    if (cycleKmL != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x3500E5FF))
                                .border(1.dp, Color(0xFF00E5FF), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${Formatters.formatNumber(cycleKmL, 1)} km/L",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF00E5FF)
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
                accentColor = if (entry.isFullTank) Color(0xFFFF9900) else Color(0xFF00E5FF),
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
                                color = Color(0xFFD6E2EE)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.formatCurrency(entry.pricePerLiter)}/L • ${Formatters.formatNumber(entry.odometer, 0)} km",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF8EA2B8)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = Formatters.formatCurrency(entry.totalPrice),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFB800)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Linha de Ações (Detalhes, Editar, Excluir)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onShowDetail) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Detalhes",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "DETALHES",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF00E5FF))
                    )
                }

                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar",
                        tint = Color(0xFFFF9900),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "EDITAR",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFF9900))
                    )
                }

                TextButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Excluir",
                        tint = Color(0xFFFF4444),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "EXCLUIR",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFF4444))
                    )
                }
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
                tint = Color(0xFF4A586A),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Nenhum abastecimento encontrado",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFC4D2E1)
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Cadastre um novo abastecimento para iniciar o cálculo de consumo real.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = Color(0xFF8697A8),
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
    val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(entry.timestamp))

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = {
            Text(
                text = "EXCLUIR ABASTECIMENTO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF4444)
                )
            )
        },
        text = {
            Text(
                text = "Deseja realmente excluir o abastecimento de ${Formatters.formatCurrency(entry.totalPrice)} (${Formatters.formatNumber(entry.liters, 1)} L) realizado em $dateStr?\n\nEsta ação não poderá ser desfeita.",
                style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD6E2EE))
            )
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "CONFIRMAR",
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !isDeleting,
                isLoading = isDeleting,
                onClick = onConfirm,
                height = 42.dp,
                testTag = "fuel_confirm_delete_btn"
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting
            ) {
                Text(
                    text = "CANCELAR",
                    style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF9EADBD))
                )
            }
        },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp)
    )
}

@Composable
private fun FuelDetailModal(
    entry: FuelEntryEntity,
    cycleKmL: Double?,
    onDismiss: () -> Unit
) {
    val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(entry.timestamp))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocalGasStation,
                    contentDescription = null,
                    tint = Color(0xFFFF9900),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "DETALHES DO ABASTECIMENTO",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF2F6FA)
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
            TextButton(onClick = onDismiss) {
                Text(
                    text = "FECHAR",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF9900)
                    )
                )
            }
        },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp)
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
            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8CA0B5))
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF2F6FA)
            )
        )
    }
}
