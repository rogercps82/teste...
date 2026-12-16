package com.example.features.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Bluetooth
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.example.features.backup.BackupFreshnessCompactBanner
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.util.Formatters
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.ComparisonWindowMode
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.IntelligenceFuelScope
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.OpeningEstimateState
import com.example.features.fuel.FuelViewModel
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.AutovexTelemetryCard
import com.example.ui.components.AutovexVehicleHero
import com.example.ui.components.FuelEfficiencySpeedometerCard
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.TelemetryChartType
import com.example.ui.components.autovexEdgeOpacityFeatherMask
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.components.drawMachinedRecessedCavity
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.rememberAnimatedFuelTheme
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
    onNavigateToObdConnect: () -> Unit = {},
    onNavigateToRevenues: () -> Unit = {},
    onSelectIntelligenceComparisonMode: (ComparisonWindowMode) -> Unit = {},
    onSelectIntelligenceFuelScope: (IntelligenceFuelScope) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showOdometerDialog by remember { mutableStateOf(false) }
    var showFuelDialog by remember { mutableStateOf(false) }
    var planToConfirmFromCockpit by remember { mutableStateOf<MaintenancePlanEntity?>(null) }
    var odometerInputValue by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    val activeFuelTheme = rememberAnimatedFuelTheme(
        targetTheme = FuelVisualTheme.fromFuelName(
            fuelName = uiState.automaticMeasurement.activeFuelType.takeIf { uiState.automaticMeasurement.isActive },
            isActive = uiState.automaticMeasurement.isActive
        )
    )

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

    CompositionLocalProvider(LocalFuelVisualTheme provides activeFuelTheme) {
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
                        onVehicleClick = onNavigateToVehicle,
                        fuelTheme = activeFuelTheme
                    )
                }

                // 2. PAINEL DE MEDIÇÃO AUTOMÁTICA DE CONSUMO (100% BASEADO NO ROOM)
                item {
                    AutomaticMeasurementPanel(
                        uiState = uiState,
                        fuelTheme = activeFuelTheme,
                        onAbastecerClick = { showFuelDialog = true },
                        onAdjustOdometerClick = {
                            odometerInputValue = uiState.vehicle?.currentOdometer
                                ?.takeIf { it > 0.0 }
                                ?.let { FuelViewModel.formatExactOdometer(it) }
                                ?: ""
                            showOdometerDialog = true
                        },
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 2B. CLUSTER DIGITAL HURACÁN — MESMO COMPONENTE DA TELA DE ABERTURA
                item {
                    val openingTelemetry = uiState.openingTelemetry
                    val remainingKm = (openingTelemetry.estimateState as? OpeningEstimateState.Available)
                        ?.estimatedRemainingDistanceKm
                    FuelEfficiencySpeedometerCard(
                        gaugeState = openingTelemetry.efficiencyGaugeState,
                        fuelTheme = activeFuelTheme,
                        isLoading = uiState.isLoading,
                        odometerKm = uiState.vehicle?.currentOdometer,
                        estimatedRemainingKm = remainingKm,
                        activeFuelLabel = openingTelemetry.activeFuelType
                            ?: uiState.automaticMeasurement.activeFuelType
                            ?: uiState.lastFuelEntry?.fuelType,
                        tankCapacityLiters = uiState.vehicle?.tankCapacityLiters,
                        accumulatedLiters = openingTelemetry.accumulatedLiters,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 3. MANUTENÇÃO PREVENTIVA E ALERTAS DO COCKPIT
                item {
                    CockpitMaintenancePanel(
                        uiState = uiState,
                        fuelTheme = activeFuelTheme,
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
                        fuelTheme = activeFuelTheme,
                        onNavigateToPerformance = onNavigateToPerformance,
                        onNavigateToFinancial = onNavigateToFinancial,
                        onNavigateToIntelligence = onNavigateToIntelligence,
                        onNavigateToAlerts = onNavigateToAlerts,
                        onNavigateToTolls = onNavigateToTolls,
                        onNavigateToSmartTimeline = onNavigateToSmartTimeline,
                        onNavigateToGeneralReport = onNavigateToGeneralReport,
                        onNavigateToTrips = onNavigateToTrips,
                        onNavigateToObdConnect = onNavigateToObdConnect,
                        onNavigateToRevenues = onNavigateToRevenues,
                        onNavigateToBackup = onNavigateToBackup,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 4. RESUMO DO MÊS + GASTO ACUMULADO TOTAL
                item {
                    MonthSummarySection(
                        uiState = uiState,
                        fuelTheme = activeFuelTheme,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 5. GRID DE TELEMETRIA DE COMBUSTÍVEL EM DUAS COLUNAS
                item {
                    TwoColumnTelemetryGrid(
                        uiState = uiState,
                        fuelTheme = activeFuelTheme,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 5B. INTELLIGENCE ANALYTICS (PROJEÇÃO, EFICIÊNCIA, COMPARATIVO, CALENDÁRIO E VARIAÇÕES)
                item {
                    CockpitIntelligenceSection(
                        snapshot = uiState.intelligence,
                        fuelTheme = activeFuelTheme,
                        onSelectComparisonMode = onSelectIntelligenceComparisonMode,
                        onSelectFuelScope = onSelectIntelligenceFuelScope,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // 6. PAINEL DO ÚLTIMO ABASTECIMENTO
                item {
                    LastFuelEntryPanel(
                        uiState = uiState,
                        fuelTheme = activeFuelTheme,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(110.dp))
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
        val preferredQuickFuel = uiState.automaticMeasurement.activeFuelType
            ?.takeIf { uiState.automaticMeasurement.isActive && !it.contains("misto", ignoreCase = true) }
            ?: uiState.lastFuelEntry?.fuelType
            ?: uiState.vehicle?.fuelType
        QuickFuelDialog(
            currentOdometer = uiState.vehicle?.currentOdometer ?: 0.0,
            tankCapacityLiters = uiState.vehicle?.tankCapacityLiters,
            defaultFuelType = FuelTypeCatalog.resolveFormDefault(preferredQuickFuel),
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
}

@Composable
private fun AutomaticMeasurementPanel(
    uiState: DashboardUiState,
    fuelTheme: AnimatedFuelVisualTheme,
    onAbastecerClick: () -> Unit,
    onAdjustOdometerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val measurement = uiState.automaticMeasurement
    val isActive = measurement.isActive
    val panelAccent = fuelTheme.primary

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = panelAccent,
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
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MEDIÇÃO AUTOMÁTICA",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = TextPrimary,
                            letterSpacing = 0.4.sp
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
                    val pillAccent = if (activeFlag) panelAccent else fuelTheme.highlight
                    Box(
                        modifier = Modifier
                            .testTag("badge_measurement_status")
                            .clip(CutCornerShape(5.dp))
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    cutPx = 5.dp.toPx(),
                                    accentColor = pillAccent,
                                    isFocused = activeFlag,
                                    accentIntensity = if (activeFlag) 0.72f else 0.35f
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 3.5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(if (activeFlag) fuelTheme.highlight else Color.White.copy(alpha = 0.85f))
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                    color = TextPrimary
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
                    accentColor = panelAccent,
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
                                tint = fuelTheme.highlight,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Combustível em medição:",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = TextSecondary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = measurement.activeFuelType.uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 0.4.sp,
                                color = fuelTheme.highlight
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
                    accentColor = panelAccent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(8.dp)
                ) {
                    Column {
                        Text(
                            text = if (isActive) "Km Inicial Ciclo" else "Odômetro Atual",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = TextSecondary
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
                            style = AutovexNumericTypography.kpiValue.copy(
                                fontSize = if (kmValueStr.length >= 10) 11.5.sp else 13.sp,
                                color = TextPrimary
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
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.85f), panelAccent)
                                    )
                                )
                        )
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.weight(1.25f),
                    cutCornerSize = 6.dp,
                    accentColor = panelAccent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(8.dp)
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
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = TextSecondary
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
                                tint = fuelTheme.highlight,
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
                            style = AutovexNumericTypography.kpiValue.copy(
                                fontSize = if (partialStr.length >= 14) 10.sp else 11.5.sp,
                                color = TextPrimary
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
                                        listOf(Color.White.copy(alpha = 0.85f), panelAccent, fuelTheme.secondary)
                                    )
                                )
                        )
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.weight(1.0f),
                    cutCornerSize = 6.dp,
                    accentColor = panelAccent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(8.dp)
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
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp,
                                    color = TextSecondary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = fuelTheme.highlight,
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
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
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
                accentColor = panelAccent,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = measurement.guidanceMessage,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        color = TextPrimary.copy(alpha = 0.90f),
                        lineHeight = 16.sp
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
                    accentColor = panelAccent,
                    enabled = !uiState.isSubmitting,
                    isLoading = uiState.isSubmitting,
                    modifier = Modifier.weight(1.2f),
                    testTag = "btn_abastecer_cockpit"
                )
                AutovexIndustrialButton(
                    text = "ODÔMETRO",
                    onClick = onAdjustOdometerClick,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    accentColor = panelAccent,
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
    fuelTheme: AnimatedFuelVisualTheme,
    onNavigateToMaintenance: () -> Unit,
    onQuickConfirmPlan: (MaintenancePlanEntity) -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.maintenanceSummary
    val nextSnapshot = summary.nextMaintenance
    val hasAlert = summary.overdueCount > 0 || summary.upcomingCount > 0
    val panelAccent = fuelTheme.primary

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = false,
        accentColor = panelAccent,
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
                        tint = if (summary.overdueCount > 0) Color(0xFFFF6B7A) else fuelTheme.highlight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MANUTENÇÃO PREVENTIVA",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.4.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val badgeColor = when {
                    summary.overdueCount > 0 -> Color(0xFFFF6B7A)
                    summary.upcomingCount > 0 -> fuelTheme.highlight
                    summary.configuredCount > 0 -> panelAccent
                    else -> panelAccent
                }
                val badgeText = when {
                    summary.overdueCount > 0 -> "${summary.overdueCount} VENCIDA(S)"
                    summary.upcomingCount > 0 -> "${summary.upcomingCount} PRÓXIMA(S)"
                    summary.configuredCount > 0 -> "EM DIA"
                    else -> "SEM CONFIGURAÇÃO"
                }

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = badgeColor,
                                isFocused = summary.overdueCount > 0 || summary.upcomingCount > 0,
                                accentIntensity = if (summary.overdueCount > 0) 0.78f else 0.50f
                            )
                        }
                        .padding(horizontal = 8.dp, vertical = 3.5.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            color = TextPrimary
                        )
                    )
                }
            }

            if (nextSnapshot == null) {
                Text(
                    text = "Nenhuma revisão programada ainda. Configure seus prazos por data ou quilometragem para receber alertas offline.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.5.sp
                    )
                )
            } else {
                val plan = nextSnapshot.plan
                val statusColor = when (nextSnapshot.status) {
                    MaintenanceDueStatus.OVERDUE -> Color(0xFFFF6B7A)
                    MaintenanceDueStatus.UPCOMING -> fuelTheme.highlight
                    else -> panelAccent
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
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                letterSpacing = 0.3.sp,
                                color = TextPrimary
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
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary.copy(alpha = 0.90f),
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
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fuelTheme.highlight,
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
                    accentColor = panelAccent,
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
                        accentColor = panelAccent,
                        onClick = { onQuickConfirmPlan(nextSnapshot.plan) },
                        height = 42.dp,
                        modifier = Modifier.weight(1f),
                        testTag = "btn_cockpit_confirm_maintenance"
                    )
                }
            }

            uiState.backupFreshness?.let { freshnessReport ->
                BackupFreshnessCompactBanner(
                    report = freshnessReport,
                    onNavigateToBackup = onNavigateToBackup
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val alertAccent = if (uiState.activeAlertsCount > 0) fuelTheme.highlight else panelAccent
                AutovexGlassActionButton(
                    text = if (uiState.activeAlertsCount > 0) "ALERTAS (${uiState.activeAlertsCount})" else "ALERTAS",
                    icon = Icons.Filled.Notifications,
                    accentColor = alertAccent,
                    onClick = onNavigateToAlerts,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_cockpit_alerts_link"
                )
                AutovexGlassActionButton(
                    text = "BACKUP SAF",
                    icon = Icons.Filled.Storage,
                    accentColor = panelAccent,
                    onClick = onNavigateToBackup,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_cockpit_backup_link"
                )
            }
        }
    }
}

@Composable
private fun CockpitShortcutsPanel(
    activeAlertsCount: Int,
    fuelTheme: AnimatedFuelVisualTheme,
    onNavigateToPerformance: () -> Unit,
    onNavigateToFinancial: () -> Unit,
    onNavigateToIntelligence: () -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToTolls: () -> Unit,
    onNavigateToSmartTimeline: () -> Unit,
    onNavigateToGeneralReport: () -> Unit,
    onNavigateToTrips: () -> Unit,
    onNavigateToObdConnect: () -> Unit,
    onNavigateToRevenues: () -> Unit,
    onNavigateToBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val panelAccent = fuelTheme.primary

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        accentColor = panelAccent,
        testTag = "panel_cockpit_shortcuts"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = fuelTheme.highlight,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "CENTRAL ANALÍTICA & GESTÃO",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.4.sp,
                        color = TextPrimary
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CockpitShortcutTile(
                    title = "DESEMPENHO",
                    subtitle = "Tendências & Custos",
                    icon = Icons.Filled.TrendingUp,
                    accent = panelAccent,
                    iconTint = fuelTheme.highlight,
                    onClick = onNavigateToPerformance,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_performance")
                )
                CockpitShortcutTile(
                    title = "FINANCEIRO",
                    subtitle = "Custo Real / km",
                    icon = Icons.Filled.MonetizationOn,
                    accent = panelAccent,
                    iconTint = fuelTheme.highlight,
                    onClick = onNavigateToFinancial,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_financial")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CockpitShortcutTile(
                    title = "DIAGNÓSTICO",
                    subtitle = "Autonomia & Evolução",
                    icon = Icons.Filled.Analytics,
                    accent = panelAccent,
                    iconTint = fuelTheme.highlight,
                    onClick = onNavigateToIntelligence,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_intelligence")
                )
                CockpitShortcutTile(
                    title = if (activeAlertsCount > 0) "ALERTAS ($activeAlertsCount)" else "ALERTAS",
                    subtitle = "Central Offline",
                    icon = Icons.Filled.Notifications,
                    accent = panelAccent,
                    iconTint = fuelTheme.highlight,
                    onClick = onNavigateToAlerts,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_alerts")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CockpitShortcutTile(
                    title = "LINHA DO TEMPO",
                    subtitle = "Histórico Cronológico",
                    icon = Icons.Filled.Timeline,
                    accent = panelAccent,
                    iconTint = fuelTheme.highlight,
                    onClick = onNavigateToSmartTimeline,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_smart_timeline")
                )
                CockpitShortcutTile(
                    title = "RELATÓRIO GERAL",
                    subtitle = "Visão Consolidada",
                    icon = Icons.Filled.Assessment,
                    accent = panelAccent,
                    iconTint = fuelTheme.highlight,
                    onClick = onNavigateToGeneralReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_shortcut_general_report")
                )
            }

            AutovexRaisedButton(
                onClick = onNavigateToTolls,
                accentColor = panelAccent,
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 13.dp),
                showBorder = true,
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
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "GESTÃO DE PEDÁGIOS",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Extratos Veloe PDF • Histórico & Reembolsáveis",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 10.sp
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
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = fuelTheme.highlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToTrips,
                accentColor = panelAccent,
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 13.dp),
                showBorder = true,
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
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "MÓDULO VIAGENS & DESLOCAMENTOS",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pessoal / Trabalho • Reembolsos • Odômetro",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    color = TextSecondary,
                                    fontSize = 10.sp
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
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = fuelTheme.highlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToObdConnect,
                accentColor = panelAccent,
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 13.dp),
                showBorder = true,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_shortcut_obd_connect"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.Bluetooth,
                            contentDescription = null,
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "AUTOVEX OBD CONNECT (ELM327)",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Bluetooth • Telemetria ECU & Diagnóstico de Falhas",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    color = TextSecondary,
                                    fontSize = 10.sp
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
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = fuelTheme.highlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToRevenues,
                accentColor = panelAccent,
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 13.dp),
                showBorder = true,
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
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "MÓDULO RECEITAS & REEMBOLSOS",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ganhos • Pagamentos Parciais • Entradas",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    color = TextSecondary,
                                    fontSize = 10.sp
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
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = fuelTheme.highlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexRaisedButton(
                onClick = onNavigateToBackup,
                accentColor = panelAccent,
                cutCornerSize = 7.dp,
                extrudeX = 3.5.dp,
                extrudeY = 4.5.dp,
                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 13.dp),
                showBorder = true,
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
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "EXPORTAR & RESTAURAR DADOS (JSON / SAF)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                letterSpacing = 0.45.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ABRIR ➔",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            color = fuelTheme.highlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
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
    iconTint: Color = accent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier,
        accentColor = accent,
        cutCornerSize = 8.dp,
        extrudeX = 3.5.dp,
        extrudeY = 4.5.dp,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 13.dp),
        showBorder = true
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
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title.uppercase(Locale("pt", "BR")),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.25.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = iconTint.copy(alpha = 0.88f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Imagem temática dinâmica ao lado do título "RESUMO DO MÊS" no Cockpit.
 * - Preserva exatamente as dimensões, proporção, posição e espaçamento definidos pelo container pai (`0.55f` × `60.dp`).
 * - Acompanha automaticamente a categoria de combustível ativa via `fuelTheme.source.imageRes` (Neutro, Gasolina, Etanol, Diesel, GNV).
 * - Integra-se organicamente ao background escuro com dissolução suave por transparência real nas bordas,
 *   sem aparência de card, sem bordas, sem molduras e sem sombra flutuante.
 */
@Composable
internal fun MonthSummaryDynamicFuelImage(
    fuelTheme: AnimatedFuelVisualTheme,
    modifier: Modifier = Modifier
) {
    val motionEnabled = LocalMotionEnabled.current

    Box(
        modifier = modifier
            .testTag("cockpit_month_summary_fuel_image_container")
            .autovexEdgeOpacityFeatherMask(
                fadeTopEdge = true,
                topOpaqueStart = 0.18f,
                bottomFadeStart = 0.72f,
                leftFadeWidth = 0.36f,
                rightFadeWidth = 0.16f
            )
    ) {
        Crossfade(
            targetState = fuelTheme.source,
            animationSpec = if (motionEnabled) {
                tween(durationMillis = 420, easing = FastOutSlowInEasing)
            } else {
                snap()
            },
            label = "month_summary_fuel_artwork_crossfade"
        ) { currentSource ->
            Image(
                painter = painterResource(id = currentSource.imageRes),
                contentDescription = stringResource(id = currentSource.imageCdRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("cockpit_month_summary_fuel_image")
            )
        }

        // Harmonização atmosférica discreta com a paleta do combustível ativo (sem borda ou elevação)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to fuelTheme.deepAmbient.copy(alpha = 0.52f),
                            0.45f to Color.Transparent,
                            1.00f to fuelTheme.deepAmbient.copy(alpha = 0.28f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun MonthSummarySection(
    uiState: DashboardUiState,
    fuelTheme: AnimatedFuelVisualTheme,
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
                    tint = fuelTheme.highlight,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "RESUMO DO MÊS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 0.6.sp,
                        color = TextPrimary
                    )
                )
            }

            MonthSummaryDynamicFuelImage(
                fuelTheme = fuelTheme,
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
            )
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
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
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
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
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
            iconColor = fuelTheme.primary,
            accentColor = fuelTheme.primary,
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
    fuelTheme: AnimatedFuelVisualTheme,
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
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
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
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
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
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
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
                iconColor = fuelTheme.primary,
                accentColor = fuelTheme.primary,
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
            iconColor = fuelTheme.primary,
            accentColor = fuelTheme.primary,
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
    fuelTheme: AnimatedFuelVisualTheme,
    modifier: Modifier = Modifier
) {
    val entry = uiState.lastFuelEntry
    val lastFuelTheme = fuelTheme

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 12.dp,
        hasOrangeBottomGlow = true,
        accentColor = lastFuelTheme.primary,
        testTag = "panel_ultimo_abastecimento"
    ) {
        val dateDisplay = if (entry != null) Formatters.formatDate(entry.timestamp) else "--/--/---- --:--"
        val fuelType = entry?.fuelType ?: "--"
        val fuelAccent = lastFuelTheme.primary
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
                        tint = lastFuelTheme.highlight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Último Abastecimento",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dateDisplay,
                            style = AutovexNumericTypography.tabularAmount.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(CutCornerShape(4.dp))
                                    .drawBehind {
                                        drawMachinedRecessedCavity(
                                            cutPx = 4.dp.toPx(),
                                            accentColor = fuelAccent,
                                            isFocused = true,
                                            accentIntensity = 0.70f
                                        )
                                    }
                            ) {
                                Text(
                                    text = fuelType,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            Text(
                                text = priceL,
                                style = AutovexNumericTypography.tabularAmount.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Quilometragem",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = kmDisplay,
                                    style = AutovexNumericTypography.tabularAmount.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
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
                totalDisplay.length >= 11 -> 9.sp
                totalDisplay.length >= 9 -> 9.5.sp
                else -> 10.5.sp
            }
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CutCornerShape(10.dp))
                    .drawBehind {
                        drawMachinedRecessedCavity(
                            cutPx = 10.dp.toPx(),
                            accentColor = fuelAccent,
                            isFocused = true,
                            accentIntensity = 0.78f
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MonetizationOn,
                        contentDescription = null,
                        tint = lastFuelTheme.highlight,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Valor Total",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = totalDisplay,
                        style = AutovexNumericTypography.kpiValue.copy(
                            fontSize = totalFontSize,
                            color = TextPrimary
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
    val fuelTheme = LocalFuelVisualTheme.current
    var textValue by remember { mutableStateOf(initialValue) }
    var inputError by remember { mutableStateOf<String?>(null) }

    AutovexDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = "ATUALIZAR ODÔMETRO",
        icon = Icons.Filled.Speed,
        confirmText = "GRAVAR KM",
        onConfirm = {
            val parsed = FuelViewModel.parseOdometerInput(textValue)
            if (parsed == null || !parsed.isFinite()) {
                inputError = "Insira um valor numérico válido."
            } else if (parsed < currentKm) {
                inputError = "O novo KM deve ser igual ou maior que ${Formatters.formatKm(currentKm)}."
            } else {
                onConfirm(parsed)
            }
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !isSubmitting,
        confirmLoading = isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissOnBackPress = !isSubmitting,
        dismissOnClickOutside = !isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_update_odometer",
        confirmButtonTestTag = "btn_confirm_odometer",
        dismissButtonTestTag = "btn_cancel_odometer"
    ) {
        Text(
            text = "Odômetro atual registrado: ${Formatters.formatKm(currentKm)}",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = InterFontFamily,
                color = TextSecondary
            )
        )

        AutovexGlassTextField(
            value = textValue,
            onValueChange = {
                textValue = it
                inputError = null
            },
            label = { Text("Novo Odômetro (KM)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = inputError != null,
            supportingText = inputError?.let { { Text(it, color = Color(0xFFFF6B7A)) } },
            accentColor = fuelTheme.primary,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_new_odometer")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickFuelDialog(
    currentOdometer: Double,
    tankCapacityLiters: Double?,
    defaultFuelType: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (odometer: Double, liters: Double, price: Double, type: String, isFullTank: Boolean) -> Unit
) {
    val parentFuelTheme = LocalFuelVisualTheme.current
    var odometerText by remember {
        mutableStateOf(
            if (currentOdometer > 0.0) FuelViewModel.formatExactOdometer(currentOdometer) else ""
        )
    }
    var litersText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var selectedFuelOption by remember { mutableStateOf(defaultFuelType) }
    var customFuelText by remember { mutableStateOf("") }
    var isFullTank by remember { mutableStateOf(true) }
    var inputError by remember { mutableStateOf<String?>(null) }

    val effectivePreviewFuel = if (selectedFuelOption.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
        customFuelText.trim()
    } else {
        selectedFuelOption
    }
    val targetDialogFuelTheme = if (effectivePreviewFuel.isBlank()) {
        parentFuelTheme.source
    } else {
        FuelVisualTheme.fromFuelName(fuelName = effectivePreviewFuel, isActive = true)
    }
    val dialogFuelTheme = rememberAnimatedFuelTheme(targetTheme = targetDialogFuelTheme)

    val parsedLiters = litersText.trim().replace(",", ".").toDoubleOrNull()
    val parsedPrice = priceText.trim().replace(",", ".").toDoubleOrNull()
    val previewTotal = if (parsedLiters != null && parsedPrice != null && parsedLiters > 0 && parsedPrice > 0) {
        FuelCalculationUtils.roundDecimal(parsedLiters * parsedPrice, 2)
    } else null

    CompositionLocalProvider(LocalFuelVisualTheme provides dialogFuelTheme) {
        AutovexDialog(
            onDismissRequest = { if (!isSubmitting) onDismiss() },
            title = "+ REGISTRAR ABASTECIMENTO",
            icon = Icons.Filled.LocalGasStation,
            confirmText = "SALVAR NO BANCO",
            onConfirm = {
                val odo = FuelViewModel.parseOdometerInput(odometerText)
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
            dismissText = "CANCELAR",
            onDismiss = onDismiss,
            confirmEnabled = !isSubmitting,
            confirmLoading = isSubmitting,
            dismissEnabled = !isSubmitting,
            dismissOnBackPress = !isSubmitting,
            dismissOnClickOutside = !isSubmitting,
            accentColor = dialogFuelTheme.primary,
            testTag = "dialog_quick_fuel",
            confirmButtonTestTag = "btn_save_quick_fuel",
            dismissButtonTestTag = "btn_cancel_quick_fuel"
        ) {
            Box(
                modifier = Modifier
                    .clip(CutCornerShape(5.dp))
                    .drawBehind {
                        drawMachinedRecessedCavity(
                            cutPx = 5.dp.toPx(),
                            accentColor = dialogFuelTheme.primary,
                            isFocused = true,
                            accentIntensity = 0.75f
                        )
                    }
                    .semantics(mergeDescendants = true) {}
                    .testTag("quick_fuel_dialog_fuel_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dialogFuelTheme.highlight)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dialogFuelTheme.source.badgeLabel.uppercase(Locale("pt", "BR")),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1
                    )
                }
            }

            Text(
                text = "TIPO DE COMBUSTÍVEL",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.5.sp,
                    color = dialogFuelTheme.highlight
                )
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FuelTypeCatalog.selectorOptions.forEach { fuel ->
                    val isSelected = selectedFuelOption.equals(fuel, ignoreCase = true)
                    val chipAccent = if (isSelected) {
                        dialogFuelTheme.primary
                    } else {
                        FuelVisualTheme.fromFuelName(fuel).primary
                    }
                    val optionTagSlug = fuel
                        .lowercase(Locale.US)
                        .replace(" ", "_")
                    Box(
                        modifier = Modifier
                            .testTag("quick_fuel_option_$optionTagSlug")
                            .defaultMinSize(minHeight = 48.dp)
                            .opticalLiquidGlassChip(
                                isSelected = isSelected,
                                accentColor = chipAccent,
                                cornerRadius = 14.dp
                            )
                            .clickable {
                                selectedFuelOption = fuel
                                inputError = null
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = fuel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) TextPrimary else Color(0xEBFFFFFF)
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            if (selectedFuelOption.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
                AutovexGlassTextField(
                    value = customFuelText,
                    onValueChange = {
                        customFuelText = it
                        inputError = null
                    },
                    label = { Text("Especificar Combustível") },
                    accentColor = dialogFuelTheme.primary,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AutovexGlassTextField(
                value = odometerText,
                onValueChange = {
                    odometerText = it
                    inputError = null
                },
                label = { Text("Odômetro Atual (km)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                accentColor = dialogFuelTheme.primary,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_fuel_odometer_input")
            )

            AutovexGlassTextField(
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
                accentColor = dialogFuelTheme.primary,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_fuel_liters_input")
            )

            AutovexGlassTextField(
                value = priceText,
                onValueChange = {
                    priceText = it
                    inputError = null
                },
                label = { Text("Preço por Litro (R$/L)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                accentColor = dialogFuelTheme.primary,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_fuel_price_input")
            )

            if (previewTotal != null) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = dialogFuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Valor Total Estimado: ${Formatters.formatCurrency(previewTotal)}",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = dialogFuelTheme.highlight
                        )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("quick_fuel_full_tank_chip")
                            .opticalLiquidGlassChip(
                                isSelected = isFullTank,
                                accentColor = dialogFuelTheme.primary,
                                cornerRadius = 14.dp
                            )
                            .clickable { isFullTank = true }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tanque Cheio",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (isFullTank) TextPrimary else TextSecondary
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("quick_fuel_partial_chip")
                            .opticalLiquidGlassChip(
                                isSelected = !isFullTank,
                                accentColor = dialogFuelTheme.primary,
                                cornerRadius = 14.dp
                            )
                            .clickable { isFullTank = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Parcial",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (!isFullTank) TextPrimary else TextSecondary
                            )
                        )
                    }
                }
                Text(
                    text = "Marque somente quando completar o tanque.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                )
            }

            if (inputError != null) {
                Text(
                    text = inputError!!,
                    color = Color(0xFFFF6B7A),
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    modifier = Modifier.testTag("quick_fuel_error_text")
                )
            }
        }
    }
}

@Composable
private fun CockpitMaintenanceConfirmDialog(
    plan: MaintenancePlanEntity,
    currentOdometer: Double,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (completedKm: Double, paidValue: Double?, workshop: String, notes: String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var kmText by remember {
        mutableStateOf(if (currentOdometer > 0.0) String.format(Locale.US, "%.0f", currentOdometer) else "")
    }
    var valueText by remember { mutableStateOf("") }
    var workshopText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AutovexDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = "CONFIRMAR MANUTENÇÃO",
        subtitle = plan.name,
        icon = Icons.Filled.Build,
        confirmText = "CONFIRMAR",
        onConfirm = {
            val km = kmText.trim().replace(",", ".").toDoubleOrNull()
            val paid = if (valueText.isBlank()) null else valueText.trim().replace(",", ".").toDoubleOrNull()
            if (km == null || !km.isFinite() || km < 0.0) {
                errorMsg = "Quilometragem inválida."
            } else if (valueText.isNotBlank() && (paid == null || !paid.isFinite() || paid < 0.0)) {
                errorMsg = "Valor pago inválido."
            } else {
                onConfirm(km, paid, workshopText, notesText)
            }
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !isSubmitting,
        confirmLoading = isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissOnBackPress = !isSubmitting,
        dismissOnClickOutside = !isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_cockpit_maintenance_confirm",
        confirmButtonTestTag = "btn_confirm_cockpit_maintenance",
        dismissButtonTestTag = "btn_cancel_cockpit_maintenance"
    ) {
        AutovexGlassTextField(
            value = kmText,
            onValueChange = { kmText = it; errorMsg = null },
            label = { Text("Quilometragem Realizada (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            accentColor = fuelTheme.primary,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_cockpit_maintenance_km")
        )
        AutovexGlassTextField(
            value = valueText,
            onValueChange = { valueText = it; errorMsg = null },
            label = { Text("Valor Pago (R$) — Opcional") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            accentColor = fuelTheme.primary,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_cockpit_maintenance_value")
        )
        AutovexGlassTextField(
            value = workshopText,
            onValueChange = { workshopText = it },
            label = { Text("Oficina (Opcional)") },
            accentColor = fuelTheme.primary,
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_cockpit_maintenance_workshop")
        )
        AutovexGlassTextField(
            value = notesText,
            onValueChange = { notesText = it },
            label = { Text("Observações (Opcional)") },
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_cockpit_maintenance_notes")
        )
        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                color = Color(0xFFFF6B7A),
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                modifier = Modifier.testTag("cockpit_maintenance_error_text")
            )
        }
    }
}

@Composable
private fun quickDialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = LocalFuelVisualTheme.current.primary,
    unfocusedBorderColor = Color(0x66FFFFFF),
    focusedLabelColor = TextPrimary,
    unfocusedLabelColor = TextSecondary
)
