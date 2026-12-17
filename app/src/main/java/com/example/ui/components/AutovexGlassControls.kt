package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TextRange
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled

private val DisabledActionMetalInk = Color(0xFF9BA8B8)

/**
 * Botão compacto em METAL USINADO 3D CNC DE PRECISÃO ("Machined Action Button").
 */
@Composable
fun AutovexGlassActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    isPrimary: Boolean = false,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    minHeight: Dp = 44.dp,
    cornerRadius: Dp = 8.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    testTag: String? = null
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) spring(stiffness = 780f, dampingRatio = 0.68f) else snap(),
        label = "glass_action_btn_press"
    )

    val cornerDp = autovexPremiumButtonCornerDp(cornerRadius, isCompact = false)
    val shape = CutCornerShape(cornerDp)
    val baseMod = if (!testTag.isNullOrBlank()) modifier.testTag(testTag) else modifier

    val isLightNeutral = accentColor.luminance() > 0.44f
    val useDarkInk = enabled && isPrimary && !isLightNeutral && accentColor.luminance() >= 0.24f
    val resolvedTextColor = when {
        !enabled -> DisabledActionMetalInk
        useDarkInk -> Color(0xFF140A02)
        else -> Color.White
    }

    val effectiveMinHeight = (minHeight + 4.dp).coerceAtLeast(48.dp)
    val scratchPaths = remember { AutovexButtonScratchPaths() }

    Box(
        modifier = baseMod
            .defaultMinSize(minWidth = 48.dp, minHeight = effectiveMinHeight)
            .drawBehind {
                drawPremiumIndustrialButton3D(
                    topLeft = Offset.Zero,
                    buttonSize = size,
                    cornerRadiusDp = cornerDp,
                    accentColor = accentColor,
                    isPrimary = isPrimary,
                    isSelected = isSelected && !isPrimary,
                    enabled = enabled,
                    pressProgress = pressProgress,
                    scratchPaths = scratchPaths
                )
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = if (enabled) ripple(color = Color.White) else null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.graphicsLayer {
                translationX = autovexPremiumCapTranslationXPx(pressProgress, this)
                translationY = autovexPremiumCapTranslationYPx(pressProgress, this)
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = resolvedTextColor,
                    modifier = Modifier.size(16.dp)
                )
                if (text.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        letterSpacing = 0.55.sp,
                        color = resolvedTextColor,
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

/**
 * Botão de Ícone em METAL USINADO 3D CNC DE PRECISÃO para ações compactas.
 */
@Composable
fun AutovexGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    enabled: Boolean = true,
    size: Dp = 44.dp,
    cornerRadius: Dp = 6.dp,
    testTag: String? = null
) {
    val motionEnabled = LocalMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = if (motionEnabled) spring(stiffness = 780f, dampingRatio = 0.68f) else snap(),
        label = "glass_icon_btn_press"
    )

    val cornerDp = autovexPremiumButtonCornerDp(cornerRadius, isCompact = true)
    val shape = CutCornerShape(cornerDp)
    val baseMod = if (!testTag.isNullOrBlank()) modifier.testTag(testTag) else modifier
    val effectiveSize = size.coerceAtLeast(48.dp)
    val visualSize = size.coerceIn(36.dp, effectiveSize)
    val scratchPaths = remember { AutovexButtonScratchPaths() }

    Box(
        modifier = baseMod
            .size(effectiveSize)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = if (enabled) ripple(bounded = false, radius = effectiveSize / 2, color = Color.White) else null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .drawBehind {
                    drawPremiumIndustrialButton3D(
                        topLeft = Offset.Zero,
                        buttonSize = this.size,
                        cornerRadiusDp = cornerDp,
                        accentColor = accentColor,
                        isPrimary = false,
                        isSelected = false,
                        enabled = enabled,
                        pressProgress = pressProgress,
                        scratchPaths = scratchPaths
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else DisabledActionMetalInk,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        translationX = autovexPremiumCapTranslationXPx(pressProgress, this)
                        translationY = autovexPremiumCapTranslationYPx(pressProgress, this)
                    }
            )
        }
    }
}

@Composable
fun autovexGlassTextFieldColors(
    accentColor: Color = LocalFuelVisualTheme.current.primary
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = Color.Transparent,
    errorBorderColor = Color(0xFFFF5252).copy(alpha = 0.85f),
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    errorContainerColor = Color.Transparent,
    focusedLabelColor = Color.White,
    unfocusedLabelColor = Color(0xD6FFFFFF),
    disabledLabelColor = Color(0x8AFFFFFF),
    cursorColor = Color.White,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    disabledTextColor = Color(0xADFFFFFF),
    focusedPlaceholderColor = Color(0xB8FFFFFF),
    unfocusedPlaceholderColor = Color(0xB8FFFFFF)
)

/**
 * Campo de Entrada em BAIXO-RELEVO 3D REALISTA ("Machined Recessed Input Field").
 */
@Composable
fun AutovexGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current.merge(
        TextStyle(
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.1.sp
        )
    ),
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    cornerRadius: Dp = 7.dp,
    colors: TextFieldColors? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    // Preserve selection/cursor locally while the ViewModel publishes the String value.
    var fieldValue by remember { mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length))) }
    LaunchedEffect(value) {
        if (fieldValue.text != value) {
            fieldValue = TextFieldValue(text = value, selection = TextRange(value.length))
        }
    }
    val resolvedAccent = if (isError) Color(0xFFFF5252) else accentColor
    val effectiveColors = colors ?: autovexGlassTextFieldColors(accentColor = resolvedAccent)
    val cutDp = cornerRadius.coerceIn(5.dp, 8.dp)

    Box(
        modifier = modifier
            .opticalLiquidGlassInset(
                cornerRadius = cutDp,
                accentColor = resolvedAccent,
                isFocused = isFocused || isError
            )
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium
            )
        ) {
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { updated ->
                    fieldValue = updated
                    onValueChange(updated.text)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused },
                enabled = enabled,
                readOnly = readOnly,
                textStyle = textStyle,
                label = label,
                placeholder = placeholder,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
                prefix = prefix,
                suffix = suffix,
                supportingText = supportingText,
                isError = isError,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                singleLine = singleLine,
                maxLines = maxLines,
                minLines = minLines,
                shape = CutCornerShape(cutDp),
                colors = effectiveColors
            )
        }
    }
}
