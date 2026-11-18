package com.example.ui.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.rememberChartRevealProgress
import com.example.ui.components.Autovex3DMath
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

data class CinematicPoint(
    val label: String,
    val value: Double,
    val subtitle: String = ""
)

data class CinematicGroupedColumn(
    val label: String,
    val primaryValue: Double,
    val secondaryValue: Double
)

data class CinematicStackedColumn(
    val label: String,
    val segments: List<Pair<Double, Color>>,
    val lineOverlayValue: Double? = null
)

data class CinematicDonutSegment(
    val key: String,
    val label: String,
    val value: Double,
    val color: Color
)

/**
 * Palco em perspectiva 3D sob gráficos de barras/linhas para dar profundidade espacial imediata.
 */
internal fun DrawScope.draw3DFloorStage(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    floorDepth: Float,
    dashEffect: PathEffect? = null
) {
    val stagePath = Path().apply {
        moveTo(left + floorDepth * 0.8f, bottom - floorDepth)
        lineTo(right, bottom - floorDepth)
        lineTo(right - floorDepth * 0.4f, bottom)
        lineTo(left, bottom)
        close()
    }
    drawPath(
        path = stagePath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0A0F16), Color(0xFF141C28), Color(0xFF0B1017)),
            startY = bottom - floorDepth,
            endY = bottom
        )
    )
    drawLine(
        color = Color(0x4560748E),
        start = Offset(left + floorDepth * 0.8f, bottom - floorDepth),
        end = Offset(right, bottom - floorDepth),
        strokeWidth = 1.2f
    )
    drawLine(
        color = AutovexColors.BorderBrushed,
        start = Offset(left, top),
        end = Offset(left, bottom),
        strokeWidth = 1.6f
    )
    drawLine(
        color = AutovexColors.BorderBrushed,
        start = Offset(left, bottom),
        end = Offset(right, bottom),
        strokeWidth = 1.8f
    )
    if (dashEffect != null) {
        val midY = top + (bottom - floorDepth - top) * 0.5f
        drawLine(
            color = AutovexColors.BorderSubtle,
            start = Offset(left, midY),
            end = Offset(right, midY),
            strokeWidth = 1f,
            pathEffect = dashEffect
        )
    }
}

/**
 * Desenha uma barra prismática 3D real com sombra projetada, parede lateral direita extrudada,
 * tampo superior em perspectiva (paralelogramo), corpo metálico luminoso e reflexos de aresta.
 */
internal fun DrawScope.draw3DExtrudedBar(
    left: Float,
    top: Float,
    width: Float,
    bottom: Float,
    color: Color,
    depthX: Float,
    depthY: Float,
    isHighlighted: Boolean = false,
    drawTopCap: Boolean = true
) {
    val barH = (bottom - top).coerceAtLeast(1.5f)
    val brightTop = Autovex3DMath.lighten(color, 0.38f)
    val midTone = color
    val darkLower = Autovex3DMath.darken(color, 0.58f)
    val sideTop = Autovex3DMath.darken(color, 0.28f)
    val sideBottom = Autovex3DMath.darken(color, 0.72f)

    // 1. Sombra projetada no palco/fundo acompanhando a geometria
    val shadowPath = Path().apply {
        moveTo(left + 3f, bottom)
        lineTo(left + width + depthX + 4f, bottom)
        lineTo(left + width + depthX + 7f, bottom + 4f)
        lineTo(left + 5f, bottom + 4f)
        close()
    }
    drawPath(path = shadowPath, color = Color.Black.copy(alpha = 0.52f))

    drawRect(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(left + 3f, top + 2f),
        size = Size(width + depthX, barH)
    )

    if (isHighlighted) {
        drawRoundRect(
            color = color.copy(alpha = 0.26f),
            topLeft = Offset(left - 3f, top - depthY - 3f),
            size = Size(width + depthX + 6f, barH + depthY + 5f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }

    // 2. Face lateral direita extrudada em perspectiva
    val sidePath = Path().apply {
        moveTo(left + width, top)
        lineTo(left + width + depthX, top - depthY)
        lineTo(left + width + depthX, bottom - depthY)
        lineTo(left + width, bottom)
        close()
    }
    drawPath(
        path = sidePath,
        brush = Brush.verticalGradient(
            colors = listOf(sideTop, sideBottom),
            startY = top - depthY,
            endY = bottom
        )
    )

    // 3. Superfície superior 3D em paralelogramo (tampo iluminado)
    if (drawTopCap) {
        val topCapPath = Path().apply {
            moveTo(left, top)
            lineTo(left + depthX, top - depthY)
            lineTo(left + width + depthX, top - depthY)
            lineTo(left + width, top)
            close()
        }
        drawPath(
            path = topCapPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f).compositeOverSafe(brightTop),
                    brightTop,
                    midTone
                ),
                start = Offset(left, top),
                end = Offset(left + width + depthX, top - depthY)
            )
        )
        drawLine(
            color = Color.White.copy(alpha = 0.72f),
            start = Offset(left + depthX, top - depthY),
            end = Offset(left + width + depthX, top - depthY),
            strokeWidth = 1.2f
        )
    }

    // 4. Face frontal principal com gradiente metálico
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(brightTop, midTone, darkLower),
            startY = top,
            endY = bottom
        ),
        topLeft = Offset(left, top),
        size = Size(width, barH)
    )

    // Reflexo especular vertical na aresta esquerda e superior da face frontal
    drawLine(
        color = Color.White.copy(alpha = 0.42f),
        start = Offset(left + 0.8f, top),
        end = Offset(left + 0.8f, bottom),
        strokeWidth = 1.4f
    )
    drawLine(
        color = Color.White.copy(alpha = 0.85f),
        start = Offset(left, top + 0.8f),
        end = Offset(left + width, top + 0.8f),
        strokeWidth = 1.8f
    )
    // Contorno técnico entre face frontal e lateral
    drawLine(
        color = Color(0xAA060A10),
        start = Offset(left + width, top),
        end = Offset(left + width, bottom),
        strokeWidth = 1.1f
    )
}

/**
 * Desenha uma coluna 3D empilhada, preservando extrusão lateral em cada segmento e tampo 3D no topo final.
 */
internal fun DrawScope.draw3DStackedColumn(
    left: Float,
    barW: Float,
    baseBottom: Float,
    minTop: Float,
    usableH: Float,
    segments: List<Pair<Double, Color>>,
    maxBar: Double,
    barScale: Float,
    depthX: Float,
    depthY: Float
) {
    val activeSegments = segments.filter { it.first > 0.0 }
    if (activeSegments.isEmpty()) return
    var currentBottom = baseBottom
    activeSegments.forEachIndexed { segIdx, (amount, color) ->
        val segH = (usableH * (amount / maxBar).toFloat() * barScale).coerceAtLeast(2.5f)
        val top = (currentBottom - segH).coerceAtLeast(minTop)
        draw3DExtrudedBar(
            left = left,
            top = top,
            width = barW,
            bottom = currentBottom,
            color = color,
            depthX = depthX,
            depthY = depthY,
            drawTopCap = (segIdx == activeSegments.lastIndex)
        )
        currentBottom = top
    }
}

/**
 * Renderiza um trilho de linha 3D elevado com sombra projetada, espessura cilíndrica e filamento especular.
 */
internal fun DrawScope.draw3DElevatedLineRail(
    revealPath: Path,
    accentColor: Color,
    strokeScale: Float = 1f
) {
    // Sombra projetada abaixo do trilho
    drawPath(
        path = revealPath,
        color = Color.Black.copy(alpha = 0.50f),
        style = Stroke(width = 7.5f * strokeScale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Halo de energia externo
    drawPath(
        path = revealPath,
        color = accentColor.copy(alpha = 0.30f),
        style = Stroke(width = 9.0f * strokeScale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Borda inferior escura (espessura 3D do tubo)
    drawPath(
        path = revealPath,
        color = Autovex3DMath.darken(accentColor, 0.55f),
        style = Stroke(width = 5.4f * strokeScale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Corpo principal luminoso do trilho
    drawPath(
        path = revealPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Autovex3DMath.darken(accentColor, 0.1f),
                accentColor,
                Autovex3DMath.lighten(accentColor, 0.45f)
            )
        ),
        style = Stroke(width = 3.4f * strokeScale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Filamento especular superior
    drawPath(
        path = revealPath,
        color = Color.White.copy(alpha = 0.78f),
        style = Stroke(width = 1.2f * strokeScale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

/**
 * Desenha nó de dados esférico 3D sobre base/soquete metálico com sombra e brilho especular.
 */
internal fun DrawScope.draw3DSphericalNode(
    center: Offset,
    accentColor: Color,
    radius: Float,
    isHighlighted: Boolean = false
) {
    // Sombra projetada da esfera
    drawCircle(
        color = Color.Black.copy(alpha = 0.58f),
        radius = radius * 1.32f,
        center = Offset(center.x + 1.8f, center.y + 2.5f)
    )
    // Base/soquete metálico usinado
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF47576C), Color(0xFF141A22)),
            center = center,
            radius = radius * 1.45f
        ),
        radius = radius * 1.32f,
        center = center
    )
    if (isHighlighted) {
        drawCircle(
            color = accentColor.copy(alpha = 0.34f),
            radius = radius * 2.15f,
            center = center
        )
    }
    // Esfera luminosa 3D com gradiente radial descentrado
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White,
                Autovex3DMath.lighten(accentColor, 0.35f),
                accentColor,
                Autovex3DMath.darken(accentColor, 0.55f)
            ),
            center = Offset(center.x - radius * 0.32f, center.y - radius * 0.32f),
            radius = radius * 1.15f
        ),
        radius = radius,
        center = center
    )
}

/**
 * Gráfico de Linhas 3D Extreme Depth:
 * - Palco com perspectiva, cortina translúcida, trilho 3D elevado via PathMeasure,
 *   cabeça de varredura luminosa e nós esféricos em bases metálicas.
 */
@Composable
fun AutovexCinematicLineChart(
    points: List<CinematicPoint>,
    accentColor: Color,
    valueFormatter: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    showAxes: Boolean = true,
    interactiveTooltip: Boolean = true,
    canvasTestTag: String? = null
) {
    val sanitized = remember(points) {
        points.filter { it.value.isFinite() }
    }
    if (sanitized.size < 2) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = sanitized.map { "${it.label}:${it.value}" },
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    var selectedIdx by remember(sanitized) { mutableStateOf<Int?>(null) }

    val minVal = remember(sanitized) { sanitized.minOf { it.value } }
    val maxVal = remember(sanitized) { sanitized.maxOf { it.value } }
    val range = maxVal - minVal

    val cachedLinePath = remember { Path() }
    val cachedFillPath = remember { Path() }
    val cachedRevealPath = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (interactiveTooltip) {
            AnimatedVisibility(
                visible = selectedIdx != null && selectedIdx in sanitized.indices,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val pt = selectedIdx?.let { sanitized.getOrNull(it) }
                if (pt != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AutovexColors.SurfaceInset,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pt.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = AutovexColors.TextPrimary
                                    )
                                )
                                if (pt.subtitle.isNotBlank()) {
                                    Text(
                                        text = pt.subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            color = AutovexColors.TextSecondary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = valueFormatter(pt.value),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = accentColor
                                )
                            )
                        }
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .then(if (canvasTestTag != null) Modifier.testTag(canvasTestTag) else Modifier)
                .then(
                    if (interactiveTooltip) {
                        Modifier.pointerInput(sanitized) {
                            detectTapGestures { offset ->
                                val pad = 12f
                                val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                val frac = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                                val nearest = (frac * (sanitized.size - 1)).toInt().coerceIn(0, sanitized.lastIndex)
                                val distPlus = if (nearest < sanitized.lastIndex) {
                                    val x0 = pad + (nearest.toFloat() / (sanitized.size - 1)) * usableW
                                    val x1 = pad + ((nearest + 1).toFloat() / (sanitized.size - 1)) * usableW
                                    if (abs(offset.x - x1) < abs(offset.x - x0)) nearest + 1 else nearest
                                } else nearest
                                selectedIdx = if (selectedIdx == distPlus) null else distPlus
                            }
                        }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val pad = if (showAxes) 12f else 5f
            val stageDepth = if (showAxes) 8f else 0f
            val usableW = (w - pad * 2f).coerceAtLeast(1f)
            val floorY = h - pad
            val usableH = (floorY - stageDepth - pad).coerceAtLeast(1f)

            if (showAxes) {
                draw3DFloorStage(
                    left = pad,
                    top = pad,
                    right = w - pad,
                    bottom = floorY,
                    floorDepth = stageDepth,
                    dashEffect = dashEffect
                )
            } else {
                drawLine(
                    color = accentColor.copy(alpha = 0.28f),
                    start = Offset(0f, h - 1f),
                    end = Offset(w, h - 1f),
                    strokeWidth = 0.9f
                )
            }

            val coords = sanitized.mapIndexed { idx, pt ->
                val x = pad + (idx.toFloat() / (sanitized.size - 1).toFloat()) * usableW
                val norm = if (range > 1e-9) ((pt.value - minVal) / range).toFloat() else 0.5f
                val y = pad + (1f - norm) * usableH
                Offset(x, y)
            }

            cachedLinePath.reset()
            cachedLinePath.moveTo(coords.first().x, coords.first().y)
            coords.drop(1).forEach { cachedLinePath.lineTo(it.x, it.y) }

            cachedFillPath.reset()
            cachedFillPath.moveTo(coords.first().x, floorY - stageDepth * 0.3f)
            coords.forEach { cachedFillPath.lineTo(it.x, it.y) }
            cachedFillPath.lineTo(coords.last().x, floorY - stageDepth * 0.3f)
            cachedFillPath.close()

            val effectiveReveal = if (motionEnabled) reveal else 1f
            val clipRight = pad + usableW * effectiveReveal

            clipRect(left = 0f, top = 0f, right = clipRight.coerceAtMost(w), bottom = h) {
                drawPath(
                    path = cachedFillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.38f),
                            accentColor.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        startY = pad,
                        endY = floorY
                    )
                )
            }

            cachedMeasure.setPath(cachedLinePath, false)
            val totalLen = cachedMeasure.length
            if (totalLen > 0f) {
                cachedRevealPath.reset()
                cachedMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), cachedRevealPath, true)

                draw3DElevatedLineRail(
                    revealPath = cachedRevealPath,
                    accentColor = accentColor,
                    strokeScale = if (showAxes) 1f else 0.72f
                )

                if (effectiveReveal in 0.02f..0.985f) {
                    val headPos = cachedMeasure.getPosition((totalLen * effectiveReveal).coerceIn(0f, totalLen))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.75f), Color.Transparent),
                            center = headPos,
                            radius = 18f
                        ),
                        radius = 18f,
                        center = headPos
                    )
                    draw3DSphericalNode(center = headPos, accentColor = accentColor, radius = if (showAxes) 5.5f else 4f, isHighlighted = true)
                }
            }

            coords.forEachIndexed { idx, pt ->
                val nodeThreshold = idx.toFloat() / (coords.size - 1).coerceAtLeast(1)
                val nodeScale = if (!motionEnabled || effectiveReveal >= 0.99f) {
                    1f
                } else {
                    ((effectiveReveal - nodeThreshold) / 0.14f).coerceIn(0f, 1f)
                }
                if (nodeScale > 0.08f) {
                    val isSelected = selectedIdx == idx
                    val isLast = idx == coords.lastIndex && effectiveReveal >= 0.96f
                    val baseR = if (showAxes) {
                        if (isSelected) 5.4f else 4.2f
                    } else {
                        2.8f
                    }
                    draw3DSphericalNode(
                        center = pt,
                        accentColor = accentColor,
                        radius = baseR * nodeScale,
                        isHighlighted = isSelected || isLast
                    )
                }
            }
        }
    }
}

/**
 * Gráfico de Barras Verticais 3D Extreme Depth com palco em perspectiva, face lateral extrudada,
 * tampo superior tridimensional, sombras projetadas e crescimento volumétrico sincronizado.
 */
@Composable
fun AutovexCinematicVerticalBarChart(
    points: List<CinematicPoint>,
    accentColor: Color,
    valueFormatter: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    showAxes: Boolean = true,
    canvasTestTag: String? = null
) {
    if (points.isEmpty()) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = points.map { "${it.label}:${it.value}" },
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }
    val maxVal = remember(points) { points.maxOf { it.value }.coerceAtLeast(1.0) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showAxes) {
            AnimatedVisibility(
                visible = selectedIdx != null && selectedIdx in points.indices,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val pt = selectedIdx?.let { points.getOrNull(it) }
                if (pt != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AutovexColors.SurfaceInset,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = AutovexColors.TextPrimary
                                )
                            )
                            Text(
                                text = valueFormatter(pt.value),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = accentColor
                                )
                            )
                        }
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .then(if (canvasTestTag != null) Modifier.testTag(canvasTestTag) else Modifier)
                .then(
                    if (showAxes) {
                        Modifier.pointerInput(points) {
                            detectTapGestures { offset ->
                                val leftPad = 12f
                                val rightPad = 18f
                                val usableW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                val slotW = usableW / points.size.toFloat()
                                val tapped = ((offset.x - leftPad) / slotW).toInt().coerceIn(0, points.lastIndex)
                                selectedIdx = if (selectedIdx == tapped) null else tapped
                            }
                        }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val depthX = if (showAxes) 7.5f else 3.8f
            val depthY = if (showAxes) 6.5f else 3.2f
            val leftPad = if (showAxes) 12f else 3f
            val rightPad = if (showAxes) 10f + depthX else 3f + depthX
            val topPad = if (showAxes) 10f + depthY else 3f + depthY
            val bottomPad = if (showAxes) 12f else 3f
            val usableW = (w - leftPad - rightPad).coerceAtLeast(1f)
            val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

            if (showAxes) {
                draw3DFloorStage(
                    left = leftPad,
                    top = topPad - depthY * 0.5f,
                    right = w - rightPad + depthX,
                    bottom = h - bottomPad,
                    floorDepth = 8f
                )
            } else {
                drawLine(
                    color = accentColor.copy(alpha = 0.28f),
                    start = Offset(0f, h - 1f),
                    end = Offset(w, h - 1f),
                    strokeWidth = 1f
                )
            }

            val slotW = usableW / points.size.toFloat()
            val barW = (slotW * 0.52f).coerceIn(5f, 24.dp.toPx())
            val count = points.size.coerceAtLeast(1)

            points.forEachIndexed { idx, pt ->
                val targetRatio = (pt.value / maxVal).toFloat().coerceIn(0.05f, 1f)
                val barAnim = staggeredOvershootProgress(
                    globalReveal = if (motionEnabled) reveal else 1f,
                    index = idx,
                    totalCount = count
                )
                val animatedRatio = targetRatio * barAnim
                val barH = (usableH * animatedRatio).coerceAtLeast(3f)
                val left = leftPad + idx * slotW + (slotW - barW - depthX * 0.5f) / 2f
                val bottom = h - bottomPad
                val top = (bottom - barH).coerceAtLeast(topPad)

                draw3DExtrudedBar(
                    left = left,
                    top = top,
                    width = barW,
                    bottom = bottom,
                    color = accentColor,
                    depthX = depthX,
                    depthY = depthY,
                    isHighlighted = selectedIdx == idx
                )
            }
        }
    }
}

/**
 * Gráfico de Barras Comparativas Agrupadas 3D (ex.: Combustível vs Manutenção mensal).
 */
@Composable
fun AutovexCinematicGroupedBarChart(
    columns: List<CinematicGroupedColumn>,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    canvasTestTag: String? = null
) {
    if (columns.isEmpty()) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = columns.map { "${it.label}:${it.primaryValue}:${it.secondaryValue}" },
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val maxVal = remember(columns) {
        columns.maxOf { maxOf(it.primaryValue, it.secondaryValue) }.coerceAtLeast(1.0)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (canvasTestTag != null) Modifier.testTag(canvasTestTag) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        val depthX = 6f
        val depthY = 5f
        val leftPad = 12f
        val rightPad = 12f + depthX
        val topPad = 10f + depthY
        val bottomPad = 12f
        val usableW = (w - leftPad - rightPad).coerceAtLeast(1f)
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

        draw3DFloorStage(
            left = leftPad,
            top = topPad - depthY * 0.4f,
            right = w - rightPad + depthX,
            bottom = h - bottomPad,
            floorDepth = 7.5f
        )

        val groupW = usableW / columns.size.toFloat()
        val barW = (groupW * 0.25f).coerceIn(5.5f, 16.dp.toPx())
        val gap = 6f
        val count = columns.size.coerceAtLeast(1)
        val bottom = h - bottomPad

        columns.forEachIndexed { idx, col ->
            val anim = staggeredOvershootProgress(
                globalReveal = if (motionEnabled) reveal else 1f,
                index = idx,
                totalCount = count
            )
            val centerX = leftPad + idx * groupW + groupW / 2f

            if (col.primaryValue > 0.0) {
                val fH = (usableH * (col.primaryValue / maxVal).toFloat().coerceIn(0.05f, 1f) * anim)
                    .coerceAtLeast(3f)
                val top = (bottom - fH).coerceAtLeast(topPad)
                draw3DExtrudedBar(
                    left = centerX - barW - gap / 2f,
                    top = top,
                    width = barW,
                    bottom = bottom,
                    color = primaryColor,
                    depthX = depthX,
                    depthY = depthY
                )
            }
            if (col.secondaryValue > 0.0) {
                val mH = (usableH * (col.secondaryValue / maxVal).toFloat().coerceIn(0.05f, 1f) * anim)
                    .coerceAtLeast(3f)
                val top = (bottom - mH).coerceAtLeast(topPad)
                draw3DExtrudedBar(
                    left = centerX + gap / 2f,
                    top = top,
                    width = barW,
                    bottom = bottom,
                    color = secondaryColor,
                    depthX = depthX,
                    depthY = depthY
                )
            }
        }
    }
}

/**
 * Gráfico de Barras Empilhadas 3D + Linha 3D Acumulada sincronizada.
 */
@Composable
fun AutovexCinematicStackedAndLineChart(
    columns: List<CinematicStackedColumn>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 148.dp,
    canvasTestTag: String? = null
) {
    if (columns.isEmpty()) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = columns.map { "${it.label}:${it.segments.sumOf { s -> s.first }}:${it.lineOverlayValue}" },
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    val maxBar = remember(columns) {
        columns.maxOf { col -> col.segments.sumOf { it.first } }.coerceAtLeast(1.0)
    }
    val maxLine = remember(columns) {
        columns.maxOfOrNull { it.lineOverlayValue ?: 0.0 }?.coerceAtLeast(1.0) ?: 1.0
    }
    val cachedLinePath = remember { Path() }
    val cachedLineReveal = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (canvasTestTag != null) Modifier.testTag(canvasTestTag) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        val depthX = 6.5f
        val depthY = 5.5f
        val leftPad = 12f
        val rightPad = 12f + depthX
        val topPad = 12f + depthY
        val bottomPad = 12f
        val usableW = (w - leftPad - rightPad).coerceAtLeast(1f)
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)
        val bottom = h - bottomPad

        draw3DFloorStage(
            left = leftPad,
            top = topPad - depthY * 0.4f,
            right = w - rightPad + depthX,
            bottom = bottom,
            floorDepth = 8f
        )

        val slotW = usableW / columns.size.toFloat()
        val barW = (slotW * 0.48f).coerceIn(8f, 24.dp.toPx())
        val lineCoords = mutableListOf<Offset>()
        val effectiveReveal = if (motionEnabled) reveal else 1f
        val count = columns.size.coerceAtLeast(1)

        columns.forEachIndexed { idx, col ->
            val centerX = leftPad + idx * slotW + slotW / 2f
            val left = centerX - barW / 2f - depthX * 0.25f
            val barScale = staggeredOvershootProgress(
                globalReveal = effectiveReveal,
                index = idx,
                totalCount = count
            )

            draw3DStackedColumn(
                left = left,
                barW = barW,
                baseBottom = bottom,
                minTop = topPad,
                usableH = usableH,
                segments = col.segments,
                maxBar = maxBar,
                barScale = barScale,
                depthX = depthX,
                depthY = depthY
            )

            col.lineOverlayValue?.let { lineVal ->
                val cumY = bottom - (usableH * (lineVal / maxLine).toFloat()).coerceIn(0f, 1f)
                lineCoords.add(Offset(centerX, cumY))
            }
        }

        if (lineCoords.size >= 2) {
            cachedLinePath.reset()
            cachedLinePath.moveTo(lineCoords.first().x, lineCoords.first().y)
            lineCoords.drop(1).forEach { cachedLinePath.lineTo(it.x, it.y) }

            cachedMeasure.setPath(cachedLinePath, false)
            val totalLen = cachedMeasure.length
            if (totalLen > 0f) {
                cachedLineReveal.reset()
                cachedMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), cachedLineReveal, true)
                draw3DElevatedLineRail(
                    revealPath = cachedLineReveal,
                    accentColor = lineColor,
                    strokeScale = 0.88f
                )
            }
        }

        lineCoords.forEachIndexed { idx, c ->
            val threshold = idx.toFloat() / (lineCoords.size - 1).coerceAtLeast(1)
            val nodeScale = if (!motionEnabled || effectiveReveal >= 0.99f) 1f else {
                ((effectiveReveal - threshold) / 0.14f).coerceIn(0f, 1f)
            }
            if (nodeScale > 0.08f) {
                draw3DSphericalNode(center = c, accentColor = lineColor, radius = 4.2f * nodeScale)
            }
        }
    }
}

/**
 * Barra horizontal 3D em canaleta metálica rebaixada com cilindro luminoso e ponta biselada.
 */
@Composable
fun AutovexCinematicHorizontalBar(
    fraction: Float,
    color: Color,
    index: Int = 0,
    totalCount: Int = 1,
    revealKey: Any? = fraction,
    isHighlighted: Boolean = false,
    height: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = revealKey,
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val clampedTarget = fraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 2.dp)
    ) {
        val barH = (size.height - 2.dp.toPx()).coerceAtLeast(4f)
        val corner = CornerRadius(barH / 2f, barH / 2f)

        // Canaleta metálica rebaixada
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF0A0E14), Color(0xFF141B25), Color(0xFF1E2836))
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, barH),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color(0x55758AA4),
            topLeft = Offset.Zero,
            size = Size(size.width, barH),
            cornerRadius = corner,
            style = Stroke(width = 1.1f)
        )

        if (clampedTarget > 0.001f) {
            val animFactor = staggeredOvershootProgress(
                globalReveal = if (motionEnabled) reveal else 1f,
                index = index,
                totalCount = totalCount.coerceAtLeast(1)
            )
            val currentRatio = (clampedTarget * animFactor).coerceIn(0f, 1f)
            val fillW = (size.width * currentRatio).coerceAtLeast(barH)

            // Sombra projetada sob o cilindro preenchido
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.55f),
                topLeft = Offset(1f, 2.dp.toPx()),
                size = Size(fillW, barH),
                cornerRadius = corner
            )

            // Face inferior escurecida (espessura do cilindro)
            drawRoundRect(
                color = Autovex3DMath.darken(color, 0.58f),
                topLeft = Offset(0f, 1.4.dp.toPx()),
                size = Size(fillW, barH),
                cornerRadius = corner
            )

            // Corpo cilíndrico 3D com iluminação de topo e reflexão na ponta
            val bright = Autovex3DMath.lighten(color, 0.42f)
            val shadow = Autovex3DMath.darken(color, 0.35f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (isHighlighted) Color.White.copy(alpha = 0.9f).compositeOverSafe(bright) else bright,
                        color,
                        shadow
                    ),
                    startY = 0f,
                    endY = barH
                ),
                topLeft = Offset.Zero,
                size = Size(fillW, barH),
                cornerRadius = corner
            )

            // Filamento especular superior
            if (fillW > barH * 1.4f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.70f),
                    start = Offset(barH * 0.45f, barH * 0.24f),
                    end = Offset(fillW - barH * 0.45f, barH * 0.24f),
                    strokeWidth = (barH * 0.18f).coerceAtLeast(1.1f),
                    cap = StrokeCap.Round
                )
            }

            // Tampa frontal luminosa durante o avanço
            if (motionEnabled && reveal < 0.96f && fillW > barH) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, color, Color.Transparent),
                        center = Offset(fillW - barH * 0.45f, barH / 2f),
                        radius = barH * 0.65f
                    ),
                    radius = barH * 0.58f * (1f - reveal * 0.3f),
                    center = Offset(fillW - barH * 0.45f, barH / 2f)
                )
            }
        }
    }
}

/**
 * Gráfico Donut 3D em disco metálico espesso:
 * - Sombra projetada profunda + saia cilíndrica extrudada em múltiplas camadas escuras
 * - Face superior chanfrada iluminada + separação nítida entre segmentos
 * - Biséis especulares externos/internos + elevação visível ao tocar em um segmento
 */
@Composable
fun AutovexCinematicDonutChart(
    segments: List<CinematicDonutSegment>,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    strokeWidth: Dp = 16.dp,
    selectedKey: String? = null,
    onSegmentTap: ((CinematicDonutSegment) -> Unit)? = null,
    centerContent: (@Composable () -> Unit)? = null
) {
    val sanitized = remember(segments) {
        segments.filter { it.value.isFinite() && it.value > 0.0 }
    }
    val total = remember(sanitized) { sanitized.sumOf { it.value } }
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = sanitized.map { "${it.key}:${it.value}" },
        durationMs = AutovexMotionTokens.DONUT_CHART_DURATION_MS
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .then(
                    if (onSegmentTap != null && total > 0.0) {
                        Modifier.pointerInput(sanitized, total) {
                            detectTapGestures { offset ->
                                val cx = this.size.width / 2f
                                val cy = this.size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val radius = hypot(dx, dy)
                                val minR = (minOf(cx, cy) - strokeWidth.toPx() * 1.6f).coerceAtLeast(8f)
                                if (radius >= minR) {
                                    var angle = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0) % 360.0
                                    if (angle < 0) angle += 360.0
                                    var accumDeg = 0.0
                                    for (seg in sanitized) {
                                        val sweep = (seg.value / total) * 360.0
                                        if (angle >= accumDeg && angle <= accumDeg + sweep) {
                                            onSegmentTap(seg)
                                            break
                                        }
                                        accumDeg += sweep
                                    }
                                }
                            }
                        }
                    } else Modifier
                )
        ) {
            val baseStroke = strokeWidth.toPx()
            val extrudeDepth = 6.5.dp.toPx()
            val diameter = (minOf(this.size.width, this.size.height) - baseStroke - extrudeDepth - 4f).coerceAtLeast(12f)
            val baseLeft = (this.size.width - diameter) / 2f
            val baseTop = (this.size.height - diameter - extrudeDepth * 0.5f) / 2f
            val arcSize = Size(diameter, diameter)

            // 1. Sombra profunda projetada do disco
            drawArc(
                color = Color.Black.copy(alpha = 0.56f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft + 2.dp.toPx(), baseTop + extrudeDepth + 3.dp.toPx()),
                size = arcSize,
                style = Stroke(width = baseStroke + 3f)
            )

            // 2. Trilha base metálica 3D com parede lateral escura
            drawArc(
                color = Color(0xFF0A0E14),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft, baseTop + extrudeDepth * 0.85f),
                size = arcSize,
                style = Stroke(width = baseStroke)
            )
            drawArc(
                color = Color(0xFF1A222E),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft, baseTop),
                size = arcSize,
                style = Stroke(width = baseStroke)
            )

            if (total > 0.0) {
                val maxSweepBudget = 360f * (if (motionEnabled) reveal else 1f)
                var currentStart = -90f
                var consumedSweep = 0f
                val gapDegrees = if (sanitized.size > 1) 3.2f else 0f

                val segmentSpecs = mutableListOf<Triple<CinematicDonutSegment, Float, Float>>()
                sanitized.forEach { seg ->
                    val segTotalSweep = ((seg.value / total) * 360.0).toFloat()
                    val available = (maxSweepBudget - consumedSweep).coerceAtLeast(0f)
                    val drawnSweep = (segTotalSweep - gapDegrees).coerceAtLeast(0.5f).coerceAtMost(available)
                    if (drawnSweep > 0.1f) {
                        segmentSpecs.add(Triple(seg, currentStart, drawnSweep))
                    }
                    currentStart += segTotalSweep
                    consumedSweep += segTotalSweep
                }

                // Passo A: Desenha toda a saia 3D extrudada (5 camadas escurecidas para profundidade sólida)
                val skirtLayers = 5
                for (layer in skirtLayers downTo 1) {
                    val t = layer / skirtLayers.toFloat()
                    val layerOffsetY = extrudeDepth * t
                    segmentSpecs.forEach { (seg, startDeg, sweepDeg) ->
                        val isSelected = selectedKey == seg.key
                        val strokeW = if (isSelected) baseStroke * 1.14f else baseStroke
                        val liftOffset = if (isSelected) -2.dp.toPx() else 0f
                        val shadeFactor = (0.45f + t * 0.35f).coerceIn(0f, 0.85f)
                        drawArc(
                            color = Autovex3DMath.darken(seg.color, shadeFactor),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(baseLeft, baseTop + layerOffsetY + liftOffset),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                    }
                }

                // Passo B: Face superior iluminada + bisel especular das bordas
                segmentSpecs.forEach { (seg, startDeg, sweepDeg) ->
                    val isSelected = selectedKey == seg.key
                    val strokeW = if (isSelected) baseStroke * 1.14f else baseStroke
                    val liftOffset = if (isSelected) -2.dp.toPx() else 0f
                    val topOffset = Offset(baseLeft, baseTop + liftOffset)
                    val bright = Autovex3DMath.lighten(seg.color, if (isSelected) 0.35f else 0.20f)
                    val dark = Autovex3DMath.darken(seg.color, 0.25f)

                    // Halo suave
                    drawArc(
                        color = seg.color.copy(alpha = if (isSelected) 0.38f else 0.18f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topOffset,
                        size = arcSize,
                        style = Stroke(width = strokeW + 6f, cap = StrokeCap.Butt)
                    )

                    // Corpo superior do disco
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(bright, seg.color, dark),
                            start = topOffset,
                            end = Offset(topOffset.x + diameter, topOffset.y + diameter)
                        ),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topOffset,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )

                    // Anel especular no topo do aro metálico
                    drawArc(
                        color = Color.White.copy(alpha = if (isSelected) 0.62f else 0.38f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(topOffset.x + strokeW * 0.14f, topOffset.y + strokeW * 0.14f),
                        size = Size(diameter - strokeW * 0.28f, diameter - strokeW * 0.28f),
                        style = Stroke(width = (strokeW * 0.14f).coerceAtLeast(1.4f), cap = StrokeCap.Butt)
                    )
                }
            }
        }

        centerContent?.invoke()
    }
}

/**
 * Curva escalonada por índice com pequeno overshoot elegante no assentamento (1.035 -> 1.0).
 */
private fun staggeredOvershootProgress(
    globalReveal: Float,
    index: Int,
    totalCount: Int
): Float {
    val g = globalReveal.coerceIn(0f, 1f)
    if (g >= 0.999f) return 1f
    val maxStaggerSpan = 0.42f
    val perItemDelay = if (totalCount <= 1) 0f else (maxStaggerSpan / (totalCount - 1).coerceAtLeast(1)).coerceAtMost(0.06f)
    val start = index * perItemDelay
    val duration = (1f - start).coerceAtLeast(0.35f)
    val local = ((g - start) / duration).coerceIn(0f, 1f)
    val eased = 1f - (1f - local) * (1f - local)
    val overshoot = sin(local * PI).toFloat() * 0.035f
    return (eased + overshoot).coerceIn(0f, 1.035f)
}

private fun Color.compositeOverSafe(base: Color): Color {
    val a = this.alpha
    return Color(
        red = this.red * a + base.red * (1f - a),
        green = this.green * a + base.green * (1f - a),
        blue = this.blue * a + base.blue * (1f - a),
        alpha = 1f
    )
}
