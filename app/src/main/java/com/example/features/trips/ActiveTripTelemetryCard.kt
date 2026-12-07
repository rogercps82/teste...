package com.example.features.trips

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.theme.LocalCardBorderAnimationEnabled
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsSignalStatus
import com.example.ui.animations.rememberAutovexAnimatedDouble
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Painel de deslocamento ativo com dados GPS ao vivo e acabamento esportivo em aço escovado.
 * O desenho entre A e B é apenas ilustrativo; distância, velocidades e tempos vêm do GPS real.
 */
@Composable
fun ActiveTripTelemetryCard(
    activeTrip: TripEntryEntity,
    currentOdometer: Double,
    onFinishClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAnimationEnabled: Boolean = true,
    gpsSnapshot: TripGpsLiveSnapshot = TripGpsLiveSnapshot()
) {
    val motionEnabled = LocalMotionEnabled.current
    val fuelTheme = LocalFuelVisualTheme.current
    val isLifecycleStarted = rememberLifecycleActive()
    val shouldAnimate = isAnimationEnabled && motionEnabled && isLifecycleStarted

    val staticPhaseState = remember { mutableStateOf(0.18f) }
    val animPhaseState: State<Float> = if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "active_trip_telemetry")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "active_trip_phase"
        )
    } else {
        staticPhaseState
    }

    var nowMillis by remember(activeTrip.id) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeTrip.id) {
        nowMillis = System.currentTimeMillis()
        while (isActive) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalMinutes = max(0L, durationMs) / 60_000L
        return when {
            totalMinutes >= 60L -> "${totalMinutes / 60L}h ${totalMinutes % 60L}m"
            totalMinutes >= 1L -> "${totalMinutes} min"
            else -> "< 1 min"
        }
    }
    val matchingGps = gpsSnapshot.takeIf { it.tripId == activeTrip.id }
    val gpsStatus = matchingGps?.computeEffectiveStatus(nowMillis) ?: TripGpsSignalStatus.SEARCHING
    val gpsIsActive = gpsStatus == TripGpsSignalStatus.ACTIVE
    val distanceKm = matchingGps?.distanceKm?.takeIf { it.isFinite() && it >= 0.0 }
    val distanceDisplay = distanceKm?.let { "${Formatters.formatNumber(it, 1)} km" } ?: "—"
    val currentSpeedDisplay = matchingGps?.computeEffectiveSpeedKmh(nowMillis)
        ?.let { "${Formatters.formatNumber(it, 0)} km/h" } ?: "—"
    val maxSpeedDisplay = matchingGps?.maxSpeedKmh?.takeIf { it.isFinite() && it > 0.0 }
        ?.let { "${Formatters.formatNumber(it, 0)} km/h" } ?: "—"
    val movingDurationMs = matchingGps?.computeEffectiveMovingTimeMs(nowMillis)
    val stoppedDurationMs = matchingGps?.computeEffectiveStoppedTimeMs(nowMillis)
    val movingTimeDisplay = movingDurationMs?.let(::formatDuration) ?: "—"
    val stoppedTimeDisplay = stoppedDurationMs?.let(::formatDuration) ?: "—"
    val averageDuration = max(0L, nowMillis - (matchingGps?.distanceStartedAtMs ?: activeTrip.startTimestamp))
    val averageSpeed = matchingGps?.takeIf { gpsIsActive && !it.hasUnmeasuredGpsGap }
        ?.computeAverageSpeedKmh(averageDuration)
    val avgSpeedDisplay = averageSpeed?.let { "${Formatters.formatNumber(it, 0)} km/h" } ?: "—"
    val gpsStatusDisplay = when (gpsStatus) {
        TripGpsSignalStatus.ACTIVE -> "GPS ATIVO • DADOS ATUALIZADOS"
        TripGpsSignalStatus.SEARCHING -> "PROCURANDO SINAL GPS"
        TripGpsSignalStatus.SIGNAL_LOST -> "SINAL GPS PERDIDO • AGUARDANDO RETORNO"
        TripGpsSignalStatus.PERMISSION_REQUIRED -> "PERMISSÃO DE LOCALIZAÇÃO NECESSÁRIA"
        TripGpsSignalStatus.GPS_DISABLED -> "GPS DESATIVADO NO APARELHO"
        TripGpsSignalStatus.INACTIVE -> "GPS INDISPONÍVEL"
    }

    val cachedTrackPath = remember { Path() }
    val cachedSegAndroidPath = remember { android.graphics.Path() }
    val cachedPathMeasure = remember { android.graphics.PathMeasure() }
    val cachedPos = remember { FloatArray(2) }
    val cachedTan = remember { FloatArray(2) }
    val cachedCarBeamPath = remember { Path() }
    val cachedCarBodyPath = remember { Path() }
    val cachedCarCabinPath = remember { Path() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF151A20),
        border = BorderStroke(1.6.dp, Brush.linearGradient(listOf(Color(0xFFE0E5EA), Color(0xFF626D78), Color(0xFF252C34), fuelTheme.primary.copy(alpha = 0.82f)))),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_active_trip_telemetry")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Fibra de carbono com acabamento metálico discreto; sem material de vidro.
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCarbonFiberTexture(accentColor = fuelTheme.primary)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.36f), fuelTheme.highlight.copy(alpha = 0.14f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.42f
                    ),
                    size = Size(size.width, size.height * 0.42f)
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.28f to Color.Transparent,
                            0.40f to Color.White.copy(alpha = 0.22f),
                            0.50f to Color.Transparent,
                            1.00f to Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.90f, size.height)
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Cabeçalho: DESLOCAMENTO EM ANDAMENTO + Badge verde pulsante AO VIVO
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(fuelTheme.primary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DESLOCAMENTO EM ANDAMENTO",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (gpsIsActive) Color(0xFF4CAF50) else Color(0xFFFFB74D)).copy(alpha = 0.20f),
                        border = BorderStroke(1.dp, Color(0xFF89939D).copy(alpha = 0.72f)),
                        modifier = Modifier.testTag("badge_telemetry_ao_vivo")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer {
                                        alpha = if (shouldAnimate) {
                                            (0.55f + 0.45f * sin(animPhaseState.value * 6.0 * PI).toFloat()).coerceIn(0.35f, 1f)
                                        } else {
                                            0.5f
                                        }
                                    }
                                    .clip(CircleShape)
                                    .background(if (gpsIsActive) Color(0xFF4CAF50) else Color(0xFFFFB74D))
                            )
                            Text(
                                text = if (gpsIsActive) "GPS AO VIVO" else "GPS SEM SINAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }

                // Painel de Mapa Estilizado em Cavidade de Vidro Esculpido
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0B1016),
                    border = BorderStroke(1.1.dp, Brush.linearGradient(listOf(Color(0xFF89939D), Color(0xFF303943), fuelTheme.primary.copy(alpha = 0.70f)))),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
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
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Ponto A Origem",
                                    tint = fuelTheme.highlight,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "A: ${activeTrip.origin}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = " ➔ ",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = fuelTheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Ponto B Destino",
                                    tint = fuelTheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "B: ${activeTrip.destination}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(text = gpsStatusDisplay, style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = if (gpsIsActive) Color(0xFF7DDBA0) else Color(0xFFFFC46B)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(text = "TRAJETO ILUSTRATIVO • NÃO REPRESENTA RUAS REAIS", style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily, fontSize = 8.sp, color = TextSecondary), maxLines = 1)
                        // Linha visual ilustrativa entre A e B; distância e velocidades vêm exclusivamente do GPS.
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .testTag("canvas_telemetry_route")
                        ) {
                            drawStylizedMapGrid(accentColor = fuelTheme.primary)

                            val padX = 20.dp.toPx()
                            val startX = padX
                            val endX = size.width - padX
                            val spanX = (endX - startX).coerceAtLeast(40f)
                            val baselineY = size.height * 0.52f
                            val ampY = (size.height * 0.28f).coerceAtLeast(14f)

                            // Curva determinística suave com EXATAS 2 subidas e 2 descidas: y = baseline - amp * sin(4 * PI * u)
                            val steps = 72
                            cachedTrackPath.reset()
                            for (i in 0..steps) {
                                val u = i / steps.toFloat()
                                val x = startX + u * spanX
                                val y = baselineY - ampY * sin(4.0 * PI * u).toFloat()
                                if (i == 0) cachedTrackPath.moveTo(x, y) else cachedTrackPath.lineTo(x, y)
                            }

                            // Via base + trilho interno dinâmico na paleta do combustível ativo
                            drawPath(
                                path = cachedTrackPath,
                                color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.24f, alpha = 0.85f),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = cachedTrackPath,
                                color = fuelTheme.primary.copy(alpha = 0.34f),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Movimento contínuo A -> B -> A com easing suave nos retornos
                            val animPhase = animPhaseState.value
                            val isForward = animPhase < 0.5f
                            val t = if (isForward) {
                                val local = animPhase / 0.5f
                                (0.5f - 0.5f * cos(PI * local).toFloat()).coerceIn(0f, 1f)
                            } else {
                                val local = (animPhase - 0.5f) / 0.5f
                                (1f - (0.5f - 0.5f * cos(PI * local).toFloat())).coerceIn(0f, 1f)
                            }

                            cachedPathMeasure.setPath(cachedTrackPath.asAndroidPath(), false)
                            val totalLength = cachedPathMeasure.length
                            if (totalLength > 0f) {
                                val currentDist = (t * totalLength).coerceIn(0f, totalLength)
                                val trailLength = (totalLength * 0.24f).coerceAtLeast(24f)
                                val trailSegments = 14

                                // Pulso luminoso com rastro transparente progressivo estritamente atrás do carro
                                for (sIdx in 0 until trailSegments) {
                                    val f1 = sIdx / trailSegments.toFloat()
                                    val f2 = (sIdx + 1) / trailSegments.toFloat()
                                    val segStart: Float
                                    val segEnd: Float
                                    if (isForward) {
                                        val originDist = max(0f, currentDist - trailLength)
                                        segStart = originDist + f1 * (currentDist - originDist)
                                        segEnd = originDist + f2 * (currentDist - originDist)
                                    } else {
                                        val originDist = min(totalLength, currentDist + trailLength)
                                        segStart = currentDist + (1f - f2) * (originDist - currentDist)
                                        segEnd = currentDist + (1f - f1) * (originDist - currentDist)
                                    }
                                    if (segEnd > segStart + 0.2f) {
                                        cachedSegAndroidPath.reset()
                                        cachedPathMeasure.getSegment(segStart, segEnd, cachedSegAndroidPath, true)
                                        val composeSeg = cachedSegAndroidPath.asComposePath()
                                        val alpha = (f2 * f2).coerceIn(0f, 1f)
                                        drawPath(
                                            path = composeSeg,
                                            color = fuelTheme.primary.copy(alpha = 0.26f * alpha),
                                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                        drawPath(
                                            path = composeSeg,
                                            color = fuelTheme.highlight.copy(alpha = 0.92f * alpha),
                                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }

                                // Marcadores fixos: Ponto A (origem, esquerda) e Ponto B (destino, direita) na paleta dinâmica
                                drawCircle(
                                    color = fuelTheme.highlight.copy(alpha = 0.28f),
                                    radius = 10.dp.toPx(),
                                    center = Offset(startX, baselineY)
                                )
                                drawCircle(
                                    color = fuelTheme.highlight,
                                    radius = 5.dp.toPx(),
                                    center = Offset(startX, baselineY)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 2.dp.toPx(),
                                    center = Offset(startX, baselineY)
                                )
                                drawCircle(
                                    color = fuelTheme.primary.copy(alpha = 0.30f),
                                    radius = 10.dp.toPx(),
                                    center = Offset(endX, baselineY)
                                )
                                drawCircle(
                                    color = fuelTheme.primary,
                                    radius = 5.dp.toPx(),
                                    center = Offset(endX, baselineY)
                                )
                                drawCircle(
                                    color = fuelTheme.secondary,
                                    radius = 5.dp.toPx(),
                                    center = Offset(endX, baselineY),
                                    style = Stroke(width = 1.4.dp.toPx())
                                )

                                // Posição e tangente instantânea do automóvel estilizado
                                cachedPathMeasure.getPosTan(currentDist.coerceIn(0f, totalLength - 0.5f), cachedPos, cachedTan)
                                val dirX = if (isForward) cachedTan[0] else -cachedTan[0]
                                val dirY = if (isForward) cachedTan[1] else -cachedTan[1]
                                val angleDeg = Math.toDegrees(atan2(dirY.toDouble(), dirX.toDouble())).toFloat()

                                drawStylizedSportsCar(
                                    center = Offset(cachedPos[0], cachedPos[1]),
                                    angleDegrees = angleDeg,
                                    primaryColor = fuelTheme.primary,
                                    secondaryColor = fuelTheme.secondary,
                                    highlightColor = fuelTheme.highlight,
                                    beamPath = cachedCarBeamPath,
                                    bodyPath = cachedCarBodyPath,
                                    cabinPath = cachedCarCabinPath
                                )
                            }
                        }
                    }
                }

                // Métricas reais do GPS em painel metálico; valores ausentes permanecem indisponíveis.
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TelemetryMetricBox(
                            label = "DISTÂNCIA PERCORRIDA",
                            value = distanceDisplay,
                            animatedTargetValue = distanceKm,
                            animatedFormatter = { "${Formatters.formatNumber(it, 1)} km" },
                            testTag = "metric_telemetry_distance",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMetricBox(
                            label = "VELOCIDADE ATUAL",
                            value = currentSpeedDisplay,
                            animatedTargetValue = matchingGps?.computeEffectiveSpeedKmh(nowMillis),
                            animatedFormatter = { "${Formatters.formatNumber(it, 0)} km/h" },
                            testTag = "metric_telemetry_current_speed",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TelemetryMetricBox(label = "VELOCIDADE MÉDIA", value = avgSpeedDisplay, animatedTargetValue = averageSpeed, animatedFormatter = { "${Formatters.formatNumber(it, 0)} km/h" }, testTag = "metric_telemetry_speed", modifier = Modifier.weight(1f))
                        TelemetryMetricBox(label = "VELOCIDADE MÁXIMA", value = maxSpeedDisplay, animatedTargetValue = matchingGps?.maxSpeedKmh?.takeIf { it.isFinite() && it > 0.0 }, animatedFormatter = { "${Formatters.formatNumber(it, 0)} km/h" }, testTag = "metric_telemetry_max_speed", modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TelemetryMetricBox(label = "TEMPO EM MOVIMENTO", value = movingTimeDisplay, animatedTargetValue = movingDurationMs?.div(60_000.0), animatedFormatter = { formatDuration((it * 60_000.0).toLong()) }, testTag = "metric_telemetry_moving_time", modifier = Modifier.weight(1f))
                        TelemetryMetricBox(label = "TEMPO PARADO", value = stoppedTimeDisplay, animatedTargetValue = stoppedDurationMs?.div(60_000.0), animatedFormatter = { formatDuration((it * 60_000.0).toLong()) }, testTag = "metric_telemetry_stopped_time", modifier = Modifier.weight(1f))
                    }
                }

                AutovexIndustrialButton(
                    text = "FINALIZAR DESLOCAMENTO",
                    icon = Icons.Filled.CheckCircle,
                    onClick = onFinishClick,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_finish_active_trip_telemetry"
                )
            }
        }
    }
}

/**
 * Painel de status alternativo exibido na Tela Principal apenas quando o estado operacional
 * mútuo exclusivo é EDITING, PENDING_FINALIZATION ou DAY_CLOSED (nunca junto com a animação ativa).
 */
@Composable
fun TripOperationalStatusBanner(
    snapshot: TripOperationalSnapshot,
    onResumeFinalizeClick: (TripEntryEntity) -> Unit,
    onOpenTripsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    when (snapshot.status) {
        TripOperationalStatus.EDITING -> {
            val trip = snapshot.subjectTrip
            OperationalStateCardFrame(
                title = "EDITANDO DESLOCAMENTO",
                subtitle = trip?.let { "${it.origin} ➔ ${it.destination}" } ?: "Alterando registro de viagem",
                accent = fuelTheme.primary,
                icon = Icons.Filled.Edit,
                actionLabel = "ABRIR VIAGENS",
                onAction = onOpenTripsClick,
                testTag = "card_state_editing_trip",
                modifier = modifier
            )
        }
        TripOperationalStatus.PENDING_FINALIZATION -> {
            val trip = snapshot.subjectTrip ?: return
            OperationalStateCardFrame(
                title = "FINALIZAÇÃO PENDENTE",
                subtitle = "Trecho ${trip.origin} ➔ ${trip.destination} aguarda confirmação de odômetro final.",
                accent = Color(0xFFFFB300),
                icon = Icons.Filled.Warning,
                actionLabel = "FINALIZAR AGORA",
                onAction = { onResumeFinalizeClick(trip) },
                testTag = "card_state_pending_finalization",
                modifier = modifier
            )
        }
        TripOperationalStatus.DAY_CLOSED -> {
            OperationalStateCardFrame(
                title = "DIA ENCERRADO",
                subtitle = "Todos os deslocamentos de hoje foram encerrados.",
                accent = Color(0xFF4CAF50),
                icon = Icons.Filled.Lock,
                actionLabel = "VER VIAGENS",
                onAction = onOpenTripsClick,
                testTag = "card_state_day_closed",
                modifier = modifier
            )
        }
        TripOperationalStatus.IN_PROGRESS,
        TripOperationalStatus.IDLE -> Unit
    }
}

@Composable
private fun OperationalStateCardFrame(
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .opticalLiquidGlassSurface(cornerRadius = 16.dp, accentColor = accent)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary,
                            fontSize = 11.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            AutovexIndustrialButton(
                text = actionLabel,
                onClick = onAction,
                type = IndustrialButtonType.STEEL_SECONDARY,
                height = 44.dp,
                testTag = "${testTag}_action"
            )
        }
    }
}

private fun DrawScope.drawCarbonFiberTexture(accentColor: Color) {
    val cell = 6.dp.toPx().coerceAtLeast(5f)
    val litTop = Color(0xFF202732)
    val litBase = Color(0xFF12171F)
    val shadedTop = Color(0xFF12171F)
    val shadedBase = Color(0xFF080B0F)
    var row = 0
    var y = 0f
    while (y < size.height) {
        var col = 0
        var x = 0f
        while (x < size.width) {
            val phase = (col - row + 4) % 4
            val isRaised = phase < 2
            val cw = (cell - 1f).coerceAtLeast(2f)
            val ch = (cell - 1f).coerceAtLeast(2f)
            if (isRaised) {
                drawRect(color = litBase, topLeft = Offset(x, y), size = Size(cw, ch))
                drawRect(color = litTop, topLeft = Offset(x + 0.5f, y + 0.5f), size = Size(cw - 1f, ch * 0.48f))
            } else {
                drawRect(color = shadedBase, topLeft = Offset(x, y), size = Size(cw, ch))
                drawRect(color = shadedTop, topLeft = Offset(x + 0.5f, y + 0.5f), size = Size(cw * 0.45f, ch - 1f))
            }
            x += cell
            col++
        }
        y += cell
        row++
    }
}

private fun DrawScope.drawStylizedMapGrid(accentColor: Color) {
    val gridStep = 18.dp.toPx()
    val lineColor = blendDarkCrystalTint(accentColor, mix = 0.22f, alpha = 0.55f)
    var x = gridStep
    while (x < size.width) {
        drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += gridStep
    }
    var y = gridStep
    while (y < size.height) {
        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += gridStep
    }
}

/**
 * Desenha um automóvel esportivo estilizado visto de cima no Canvas, apontando para +X antes da rotação.
 */
private fun DrawScope.drawStylizedSportsCar(
    center: Offset,
    angleDegrees: Float,
    primaryColor: Color,
    secondaryColor: Color,
    highlightColor: Color,
    beamPath: Path,
    bodyPath: Path,
    cabinPath: Path
) {
    val carLen = 24.dp.toPx()
    val carWid = 11.dp.toPx()
    val halfL = carLen / 2f
    val halfW = carWid / 2f

    translate(left = center.x, top = center.y) {
        rotate(degrees = angleDegrees, pivot = Offset.Zero) {
            // Halo de telemetria sob o automóvel
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.42f),
                        Color.Transparent
                    ),
                    radius = carLen * 0.9f
                ),
                radius = carLen * 0.9f,
                center = Offset.Zero
            )

            // Feixes frontais de farol (apontando na direção do deslocamento)
            beamPath.reset()
            beamPath.moveTo(halfL - 2f, -halfW * 0.55f)
            beamPath.lineTo(halfL + 14.dp.toPx(), -halfW * 1.1f)
            beamPath.lineTo(halfL + 14.dp.toPx(), halfW * 1.1f)
            beamPath.lineTo(halfL - 2f, halfW * 0.55f)
            beamPath.close()
            drawPath(
                path = beamPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        highlightColor.copy(alpha = 0.48f),
                        Color.Transparent
                    ),
                    startX = halfL - 2f,
                    endX = halfL + 14.dp.toPx()
                )
            )

            // Carroceria esportiva estilizada
            bodyPath.reset()
            bodyPath.moveTo(halfL, 0f)
            bodyPath.cubicTo(halfL, -halfW * 0.85f, halfL * 0.35f, -halfW, -halfL * 0.15f, -halfW)
            bodyPath.lineTo(-halfL * 0.88f, -halfW * 0.9f)
            bodyPath.lineTo(-halfL, -halfW * 0.6f)
            bodyPath.lineTo(-halfL, halfW * 0.6f)
            bodyPath.lineTo(-halfL * 0.88f, halfW * 0.9f)
            bodyPath.lineTo(-halfL * 0.15f, halfW)
            bodyPath.cubicTo(halfL * 0.35f, halfW, halfL, halfW * 0.85f, halfL, 0f)
            bodyPath.close()
            drawPath(bodyPath, color = blendDarkCrystalTint(primaryColor, mix = 0.22f, alpha = 0.96f))
            drawPath(bodyPath, color = primaryColor, style = Stroke(width = 1.3.dp.toPx()))

            // Faixa esportiva AUTOVEX na paleta ativa do combustível
            drawLine(
                color = highlightColor,
                start = Offset(-halfL * 0.72f, 0f),
                end = Offset(halfL * 0.78f, 0f),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Cabine / para-brisa escurecido
            cabinPath.reset()
            cabinPath.moveTo(halfL * 0.35f, 0f)
            cabinPath.cubicTo(halfL * 0.25f, -halfW * 0.62f, -halfL * 0.42f, -halfW * 0.62f, -halfL * 0.48f, 0f)
            cabinPath.cubicTo(-halfL * 0.42f, halfW * 0.62f, halfL * 0.25f, halfW * 0.62f, halfL * 0.35f, 0f)
            cabinPath.close()
            drawPath(cabinPath, color = blendDarkCrystalTint(secondaryColor, mix = 0.10f, alpha = 0.98f))
            drawPath(cabinPath, color = highlightColor.copy(alpha = 0.78f), style = Stroke(width = 0.8.dp.toPx()))

            // Faróis dianteiros e lanternas traseiras (vermelho semântico de freio/lanterna)
            drawCircle(highlightColor, radius = 1.6.dp.toPx(), center = Offset(halfL * 0.84f, -halfW * 0.48f))
            drawCircle(highlightColor, radius = 1.6.dp.toPx(), center = Offset(halfL * 0.84f, halfW * 0.48f))
            drawCircle(Color(0xFFFF3D00), radius = 1.4.dp.toPx(), center = Offset(-halfL * 0.88f, -halfW * 0.52f))
            drawCircle(Color(0xFFFF3D00), radius = 1.4.dp.toPx(), center = Offset(-halfL * 0.88f, halfW * 0.52f))
        }
    }
}

@Composable
private fun TelemetryMetricBox(
    label: String,
    value: String,
    animatedTargetValue: Double? = null,
    animatedFormatter: ((Double) -> String)? = null,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val displayedValue = if (animatedTargetValue != null && animatedFormatter != null) {
        val animated = rememberAutovexAnimatedDouble(
            targetValue = animatedTargetValue,
            startFromZeroOnFirstMount = true
        )
        animatedFormatter(animated)
    } else value
    val valueFontSize = when {
        displayedValue.length >= 11 -> 10.sp
        displayedValue.length >= 9 -> 10.5.sp
        else -> 11.5.sp
    }
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 0.dp,
        accentColor = fuelTheme.primary,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = displayedValue,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = valueFontSize,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
