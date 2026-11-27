package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AutovexLiquidGlassTokens
import com.example.ui.theme.LiquidCrystalRim
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidCyanBright
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled

/**
 * Campo em BAIXO-RELEVO 3D REAL ESCULPIDO NO VIDRO CRISTALINO ("True 3D Recessed Crystal Cavity"):
 * - Cavidade translúcida afundada com sensação imediata de profundidade negativa.
 * - Paredes internas fresadas no topo/esquerda com sombras internas graduais e degrau de encaixe.
 * - Bordas internas inferior e direita intensamente iluminadas (luz refletida na parede oposta do cristal).
 * - Reflexo côncavo polido sobre o leito vítreo interno + foco luminoso animado.
 */
@Composable
fun AutovexInsetField(
    modifier: Modifier = Modifier,
    cutCornerSize: Dp = 6.dp,
    cornerRadius: Dp = 6.dp,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    hasAccentSeam: Boolean = false,
    showBorder: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    contentAlignment: Alignment = Alignment.TopStart,
    testTag: String? = null,
    focusGlowFraction: Float = if (hasAccentSeam) 0.55f else 0f,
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
                    focusGlowFraction = focusGlowFraction,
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

@Composable
fun AutovexInsetFormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    testTag: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    accentColor: Color = LocalFuelVisualTheme.current.primary
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val tapInteraction = remember { MutableInteractionSource() }
    val motionEnabled = LocalMotionEnabled.current

    val focusGlow by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = if (motionEnabled) tween(durationMillis = 200) else snap(),
        label = "inset_form_focus_glow"
    )

    val fieldModifier = if (!testTag.isNullOrBlank()) {
        Modifier.testTag(testTag)
    } else {
        Modifier
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (isFocused) Color.White else Color(0xDBFFFFFF),
                fontSize = 11.sp
            )
        )

        AutovexInsetField(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(
                    interactionSource = tapInteraction,
                    indication = null,
                    onClick = { focusRequester.requestFocus() }
                ),
            cutCornerSize = 6.dp,
            cornerRadius = 12.dp,
            accentColor = accentColor,
            hasAccentSeam = isFocused,
            showBorder = true,
            focusGlowFraction = focusGlow,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White,
                    fontSize = 13.5.sp
                ),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = keyboardOptions,
                modifier = fieldModifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { isFocused = it.isFocused },
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0x9EFFFFFF),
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
    }
}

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
    val motionEnabled = LocalMotionEnabled.current

    val focusGlow by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = if (motionEnabled) tween(durationMillis = 200) else snap(),
        label = "inset_search_focus_glow"
    )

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
        accentColor = LocalFuelVisualTheme.current.primary,
        hasAccentSeam = isFocused,
        showBorder = isFocused,
        focusGlowFraction = focusGlow,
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
                tint = if (isFocused) Color.White else Color(0xCCFFFFFF),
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
                        color = Color.White,
                        fontSize = 13.sp
                    ),
                    cursorBrush = SolidColor(Color.White),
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
                                        color = Color(0x9EFFFFFF),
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
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

internal data class RecessedCavityGeometry(
    val width: Float,
    val height: Float,
    val cornerRadius: Float,
    val topGrooveHeight: Float,
    val topShadowHeight: Float,
    val leftGrooveWidth: Float,
    val leftShadowWidth: Float,
    val focusGlowFraction: Float,
    val focusGlowRadius: Float,
    val insetX: Float,
    val insetY: Float,
    val drawBottomCatchlight: Boolean,
    val bottomCatchStartX: Float,
    val bottomCatchEndX: Float,
    val bottomCatchY: Float,
    val drawRightCatchlight: Boolean,
    val rightCatchX: Float,
    val rightCatchStartY: Float,
    val rightCatchEndY: Float,
    val drawBorder: Boolean,
    val borderInset: Float,
    val borderWidth: Float,
    val borderHeight: Float,
    val borderCornerRadius: Float
)

/**
 * Restringe [value] a um intervalo geometricamente seguro `[minBound, maxBound]`,
 * garantindo `0f <= safeMin <= safeMax` mesmo quando o espaço disponível é menor
 * que o mínimo ideal ou quando algum operando é NaN/infinito.
 */
internal fun safeCoerceIn(value: Float, minBound: Float, maxBound: Float): Float {
    val safeMax = if (maxBound.isFinite()) maxBound.coerceAtLeast(0f) else 0f
    val safeMin = if (minBound.isFinite()) minBound.coerceIn(0f, safeMax) else 0f
    val safeValue = when {
        value.isNaN() -> safeMin
        value == Float.POSITIVE_INFINITY -> safeMax
        value == Float.NEGATIVE_INFINITY -> safeMin
        else -> value
    }
    return safeValue.coerceIn(safeMin, safeMax)
}

/**
 * Calcula toda a geometria da cavidade rebaixada de forma determinística e
 * matematicamente segura para qualquer combinação de largura, altura e densidade.
 */
internal fun computeRecessedCavityGeometry(
    width: Float,
    height: Float,
    cornerPx: Float,
    insetTokenCornerPx: Float,
    density: Float,
    focusGlowFraction: Float
): RecessedCavityGeometry? {
    if (!width.isFinite() || !height.isFinite() || !density.isFinite() || density <= 0f) {
        return null
    }
    if (width <= 4f || height <= 4f) {
        return null
    }

    val safeCornerPx = if (cornerPx.isFinite()) cornerPx.coerceAtLeast(0f) else 0f
    val safeTokenCornerPx = if (insetTokenCornerPx.isFinite()) insetTokenCornerPx.coerceAtLeast(0f) else 0f
    val minDim = minOf(width, height)

    val maxCornerRadius = (minDim * 0.44f).coerceAtLeast(0f)
    val preferredCornerRadius = maxOf(safeCornerPx, safeTokenCornerPx)
    val cornerRadius = safeCoerceIn(
        value = preferredCornerRadius,
        minBound = 6f * density,
        maxBound = maxCornerRadius
    )

    val topGrooveHeight = minOf(3f * density, height * 0.16f).coerceAtLeast(0f)
    val topShadowHeight = minOf(12f * density, height * 0.44f).coerceAtLeast(0f)
    val leftGrooveWidth = minOf(2.5f * density, width * 0.10f).coerceAtLeast(0f)
    val leftShadowWidth = minOf(9.5f * density, width * 0.28f).coerceAtLeast(0f)

    val safeFocusGlow = if (focusGlowFraction.isFinite()) focusGlowFraction.coerceIn(0f, 1f) else 0f
    val focusGlowRadius = (maxOf(width, height) * 0.62f).coerceAtLeast(0f)

    val insetX = safeCoerceIn(
        value = cornerRadius,
        minBound = 5f * density,
        maxBound = width * 0.28f
    )
    val insetY = safeCoerceIn(
        value = cornerRadius,
        minBound = 5f * density,
        maxBound = height * 0.28f
    )

    val bottomCatchStartX = (insetX * 0.30f).coerceIn(0f, width)
    val bottomCatchEndX = (width - insetX * 0.30f).coerceIn(0f, width)
    val bottomCatchY = (height - 1.0f * density).coerceIn(0f, height)
    val drawBottomCatchlight = width > insetX * 2f + 4f &&
        bottomCatchEndX > bottomCatchStartX + 1f &&
        width >= 3f * density &&
        height >= 2f * density

    val rightCatchStartY = (insetY * 0.40f).coerceIn(0f, height)
    val rightCatchEndY = (height - insetY * 0.30f).coerceIn(0f, height)
    val rightCatchX = (width - 0.95f * density).coerceIn(0f, width)
    val drawRightCatchlight = height > insetY * 2f + 2f &&
        rightCatchEndY > rightCatchStartY + 1f &&
        width >= 2f * density &&
        height >= 3f * density

    val borderInset = 0.5f * density
    val borderWidth = width - (1.0f * density)
    val borderHeight = height - (1.0f * density)
    val drawBorder = borderWidth > 0.5f && borderHeight > 0.5f
    val borderCornerRadius = if (drawBorder) {
        minOf(cornerRadius, minOf(borderWidth, borderHeight) * 0.5f).coerceAtLeast(0f)
    } else {
        0f
    }

    return RecessedCavityGeometry(
        width = width,
        height = height,
        cornerRadius = cornerRadius,
        topGrooveHeight = topGrooveHeight,
        topShadowHeight = topShadowHeight,
        leftGrooveWidth = leftGrooveWidth,
        leftShadowWidth = leftShadowWidth,
        focusGlowFraction = safeFocusGlow,
        focusGlowRadius = focusGlowRadius,
        insetX = insetX,
        insetY = insetY,
        drawBottomCatchlight = drawBottomCatchlight,
        bottomCatchStartX = bottomCatchStartX,
        bottomCatchEndX = bottomCatchEndX,
        bottomCatchY = bottomCatchY,
        drawRightCatchlight = drawRightCatchlight,
        rightCatchX = rightCatchX,
        rightCatchStartY = rightCatchStartY,
        rightCatchEndY = rightCatchEndY,
        drawBorder = drawBorder,
        borderInset = borderInset,
        borderWidth = borderWidth.coerceAtLeast(0f),
        borderHeight = borderHeight.coerceAtLeast(0f),
        borderCornerRadius = borderCornerRadius
    )
}

/**
 * Motor de renderização em BAIXO-RELEVO 3D INDUSTRIAL REALISTA ("Machined Recessed Cavity"):
 * - Geometria octogonal chanfrada a 45° fresada diretamente na placa de aço escovado.
 * - Sem borda externa escura ao redor da cavidade.
 * - Leito escuro profundo (#080B10 -> #141B25), destacando claramente cavidade rebaixada vs placa elevada.
 * - Sombras internas fortes no topo e à esquerda (oclusão física de parede escavada no painel).
 * - Iluminação interna nítida nas bordas inferior e direita (luz batendo na parede oposta da cavidade).
 */
private fun DrawScope.drawRecessedCavity(
    cutPx: Float,
    cornerPx: Float,
    accentColor: Color,
    hasAccentSeam: Boolean,
    showBorder: Boolean,
    focusGlowFraction: Float,
    cavityPath: Path,
    catchlightPath: Path,
    topLeftBevelPath: Path
) {
    val geometry = computeRecessedCavityGeometry(
        width = size.width,
        height = size.height,
        cornerPx = cornerPx,
        insetTokenCornerPx = AutovexLiquidGlassTokens.InsetCornerRadius.toPx(),
        density = density,
        focusGlowFraction = focusGlowFraction
    ) ?: return

    val w = geometry.width
    val h = geometry.height
    val resolvedCut = when {
        cutPx > 0.5f -> cutPx
        cornerPx > 0.5f -> minOf(cornerPx, 7.dp.toPx())
        else -> 5.dp.toPx()
    }.coerceIn(3.dp.toPx(), minOf(w, h) * 0.28f)

    buildOctagonalChamferPath(
        left = 0f,
        top = 0f,
        width = w,
        height = h,
        cutPx = resolvedCut,
        outPath = cavityPath
    )

    // 1. Leito escuro escavado no metal (contraste real entre cavidade rebaixada e card elevado)
    drawPath(
        path = cavityPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF080B10),
                Color(0xFF0D121A),
                Color(0xFF141B25)
            ),
            startY = 0f,
            endY = h
        )
    )

    clipPath(cavityPath) {
        // 2. Sombreamento interno direcional profundo no topo e à esquerda (paredes da cavidade)
        if (geometry.topShadowHeight > 0.5f) {
            val shadowH = minOf(h, (geometry.topShadowHeight * 1.12f).coerceAtMost(13.5.dp.toPx()))
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xAD000000),
                        Color(0x4D000000),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = shadowH
                ),
                topLeft = Offset.Zero,
                size = Size(w, shadowH)
            )
        }

        if (geometry.leftShadowWidth > 0.5f) {
            val shadowW = minOf(w, (geometry.leftShadowWidth * 1.12f).coerceAtMost(10.5.dp.toPx()))
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0x8E000000),
                        Color(0x38000000),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = shadowW
                ),
                topLeft = Offset.Zero,
                size = Size(shadowW, h)
            )
        }

        // 3. Iluminação interna das bordas inferior e direita (reflexo na parede oposta escavada)
        val hasActiveAccent = hasAccentSeam || geometry.focusGlowFraction > 0.08f
        val accentAlpha = if (geometry.focusGlowFraction > 0.08f) {
            (0.68f + 0.28f * geometry.focusGlowFraction).coerceAtMost(0.96f)
        } else {
            0.78f
        }

        if (w > resolvedCut * 2f + 4f) {
            // Sutil rebatimento luminoso suave junto ao piso inferior da cavidade
            val bottomBounceH = minOf(h * 0.22f, 6.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        if (hasActiveAccent) accentColor.copy(alpha = 0.10f) else Color(0x14DCE8F4)
                    ),
                    startY = h - bottomBounceH,
                    endY = h
                ),
                topLeft = Offset(0f, h - bottomBounceH),
                size = Size(w, bottomBounceH)
            )

            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0x52B0C2D4),
                        if (hasActiveAccent) accentColor.copy(alpha = accentAlpha * 0.72f) else Color(0xB8D2E0EE),
                        if (hasActiveAccent) accentColor.copy(alpha = accentAlpha) else Color(0xE0E6F0FA),
                        if (hasActiveAccent) accentColor.copy(alpha = accentAlpha * 0.72f) else Color(0xB8D2E0EE),
                        Color(0x52B0C2D4)
                    ),
                    startX = resolvedCut,
                    endX = w - resolvedCut
                ),
                start = Offset(resolvedCut, h - 0.85.dp.toPx()),
                end = Offset(w - resolvedCut, h - 0.85.dp.toPx()),
                strokeWidth = 1.45.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (h > resolvedCut * 2f + 4f) {
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0x389CB0C4),
                        if (hasActiveAccent) accentColor.copy(alpha = accentAlpha * 0.55f) else Color(0x9EC0D0E0),
                        if (hasActiveAccent) accentColor.copy(alpha = accentAlpha * 0.90f) else Color(0xD2DCE8F4)
                    ),
                    startY = resolvedCut,
                    endY = h - resolvedCut
                ),
                start = Offset(w - 0.85.dp.toPx(), resolvedCut),
                end = Offset(w - 0.85.dp.toPx(), h - resolvedCut),
                strokeWidth = 1.25.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        // Chanfro interno inferior direito iluminado ligando parede direita à base
        if (resolvedCut >= 3f) {
            drawLine(
                color = if (hasActiveAccent) accentColor.copy(alpha = accentAlpha * 0.85f) else Color(0xC8DCE8F4),
                start = Offset(w - resolvedCut, h - 0.85.dp.toPx()),
                end = Offset(w - 0.85.dp.toPx(), h - resolvedCut),
                strokeWidth = 1.25.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
