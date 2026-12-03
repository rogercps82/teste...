package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LocalFuelVisualTheme

/**
 * Motor de Materiais Físicos INDUSTRIAIS AUTOMOTIVOS 3D USINADOS — AUTOVEX 2.0:
 * Reproduz a construção tridimensional de painéis automotivos metálicos físicos:
 * - Geometria octogonal chanfrada a 45° (bordas facetadas usinadas, não retângulos planos).
 * - Cards em AÇO ESCOVADO E ALUMÍNIO INDUSTRIAL em ALTO-RELEVO 3D real:
 *   moldura externa metálica espessa em múltiplos níveis, chanfro superior/esquerdo brilhante,
 *   superfície de metal escovado de alto contraste com feixe especular diagonal, estriado fino,
 *   parafusos metálicos usinados nos 4 cantos e sombras projetadas profundas sobre fibra de carbono.
 * - Campos em BAIXO-RELEVO 3D REALISTA: cavidades escuras chanfradas fresadas no aço com
 *   sombras internas fortes no topo/esquerda e rebote metálico prata nítido na base/direita.
 * - Botões MECÂNICOS 3D EM ALTO-RELEVO: teclas chanfradas esculpidas com espessura física,
 *   chanfro luminoso, parafusos nos cantos em placas secundárias e afundamento real ao toque.
 */

internal class AutovexPanelScratchPaths {
    val outerPath = Path()
    val softAmbientShadow = Path()
    val contactShadow = Path()
    val extrudePath = Path()
    val innerPath = Path()
    val borderPath = Path()
    val cavityPath = Path()
}

/**
 * Constrói um polígono octogonal chanfrado a 45° dentro do retângulo especificado.
 */
internal fun buildOctagonalChamferPath(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cutPx: Float,
    outPath: Path = Path()
): Path {
    val safeW = width.coerceAtLeast(0f)
    val safeH = height.coerceAtLeast(0f)
    val c = cutPx.coerceIn(0f, minOf(safeW, safeH) * 0.36f)
    val right = left + safeW
    val bottom = top + safeH

    outPath.reset()
    if (c <= 0.5f) {
        outPath.moveTo(left, top)
        outPath.lineTo(right, top)
        outPath.lineTo(right, bottom)
        outPath.lineTo(left, bottom)
        outPath.close()
    } else {
        outPath.moveTo(left + c, top)
        outPath.lineTo(right - c, top)
        outPath.lineTo(right, top + c)
        outPath.lineTo(right, bottom - c)
        outPath.lineTo(right - c, bottom)
        outPath.lineTo(left + c, bottom)
        outPath.lineTo(left, bottom - c)
        outPath.lineTo(left, top + c)
        outPath.close()
    }
    return outPath
}

/**
 * Desenha 4 parafusos/rebites metálicos usinados 3D nos cantos de uma placa ou botão mecânico:
 * - Rebaixo circular escuro (counterbore)
 * - Aro inferior/direito de catchlight metálico
 * - Cabeça metálica 3D com gradiente radial direcional (prata brilhante -> aço escuro)
 * - Fenda usinada central + micro ponto especular
 */
internal fun DrawScope.drawMachinedCornerRivets(
    topLeft: Offset,
    panelSize: Size,
    cutPx: Float,
    insetPx: Float,
    radiusPx: Float
) {
    val w = panelSize.width
    val h = panelSize.height
    if (w < insetPx * 3.2f || h < insetPx * 3.2f || radiusPx < 1.2f) return

    val effectiveInset = maxOf(insetPx, cutPx * 0.62f + radiusPx * 0.9f)
        .coerceAtMost(minOf(w, h) * 0.22f)

    val centers = arrayOf(
        Offset(topLeft.x + effectiveInset, topLeft.y + effectiveInset),
        Offset(topLeft.x + w - effectiveInset, topLeft.y + effectiveInset),
        Offset(topLeft.x + effectiveInset, topLeft.y + h - effectiveInset),
        Offset(topLeft.x + w - effectiveInset, topLeft.y + h - effectiveInset)
    )

    centers.forEach { center ->
        // 1. Rebaixo escavado suave (sombra circular moderada de encaixe)
        drawCircle(
            color = Color(0x8C06090D),
            radius = radiusPx * 1.32f,
            center = Offset(center.x + 0.4f, center.y + 0.55f)
        )
        // 2. Borda inferior/direita com realce acetinado do rebaixo
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF141A22), Color(0xFF7B8998), Color(0xFFB5C3D2)),
                start = Offset(center.x - radiusPx * 1.15f, center.y - radiusPx * 1.15f),
                end = Offset(center.x + radiusPx * 1.15f, center.y + radiusPx * 1.15f)
            ),
            radius = radiusPx * 1.18f,
            center = center,
            style = Stroke(width = (radiusPx * 0.22f).coerceAtLeast(0.75f))
        )
        // 3. Cabeça cilíndrica metálica 3D acetinada do parafuso (sem estouro branco)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFD2DCE6),
                    0.34f to Color(0xFF9AA8B6),
                    0.70f to Color(0xFF47515E),
                    1.00f to Color(0xFF1C222B)
                ),
                center = Offset(center.x - radiusPx * 0.32f, center.y - radiusPx * 0.32f),
                radius = radiusPx * 1.32f
            ),
            radius = radiusPx,
            center = center
        )
        // 4. Fenda usinada central do parafuso (45°)
        val slotLen = radiusPx * 0.54f
        drawLine(
            color = Color(0xB30B0F15),
            start = Offset(center.x - slotLen, center.y + slotLen),
            end = Offset(center.x + slotLen, center.y - slotLen),
            strokeWidth = (radiusPx * 0.28f).coerceAtLeast(0.8f),
            cap = StrokeCap.Round
        )
        // 5. Micro catchlight discreto na borda da fenda
        drawLine(
            color = Color(0x52D8E2EC),
            start = Offset(center.x - slotLen + 0.55f, center.y + slotLen + 0.55f),
            end = Offset(center.x + slotLen + 0.55f, center.y - slotLen + 0.55f),
            strokeWidth = (radiusPx * 0.13f).coerceAtLeast(0.5f),
            cap = StrokeCap.Round
        )
    }
}

internal fun DrawScope.drawCarbonFiberWeave(
    topLeft: Offset = Offset.Zero,
    regionSize: Size = size,
    cellPx: Float = 8.dp.toPx(),
    alphaScale: Float = 0.16f
) {
    val w = regionSize.width
    val h = regionSize.height
    if (w <= 4f || h <= 4f) return
    val step = cellPx.coerceIn(6f, 20f)
    val a = alphaScale.coerceIn(0.04f, 0.28f)
    val light = Color.White.copy(alpha = a * 0.45f)
    val dark = Color.Black.copy(alpha = a * 0.88f)

    var y = topLeft.y
    var row = 0
    val maxY = topLeft.y + h
    val maxX = topLeft.x + w
    while (y < maxY) {
        val rowH = minOf(step, maxY - y)
        var x = topLeft.x + if (row % 2 == 0) 0f else step
        while (x < maxX) {
            val cellW = minOf(step, maxX - x)
            drawRect(
                color = light,
                topLeft = Offset(x, y),
                size = Size(cellW, rowH * 0.48f)
            )
            drawRect(
                color = dark,
                topLeft = Offset(x, y + rowH * 0.52f),
                size = Size(cellW, rowH * 0.48f)
            )
            x += step * 2f
        }
        y += step
        row++
    }
}

/**
 * Brilho metálico pontual em quina chanfrada usinada.
 */
internal fun DrawScope.drawCrystalSpecularGlint(
    center: Offset,
    radius: Float,
    intensity: Float = 0.44f,
    tint: Color = Color(0xFFEEF4FA)
) {
    val a = (intensity * 0.48f).coerceIn(0f, 0.56f)
    if (radius <= 1f || a <= 0.02f) return
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = a),
                0.45f to tint.copy(alpha = a * 0.38f),
                1.00f to Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/**
 * Textura de aço escovado automotivo de alta fidelidade (global para todos os cards):
 * - Bandas horizontais anisotrópicas de aço inoxidável acetinado (variação realista de brilho/profundidade).
 * - Feixe especular metálico diagonal para leitura imediata de chapa usinada sob iluminação direcional.
 * - Micro-estriado horizontal orgânico em múltiplas camadas (fibras prateadas + micro-sulcos escuros com
 *   comprimentos e deslocamentos variados — sem padrão artificial de linhas uniformes).
 */
internal fun DrawScope.drawCrystalSurfaceReflections(
    topLeft: Offset,
    glassSize: Size,
    accentColor: Color = LiquidCyan,
    domeAlpha: Float = 0.24f,
    diagonalBandAlpha: Float = 0.22f,
    shimmerProgress: Float? = null
) {
    val w = glassSize.width
    val h = glassSize.height
    if (w <= 8f || h <= 8f) return

    // 1. Iluminação superior-esquerda sutil de aço escovado grafite escuro
    val topSheenH = (h * 0.36f).coerceAtLeast(14.dp.toPx().coerceAtMost(h))
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFD6E2F0).copy(alpha = (domeAlpha * 0.44f).coerceIn(0.055f, 0.115f)),
                0.42f to Color(0xFF98A7B8).copy(alpha = (domeAlpha * 0.18f).coerceIn(0.02f, 0.05f)),
                1.00f to Color.Transparent
            ),
            startY = topLeft.y,
            endY = topLeft.y + topSheenH
        ),
        topLeft = topLeft,
        size = Size(w, topSheenH)
    )

    // 2. Bandas horizontais anisotrópicas do aço escovado grafite (contraste direcional realista ao longo da chapa)
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0x14D6E2F0),
                0.14f to Color(0x1EE2ECF8),
                0.28f to Color(0x07A6B6C6),
                0.45f to Color(0x2A030508),
                0.61f to Color(0x18BCCAD9),
                0.76f to Color(0x2E020407),
                0.90f to Color(0x10B0C0D0),
                1.00f to Color.Transparent
            ),
            startY = topLeft.y,
            endY = topLeft.y + h
        ),
        topLeft = topLeft,
        size = glassSize
    )

    // 3. Feixe especular diagonal metálico controlado (confere leitura tátil de aço usinado sob luz rasante)
    drawRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.Transparent,
                0.15f to Color(0x0FD0DEEE),
                0.34f to Color(0xFFEAF2FA).copy(alpha = (diagonalBandAlpha * 0.62f).coerceIn(0.07f, 0.14f)),
                0.49f to Color(0x1AA6B6C6),
                0.68f to Color(0x1204060A),
                0.85f to Color(0x0EC4D2E2),
                1.00f to Color.Transparent
            ),
            start = Offset(topLeft.x, topLeft.y),
            end = Offset(topLeft.x + w, topLeft.y + h * 0.90f)
        ),
        topLeft = topLeft,
        size = glassSize
    )

    // 4. Micro-escovado metálico horizontal orgânico calibrado para grafite escuro premium
    val fineStep = (1.45.dp.toPx()).coerceAtLeast(1.7f)
    val maxTracks = 96
    val actualStep = maxOf(fineStep, h / maxTracks)
    val startX = topLeft.x + 1.5f
    val usableW = (w - 3.0f).coerceAtLeast(4f)
    val endY = topLeft.y + h - 1.5f
    var gy = topLeft.y + actualStep * 0.45f
    var row = 0

    while (gy < endY) {
        var h1 = (row * 374761393) xor 0x5bd1e995
        h1 = (h1 xor (h1 ushr 13)) * 1274126177
        val h2 = h1 xor (h1 ushr 16)

        val u1 = ((h1 and 0xFF) / 255f)
        val u2 = (((h1 ushr 8) and 0xFF) / 255f)
        val u3 = (((h2 and 0xFF) / 255f))
        val u4 = (((h2 ushr 8) and 0xFF) / 255f)

        // Fio base direcional horizontal
        val baseStroke = if (row % 2 == 0) 0x09DCE6F2 else 0x16030508
        drawLine(
            color = Color(baseStroke),
            start = Offset(startX, gy),
            end = Offset(startX + usableW, gy),
            strokeWidth = 0.8f
        )

        // Micro-risco acetinado de aço
        val s1Start = startX + usableW * (0.03f + u1 * 0.40f)
        val s1End = (s1Start + usableW * (0.26f + u2 * 0.36f)).coerceAtMost(startX + usableW)
        val lightAlpha = (0.06f + u3 * 0.065f)
        drawLine(
            color = Color(0xFFDCE7F3).copy(alpha = lightAlpha),
            start = Offset(s1Start, gy),
            end = Offset(s1End, gy),
            strokeWidth = 0.88f + u2 * 0.38f
        )

        // Micro-sulco escuro escovado
        val s2Start = startX + usableW * (0.16f + u3 * 0.46f)
        val s2End = (s2Start + usableW * (0.22f + u4 * 0.34f)).coerceAtMost(startX + usableW)
        val darkAlpha = (0.13f + u4 * 0.10f)
        drawLine(
            color = Color(0xFF030508).copy(alpha = darkAlpha),
            start = Offset(s2Start, gy + 0.55f),
            end = Offset(s2End, gy + 0.55f),
            strokeWidth = 0.85f + u1 * 0.35f
        )

        // Micro-brilho seletivo seguindo a incidência diagonal
        if (row % 3 == 0) {
            val diagBias = ((gy - topLeft.y) / h).coerceIn(0f, 1f) * 0.45f
            val glintStart = startX + usableW * (diagBias + u2 * 0.16f).coerceIn(0.04f, 0.78f)
            val glintEnd = (glintStart + usableW * (0.14f + u1 * 0.20f)).coerceAtMost(startX + usableW)
            drawLine(
                color = Color(0xFFEAF2FA).copy(alpha = 0.085f + u4 * 0.055f),
                start = Offset(glintStart, gy),
                end = Offset(glintEnd, gy),
                strokeWidth = 0.95f
            )
        }

        gy += actualStep
        row++
    }

    // 5. Rebote metálico discreto na base da chapa
    val bottomBounceH = (h * 0.16f).coerceAtLeast(8.dp.toPx().coerceAtMost(h))
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color.Transparent,
                0.65f to Color(0x0CA0B0C2),
                1.00f to Color(0x1AB8C8D8)
            ),
            startY = topLeft.y + h - bottomBounceH,
            endY = topLeft.y + h
        ),
        topLeft = Offset(topLeft.x, topLeft.y + h - bottomBounceH),
        size = Size(w, bottomBounceH)
    )

    // 6. Varredura metálica opcional controlada
    if (shimmerProgress != null) {
        val sweepCenterX = topLeft.x + (-0.30f + shimmerProgress * 1.60f) * w
        val sweepHalfW = (w * 0.22f).coerceAtLeast(30.dp.toPx())
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.45f to Color(0x18FFFFFF),
                    0.50f to Color(0x28FFFFFF),
                    0.55f to Color(0x18FFFFFF),
                    1.00f to Color.Transparent
                ),
                start = Offset(sweepCenterX - sweepHalfW, topLeft.y),
                end = Offset(sweepCenterX + sweepHalfW, topLeft.y + h * 0.85f)
            ),
            topLeft = topLeft,
            size = glassSize
        )
    }
}

/**
 * Contorno chanfrado octogonal em aço usinado de alto contraste:
 * - Topo e chanfro superior esquerdo em prata/alumínio brilhante.
 * - Base e lateral direita em grafite escuro profundo.
 */
internal fun DrawScope.drawMachinedOctagonalBevelStroke(
    topLeft: Offset,
    panelSize: Size,
    cutPx: Float,
    accentColor: Color = LiquidCyan,
    accentPerimeterGlow: Boolean = false,
    strokeWidthPx: Float = 1.6.dp.toPx(),
    borderPathOut: Path? = null
) {
    val w = panelSize.width
    val h = panelSize.height
    if (w <= 6f || h <= 6f) return

    val c = cutPx.coerceIn(0f, minOf(w, h) * 0.36f)
    val l = topLeft.x
    val t = topLeft.y
    val r = l + w
    val b = t + h
    val half = strokeWidthPx * 0.5f

    val borderPath = buildOctagonalChamferPath(
        left = l + half,
        top = t + half,
        width = w - strokeWidthPx,
        height = h - strokeWidthPx,
        cutPx = (c - half * 0.5f).coerceAtLeast(0f),
        outPath = borderPathOut ?: Path()
    )

    // Perímetro chanfrado metálico usinado: topo/esquerda iluminados, base/direita sombreados (sem borda preta pesada)
    drawPath(
        path = borderPath,
        brush = Brush.linearGradient(
            colorStops = if (accentPerimeterGlow) {
                arrayOf(
                    0.00f to Color(0xFFD6E3F0),
                    0.22f to accentColor.copy(alpha = 0.78f),
                    0.56f to Color(0xFF566374),
                    0.84f to accentColor.copy(alpha = 0.44f),
                    1.00f to Color(0xFF1D242E)
                )
            } else {
                arrayOf(
                    0.00f to Color(0xFFD0DCE8),
                    0.28f to Color(0xFF8C9BAE),
                    0.56f to Color(0xFF424E5C),
                    0.84f to Color(0xFF232B36),
                    1.00f to Color(0xFF181F28)
                )
            },
            start = Offset(l, t),
            end = Offset(r, b)
        ),
        style = Stroke(width = strokeWidthPx)
    )

    // Faceta superior iluminada direcional (alumínio/aço acetinado)
    if (w > c * 2f + 4f) {
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0x5CD6E3F0),
                    Color(0xC8EAF2FA),
                    Color(0x9ED0DCE8),
                    Color(0x4696A4B4)
                ),
                startX = l + c,
                endX = r - c
            ),
            start = Offset(l + c + 1f, t + 1.0.dp.toPx()),
            end = Offset(r - c - 1f, t + 1.0.dp.toPx()),
            strokeWidth = 1.25.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Faceta chanfrada superior esquerda (reflexo direcional 45° usinado)
    if (c >= 3f) {
        drawLine(
            color = Color(0xD2EEF5FC),
            start = Offset(l + 1.0.dp.toPx(), t + c),
            end = Offset(l + c, t + 1.0.dp.toPx()),
            strokeWidth = 1.40.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Micro-reflexo rasante no chanfro superior direito
        drawLine(
            color = Color(0x5CC8D6E6),
            start = Offset(r - c, t + 1.0.dp.toPx()),
            end = Offset(r - 1.0.dp.toPx(), t + c),
            strokeWidth = 1.05.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Lateral esquerda iluminada
    if (h > c * 2f + 4f) {
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xAADAE6F4),
                    Color(0x589EADC0),
                    Color(0x1C5A6878)
                ),
                startY = t + c,
                endY = b - c
            ),
            start = Offset(l + 1.0.dp.toPx(), t + c + 1f),
            end = Offset(l + 1.0.dp.toPx(), b - c - 1f),
            strokeWidth = 1.20.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Filete metálico discreto na lateral direita (evidencia espessura do card sem borda preta)
        drawLine(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x4C9BB0C4),
                    Color(0x387B8C9F),
                    Color(0x1A495666)
                ),
                startY = t + c,
                endY = b - c
            ),
            start = Offset(r - 0.95.dp.toPx(), t + c + 1f),
            end = Offset(r - 0.95.dp.toPx(), b - c - 1f),
            strokeWidth = 0.95.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Alias de compatibilidade para chamadores legados de borda chanfrada.
 */
internal fun DrawScope.drawLapidatedCrystalBorder(
    topLeft: Offset,
    glassSize: Size,
    cornerRadius: CornerRadius,
    accentColor: Color = LiquidCyan,
    topBorderAlpha: Float = 0.88f,
    leftBorderAlpha: Float = 0.68f,
    rightBorderAlpha: Float = 0.30f,
    bottomBorderAlpha: Float = 0.52f,
    innerTopAlpha: Float = 0.72f,
    innerBottomAlpha: Float = 0.32f,
    strokeWidthPx: Float = 1.5.dp.toPx()
) {
    val cutPx = cornerRadius.x.coerceIn(4.dp.toPx(), 14.dp.toPx())
    drawMachinedOctagonalBevelStroke(
        topLeft = topLeft,
        panelSize = glassSize,
        cutPx = cutPx,
        accentColor = accentColor,
        accentPerimeterGlow = false,
        strokeWidthPx = strokeWidthPx
    )
}

/**
 * Converte solicitações de superfície escura em grafite industrial opaco (zero vidro verde/translúcido).
 */
internal fun blendDarkCrystalTint(accentColor: Color, mix: Float, alpha: Float): Color {
    val restrainedMix = (mix * 0.16f).coerceIn(0f, 0.09f)
    val baseR = 0.075f
    val baseG = 0.090f
    val baseB = 0.114f
    val resolvedAlpha = if (alpha >= 0.45f) alpha.coerceAtLeast(0.95f) else alpha.coerceIn(0f, 1f)
    return Color(
        red = (baseR * (1f - restrainedMix) + accentColor.red * restrainedMix).coerceIn(0f, 1f),
        green = (baseG * (1f - restrainedMix) + accentColor.green * restrainedMix).coerceIn(0f, 1f),
        blue = (baseB * (1f - restrainedMix) + accentColor.blue * restrainedMix).coerceIn(0f, 1f),
        alpha = resolvedAlpha
    )
}

/**
 * Renderiza placa física de METAL USINADO EM ALTO-RELEVO 3D (Aço Escovado + Alumínio Industrial):
 * - Geometria octogonal chanfrada a 45° (`cutCornerPx`), idêntica à referência automotiva.
 * - Sombras projetadas profundas em múltiplas camadas destacando o módulo sobre a fibra de carbono.
 * - Espessura física metálica extrudada (degrau 3.6dp base + 1.8dp lateral direita).
 * - Moldura metálica externa espessa (~3.0dp) em alto-relevo chanfrado (topo/esquerda prata brilhante,
 *   base/direita grafite profundo).
 * - Superfície interna sobreposta em aço escovado de alto contraste (#6C7A8A -> #465260 -> #28303A -> #1D232B)
 *   com brilho diagonal metálico e textura escovada visível.
 * - Parafusos metálicos 3D nos 4 cantos (quando `hasRivets = true` e há área útil).
 * - Filete/reflexo de acento seletivo sutil sem tingir o painel inteiro.
 */
internal fun DrawScope.drawOpticalLiquidGlassPanel(
    topLeft: Offset,
    glassSize: Size,
    cornerRadius: CornerRadius,
    accentColor: Color = LiquidCyan,
    drawDropShadow: Boolean = true,
    tintTop: Color? = null,
    tintMid: Color? = null,
    tintBottom: Color? = null,
    borderTopAlpha: Float = 0.92f,
    borderLeftAlpha: Float = 0.78f,
    borderRightAlpha: Float = 0.34f,
    borderBottomAlpha: Float = 0.56f,
    bottomCyanGlowAlpha: Float = 0.24f,
    shimmerProgress: Float? = null,
    drawCornerGlints: Boolean = true,
    cutCornerPx: Float = -1f,
    hasRivets: Boolean = true,
    accentPerimeterGlow: Boolean = false,
    scratchPaths: AutovexPanelScratchPaths? = null
) {
    val w = glassSize.width
    val h = glassSize.height
    if (w <= 6f || h <= 6f) return

    val resolvedCut = when {
        cutCornerPx > 0.5f -> cutCornerPx
        cutCornerPx == 0f -> 7.dp.toPx()
        else -> minOf(cornerRadius.x, 13.dp.toPx()).coerceAtLeast(8.dp.toPx())
    }.coerceAtMost(minOf(w, h) * 0.30f)

    // Paleta Sport Dark Brushed Steel — aço escovado grafite escuro de alto contraste
    val deckTop = tintTop?.takeIf { it.alpha >= 0.98f } ?: Color(0xFF2B333F)
    val deckUpperMid = tintMid?.takeIf { it.alpha >= 0.98f } ?: Color(0xFF1F2630)
    val deckLowerMid = Color(0xFF161C24)
    val deckBottom = tintBottom?.takeIf { it.alpha >= 0.98f } ?: Color(0xFF10141B)

    val outerPath = buildOctagonalChamferPath(topLeft.x, topLeft.y, w, h, resolvedCut, outPath = scratchPaths?.outerPath ?: Path())

    // 1. Sombras externas direcionais suaves exclusivamente para baixo e para a direita + extrusão física
    if (drawDropShadow) {
        val softAmbientShadow = buildOctagonalChamferPath(
            left = topLeft.x + 3.4.dp.toPx(),
            top = topLeft.y + 6.8.dp.toPx(),
            width = w,
            height = h,
            cutPx = resolvedCut,
            outPath = scratchPaths?.softAmbientShadow ?: Path()
        )
        drawPath(path = softAmbientShadow, color = Color(0x36000000))

        val contactShadow = buildOctagonalChamferPath(
            left = topLeft.x + 2.0.dp.toPx(),
            top = topLeft.y + 4.0.dp.toPx(),
            width = w,
            height = h,
            cutPx = resolvedCut,
            outPath = scratchPaths?.contactShadow ?: Path()
        )
        drawPath(path = contactShadow, color = Color(0x66000000))

        // Espessura física real da placa metálica sobre a fibra de carbono (3.2dp base + 1.8dp direita)
        val extrudeX = 1.8.dp.toPx()
        val extrudeY = 3.2.dp.toPx()
        val extrudePath = buildOctagonalChamferPath(
            left = topLeft.x + extrudeX,
            top = topLeft.y + extrudeY,
            width = w,
            height = h,
            cutPx = resolvedCut,
            outPath = scratchPaths?.extrudePath ?: Path()
        )
        drawPath(
            path = extrudePath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF343F4D),
                    0.38f to Color(0xFF202732),
                    0.78f to Color(0xFF131820),
                    1.00f to Color(0xFF0C1016)
                ),
                start = Offset(topLeft.x + w, topLeft.y + h * 0.15f),
                end = Offset(topLeft.x + w * 0.45f, topLeft.y + h + extrudeY)
            )
        )
        // Filete metálico rasante na aresta da extrusão separando o card da sombra sobre a fibra de carbono
        drawPath(
            path = extrudePath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.50f to Color(0x368A9EB4),
                    0.82f to Color(0x46A8BBD0),
                    1.00f to Color(0x22687788)
                ),
                start = topLeft,
                end = Offset(topLeft.x + w + extrudeX, topLeft.y + h + extrudeY)
            ),
            style = Stroke(width = 0.85.dp.toPx())
        )
    }

    // 2. Moldura metálica externa usinada em grafite escuro (chanfro facetado sem contorno preto)
    drawPath(
        path = outerPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFA2B1C2),
                0.24f to Color(0xFF536070),
                0.56f to Color(0xFF2B3440),
                0.84f to Color(0xFF181E27),
                1.00f to Color(0xFF11161D)
            ),
            start = topLeft,
            end = Offset(topLeft.x + w, topLeft.y + h)
        )
    )

    // 3. Placa interna sobreposta em aço escovado grafite escuro (degrau usinado de 2.2dp)
    val flangeInset = 2.2.dp.toPx().coerceAtMost(minOf(w, h) * 0.10f)
    val innerW = (w - flangeInset * 2f).coerceAtLeast(2f)
    val innerH = (h - flangeInset * 2f).coerceAtLeast(2f)
    val innerCut = (resolvedCut - flangeInset * 0.72f).coerceAtLeast(2f)
    val innerPath = buildOctagonalChamferPath(
        left = topLeft.x + flangeInset,
        top = topLeft.y + flangeInset,
        width = innerW,
        height = innerH,
        cutPx = innerCut,
        outPath = scratchPaths?.innerPath ?: Path()
    )

    drawPath(
        path = innerPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to deckTop,
                0.26f to deckUpperMid,
                0.66f to deckLowerMid,
                1.00f to deckBottom
            ),
            start = Offset(topLeft.x + flangeInset, topLeft.y + flangeInset),
            end = Offset(topLeft.x + w * 0.85f, topLeft.y + h - flangeInset)
        )
    )

    // 4. Textura de aço escovado grafite + reflexos direcionais controlados
    clipPath(innerPath) {
        drawCrystalSurfaceReflections(
            topLeft = Offset(topLeft.x + flangeInset, topLeft.y + flangeInset),
            glassSize = Size(innerW, innerH),
            accentColor = accentColor,
            domeAlpha = 0.20f,
            diagonalBandAlpha = 0.19f,
            shimmerProgress = shimmerProgress
        )

        // Iluminação lateral/superior sutil sincronizada ao combustível ativo
        if (accentPerimeterGlow) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to accentColor.copy(alpha = 0.10f),
                        0.16f to Color.Transparent,
                        0.84f to Color.Transparent,
                        1.00f to accentColor.copy(alpha = 0.08f)
                    ),
                    startX = topLeft.x + flangeInset,
                    endX = topLeft.x + w - flangeInset
                ),
                topLeft = Offset(topLeft.x + flangeInset, topLeft.y + flangeInset),
                size = Size(innerW, innerH)
            )
        }
    }

    // 5. Sulco metálico usinado entre a moldura externa chanfrada e o deck interno
    drawPath(
        path = innerPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0x8805070B),
                0.42f to Color(0x32121821),
                0.78f to Color(0x529BAAB8),
                1.00f to Color(0x7CC8D5E2)
            ),
            start = Offset(topLeft.x + flangeInset, topLeft.y + flangeInset),
            end = Offset(topLeft.x + w - flangeInset, topLeft.y + h - flangeInset)
        ),
        style = Stroke(width = 1.0.dp.toPx())
    )

    // 6. Filete LED seletivo concentrado e discreto na base (sem halo neon largo)
    if (bottomCyanGlowAlpha > 0.12f && w > resolvedCut * 2f + 24.dp.toPx()) {
        val seamAlpha = (bottomCyanGlowAlpha * 0.56f).coerceIn(0.16f, 0.42f)
        val ledSpan = ((w - resolvedCut * 2f) * 0.46f).coerceIn(24.dp.toPx(), 132.dp.toPx())
        val ledStartX = topLeft.x + (w - ledSpan) * 0.5f
        val ledEndX = ledStartX + ledSpan
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = seamAlpha * 0.40f),
                    accentColor.copy(alpha = seamAlpha),
                    accentColor.copy(alpha = seamAlpha * 0.40f),
                    Color.Transparent
                ),
                startX = ledStartX,
                endX = ledEndX
            ),
            start = Offset(ledStartX, topLeft.y + h - 0.9.dp.toPx()),
            end = Offset(ledEndX, topLeft.y + h - 0.9.dp.toPx()),
            strokeWidth = 1.15.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // 7. Contorno chanfrado octogonal externo de alto contraste
    drawMachinedOctagonalBevelStroke(
        topLeft = topLeft,
        panelSize = glassSize,
        cutPx = resolvedCut,
        accentColor = accentColor,
        accentPerimeterGlow = accentPerimeterGlow,
        strokeWidthPx = if (accentPerimeterGlow) 1.55.dp.toPx() else 1.45.dp.toPx(),
        borderPathOut = scratchPaths?.borderPath
    )

    // 8. Parafusos metálicos 3D nos 4 cantos (placas de módulo com área suficiente)
    if (hasRivets && w >= 116.dp.toPx() && h >= 70.dp.toPx()) {
        drawMachinedCornerRivets(
            topLeft = topLeft,
            panelSize = glassSize,
            cutPx = resolvedCut,
            insetPx = 9.0.dp.toPx(),
            radiusPx = 2.65.dp.toPx()
        )
    } else if (drawCornerGlints && w >= 48.dp.toPx() && h >= 32.dp.toPx()) {
        val glintRadius = (minOf(w, h) * 0.10f).coerceIn(5.dp.toPx(), 10.dp.toPx())
        drawCrystalSpecularGlint(
            center = Offset(topLeft.x + resolvedCut * 0.6f, topLeft.y + resolvedCut * 0.6f),
            radius = glintRadius,
            intensity = 0.42f,
            tint = Color(0xFFEAF2FA)
        )
    }
}

/**
 * Variante compatível com Path em aço escovado usinado opaco 3D.
 */
internal fun DrawScope.drawSmokedGlassLayer(
    glassPath: Path,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    accentColor: Color = LiquidCyan,
    secondaryCyan: Color = LiquidCyan,
    ambientEdgeIntensity: Float = 0.35f,
    hasWarmBottomLighting: Boolean = false,
    hasDiagonalSheen: Boolean = true
) {
    if (width <= 6f || height <= 6f) return

    drawPath(
        path = glassPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF2B333F),
                0.38f to Color(0xFF1B212A),
                1.00f to Color(0xFF10141B)
            ),
            start = Offset(left, top),
            end = Offset(left + width * 0.85f, top + height)
        )
    )

    clipPath(glassPath) {
        if (hasDiagonalSheen) {
            drawCrystalSurfaceReflections(
                topLeft = Offset(left, top),
                glassSize = Size(width, height),
                accentColor = secondaryCyan,
                domeAlpha = 0.20f,
                diagonalBandAlpha = 0.18f
            )
        }

        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xD8E4EEF8),
                    Color(0xA4B6C4D4),
                    Color.Transparent
                ),
                startX = left,
                endX = left + width
            ),
            start = Offset(left + width * 0.04f, top + 1.1.dp.toPx()),
            end = Offset(left + width * 0.94f, top + 1.1.dp.toPx()),
            strokeWidth = 1.25.dp.toPx(),
            cap = StrokeCap.Round
        )

        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x9C05070A),
                    Color(0xC205070A),
                    Color.Transparent
                ),
                startX = left,
                endX = left + width
            ),
            start = Offset(left + width * 0.06f, top + height - 1.2.dp.toPx()),
            end = Offset(left + width * 0.94f, top + height - 1.2.dp.toPx()),
            strokeWidth = 1.15.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    drawPath(
        path = glassPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFD6E2EF),
                0.32f to Color(0xFF8C9AAE),
                0.68f to Color(0xFF343D4B),
                1.00f to Color(0xFF161B23)
            ),
            start = Offset(left, top),
            end = Offset(left + width, top + height)
        ),
        style = Stroke(width = 1.35.dp.toPx())
    )
}

/**
 * Variante chanfrada em aço escovado opaco para cards, modais e tooltips.
 */
internal fun DrawScope.drawSmokedGlassRoundRect(
    topLeft: Offset,
    glassSize: Size,
    cornerRadius: CornerRadius,
    accentColor: Color = LiquidCyan,
    secondaryCyan: Color = LiquidCyan,
    ambientEdgeIntensity: Float = 0.35f,
    hasWarmBottomLighting: Boolean = false
) {
    drawOpticalLiquidGlassPanel(
        topLeft = topLeft,
        glassSize = glassSize,
        cornerRadius = cornerRadius,
        accentColor = secondaryCyan,
        drawDropShadow = false,
        bottomCyanGlowAlpha = (0.20f + ambientEdgeIntensity * 0.12f).coerceIn(0.18f, 0.34f),
        hasRivets = false
    )
}

/**
 * Sulco divisor metálico industrial (canal escuro superior + catchlight metálico inferior).
 */
@Composable
fun AutovexGlassDivider(
    modifier: Modifier = Modifier,
    accentColor: Color = LocalFuelVisualTheme.current.primary
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xE6040608),
                    Color(0xFF040608),
                    Color(0xE6040608),
                    Color.Transparent
                )
            ),
            start = Offset(0f, 0.55.dp.toPx()),
            end = Offset(size.width, 0.55.dp.toPx()),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x70B8C6D6),
                    accentColor.copy(alpha = 0.45f),
                    Color(0x70B8C6D6),
                    Color.Transparent
                )
            ),
            start = Offset(0f, 1.45.dp.toPx()),
            end = Offset(size.width, 1.45.dp.toPx()),
            strokeWidth = 0.95.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Motor de renderização 3D ALTO-RELEVO para BOTÕES MECÂNICOS CHANFRADOS ("Machined Industrial 3D Key"):
 * - Geometria octogonal chanfrada a 45° (`cutCornerPx`), idêntica aos botões `+ ABASTECER`, `ODÔMETRO`,
 *   `MANUTENÇÃO` e `CONFIRMAR` da referência visual.
 * - Primário (`isPrimary`): tecla metálica anodizada em alto-relevo com chanfro luminoso superior,
 *   halo localizado sob a tecla, base física extrudada e contraste automático.
 * - Secundário (`!isPrimary`): placa de aço escuro usinado em alto-relevo com moldura metálica chanfrada,
 *   brilho superior prata e 4 micro-parafusos metálicos nos cantos quando `drawRivets = true`.
 * - Afundamento físico real ao toque (`pressProgress`).
 */
internal fun DrawScope.drawRaisedGlass3D(
    topLeft: Offset = Offset.Zero,
    glassSize: Size = size,
    cornerRadius: CornerRadius,
    accentColor: Color = LiquidCyan,
    isPrimary: Boolean = false,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    pressProgress: Float = 0f,
    hoverProgress: Float = 0f,
    cutCornerPx: Float = -1f,
    drawRivets: Boolean = false
) {
    val cornerDp = if (cornerRadius.x > 0f) {
        cornerRadius.x.toDp().coerceIn(5.dp, 9.dp)
    } else {
        8.dp
    }
    drawPremiumIndustrialButton3D(
        topLeft = topLeft,
        buttonSize = glassSize,
        cornerRadiusDp = cornerDp,
        accentColor = accentColor,
        isPrimary = isPrimary,
        isSelected = isSelected,
        enabled = enabled,
        pressProgress = pressProgress,
        hoverProgress = hoverProgress
    )
}

/**
 * Superfície reutilizável em METAL USINADO 3D ALTO-RELEVO (nome preservado para compatibilidade).
 */
@Composable
fun Modifier.opticalLiquidGlassSurface(
    cornerRadius: Dp = 12.dp,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    drawDropShadow: Boolean = true
): Modifier {
    val cutDp = cornerRadius.coerceIn(7.dp, 13.dp)
    val scratchPaths = remember { AutovexPanelScratchPaths() }
    val currentAccent by rememberUpdatedState(accentColor)
    val currentDropShadow by rememberUpdatedState(drawDropShadow)
    return this
        .drawWithCache {
            val cutPx = cutDp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.30f)
            val resolvedAccent = currentAccent
            val resolvedShadow = currentDropShadow
            onDrawBehind {
                drawOpticalLiquidGlassPanel(
                    topLeft = Offset.Zero,
                    glassSize = size,
                    cornerRadius = CornerRadius(cutPx, cutPx),
                    accentColor = resolvedAccent,
                    drawDropShadow = resolvedShadow,
                    cutCornerPx = cutPx,
                    hasRivets = false,
                    scratchPaths = scratchPaths
                )
            }
        }
        .clip(CutCornerShape(cutDp))
}

/**
 * Máscara reutilizável de difusão por transparência progressiva (degradê real via `saveLayer` + `BlendMode.DstIn`):
 * - Funde todas as variantes de imagem do cabeçalho do Cockpit diretamente sobre a fibra de carbono,
 *   com transição gradual nas laterais esquerda/direita e na região inferior/superior, preservando o assunto central nítido.
 * - Utiliza `saveLayer` explícito para compatibilidade idêntica em GPU hardware e Canvas software (sem halos brancos).
 */
@Composable
fun Modifier.autovexEdgeOpacityFeatherMask(
    fadeTopEdge: Boolean = true,
    topOpaqueStart: Float = 0.22f,
    bottomFadeStart: Float = 0.56f,
    leftFadeWidth: Float = 0.20f,
    rightFadeWidth: Float = leftFadeWidth
): Modifier {
    val layerPaint = remember { Paint() }
    return this.drawWithContent {
        if (size.width <= 2f || size.height <= 2f) {
            drawContent()
            return@drawWithContent
        }
        val topRamp = topOpaqueStart.coerceIn(0.06f, 0.42f)
        val bottomStart = bottomFadeStart.coerceIn(0.42f, 0.86f)
        val leftRamp = leftFadeWidth.coerceIn(0.03f, 0.40f)
        val rightRamp = rightFadeWidth.coerceIn(0.03f, 0.40f)

        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
            drawContent()

            // Degradê real de opacidade vertical (topo opcional e difusão ampla na região inferior)
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = if (fadeTopEdge) {
                        arrayOf(
                            0.00f to Color.Transparent,
                            (topRamp * 0.28f) to Color.Black.copy(alpha = 0.22f),
                            (topRamp * 0.64f) to Color.Black.copy(alpha = 0.68f),
                            topRamp to Color.Black,
                            bottomStart to Color.Black,
                            (bottomStart + (1f - bottomStart) * 0.34f) to Color.Black.copy(alpha = 0.72f),
                            (bottomStart + (1f - bottomStart) * 0.68f) to Color.Black.copy(alpha = 0.24f),
                            0.97f to Color.Transparent,
                            1.00f to Color.Transparent
                        )
                    } else {
                        arrayOf(
                            0.00f to Color.Black,
                            bottomStart to Color.Black,
                            (bottomStart + (1f - bottomStart) * 0.36f) to Color.Black.copy(alpha = 0.68f),
                            (bottomStart + (1f - bottomStart) * 0.72f) to Color.Black.copy(alpha = 0.22f),
                            0.98f to Color.Transparent,
                            1.00f to Color.Transparent
                        )
                    }
                ),
                blendMode = BlendMode.DstIn
            )

            // Degradê real de opacidade horizontal (difusão suave nas bordas esquerda e direita)
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        (leftRamp * 0.28f) to Color.Black.copy(alpha = 0.20f),
                        (leftRamp * 0.64f) to Color.Black.copy(alpha = 0.66f),
                        leftRamp to Color.Black,
                        (1f - rightRamp) to Color.Black,
                        (1f - rightRamp * 0.64f) to Color.Black.copy(alpha = 0.66f),
                        (1f - rightRamp * 0.28f) to Color.Black.copy(alpha = 0.20f),
                        1.00f to Color.Transparent
                    )
                ),
                blendMode = BlendMode.DstIn
            )

            canvas.restore()
        }
    }
}

/**
 * Chip / seletor mecânico chanfrado em AÇO USINADO 3D ALTO-RELEVO.
 */
@Composable
fun Modifier.opticalLiquidGlassChip(
    isSelected: Boolean,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    cornerRadius: Dp = 7.dp
): Modifier {
    val cornerDp = autovexPremiumButtonCornerDp(cornerRadius, isCompact = true)
    val scratchPaths = remember { AutovexButtonScratchPaths() }
    return this
        .drawBehind {
            if (size.width <= 4f || size.height <= 4f) return@drawBehind
            drawPremiumIndustrialButton3D(
                topLeft = Offset.Zero,
                buttonSize = size,
                cornerRadiusDp = cornerDp,
                accentColor = accentColor,
                isPrimary = false,
                isSelected = isSelected,
                enabled = true,
                scratchPaths = scratchPaths
            )
        }
        .clip(CutCornerShape(cornerDp))
}

/**
 * Motor compartilhado de cavidade em BAIXO-RELEVO PROFUNDO sem borda externa pesada:
 * - Degrau externo chanfrado evidenciando a espessura do aço escovado ao redor do recorte.
 * - Leito metálico escavado com gradiente direcional realista (sombra superior-esquerda -> base iluminada).
 * - Sombras internas intensas no topo e esquerda simulando parede escavada e oclusão física.
 * - Parede interna chanfrada iluminada na base, chanfro 45° e lateral direita (catchlight metálico).
 */
internal fun DrawScope.drawMachinedRecessedCavity(
    topLeft: Offset = Offset.Zero,
    cavitySize: Size = size,
    cutPx: Float,
    accentColor: Color,
    isFocused: Boolean = false,
    accentIntensity: Float = 0f,
    cavityPathOut: Path? = null
) {
    val w = cavitySize.width
    val h = cavitySize.height
    if (w <= 4f || h <= 4f) return
    val c = cutPx.coerceIn(0f, minOf(w, h) * 0.30f)
    val l = topLeft.x
    val t = topLeft.y
    val r = l + w
    val b = t + h
    val cavityPath = buildOctagonalChamferPath(l, t, w, h, c, outPath = cavityPathOut ?: Path())
    val accentBlend = if (isFocused) 0.94f else accentIntensity.coerceIn(0f, 0.72f)

    // 1. Degrau chanfrado externo da cavidade: topo/esquerda em sombra de corte, base/direita refletindo luz
    val wallSlopeStroke = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xCC020305),
            0.38f to Color(0x88080C12),
            0.66f to Color(0xA64B5A6D),
            0.88f to if (accentBlend > 0.16f) {
                accentColor.copy(alpha = (accentBlend * 0.58f).coerceIn(0.18f, 0.62f))
            } else {
                Color(0xC28A9CB0)
            },
            1.00f to Color(0xCC6D7E92)
        ),
        start = Offset(l, t),
        end = Offset(r, b)
    )

    // 2. Leito profundo escavado com iluminação direcional no fundo da cavidade (sem parecer bloco preto plano)
    drawPath(
        path = cavityPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF040609),
                0.42f to Color(0xFF0A0E15),
                0.80f to Color(0xFF101620),
                1.00f to Color(0xFF161E2B)
            ),
            start = Offset(l, t),
            end = Offset(r, b)
        )
    )

    clipPath(cavityPath) {
        // Textura micro-usinada sutil no fundo da cavidade (diferencia metal escavado de preto sólido)
        if (h >= 24.dp.toPx()) {
            val floorStep = 2.6.dp.toPx().coerceAtLeast(2.6f)
            var fy = t + floorStep
            var rowIdx = 0
            while (fy < b - floorStep * 0.5f) {
                drawLine(
                    color = if (rowIdx % 2 == 0) Color(0x09CFE0F2) else Color(0x0B010204),
                    start = Offset(l + 1f, fy),
                    end = Offset(r - 1f, fy),
                    strokeWidth = 0.75f
                )
                fy += floorStep
                rowIdx++
            }
        }

        // 3. Oclusão interna profunda projetada pela borda superior e esquerda da chapa
        val topShadowH = minOf(18.dp.toPx(), h * 0.50f)
        val leftShadowW = minOf(14.dp.toPx(), w * 0.34f)

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xEB000000),
                    0.26f to Color(0xA6000000),
                    0.64f to Color(0x42000000),
                    1.00f to Color.Transparent
                ),
                startY = t,
                endY = t + topShadowH
            ),
            topLeft = topLeft,
            size = Size(w, topShadowH)
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xD8000000),
                    0.30f to Color(0x7A000000),
                    0.70f to Color(0x28000000),
                    1.00f to Color.Transparent
                ),
                startX = l,
                endX = l + leftShadowW
            ),
            topLeft = topLeft,
            size = Size(leftShadowW, h)
        )

        // Parede interna chanfrada iluminada na base e direita (rebote de luz entrando na cavidade)
        val innerSlopeBottomH = minOf(4.2.dp.toPx(), h * 0.22f)
        val innerSlopeRightW = minOf(3.8.dp.toPx(), w * 0.16f)
        val slopeHighlightColor = if (accentBlend > 0.16f) {
            accentColor.copy(alpha = (0.18f + accentBlend * 0.18f).coerceAtMost(0.36f))
        } else {
            Color(0x2EAEC0D4)
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, slopeHighlightColor),
                startY = b - innerSlopeBottomH,
                endY = b
            ),
            topLeft = Offset(l, b - innerSlopeBottomH),
            size = Size(w, innerSlopeBottomH)
        )
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, slopeHighlightColor.copy(alpha = slopeHighlightColor.alpha * 0.85f)),
                startX = r - innerSlopeRightW,
                endX = r
            ),
            topLeft = Offset(r - innerSlopeRightW, t),
            size = Size(innerSlopeRightW, h)
        )

        // Degrau interno escuro no topo, chanfro superior-esquerdo e lateral esquerda
        if (w > c * 2f + 4f) {
            drawLine(
                color = Color(0xED010204),
                start = Offset(l + c, t + 1.15.dp.toPx()),
                end = Offset(r - c, t + 1.15.dp.toPx()),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        if (c >= 3f) {
            drawLine(
                color = Color(0xE0010204),
                start = Offset(l + 1.1.dp.toPx(), t + c),
                end = Offset(l + c, t + 1.1.dp.toPx()),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        if (h > c * 2f + 4f) {
            drawLine(
                color = Color(0xD4010204),
                start = Offset(l + 1.1.dp.toPx(), t + c),
                end = Offset(l + 1.1.dp.toPx(), b - c),
                strokeWidth = 1.9.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // 4. Iluminação interna nítida na borda inferior, chanfro e lateral direita
        if (w > c * 2f + 4f) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0x669FB2C6),
                        Color(0xD4CFE0F0),
                        if (accentBlend > 0.1f) accentColor.copy(alpha = accentBlend) else Color(0xF2E8F2FC),
                        Color(0xD4CFE0F0),
                        Color(0x669FB2C6)
                    ),
                    startX = l + c,
                    endX = r - c
                ),
                start = Offset(l + c, b - 0.90.dp.toPx()),
                end = Offset(r - c, b - 0.90.dp.toPx()),
                strokeWidth = 1.55.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        if (h > c * 2f + 4f) {
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0x4C9CB0C4),
                        Color(0xB3C8D8E8),
                        if (accentBlend > 0.1f) accentColor.copy(alpha = accentBlend * 0.92f) else Color(0xE6E0ECF8)
                    ),
                    startY = t + c,
                    endY = b - c
                ),
                start = Offset(r - 0.90.dp.toPx(), t + c),
                end = Offset(r - 0.90.dp.toPx(), b - c),
                strokeWidth = 1.40.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        if (c >= 3f) {
            drawLine(
                color = if (accentBlend > 0.1f) accentColor.copy(alpha = accentBlend * 0.94f) else Color(0xE0E0ECF8),
                start = Offset(r - c, b - 0.90.dp.toPx()),
                end = Offset(r - 0.90.dp.toPx(), b - c),
                strokeWidth = 1.45.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }

    // Bisel chanfrado externo conectando o plano do card à parede escavada
    drawPath(
        path = cavityPath,
        brush = wallSlopeStroke,
        style = Stroke(width = 1.15.dp.toPx())
    )
}

/**
 * Caixa em BAIXO-RELEVO 3D REALISTA fresado no metal para campos de texto, buscas,
 * valores numéricos, containers internos de gráficos, listas e legendas.
 */
@Composable
fun Modifier.opticalLiquidGlassInset(
    cornerRadius: Dp = 7.dp,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    isFocused: Boolean = false
): Modifier {
    val cutDp = cornerRadius.coerceIn(5.dp, 8.dp)
    val scratchCavityPath = remember { Path() }
    val currentAccent by rememberUpdatedState(accentColor)
    val currentFocused by rememberUpdatedState(isFocused)
    return this
        .drawWithCache {
            val w = size.width
            val h = size.height
            val resolvedAccent = currentAccent
            val resolvedFocused = currentFocused
            val cutPx = cutDp.toPx().coerceAtMost(minOf(w, h) * 0.28f)
            onDrawBehind {
                if (w <= 4f || h <= 4f) return@onDrawBehind
                drawMachinedRecessedCavity(
                    topLeft = Offset.Zero,
                    cavitySize = size,
                    cutPx = cutPx,
                    accentColor = resolvedAccent,
                    isFocused = resolvedFocused,
                    accentIntensity = if (resolvedFocused) 0.94f else 0.34f,
                    cavityPathOut = scratchCavityPath
                )
            }
        }
        .clip(CutCornerShape(cutDp))
}
