package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.autovexPressScale

enum class IndustrialButtonType {
    STEEL_SECONDARY, // + ABASTECER
    ORANGE_PRIMARY,  // FINALIZAR
    SQUARE_ICON      // X
}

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
    testTag: String = "industrial_btn"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val canInteract = enabled && !isLoading
    val cornerCut = 8.dp
    val shape = CutCornerShape(
        topStart = cornerCut,
        topEnd = cornerCut,
        bottomEnd = cornerCut,
        bottomStart = cornerCut
    )

    val contentAlpha = when {
        isLoading -> 0.9f
        !enabled -> 0.45f
        else -> 1f
    }
    val cachedButtonPath = remember { Path() }
    val cachedInnerPath = remember { Path() }

    Box(
        modifier = modifier
            .testTag(testTag)
            .height(height)
            .autovexPressScale(interactionSource, canInteract)
            .alpha(contentAlpha)
            .clip(shape)
            .clickable(
                enabled = canInteract,
                interactionSource = interactionSource,
                indication = if (canInteract) {
                    ripple(color = if (type == IndustrialButtonType.ORANGE_PRIMARY) Color.Black else Color(0xFFFF7A00))
                } else null,
                onClick = onClick
            )
            .drawBehind {
                val w = size.width
                val h = size.height
                val c = cornerCut.toPx()

                cachedButtonPath.reset()
                cachedButtonPath.moveTo(c, 0f)
                cachedButtonPath.lineTo(w - c, 0f)
                cachedButtonPath.lineTo(w, c)
                cachedButtonPath.lineTo(w, h - c)
                cachedButtonPath.lineTo(w - c, h)
                cachedButtonPath.lineTo(c, h)
                cachedButtonPath.lineTo(0f, h - c)
                cachedButtonPath.lineTo(0f, c)
                cachedButtonPath.close()

                when {
                    !enabled -> {
                        val disabledBrush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1F252E),
                                Color(0xFF151A22)
                            )
                        )
                        drawPath(path = cachedButtonPath, brush = disabledBrush)
                        drawPath(
                            path = cachedButtonPath,
                            color = Color(0xFF313B49),
                            style = Stroke(width = 1.6f)
                        )
                    }

                    type == IndustrialButtonType.ORANGE_PRIMARY -> {
                        val orangeBrush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFFFA31A),
                                Color(0xFFFF7700),
                                Color(0xFFE65500),
                                Color(0xFFB83800)
                            )
                        )
                        drawPath(path = cachedButtonPath, brush = orangeBrush)

                        val rimBrush = Brush.verticalGradient(
                            colors = if (isSelected) {
                                listOf(Color(0xFF00E5FF), Color(0xFFFFEB99), Color(0xFF00E5FF))
                            } else {
                                listOf(Color(0xFFFFEB99), Color(0xFFFF7700), Color(0xFFFF3300))
                            }
                        )
                        drawPath(path = cachedButtonPath, brush = rimBrush, style = Stroke(width = if (isSelected) 2.8f else 2.2f))

                        val inset = 2.5f
                        cachedInnerPath.reset()
                        cachedInnerPath.moveTo(c + inset, inset)
                        cachedInnerPath.lineTo(w - c - inset, inset)
                        cachedInnerPath.lineTo(w - inset, c + inset)
                        cachedInnerPath.lineTo(w - inset, h - c - inset)
                        cachedInnerPath.lineTo(w - c - inset, h - inset)
                        cachedInnerPath.lineTo(c + inset, h - inset)
                        cachedInnerPath.lineTo(inset, h - c - inset)
                        cachedInnerPath.lineTo(inset, c + inset)
                        cachedInnerPath.close()
                        drawPath(path = cachedInnerPath, color = Color(0x35FFFFFF), style = Stroke(width = 1.2f))
                    }

                    else -> {
                        val steelBrush = Brush.verticalGradient(
                            colors = if (isSelected) {
                                listOf(
                                    Color(0xFF3E2918),
                                    Color(0xFF281B12),
                                    Color(0xFF1C140E),
                                    Color(0xFF302016)
                                )
                            } else {
                                listOf(
                                    Color(0xFF333E4D),
                                    Color(0xFF222A35),
                                    Color(0xFF161B23),
                                    Color(0xFF252E3B)
                                )
                            }
                        )
                        drawPath(path = cachedButtonPath, brush = steelBrush)

                        var yb = 3f
                        while (yb < h) {
                            drawLine(
                                color = Color(1f, 1f, 1f, 0.035f),
                                start = Offset(0f, yb),
                                end = Offset(w, yb),
                                strokeWidth = 1f
                            )
                            yb += 4f
                        }

                        val borderBrush = Brush.verticalGradient(
                            colors = if (isSelected) {
                                listOf(Color(0xFFFFB333), Color(0xFFFF7700), Color(0xFFB83800))
                            } else {
                                listOf(Color(0xFFA5B7CD), Color(0xFF4C5B6E), Color(0xFF242C38))
                            }
                        )
                        drawPath(path = cachedButtonPath, brush = borderBrush, style = Stroke(width = if (isSelected) 2.4f else 1.8f))

                        val rx = 8f
                        drawCircle(color = Color(0xFF0F1318), radius = 2.8f, center = Offset(rx, h / 2f))
                        drawCircle(
                            color = if (isSelected) Color(0xFFFF9900) else Color(0xFFD0DEEE),
                            radius = 2f,
                            center = Offset(rx, h / 2f)
                        )
                        drawCircle(color = Color(0xFF0F1318), radius = 2.8f, center = Offset(w - rx, h / 2f))
                        drawCircle(
                            color = if (isSelected) Color(0xFFFF9900) else Color(0xFFD0DEEE),
                            radius = 2f,
                            center = Offset(w - rx, h / 2f)
                        )
                    }
                }
            }
            .padding(horizontal = if (type == IndustrialButtonType.SQUARE_ICON) 10.dp else 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val foregroundTint = when {
            !enabled -> Color(0xFF758599)
            type == IndustrialButtonType.ORANGE_PRIMARY -> Color(0xFF0C0F14)
            isSelected -> Color(0xFFFFB300)
            else -> Color(0xFFFF7A00)
        }
        val textColor = when {
            !enabled -> Color(0xFF7D8C9E)
            type == IndustrialButtonType.ORANGE_PRIMARY -> Color(0xFF0C0F14)
            isSelected -> Color(0xFFFFE0A3)
            else -> Color(0xFFF0F4FA)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = foregroundTint,
                    strokeWidth = 2.dp
                )
                if (text.isNotBlank()) Spacer(modifier = Modifier.width(8.dp))
            } else if (iconWidget != null) {
                iconWidget()
                if (text.isNotBlank()) Spacer(modifier = Modifier.width(6.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = foregroundTint,
                    modifier = Modifier.size(18.dp)
                )
                if (text.isNotBlank()) Spacer(modifier = Modifier.width(6.dp))
            }

            if (text.isNotBlank()) {
                Text(
                    text = if (isLoading) "PROCESSANDO..." else text.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp,
                        color = textColor
                    )
                )
            }
        }
    }
}
