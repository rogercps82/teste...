package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMotionEnabled

/**
 * Botão metálico tátil em alto relevo ("3D Tactile Extruded Button") para a Central Analítica e
 * seletores analíticos do AUTOVEX 2.0.
 *
 * Comportamento físico e visual:
 * - Repouso: bloco tridimensional elevado com paredes laterais/inferior extrudadas, bisel chanfrado
 *   e sombra projetada sobre o painel.
 * - Pressionado (ACTION_DOWN): afunda fisicamente na direção da extrusão até a base do painel,
 *   encolhendo a parede visível, comprimindo a sombra e intensificando sutilmente o brilho de borda;
 *   ícone e texto acompanham exatamente o deslocamento da face metálica.
 * - Solto (ACTION_UP / ACTION_CANCEL): retorna suavemente por mola para a posição elevada original.
 * - Hover: elevação sutil adicional com varredura diagonal especular em aço escovado.
 * - Selecionado (isSelected = true): permanece totalmente elevado (nunca preso afundado), com
 *   destaque luminoso contínuo moderado no contorno de acento.
 */
@Composable
fun AutovexRaisedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSelected: Boolean = false,
    accentColor: Color = Color(0xFF00E5FF),
    cutCornerSize: Dp = 8.dp,
    extrudeX: Dp = 4.dp,
    extrudeY: Dp = 5.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    contentAlignment: Alignment = Alignment.CenterStart,
    showBorder: Boolean = true,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()

    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) spring(stiffness = 780f, dampingRatio = 0.70f) else snap(),
        label = "raised_btn_press"
    )
    val hoverProgress by animateFloatAsState(
        targetValue = if (enabled && isHovered && !isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) tween(durationMillis = 150) else snap(),
        label = "raised_btn_hover"
    )

    val reserveRight = extrudeX + 2.dp
    val reserveBottom = extrudeY + 2.5.dp

    val shadowPath = remember { Path() }
    val facePath = remember { Path() }
    val wallPath = remember { Path() }
    val highlightPath = remember { Path() }

    val taggedModifier = if (!testTag.isNullOrBlank()) {
        modifier.testTag(testTag)
    } else {
        modifier
    }

    Box(
        modifier = taggedModifier
            .defaultMinSize(minHeight = 48.dp)
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .clickable(
                interactionSource = interactionSource,
                indication = if (enabled) ripple(color = accentColor) else null,
                enabled = enabled,
                onClick = onClick
            )
            .drawBehind {
                drawExtrudedRaisedButton(
                    baseExtrudeX = extrudeX.toPx(),
                    baseExtrudeY = extrudeY.toPx(),
                    reserveRightPx = reserveRight.toPx(),
                    reserveBottomPx = reserveBottom.toPx(),
                    cutPx = cutCornerSize.toPx(),
                    pressProgress = pressProgress,
                    hoverProgress = hoverProgress,
                    isSelected = isSelected,
                    enabled = enabled,
                    accentColor = accentColor,
                    showBorder = showBorder,
                    shadowPath = shadowPath,
                    facePath = facePath,
                    wallPath = wallPath,
                    highlightPath = highlightPath
                )
            }
            .padding(
                start = contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + reserveRight,
                bottom = contentPadding.calculateBottomPadding() + reserveBottom
            ),
        contentAlignment = contentAlignment
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val dx = extrudeX.toPx()
                val dy = extrudeY.toPx()
                val hoverLiftX = 1.0.dp.toPx() * hoverProgress
                val hoverLiftY = 1.2.dp.toPx() * hoverProgress
                translationX = dx * 0.72f * pressProgress - hoverLiftX
                translationY = dy * 0.72f * pressProgress - hoverLiftY
            },
            content = content
        )
    }
}

private fun DrawScope.drawExtrudedRaisedButton(
    baseExtrudeX: Float,
    baseExtrudeY: Float,
    reserveRightPx: Float,
    reserveBottomPx: Float,
    cutPx: Float,
    pressProgress: Float,
    hoverProgress: Float,
    isSelected: Boolean,
    enabled: Boolean,
    accentColor: Color,
    showBorder: Boolean,
    shadowPath: Path,
    facePath: Path,
    wallPath: Path,
    highlightPath: Path
) {
    val faceW = (size.width - reserveRightPx).coerceAtLeast(10f)
    val faceH = (size.height - reserveBottomPx).coerceAtLeast(10f)
    val c = cutPx.coerceIn(0f, minOf(faceW, faceH) * 0.36f)

    // Âncora da base fica fixa em (baseExtrudeX, baseExtrudeY), enquanto a face superior se desloca
    val hoverLiftX = 1.0.dp.toPx() * hoverProgress
    val hoverLiftY = 1.2.dp.toPx() * hoverProgress
    val faceOffsetX = baseExtrudeX * 0.72f * pressProgress - hoverLiftX
    val faceOffsetY = baseExtrudeY * 0.72f * pressProgress - hoverLiftY

    val baseAnchorX = baseExtrudeX
    val baseAnchorY = baseExtrudeY
    val currentDepthX = (baseAnchorX - faceOffsetX).coerceAtLeast(0.8f)
    val currentDepthY = (baseAnchorY - faceOffsetY).coerceAtLeast(1.0f)

    fun buildFaceOutline(target: Path, ox: Float, oy: Float) {
        target.reset()
        target.moveTo(ox + c, oy)
        target.lineTo(ox + faceW, oy)
        target.lineTo(ox + faceW, oy + faceH - c)
        target.lineTo(ox + faceW - c, oy + faceH)
        target.lineTo(ox, oy + faceH)
        target.lineTo(ox, oy + c)
        target.close()
    }

    // 1. Sombra projetada atrás da base extrudada (encolhe e fica mais justa quando pressionado)
    val shadowSpreadScale = (1f - pressProgress * 0.72f + hoverProgress * 0.22f).coerceAtLeast(0.15f)
    val shadowSpreadX = 2.8.dp.toPx() * shadowSpreadScale
    val shadowSpreadY = 3.2.dp.toPx() * shadowSpreadScale
    val shadowAlphas = if (enabled) {
        floatArrayOf(0.24f * shadowSpreadScale, 0.44f * shadowSpreadScale, 0.68f)
    } else {
        floatArrayOf(0.14f, 0.24f, 0.36f)
    }
    for (i in 0..2) {
        val factor = 1f - i * 0.32f
        buildFaceOutline(
            shadowPath,
            baseAnchorX + shadowSpreadX * factor,
            baseAnchorY + shadowSpreadY * factor
        )
        drawPath(
            path = shadowPath,
            color = Color.Black.copy(alpha = shadowAlphas[i].coerceIn(0f, 0.78f))
        )
    }

    // 2. Parede lateral direita extrudada (encolhe dinamicamente ao pressionar)
    if (currentDepthX > 0.6f) {
        wallPath.reset()
        wallPath.moveTo(faceOffsetX + faceW, faceOffsetY)
        wallPath.lineTo(baseAnchorX + faceW, baseAnchorY)
        wallPath.lineTo(baseAnchorX + faceW, baseAnchorY + faceH - c)
        wallPath.lineTo(faceOffsetX + faceW, faceOffsetY + faceH - c)
        wallPath.close()
        drawPath(
            path = wallPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF394454),
                    Color(0xFF212833),
                    Color(0xFF141921)
                ),
                startY = faceOffsetY,
                endY = baseAnchorY + faceH
            )
        )
        if (showBorder) {
            drawLine(
                color = accentColor.copy(alpha = if (isSelected) 0.45f else 0.22f),
                start = Offset(baseAnchorX + faceW - 0.5f, baseAnchorY),
                end = Offset(baseAnchorX + faceW - 0.5f, baseAnchorY + faceH - c),
                strokeWidth = 1.dp.toPx()
            )
        }
    }

    // 3. Faceta chanfrada 3D inferior-direita
    if (c > 0.5f) {
        wallPath.reset()
        wallPath.moveTo(faceOffsetX + faceW, faceOffsetY + faceH - c)
        wallPath.lineTo(baseAnchorX + faceW, baseAnchorY + faceH - c)
        wallPath.lineTo(baseAnchorX + faceW - c, baseAnchorY + faceH)
        wallPath.lineTo(faceOffsetX + faceW - c, faceOffsetY + faceH)
        wallPath.close()
        drawPath(
            path = wallPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF475466),
                    Color(0xFF28313E),
                    Color(0xFF161C24)
                ),
                start = Offset(faceOffsetX + faceW, faceOffsetY + faceH - c),
                end = Offset(baseAnchorX + faceW - c, baseAnchorY + faceH)
            )
        )
    }

    // 4. Parede inferior extrudada com friso metálico + nuance da cor de acento
    if (currentDepthY > 0.6f) {
        wallPath.reset()
        wallPath.moveTo(faceOffsetX, faceOffsetY + faceH)
        wallPath.lineTo(faceOffsetX + faceW - c, faceOffsetY + faceH)
        wallPath.lineTo(baseAnchorX + faceW - c, baseAnchorY + faceH)
        wallPath.lineTo(baseAnchorX, baseAnchorY + faceH)
        wallPath.close()
        drawPath(
            path = wallPath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF141921),
                    Color(0xFF242B37),
                    Color(0xFF2E3847),
                    Color(0xFF12171E)
                ),
                startX = faceOffsetX,
                endX = baseAnchorX + faceW
            )
        )
        if (showBorder) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isSelected) 0.35f else 0.14f),
                        Autovex3DMath.lighten(accentColor, 0.35f).copy(
                            alpha = if (isSelected) 0.72f else (0.34f + pressProgress * 0.24f)
                        ),
                        accentColor.copy(alpha = if (isSelected) 0.35f else 0.14f)
                    )
                ),
                start = Offset(baseAnchorX, baseAnchorY + faceH - 0.6f),
                end = Offset(baseAnchorX + faceW - c, baseAnchorY + faceH - 0.6f),
                strokeWidth = 1.25.dp.toPx()
            )
        }
    }

    // 5. Vinco escuro de separação entre corpo extrudado e face elevada
    wallPath.reset()
    wallPath.moveTo(faceOffsetX, faceOffsetY + faceH)
    wallPath.lineTo(faceOffsetX + faceW - c, faceOffsetY + faceH)
    wallPath.lineTo(faceOffsetX + faceW, faceOffsetY + faceH - c)
    wallPath.lineTo(faceOffsetX + faceW, faceOffsetY)
    drawPath(
        path = wallPath,
        color = Color(0xEC030407),
        style = Stroke(width = 2.0f)
    )

    // 6. Face frontal elevada em aço escovado escuro (nunca afundada quando isSelected = true)
    buildFaceOutline(facePath, faceOffsetX, faceOffsetY)
    val faceColors = when {
        !enabled -> listOf(Color(0xFF1B2027), Color(0xFF14181E), Color(0xFF11151B))
        isSelected -> listOf(
            Autovex3DMath.lighten(Color(0xFF2B3543), 0.08f),
            Color(0xFF1F2834),
            Color(0xFF18202B),
            Color(0xFF25303F)
        )
        else -> listOf(
            Color(0xFF2D3642),
            Color(0xFF212833),
            Color(0xFF191E27),
            Color(0xFF242C37),
            Color(0xFF151921)
        )
    }
    drawPath(
        path = facePath,
        brush = Brush.linearGradient(
            colors = faceColors,
            start = Offset(faceOffsetX, faceOffsetY),
            end = Offset(faceOffsetX + faceW, faceOffsetY + faceH)
        )
    )

    clipPath(facePath) {
        // Reflexo especular superior-esquerdo (diminui levemente quando pressionado, aumenta no hover/seleção)
        val sheenBoost = 0.12f + hoverProgress * 0.07f + (if (isSelected) 0.05f else 0f) - pressProgress * 0.04f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE6EEF8).copy(alpha = sheenBoost.coerceIn(0.05f, 0.22f)),
                    Color.Transparent
                ),
                center = Offset(faceOffsetX + faceW * 0.14f, faceOffsetY + faceH * 0.16f),
                radius = maxOf(faceW, faceH) * 0.65f
            ),
            radius = maxOf(faceW, faceH) * 0.65f,
            center = Offset(faceOffsetX + faceW * 0.14f, faceOffsetY + faceH * 0.16f)
        )

        // Brilho sutil da cor de acento dentro da face quando selecionado ou pressionado
        if (showBorder && (isSelected || pressProgress > 0.02f)) {
            val accentTintAlpha = (if (isSelected) 0.14f else 0f) + pressProgress * 0.10f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = accentTintAlpha.coerceIn(0f, 0.24f)),
                        Color.Transparent
                    ),
                    center = Offset(faceOffsetX + faceW * 0.85f, faceOffsetY + faceH * 0.85f),
                    radius = maxOf(faceW, faceH) * 0.6f
                ),
                radius = maxOf(faceW, faceH) * 0.6f,
                center = Offset(faceOffsetX + faceW * 0.85f, faceOffsetY + faceH * 0.85f)
            )
        }

        // Varredura diagonal metálica no hover
        if (hoverProgress > 0.02f) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.10f * hoverProgress),
                        (if (showBorder) accentColor else Color.White).copy(alpha = 0.12f * hoverProgress),
                        Color.Transparent
                    ),
                    start = Offset(faceOffsetX + faceW * 0.15f, faceOffsetY),
                    end = Offset(faceOffsetX + faceW * 0.85f, faceOffsetY + faceH)
                ),
                topLeft = Offset(faceOffsetX, faceOffsetY),
                size = Size(faceW, faceH)
            )
        }

        // Micro-ranhuras lineares do aço escovado
        var yLine = faceOffsetY + 3f
        var alt = false
        while (yLine < faceOffsetY + faceH - 2f) {
            drawLine(
                color = Color(0.90f, 0.94f, 1f, if (alt) 0.075f else 0.032f),
                start = Offset(faceOffsetX, yLine),
                end = Offset(faceOffsetX + faceW, yLine),
                strokeWidth = 0.8f
            )
            drawLine(
                color = Color(0f, 0f, 0f, if (alt) 0.14f else 0.06f),
                start = Offset(faceOffsetX, yLine + 1f),
                end = Offset(faceOffsetX + faceW, yLine + 1f),
                strokeWidth = 0.9f
            )
            yLine += 3.5f
            alt = !alt
        }
    }

    // 7. Contorno chanfrado opcional (omitido quando showBorder = false)
    if (showBorder) {
        val borderStrokeWidth = if (isSelected) 1.75.dp.toPx() else 1.35.dp.toPx()
        val borderBrush = when {
            !enabled -> Brush.linearGradient(listOf(Color(0xFF394350), Color(0xFF222831)))
            isSelected -> Brush.linearGradient(
                colors = listOf(
                    Autovex3DMath.lighten(accentColor, 0.45f),
                    accentColor,
                    accentColor.copy(alpha = 0.78f)
                ),
                start = Offset(faceOffsetX, faceOffsetY),
                end = Offset(faceOffsetX + faceW, faceOffsetY + faceH)
            )
            else -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFFC8D5E6),
                    accentColor.copy(alpha = 0.55f + hoverProgress * 0.25f + pressProgress * 0.30f),
                    Color(0xFF536377),
                    accentColor.copy(alpha = 0.42f + pressProgress * 0.35f)
                ),
                start = Offset(faceOffsetX, faceOffsetY),
                end = Offset(faceOffsetX + faceW, faceOffsetY + faceH)
            )
        }
        drawPath(
            path = facePath,
            brush = borderBrush,
            style = Stroke(width = borderStrokeWidth)
        )

        // Reflexo especular nítido no bisel superior-esquerdo (característico de botão metálico elevado)
        highlightPath.reset()
        highlightPath.moveTo(faceOffsetX + 1.5f, faceOffsetY + faceH * 0.72f)
        highlightPath.lineTo(faceOffsetX + 1.5f, faceOffsetY + c + 0.5f)
        highlightPath.lineTo(faceOffsetX + c + 0.5f, faceOffsetY + 1.5f)
        highlightPath.lineTo(faceOffsetX + faceW - 1.5f, faceOffsetY + 1.5f)
        drawPath(
            path = highlightPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.35f + hoverProgress * 0.20f - pressProgress * 0.14f).coerceIn(0.15f, 0.60f)),
                    Color(0xFFF0F6FC).copy(alpha = (0.68f + hoverProgress * 0.20f - pressProgress * 0.20f).coerceIn(0.30f, 0.88f)),
                    if (isSelected) accentColor.copy(alpha = 0.70f) else Color(0xFF8C9BAE)
                ),
                start = Offset(faceOffsetX, faceOffsetY),
                end = Offset(faceOffsetX + faceW, faceOffsetY + 12f)
            ),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Halo discreto nas bordas ao selecionar ou pressionar
        if ((isSelected || pressProgress > 0.05f) && enabled) {
            val edgeGlowAlpha = if (isSelected) 0.22f + pressProgress * 0.12f else pressProgress * 0.24f
            drawPath(
                path = facePath,
                color = accentColor.copy(alpha = edgeGlowAlpha.coerceIn(0f, 0.36f)),
                style = Stroke(width = 3.2.dp.toPx())
            )
        }
    }
}
