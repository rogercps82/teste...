package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalFuelVisualTheme

enum class IndustrialButtonType {
    STEEL_SECONDARY, // Tecla mecânica 3D em aço escuro usinado
    ORANGE_PRIMARY,  // Tecla mecânica 3D anodizada em alto-relevo (+ ABASTECER / CONFIRMAR)
    SQUARE_ICON      // Tecla compacta quadrada em aço usinado
}

private val DisabledMetalInk = Color(0xFF9BA8B8)

/**
 * Botão Mecânico Industrial 3D CNC de Precisão — AUTOVEX 2.0:
 * - Estrutura padronizada em 5 camadas físicas (Base -> Corpo -> Chanfro -> Superfície -> LED Integrado).
 * - Cantos com raio uniforme, simetria rigorosa e alinhamento central em todos os estados.
 * - Afundamento vertical real apenas da tecla central (`pressGlow`), mantendo a base/moldura estáveis.
 */
@Composable
fun AutovexIndustrialButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    type: IndustrialButtonType = IndustrialButtonType.STEEL_SECONDARY,
    icon: ImageVector? = null,
    iconWidget: (@Composable () -> Unit)? = null,
    height: Dp = 48.dp,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isSelected: Boolean = false,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    testTag: String = "industrial_btn"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val canInteract = enabled && !isLoading

    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed && canInteract) 1f else 0f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.58f),
        label = "ind_btn_press_glow"
    )

    val isCompact = type == IndustrialButtonType.SQUARE_ICON
    val cornerDp = autovexPremiumButtonCornerDp(
        requestedDp = if (isCompact) 6.dp else 8.dp,
        isCompact = isCompact
    )
    val shape = CutCornerShape(cornerDp)

    val isPrimary = type == IndustrialButtonType.ORANGE_PRIMARY
    val isLightNeutral = accentColor.luminance() > 0.44f
    val useDarkInk = enabled && isPrimary && !isLightNeutral && accentColor.luminance() >= 0.24f

    val effectiveHeight = (height + 4.dp).coerceAtLeast(48.dp)
    val scratchPaths = remember { AutovexButtonScratchPaths() }

    Box(
        modifier = modifier
            .testTag(testTag)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .height(effectiveHeight)
            .graphicsLayer {
                val pressScale = 1f - (0.035f * pressGlow)
                scaleX = pressScale
                scaleY = pressScale
            }
            .drawBehind {
                drawPremiumIndustrialButton3D(
                    topLeft = Offset.Zero,
                    buttonSize = size,
                    cornerRadiusDp = cornerDp,
                    accentColor = accentColor,
                    isPrimary = isPrimary,
                    isSelected = isSelected && !isPrimary,
                    enabled = enabled,
                    pressProgress = pressGlow,
                    scratchPaths = scratchPaths
                )
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = if (canInteract) ripple(color = Color.White) else null,
                enabled = canInteract,
                onClick = onClick
            )
            .padding(horizontal = if (isCompact) 0.dp else 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val textColor = when {
            !enabled -> DisabledMetalInk
            useDarkInk -> Color(0xFF140A02)
            else -> Color.White
        }

        Row(
            modifier = Modifier.graphicsLayer {
                translationX = autovexPremiumCapTranslationXPx(pressGlow, this)
                translationY = autovexPremiumCapTranslationYPx(pressGlow, this)
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    color = textColor,
                    strokeWidth = 2.dp
                )
                if (text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            } else if (iconWidget != null) {
                iconWidget()
                if (text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp)
                )
                if (text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }

            val displayLabel = if (isLoading) "PROCESSANDO..." else text
            if (displayLabel.isNotEmpty()) {
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        letterSpacing = 0.6.sp,
                        color = textColor,
                        shadow = null
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
