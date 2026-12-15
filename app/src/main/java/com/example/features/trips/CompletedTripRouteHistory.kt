package com.example.features.trips

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.datastore.CompletedTripGpsRoute
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexInsetField
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun CompletedTripRouteHistory(
    routes: List<CompletedTripGpsRoute>,
    modifier: Modifier = Modifier
) {
    if (routes.isEmpty()) return

    var selectedTripId by remember(routes) { mutableLongStateOf(routes.first().tripId) }
    val selectedRoute = routes.firstOrNull { it.tripId == selectedTripId } ?: routes.first()
    var replayProgress by remember(selectedTripId) { mutableFloatStateOf(0f) }
    var isPlaying by remember(selectedTripId) { mutableStateOf(false) }
    val motionEnabled = LocalMotionEnabled.current
    val gpsGapCount = selectedRoute.routePoints.zipWithNext().count { (a, b) ->
        b.hasGapBefore
    }
    var showTechnicalRouteMap by remember(selectedTripId) { mutableStateOf(false) }

    LaunchedEffect(selectedTripId, isPlaying, motionEnabled) {
        if (!isPlaying || !motionEnabled) return@LaunchedEffect
        var currentProgress = replayProgress
        while (currentProgress < 1f) {
            delay(70L)
            currentProgress = (currentProgress + 0.0125f).coerceAtMost(1f)
            replayProgress = currentProgress
        }
        isPlaying = false
    }

    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        testTag = "panel_completed_trip_route_history"
    ) {
        Column(
            modifier = modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                text = "HISTÓRICO DE ROTAS GPS",
                color = TextPrimary,
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Text(
                text = "${routes.size} rota(s) arquivada(s) • até 40 viagens",
                color = TextSecondary,
                fontFamily = InterFontFamily,
                fontSize = 11.sp
            )
            routes.take(8).forEach { route ->
                val selected = route.tripId == selectedRoute.tripId
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth().clickable {
                        selectedTripId = route.tripId
                        replayProgress = 0f
                        isPlaying = false
                    },
                    cutCornerSize = 4.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = selected
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VIAGEM #${route.tripId}",
                            color = if (selected) Color(0xFFFF781F) else TextPrimary,
                            fontFamily = OrbitronFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = SimpleDateFormat("dd/MM/yy HH:mm", Locale("pt", "BR"))
                                .format(Date(route.completedAtMs)),
                            color = TextSecondary,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth().clickable { showTechnicalRouteMap = !showTechnicalRouteMap },
                cutCornerSize = 4.dp,
                cornerRadius = 0.dp,
                hasAccentSeam = !showTechnicalRouteMap
            ) {
                Text(
                    text = if (showTechnicalRouteMap) "ABRIR MAPA DE RUAS" else "VER TRAÇADO TÉCNICO GPS",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    color = Color(0xFFFF781F),
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            if (showTechnicalRouteMap) {
                RouteReplayCanvas(
                    route = selectedRoute,
                    progress = replayProgress,
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                )
            } else {
                TripStreetRouteMap(
                    route = selectedRoute,
                    progress = replayProgress,
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "INÍCIO",
                    color = Color(0xFF55D68B),
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
                Text(
                    text = "${selectedRoute.routePoints.size} pontos GPS • $gpsGapCount lacuna(s)",
                    color = TextSecondary,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp
                )
                Text(
                    text = "FIM",
                    color = Color(0xFFFF781F),
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }

            Slider(
                value = replayProgress,
                onValueChange = {
                    replayProgress = it
                    isPlaying = false
                },
                valueRange = 0f..1f,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutovexInsetField(
                    modifier = Modifier.weight(1f).clickable {
                        if (replayProgress >= 1f) replayProgress = 0f
                        isPlaying = !isPlaying
                    },
                    cutCornerSize = 4.dp,
                    cornerRadius = 0.dp
                ) {
                    Text(
                        text = if (isPlaying) "PAUSAR REPLAY" else "REPRODUZIR ROTA",
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        color = Color(0xFFFF781F),
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                AutovexInsetField(
                    modifier = Modifier.weight(1f).clickable {
                        isPlaying = false
                        replayProgress = 0f
                    },
                    cutCornerSize = 4.dp,
                    cornerRadius = 0.dp
                ) {
                    Text(
                        text = "REINICIAR",
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        color = TextPrimary,
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
            Text(
                text = if (selectedRoute.routePoints.size < 10) {
                    "Esta viagem possui poucos pontos GPS gravados. Curvas e ruas não registradas não podem ser reconstruídas retroativamente."
                } else {
                    if (showTechnicalRouteMap) "Traçado técnico offline com posições GPS realmente gravadas. Lacunas reais de sinal são separadas; nenhum ponto é inventado." else "Mapa geográfico com ruas e referências do OpenStreetMap. O trajeto sobreposto usa apenas os pontos GPS gravados; lacunas de sinal não são ligadas artificialmente."
                },
                color = TextSecondary,
                fontFamily = InterFontFamily,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun RouteReplayCanvas(
    route: CompletedTripGpsRoute,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val points = route.routePoints
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .testTag("canvas_completed_trip_route")
    ) {
        drawRoundRect(color = Color(0xFF080D12))
        for (x in 1..5) {
            val px = size.width * x / 6f
            drawLine(Color(0xFF1C2A35), androidx.compose.ui.geometry.Offset(px, 0f),
                androidx.compose.ui.geometry.Offset(px, size.height), 1.dp.toPx())
        }
        for (y in 1..3) {
            val py = size.height * y / 4f
            drawLine(Color(0xFF1C2A35), androidx.compose.ui.geometry.Offset(0f, py),
                androidx.compose.ui.geometry.Offset(size.width, py), 1.dp.toPx())
        }
        if (points.size < 2) return@Canvas

        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLon = points.minOf { it.longitude }
        val maxLon = points.maxOf { it.longitude }
        val latSpan = max(maxLat - minLat, 0.00001)
        val lonSpan = max(maxLon - minLon, 0.00001)
        val scale = min((size.width * 0.82f / lonSpan.toFloat()), (size.height * 0.78f / latSpan.toFloat()))
        val routeWidth = lonSpan.toFloat() * scale
        val routeHeight = latSpan.toFloat() * scale
        val left = (size.width - routeWidth) / 2f
        val top = (size.height - routeHeight) / 2f
        val projected = points.map { point ->
            androidx.compose.ui.geometry.Offset(
                left + ((point.longitude - minLon) / lonSpan).toFloat() * routeWidth,
                top + (1f - ((point.latitude - minLat) / latSpan).toFloat()) * routeHeight
            )
        }

        val gapBreaks = points.indices.drop(1).filter { index ->
            points[index].hasGapBefore
        }.toSet()
        val segmentStarts = listOf(0) + gapBreaks.map { it }
        val segmentEnds = gapBreaks.map { it - 1 } + points.lastIndex
        segmentStarts.zip(segmentEnds).forEach { (start, end) ->
            if (end <= start) return@forEach
            val segmentPath = Path().apply {
                moveTo(projected[start].x, projected[start].y)
                for (index in start + 1..end) lineTo(projected[index].x, projected[index].y)
            }
            drawPath(
                segmentPath,
                Color(0xFF40505C),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        val visibleCount = (1 + (progress * (projected.size - 1)).toInt()).coerceIn(1, projected.size)
        segmentStarts.zip(segmentEnds).forEach { (start, end) ->
            val visibleEnd = min(end, visibleCount - 1)
            if (visibleEnd <= start) return@forEach
            val replayPath = Path().apply {
                moveTo(projected[start].x, projected[start].y)
                for (index in start + 1..visibleEnd) lineTo(projected[index].x, projected[index].y)
            }
            drawPath(
                replayPath,
                Color(0xFFFF781F),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        drawCircle(Color(0xFF55D68B), radius = 5.dp.toPx(), center = projected.first())
        drawCircle(Color(0xFFFF781F), radius = 5.dp.toPx(), center = projected.last())
        drawCircle(Color.White, radius = 4.dp.toPx(), center = projected[visibleCount - 1])
        gapBreaks.forEach { index ->
            drawCircle(Color(0xFFFFC078), radius = 3.dp.toPx(), center = projected[index])
        }
    }
}
