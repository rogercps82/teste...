package com.example.ui.components.gauge

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mostrador de eficiência com a geometria visual do Trip Performance:
 * aro usinado, canal de escala em altura completa, fibra de carbono e
 * iluminação segmentada por classificação. A semântica continua sendo km/L.
 */
@Composable
internal fun TripStyleEfficiencyDialCanvas(
    controller: SportGaugeAnimationController,
    modifier: Modifier = Modifier
) {
    val numeralPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            isSubpixelText = true
        }
    }
    val shadowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }
    }

    Canvas(modifier = modifier) {
        val d = size.minDimension
        if (d <= 24f) return@Canvas
        val c = Offset(size.width / 2f, size.height / 2f)
        val outer = d * 0.494f
        val bezelOuter = d * 0.486f
        val bezelInner = d * 0.432f
        val scaleOuter = d * 0.424f
        val scaleInner = d * 0.250f
        val bandWidth = scaleOuter - scaleInner
        val bandMid = (scaleOuter + scaleInner) / 2f
        val start = SportGaugeConstants.START_ANGLE_DEG
        val sweep = SportGaugeConstants.SWEEP_ANGLE_DEG
        val value = controller.needleKmL.coerceIn(0f, 30f)
        val fraction = value / 30f
        val activeSweep = sweep * fraction
        val led = controller.ledPower
        val wake = controller.scaleWakeProgress
        val primary = controller.markerPrimaryColorState.value
        val glow = controller.markerGlowColorState.value
        val phase = controller.phase
        val diagnostic = phase == SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX ||
            phase == SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO
        val hybrid = SportGaugeLighting.resolveHybridLighting(
            classificationPrimary = primary,
            classificationGlow = glow,
            isDiagnosticSweep = diagnostic,
            hasActiveMeasurement = controller.activeClassificationBand != ConsumptionClassificationBand.NO_MEASUREMENT
        )

        // Carcaça de carbono e sombra projetada.
        drawCircle(Color(0xD9000000), outer, Offset(c.x + 1.5.dp.toPx(), c.y + 2.dp.toPx()))
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFF252C36), Color(0xFF10151D), Color(0xFF05070B)),
                center = Offset(c.x - outer * 0.22f, c.y - outer * 0.28f),
                radius = outer * 1.35f
            ), outer, c
        )
        for (i in 0..18) {
            val y = c.y - outer + (outer * 2f * i / 18f)
            drawLine(Color(0x12000000), Offset(c.x - outer, y), Offset(c.x + outer, y), 0.65.dp.toPx())
        }

        // Aro de aço/titânio escovado com chanfro e face frontal.
        drawCircle(
            Brush.linearGradient(listOf(Color(0xFFE2E8F0), Color(0xFF687483), Color(0xFF202833), Color(0xFFB7C2CE))),
            bezelOuter - (bezelOuter - bezelInner) / 2f, c,
            style = Stroke(width = bezelOuter - bezelInner)
        )
        drawCircle(
            Brush.sweepGradient(
                0f to Color(0xFF66717F), 0.12f to Color(0xFFE1E8F0),
                0.34f to Color(0xFF3B4552), 0.52f to Color(0xFFC4CFDA),
                0.76f to Color(0xFF303A46), 0.9f to Color(0xFFD5DEE8), 1f to Color(0xFF66717F),
                center = c
            ), (bezelOuter + bezelInner) / 2f, c,
            style = Stroke(width = (bezelOuter - bezelInner) * 0.72f)
        )
        drawCircle(Color(0xFF05080D), bezelInner, c, style = Stroke(2.2.dp.toPx()))
        drawCircle(Color(0x668D9AAA), bezelOuter, c, style = Stroke(1.dp.toPx()))

        // Seis parafusos simétricos no aro externo.
        val screwR = d * 0.009f
        for (a in floatArrayOf(270f, 330f, 30f, 90f, 150f, 210f)) {
            val rad = Math.toRadians(a.toDouble())
            val p = Offset(c.x + cos(rad).toFloat() * (bezelOuter + bezelInner) / 2f,
                c.y + sin(rad).toFloat() * (bezelOuter + bezelInner) / 2f)
            drawCircle(Color(0xFF090D13), screwR * 1.5f, Offset(p.x + 0.7.dp.toPx(), p.y + 0.9.dp.toPx()))
            drawCircle(Brush.linearGradient(listOf(Color(0xFFF1F5F9), Color(0xFF66717F), Color(0xFF252D38))), screwR, p)
            drawLine(Color(0xFF1A2029), Offset(p.x - screwR * .55f, p.y), Offset(p.x + screwR * .55f, p.y), 0.8.dp.toPx())
        }

        // Canal radial rebaixado: escala 0–30 km/L em altura completa.
        val topLeft = Offset(c.x - bandMid, c.y - bandMid)
        val arcSize = Size(bandMid * 2f, bandMid * 2f)
        drawArc(
            Brush.radialGradient(listOf(Color(0xFF252D38), Color(0xFF0B0F15), Color(0xFF05070B)), c, scaleOuter),
            start, sweep, false, topLeft, arcSize, style = Stroke(bandWidth, cap = StrokeCap.Butt)
        )

        val bands = listOf(
            Triple(0f, 5f, Color(0xFFE53935)),
            Triple(5f, 10f, Color(0xFFFB8C00)),
            Triple(10f, 15f, Color(0xFF2EAD65)),
            Triple(15f, 30f, Color(0xFF1E90FF))
        )
        bands.forEach { (from, to, color) ->
            drawArc(color.copy(alpha = 0.72f), start + sweep * from / 30f,
                sweep * (to - from) / 30f, false, topLeft, arcSize,
                style = Stroke(bandWidth * 0.30f, cap = StrokeCap.Butt))
        }

        if (activeSweep > 0.2f) {
            drawArc(color = hybrid.arcStartColor.copy(alpha = 0.20f * led),
                startAngle = start, sweepAngle = activeSweep, useCenter = false,
                topLeft = Offset(c.x - scaleOuter, c.y - scaleOuter),
                size = Size(scaleOuter * 2f, scaleOuter * 2f),
                style = Stroke(width = bandWidth + 5.dp.toPx(), cap = StrokeCap.Butt))
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color(0xFFE53935), 0.1667f to Color(0xFFFB8C00),
                    0.3333f to Color(0xFF2EAD65), 0.5f to Color(0xFF1E90FF),
                    1f to Color(0xFF1E90FF), center = c
                ),
                startAngle = start, sweepAngle = activeSweep, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = bandWidth * 0.23f, cap = StrokeCap.Butt)
            )
            drawArc(color = Color.White.copy(alpha = 0.32f * led),
                startAngle = start, sweepAngle = activeSweep, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Butt))
        }

        // Marcas principais, intermediárias e numerais da escala km/L.
        numeralPaint.textSize = (d * 0.050f).coerceIn(12f, 26f)
        shadowPaint.textSize = numeralPaint.textSize
        shadowPaint.strokeWidth = (d * 0.004f).coerceIn(1f, 2f)
        for (step in 0..60) {
            val f = step / 60f
            val angle = Math.toRadians((start + sweep * f).toDouble())
            val ux = cos(angle).toFloat()
            val uy = sin(angle).toFloat()
            val major = step % 10 == 0
            val half = step % 5 == 0
            val outerR = scaleOuter - d * 0.004f
            val innerR = when { major -> scaleOuter - bandWidth * 0.31f; half -> scaleOuter - bandWidth * 0.22f; else -> scaleOuter - bandWidth * 0.12f }
            val lit = f <= fraction + 0.003f && wake > 0.02f
            val tickColor = if (lit) Color.White.copy(alpha = 0.95f * wake) else Color(0xFFADB8C7).copy(alpha = if (major) 0.95f else 0.52f)
            drawLine(
                color = tickColor,
                start = Offset(c.x + ux * innerR, c.y + uy * innerR),
                end = Offset(c.x + ux * outerR, c.y + uy * outerR),
                strokeWidth = if (major) 2.0.dp.toPx() else if (half) 1.2.dp.toPx() else 0.7.dp.toPx()
            )
            if (major) {
                val labelR = scaleInner + bandWidth * 0.48f
                val x = c.x + ux * labelR
                val y = c.y + uy * labelR - (numeralPaint.ascent() + numeralPaint.descent()) / 2f
                val n = (step / 2).toString()
                shadowPaint.color = Color.Black.toArgb()
                drawContext.canvas.nativeCanvas.drawText(n, x + 0.8.dp.toPx(), y + 1.2.dp.toPx(), shadowPaint)
                numeralPaint.color = (if (lit) Color.White else Color(0xFFD6DEE8)).copy(alpha = wake.coerceAtLeast(0.35f)).toArgb()
                drawContext.canvas.nativeCanvas.drawText(n, x, y, numeralPaint)
            }
        }

        // Parede interna e cavidade central escura, mantendo a área livre para leitura digital e ponteiro.
        drawCircle(Brush.linearGradient(listOf(Color(0xFFB8C4D2), Color(0xFF343E4B), Color(0xFF111720))), d * 0.246f, c,
            style = Stroke(width = d * 0.022f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFF202A37), Color(0xFF080C12)), c, d * 0.235f), d * 0.232f, c)
        drawCircle(Color(0xFF9CAABD).copy(alpha = 0.52f * led), d * 0.232f, c,
            style = Stroke(width = 0.9.dp.toPx()))
        drawCircle(hybrid.techCyanBright.copy(alpha = 0.40f * controller.ignitionPulseProgress),
            d * 0.225f, c, style = Stroke(width = 2.dp.toPx()))
    }
}
