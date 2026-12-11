package com.example.ui.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.util.Formatters
import com.example.ui.animations.rememberChartRevealProgress
import com.example.ui.components.Autovex3DMath
import com.example.ui.components.drawMachinedRecessedCavity
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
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
 * Leito técnico automotivo em aço escovado escuro com baixo-relevo, grade fina e eixos metálicos.
 */
internal fun DrawScope.draw3DFloorStage(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    floorDepth: Float,
    dashEffect: PathEffect? = null,
    accentColor: Color = LiquidCyan
) {
    drawSportInstrumentPlotBed(
        plotLeft = left,
        plotTop = top,
        plotRight = right,
        plotBottom = (bottom - floorDepth * 0.25f).coerceAtLeast(top + 8f),
        accentColor = accentColor,
        dashEffect = dashEffect,
        showAxesLines = true,
        showGrid = true,
        cutPx = 8.dp.toPx()
    )
}

/**
 * Desenha cápsula volumétrica 3D de vidro cristalino preenchida com líquido luminoso.
 * Mantém a assinatura pública para compatibilidade com gráficos que chamam a primitiva diretamente.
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
    val capsuleTop = (top - depthY * 0.4f).coerceAtMost(bottom - 6f)
    drawVerticalCrystalCapsule(
        left = left,
        tubeTop = capsuleTop,
        width = width,
        tubeBottom = bottom,
        fillFraction = 1f,
        color = color,
        isHighlighted = isHighlighted,
        showGraduations = false
    )
}

/**
 * Desenha uma coluna empilhada como cápsula cilíndrica vertical de vidro cristalino transparente
 * com múltiplas camadas de líquido luminoso e menisco 3D no topo.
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
    drawStackedCrystalCapsule(
        left = left,
        tubeTop = minTop,
        width = barW,
        tubeBottom = baseBottom,
        segments = segments,
        maxTotal = maxBar,
        revealScale = barScale
    )
}

/**
 * Renderiza um conduto volumétrico 3D de vidro cristalino preenchido com líquido luminoso,
 * reflexo especular curvo superior e sombra projetada.
 */
internal fun DrawScope.draw3DElevatedLineRail(
    revealPath: Path,
    accentColor: Color,
    strokeScale: Float = 1f
) {
    drawVolumetricCrystalConduit(
        revealPath = revealPath,
        accentColor = accentColor,
        tubeWidthPx = (2.8.dp.toPx() * strokeScale).coerceIn(2.0.dp.toPx(), 3.4.dp.toPx())
    )
}

/**
 * Desenha nó de medição 3D cristalino acoplado ao conduto de líquido luminoso.
 */
internal fun DrawScope.draw3DSphericalNode(
    center: Offset,
    accentColor: Color,
    radius: Float,
    isHighlighted: Boolean = false
) {
    drawCrystalMeasurementNode(
        center = center,
        accentColor = accentColor,
        radius = radius,
        isHighlighted = isHighlighted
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
    referenceValue: Double? = null,
    referenceLabel: String? = null,
    canvasTestTag: String? = null,
    revealOnDataChange: Boolean = true
) {
    val sanitized = remember(points) {
        points.filter { it.value.isFinite() }
    }
    if (sanitized.size < 2) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = if (revealOnDataChange) {
            sanitized.map { "${it.label}:${it.value}" } + referenceValue
        } else {
            canvasTestTag ?: "cinematic_line_chart"
        },
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("cinematic_line_shimmer")
    var selectedIdx by remember(sanitized) { mutableStateOf<Int?>(null) }

    val validRef = referenceValue?.takeIf { it.isFinite() }
    val minVal = remember(sanitized, validRef) {
        val ptsMin = sanitized.minOf { it.value }
        if (validRef != null) minOf(ptsMin, validRef) else ptsMin
    }
    val maxVal = remember(sanitized, validRef) {
        val ptsMax = sanitized.maxOf { it.value }
        if (validRef != null) maxOf(ptsMax, validRef) else ptsMax
    }
    val range = maxVal - minVal

    val cachedLinePath = remember { Path() }
    val cachedFillPath = remember { Path() }
    val cachedRevealPath = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
    val refDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (interactiveTooltip) {
            AnimatedVisibility(
                visible = selectedIdx != null && selectedIdx in sanitized.indices,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val pt = selectedIdx?.let { sanitized.getOrNull(it) }
                if (pt != null) {
                    val inspectorMetrics = buildList {
                        if (validRef != null && !referenceLabel.isNullOrBlank()) {
                            add(
                                CrystalInspectorMetric(
                                    label = referenceLabel,
                                    value = valueFormatter(validRef),
                                    accentColor = AutovexColors.TextSecondary
                                )
                            )
                        }
                    }
                    CrystalGlassInspectorPanel(
                        title = pt.label,
                        primaryValue = valueFormatter(pt.value),
                        accentColor = accentColor,
                        subtitle = pt.subtitle,
                        metrics = inspectorMetrics,
                        testTag = canvasTestTag?.let { "${it}_inspector" }
                    )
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
                        Modifier
                            .pointerInput(sanitized) {
                                detectTapGestures { offset ->
                                    val pad = if (showAxes) 12.dp.toPx() else 8.dp.toPx()
                                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                    val frac = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                                    val nearest = (frac * (sanitized.size - 1)).roundToInt().coerceIn(0, sanitized.lastIndex)
                                    selectedIdx = if (selectedIdx == nearest) null else nearest
                                }
                            }
                            .pointerInput(sanitized) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val pad = if (showAxes) 12.dp.toPx() else 8.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val frac = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
                                        selectedIdx = (frac * (sanitized.size - 1)).roundToInt().coerceIn(0, sanitized.lastIndex)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        val pad = if (showAxes) 12.dp.toPx() else 8.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val frac = ((change.position.x - pad) / usableW).coerceIn(0f, 1f)
                                        selectedIdx = (frac * (sanitized.size - 1)).roundToInt().coerceIn(0, sanitized.lastIndex)
                                    }
                                )
                            }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val tubeW = if (showAxes) 2.8.dp.toPx() else 2.3.dp.toPx()
            val pad = if (showAxes) 12.dp.toPx() else 8.dp.toPx()
            val stageDepth = if (showAxes) 6.dp.toPx() else 0f
            val usableW = (w - pad * 2f).coerceAtLeast(1f)
            val floorY = h - pad
            val usableH = (floorY - stageDepth - pad).coerceAtLeast(1f)
            val stageFloorY = if (showAxes) floorY + pad * 0.25f - stageDepth * 0.25f else floorY

            if (showAxes) {
                draw3DFloorStage(
                    left = pad * 0.7f,
                    top = pad * 0.65f,
                    right = w - pad * 0.7f,
                    bottom = floorY + pad * 0.25f,
                    floorDepth = stageDepth,
                    dashEffect = dashEffect,
                    accentColor = accentColor
                )
            } else {
                drawSportInstrumentPlotBed(
                    plotLeft = pad * 0.7f,
                    plotTop = pad * 0.7f,
                    plotRight = w - pad * 0.7f,
                    plotBottom = stageFloorY,
                    accentColor = accentColor,
                    dashEffect = dashEffect,
                    showAxesLines = false,
                    showGrid = true,
                    cutPx = 7.dp.toPx()
                )
            }

            // Linha de referência real opcional (ex.: média histórica comprovada)
            if (validRef != null) {
                val refNorm = if (range > 1e-9) ((validRef - minVal) / range).toFloat().coerceIn(0f, 1f) else 0.5f
                val refY = pad + (1f - refNorm) * usableH
                drawLine(
                    color = Color(0x9EE2ECF8),
                    start = Offset(pad * 0.75f, refY),
                    end = Offset(w - pad * 0.75f, refY),
                    strokeWidth = 1.05.dp.toPx(),
                    pathEffect = refDashEffect
                )
            }

            val coords = sanitized.mapIndexed { idx, pt ->
                val x = pad + (idx.toFloat() / (sanitized.size - 1).toFloat()) * usableW
                val norm = if (range > 1e-9) ((pt.value - minVal) / range).toFloat() else 0.5f
                val y = pad + (1f - norm) * usableH
                Offset(x, y)
            }

            buildSmoothConduitPath(
                coords = coords,
                targetPath = cachedLinePath,
                minY = pad,
                maxY = stageFloorY
            )

            cachedFillPath.reset()
            cachedFillPath.addPath(cachedLinePath)
            cachedFillPath.lineTo(coords.last().x, stageFloorY)
            cachedFillPath.lineTo(coords.first().x, stageFloorY)
            cachedFillPath.close()

            val effectiveReveal = if (motionEnabled) reveal else 1f
            val clipRight = pad + usableW * effectiveReveal
            val topCurveY = coords.minOf { it.y }.coerceAtMost(stageFloorY - 4f)

            clipRect(left = 0f, top = 0f, right = clipRight.coerceAtMost(w), bottom = h) {
                drawPath(
                    path = cachedFillPath,
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to accentColor.copy(alpha = 0.30f),
                            0.36f to accentColor.copy(alpha = 0.15f),
                            0.74f to accentColor.copy(alpha = 0.045f),
                            1.00f to Color.Transparent
                        ),
                        startY = topCurveY,
                        endY = stageFloorY
                    )
                )
            }

            // Linha guia vertical técnica acompanhando seleção ativa ou ponto mais recente
            coords.forEachIndexed { idx, pt ->
                val isSelected = selectedIdx == idx
                val isLast = idx == coords.lastIndex && effectiveReveal >= 0.96f
                if (isSelected) {
                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x88E4EEF8),
                                accentColor.copy(alpha = 0.58f),
                                Color.Transparent
                            ),
                            startY = pad * 0.65f,
                            endY = stageFloorY
                        ),
                        start = Offset(pt.x, pad * 0.65f),
                        end = Offset(pt.x, stageFloorY),
                        strokeWidth = 1.0.dp.toPx()
                    )
                    drawNodeFloorLightPillar(
                        nodeCenter = pt,
                        floorY = stageFloorY,
                        accentColor = accentColor,
                        isHighlighted = true
                    )
                } else if (selectedIdx == null && isLast) {
                    drawNodeFloorLightPillar(
                        nodeCenter = pt,
                        floorY = stageFloorY,
                        accentColor = accentColor,
                        isHighlighted = false
                    )
                }
            }

            cachedMeasure.setPath(cachedLinePath, false)
            val totalLen = cachedMeasure.length
            if (totalLen > 0f) {
                cachedRevealPath.reset()
                cachedMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), cachedRevealPath, true)

                drawVolumetricCrystalConduit(
                    revealPath = cachedRevealPath,
                    accentColor = accentColor,
                    tubeWidthPx = tubeW,
                    shimmerPhase = shimmer.value
                )

                if (effectiveReveal in 0.02f..0.985f) {
                    val headPos = cachedMeasure.getPosition((totalLen * effectiveReveal).coerceIn(0f, totalLen))
                    if (headPos != Offset.Unspecified) {
                        drawCrystalMeasurementNode(
                            center = headPos,
                            accentColor = accentColor,
                            radius = if (showAxes) 3.1.dp.toPx() else 2.6.dp.toPx(),
                            isHighlighted = true,
                            isLatest = true
                        )
                    }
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
                        when {
                            isSelected -> 3.8.dp.toPx()
                            isLast -> 3.1.dp.toPx()
                            else -> 2.4.dp.toPx()
                        }
                    } else {
                        if (isLast) 2.8.dp.toPx() else 2.1.dp.toPx()
                    }
                    drawCrystalMeasurementNode(
                        center = pt,
                        accentColor = accentColor,
                        radius = baseR * nodeScale,
                        isHighlighted = isSelected,
                        isLatest = isLast && selectedIdx == null
                    )
                }
            }
        }
    }
}

/**
 * Gráfico de Barras Verticais Cristalinas com profundidade em camadas, palco em perspectiva,
 * animação progressiva escalonada e leitura interativa por toque ou arrasto horizontal.
 */
@Composable
fun AutovexCinematicVerticalBarChart(
    points: List<CinematicPoint>,
    accentColor: Color,
    valueFormatter: (Double) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    showAxes: Boolean = true,
    canvasTestTag: String? = null,
    revealOnDataChange: Boolean = true
) {
    if (points.isEmpty()) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = if (revealOnDataChange) {
            points.map { "${it.label}:${it.value}" }
        } else {
            canvasTestTag ?: "cinematic_vertical_bar_chart"
        },
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("cinematic_vbar_shimmer")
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
                    CrystalGlassInspectorPanel(
                        title = pt.label,
                        primaryValue = valueFormatter(pt.value),
                        accentColor = accentColor,
                        subtitle = pt.subtitle,
                        testTag = canvasTestTag?.let { "${it}_inspector" }
                    )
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
                        Modifier
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    val pad = 10.dp.toPx()
                                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                    val slotW = usableW / points.size.toFloat()
                                    val tapped = ((offset.x - pad) / slotW).toInt().coerceIn(0, points.lastIndex)
                                    selectedIdx = if (selectedIdx == tapped) null else tapped
                                }
                            }
                            .pointerInput(points) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val pad = 10.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val slotW = usableW / points.size.toFloat()
                                        selectedIdx = ((offset.x - pad) / slotW).toInt().coerceIn(0, points.lastIndex)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        val pad = 10.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val slotW = usableW / points.size.toFloat()
                                        selectedIdx = ((change.position.x - pad) / slotW).toInt().coerceIn(0, points.lastIndex)
                                    }
                                )
                            }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val leftPad = if (showAxes) 10.dp.toPx() else 6.dp.toPx()
            val rightPad = if (showAxes) 10.dp.toPx() else 6.dp.toPx()
            val topPad = if (showAxes) 8.dp.toPx() else 5.dp.toPx()
            val bottomPad = if (showAxes) 10.dp.toPx() else 6.dp.toPx()
            val usableW = (w - leftPad - rightPad).coerceAtLeast(1f)

            if (showAxes) {
                draw3DFloorStage(
                    left = leftPad * 0.7f,
                    top = topPad,
                    right = w - rightPad * 0.7f,
                    bottom = h - bottomPad + 2.dp.toPx(),
                    floorDepth = 6.dp.toPx(),
                    accentColor = accentColor
                )
            } else {
                drawSportInstrumentPlotBed(
                    plotLeft = leftPad * 0.7f,
                    plotTop = topPad,
                    plotRight = w - rightPad * 0.7f,
                    plotBottom = h - bottomPad + 1.dp.toPx(),
                    accentColor = accentColor,
                    showAxesLines = false,
                    showGrid = true,
                    cutPx = 7.dp.toPx()
                )
            }

            val slotW = usableW / points.size.toFloat()
            val capsuleW = (slotW * 0.58f).coerceIn(7.dp.toPx(), if (showAxes) 24.dp.toPx() else 18.dp.toPx())
            val count = points.size.coerceAtLeast(1)
            val bottom = h - bottomPad

            points.forEachIndexed { idx, pt ->
                val targetRatio = (pt.value / maxVal).toFloat().coerceIn(0.06f, 1f)
                val barAnim = staggeredOvershootProgress(
                    globalReveal = if (motionEnabled) reveal else 1f,
                    index = idx,
                    totalCount = count
                )
                val animatedRatio = (targetRatio * barAnim).coerceIn(0f, 1f)
                val left = leftPad + idx * slotW + (slotW - capsuleW) * 0.5f

                drawVerticalCrystalCapsule(
                    left = left,
                    tubeTop = topPad,
                    width = capsuleW,
                    tubeBottom = bottom,
                    fillFraction = animatedRatio,
                    color = accentColor,
                    isHighlighted = selectedIdx == idx || (selectedIdx == null && idx == points.lastIndex),
                    showGraduations = showAxes,
                    shimmerPhase = (shimmer.value + idx * 0.09f) % 1f
                )
            }
        }
    }
}

/**
 * Gráfico de Barras Comparativas Agrupadas em Cápsulas de Cristal com seleção interativa
 * por toque ou arrasto horizontal e painel Dark Liquid Glass detalhado.
 */
@Composable
fun AutovexCinematicGroupedBarChart(
    columns: List<CinematicGroupedColumn>,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    primaryLabel: String = "Combustível",
    secondaryLabel: String = "Manutenção",
    valueFormatter: (Double) -> String = { Formatters.formatCurrency(it) },
    interactiveTooltip: Boolean = true,
    canvasTestTag: String? = null
) {
    if (columns.isEmpty()) return

    val fuelTheme = LocalFuelVisualTheme.current
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = columns.map { "${it.label}:${it.primaryValue}:${it.secondaryValue}" },
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("cinematic_grouped_shimmer")
    var selectedIdx by remember(columns) { mutableStateOf<Int?>(null) }
    val maxVal = remember(columns) {
        columns.maxOf { maxOf(it.primaryValue, it.secondaryValue) }.coerceAtLeast(1.0)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (interactiveTooltip) {
            AnimatedVisibility(
                visible = selectedIdx != null && selectedIdx in columns.indices,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val col = selectedIdx?.let { columns.getOrNull(it) }
                if (col != null) {
                    val total = col.primaryValue + col.secondaryValue
                    CrystalGlassInspectorPanel(
                        title = col.label,
                        primaryValue = valueFormatter(total),
                        accentColor = fuelTheme.primary,
                        subtitle = "Total consolidado no mês",
                        metrics = listOf(
                            CrystalInspectorMetric(primaryLabel, valueFormatter(col.primaryValue), primaryColor),
                            CrystalInspectorMetric(secondaryLabel, valueFormatter(col.secondaryValue), secondaryColor)
                        ),
                        testTag = canvasTestTag?.let { "${it}_inspector" }
                    )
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
                        Modifier
                            .pointerInput(columns) {
                                detectTapGestures { offset ->
                                    val pad = 10.dp.toPx()
                                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                    val groupW = usableW / columns.size.toFloat()
                                    val tapped = ((offset.x - pad) / groupW).toInt().coerceIn(0, columns.lastIndex)
                                    selectedIdx = if (selectedIdx == tapped) null else tapped
                                }
                            }
                            .pointerInput(columns) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val pad = 10.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val groupW = usableW / columns.size.toFloat()
                                        selectedIdx = ((offset.x - pad) / groupW).toInt().coerceIn(0, columns.lastIndex)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        val pad = 10.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val groupW = usableW / columns.size.toFloat()
                                        selectedIdx = ((change.position.x - pad) / groupW).toInt().coerceIn(0, columns.lastIndex)
                                    }
                                )
                            }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val leftPad = 10.dp.toPx()
            val rightPad = 10.dp.toPx()
            val topPad = 8.dp.toPx()
            val bottomPad = 10.dp.toPx()
            val usableW = (w - leftPad - rightPad).coerceAtLeast(1f)

            draw3DFloorStage(
                left = leftPad * 0.7f,
                top = topPad,
                right = w - rightPad * 0.7f,
                bottom = h - bottomPad + 2.dp.toPx(),
                floorDepth = 7.5.dp.toPx(),
                accentColor = fuelTheme.primary
            )

            val groupW = usableW / columns.size.toFloat()
            val capsuleW = (groupW * 0.32f).coerceIn(7.dp.toPx(), 18.dp.toPx())
            val gap = 4.dp.toPx()
            val count = columns.size.coerceAtLeast(1)
            val bottom = h - bottomPad

            columns.forEachIndexed { idx, col ->
                val anim = staggeredOvershootProgress(
                    globalReveal = if (motionEnabled) reveal else 1f,
                    index = idx,
                    totalCount = count
                )
                val centerX = leftPad + idx * groupW + groupW / 2f
                val isSelected = selectedIdx == idx

                if (isSelected) {
                    val selLeft = centerX - capsuleW - gap
                    val selTop = topPad * 0.65f
                    val selW = capsuleW * 2f + gap * 2f
                    val selH = (bottom - selTop).coerceAtLeast(4f)
                    drawRoundRect(
                        color = fuelTheme.primary.copy(alpha = 0.11f),
                        topLeft = Offset(selLeft, selTop),
                        size = Size(selW, selH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = fuelTheme.primary.copy(alpha = 0.34f),
                        topLeft = Offset(selLeft, selTop),
                        size = Size(selW, selH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                }

                val primaryFill = if (col.primaryValue > 0.0) {
                    ((col.primaryValue / maxVal).toFloat().coerceIn(0.06f, 1f) * anim).coerceIn(0f, 1f)
                } else 0f
                drawVerticalCrystalCapsule(
                    left = centerX - capsuleW - gap / 2f,
                    tubeTop = topPad,
                    width = capsuleW,
                    tubeBottom = bottom,
                    fillFraction = primaryFill,
                    color = primaryColor,
                    isHighlighted = isSelected,
                    showGraduations = true,
                    shimmerPhase = (shimmer.value + idx * 0.12f) % 1f
                )

                val secondaryFill = if (col.secondaryValue > 0.0) {
                    ((col.secondaryValue / maxVal).toFloat().coerceIn(0.06f, 1f) * anim).coerceIn(0f, 1f)
                } else 0f
                drawVerticalCrystalCapsule(
                    left = centerX + gap / 2f,
                    tubeTop = topPad,
                    width = capsuleW,
                    tubeBottom = bottom,
                    fillFraction = secondaryFill,
                    color = secondaryColor,
                    isHighlighted = isSelected,
                    showGraduations = true,
                    shimmerPhase = (shimmer.value + idx * 0.12f + 0.3f) % 1f
                )
            }
        }
    }
}

/**
 * Gráfico de Cápsulas Empilhadas + Curva Acumulada sincronizada com leitura interativa
 * por toque ou arrasto horizontal e painel Dark Liquid Glass detalhado por categoria.
 */
@Composable
fun AutovexCinematicStackedAndLineChart(
    columns: List<CinematicStackedColumn>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 148.dp,
    segmentLabels: List<String> = emptyList(),
    lineLabel: String = "Acumulado",
    valueFormatter: (Double) -> String = { Formatters.formatCurrency(it) },
    interactiveTooltip: Boolean = true,
    canvasTestTag: String? = null
) {
    if (columns.isEmpty()) return

    val fuelTheme = LocalFuelVisualTheme.current
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = columns.map { "${it.label}:${it.segments.sumOf { s -> s.first }}:${it.lineOverlayValue}" },
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("cinematic_stacked_shimmer")
    var selectedIdx by remember(columns) { mutableStateOf<Int?>(null) }
    val maxBar = remember(columns) {
        columns.maxOf { col -> col.segments.sumOf { it.first } }.coerceAtLeast(1.0)
    }
    val maxLine = remember(columns) {
        columns.maxOfOrNull { it.lineOverlayValue ?: 0.0 }?.coerceAtLeast(1.0) ?: 1.0
    }
    val cachedLinePath = remember { Path() }
    val cachedLineReveal = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (interactiveTooltip) {
            AnimatedVisibility(
                visible = selectedIdx != null && selectedIdx in columns.indices,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val col = selectedIdx?.let { columns.getOrNull(it) }
                if (col != null) {
                    val colTotal = col.segments.sumOf { it.first.coerceAtLeast(0.0) }
                    val breakdown = buildList {
                        col.segments.forEachIndexed { segIdx, (amount, segColor) ->
                            if (amount > 0.0) {
                                val segTitle = segmentLabels.getOrNull(segIdx) ?: "Cat. ${segIdx + 1}"
                                add(CrystalInspectorMetric(segTitle, valueFormatter(amount), segColor))
                            }
                        }
                        col.lineOverlayValue?.let { cum ->
                            add(CrystalInspectorMetric(lineLabel, valueFormatter(cum), lineColor))
                        }
                    }
                    CrystalGlassInspectorPanel(
                        title = col.label,
                        primaryValue = valueFormatter(colTotal),
                        accentColor = fuelTheme.primary,
                        subtitle = if (col.lineOverlayValue != null) "Total no mês e evolução acumulada" else "Total pago no mês",
                        metrics = breakdown,
                        testTag = canvasTestTag?.let { "${it}_inspector" }
                    )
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
                        Modifier
                            .pointerInput(columns) {
                                detectTapGestures { offset ->
                                    val pad = 12.dp.toPx()
                                    val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                    val slotW = usableW / columns.size.toFloat()
                                    val tapped = ((offset.x - pad) / slotW).toInt().coerceIn(0, columns.lastIndex)
                                    selectedIdx = if (selectedIdx == tapped) null else tapped
                                }
                            }
                            .pointerInput(columns) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val pad = 12.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val slotW = usableW / columns.size.toFloat()
                                        selectedIdx = ((offset.x - pad) / slotW).toInt().coerceIn(0, columns.lastIndex)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        val pad = 12.dp.toPx()
                                        val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
                                        val slotW = usableW / columns.size.toFloat()
                                        selectedIdx = ((change.position.x - pad) / slotW).toInt().coerceIn(0, columns.lastIndex)
                                    }
                                )
                            }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val leftPad = 12.dp.toPx()
            val rightPad = 12.dp.toPx()
            val topPad = 12.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val usableW = (w - leftPad - rightPad).coerceAtLeast(1f)
            val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)
            val bottom = h - bottomPad

            draw3DFloorStage(
                left = leftPad * 0.7f,
                top = topPad,
                right = w - rightPad * 0.7f,
                bottom = bottom + 2.dp.toPx(),
                floorDepth = 8.dp.toPx(),
                accentColor = fuelTheme.primary
            )

            val slotW = usableW / columns.size.toFloat()
            val barW = (slotW * 0.54f).coerceIn(9.dp.toPx(), 24.dp.toPx())
            val lineCoords = mutableListOf<Pair<Int, Offset>>()
            val effectiveReveal = if (motionEnabled) reveal else 1f
            val count = columns.size.coerceAtLeast(1)

            columns.forEachIndexed { idx, col ->
                val centerX = leftPad + idx * slotW + slotW / 2f
                val left = centerX - barW / 2f
                val barScale = staggeredOvershootProgress(
                    globalReveal = effectiveReveal,
                    index = idx,
                    totalCount = count
                )
                val isSelected = selectedIdx == idx
                if (isSelected) {
                    val selLeft = left - 3.dp.toPx()
                    val selTop = topPad * 0.65f
                    val selW = barW + 6.dp.toPx()
                    val selH = (bottom - selTop).coerceAtLeast(4f)
                    drawRoundRect(
                        color = fuelTheme.primary.copy(alpha = 0.11f),
                        topLeft = Offset(selLeft, selTop),
                        size = Size(selW, selH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = fuelTheme.primary.copy(alpha = 0.34f),
                        topLeft = Offset(selLeft, selTop),
                        size = Size(selW, selH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                }

                drawStackedCrystalCapsule(
                    left = left,
                    tubeTop = topPad,
                    width = barW,
                    tubeBottom = bottom,
                    segments = col.segments,
                    maxTotal = maxBar,
                    revealScale = barScale,
                    shimmerPhase = (shimmer.value + idx * 0.1f) % 1f
                )

                col.lineOverlayValue?.let { lineVal ->
                    val cumY = bottom - (usableH * (lineVal / maxLine).toFloat()).coerceIn(0f, 1f)
                    lineCoords.add(idx to Offset(centerX, cumY))
                }
            }

            if (lineCoords.size >= 2) {
                buildSmoothConduitPath(
                    coords = lineCoords.map { it.second },
                    targetPath = cachedLinePath,
                    minY = topPad,
                    maxY = bottom
                )

                cachedMeasure.setPath(cachedLinePath, false)
                val totalLen = cachedMeasure.length
                if (totalLen > 0f) {
                    cachedLineReveal.reset()
                    cachedMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), cachedLineReveal, true)
                    drawVolumetricCrystalConduit(
                        revealPath = cachedLineReveal,
                        accentColor = lineColor,
                        tubeWidthPx = 2.6.dp.toPx(),
                        shimmerPhase = shimmer.value
                    )
                }
            }

            lineCoords.forEachIndexed { orderIdx, (colIdx, c) ->
                val threshold = orderIdx.toFloat() / (lineCoords.size - 1).coerceAtLeast(1)
                val nodeScale = if (!motionEnabled || effectiveReveal >= 0.99f) 1f else {
                    ((effectiveReveal - threshold) / 0.14f).coerceIn(0f, 1f)
                }
                if (nodeScale > 0.08f) {
                    val isSelected = selectedIdx == colIdx
                    val isLast = orderIdx == lineCoords.lastIndex && selectedIdx == null
                    drawCrystalMeasurementNode(
                        center = c,
                        accentColor = lineColor,
                        radius = (if (isSelected) 3.6.dp.toPx() else if (isLast) 3.0.dp.toPx() else 2.3.dp.toPx()) * nodeScale,
                        isHighlighted = isSelected,
                        isLatest = isLast
                    )
                }
            }
        }
    }
}

/**
 * Barra horizontal 3D em tubo de vidro cristalino transparente com líquido luminoso,
 * menisco na ponta direita e reflexo especular longitudinal contínuo.
 */
@Composable
fun AutovexCinematicHorizontalBar(
    fraction: Float,
    color: Color,
    index: Int = 0,
    totalCount: Int = 1,
    revealKey: Any? = fraction,
    isHighlighted: Boolean = false,
    height: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = revealKey,
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("cinematic_hbar_shimmer")
    val clampedTarget = fraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 4.dp)
    ) {
        val barH = (size.height - 4.dp.toPx()).coerceAtLeast(6f)
        val animFactor = staggeredOvershootProgress(
            globalReveal = if (motionEnabled) reveal else 1f,
            index = index,
            totalCount = totalCount.coerceAtLeast(1)
        )
        val currentRatio = (clampedTarget * animFactor).coerceIn(0f, 1f)

        drawHorizontalCrystalTube(
            topLeft = Offset(0f, 1.dp.toPx()),
            tubeSize = Size(size.width, barH),
            fillFraction = currentRatio,
            color = color,
            isHighlighted = isHighlighted,
            shimmerPhase = (shimmer.value + index * 0.13f) % 1f
        )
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
    val fuelTheme = LocalFuelVisualTheme.current
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = sanitized.map { "${it.key}:${it.value}" },
        durationMs = AutovexMotionTokens.DONUT_CHART_DURATION_MS
    )

    val currentOnSegmentTap by androidx.compose.runtime.rememberUpdatedState(onSegmentTap)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .then(
                    if (currentOnSegmentTap != null && total > 0.0) {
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
                                            currentOnSegmentTap?.invoke(seg)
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

            // 1. Alojamento circular rebaixado em aço escovado escuro centralizado sob o disco 3D
            val ringCenter = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerWellRadius = (minOf(this.size.width, this.size.height) * 0.495f)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF04060A), Color(0xFF0D131C), Color(0xFF17202C)),
                    start = Offset(ringCenter.x - outerWellRadius, ringCenter.y - outerWellRadius),
                    end = Offset(ringCenter.x + outerWellRadius, ringCenter.y + outerWellRadius)
                ),
                radius = outerWellRadius,
                center = ringCenter
            )
            // Chanfro externo usinado do alojamento circular
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xD8020305),
                        Color(0x585E6E80),
                        Color(0xB8AEBFD2)
                    ),
                    start = Offset(ringCenter.x - outerWellRadius, ringCenter.y - outerWellRadius),
                    end = Offset(ringCenter.x + outerWellRadius, ringCenter.y + outerWellRadius)
                ),
                radius = outerWellRadius,
                center = ringCenter,
                style = Stroke(width = 1.25.dp.toPx())
            )

            // Sombra profunda projetada do disco metálico
            drawArc(
                color = Color.Black.copy(alpha = 0.58f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft + 1.5.dp.toPx(), baseTop + extrudeDepth + 2.dp.toPx()),
                size = arcSize,
                style = Stroke(width = baseStroke + 2.5f)
            )

            // 2. Trilha base em grafite metálico escuro usinado (sem vidro translúcido)
            drawArc(
                color = Color(0xFF090C12),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft, baseTop + extrudeDepth * 0.85f),
                size = arcSize,
                style = Stroke(width = baseStroke)
            )
            drawArc(
                color = Color(0xFF141B24),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft, baseTop),
                size = arcSize,
                style = Stroke(width = baseStroke)
            )
            // Aro interno usinado com catchlight metálico discreto
            drawArc(
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFF9FB0C2),
                        fuelTheme.primary.copy(alpha = 0.36f),
                        Color(0xFF283240)
                    )
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(baseLeft + baseStroke * 0.5f, baseTop + baseStroke * 0.5f),
                size = Size((diameter - baseStroke).coerceAtLeast(4f), (diameter - baseStroke).coerceAtLeast(4f)),
                style = Stroke(width = 1.25f)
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
                        val strokeW = if (isSelected) baseStroke * 1.12f else baseStroke
                        val liftOffset = if (isSelected) -2.dp.toPx() else 0f
                        val shadeFactor = (0.48f + t * 0.32f).coerceIn(0f, 0.85f)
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

                // Passo B: Face superior anodizada + bisel especular discreto das bordas
                segmentSpecs.forEach { (seg, startDeg, sweepDeg) ->
                    val isSelected = selectedKey == seg.key
                    val strokeW = if (isSelected) baseStroke * 1.12f else baseStroke
                    val liftOffset = if (isSelected) -2.dp.toPx() else 0f
                    val topOffset = Offset(baseLeft, baseTop + liftOffset)
                    val bright = Autovex3DMath.lighten(seg.color, if (isSelected) 0.32f else 0.18f)
                    val dark = Autovex3DMath.darken(seg.color, 0.28f)

                    // Iluminação difusa contida (sem neon exagerado)
                    drawArc(
                        color = seg.color.copy(alpha = if (isSelected) 0.22f else 0.09f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = topOffset,
                        size = arcSize,
                        style = Stroke(width = strokeW + 5f, cap = StrokeCap.Butt)
                    )

                    // Corpo superior do disco metálico anodizado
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

                    // Filete especular fino no topo do aro metálico
                    drawArc(
                        color = Color.White.copy(alpha = if (isSelected) 0.56f else 0.34f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(topOffset.x + strokeW * 0.14f, topOffset.y + strokeW * 0.14f),
                        size = Size(diameter - strokeW * 0.28f, diameter - strokeW * 0.28f),
                        style = Stroke(width = (strokeW * 0.12f).coerceAtLeast(1.2f), cap = StrokeCap.Butt)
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
