package com.example.ui.components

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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Raio de chanfro padrão (cut corners) compatível com a linguagem octogonal dos cards AUTOVEX 2.0.
 */
internal fun autovexPremiumButtonCornerDp(
    requestedDp: Dp = 8.dp,
    isCompact: Boolean = false
): Dp = if (isCompact) {
    requestedDp.coerceIn(5.dp, 7.dp)
} else {
    requestedDp.coerceIn(7.dp, 9.dp)
}

internal fun autovexPremiumCapTranslationXPx(
    pressProgress: Float,
    density: Density
): Float = with(density) {
    (1.15.dp * pressProgress.coerceIn(0f, 1f)).toPx()
}

internal fun autovexPremiumCapTranslationYPx(
    pressProgress: Float,
    density: Density
): Float = with(density) {
    (1.55.dp * pressProgress.coerceIn(0f, 1f)).toPx()
}

/**
 * Intensifica cores semânticas para acabamento metálico anodizado vibrante sem gerar cores aleatórias
 * nem lavar o contraste de leitura.
 */
private fun boostMetallicVibrancy(color: Color): Color {
    val maxChannel = maxOf(color.red, color.green, color.blue)
    val minChannel = minOf(color.red, color.green, color.blue)
    if (maxChannel - minChannel < 0.08f) return color
    val boost = 0.22f
    val r = if (color.red >= maxChannel - 0.05f) (color.red + (1f - color.red) * 0.18f) else (color.red * (1f - boost))
    val g = if (color.green >= maxChannel - 0.05f) (color.green + (1f - color.green) * 0.18f) else (color.green * (1f - boost * 0.65f))
    val b = if (color.blue >= maxChannel - 0.05f) (color.blue + (1f - color.blue) * 0.18f) else (color.blue * (1f - boost))
    return Color(
        red = r.coerceIn(0f, 1f),
        green = g.coerceIn(0f, 1f),
        blue = b.coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

/**
 * Motor visual unificado de BOTÃO METÁLICO CHANFRADO ELEVADO — AUTOVEX 2.0:
 * - Geometria octogonal chanfrada (cut corners) consistente com os cards e painéis.
 * - Sem borda preta externa e sem moldura pesada ao redor do botão.
 * - Peça metálica espessa, usinada e visivelmente suspensa sobre o fundo.
 * - Sombra direcional suave projetada EXCLUSIVAMENTE na parte inferior e lateral direita.
 * - Iluminação nítida nas bordas superior e esquerda simulando incidência de luz.
 * - Diferenciação global clara entre: Destaque (`isPrimary`), Não Destaque, Ativo (`isSelected`) e Desativo (`!enabled`).
 */
internal fun DrawScope.drawPremiumIndustrialButton3D(
    topLeft: Offset = Offset.Zero,
    buttonSize: Size = size,
    cornerRadiusDp: Dp = 8.dp,
    accentColor: Color = Color(0xFFFF6B00),
    isPrimary: Boolean = false,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    pressProgress: Float = 0f,
    hoverProgress: Float = 0f
) {
    val w = buttonSize.width
    val h = buttonSize.height
    if (w <= 8f || h <= 8f) return

    val p = pressProgress.coerceIn(0f, 1f)
    val hv = hoverProgress.coerceIn(0f, 1f)
    val cutPx = cornerRadiusDp.toPx().coerceIn(4.dp.toPx(), minOf(w, h) * 0.28f)
    val vividAccent = boostMetallicVibrancy(accentColor)
    val isLightAccent = vividAccent.luminance() > 0.48f
    val isActive = enabled && isSelected && !isPrimary

    // Deslocamento do corpo ao pressionar (sempre <= deslocamento mínimo da sombra para nunca vazar sombra no topo/esquerda)
    val bodyShiftX = 1.15.dp.toPx() * p
    val bodyShiftY = 1.55.dp.toPx() * p
    val bx = topLeft.x + bodyShiftX
    val by = topLeft.y + bodyShiftY

    // =========================================================================
    // 1. SOMBRAS DIRECIONAIS SUAVES EXCLUSIVAMENTE INFERIOR E LATERAL DIREITA
    // =========================================================================
    if (enabled) {
        val hoverBoost = 1f + 0.16f * hv
        val releaseFactor = 1f - 0.56f * p

        val farDx = (5.4.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftX + 1.4.dp.toPx())
        val farDy = (6.8.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftY + 1.8.dp.toPx())
        val farShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + farDx,
            top = topLeft.y + farDy,
            width = w,
            height = h,
            cutPx = cutPx
        )
        drawPath(
            path = farShadowPath,
            color = if (isPrimary) Color(0x24000000) else Color(0x1E000000)
        )

        val midDx = (3.4.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftX + 0.9.dp.toPx())
        val midDy = (4.4.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftY + 1.1.dp.toPx())
        val midShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + midDx,
            top = topLeft.y + midDy,
            width = w,
            height = h,
            cutPx = cutPx
        )
        drawPath(
            path = midShadowPath,
            color = if (isPrimary) Color(0x3D000000) else Color(0x33000000)
        )

        val nearDx = (1.6.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftX + 0.45.dp.toPx())
        val nearDy = (2.1.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftY + 0.55.dp.toPx())
        val nearShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + nearDx,
            top = topLeft.y + nearDy,
            width = w,
            height = h,
            cutPx = cutPx
        )
        drawPath(
            path = nearShadowPath,
            color = if (isPrimary) Color(0x54000000) else Color(0x46000000)
        )
    } else {
        // Desativo: elevação mínima e sombra discreta embaixo e à direita
        val disabledShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + 1.2.dp.toPx(),
            top = topLeft.y + 1.5.dp.toPx(),
            width = w,
            height = h,
            cutPx = cutPx
        )
        drawPath(path = disabledShadowPath, color = Color(0x1C000000))
    }

    // =========================================================================
    // 2. CORPO METÁLICO ESPESSO CHANFRADO (SEM BORDA PRETA / SEM MOLDURA)
    // =========================================================================
    val bodyPath = buildOctagonalChamferPath(bx, by, w, h, cutPx)

    val topLeftTone = when {
        !enabled -> Color(0xFF2B323C)
        isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.30f - 0.10f * p)
        isPrimary && isLightAccent -> Color(0xFF5D6A7B)
        isActive -> lerp(Color(0xFF536174), vividAccent, 0.30f)
        else -> Color(0xFF566374)
    }
    val midTone = when {
        !enabled -> Color(0xFF222830)
        isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.04f - 0.06f * p)
        isPrimary && isLightAccent -> Color(0xFF3E4856)
        isActive -> lerp(Color(0xFF343F4E), vividAccent, 0.22f)
        else -> Color(0xFF384250)
    }
    val bottomRightTone = when {
        !enabled -> Color(0xFF1A1F26)
        isPrimary && !isLightAccent -> lerp(Autovex3DMath.darken(vividAccent, 0.20f + 0.08f * p), vividAccent, 0.24f)
        isPrimary && isLightAccent -> Color(0xFF252C36)
        isActive -> lerp(Color(0xFF202732), vividAccent, 0.14f)
        else -> Color(0xFF222933)
    }

    drawPath(
        path = bodyPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to topLeftTone,
                0.46f to midTone,
                1.00f to bottomRightTone
            ),
            start = Offset(bx, by),
            end = Offset(bx + w, by + h)
        )
    )

    // =========================================================================
    // 3. CHANFRO USINADO DE ESPESSURA + ESCOVADO METÁLICO + LED INTEGRADO
    // =========================================================================
    clipPath(bodyPath) {
        // Micro-escovado horizontal sutil de metal usinado
        val brushStep = 3.0.dp.toPx().coerceAtLeast(2.8f)
        var sy = by + brushStep
        val syEnd = by + h - brushStep * 0.5f
        var idx = 0
        while (sy < syEnd) {
            drawLine(
                color = if (idx % 2 == 0) Color(0x0BFFFFFF) else Color(0x0C000000),
                start = Offset(bx, sy),
                end = Offset(bx + w, sy),
                strokeWidth = 0.75f
            )
            sy += brushStep
            idx++
        }

        // Plano de espessura superior-esquerda iluminada (sensação de chapa metálica chanfrada grossa)
        val topBevelH = (h * 0.28f).coerceIn(5.dp.toPx(), 13.dp.toPx())
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (!enabled) 0.04f else if (isPrimary) 0.24f else 0.18f),
                    Color.Transparent
                ),
                startY = by,
                endY = by + topBevelH
            ),
            topLeft = Offset(bx, by),
            size = Size(w, topBevelH)
        )

        val leftBevelW = (w * 0.14f).coerceIn(4.dp.toPx(), 11.dp.toPx())
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (!enabled) 0.02f else if (isPrimary) 0.15f else 0.12f),
                    Color.Transparent
                ),
                startX = bx,
                endX = bx + leftBevelW
            ),
            topLeft = Offset(bx, by),
            size = Size(leftBevelW, h)
        )

        // Chanfro inferior e lateral direita levemente sombreado (espessura real da peça sem linha preta)
        val bottomShadeH = (h * 0.24f).coerceIn(4.dp.toPx(), 10.dp.toPx())
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x2E000000)
                ),
                startY = by + h - bottomShadeH,
                endY = by + h
            ),
            topLeft = Offset(bx, by + h - bottomShadeH),
            size = Size(w, bottomShadeH)
        )

        // Reflexo especular metálico diagonal controlado (não plástico)
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.28f to Color.White.copy(alpha = if (!enabled) 0.02f else 0.08f),
                    0.46f to Color.White.copy(alpha = if (!enabled) 0.03f else if (isPrimary) 0.14f else 0.11f),
                    0.66f to Color.Transparent,
                    1.00f to Color.Transparent
                ),
                start = Offset(bx, by),
                end = Offset(bx + w, by + h * 0.86f)
            ),
            topLeft = Offset(bx, by),
            size = buttonSize
        )

        // Energia cromática interna exclusiva no estado ATIVO (diferenciação clara sem borda pesada)
        if (isActive) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        vividAccent.copy(alpha = 0.22f),
                        vividAccent.copy(alpha = 0.05f),
                        vividAccent.copy(alpha = 0.24f)
                    ),
                    startY = by,
                    endY = by + h
                ),
                topLeft = Offset(bx, by),
                size = buttonSize
            )
        }

        // Filete LED embutido nítido e vibrante integrado diretamente no metal
        val ledW = when {
            w >= 150.dp.toPx() -> 38.dp.toPx()
            w >= 82.dp.toPx() -> (w * 0.26f).coerceIn(20.dp.toPx(), 32.dp.toPx())
            else -> (w * 0.30f).coerceIn(11.dp.toPx(), 16.dp.toPx())
        }.coerceAtMost((w - cutPx * 2f - 8.dp.toPx()).coerceAtLeast(8.dp.toPx()))

        if (ledW >= 8.dp.toPx() && h >= 24.dp.toPx()) {
            val ledH = 2.2.dp.toPx()
            val ledLeft = bx + (w - ledW) * 0.5f
            val ledTop = by + h - ledH - 2.8.dp.toPx()
            val ledCR = CornerRadius(ledH * 0.5f, ledH * 0.5f)

            if (enabled) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            vividAccent.copy(alpha = if (isActive) 0.28f else if (isPrimary) 0.18f else 0.11f)
                        ),
                        startY = by + h * 0.58f,
                        endY = by + h
                    ),
                    topLeft = Offset(ledLeft - 8.dp.toPx(), by + h * 0.58f),
                    size = Size(ledW + 16.dp.toPx(), h * 0.42f)
                )

                val ledColor = when {
                    isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.76f)
                    isActive -> Autovex3DMath.lighten(vividAccent, 0.65f)
                    else -> vividAccent.copy(alpha = 0.90f)
                }
                drawRoundRect(
                    color = ledColor,
                    topLeft = Offset(ledLeft, ledTop),
                    size = Size(ledW, ledH),
                    cornerRadius = ledCR
                )
            } else {
                drawRoundRect(
                    color = Color(0xFF353E4A),
                    topLeft = Offset(ledLeft, ledTop),
                    size = Size(ledW, ledH),
                    cornerRadius = ledCR
                )
            }
        }
    }

    // =========================================================================
    // 4. ILUMINAÇÃO DIRECIONAL SUPERIOR E LATERAL ESQUERDA (ZERO BORDA PRETA)
    // =========================================================================
    val rimInset = 0.70.dp.toPx()
    val topLeftRimPath = Path().apply {
        moveTo(bx + rimInset, by + h - cutPx)
        lineTo(bx + rimInset, by + cutPx + rimInset * 0.35f)
        lineTo(bx + cutPx + rimInset * 0.35f, by + rimInset)
        lineTo(bx + w - cutPx, by + rimInset)
        lineTo(bx + w - rimInset * 0.8f, by + cutPx * 0.72f)
    }

    val topLeftHighlightColor = when {
        !enabled -> Color(0xFF9FB0C4).copy(alpha = 0.16f)
        isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.72f).copy(alpha = 0.86f * (1f - 0.30f * p))
        isActive -> Autovex3DMath.lighten(vividAccent, 0.62f).copy(alpha = 0.94f)
        else -> Color(0xFFF0F6FC).copy(alpha = 0.68f * (1f - 0.25f * p))
    }

    drawPath(
        path = topLeftRimPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to topLeftHighlightColor,
                0.62f to topLeftHighlightColor.copy(alpha = topLeftHighlightColor.alpha * 0.70f),
                1.00f to Color.Transparent
            ),
            start = Offset(bx, by),
            end = Offset(bx + w * 0.94f, by + h * 0.80f)
        ),
        style = Stroke(width = if (isActive) 1.55.dp.toPx() else 1.35.dp.toPx(), cap = StrokeCap.Round)
    )

    // Realce de borda superior-esquerda adicional sutil no estado ATIVO para destaque imediato
    if (isActive && w > cutPx * 2f + 8.dp.toPx()) {
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Autovex3DMath.lighten(vividAccent, 0.68f).copy(alpha = 0.92f),
                    Color.Transparent
                ),
                startX = bx + cutPx,
                endX = bx + w - cutPx
            ),
            start = Offset(bx + cutPx, by + 1.2.dp.toPx()),
            end = Offset(bx + w - cutPx, by + 1.2.dp.toPx()),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
