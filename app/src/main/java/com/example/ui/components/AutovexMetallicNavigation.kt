package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.filled.LocalGasStation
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.autovexPressScale
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LocalVehicleThemeColor

enum class AutovexNavItem(
    val title: String,
    val icon: ImageVector,
    val route: String
) {
    INICIO("Início", Icons.Filled.Home, "dashboard"),
    ABASTECER("Abastecer", Icons.Filled.LocalGasStation, "abastecer"),
    MANUTENCAO("Manutenção", Icons.Filled.Build, "manutencao"),
    GRAFICOS("Gráficos", Icons.Filled.InsertChart, "graficos"),
    VEICULO("Veículo", Icons.Filled.DirectionsCar, "vehicle_profile")
}

/**
 * Barra de Navegação Inferior Metálica Industrial:
 * - Trilho superior usinado em aço com bisel chanfrado.
 * - Fundo com textura de titânio escovado e sombra de profundidade.
 * - Parafusos de montagem industrial.
 * - Botão ativo com encaixe rebaixado e moldura âmbar iluminada.
 */
@Composable
fun AutovexMetallicNavigation(
    selectedRoute: String,
    onItemSelected: (AutovexNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("autovex_metallic_navigation"),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .drawBehind {
                    val w = size.width
                    val h = size.height

                    val bgBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF323B4A),
                            Color(0xFF202733),
                            Color(0xFF13171F),
                            Color(0xFF0C0F14)
                        )
                    )
                    drawRect(brush = bgBrush)

                    var yl = 2f
                    while (yl < h) {
                        drawLine(
                            color = Color(1f, 1f, 1f, 0.025f),
                            start = Offset(0f, yl),
                            end = Offset(w, yl),
                            strokeWidth = 1f
                        )
                        yl += 4f
                    }

                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF5D6D82), Color(0xFFA8BAD0), Color(0xFF5D6D82))
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w, 0f),
                        strokeWidth = 2.5f
                    )

                    drawLine(
                        color = Color(0x35000000),
                        start = Offset(0f, 3f),
                        end = Offset(w, 3f),
                        strokeWidth = 1.5f
                    )

                    fun drawNavScrew(nx: Float, ny: Float) {
                        drawCircle(color = Color(0xFF0A0D12), radius = 3.6f, center = Offset(nx, ny))
                        drawCircle(
                            brush = Brush.linearGradient(
                                listOf(Color(0xFFCCD8E6), Color(0xFF505F73)),
                                start = Offset(nx - 2f, ny - 2f),
                                end = Offset(nx + 2f, ny + 2f)
                            ),
                            radius = 2.8f,
                            center = Offset(nx, ny)
                        )
                    }
                    drawNavScrew(14f, 14f)
                    drawNavScrew(w - 14f, 14f)
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexNavItem.entries.forEach { item ->
                    val isSelected = when (item) {
                        AutovexNavItem.INICIO -> selectedRoute == "dashboard" || selectedRoute == "cockpit"
                        AutovexNavItem.VEICULO -> selectedRoute == "vehicle_profile"
                        AutovexNavItem.GRAFICOS -> selectedRoute == "graficos"
                        AutovexNavItem.MANUTENCAO -> selectedRoute == "manutencao"
                        AutovexNavItem.ABASTECER -> selectedRoute == "abastecer"
                    }

                    AutovexNavItemButton(
                        item = item,
                        isSelected = isSelected,
                        onClick = { onItemSelected(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AutovexNavItemButton(
    item: AutovexNavItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val tabShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val themeColor = LocalVehicleThemeColor.current
    val activeAccent = themeColor.primaryColor
    val motionEnabled = LocalMotionEnabled.current

    val tintColor by animateColorAsState(
        targetValue = if (isSelected) themeColor.glowColor else Color(0xFF90A0B3),
        animationSpec = if (motionEnabled) tween(AutovexMotionTokens.CHIP_STATE_MS) else snap(),
        label = "nav_tint_${item.route}"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1.0f,
        animationSpec = if (motionEnabled) tween(AutovexMotionTokens.CHIP_STATE_MS) else snap(),
        label = "nav_scale_${item.route}"
    )
    val cachedTabPath = remember { Path() }

    Box(
        modifier = Modifier
            .testTag("nav_item_${item.route}")
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .autovexPressScale(interactionSource)
            .clip(tabShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = activeAccent),
                onClick = onClick
            )
            .then(
                if (isSelected) {
                    Modifier.drawBehind {
                        val w = size.width
                        val h = size.height
                        val c = 8.dp.toPx()

                        cachedTabPath.reset()
                        cachedTabPath.moveTo(c, 0f)
                        cachedTabPath.lineTo(w, 0f)
                        cachedTabPath.lineTo(w, h - c)
                        cachedTabPath.lineTo(w - c, h)
                        cachedTabPath.lineTo(0f, h)
                        cachedTabPath.lineTo(0f, c)
                        cachedTabPath.close()

                        drawPath(
                            path = cachedTabPath,
                            brush = Brush.verticalGradient(
                                listOf(
                                    activeAccent.copy(alpha = 0.24f),
                                    Color(0xFF22160E),
                                    Color(0xFF140D08)
                                )
                            )
                        )

                        drawPath(
                            path = cachedTabPath,
                            brush = Brush.verticalGradient(
                                listOf(themeColor.lightGlow, activeAccent)
                            ),
                            style = Stroke(width = 2.2f)
                        )

                        // Indicador luminoso superior no trilho da aba ativa
                        drawLine(
                            color = themeColor.lightGlow,
                            start = Offset(c + 4f, 1.5f),
                            end = Offset(w - 4f, 1.5f),
                            strokeWidth = 2.5f
                        )
                    }
                } else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = tintColor,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = tintColor
                )
            )
        }
    }
}
