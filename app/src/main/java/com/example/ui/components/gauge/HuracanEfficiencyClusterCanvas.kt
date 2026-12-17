package com.example.ui.components.gauge

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.util.Formatters
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val HuracanObsidianBg = Color(0xFF040609)
private val HuracanWingTintBlue = Color(0xFF14253B)
private val HuracanSilverBright = Color(0xFFE6ECF4)
private val HuracanSilverMid = Color(0xFF8C97A6)
private val HuracanSilverDark = Color(0xFF2B333E)
private val HuracanCorsaRed = Color(0xFFFF3414)
private val HuracanCorsaOrange = Color(0xFFFF6E24)
private val HuracanLcdWhiteTop = Color(0xFFF3F6FA)
private val HuracanLcdWhiteBottom = Color(0xFFC8D2DE)
private val HuracanLcdInk = Color(0xFF141920)
private val HuracanLcdInkMuted = Color(0xFF3E4956)

/**
 * Cluster digital horizontal fiel ao painel esportivo da imagem de referência (Huracán TFT Cockpit):
 * - Moldura trapezoidalchanfrada em aço escovado prateado com botões físicos CHK e 0.0
 * - Fundo preto profundo com malha hexagonal na cúpula superior
 * - Sub-mostradores laterais em asa (Temp. Olio / Press. Olio à esquerda; Benzina / Temp. Acqua à direita)
 * - Arco central segmentado de 0 a 30 km/L com blocos metálicos iluminados, zona vermelha Corsa e ponteiro laranja-vermelho
 * - Indicador central vazado com seletor PRN / 2 3 4 5, badge ESC CORSA e classificação ativa
 * - Placas brancas chanfradas inferiores: odômetro + autonomia + relógio à esquerda; leitura digital principal à direita
 * - Gráfico central inferior de faixa em perspectiva com marcadores 0.0
 */
@Composable
internal fun HuracanEfficiencyClusterCanvas(
    controller: SportGaugeAnimationController,
    odometerKm: Double? = null,
    estimatedRemainingKm: Double? = null,
    activeFuelLabel: String? = null,
    fuelFillFraction: Float? = null,
    cycleDistanceKm: Double? = null,
    cycleTotalLiters: Double? = null,
    tankCapacityLiters: Double? = null,
    efficiencyKmL: Double? = null,
    avgSpeedKmh: Double? = null,
    maxSpeedKmh: Double? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val numeralTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.oxanium_semibold)
                ?: ResourcesCompat.getFont(context, R.font.orbitron_bold)
                ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }
    val hudLabelTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.rajdhani_bold) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }

    val numeralPaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(numeralTypeface, Typeface.BOLD_ITALIC)
            isSubpixelText = true
        }
    }
    val numeralShadowPaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(numeralTypeface, Typeface.BOLD_ITALIC)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            isSubpixelText = true
        }
    }
    val hudMicroPaint = remember(hudLabelTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(hudLabelTypeface, Typeface.BOLD_ITALIC)
            isSubpixelText = true
        }
    }
    val centerGearStrokePaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(numeralTypeface, Typeface.BOLD_ITALIC)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            isSubpixelText = true
        }
    }
    val centerGearFillPaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(numeralTypeface, Typeface.BOLD_ITALIC)
            style = Paint.Style.FILL
            isSubpixelText = true
        }
    }

    val outerPath = remember { Path() }
    val innerPath = remember { Path() }
    val leftWingPath = remember { Path() }
    val rightWingPath = remember { Path() }
    val leftPlatePath = remember { Path() }
    val rightPlatePath = remember { Path() }
    val segmentPath = remember { Path() }
    val nicheInsetPath = remember { Path() }
    val whiteContourPath = remember { Path() }
    val redContourPath = remember { Path() }
    val numeralTextBounds = remember { android.graphics.Rect() }
    val hexPath = remember { Path() }
    val needlePath = remember { Path() }

    val activeBand = controller.activeClassificationBandState.value
    val clockText = remember(controller.formattedDigitalValueState.value) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }
    val odometerText = remember(odometerKm) {
        odometerKm?.takeIf { it.isFinite() && it >= 0.0 }?.let { km ->
            val rounded = km.toLong().coerceAtLeast(0L)
            String.format(Locale.US, "%06d km", rounded)
        } ?: "------ km"
    }
    val rangeText = remember(estimatedRemainingKm) {
        estimatedRemainingKm?.takeIf { it.isFinite() && it >= 0.0 }?.let { rem ->
            "${Formatters.formatNumber(rem, 0)} km"
        } ?: "--- km"
    }
    val leftWingFuelTitle = remember(activeFuelLabel) {
        when {
            activeFuelLabel.isNullOrBlank() -> "Benzina"
            activeFuelLabel.contains("etanol", ignoreCase = true) -> "Etanol"
            activeFuelLabel.contains("diesel", ignoreCase = true) -> "Diesel"
            activeFuelLabel.contains("gnv", ignoreCase = true) -> "GNV"
            else -> "Benzina"
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2.14f)
            .testTag("speedometer_dial_canvas")
    ) {
        val scale = (maxWidth.value / 356f).coerceIn(0.68f, 1.48f)
        val archCenterYRatio = 0.775f
        // Distância real do ciclo; o numeral não representa marcha.
        val centerNumeralText = cycleDistanceKm
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { Formatters.formatNumber(it, 0) }
            ?: "—"

        val leftSubTop = if (cycleDistanceKm != null && cycleTotalLiters != null) {
            "CICLO ${Formatters.formatNumber(cycleDistanceKm, 0)}km"
        } else {
            "CICLO --"
        }
        val leftSubBottom = if (cycleTotalLiters != null) {
            "${Formatters.formatNumber(cycleTotalLiters, 1)} L"
        } else {
            "00.00.00"
        }

        val vMedDisplay = avgSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 }?.let {
            "${Formatters.formatNumber(it, 0)} km/h"
        } ?: "-- km/h"
        val vMaxDisplay = maxSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 }?.let {
            "${Formatters.formatNumber(it, 0)} km/h"
        } ?: "-- km/h"

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 32f || h <= 24f) return@Canvas

            val needleKmL = controller.needleKmL
            val ledPower = controller.ledPower
            val hudWake = controller.hudWakeProgress
            val ignitionPulse = controller.ignitionPulseProgress
            val scaleWake = controller.scaleWakeProgress
            val displayWake = controller.displayWakeProgress
            val fraction = SportGaugeMath.valueToFraction(needleKmL.toDouble())

            val center = Offset(w * 0.50f, h * archCenterYRatio)
            val archOuterR = minOf(w * 0.308f, h * 0.705f)
            val archInnerR = archOuterR * 0.742f
            val archMidR = (archOuterR + archInnerR) * 0.5f
            val archBandW = archOuterR - archInnerR
            // O aro externo acompanha a escala principal; não desce até a região das abas inferiores.
            val startAngleDeg = 194f
            val totalSweepDeg = 152f
            val archFrameStartDeg = startAngleDeg
            val archFrameSweepDeg = totalSweepDeg

            // 1. Forma trapezoidal externa do cockpit Huracán + aro em aço escovado
            buildTrapezoidClusterPath(outerPath, w, h, inset = 0.006f)
            buildTrapezoidClusterPath(innerPath, w, h, inset = 0.022f)

            // Sombra externa sob o painel
            drawPath(
                path = outerPath,
                color = Color(0xCC000000),
                style = Stroke(width = 3.5.dp.toPx())
            )

            // Fundo metálico chanfrado da moldura
            drawPath(
                path = outerPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        HuracanSilverDark,
                        HuracanSilverMid,
                        HuracanSilverBright,
                        HuracanSilverDark,
                        HuracanSilverMid
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Interior escuro + malha hexagonal na cúpula superior
            clipPath(innerPath) {
                // Fundo original do Studio: colmeia 3D, reflexos azul-gelo e estrutura cromada.
                drawRect(color = HuracanObsidianBg)
                drawRect(brush = Brush.horizontalGradient(colorStops = arrayOf(
                    0.00f to HuracanWingTintBlue.copy(alpha = 0.65f),
                    0.14f to HuracanWingTintBlue.copy(alpha = 0.42f),
                    0.26f to Color.Transparent, 0.74f to Color.Transparent,
                    0.86f to HuracanWingTintBlue.copy(alpha = 0.42f),
                    1.00f to HuracanWingTintBlue.copy(alpha = 0.65f)
                )))
                drawCircle(brush = Brush.radialGradient(
                    colors = listOf(Color(0x281D2B3D), Color(0x100E1520), Color.Transparent),
                    center = Offset(center.x, h * 0.56f), radius = archInnerR * 0.95f
                ), center = Offset(center.x, h * 0.56f), radius = archInnerR * 0.95f)
                drawHexagonalCockpitMesh(path = hexPath, w = w, h = h,
                    hexRadius = (8.8f * scale).dp.toPx(), alpha = 0.42f + 0.16f * hudWake)
                val strutBrushLeft = Brush.linearGradient(
                    colors = listOf(HuracanSilverBright.copy(alpha = 0.82f), HuracanSilverMid.copy(alpha = 0.25f)),
                    start = Offset(w * 0.155f, h * 0.305f), end = Offset(center.x - archOuterR * 0.80f, h * 0.405f))
                drawLine(brush = strutBrushLeft, start = Offset(w * 0.155f, h * 0.305f),
                    end = Offset(center.x - archOuterR * 0.80f, h * 0.405f), strokeWidth = 1.4.dp.toPx())
                val strutBrushRight = Brush.linearGradient(
                    colors = listOf(HuracanSilverBright.copy(alpha = 0.82f), HuracanSilverMid.copy(alpha = 0.25f)),
                    start = Offset(w * 0.845f, h * 0.305f), end = Offset(center.x + archOuterR * 0.80f, h * 0.405f))
                drawLine(brush = strutBrushRight, start = Offset(w * 0.845f, h * 0.305f),
                    end = Offset(center.x + archOuterR * 0.80f, h * 0.405f), strokeWidth = 1.4.dp.toPx())
                val bandTop = h * 0.485f
                val bandBottom = h * 0.605f
                val bandLeft = center.x - archInnerR * 0.90f
                val bandRight = center.x + archInnerR * 0.90f
                drawRect(brush = Brush.horizontalGradient(colorStops = arrayOf(
                    0.00f to Color(0x101C2634), 0.20f to Color(0x4C5E6E82),
                    0.50f to Color(0x6478899E), 0.80f to Color(0x4C5E6E82),
                    1.00f to Color(0x101C2634)
                ), startX = bandLeft, endX = bandRight),
                    topLeft = Offset(bandLeft, bandTop), size = Size(bandRight-bandLeft, bandBottom-bandTop))
                val bandBorderColor = Color.White.copy(alpha = 0.24f + 0.12f * hudWake)
                drawLine(color = bandBorderColor, start = Offset(bandLeft, bandTop), end = Offset(bandRight, bandTop), strokeWidth = 0.8.dp.toPx())
                drawLine(color = bandBorderColor, start = Offset(bandLeft, bandBottom), end = Offset(bandRight, bandBottom), strokeWidth = 0.8.dp.toPx())
                val wireAlpha = 0.18f + 0.10f * hudWake
                drawLine(color = Color.White.copy(alpha = wireAlpha), start = Offset(center.x-archInnerR*0.62f, h*0.775f),
                    end = Offset(center.x-archInnerR*0.26f, h*0.612f), strokeWidth = 0.75.dp.toPx())
                drawLine(color = Color.White.copy(alpha = wireAlpha), start = Offset(center.x+archInnerR*0.62f, h*0.775f),
                    end = Offset(center.x+archInnerR*0.26f, h*0.612f), strokeWidth = 0.75.dp.toPx())

                drawLeftWingPanel(
                    wingPath = leftWingPath,
                    w = w,
                    h = h,
                    center = center,
                    archOuterR = archOuterR,
                    hudWake = hudWake,
                    scale = scale,
                    hudPaint = hudMicroPaint,
                    cycleDistanceKm = cycleDistanceKm,
                    cycleTotalLiters = cycleTotalLiters,
                    tankCapacityLiters = tankCapacityLiters
                )

                // Asa Direita (Combustível estimado / eficiência real)
                drawRightWingPanel(
                    wingPath = rightWingPath,
                    w = w,
                    h = h,
                    center = center,
                    archOuterR = archOuterR,
                    fuelLabel = leftWingFuelTitle,
                    fuelFillFraction = fuelFillFraction,
                    efficiencyKmL = efficiencyKmL,
                    hudWake = hudWake,
                    scale = scale,
                    hudPaint = hudMicroPaint
                )

                // Linhas estruturais diagonais sutis internas no painel
                val horizonColor = Color.White.copy(alpha = 0.16f + 0.10f * hudWake)
                drawLine(
                    color = horizonColor,
                    start = Offset(w * 0.205f, h * 0.58f),
                    end = Offset(w * 0.39f, h * 0.58f),
                    strokeWidth = 0.8.dp.toPx()
                )
                drawLine(
                    color = horizonColor,
                    start = Offset(w * 0.61f, h * 0.58f),
                    end = Offset(w * 0.795f, h * 0.58f),
                    strokeWidth = 0.8.dp.toPx()
                )

                // 2. ARCO PRINCIPAL SEGMENTADO (Huracán)
                // Fundo rebaixado do arco
                drawArc(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            (archInnerR / archOuterR) to Color(0xFF0A0D12),
                            ((archInnerR + archBandW * 0.5f) / archOuterR) to Color(0xFF1A2029),
                            1.0f to Color(0xFF28303D)
                        ),
                        center = center,
                        radius = archOuterR
                    ),
                    startAngle = startAngleDeg,
                    sweepAngle = totalSweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - archMidR, center.y - archMidR),
                    size = Size(archMidR * 2f, archMidR * 2f),
                    style = Stroke(width = archBandW, cap = StrokeCap.Butt)
                )

                // 24 blocos trapezoidais curvos ao longo do arco
                val totalBlocks = 24
                val redStartBlock = 20 // 25 km/L: a zona Corsa começa exatamente na marca 25
                val activeSweepFrac = fraction.coerceIn(0f, 1f)

                for (i in 0 until totalBlocks) {
                    val bStartFrac = i / totalBlocks.toFloat()
                    val bEndFrac = (i + 1) / totalBlocks.toFloat()
                    val gapDeg = 0.55f
                    val bStartAngle = startAngleDeg + bStartFrac * totalSweepDeg + gapDeg * 0.5f
                    val bSweepAngle = (bEndFrac - bStartFrac) * totalSweepDeg - gapDeg

                    val isCorsaRedBlock = i >= redStartBlock
                    val isLitByNeedle = activeSweepFrac > bStartFrac + 0.005f
                    val blockWake = ((scaleWake * totalBlocks) - i).coerceIn(0f, 1f)

                    buildAnnularSectorPath(
                        path = segmentPath,
                        center = center,
                        innerR = archInnerR + 1.1.dp.toPx(),
                        outerR = archOuterR - 1.5.dp.toPx(),
                        startDeg = bStartAngle,
                        sweepDeg = bSweepAngle
                    )

                    val blockBrush = when {
                        isCorsaRedBlock -> {
                            val intensity = (0.62f + 0.38f * maxOf(blockWake, if (isLitByNeedle) 1f else 0f)).coerceIn(0.45f, 1f)
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    (archInnerR / archOuterR) to HuracanCorsaRed.copy(alpha = 0.55f * intensity),
                                    ((archInnerR + archBandW * 0.55f) / archOuterR) to HuracanCorsaRed.copy(alpha = 0.88f * intensity),
                                    1.0f to HuracanCorsaOrange.copy(alpha = 0.96f * intensity)
                                ),
                                center = center,
                                radius = archOuterR
                            )
                        }
                        isLitByNeedle -> {
                            val whiteAlpha = (0.65f + 0.35f * ledPower).coerceIn(0.5f, 1f)
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    (archInnerR / archOuterR) to Color(0xFF434C59).copy(alpha = 0.72f * whiteAlpha),
                                    ((archInnerR + archBandW * 0.45f) / archOuterR) to Color(0xFFB4C0CE).copy(alpha = 0.86f * whiteAlpha),
                                    1.0f to Color(0xFFF6FAFF).copy(alpha = 0.96f * whiteAlpha)
                                ),
                                center = center,
                                radius = archOuterR
                            )
                        }
                        else -> {
                            val idleGlow = 0.16f * blockWake
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    (archInnerR / archOuterR) to Color(0xFF10151C),
                                    ((archInnerR + archBandW * 0.5f) / archOuterR) to Color(0xFF202733).copy(alpha = 0.85f + idleGlow),
                                    1.0f to Color(0xFF394454).copy(alpha = 0.75f + idleGlow)
                                ),
                                center = center,
                                radius = archOuterR
                            )
                        }
                    }
                    drawPath(path = segmentPath, brush = blockBrush)
                }

                // Aro cromado externo espelhado + recortes chanfrados e contorno escalonado envolvendo cada numeral (fiel à foto)
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(HuracanSilverMid, HuracanSilverBright, Color.White, HuracanSilverBright, HuracanSilverMid),
                        start = Offset(center.x - archOuterR, center.y - archOuterR),
                        end = Offset(center.x + archOuterR, center.y)
                    ),
                    startAngle = archFrameStartDeg - 1f,
                    sweepAngle = archFrameSweepDeg + 2f,
                    useCenter = false,
                    topLeft = Offset(center.x - archOuterR, center.y - archOuterR),
                    size = Size(archOuterR * 2f, archOuterR * 2f),
                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Butt)
                )

                val pocketOuterR = archInnerR + archBandW * 0.35f
                val majorStepCount = 6 // 0, 5, 10, 15, 20, 25, 30
                val pocketBaseHalfDeg = 7.4f
                val pocketTopHalfDeg = 5.3f

                // 1) Recorta os nichos trapezoidais sobre a borda interna dos blocos para alojar cada número com fundo escuro
                for (k in 0..majorStepCount) {
                    val mDeg = startAngleDeg + (k / majorStepCount.toFloat()) * totalSweepDeg
                    val pBaseStart = (mDeg - pocketBaseHalfDeg).coerceAtLeast(194.4f)
                    val pTopStart = (mDeg - pocketTopHalfDeg).coerceAtLeast(195.2f)
                    val pTopEnd = (mDeg + pocketTopHalfDeg).coerceAtMost(344.8f)
                    val pBaseEnd = (mDeg + pocketBaseHalfDeg).coerceAtMost(345.6f)

                    segmentPath.reset()
                    val rStartRad = Math.toRadians(pBaseStart.toDouble())
                    val innerCutR = archInnerR - 1.5.dp.toPx()
                    segmentPath.moveTo(
                        center.x + innerCutR * cos(rStartRad).toFloat(),
                        center.y + innerCutR * sin(rStartRad).toFloat()
                    )
                    val rTopStartRad = Math.toRadians(pTopStart.toDouble())
                    segmentPath.lineTo(
                        center.x + pocketOuterR * cos(rTopStartRad).toFloat(),
                        center.y + pocketOuterR * sin(rTopStartRad).toFloat()
                    )
                    segmentPath.arcTo(
                        rect = Rect(center.x - pocketOuterR, center.y - pocketOuterR, center.x + pocketOuterR, center.y + pocketOuterR),
                        startAngleDegrees = pTopStart,
                        sweepAngleDegrees = pTopEnd - pTopStart,
                        forceMoveTo = false
                    )
                    val rEndRad = Math.toRadians(pBaseEnd.toDouble())
                    segmentPath.lineTo(
                        center.x + innerCutR * cos(rEndRad).toFloat(),
                        center.y + innerCutR * sin(rEndRad).toFloat()
                    )
                    segmentPath.close()
                    drawPath(path = segmentPath, color = HuracanObsidianBg)
                }

                // 2) Contorno contínuo poligonal da escala interna: trecho branco/prata (0..20) + trecho vermelho Corsa (25..30)
                whiteContourPath.reset()
                var currentDeg = 194.4f
                val whiteStartRad = Math.toRadians(currentDeg.toDouble())
                whiteContourPath.moveTo(
                    center.x + archInnerR * cos(whiteStartRad).toFloat(),
                    center.y + archInnerR * sin(whiteStartRad).toFloat()
                )

                for (k in 0..4) { // 0, 5, 10, 15, 20
                    val mDeg = startAngleDeg + (k / majorStepCount.toFloat()) * totalSweepDeg
                    val pBaseStart = (mDeg - pocketBaseHalfDeg).coerceAtLeast(194.6f)
                    val pTopStart = (mDeg - pocketTopHalfDeg).coerceAtLeast(195.4f)
                    val pTopEnd = mDeg + pocketTopHalfDeg
                    val pBaseEnd = mDeg + pocketBaseHalfDeg

                    if (pBaseStart > currentDeg) {
                        whiteContourPath.arcTo(
                            rect = Rect(center.x - archInnerR, center.y - archInnerR, center.x + archInnerR, center.y + archInnerR),
                            startAngleDegrees = currentDeg,
                            sweepAngleDegrees = pBaseStart - currentDeg,
                            forceMoveTo = false
                        )
                    }
                    val tsRad = Math.toRadians(pTopStart.toDouble())
                    whiteContourPath.lineTo(
                        center.x + pocketOuterR * cos(tsRad).toFloat(),
                        center.y + pocketOuterR * sin(tsRad).toFloat()
                    )
                    whiteContourPath.arcTo(
                        rect = Rect(center.x - pocketOuterR, center.y - pocketOuterR, center.x + pocketOuterR, center.y + pocketOuterR),
                        startAngleDegrees = pTopStart,
                        sweepAngleDegrees = pTopEnd - pTopStart,
                        forceMoveTo = false
                    )
                    val beRad = Math.toRadians(pBaseEnd.toDouble())
                    whiteContourPath.lineTo(
                        center.x + archInnerR * cos(beRad).toFloat(),
                        center.y + archInnerR * sin(beRad).toFloat()
                    )
                    currentDeg = pBaseEnd
                }
                val redSplitDeg = startAngleDeg + (redStartBlock / totalBlocks.toFloat()) * totalSweepDeg
                if (redSplitDeg > currentDeg) {
                    whiteContourPath.arcTo(
                        rect = Rect(center.x - archInnerR, center.y - archInnerR, center.x + archInnerR, center.y + archInnerR),
                        startAngleDegrees = currentDeg,
                        sweepAngleDegrees = redSplitDeg - currentDeg,
                        forceMoveTo = false
                    )
                }
                drawPath(
                    path = whiteContourPath,
                    color = Color.White.copy(alpha = 0.88f + 0.12f * ignitionPulse),
                    style = Stroke(width = 1.25.dp.toPx(), join = StrokeJoin.Round)
                )

                redContourPath.reset()
                var redCurDeg = redSplitDeg
                val rsRad = Math.toRadians(redCurDeg.toDouble())
                redContourPath.moveTo(
                    center.x + archInnerR * cos(rsRad).toFloat(),
                    center.y + archInnerR * sin(rsRad).toFloat()
                )
                for (k in 5..6) { // 25, 30
                    val mDeg = startAngleDeg + (k / majorStepCount.toFloat()) * totalSweepDeg
                    val pBaseStart = mDeg - pocketBaseHalfDeg
                    val pTopStart = mDeg - pocketTopHalfDeg
                    val pTopEnd = (mDeg + pocketTopHalfDeg).coerceAtMost(344.6f)
                    val pBaseEnd = (mDeg + pocketBaseHalfDeg).coerceAtMost(345.4f)

                    if (pBaseStart > redCurDeg) {
                        redContourPath.arcTo(
                            rect = Rect(center.x - archInnerR, center.y - archInnerR, center.x + archInnerR, center.y + archInnerR),
                            startAngleDegrees = redCurDeg,
                            sweepAngleDegrees = pBaseStart - redCurDeg,
                            forceMoveTo = false
                        )
                    }
                    val tsRad = Math.toRadians(pTopStart.toDouble())
                    redContourPath.lineTo(
                        center.x + pocketOuterR * cos(tsRad).toFloat(),
                        center.y + pocketOuterR * sin(tsRad).toFloat()
                    )
                    redContourPath.arcTo(
                        rect = Rect(center.x - pocketOuterR, center.y - pocketOuterR, center.x + pocketOuterR, center.y + pocketOuterR),
                        startAngleDegrees = pTopStart,
                        sweepAngleDegrees = pTopEnd - pTopStart,
                        forceMoveTo = false
                    )
                    val beRad = Math.toRadians(pBaseEnd.toDouble())
                    redContourPath.lineTo(
                        center.x + archInnerR * cos(beRad).toFloat(),
                        center.y + archInnerR * sin(beRad).toFloat()
                    )
                    redCurDeg = pBaseEnd
                }
                if (345.6f > redCurDeg) {
                    redContourPath.arcTo(
                        rect = Rect(center.x - archInnerR, center.y - archInnerR, center.x + archInnerR, center.y + archInnerR),
                        startAngleDegrees = redCurDeg,
                        sweepAngleDegrees = 345.6f - redCurDeg,
                        forceMoveTo = false
                    )
                }
                // Termina no próprio raio interno; não cria uma travessa horizontal sobre as abas.
                drawPath(
                    path = redContourPath,
                    color = HuracanCorsaOrange.copy(alpha = 0.96f),
                    style = Stroke(width = 1.35.dp.toPx(), join = StrokeJoin.Round)
                )

                // Pulso de partida eletrônica no contorno interno
                if (ignitionPulse > 0.01f) {
                    drawPath(
                        path = whiteContourPath,
                        color = HuracanCorsaOrange.copy(alpha = 0.42f * ignitionPulse),
                        style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round)
                    )
                }

                // Ticks radiais saindo do contorno recortado + numerais centralizados pelos limites do glifo dentro dos nichos
                val totalSubTicks = 24
                numeralPaint.textSize = (9.8f * scale).sp.toPx()
                numeralShadowPaint.textSize = numeralPaint.textSize
                numeralShadowPaint.strokeWidth = (1.0f * scale).dp.toPx()

                for (t in 0..totalSubTicks) {
                    val tFrac = t / totalSubTicks.toFloat()
                    val scaleDeg = startAngleDeg + tFrac * totalSweepDeg
                    val isMajor = t % 4 == 0
                    val isMid = !isMajor && t % 2 == 0
                    val markDeg = if (isMajor) {
                        val majorIndex = t / 4
                        val majorDeg = startAngleDeg + (majorIndex / majorStepCount.toFloat()) * totalSweepDeg
                        val baseStart = (majorDeg - pocketBaseHalfDeg).coerceAtLeast(194.4f)
                        val topStart = (majorDeg - pocketTopHalfDeg).coerceAtLeast(195.2f)
                        val topEnd = (majorDeg + pocketTopHalfDeg).coerceAtMost(344.8f)
                        val baseEnd = (majorDeg + pocketBaseHalfDeg).coerceAtMost(345.6f)
                        (baseStart + topStart + topEnd + baseEnd) * 0.25f
                    } else scaleDeg
                    val rad = Math.toRadians(markDeg.toDouble())
                    val cosA = cos(rad).toFloat()
                    val sinA = sin(rad).toFloat()
                    val isRedTick = t >= redStartBlock
                    val tickIn = if (isMajor) pocketOuterR + 0.3.dp.toPx() else archInnerR + 0.3.dp.toPx()
                    val tickOut = when {
                        isMajor -> pocketOuterR + archBandW * 0.28f
                        isMid -> archInnerR + archBandW * 0.32f
                        else -> archInnerR + archBandW * 0.19f
                    }

                    drawLine(
                        color = when {
                            isRedTick -> HuracanCorsaOrange
                            isMajor -> Color.White.copy(alpha = 0.98f)
                            isMid -> Color.White.copy(alpha = 0.82f)
                            else -> Color.White.copy(alpha = 0.48f)
                        },
                        start = Offset(center.x + tickIn * cosA, center.y + tickIn * sinA),
                        end = Offset(center.x + tickOut * cosA, center.y + tickOut * sinA),
                        strokeWidth = when {
                            isMajor -> 1.55.dp.toPx()
                            isMid -> 1.05.dp.toPx()
                            else -> 0.70.dp.toPx()
                        },
                        cap = StrokeCap.Butt
                    )

                    if (isMajor) {
                        val labelStr = ((t / 4) * 5).toString()
                        numeralPaint.getTextBounds(labelStr, 0, labelStr.length, numeralTextBounds)
                        // Centro óptico comum: cada numeral fica no meio radial do seu nicho trapezoidal.
                        val nicheInnerR = archInnerR - 1.5.dp.toPx()
                        val labelR = (nicheInnerR + pocketOuterR) * 0.5f
                        val lx = center.x + labelR * cosA
                        val ly = center.y + labelR * sinA
                        // Paint.Align.CENTER já centraliza o glifo em lx: não subtrair os limites novamente.
                        val drawX = lx
                        val drawY = ly - (numeralTextBounds.top + numeralTextBounds.bottom) * 0.5f

                        numeralShadowPaint.color = android.graphics.Color.argb(200, 0, 0, 0)
                        numeralPaint.color = if (t >= 20) {
                            android.graphics.Color.rgb(255, 62, 20)
                        } else {
                            android.graphics.Color.rgb(250, 252, 255)
                        }
                        drawContext.canvas.nativeCanvas.drawText(labelStr, drawX, drawY, numeralShadowPaint)
                        drawContext.canvas.nativeCanvas.drawText(labelStr, drawX, drawY, numeralPaint)
                    }
                }

                // 3. PONTEIRO LARANJA-VERMELHO LUMINOSO NO ARCO
                val needleDeg = startAngleDeg + activeSweepFrac * totalSweepDeg
                val nRad = Math.toRadians(needleDeg.toDouble())
                val cosN = cos(nRad).toFloat()
                val sinN = sin(nRad).toFloat()
                val perpX = -sinN
                val perpY = cosN
                val nInR = archInnerR * 0.93f
                val nOutR = archOuterR * 0.99f
                val nHalfW = (1.6f * scale).dp.toPx()

                // Halo do ponteiro
                drawLine(
                    color = HuracanCorsaRed.copy(alpha = 0.65f),
                    start = Offset(center.x + nInR * cosN, center.y + nInR * sinN),
                    end = Offset(center.x + nOutR * cosN, center.y + nOutR * sinN),
                    strokeWidth = (4.8f * scale).dp.toPx(),
                    cap = StrokeCap.Round
                )
                needlePath.reset()
                needlePath.moveTo(center.x + nInR * cosN + perpX * nHalfW, center.y + nInR * sinN + perpY * nHalfW)
                needlePath.lineTo(center.x + nOutR * cosN + perpX * (nHalfW * 0.4f), center.y + nOutR * sinN + perpY * (nHalfW * 0.4f))
                needlePath.lineTo(center.x + nOutR * cosN - perpX * (nHalfW * 0.4f), center.y + nOutR * sinN - perpY * (nHalfW * 0.4f))
                needlePath.lineTo(center.x + nInR * cosN - perpX * nHalfW, center.y + nInR * sinN - perpY * nHalfW)
                needlePath.close()
                drawPath(
                    path = needlePath,
                    brush = Brush.linearGradient(
                        colors = listOf(HuracanCorsaRed, HuracanCorsaOrange, Color.White),
                        start = Offset(center.x + nInR * cosN, center.y + nInR * sinN),
                        end = Offset(center.x + nOutR * cosN, center.y + nOutR * sinN)
                    )
                )

                // 4. NUMERAL CENTRAL VAZADO (estilo "1" Huracán) + PRN / 2 3 4 5 + ESC CORSA
                val centerNumeralY = h * 0.575f
                centerGearStrokePaint.textSize = (
                    when (centerNumeralText.length) {
                        1 -> 27f
                        2 -> 22f
                        3 -> 18f
                        else -> 15f
                    } * scale
                ).sp.toPx()
                centerGearStrokePaint.strokeWidth = (1.5f * scale).dp.toPx()
                centerGearStrokePaint.color = android.graphics.Color.argb(
                    (230 * (0.45f + 0.55f * hudWake)).toInt().coerceIn(0, 255),
                    255, 78, 24
                )
                centerGearFillPaint.textSize = centerGearStrokePaint.textSize
                centerGearFillPaint.color = android.graphics.Color.argb(38, 255, 64, 16)
                val gFm = centerGearStrokePaint.fontMetrics
                val gBaseY = centerNumeralY - (gFm.ascent + gFm.descent) / 2f
                // Espaçamento óptico entre os algarismos para evitar aparência comprimida.
                val digitGap = (1.8f * scale).dp.toPx()
                val digitWidths = centerNumeralText.map { centerGearStrokePaint.measureText(it.toString()) }
                val totalDigitsWidth = digitWidths.sum() + digitGap * (digitWidths.size - 1).coerceAtLeast(0)
                var digitX = center.x - totalDigitsWidth * 0.5f
                centerNumeralText.forEachIndexed { index, digit ->
                    val glyph = digit.toString()
                    val glyphWidth = digitWidths[index]
                    val glyphCenter = digitX + glyphWidth * 0.5f
                    drawContext.canvas.nativeCanvas.drawText(glyph, glyphCenter, gBaseY, centerGearFillPaint)
                    drawContext.canvas.nativeCanvas.drawText(glyph, glyphCenter, gBaseY, centerGearStrokePaint)
                    digitX += glyphWidth + digitGap
                }

                hudMicroPaint.textSize = (6.8f * scale).sp.toPx()
                hudMicroPaint.textAlign = Paint.Align.CENTER
                hudMicroPaint.color = android.graphics.Color.rgb(230, 238, 248)
                drawContext.canvas.nativeCanvas.drawText(
                    "KM DO CICLO",
                    center.x,
                    centerNumeralY + (18f * scale).dp.toPx(),
                    hudMicroPaint
                )

                // 5. PLACAS BRANCAS INFERIORES (ESQUERDA: Odômetro/Autonomia/Relógio; DIREITA: Digital km/L)
                buildBottomLeftPlatePath(leftPlatePath, w, h)
                buildBottomRightPlatePath(rightPlatePath, w, h)

                drawPath(
                    path = leftPlatePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(HuracanLcdWhiteTop, HuracanLcdWhiteBottom),
                        startY = h * 0.77f,
                        endY = h * 0.96f
                    )
                )
                drawPath(
                    path = leftPlatePath,
                    color = Color.White.copy(alpha = 0.85f),
                    style = Stroke(width = 1.0.dp.toPx())
                )

                drawPath(
                    path = rightPlatePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(HuracanLcdWhiteTop, HuracanLcdWhiteBottom),
                        startY = h * 0.77f,
                        endY = h * 0.96f
                    )
                )
                drawPath(
                    path = rightPlatePath,
                    color = Color.White.copy(alpha = 0.85f),
                    style = Stroke(width = 1.0.dp.toPx())
                )

                // Aba base esquerda vazada "km/L" (contorno chanfrado igual ao "Giri x 1000" da imagem)
                val unitTabW = archBandW * 1.02f
                val unitTabH = (5.4f * scale).dp.toPx()
                val unitTabLeft = center.x - archOuterR
                val unitTabTop = center.y + 0.8.dp.toPx()
                segmentPath.reset()
                segmentPath.moveTo(unitTabLeft, unitTabTop)
                segmentPath.lineTo(unitTabLeft + unitTabW, unitTabTop)
                segmentPath.lineTo(unitTabLeft + unitTabW - 2.5.dp.toPx(), unitTabTop + unitTabH)
                segmentPath.lineTo(unitTabLeft - 2.5.dp.toPx(), unitTabTop + unitTabH)
                segmentPath.close()
                drawPath(path = segmentPath, color = Color(0x99121822))
                drawPath(
                    path = segmentPath,
                    color = HuracanSilverBright.copy(alpha = 0.78f),
                    style = Stroke(width = 0.9.dp.toPx(), join = StrokeJoin.Round)
                )
                hudMicroPaint.textSize = (4.5f * scale).sp.toPx()
                hudMicroPaint.color = android.graphics.Color.rgb(236, 244, 252)
                hudMicroPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    "km/L",
                    unitTabLeft + unitTabW * 0.45f,
                    unitTabTop + unitTabH * 0.78f,
                    hudMicroPaint
                )

                // Aba base direita vazada "CORSA" (contorno vermelho chanfrado igual ao "CORSA" da imagem)
                val corsaBarW = archBandW * 1.02f
                val corsaBarH = (5.4f * scale).dp.toPx()
                val corsaBarLeft = center.x + archInnerR + 1.2.dp.toPx()
                val corsaBarTop = center.y + 0.8.dp.toPx()
                segmentPath.reset()
                segmentPath.moveTo(corsaBarLeft, corsaBarTop)
                segmentPath.lineTo(corsaBarLeft + corsaBarW, corsaBarTop)
                segmentPath.lineTo(corsaBarLeft + corsaBarW + 2.5.dp.toPx(), corsaBarTop + corsaBarH)
                segmentPath.lineTo(corsaBarLeft + 2.5.dp.toPx(), corsaBarTop + corsaBarH)
                segmentPath.close()
                drawPath(path = segmentPath, color = HuracanCorsaRed.copy(alpha = 0.24f))
                drawPath(
                    path = segmentPath,
                    color = HuracanCorsaOrange.copy(alpha = 0.92f),
                    style = Stroke(width = 0.95.dp.toPx(), join = StrokeJoin.Round)
                )
                hudMicroPaint.textSize = (4.5f * scale).sp.toPx()
                hudMicroPaint.color = android.graphics.Color.rgb(255, 198, 180)
                hudMicroPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    "CORSA",
                    corsaBarLeft + corsaBarW * 0.54f,
                    corsaBarTop + corsaBarH * 0.78f,
                    hudMicroPaint
                )

                // 6. GRÁFICO CENTRAL INFERIOR DE PISTA / HORIZONTE EM PERSPECTIVA + "0.0"
                drawHorizonPerspectiveGraphic(
                    w = w,
                    h = h,
                    scale = scale,
                    hudWake = hudWake,
                    hudPaint = hudMicroPaint
                )
            }

            // Contorno nítido metálico da moldura externa
            drawPath(
                path = innerPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        HuracanSilverBright.copy(alpha = 0.85f),
                        HuracanSilverMid.copy(alpha = 0.55f),
                        HuracanSilverBright.copy(alpha = 0.78f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
            )
            drawPath(
                path = outerPath,
                color = Color(0xFF14181F),
                style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
            )

            // Botões físicos inferiores da moldura: CHK e 0.0
            drawBezelHardwareButton(
                center = Offset(w * 0.145f, h * 0.935f),
                btnWidth = (20f * scale).dp.toPx(),
                btnHeight = (7.5f * scale).dp.toPx(),
                tiltDeg = 16f,
                label = "CHK",
                hudPaint = hudMicroPaint,
                scale = scale
            )
            drawBezelHardwareButton(
                center = Offset(w * 0.855f, h * 0.935f),
                btnWidth = (20f * scale).dp.toPx(),
                btnHeight = (7.5f * scale).dp.toPx(),
                tiltDeg = -16f,
                label = "0.0",
                hudPaint = hudMicroPaint,
                scale = scale
            )
        }

        // === OVERLAYS DE TEXTO COM SEMÂNTICA E TESTTAGS PARA LEITURA E TESTES ===

        // Badge oficial de classificação posicionado na abertura superior central do arco (abaixo do 15, acima do numeral central)
        if (activeBand != ConsumptionClassificationBand.NO_MEASUREMENT) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = maxHeight * 0.365f)
                    .clip(CutCornerShape((3f * scale).dp))
                    .background(activeBand.primaryColor.copy(alpha = 0.22f))
                    .border(
                        width = 0.8.dp,
                        color = activeBand.glowColor.copy(alpha = 0.85f),
                        shape = CutCornerShape((3f * scale).dp)
                    )
                    .padding(horizontal = (5f * scale).dp, vertical = (0.5f * scale).dp)
            ) {
                Text(
                    text = activeBand.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OxaniumFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (6.2f * scale).sp,
                        lineHeight = (6.8f * scale).sp,
                        letterSpacing = 0.4.sp,
                        color = activeBand.glowColor
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("speedometer_classification_badge")
                )
            }
        }

        // Sub-telemetria esquerda dentro do arco (estilo GIRO 2 / cronômetro)
        Column(
            horizontalAlignment = Alignment.Start,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = maxWidth * 0.285f, top = maxHeight * 0.655f)
        ) {
            Text(
                text = leftSubTop,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = (6.0f * scale).sp,
                    lineHeight = (6.5f * scale).sp,
                    color = Color(0xFFDDE6F0)
                ),
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = leftSubBottom,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontStyle = FontStyle.Italic,
                    fontSize = (5.4f * scale).sp,
                    lineHeight = (6.0f * scale).sp,
                    color = Color(0xFFA8B5C6)
                ),
                maxLines = 1,
                softWrap = false
            )
        }

        // Sub-telemetria direita dentro do arco (V MED / V MAX)
        Row(
            horizontalArrangement = Arrangement.spacedBy((5f * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = maxWidth * 0.285f, top = maxHeight * 0.655f)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = vMedDisplay,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontSize = (6.2f * scale).sp,
                        lineHeight = (6.8f * scale).sp,
                        color = Color(0xFFE6EEF8)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "V MED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (5.0f * scale).sp,
                        lineHeight = (5.5f * scale).sp,
                        color = Color(0xFF98A6B8)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = vMaxDisplay,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        fontSize = (6.2f * scale).sp,
                        lineHeight = (6.8f * scale).sp,
                        color = Color(0xFFE6EEF8)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "V MAX",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (5.0f * scale).sp,
                        lineHeight = (5.5f * scale).sp,
                        color = Color(0xFF98A6B8)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Placa branca inferior esquerda: odômetro e autonomia em linhas separadas
        // para priorizar a leitura dos números no ecrã compacto.
        Column(
            verticalArrangement = Arrangement.spacedBy((1.5f * scale).dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomStart)
                // Centraliza os dados na área inferior efetiva da placa chanfrada.
                .padding(start = maxWidth * 0.240f, bottom = maxHeight * 0.052f)
                .width(maxWidth * 0.195f)
        ) {
            Text(
                text = odometerText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic,
                    fontSize = (9.6f * scale).sp,
                    lineHeight = (10.4f * scale).sp,
                    fontFeatureSettings = "tnum",
                    color = Color(0xFF080C12)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AUT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (7.4f * scale).sp,
                        lineHeight = (8.4f * scale).sp,
                        color = Color(0xFF263342)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = rangeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        fontSize = (8.4f * scale).sp,
                        lineHeight = (9.2f * scale).sp,
                        fontFeatureSettings = "tnum",
                        color = Color(0xFF111923)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (7.0f * scale).sp,
                        lineHeight = (7.6f * scale).sp,
                        color = Color(0xFF263342)
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Placa Branca Inferior Direita (Leitura Digital Principal do Velocímetro / Eficiência)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // Alinha o valor digital ao centro geométrico da placa direita.
                .padding(end = maxWidth * 0.240f, bottom = maxHeight * 0.052f)
                .width(maxWidth * 0.195f)
                .graphicsLayer {
                    alpha = (0.35f + 0.65f * controller.displayWakeProgress).coerceIn(0f, 1f)
                }
        ) {
            Text(
                text = controller.formattedDigitalValueState.value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    fontSize = (18.0f * scale).sp,
                    lineHeight = (19.0f * scale).sp,
                    letterSpacing = 0.8.sp,
                    fontFeatureSettings = "tnum",
                    color = HuracanLcdInk
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("speedometer_efficiency_value")
            )
            Spacer(modifier = Modifier.width((3f * scale).dp))
            Text(
                text = "km/L",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = (8.2f * scale).sp,
                    lineHeight = (9.0f * scale).sp,
                    color = HuracanLcdInkMuted
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .padding(bottom = (0.5f * scale).dp)
                    .testTag("speedometer_efficiency_unit")
            )
        }
    }
}

private fun buildRadialScaleNichePath(
    path: Path,
    center: Offset,
    cosA: Float,
    sinA: Float,
    innerRadius: Float,
    outerRadius: Float,
    innerHalfWidth: Float,
    outerHalfWidth: Float
) {
    val tangentX = -sinA
    val tangentY = cosA
    val innerX = center.x + innerRadius * cosA
    val innerY = center.y + innerRadius * sinA
    val outerX = center.x + outerRadius * cosA
    val outerY = center.y + outerRadius * sinA

    path.reset()
    path.moveTo(innerX - tangentX * innerHalfWidth, innerY - tangentY * innerHalfWidth)
    path.lineTo(outerX - tangentX * outerHalfWidth, outerY - tangentY * outerHalfWidth)
    path.lineTo(outerX + tangentX * outerHalfWidth, outerY + tangentY * outerHalfWidth)
    path.lineTo(innerX + tangentX * innerHalfWidth, innerY + tangentY * innerHalfWidth)
    path.close()
}

private fun DrawScope.drawClusterScaleTab(
    centerX: Float,
    centerY: Float,
    tabWidth: Float,
    tabHeight: Float,
    label: String,
    accent: Color,
    hudPaint: Paint,
    scale: Float
) {
    val halfW = tabWidth * 0.5f
    val halfH = tabHeight * 0.5f
    val chamfer = minOf(tabHeight * 0.30f, tabWidth * 0.12f)
    val tabPath = Path().apply {
        moveTo(centerX - halfW + chamfer, centerY - halfH)
        lineTo(centerX + halfW - chamfer, centerY - halfH)
        lineTo(centerX + halfW, centerY - halfH + chamfer)
        lineTo(centerX + halfW - chamfer * 0.55f, centerY + halfH)
        lineTo(centerX - halfW + chamfer * 0.55f, centerY + halfH)
        lineTo(centerX - halfW, centerY - halfH + chamfer)
        close()
    }
    drawPath(
        path = tabPath,
        color = Color.Black.copy(alpha = 0.92f)
    )
    drawPath(
        path = tabPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                accent.copy(alpha = 0.46f),
                Color(0xFF111820),
                Color(0xFF05080C)
            ),
            startY = centerY - halfH,
            endY = centerY + halfH
        )
    )
    drawPath(
        path = tabPath,
        color = accent.copy(alpha = 0.92f),
        style = Stroke(width = 0.9.dp.toPx(), join = StrokeJoin.Bevel)
    )
    drawLine(
        color = Color.White.copy(alpha = 0.52f),
        start = Offset(centerX - halfW + chamfer, centerY - halfH + 0.8.dp.toPx()),
        end = Offset(centerX + halfW - chamfer, centerY - halfH + 0.8.dp.toPx()),
        strokeWidth = 0.55.dp.toPx()
    )

    val previousTypeface = hudPaint.typeface
    hudPaint.textAlign = Paint.Align.CENTER
    hudPaint.textSize = (6.2f * scale).sp.toPx()
    hudPaint.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
    hudPaint.color = if (label == "CORSA") {
        android.graphics.Color.rgb(255, 112, 84)
    } else {
        android.graphics.Color.rgb(239, 245, 252)
    }
    val fm = hudPaint.fontMetrics
    drawContext.canvas.nativeCanvas.drawText(
        label,
        centerX,
        centerY - (fm.ascent + fm.descent) * 0.5f,
        hudPaint
    )
    hudPaint.typeface = previousTypeface
}

private fun buildTrapezoidClusterPath(
    path: Path,
    w: Float,
    h: Float,
    inset: Float
) {
    path.reset()
    val ix = w * inset
    val iy = h * (inset * 1.6f)
    path.moveTo(w * 0.21f + ix, h * 0.03f + iy)
    path.lineTo(w * 0.79f - ix, h * 0.03f + iy)
    path.lineTo(w * 0.975f - ix, h * 0.39f)
    path.lineTo(w * 0.955f - ix, h * 0.74f)
    path.lineTo(w * 0.765f - ix, h * 0.965f - iy)
    path.lineTo(w * 0.235f + ix, h * 0.965f - iy)
    path.lineTo(w * 0.045f + ix, h * 0.74f)
    path.lineTo(w * 0.025f + ix, h * 0.39f)
    path.close()
}

private fun buildBottomLeftPlatePath(path: Path, w: Float, h: Float) {
    path.reset()
    path.moveTo(w * 0.140f, h * 0.778f)
    path.lineTo(w * 0.365f, h * 0.778f)
    path.lineTo(w * 0.435f, h * 0.950f)
    path.lineTo(w * 0.240f, h * 0.950f)
    path.lineTo(w * 0.140f, h * 0.815f)
    path.close()
}

private fun buildBottomRightPlatePath(path: Path, w: Float, h: Float) {
    path.reset()
    path.moveTo(w * 0.635f, h * 0.778f)
    path.lineTo(w * 0.860f, h * 0.778f)
    path.lineTo(w * 0.860f, h * 0.815f)
    path.lineTo(w * 0.760f, h * 0.950f)
    path.lineTo(w * 0.565f, h * 0.950f)
    path.close()
}

private fun buildAnnularSectorPath(
    path: Path,
    center: Offset,
    innerR: Float,
    outerR: Float,
    startDeg: Float,
    sweepDeg: Float
) {
    path.reset()
    path.arcTo(
        rect = Rect(center.x - outerR, center.y - outerR, center.x + outerR, center.y + outerR),
        startAngleDegrees = startDeg,
        sweepAngleDegrees = sweepDeg,
        forceMoveTo = true
    )
    path.arcTo(
        rect = Rect(center.x - innerR, center.y - innerR, center.x + innerR, center.y + innerR),
        startAngleDegrees = startDeg + sweepDeg,
        sweepAngleDegrees = -sweepDeg,
        forceMoveTo = false
    )
    path.close()
}

private fun DrawScope.drawHexagonalCockpitMesh(
    path: Path,
    w: Float,
    h: Float,
    hexRadius: Float,
    alpha: Float
) {
    val dx = hexRadius * 1.55f
    val dy = hexRadius * sqrt(3f)
    val cols = (w / dx).toInt() + 2
    val rows = ((h * 0.48f) / dy).toInt() + 2

    for (col in 0..cols) {
        for (row in 0..rows) {
            val cx = col * dx
            val cy = row * dy + if (col % 2 == 1) dy * 0.5f else 0f
            if (cy > h * 0.48f) continue
            val vertFade = (1f - (cy / (h * 0.48f))).coerceIn(0f, 1f)
            val edgeBoost = (kotlin.math.abs(cx - w * 0.5f) / (w * 0.45f)).coerceIn(0.30f, 1f)
            val cellAlpha = alpha * vertFade * edgeBoost
            if (cellAlpha < 0.03f) continue

            path.reset()
            for (v in 0 until 6) {
                val a = Math.toRadians((60.0 * v))
                val px = cx + hexRadius * 0.92f * cos(a).toFloat()
                val py = cy + hexRadius * 0.92f * sin(a).toFloat()
                if (v == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(
                path = path,
                color = Color(0xFF71839A).copy(alpha = (cellAlpha * 1.12f).coerceAtMost(0.78f)),
                style = Stroke(width = 0.85.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawLeftWingPanel(
    wingPath: Path,
    w: Float,
    h: Float,
    center: Offset,
    archOuterR: Float,
    hudWake: Float,
    scale: Float,
    hudPaint: Paint,
    cycleDistanceKm: Double?,
    cycleTotalLiters: Double?,
    tankCapacityLiters: Double?
) {
    val leftEdgeX = w * 0.048f
    val topY = h * 0.405f
    val botY = h * 0.745f
    val innerTopX = center.x - archOuterR - (4f * scale).dp.toPx()
    val innerBotX = w * 0.145f

    wingPath.reset()
    wingPath.moveTo(leftEdgeX, topY)
    wingPath.lineTo(innerTopX, topY)
    wingPath.lineTo(innerBotX, botY)
    wingPath.lineTo(w * 0.058f, botY)
    wingPath.close()

    drawPath(
        path = wingPath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0x551C3658), Color(0x220A0E14)),
            startX = leftEdgeX,
            endX = innerTopX
        )
    )
    drawPath(
        path = wingPath,
        color = HuracanSilverMid.copy(alpha = 0.45f),
        style = Stroke(width = 0.9.dp.toPx())
    )

    // Distância real percorrida no ciclo de consumo.
    val distanceFraction = cycleDistanceKm
        ?.takeIf { it.isFinite() && it > 0.0 }
        ?.div(1000.0)?.toFloat()?.coerceIn(0f, 1f)
    val distanceTitle = cycleDistanceKm
        ?.takeIf { it.isFinite() && it > 0.0 }
        ?.let { "DIST. ${Formatters.formatNumber(it, 0)} km" }
        ?: "DISTÂNCIA --"
    drawWingLinearBarGauge(
        startX = w * 0.064f,
        endX = innerTopX - (2f * scale).dp.toPx(),
        y = h * 0.515f,
        needleFraction = distanceFraction,
        redOnRight = true,
        title = distanceTitle,
        minLabel = "0",
        midLabel = "500",
        maxLabel = "1000",
        titleAbove = true,
        hudWake = hudWake,
        scale = scale,
        hudPaint = hudPaint
    )

    // Litros reais registrados no ciclo, comparados à capacidade configurada.
    val capacity = tankCapacityLiters?.takeIf { it.isFinite() && it > 0.0 }
    val litersFraction = if (
        cycleTotalLiters != null && cycleTotalLiters.isFinite() &&
        capacity != null
    ) (cycleTotalLiters / capacity).toFloat().coerceIn(0f, 1f) else null
    val litersTitle = cycleTotalLiters
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?.let { "LITROS ${Formatters.formatNumber(it, 1)} L" }
        ?: "LITROS --"
    drawWingLinearBarGauge(
        startX = w * 0.068f,
        endX = innerBotX + (2f * scale).dp.toPx(),
        y = h * 0.655f,
        needleFraction = litersFraction,
        redOnRight = true,
        title = litersTitle,
        minLabel = "0",
        midLabel = capacity?.let { Formatters.formatNumber(it / 2.0, 0) } ?: "--",
        maxLabel = capacity?.let { Formatters.formatNumber(it, 0) } ?: "--",
        titleAbove = false,
        hudWake = hudWake,
        scale = scale,
        hudPaint = hudPaint
    )
}

private fun DrawScope.drawRightWingPanel(
    wingPath: Path,
    w: Float,
    h: Float,
    center: Offset,
    archOuterR: Float,
    fuelLabel: String,
    fuelFillFraction: Float?,
    efficiencyKmL: Double?,
    hudWake: Float,
    scale: Float,
    hudPaint: Paint
) {
    val rightEdgeX = w * 0.952f
    val topY = h * 0.405f
    val botY = h * 0.745f
    val innerTopX = center.x + archOuterR + (4f * scale).dp.toPx()
    val innerBotX = w * 0.855f

    wingPath.reset()
    wingPath.moveTo(innerTopX, topY)
    wingPath.lineTo(rightEdgeX, topY)
    wingPath.lineTo(w * 0.942f, botY)
    wingPath.lineTo(innerBotX, botY)
    wingPath.close()

    drawPath(
        path = wingPath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0x220A0E14), Color(0x551C3658)),
            startX = innerTopX,
            endX = rightEdgeX
        )
    )
    drawPath(
        path = wingPath,
        color = HuracanSilverMid.copy(alpha = 0.45f),
        style = Stroke(width = 0.9.dp.toPx())
    )

    // Nível estimado com base nos abastecimentos registrados (não é sensor de tanque).
    val fuelPercent = fuelFillFraction
        ?.takeIf { it.isFinite() }
        ?.times(100f)?.toInt()
    drawWingLinearBarGauge(
        startX = innerTopX + (2f * scale).dp.toPx(),
        endX = w * 0.936f,
        y = h * 0.515f,
        needleFraction = fuelFillFraction?.takeIf { it.isFinite() }?.coerceIn(0f, 1f),
        redOnRight = false,
        title = fuelPercent?.let { "NÍVEL EST. $it%" } ?: "NÍVEL EST. --",
        minLabel = "0",
        midLabel = "50",
        maxLabel = "100",
        titleAbove = true,
        hudWake = hudWake,
        scale = scale,
        hudPaint = hudPaint
    )

    // Eficiência média real do ciclo (km/L).
    val efficiencyFraction = efficiencyKmL
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?.div(30.0)?.toFloat()?.coerceIn(0f, 1f)
    drawWingLinearBarGauge(
        startX = innerBotX - (2f * scale).dp.toPx(),
        endX = w * 0.932f,
        y = h * 0.655f,
        needleFraction = efficiencyFraction,
        redOnRight = false,
        title = "MÉDIA",
        valueText = efficiencyKmL
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.let { "${Formatters.formatNumber(it, 1)} km/L" }
            ?: "--",
        minLabel = "0",
        midLabel = "15",
        maxLabel = "30",
        titleAbove = false,
        hudWake = hudWake,
        scale = scale,
        hudPaint = hudPaint
    )
}

private fun DrawScope.drawWingLinearBarGauge(
    startX: Float,
    endX: Float,
    y: Float,
    needleFraction: Float?,
    redOnRight: Boolean,
    title: String,
    minLabel: String,
    midLabel: String,
    maxLabel: String,
    titleAbove: Boolean,
    hudWake: Float,
    scale: Float,
    hudPaint: Paint,
    valueText: String? = null
) {
    val span = (endX - startX).coerceAtLeast(16f)
    val barCount = 12
    val step = span / barCount
    val upperH = (4.2f * scale).dp.toPx()
    val lowerH = (3.4f * scale).dp.toPx()

    // Faixa superior branca + faixa inferior vermelha-laranja segmentada (idêntica aos sub-mostradores do Huracán)
    for (i in 0 until barCount) {
        val bx = startX + i * step
        val archLift = sin((i / (barCount - 1f)) * Math.PI).toFloat() * (2.5f * scale).dp.toPx()
        val isHotZone = if (redOnRight) i >= barCount - 3 else i < 3
        val barAlpha = 0.45f + 0.50f * hudWake

        // Linha de ticks superior
        drawLine(
            color = if (isHotZone) HuracanCorsaOrange.copy(alpha = barAlpha) else Color.White.copy(alpha = 0.85f * barAlpha),
            start = Offset(bx, y - archLift),
            end = Offset(bx, y - archLift - upperH),
            strokeWidth = (1.2f * scale).dp.toPx()
        )
        // Bloco inferior inclinado
        drawLine(
            color = HuracanCorsaRed.copy(alpha = if (isHotZone) 0.92f * barAlpha else 0.42f * barAlpha),
            start = Offset(bx, y - archLift + 1.2.dp.toPx()),
            end = Offset(bx, y - archLift + 1.2.dp.toPx() + lowerH),
            strokeWidth = (1.3f * scale).dp.toPx()
        )
    }

    // Linha curva metálica de base, acompanhando o arco das escalas laterais.
    val baseline = Path().apply {
        moveTo(startX, y + lowerH + (2.0f * scale).dp.toPx())
        quadraticTo(
            startX + span * 0.5f,
            y + lowerH + (5.0f * scale).dp.toPx(),
            endX,
            y + lowerH + (2.0f * scale).dp.toPx()
        )
    }
    drawPath(
        path = baseline,
        brush = Brush.horizontalGradient(
            colors = listOf(
                HuracanSilverDark.copy(alpha = 0.35f),
                HuracanSilverBright.copy(alpha = 0.88f),
                HuracanSilverDark.copy(alpha = 0.35f)
            ),
            startX = startX,
            endX = endX
        ),
        style = Stroke(width = (0.85f * scale).dp.toPx(), cap = StrokeCap.Round)
    )

    // Ponteiro somente quando existe dado real.
    needleFraction?.takeIf { it.isFinite() }?.let { value ->
        val clampedF = value.coerceIn(0f, 1f)
        val nx = startX + span * clampedF
        val nLift = sin(clampedF * Math.PI).toFloat() * (2.5f * scale).dp.toPx()
        drawLine(
            color = HuracanCorsaOrange,
            start = Offset(nx, y - nLift + lowerH + 1.dp.toPx()),
            end = Offset(nx + (1.2f * scale).dp.toPx(), y - nLift - upperH - 1.5.dp.toPx()),
            strokeWidth = (1.6f * scale).dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    // Escala numérica ampliada para leitura em tela compacta.
    hudPaint.textSize = (5.7f * scale).sp.toPx()
    hudPaint.color = android.graphics.Color.argb(220, 224, 232, 242)
    val numY = y - upperH - (3.5f * scale).dp.toPx()
    val edgeInset = (5.5f * scale).dp.toPx()
    hudPaint.textAlign = Paint.Align.LEFT
    drawContext.canvas.nativeCanvas.drawText(minLabel, startX + edgeInset, numY, hudPaint)
    hudPaint.textAlign = Paint.Align.CENTER
    drawContext.canvas.nativeCanvas.drawText(midLabel, startX + span * 0.5f, numY - (1.2f * scale).dp.toPx(), hudPaint)
    hudPaint.textAlign = Paint.Align.RIGHT
    drawContext.canvas.nativeCanvas.drawText(maxLabel, endX - edgeInset, numY, hudPaint)
    hudPaint.textAlign = Paint.Align.CENTER

    hudPaint.color = android.graphics.Color.argb(245, 225, 234, 246)
    val titleY = if (titleAbove) numY - (6.5f * scale).dp.toPx() else y + lowerH + (7.5f * scale).dp.toPx()
    hudPaint.textSize = ((if (valueText != null) 5.8f else 6.0f) * scale).sp.toPx()
    drawContext.canvas.nativeCanvas.drawText(title, startX + span * 0.5f, titleY, hudPaint)
    valueText?.let { value ->
        hudPaint.textSize = (9.2f * scale).sp.toPx()
        hudPaint.color = android.graphics.Color.WHITE
        hudPaint.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        drawContext.canvas.nativeCanvas.drawText(value, startX + span * 0.5f, titleY + (10.5f * scale).dp.toPx(), hudPaint)
    }
}

private fun DrawScope.drawHorizonPerspectiveGraphic(
    w: Float,
    h: Float,
    scale: Float,
    hudWake: Float,
    hudPaint: Paint
) {
    val cx = w * 0.50f
    val topY = h * 0.795f
    val botY = h * 0.925f
    val alpha = 0.72f + 0.25f * hudWake

    // Trilhos diagonais convergentes (pista em perspectiva)
    for (step in 0 until 5) {
        val frac = step / 4f
        val rowY = topY + (botY - topY) * frac
        val halfSpan = (5f + frac * 11f) * scale.dp.toPx()
        val barH = (1.3f + frac * 0.8f) * scale.dp.toPx()
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(cx - halfSpan, rowY),
            end = Offset(cx - halfSpan * 0.28f, rowY),
            strokeWidth = barH
        )
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(cx + halfSpan * 0.28f, rowY),
            end = Offset(cx + halfSpan, rowY),
            strokeWidth = barH
        )
    }

    // Quatro leituras "0.0" ao redor do gráfico central
    hudPaint.textSize = (4.8f * scale).sp.toPx()
    hudPaint.color = android.graphics.Color.argb(225, 232, 238, 246)
    hudPaint.textAlign = Paint.Align.CENTER
    drawContext.canvas.nativeCanvas.drawText("0.0", cx, topY - (3.5f * scale).dp.toPx(), hudPaint)
    drawContext.canvas.nativeCanvas.drawText("0.0", cx, botY + (5.8f * scale).dp.toPx(), hudPaint)
    drawContext.canvas.nativeCanvas.drawText("0.0", cx - (20f * scale).dp.toPx(), (topY + botY) * 0.5f, hudPaint)
    drawContext.canvas.nativeCanvas.drawText("0.0", cx + (20f * scale).dp.toPx(), (topY + botY) * 0.5f, hudPaint)
}

private fun DrawScope.drawBezelHardwareButton(
    center: Offset,
    btnWidth: Float,
    btnHeight: Float,
    tiltDeg: Float,
    label: String,
    hudPaint: Paint,
    scale: Float
) {
    val rad = Math.toRadians(tiltDeg.toDouble())
    val cosT = cos(rad).toFloat()
    val sinT = sin(rad).toFloat()
    val hw = btnWidth * 0.5f
    val hh = btnHeight * 0.5f

    val path = Path().apply {
        moveTo(center.x - hw * cosT + hh * sinT, center.y - hw * sinT - hh * cosT)
        lineTo(center.x + hw * cosT + hh * sinT, center.y + hw * sinT - hh * cosT)
        lineTo(center.x + hw * cosT - hh * sinT, center.y + hw * sinT + hh * cosT)
        lineTo(center.x - hw * cosT - hh * sinT, center.y - hw * sinT + hh * cosT)
        close()
    }
    drawPath(path = path, color = Color(0xFF1A2029))
    drawPath(path = path, color = HuracanSilverMid.copy(alpha = 0.7f), style = Stroke(width = 0.9.dp.toPx()))

    hudPaint.textSize = (4.5f * scale).sp.toPx()
    hudPaint.color = android.graphics.Color.rgb(228, 234, 242)
    hudPaint.textAlign = Paint.Align.CENTER
    val fm = hudPaint.fontMetrics
    drawContext.canvas.nativeCanvas.drawText(label, center.x, center.y - (fm.ascent + fm.descent) * 0.5f, hudPaint)
}
