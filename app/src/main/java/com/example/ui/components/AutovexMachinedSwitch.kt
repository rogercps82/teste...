package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.ui.animations.autovexPressScale
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled

/**
 * Chave seletora metálica em cavidade escavada — AUTOVEX 2.0 (Sport Dark Brushed Steel):
 * - Aparência tátil de seletor físico usinado deslizando dentro de uma cavidade em baixo-relevo.
 * - Estados ATIVO (LED aceso + cursor metálico à direita + destaque de acento) e INATIVO
 *   (cavidade grafite apagada + cursor recuado à esquerda) inconfundíveis.
 * - Área mínima de toque garantida >= 48 x 48 dp, com suporte a Ripple, animação controlada
 *   por [LocalMotionEnabled], estado externo controlado e semântica completa (`Role.Switch`).
 */
@Composable
fun AutovexMachinedSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    contentDescriptionText: String = "Alternar opção",
    testTag: String = "autovex_machined_switch"
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (motionEnabled) spring(stiffness = 660f, dampingRatio = 0.74f) else snap(),
        label = "machined_switch_thumb"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) spring(stiffness = 780f, dampingRatio = 0.68f) else snap(),
        label = "machined_switch_press"
    )
    val activeGlowColor by animateColorAsState(
        targetValue = if (checked) accentColor else Color(0xFF475261),
        animationSpec = if (motionEnabled) tween(durationMillis = 180) else snap(),
        label = "machined_switch_color"
    )

    val trackPath = remember { Path() }
    val thumbPath = remember { Path() }
    val thumbShadowPath = remember { Path() }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 58.dp, minHeight = 48.dp)
            .testTag(testTag)
            .autovexPressScale(interactionSource = interactionSource, enabled = enabled, pressedScale = 0.96f)
            .semantics(mergeDescendants = false) {
                contentDescription = contentDescriptionText
                stateDescription = if (checked) "Ativado" else "Desativado"
            }
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = if (enabled) ripple(bounded = false, radius = 26.dp, color = accentColor) else null,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(width = 54.dp, height = 28.dp)
                .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
        ) {
            val w = size.width
            val h = size.height
            if (w <= 8f || h <= 8f) return@Canvas

            val trackCut = 6.dp.toPx().coerceAtMost(h * 0.28f)
            buildOctagonalChamferPath(0f, 0f, w, h, trackCut, trackPath)

            // 1. Cavidade escavada da chave com iluminação seletiva quando ativa
            drawMachinedRecessedCavity(
                topLeft = Offset.Zero,
                cavitySize = size,
                cutPx = trackCut,
                accentColor = activeGlowColor,
                isFocused = checked && enabled,
                accentIntensity = if (checked && enabled) 0.90f else 0.14f
            )

            // Filete luminoso interno no trilho quando ativo vs sulco grafite apagado quando inativo
            clipPath(trackPath) {
                val trackLineY = h * 0.5f
                val leftEdge = 7.dp.toPx()
                val rightEdge = w - 7.dp.toPx()

                if (checked && enabled) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.35f),
                                Autovex3DMath.lighten(accentColor, 0.42f).copy(alpha = 0.90f),
                                accentColor.copy(alpha = 0.65f)
                            ),
                            startX = leftEdge,
                            endX = rightEdge
                        ),
                        start = Offset(leftEdge, trackLineY),
                        end = Offset(rightEdge * 0.65f, trackLineY),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Micro LED circular aceso na extremidade esquerda da cavidade (indicação inequívoca de ON)
                    drawCircle(
                        color = accentColor.copy(alpha = 0.36f),
                        radius = 5.5.dp.toPx(),
                        center = Offset(9.5.dp.toPx(), trackLineY)
                    )
                    drawCircle(
                        color = Autovex3DMath.lighten(accentColor, 0.55f),
                        radius = 2.3.dp.toPx(),
                        center = Offset(9.5.dp.toPx(), trackLineY)
                    )
                } else {
                    // Trilha escavada escura e marcador OFF discreto à direita
                    drawLine(
                        color = Color(0xFF1A212B),
                        start = Offset(leftEdge, trackLineY),
                        end = Offset(rightEdge, trackLineY),
                        strokeWidth = 2.0.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color(0xFF4B5768),
                        radius = 2.2.dp.toPx(),
                        center = Offset(w - 9.5.dp.toPx(), trackLineY),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
            }

            // 2. Cursor metálico usinado em alto-relevo deslizando na cavidade
            val pad = 3.dp.toPx()
            val thumbW = 24.dp.toPx()
            val thumbH = h - pad * 2f
            val thumbCut = 4.5.dp.toPx().coerceAtMost(minOf(thumbW, thumbH) * 0.28f)
            val travelX = (w - pad * 2f - thumbW).coerceAtLeast(0f)
            val pressShift = 0.9.dp.toPx() * pressProgress
            val thumbX = pad + travelX * thumbProgress + pressShift * 0.5f
            val thumbY = pad + pressShift

            // Sombra projetada do cursor dentro da cavidade
            buildOctagonalChamferPath(
                left = thumbX + 1.2.dp.toPx() * (1f - 0.5f * pressProgress),
                top = thumbY + 1.6.dp.toPx() * (1f - 0.5f * pressProgress),
                width = thumbW,
                height = thumbH,
                cutPx = thumbCut,
                outPath = thumbShadowPath
            )
            drawPath(path = thumbShadowPath, color = Color(0x96000000))

            // Corpo metálico do cursor
            buildOctagonalChamferPath(thumbX, thumbY, thumbW, thumbH, thumbCut, thumbPath)
            val isLightAccent = accentColor.luminance() > 0.48f
            val topTone = when {
                !enabled -> Color(0xFF39424E)
                checked && !isLightAccent -> lerp(Color(0xFF758496), Autovex3DMath.lighten(accentColor, 0.36f), 0.34f)
                checked -> Color(0xFF8392A4)
                else -> Color(0xFF4B5767)
            }
            val midTone = when {
                !enabled -> Color(0xFF252C35)
                checked -> Color(0xFF2D3745)
                else -> Color(0xFF232B36)
            }
            val bottomTone = Color(0xFF131820)

            drawPath(
                path = thumbPath,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to topTone,
                        0.50f to midTone,
                        1.00f to bottomTone
                    ),
                    start = Offset(thumbX, thumbY),
                    end = Offset(thumbX + thumbW, thumbY + thumbH)
                )
            )

            // Contorno chanfrado do cursor
            drawPath(
                path = thumbPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (checked && enabled) Color(0xFFEAF2FA) else Color(0xFF9FB0C4),
                        if (checked && enabled) accentColor.copy(alpha = 0.85f) else Color(0xFF2E3846)
                    ),
                    start = Offset(thumbX, thumbY),
                    end = Offset(thumbX + thumbW, thumbY + thumbH)
                ),
                style = Stroke(width = 1.15.dp.toPx())
            )

            // Ranhura central de aderência + LED frontal no cursor
            val gripX = thumbX + thumbW * 0.5f
            drawLine(
                color = if (checked && enabled) {
                    Autovex3DMath.lighten(accentColor, 0.50f)
                } else {
                    Color(0xFF6F7E90)
                },
                start = Offset(gripX, thumbY + 5.dp.toPx()),
                end = Offset(gripX, thumbY + thumbH - 5.dp.toPx()),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Pequena nervura lateral para leitura tátil imediata
            drawRoundRect(
                color = if (checked && enabled) accentColor.copy(alpha = 0.90f) else Color(0xFF2F3845),
                topLeft = Offset(thumbX + 4.dp.toPx(), thumbY + thumbH - 3.0.dp.toPx()),
                size = Size(thumbW - 8.dp.toPx(), 1.6.dp.toPx()),
                cornerRadius = CornerRadius(1f, 1f)
            )
        }
    }
}
