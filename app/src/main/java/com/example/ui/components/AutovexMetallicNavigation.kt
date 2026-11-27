package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.animations.autovexPressScale
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import kotlin.math.abs
import kotlin.math.sqrt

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

private const val NAV_LIQUID_PILL_STIFFNESS = 380f
private const val NAV_LIQUID_PILL_DAMPING = 28f
private val NavLiquidPillSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = NAV_LIQUID_PILL_DAMPING / (2f * sqrt(NAV_LIQUID_PILL_STIFFNESS)),
    stiffness = NAV_LIQUID_PILL_STIFFNESS,
    visibilityThreshold = 0.001f
)

/**
 * Barra de Navegação Inferior em CONSOLE DE AÇO ESCOVADO USINADO — AUTOVEX 2.0:
 * - Console metálico horizontal de largura total com chanfro superior prateado, rebites
 *   metálicos nas extremidades e estriado de alumínio/aço escovado.
 * - Indicador ativo deslizante (`navLiquidPill`) em cavidade octogonal chanfrada escura
 *   emoldurada por filete luminoso seletivo na cor ativa, mantendo a física suave de mola.
 */
@Composable
fun AutovexMetallicNavigation(
    selectedRoute: String,
    onItemSelected: (AutovexNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val motionEnabled = LocalMotionEnabled.current
    val fuelTheme = LocalFuelVisualTheme.current

    val routeActiveIndex = when (selectedRoute) {
        "dashboard", "cockpit" -> 0
        "abastecer" -> 1
        "manutencao" -> 2
        "graficos" -> 3
        "vehicle_profile" -> 4
        else -> 0
    }

    var targetIndex by remember { mutableIntStateOf(routeActiveIndex) }
    LaunchedEffect(routeActiveIndex) {
        targetIndex = routeActiveIndex
    }

    val pillPosition = remember { Animatable(routeActiveIndex.toFloat()) }
    LaunchedEffect(targetIndex, motionEnabled) {
        if (motionEnabled) {
            pillPosition.animateTo(
                targetValue = targetIndex.toFloat(),
                animationSpec = NavLiquidPillSpringSpec
            )
        } else {
            pillPosition.snapTo(targetIndex.toFloat())
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("autovex_metallic_navigation"),
        color = Color(0xFF14181F)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val topBevelH = 3.5.dp.toPx()

                    // 1. Sombra superior suave e moderada do console sobre o fundo
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x6E000000), Color.Transparent),
                            startY = -4.dp.toPx(),
                            endY = 2.dp.toPx()
                        ),
                        topLeft = Offset(0f, -4.dp.toPx()),
                        size = Size(w, 6.dp.toPx())
                    )

                    // 2. Corpo sólido metálico em aço escovado chumbo (grafite metálico profundo)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xFF3E4855),
                                0.16f to Color(0xFF2D3541),
                                0.58f to Color(0xFF1F252F),
                                1.00f to Color(0xFF131820)
                            ),
                            startY = 0f,
                            endY = h
                        ),
                        size = Size(w, h)
                    )

                    // 3. Textura de aço escovado + reflexo direcional controlado
                    drawCrystalSurfaceReflections(
                        topLeft = Offset.Zero,
                        glassSize = Size(w, h),
                        accentColor = fuelTheme.primary,
                        domeAlpha = 0.16f,
                        diagonalBandAlpha = 0.14f
                    )

                    // 4. Degrau chanfrado central superior em alumínio acetinado (sem brilho branco estourado)
                    val notchInset = (w * 0.16f).coerceIn(48.dp.toPx(), 96.dp.toPx())
                    val notchPath = Path().apply {
                        moveTo(0f, topBevelH)
                        lineTo(notchInset, topBevelH)
                        lineTo(notchInset + 8.dp.toPx(), 0.9.dp.toPx())
                        lineTo(w - notchInset - 8.dp.toPx(), 0.9.dp.toPx())
                        lineTo(w - notchInset, topBevelH)
                        lineTo(w, topBevelH)
                    }
                    drawPath(
                        path = notchPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0x7CC6D4E2),
                                Color(0xCFE2ECF6),
                                Color(0xB4D0DCE8),
                                Color(0xCFE2ECF6),
                                Color(0x7CC6D4E2)
                            )
                        ),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    // Linha de sulco moderada logo abaixo do chanfro superior
                    drawLine(
                        color = Color(0x780A0E14),
                        start = Offset(0f, topBevelH + 1.3.dp.toPx()),
                        end = Offset(w, topBevelH + 1.3.dp.toPx()),
                        strokeWidth = 0.95.dp.toPx()
                    )

                    // 5. Parafusos metálicos usinados nas extremidades esquerda e direita do console
                    val rivetY = 10.dp.toPx()
                    val rivetR = 2.0.dp.toPx()
                    listOf(Offset(8.dp.toPx(), rivetY), Offset(w - 8.dp.toPx(), rivetY)).forEach { c ->
                        drawCircle(color = Color(0x8C080B10), radius = rivetR * 1.3f, center = Offset(c.x + 0.35f, c.y + 0.45f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFDCE6F0), Color(0xFF96A5B5), Color(0xFF2D3642)),
                                center = Offset(c.x - rivetR * 0.3f, c.y - rivetR * 0.3f),
                                radius = rivetR * 1.28f
                            ),
                            radius = rivetR,
                            center = c
                        )
                    }
                }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)
            ) {
                val density = LocalDensity.current
                val columnCount = AutovexNavItem.entries.size
                val slotWidthDp = maxWidth / columnCount
                val pillWidthDp = (slotWidthDp - 4.dp).coerceIn(58.dp, 74.dp)
                val pillHeightDp = 54.dp
                val slotWidthPx = with(density) { slotWidthDp.toPx() }
                val pillWidthPx = with(density) { pillWidthDp.toPx() }

                // ÚNICO indicador físico deslizante ("navLiquidPill") em cavidade octogonal em baixo-relevo
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(width = pillWidthDp, height = pillHeightDp)
                        .testTag("navLiquidPill")
                        .graphicsLayer {
                            val currentPos = pillPosition.value
                            val speed = abs(pillPosition.velocity)
                            val liquidStretch = (speed * 0.016f).coerceIn(0f, 0.18f)
                            val centerX = (currentPos + 0.5f) * slotWidthPx
                            translationX = centerX - (pillWidthPx * 0.5f)
                            scaleX = 1f + liquidStretch
                            scaleY = 1f - liquidStretch * 0.20f
                        }
                        .drawBehind {
                            val w = size.width
                            val h = size.height
                            val cutPx = 8.dp.toPx().coerceAtMost(minOf(w, h) * 0.26f)
                            val slotPath = buildOctagonalChamferPath(0f, 0f, w, h, cutPx)

                            // Leito escavado em baixo-relevo profundo do módulo ativo
                            drawPath(
                                path = slotPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF080B10),
                                        Color(0xFF0E131B),
                                        Color(0xFF151C27)
                                    )
                                )
                            )

                            clipPath(slotPath) {
                                // Sombreamento interno superior e esquerdo para sensação de cavidade escavada
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color(0xA8000000), Color(0x3D000000), Color.Transparent),
                                        startY = 0f,
                                        endY = h * 0.38f
                                    ),
                                    size = Size(w, h * 0.38f)
                                )
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color(0x82000000), Color(0x28000000), Color.Transparent),
                                        startX = 0f,
                                        endX = 9.dp.toPx()
                                    ),
                                    size = Size(9.dp.toPx(), h)
                                )
                                // Reflexo interno suave da luz LED na base do compartimento
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, fuelTheme.primary.copy(alpha = 0.18f)),
                                        startY = h * 0.58f,
                                        endY = h
                                    ),
                                    topLeft = Offset(0f, h * 0.58f),
                                    size = Size(w, h * 0.42f)
                                )
                                // Filete LED integrado no topo do compartimento ativo
                                val ledSpan = (w - cutPx * 2f) * 0.54f
                                val ledStartX = (w - ledSpan) * 0.5f
                                drawLine(
                                    color = fuelTheme.highlight.copy(alpha = 0.94f),
                                    start = Offset(ledStartX, 2.2.dp.toPx()),
                                    end = Offset(ledStartX + ledSpan, 2.2.dp.toPx()),
                                    strokeWidth = 1.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                // Realce interno inferior/direito da parede oposta da cavidade
                                drawLine(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            fuelTheme.primary.copy(alpha = 0.45f),
                                            fuelTheme.highlight.copy(alpha = 0.92f),
                                            fuelTheme.primary.copy(alpha = 0.45f)
                                        ),
                                        startX = cutPx,
                                        endX = w - cutPx
                                    ),
                                    start = Offset(cutPx, h - 0.85.dp.toPx()),
                                    end = Offset(w - cutPx, h - 0.85.dp.toPx()),
                                    strokeWidth = 1.35.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = fuelTheme.highlight.copy(alpha = 0.65f),
                                    start = Offset(w - 0.85.dp.toPx(), cutPx),
                                    end = Offset(w - 0.85.dp.toPx(), h - cutPx),
                                    strokeWidth = 1.1.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                )

                // 5 abas igualmente espaçadas sobre o módulo ativo
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutovexNavItem.entries.forEachIndexed { index, item ->
                        val isSelected = index == targetIndex

                        AutovexNavItemButton(
                            item = item,
                            isSelected = isSelected,
                            accentColor = fuelTheme.primary,
                            highlightColor = fuelTheme.highlight,
                            onClick = {
                                targetIndex = index
                                onItemSelected(item)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutovexNavItemButton(
    item: AutovexNavItem,
    isSelected: Boolean,
    accentColor: Color,
    highlightColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val motionEnabled = LocalMotionEnabled.current
    val activeTint = if (accentColor.luminance() < 0.14f) highlightColor else accentColor

    val iconTint by animateColorAsState(
        targetValue = if (isSelected) activeTint else Color(0xFFC2CEDB),
        animationSpec = if (motionEnabled) tween(AutovexMotionTokens.CHIP_STATE_MS) else snap(),
        label = "nav_icon_tint_${item.route}"
    )
    val labelTint by animateColorAsState(
        targetValue = if (isSelected) activeTint else Color(0xFFB4C0CE),
        animationSpec = if (motionEnabled) tween(AutovexMotionTokens.CHIP_STATE_MS) else snap(),
        label = "nav_label_tint_${item.route}"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.07f else 1.0f,
        animationSpec = if (motionEnabled) NavLiquidPillSpringSpec else snap(),
        label = "nav_scale_${item.route}"
    )

    Box(
        modifier = modifier
            .testTag("nav_item_${item.route}")
            .defaultMinSize(minHeight = 48.dp)
            .height(54.dp)
            .autovexPressScale(interactionSource)
            .clip(CutCornerShape(8.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accentColor),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = iconTint,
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
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.15.sp,
                    color = labelTint,
                    shadow = null
                )
            )
        }
    }
}
