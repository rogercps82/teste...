package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.R
import com.example.domain.model.Vehicle
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberLifecycleActive
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexLiquidGlassTokens
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LiquidCrystalRim
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidCyanBright
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LocalVehicleThemeColor
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Cabeçalho e Painel de Destaque Automotivo AUTOVEX 2.0 — ULTIMATE LIQUID GLASS 3D:
 * - Barra superior em vidro óptico safira com refração prismática e sensores LED.
 * - Logotipo cristalino com X em destaque industrial.
 * - Cápsula de identificação do veículo em vidro líquido translúcido com borda prismática.
 */
@Composable
fun AutovexVehicleHero(
    vehicle: Vehicle?,
    onVehicleClick: () -> Unit,
    modifier: Modifier = Modifier,
    fuelTheme: AnimatedFuelVisualTheme = LocalFuelVisualTheme.current
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("autovex_vehicle_hero")
    ) {
        // 1. Barra de Hardware Superior em Vidro Líquido com sensores ópticos dinâmicos por combustível
        HardwareTopBezelBar(fuelTheme = fuelTheme)

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Cabeçalho Principal: Emblema + Logotipo AUTOVEX + Badges de Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                // Emblema com aro metálico seletivo
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0C1016))
                        .border(
                            1.8.dp,
                            Brush.linearGradient(
                                listOf(
                                    fuelTheme.borderStart,
                                    fuelTheme.primary.copy(alpha = 0.90f),
                                    fuelTheme.secondary.copy(alpha = 0.78f)
                                )
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.autovex_emblem),
                        contentDescription = "Emblema AUTOVEX",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AUTO",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                letterSpacing = 1.8.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "VE",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                letterSpacing = 1.8.sp,
                                color = fuelTheme.highlight
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "X",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 25.sp,
                                letterSpacing = 1.8.sp,
                                color = Color.White
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = "CONTROLE INTELIGENTE. DESEMPENHO ABSOLUTO.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary.copy(alpha = 0.92f),
                            letterSpacing = 0.1.sp,
                            lineHeight = 12.5.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Badges de Status da Direita em cavidade escura industrial sem quebra de letra
            Column(horizontalAlignment = Alignment.End) {
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = fuelTheme.primary,
                                isFocused = true,
                                accentIntensity = 0.65f
                            )
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "MONITORAMENTO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.25.sp,
                                    lineHeight = 11.sp,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "EM TEMPO REAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp,
                                    lineHeight = 11.sp,
                                    color = Color(0xE6FFFFFF)
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        val ledMotion = LocalMotionEnabled.current && rememberLifecycleActive()
                        val staticLedState = remember { mutableFloatStateOf(1.0f) }
                        val ledAlphaState: State<Float> = if (ledMotion) {
                            val pulseTransition = rememberInfiniteTransition(label = "hero_led_pulse")
                            pulseTransition.animateFloat(
                                initialValue = 0.45f,
                                targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "hero_led_alpha"
                            )
                        } else {
                            staticLedState
                        }
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .graphicsLayer {
                                    val currentAlpha = ledAlphaState.value
                                    alpha = currentAlpha
                                    scaleX = 0.9f + 0.15f * currentAlpha
                                    scaleY = 0.9f + 0.15f * currentAlpha
                                }
                                .clip(CircleShape)
                                .background(Color(0xFF2CE890))
                                .border(1.dp, Color(0xCCFFFFFF), CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 4.dp.toPx(),
                                accentColor = fuelTheme.primary,
                                isFocused = false,
                                accentIntensity = 0.55f
                            )
                        }
                        .padding(horizontal = 7.dp, vertical = 2.5.dp)
                ) {
                    Text(
                        text = "100% OFFLINE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp,
                            color = Color.White
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Arte Dinâmica por Combustível com difusão progressiva nas 4 bordas sobre a fibra de carbono
        val motionEnabled = LocalMotionEnabled.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .autovexEdgeOpacityFeatherMask(
                        fadeTopEdge = true,
                        topOpaqueStart = 0.22f,
                        bottomFadeStart = 0.56f,
                        leftFadeWidth = 0.20f,
                        rightFadeWidth = 0.20f
                    )
            ) {
                Crossfade(
                    targetState = fuelTheme.source,
                    animationSpec = tween(durationMillis = if (motionEnabled) 420 else 0),
                    label = "cockpit_hero_fuel_artwork_crossfade"
                ) { currentSource ->
                    Image(
                        painter = painterResource(id = currentSource.imageRes),
                        contentDescription = stringResource(id = currentSource.imageCdRes),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("cockpit_hero_fuel_image")
                    )
                }

                if (fuelTheme.imageTintOverlay.alpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(fuelTheme.imageTintOverlay)
                    )
                }
            }

            // Selo cromático do combustível ativo no canto superior esquerdo (cavidade chanfrada industrial)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(CutCornerShape(5.dp))
                    .drawBehind {
                        drawMachinedRecessedCavity(
                            cutPx = 5.dp.toPx(),
                            accentColor = fuelTheme.primary,
                            isFocused = true,
                            accentIntensity = 0.78f
                        )
                    }
                    .semantics(mergeDescendants = true) {}
                    .testTag("cockpit_hero_fuel_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(fuelTheme.highlight)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = fuelTheme.source.badgeLabel.uppercase(Locale("pt", "BR")),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 4. Card Dedicado de Identificação do Veículo — Placa Chanfrada de Aço Escuro Usinado
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            val cardInteraction = remember { MutableInteractionSource() }
            val capsuleShape = androidx.compose.foundation.shape.CutCornerShape(10.dp)
            Surface(
                shape = capsuleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .autovexPressScale(cardInteraction)
                    .drawBehind {
                        val cutPx = 10.dp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.30f)
                        drawOpticalLiquidGlassPanel(
                            topLeft = Offset.Zero,
                            glassSize = size,
                            cornerRadius = CornerRadius(cutPx, cutPx),
                            accentColor = fuelTheme.primary,
                            drawDropShadow = true,
                            bottomCyanGlowAlpha = 0.36f,
                            cutCornerPx = cutPx,
                            hasRivets = false,
                            accentPerimeterGlow = true
                        )
                    }
                    .clip(capsuleShape)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = ripple(color = fuelTheme.primary),
                        onClick = onVehicleClick
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (vehicle != null) "${vehicle.brand} ${vehicle.model}".uppercase() else "MEU VEÍCULO",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Badge de Placa do Veículo em cavidade 3D Inset Liquid Glass
                            val plateText = vehicle?.plate?.ifBlank { "SEM PLACA" } ?: "SEM PLACA"
                            AutovexInsetField(
                                cutCornerSize = 0.dp,
                                cornerRadius = 4.dp,
                                accentColor = fuelTheme.primary,
                                hasAccentSeam = false,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height(8.dp)
                                            .background(Color(0xFF0B46B5), RoundedCornerShape(1.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "BR",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = plateText.uppercase(),
                                        style = AutovexNumericTypography.plateCode.copy(
                                            fontSize = 11.sp,
                                            letterSpacing = 1.2.sp,
                                            color = Color.White
                                        )
                                    )
                                }
                            }

                            // Ano e combustível
                            val infoSnippet = if (vehicle != null) {
                                "${vehicle.year} • ${vehicle.fuelType} • ${String.format(java.util.Locale.US, "%.0f", vehicle.tankCapacityLiters)}L"
                            } else {
                                "Carregando..."
                            }
                            Text(
                                text = infoSnippet,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    fontFeatureSettings = "tnum",
                                    color = TextSecondary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Alojamento chanfrado em baixo-relevo com aro seletivo dinâmico
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CutCornerShape(8.dp))
                            .drawBehind {
                                drawMachinedRecessedCavity(
                                    cutPx = 8.dp.toPx(),
                                    accentColor = fuelTheme.primary,
                                    isFocused = true,
                                    accentIntensity = 0.80f
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsCar,
                            contentDescription = "Configurar Veículo",
                            tint = fuelTheme.highlight,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Moldura de topo em aço escuro usinado com filete metálico chanfrado e sensores discretos.
 */
@Composable
private fun HardwareTopBezelBar(
    fuelTheme: AnimatedFuelVisualTheme
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF28303B),
                            Color(0xFF161B22),
                            Color(0xFF0B0E12)
                        )
                    )
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0x88DCE6F2),
                            fuelTheme.primary.copy(alpha = 0.78f),
                            Color(0x88DCE6F2),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, h - 0.9f),
                    end = Offset(w, h - 0.9f),
                    strokeWidth = 1.4f
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(fuelTheme.highlight.copy(alpha = 0.58f))
                    .border(0.8.dp, fuelTheme.primary.copy(alpha = 0.55f), CircleShape)
            )

            Spacer(modifier = Modifier.width(22.dp))

            // Sensores ópticos centrais sincronizados ao combustível ativo
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(fuelTheme.primary)
                        .border(0.8.dp, fuelTheme.highlight.copy(alpha = 0.72f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(fuelTheme.highlight)
                        .border(0.8.dp, fuelTheme.primary.copy(alpha = 0.62f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(fuelTheme.secondary.copy(alpha = 0.85f))
                )
            }

            Spacer(modifier = Modifier.width(22.dp))

            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(fuelTheme.highlight.copy(alpha = 0.58f))
                    .border(0.8.dp, fuelTheme.secondary.copy(alpha = 0.55f), CircleShape)
            )
        }
    }
}
