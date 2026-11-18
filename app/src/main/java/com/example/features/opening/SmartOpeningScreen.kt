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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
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
import com.example.ui.components.AutovexInsetField
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.GraphiteDark
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TitaniumCard
import com.example.ui.theme.TitaniumCardElevated

private data class FuelVisualPalette(
    @DrawableRes val imageRes: Int,
    @StringRes val imageCdRes: Int,
    val accentColor: Color,
    val badgeLabel: String
)

private fun resolveFuelVisualPalette(
    theme: OpeningFuelVisualTheme,
    isActive: Boolean
): FuelVisualPalette {
    return when (theme) {
        OpeningFuelVisualTheme.ETANOL -> FuelVisualPalette(
            imageRes = R.drawable.img_splash_etanol,
            imageCdRes = R.string.smart_opening_hero_cd_etanol,
            accentColor = AutovexFuelPalette.Etanol.accent,
            badgeLabel = "ETANOL • BIOCOMBUSTÍVEL"
        )
        OpeningFuelVisualTheme.GASOLINA -> FuelVisualPalette(
            imageRes = R.drawable.img_splash_gasolina,
            imageCdRes = R.string.smart_opening_hero_cd_gasolina,
            accentColor = AutovexFuelPalette.Gasolina.accent,
            badgeLabel = "GASOLINA • ALTA ENERGIA"
        )
        OpeningFuelVisualTheme.DIESEL -> FuelVisualPalette(
            imageRes = R.drawable.img_splash_diesel,
            imageCdRes = R.string.smart_opening_hero_cd_diesel,
            accentColor = AutovexFuelPalette.Diesel.accent,
            badgeLabel = "DIESEL • TORQUE & FORÇA"
        )
        OpeningFuelVisualTheme.GNV -> FuelVisualPalette(
            imageRes = R.drawable.img_splash_gnv,
            imageCdRes = R.string.smart_opening_hero_cd_gnv,
            accentColor = AutovexFuelPalette.Gnv.accent,
            badgeLabel = "GNV • GÁS NATURAL"
        )
        OpeningFuelVisualTheme.NEUTRAL -> FuelVisualPalette(
            imageRes = R.drawable.img_splash_autovex_neutral,
            imageCdRes = R.string.smart_opening_hero_cd_neutral,
            accentColor = if (isActive) IndustrialOrange else SteelHighlight,
            badgeLabel = if (isActive) "CICLO MONITORADO" else "STANDBY TELEMÉTRICO"
        )
    }
}

@Composable
fun SmartOpeningScreen(
    uiState: SmartOpeningUiState,
    onEnterCockpit: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestFinishTrip: (TripEntryEntity) -> Unit = {},
    onConfirmFinishTrip: (tripId: Long, endOdometer: Double, closeDay: Boolean) -> Unit = { _, _, _ -> },
    onDismissFinishTrip: () -> Unit = {},
    onOpenTripsFromOpening: () -> Unit = onEnterCockpit
) {
    val telemetry = uiState.telemetry
    val operational = uiState.tripOperational
    val palette = remember(telemetry.visualTheme, telemetry.isMeasurementActive) {
        resolveFuelVisualPalette(telemetry.visualTheme, telemetry.isMeasurementActive)
    }

    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        contentVisible = true
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("smart_opening_screen"),
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ObsidianBlack.copy(alpha = 0.0f),
                                ObsidianBlack.copy(alpha = 0.96f),
                                ObsidianBlack
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val ctaInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onEnterCockpit,
                    interactionSource = ctaInteraction,
                    shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isMeasurementActive) palette.accentColor else IndustrialOrange,
                        contentColor = ObsidianBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .autovexPressScale(ctaInteraction)
                        .testTag("btn_enter_cockpit")
                ) {
                    Text(
                        text = stringResource(R.string.smart_opening_cta_enter_cockpit),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            fontSize = 14.sp
                        )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBlack,
                            GraphiteDark,
                            Color(0xFF0B0E13)
                        )
                    )
                )
                .padding(innerPadding)
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Cabeçalho com logotipo AUTOVEX 2.0 + status badge
                OpeningHeaderRow(
                    telemetry = telemetry,
                    accentColor = palette.accentColor
                )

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

                // 2. Hero visual temático do combustível (100% offline via drawable local)
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 12 }
                ) {
                    FuelHeroCard(
                        palette = palette,
                        telemetry = telemetry
                    )
                }

                // 3. Grade de telemetria real do ciclo atual
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = IndustrialOrange,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    AnimatedVisibility(
                        visible = contentVisible,
                        enter = fadeIn(tween(260, delayMillis = 50, easing = FastOutSlowInEasing))
                    ) {
                        CycleTelemetryGrid(
                            telemetry = telemetry,
                            accentColor = palette.accentColor
                        )
                    }

                    // 4. Card destaque: ESTIMATIVA DE QUILOMETRAGEM FINAL
                    AnimatedVisibility(
                        visible = contentVisible,
                        enter = fadeIn(tween(280, delayMillis = 90, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(280, delayMillis = 90)) { it / 10 }
                    ) {
                        FinalOdometerEstimateCard(
                            telemetry = telemetry,
                            accentColor = palette.accentColor
                        )
                    }

                    // 5. Seção compacta: AVALIAÇÃO DE CONSUMO (sem custos ou mistura de combustíveis)
                    AnimatedVisibility(
                        visible = contentVisible,
                        enter = fadeIn(tween(300, delayMillis = 120, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(300, delayMillis = 120)) { it / 12 }
                    ) {
                        ConsumptionEvaluationSection(
                            evaluation = telemetry.consumptionEvaluation
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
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
    accentColor: Color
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
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "AUTOVEX 2.0",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp,
                        color = TextPrimary
                    ),
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = telemetry.vehicleDisplayName ?: "TELEMETRIA VEICULAR OFFLINE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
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
            accentColor = accentColor
        )
    }
}

@Composable
private fun StatusTelemetryBadge(
    isActive: Boolean,
    statusLabel: String,
    accentColor: Color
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

    val badgeColor = if (isActive) accentColor else SteelHighlight

    Surface(
        shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
        color = badgeColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
        modifier = Modifier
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
                    .background(badgeColor)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = badgeColor
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FuelHeroCard(
    palette: FuelVisualPalette,
    telemetry: SmartOpeningTelemetry
) {
    val motionActive = LocalMotionEnabled.current && rememberLifecycleActive()
    val staticPulseState = remember { mutableFloatStateOf(0f) }
    val pulseProgressState: State<Float> = if (motionActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "energy_pulse_transition")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "energy_pulse_progress"
        )
    } else {
        staticPulseState
    }

    val perimeterPath = remember { android.graphics.Path() }
    val segmentPath = remember { android.graphics.Path() }
    val pathMeasure = remember { android.graphics.PathMeasure() }
    val glowPaint = remember {
        android.graphics.Paint().apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 4.5f
            isAntiAlias = true
            strokeCap = android.graphics.Paint.Cap.ROUND
        }
    }
    val headPosArr = remember { FloatArray(2) }
    val headTanArr = remember { FloatArray(2) }

    Surface(
        shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp),
        color = GraphiteSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            Image(
                painter = painterResource(id = palette.imageRes),
                contentDescription = stringResource(id = palette.imageCdRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("smart_opening_hero_image")
            )

            // Gradiente de contraste inferior para legibilidade HUD
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.45f to ObsidianBlack.copy(alpha = 0.35f),
                                1.0f to ObsidianBlack.copy(alpha = 0.95f)
                            )
                        )
                    )
            )

            // Perimeter Energy Pulse Canvas Overlay (reusable Path/Paint, lifecycle + reduced-motion aware)
            if (motionActive) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    val corner = 16.dp.toPx()

                    perimeterPath.reset()
                    perimeterPath.moveTo(width - corner, height)
                    perimeterPath.lineTo(width, height - corner)
                    perimeterPath.lineTo(width, 0f)
                    perimeterPath.lineTo(corner, 0f)
                    perimeterPath.lineTo(0f, corner)
                    perimeterPath.lineTo(0f, height)
                    perimeterPath.lineTo(width - corner, height)
                    perimeterPath.close()

                    pathMeasure.setPath(perimeterPath, false)
                    val totalLength = pathMeasure.length
                    if (totalLength > 0f) {
                        val p = pulseProgressState.value
                        val headPos = p * totalLength
                        val tailLength = size.width * 0.85f
                        val steps = 32

                        val boundsAlpha = when {
                            p < 0.05f -> p / 0.05f
                            p > 0.95f -> (1.0f - p) / 0.05f
                            else -> 1f
                        }.coerceIn(0f, 1f)

                        if (boundsAlpha > 0.01f) {
                            val tailStart = headPos - tailLength
                            val colorArgb = palette.accentColor.toArgb()
                            val rCol = android.graphics.Color.red(colorArgb)
                            val gCol = android.graphics.Color.green(colorArgb)
                            val bCol = android.graphics.Color.blue(colorArgb)

                            fun drawTailRange(rangeStart: Float, rangeEnd: Float) {
                                if (rangeEnd <= rangeStart) return
                                val segLen = rangeEnd - rangeStart
                                for (i in 0 until steps) {
                                    val f1 = i / steps.toFloat()
                                    val f2 = (i + 1) / steps.toFloat()
                                    val d1 = rangeStart + f1 * segLen
                                    val d2 = rangeStart + f2 * segLen

                                    if (d1 < d2) {
                                        segmentPath.reset()
                                        pathMeasure.getSegment(d1, d2, segmentPath, true)

                                        val distFromTail = (d2 - tailStart + totalLength) % totalLength
                                        val progressInTail = (distFromTail / tailLength).coerceIn(0f, 1f)
                                        val alpha = (progressInTail * progressInTail * boundsAlpha).coerceIn(0f, 1f)

                                        if (alpha > 0.01f) {
                                            glowPaint.color = android.graphics.Color.argb(
                                                (alpha * 255).toInt(),
                                                rCol,
                                                gCol,
                                                bCol
                                            )
                                            glowPaint.setShadowLayer(12f * alpha, 0f, 0f, colorArgb)
                                            drawContext.canvas.nativeCanvas.drawPath(segmentPath, glowPaint)
                                        }
                                    }
                                }
                            }

                            if (tailStart < 0f) {
                                drawTailRange(totalLength + tailStart, totalLength)
                                drawTailRange(0f, headPos)
                            } else {
                                drawTailRange(tailStart, headPos)
                            }

                            pathMeasure.getPosTan(headPos.coerceAtMost(totalLength - 1f), headPosArr, headTanArr)
                            if (headPosArr[0] != 0f || headPosArr[1] != 0f) {
                                val headAlpha = boundsAlpha
                                drawCircle(
                                    color = Color.White.copy(alpha = headAlpha),
                                    radius = 5.5f,
                                    center = androidx.compose.ui.geometry.Offset(headPosArr[0], headPosArr[1])
                                )
                                drawCircle(
                                    color = palette.accentColor,
                                    radius = 11f,
                                    center = androidx.compose.ui.geometry.Offset(headPosArr[0], headPosArr[1]),
                                    alpha = 0.9f * headAlpha
                                )
                            }
                        }
                    }
                }
            }

            // Etiqueta temática superior esquerda
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = ObsidianBlack.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, palette.accentColor.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = palette.badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp,
                        color = palette.accentColor
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Resumo imediato na base do banner
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (telemetry.isMeasurementActive) {
                            "CICLO DE CONSUMO ATIVO"
                        } else {
                            "CICLO AGUARDANDO REFERÊNCIA"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 0.9.sp,
                            color = palette.accentColor
                        )
                    )
                    Text(
                        text = telemetry.activeFuelType ?: "Nenhum ciclo ativo",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            color = TextPrimary,
                            fontSize = 20.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CycleTelemetryGrid(
    telemetry: SmartOpeningTelemetry,
    accentColor: Color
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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryMetricTile(
                label = "Combustível utilizado",
                value = fuelText,
                icon = Icons.Filled.LocalGasStation,
                accentColor = accentColor,
                valueTestTag = "smart_opening_fuel_value",
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricTile(
                label = "Data de início do ciclo",
                value = startDateText,
                icon = Icons.Filled.CalendarToday,
                accentColor = accentColor,
                valueTestTag = "smart_opening_start_date_value",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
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
                accentColor = accentColor,
                valueTestTag = "smart_opening_liters_value",
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricTile(
                label = "Odômetro atual",
                value = odometerText,
                subtext = telemetry.cycleStartOdometerKm?.let {
                    "Início ciclo: ${Formatters.formatNumber(it, 0)} km"
                },
                icon = Icons.Filled.Speed,
                accentColor = accentColor,
                valueTestTag = "smart_opening_odometer_value",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TelemetryMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    valueTestTag: String,
    modifier: Modifier = Modifier,
    subtext: String? = null
) {
    Autovex3DTile(
        modifier = modifier,
        cutCornerSize = 9.dp,
        extrudeX = 4.dp,
        extrudeY = 5.dp,
        accentColor = accentColor,
        hasWarmBottomGlow = true,
        contentPadding = 12.dp
    ) {
        val valueFontSize = when {
            value.length >= 14 -> 12.sp
            value.length >= 11 -> 13.5.sp
            else -> 15.sp
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = TextSecondary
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
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                accentColor = accentColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = valueFontSize,
                            color = TextPrimary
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
                                fontSize = 9.5.sp,
                                color = TextMuted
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
    accentColor: Color
) {
    val estimateState = telemetry.estimateState
    val cardAccent = when (estimateState) {
        is OpeningEstimateState.Available -> accentColor
        is OpeningEstimateState.Unavailable -> StatusAmber
    }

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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp,
                        letterSpacing = 0.7.sp,
                        color = cardAccent
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (estimateState is OpeningEstimateState.Available) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = cardAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "${estimateState.pureCyclesCount} CICLOS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = cardAccent
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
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
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 25.sp,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("smart_opening_estimate_value")
                            )
                            Text(
                                text = "Distância estimada: $animatedRemainingDist",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = cardAccent,
                                    fontSize = 11.5.sp
                                )
                            )
                            Text(
                                text = "Média histórica (${telemetry.activeFuelType}): $animatedAvgKmL km/L",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 10.5.sp
                                )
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
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 14.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_estimate_value")
                            )
                            if (!estimateState.detail.isNullOrBlank()) {
                                Text(
                                    text = estimateState.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondary,
                                        fontSize = 11.5.sp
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
                    tint = TextMuted,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(13.dp)
                )
                Text(
                    text = telemetry.disclaimer,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp
                    ),
                    modifier = Modifier.testTag("smart_opening_estimate_disclaimer")
                )
            }
        }
    }
}

@Composable
private fun ConsumptionEvaluationSection(
    evaluation: SmartOpeningConsumptionEvaluation
) {
    val (accentColor, statusIcon) = when (evaluation) {
        is SmartOpeningConsumptionEvaluation.Available -> when (evaluation.classification) {
            EfficiencyClassification.IMPROVING -> AutovexFuelPalette.Etanol.accent to Icons.AutoMirrored.Filled.TrendingUp
            EfficiencyClassification.STABLE -> NeonCyan to Icons.AutoMirrored.Filled.TrendingFlat
            EfficiencyClassification.WORSENING -> StatusRed to Icons.AutoMirrored.Filled.TrendingDown
            EfficiencyClassification.INSUFFICIENT_DATA -> SteelHighlight to Icons.Filled.Info
        }
        is SmartOpeningConsumptionEvaluation.Unavailable -> SteelHighlight to Icons.Filled.Info
    }

    Surface(
        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
        color = TitaniumCard,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_opening_consumption_eval_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(TitaniumCardElevated, GraphiteDark)
                    )
                )
                .padding(14.dp),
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
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "AVALIAÇÃO DE CONSUMO",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.9.sp,
                            color = accentColor
                        )
                    )
                }

                if (evaluation is SmartOpeningConsumptionEvaluation.Available) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = evaluation.classification.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = accentColor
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
                        accentColor = accentColor,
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
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatNumber(evaluation.historicalAvgKmPerLiter, 2)} km/L",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary,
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
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor,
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
                        accentColor = accentColor,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (evaluation.trendSummary.isNotBlank()) {
                                Text(
                                    text = "Tendência: ${evaluation.trendSummary}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        color = accentColor,
                                        fontSize = 10.5.sp
                                    ),
                                    modifier = Modifier.testTag("smart_opening_consumption_eval_trend")
                                )
                            }

                            Text(
                                text = evaluation.explanation,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextSecondary,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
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
                        accentColor = accentColor,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = evaluation.message,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 11.5.sp
                                ),
                                modifier = Modifier.testTag("smart_opening_consumption_eval_unavailable")
                            )
                            if (!evaluation.detail.isNullOrBlank()) {
                                Text(
                                    text = evaluation.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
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
