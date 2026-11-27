package com.example.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.animations.rememberChartRevealProgress
import com.example.ui.components.Autovex3DMath
import com.example.ui.components.drawMachinedRecessedCavity
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LocalMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Motor gráfico Premium Sport Dark Brushed Steel do AUTOVEX 2.0:
 * - Superfícies de plotagem em aço escovado grafite profundo com baixo-relevo usinado,
 *   grade técnica fina e eixos de alto contraste.
 * - Linhas de telemetria suaves e precisas (Hermite monótona Fritsch-Carlson) com iluminação
 *   difusa contida, preenchimento vertical degradê e marcadores metálicos com centro iluminado.
 * - Barras verticais, empilhadas e horizontais em metal anodizado sobre canaletas rebaixadas.
 */

@Composable
internal fun rememberLiquidShimmerPhase(label: String): State<Float> {
    // Fase estática otimizada de reflexão metálica: elimina animações infinitas simultâneas
    // em múltiplos gráficos, preservando fluidez em dispositivos de entrada (Moto E20 / ARM32)
    // e evitando efeito artificial de líquido/vidro.
    return remember(label) { mutableFloatStateOf(0.36f) }
}

/**
 * Superfície técnica de painel automotivo em aço escovado grafite escuro com baixo-relevo:
 * - Cavidade usinada chanfrada com sombras internas superiores/esquerdas e catchlight inferior/direito.
 * - Grade técnica horizontal/vertical fina e discreta para leitura rápida sem poluição visual.
 * - Eixos metálicos de precisão e micro-marcações de calibração ao longo da linha de base.
 */
internal fun DrawScope.drawSportInstrumentPlotBed(
    plotLeft: Float,
    plotTop: Float,
    plotRight: Float,
    plotBottom: Float,
    accentColor: Color = LiquidCyan,
    dashEffect: PathEffect? = null,
    showAxesLines: Boolean = true,
    showGrid: Boolean = true,
    cutPx: Float = 8.dp.toPx()
) {
    val w = size.width
    val h = size.height
    if (w <= 8f || h <= 8f) return

    // 1. Cavidade profunda em aço escovado grafite escuro chanfrado cobrindo o painel do gráfico
    drawMachinedRecessedCavity(
        topLeft = Offset.Zero,
        cavitySize = size,
        cutPx = cutPx,
        accentColor = accentColor,
        isFocused = false,
        accentIntensity = 0.22f
    )

    // 2. Reflexo metálico direcional muito sutil na zona superior-esquerda do leito escovado
    val safeLeft = plotLeft.coerceIn(4f, w - 4f)
    val safeRight = plotRight.coerceIn(safeLeft + 4f, w - 4f)
    val safeTop = plotTop.coerceIn(4f, h - 4f)
    val safeBottom = plotBottom.coerceIn(safeTop + 4f, h - 4f)
    val plotW = (safeRight - safeLeft).coerceAtLeast(1f)
    val plotH = (safeBottom - safeTop).coerceAtLeast(1f)

    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0x0CCAD8E8),
                0.45f to Color.Transparent,
                1.00f to Color(0x07A0B4C8)
            ),
            start = Offset(safeLeft, safeTop),
            end = Offset(safeRight, safeBottom)
        ),
        topLeft = Offset(safeLeft, safeTop),
        size = Size(plotW, plotH)
    )

    // 3. Grade técnica fina e discreta (25%, 50%, 75% horizontais + guias verticais sutis)
    if (showGrid && plotH >= 22f) {
        val horizontalLevels = if (plotH >= 64.dp.toPx()) floatArrayOf(0.25f, 0.50f, 0.75f) else floatArrayOf(0.50f)
        val gridStroke = 0.75.dp.toPx()
        for (level in horizontalLevels) {
            val gy = safeTop + plotH * level
            val isMid = abs(level - 0.50f) < 0.01f
            drawLine(
                color = if (isMid) Color(0x28DCE8F4) else Color(0x18C8D8E8),
                start = Offset(safeLeft, gy),
                end = Offset(safeRight, gy),
                strokeWidth = gridStroke,
                pathEffect = dashEffect
            )
            if (showAxesLines) {
                drawLine(
                    color = Color(0x52B8C8D8),
                    start = Offset((safeLeft - 2.5.dp.toPx()).coerceAtLeast(2f), gy),
                    end = Offset(safeLeft, gy),
                    strokeWidth = 0.85.dp.toPx()
                )
            }
        }

        // Divisões verticais ultrafinas de referência visual (não criam pontos de dados)
        if (showAxesLines && plotW >= 120.dp.toPx()) {
            val vDivs = 4
            for (i in 1 until vDivs) {
                val gx = safeLeft + plotW * (i / vDivs.toFloat())
                drawLine(
                    color = Color(0x12C4D4E4),
                    start = Offset(gx, safeTop),
                    end = Offset(gx, safeBottom),
                    strokeWidth = 0.65.dp.toPx()
                )
                drawLine(
                    color = Color(0x4CB0C2D4),
                    start = Offset(gx, safeBottom),
                    end = Offset(gx, (safeBottom + 2.4.dp.toPx()).coerceAtMost(h - 2f)),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }
    }

    // 4. Eixos metálicos de precisão e reflexo rasante sutil sobre a linha de base
    if (showAxesLines) {
        // Eixo Y esquerdo
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x389FB2C6),
                    Color(0x64C2D2E2),
                    Color(0x78D4E2F0)
                ),
                startY = safeTop,
                endY = safeBottom
            ),
            start = Offset(safeLeft, safeTop),
            end = Offset(safeLeft, safeBottom),
            strokeWidth = 1.05.dp.toPx()
        )
        // Eixo X base
        drawLine(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x78D4E2F0),
                    0.50f to Color(0x62C4D4E4),
                    1.00f to accentColor.copy(alpha = 0.42f)
                ),
                startX = safeLeft,
                endX = safeRight
            ),
            start = Offset(safeLeft, safeBottom),
            end = Offset(safeRight, safeBottom),
            strokeWidth = 1.15.dp.toPx()
        )
        // Micro-marcações nas extremidades do eixo X
        val tickBottom = (safeBottom + 2.5.dp.toPx()).coerceAtMost(h - 2f)
        drawLine(
            color = Color(0x66C4D4E4),
            start = Offset(safeLeft, safeBottom),
            end = Offset(safeLeft, tickBottom),
            strokeWidth = 0.9.dp.toPx()
        )
        drawLine(
            color = Color(0x66C4D4E4),
            start = Offset(safeRight, safeBottom),
            end = Offset(safeRight, tickBottom),
            strokeWidth = 0.9.dp.toPx()
        )
    } else {
        // Linha base técnica sutil para sparklines compactos
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x46B8C8D8),
                    accentColor.copy(alpha = 0.34f),
                    Color(0x46B8C8D8),
                    Color.Transparent
                ),
                startX = safeLeft,
                endX = safeRight
            ),
            start = Offset(safeLeft, safeBottom),
            end = Offset(safeRight, safeBottom),
            strokeWidth = 0.85.dp.toPx()
        )
    }
}

/**
 * Constrói uma curva cúbica de Hermite monótona (Fritsch-Carlson) passando exatamente por todas as
 * coordenadas reais fornecidas: continuidade suave C1, zero overshoot em picos/vales e fidelidade
 * matemática absoluta aos valores medidos.
 */
internal fun buildSmoothConduitPath(
    coords: List<Offset>,
    targetPath: Path,
    minY: Float,
    maxY: Float
) {
    targetPath.reset()
    if (coords.isEmpty()) return
    targetPath.moveTo(coords.first().x, coords.first().y)
    if (coords.size == 1) return
    if (coords.size == 2) {
        targetPath.lineTo(coords[1].x, coords[1].y)
        return
    }

    val n = coords.size
    val dx = FloatArray(n - 1) { i -> (coords[i + 1].x - coords[i].x).coerceAtLeast(1e-4f) }
    val secants = FloatArray(n - 1) { i -> (coords[i + 1].y - coords[i].y) / dx[i] }
    val tangents = FloatArray(n)

    tangents[0] = secants[0]
    tangents[n - 1] = secants[n - 2]

    for (i in 1 until n - 1) {
        val mPrev = secants[i - 1]
        val mNext = secants[i]
        if (mPrev * mNext <= 0f || abs(mPrev) < 1e-6f || abs(mNext) < 1e-6f) {
            tangents[i] = 0f
        } else {
            val w1 = 2f * dx[i] + dx[i - 1]
            val w2 = dx[i] + 2f * dx[i - 1]
            tangents[i] = (w1 + w2) / (w1 / mPrev + w2 / mNext)
        }
    }

    // Limitação de monotonicidade de Fritsch-Carlson (impede oscilações artificiais)
    for (i in 0 until n - 1) {
        val m = secants[i]
        if (abs(m) < 1e-6f) {
            tangents[i] = 0f
            tangents[i + 1] = 0f
        } else {
            val alpha = tangents[i] / m
            val beta = tangents[i + 1] / m
            val mag = hypot(alpha.toDouble(), beta.toDouble()).toFloat()
            if (mag > 3f) {
                val scale = 3f / mag
                tangents[i] = scale * alpha * m
                tangents[i + 1] = scale * beta * m
            }
        }
    }

    for (i in 0 until n - 1) {
        val p1 = coords[i]
        val p2 = coords[i + 1]
        val segDx = dx[i] / 3f
        val cp1x = p1.x + segDx
        val cp1y = (p1.y + tangents[i] * segDx).coerceIn(minY, maxY)
        val cp2x = p2.x - segDx
        val cp2y = (p2.y - tangents[i + 1] * segDx).coerceIn(minY, maxY)
        targetPath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
    }
}

/**
 * Desenha uma linha de telemetria automotiva esportiva de alta precisão:
 * - Espessura refinada e traço contínuo suave (zero aspecto tubular/vidro/neon exagerado).
 * - Sombra direcional sutil projetada sobre o aço escovado rebaixado.
 * - Iluminação difusa muito discreta na cor original da série.
 * - Contorno metálico inferior + núcleo nítido + filete superior ultrafino de precisão.
 */
internal fun DrawScope.drawVolumetricCrystalConduit(
    revealPath: Path,
    accentColor: Color,
    tubeWidthPx: Float,
    shimmerPhase: Float = 0.35f,
    liquidHighlight: Color = Autovex3DMath.lighten(accentColor, 0.36f),
    liquidDeep: Color = Autovex3DMath.darken(accentColor, 0.48f)
) {
    val lineW = tubeWidthPx.coerceIn(1.9.dp.toPx(), 3.4.dp.toPx())
    val coreW = lineW * 0.86f
    val highlightW = (lineW * 0.24f).coerceIn(0.55.dp.toPx(), 0.85.dp.toPx())

    // 1. Sombra direcional suave abaixo da curva para leitura de profundidade sobre o leito metálico
    translate(left = 0.5.dp.toPx(), top = (lineW * 0.62f).coerceIn(1.4.dp.toPx(), 2.3.dp.toPx())) {
        drawPath(
            path = revealPath,
            color = Color.Black.copy(alpha = 0.52f),
            style = Stroke(width = lineW * 1.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 2. Iluminação difusa muito discreta na cor original (duas passadas suaves sem estourar em neon)
    drawPath(
        path = revealPath,
        color = accentColor.copy(alpha = 0.08f),
        style = Stroke(width = lineW * 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = revealPath,
        color = accentColor.copy(alpha = 0.17f),
        style = Stroke(width = lineW * 1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 3. Base metálica escura garantindo contraste limpo entre a curva e a grade
    drawPath(
        path = revealPath,
        color = liquidDeep.copy(alpha = 0.88f),
        style = Stroke(width = lineW * 1.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 4. Traço principal refinado preservando fielmente a cor original com leve ganho luminoso direcional
    drawPath(
        path = revealPath,
        brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to Autovex3DMath.darken(accentColor, 0.08f),
                0.42f to accentColor,
                0.82f to Autovex3DMath.lighten(accentColor, 0.14f),
                1.00f to liquidHighlight
            )
        ),
        style = Stroke(width = coreW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 5. Micro-filete especular superior de precisão (sem efeito vítreo)
    translate(left = 0f, top = -lineW * 0.16f) {
        drawPath(
            path = revealPath,
            color = Color.White.copy(alpha = 0.40f),
            style = Stroke(width = highlightW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Desenha guia vertical técnica discreta e marcação de ancoragem na linha de base
 * para o ponto selecionado ou ponto mais recente.
 */
internal fun DrawScope.drawNodeFloorLightPillar(
    nodeCenter: Offset,
    floorY: Float,
    accentColor: Color,
    isHighlighted: Boolean = false
) {
    val dropH = (floorY - nodeCenter.y).coerceAtLeast(2f)
    if (dropH <= 3f) return
    val bright = Autovex3DMath.lighten(accentColor, 0.34f)

    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                bright.copy(alpha = if (isHighlighted) 0.44f else 0.18f),
                accentColor.copy(alpha = if (isHighlighted) 0.22f else 0.08f),
                accentColor.copy(alpha = if (isHighlighted) 0.06f else 0.0f)
            ),
            startY = nodeCenter.y,
            endY = floorY
        ),
        start = Offset(nodeCenter.x, nodeCenter.y + 3.dp.toPx()),
        end = Offset(nodeCenter.x, floorY),
        strokeWidth = if (isHighlighted) 0.95.dp.toPx() else 0.65.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Pequena marcação metálica de ancoragem sobre o eixo X
    val tickHalfW = if (isHighlighted) 4.2.dp.toPx() else 2.5.dp.toPx()
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                bright.copy(alpha = if (isHighlighted) 0.65f else 0.30f),
                Color.Transparent
            ),
            startX = nodeCenter.x - tickHalfW,
            endX = nodeCenter.x + tickHalfW
        ),
        start = Offset(nodeCenter.x - tickHalfW, floorY),
        end = Offset(nodeCenter.x + tickHalfW, floorY),
        strokeWidth = if (isHighlighted) 1.5.dp.toPx() else 1.0.dp.toPx(),
        cap = StrokeCap.Round
    )
}

/**
 * Desenha marcador de ponto de dado real com centro iluminado e contorno metálico usinado.
 * Quando `isLatest` ou `isHighlighted` estiver ativo, aplica um anel externo discreto de destaque.
 */
internal fun DrawScope.drawCrystalMeasurementNode(
    center: Offset,
    accentColor: Color,
    radius: Float,
    isHighlighted: Boolean = false,
    isLatest: Boolean = false
) {
    val bright = Autovex3DMath.lighten(accentColor, 0.46f)
    val deep = Autovex3DMath.darken(accentColor, 0.42f)
    val emphasized = isHighlighted || isLatest

    // 1. Sombra direcional sutil sob o marcador
    drawCircle(
        color = Color.Black.copy(alpha = 0.48f),
        radius = radius * 1.24f,
        center = Offset(center.x + 0.5.dp.toPx(), center.y + 1.0.dp.toPx())
    )

    // 2. Destaque discreto para ponto mais recente ou selecionado (halo difuso contido + anel fino)
    if (emphasized) {
        val glowRadius = radius * if (isHighlighted) 2.45f else 2.15f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (isHighlighted) 0.30f else 0.22f),
                    accentColor.copy(alpha = if (isHighlighted) 0.10f else 0.06f),
                    Color.Transparent
                ),
                center = center,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = center
        )
        // Anel metálico/cromático externo fino evidenciando o ponto mais recente sem neon exagerado
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xCCEAF2FA),
                    accentColor.copy(alpha = if (isHighlighted) 0.72f else 0.52f),
                    accentColor.copy(alpha = 0.22f)
                ),
                start = Offset(center.x - radius * 1.7f, center.y - radius * 1.7f),
                end = Offset(center.x + radius * 1.7f, center.y + radius * 1.7f)
            ),
            radius = radius * if (isHighlighted) 1.78f else 1.62f,
            center = center,
            style = Stroke(width = if (isHighlighted) 1.05.dp.toPx() else 0.85.dp.toPx())
        )
    }

    // 3. Base grafite escura de contraste ao redor do marcador
    drawCircle(
        color = Color(0xFF0A0E14),
        radius = radius * 1.26f,
        center = center
    )

    // 4. Contorno metálico usinado (chanfro iluminado superior-esquerdo -> sombra inferior-direita)
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                if (emphasized) Color(0xFFF4F9FF) else Color(0xFFDCE8F4),
                Color(0xFF8C9CAE),
                Color(0xFF2B3543)
            ),
            start = Offset(center.x - radius * 1.15f, center.y - radius * 1.15f),
            end = Offset(center.x + radius * 1.15f, center.y + radius * 1.15f)
        ),
        radius = radius * 1.18f,
        center = center,
        style = Stroke(width = (radius * 0.30f).coerceIn(0.9.dp.toPx(), 1.35.dp.toPx()))
    )

    // 5. Centro iluminado na cor original da série
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                bright,
                accentColor,
                deep
            ),
            center = Offset(center.x - radius * 0.18f, center.y - radius * 0.20f),
            radius = radius * 0.96f
        ),
        radius = radius * 0.82f,
        center = center
    )

    // 6. Micro-ponto central luminoso
    drawCircle(
        color = Color.White.copy(alpha = if (emphasized) 0.95f else 0.82f),
        radius = (radius * 0.26f).coerceAtLeast(0.75f),
        center = Offset(center.x - radius * 0.16f, center.y - radius * 0.18f)
    )
}

/**
 * Desenha uma barra vertical em metal anodizado inserida em canaleta rebaixada de aço escuro.
 * Sem alocação de Path por barra para máxima fluidez no Moto E20.
 */
internal fun DrawScope.drawVerticalCrystalCapsule(
    left: Float,
    tubeTop: Float,
    width: Float,
    tubeBottom: Float,
    fillFraction: Float,
    color: Color,
    isHighlighted: Boolean = false,
    showGraduations: Boolean = false,
    shimmerPhase: Float = 0.35f
) {
    val totalH = (tubeBottom - tubeTop).coerceAtLeast(8f)
    val safeW = width.coerceAtLeast(7f)
    val radius = (safeW * 0.18f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
    val cr = CornerRadius(radius, radius)

    val bright = Autovex3DMath.lighten(color, 0.36f)
    val deep = Autovex3DMath.darken(color, 0.46f)

    // 1. Reflexo discreto na base quando destacada
    if (isHighlighted) {
        drawRoundRect(
            color = color.copy(alpha = 0.14f),
            topLeft = Offset(left - 1.5.dp.toPx(), tubeTop - 1.5.dp.toPx()),
            size = Size(safeW + 3.dp.toPx(), totalH + 3.dp.toPx()),
            cornerRadius = CornerRadius(radius + 1.5.dp.toPx(), radius + 1.5.dp.toPx())
        )
    }

    // 2. Canaleta rebaixada em aço grafite escuro usinado
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF04060A),
                Color(0xFF0A0F16),
                Color(0xFF111822)
            ),
            startX = left,
            endX = left + safeW
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr
    )

    val wallPad = (safeW * 0.10f).coerceIn(1.0f, 2.0f)
    val innerLeft = left + wallPad
    val innerTop = tubeTop + wallPad
    val innerW = (safeW - wallPad * 2f).coerceAtLeast(3f)
    val innerH = (totalH - wallPad * 2f).coerceAtLeast(4f)
    val innerR = (radius - wallPad * 0.4f).coerceAtLeast(1.0f)
    val innerCr = CornerRadius(innerR, innerR)

    // 3. Barra metálica anodizada proporcional ao valor real
    val clampedFill = fillFraction.coerceIn(0f, 1f)
    if (clampedFill > 0.01f) {
        val barH = (innerH * clampedFill).coerceAtLeast(innerW * 0.34f).coerceAtMost(innerH)
        val barTopY = innerTop + innerH - barH

        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to bright,
                    0.26f to color,
                    0.82f to Autovex3DMath.darken(color, 0.24f),
                    1.00f to deep
                ),
                startY = barTopY,
                endY = innerTop + innerH
            ),
            topLeft = Offset(innerLeft, barTopY),
            size = Size(innerW, barH),
            cornerRadius = innerCr
        )

        // Modelagem metálica lateral (iluminação esquerda -> sombra direita controlada)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.22f),
                    0.30f to Color.White.copy(alpha = 0.07f),
                    0.68f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.38f)
                ),
                startX = innerLeft,
                endX = innerLeft + innerW
            ),
            topLeft = Offset(innerLeft, barTopY),
            size = Size(innerW, barH),
            cornerRadius = innerCr
        )

        // Borda superior chanfrada metálica iluminada no topo da barra
        drawLine(
            color = Color.White.copy(alpha = if (isHighlighted) 0.90f else 0.72f),
            start = Offset(innerLeft + innerR * 0.5f, barTopY + 0.7.dp.toPx()),
            end = Offset(innerLeft + innerW - innerR * 0.5f, barTopY + 0.7.dp.toPx()),
            strokeWidth = 1.15.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 4. Micro-marcações gravadas no canal de telemetria
    if (showGraduations && totalH >= 48f && safeW >= 12f) {
        val ticks = 3
        for (t in 1..ticks) {
            val ty = tubeTop + totalH * (t / (ticks + 1f))
            drawLine(
                color = Color(0x36C8D6E6),
                start = Offset(left + safeW * 0.64f, ty),
                end = Offset(left + safeW - wallPad * 0.8f, ty),
                strokeWidth = 0.85f,
                cap = StrokeCap.Round
            )
        }
    }

    // 5. Bisel usinado da canaleta (sombra superior/esquerda -> catchlight metálico inferior/direita)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF030508),
                color.copy(alpha = if (isHighlighted) 0.62f else 0.24f),
                Color(0x6BA8B8C8)
            ),
            start = Offset(left, tubeTop),
            end = Offset(left + safeW, tubeBottom)
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr,
        style = Stroke(width = if (isHighlighted) 1.25f else 0.95f)
    )
}

/**
 * Desenha uma coluna empilhada metálica anodizada dentro de canaleta rebaixada em aço escuro.
 */
internal fun DrawScope.drawStackedCrystalCapsule(
    left: Float,
    tubeTop: Float,
    width: Float,
    tubeBottom: Float,
    segments: List<Pair<Double, Color>>,
    maxTotal: Double,
    revealScale: Float,
    shimmerPhase: Float = 0.35f
) {
    val activeSegments = segments.filter { it.first > 0.0 }
    val totalH = (tubeBottom - tubeTop).coerceAtLeast(8f)
    val safeW = width.coerceAtLeast(8f)
    val radius = (safeW * 0.18f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
    val cr = CornerRadius(radius, radius)

    val baseTint = activeSegments.lastOrNull()?.second ?: Color(0xFF8CA6C8)
    // Canaleta rebaixada em grafite escuro usinado
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF04060A),
                Color(0xFF0A0F16),
                Color(0xFF111822)
            ),
            startX = left,
            endX = left + safeW
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr
    )

    val wallPad = (safeW * 0.10f).coerceIn(1.0f, 2.0f)
    val innerLeft = left + wallPad
    val innerTop = tubeTop + wallPad
    val innerW = (safeW - wallPad * 2f).coerceAtLeast(3f)
    val innerH = (totalH - wallPad * 2f).coerceAtLeast(4f)
    val innerR = (radius - wallPad * 0.4f).coerceAtLeast(1.0f)
    val innerPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(innerLeft, innerTop, innerLeft + innerW, innerTop + innerH),
                cornerRadius = CornerRadius(innerR, innerR)
            )
        )
    }

    if (activeSegments.isNotEmpty() && maxTotal > 0.0) {
        clipPath(innerPath) {
            var currentBottom = innerTop + innerH

            activeSegments.forEachIndexed { idx, (amount, segColor) ->
                val segH = (innerH * (amount / maxTotal).toFloat() * revealScale).coerceAtLeast(3f)
                val segTop = (currentBottom - segH).coerceAtLeast(innerTop)
                val bright = Autovex3DMath.lighten(segColor, 0.34f)
                val deep = Autovex3DMath.darken(segColor, 0.42f)

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(bright, segColor, deep),
                        startY = segTop,
                        endY = currentBottom
                    ),
                    topLeft = Offset(innerLeft, segTop),
                    size = Size(innerW, (currentBottom - segTop).coerceAtLeast(1f))
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.White.copy(alpha = 0.20f),
                            0.32f to Color.White.copy(alpha = 0.06f),
                            0.68f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.38f)
                        ),
                        startX = innerLeft,
                        endX = innerLeft + innerW
                    ),
                    topLeft = Offset(innerLeft, segTop),
                    size = Size(innerW, (currentBottom - segTop).coerceAtLeast(1f))
                )

                drawLine(
                    color = Color.White.copy(alpha = if (idx == activeSegments.lastIndex) 0.78f else 0.44f),
                    start = Offset(innerLeft, segTop + 0.5f),
                    end = Offset(innerLeft + innerW, segTop + 0.5f),
                    strokeWidth = if (idx == activeSegments.lastIndex) 1.15.dp.toPx() else 0.85f
                )
                currentBottom = segTop
            }
        }
    }

    val topTint = activeSegments.lastOrNull()?.second ?: baseTint
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF030508),
                topTint.copy(alpha = 0.34f),
                Color(0x6BA8B8C8)
            ),
            start = Offset(left, tubeTop),
            end = Offset(left + safeW, tubeBottom)
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr,
        style = Stroke(width = 0.95f)
    )
}

/**
 * Desenha barra horizontal metálica anodizada em canaleta rebaixada de aço grafite escuro.
 * Sem alocação de Path por item para desempenho suave no Moto E20.
 */
internal fun DrawScope.drawHorizontalCrystalTube(
    topLeft: Offset,
    tubeSize: Size,
    fillFraction: Float,
    color: Color,
    isHighlighted: Boolean = false,
    shimmerPhase: Float = 0.35f
) {
    val w = tubeSize.width.coerceAtLeast(12f)
    val h = tubeSize.height.coerceAtLeast(6f)
    val r = (h * 0.24f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
    val cr = CornerRadius(r, r)
    val bright = Autovex3DMath.lighten(color, 0.36f)
    val deep = Autovex3DMath.darken(color, 0.44f)

    // 1. Canaleta horizontal rebaixada em grafite escuro usinado
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF04060A),
                Color(0xFF0A0F16),
                Color(0xFF111822)
            ),
            startY = topLeft.y,
            endY = topLeft.y + h
        ),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = cr
    )

    val wallPad = (h * 0.14f).coerceIn(1.0f, 1.9f)
    val innerX = topLeft.x + wallPad
    val innerY = topLeft.y + wallPad
    val innerW = (w - wallPad * 2f).coerceAtLeast(4f)
    val innerH = (h - wallPad * 2f).coerceAtLeast(3f)
    val innerR = (r - wallPad * 0.4f).coerceAtLeast(1.0f)
    val innerCr = CornerRadius(innerR, innerR)

    // 2. Barra metálica anodizada proporcional ao valor real
    val clamped = fillFraction.coerceIn(0f, 1f)
    if (clamped > 0.005f) {
        val fillW = (innerW * clamped).coerceAtLeast(innerH).coerceAtMost(innerW)

        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to bright,
                    0.32f to color,
                    0.82f to Autovex3DMath.darken(color, 0.22f),
                    1.00f to deep
                ),
                startY = innerY,
                endY = innerY + innerH
            ),
            topLeft = Offset(innerX, innerY),
            size = Size(fillW, innerH),
            cornerRadius = innerCr
        )

        // Filete superior metálico de precisão
        if (fillW > innerR * 1.4f) {
            drawLine(
                color = Color.White.copy(alpha = if (isHighlighted) 0.62f else 0.44f),
                start = Offset(innerX + innerR * 0.5f, innerY + 0.6.dp.toPx()),
                end = Offset(innerX + fillW - innerR * 0.5f, innerY + 0.6.dp.toPx()),
                strokeWidth = 0.85.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Ponta direita usinada iluminada
        drawLine(
            color = Color.White.copy(alpha = if (isHighlighted) 0.78f else 0.52f),
            start = Offset(innerX + fillW - 0.7.dp.toPx(), innerY + innerH * 0.20f),
            end = Offset(innerX + fillW - 0.7.dp.toPx(), innerY + innerH * 0.80f),
            strokeWidth = 1.0.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 3. Bisel da canaleta (sombra topo/esquerda + catchlight metálico inferior/direita)
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF030508),
                color.copy(alpha = if (isHighlighted) 0.58f else 0.24f),
                Color(0x6BA8B8C8)
            ),
            start = topLeft,
            end = Offset(topLeft.x + w, topLeft.y + h)
        ),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = cr,
        style = Stroke(width = if (isHighlighted) 1.2f else 0.95f)
    )
}

/**
 * Componente público reutilizável: Barra horizontal metálica anodizada em canaleta rebaixada.
 */
@Composable
fun CrystalLiquidTube(
    fraction: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
    isHighlighted: Boolean = false,
    revealKey: Any? = fraction,
    testTag: String? = null
) {
    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = revealKey,
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("crystal_tube_shimmer")
    val target = fraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 4.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        val tubeH = (size.height - 4.dp.toPx()).coerceAtLeast(6f)
        val animatedFill = if (motionEnabled) target * reveal else target
        drawHorizontalCrystalTube(
            topLeft = Offset(0f, 1.dp.toPx()),
            tubeSize = Size(size.width, tubeH),
            fillFraction = animatedFill,
            color = accentColor,
            isHighlighted = isHighlighted,
            shimmerPhase = shimmer.value
        )
    }
}

/**
 * Componente público reutilizável: Gráfico compacto de tendência esportiva em aço escovado
 * rebaixado, curva suave de precisão, degradê progressivo abaixo da linha e destaque discreto
 * no ponto mais recente.
 */
@Composable
fun CrystalTrendGraph(
    values: List<Double>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    liquidHighlight: Color = Autovex3DMath.lighten(accentColor, 0.36f),
    liquidDeep: Color = Autovex3DMath.darken(accentColor, 0.46f),
    testTag: String? = null
) {
    val sanitized = remember(values) { values.filter { it.isFinite() } }
    if (sanitized.size < 2) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = sanitized.joinToString(",") { it.toString() },
        durationMs = AutovexMotionTokens.LINE_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("crystal_trend_shimmer")
    val minVal = remember(sanitized) { sanitized.minOf { it } }
    val maxVal = remember(sanitized) { sanitized.maxOf { it } }
    val range = maxVal - minVal

    val conduitPath = remember { Path() }
    val fillPath = remember { Path() }
    val revealPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas

        val lineW = 2.3.dp.toPx()
        val padX = 9.dp.toPx()
        val padTop = 8.dp.toPx()
        val floorY = h - 7.dp.toPx()
        val padBottom = (h - floorY + 4.dp.toPx()).coerceAtLeast(10.dp.toPx())
        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

        // Cavidade técnica em aço escovado escuro com grade fina e linha base
        drawSportInstrumentPlotBed(
            plotLeft = padX * 0.7f,
            plotTop = padTop * 0.8f,
            plotRight = w - padX * 0.7f,
            plotBottom = floorY,
            accentColor = accentColor,
            dashEffect = dashEffect,
            showAxesLines = false,
            showGrid = true,
            cutPx = 7.dp.toPx()
        )

        val coords = sanitized.mapIndexed { idx, v ->
            val x = padX + (idx.toFloat() / (sanitized.size - 1).toFloat()) * usableW
            val norm = if (range > 1e-9) ((v - minVal) / range).toFloat() else 0.5f
            val y = padTop + (1f - norm) * usableH
            Offset(x, y)
        }

        buildSmoothConduitPath(coords, conduitPath, minY = padTop, maxY = h - padBottom)

        // Degradê suave abaixo da curva desaparecendo progressivamente em direção à base
        fillPath.reset()
        fillPath.addPath(conduitPath)
        fillPath.lineTo(coords.last().x, floorY)
        fillPath.lineTo(coords.first().x, floorY)
        fillPath.close()

        val effectiveReveal = if (motionEnabled) reveal else 1f
        val clipRight = padX + usableW * effectiveReveal
        val topCurveY = coords.minOf { it.y }.coerceAtMost(floorY - 4f)

        clipRect(
            left = 0f,
            top = 0f,
            right = clipRight.coerceAtMost(w),
            bottom = h
        ) {
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to accentColor.copy(alpha = 0.28f),
                        0.38f to accentColor.copy(alpha = 0.13f),
                        0.76f to accentColor.copy(alpha = 0.04f),
                        1.00f to Color.Transparent
                    ),
                    startY = topCurveY,
                    endY = floorY
                )
            )
        }

        // Guia vertical discreta no ponto mais recente
        val lastCoord = coords.last()
        if (!motionEnabled || effectiveReveal >= 0.96f) {
            drawNodeFloorLightPillar(
                nodeCenter = lastCoord,
                floorY = floorY,
                accentColor = accentColor,
                isHighlighted = true
            )
        }

        pathMeasure.setPath(conduitPath, false)
        val totalLen = pathMeasure.length
        if (totalLen > 0f) {
            revealPath.reset()
            pathMeasure.getSegment(0f, (totalLen * effectiveReveal).coerceAtLeast(0.5f), revealPath, true)
            drawVolumetricCrystalConduit(
                revealPath = revealPath,
                accentColor = accentColor,
                tubeWidthPx = lineW,
                shimmerPhase = shimmer.value,
                liquidHighlight = liquidHighlight,
                liquidDeep = liquidDeep
            )
        }

        // Marcadores metálicos com centro iluminado sobre os pontos reais (sem criar pontos artificiais)
        val step = if (coords.size > 10) (coords.size / 6).coerceAtLeast(1) else 1
        coords.forEachIndexed { idx, pt ->
            val showNode = idx == 0 || idx == coords.lastIndex || idx % step == 0
            if (showNode) {
                val threshold = idx.toFloat() / (coords.size - 1).coerceAtLeast(1)
                val nodeScale = if (!motionEnabled || effectiveReveal >= 0.99f) 1f else {
                    ((effectiveReveal - threshold) / 0.16f).coerceIn(0f, 1f)
                }
                if (nodeScale > 0.1f) {
                    val isEnd = idx == coords.lastIndex
                    drawCrystalMeasurementNode(
                        center = pt,
                        accentColor = accentColor,
                        radius = (if (isEnd) 2.9.dp.toPx() else 2.1.dp.toPx()) * nodeScale,
                        isHighlighted = false,
                        isLatest = isEnd
                    )
                }
            }
        }
    }
}

/**
 * Componente público reutilizável: Gráfico de barras metálicas em canaletas rebaixadas
 * integrado a superfície de aço escovado escuro.
 */
@Composable
fun CrystalBarChart(
    values: List<Double>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 68.dp,
    testTag: String? = null
) {
    val sanitized = remember(values) { values.filter { it.isFinite() && it >= 0.0 } }
    if (sanitized.isEmpty()) return

    val motionEnabled = LocalMotionEnabled.current
    val reveal = rememberChartRevealProgress(
        revealKey = sanitized.joinToString(",") { it.toString() },
        durationMs = AutovexMotionTokens.BAR_CHART_DURATION_MS
    )
    val shimmer = rememberLiquidShimmerPhase("crystal_bar_shimmer")
    val maxVal = remember(sanitized) { sanitized.maxOf { it }.coerceAtLeast(1.0) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas

        val padX = 8.dp.toPx()
        val padTop = 6.dp.toPx()
        val padBottom = 7.dp.toPx()

        // Cavidade de aço escovado escuro com grade discreta e linha de base
        drawSportInstrumentPlotBed(
            plotLeft = padX * 0.75f,
            plotTop = padTop,
            plotRight = w - padX * 0.75f,
            plotBottom = h - padBottom + 1.dp.toPx(),
            accentColor = accentColor,
            dashEffect = dashEffect,
            showAxesLines = false,
            showGrid = true,
            cutPx = 7.dp.toPx()
        )

        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val count = sanitized.size.coerceAtLeast(1)
        val slotW = usableW / count.toFloat()
        val capsuleW = (slotW * 0.62f).coerceIn(8.5.dp.toPx(), 20.dp.toPx())

        sanitized.forEachIndexed { idx, v ->
            val targetFraction = (v / maxVal).toFloat().coerceIn(0.10f, 1f)
            val anim = if (motionEnabled) {
                val g = reveal.coerceIn(0f, 1f)
                val perDelay = if (count <= 1) 0f else (0.36f / (count - 1)).coerceAtMost(0.06f)
                val start = idx * perDelay
                val local = ((g - start) / (1f - start).coerceAtLeast(0.35f)).coerceIn(0f, 1f)
                val eased = 1f - (1f - local) * (1f - local)
                (eased + sin(local * PI).toFloat() * 0.03f).coerceIn(0f, 1f)
            } else 1f

            val left = padX + idx * slotW + (slotW - capsuleW) * 0.5f
            drawVerticalCrystalCapsule(
                left = left,
                tubeTop = padTop,
                width = capsuleW,
                tubeBottom = h - padBottom,
                fillFraction = targetFraction * anim,
                color = accentColor,
                isHighlighted = idx == sanitized.lastIndex,
                showGraduations = false,
                shimmerPhase = (shimmer.value + idx * 0.11f) % 1f
            )
        }
    }
}
