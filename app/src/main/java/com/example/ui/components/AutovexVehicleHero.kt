package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.Vehicle
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LocalVehicleThemeColor

/**
 * Cabeçalho e Painel de Destaque Automotivo AUTOVEX 2.0:
 * - Barra superior de hardware metálico usinado com sensores LED.
 * - Logotipo com acabamento cromado e X em laranja industrial de alto contraste.
 * - Cápsula metálica de identificação do veículo com medalhão usinado.
 * - Área de destaque do veículo holográfico integrado aos anéis HUD.
 * - Indicador de funcionamento 100% offline.
 */
@Composable
fun AutovexVehicleHero(
    vehicle: Vehicle?,
    onVehicleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("autovex_vehicle_hero")
    ) {
        // 1. Barra de Hardware Metálico Superior com sensores e parafusos sextavados
        HardwareTopBezelBar()

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Cabeçalho Principal: Emblema + Logotipo AUTOVEX + Badges de Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Emblema Metálico com Aro Cromado e Sombra Profunda
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0F1318))
                        .border(
                            2.dp,
                            Brush.linearGradient(
                                listOf(Color(0xFFD6E2F0), Color(0xFF6B7B90), Color(0xFF222934))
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

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    // Logotipo AUTOVEX com cromo e fogo industrial no X
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AUTO",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 24.sp,
                                letterSpacing = 2.sp,
                                color = Color(0xFFF2F6FA)
                            )
                        )
                        Text(
                            text = "VE",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 24.sp,
                                letterSpacing = 2.sp,
                                color = Color(0xFFD9E3EE)
                            )
                        )
                        Text(
                            text = "X",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 26.sp,
                                letterSpacing = 2.sp,
                                color = Color(0xFFFF6600)
                            )
                        )
                    }

                    Text(
                        text = "CONTROLE INTELIGENTE. DESEMPENHO ABSOLUTO.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8A99AC),
                            letterSpacing = 0.6.sp
                        )
                    )
                }
            }

            // Badges de Status da Direita: Monitoramento + Offline
            Column(horizontalAlignment = Alignment.End) {
                // Badge "MONITORAMENTO EM TEMPO REAL"
                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF232A35), Color(0xFF141820))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFF7700), Color(0xFF424F60))
                            ),
                            CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 3.5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "MONITORAMENTO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFC8D5E4)
                                )
                            )
                            Text(
                                text = "EM TEMPO REAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF8898AB)
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        val ledMotion = LocalMotionEnabled.current && rememberLifecycleActive()
                        val ledAlpha = if (ledMotion) {
                            val pulseTransition = rememberInfiniteTransition(label = "hero_led_pulse")
                            val alpha by pulseTransition.animateFloat(
                                initialValue = 0.45f,
                                targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "hero_led_alpha"
                            )
                            alpha
                        } else {
                            1.0f
                        }
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .graphicsLayer {
                                    alpha = ledAlpha
                                    scaleX = 0.9f + 0.15f * ledAlpha
                                    scaleY = 0.9f + 0.15f * ledAlpha
                                }
                                .clip(CircleShape)
                                .background(Color(0xFF00E676))
                                .border(1.dp, Color(0x9900E676), CircleShape)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                // Badge Offline discreto
                Surface(
                    color = Color(0xFF10141A),
                    shape = RoundedCornerShape(3.dp),
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF00E5FF).copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "100% OFFLINE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF00E5FF)
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3. Imagem Superior do Carro ocupando TODA a largura da tela (sem sobreposições)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.autovex_holo_car),
                contentDescription = "Holograma Veicular",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(500f / 205f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 4. Card Dedicado de Identificação do Veículo com Modelo e Placa (posicionado abaixo da imagem para não cobrir o carro)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            val themeColor = LocalVehicleThemeColor.current
            val cardInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .autovexPressScale(cardInteraction)
                    .clip(CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = ripple(color = themeColor.primaryColor),
                        onClick = onVehicleClick
                    )
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        // Placa de aço escovado escuro perceptível
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFF29303A), Color(0xFF1B212A), Color(0xFF131820))
                            )
                        )
                        // Friso de aço usinado visível
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color(0xFFAEBCCF), Color(0xFF5D6B7D), Color(0xFF333D4B))
                            ),
                            style = Stroke(width = 1.9f)
                        )
                        // Acento metálico no chanfro
                        drawLine(
                            color = Color(0xFFB5C3D4),
                            start = Offset(w - 24f, h),
                            end = Offset(w, h),
                            strokeWidth = 3.0f
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (vehicle != null) "${vehicle.brand} ${vehicle.model}".uppercase() else "MEU VEÍCULO",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = Color(0xFFF2F6FA)
                            )
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Badge de Placa do Veículo (estilo placa automotiva brasileira)
                            val plateText = vehicle?.plate?.ifBlank { "SEM PLACA" } ?: "SEM PLACA"
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF0C1017),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF384658))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height(8.dp)
                                            .background(Color(0xFF003399), RoundedCornerShape(1.dp)),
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
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = plateText.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp,
                                            letterSpacing = 1.sp,
                                            color = Color(0xFF00E5FF)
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
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFA0ADC0)
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Medalhão metálico circular com silhueta do carro
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF26303D), Color(0xFF11151B))
                                )
                            )
                            .border(1.5.dp, themeColor.primaryColor.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DirectionsCar,
                            contentDescription = "Configurar Veículo",
                            tint = Color(0xFFE8EEF6),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Moldura de topo estilo painel de instrumentação automotiva com parafusos e lentes LED.
 */
@Composable
private fun HardwareTopBezelBar() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
        color = Color(0xFF0D1015)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Parafuso usinado esquerdo
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF6B7B8F))
                    .border(0.8.dp, Color(0xFF2A3442), CircleShape)
            )

            Spacer(modifier = Modifier.width(22.dp))

            // Sensores LED centrais (Ciano luminoso)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00E5FF))
                        .border(0.8.dp, Color(0x8800E5FF), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF00B4D8))
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0x5500E5FF))
                )
            }

            Spacer(modifier = Modifier.width(22.dp))

            // Parafuso usinado direito
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF6B7B8F))
                    .border(0.8.dp, Color(0xFF2A3442), CircleShape)
            )
        }
    }
}
