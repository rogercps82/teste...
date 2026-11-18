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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.IndustrialButtonType
import com.example.ui.theme.LocalMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Cartão animado de telemetria em tempo real para deslocamento ativo (Tela Principal pré-Cockpit).
 * Exibe trajetória determinística de 2 subidas e 2 descidas entre A e B com automóvel esportivo
 * animado rotacionando conforme a tangente da curva, rastro luminoso ciano/azul e 4 métricas reais.
 */
@Composable
fun ActiveTripTelemetryCard(
    activeTrip: TripEntryEntity,
    currentOdometer: Double,
    onFinishClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAnimationEnabled: Boolean = true
) {
    val motionEnabled = LocalMotionEnabled.current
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

    LaunchedEffect(shouldAnimate, activeTrip.id) {
        nowMillis = System.currentTimeMillis()
        while (shouldAnimate && isActive) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val hasDistanceDelta = currentOdometer.isFinite() && currentOdometer > activeTrip.startOdometer
    val distanceKm = if (hasDistanceDelta) currentOdometer - activeTrip.startOdometer else null
    val elapsedMs = max(0L, nowMillis - activeTrip.startTimestamp)
    val elapsedMinutes = elapsedMs / 60_000L
    val timeDisplay = when {
        elapsedMinutes >= 60L -> "${elapsedMinutes / 60L}h ${elapsedMinutes % 60L}m"
        elapsedMinutes >= 1L -> "${elapsedMinutes} min"
        else -> "< 1 min"
    }
    val avgSpeedDisplay = if (distanceKm != null && distanceKm > 0.0 && elapsedMinutes >= 1L) {
        val speed = distanceKm / (elapsedMinutes / 60.0)
        "${Formatters.formatNumber(speed, 0)} km/h"
    } else {
        "—"
    }
    val distanceDisplay = distanceKm?.let { "${Formatters.formatNumber(it, 1)} km" } ?: "—"
    // Não há sensor/GPS de altitude real no app -> sempre "—" sem valores inventados
    val elevationDisplay = "—"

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
        color = Color(0xFF0B0E14),
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFF00E5FF).copy(alpha = 0.85f),
                    Color(0xFF0088FF).copy(alpha = 0.55f),
                    Color(0xFFFF7A00).copy(alpha = 0.70f)
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_active_trip_telemetry")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Textura discreta de fibra de carbono + vinheta escura
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCarbonFiberTexture()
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
                                .background(Color(0xFF00E5FF))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DESLOCAMENTO EM ANDAMENTO",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                                color = Color(0xFF00E5FF)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF4CAF50).copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color(0xFF4CAF50).copy(alpha = 0.85f)),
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
                                    .background(Color(0xFF4CAF50))
                            )
                            Text(
                                text = "AO VIVO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 9.sp,
                                    color = Color(0xFF4CAF50)
                                )
                            )
                        }
                    }
                }

                // Painel de Mapa Estilizado Escuro com Origem -> Destino e Trajetória A <-> B
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF070A0F),
                    border = BorderStroke(1.dp, Color(0xFF1A293D)),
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
                                    tint = Color(0xFF4CAF50),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "A: ${activeTrip.origin}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFFAEC0D4),
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = " ➔ ",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFFFF7A00),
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
                                    tint = Color(0xFFFF7A00),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "B: ${activeTrip.destination}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFFF4F7FB),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Canvas da trajetória determinística (2 subidas + 2 descidas) + Automóvel estilizado
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .testTag("canvas_telemetry_route")
                        ) {
                            drawStylizedMapGrid()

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

                            // Via base + trilho interno ciano sutil
                            drawPath(
                                path = cachedTrackPath,
                                color = Color(0xFF1A283A),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = cachedTrackPath,
                                color = Color(0xFF0091EA).copy(alpha = 0.25f),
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
                                            color = Color(0xFF00E5FF).copy(alpha = 0.22f * alpha),
                                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                        drawPath(
                                            path = composeSeg,
                                            color = Color(0xFF00E5FF).copy(alpha = 0.85f * alpha),
                                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                }

                                // Marcadores fixos: Ponto A (verde, esquerda) e Ponto B (laranja, direita)
                                drawCircle(
                                    color = Color(0xFF4CAF50).copy(alpha = 0.24f),
                                    radius = 10.dp.toPx(),
                                    center = Offset(startX, baselineY)
                                )
                                drawCircle(
                                    color = Color(0xFF4CAF50),
                                    radius = 5.dp.toPx(),
                                    center = Offset(startX, baselineY)
                                )
                                drawCircle(
                                    color = Color(0xFFFF7A00).copy(alpha = 0.24f),
                                    radius = 10.dp.toPx(),
                                    center = Offset(endX, baselineY)
                                )
                                drawCircle(
                                    color = Color(0xFFFF7A00),
                                    radius = 5.dp.toPx(),
                                    center = Offset(endX, baselineY)
                                )

                                // Posição e tangente instantânea do automóvel estilizado
                                cachedPathMeasure.getPosTan(currentDist.coerceIn(0f, totalLength - 0.5f), cachedPos, cachedTan)
                                val dirX = if (isForward) cachedTan[0] else -cachedTan[0]
                                val dirY = if (isForward) cachedTan[1] else -cachedTan[1]
                                val angleDeg = Math.toDegrees(atan2(dirY.toDouble(), dirX.toDouble())).toFloat()

                                drawStylizedSportsCar(
                                    center = Offset(cachedPos[0], cachedPos[1]),
                                    angleDegrees = angleDeg,
                                    beamPath = cachedCarBeamPath,
                                    bodyPath = cachedCarBodyPath,
                                    cabinPath = cachedCarCabinPath
                                )
                            }
                        }
                    }
                }

                // 4 Métricas Reais (sem valores fabricados; "—" quando não disponível)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TelemetryMetricBox(
                        label = "DISTÂNCIA PERCORRIDA",
                        value = distanceDisplay,
                        testTag = "metric_telemetry_distance",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricBox(
                        label = "TEMPO",
                        value = timeDisplay,
                        testTag = "metric_telemetry_time",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricBox(
                        label = "VELOCIDADE MÉDIA",
                        value = avgSpeedDisplay,
                        testTag = "metric_telemetry_speed",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricBox(
                        label = "DESNÍVEL ACUMULADO",
                        value = elevationDisplay,
                        testTag = "metric_telemetry_elevation",
                        modifier = Modifier.weight(1f)
                    )
                }

                AutovexIndustrialButton(
                    text = "FINALIZAR DESLOCAMENTO",
                    icon = Icons.Filled.CheckCircle,
                    onClick = onFinishClick,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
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
    when (snapshot.status) {
        TripOperationalStatus.EDITING -> {
            val trip = snapshot.subjectTrip
            OperationalStateCardFrame(
                title = "EDITANDO DESLOCAMENTO",
                subtitle = trip?.let { "${it.origin} ➔ ${it.destination}" } ?: "Alterando registro de viagem",
                accent = Color(0xFF00E5FF),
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
    Surface(
        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
        color = Color(0xFF10151E),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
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
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            color = accent
                        )
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFFAEBECE),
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
                height = 38.dp,
                testTag = "${testTag}_action"
            )
        }
    }
}

private fun DrawScope.drawCarbonFiberTexture() {
    val step = 10.dp.toPx()
    var x = 0f
    while (x < size.width) {
        var y = 0f
        while (y < size.height) {
            drawRect(
                color = Color(0xFF151C26).copy(alpha = 0.35f),
                topLeft = Offset(x, y),
                size = Size(step * 0.45f, step * 0.45f)
            )
            drawRect(
                color = Color(0xFF101620).copy(alpha = 0.35f),
                topLeft = Offset(x + step * 0.5f, y + step * 0.5f),
                size = Size(step * 0.45f, step * 0.45f)
            )
            y += step
        }
        x += step
    }
}

private fun DrawScope.drawStylizedMapGrid() {
    val gridStep = 18.dp.toPx()
    val lineColor = Color(0xFF121C2A)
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
                        Color(0xFF00E5FF).copy(alpha = 0.38f),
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
                        Color(0xFF00E5FF).copy(alpha = 0.45f),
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
            drawPath(bodyPath, color = Color(0xFF1D2736))
            drawPath(bodyPath, color = Color(0xFF00E5FF), style = Stroke(width = 1.3.dp.toPx()))

            // Faixa esportiva AUTOVEX laranja
            drawLine(
                color = Color(0xFFFF7A00),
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
            drawPath(cabinPath, color = Color(0xFF09111B))
            drawPath(cabinPath, color = Color(0xFF7CE8FF).copy(alpha = 0.7f), style = Stroke(width = 0.8.dp.toPx()))

            // Faróis dianteiros e lanternas traseiras
            drawCircle(Color(0xFFE0F7FA), radius = 1.6.dp.toPx(), center = Offset(halfL * 0.84f, -halfW * 0.48f))
            drawCircle(Color(0xFFE0F7FA), radius = 1.6.dp.toPx(), center = Offset(halfL * 0.84f, halfW * 0.48f))
            drawCircle(Color(0xFFFF3D00), radius = 1.4.dp.toPx(), center = Offset(-halfL * 0.88f, -halfW * 0.52f))
            drawCircle(Color(0xFFFF3D00), radius = 1.4.dp.toPx(), center = Offset(-halfL * 0.88f, halfW * 0.52f))
        }
    }
}

@Composable
private fun TelemetryMetricBox(
    label: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val valueFontSize = when {
        value.length >= 11 -> 10.sp
        value.length >= 9 -> 10.5.sp
        else -> 11.5.sp
    }
    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 0.dp,
        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 7.dp),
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
                    fontSize = 7.5.sp,
                    color = Color(0xFF8FA2B8),
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = valueFontSize,
                    color = Color(0xFFF3F6FA)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
