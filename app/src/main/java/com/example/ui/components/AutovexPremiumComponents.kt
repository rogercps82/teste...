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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.AutovexRadii
import com.example.ui.theme.LocalMotionEnabled

/**
 * Cabeçalho padrão Esportivo Premium reutilizável com suporte a navegação de retorno,
 * título técnico, subtítulo dinâmico e ícone/badge à direita.
 */
@Composable
fun AutovexScreenHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = AutovexColors.OrangeSoft,
    backTestTag: String = "btn_back",
    headerTestTag: String = "screen_header_panel"
) {
    AutovexMetallicPanel(
        modifier = modifier,
        cutCornerSize = 0.dp,
        hasOrangeBottomGlow = true,
        hasRivets = false,
        testTag = headerTestTag
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag(backTestTag)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = accentColor
                )
            }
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
                        color = AutovexColors.CyanNeon
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp)),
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
        val (accent, icon) = when (type) {
            AutovexFeedbackType.SUCCESS -> AutovexColors.SuccessGreen to Icons.Filled.CheckCircle
            AutovexFeedbackType.ERROR -> AutovexColors.DangerCoral to Icons.Filled.ErrorOutline
            AutovexFeedbackType.INFO -> AutovexColors.CyanNeon to Icons.Filled.Info
        }
        Surface(
            shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                ) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    )
                }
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
        shape = CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
                    color = accentColor
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun AutovexEmptyState(
    title: String,
    message: String,
    icon: ImageVector,
    accentColor: Color = AutovexColors.CyanNeon,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "empty_state"
) {
    Surface(
        shape = CutCornerShape(topStart = AutovexRadii.cutMedium, bottomEnd = AutovexRadii.cutMedium),
        color = AutovexColors.SurfaceInset,
        border = BorderStroke(1.dp, AutovexColors.BorderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.12f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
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
                    height = 44.dp,
                    testTag = "${testTag}_action"
                )
            }
        }
    }
}

/**
 * Estado de carregamento leve em estilo esqueleto metálico (otimizado para 2 GB de RAM).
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

    val brush = Brush.linearGradient(
        colors = listOf(
            AutovexColors.SurfaceCard,
            AutovexColors.SurfaceElevated,
            AutovexColors.SurfaceCard
        ),
        start = Offset(shimmerOffset * 320f - 140f, 0f),
        end = Offset(shimmerOffset * 320f + 140f, 80f)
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
                    accentColor = AutovexColors.CyanNeon,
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
                shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, AutovexColors.BorderSubtle),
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
                                .background(AutovexColors.BorderLightMetal.copy(alpha = 0.6f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(AutovexColors.BorderLightMetal.copy(alpha = 0.4f))
                        )
                    }
                }
            }
        }
    }
}
