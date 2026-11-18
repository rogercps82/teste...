package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.AutovexDecelEasing
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.BrushedMetalLight
import com.example.ui.theme.GraphiteDark
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LocalCardBorderAnimationEnabled
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LocalVehicleThemeColor
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanDim
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TitaniumCard
import com.example.ui.theme.TitaniumCardElevated
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Card metálico 3D Extreme Depth:
 * - Bloco físico tridimensional com extrusão lateral/inferior em 5 camadas, sulco escuro de separação,
 *   placa frontal elevada em metal escovado, biséis multi-nível e sombras projetadas profundas.
 */
@Composable
fun AutovexMetallicCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BrushedMetalBorder,
    glowAccent: Color? = null,
    testTag: String = "metallic_card",
    content: @Composable () -> Unit
) {
    val currentThemeColor = LocalVehicleThemeColor.current
    val motionEnabled = LocalMotionEnabled.current
    val borderAnimationEnabled = LocalCardBorderAnimationEnabled.current
    val lifecycleActive = rememberLifecycleActive()
    val pulseActive = motionEnabled && lifecycleActive && borderAnimationEnabled

    val resolvedAccent = glowAccent ?: currentThemeColor.glowColor

    val pulseProgress = if (pulseActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "card_traveling_pulse")
        val progress by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "card_pulse_progress"
        )
        progress
    } else {
        0f
    }

    val pulseTrajectory = remember { Path() }
    val segmentPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    val extrudeX = 6.dp
    val extrudeY = 7.dp
    val reserveRight = extrudeX + 2.dp
    val reserveBottom = extrudeY + 2.5.dp

    Box(
        modifier = modifier
            .testTag(testTag)
            .drawBehind {
                val dx = extrudeX.toPx()
                val dy = extrudeY.toPx()
                val faceW = (size.width - reserveRight.toPx()).coerceAtLeast(8f)
                val faceH = (size.height - reserveBottom.toPx()).coerceAtLeast(8f)
                val cornerPx = 14.dp.toPx()

                val metalBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF2B323C),
                        Color(0xFF1F252E),
                        Color(0xFF171C23),
                        Color(0xFF242B35),
                        Color(0xFF14181E)
                    ),
                    start = Offset.Zero,
                    end = Offset(faceW, faceH)
                )

                draw3DRoundedBlock(
                    faceW = faceW,
                    faceH = faceH,
                    cornerPx = cornerPx,
                    depthX = dx,
                    depthY = dy,
                    faceBrush = metalBrush,
                    accentGlow = resolvedAccent,
                    coolGlow = Color(0xFF98A6B8)
                )

                if (pulseActive) {
                    val r = cornerPx.coerceIn(4f, minOf(faceW, faceH) * 0.4f)
                    pulseTrajectory.reset()
                    pulseTrajectory.moveTo(r, faceH)
                    pulseTrajectory.lineTo(faceW - r, faceH)
                    pulseTrajectory.quadraticTo(faceW, faceH, faceW, faceH - r)
                    pulseTrajectory.lineTo(faceW, r)

                    pathMeasure.setPath(pulseTrajectory, false)
                    val totalLength = pathMeasure.length
                    if (totalLength > 0f) {
                        val waveLength = totalLength * 0.38f
                        val leadDist = pulseProgress * (totalLength + waveLength)
                        val tailDist = leadDist - waveLength

                        val startDist = tailDist.coerceAtLeast(0f)
                        val stopDist = leadDist.coerceAtMost(totalLength)

                        if (stopDist > startDist) {
                            segmentPath.reset()
                            pathMeasure.getSegment(startDist, stopDist, segmentPath, true)

                            val currentFraction = (stopDist / totalLength).coerceIn(0f, 1f)
                            val brightnessFactor = 0.35f + 0.65f * currentFraction
                            val haloAlpha = (0.28f + 0.55f * currentFraction).coerceIn(0.25f, 0.90f)

                            val haloColor = if (currentFraction > 0.65f) {
                                currentThemeColor.glowColor.copy(alpha = haloAlpha)
                            } else {
                                currentThemeColor.primaryColor.copy(alpha = haloAlpha)
                            }
                            drawPath(
                                path = segmentPath,
                                color = haloColor,
                                style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round)
                            )

                            val coreColor = if (currentFraction > 0.70f) {
                                currentThemeColor.lightGlow.copy(alpha = brightnessFactor.coerceIn(0.5f, 1.0f))
                            } else if (currentFraction > 0.35f) {
                                currentThemeColor.glowColor.copy(alpha = brightnessFactor.coerceIn(0.4f, 0.9f))
                            } else {
                                currentThemeColor.primaryColor.copy(alpha = brightnessFactor.coerceIn(0.3f, 0.7f))
                            }
                            drawPath(
                                path = segmentPath,
                                color = coreColor,
                                style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }
            .padding(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp + reserveRight,
                bottom = 16.dp + reserveBottom
            )
    ) {
        content()
    }
}

/**
 * Mostrador / indicador de telemetria 3D físico:
 * - Aro metálico usinado, cavidade profunda rebaixada, arco ativo em 3 camadas extrudadas
 *   com bisel especular no topo e esfera luminosa 3D na ponta ativa.
 */
@Composable
fun AutovexGauge(
    value: Float, // 0.0f a 1.0f
    label: String,
    unit: String,
    displayValue: String,
    modifier: Modifier = Modifier,
    activeColor: Color = IndustrialOrange,
    trackColor: Color = BrushedMetalLight
) {
    val motionEnabled = LocalMotionEnabled.current
    val animatedProgress by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = if (motionEnabled) tween(durationMillis = 850, easing = AutovexDecelEasing) else snap(),
        label = "gauge_animation"
    )

    Box(
        modifier = modifier.size(114.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(102.dp)) {
            val strokeWidth = 9.5.dp.toPx()
            val pad = strokeWidth / 2f + 3.dp.toPx()
            val diameter = (minOf(size.width, size.height) - pad * 2f).coerceAtLeast(12f)
            val arcTopLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val center = Offset(size.width / 2f, size.height / 2f)

            // Disco metálico de base com sombra projetada
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = diameter / 2f + strokeWidth * 0.65f,
                center = Offset(center.x + 2.dp.toPx(), center.y + 3.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF212B37), Color(0xFF141A22), Color(0xFF0A0D12)),
                    center = Offset(center.x - diameter * 0.12f, center.y - diameter * 0.12f),
                    radius = diameter * 0.7f
                ),
                radius = diameter / 2f + strokeWidth * 0.58f,
                center = center
            )
            // Bisel externo do mostrador
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFBACADE), Color(0xFF47576C), Color(0xFF1A222D))
                ),
                radius = diameter / 2f + strokeWidth * 0.56f,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )

            // Sulco rebaixado do track (240 graus)
            drawArc(
                color = Color(0xFF07090D),
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(arcTopLeft.x, arcTopLeft.y + 1.5f),
                size = arcSize,
                style = Stroke(width = strokeWidth + 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = Autovex3DMath.darken(trackColor, 0.25f),
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = 240f * animatedProgress
            if (sweep > 0.5f) {
                // Camada 1: Sombra/espessura inferior extrudada do arco ativo
                drawArc(
                    color = Autovex3DMath.darken(activeColor, 0.58f),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcTopLeft.x + 1f, arcTopLeft.y + 2.2.dp.toPx()),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                // Halo luminoso sob o arco
                drawArc(
                    color = activeColor.copy(alpha = 0.28f),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth + 5.dp.toPx(), cap = StrokeCap.Round)
                )
                // Camada 2: Corpo volumétrico iluminado do arco ativo
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Autovex3DMath.darken(activeColor, 0.15f),
                            activeColor,
                            Autovex3DMath.lighten(activeColor, 0.35f),
                            activeColor
                        ),
                        center = center
                    ),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.88f, cap = StrokeCap.Round)
                )
                // Camada 3: Filamento especular superior sobre o tubo ativo
                drawArc(
                    color = Color.White.copy(alpha = 0.65f),
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcTopLeft.x, arcTopLeft.y - 1.dp.toPx()),
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 0.26f, cap = StrokeCap.Round)
                )

                // Esfera luminosa 3D na ponta ativa
                val tipRad = ((150f + sweep) * PI / 180.0)
                val radius = diameter / 2f
                val tipPos = Offset(
                    x = center.x + (radius * cos(tipRad)).toFloat(),
                    y = center.y + (radius * sin(tipRad)).toFloat()
                )
                drawCircle(
                    color = activeColor.copy(alpha = 0.45f),
                    radius = strokeWidth * 0.78f,
                    center = tipPos
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, activeColor, Autovex3DMath.darken(activeColor, 0.45f)),
                        center = Offset(tipPos.x - 1.5f, tipPos.y - 1.5f),
                        radius = strokeWidth * 0.5f
                    ),
                    radius = strokeWidth * 0.44f,
                    center = tipPos
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = activeColor
                )
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    color = TextMuted,
                    letterSpacing = 0.5.sp
                )
            )
        }
    }
}

/**
 * Caixa de estatística metálica 3D compacta (para grid de métricas).
 */
@Composable
fun AutovexStatBox(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = NeonCyan,
    onClick: (() -> Unit)? = null
) {
    val innerRow: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.radialGradient(
                            listOf(accentColor.copy(alpha = 0.24f), Color(0xFF10151D))
                        )
                    )
                    .border(BorderStroke(1.2.dp, accentColor.copy(alpha = 0.6f)), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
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
                        fontSize = 9.sp,
                        color = TextMuted,
                        letterSpacing = 0.6.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = valueFontSize,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 11.sp,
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
 * Botão 3D com identidade Industrial Futurista e extrusão física de acionamento.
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
    testTag: String = "autovex_button"
) {
    val canInteract = enabled && !isLoading
    val interactionSource = remember { MutableInteractionSource() }
    val bgBrush = when {
        !enabled -> Brush.horizontalGradient(listOf(Color(0xFF1D232B), Color(0xFF151A22)))
        isPrimary -> Brush.verticalGradient(listOf(Color(0xFFFFA84C), IndustrialOrange, Color(0xFFC95100)))
        isSelected -> Brush.verticalGradient(listOf(Color(0xFF472E1B), Color(0xFF281A10)))
        else -> Brush.verticalGradient(listOf(Color(0xFF3E4B5E), TitaniumCardElevated, BrushedMetalLight))
    }

    val contentColor = when {
        !enabled -> TextMuted
        isPrimary -> Color(0xFF0A0C0F)
        isSelected -> IndustrialOrange
        else -> TextPrimary
    }
    val borderColor = when {
        !enabled -> Color(0xFF2B3442)
        isSelected || isPrimary -> Color(0xFFFFB76B)
        else -> Color(0xFF6A7D94)
    }
    val lipColor = when {
        !enabled -> Color(0xFF0C1015)
        isPrimary -> Color(0xFF7A2D00)
        isSelected -> Color(0xFF522308)
        else -> Color(0xFF121821)
    }

    Box(
        modifier = modifier
            .testTag(testTag)
            .autovexPressScale(interactionSource, canInteract)
            .drawBehind {
                val lipH = 3.5.dp.toPx()
                val faceH = (size.height - lipH).coerceAtLeast(4f)
                val r = 8.dp.toPx()
                // Sombra projetada inferior
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = Offset(1.5.dp.toPx(), lipH + 2.dp.toPx()),
                    size = Size(size.width - 1.dp.toPx(), faceH),
                    cornerRadius = CornerRadius(r, r)
                )
                // Borda inferior extrudada do botão físico
                drawRoundRect(
                    color = lipColor,
                    topLeft = Offset(0f, lipH),
                    size = Size(size.width, faceH),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            .padding(bottom = 3.5.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgBrush)
            .border(BorderStroke(if (isSelected) 1.5.dp else 1.2.dp, borderColor), RoundedCornerShape(8.dp))
            .clickable(
                enabled = canInteract,
                interactionSource = interactionSource,
                indication = if (canInteract) ripple(color = if (isPrimary) Color.Black else IndustrialOrange) else null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    letterSpacing = 1.sp
                )
            )
        }
    }
}

/**
 * Cabeçalho do App em chapa metálica 3D com prateleira inferior extrudada.
 */
@Composable
fun AutovexTopBar(
    title: String,
    subtitle: String? = null,
    vehiclePlate: String? = null
) {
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
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "AUTOVEX",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp,
                            color = TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = IndustrialOrange,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "2.0",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                color = Color.Black
                            ),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = TitaniumCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.4f))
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
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = StatusGreen
                            )
                        )
                    }
                }

                if (!vehiclePlate.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = TitaniumCardElevated,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, NeonCyanDim)
                    ) {
                        Text(
                            text = vehiclePlate,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
