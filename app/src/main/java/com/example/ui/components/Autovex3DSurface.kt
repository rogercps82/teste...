package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFuelVisualTheme

/**
 * Utilitários matemáticos de cor e iluminação metálica do AUTOVEX 2.0.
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
 * Renderiza painel chanfrado octogonal em METAL USINADO 3D ALTO-RELEVO.
 * Preserva 100% da assinatura para compatibilidade imediata com todos os módulos do app.
 */
internal fun DrawScope.draw3DCutCornerBlock(
    faceW: Float,
    faceH: Float,
    cutPx: Float,
    depthX: Float,
    depthY: Float,
    accentGlow: Color,
    secondaryCoolGlow: Color,
    hasWarmBottomGlow: Boolean,
    facePath: Path,
    auxPath: Path,
    innerPath: Path,
    highlightPath: Path,
    drawGrooves: Boolean = true,
    isRecessedInset: Boolean = false
) {
    if (faceW <= 4f || faceH <= 4f) return
    val resolvedCut = (if (cutPx > 0.5f) cutPx else 10.dp.toPx())
        .coerceAtMost(minOf(faceW, faceH) * 0.30f)

    drawOpticalLiquidGlassPanel(
        topLeft = Offset.Zero,
        glassSize = Size(faceW, faceH),
        cornerRadius = CornerRadius(resolvedCut, resolvedCut),
        accentColor = secondaryCoolGlow,
        drawDropShadow = !isRecessedInset,
        tintTop = if (isRecessedInset) Color(0xFF1A2029) else null,
        tintMid = if (isRecessedInset) Color(0xFF12171F) else null,
        tintBottom = if (isRecessedInset) Color(0xFF0A0D12) else null,
        bottomCyanGlowAlpha = if (hasWarmBottomGlow) 0.40f else 0.24f,
        cutCornerPx = resolvedCut,
        hasRivets = !isRecessedInset && drawGrooves
    )
}

/**
 * Renderiza card chanfrado em AÇO ESCOVADO 3D ALTO-RELEVO (usado em AutovexMetallicCard).
 */
internal fun DrawScope.draw3DRoundedBlock(
    faceW: Float,
    faceH: Float,
    cornerPx: Float,
    depthX: Float,
    depthY: Float,
    faceBrush: Brush,
    accentGlow: Color,
    coolGlow: Color = accentGlow,
    hasWarmBottomLighting: Boolean = false
) {
    if (faceW <= 4f || faceH <= 4f) return
    val cutPx = cornerPx.coerceIn(8.dp.toPx(), 13.dp.toPx())
        .coerceAtMost(minOf(faceW, faceH) * 0.30f)

    drawOpticalLiquidGlassPanel(
        topLeft = Offset.Zero,
        glassSize = Size(faceW, faceH),
        cornerRadius = CornerRadius(cutPx, cutPx),
        accentColor = coolGlow,
        drawDropShadow = true,
        bottomCyanGlowAlpha = if (hasWarmBottomLighting) 0.32f else 0.22f,
        cutCornerPx = cutPx,
        hasRivets = true
    )
}

/**
 * Container compacto em METAL USINADO 3D ALTO-RELEVO para tiles de telemetria.
 */
@Composable
fun Autovex3DTile(
    modifier: Modifier = Modifier,
    cutCornerSize: Dp = 10.dp,
    extrudeX: Dp = 0.dp,
    extrudeY: Dp = 0.dp,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    coolGlowColor: Color = accentColor,
    hasWarmBottomGlow: Boolean = false,
    contentPadding: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val scratchPaths = remember { AutovexPanelScratchPaths() }
    val currentAccent by rememberUpdatedState(accentColor)
    val currentWarmGlow by rememberUpdatedState(hasWarmBottomGlow)
    Box(
        modifier = modifier
            .drawWithCache {
                val cutPx = cutCornerSize.coerceIn(7.dp, 12.dp).toPx()
                    .coerceAtMost(minOf(size.width, size.height) * 0.30f)
                val resolvedAccent = currentAccent
                val resolvedWarm = currentWarmGlow
                onDrawBehind {
                    drawOpticalLiquidGlassPanel(
                        topLeft = Offset.Zero,
                        glassSize = size,
                        cornerRadius = CornerRadius(cutPx, cutPx),
                        accentColor = resolvedAccent,
                        drawDropShadow = true,
                        bottomCyanGlowAlpha = if (resolvedWarm) 0.36f else 0.22f,
                        cutCornerPx = cutPx,
                        hasRivets = false,
                        scratchPaths = scratchPaths
                    )
                }
            }
            .padding(contentPadding),
        content = content
    )
}
