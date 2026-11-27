package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.AutovexLiquidGlassTokens
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.AutovexRadii
import com.example.ui.theme.LiquidCrystalRim
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled

/**
 * Cabeçalho padrão Ultimate Liquid Glass 3D reutilizável com suporte a navegação de retorno,
 * título técnico, subtítulo dinâmico e badge cristalino à direita.
 */
@Composable
fun AutovexScreenHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    backTestTag: String = "btn_back",
    headerTestTag: String = "screen_header_panel"
) {
    AutovexMetallicPanel(
        modifier = modifier,
        cutCornerSize = 0.dp,
        hasOrangeBottomGlow = true,
        hasRivets = false,
        accentColor = accentColor,
        testTag = headerTestTag
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutovexGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar",
                onClick = onNavigateBack,
                tint = Color.White,
                accentColor = accentColor,
                size = 42.dp,
                testTag = backTestTag
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = AutovexColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        color = AutovexColors.TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0A0D11),
                                Color(0xFF141920)
                            )
                        )
                    )
                    .border(
                        1.15.dp,
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF040608),
                                accentColor.copy(alpha = 0.72f),
                                Color(0xFFA2ADB9)
                            )
                        ),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

enum class AutovexFeedbackType {
    SUCCESS,
    ERROR,
    INFO
}

@Composable
fun AutovexFeedbackBanner(
    message: String?,
    type: AutovexFeedbackType,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "feedback_banner"
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 4 },
        exit = fadeOut(tween(180))
    ) {
        val fuelTheme = LocalFuelVisualTheme.current
        val (accent, icon) = when (type) {
            AutovexFeedbackType.SUCCESS -> AutovexColors.SuccessGreen to Icons.Filled.CheckCircle
            AutovexFeedbackType.ERROR -> AutovexColors.DangerCoral to Icons.Filled.ErrorOutline
            AutovexFeedbackType.INFO -> fuelTheme.primary to Icons.Filled.Info
        }
        AutovexInsetField(
            cornerRadius = 12.dp,
            accentColor = accent,
            hasAccentSeam = true,
            showBorder = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = message.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = AutovexColors.TextPrimary,
                            fontSize = 11.5.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                AutovexGlassActionButton(
                    text = "OK",
                    onClick = onDismiss,
                    accentColor = accent,
                    minHeight = 38.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun AutovexStatusBadge(
    label: String,
    accentColor: Color,
    isPulsing: Boolean = false,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val motionEnabled = LocalMotionEnabled.current
    val lifecycleActive = rememberLifecycleActive()
    val pulseAlpha = if (isPulsing && motionEnabled && lifecycleActive) {
        val transition = rememberInfiniteTransition(label = "status_badge_pulse")
        val a by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "badge_dot_alpha"
        )
        a
    } else {
        0.9f
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0B0F15),
        border = BorderStroke(
            1.15.dp,
            Brush.linearGradient(
                listOf(
                    accentColor.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.62f),
                    Color(0xFF9AA8B8)
                )
            )
        ),
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    color = Color.White
                ),
                maxLines = 1
            )
        }
    }
}

/**
 * Exceção Semântica Obrigatória — Selo de MANUTENÇÃO CORRETIVA:
 * - Fundo em cristal vermelho claro translúcido (#FFD6DC) com reflexo superior sutil.
 * - Borda cristalina vermelha refinada.
 * - Texto em vermelho escuro de alto contraste (#7A0615) — única exceção semântica ao padrão global branco.
 */
@Composable
fun AutovexCorrectiveBadge(
    label: String = "CORRETIVA",
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = AutovexColors.CorrectiveSurface,
        border = BorderStroke(
            1.15.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.85f),
                    AutovexColors.CorrectiveBorder,
                    AutovexColors.CorrectiveText.copy(alpha = 0.45f)
                )
            )
        ),
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 8.dp, vertical = 3.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 9.5.sp,
                    color = AutovexColors.CorrectiveText,
                    shadow = null
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun AutovexEmptyState(
    title: String,
    message: String,
    icon: ImageVector,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "empty_state"
) {
    AutovexInsetField(
        cutCornerSize = AutovexRadii.cutMedium,
        cornerRadius = 0.dp,
        accentColor = accentColor,
        hasAccentSeam = false,
        contentPadding = PaddingValues(18.dp),
        testTag = testTag,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accentColor.copy(alpha = 0.28f),
                                blendDarkCrystalTint(accentColor, mix = 0.16f, alpha = 0.82f)
                            )
                        )
                    )
                    .border(
                        1.15.dp,
                        Brush.linearGradient(
                            listOf(
                                LiquidCrystalRim.copy(alpha = 0.70f),
                                accentColor.copy(alpha = 0.65f)
                            )
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = AutovexColors.TextPrimary
                )
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = AutovexColors.TextSecondary,
                    fontSize = 11.5.sp
                )
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(2.dp))
                AutovexIndustrialButton(
                    text = actionLabel,
                    onClick = onAction,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    accentColor = accentColor,
                    height = 44.dp,
                    testTag = "${testTag}_action"
                )
            }
        }
    }
}

/**
 * Estado de carregamento leve em estilo esqueleto Liquid Glass (otimizado para 2 GB de RAM).
 */
@Composable
fun AutovexLoadingState(
    modifier: Modifier = Modifier,
    cardCount: Int = 3,
    message: String? = null,
    subtitle: String? = null
) {
    val motionEnabled = LocalMotionEnabled.current
    val lifecycleActive = rememberLifecycleActive()

    val shimmerOffset = if (motionEnabled && lifecycleActive) {
        val transition = rememberInfiniteTransition(label = "loading_shimmer")
        val progress by transition.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = AutovexMotionTokens.SHIMMER_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_x"
        )
        progress
    } else {
        0.5f
    }

    val fuelTheme = LocalFuelVisualTheme.current
    val brush = Brush.linearGradient(
        colors = listOf(
            blendDarkCrystalTint(fuelTheme.primary, mix = 0.26f, alpha = 0.52f),
            fuelTheme.highlight.copy(alpha = 0.36f),
            blendDarkCrystalTint(fuelTheme.secondary, mix = 0.30f, alpha = 0.56f),
            blendDarkCrystalTint(fuelTheme.primary, mix = 0.16f, alpha = 0.54f)
        ),
        start = Offset(shimmerOffset * 320f - 140f, 0f),
        end = Offset(shimmerOffset * 320f + 140f, 90f)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!message.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AutovexStatusBadge(
                    label = message,
                    accentColor = fuelTheme.primary,
                    isPulsing = true
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = AutovexColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    )
                }
            }
        }
        repeat(cardCount) { idx ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.68f),
                            fuelTheme.primary.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.16f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (idx == 0) 110.dp else 82.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(brush)
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(fuelTheme.primary.copy(alpha = 0.28f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(LiquidCrystalRim.copy(alpha = 0.16f))
                        )
                    }
                }
            }
        }
    }
}
