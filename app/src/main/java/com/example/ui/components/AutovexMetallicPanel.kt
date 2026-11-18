package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalCardBorderAnimationEnabled
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LocalVehicleThemeColor

/**
 * Painel Metálico Industrial 3D Extreme Depth AUTOVEX:
 * - Geometria tridimensional real com extrusão lateral e inferior visível, chassi rebaixado e placa frontal elevada.
 * - Múltiplas camadas de metal escovado, biséis chanfrados multi-nível e sombras profundas projetadas.
 * - Iluminação direcional ciano (topo-esquerda) e laranja/tema (base-direita).
 * - Parafusos sextavados 3D usinados com cavidade rebaixada e brilho especular.
 * - Pulso luminoso na borda estritamente condicionado à preferência global do usuário.
 */
@Composable
fun AutovexMetallicPanel(
    modifier: Modifier = Modifier,
    hasOrangeBottomGlow: Boolean = false,
    hasRivets: Boolean = true,
    cutCornerSize: Dp = 12.dp,
    testTag: String = "metallic_panel",
    content: @Composable () -> Unit
) {
    val currentThemeColor = LocalVehicleThemeColor.current
    val motionEnabled = LocalMotionEnabled.current
    val lifecycleActive = rememberLifecycleActive()

    val borderAnimationEnabled = LocalCardBorderAnimationEnabled.current
    val pulseActive = motionEnabled && lifecycleActive && borderAnimationEnabled
    val pulseProgress = if (pulseActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "metallic_panel_traveling_pulse")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = AutovexMotionTokens.PANEL_PULSE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_progress"
        )
        anim
    } else {
        0f
    }

    val isHeaderPlate = cutCornerSize <= 0.dp
    val extrudeX = if (isHeaderPlate) 0.dp else 6.5.dp
    val extrudeY = if (isHeaderPlate) 5.5.dp else 7.5.dp
    val reserveRight = if (isHeaderPlate) 0.dp else extrudeX + 2.dp
    val reserveBottom = extrudeY + 2.5.dp

    val cachedFacePath = remember { Path() }
    val cachedAuxPath = remember { Path() }
    val cachedInnerPath = remember { Path() }
    val cachedHighlightPath = remember { Path() }
    val cachedTrajectory = remember { Path() }
    val cachedSegmentPath = remember { Path() }
    val cachedMeasure = remember { PathMeasure() }

    Box(
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth()
            .drawBehind {
                val w = size.width
                val h = size.height
                val dx = extrudeX.toPx()
                val dy = extrudeY.toPx()
                val faceW = (w - reserveRight.toPx()).coerceAtLeast(8f)
                val faceH = (h - reserveBottom.toPx()).coerceAtLeast(8f)
                val c = cutCornerSize.toPx().coerceIn(0f, minOf(faceW, faceH) * 0.4f)

                draw3DCutCornerBlock(
                    faceW = faceW,
                    faceH = faceH,
                    cutPx = c,
                    depthX = dx,
                    depthY = dy,
                    accentGlow = currentThemeColor.glowColor,
                    secondaryCoolGlow = Color(0xFF00E5FF),
                    hasWarmBottomGlow = hasOrangeBottomGlow,
                    facePath = cachedFacePath,
                    auxPath = cachedAuxPath,
                    innerPath = cachedInnerPath,
                    highlightPath = cachedHighlightPath,
                    drawGrooves = true,
                    isRecessedInset = false
                )

                if (pulseActive) {
                    cachedTrajectory.reset()
                    cachedTrajectory.moveTo(0f, faceH)
                    cachedTrajectory.lineTo(faceW - c, faceH)
                    if (c > 0.5f) {
                        cachedTrajectory.lineTo(faceW, faceH - c)
                    }
                    cachedTrajectory.lineTo(faceW, 0f)

                    cachedMeasure.setPath(cachedTrajectory, false)
                    val totalLength = cachedMeasure.length

                    if (totalLength > 0f) {
                        val waveLength = totalLength * 0.38f
                        val leadDist = pulseProgress * (totalLength + waveLength)
                        val tailDist = leadDist - waveLength

                        val startDist = tailDist.coerceAtLeast(0f)
                        val stopDist = leadDist.coerceAtMost(totalLength)

                        if (stopDist > startDist) {
                            cachedSegmentPath.reset()
                            cachedMeasure.getSegment(startDist, stopDist, cachedSegmentPath, true)

                            val currentFraction = (stopDist / totalLength).coerceIn(0f, 1f)
                            val brightnessFactor = 0.35f + 0.65f * currentFraction
                            val haloAlpha = (0.30f + 0.55f * currentFraction).coerceIn(0.25f, 0.92f)
                            val haloColor = if (currentFraction > 0.65f) {
                                currentThemeColor.glowColor.copy(alpha = haloAlpha)
                            } else {
                                currentThemeColor.primaryColor.copy(alpha = haloAlpha)
                            }

                            drawPath(
                                path = cachedSegmentPath,
                                color = haloColor,
                                style = Stroke(width = 5.4.dp.toPx(), cap = StrokeCap.Round)
                            )

                            val coreColor = when {
                                currentFraction > 0.70f -> currentThemeColor.lightGlow.copy(alpha = brightnessFactor.coerceIn(0.5f, 1.0f))
                                currentFraction > 0.35f -> currentThemeColor.glowColor.copy(alpha = brightnessFactor.coerceIn(0.4f, 0.9f))
                                else -> currentThemeColor.primaryColor.copy(alpha = brightnessFactor.coerceIn(0.3f, 0.7f))
                            }

                            drawPath(
                                path = cachedSegmentPath,
                                color = coreColor,
                                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                if (hasRivets) {
                    fun draw3DMachinedScrew(sx: Float, sy: Float) {
                        drawCircle(
                            color = Color(0xCC030508),
                            radius = 5.4f,
                            center = Offset(sx + 1f, sy + 1.2f)
                        )
                        drawCircle(
                            color = Color(0xFF0A0E14),
                            radius = 4.6f,
                            center = Offset(sx, sy)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFE7EFF8), Color(0xFF8CA0B8), Color(0xFF394657)),
                                center = Offset(sx - 1.3f, sy - 1.3f),
                                radius = 4.5f
                            ),
                            radius = 3.8f,
                            center = Offset(sx, sy)
                        )
                        drawCircle(color = Color(0xFF1E2631), radius = 1.9f, center = Offset(sx, sy))
                        drawLine(
                            color = Color(0xFF090C10),
                            start = Offset(sx - 2.0f, sy - 0.6f),
                            end = Offset(sx + 2.0f, sy + 0.6f),
                            strokeWidth = 1.0f
                        )
                    }

                    val cornerInset = (c * 0.56f + 4.dp.toPx()).coerceIn(9f, faceW * 0.25f)
                    val edgePad = 7.5.dp.toPx()
                    draw3DMachinedScrew(cornerInset, cornerInset)
                    draw3DMachinedScrew(faceW - edgePad, edgePad)
                    draw3DMachinedScrew(edgePad, faceH - edgePad)
                    draw3DMachinedScrew(faceW - cornerInset, faceH - cornerInset)
                }
            }
            .padding(
                start = 14.dp,
                top = if (isHeaderPlate) 11.dp else 14.dp,
                end = 14.dp + reserveRight,
                bottom = (if (isHeaderPlate) 11.dp else 14.dp) + reserveBottom
            )
    ) {
        content()
    }
}
