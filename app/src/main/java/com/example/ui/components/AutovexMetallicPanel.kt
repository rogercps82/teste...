package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.animations.LocalAutovexViewportVisible
import com.example.ui.animations.autovexMetallicEntrance
import com.example.ui.theme.LocalFuelVisualTheme

/**
 * Painel Principal em METAL USINADO 3D ALTO-RELEVO (Aço Escovado + Alumínio Industrial) — AUTOVEX 2.0:
 * - Geometria octogonal chanfrada a 45°, moldura metálica chanfrada espessa em múltiplos níveis,
 *   superfície de aço escovado de alto contraste, parafusos metálicos 3D nos 4 cantos e
 *   sombras projetadas profundas destacando a peça física sobre a fibra de carbono.
 */
@Composable
fun AutovexMetallicPanel(
    modifier: Modifier = Modifier,
    hasOrangeBottomGlow: Boolean = false,
    hasRivets: Boolean = true,
    cutCornerSize: Dp = 12.dp,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    testTag: String = "metallic_panel",
    content: @Composable () -> Unit
) {
    val isHeaderPlate = cutCornerSize <= 0.dp
    val effectiveCutDp = if (isHeaderPlate) 8.dp else cutCornerSize.coerceIn(8.dp, 15.dp)
    val scratchPaths = remember { AutovexPanelScratchPaths() }
    val currentAccent by rememberUpdatedState(accentColor)
    val currentBottomGlow by rememberUpdatedState(hasOrangeBottomGlow)
    val currentRivets by rememberUpdatedState(hasRivets && !isHeaderPlate)
    val hostView = LocalView.current
    var isInViewport by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .testTag(testTag)
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                val viewportHeight = hostView.height.toFloat()
                if (viewportHeight > 0f) {
                    val visibleHeight = (minOf(bounds.bottom, viewportHeight) - maxOf(bounds.top, 0f)).coerceAtLeast(0f)
                    isInViewport = visibleHeight > 0f && visibleHeight >= bounds.height * 0.18f
                }
            }
            .autovexMetallicEntrance(isVisible = isInViewport)
            .fillMaxWidth()
            .drawWithCache {
                val cutPx = effectiveCutDp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.30f)
                val resolvedAccent = currentAccent
                val resolvedBottomGlow = currentBottomGlow
                val resolvedRivets = currentRivets
                onDrawBehind {
                    drawOpticalLiquidGlassPanel(
                        topLeft = Offset.Zero,
                        glassSize = size,
                        cornerRadius = CornerRadius(cutPx, cutPx),
                        accentColor = resolvedAccent,
                        drawDropShadow = true,
                        bottomCyanGlowAlpha = if (resolvedBottomGlow) 0.42f else 0.24f,
                        shimmerProgress = null,
                        cutCornerPx = cutPx,
                        hasRivets = resolvedRivets,
                        accentPerimeterGlow = resolvedBottomGlow,
                        scratchPaths = scratchPaths
                    )
                }
            }
            .padding(
                horizontal = if (hasRivets && !isHeaderPlate) 16.dp else 14.dp,
                vertical = if (isHeaderPlate) 12.dp else 15.dp
            )
    ) {
        CompositionLocalProvider(LocalAutovexViewportVisible provides isInViewport) {
            content()
        }
    }
}
