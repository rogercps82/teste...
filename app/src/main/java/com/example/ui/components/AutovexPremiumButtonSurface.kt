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
    (1.9.dp * pressProgress.coerceIn(0f, 1f)).toPx()
}

internal fun autovexPremiumCapTranslationYPx(
    pressProgress: Float,
    density: Density
): Float = with(density) {
    (2.4.dp * pressProgress.coerceIn(0f, 1f)).toPx()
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
 * Motor visual unificado de BOTÃO METÁLICO CHANFRADO ELEVADO — AUTOVEX 2.0 (Sport Dark Brushed Steel):
 * - Geometria octogonal chanfrada (cut corners) consistente com os cards e painéis.
 * - Sem borda preta externa e sem moldura pesada ao redor do botão.
 * - Peça metálica espessa, usinada e visivelmente suspensa sobre o fundo.
 * - Sombra direcional suave projetada EXCLUSIVAMENTE na parte inferior e lateral direita.
 * - Iluminação nítida nas bordas superior e esquerda simulando incidência de luz.
 * - Diferenciação global inequívoca entre: Normal, Pressionado (afundamento real), Ativo (núcleo aço escuro + borda/LED iluminados) e Desativo.
 */
internal class AutovexButtonScratchPaths {
    val farShadow = Path()
    val midShadow = Path()
    val nearShadow = Path()
    val skirt = Path()
    val body = Path()
    val topLeftRim = Path()
    val rightBottomRim = Path()
}

internal fun DrawScope.drawPremiumIndustrialButton3D(
    topLeft: Offset = Offset.Zero,
    buttonSize: Size = size,
    cornerRadiusDp: Dp = 8.dp,
    accentColor: Color = Color(0xFFFF6B00),
    isPrimary: Boolean = false,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    pressProgress: Float = 0f,
    hoverProgress: Float = 0f,
    scratchPaths: AutovexButtonScratchPaths? = null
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

    // Deslocamento físico pronunciado ao pressionar mantendo o corpo dentro da folga da sombra
    val bodyShiftX = 1.9.dp.toPx() * p
    val bodyShiftY = 2.4.dp.toPx() * p
    val bx = topLeft.x + bodyShiftX
    val by = topLeft.y + bodyShiftY

    // =========================================================================
    // 1. SOMBRAS DIRECIONAIS DEFINIDAS EXCLUSIVAMENTE INFERIOR E LATERAL DIREITA
    // =========================================================================
    if (enabled) {
        val hoverBoost = 1f + 0.16f * hv
        val releaseFactor = 1f - 0.86f * p

        val farDx = (5.0.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftX + 0.35.dp.toPx())
        val farDy = (6.8.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftY + 0.55.dp.toPx())
        val farShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + farDx,
            top = topLeft.y + farDy,
            width = w,
            height = h,
            cutPx = cutPx,
            outPath = scratchPaths?.farShadow ?: Path()
        )
        drawPath(
            path = farShadowPath,
            color = if (isPrimary) Color(0x2C000000) else Color(0x26000000)
        )

        val midDx = (3.2.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftX + 0.25.dp.toPx())
        val midDy = (4.6.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftY + 0.40.dp.toPx())
        val midShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + midDx,
            top = topLeft.y + midDy,
            width = w,
            height = h,
            cutPx = cutPx,
            outPath = scratchPaths?.midShadow ?: Path()
        )
        drawPath(
            path = midShadowPath,
            color = if (isPrimary) Color(0x4C000000) else Color(0x44000000)
        )

        val nearDx = (2.0.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftX + 0.20.dp.toPx())
        val nearDy = (3.1.dp.toPx() * hoverBoost * releaseFactor).coerceAtLeast(bodyShiftY + 0.25.dp.toPx())
        val nearShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + nearDx,
            top = topLeft.y + nearDy,
            width = w,
            height = h,
            cutPx = cutPx,
            outPath = scratchPaths?.nearShadow ?: Path()
        )
        drawPath(
            path = nearShadowPath,
            color = if (isPrimary) Color(0x6B000000) else Color(0x62000000)
        )

        // Parede física metálica extrudada (espessura 3D visível na lateral direita, chanfro e base)
        val skirtFactor = 1f - 0.80f * p
        val skirtDx = 1.35.dp.toPx() * skirtFactor
        val skirtDy = 2.05.dp.toPx() * skirtFactor
        if (skirtDx > 0.2f || skirtDy > 0.2f) {
            val skirtPath = buildOctagonalChamferPath(
                left = bx + skirtDx,
                top = by + skirtDy,
                width = w,
                height = h,
                cutPx = cutPx,
                outPath = scratchPaths?.skirt ?: Path()
            )
            val skirtRightTone = when {
                isPrimary && !isLightAccent -> Autovex3DMath.darken(vividAccent, 0.34f)
                isActive -> lerp(Color(0xFF435061), vividAccent, 0.22f)
                else -> Color(0xFF424E5E)
            }
            val skirtMidTone = when {
                isPrimary && !isLightAccent -> Autovex3DMath.darken(vividAccent, 0.46f)
                isActive -> lerp(Color(0xFF2B3440), vividAccent, 0.14f)
                else -> Color(0xFF2B3440)
            }
            val skirtBottomTone = when {
                isPrimary && !isLightAccent -> Autovex3DMath.darken(vividAccent, 0.56f)
                else -> Color(0xFF1A2029)
            }
            drawPath(
                path = skirtPath,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to skirtRightTone,
                        0.52f to skirtMidTone,
                        1.00f to skirtBottomTone
                    ),
                    start = Offset(bx + w, by),
                    end = Offset(bx + w * 0.45f, by + h + skirtDy)
                )
            )
            // Micro-reflexo na quina inferior/direita da parede extrudada para separá-la da sombra projetada
            drawPath(
                path = skirtPath,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.52f to Color(0x3D8EA1B6),
                        0.84f to Color(0x52B2C2D4),
                        1.00f to Color(0x286C7B8C)
                    ),
                    start = Offset(bx, by),
                    end = Offset(bx + w + skirtDx, by + h + skirtDy)
                ),
                style = Stroke(width = 0.85.dp.toPx())
            )
        }
    } else {
        // Desativo: elevação mínima e sombra discreta embaixo e à direita
        val disabledShadowPath = buildOctagonalChamferPath(
            left = topLeft.x + 1.0.dp.toPx(),
            top = topLeft.y + 1.3.dp.toPx(),
            width = w,
            height = h,
            cutPx = cutPx,
            outPath = scratchPaths?.nearShadow ?: Path()
        )
        drawPath(path = disabledShadowPath, color = Color(0x22000000))
    }

    // =========================================================================
    // 2. CORPO METÁLICO ESPESSO CHANFRADO (SPORT DARK BRUSHED STEEL)
    // =========================================================================
    val bodyPath = buildOctagonalChamferPath(bx, by, w, h, cutPx, outPath = scratchPaths?.body ?: Path())

    val topLeftTone = when {
        !enabled -> Color(0xFF20262F)
        isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, (0.26f - 0.16f * p).coerceAtLeast(0.05f))
        isPrimary && isLightAccent -> Color(0xFF3A4554)
        isActive -> lerp(Color(0xFF364252), vividAccent, 0.14f)
        else -> lerp(Color(0xFF343E4C), Color(0xFF202732), p * 0.45f)
    }
    val midTone = when {
        !enabled -> Color(0xFF191E26)
        isPrimary && !isLightAccent -> lerp(vividAccent, Autovex3DMath.darken(vividAccent, 0.16f), p * 0.65f)
        isPrimary && isLightAccent -> Color(0xFF27303C)
        isActive -> Color(0xFF1E2632)
        else -> lerp(Color(0xFF242C37), Color(0xFF171D26), p * 0.48f)
    }
    val bottomRightTone = when {
        !enabled -> Color(0xFF141820)
        isPrimary && !isLightAccent -> Autovex3DMath.darken(vividAccent, 0.24f + 0.12f * p)
        isPrimary && isLightAccent -> Color(0xFF1A212B)
        isActive -> Color(0xFF151C25)
        else -> lerp(Color(0xFF1A212A), Color(0xFF131820), p * 0.45f)
    }

    drawPath(
        path = bodyPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to topLeftTone,
                0.48f to midTone,
                1.00f to bottomRightTone
            ),
            start = Offset(bx, by),
            end = Offset(bx + w, by + h)
        )
    )

    // =========================================================================
    // 3. CHANFRO USINADO + ESCOVADO METÁLICO + REFLEXO LED DIRECIONAL + ESTADOS
    // =========================================================================
    val ledW = when {
        w >= 150.dp.toPx() -> 36.dp.toPx()
        w >= 82.dp.toPx() -> (w * 0.25f).coerceIn(20.dp.toPx(), 30.dp.toPx())
        else -> (w * 0.28f).coerceIn(10.dp.toPx(), 15.dp.toPx())
    }.coerceAtMost((w - cutPx * 2f - 8.dp.toPx()).coerceAtLeast(8.dp.toPx()))
    val hasLedSlot = ledW >= 8.dp.toPx() && h >= 24.dp.toPx()
    val ledH = 2.0.dp.toPx()
    val ledLeft = bx + (w - ledW) * 0.5f
    val ledCenterX = bx + w * 0.5f
    val ledTop = by + h - ledH - 3.1.dp.toPx()
    val ledPressAtten = 1f - 0.54f * p
    val pressShadeScale = 1f - 0.68f * p

    clipPath(bodyPath) {
        // 3A. Reflexo luminoso direcional suave e gradual partindo do LED sobre o metal (sem mancha retangular)
        if (enabled && hasLedSlot) {
            val ledBounceColor = if (isPrimary && !isLightAccent) {
                Autovex3DMath.lighten(vividAccent, 0.42f)
            } else {
                vividAccent
            }
            val fanPeakAlpha = when {
                isActive -> 0.26f * ledPressAtten
                isPrimary -> 0.20f * ledPressAtten
                else -> 0.14f * ledPressAtten
            }
            val fanRadius = maxOf(ledW * 1.95f, h * 1.18f)
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to ledBounceColor.copy(alpha = fanPeakAlpha),
                        0.28f to ledBounceColor.copy(alpha = fanPeakAlpha * 0.56f),
                        0.60f to ledBounceColor.copy(alpha = fanPeakAlpha * 0.18f),
                        1.00f to Color.Transparent
                    ),
                    center = Offset(ledCenterX, ledTop + ledH * 0.4f),
                    radius = fanRadius
                ),
                topLeft = Offset(bx, by),
                size = buttonSize
            )

            // Reflexo direcional rasante na porção inferior-central acompanhando a largura do difusor
            val grazeAlpha = when {
                isActive -> 0.16f * ledPressAtten
                isPrimary -> 0.11f * ledPressAtten
                else -> 0.08f * ledPressAtten
            }
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Autovex3DMath.lighten(ledBounceColor, 0.35f).copy(alpha = grazeAlpha),
                        0.45f to ledBounceColor.copy(alpha = grazeAlpha * 0.35f),
                        1.00f to Color.Transparent
                    ),
                    center = Offset(ledCenterX, by + h - 1.5.dp.toPx()),
                    radius = maxOf(w * 0.48f, h * 0.85f)
                ),
                topLeft = Offset(bx, by),
                size = buttonSize
            )
        }

        // 3B. Micro-escovado horizontal de aço grafite integrado ao reflexo direcional do LED (zero alocação por linha)
        val brushStep = 2.2.dp.toPx().coerceAtLeast(2.2f)
        var sy = by + brushStep
        val syEnd = by + h - brushStep * 0.5f
        val ledReachY = (h * (if (isActive) 0.62f else 0.48f)).coerceAtLeast(10.dp.toPx())
        val streakTint = if (enabled && hasLedSlot) Autovex3DMath.lighten(vividAccent, 0.36f) else Color.Transparent
        var idx = 0
        while (sy < syEnd) {
            drawLine(
                color = if (idx % 2 == 0) Color(0x11CAD7E6) else Color(0x12030508),
                start = Offset(bx, sy),
                end = Offset(bx + w, sy),
                strokeWidth = 0.85f
            )

            // Riscos metálicos horizontais próximos ao LED captam luz direcional decrescente sem alocar Brush
            if (enabled && hasLedSlot && idx % 2 == 0) {
                val distY = (ledTop - sy).coerceAtLeast(0f)
                if (distY < ledReachY) {
                    val verticalFalloff = (1f - distY / ledReachY)
                    val falloffSq = verticalFalloff * verticalFalloff
                    val streakHalfW = (ledW * (0.72f + 0.58f * verticalFalloff)).coerceAtMost(w * 0.46f)
                    val streakAlpha = when {
                        isActive -> 0.24f * falloffSq * ledPressAtten
                        isPrimary -> 0.16f * falloffSq * ledPressAtten
                        else -> 0.13f * falloffSq * ledPressAtten
                    }
                    if (streakAlpha > 0.015f) {
                        val sx0 = (ledCenterX - streakHalfW).coerceAtLeast(bx + 1f)
                        val sx1 = (ledCenterX + streakHalfW).coerceAtMost(bx + w - 1f)
                        val span = sx1 - sx0
                        if (span > 4f) {
                            val coreStart = sx0 + span * 0.25f
                            val coreEnd = sx1 - span * 0.25f
                            val edgeColor = streakTint.copy(alpha = streakAlpha * 0.36f)
                            val coreColor = streakTint.copy(alpha = streakAlpha)
                            drawLine(color = edgeColor, start = Offset(sx0, sy), end = Offset(coreStart, sy), strokeWidth = 0.90f)
                            drawLine(color = coreColor, start = Offset(coreStart, sy), end = Offset(coreEnd, sy), strokeWidth = 0.90f)
                            drawLine(color = edgeColor, start = Offset(coreEnd, sy), end = Offset(sx1, sy), strokeWidth = 0.90f)
                        }
                    }
                }
            }
            sy += brushStep
            idx++
        }

        // Plano de espessura superior-esquerda iluminada (suavizado ao pressionar)
        val topBevelH = (h * 0.28f).coerceIn(5.dp.toPx(), 13.dp.toPx())
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFE4EEF8).copy(alpha = (if (!enabled) 0.03f else if (isPrimary) 0.24f else 0.17f) * pressShadeScale),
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
                    Color(0xFFD8E4F0).copy(alpha = (if (!enabled) 0.02f else if (isPrimary) 0.15f else 0.12f) * pressShadeScale),
                    Color.Transparent
                ),
                startX = bx,
                endX = bx + leftBevelW
            ),
            topLeft = Offset(bx, by),
            size = Size(leftBevelW, h)
        )

        // Chanfro inferior sutil sem transformar a lateral direita/inferior em faixa preta
        val bottomShadeH = (h * 0.18f).coerceIn(4.dp.toPx(), 8.dp.toPx())
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x1C000000)
                ),
                startY = by + h - bottomShadeH,
                endY = by + h
            ),
            topLeft = Offset(bx, by + h - bottomShadeH),
            size = Size(w, bottomShadeH)
        )

        // Reflexo especular metálico diagonal controlado
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.26f to Color(0xFFD0DCE8).copy(alpha = (if (!enabled) 0.02f else 0.07f) * pressShadeScale),
                    0.46f to Color(0xFFEAF2FA).copy(alpha = (if (!enabled) 0.03f else if (isPrimary) 0.14f else 0.11f) * pressShadeScale),
                    0.66f to Color.Transparent,
                    1.00f to Color.Transparent
                ),
                start = Offset(bx, by),
                end = Offset(bx + w, by + h * 0.86f)
            ),
            topLeft = Offset(bx, by),
            size = buttonSize
        )

        // Oclusão interna ao pressionar: afunda a face dentro do alojamento e atenua o brilho superficial
        if (p > 0.02f) {
            val pressTopH = (h * 0.38f).coerceAtLeast(9.dp.toPx())
            val pressLeftW = (w * 0.18f).coerceAtLeast(6.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0x7A000000).copy(alpha = 0.48f * p),
                        Color.Transparent
                    ),
                    startY = by,
                    endY = by + pressTopH
                ),
                topLeft = Offset(bx, by),
                size = Size(w, pressTopH)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0x61000000).copy(alpha = 0.38f * p),
                        Color.Transparent
                    ),
                    startX = bx,
                    endX = bx + pressLeftW
                ),
                topLeft = Offset(bx, by),
                size = Size(pressLeftW, h)
            )
        }

        // Estado SELECIONADO: leve realce direcional superior sem lavar o aço escuro nem formar halo artificial
        if (isActive) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to vividAccent.copy(alpha = 0.12f * ledPressAtten),
                        0.26f to Color.Transparent,
                        1.00f to Color.Transparent
                    ),
                    startY = by,
                    endY = by + h
                ),
                topLeft = Offset(bx, by),
                size = buttonSize
            )
        }

        // 3C. Filete LED embutido com canal fresado discreto e difusor linear de alta precisão
        if (hasLedSlot) {
            val slotPad = 1.1.dp.toPx()
            val ledCR = CornerRadius(ledH * 0.5f, ledH * 0.5f)
            val slotCR = CornerRadius((ledH + slotPad) * 0.5f, (ledH + slotPad) * 0.5f)

            // Alojamento escavado para o LED ficar fisicamente embutido no aço
            drawRoundRect(
                color = Color(0xA605070B),
                topLeft = Offset(ledLeft - slotPad, ledTop - slotPad * 0.65f),
                size = Size(ledW + slotPad * 2f, ledH + slotPad * 1.3f),
                cornerRadius = slotCR
            )

            if (enabled) {
                val ledEdgeColor = when {
                    isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.30f).copy(alpha = 0.92f * (1f - 0.25f * p))
                    isActive -> vividAccent.copy(alpha = 0.96f * (1f - 0.25f * p))
                    else -> vividAccent.copy(alpha = 0.84f * (1f - 0.25f * p))
                }
                val ledCoreColor = when {
                    isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.64f).copy(alpha = 0.96f * (1f - 0.25f * p))
                    isActive -> Autovex3DMath.lighten(vividAccent, 0.56f).copy(alpha = 0.98f * (1f - 0.25f * p))
                    else -> Autovex3DMath.lighten(vividAccent, 0.32f).copy(alpha = 0.92f * (1f - 0.25f * p))
                }
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(ledEdgeColor, ledCoreColor, ledEdgeColor),
                        startX = ledLeft,
                        endX = ledLeft + ledW
                    ),
                    topLeft = Offset(ledLeft, ledTop),
                    size = Size(ledW, ledH),
                    cornerRadius = ledCR
                )
            } else {
                drawRoundRect(
                    color = Color(0xFF262E38),
                    topLeft = Offset(ledLeft, ledTop),
                    size = Size(ledW, ledH),
                    cornerRadius = ledCR
                )
            }
        }
    }

    // =========================================================================
    // 4. ILUMINAÇÃO DIRECIONAL SUPERIOR/ESQUERDA + REFLEXOS DE CHANFRO + DIREITA
    // =========================================================================
    val rimInset = 0.72.dp.toPx()
    val topLeftRimPath = (scratchPaths?.topLeftRim ?: Path()).apply {
        reset()
        moveTo(bx + rimInset, by + h - cutPx)
        lineTo(bx + rimInset, by + cutPx + rimInset * 0.35f)
        lineTo(bx + cutPx + rimInset * 0.35f, by + rimInset)
        lineTo(bx + w - cutPx, by + rimInset)
        lineTo(bx + w - rimInset * 0.8f, by + cutPx * 0.72f)
    }

    val pressRimAtten = 1f - 0.72f * p
    val topLeftHighlightColor = when {
        !enabled -> Color(0xFF8A98A8).copy(alpha = 0.14f)
        isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.68f).copy(alpha = 0.90f * pressRimAtten)
        isActive -> Autovex3DMath.lighten(vividAccent, 0.52f).copy(alpha = 0.94f * pressRimAtten)
        else -> Color(0xFFE4EEF8).copy(alpha = 0.78f * pressRimAtten)
    }

    drawPath(
        path = topLeftRimPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to topLeftHighlightColor,
                0.68f to topLeftHighlightColor.copy(alpha = topLeftHighlightColor.alpha * 0.74f),
                1.00f to topLeftHighlightColor.copy(alpha = topLeftHighlightColor.alpha * 0.34f)
            ),
            start = Offset(bx, by),
            end = Offset(bx + w * 0.94f, by + h * 0.80f)
        ),
        style = Stroke(width = if (isActive) 1.60.dp.toPx() else 1.30.dp.toPx(), cap = StrokeCap.Round)
    )

    // Pequeno reflexo metálico dedicado no chanfro superior-esquerdo e na faceta lateral esquerda
    if (enabled && cutPx >= 3.dp.toPx()) {
        val chamferGlintColor = when {
            isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.76f).copy(alpha = 0.78f * pressRimAtten)
            isActive -> lerp(Color(0xFFF0F6FC), Autovex3DMath.lighten(vividAccent, 0.56f), 0.55f).copy(alpha = 0.82f * pressRimAtten)
            else -> Color(0xFFF0F6FC).copy(alpha = 0.64f * pressRimAtten)
        }
        drawLine(
            color = chamferGlintColor,
            start = Offset(bx + rimInset, by + cutPx),
            end = Offset(bx + cutPx, by + rimInset),
            strokeWidth = 1.45.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Micro-reflexo especular discreto no chanfro superior-direito acompanhando a luz rasante
        drawLine(
            color = (if (isActive) vividAccent else Color(0xFFD6E3F0)).copy(alpha = (if (isActive) 0.48f else 0.36f) * pressRimAtten),
            start = Offset(bx + w - cutPx, by + rimInset),
            end = Offset(bx + w - rimInset, by + cutPx),
            strokeWidth = 1.05.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Iluminação discreta de contorno metálico na lateral direita e chanfro inferior-direito
    // (evidencia a quina da peça e impede que a lateral direita se funda com a sombra projetada)
    val rightBottomRimPath = (scratchPaths?.rightBottomRim ?: Path()).apply {
        reset()
        moveTo(bx + w - rimInset, by + cutPx * 0.72f)
        lineTo(bx + w - rimInset, by + h - cutPx)
        lineTo(bx + w - cutPx, by + h - rimInset)
        lineTo(bx + cutPx, by + h - rimInset)
    }
    val rightEdgeColor = when {
        !enabled -> Color(0xFF6B7988).copy(alpha = 0.16f)
        isPrimary && !isLightAccent -> Autovex3DMath.lighten(vividAccent, 0.36f).copy(alpha = 0.62f * (1f - 0.45f * p))
        isActive -> Autovex3DMath.lighten(vividAccent, 0.42f).copy(alpha = 0.70f * (1f - 0.45f * p))
        else -> Color(0xFFAABBD0).copy(alpha = 0.48f * (1f - 0.45f * p))
    }
    drawPath(
        path = rightBottomRimPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to rightEdgeColor.copy(alpha = rightEdgeColor.alpha * 0.92f),
                0.42f to rightEdgeColor,
                0.78f to rightEdgeColor.copy(alpha = rightEdgeColor.alpha * 0.64f),
                1.00f to rightEdgeColor.copy(alpha = rightEdgeColor.alpha * 0.26f)
            ),
            start = Offset(bx + w, by + cutPx),
            end = Offset(bx + cutPx, by + h)
        ),
        style = Stroke(width = 0.95.dp.toPx(), cap = StrokeCap.Round)
    )

    // Reflexo sutil do LED no chanfro inferior central (integra o LED à aresta metálica inferior)
    if (enabled && hasLedSlot && w > cutPx * 2f + 10.dp.toPx()) {
        val bottomBounceSpan = (ledW * 1.45f).coerceAtMost(w - cutPx * 2f - 4.dp.toPx())
        val bStart = ledCenterX - bottomBounceSpan * 0.5f
        val bEnd = ledCenterX + bottomBounceSpan * 0.5f
        val bottomBounceAlpha = when {
            isActive -> 0.56f * ledPressAtten
            isPrimary -> 0.42f * ledPressAtten
            else -> 0.30f * ledPressAtten
        }
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Autovex3DMath.lighten(vividAccent, 0.34f).copy(alpha = bottomBounceAlpha),
                    Color.Transparent
                ),
                startX = bStart,
                endX = bEnd
            ),
            start = Offset(bStart, by + h - rimInset),
            end = Offset(bEnd, by + h - rimInset),
            strokeWidth = 1.10.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Realce de borda superior focado no estado SELECIONADO para distinção imediata sem lavar o metal
    if (isActive && w > cutPx * 2f + 8.dp.toPx()) {
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Autovex3DMath.lighten(vividAccent, 0.52f).copy(alpha = 0.88f * pressRimAtten),
                    Color.Transparent
                ),
                startX = bx + cutPx,
                endX = bx + w - cutPx
            ),
            start = Offset(bx + cutPx, by + 1.15.dp.toPx()),
            end = Offset(bx + w - cutPx, by + 1.15.dp.toPx()),
            strokeWidth = 1.35.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
