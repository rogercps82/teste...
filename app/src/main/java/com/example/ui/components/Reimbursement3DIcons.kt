package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.animations.autovexPressScale
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen

/**
 * Ícones Premium 3D em Aço Escovado Grafite (SPORT DARK BRUSHED STEEL)
 * para Reembolso por KM, Reembolso de Pedágio e Receitas Manuais.
 *
 * Construção visual padronizada (mesma família tridimensional):
 * - Moldura octogonal chanfrada em alto-relevo com sombra projetada coerente (inferior/direita).
 * - Face de aço escovado grafite escuro com estriado metálico fino e reflexo especular diagonal.
 * - Chanfro metálico nítido (iluminação superior/esquerda + contorno acetinado direito/inferior).
 * - Cavidade interna fresada em baixo-relevo com pictograma metálico esculpido de alta leitura.
 * - Reflexo LED direcional discreto integrado ao metal (sem vidro, cristal, neon artificial ou emoji).
 */

private val SteelHighlightTop = Color(0xFFD5E0EC)
private val SteelMidFace = Color(0xFF28303A)
private val SteelTopFace = Color(0xFF3E4856)
private val SteelBottomFace = Color(0xFF141920)
private val SteelExtrusion = Color(0xFF0E1319)
private val SteelRightRim = Color(0xFF6B7B8C)
private val SteelCavityTop = Color(0xFF0A0E13)
private val SteelCavityBottom = Color(0xFF171D26)

/**
 * Desenha a base tridimensional compartilhada (emblema octogonal usinado em aço escovado).
 * Retorna o retângulo útil interno (cavidade) onde o símbolo específico é esculpido.
 */
private fun DrawScope.drawMachined3DEmblemBase(
    ledAccent: Color,
    outerPath: Path,
    extrudePath: Path,
    innerPath: Path
): Pair<Offset, Size> {
    val w = size.width
    val h = size.height
    val padLeft = w * 0.04f
    val padTop = h * 0.04f
    val bodyW = w * 0.87f
    val bodyH = h * 0.87f
    val cut = minOf(bodyW, bodyH) * 0.22f
    val extrudeX = w * 0.045f
    val extrudeY = h * 0.065f

    // 1. Sombra projetada direcional (inferior/direita, sem escurecer a lateral em bloco preto)
    buildOctagonalChamferPath(
        left = padLeft + extrudeX * 1.45f,
        top = padTop + extrudeY * 1.38f,
        width = bodyW,
        height = bodyH,
        cutPx = cut,
        outPath = extrudePath
    )
    drawPath(path = extrudePath, color = Color(0x88030508))

    // 2. Espessura física usinada 3D (bloco extrudado inferior/direito)
    buildOctagonalChamferPath(
        left = padLeft + extrudeX,
        top = padTop + extrudeY,
        width = bodyW,
        height = bodyH,
        cutPx = cut,
        outPath = extrudePath
    )
    drawPath(
        path = extrudePath,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF2E3743), SteelExtrusion, Color(0xFF242D38)),
            start = Offset(padLeft, padTop),
            end = Offset(padLeft + bodyW + extrudeX, padTop + bodyH + extrudeY)
        )
    )
    // Contorno metálico discreto na borda inferior/direita da extrusão para destacar o alto-relevo
    drawPath(
        path = extrudePath,
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, SteelRightRim.copy(alpha = 0.42f), ledAccent.copy(alpha = 0.24f)),
            start = Offset(padLeft, padTop),
            end = Offset(padLeft + bodyW + extrudeX, padTop + bodyH + extrudeY)
        ),
        style = Stroke(width = (w * 0.028f).coerceAtLeast(0.8f))
    )

    // 3. Face principal de aço escovado grafite escuro
    buildOctagonalChamferPath(
        left = padLeft,
        top = padTop,
        width = bodyW,
        height = bodyH,
        cutPx = cut,
        outPath = outerPath
    )
    drawPath(
        path = outerPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to SteelTopFace,
                0.35f to SteelMidFace,
                0.78f to Color(0xFF1A2029),
                1.00f to SteelBottomFace
            ),
            start = Offset(padLeft, padTop),
            end = Offset(padLeft + bodyW, padTop + bodyH)
        )
    )

    // 4. Textura de aço escovado + reflexo LED direcional suave integrado ao metal
    clipPath(outerPath) {
        val grainStep = (bodyH / 14f).coerceAtLeast(1.8f)
        var y = padTop + grainStep * 0.5f
        var idx = 0
        while (y < padTop + bodyH) {
            drawLine(
                color = if (idx % 2 == 0) Color(0x16FFFFFF) else Color(0x14000000),
                start = Offset(padLeft, y),
                end = Offset(padLeft + bodyW, y),
                strokeWidth = (grainStep * 0.32f).coerceAtLeast(0.6f)
            )
            y += grainStep
            idx++
        }

        // Reflexo LED direcional discreto vindo do canto superior-esquerdo/base sobre o aço
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to ledAccent.copy(alpha = 0.26f),
                    0.55f to ledAccent.copy(alpha = 0.08f),
                    1.00f to Color.Transparent
                ),
                center = Offset(padLeft + bodyW * 0.22f, padTop + bodyH * 0.16f),
                radius = bodyW * 0.85f
            ),
            topLeft = Offset(padLeft, padTop),
            size = Size(bodyW, bodyH)
        )

        // Faixa especular metálica diagonal muito sutil
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.38f to Color(0x18E4EEF8),
                    0.52f to Color(0x09FFFFFF),
                    1.00f to Color.Transparent
                ),
                start = Offset(padLeft, padTop),
                end = Offset(padLeft + bodyW, padTop + bodyH)
            ),
            topLeft = Offset(padLeft, padTop),
            size = Size(bodyW, bodyH)
        )
    }

    // 5. Chanfro externo usinado (luz superior/esquerda + aço acetinado direita/inferior)
    drawPath(
        path = outerPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to SteelHighlightTop.copy(alpha = 0.88f),
                0.35f to ledAccent.copy(alpha = 0.52f),
                0.72f to SteelRightRim.copy(alpha = 0.50f),
                1.00f to Color(0xFF3A4452)
            ),
            start = Offset(padLeft, padTop),
            end = Offset(padLeft + bodyW, padTop + bodyH)
        ),
        style = Stroke(width = (w * 0.036f).coerceAtLeast(1.05f), join = StrokeJoin.Miter)
    )

    // 6. Cavidade interna fresada em baixo-relevo
    val inset = bodyW * 0.12f
    val innerLeft = padLeft + inset
    val innerTop = padTop + inset
    val innerW = bodyW - inset * 2f
    val innerH = bodyH - inset * 2f
    val innerCut = (cut * 0.72f).coerceAtLeast(2f)

    buildOctagonalChamferPath(
        left = innerLeft,
        top = innerTop,
        width = innerW,
        height = innerH,
        cutPx = innerCut,
        outPath = innerPath
    )
    drawPath(
        path = innerPath,
        brush = Brush.linearGradient(
            colors = listOf(SteelCavityTop, Color(0xFF10151D), SteelCavityBottom),
            start = Offset(innerLeft, innerTop),
            end = Offset(innerLeft + innerW, innerTop + innerH)
        )
    )
    // Borda interna do baixo-relevo (sombra superior-esquerda, rebote metálico inferior-direita)
    drawPath(
        path = innerPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xCC040609),
                0.45f to Color(0x44040609),
                0.78f to SteelRightRim.copy(alpha = 0.36f),
                1.00f to ledAccent.copy(alpha = 0.44f)
            ),
            start = Offset(innerLeft, innerTop),
            end = Offset(innerLeft + innerW, innerTop + innerH)
        ),
        style = Stroke(width = (w * 0.026f).coerceAtLeast(0.8f))
    )

    // Filete LED discreto integrado na base do chanfro
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                ledAccent.copy(alpha = 0.85f),
                Color.Transparent
            ),
            startX = innerLeft + innerW * 0.12f,
            endX = innerLeft + innerW * 0.88f
        ),
        start = Offset(innerLeft + innerW * 0.14f, padTop + bodyH - w * 0.032f),
        end = Offset(innerLeft + innerW * 0.86f, padTop + bodyH - w * 0.032f),
        strokeWidth = (w * 0.032f).coerceAtLeast(1.0f),
        cap = StrokeCap.Round
    )

    return Offset(innerLeft, innerTop) to Size(innerW, innerH)
}

/**
 * Ícone 3D Premium de Reembolso por KM:
 * Emblema metálico em aço escovado com pista rodoviária em perspectiva + marco de rota/KM
 * e reflexo LED azul discreto compatível com a paleta do AUTOVEX 2.0.
 */
@Composable
fun AutovexKmReimbursementIcon(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    accentColor: Color = ElectricBlue,
    contentDescriptionText: String = "Reembolso por KM",
    testTag: String? = null
) {
    val outerPath = remember { Path() }
    val extrudePath = remember { Path() }
    val innerPath = remember { Path() }
    val roadPath = remember { Path() }
    val pinPath = remember { Path() }

    val semanticModifier = modifier
        .size(size)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .semantics { contentDescription = contentDescriptionText }

    Canvas(modifier = semanticModifier) {
        val (innerOrigin, innerSize) = drawMachined3DEmblemBase(
            ledAccent = accentColor,
            outerPath = outerPath,
            extrudePath = extrudePath,
            innerPath = innerPath
        )

        val left = innerOrigin.x
        val top = innerOrigin.y
        val iw = innerSize.width
        val ih = innerSize.height
        val cx = left + iw * 0.50f

        // Halo azul direcional muito sutil atrás da pista
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(cx, top + ih * 0.42f),
                radius = iw * 0.48f
            ),
            radius = iw * 0.48f,
            center = Offset(cx, top + ih * 0.42f)
        )

        // 1. Pista rodoviária em perspectiva 3D (faixa trapezoidal metálica)
        val roadTopY = top + ih * 0.40f
        val roadBotY = top + ih * 0.90f
        val topHalfW = iw * 0.13f
        val botHalfW = iw * 0.40f

        // Sombra projetada da pista
        roadPath.reset()
        roadPath.moveTo(cx - topHalfW + iw * 0.03f, roadTopY + ih * 0.04f)
        roadPath.lineTo(cx + topHalfW + iw * 0.03f, roadTopY + ih * 0.04f)
        roadPath.lineTo(cx + botHalfW + iw * 0.03f, roadBotY + ih * 0.03f)
        roadPath.lineTo(cx - botHalfW + iw * 0.03f, roadBotY + ih * 0.03f)
        roadPath.close()
        drawPath(path = roadPath, color = Color(0x80030508))

        // Corpo da rodovia (aço grafite polido)
        roadPath.reset()
        roadPath.moveTo(cx - topHalfW, roadTopY)
        roadPath.lineTo(cx + topHalfW, roadTopY)
        roadPath.lineTo(cx + botHalfW, roadBotY)
        roadPath.lineTo(cx - botHalfW, roadBotY)
        roadPath.close()
        drawPath(
            path = roadPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF435162), Color(0xFF27313D), Color(0xFF1A212B)),
                startY = roadTopY,
                endY = roadBotY
            )
        )

        // Acostamentos metálicos brilhantes em alto-relevo nas duas laterais da pista
        val edgeStroke = (iw * 0.075f).coerceAtLeast(1.3f)
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(SteelHighlightTop, Color(0xFF8C9EB1)),
                startY = roadTopY,
                endY = roadBotY
            ),
            start = Offset(cx - topHalfW, roadTopY),
            end = Offset(cx - botHalfW, roadBotY),
            strokeWidth = edgeStroke,
            cap = StrokeCap.Round
        )
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.85f), Color(0xFFB5C7DA)),
                startY = roadTopY,
                endY = roadBotY
            ),
            start = Offset(cx + topHalfW, roadTopY),
            end = Offset(cx + botHalfW, roadBotY),
            strokeWidth = edgeStroke,
            cap = StrokeCap.Round
        )

        // Faixa central tracejada em perspectiva (3 traços progressivos de alta legibilidade)
        val dash1Top = roadTopY + (roadBotY - roadTopY) * 0.12f
        val dash1Bot = roadTopY + (roadBotY - roadTopY) * 0.28f
        val dash2Top = roadTopY + (roadBotY - roadTopY) * 0.42f
        val dash2Bot = roadTopY + (roadBotY - roadTopY) * 0.62f
        val dash3Top = roadTopY + (roadBotY - roadTopY) * 0.74f
        val dash3Bot = roadTopY + (roadBotY - roadTopY) * 0.92f

        drawLine(
            color = accentColor.copy(alpha = 0.95f),
            start = Offset(cx, dash1Top),
            end = Offset(cx, dash1Bot),
            strokeWidth = (iw * 0.055f).coerceAtLeast(1.0f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFEAF2FA),
            start = Offset(cx, dash2Top),
            end = Offset(cx, dash2Bot),
            strokeWidth = (iw * 0.068f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFF4F8FC),
            start = Offset(cx, dash3Top),
            end = Offset(cx, dash3Bot),
            strokeWidth = (iw * 0.082f).coerceAtLeast(1.4f),
            cap = StrokeCap.Round
        )

        // 2. Marco metálico de rota / quilometragem acima do horizonte da pista
        val pinCenterY = top + ih * 0.25f
        val pinR = iw * 0.17f

        // Sombra do marcador
        pinPath.reset()
        pinPath.moveTo(cx + iw * 0.025f, top + ih * 0.47f)
        pinPath.lineTo(cx - pinR * 0.85f + iw * 0.025f, pinCenterY + pinR * 0.45f)
        pinPath.lineTo(cx + pinR * 0.85f + iw * 0.025f, pinCenterY + pinR * 0.45f)
        pinPath.close()
        drawPath(path = pinPath, color = Color(0x88030508))

        // Ponta inferior metálica do pin
        pinPath.reset()
        pinPath.moveTo(cx, top + ih * 0.44f)
        pinPath.lineTo(cx - pinR * 0.82f, pinCenterY + pinR * 0.34f)
        pinPath.lineTo(cx + pinR * 0.82f, pinCenterY + pinR * 0.34f)
        pinPath.close()
        drawPath(
            path = pinPath,
            brush = Brush.linearGradient(
                colors = listOf(SteelHighlightTop, Color(0xFF7B8FA4)),
                start = Offset(cx - pinR, pinCenterY),
                end = Offset(cx + pinR, top + ih * 0.44f)
            )
        )

        // Cabeça metálica 3D do pin de rota
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFF3F8FD),
                    0.48f to Color(0xFFB3C3D4),
                    1.00f to Color(0xFF4F5E6F)
                ),
                center = Offset(cx - pinR * 0.30f, pinCenterY - pinR * 0.30f),
                radius = pinR * 1.25f
            ),
            radius = pinR,
            center = Offset(cx, pinCenterY)
        )

        // Núcleo LED azul discreto do marcador de rota
        drawCircle(
            color = accentColor,
            radius = pinR * 0.46f,
            center = Offset(cx, pinCenterY)
        )
        drawCircle(
            color = Color(0xFFEAF6FF),
            radius = pinR * 0.20f,
            center = Offset(cx - pinR * 0.12f, pinCenterY - pinR * 0.12f)
        )
    }
}

/**
 * Ícone 3D Premium de Reembolso de Pedágio:
 * Pertence exatamente à mesma família metálica do ícone de KM (mesma geometria, luz e sombras),
 * porém esculpido como cabine + pórtico rodoviário com cancela inclinada e tarifa destacada,
 * garantindo diferenciação imediata mesmo em tamanhos compactos.
 */
@Composable
fun AutovexTollReimbursementIcon(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    accentColor: Color = StatusAmber,
    contentDescriptionText: String = "Reembolso de Pedágio",
    testTag: String? = null
) {
    val outerPath = remember { Path() }
    val extrudePath = remember { Path() }
    val innerPath = remember { Path() }
    val boothPath = remember { Path() }

    val semanticModifier = modifier
        .size(size)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .semantics { contentDescription = contentDescriptionText }

    Canvas(modifier = semanticModifier) {
        val (innerOrigin, innerSize) = drawMachined3DEmblemBase(
            ledAccent = accentColor,
            outerPath = outerPath,
            extrudePath = extrudePath,
            innerPath = innerPath
        )

        val left = innerOrigin.x
        val top = innerOrigin.y
        val iw = innerSize.width
        val ih = innerSize.height

        // 1. Pórtico / marquise superior de pedágio (viga metálica horizontal 3D)
        val canopyLeft = left + iw * 0.08f
        val canopyTop = top + ih * 0.14f
        val canopyW = iw * 0.84f
        val canopyH = ih * 0.17f

        // Sombra da marquise
        drawRoundRect(
            color = Color(0x88030508),
            topLeft = Offset(canopyLeft + iw * 0.03f, canopyTop + ih * 0.05f),
            size = Size(canopyW, canopyH),
            cornerRadius = CornerRadius(iw * 0.05f, iw * 0.05f)
        )
        // Corpo metálico da marquise
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE3ECF5), Color(0xFF9AAABB), Color(0xFF53606F)),
                startY = canopyTop,
                endY = canopyTop + canopyH
            ),
            topLeft = Offset(canopyLeft, canopyTop),
            size = Size(canopyW, canopyH),
            cornerRadius = CornerRadius(iw * 0.05f, iw * 0.05f)
        )
        // Filete LED âmbar discreto na face da marquise
        drawLine(
            color = accentColor,
            start = Offset(canopyLeft + canopyW * 0.16f, canopyTop + canopyH * 0.54f),
            end = Offset(canopyLeft + canopyW * 0.84f, canopyTop + canopyH * 0.54f),
            strokeWidth = (ih * 0.05f).coerceAtLeast(1.1f),
            cap = StrokeCap.Round
        )

        // 2. Cabine de pedágio usinada à esquerda (pilar metálico + janela em baixo-relevo)
        val boothLeft = left + iw * 0.13f
        val boothTop = canopyTop + canopyH - ih * 0.02f
        val boothW = iw * 0.28f
        val boothH = ih * 0.55f

        // Sombra da cabine
        drawRoundRect(
            color = Color(0x88030508),
            topLeft = Offset(boothLeft + iw * 0.035f, boothTop + ih * 0.04f),
            size = Size(boothW, boothH),
            cornerRadius = CornerRadius(iw * 0.04f, iw * 0.04f)
        )
        // Corpo metálico da cabine
        boothPath.reset()
        boothPath.moveTo(boothLeft, boothTop)
        boothPath.lineTo(boothLeft + boothW, boothTop)
        boothPath.lineTo(boothLeft + boothW, boothTop + boothH)
        boothPath.lineTo(boothLeft, boothTop + boothH)
        boothPath.close()
        drawPath(
            path = boothPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFC9D6E3), Color(0xFF7D8D9F), Color(0xFF434E5B)),
                start = Offset(boothLeft, boothTop),
                end = Offset(boothLeft + boothW, boothTop + boothH)
            )
        )
        // Janela escavada escura da cabine
        drawRoundRect(
            color = Color(0xFF10161F),
            topLeft = Offset(boothLeft + boothW * 0.18f, boothTop + boothH * 0.16f),
            size = Size(boothW * 0.64f, boothH * 0.34f),
            cornerRadius = CornerRadius(iw * 0.025f, iw * 0.025f)
        )
        // Reflexo sutil no vidro/moldura da cabine
        drawLine(
            color = accentColor.copy(alpha = 0.65f),
            start = Offset(boothLeft + boothW * 0.22f, boothTop + boothH * 0.50f),
            end = Offset(boothLeft + boothW * 0.78f, boothTop + boothH * 0.50f),
            strokeWidth = (ih * 0.03f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )

        // 3. Cancela de pedágio 3D inclinada (barra diagonal com listras metálicas + âmbar)
        val pivot = Offset(boothLeft + boothW * 0.92f, boothTop + boothH * 0.66f)
        val armEnd = Offset(left + iw * 0.89f, boothTop + boothH * 0.18f)
        val armStroke = (iw * 0.115f).coerceAtLeast(2.1f)

        // Sombra da cancela
        drawLine(
            color = Color(0x88030508),
            start = Offset(pivot.x + iw * 0.02f, pivot.y + ih * 0.07f),
            end = Offset(armEnd.x + iw * 0.02f, armEnd.y + ih * 0.07f),
            strokeWidth = armStroke,
            cap = StrokeCap.Round
        )
        // Barra principal metálica da cancela
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF2F7FC), Color(0xFFB7C6D6)),
                start = pivot,
                end = armEnd
            ),
            start = pivot,
            end = armEnd,
            strokeWidth = armStroke,
            cap = StrokeCap.Round
        )
        // Dois segmentos de sinalização rodoviária âmbar-ouro sobre a barra
        val seg1Start = Offset(
            pivot.x + (armEnd.x - pivot.x) * 0.24f,
            pivot.y + (armEnd.y - pivot.y) * 0.24f
        )
        val seg1End = Offset(
            pivot.x + (armEnd.x - pivot.x) * 0.44f,
            pivot.y + (armEnd.y - pivot.y) * 0.44f
        )
        val seg2Start = Offset(
            pivot.x + (armEnd.x - pivot.x) * 0.64f,
            pivot.y + (armEnd.y - pivot.y) * 0.64f
        )
        val seg2End = Offset(
            pivot.x + (armEnd.x - pivot.x) * 0.84f,
            pivot.y + (armEnd.y - pivot.y) * 0.84f
        )
        drawLine(
            color = accentColor,
            start = seg1Start,
            end = seg1End,
            strokeWidth = armStroke * 0.86f,
            cap = StrokeCap.Butt
        )
        drawLine(
            color = accentColor,
            start = seg2Start,
            end = seg2End,
            strokeWidth = armStroke * 0.86f,
            cap = StrokeCap.Butt
        )

        // Pivô metálico usinado da cancela
        val pivotR = (iw * 0.085f).coerceAtLeast(1.8f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFF2F7FC), Color(0xFF6B7B8C), Color(0xFF28313C)),
                center = Offset(pivot.x - pivotR * 0.25f, pivot.y - pivotR * 0.25f),
                radius = pivotR * 1.25f
            ),
            radius = pivotR,
            center = pivot
        )

        // 4. Selo compacto de tarifa / moeda metálica no canto inferior direito da pista
        val coinCenter = Offset(left + iw * 0.76f, top + ih * 0.72f)
        val coinR = iw * 0.135f
        drawCircle(
            color = Color(0x88030508),
            radius = coinR,
            center = Offset(coinCenter.x + iw * 0.02f, coinCenter.y + ih * 0.03f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE0A3), accentColor, Color(0xFF8C5A16)),
                center = Offset(coinCenter.x - coinR * 0.28f, coinCenter.y - coinR * 0.28f),
                radius = coinR * 1.3f
            ),
            radius = coinR,
            center = coinCenter
        )
        drawCircle(
            color = Color(0xFF231807),
            radius = coinR * 0.42f,
            center = coinCenter,
            style = Stroke(width = (iw * 0.032f).coerceAtLeast(0.8f))
        )

        // 5. Base metálica da pista sob a cabine
        val baseY = boothTop + boothH + ih * 0.03f
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF5D6C7C), Color(0xFFB3C2D2), Color(0xFF475361)),
                startX = left + iw * 0.08f,
                endX = left + iw * 0.92f
            ),
            start = Offset(left + iw * 0.08f, baseY),
            end = Offset(left + iw * 0.92f, baseY),
            strokeWidth = (ih * 0.055f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Ícone 3D complementar da mesma família em aço escovado para receitas manuais
 * (garante uniformidade visual na tela de Receitas).
 */
@Composable
fun AutovexManualRevenueIcon(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    accentColor: Color = StatusGreen,
    contentDescriptionText: String = "Receita Manual",
    testTag: String? = null
) {
    val outerPath = remember { Path() }
    val extrudePath = remember { Path() }
    val innerPath = remember { Path() }

    val semanticModifier = modifier
        .size(size)
        .let { if (testTag != null) it.testTag(testTag) else it }
        .semantics { contentDescription = contentDescriptionText }

    Canvas(modifier = semanticModifier) {
        val (innerOrigin, innerSize) = drawMachined3DEmblemBase(
            ledAccent = accentColor,
            outerPath = outerPath,
            extrudePath = extrudePath,
            innerPath = innerPath
        )
        val cx = innerOrigin.x + innerSize.width * 0.50f
        val cy = innerOrigin.y + innerSize.height * 0.50f
        val r = minOf(innerSize.width, innerSize.height) * 0.30f

        drawCircle(
            color = Color(0x88030508),
            radius = r,
            center = Offset(cx + r * 0.12f, cy + r * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE7F0FA), Color(0xFF8C9EB1), Color(0xFF3E4856)),
                center = Offset(cx - r * 0.28f, cy - r * 0.28f),
                radius = r * 1.3f
            ),
            radius = r,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = accentColor,
            radius = r * 0.56f,
            center = Offset(cx, cy),
            style = Stroke(width = (r * 0.22f).coerceAtLeast(1.2f))
        )
        drawLine(
            color = Color(0xFFF3F8FD),
            start = Offset(cx, cy - r * 0.42f),
            end = Offset(cx, cy + r * 0.42f),
            strokeWidth = (r * 0.18f).coerceAtLeast(1.1f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Despachante conveniente por categoria de `RevenueEntryEntity`.
 */
@Composable
fun AutovexReimbursementCategoryIcon(
    category: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    testTag: String? = null
) {
    when (category) {
        "KM_REIMBURSEMENT" -> AutovexKmReimbursementIcon(
            modifier = modifier,
            size = size,
            testTag = testTag
        )
        "TOLL_REIMBURSEMENT" -> AutovexTollReimbursementIcon(
            modifier = modifier,
            size = size,
            testTag = testTag
        )
        else -> AutovexManualRevenueIcon(
            modifier = modifier,
            size = size,
            testTag = testTag
        )
    }
}

/**
 * Checkbox chanfrado em aço escovado grafite com largura horizontal compacta e altura de toque
 * confortável, aproximando-o do ícone da categoria sem desperdiçar espaço lateral no card.
 */
@Composable
fun AutovexMachinedCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    accentColor: Color,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    visualSize: Dp = 16.dp,
    touchWidth: Dp = 48.dp,
    touchHeight: Dp = 48.dp,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val boxPath = remember { Path() }
    val checkPath = remember { Path() }
    val effectiveTouchWidth = touchWidth.coerceAtLeast(48.dp)
    val effectiveTouchHeight = touchHeight.coerceAtLeast(48.dp)

    Box(
        modifier = modifier
            .size(width = effectiveTouchWidth, height = effectiveTouchHeight)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .autovexPressScale(interactionSource)
            .semantics {
                role = Role.Checkbox
                contentDescription = contentDescriptionText
                stateDescription = if (checked) "Selecionado" else "Não selecionado"
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = if (enabled) ripple(bounded = false, radius = 24.dp, color = accentColor) else null,
                onClick = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(visualSize)) {
            val w = size.width
            val h = size.height
            val cut = w * 0.22f

            buildOctagonalChamferPath(
                left = 1f,
                top = 1f,
                width = w - 2f,
                height = h - 2f,
                cutPx = cut,
                outPath = boxPath
            )

            if (checked) {
                drawPath(
                    path = boxPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (enabled) 0.92f else 0.42f),
                            Autovex3DMath.darken(accentColor, 0.35f).copy(alpha = if (enabled) 0.95f else 0.45f)
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                drawPath(
                    path = boxPath,
                    color = SteelHighlightTop.copy(alpha = if (enabled) 0.85f else 0.35f),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                checkPath.reset()
                checkPath.moveTo(w * 0.24f, h * 0.52f)
                checkPath.lineTo(w * 0.44f, h * 0.72f)
                checkPath.lineTo(w * 0.78f, h * 0.31f)
                drawPath(
                    path = checkPath,
                    color = Color(0xFF0A0E13),
                    style = Stroke(
                        width = 2.0.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            } else {
                drawPath(
                    path = boxPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF0B0F14), Color(0xFF1A212B)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                drawPath(
                    path = boxPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF536070).copy(alpha = if (enabled) 0.85f else 0.35f),
                            Color(0xFF9FB0C2).copy(alpha = if (enabled) 0.72f else 0.28f)
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    ),
                    style = Stroke(width = 1.15.dp.toPx())
                )
            }
        }
    }
}

/**
 * Botão de ação compacto e discreto em aço escovado grafite para cards de reembolso
 * (ex.: registrar pagamento/editar ou excluir), preservando toque acessível sem ocupar coluna larga
 * nem aumentar a altura do card.
 */
@Composable
fun AutovexCompactCardIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFFD6E0EB),
    accentColor: Color = Color(0xFF7B8C9E),
    enabled: Boolean = true,
    visualSize: Dp = 24.dp,
    touchWidth: Dp = 48.dp,
    touchHeight: Dp = 48.dp,
    iconSize: Dp = 14.dp,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val framePath = remember { Path() }
    val effectiveTouchWidth = touchWidth.coerceAtLeast(48.dp)
    val effectiveTouchHeight = touchHeight.coerceAtLeast(48.dp)

    Box(
        modifier = modifier
            .size(width = effectiveTouchWidth, height = effectiveTouchHeight)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .autovexPressScale(interactionSource)
            .semantics {
                role = Role.Button
                contentDescription = contentDescriptionText
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = if (enabled) ripple(bounded = false, radius = 24.dp, color = accentColor) else null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(visualSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val cut = w * 0.22f
                buildOctagonalChamferPath(
                    left = 0.8f,
                    top = 0.8f,
                    width = w - 1.6f,
                    height = h - 1.6f,
                    cutPx = cut,
                    outPath = framePath
                )
                drawPath(
                    path = framePath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF232B35), Color(0xFF131820)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                drawPath(
                    path = framePath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            SteelHighlightTop.copy(alpha = if (enabled) 0.45f else 0.18f),
                            accentColor.copy(alpha = if (enabled) 0.55f else 0.22f)
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    ),
                    style = Stroke(width = 1.0.dp.toPx())
                )
            }
            androidx.compose.material3.Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) tint else Color(0xFF778494),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Formata o título de exibição de um card de reembolso (somente camada visual, sem alterar
 * persistência), avaliando se o texto excede o comprimento confortável de uma linha e aplicando
 * abreviações limpas ("Reemb. KM", "Reemb. Ped.", "pass.") para preservar a leitura da rota.
 */
fun formatCompactReimbursementTitle(
    rawDescription: String,
    category: String,
    maxCharsWithoutAbbrev: Int = 26
): String {
    val trimmed = rawDescription.trim()
    if (trimmed.length <= maxCharsWithoutAbbrev) return trimmed

    var formatted = trimmed
        .replace(Regex("(?i)^Reembolso\\s+de\\s+KM\\s*:?\\s*"), "Reemb. KM: ")
        .replace(Regex("(?i)^Reembolso\\s+KM\\s*:?\\s*"), "Reemb. KM: ")
        .replace(Regex("(?i)^Reembolso\\s+de\\s+Ped[aá]gios?\\s*:?\\s*"), "Reemb. Ped.: ")
        .replace(Regex("(?i)^Reembolso\\s+Ped[aá]gios?\\s*:?\\s*"), "Reemb. Ped.: ")
        .replace(Regex("(?i)^Ped[aá]gios?\\s+Viagem\\s*:?\\s*"), "Reemb. Ped.: ")

    // Se ainda longo após abreviar o prefixo principal, compacta sufixos verbosos preservando a rota
    if (formatted.length > 36) {
        formatted = formatted
            .replace(Regex("(?i)\\bpassagens\\b"), "pass.")
            .replace(Regex("(?i)\\bpassagem\\b"), "pass.")
    }

    // Remove espaço extra antes de dois-pontos ou duplicado
    return formatted.replace(Regex("\\s{2,}"), " ").trim()
}

fun formatCompactReimbursementCategoryLabel(category: String): String = when (category) {
    "KM_REIMBURSEMENT" -> "Reemb. KM"
    "TOLL_REIMBURSEMENT" -> "Reemb. Ped."
    else -> "Receita Manual"
}
