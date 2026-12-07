package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.AutovexDecelEasing
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.AutovexLiquidGlassTokens
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.BrushedMetalLight
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LiquidCrystalRim
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidCyanBright
import com.example.ui.theme.LiquidDeepBlue
import com.example.ui.theme.LiquidDeepBlueDark
import com.example.ui.theme.LiquidDeepBlueLight
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.LocalCardBorderAnimationEnabled
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanDim
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Card Ultimate Liquid Glass 3D (Alto-Relevo):
 * - Placa física tridimensional em vidro líquido translúcido com extrusão vítrea,
 *   iluminação direcional cristalina e sombras ambientais suaves (sem animação de borda).
 */
@Composable
fun AutovexMetallicCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BrushedMetalBorder,
    glowAccent: Color? = null,
    testTag: String = "metallic_card",
    content: @Composable () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val resolvedAccent = glowAccent ?: fuelTheme.primary
    val scratchPaths = remember { AutovexPanelScratchPaths() }
    val currentAccent by rememberUpdatedState(resolvedAccent)

    Box(
        modifier = modifier
            .testTag(testTag)
            .drawWithCache {
                val faceW = size.width.coerceAtLeast(8f)
                val faceH = size.height.coerceAtLeast(8f)
                val cutPx = 12.dp.toPx().coerceAtMost(minOf(faceW, faceH) * 0.30f)
                val accent = currentAccent
                onDrawBehind {
                    drawOpticalLiquidGlassPanel(
                        topLeft = Offset.Zero,
                        glassSize = Size(faceW, faceH),
                        cornerRadius = CornerRadius(cutPx, cutPx),
                        accentColor = accent,
                        drawDropShadow = true,
                        bottomCyanGlowAlpha = 0.24f,
                        cutCornerPx = cutPx,
                        hasRivets = true,
                        scratchPaths = scratchPaths
                    )
                }
            }
            .padding(16.dp)
    ) {
        content()
    }
}

/**
 * Mostrador / indicador de telemetria 3D em Vidro Líquido Cristalino:
 * - Aro cristalino prismático, cavidade safira esculpida, arco volumétrico luminoso
 *   e lente curva de vidro sobre a metade superior.
 */
@Composable
fun AutovexGauge(
    value: Float, // 0.0f a 1.0f
    label: String,
    unit: String,
    displayValue: String,
    modifier: Modifier = Modifier,
    activeColor: Color = LocalFuelVisualTheme.current.primary,
    trackColor: Color = BrushedMetalLight
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val animatedDisplayValue = rememberAutovexAnimatedNumericText(displayValue)
    val animatedProgress by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1450, easing = AutovexDecelEasing),
        label = "gauge_animation"
    )

    Box(
        modifier = modifier.size(114.dp),
        contentAlignment = Alignment.Center
    ) {
        val dialClipPath = remember { Path() }
        Canvas(modifier = Modifier.size(102.dp)) {
            val strokeWidth = 9.2.dp.toPx()
            val pad = strokeWidth / 2f + 3.dp.toPx()
            val diameter = (minOf(size.width, size.height) - pad * 2f).coerceAtLeast(12f)
            val arcTopLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = diameter / 2f + strokeWidth * 0.58f

            // Sombra 3D firme sob o aro metálico do mostrador
            drawCircle(
                color = Color(0xA6000000),
                radius = diameter / 2f + strokeWidth * 0.68f,
                center = Offset(center.x + 2.2.dp.toPx(), center.y + 3.8.dp.toPx())
            )
            // Corpo opaco usinado do mostrador em grafite escuro de instrumento
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF161C24),
                        Color(0xFF0D1117),
                        Color(0xFF06080B)
                    ),
                    center = Offset(center.x - diameter * 0.14f, center.y - diameter * 0.14f),
                    radius = diameter * 0.78f
                ),
                radius = outerRadius,
                center = center
            )

            dialClipPath.reset()
            dialClipPath.addOval(
                androidx.compose.ui.geometry.Rect(
                    left = center.x - outerRadius + 2.dp.toPx(),
                    top = center.y - outerRadius + 2.dp.toPx(),
                    right = center.x + outerRadius - 2.dp.toPx(),
                    bottom = center.y + outerRadius - 2.dp.toPx()
                )
            )

            // Aro externo metálico chanfrado em aço escovado escuro (alto-relevo)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFC8D5E4),
                        Color(0xFF566374),
                        Color(0xFF1F2630),
                        Color(0xFF0A0D12)
                    ),
                    start = Offset(center.x - outerRadius, center.y - outerRadius),
                    end = Offset(center.x + outerRadius, center.y + outerRadius)
                ),
                radius = outerRadius - 0.6.dp.toPx(),
                center = center,
                style = Stroke(width = 2.0.dp.toPx())
            )

            // Marcações radiais de precisão automotiva ao longo dos 240 graus
            val tickOuterR = diameter / 2f - strokeWidth * 0.68f
            val tickCount = 16
            for (i in 0..tickCount) {
                val angleDeg = 150f + (240f * i / tickCount)
                val rad = angleDeg * PI / 180.0
                val isMajor = i % 4 == 0
                val tickLen = if (isMajor) 4.2.dp.toPx() else 2.2.dp.toPx()
                val sx = center.x + (tickOuterR * cos(rad)).toFloat()
                val sy = center.y + (tickOuterR * sin(rad)).toFloat()
                val ex = center.x + ((tickOuterR - tickLen) * cos(rad)).toFloat()
                val ey = center.y + ((tickOuterR - tickLen) * sin(rad)).toFloat()
                drawLine(
                    color = if (isMajor) Color(0xFFDCE7F2).copy(alpha = 0.68f) else Color(0xFF7B8898).copy(alpha = 0.44f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (isMajor) 1.15.dp.toPx() else 0.75.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Sulco esculpido em baixo-relevo no mostrador (240 graus)
            drawArc(
                color = Color(0xE0020305),
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(arcTopLeft.x, arcTopLeft.y + 1.5f),
                size = arcSize,
                style = Stroke(width = strokeWidth + 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF1A212B),
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = 240f * animatedProgress
            if (sweep > 0.5f) {
                // Camada 1: Profundidade inferior extrudada do arco ativo
                drawArc(
                    color = Autovex3DMath.darken(activeColor, 0.62f),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcTopLeft.x + 1f, arcTopLeft.y + 2.0.dp.toPx()),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                // Halo luminoso direcionado sob o traço de telemetria
                drawArc(
                    color = activeColor.copy(alpha = 0.24f),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth + 4.dp.toPx(), cap = StrokeCap.Round)
                )
                // Camada 2: Corpo metálico anodizado iluminado do arco ativo
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Autovex3DMath.darken(activeColor, 0.16f),
                            activeColor,
                            Autovex3DMath.lighten(activeColor, 0.34f),
                            activeColor
                        ),
                        center = center
                    ),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.84f, cap = StrokeCap.Round)
                )
                // Camada 3: Filete especular metálico preciso no centro do arco
                drawArc(
                    color = Color(0xFFEAF2FA).copy(alpha = 0.58f),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcTopLeft.x, arcTopLeft.y - 0.8.dp.toPx()),
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.22f, cap = StrokeCap.Round)
                )

                // Marcador usinado metálico com núcleo luminoso na ponta ativa
                val tipRad = ((150f + sweep) * PI / 180.0)
                val radius = diameter / 2f
                val tipPos = Offset(
                    x = center.x + (radius * cos(tipRad)).toFloat(),
                    y = center.y + (radius * sin(tipRad)).toFloat()
                )
                drawCircle(
                    color = activeColor.copy(alpha = 0.38f),
                    radius = strokeWidth * 0.72f,
                    center = tipPos
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFD8E4F0), Color(0xFF424E5E)),
                        start = Offset(tipPos.x - 4f, tipPos.y - 4f),
                        end = Offset(tipPos.x + 4f, tipPos.y + 4f)
                    ),
                    radius = strokeWidth * 0.48f,
                    center = tipPos
                )
                drawCircle(
                    color = Autovex3DMath.lighten(activeColor, 0.55f),
                    radius = strokeWidth * 0.26f,
                    center = tipPos
                )
            }

            // Reflexo metálico sutil no aro interno
            clipPath(dialClipPath) {
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x4AD4E0EE), Color.Transparent, Color(0x88000000)),
                        start = Offset(center.x - outerRadius, center.y - outerRadius),
                        end = Offset(center.x + outerRadius, center.y + outerRadius)
                    ),
                    radius = outerRadius - 2.6.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = animatedDisplayValue,
                style = AutovexNumericTypography.kpiValue.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    shadow = null
                )
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = TextSecondary
                )
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = TextMuted,
                    letterSpacing = 0.45.sp
                )
            )
        }
    }
}

/**
 * Caixa de estatística Liquid Glass 3D compacta (para grid de métricas).
 */
@Composable
fun AutovexStatBox(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    onClick: (() -> Unit)? = null
) {
    val animatedValue = rememberAutovexAnimatedNumericText(value)
    val innerRow: @Composable () -> Unit = {
        val iconCavityPath = remember { Path() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .drawBehind {
                        drawMachinedRecessedCavity(
                            topLeft = Offset.Zero,
                            cavitySize = size,
                            cutPx = 6.dp.toPx(),
                            accentColor = accentColor,
                            isFocused = true,
                            accentIntensity = 0.68f,
                            cavityPathOut = iconCavityPath
                        )
                    }
                    .clip(CutCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            val valueFontSize = when {
                value.length >= 14 -> 12.sp
                value.length >= 10 -> 13.5.sp
                else -> 15.5.sp
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = TextMuted,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = animatedValue,
                    style = AutovexNumericTypography.kpiValue.copy(
                        fontSize = valueFontSize,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        shadow = null
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (onClick != null) {
        AutovexRaisedButton(
            onClick = onClick,
            modifier = modifier,
            accentColor = accentColor,
            cutCornerSize = 9.dp,
            extrudeX = 4.dp,
            extrudeY = 5.dp,
            contentPadding = PaddingValues(12.dp)
        ) {
            innerRow()
        }
    } else {
        AutovexInsetField(
            modifier = modifier,
            cutCornerSize = 7.dp,
            accentColor = accentColor,
            hasAccentSeam = true,
            contentPadding = PaddingValues(11.dp)
        ) {
            innerRow()
        }
    }
}

/**
 * Botão 3D Ultimate Liquid Glass com alto-relevo tátil, brilho especular e depressão física.
 */
@Composable
fun AutovexButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isSelected: Boolean = false,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    testTag: String = "autovex_button"
) {
    val canInteract = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val motionEnabled = LocalMotionEnabled.current
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && canInteract) 1f else 0f,
        animationSpec = if (motionEnabled) spring(stiffness = 720f, dampingRatio = 0.68f) else snap(),
        label = "autovex_btn_press_depth"
    )

    val isLightNeutral = accentColor.luminance() > 0.44f
    val useDarkInk = enabled && isPrimary && !isLightNeutral && accentColor.luminance() >= 0.24f
    val contentColor = when {
        !enabled -> Color(0xFF9BA8B8)
        useDarkInk -> Color(0xFF140A02)
        isPrimary -> Color.White
        isSelected -> Color.White
        else -> TextPrimary
    }

    val cornerDp = autovexPremiumButtonCornerDp(8.dp, isCompact = false)
    val scratchPaths = remember { AutovexButtonScratchPaths() }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .testTag(testTag)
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
            .clip(CutCornerShape(cornerDp))
            .clickable(
                enabled = canInteract,
                interactionSource = interactionSource,
                indication = if (canInteract) ripple(color = Color.White) else null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = autovexPremiumCapTranslationXPx(pressProgress, this)
                    translationY = autovexPremiumCapTranslationYPx(pressProgress, this)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = contentColor,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = if (isLoading) "PROCESSANDO..." else text.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    letterSpacing = 0.8.sp
                )
            )
        }
    }
}

/**
 * Cabeçalho do App em painel Liquid Glass 3D com cápsulas translúcidas.
 */
@Composable
fun AutovexTopBar(
    title: String,
    subtitle: String? = null,
    vehiclePlate: String? = null
) {
    val versionCavityPath = remember { Path() }
    val statusCavityPath = remember { Path() }
    val plateCavityPath = remember { Path() }
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 0.dp,
        hasRivets = false,
        hasOrangeBottomGlow = false,
        testTag = "autovex_top_bar"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    topLeft = Offset.Zero,
                                    cavitySize = size,
                                    cutPx = 4.dp.toPx(),
                                    accentColor = Color(0xFFD0DCE8),
                                    isFocused = false,
                                    accentIntensity = 0.35f,
                                    cavityPathOut = versionCavityPath
                                )
                            }
                            .clip(CutCornerShape(4.dp))
                    ) {
                        Text(
                            text = "2.0",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OxaniumFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val fuelTheme = LocalFuelVisualTheme.current
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                topLeft = Offset.Zero,
                                cavitySize = size,
                                cutPx = 5.dp.toPx(),
                                accentColor = StatusGreen,
                                isFocused = true,
                                accentIntensity = 0.55f,
                                cavityPathOut = statusCavityPath
                            )
                        }
                        .clip(CutCornerShape(5.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(StatusGreen)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "OFFLINE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (!vehiclePlate.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    topLeft = Offset.Zero,
                                    cavitySize = size,
                                    cutPx = 5.dp.toPx(),
                                    accentColor = fuelTheme.primary,
                                    isFocused = true,
                                    accentIntensity = 0.68f,
                                    cavityPathOut = plateCavityPath
                                )
                            }
                            .clip(CutCornerShape(5.dp))
                    ) {
                        Text(
                            text = vehiclePlate,
                            style = AutovexNumericTypography.plateCode.copy(
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
