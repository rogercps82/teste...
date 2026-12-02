package com.example.ui.charts

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.components.Autovex3DMath
import com.example.ui.components.drawMachinedRecessedCavity
import com.example.ui.components.drawOpticalLiquidGlassPanel
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Item detalhado exibido dentro do painel de telemetria interativo [CrystalGlassInspectorPanel].
 */
data class CrystalInspectorMetric(
    val label: String,
    val value: String,
    val accentColor: Color? = null
)

/**
 * Painel translúcido Dark Liquid Glass unificado para leitura de valores selecionados
 * por toque ou arrasto em qualquer gráfico do sistema Crystal Analytics 3D.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrystalGlassInspectorPanel(
    title: String,
    primaryValue: String,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    subtitle: String = "",
    metrics: List<CrystalInspectorMetric> = emptyList(),
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val highlight = Autovex3DMath.lighten(accentColor, 0.36f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .drawBehind {
                val cutPx = 8.dp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.28f)
                drawOpticalLiquidGlassPanel(
                    topLeft = Offset.Zero,
                    glassSize = size,
                    cornerRadius = CornerRadius(cutPx, cutPx),
                    accentColor = accentColor,
                    drawDropShadow = true,
                    bottomCyanGlowAlpha = 0.28f,
                    cutCornerPx = cutPx,
                    hasRivets = false,
                    accentPerimeterGlow = true
                )
            }
            .clip(CutCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0A0E14))
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(listOf(Color(0xFFE6F0FA), Color(0xFF3E4A58))),
                                shape = CircleShape
                            )
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(highlight)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF2F6FB),
                                fontSize = 11.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    color = Color(0xFFC4D0DD)
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = primaryValue,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OxaniumFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        fontSize = 12.5.sp
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (metrics.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    metrics.forEach { metric ->
                        val chipAccent = metric.accentColor ?: accentColor
                        Row(
                            modifier = Modifier
                                .clip(CutCornerShape(4.dp))
                                .drawBehind {
                                    drawMachinedRecessedCavity(
                                        cutPx = 4.dp.toPx(),
                                        accentColor = chipAccent,
                                        isFocused = false,
                                        accentIntensity = 0.45f
                                    )
                                }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(chipAccent)
                            )
                            Text(
                                text = "${metric.label}: ${metric.value}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AutovexColors.TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class CrystalGaugeStyle {
    CIRCULAR,
    SEMICIRCULAR
}

/**
 * Indicador circular ou semicircular cristalino em camadas translúcidas.
 * Deve receber exclusivamente uma fração real válida (`0f..1f`) baseada em escala
 * ou percentual comprovado — nunca metas artificiais.
 */
@Composable
fun CrystalRadialGauge(
    fraction: Float,
    displayValue: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String = "",
    subtitle: String = "",
    style: CrystalGaugeStyle = CrystalGaugeStyle.SEMICIRCULAR,
    accentColor: Color = LocalFuelVisualTheme.current.primary,
    size: Dp = 116.dp,
    strokeWidth: Dp = 9.dp,
    testTag: String? = null
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val motionEnabled = LocalMotionEnabled.current
    val safeFraction = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = safeFraction,
        animationSpec = if (motionEnabled) tween(durationMillis = 780, easing = FastOutSlowInEasing) else snap(),
        label = "crystal_radial_gauge"
    )

    val startAngle = if (style == CrystalGaugeStyle.SEMICIRCULAR) 180f else 135f
    val maxSweep = if (style == CrystalGaugeStyle.SEMICIRCULAR) 180f else 270f
    val containerHeight = if (style == CrystalGaugeStyle.SEMICIRCULAR) size * 0.72f else size
    val highlight = Autovex3DMath.lighten(accentColor, 0.44f)
    val deep = Autovex3DMath.darken(accentColor, 0.36f)

    Box(
        modifier = modifier
            .width(size)
            .height(containerHeight)
            .semantics {
                contentDescription = "$label: $displayValue ${unit.trim()}".trim()
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = if (style == CrystalGaugeStyle.SEMICIRCULAR) Alignment.BottomCenter else Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .width(size)
                .height(containerHeight)
        ) {
            val strokePx = strokeWidth.toPx()
            val pad = strokePx * 0.75f + 3.dp.toPx()
            val arcDiameter = (this.size.width - pad * 2f).coerceAtLeast(16f)
            val arcLeft = (this.size.width - arcDiameter) / 2f
            val arcTop = if (style == CrystalGaugeStyle.SEMICIRCULAR) {
                (this.size.height - arcDiameter * 0.56f).coerceAtLeast(pad * 0.6f)
            } else {
                (this.size.height - arcDiameter) / 2f
            }
            val arcSize = Size(arcDiameter, arcDiameter)
            val center = Offset(arcLeft + arcDiameter / 2f, arcTop + arcDiameter / 2f)

            // 0. Leito circular/semicircular rebaixado em aço escovado escuro de instrumento automotivo
            val dialR = (arcDiameter / 2f + strokePx * 0.62f).coerceAtMost(minOf(this.size.width, this.size.height) * 0.96f)
            if (style == CrystalGaugeStyle.CIRCULAR) {
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF04060A), Color(0xFF0C121B), Color(0xFF161F2B)),
                        start = Offset(center.x - dialR, center.y - dialR),
                        end = Offset(center.x + dialR, center.y + dialR)
                    ),
                    radius = dialR,
                    center = center
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xCC020305), Color(0x665B6C7E), Color(0xB8AEBFD2)),
                        start = Offset(center.x - dialR, center.y - dialR),
                        end = Offset(center.x + dialR, center.y + dialR)
                    ),
                    radius = dialR,
                    center = center,
                    style = Stroke(width = 1.15.dp.toPx())
                )
            } else {
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF05080D), Color(0xFF0E1520)),
                        startY = arcTop - strokePx * 0.5f,
                        endY = center.y + 4.dp.toPx()
                    ),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(center.x - dialR, center.y - dialR),
                    size = Size(dialR * 2f, dialR * 2f)
                )
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xCC020305), Color(0x665B6C7E), Color(0xB8AEBFD2)),
                        start = Offset(center.x - dialR, center.y - dialR),
                        end = Offset(center.x + dialR, center.y)
                    ),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(center.x - dialR, center.y - dialR),
                    size = Size(dialR * 2f, dialR * 2f),
                    style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 1. Sombra suave de profundidade sob o trilho usinado
            drawArc(
                color = Color.Black.copy(alpha = 0.58f),
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = Offset(arcLeft + 1.dp.toPx(), arcTop + 2.dp.toPx()),
                size = arcSize,
                style = Stroke(width = strokePx + 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // 2. Trilho rebaixado em grafite escuro usinado
            drawArc(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF05080C),
                        Color(0xFF0E141E)
                    )
                ),
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = Offset(arcLeft, arcTop),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Contorno metálico chanfrado fino no trilho
            drawArc(
                brush = Brush.linearGradient(
                    listOf(
                        Color(0x9AC8D6E6),
                        accentColor.copy(alpha = 0.30f),
                        Color(0xFF283240)
                    )
                ),
                startAngle = startAngle,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = Offset(arcLeft - strokePx * 0.45f, arcTop - strokePx * 0.45f),
                size = Size(arcDiameter + strokePx * 0.9f, arcDiameter + strokePx * 0.9f),
                style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
            )

            // Marcações técnicas de alta legibilidade de instrumento automotivo
            val tickCount = if (style == CrystalGaugeStyle.SEMICIRCULAR) 10 else 12
            val innerTickR = arcDiameter / 2f - strokePx * 0.72f
            for (i in 0..tickCount) {
                val deg = startAngle + (maxSweep * i / tickCount)
                val rad = deg * PI / 180.0
                val isMajor = i == 0 || i == tickCount || i % 2 == 0
                val tickLen = if (isMajor) 3.6.dp.toPx() else 2.0.dp.toPx()
                val sx = center.x + (innerTickR * cos(rad)).toFloat()
                val sy = center.y + (innerTickR * sin(rad)).toFloat()
                val ex = center.x + ((innerTickR - tickLen) * cos(rad)).toFloat()
                val ey = center.y + ((innerTickR - tickLen) * sin(rad)).toFloat()
                drawLine(
                    color = if (isMajor) Color(0x8AE2ECF8) else accentColor.copy(alpha = 0.34f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (isMajor) 1.15.dp.toPx() else 0.75.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Arco metálico luminoso proporcional ao valor real
            val sweep = maxSweep * animatedFraction
            if (sweep > 0.4f) {
                // Iluminação difusa contida (sem neon exagerado)
                drawArc(
                    color = accentColor.copy(alpha = 0.14f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcLeft, arcTop),
                    size = arcSize,
                    style = Stroke(width = strokePx + 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Corpo do arco metálico anodizado
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(deep, accentColor, highlight),
                        start = Offset(arcLeft, arcTop + arcDiameter * 0.6f),
                        end = Offset(arcLeft + arcDiameter, arcTop)
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcLeft, arcTop),
                    size = arcSize,
                    style = Stroke(width = strokePx * 0.84f, cap = StrokeCap.Round)
                )

                // Filete especular fino ao longo do arco
                drawArc(
                    color = Color.White.copy(alpha = 0.56f),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(arcLeft + strokePx * 0.14f, arcTop + strokePx * 0.14f),
                    size = Size(arcDiameter - strokePx * 0.28f, arcDiameter - strokePx * 0.28f),
                    style = Stroke(width = (strokePx * 0.15f).coerceIn(0.85.dp.toPx(), 1.5.dp.toPx()), cap = StrokeCap.Round)
                )

                // Marcador metálico iluminado na ponta do arco
                val endRad = (startAngle + sweep) * PI / 180.0
                val tipX = center.x + ((arcDiameter / 2f) * cos(endRad)).toFloat()
                val tipY = center.y + ((arcDiameter / 2f) * sin(endRad)).toFloat()
                drawCrystalMeasurementNode(
                    center = Offset(tipX, tipY),
                    accentColor = accentColor,
                    radius = (strokePx * 0.34f).coerceIn(2.4.dp.toPx(), 3.8.dp.toPx()),
                    isHighlighted = false,
                    isLatest = true
                )
            }
        }

        Column(
            modifier = Modifier.padding(
                start = 6.dp,
                end = 6.dp,
                bottom = if (style == CrystalGaugeStyle.SEMICIRCULAR) 2.dp else 0.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (displayValue.length >= 7) 11.5.sp else 13.5.sp,
                    color = Color.White
                ),
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
            if (unit.isNotBlank()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OxaniumFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp,
                        color = highlight
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFCCD8E6)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        color = Color(0xFF9EB0C4)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Polaridade analítica da métrica para interpretação correta da tendência comparativa.
 */
enum class MetricPolarity {
    /** Maior é melhor (ex.: consumo em km/L, autonomia). */
    HIGHER_IS_BETTER,

    /** Menor é melhor (ex.: custo por km, preço médio/L, gasto operacional). */
    LOWER_IS_BETTER,

    /** Métrica descritiva/volumétrica sem julgamento automático (ex.: km rodados, litros). */
    NEUTRAL
}

enum class CrystalTrendAssessment {
    IMPROVED,
    WORSENED,
    NEUTRAL,
    UNAVAILABLE
}

data class CrystalComparisonResult(
    val absoluteDelta: Double?,
    val percentDelta: Double?,
    val assessment: CrystalTrendAssessment
)

object CrystalComparisonMetrics {
    private const val EPSILON = 1e-6

    /**
     * Calcula variação absoluta, percentual matematicamente válida e avaliação de tendência
     * considerando a polaridade da métrica. Nunca inventa baseline nem força divisão por zero.
     */
    fun compute(
        currentValue: Double?,
        baselineValue: Double?,
        polarity: MetricPolarity
    ): CrystalComparisonResult {
        if (currentValue == null || baselineValue == null ||
            !currentValue.isFinite() || !baselineValue.isFinite()
        ) {
            return CrystalComparisonResult(
                absoluteDelta = null,
                percentDelta = null,
                assessment = CrystalTrendAssessment.UNAVAILABLE
            )
        }

        val absDelta = currentValue - baselineValue
        val pctDelta = if (abs(baselineValue) > EPSILON) {
            (absDelta / abs(baselineValue)) * 100.0
        } else {
            null
        }

        val assessment = when {
            abs(absDelta) <= EPSILON -> CrystalTrendAssessment.NEUTRAL
            polarity == MetricPolarity.NEUTRAL -> CrystalTrendAssessment.NEUTRAL
            polarity == MetricPolarity.HIGHER_IS_BETTER -> {
                if (absDelta > 0.0) CrystalTrendAssessment.IMPROVED else CrystalTrendAssessment.WORSENED
            }
            else -> {
                if (absDelta < 0.0) CrystalTrendAssessment.IMPROVED else CrystalTrendAssessment.WORSENED
            }
        }

        return CrystalComparisonResult(
            absoluteDelta = absDelta,
            percentDelta = pctDelta,
            assessment = assessment
        )
    }
}

/**
 * Comparador inteligente entre períodos com barras cristalinas proporcionais,
 * diferença absoluta exata, percentual matematicamente válido e indicador de tendência
 * sensível à polaridade da métrica.
 */
@Composable
fun CrystalPeriodComparisonCard(
    metricTitle: String,
    periodALabel: String,
    periodBLabel: String,
    valueA: Double?,
    valueB: Double?,
    polarity: MetricPolarity,
    valueFormatter: (Double) -> String,
    deltaAbsFormatter: (Double) -> String = { delta ->
        val sign = if (delta > 0.0) "+" else ""
        "$sign${valueFormatter(delta)}"
    },
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val result = CrystalComparisonMetrics.compute(
        currentValue = valueA,
        baselineValue = valueB,
        polarity = polarity
    )

    val semanticColor = when (result.assessment) {
        CrystalTrendAssessment.IMPROVED -> StatusGreen
        CrystalTrendAssessment.WORSENED -> Color(0xFFFF6B5E)
        CrystalTrendAssessment.NEUTRAL -> fuelTheme.highlight
        CrystalTrendAssessment.UNAVAILABLE -> AutovexColors.TextMuted
    }
    val trendIcon = when {
        result.absoluteDelta == null || abs(result.absoluteDelta) <= 1e-6 -> Icons.AutoMirrored.Filled.TrendingFlat
        result.absoluteDelta > 0.0 -> Icons.AutoMirrored.Filled.TrendingUp
        else -> Icons.AutoMirrored.Filled.TrendingDown
    }
    val trendLabel = when (result.assessment) {
        CrystalTrendAssessment.IMPROVED -> "MELHORA"
        CrystalTrendAssessment.WORSENED -> "PIORA"
        CrystalTrendAssessment.NEUTRAL -> "NEUTRO"
        CrystalTrendAssessment.UNAVAILABLE -> "SEM BASE"
    }

    val maxScale = maxOf(abs(valueA ?: 0.0), abs(valueB ?: 0.0))
    val hasBarScale = valueA != null && valueB != null && maxScale > 1e-6

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(CutCornerShape(8.dp))
            .drawBehind {
                drawMachinedRecessedCavity(
                    cutPx = 8.dp.toPx(),
                    accentColor = semanticColor,
                    isFocused = false,
                    accentIntensity = 0.35f
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metricTitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = AutovexColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .clip(CutCornerShape(4.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 4.dp.toPx(),
                                accentColor = semanticColor,
                                isFocused = true,
                                accentIntensity = 0.68f
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 2.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = trendIcon,
                        contentDescription = trendLabel,
                        tint = semanticColor,
                        modifier = Modifier.size(13.dp)
                    )
                    val pctText = result.percentDelta?.let { pct ->
                        val sign = if (pct >= 0.0) "+" else ""
                        "$sign${Formatters.formatNumber(pct, 1)}%"
                    } ?: trendLabel
                    Text(
                        text = pctText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = Color.White
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (hasBarScale) {
                val fracA = (abs(valueA!!) / maxScale).toFloat().coerceIn(0.06f, 1f)
                val fracB = (abs(valueB!!) / maxScale).toFloat().coerceIn(0.06f, 1f)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "A • $periodALabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.2.sp,
                                color = AutovexColors.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = valueFormatter(valueA),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = Color.White
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    AutovexCinematicHorizontalBar(
                        fraction = fracA,
                        color = fuelTheme.primary,
                        index = 0,
                        totalCount = 2,
                        revealKey = "${metricTitle}_A:$valueA",
                        isHighlighted = true,
                        height = 8.dp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "B • $periodBLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.2.sp,
                                color = AutovexColors.TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = valueFormatter(valueB),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = AutovexColors.TextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    AutovexCinematicHorizontalBar(
                        fraction = fracB,
                        color = fuelTheme.secondary.copy(alpha = 0.76f),
                        index = 1,
                        totalCount = 2,
                        revealKey = "${metricTitle}_B:$valueB",
                        isHighlighted = false,
                        height = 7.dp
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "A ($periodALabel): ${valueA?.let(valueFormatter) ?: "--"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = AutovexColors.TextPrimary)
                    )
                    Text(
                        text = "B ($periodBLabel): ${valueB?.let(valueFormatter) ?: "--"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = AutovexColors.TextSecondary)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                    Text(
                        text = if (result.absoluteDelta != null) {
                            "Diferença: ${deltaAbsFormatter(result.absoluteDelta)}"
                        } else {
                            "Base insuficiente em um dos períodos"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontSize = 9.5.sp,
                            color = Color(0xFFC4D0DD)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = trendLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = semanticColor
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
