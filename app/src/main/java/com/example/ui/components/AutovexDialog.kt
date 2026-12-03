package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AutovexCavityTypography
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily

/**
 * Diálogo padrão reutilizável AUTOVEX 2.0 (Sport Dark Brushed Steel):
 * - Placa em aço escovado tridimensional com cantos chanfrados a 45° (12.dp) e rebites discretos.
 * - Cabeçalho técnico em Rajdhani com ícone opcional em cavidade fresada.
 * - Corpo informativo em Inter dentro de área rolável responsiva (compatível com 360dp e 412dp+).
 * - Ações padronizadas com área mínima de toque >= 48 x 48 dp (confirmar, cancelar e ação extra opcional).
 */
@Composable
fun AutovexDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    message: String? = null,
    icon: ImageVector? = null,
    dismissText: String? = "CANCELAR",
    onDismiss: (() -> Unit)? = onDismissRequest,
    extraActionText: String? = null,
    onExtraAction: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    confirmLoading: Boolean = false,
    dismissEnabled: Boolean = true,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    confirmAccentColor: Color = accentColor,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    testTag: String = "autovex_dialog",
    titleTestTag: String = "${testTag}_title",
    messageTestTag: String = "${testTag}_message",
    confirmButtonTestTag: String = "${testTag}_confirm",
    dismissButtonTestTag: String = "${testTag}_dismiss",
    extraActionTestTag: String = "${testTag}_extra",
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AutovexMetallicPanel(
                cutCornerSize = 12.dp,
                hasRivets = true,
                hasOrangeBottomGlow = true,
                accentColor = accentColor,
                testTag = testTag,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { paneTitle = title }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cabeçalho industrial em Rajdhani com ícone opcional em baixo-relevo
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (icon != null) {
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
                                            accentIntensity = 0.76f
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
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    letterSpacing = 0.5.sp,
                                    color = AutovexColors.TextPrimary
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .testTag(titleTestTag)
                                    .semantics { heading() }
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        color = AutovexColors.TextSecondary
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    AutovexGlassDivider(accentColor = accentColor)

                    // Área central com mensagem em Inter e/ou conteúdo customizado rolável em 360dp
                    if (!message.isNullOrBlank() || content != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!message.isNullOrBlank()) {
                                AutovexInsetField(
                                    cutCornerSize = 7.dp,
                                    cornerRadius = 7.dp,
                                    accentColor = accentColor,
                                    hasAccentSeam = false,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = message,
                                        style = AutovexCavityTypography.infoPrimary.copy(
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.5.sp,
                                            lineHeight = 19.5.sp,
                                            color = AutovexColors.TextPrimary
                                        ),
                                        modifier = Modifier.testTag(messageTestTag)
                                    )
                                }
                            }
                            content?.invoke(this)
                        }
                    }

                    // Ação adicional opcional em largura total (evita esmagar rótulos em telas 360dp)
                    if (!extraActionText.isNullOrBlank() && onExtraAction != null) {
                        AutovexGlassActionButton(
                            text = extraActionText.uppercase(),
                            onClick = onExtraAction,
                            accentColor = accentColor,
                            minHeight = 44.dp,
                            testTag = extraActionTestTag,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Barra de ações primária e secundária padronizada (>= 48dp de altura efetiva, empilhada se rótulos longos)
                    val resolvedDismissText = dismissText?.takeIf { it.isNotBlank() }
                    val resolvedOnDismiss = onDismiss
                    val hasDismissButton = resolvedDismissText != null && resolvedOnDismiss != null
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val shouldStackButtons = hasDismissButton && (
                            confirmText.length > 14 ||
                                (resolvedDismissText?.length ?: 0) > 14 ||
                                (maxWidth < 340.dp && (confirmText.length > 12 || (resolvedDismissText?.length ?: 0) > 12))
                            )
                        if (shouldStackButtons) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutovexIndustrialButton(
                                    text = confirmText.uppercase(),
                                    onClick = onConfirm,
                                    type = IndustrialButtonType.ORANGE_PRIMARY,
                                    accentColor = confirmAccentColor,
                                    enabled = confirmEnabled,
                                    isLoading = confirmLoading,
                                    height = 44.dp,
                                    testTag = confirmButtonTestTag,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                AutovexIndustrialButton(
                                    text = resolvedDismissText!!.uppercase(),
                                    onClick = resolvedOnDismiss!!,
                                    type = IndustrialButtonType.STEEL_SECONDARY,
                                    accentColor = accentColor,
                                    enabled = dismissEnabled,
                                    height = 44.dp,
                                    testTag = dismissButtonTestTag,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (hasDismissButton) {
                                    AutovexIndustrialButton(
                                        text = resolvedDismissText!!.uppercase(),
                                        onClick = resolvedOnDismiss!!,
                                        type = IndustrialButtonType.STEEL_SECONDARY,
                                        accentColor = accentColor,
                                        enabled = dismissEnabled,
                                        height = 44.dp,
                                        testTag = dismissButtonTestTag,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                AutovexIndustrialButton(
                                    text = confirmText.uppercase(),
                                    onClick = onConfirm,
                                    type = IndustrialButtonType.ORANGE_PRIMARY,
                                    accentColor = confirmAccentColor,
                                    enabled = confirmEnabled,
                                    isLoading = confirmLoading,
                                    height = 44.dp,
                                    testTag = confirmButtonTestTag,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
    )
}
