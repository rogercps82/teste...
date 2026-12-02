package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.util.Formatters
import com.example.domain.model.OpeningEfficiencyGaugeState
import com.example.ui.animations.rememberAnimatedCounterText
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DIAL_START_ANGLE_DEG = 150f
private const val DIAL_SWEEP_ANGLE_DEG = 240f

/**
 * Instrumento automotivo de eficiência atual em km/L inspirado em velocímetro esportivo analógico-digital.
 * Renderizado sobre placa metálica Sport Dark Brushed Steel opaca, com ponteiro metálico 3D animado,
 * escala linear graduada adaptativa, janela digital em Oxanium e leitura informativa em Inter (400/500/600).
 */
@Composable
fun FuelEfficiencySpeedometerCard(
    gaugeState: OpeningEfficiencyGaugeState,
    fuelTheme: AnimatedFuelVisualTheme = LocalFuelVisualTheme.current,
    modifier: Modifier = Modifier
) {
    val displayedKmL: Double? = when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.kmPerLiter
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.lastCycleKmPerLiter
        is OpeningEfficiencyGaugeState.InsufficientData -> null
    }

    val scaleMaxKmL = gaugeState.scaleMaxKmL.coerceAtLeast(20.0)
    val targetFraction = if (displayedKmL != null && displayedKmL.isFinite() && displayedKmL > 0.0) {
        (displayedKmL / scaleMaxKmL).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    val motionEnabled = LocalMotionEnabled.current
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (motionEnabled) {
            tween(durationMillis = 820, easing = FastOutSlowInEasing)
        } else {
            snap()
        },
        label = "efficiency_speedometer_needle"
    )

    val animatedValueText = rememberAnimatedCounterText(
        targetValue = displayedKmL,
        nullFallback = "--,-",
        durationMs = 750
    ) { Formatters.formatNumber(it, 1) }

    val badgeLabel: String
    val ledColor: Color
    val originHeadline: String
    val originDetail: String

    when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> {
            badgeLabel = "MEDIÇÃO VÁLIDA"
            ledColor = StatusGreen
            originHeadline = "Ciclo #${gaugeState.cycleNumber} concluído • ${gaugeState.fuelName}"
            originDetail = "Apuração real entre tanques cheios: " +
                "${Formatters.formatNumber(gaugeState.distanceKm, 0)} km percorridos com " +
                "${Formatters.formatLiters(gaugeState.totalLiters)}."
        }

        is OpeningEfficiencyGaugeState.OngoingMeasurement -> {
            badgeLabel = "REFERÊNCIA ATIVA"
            ledColor = fuelTheme.highlight
            originHeadline = "Ciclo atual em andamento • Último ciclo válido (#${gaugeState.referenceCycleNumber})"
            originDetail = "Exibindo a eficiência apurada do último ciclo completo de ${gaugeState.fuelName} " +
                "(${Formatters.formatNumber(gaugeState.referenceDistanceKm, 0)} km / " +
                "${Formatters.formatLiters(gaugeState.referenceTotalLiters)}). O ciclo aberto de " +
                "${gaugeState.activeFuelName} será apurado ao completar o tanque cheio."
        }

        is OpeningEfficiencyGaugeState.InsufficientData -> {
            badgeLabel = "STANDBY"
            ledColor = TextMuted
            originHeadline = gaugeState.reasonLabel
            originDetail = gaugeState.detail
        }
    }

    val cardAccent = if (gaugeState is OpeningEfficiencyGaugeState.InsufficientData) {
        fuelTheme.secondary
    } else {
        fuelTheme.primary
    }

    val accessibilityDescription = if (displayedKmL != null) {
        "Eficiência atual: $animatedValueText quilômetros por litro. $originHeadline"
    } else {
        "Eficiência atual indisponível. $originHeadline"
    }

    Autovex3DTile(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibilityDescription }
            .testTag("smart_opening_efficiency_speedometer"),
        cutCornerSize = 12.dp,
        extrudeX = 5.dp,
        extrudeY = 6.dp,
        accentColor = cardAccent,
        hasWarmBottomGlow = true,
        contentPadding = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cabeçalho metálico do instrumento
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = null,
                        tint = fuelTheme.highlight,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "EFICIÊNCIA ATUAL",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.8.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = if (gaugeState is OpeningEfficiencyGaugeState.InsufficientData) {
                                    TextMuted
                                } else {
                                    cardAccent
                                },
                                isFocused = gaugeState !is OpeningEfficiencyGaugeState.InsufficientData,
                                accentIntensity = if (gaugeState is OpeningEfficiencyGaugeState.InsufficientData) 0.25f else 0.72f
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                                letterSpacing = 0.45.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("speedometer_efficiency_status")
                        )
                    }
                }
            }

            // Mostrador analógico-digital de eficiência (Canvas automotivo + cluster digital inferior)
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val dialWidth = minOf(maxWidth, 276.dp)
                val dialHeight = (dialWidth * 0.88f).coerceAtLeast(210.dp)

                Box(
                    modifier = Modifier
                        .width(dialWidth)
                        .height(dialHeight),
                    contentAlignment = Alignment.Center
                ) {
                    AutomotiveEfficiencyDialCanvas(
                        animatedFraction = animatedFraction,
                        scaleMaxKmL = scaleMaxKmL,
                        hasMeasurement = displayedKmL != null,
                        accentPrimary = fuelTheme.primary,
                        accentHighlight = fuelTheme.highlight,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("speedometer_dial_canvas")
                    )

                    // Janela digital inferior em baixo-relevo na abertura de 120° do mostrador
                    AutovexInsetField(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                            .widthIn(min = 124.dp, max = 164.dp),
                        cutCornerSize = 7.dp,
                        accentColor = cardAccent,
                        hasAccentSeam = displayedKmL != null,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = animatedValueText,
                                style = AutovexNumericTypography.odometerHero.copy(
                                    fontFamily = OxaniumFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 25.sp,
                                    lineHeight = 28.sp,
                                    letterSpacing = 0.7.sp,
                                    fontFeatureSettings = "tnum",
                                    color = if (displayedKmL != null) TextPrimary else TextMuted
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.testTag("speedometer_efficiency_value")
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "km/L",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.5.sp,
                                    color = if (displayedKmL != null) fuelTheme.highlight else TextSecondary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .testTag("speedometer_efficiency_unit")
                            )
                        }
                    }
                }
            }

            // Cavidade informativa inferior em Inter (400 / 500 / 600) com origem inequívoca da medição
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("speedometer_efficiency_origin"),
                cutCornerSize = 6.dp,
                accentColor = cardAccent,
                hasAccentSeam = displayedKmL != null,
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = originHeadline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.1.sp,
                            color = if (displayedKmL != null) fuelTheme.highlight else TextPrimary
                        )
                    )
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

@Composable
private fun AutomotiveEfficiencyDialCanvas(
    animatedFraction: Float,
    scaleMaxKmL: Double,
    hasMeasurement: Boolean,
    accentPrimary: Color,
    accentHighlight: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scaleTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.oxanium_semibold) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }

    val labelPaint = remember(scaleTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFFDCE6F2).toArgb()
            textAlign = Paint.Align.CENTER
            typeface = scaleTypeface
            isSubpixelText = true
        }
    }

    val needleShadowPath = remember { Path() }
    val needleLightHalfPath = remember { Path() }
    val needleDarkHalfPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 20f || h <= 20f) return@Canvas

        // Posiciona o centro ligeiramente acima da metade para valorizar a faixa aberta inferior
        val dialRadius = minOf(w * 0.455f, h * 0.505f)
        val center = Offset(w * 0.5f, h * 0.515f)
        val bezelWidth = (dialRadius * 0.068f).coerceIn(5.dp.toPx(), 8.5.dp.toPx())

        // 1. Sombra de encaixe da carcaça circular no painel de aço escovado
        drawCircle(
            color = Color(0x88020305),
            radius = dialRadius + bezelWidth * 0.85f,
            center = Offset(center.x + 1.5.dp.toPx(), center.y + 2.5.dp.toPx())
        )

        // 2. Mostrador circular interno em grafite escuro acetinado
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF171E28),
                    0.56f to Color(0xFF0E131B),
                    0.88f to Color(0xFF080B10),
                    1.00f to Color(0xFF040608)
                ),
                center = center,
                radius = dialRadius
            ),
            radius = dialRadius,
            center = center
        )

        // Anéis concêntricos discretos de acabamento usinado no fundo do mostrador
        drawCircle(
            color = Color(0x14DCE6F2),
            radius = dialRadius * 0.78f,
            center = center,
            style = Stroke(width = 0.8.dp.toPx())
        )
        drawCircle(
            color = Color(0x0ECFE0F2),
            radius = dialRadius * 0.47f,
            center = center,
            style = Stroke(width = 0.7.dp.toPx())
        )

        // 3. Aro chanfrado metálico externo (aço escovado em alto contraste)
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFC8D5E4),
                    0.26f to Color(0xFF6B798B),
                    0.58f to Color(0xFF28313D),
                    0.85f to Color(0xFF141922),
                    1.00f to Color(0xFF394554)
                ),
                start = Offset(center.x - dialRadius, center.y - dialRadius),
                end = Offset(center.x + dialRadius, center.y + dialRadius)
            ),
            radius = dialRadius + bezelWidth * 0.35f,
            center = center,
            style = Stroke(width = bezelWidth)
        )

        // Filete especular interno da borda do mostrador
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x99EEF5FC), Color(0x1810141A), Color(0x558FA1B4)),
                start = Offset(center.x - dialRadius, center.y - dialRadius),
                end = Offset(center.x + dialRadius, center.y + dialRadius)
            ),
            radius = dialRadius - 1.dp.toPx(),
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // 4. Trilha do arco de 240° (sulco base + varredura ativa na paleta do combustível)
        val arcRadius = dialRadius * 0.855f
        val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
        val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
        val trackStroke = (dialRadius * 0.042f).coerceIn(3.5.dp.toPx(), 5.5.dp.toPx())

        drawArc(
            color = Color(0xFF18202B),
            startAngle = DIAL_START_ANGLE_DEG,
            sweepAngle = DIAL_SWEEP_ANGLE_DEG,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = trackStroke, cap = StrokeCap.Round)
        )

        val sweepProgress = (DIAL_SWEEP_ANGLE_DEG * animatedFraction).coerceIn(0f, DIAL_SWEEP_ANGLE_DEG)
        if (hasMeasurement && sweepProgress > 0.6f) {
            drawArc(
                color = accentPrimary.copy(alpha = 0.24f),
                startAngle = DIAL_START_ANGLE_DEG,
                sweepAngle = sweepProgress,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = trackStroke * 1.9f, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentPrimary.copy(alpha = 0.86f),
                startAngle = DIAL_START_ANGLE_DEG,
                sweepAngle = sweepProgress,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentHighlight.copy(alpha = 0.90f),
                startAngle = DIAL_START_ANGLE_DEG,
                sweepAngle = sweepProgress,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = (trackStroke * 0.36f).coerceAtLeast(1.2.dp.toPx()), cap = StrokeCap.Round)
            )
        }

        // 5. Graduação linear da escala (0 .. scaleMaxKmL)
        val maxTickInt = scaleMaxKmL.roundToInt().coerceAtLeast(20)
        val minorStep = if (maxTickInt > 35) 2 else 1
        val majorStep = if (maxTickInt > 40) 10 else 5

        val tickOuterR = dialRadius * 0.815f
        val majorInnerR = dialRadius * 0.685f
        val minorInnerR = dialRadius * 0.745f
        val labelRadius = dialRadius * 0.565f

        labelPaint.textSize = (dialRadius * 0.118f).coerceIn(9.5.sp.toPx(), 13.sp.toPx())
        val fontMetrics = labelPaint.fontMetrics
        val labelBaselineOffset = -(fontMetrics.ascent + fontMetrics.descent) * 0.5f

        var stepValue = 0
        while (stepValue <= maxTickInt) {
            val fraction = (stepValue.toFloat() / maxTickInt.toFloat()).coerceIn(0f, 1f)
            val angleDeg = DIAL_START_ANGLE_DEG + DIAL_SWEEP_ANGLE_DEG * fraction
            val rad = Math.toRadians(angleDeg.toDouble())
            val ux = cos(rad).toFloat()
            val uy = sin(rad).toFloat()

            val isMajor = stepValue % majorStep == 0
            val innerR = if (isMajor) majorInnerR else minorInnerR

            drawLine(
                color = if (isMajor) Color(0xFFF0F6FC) else Color(0x789EB0C2),
                start = Offset(center.x + ux * innerR, center.y + uy * innerR),
                end = Offset(center.x + ux * tickOuterR, center.y + uy * tickOuterR),
                strokeWidth = if (isMajor) 2.0.dp.toPx() else 1.05.dp.toPx(),
                cap = StrokeCap.Round
            )

            if (isMajor) {
                val lx = center.x + ux * labelRadius
                val ly = center.y + uy * labelRadius + labelBaselineOffset
                drawContext.canvas.nativeCanvas.drawText(
                    stepValue.toString(),
                    lx,
                    ly,
                    labelPaint
                )
            }
            stepValue += minorStep
        }

        // Pino físico de batente abaixo do marco zero (como velocímetro automotivo real)
        val stopRad = Math.toRadians((DIAL_START_ANGLE_DEG - 7.5f).toDouble())
        val stopCenter = Offset(
            center.x + cos(stopRad).toFloat() * (dialRadius * 0.72f),
            center.y + sin(stopRad).toFloat() * (dialRadius * 0.72f)
        )
        drawCircle(
            color = Color(0xFFB4C2D2),
            radius = 2.0.dp.toPx(),
            center = stopCenter
        )

        // 6. Ponteiro metálico cônico 3D + contrapeso + cubo central usinado
        val needleAngleDeg = DIAL_START_ANGLE_DEG + DIAL_SWEEP_ANGLE_DEG * animatedFraction.coerceIn(0f, 1f)
        val nRad = Math.toRadians(needleAngleDeg.toDouble())
        val ux = cos(nRad).toFloat()
        val uy = sin(nRad).toFloat()
        val px = -uy
        val py = ux

        val tipLen = dialRadius * 0.76f
        val tailLen = dialRadius * 0.16f
        val halfBaseW = (dialRadius * 0.036f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
        val halfTipW = 0.75.dp.toPx()

        val tipCenter = Offset(center.x + ux * tipLen, center.y + uy * tipLen)
        val tailCenter = Offset(center.x - ux * tailLen, center.y - uy * tailLen)
        val tipLeft = Offset(tipCenter.x + px * halfTipW, tipCenter.y + py * halfTipW)
        val tipRight = Offset(tipCenter.x - px * halfTipW, tipCenter.y - py * halfTipW)
        val baseLeft = Offset(tailCenter.x + px * halfBaseW, tailCenter.y + py * halfBaseW)
        val baseRight = Offset(tailCenter.x - px * halfBaseW, tailCenter.y - py * halfBaseW)

        // Sombra direcional do ponteiro sobre o mostrador
        val sx = 1.6.dp.toPx()
        val sy = 2.4.dp.toPx()
        needleShadowPath.reset()
        needleShadowPath.moveTo(baseLeft.x + sx, baseLeft.y + sy)
        needleShadowPath.lineTo(tipLeft.x + sx, tipLeft.y + sy)
        needleShadowPath.lineTo(tipRight.x + sx, tipRight.y + sy)
        needleShadowPath.lineTo(baseRight.x + sx, baseRight.y + sy)
        needleShadowPath.close()
        drawPath(path = needleShadowPath, color = Color(0x96000000))

        // Faceta superior iluminada do ponteiro metálico
        needleLightHalfPath.reset()
        needleLightHalfPath.moveTo(tailCenter.x, tailCenter.y)
        needleLightHalfPath.lineTo(baseLeft.x, baseLeft.y)
        needleLightHalfPath.lineTo(tipLeft.x, tipLeft.y)
        needleLightHalfPath.lineTo(tipCenter.x, tipCenter.y)
        needleLightHalfPath.close()
        drawPath(
            path = needleLightHalfPath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFDCE6F2),
                    0.55f to Color(0xFFF6FAFF),
                    0.85f to if (hasMeasurement) accentHighlight else Color(0xFFD6E0EC),
                    1.00f to if (hasMeasurement) accentHighlight else Color(0xFFC0CCD8)
                ),
                start = tailCenter,
                end = tipCenter
            )
        )

        // Faceta inferior sombreada do ponteiro metálico (volume 3D)
        needleDarkHalfPath.reset()
        needleDarkHalfPath.moveTo(tailCenter.x, tailCenter.y)
        needleDarkHalfPath.lineTo(tipCenter.x, tipCenter.y)
        needleDarkHalfPath.lineTo(tipRight.x, tipRight.y)
        needleDarkHalfPath.lineTo(baseRight.x, baseRight.y)
        needleDarkHalfPath.close()
        drawPath(
            path = needleDarkHalfPath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF43505F),
                    0.62f to Color(0xFF6B7B8E),
                    0.88f to if (hasMeasurement) accentPrimary else Color(0xFF7D8B9B),
                    1.00f to if (hasMeasurement) accentPrimary else Color(0xFF6C7988)
                ),
                start = tailCenter,
                end = tipCenter
            )
        )

        // 7. Cubo central do ponteiro em aço escovado usinado
        val hubOuterR = (dialRadius * 0.118f).coerceIn(9.dp.toPx(), 14.dp.toPx())
        drawCircle(
            color = Color(0xCC020305),
            radius = hubOuterR * 1.15f,
            center = Offset(center.x + 0.6.dp.toPx(), center.y + 1.0.dp.toPx())
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFE6EFF8), Color(0xFF6B798A), Color(0xFF1A2029)),
                start = Offset(center.x - hubOuterR, center.y - hubOuterR),
                end = Offset(center.x + hubOuterR, center.y + hubOuterR)
            ),
            radius = hubOuterR,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF475464),
                    0.55f to Color(0xFF1E2530),
                    1.00f to Color(0xFF0E1218)
                ),
                center = Offset(center.x - hubOuterR * 0.28f, center.y - hubOuterR * 0.28f),
                radius = hubOuterR * 0.9f
            ),
            radius = hubOuterR * 0.72f,
            center = center
        )
        drawCircle(
            color = if (hasMeasurement) accentHighlight.copy(alpha = 0.85f) else Color(0x66D6E2EE),
            radius = hubOuterR * 0.20f,
            center = center
        )
    }
}
