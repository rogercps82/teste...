package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.OpeningEfficiencyGaugeState
import com.example.domain.model.OpeningFuelVisualTheme
import com.example.ui.components.gauge.ConsumptionClassificationBand
import com.example.ui.components.gauge.SportGaugeConstants
import com.example.ui.components.gauge.SportGaugeLighting
import com.example.ui.components.gauge.SportGaugeMath
import com.example.ui.components.gauge.SportPremiumGaugeBaseCanvas
import com.example.ui.components.gauge.SportPremiumGaugeNeedleOverlayCanvas
import com.example.ui.components.gauge.rememberSportGaugeAnimationController
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Card principal Sport Premium 3D do velocímetro de média de consumo (0 a 30 km/L).
 *
 * Estrutura visual e comportamental:
 * - Acabamento Sport Dark Brushed Steel + Fibra de Carbono 3D (iniciando na base de carbono).
 * - Escala fixa obrigatória de 0 a 30 km/L com marcos principais (0, 5, 10, 15, 20, 25, 30)
 *   e subdivisões uniformes de 1 km/L e 0,5 km/L.
 * - Ponteiro Sport Vermelho 3D com iluminação LED na extremidade e eixo metálico central.
 * - Display circular digital central com contagem tipo cronômetro e 4 marcadores LED coloridos
 *   de classificação (Vermelho 0–5, Laranja >5–10, Verde >10–15, Azul >15–30 km/L).
 * - Controlador único coordenado pela visibilidade real no scroll ([isVisibleInViewport]),
 *   sem timers permanentes e sem loops infinitos.
 */
@Composable
fun FuelEfficiencySpeedometerCard(
    gaugeState: OpeningEfficiencyGaugeState,
    fuelTheme: AnimatedFuelVisualTheme = LocalFuelVisualTheme.current,
    isLoading: Boolean = false,
    isVisibleInViewport: Boolean = true,
    onAnimationRunCountChanged: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val realAverageKmL: Double? = when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.kmPerLiter
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.lastCycleKmPerLiter
        is OpeningEfficiencyGaugeState.InsufficientData -> null
    }

    val motionEnabled = LocalMotionEnabled.current
    val controller = rememberSportGaugeAnimationController(
        realAverageKmL = realAverageKmL,
        isLoading = isLoading,
        isVisibleInViewport = isVisibleInViewport,
        motionEnabled = motionEnabled
    )

    onAnimationRunCountChanged?.invoke(controller.animationRunCount)

    val badgeLabel: String
    val ledColor: Color
    val originHeadline: String
    val originDetail: String
    val subtitleFuelLabel: String

    when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> {
            badgeLabel = "MEDIÇÃO VÁLIDA"
            ledColor = StatusGreen
            subtitleFuelLabel = "${gaugeState.fuelName.uppercase()} • ESCALA 0–${SportGaugeConstants.MAX_KML.toInt()} KM/L"
            originHeadline = "Ciclo #${gaugeState.cycleNumber} concluído • ${gaugeState.fuelName}"
            originDetail = "Apuração real entre tanques cheios: " +
                "${Formatters.formatNumber(gaugeState.distanceKm, 0)} km percorridos com " +
                "${Formatters.formatLiters(gaugeState.totalLiters)}."
        }

        is OpeningEfficiencyGaugeState.OngoingMeasurement -> {
            badgeLabel = "REFERÊNCIA ATIVA"
            ledColor = fuelTheme.highlight
            subtitleFuelLabel = "${gaugeState.fuelName.uppercase()} • ESCALA 0–${SportGaugeConstants.MAX_KML.toInt()} KM/L"
            originHeadline = "Ciclo atual em andamento • Último ciclo válido (#${gaugeState.referenceCycleNumber})"
            originDetail = "Exibindo a eficiência apurada do último ciclo completo de ${gaugeState.fuelName} " +
                "(${Formatters.formatNumber(gaugeState.referenceDistanceKm, 0)} km / " +
                "${Formatters.formatLiters(gaugeState.referenceTotalLiters)}). O ciclo aberto de " +
                "${gaugeState.activeFuelName} será apurado ao completar o tanque cheio."
        }

        is OpeningEfficiencyGaugeState.InsufficientData -> {
            badgeLabel = "STANDBY"
            ledColor = TextMuted
            subtitleFuelLabel = "SPORT HYBRID PERFORMANCE • ESCALA 0–${SportGaugeConstants.MAX_KML.toInt()} KM/L"
            originHeadline = gaugeState.reasonLabel
            originDetail = gaugeState.detail
        }
    }

    val isActiveMeasurement = gaugeState !is OpeningEfficiencyGaugeState.InsufficientData
    val cardAccent = if (isActiveMeasurement) fuelTheme.primary else fuelTheme.secondary
    val isNeutralFuel = fuelTheme.source.themeKey == OpeningFuelVisualTheme.NEUTRAL &&
        fuelTheme.source.canonicalName == "Combustível"
    val fuelLighting = SportGaugeLighting.resolveFuelLighting(
        primary = fuelTheme.primary,
        highlight = fuelTheme.highlight,
        isNeutralStandby = isNeutralFuel
    )
    val activeBand = controller.activeClassificationBandState.value
    val settledAverage = realAverageKmL?.takeIf { it.isFinite() && it >= 0.0 }?.let { SportGaugeMath.roundToTenths(it) }

    val accessibilityDescription = if (settledAverage != null) {
        "Eficiência atual: ${Formatters.formatNumber(settledAverage, 1)} quilômetros por litro. " +
            "${SportGaugeMath.classifyConsumption(settledAverage).label}. $originHeadline"
    } else {
        "Eficiência atual indisponível. $originHeadline"
    }

    Autovex3DTile(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibilityDescription }
            .testTag("smart_opening_efficiency_speedometer"),
        cutCornerSize = 14.dp,
        extrudeX = 6.dp,
        extrudeY = 7.dp,
        accentColor = cardAccent,
        hasWarmBottomGlow = true,
        contentPadding = 16.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Cabeçalho industrial Sport Dark Brushed Steel + badge de status telemétrico
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF2B3442), Color(0xFF10151D))
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xCCE8F2FC),
                                        cardAccent.copy(alpha = 0.72f),
                                        Color(0xFF1E2530)
                                    )
                                ),
                                shape = CutCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = Color(0xFFE6F0FA),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "EFICIÊNCIA ATUAL",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 1.15.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleFuelLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.65.sp,
                                color = if (isActiveMeasurement) {
                                    fuelTheme.highlight.copy(alpha = 0.88f)
                                } else {
                                    TextSecondary
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = if (isActiveMeasurement) cardAccent else TextMuted,
                                isFocused = isActiveMeasurement,
                                accentIntensity = if (isActiveMeasurement) 0.75f else 0.25f
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(ledColor)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.5.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("speedometer_efficiency_status")
                        )
                    }
                }
            }

            // 2. Instrumento Circular Sport Premium 3D (Fibra de Carbono -> Aço Escovado -> Escala 0..30 -> Display Central + 4 Marcadores LED)
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val dialSize = minOf(maxWidth, 336.dp).coerceAtLeast(260.dp)
                val valueFontSp = if (dialSize >= 300.dp) 21.sp else 18.sp
                val unitFontSp = if (dialSize >= 300.dp) 9.sp else 8.sp
                val classFontSp = if (dialSize >= 300.dp) 8.2.sp else 7.4.sp

                Box(
                    modifier = Modifier
                        .size(dialSize)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    // Camada 1 — Base Física + Escala 3D Metálica + Arco Luminoso + Precision HUD + 4 Marcadores LED
                    SportPremiumGaugeBaseCanvas(
                        controller = controller,
                        fuelLighting = fuelLighting,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("speedometer_dial_canvas")
                    )

                    // Camada 2 — Ponteiro Sport Vermelho 3D + Eixo Central Metálico no centro geométrico exato
                    // Posicionada sob as janelas OLED do visor para que a haste nunca encubra os dígitos durante a varredura
                    SportPremiumGaugeNeedleOverlayCanvas(
                        controller = controller,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Camada 3A — Região Superior do Visor Central: Estado de Classificação discreto (ancorado acima do eixo metálico)
                    val isStandbyBand = activeBand == ConsumptionClassificationBand.NO_MEASUREMENT
                    val statusFrameAccent = if (isStandbyBand) {
                        Color(0xFF425468)
                    } else {
                        controller.markerPrimaryColorState.value
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(dialSize * 0.5f)
                            .padding(bottom = dialSize * 0.045f),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = (0.18f + 0.82f * controller.displayWakeProgress).coerceIn(0f, 1f)
                                }
                                .clip(CutCornerShape(4.dp))
                                .background(Color(0xD807101C))
                                .border(
                                    width = 0.65.dp,
                                    color = statusFrameAccent.copy(alpha = if (isStandbyBand) 0.45f else 0.70f),
                                    shape = CutCornerShape(4.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = activeBand.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = classFontSp,
                                    lineHeight = classFontSp * 1.0f,
                                    letterSpacing = 1.05.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    color = if (isStandbyBand) {
                                        TextMuted
                                    } else {
                                        controller.markerGlowColorState.value
                                    }
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("speedometer_classification_badge")
                            )
                        }
                    }

                    // Camada 3B — Região Inferior do Visor Central: Consumo Digital em Destaque + Unidade km/L (ancorado abaixo do eixo metálico)
                    val digitalValueText = controller.formattedDigitalValueState.value
                    val readoutBorderBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x6600C8FF),
                            if (isStandbyBand) Color(0x405A6D82) else controller.markerGlowColorState.value.copy(alpha = 0.55f),
                            Color(0x400A1422)
                        )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(dialSize * 0.5f)
                            .padding(top = dialSize * 0.038f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = (0.14f + 0.86f * controller.displayWakeProgress).coerceIn(0f, 1f)
                                }
                                .clip(CutCornerShape(6.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xE6081220), Color(0xEE040911))
                                    )
                                )
                                .border(
                                    width = 0.75.dp,
                                    brush = readoutBorderBrush,
                                    shape = CutCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = digitalValueText,
                                style = AutovexNumericTypography.odometerHero.copy(
                                    fontFamily = OxaniumFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = valueFontSp,
                                    lineHeight = valueFontSp * 0.96f,
                                    letterSpacing = 0.7.sp,
                                    fontFeatureSettings = "tnum",
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    color = if (isActiveMeasurement) Color(0xFFFFFFFF) else Color(0xFF97A7BA)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("speedometer_efficiency_value")
                            )
                            Text(
                                text = "km/L",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = unitFontSp,
                                    lineHeight = unitFontSp * 0.96f,
                                    letterSpacing = 0.95.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    color = if (isActiveMeasurement) Color(0xFFA8ECFF) else Color(0xFF839BB2)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("speedometer_efficiency_unit")
                            )
                        }
                    }
                }
            }

            // 3. Faixa discreta de classificação dos 4 marcadores + origem real da apuração
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("speedometer_efficiency_origin"),
                cutCornerSize = 6.dp,
                accentColor = if (activeBand == ConsumptionClassificationBand.NO_MEASUREMENT) {
                    cardAccent
                } else {
                    controller.markerPrimaryColorState.value
                },
                hasAccentSeam = isActiveMeasurement,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = originHeadline,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                letterSpacing = 0.1.sp,
                                color = if (isActiveMeasurement) fuelTheme.highlight else TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        if (activeBand != ConsumptionClassificationBand.NO_MEASUREMENT) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(controller.markerPrimaryColorState.value)
                                )
                                Text(
                                    text = activeBand.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = controller.markerGlowColorState.value
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("speedometer_classification_full_label")
                                )
                            }
                        }
                    }
                    Text(
                        text = originDetail,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.1.sp,
                            color = TextSecondary
                        )
                    )
                }
            }
        }
    }
}
