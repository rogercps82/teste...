package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Utilitários matemáticos de cor e iluminação 3D para o padrão AUTOVEX 3D Extreme Depth.
 */
internal object Autovex3DMath {
    fun lighten(color: Color, factor: Float): Color {
        val f = factor.coerceIn(0f, 1f)
        return Color(
            red = (color.red + (1f - color.red) * f).coerceIn(0f, 1f),
            green = (color.green + (1f - color.green) * f).coerceIn(0f, 1f),
            blue = (color.blue + (1f - color.blue) * f).coerceIn(0f, 1f),
            alpha = color.alpha
        )
    }

    fun darken(color: Color, factor: Float): Color {
        val f = (1f - factor).coerceIn(0f, 1f)
        return Color(
            red = (color.red * f).coerceIn(0f, 1f),
            green = (color.green * f).coerceIn(0f, 1f),
            blue = (color.blue * f).coerceIn(0f, 1f),
            alpha = color.alpha
        )
    }
}

/**
 * Desenha um bloco metálico 3D chanfrado em aço escovado escuro dentro dos limites do container,
 * preservando margem externa à direita e embaixo para a extrusão física:
 * - Sombras projetadas em 3 camadas sob o bloco
 * - Parede lateral direita extrudada + faceta diagonal chanfrada 3D + parede inferior extrudada em aço escuro
 * - Sulco escuro de separação física entre o chassi base e a placa frontal elevada
 * - Placa frontal em aço escovado escuro multicamadas com micro-ranhuras lineares e brilho anisotrópico neutro
 * - Biséis chanfrados multi-nível em aço usinado (reflexo especular topo-esquerda + degrau interno usinado)
 */
internal fun DrawScope.draw3DCutCornerBlock(
    faceW: Float,
    faceH: Float,
    cutPx: Float,
    depthX: Float,
    depthY: Float,
    @Suppress("UNUSED_PARAMETER") accentGlow: Color,
    @Suppress("UNUSED_PARAMETER") secondaryCoolGlow: Color,
    @Suppress("UNUSED_PARAMETER") hasWarmBottomGlow: Boolean,
    facePath: Path,
    auxPath: Path,
    innerPath: Path,
    highlightPath: Path,
    drawGrooves: Boolean = true,
    isRecessedInset: Boolean = false
) {
    if (faceW <= 4f || faceH <= 4f) return
    val c = cutPx.coerceIn(0f, minOf(faceW, faceH) * 0.42f)

    fun buildCutOutline(target: Path, dx: Float, dy: Float) {
        target.reset()
        target.moveTo(dx + c, dy)
        target.lineTo(dx + faceW, dy)
        target.lineTo(dx + faceW, dy + faceH - c)
        target.lineTo(dx + faceW - c, dy + faceH)
        target.lineTo(dx, dy + faceH)
        target.lineTo(dx, dy + c)
        target.close()
    }

    // 1. Sombra profunda projetada em 3 camadas no fundo
    if (depthX > 0.5f || depthY > 0.5f) {
        val maxShadowShiftX = depthX + 3.5.dp.toPx()
        val maxShadowShiftY = depthY + 4.dp.toPx()
        val shadowAlphas = floatArrayOf(0.32f, 0.50f, 0.72f)
        for (i in 0..2) {
            val t = 1f - i * 0.28f
            buildCutOutline(auxPath, maxShadowShiftX * t, maxShadowShiftY * t)
            drawPath(
                path = auxPath,
                color = Color.Black.copy(alpha = shadowAlphas[i])
            )
        }
    }

    // 2. Parede lateral direita extrudada em aço escuro usinado com aresta externa visível
    if (depthX > 0.5f) {
        auxPath.reset()
        auxPath.moveTo(faceW, 0f)
        auxPath.lineTo(faceW + depthX, depthY)
        auxPath.lineTo(faceW + depthX, faceH - c + depthY)
        auxPath.lineTo(faceW, faceH - c)
        auxPath.close()
        drawPath(
            path = auxPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF333C49),
                    Color(0xFF1F252E),
                    Color(0xFF14181F),
                    Color(0xFF0D1015)
                ),
                startY = 0f,
                endY = faceH + depthY
            )
        )
        val midWallX = faceW + depthX * 0.50f
        drawLine(
            color = Color(0x45B2C0D2),
            start = Offset(midWallX, depthY * 0.50f + 3f),
            end = Offset(midWallX, faceH - c + depthY * 0.50f - 3f),
            strokeWidth = 1.05f
        )
        // Filete externo da parede direita para destacar a espessura 3D contra o fundo escuro
        drawLine(
            color = Color(0x558B9AAD),
            start = Offset(faceW + depthX - 0.6f, depthY),
            end = Offset(faceW + depthX - 0.6f, faceH - c + depthY),
            strokeWidth = 1.1f
        )
    }

    // 3. Faceta chanfrada 3D inferior-direita em aço escuro usinado (perceptível, sem laranja)
    if (c > 0.5f && (depthX > 0.5f || depthY > 0.5f)) {
        auxPath.reset()
        auxPath.moveTo(faceW, faceH - c)
        auxPath.lineTo(faceW + depthX, faceH - c + depthY)
        auxPath.lineTo(faceW - c + depthX, faceH + depthY)
        auxPath.lineTo(faceW - c, faceH)
        auxPath.close()
        drawPath(
            path = auxPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF414C5C),
                    Color(0xFF252D38),
                    Color(0xFF161B22)
                ),
                start = Offset(faceW, faceH - c),
                end = Offset(faceW - c + depthX, faceH + depthY)
            )
        )
        drawLine(
            color = Color(0x78C0CEDF),
            start = Offset(faceW + depthX - 0.6f, faceH - c + depthY),
            end = Offset(faceW - c + depthX, faceH + depthY - 0.6f),
            strokeWidth = 1.2f
        )
    }

    // 4. Parede inferior extrudada em aço escovado escuro com friso metálico bem definido
    if (depthY > 0.5f) {
        auxPath.reset()
        auxPath.moveTo(0f, faceH)
        auxPath.lineTo(faceW - c, faceH)
        auxPath.lineTo(faceW - c + depthX, faceH + depthY)
        auxPath.lineTo(depthX, faceH + depthY)
        auxPath.close()
        drawPath(
            path = auxPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF13171E),
                    Color(0xFF1E242E),
                    Color(0xFF29313E),
                    Color(0xFF11151C)
                ),
                startX = 0f,
                endX = faceW + depthX
            )
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0x4E8292A6),
                    Color(0x94C6D3E3),
                    Color(0x528292A6)
                )
            ),
            start = Offset(depthX, faceH + depthY - 0.7f),
            end = Offset(faceW - c + depthX, faceH + depthY - 0.7f),
            strokeWidth = 1.35f
        )
    }

    // 5. Vinco escuro de separação física entre placa elevada e extrusão
    if (depthX > 0.5f || depthY > 0.5f) {
        auxPath.reset()
        auxPath.moveTo(0f, faceH)
        auxPath.lineTo(faceW - c, faceH)
        auxPath.lineTo(faceW, faceH - c)
        auxPath.lineTo(faceW, 0f)
        drawPath(
            path = auxPath,
            color = Color(0xF2020305),
            style = Stroke(width = 2.6f)
        )
    }

    // 6. Superfície frontal elevada em aço escovado escuro porém perceptível
    buildCutOutline(facePath, 0f, 0f)
    val baseColors = if (isRecessedInset) {
        listOf(
            Color(0xFF161B22),
            Color(0xFF11151B),
            Color(0xFF0C0F14),
            Color(0xFF141920),
            Color(0xFF0A0D11)
        )
    } else {
        listOf(
            Color(0xFF2B323C),
            Color(0xFF1F252E),
            Color(0xFF171C23),
            Color(0xFF242B35),
            Color(0xFF14181E)
        )
    }
    drawPath(
        path = facePath,
        brush = Brush.linearGradient(
            colors = baseColors,
            start = Offset(0f, 0f),
            end = Offset(faceW * 0.92f, faceH)
        )
    )

    clipPath(facePath) {
        // Reflexo anisotrópico metálico no quadrante superior esquerdo (contraste perceptível de aço)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE2EBF6).copy(alpha = if (isRecessedInset) 0.08f else 0.135f),
                    Color.Transparent
                ),
                center = Offset(faceW * 0.12f, faceH * 0.12f),
                radius = maxOf(faceW, faceH) * 0.65f
            ),
            radius = maxOf(faceW, faceH) * 0.65f,
            center = Offset(faceW * 0.12f, faceH * 0.12f)
        )

        // Reflexo secundário discreto em aço grafite no quadrante inferior direito
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF8392A6).copy(alpha = if (isRecessedInset) 0.06f else 0.105f),
                    Color.Transparent
                ),
                center = Offset(faceW * 0.88f, faceH * 0.88f),
                radius = maxOf(faceW, faceH) * 0.55f
            ),
            radius = maxOf(faceW, faceH) * 0.55f,
            center = Offset(faceW * 0.88f, faceH * 0.88f)
        )

        // Camadas de aço escovado escuro (micro-ranhuras lineares bem visíveis)
        if (drawGrooves) {
            var yLine = 2.5f
            var isAlt = false
            while (yLine < faceH) {
                val lightAlpha = if (isAlt) 0.085f else 0.036f
                val shadowAlpha = if (isAlt) 0.15f else 0.068f
                drawLine(
                    color = Color(0.88f, 0.93f, 0.99f, lightAlpha),
                    start = Offset(0f, yLine),
                    end = Offset(faceW, yLine),
                    strokeWidth = 0.85f
                )
                drawLine(
                    color = Color(0f, 0f, 0f, shadowAlpha),
                    start = Offset(0f, yLine + 1.05f),
                    end = Offset(faceW, yLine + 1.05f),
                    strokeWidth = 0.95f
                )
                yLine += 3.5f
                isAlt = !isAlt
            }
        }
    }

    // 7. Biséis metálicos chanfrados multi-nível com contorno nítido em todo o perímetro
    drawPath(
        path = facePath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFBAC8D9),
                Color(0xFF6B798C),
                Color(0xFF3E4856),
                Color(0xFF28303B)
            ),
            start = Offset(0f, 0f),
            end = Offset(faceW, faceH)
        ),
        style = Stroke(width = 2.2f)
    )

    highlightPath.reset()
    highlightPath.moveTo(1.5f, faceH * 0.75f)
    highlightPath.lineTo(1.5f, c + 0.5f)
    highlightPath.lineTo(c + 0.5f, 1.5f)
    highlightPath.lineTo(faceW - 1.5f, 1.5f)
    highlightPath.lineTo(faceW - 1.5f, minOf(faceH * 0.36f, 28f))
    drawPath(
        path = highlightPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xAEAFBDD0),
                Color(0xFFF1F6FC),
                Color(0xFF7E8C9E)
            ),
            start = Offset(0f, 0f),
            end = Offset(faceW, 20f)
        ),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
    )

    val inset = 4.dp.toPx()
    if (faceW > inset * 4f && faceH > inset * 4f) {
        val ic = (c - inset * 0.65f).coerceAtLeast(0f)
        innerPath.reset()
        innerPath.moveTo(inset + ic, inset)
        innerPath.lineTo(faceW - inset, inset)
        innerPath.lineTo(faceW - inset, faceH - inset - ic)
        innerPath.lineTo(faceW - inset - ic, faceH - inset)
        innerPath.lineTo(inset, faceH - inset)
        innerPath.lineTo(inset, inset + ic)
        innerPath.close()

        drawPath(
            path = innerPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x88000000),
                    Color(0x40000000),
                    Color(0x4298A7BA)
                ),
                start = Offset(inset, inset),
                end = Offset(faceW - inset, faceH - inset)
            ),
            style = Stroke(width = 1.5f)
        )
    }
}

/**
 * Desenha um bloco 3D em aço escovado escuro porém perceptível, com cantos arredondados extrudados.
 */
internal fun DrawScope.draw3DRoundedBlock(
    faceW: Float,
    faceH: Float,
    cornerPx: Float,
    depthX: Float,
    depthY: Float,
    faceBrush: Brush,
    @Suppress("UNUSED_PARAMETER") accentGlow: Color,
    @Suppress("UNUSED_PARAMETER") coolGlow: Color = Color(0xFF98A6B8)
) {
    if (faceW <= 4f || faceH <= 4f) return
    val r = cornerPx.coerceIn(2f, minOf(faceW, faceH) * 0.45f)
    val corner = CornerRadius(r, r)

    // Sombra projetada multi-camada
    val shadowAlphas = floatArrayOf(0.30f, 0.48f, 0.70f)
    val shadowShifts = floatArrayOf(1.45f, 1.2f, 0.95f)
    for (i in 0..2) {
        drawRoundRect(
            color = Color.Black.copy(alpha = shadowAlphas[i]),
            topLeft = Offset(depthX * shadowShifts[i] + 2f, depthY * shadowShifts[i] + 2.5f),
            size = Size(faceW, faceH),
            cornerRadius = corner
        )
    }

    // Extrusão em 5 degraus sólidos em aço escuro perceptível (sem laranja)
    val steps = 5
    for (s in steps downTo 1) {
        val t = s / steps.toFloat()
        val shade = if (s == steps) Color(0xFF0E1218) else Color(0xFF1A2029)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF2B333F),
                    shade,
                    Color(0xFF12161D)
                ),
                start = Offset(depthX * t, depthY * t),
                end = Offset(depthX * t + faceW, depthY * t + faceH)
            ),
            topLeft = Offset(depthX * t, depthY * t),
            size = Size(faceW, faceH),
            cornerRadius = corner
        )
    }

    // Friso externo da base extrudada para delimitar claramente a profundidade 3D
    drawRoundRect(
        color = Color(0x528D9CB0),
        topLeft = Offset(depthX, depthY),
        size = Size(faceW, faceH),
        cornerRadius = corner,
        style = Stroke(width = 1.2f)
    )

    // Sulco escuro de separação física entre o corpo extrudado e a placa frontal
    drawRoundRect(
        color = Color(0xF2020305),
        topLeft = Offset(1f, 1.2f),
        size = Size(faceW, faceH),
        cornerRadius = corner,
        style = Stroke(width = 2.6f)
    )

    // Face frontal elevada em aço escuro
    drawRoundRect(
        brush = faceBrush,
        topLeft = Offset.Zero,
        size = Size(faceW, faceH),
        cornerRadius = corner
    )

    // Reflexo anisotrópico neutro de aço escovado (sem laranja/ciano)
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE2EBF6).copy(alpha = 0.125f), Color.Transparent),
            center = Offset(faceW * 0.14f, faceH * 0.15f),
            radius = maxOf(faceW, faceH) * 0.60f
        ),
        topLeft = Offset.Zero,
        size = Size(faceW, faceH),
        cornerRadius = corner
    )
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF8392A6).copy(alpha = 0.095f), Color.Transparent),
            center = Offset(faceW * 0.88f, faceH * 0.88f),
            radius = maxOf(faceW, faceH) * 0.50f
        ),
        topLeft = Offset.Zero,
        size = Size(faceW, faceH),
        cornerRadius = corner
    )

    // Micro-ranhuras de aço escovado escuro bem definidas
    var yLine = 3.5f
    var alt = false
    while (yLine < faceH - 3f) {
        drawLine(
            color = Color(0.88f, 0.93f, 0.99f, if (alt) 0.08f else 0.034f),
            start = Offset(r * 0.45f, yLine),
            end = Offset(faceW - r * 0.45f, yLine),
            strokeWidth = 0.85f
        )
        drawLine(
            color = Color(0f, 0f, 0f, if (alt) 0.145f else 0.065f),
            start = Offset(r * 0.45f, yLine + 1.05f),
            end = Offset(faceW - r * 0.45f, yLine + 1.05f),
            strokeWidth = 0.95f
        )
        yLine += 3.6f
        alt = !alt
    }

    // Biséis multi-nível em aço escovado visível em toda a borda
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFB8C6D8),
                Color(0xFF69778A),
                Color(0xFF3A4452),
                Color(0xFF262D38)
            ),
            start = Offset.Zero,
            end = Offset(faceW, faceH)
        ),
        topLeft = Offset.Zero,
        size = Size(faceW, faceH),
        cornerRadius = corner,
        style = Stroke(width = 2.1f)
    )

    val inset = 3.5.dp.toPx()
    if (faceW > inset * 4f && faceH > inset * 4f) {
        drawRoundRect(
            color = Color(0x75000000),
            topLeft = Offset(inset, inset),
            size = Size(faceW - inset * 2f, faceH - inset * 2f),
            cornerRadius = CornerRadius((r - inset * 0.5f).coerceAtLeast(1f)),
            style = Stroke(width = 1.4f)
        )
    }
}

/**
 * Container compacto 3D chanfrado em aço escovado escuro para tiles de telemetria e cartões internos.
 */
@Composable
fun Autovex3DTile(
    modifier: Modifier = Modifier,
    cutCornerSize: Dp = 8.dp,
    extrudeX: Dp = 4.dp,
    extrudeY: Dp = 5.dp,
    accentColor: Color = Color(0xFF8B98AB),
    coolGlowColor: Color = Color(0xFFB0BEC5),
    hasWarmBottomGlow: Boolean = false,
    contentPadding: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val facePath = remember { Path() }
    val auxPath = remember { Path() }
    val innerPath = remember { Path() }
    val highlightPath = remember { Path() }

    Box(
        modifier = modifier
            .drawBehind {
                val dx = extrudeX.toPx()
                val dy = extrudeY.toPx()
                val padReserveRight = dx + 1.5.dp.toPx()
                val padReserveBottom = dy + 2.dp.toPx()
                val faceW = (size.width - padReserveRight).coerceAtLeast(8f)
                val faceH = (size.height - padReserveBottom).coerceAtLeast(8f)

                draw3DCutCornerBlock(
                    faceW = faceW,
                    faceH = faceH,
                    cutPx = cutCornerSize.toPx(),
                    depthX = dx,
                    depthY = dy,
                    accentGlow = accentColor,
                    secondaryCoolGlow = coolGlowColor,
                    hasWarmBottomGlow = hasWarmBottomGlow,
                    facePath = facePath,
                    auxPath = auxPath,
                    innerPath = innerPath,
                    highlightPath = highlightPath,
                    drawGrooves = true,
                    isRecessedInset = true
                )
            }
            .padding(
                start = contentPadding,
                top = contentPadding,
                end = contentPadding + extrudeX + 1.dp,
                bottom = contentPadding + extrudeY + 1.5.dp
            ),
        content = content
    )
}
