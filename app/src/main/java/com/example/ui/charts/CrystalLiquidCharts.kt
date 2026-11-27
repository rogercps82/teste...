package com.example.ui.charts

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.components.Autovex3DMath
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalMotionEnabled
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Motor volumétrico 3D de Cristal + Líquido Luminoso do AUTOVEX 2.0:
 * - Substitui linhas finas por condutos espessos de vidro transparente preenchidos com líquido luminoso.
 * - Substitui barras retangulares opacas por cápsulas cilíndricas verticais de cristal transparente
 *   com líquido proporcional, menisco elíptico 3D e reflexo especular sobreposto ao vidro.
 * - Fornece tubos horizontais de cristal (`CrystalLiquidTube`), gráficos de tendência volumétricos
 *   (`CrystalTrendGraph`) e gráficos de cápsulas verticais (`CrystalBarChart`).
 */

@Composable
internal fun rememberLiquidShimmerPhase(label: String): State<Float> {
    val motionActive = LocalMotionEnabled.current && rememberLifecycleActive()
    val staticPhase = remember { mutableFloatStateOf(0.32f) }
    return if (motionActive) {
        val transition = rememberInfiniteTransition(label = label)
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "${label}_phase"
        )
    } else {
        staticPhase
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
 * Desenha uma curva cristalina refinada de precisão automotiva:
 * perfil translúcido elegante (sem aspecto grosseiro de mangueira neon), com sombra suave de
 * profundidade, halo luminoso controlado, corpo vítreo translúcido, núcleo de luminosidade fluida
 * e reflexo especular fino na faceta superior do cristal.
 */
internal fun DrawScope.drawVolumetricCrystalConduit(
    revealPath: Path,
    accentColor: Color,
    tubeWidthPx: Float,
    shimmerPhase: Float = 0.35f,
    liquidHighlight: Color = Autovex3DMath.lighten(accentColor, 0.50f),
    liquidDeep: Color = Autovex3DMath.darken(accentColor, 0.44f)
) {
    val safeTubeW = tubeWidthPx.coerceAtLeast(3.0.dp.toPx())
    val liquidCoreW = safeTubeW * 0.68f
    val specularW = (safeTubeW * 0.22f).coerceIn(0.85.dp.toPx(), 1.35.dp.toPx())
    val bottomRimW = (safeTubeW * 0.16f).coerceIn(0.65.dp.toPx(), 1.05.dp.toPx())

    // 1. Sombra suave projetada imediatamente abaixo da curva para profundidade moderada
    translate(left = 0.5f, top = safeTubeW * 0.44f) {
        drawPath(
            path = revealPath,
            color = Color.Black.copy(alpha = 0.34f),
            style = Stroke(width = safeTubeW * 0.96f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 2. Halo luminoso controlado (sem excesso neon)
    drawPath(
        path = revealPath,
        color = accentColor.copy(alpha = 0.12f),
        style = Stroke(width = safeTubeW * 1.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path = revealPath,
        color = accentColor.copy(alpha = 0.22f),
        style = Stroke(width = safeTubeW * 1.38f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 3. Invólucro translúcido de cristal lapidado
    drawPath(
        path = revealPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.54f),
                liquidHighlight.copy(alpha = 0.38f),
                blendDarkCrystalTint(accentColor, mix = 0.22f, alpha = 0.62f),
                liquidDeep.copy(alpha = 0.72f)
            )
        ),
        style = Stroke(width = safeTubeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 4. Núcleo fluido luminoso com gradiente interno suave e pulso sutil
    val shimmerCenter = (shimmerPhase * 1.3f - 0.15f).coerceIn(0f, 1f)
    val stopA = (shimmerCenter - 0.22f).coerceIn(0f, 1f)
    val stopB = shimmerCenter.coerceIn(stopA, 1f)
    val stopC = (shimmerCenter + 0.22f).coerceIn(stopB, 1f)

    drawPath(
        path = revealPath,
        brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.0f to accentColor.copy(alpha = 0.92f),
                stopA to accentColor,
                stopB to liquidHighlight,
                stopC to accentColor,
                1.0f to Autovex3DMath.lighten(accentColor, 0.22f)
            )
        ),
        style = Stroke(width = liquidCoreW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 5. Reflexo especular fino e preciso na faceta superior do vidro cristalino
    translate(left = 0f, top = -safeTubeW * 0.24f) {
        drawPath(
            path = revealPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.88f),
                    Color.White.copy(alpha = 0.56f)
                )
            ),
            style = Stroke(width = specularW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 6. Borda inferior refratada sutil
    translate(left = 0f, top = safeTubeW * 0.26f) {
        drawPath(
            path = revealPath,
            color = liquidHighlight.copy(alpha = 0.36f),
            style = Stroke(width = bottomRimW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Desenha guia vertical sutil de luz e discreto reflexo no piso sob um marcador em destaque.
 */
internal fun DrawScope.drawNodeFloorLightPillar(
    nodeCenter: Offset,
    floorY: Float,
    accentColor: Color,
    isHighlighted: Boolean = false
) {
    val dropH = (floorY - nodeCenter.y).coerceAtLeast(2f)
    if (dropH <= 3f) return
    val bright = Autovex3DMath.lighten(accentColor, 0.44f)

    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                bright.copy(alpha = if (isHighlighted) 0.42f else 0.16f),
                accentColor.copy(alpha = if (isHighlighted) 0.18f else 0.06f),
                Color.Transparent
            ),
            startY = nodeCenter.y,
            endY = floorY
        ),
        start = Offset(nodeCenter.x, nodeCenter.y + 2.dp.toPx()),
        end = Offset(nodeCenter.x, floorY),
        strokeWidth = if (isHighlighted) 1.15.dp.toPx() else 0.7.dp.toPx(),
        cap = StrokeCap.Round
    )

    val poolW = if (isHighlighted) 13.dp.toPx() else 7.dp.toPx()
    val poolH = if (isHighlighted) 3.0.dp.toPx() else 1.8.dp.toPx()
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                bright.copy(alpha = if (isHighlighted) 0.46f else 0.22f),
                accentColor.copy(alpha = if (isHighlighted) 0.18f else 0.08f),
                Color.Transparent
            ),
            center = Offset(nodeCenter.x, floorY),
            radius = poolW * 0.58f
        ),
        topLeft = Offset(nodeCenter.x - poolW * 0.5f, floorY - poolH * 0.5f),
        size = Size(poolW, poolH)
    )
}

/**
 * Desenha marcador cristalino proporcional de precisão posicionado exatamente sobre o dado real.
 */
internal fun DrawScope.drawCrystalMeasurementNode(
    center: Offset,
    accentColor: Color,
    radius: Float,
    isHighlighted: Boolean = false
) {
    val bright = Autovex3DMath.lighten(accentColor, 0.48f)
    val deep = Autovex3DMath.darken(accentColor, 0.48f)

    // Sombra suave sob o marcador
    drawCircle(
        color = Color.Black.copy(alpha = 0.38f),
        radius = radius * 1.18f,
        center = Offset(center.x + 0.6f, center.y + 1.2f)
    )

    // Halo discreto quando selecionado/ativo
    if (isHighlighted) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.36f),
                    accentColor.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 2.15f
            ),
            radius = radius * 2.15f,
            center = center
        )
    }

    // Aro cristalino translúcido de precisão
    drawCircle(
        color = blendDarkCrystalTint(accentColor, mix = 0.14f, alpha = 0.88f),
        radius = radius * 1.16f,
        center = center
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isHighlighted) 0.94f else 0.78f),
                bright.copy(alpha = 0.72f),
                accentColor.copy(alpha = 0.48f)
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius)
        ),
        radius = radius * 1.16f,
        center = center,
        style = Stroke(width = (radius * 0.24f).coerceIn(0.85.dp.toPx(), 1.35.dp.toPx()))
    )

    // Núcleo vítreo iluminado
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                bright,
                accentColor,
                deep
            ),
            center = Offset(center.x - radius * 0.24f, center.y - radius * 0.26f),
            radius = radius * 1.04f
        ),
        radius = radius * 0.86f,
        center = center
    )

    // Ponto especular fino
    drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = (radius * 0.28f).coerceAtLeast(0.75f),
        center = Offset(center.x - radius * 0.28f, center.y - radius * 0.30f)
    )
}

/**
 * Desenha uma cápsula cilíndrica vertical de vidro cristalino 3D com preenchimento líquido proporcional:
 * - Invólucro de vidro transparente ocupando 100% da altura (`tubeTop..tubeBottom`)
 * - Líquido luminoso proporcional interno (`fillFraction`) com gradiente cilíndrico e profundidade
 * - Menisco elíptico 3D iluminado na superfície superior do líquido
 * - Reflexo especular vertical de vidro sobreposto sobre todo o cilindro (vazio e preenchido)
 * - Aro cristalino lapidado e tampas superior/inferior do cilindro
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
    val radius = (safeW * 0.48f).coerceAtMost(totalH * 0.35f)
    val cr = CornerRadius(radius, radius)

    val bright = Autovex3DMath.lighten(color, 0.46f)
    val deep = Autovex3DMath.darken(color, 0.50f)

    // 1. Sombra 3D + pedestal elíptico luminoso na base da cápsula cilíndrica
    val pedestalH = (safeW * 0.30f).coerceIn(3f, 6.5f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.44f), Color.Transparent),
            center = Offset(left + safeW * 0.52f, tubeBottom + 1.6f),
            radius = safeW * 0.70f
        ),
        topLeft = Offset(left - safeW * 0.14f, tubeBottom - pedestalH * 0.30f),
        size = Size(safeW * 1.28f, pedestalH)
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                bright.copy(alpha = if (isHighlighted) 0.38f else 0.18f),
                color.copy(alpha = if (isHighlighted) 0.18f else 0.08f),
                Color.Transparent
            ),
            center = Offset(left + safeW * 0.5f, tubeBottom),
            radius = safeW * 0.64f
        ),
        topLeft = Offset(left - safeW * 0.10f, tubeBottom - pedestalH * 0.40f),
        size = Size(safeW * 1.20f, pedestalH * 0.78f)
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(left + 1.5f, tubeTop + 1.5f),
        size = Size(safeW, totalH),
        cornerRadius = cr
    )

    // Halo externo discreto quando selecionada ou em destaque
    if (isHighlighted) {
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    bright.copy(alpha = 0.20f),
                    color.copy(alpha = 0.26f),
                    color.copy(alpha = 0.08f)
                ),
                startY = tubeTop - 2.5f,
                endY = tubeBottom + 2.5f
            ),
            topLeft = Offset(left - 2.5f, tubeTop - 2.5f),
            size = Size(safeW + 5f, totalH + 5f),
            cornerRadius = CornerRadius(radius + 2.5f, radius + 2.5f)
        )
    }

    // 2. Invólucro cilíndrico transparente de vidro cristalino (tingido dinamicamente pela cor do dado)
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to blendDarkCrystalTint(color, mix = 0.18f, alpha = 0.72f),
                0.22f to blendDarkCrystalTint(color, mix = 0.26f, alpha = 0.38f),
                0.52f to blendDarkCrystalTint(color, mix = 0.10f, alpha = 0.28f),
                0.82f to blendDarkCrystalTint(color, mix = 0.22f, alpha = 0.44f),
                1.00f to blendDarkCrystalTint(color, mix = 0.12f, alpha = 0.78f)
            ),
            startX = left,
            endX = left + safeW
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr
    )

    // Recorte interno da cavidade do vidro (parede visível ao redor do líquido)
    val wallPad = (safeW * 0.12f).coerceIn(1.4f, 3.0f)
    val innerLeft = left + wallPad
    val innerTop = tubeTop + wallPad
    val innerW = (safeW - wallPad * 2f).coerceAtLeast(3f)
    val innerH = (totalH - wallPad * 2f).coerceAtLeast(4f)
    val innerR = (radius - wallPad * 0.7f).coerceAtLeast(2f)
    val innerPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(innerLeft, innerTop, innerLeft + innerW, innerTop + innerH),
                cornerRadius = CornerRadius(innerR, innerR)
            )
        )
    }

    // 3. Preenchimento líquido proporcional interno + micro-bolhas + menisco elíptico 3D
    val clampedFill = fillFraction.coerceIn(0f, 1f)
    if (clampedFill > 0.01f) {
        val liquidH = (innerH * clampedFill).coerceAtLeast(innerW * 0.45f).coerceAtMost(innerH)
        val liquidTopY = innerTop + innerH - liquidH
        val meniscusH = (innerW * 0.38f).coerceIn(3.5f, 8.0f)

        // Brilho suave do líquido projetado para fora da parede da cápsula
        drawRoundRect(
            color = color.copy(alpha = 0.26f),
            topLeft = Offset(left - 2.5f, liquidTopY - 2f),
            size = Size(safeW + 5f, (tubeBottom - liquidTopY + 3f).coerceAtLeast(4f)),
            cornerRadius = CornerRadius(radius + 2f, radius + 2f)
        )

        clipPath(innerPath) {
            // Corpo líquido vertical com gradiente de luminosidade
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bright, color, deep),
                    startY = liquidTopY,
                    endY = innerTop + innerH
                ),
                topLeft = Offset(innerLeft, liquidTopY),
                size = Size(innerW, liquidH + 2f)
            )

            // Modelagem cilíndrica horizontal do líquido (escuro nas bordas laterais, luminoso no centro)
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to deep.copy(alpha = 0.62f),
                        0.28f to Color.White.copy(alpha = 0.32f),
                        0.55f to Color.Transparent,
                        0.82f to color.copy(alpha = 0.18f),
                        1.00f to Color.Black.copy(alpha = 0.52f)
                    ),
                    startX = innerLeft,
                    endX = innerLeft + innerW
                ),
                topLeft = Offset(innerLeft, liquidTopY),
                size = Size(innerW, liquidH + 2f)
            )

            // Brilho sutil ascendente dentro do líquido (sem alterar nível real)
            val shimmerY = innerTop + innerH - liquidH * ((shimmerPhase * 0.78f + 0.12f) % 1f)
            val shimmerBandH = (liquidH * 0.28f).coerceIn(4f, 18f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    startY = shimmerY - shimmerBandH * 0.5f,
                    endY = shimmerY + shimmerBandH * 0.5f
                ),
                topLeft = Offset(innerLeft, (shimmerY - shimmerBandH * 0.5f).coerceAtLeast(liquidTopY)),
                size = Size(innerW, shimmerBandH)
            )

            // Micro-bolhas luminosas suspensas dentro do fluido
            if (liquidH >= 12f && innerW >= 6f) {
                val b1Progress = (shimmerPhase + 0.15f) % 1f
                val b2Progress = (shimmerPhase + 0.62f) % 1f
                val b1Y = innerTop + innerH - liquidH * (0.14f + b1Progress * 0.72f)
                val b2Y = innerTop + innerH - liquidH * (0.12f + b2Progress * 0.74f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.62f),
                    radius = (innerW * 0.11f).coerceIn(1.0f, 2.2f),
                    center = Offset(innerLeft + innerW * 0.36f, b1Y.coerceAtLeast(liquidTopY + 3f))
                )
                drawCircle(
                    color = bright.copy(alpha = 0.70f),
                    radius = (innerW * 0.085f).coerceIn(0.8f, 1.7f),
                    center = Offset(innerLeft + innerW * 0.66f, b2Y.coerceAtLeast(liquidTopY + 4f))
                )
            }

            // Menisco elíptico 3D na superfície do líquido
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.98f),
                        bright.copy(alpha = 0.94f),
                        color.copy(alpha = 0.86f)
                    ),
                    center = Offset(innerLeft + innerW * 0.42f, liquidTopY + meniscusH * 0.35f),
                    radius = innerW * 0.72f
                ),
                topLeft = Offset(innerLeft - 0.5f, liquidTopY - meniscusH * 0.42f),
                size = Size(innerW + 1f, meniscusH)
            )
            drawOval(
                color = Color.White.copy(alpha = 0.90f),
                topLeft = Offset(innerLeft, liquidTopY - meniscusH * 0.42f),
                size = Size(innerW, meniscusH),
                style = Stroke(width = 1.15f)
            )
        }
    }

    // 4. Micro-marcações gravadas no vidro para gráficos expandidos
    if (showGraduations && totalH >= 48f && safeW >= 12f) {
        val ticks = 3
        for (t in 1..ticks) {
            val ty = tubeTop + totalH * (t / (ticks + 1f))
            drawLine(
                color = Color.White.copy(alpha = 0.26f),
                start = Offset(left + safeW * 0.64f, ty),
                end = Offset(left + safeW - wallPad * 0.8f, ty),
                strokeWidth = 0.9f,
                cap = StrokeCap.Round
            )
        }
    }

    // 5. Reflexo especular de vidro cristalino desenhado POR CIMA de toda a cápsula (vidro + líquido)
    val glassClip = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(left, tubeTop, left + safeW, tubeBottom),
                cornerRadius = cr
            )
        )
    }
    clipPath(glassClip) {
        // Faixa brilhante esquerda longitudinal (assinatura visual de tubo de cristal)
        val streakLeft = left + safeW * 0.14f
        val streakW = (safeW * 0.25f).coerceIn(1.8f, 5.8f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.84f),
                    0.32f to Color.White.copy(alpha = 0.50f),
                    0.75f to Color.White.copy(alpha = 0.24f),
                    1.00f to Color.White.copy(alpha = 0.48f)
                ),
                startY = tubeTop + 2f,
                endY = tubeBottom - 2f
            ),
            topLeft = Offset(streakLeft, tubeTop + 2f),
            size = Size(streakW, (totalH - 4f).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(streakW * 0.5f, streakW * 0.5f)
        )

        // Borda especular fina na lateral direita (refração da parede oposta do cilindro)
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.40f),
                    bright.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.28f)
                ),
                startY = tubeTop,
                endY = tubeBottom
            ),
            start = Offset(left + safeW - wallPad * 0.65f, tubeTop + radius * 0.5f),
            end = Offset(left + safeW - wallPad * 0.65f, tubeBottom - radius * 0.5f),
            strokeWidth = 1.1f,
            cap = StrokeCap.Round
        )
    }

    // 6. Bocal superior elíptico 3D de vidro lapidado (define geometria cilíndrica real)
    val topMouthH = (safeW * 0.36f).coerceIn(3.6f, 8.2f)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.42f), bright.copy(alpha = 0.18f)),
            startY = tubeTop,
            endY = tubeTop + topMouthH
        ),
        topLeft = Offset(left + 0.8f, tubeTop + 0.6f),
        size = Size((safeW - 1.6f).coerceAtLeast(2f), topMouthH)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.78f),
        topLeft = Offset(left + 0.8f, tubeTop + 0.6f),
        size = Size((safeW - 1.6f).coerceAtLeast(2f), topMouthH),
        style = Stroke(width = 1.0f)
    )

    // 7. Contorno externo lapidado de vidro cristalino
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isHighlighted) 0.96f else 0.82f),
                bright.copy(alpha = if (isHighlighted) 0.86f else 0.52f),
                color.copy(alpha = 0.46f),
                Color.White.copy(alpha = 0.56f)
            ),
            start = Offset(left, tubeTop),
            end = Offset(left + safeW, tubeBottom)
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr,
        style = Stroke(width = if (isHighlighted) 1.6f else 1.2f)
    )
}

/**
 * Desenha uma cápsula cilíndrica vertical empilhada (múltiplas camadas de líquido colorido dentro de um
 * único tubo transparente de vidro cristalino com menisco no topo e reflexo contínuo de vidro).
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
    val radius = (safeW * 0.46f).coerceAtMost(totalH * 0.35f)
    val cr = CornerRadius(radius, radius)

    // Sombra + invólucro de vidro transparente completo
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(left + 2.2f, tubeTop + 2.2f),
        size = Size(safeW, totalH),
        cornerRadius = cr
    )
    val baseTint = activeSegments.lastOrNull()?.second ?: Color(0xFF8CA6C8)
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.00f to blendDarkCrystalTint(baseTint, mix = 0.16f, alpha = 0.72f),
                0.24f to blendDarkCrystalTint(baseTint, mix = 0.22f, alpha = 0.36f),
                0.55f to blendDarkCrystalTint(baseTint, mix = 0.10f, alpha = 0.28f),
                1.00f to blendDarkCrystalTint(baseTint, mix = 0.12f, alpha = 0.78f)
            ),
            startX = left,
            endX = left + safeW
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr
    )

    val wallPad = (safeW * 0.11f).coerceIn(1.2f, 2.6f)
    val innerLeft = left + wallPad
    val innerTop = tubeTop + wallPad
    val innerW = (safeW - wallPad * 2f).coerceAtLeast(3f)
    val innerH = (totalH - wallPad * 2f).coerceAtLeast(4f)
    val innerR = (radius - wallPad * 0.7f).coerceAtLeast(2f)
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
            val meniscusH = (innerW * 0.32f).coerceIn(3.0f, 7.0f)

            activeSegments.forEachIndexed { idx, (amount, segColor) ->
                val segH = (innerH * (amount / maxTotal).toFloat() * revealScale).coerceAtLeast(3f)
                val segTop = (currentBottom - segH).coerceAtLeast(innerTop)
                val bright = Autovex3DMath.lighten(segColor, 0.42f)
                val deep = Autovex3DMath.darken(segColor, 0.48f)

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
                            0.00f to deep.copy(alpha = 0.54f),
                            0.30f to Color.White.copy(alpha = 0.24f),
                            0.60f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.45f)
                        ),
                        startX = innerLeft,
                        endX = innerLeft + innerW
                    ),
                    topLeft = Offset(innerLeft, segTop),
                    size = Size(innerW, (currentBottom - segTop).coerceAtLeast(1f))
                )

                // Interface luminosa entre camadas ou menisco 3D no topo da pilha
                if (idx == activeSegments.lastIndex) {
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.95f), bright, segColor),
                            center = Offset(innerLeft + innerW * 0.42f, segTop + meniscusH * 0.3f),
                            radius = innerW * 0.72f
                        ),
                        topLeft = Offset(innerLeft, segTop - meniscusH * 0.4f),
                        size = Size(innerW, meniscusH)
                    )
                } else {
                    drawLine(
                        color = Color.White.copy(alpha = 0.45f),
                        start = Offset(innerLeft, segTop),
                        end = Offset(innerLeft + innerW, segTop),
                        strokeWidth = 1f
                    )
                }
                currentBottom = segTop
            }
        }
    }

    // Reflexo especular contínuo de vidro por cima de todas as camadas líquidas
    val glassClip = Path().apply {
        addRoundRect(RoundRect(rect = Rect(left, tubeTop, left + safeW, tubeBottom), cornerRadius = cr))
    }
    clipPath(glassClip) {
        val streakW = (safeW * 0.24f).coerceIn(1.8f, 5.5f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.76f),
                    Color.White.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.44f)
                ),
                startY = tubeTop + 2f,
                endY = tubeBottom - 2f
            ),
            topLeft = Offset(left + safeW * 0.14f, tubeTop + 2f),
            size = Size(streakW, (totalH - 4f).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(streakW * 0.5f, streakW * 0.5f)
        )
    }

    val topTint = activeSegments.lastOrNull()?.second ?: baseTint
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.80f),
                Autovex3DMath.lighten(topTint, 0.35f).copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.42f)
            ),
            start = Offset(left, tubeTop),
            end = Offset(left + safeW, tubeBottom)
        ),
        topLeft = Offset(left, tubeTop),
        size = Size(safeW, totalH),
        cornerRadius = cr,
        style = Stroke(width = 1.2f)
    )
}

/**
 * Desenha um tubo horizontal 3D de cristal com preenchimento líquido luminoso, menisco na ponta direita
 * e faixa especular branca contínua sobre o vidro.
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
    val r = h * 0.5f
    val cr = CornerRadius(r, r)
    val bright = Autovex3DMath.lighten(color, 0.44f)
    val deep = Autovex3DMath.darken(color, 0.48f)

    // 1. Sombra projetada sob o tubo horizontal
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(topLeft.x + 1f, topLeft.y + 2.2f),
        size = Size(w, h),
        cornerRadius = cr
    )

    // 2. Invólucro transparente do tubo de cristal (100% da largura, tingido dinamicamente)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to blendDarkCrystalTint(color, mix = 0.16f, alpha = 0.76f),
                0.28f to blendDarkCrystalTint(color, mix = 0.24f, alpha = 0.40f),
                0.62f to blendDarkCrystalTint(color, mix = 0.12f, alpha = 0.34f),
                1.00f to blendDarkCrystalTint(color, mix = 0.08f, alpha = 0.82f)
            ),
            startY = topLeft.y,
            endY = topLeft.y + h
        ),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = cr
    )

    val wallPad = (h * 0.14f).coerceIn(1.1f, 2.4f)
    val innerX = topLeft.x + wallPad
    val innerY = topLeft.y + wallPad
    val innerW = (w - wallPad * 2f).coerceAtLeast(4f)
    val innerH = (h - wallPad * 2f).coerceAtLeast(3f)
    val innerR = innerH * 0.5f
    val innerPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(innerX, innerY, innerX + innerW, innerY + innerH),
                cornerRadius = CornerRadius(innerR, innerR)
            )
        )
    }

    // 3. Líquido luminoso proporcional dentro do tubo horizontal
    val clamped = fillFraction.coerceIn(0f, 1f)
    if (clamped > 0.005f) {
        val fillW = (innerW * clamped).coerceAtLeast(innerH).coerceAtMost(innerW)

        // Halo externo acompanhando a fração preenchida
        drawRoundRect(
            color = color.copy(alpha = if (isHighlighted) 0.34f else 0.22f),
            topLeft = Offset(topLeft.x - 1.5f, topLeft.y - 2f),
            size = Size((fillW + wallPad * 2f + 3f).coerceAtMost(w + 3f), h + 4f),
            cornerRadius = CornerRadius(r + 2f, r + 2f)
        )

        clipPath(innerPath) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bright, color, deep),
                    startY = innerY,
                    endY = innerY + innerH
                ),
                topLeft = Offset(innerX, innerY),
                size = Size(fillW, innerH),
                cornerRadius = CornerRadius(innerR, innerR)
            )

            // Brilho sutil percorrendo o líquido
            val shimmerX = innerX + fillW * ((shimmerPhase * 0.85f + 0.08f) % 1f)
            val bandW = (fillW * 0.26f).coerceIn(6f, 26f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                    startX = shimmerX - bandW * 0.5f,
                    endX = shimmerX + bandW * 0.5f
                ),
                topLeft = Offset((shimmerX - bandW * 0.5f).coerceAtLeast(innerX), innerY),
                size = Size(bandW, innerH)
            )

            // Menisco elíptico luminoso na extremidade direita do líquido
            val meniscusW = (innerH * 0.45f).coerceIn(3f, 7f)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, bright, color),
                    center = Offset(innerX + fillW - meniscusW * 0.45f, innerY + innerH * 0.46f),
                    radius = innerH * 0.68f
                ),
                topLeft = Offset(innerX + fillW - meniscusW * 0.85f, innerY + 0.4f),
                size = Size(meniscusW, (innerH - 0.8f).coerceAtLeast(2f))
            )
        }
    }

    // 4. Reflexo especular longitudinal superior do vidro sobre o tubo inteiro
    val glassClip = Path().apply {
        addRoundRect(RoundRect(rect = Rect(topLeft.x, topLeft.y, topLeft.x + w, topLeft.y + h), cornerRadius = cr))
    }
    clipPath(glassClip) {
        val streakH = (h * 0.24f).coerceIn(1.4f, 3.4f)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.78f),
                    Color.White.copy(alpha = 0.46f),
                    Color.White.copy(alpha = 0.62f)
                ),
                startX = topLeft.x + 2f,
                endX = topLeft.x + w - 2f
            ),
            topLeft = Offset(topLeft.x + r * 0.35f, topLeft.y + h * 0.14f),
            size = Size((w - r * 0.7f).coerceAtLeast(4f), streakH),
            cornerRadius = CornerRadius(streakH * 0.5f, streakH * 0.5f)
        )
    }

    // 5. Contorno externo lapidado de vidro cristalino
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isHighlighted) 0.94f else 0.76f),
                bright.copy(alpha = 0.58f),
                color.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.50f)
            ),
            start = topLeft,
            end = Offset(topLeft.x + w, topLeft.y + h)
        ),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = cr,
        style = Stroke(width = if (isHighlighted) 1.4f else 1.1f)
    )
}

/**
 * Componente público reutilizável: Tubo horizontal 3D de vidro cristalino preenchido com líquido.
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
 * Componente público reutilizável: Gráfico de tendência em tubo volumétrico 3D de vidro cristalino
 * preenchido com líquido luminoso, curva Bézier suave, reflexos vítreos e nós cristalinos reais.
 */
@Composable
fun CrystalTrendGraph(
    values: List<Double>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    liquidHighlight: Color = Autovex3DMath.lighten(accentColor, 0.48f),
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

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas

        val tubeW = 3.5.dp.toPx()
        val padX = 9.dp.toPx()
        val padTop = 8.dp.toPx()
        val floorY = h - 7.dp.toPx()
        val padBottom = (h - floorY + 5.dp.toPx()).coerceAtLeast(11.dp.toPx())
        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

        // Superfície escura translúcida de vidro instrumental sob o gráfico
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    blendDarkCrystalTint(accentColor, mix = 0.10f, alpha = 0.30f),
                    blendDarkCrystalTint(accentColor, mix = 0.05f, alpha = 0.48f)
                )
            ),
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
        )
        // Linha base discreta de referência cristalina
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.42f),
                    accentColor.copy(alpha = 0.34f),
                    Color.Transparent
                )
            ),
            start = Offset(6.dp.toPx(), floorY),
            end = Offset(w - 6.dp.toPx(), floorY),
            strokeWidth = 0.85.dp.toPx()
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f),
                    accentColor.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.10f)
                )
            ),
            topLeft = Offset(0.5f, 0.5f),
            size = Size(w - 1f, h - 1f),
            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
            style = Stroke(width = 0.85f)
        )

        val coords = sanitized.mapIndexed { idx, v ->
            val x = padX + (idx.toFloat() / (sanitized.size - 1).toFloat()) * usableW
            val norm = if (range > 1e-9) ((v - minVal) / range).toFloat() else 0.5f
            val y = padTop + (1f - norm) * usableH
            Offset(x, y)
        }

        buildSmoothConduitPath(coords, conduitPath, minY = padTop, maxY = h - padBottom)

        // Preenchimento translúcido suave sob a curva desvanecendo até a linha de base
        fillPath.reset()
        fillPath.addPath(conduitPath)
        fillPath.lineTo(coords.last().x, floorY)
        fillPath.lineTo(coords.first().x, floorY)
        fillPath.close()

        val effectiveReveal = if (motionEnabled) reveal else 1f
        val clipRight = padX + usableW * effectiveReveal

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
                        0.00f to accentColor.copy(alpha = 0.24f),
                        0.48f to accentColor.copy(alpha = 0.10f),
                        0.84f to accentColor.copy(alpha = 0.03f),
                        1.00f to Color.Transparent
                    ),
                    startY = padTop,
                    endY = floorY
                )
            )
        }

        // Guia de luz sutil apenas no ponto final em destaque (evita poluição visual)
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
                tubeWidthPx = tubeW,
                shimmerPhase = shimmer.value,
                liquidHighlight = liquidHighlight,
                liquidDeep = liquidDeep
            )
        }

        // Marcadores cristalinos proporcionais e precisos nos dados reais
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
                        radius = (if (isEnd) 3.0.dp.toPx() else 2.2.dp.toPx()) * nodeScale,
                        isHighlighted = isEnd
                    )
                }
            }
        }
    }
}

/**
 * Componente público reutilizável: Gráfico de barras volumétricas em cápsulas verticais de vidro
 * cristalino transparente preenchidas proporcionalmente com líquido luminoso (ex.: Litros no Mês).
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

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f) return@Canvas

        // Bandeja óptica translúcida abrigando as cápsulas cilíndricas de cristal
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    blendDarkCrystalTint(accentColor, mix = 0.10f, alpha = 0.30f),
                    blendDarkCrystalTint(accentColor, mix = 0.05f, alpha = 0.48f)
                )
            ),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
        )
        // Linha discreta de referência sob os pedestais das cápsulas
        val floorLineY = h - 6.dp.toPx()
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = 0.34f),
                    Color.White.copy(alpha = 0.42f),
                    accentColor.copy(alpha = 0.34f),
                    Color.Transparent
                )
            ),
            start = Offset(6.dp.toPx(), floorLineY),
            end = Offset(w - 6.dp.toPx(), floorLineY),
            strokeWidth = 0.85.dp.toPx()
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f),
                    accentColor.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.10f)
                )
            ),
            topLeft = Offset(0.5f, 0.5f),
            size = Size(w - 1f, h - 1f),
            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
            style = Stroke(width = 0.85f)
        )

        val padX = 8.dp.toPx()
        val padTop = 5.dp.toPx()
        val padBottom = 7.dp.toPx()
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
