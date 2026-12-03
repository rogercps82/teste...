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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled

/**
 * Botão / Sub-Card Elevado em METAL USINADO 3D CNC DE PRECISÃO (Central Analítica e Seletores) — AUTOVEX 2.0.
 */
@Composable
fun AutovexRaisedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSelected: Boolean = false,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    cutCornerSize: Dp = 8.dp,
    extrudeX: Dp = 0.dp,
    extrudeY: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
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
        animationSpec = if (motionEnabled) spring(stiffness = 780f, dampingRatio = 0.68f) else snap(),
        label = "raised_btn_press"
    )
    val hoverProgress by animateFloatAsState(
        targetValue = if (enabled && isHovered && !isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) tween(durationMillis = 150) else snap(),
        label = "raised_btn_hover"
    )

    val cornerDp = autovexPremiumButtonCornerDp(cutCornerSize, isCompact = false)
    val shape = CutCornerShape(cornerDp)

    val taggedModifier = if (!testTag.isNullOrBlank()) {
        modifier.testTag(testTag)
    } else {
        modifier
    }
    val scratchPaths = remember { AutovexButtonScratchPaths() }

    Box(
        modifier = taggedModifier
            .defaultMinSize(minHeight = 54.dp)
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .drawBehind {
                drawPremiumIndustrialButton3D(
                    topLeft = Offset.Zero,
                    buttonSize = size,
                    cornerRadiusDp = cornerDp,
                    accentColor = accentColor,
                    isPrimary = false,
                    isSelected = isSelected,
                    enabled = enabled,
                    pressProgress = pressProgress,
                    hoverProgress = hoverProgress,
                    scratchPaths = scratchPaths
                )
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = if (enabled) ripple(color = accentColor) else null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = contentAlignment
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                translationX = autovexPremiumCapTranslationXPx(pressProgress, this)
                translationY = autovexPremiumCapTranslationYPx(pressProgress, this)
            },
            contentAlignment = contentAlignment,
            content = content
        )
    }
}
