package com.example.features.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.util.Formatters
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.MaintenanceDueStatus
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.AutovexTelemetryCard
import com.example.ui.components.AutovexVehicleHero
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.TelemetryChartType
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexFuelPalette
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onUpdateOdometer: (Double) -> Unit,
    onQuickFuel: (odometer: Double, liters: Double, price: Double, type: String, isFullTank: Boolean) -> Unit,
    onConfirmMaintenance: (planId: Long, completedKm: Double, paidValue: Double?, workshop: String, notes: String) -> Unit,
    onNavigateToVehicle: () -> Unit,
    onNavigateToMaintenance: () -> Unit,
    onNavigateToBackup: () -> Unit,
    onDismissMessage: () -> Unit,
    onNavigateToFinancial: () -> Unit = {},
    onNavigateToPerformance: () -> Unit = {},
    onNavigateToIntelligence: () -> Unit = {},
    onNavigateToAlerts: () -> Unit = {},
    onNavigateToTolls: () -> Unit = {},
    onNavigateToSmartTimeline: () -> Unit = {},
    onNavigateToGeneralReport: () -> Unit = {},
    onNavigateToTrips: () -> Unit = {},
    onNavigateToRevenues: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showOdometerDialog by remember { mutableStateOf(false) }
    var showFuelDialog by remember { mutableStateOf(false) }
    var planToConfirmFromCockpit by remember { mutableStateOf<MaintenancePlanEntity?>(null) }
    var odometerInputValue by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    AutovexHudBackground(modifier = modifier) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AutovexLoadingState(
                    message = "SINCRONIZANDO COCKPIT",
                    subtitle = "Carregando telemetria offline do veículo..."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dashboard_scroll_container"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. CABEÇALHO SUPERIOR + IDENTIFICAÇÃO DO VEÍCULO + CARRO HOLOGRÁFICO
                item {
                    AutovexVehicleHero(
                        vehicle = uiState.vehicle,
                        onVehicleClick = onNavigateToVehicle
                    )
                }

                // 2. PAINEL DE MEDIÇÃO AUTOMÁTICA DE CONSUMO (100% BASEADO NO ROOM)
                item {
                    AutomaticMeasurementPanel(
                        uiState = uiState,
                        onAbastecerClick = { showFuelDialog = true },
                        onAdjustOdometerClick = {
                            odometerInputValue = uiState.vehicle?.currentOdometer?.let {
                                String.format(Locale.US, "%.0f", it)
                            } ?: ""
                            showOdometerDialog = true
                        },
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 3. MANUTENÇÃO PREVENTIVA E ALERTAS DO COCKPIT
                item {
                    CockpitMaintenancePanel(
                        uiState = uiState,
                        onNavigateToMaintenance = onNavigateToMaintenance,
                        onQuickConfirmPlan = { plan -> planToConfirmFromCockpit = plan },
                        onNavigateToAlerts = onNavigateToAlerts,
                        onNavigateToBackup = onNavigateToBackup,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 3B. CENTRAL DO VEÍCULO (ATALHOS REAIS SEM MÓDULOS TÉCNICOS)
                item {
                    CockpitShortcutsPanel(
                        activeAlertsCount = uiState.activeAlertsCount,
                        onNavigateToPerformance = onNavigateToPerformance,
                        onNavigateToFinancial = onNavigateToFinancial,
                        onNavigateToIntelligence = onNavigateToIntelligence,
                        onNavigateToAlerts = onNavigateToAlerts,
                        onNavigateToTolls = onNavigateToTolls,
                        onNavigateToSmartTimeline = onNavigateToSmartTimeline,
                        onNavigateToGeneralReport = onNavigateToGeneralReport,
                        onNavigateToTrips = onNavigateToTrips,
                        onNavigateToRevenues = onNavigateToRevenues,
                        onNavigateToBackup = onNavigateToBackup,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 4. RESUMO DO MÊS + GASTO ACUMULADO TOTAL
                item {
                    MonthSummarySection(
                        uiState = uiState,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 5. GRID DE TELEMETRIA DE COMBUSTÍVEL EM DUAS COLUNAS
                item {
                    TwoColumnTelemetryGrid(
                        uiState = uiState,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 6. PAINEL DO ÚLTIMO ABASTECIMENTO
                item {
                    LastFuelEntryPanel(
                        uiState = uiState,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(30.dp))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    if (showOdometerDialog) {
        OdometerUpdateDialog(
            currentKm = uiState.vehicle?.currentOdometer ?: 0.0,
            initialValue = odometerInputValue,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { showOdometerDialog = false },
            onConfirm = { newKm ->
                onUpdateOdometer(newKm)
                showOdometerDialog = false
            }
        )
    }

    if (showFuelDialog) {
        QuickFuelDialog(
            currentOdometer = uiState.vehicle?.currentOdometer ?: 0.0,
            tankCapacityLiters = uiState.vehicle?.tankCapacityLiters,
            defaultFuelType = FuelTypeCatalog.resolveFormDefault(uiState.vehicle?.fuelType),
            isSubmitting = uiState.isSubmitting,
            onDismiss = { showFuelDialog = false },
            onConfirm = { odometer, liters, price, type, isFullTank ->
                onQuickFuel(odometer, liters, price, type, isFullTank)
                showFuelDialog = false
            }
        )
    }

    planToConfirmFromCockpit?.let { plan ->
        CockpitMaintenanceConfirmDialog(
            plan = plan,
            currentOdometer = uiState.vehicle?.currentOdometer ?: 0.0,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { planToConfirmFromCockpit = null },
            onConfirm = { completedKm, paidValue, workshop, notes ->
                onConfirmMaintenance(plan.id, completedKm, paidValue, workshop, notes)
                planToConfirmFromCockpit = null
            }
        )
    }
}

@Composable
private fun AutomaticMeasurementPanel(
    uiState: DashboardUiState,
    onAbastecerClick: () -> Unit,
    onAdjustOdometerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val measurement = uiState.automaticMeasurement
    val isActive = measurement.isActive

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        testTag = "panel_measurement_in_progress"
    ) {
        Column {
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
                        tint = if (isActive) Color(0xFFFF7A00) else Color(0xFF00E5FF),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MEDIÇÃO AUTOMÁTICA",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = Color(0xFFF0F4FA),
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                AnimatedContent(
                    targetState = Pair(isActive, measurement.statusBadgeText),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "dashboard_measurement_badge"
                ) { (activeFlag, badgeText) ->
                    Box(
                        modifier = Modifier
                            .testTag("badge_measurement_status")
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (activeFlag) {
                                    Brush.horizontalGradient(listOf(Color(0xFF3B1D0E), Color(0xFF24140D)))
                                } else {
                                    Brush.horizontalGradient(listOf(Color(0xFF1A222D), Color(0xFF12171F)))
                                }
                            )
                            .border(
                                1.dp,
                                if (activeFlag) AutovexColors.OrangePrimary else AutovexColors.CyanNeon.copy(alpha = 0.6f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (activeFlag) Color(0xFFFF9900) else AutovexColors.CyanNeon)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = if (activeFlag) Color(0xFFFFB300) else AutovexColors.CyanNeon
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (isActive && !measurement.activeFuelType.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                AutovexInsetField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("measurement_active_fuel_banner"),
                    cutCornerSize = 5.dp,
                    accentColor = Color(0xFF00E5FF),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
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
                                imageVector = Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Combustível em medição:",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = Color(0xFF9EB0C5)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = measurement.activeFuelType.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = Color(0xFF00E5FF)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexInsetField(
                    modifier = Modifier
                        .weight(1.2f)
                        .clickable(onClick = onAdjustOdometerClick)
                        .testTag("tile_reference_odometer"),
                    cutCornerSize = 6.dp,
                    accentColor = Color(0xFFFF7A00),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(7.dp)
                ) {
                    Column {
                        Text(
                            text = if (isActive) "Km Inicial Ciclo" else "Odômetro Atual",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                color = Color(0xFFACC0D6)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        val shownKm = if (isActive && measurement.referenceStartOdometer != null) {
                            measurement.referenceStartOdometer
                        } else {
                            uiState.vehicle?.currentOdometer
                        }
                        val kmDisplay = shownKm?.let { Formatters.formatNumber(it, 0) } ?: "--"
                        val kmValueStr = "$kmDisplay km"

                        Text(
                            text = kmValueStr,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (kmValueStr.length >= 10) 11.sp else 12.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFF1F5FA)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(0xFFFF7A00))
                        )
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.weight(1.25f),
                    cutCornerSize = 6.dp,
                    accentColor = Color(0xFF00E5FF),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(7.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Parciais / Dist.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = Color(0xFFACC0D6)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        val partialStr = if (isActive) {
                            "${measurement.partialFillsCount} parc. • ${Formatters.formatNumber(measurement.currentCalculableDistanceKm, 0)} km"
                        } else {
                            "--"
                        }
                        Text(
                            text = partialStr,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (partialStr.length >= 14) 9.5.sp else 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFFF1F5FA)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFFF6600), Color(0xFFFF9922), Color(0xFF00E5FF))
                                    )
                                )
                        )
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.weight(1.0f),
                    cutCornerSize = 6.dp,
                    accentColor = Color(0xFFFFB800),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(7.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Início",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = Color(0xFFACC0D6)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = Color(0xFFFFB800),
                                modifier = Modifier.size(11.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isActive && measurement.referenceStartDateMs != null) {
                                Formatters.formatShortDate(measurement.referenceStartDateMs)
                            } else {
                                "--/--/----"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE2EAF4)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                accentColor = if (isActive) Color(0xFFFF7A00) else Color(0xFF00E5FF),
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = measurement.guidanceMessage,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        color = Color(0xFFD6E2EE)
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexIndustrialButton(
                    text = "+ ABASTECER",
                    icon = Icons.Filled.LocalGasStation,
                    onClick = onAbastecerClick,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    enabled = !uiState.isSubmitting,
                    isLoading = uiState.isSubmitting,
                    modifier = Modifier.weight(1.2f),
                    testTag = "btn_abastecer_cockpit"
                )
                AutovexIndustrialButton(
                    text = "ODÔMETRO",
                    onClick = onAdjustOdometerClick,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.weight(0.8f),
                    testTag = "btn_adjust_odometer_cockpit"
                )
            }
        }
    }
}

@Composable
private fun CockpitMaintenancePanel(
    uiState: DashboardUiState,
    onNavigateToMaintenance: () -> Unit,
    onQuickConfirmPlan: (MaintenancePlanEntity) -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.maintenanceSummary
    val nextSnapshot = summary.nextMaintenance
    val hasAlert = summary.overdueCount > 0 || summary.upcomingCount > 0

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        testTag = "panel_cockpit_maintenance"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (hasAlert) Icons.Filled.Warning else Icons.Filled.Build,
                        contentDescription = null,
                        tint = if (summary.overdueCount > 0) Color(0xFFFF4444) else Color(0xFFFF9900),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MANUTENÇÃO PREVENTIVA",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = Color(0xFFF0F4FA)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val badgeColor = when {
                    summary.overdueCount > 0 -> Color(0xFFFF4444)
                    summary.upcomingCount > 0 -> Color(0xFFFFB800)
                    summary.configuredCount > 0 -> Color(0xFF28E07A)
                    else -> Color(0xFF8CA0B5)
                }
                val badgeText = when {
                    summary.overdueCount > 0 -> "${summary.overdueCount} VENCIDA(S)"
                    summary.upcomingCount > 0 -> "${summary.upcomingCount} PRÓXIMA(S)"
                    summary.configuredCount > 0 -> "EM DIA"
                    else -> "SEM CONFIGURAÇÃO"
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(1.dp, badgeColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    )
                }
            }

            if (nextSnapshot == null) {
                Text(
                    text = "Nenhuma revisão programada ainda. Configure seus prazos por data ou quilometragem para receber alertas offline.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFF9EADBD),
                        fontSize = 11.5.sp
                    )
                )
            } else {
                val plan = nextSnapshot.plan
                val statusColor = when (nextSnapshot.status) {
                    MaintenanceDueStatus.OVERDUE -> Color(0xFFFF4444)
                    MaintenanceDueStatus.UPCOMING -> Color(0xFFFFB800)
                    else -> Color(0xFF00E5FF)
                }
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = statusColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "PRÓXIMA: ${plan.name}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        val kmText = plan.nextDueKm?.let { "${Formatters.formatNumber(it, 0)} km" }
                        val dateText = plan.nextDueDate?.let { Formatters.formatShortDate(it) }
                        val dueParts = listOfNotNull(kmText, dateText).joinToString(" ou ")
                        Text(
                            text = "Previsão: ${dueParts.ifBlank { nextSnapshot.criterion.label }}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFE2EAF4),
                                fontSize = 11.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary.alertItems.size > 1) {
                            Text(
                                text = "+ ${summary.alertItems.size - 1} outro(s) item(ns) em alerta",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFFFFB800),
                                    fontSize = 10.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutovexIndustrialButton(
                    text = "MANUTENÇÃO",
                    icon = Icons.Filled.Build,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onNavigateToMaintenance,
                    height = 42.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_cockpit_open_maintenance"
                )
                if (nextSnapshot != null) {
                    AutovexIndustrialButton(
                        text = "CONFIRMAR",
                        icon = Icons.Filled.CheckCircle,
                        type = IndustrialButtonType.ORANGE_PRIMARY,
                        onClick = { onQuickConfirmPlan(nextSnapshot.plan) },
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "btn_cockpit_confirm_maintenance"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onNavigateToAlerts,
                    modifier = Modifier.testTag("btn_cockpit_alerts_link")
                ) {
                    Icon(
                        Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = if (uiState.activeAlertsCount > 0) Color(0xFFFFB800) else Color(0xFF00E5FF),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (uiState.activeAlertsCount > 0) "ALERTAS (${uiState.activeAlertsCount})" else "CENTRAL DE ALERTAS",
                        color = if (uiState.activeAlertsCount > 0) Color(0xFFFFB800) else Color(0xFF00E5FF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onNavigateToBackup,
                    modifier = Modifier.testTag("btn_cockpit_backup_link")
                ) {
                    Icon(Icons.Filled.Storage, contentDescription = null, tint = Color(0xFF9EADBD), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("BACKUP SAF", color = Color(0xFF9EADBD), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CockpitShortcutsPanel(
    activeAlertsCount: Int,
    onNavigateToPerformance: () -> Unit,
    onNavigateToFinancial: () -> Unit,
    onNavigateToIntelligence: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToTolls: () -> Unit,
    onNavigateToSmartTimeline: () -> Unit,
    onNavigateToGeneralReport: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onNavigateToRevenues: () -> Unit,
    onNavigateToBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        testTag = "panel_cockpit_shortcuts"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = Color(0xFF00E5FF),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CENTRAL ANALÍTICA & GESTÃO",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = Color(0xFFF0F4FA)
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CockpitShortcutTile(
                    title = "Desempenho",
                    subtitle = "Tendências & Custos",
                    icon = Icons.Filled.TrendingUp,
                    accent = Color(0xFF00E5FF),
                    onClick = onNavigateToPerformance,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_performance")
                )
                CockpitShortcutTile(
                    title = "Financeiro",
                    subtitle = "Custo Real / km",
                    icon = Icons.Filled.MonetizationOn,
                    accent = Color(0xFFFFB800),
                    onClick = onNavigateToFinancial,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_financial")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CockpitShortcutTile(
                    title = "Diagnóstico",
                    subtitle = "Autonomia & Evolução",
                    icon = Icons.Filled.Analytics,
                    accent = Color(0xFFFF7A00),
                    onClick = onNavigateToIntelligence,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_intelligence")
                )
                CockpitShortcutTile(
                    title = if (activeAlertsCount > 0) "Alertas ($activeAlertsCount)" else "Alertas",
                    subtitle = "Central Offline",
                    icon = Icons.Filled.Notifications,
                    accent = if (activeAlertsCount > 0) Color(0xFFFF5252) else Color(0xFF28E07A),
                    onClick = onNavigateToAlerts,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_alerts")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CockpitShortcutTile(
                    title = "Linha do Tempo",
                    subtitle = "Histórico Cronológico",
                    icon = Icons.Filled.Timeline,
                    accent = Color(0xFF00E5FF),
                    onClick = onNavigateToSmartTimeline,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_smart_timeline")
                )
                CockpitShortcutTile(
                    title = "Relatório Geral",
                    subtitle = "Visão Consolidada",
                    icon = Icons.Filled.Assessment,
                    accent = Color(0xFFFF7A00),
                    onClick = onNavigateToGeneralReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_general_report")
                )
            }

            AutovexRaisedButton(
                onClick = onNavigateToTolls,
                accentColor = Color(0xFF28E07A),
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                showBorder = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_shortcut_tolls"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = Color(0xFF28E07A),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Gestão de Pedágios",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF28E07A),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Extratos Veloe PDF • Histórico & Reembolsáveis",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF9EB0C4),
                                    fontSize = 9.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ABRIR ➔",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF28E07A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToTrips,
                accentColor = Color(0xFFFF7A00),
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                showBorder = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_shortcut_trips"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsCar,
                            contentDescription = null,
                            tint = Color(0xFFFF7A00),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Módulo Viagens & Deslocamentos",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFFFF7A00),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pessoal / Trabalho • Reembolsos • Odômetro",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF9EB0C4),
                                    fontSize = 9.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ABRIR ➔",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFFF7A00),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToRevenues,
                accentColor = Color(0xFF00E5FF),
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                showBorder = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_shortcut_revenues"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.MonetizationOn,
                            contentDescription = null,
                            tint = Color(0xFF00E5FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Módulo Receitas & Reembolsos",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ganhos • Pagamentos Parciais • Entradas",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF9EB0C4),
                                    fontSize = 9.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ABRIR ➔",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF00E5FF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToBackup,
                accentColor = Color(0xFFA7B8C9),
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                showBorder = false,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_shortcut_backup_bar"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = Color(0xFFA7B8C9),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Exportar & Restaurar Dados (JSON / SAF)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFA7B8C9),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ABRIR ➔",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFA7B8C9),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun CockpitShortcutTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier,
        accentColor = accent,
        cutCornerSize = 8.dp,
        extrudeX = 4.dp,
        extrudeY = 5.dp,
        contentPadding = PaddingValues(10.dp),
        showBorder = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = accent
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    color = Color(0xFF9EB0C4)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthSummarySection(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.InsertChart,
                    contentDescription = null,
                    tint = Color(0xFFFF7A00),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Resumo do Mês",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFFF0F4FA)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .align(Alignment.CenterEnd)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.autovex_sports_car),
                    contentDescription = "Carro Esportivo",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AutovexTelemetryCard(
                title = "Gasto no Mês",
                value = Formatters.formatCurrency(uiState.telemetry.monthFuelSpent),
                icon = Icons.Filled.MonetizationOn,
                iconColor = Color(0xFFFFB800),
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.monthFuelSpentSeries,
                animatedTargetValue = uiState.telemetry.monthFuelSpent,
                animatedFormatter = { Formatters.formatCurrency(it) },
                modifier = Modifier.weight(1f),
                testTag = "card_total_gasto"
            )

            val totalLitersVal = if (uiState.telemetry.monthFuelLiters > 0.0) {
                String.format(Locale.GERMAN, "%.1f", uiState.telemetry.monthFuelLiters)
            } else {
                "0,0"
            }

            AutovexTelemetryCard(
                title = "Litros no Mês",
                value = totalLitersVal,
                unit = "L",
                icon = Icons.Filled.LocalGasStation,
                iconColor = Color(0xFFFFB800),
                chartType = TelemetryChartType.ORANGE_BARS,
                chartValues = uiState.miniCharts.monthFuelLitersSeries,
                animatedTargetValue = uiState.telemetry.monthFuelLiters,
                animatedFormatter = { if (it > 0.0) String.format(Locale.GERMAN, "%.1f", it) else "0,0" },
                modifier = Modifier.weight(1f),
                testTag = "card_litros_mes"
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        AutovexTelemetryCard(
            title = "Gasto Acumulado Total (Combustível + Serviços)",
            value = Formatters.formatCurrency(uiState.totalAccumulatedSpent),
            icon = Icons.Filled.MonetizationOn,
            iconColor = Color(0xFF00E5FF),
            chartType = TelemetryChartType.CYAN_SPARKLINE,
            chartValues = uiState.miniCharts.accumulatedSpentSeries,
            animatedTargetValue = uiState.totalAccumulatedSpent,
            animatedFormatter = { Formatters.formatCurrency(it) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "card_gasto_acumulado_total"
        )
    }
}

@Composable
private fun TwoColumnTelemetryGrid(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val consumoVal = uiState.telemetry.realKmL?.let {
                String.format(Locale.GERMAN, "%.1f", it)
            } ?: "--"

            AutovexTelemetryCard(
                title = "Consumo Médio",
                value = consumoVal,
                unit = if (uiState.telemetry.realKmL != null) "km/L" else null,
                icon = Icons.Filled.LocalGasStation,
                iconColor = Color(0xFF00E5FF),
                chartType = TelemetryChartType.CYAN_SPARKLINE,
                chartValues = uiState.miniCharts.consumptionKmLSeries,
                animatedTargetValue = uiState.telemetry.realKmL,
                animatedFormatter = { String.format(Locale.GERMAN, "%.1f", it) },
                modifier = Modifier.weight(1f),
                testTag = "card_consumo_medio"
            )

            val custoKmVal = uiState.telemetry.costPerKm?.let {
                String.format(Locale.GERMAN, "R$ %.2f", it)
            } ?: "--"

            AutovexTelemetryCard(
                title = "Custo por Km",
                value = custoKmVal,
                unit = if (uiState.telemetry.costPerKm != null) "R$/km" else null,
                icon = Icons.Filled.DirectionsCar,
                iconColor = Color(0xFFFF9900),
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.costPerKmSeries,
                animatedTargetValue = uiState.telemetry.costPerKm,
                animatedFormatter = { String.format(Locale.GERMAN, "R$ %.2f", it) },
                modifier = Modifier.weight(1f),
                testTag = "card_custo_km"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val precoMedioVal = uiState.telemetry.avgPricePerLiter?.let {
                String.format(Locale.GERMAN, "R$ %.2f", it)
            } ?: "--"

            AutovexTelemetryCard(
                title = "Preço Médio Litro",
                value = precoMedioVal,
                unit = if (uiState.telemetry.avgPricePerLiter != null) "/L" else null,
                icon = Icons.Filled.Opacity,
                iconColor = Color(0xFFFFB800),
                chartType = TelemetryChartType.ORANGE_SPARKLINE,
                chartValues = uiState.miniCharts.pricePerLiterSeries,
                animatedTargetValue = uiState.telemetry.avgPricePerLiter,
                animatedFormatter = { String.format(Locale.GERMAN, "R$ %.2f", it) },
                modifier = Modifier.weight(1f),
                testTag = "card_preco_medio"
            )

            AutovexTelemetryCard(
                title = "Gastos Manutenção",
                value = Formatters.formatCurrency(uiState.telemetry.totalExpensesSpent),
                icon = Icons.Filled.Build,
                iconColor = Color(0xFF00E5FF),
                chartType = TelemetryChartType.CYAN_SPARKLINE,
                chartValues = uiState.miniCharts.maintenanceSpendSeries,
                animatedTargetValue = uiState.telemetry.totalExpensesSpent,
                animatedFormatter = { Formatters.formatCurrency(it) },
                modifier = Modifier.weight(1f),
                testTag = "card_gasto_manutencao"
            )
        }

        val distValue = uiState.vehicle?.let {
            String.format(Locale.GERMAN, "%.0f", it.currentOdometer)
        } ?: "0"

        AutovexTelemetryCard(
            title = "Quilometragem Atual",
            value = distValue,
            unit = "km",
            icon = Icons.Filled.DirectionsCar,
            iconColor = Color(0xFFA4B4C6),
            chartType = TelemetryChartType.CYAN_SPARKLINE,
            chartValues = uiState.miniCharts.odometerSeries,
            animatedTargetValue = uiState.vehicle?.currentOdometer,
            animatedFormatter = { String.format(Locale.GERMAN, "%.0f", it) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "card_distancia_percorrida"
        )
    }
}

@Composable
private fun LastFuelEntryPanel(
    uiState: DashboardUiState,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = true,
        testTag = "panel_ultimo_abastecimento"
    ) {
        val entry = uiState.lastFuelEntry
        val dateDisplay = if (entry != null) Formatters.formatDate(entry.timestamp) else "--/--/---- --:--"
        val fuelType = entry?.fuelType ?: "--"
        val fuelAccent = AutovexFuelPalette.forFuelName(entry?.fuelType).accent
        val priceL = entry?.pricePerLiter?.let { String.format(Locale.GERMAN, "R$ %.2f/L", it) } ?: "--"
        val kmDisplay = entry?.odometer?.let { String.format(Locale.GERMAN, "%,.0f km", it) } ?: "--"
        val totalDisplay = rememberAnimatedCounterText(
            targetValue = entry?.totalPrice,
            nullFallback = "--"
        ) { Formatters.formatCurrency(it) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = null,
                        tint = Color(0xFFFFB800),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Último Abastecimento",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFFFFF)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = fuelAccent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "Data & Hora",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = Color(0xFF9DB0C4)),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dateDisplay,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE6EEF8)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = fuelAccent.copy(alpha = 0.14f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, fuelAccent.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = fuelType,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = fuelAccent
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Text(
                                text = priceL,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFFFFF)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Quilometragem",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = Color(0xFF9DB0C4)),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = kmDisplay,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE6EEF8)
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val totalFontSize = when {
                totalDisplay.length >= 11 -> 8.sp
                totalDisplay.length >= 9 -> 8.5.sp
                else -> 9.5.sp
            }
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF38230E), Color(0xFF1C1309), Color(0xFF0D0904))
                        )
                    )
                    .border(
                        2.2.dp,
                        Brush.linearGradient(
                            listOf(Color(0xFFFFDF80), Color(0xFFFF9900), Color(0xFF7A4A00))
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonetizationOn,
                        contentDescription = null,
                        tint = Color(0xFFFFB800),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Valor Total",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, color = Color(0xFFC0CAD6)),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = totalDisplay,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = totalFontSize,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFB300)
                        ),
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
private fun OdometerUpdateDialog(
    currentKm: Double,
    initialValue: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var textValue by remember { mutableStateOf(initialValue) }
    var inputError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color(0xFF1A202A),
        title = {
            Text(
                text = "ATUALIZAR ODÔMETRO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF6600)
                )
            )
        },
        text = {
            Column {
                Text(
                    text = "Odômetro atual registrado: ${Formatters.formatKm(currentKm)}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFA5B2C2))
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = textValue,
                    onValueChange = {
                        textValue = it
                        inputError = null
                    },
                    label = { Text("Novo Odômetro (KM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = inputError != null,
                    supportingText = inputError?.let { { Text(it, color = Color(0xFFFF3344)) } },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFF2F5F9),
                        unfocusedTextColor = Color(0xFFF2F5F9),
                        focusedBorderColor = Color(0xFFFF6600),
                        unfocusedBorderColor = Color(0xFF3F4A5B),
                        focusedLabelColor = Color(0xFFFF6600),
                        unfocusedLabelColor = Color(0xFF8897A9)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_new_odometer")
                )
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "GRAVAR KM",
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    val parsed = textValue.replace(",", ".").toDoubleOrNull()
                    if (parsed == null || !parsed.isFinite()) {
                        inputError = "Insira um valor numérico válido."
                    } else if (parsed < currentKm) {
                        inputError = "O novo KM deve ser igual ou maior que $currentKm."
                    } else {
                        onConfirm(parsed)
                    }
                },
                type = IndustrialButtonType.ORANGE_PRIMARY,
                testTag = "btn_confirm_odometer"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("CANCELAR", color = Color(0xFF8897A9))
            }
        }
    )
}

@Composable
private fun QuickFuelDialog(
    currentOdometer: Double,
    tankCapacityLiters: Double?,
    defaultFuelType: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (odometer: Double, liters: Double, price: Double, type: String, isFullTank: Boolean) -> Unit
) {
    var odometerText by remember {
        mutableStateOf(if (currentOdometer > 0.0) String.format(Locale.US, "%.0f", currentOdometer) else "")
    }
    var litersText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var selectedFuelOption by remember { mutableStateOf(defaultFuelType) }
    var customFuelText by remember { mutableStateOf("") }
    var isFullTank by remember { mutableStateOf(true) }
    var inputError by remember { mutableStateOf<String?>(null) }

    val parsedLiters = litersText.trim().replace(",", ".").toDoubleOrNull()
    val parsedPrice = priceText.trim().replace(",", ".").toDoubleOrNull()
    val previewTotal = if (parsedLiters != null && parsedPrice != null && parsedLiters > 0 && parsedPrice > 0) {
        FuelCalculationUtils.roundDecimal(parsedLiters * parsedPrice, 2)
    } else null

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color(0xFF1A202A),
        title = {
            Text(
                text = "+ REGISTRAR ABASTECIMENTO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF6600)
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tipo de Combustível",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFC4D2E1))
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FuelTypeCatalog.selectorOptions) { fuel ->
                        val isSelected = selectedFuelOption.equals(fuel, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(CutCornerShape(6.dp))
                                .background(if (isSelected) Color(0xFFFF6600) else Color(0xFF222B36))
                                .border(
                                    1.dp,
                                    if (isSelected) Color(0xFFFFB300) else Color(0xFF384656),
                                    CutCornerShape(6.dp)
                                )
                                .clickable {
                                    selectedFuelOption = fuel
                                    inputError = null
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = fuel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else Color(0xFF9EADBD)
                                )
                            )
                        }
                    }
                }

                if (selectedFuelOption.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
                    OutlinedTextField(
                        value = customFuelText,
                        onValueChange = {
                            customFuelText = it
                            inputError = null
                        },
                        label = { Text("Especificar Combustível") },
                        singleLine = true,
                        colors = quickDialogFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = odometerText,
                    onValueChange = {
                        odometerText = it
                        inputError = null
                    },
                    label = { Text("Odômetro Atual (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = litersText,
                    onValueChange = {
                        litersText = it
                        val candidateLiters = it.trim().replace(",", ".").toDoubleOrNull()
                        val capError = if (candidateLiters != null && candidateLiters > 0 && tankCapacityLiters != null) {
                            (FuelCalculationUtils.validateTankCapacityForSingleFill(candidateLiters, tankCapacityLiters)
                                as? FuelCalculationUtils.ValidationResult.Error)?.message
                        } else null
                        inputError = capError
                    },
                    label = { Text("Litros Abastecidos (L)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        inputError = null
                    },
                    label = { Text("Preço por Litro (R$/L)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (previewTotal != null) {
                    Text(
                        text = "Valor Total Estimado: ${Formatters.formatCurrency(previewTotal)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF)
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isFullTank) Color(0xFFFF6600) else Color(0xFF222B36))
                                .clickable { isFullTank = true }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Tanque Cheio",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFullTank) Color.White else Color(0xFF9EADBD)
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (!isFullTank) Color(0xFF00E5FF) else Color(0xFF222B36))
                                .clickable { isFullTank = false }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Parcial",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isFullTank) Color(0xFF07090C) else Color(0xFF9EADBD)
                                )
                            )
                        }
                    }
                    Text(
                        text = "Marque somente quando completar o tanque.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = Color(0xFF9EADBD)
                        )
                    )
                }

                if (inputError != null) {
                    Text(text = inputError!!, color = Color(0xFFFF4444), fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "SALVAR NO BANCO",
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    val odo = odometerText.trim().replace(",", ".").toDoubleOrNull()
                    val l = litersText.trim().replace(",", ".").toDoubleOrNull()
                    val p = priceText.trim().replace(",", ".").toDoubleOrNull()
                    val effectiveFuel = if (selectedFuelOption.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
                        customFuelText.trim()
                    } else {
                        selectedFuelOption
                    }
                    val total = if (l != null && p != null) FuelCalculationUtils.roundDecimal(l * p, 2) else null
                    val validation = FuelCalculationUtils.validateFuelEntry(
                        odometer = odo,
                        liters = l,
                        pricePerLiter = p,
                        totalPrice = total,
                        fuelType = effectiveFuel,
                        lastKnownOdometer = currentOdometer,
                        isEditMode = false,
                        tankCapacityLiters = tankCapacityLiters ?: -1.0
                    )
                    if (validation is FuelCalculationUtils.ValidationResult.Error) {
                        inputError = validation.message
                    } else if (odo != null && l != null && p != null) {
                        onConfirm(odo, l, p, effectiveFuel, isFullTank)
                    }
                },
                type = IndustrialButtonType.ORANGE_PRIMARY
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("CANCELAR", color = Color(0xFF8897A9))
            }
        }
    )
}

@Composable
private fun CockpitMaintenanceConfirmDialog(
    plan: MaintenancePlanEntity,
    currentOdometer: Double,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (completedKm: Double, paidValue: Double?, workshop: String, notes: String) -> Unit
) {
    var kmText by remember {
        mutableStateOf(if (currentOdometer > 0.0) String.format(Locale.US, "%.0f", currentOdometer) else "")
    }
    var valueText by remember { mutableStateOf("") }
    var workshopText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color(0xFF1A202A),
        title = {
            Text(
                text = "CONFIRMAR MANUTENÇÃO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF)
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = plan.name,
                    style = MaterialTheme.typography.titleSmall.copy(color = Color(0xFFF2F6FA))
                )
                OutlinedTextField(
                    value = kmText,
                    onValueChange = { kmText = it; errorMsg = null },
                    label = { Text("Quilometragem Realizada (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it; errorMsg = null },
                    label = { Text("Valor Pago (R$) — Opcional") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = workshopText,
                    onValueChange = { workshopText = it },
                    label = { Text("Oficina (Opcional)") },
                    singleLine = true,
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Observações (Opcional)") },
                    colors = quickDialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(text = errorMsg!!, color = Color(0xFFFF4444), fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "CONFIRMAR",
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                onClick = {
                    val km = kmText.trim().replace(",", ".").toDoubleOrNull()
                    val paid = if (valueText.isBlank()) null else valueText.trim().replace(",", ".").toDoubleOrNull()
                    if (km == null || !km.isFinite() || km < 0.0) {
                        errorMsg = "Quilometragem inválida."
                    } else if (valueText.isNotBlank() && (paid == null || !paid.isFinite() || paid < 0.0)) {
                        errorMsg = "Valor pago inválido."
                    } else {
                        onConfirm(km, paid, workshopText, notesText)
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("CANCELAR", color = Color(0xFF8897A9))
            }
        }
    )
}

@Composable
private fun quickDialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color(0xFFF2F5F9),
    unfocusedTextColor = Color(0xFFF2F5F9),
    focusedBorderColor = Color(0xFFFF6600),
    unfocusedBorderColor = Color(0xFF3F4A5B),
    focusedLabelColor = Color(0xFFFF9900),
    unfocusedLabelColor = Color(0xFF8897A9)
)
