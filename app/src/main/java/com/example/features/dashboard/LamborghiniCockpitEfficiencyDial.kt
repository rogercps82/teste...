package com.example.features.dashboard

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Semicircular automotive instrument scale for the AUTOVEX Cockpit.
 * Segment fill, needle angle and central numeric value use the same real km/L value.
 */
@Composable
internal fun LamborghiniCockpitEfficiencyDial(
    value: Float?,
    modifier: Modifier = Modifier
) {
    val numeralPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(238, 242, 247)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
            isSubpixelText = true
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.925f
        val radius = min(w * 0.455f, h * 0.91f)
        if (radius < 24.dp.toPx()) return@Canvas

        val current = value?.takeIf { it.isFinite() }?.coerceIn(0f, 35f)
        val fraction = current?.div(35f) ?: 0f
        val segments = 52
        val segmentLength = radius * 0.125f
        val segmentWidth = (w * 0.0145f).coerceIn(4.dp.toPx(), 7.dp.toPx())

        // Deep instrument face, double metallic bezel and recessed inner track.
        drawArc(
            color = Color(0xFF05080D),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 1.045f, cy - radius * 1.045f),
            size = Size(radius * 2.09f, radius * 2.09f),
            style = Stroke(width = w * 0.018f)
        )
        drawArc(
            color = Color(0xFF9EABB8),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = w * 0.0045f)
        )
        drawArc(
            color = Color(0xFF35414E),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.82f, cy - radius * 0.82f),
            size = Size(radius * 1.64f, radius * 1.64f),
            style = Stroke(width = w * 0.0025f)
        )

        // Broad, individually separated radial segments, like an OEM performance cluster.
        for (index in 0 until segments) {
            val segmentFraction = (index + 0.5f) / segments
            val angle = 180f + 180f * segmentFraction
            val radians = Math.toRadians(angle.toDouble())
            val ux = cos(radians).toFloat()
            val uy = sin(radians).toFloat()
            val center = Offset(
                cx + ux * radius * 0.91f,
                cy + uy * radius * 0.91f
            )
            val reached = current != null && segmentFraction <= fraction
            val isWarning = segmentFraction <= 7f / 35f
            val baseColor = when {
                reached && isWarning -> Color(0xFFFF4938)
                reached -> Color(0xFFE8EDF3)
                isWarning -> Color(0xFF4B2528)
                else -> Color(0xFF28323D)
            }

            if (reached && isWarning) {
                drawLine(
                    color = Color(0x55FF392B),
                    start = Offset(cx + ux * radius * 0.84f, cy + uy * radius * 0.84f),
                    end = Offset(cx + ux * radius * 0.985f, cy + uy * radius * 0.985f),
                    strokeWidth = segmentWidth * 2.2f,
                    cap = StrokeCap.Round
                )
            }

            rotate(degrees = angle + 90f, pivot = center) {
                drawRoundRect(
                    color = baseColor,
                    topLeft = Offset(center.x - segmentWidth / 2f, center.y - segmentLength / 2f),
                    size = Size(segmentWidth, segmentLength),
                    cornerRadius = CornerRadius(segmentWidth * 0.12f)
                )
                if (reached) {
                    drawRoundRect(
                        color = if (isWarning) Color(0xFFFFA69A) else Color(0xBFFFFFFF),
                        topLeft = Offset(center.x - segmentWidth * 0.13f, center.y - segmentLength * 0.43f),
                        size = Size(segmentWidth * 0.26f, segmentLength * 0.86f),
                        cornerRadius = CornerRadius(segmentWidth * 0.08f)
                    )
                }
            }
        }

        // Fine white index marks between the main numbered graduations.
        for (index in 0..35) {
            val angle = Math.toRadians((180f + index / 35f * 180f).toDouble())
            val ux = cos(angle).toFloat()
            val uy = sin(angle).toFloat()
            val major = index % 5 == 0
            val inner = radius * if (major) 0.755f else 0.785f
            val outer = radius * 0.81f
            drawLine(
                color = if (major) Color(0xFFDCE3EA) else Color(0xFF71808E),
                start = Offset(cx + ux * inner, cy + uy * inner),
                end = Offset(cx + ux * outer, cy + uy * outer),
                strokeWidth = if (major) w * 0.004f else w * 0.0018f,
                cap = StrokeCap.Round
            )
        }

        // Numeric graduations around the arc.
        val native = drawContext.canvas.nativeCanvas
        numeralPaint.textSize = (w * 0.043f).coerceIn(12.dp.toPx(), 19.dp.toPx())
        for (number in 0..35 step 5) {
            val angle = Math.toRadians((180f + number / 35f * 180f).toDouble())
            val labelRadius = radius * 0.685f
            val x = cx + cos(angle).toFloat() * labelRadius
            val y = cy + sin(angle).toFloat() * labelRadius + numeralPaint.textSize * 0.34f
            numeralPaint.color = if (number == 0 || number == 5) {
                android.graphics.Color.rgb(255, 103, 82)
            } else {
                android.graphics.Color.rgb(235, 240, 246)
            }
            native.drawText(number.toString(), x, y, numeralPaint)
        }
        numeralPaint.textSize = (w * 0.026f).coerceIn(9.dp.toPx(), 12.dp.toPx())
        numeralPaint.color = android.graphics.Color.rgb(173, 185, 197)
        native.drawText("km/L", cx - radius * 0.86f, cy - radius * 0.035f, numeralPaint)
        native.drawText("km/L", cx + radius * 0.86f, cy - radius * 0.035f, numeralPaint)

        // Short metallic pointer, as specified for the Huracán-inspired reference cluster.
        if (current != null) {
            val needleAngle = Math.toRadians((180f + fraction * 180f).toDouble())
            val nx = cos(needleAngle).toFloat()
            val ny = sin(needleAngle).toFloat()
            val pivot = Offset(cx, cy)
            val tip = Offset(cx + nx * radius * 0.57f, cy + ny * radius * 0.57f)
            val base = Offset(cx - nx * radius * 0.075f, cy - ny * radius * 0.075f)

            drawLine(
                color = Color(0x99000000),
                start = base,
                end = tip,
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFE8EDF3),
                start = base,
                end = tip,
                strokeWidth = w * 0.010f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFFF781F),
                start = Offset(cx + nx * radius * 0.045f, cy + ny * radius * 0.045f),
                end = tip,
                strokeWidth = w * 0.0028f,
                cap = StrokeCap.Round
            )
            val needleTail = Path().apply {
                moveTo(cx - nx * radius * 0.10f, cy - ny * radius * 0.10f)
                lineTo(cx - nx * radius * 0.065f - ny * radius * 0.014f, cy - ny * radius * 0.065f + nx * radius * 0.014f)
                lineTo(cx - nx * radius * 0.065f + ny * radius * 0.014f, cy - ny * radius * 0.065f - nx * radius * 0.014f)
                close()
            }
            drawPath(needleTail, Color(0xFFBFC9D4))
        }

        // Metallic center pivot.
        drawCircle(Color(0xFF020408), radius * 0.067f, Offset(cx, cy))
        drawCircle(Color(0xFF9CAAB8), radius * 0.048f, Offset(cx, cy))
        drawCircle(Color(0xFFE3E9EF), radius * 0.029f, Offset(cx, cy))
        drawCircle(Color(0xFFFF781F), radius * 0.012f, Offset(cx, cy))
    }
}
