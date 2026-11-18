package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Campo informativo em baixo relevo ("machined recessed pocket") para sub-áreas informativas
 * dentro dos cards elevados do AUTOVEX 2.0.
 *
 * Características físicas:
 * - Zero extrusão externa ou sombra projetada: a superfície afunda para dentro da chapa metálica.
 * - Sombra interna densa no topo e esquerda (oclusão da borda superior-esquerda).
 * - Brilho chanfrado metálico na parede interna inferior e direita (incidência de luz direcional).
 * - Fundo em grafite/aço escuro escovado com alto contraste para textos e valores monetários.
 *
 * IMPORTANTE: Nunca aplicar este componente em áreas de gráficos, eixos, legendas ou canvases analíticos.
 */
@Composable
fun AutovexInsetField(
    modifier: Modifier = Modifier,
    cutCornerSize: Dp = 6.dp,
    cornerRadius: Dp = 6.dp,
    accentColor: Color = Color(0xFF00E5FF),
    hasAccentSeam: Boolean = false,
    showBorder: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cavityPath = remember { Path() }
    val catchlightPath = remember { Path() }
    val topLeftBevelPath = remember { Path() }

    val baseModifier = if (!testTag.isNullOrBlank()) {
        modifier.testTag(testTag)
    } else {
        modifier
    }

    Box(
        modifier = baseModifier
            .drawBehind {
                drawRecessedCavity(
                    cutPx = cutCornerSize.toPx(),
                    cornerPx = cornerRadius.toPx(),
                    accentColor = accentColor,
                    hasAccentSeam = hasAccentSeam,
                    showBorder = showBorder,
                    cavityPath = cavityPath,
                    catchlightPath = catchlightPath,
                    topLeftBevelPath = topLeftBevelPath
                )
            }
            .padding(contentPadding),
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Campo de pesquisa unificado em baixo relevo para todas as abas do AUTOVEX 2.0.
 *
 * Mantém a cavidade rebaixada com sombra interna e textura de aço escovado,
 * sem aplicar nenhuma cor ou filete colorido na borda (independente de foco).
 */
@Composable
fun AutovexInsetSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    clearButtonTestTag: String? = null,
    cutCornerSize: Dp = 6.dp,
    cornerRadius: Dp = 6.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val tapInteraction = remember { MutableInteractionSource() }

    val fieldModifier = if (!testTag.isNullOrBlank()) {
        Modifier.testTag(testTag)
    } else {
        Modifier
    }

    AutovexInsetField(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                interactionSource = tapInteraction,
                indication = null,
                onClick = { focusRequester.requestFocus() }
            ),
        cutCornerSize = cutCornerSize,
        cornerRadius = cornerRadius,
        hasAccentSeam = false,
        showBorder = false,
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 0.dp, bottom = 0.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = if (isFocused) Color(0xFFDCE7F3) else Color(0xFF7D90A6),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = Color(0xFFF2F6FA),
                        fontSize = 13.sp
                    ),
                    cursorBrush = SolidColor(Color(0xFFE6EEF8)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = fieldModifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused },
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFF7B8DA3),
                                        fontSize = 12.5.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
            if (value.isNotEmpty()) {
                val clearModifier = if (!clearButtonTestTag.isNullOrBlank()) {
                    Modifier.testTag(clearButtonTestTag)
                } else {
                    Modifier
                }
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = clearModifier
                ) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = "Limpar busca",
                        tint = Color(0xFF9FB0C4),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawRecessedCavity(
    cutPx: Float,
    cornerPx: Float,
    accentColor: Color,
    hasAccentSeam: Boolean,
    showBorder: Boolean,
    cavityPath: Path,
    catchlightPath: Path,
    topLeftBevelPath: Path
) {
    val w = size.width
    val h = size.height
    if (w <= 4f || h <= 4f) return

    val useCutCorners = cutPx > 0.5f
    val c = cutPx.coerceIn(0f, minOf(w, h) * 0.35f)
    val r = cornerPx.coerceIn(0f, minOf(w, h) * 0.4f)

    cavityPath.reset()
    if (useCutCorners) {
        cavityPath.moveTo(c, 0f)
        cavityPath.lineTo(w, 0f)
        cavityPath.lineTo(w, h - c)
        cavityPath.lineTo(w - c, h)
        cavityPath.lineTo(0f, h)
        cavityPath.lineTo(0f, c)
        cavityPath.close()
    } else {
        cavityPath.addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                left = 0f,
                top = 0f,
                right = w,
                bottom = h,
                cornerRadius = CornerRadius(r, r)
            )
        )
    }

    // 1. Leito interno rebaixado em aço/grafite escuro (mais profundo que a chapa elevada externa)
    drawPath(
        path = cavityPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF06090D),
                Color(0xFF0B0F16),
                Color(0xFF0E131B),
                Color(0xFF0A0E14)
            ),
            start = Offset.Zero,
            end = Offset(w, h)
        )
    )

    clipPath(cavityPath) {
        // 2. Micro-textura discreta de aço escovado dentro da cavidade
        var yLine = 3f
        var alt = false
        while (yLine < h - 2f) {
            drawLine(
                color = Color(0xFFDCE7F5).copy(alpha = if (alt) 0.026f else 0.012f),
                start = Offset(0f, yLine),
                end = Offset(w, yLine),
                strokeWidth = 0.7f
            )
            drawLine(
                color = Color.Black.copy(alpha = if (alt) 0.11f else 0.05f),
                start = Offset(0f, yLine + 1f),
                end = Offset(w, yLine + 1f),
                strokeWidth = 0.8f
            )
            yLine += 3.6f
            alt = !alt
        }

        // 3. Oclusão profunda da borda superior e esquerda (sombra lançada para dentro pelo rebordo da placa)
        val topShadowDepth = minOf(8.dp.toPx(), h * 0.36f)
        val leftShadowDepth = minOf(6.5.dp.toPx(), w * 0.25f)

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.84f),
                    Color.Black.copy(alpha = 0.42f),
                    Color.Black.copy(alpha = 0.10f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = topShadowDepth
            ),
            topLeft = Offset.Zero,
            size = Size(w, topShadowDepth)
        )

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.74f),
                    Color.Black.copy(alpha = 0.34f),
                    Color.Black.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                startX = 0f,
                endX = leftShadowDepth
            ),
            topLeft = Offset.Zero,
            size = Size(leftShadowDepth, h)
        )

        // Sombreamento diagonal no canto chanfrado superior esquerdo
        if (useCutCorners) {
            drawLine(
                color = Color.Black.copy(alpha = 0.85f),
                start = Offset(0f, c),
                end = Offset(c, 0f),
                strokeWidth = 4.dp.toPx()
            )
        }

        // 4. Reflexo metálico na parede interna inferior/direita onde a luz de cima-esquerda atinge o degrau oposto
        val catchBottomDepth = minOf(4.dp.toPx(), h * 0.22f)
        val catchRightDepth = minOf(3.5.dp.toPx(), w * 0.16f)
        val catchColorBase = if (hasAccentSeam) {
            Autovex3DMath.lighten(accentColor, 0.22f)
        } else {
            Color(0xFF7D91AA)
        }

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    catchColorBase.copy(alpha = if (hasAccentSeam) 0.10f else 0.06f),
                    catchColorBase.copy(alpha = if (hasAccentSeam) 0.24f else 0.16f)
                ),
                startY = h - catchBottomDepth,
                endY = h
            ),
            topLeft = Offset(0f, h - catchBottomDepth),
            size = Size(w, catchBottomDepth)
        )

        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    catchColorBase.copy(alpha = if (hasAccentSeam) 0.09f else 0.05f),
                    catchColorBase.copy(alpha = if (hasAccentSeam) 0.22f else 0.14f)
                ),
                startX = w - catchRightDepth,
                endX = w
            ),
            topLeft = Offset(w - catchRightDepth, 0f),
            size = Size(catchRightDepth, h)
        )

        // Filete luminoso interno inferior/direito (catchlight do degrau usinado)
        if (showBorder) {
            if (useCutCorners) {
                catchlightPath.reset()
                catchlightPath.moveTo(2.dp.toPx(), h - 1.dp.toPx())
                catchlightPath.lineTo(w - c, h - 1.dp.toPx())
                catchlightPath.lineTo(w - 1.dp.toPx(), h - c)
                catchlightPath.lineTo(w - 1.dp.toPx(), 2.dp.toPx())
                drawPath(
                    path = catchlightPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x408CA0B8),
                            if (hasAccentSeam) accentColor.copy(alpha = 0.50f) else Color(0x6BA9BCD2),
                            Color(0x388CA0B8)
                        ),
                        start = Offset(0f, h),
                        end = Offset(w, 0f)
                    ),
                    style = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                clipRect(left = w * 0.06f, top = h * 0.15f, right = w, bottom = h) {
                    drawRoundRect(
                        color = if (hasAccentSeam) accentColor.copy(alpha = 0.42f) else Color(0x5CA9BCD2),
                        topLeft = Offset(0.5f, 0.5f),
                        size = Size(w - 1f, h - 1f),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = 1.25.dp.toPx())
                    )
                }
            }
        }
    }

    // 5. Vinco escuro de fresagem no topo/esquerda e junção chanfrada externa
    if (useCutCorners) {
        topLeftBevelPath.reset()
        topLeftBevelPath.moveTo(0.8f, h - 1.5f)
        topLeftBevelPath.lineTo(0.8f, c)
        topLeftBevelPath.lineTo(c, 0.8f)
        topLeftBevelPath.lineTo(w - 1.5f, 0.8f)
        drawPath(
            path = topLeftBevelPath,
            color = Color(0xE8020305),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    if (showBorder) {
        // Contorno usinado contínuo de acabamento entre a chapa elevada e a cavidade
        val outerStrokeBrush = if (hasAccentSeam) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF040608),
                    Color(0xFF1A232E),
                    accentColor.copy(alpha = 0.48f),
                    Color(0xFF56677B)
                ),
                start = Offset.Zero,
                end = Offset(w, h)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF040608),
                    Color(0xFF141B24),
                    Color(0xFF394656),
                    Color(0xFF5D6F84)
                ),
                start = Offset.Zero,
                end = Offset(w, h)
            )
        }

        drawPath(
            path = cavityPath,
            brush = outerStrokeBrush,
            style = Stroke(width = 1.15.dp.toPx())
        )
    }
}
