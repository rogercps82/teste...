package com.example.features.opening

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.diagnostics.CrashDiagnosticAvailableBanner
import com.example.core.diagnostics.CrashDiagnosticDialog
import com.example.core.diagnostics.CrashDiagnosticDiscreetFooterAction
import com.example.core.diagnostics.CrashDiagnosticManager
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.EfficiencyClassification
import com.example.domain.model.OpeningEstimateState
import com.example.domain.model.OpeningFuelVisualTheme
import com.example.domain.model.SmartOpeningConsumptionEvaluation
import com.example.domain.model.SmartOpeningTelemetry
import com.example.features.trips.ActiveTripTelemetryCard
import com.example.features.trips.FinishTripDialog
import com.example.features.trips.TripOperationalStatus
import com.example.features.trips.TripOperationalStatusBanner
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.components.Autovex3DTile
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.DynamicFuelArtwork
import com.example.ui.components.FuelEfficiencySpeedometerCard
import com.example.ui.components.drawMachinedRecessedCavity
import com.example.ui.components.gauge.ScrollVisibilityHysteresis
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.rememberAnimatedFuelTheme

@Composable
fun SmartOpeningScreen(
    uiState: SmartOpeningUiState,
    onEnterCockpit: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestFinishTrip: (TripEntryEntity) -> Unit = {},
    onConfirmFinishTrip: (tripId: Long, endOdometer: Double, closeDay: Boolean) -> Unit = { _, _, _ -> },
    onDismissFinishTrip: () -> Unit = {},
    onOpenTripsFromOpening: () -> Unit = onEnterCockpit,
    onRetryEstimate: () -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    onGaugeAnimationRunCountChanged: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val telemetry = uiState.telemetry
    val operational = uiState.tripOperational
    var showCrashDiagnosticDialog by remember { mutableStateOf(false) }
    var crashReportRefreshKey by remember { mutableStateOf(0) }
    val gaugeVisibilityBounds = remember {
        object {
            var viewportTopPx: Float = 0f
            var viewportHeightPx: Float = 0f
            var gaugeTopPx: Float = 0f
            var gaugeHeightPx: Float = 0f
        }
    }
    var isGaugeVisibleInViewport by remember { mutableStateOf(false) }
    fun recomputeGaugeVisibility() {
        if (gaugeVisibilityBounds.viewportHeightPx > 0f && gaugeVisibilityBounds.gaugeHeightPx > 0f) {
            val visibleFraction = ScrollVisibilityHysteresis.computeVisibleFraction(
                itemTopInScrollPx = gaugeVisibilityBounds.gaugeTopPx,
                itemHeightPx = gaugeVisibilityBounds.gaugeHeightPx,
                scrollOffsetPx = gaugeVisibilityBounds.viewportTopPx,
                viewportHeightPx = gaugeVisibilityBounds.viewportHeightPx
            )
            val nextVisible = ScrollVisibilityHysteresis.nextVisibilityState(
                wasVisible = isGaugeVisibleInViewport,
                visibleFraction = visibleFraction
            )
            if (nextVisible != isGaugeVisibleInViewport) {
                isGaugeVisibleInViewport = nextVisible
            }
        }
    }
    val crashReportMetadata = remember(crashReportRefreshKey) {
        CrashDiagnosticManager.getLatestReportMetadata(context)
    }
    val targetFuelTheme = telemetry.activeFuelType
        ?.takeIf { it.isNotBlank() }
        ?.let {
            FuelVisualTheme.fromFuelName(
                fuelName = it,
                isActive = telemetry.isMeasurementActive
            )
        }
        ?: FuelVisualTheme.fromOpeningTheme(
            theme = telemetry.visualTheme,
            isActive = telemetry.isMeasurementActive
        )
    val animatedFuelTheme = rememberAnimatedFuelTheme(targetTheme = targetFuelTheme)

    CompositionLocalProvider(LocalFuelVisualTheme provides animatedFuelTheme) {
    AutovexHudBackground(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("smart_opening_screen"),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color(0xCC0A0C0F),
                                        Color(0xF50A0C0F)
                                    )
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AutovexGlassActionButton(
                            text = stringResource(R.string.smart_opening_cta_enter_cockpit),
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            accentColor = animatedFuelTheme.primary,
                            isPrimary = true,
                            minHeight = 52.dp,
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                            onClick = onEnterCockpit,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth(),
                            testTag = "btn_enter_cockpit"
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                        .onGloballyPositioned { coords ->
                            gaugeVisibilityBounds.viewportTopPx = coords.positionInRoot().y
                            gaugeVisibilityBounds.viewportHeightPx = coords.size.height.toFloat()
                            recomputeGaugeVisibility()
                        },
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Cabeçalho com logotipo AUTOVEX 2.0 + status badge cromático
                        OpeningHeaderRow(
                            telemetry = telemetry,
                            fuelTheme = animatedFuelTheme
                        )

                        // 1a. Faixa discreta e temporária exibida apenas quando há relatório de crash salvo
                        if (crashReportMetadata != null) {
                            CrashDiagnosticAvailableBanner(
                                metadata = crashReportMetadata,
                                accentColor = animatedFuelTheme.primary,
                                onOpenDiagnostic = { showCrashDiagnosticDialog = true }
                            )
                        }

                        // 1b. Telemetria de Deslocamento (4 estados mutuamente exclusivos; animação só em IN_PROGRESS)
                        when (operational.status) {
                            TripOperationalStatus.IN_PROGRESS -> {
                                val activeTrip = operational.subjectTrip
                                if (activeTrip != null) {
                                    ActiveTripTelemetryCard(
                                        activeTrip = activeTrip,
                                        currentOdometer = uiState.currentVehicleOdometer,
                                        onFinishClick = { onRequestFinishTrip(activeTrip) },
                                        isAnimationEnabled = true
                                    )
                                }
                            }
                            TripOperationalStatus.EDITING,
                            TripOperationalStatus.PENDING_FINALIZATION,
                            TripOperationalStatus.DAY_CLOSED -> {
                                TripOperationalStatusBanner(
                                    snapshot = operational,
                                    onResumeFinalizeClick = onRequestFinishTrip,
                                    onOpenTripsClick = onOpenTripsFromOpening
                                )
                            }
                            TripOperationalStatus.IDLE -> Unit
                        }

                        // 2. Arte dinâmica independente por combustível + borda cristalina animada
                        DynamicFuelArtwork(
                            fuelTheme = animatedFuelTheme,
                            isMeasurementActive = telemetry.isMeasurementActive,
                            activeFuelTitle = telemetry.activeFuelType ?: "Nenhum ciclo ativo"
                        )

                        // 3. Sport Premium 3D Consumption Gauge posicionado logo abaixo da imagem do veículo,
                        //    mantendo controle de visibilidade no scroll para reanimar ao sair e retornar à tela
                        FuelEfficiencySpeedometerCard(
                            gaugeState = telemetry.efficiencyGaugeState,
                            fuelTheme = animatedFuelTheme,
                            isLoading = uiState.isLoading,
                            isVisibleInViewport = isGaugeVisibleInViewport,
                            onAnimationRunCountChanged = onGaugeAnimationRunCountChanged,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                gaugeVisibilityBounds.gaugeTopPx = coords.positionInRoot().y
                                gaugeVisibilityBounds.gaugeHeightPx = coords.size.height.toFloat()
                                recomputeGaugeVisibility()
                            }
                        )

                        // 4. Grade de telemetria real e demais cards informativos do ciclo atual
                        if (uiState.isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = animatedFuelTheme.primary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Card de estimativa mantém estado D (carregamento discreto) sem afirmar que o ciclo precisa finalizar
                            FinalOdometerEstimateCard(
                                telemetry = telemetry.copy(
                                    estimateState = OpeningEstimateState.Loading()
                                ),
                                fuelTheme = animatedFuelTheme,
                                onRetryEstimate = onRetryEstimate
                            )
                        } else {
                            CycleTelemetryGrid(
                                telemetry = telemetry,
                                fuelTheme = animatedFuelTheme
                            )

                            // 5. Card destaque: ESTIMATIVA DE QUILOMETRAGEM FINAL
                            FinalOdometerEstimateCard(
                                telemetry = telemetry,
                                fuelTheme = animatedFuelTheme,
                                onRetryEstimate = onRetryEstimate
                            )

                            // 6. Seção compacta: AVALIAÇÃO DE CONSUMO
                            ConsumptionEvaluationSection(
                                evaluation = telemetry.consumptionEvaluation,
                                fuelTheme = animatedFuelTheme
                            )
                        }

                        // Acesso temporário discreto para exportação de diagnóstico interno de crash
                        CrashDiagnosticDiscreetFooterAction(
                            hasReport = crashReportMetadata != null,
                            onClick = { showCrashDiagnosticDialog = true }
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
    }

    if (showCrashDiagnosticDialog) {
        CrashDiagnosticDialog(
            onDismiss = { showCrashDiagnosticDialog = false },
            onReportsChanged = { crashReportRefreshKey += 1 },
            accentColor = animatedFuelTheme.primary
        )
    }

    uiState.pendingFinishTripDialogTarget?.let { trip ->
        FinishTripDialog(
            activeTrip = trip,
            currentVehicleOdometer = uiState.currentVehicleOdometer,
            externalError = uiState.tripFeedbackError,
            onDismiss = onDismissFinishTrip,
            onConfirm = { endOdo, closeDay ->
                onConfirmFinishTrip(trip.id, endOdo, closeDay)
            }
        )
    }
}

@Composable
private fun OpeningHeaderRow(
    telemetry: SmartOpeningTelemetry,
    fuelTheme: AnimatedFuelVisualTheme
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {}
                .testTag("smart_opening_logo")
        ) {
            Image(
                painter = painterResource(id = R.drawable.autovex_emblem),
                contentDescription = stringResource(R.string.smart_opening_logo_cd),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CutCornerShape(6.dp))
                    .border(
                        1.2.dp,
                        Brush.linearGradient(
                            listOf(
                                fuelTheme.borderStart.copy(alpha = 0.85f),
                                fuelTheme.primary.copy(alpha = 0.78f)
                            )
                        ),
                        CutCornerShape(6.dp)
                    )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "AUTOVEX 2.0",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.5.sp,
                        color = TextPrimary
                    ),
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = telemetry.vehicleDisplayName ?: "TELEMETRIA VEICULAR OFFLINE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))
        StatusTelemetryBadge(
            isActive = telemetry.isMeasurementActive,
            statusLabel = telemetry.statusLabel,
            fuelTheme = fuelTheme
        )
    }
}

@Composable
private fun StatusTelemetryBadge(
    isActive: Boolean,
    statusLabel: String,
    fuelTheme: AnimatedFuelVisualTheme
) {
    val motionActive = LocalMotionEnabled.current && rememberLifecycleActive()
    val staticAlphaState = remember(isActive) {
        mutableFloatStateOf(if (isActive) 1.0f else 0.7f)
    }
    val ledAlphaState: State<Float> = if (isActive && motionActive) {
        val pulseTransition = rememberInfiniteTransition(label = "opening_led_pulse")
        pulseTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "opening_led_alpha"
        )
    } else {
        staticAlphaState
    }

    val badgeColor = if (isActive) fuelTheme.primary else SteelHighlight

    Box(
        modifier = Modifier
            .clip(CutCornerShape(6.dp))
            .drawBehind {
                drawMachinedRecessedCavity(
                    cutPx = 6.dp.toPx(),
                    accentColor = badgeColor,
                    isFocused = isActive,
                    accentIntensity = if (isActive) 0.72f else 0.25f
                )
            }
            .semantics(mergeDescendants = true) {}
            .testTag("smart_opening_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = ledAlphaState.value }
                    .clip(CircleShape)
                    .background(if (isActive) fuelTheme.highlight else badgeColor)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.45.sp,
                    color = TextPrimary
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CycleTelemetryGrid(
    telemetry: SmartOpeningTelemetry,
    fuelTheme: AnimatedFuelVisualTheme
) {
    val fuelText = telemetry.activeFuelType ?: "Nenhum ciclo ativo"
    val startDateText = telemetry.cycleStartDateMs?.let { Formatters.formatShortDate(it) } ?: "--/--/----"
    val litersText = rememberAnimatedCounterText(
        targetValue = if (telemetry.isMeasurementActive) telemetry.accumulatedLiters else null,
        nullFallback = "--"
    ) { Formatters.formatLiters(it) }
    val odometerText = rememberAnimatedCounterText(
        targetValue = telemetry.currentOdometerKm,
        nullFallback = "-- km"
    ) { "${Formatters.formatNumber(it, 0)} km" }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryMetricTile(
                label = "Combustível utilizado",
                value = fuelText,
                subtext = if (telemetry.isMeasurementActive) "Ciclo em andamento" else "Aguardando referência",
                icon = Icons.Filled.LocalGasStation,
                fuelTheme = fuelTheme,
                valueTestTag = "smart_opening_fuel_value",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("smart_opening_card_fuel")
            )
            TelemetryMetricTile(
                label = "Data de início do ciclo",
                value = startDateText,
                subtext = if (telemetry.isMeasurementActive) "Referência do ciclo" else "Sem ciclo aberto",
                icon = Icons.Filled.CalendarToday,
                fuelTheme = fuelTheme,
                valueTestTag = "smart_opening_start_date_value",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("smart_opening_card_start_date")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryMetricTile(
                label = "Litros acumulados",
                value = litersText,
                subtext = if (telemetry.isMeasurementActive) {
                    "${telemetry.partialFillsCount} abast. parcial(is) no ciclo"
                } else {
                    "Sem ciclo aberto"
                },
                icon = Icons.Filled.WaterDrop,
                fuelTheme = fuelTheme,
                valueTestTag = "smart_opening_liters_value",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("smart_opening_card_liters")
            )
            TelemetryMetricTile(
                label = "Odômetro atual",
                value = odometerText,
                subtext = telemetry.cycleStartOdometerKm?.let {
                    "Início ciclo: ${Formatters.formatNumber(it, 0)} km"
                } ?: "Leitura atual do painel",
                icon = Icons.Filled.Speed,
                fuelTheme = fuelTheme,
                valueTestTag = "smart_opening_odometer_value",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("smart_opening_card_odometer")
            )
        }
    }
}

@Composable
private fun TelemetryMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    fuelTheme: AnimatedFuelVisualTheme,
    valueTestTag: String,
    modifier: Modifier = Modifier,
    subtext: String? = null
) {
    Autovex3DTile(
        modifier = modifier.heightIn(min = 98.dp),
        cutCornerSize = 9.dp,
        extrudeX = 4.dp,
        extrudeY = 5.dp,
        accentColor = fuelTheme.primary,
        hasWarmBottomGlow = true,
        contentPadding = 12.dp
    ) {
        val valueFontSize = when {
            value.length >= 14 -> 12.sp
            value.length >= 11 -> 13.5.sp
            else -> 15.sp
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label.uppercase(java.util.Locale("pt", "BR")),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.5.sp,
                        color = TextPrimary
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fuelTheme.highlight,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                cutCornerSize = 5.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = value,
                        style = AutovexNumericTypography.kpiValue.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = valueFontSize,
                            color = TextPrimary,
                            shadow = null
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag(valueTestTag)
                    )
                    if (!subtext.isNullOrBlank()) {
                        Text(
                            text = subtext,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 9.5.sp,
                                color = TextSecondary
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
}

@Composable
private fun FinalOdometerEstimateCard(
    telemetry: SmartOpeningTelemetry,
    fuelTheme: AnimatedFuelVisualTheme,
    onRetryEstimate: () -> Unit = {}
) {
    val estimateState = telemetry.estimateState
    val cardAccent = fuelTheme.primary

    Autovex3DTile(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_opening_estimate_card"),
        cutCornerSize = 12.dp,
        extrudeX = 5.dp,
        extrudeY = 6.dp,
        accentColor = cardAccent,
        hasWarmBottomGlow = true,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ESTIMATIVA DE QUILOMETRAGEM FINAL",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.65.sp,
                        color = TextPrimary
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (estimateState is OpeningEstimateState.Available) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CutCornerShape(4.dp))
                                .drawBehind {
                                    drawMachinedRecessedCavity(
                                        cutPx = 4.dp.toPx(),
                                        accentColor = cardAccent,
                                        isFocused = true,
                                        accentIntensity = 0.65f
                                    )
                                }
                        ) {
                            Text(
                                text = "PROJEÇÃO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.4.sp,
                                    color = fuelTheme.highlight
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                    .testTag("smart_opening_estimate_projection_badge")
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CutCornerShape(4.dp))
                                .drawBehind {
                                    drawMachinedRecessedCavity(
                                        cutPx = 4.dp.toPx(),
                                        accentColor = cardAccent,
                                        isFocused = false,
                                        accentIntensity = 0.55f
                                    )
                                }
                        ) {
                            val cyclesLabel = if (estimateState.pureCyclesCount == 1) {
                                "1 CICLO"
                            } else {
                                "${estimateState.pureCyclesCount} CICLOS"
                            }
                            Text(
                                text = cyclesLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.35.sp,
                                    color = fuelTheme.highlight
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("smart_opening_estimate_cycles_badge")
                            )
                        }
                    }
                }
            }

            when (estimateState) {
                is OpeningEstimateState.Available -> {
                    val animatedFinalOdometer = rememberAnimatedCounterText(
                        targetValue = estimateState.estimatedFinalOdometerKm,
                        nullFallback = "-- km",
                        durationMs = 1100
                    ) { "${Formatters.formatNumber(it, 0)} km" }
                    val animatedRemainingDist = rememberAnimatedCounterText(
                        targetValue = estimateState.estimatedRemainingDistanceKm,
                        nullFallback = "-- km",
                        durationMs = 950
                    ) { "+${Formatters.formatNumber(it, 0)} km" }
                    val animatedAvgKmL = rememberAnimatedCounterText(
                        targetValue = estimateState.historicalAvgKmPerLiter,
                        nullFallback = "--",
                        durationMs = 850
                    ) { Formatters.formatNumber(it, 2) }
                    val accumulatedLitersFormatted = Formatters.formatLiters(estimateState.accumulatedLiters)

                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = animatedFinalOdometer,
                                style = AutovexNumericTypography.odometerHero.copy(
                                    fontSize = 25.sp,
                                    color = fuelTheme.highlight
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("smart_opening_estimate_value")
                            )
                            Text(
                                text = "Distância projetada: $animatedRemainingDist",
                                style = AutovexNumericTypography.tabularAmount.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    fontSize = 11.5.sp
                                )
                            )
                            Text(
                                text = "Média histórica (${telemetry.activeFuelType}): $animatedAvgKmL km/L",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    color = TextSecondary,
                                    fontSize = 10.5.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_estimate_avg")
                            )
                            Text(
                                text = "Litros acumulados no ciclo atual: $accumulatedLitersFormatted",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    color = TextSecondary,
                                    fontSize = 10.5.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_estimate_liters")
                            )
                        }
                    }
                }

                is OpeningEstimateState.Unavailable -> {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = estimateState.message,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fuelTheme.highlight,
                                    fontSize = 14.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_estimate_value")
                            )
                            if (!estimateState.detail.isNullOrBlank()) {
                                Text(
                                    text = estimateState.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.5.sp
                                    )
                                )
                            }
                        }
                    }
                }

                is OpeningEstimateState.Loading -> {
                    AutovexInsetField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_opening_estimate_loading"),
                        cutCornerSize = 6.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = fuelTheme.highlight,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = estimateState.message,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = InterFontFamily,
                                    color = TextSecondary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_estimate_value")
                            )
                        }
                    }
                }

                is OpeningEstimateState.Error -> {
                    AutovexInsetField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_opening_estimate_error"),
                        cutCornerSize = 6.dp,
                        accentColor = MaterialTheme.colorScheme.error,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = "Erro na leitura dos dados",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = estimateState.message,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 13.5.sp
                                    ),
                                    modifier = Modifier.testTag("smart_opening_estimate_value")
                                )
                            }
                            if (!estimateState.detail.isNullOrBlank()) {
                                Text(
                                    text = estimateState.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.5.sp
                                    )
                                )
                            }
                            OutlinedButton(
                                onClick = onRetryEstimate,
                                border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_retry_opening_estimate")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Tentar novamente",
                                    tint = fuelTheme.highlight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Tentar novamente",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = fuelTheme.highlight.copy(alpha = 0.85f),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(13.dp)
                )
                Text(
                    text = telemetry.disclaimer,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        lineHeight = 14.5.sp
                    ),
                    modifier = Modifier.testTag("smart_opening_estimate_disclaimer")
                )
            }
        }
    }
}

@Composable
private fun ConsumptionEvaluationSection(
    evaluation: SmartOpeningConsumptionEvaluation,
    fuelTheme: AnimatedFuelVisualTheme
) {
    val statusIcon = when (evaluation) {
        is SmartOpeningConsumptionEvaluation.Available -> when (evaluation.classification) {
            EfficiencyClassification.IMPROVING -> Icons.AutoMirrored.Filled.TrendingUp
            EfficiencyClassification.STABLE -> Icons.AutoMirrored.Filled.TrendingFlat
            EfficiencyClassification.WORSENING -> Icons.AutoMirrored.Filled.TrendingDown
            EfficiencyClassification.INSUFFICIENT_DATA -> Icons.Filled.Info
        }
        is SmartOpeningConsumptionEvaluation.Unavailable -> Icons.Filled.Info
    }
    val cardAccent = fuelTheme.primary

    Autovex3DTile(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_opening_consumption_eval_card"),
        cutCornerSize = 12.dp,
        extrudeX = 5.dp,
        extrudeY = 6.dp,
        accentColor = cardAccent,
        hasWarmBottomGlow = true,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = "Avaliação de consumo",
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "AVALIAÇÃO DE CONSUMO",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            letterSpacing = 0.75.sp,
                            color = TextPrimary
                        )
                    )
                }

                if (evaluation is SmartOpeningConsumptionEvaluation.Available) {
                    Box(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    cutPx = 4.dp.toPx(),
                                    accentColor = cardAccent,
                                    isFocused = true,
                                    accentIntensity = 0.68f
                                )
                            }
                    ) {
                        Text(
                            text = evaluation.classification.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.4.sp,
                                color = fuelTheme.highlight
                            ),
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("smart_opening_consumption_eval_classification")
                        )
                    }
                }
            }

            when (evaluation) {
                is SmartOpeningConsumptionEvaluation.Available -> {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Média real (${evaluation.fuelName})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatNumber(evaluation.historicalAvgKmPerLiter, 2)} km/L",
                                    style = AutovexNumericTypography.kpiValue.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        color = fuelTheme.highlight,
                                        fontSize = 19.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("smart_opening_consumption_eval_avg")
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Recente (${evaluation.validCyclesCount} ciclos)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "${Formatters.formatNumber(evaluation.recentAvgKmPerLiter, 2)} km/L" +
                                        (evaluation.evolutionDeltaPercent?.let {
                                            " (${Formatters.formatSignedPercent(it)})"
                                        } ?: ""),
                                    style = AutovexNumericTypography.tabularAmount.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontSize = 11.5.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (evaluation.trendSummary.isNotBlank()) {
                                Text(
                                    text = "Tendência: ${evaluation.trendSummary}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fuelTheme.highlight,
                                        fontSize = 10.5.sp
                                    ),
                                    modifier = Modifier.testTag("smart_opening_consumption_eval_trend")
                                )
                            }

                            Text(
                                text = evaluation.explanation,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    color = TextPrimary.copy(alpha = 0.88f),
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.5.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_consumption_eval_explanation")
                            )
                        }
                    }
                }

                is SmartOpeningConsumptionEvaluation.Unavailable -> {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = evaluation.message,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fuelTheme.highlight,
                                    fontSize = 12.5.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_consumption_eval_unavailable")
                            )
                            if (!evaluation.detail.isNullOrBlank()) {
                                Text(
                                    text = evaluation.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
