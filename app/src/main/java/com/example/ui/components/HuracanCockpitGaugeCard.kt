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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.example.ui.components.gauge.ConsumptionClassificationBand
import com.example.ui.components.gauge.HuracanEfficiencyClusterCanvas
import com.example.ui.components.gauge.SportGaugeConstants
import com.example.ui.components.gauge.SportGaugeMath
import com.example.features.trips.ClusterNeonOrange
import com.example.ui.components.gauge.rememberSportGaugeAnimationController
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Card principal do velocímetro/eficiência (0 a 30 km/L) com painel digital Huracán TFT Cockpit.
 */
@Composable
fun HuracanCockpitGaugeCard(
    gaugeState: OpeningEfficiencyGaugeState,
    fuelTheme: AnimatedFuelVisualTheme = LocalFuelVisualTheme.current,
    isLoading: Boolean = false,
    isVisibleInViewport: Boolean = true,
    onAnimationRunCountChanged: ((Int) -> Unit)? = null,
    odometerKm: Double? = null,
    estimatedRemainingKm: Double? = null,
    activeFuelLabel: String? = null,
    tankCapacityLiters: Double? = null,
    accumulatedLiters: Double? = null,
    avgSpeedKmh: Double? = null,
    maxSpeedKmh: Double? = null,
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
            ledColor = ClusterNeonOrange
            subtitleFuelLabel = "${gaugeState.fuelName.uppercase()} • ESCALA 0–${SportGaugeConstants.MAX_KML.toInt()} KM/L"
            originHeadline = "Ciclo #${gaugeState.cycleNumber} concluído • ${gaugeState.fuelName}"
            originDetail = "Apuração real entre tanques cheios: " +
                "${Formatters.formatNumber(gaugeState.distanceKm, 0)} km percorridos com " +
                "${Formatters.formatLiters(gaugeState.totalLiters)}."
        }

        is OpeningEfficiencyGaugeState.OngoingMeasurement -> {
            badgeLabel = "REFERÊNCIA ATIVA"
            ledColor = ClusterNeonOrange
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
    val cardAccent = ClusterNeonOrange
    val activeBand = controller.activeClassificationBandState.value
    val settledAverage = realAverageKmL?.takeIf { it.isFinite() && it >= 0.0 }?.let { SportGaugeMath.roundToTenths(it) }
    val resolvedCycleNumber = when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.cycleNumber
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.referenceCycleNumber
        is OpeningEfficiencyGaugeState.InsufficientData -> null
    }
    val resolvedCycleDistanceKm = when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.distanceKm
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.referenceDistanceKm
        is OpeningEfficiencyGaugeState.InsufficientData -> null
    }
    val resolvedCycleTotalLiters = when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.totalLiters
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.referenceTotalLiters
        is OpeningEfficiencyGaugeState.InsufficientData -> null
    }
    val resolvedFuelName = activeFuelLabel ?: when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.fuelName
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.activeFuelName
        is OpeningEfficiencyGaugeState.InsufficientData -> gaugeState.fuelName
    }
    val resolvedFuelFraction: Float? = if (
        tankCapacityLiters != null && tankCapacityLiters > 0.0 &&
        accumulatedLiters != null && accumulatedLiters >= 0.0
    ) {
        (1.0 - (accumulatedLiters / tankCapacityLiters)).toFloat().coerceIn(0.05f, 1f)
    } else {
        null
    }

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
            .testTag("cockpit_huracan_efficiency_speedometer"),
        cutCornerSize = 14.dp,
        extrudeX = 6.dp,
        extrudeY = 7.dp,
        accentColor = cardAccent,
        hasWarmBottomGlow = true,
        contentPadding = 12.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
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
                                color = if (isActiveMeasurement) ClusterNeonOrange else TextSecondary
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

            // 2. Painel digital horizontal fiel ao cockpit Huracán da imagem de referência
            HuracanEfficiencyClusterCanvas(
                controller = controller,
                isActiveMeasurement = isActiveMeasurement,
                cycleNumber = resolvedCycleNumber,
                odometerKm = odometerKm,
                estimatedRemainingKm = estimatedRemainingKm,
                activeFuelLabel = resolvedFuelName,
                fuelFillFraction = resolvedFuelFraction,
                cycleDistanceKm = resolvedCycleDistanceKm,
                cycleTotalLiters = resolvedCycleTotalLiters,
                tankCapacityLiters = tankCapacityLiters,
                efficiencyKmL = realAverageKmL,
                avgSpeedKmh = avgSpeedKmh,
                maxSpeedKmh = maxSpeedKmh,
                modifier = Modifier.fillMaxWidth()
            )

            // 3. Faixa discreta de classificação dos 4 marcadores + origem real da apuração
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("speedometer_efficiency_origin"),
                cutCornerSize = 6.dp,
                accentColor = cardAccent,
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
                                        .background(cardAccent)
                                )
                                Text(
                                    text = activeBand.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = cardAccent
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
