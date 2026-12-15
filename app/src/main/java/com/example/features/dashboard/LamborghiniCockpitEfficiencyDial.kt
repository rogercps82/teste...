package com.example.features.dashboard

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Cockpit-only semicircular efficiency cluster.
 * The needle and segmented bars share the same 0..35 km/L value.
 */
@Composable
internal fun LamborghiniCockpitEfficiencyDial(
    value: Float?,
    modifier: Modifier = Modifier
) {
    val numeralPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(236, 240, 245)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.91f
        val radius = min(w * 0.435f, h * 0.84f)
        if (radius < 24.dp.toPx()) return@Canvas

        val normalized = (value ?: 0f).coerceIn(0f, 35f)
        val fraction = normalized / 35f
        val segments = 70
        val segmentLength = radius * 0.105f
        val segmentWidth = (w * 0.0125f).coerceIn(3.dp.toPx(), 7.dp.toPx())

        // Dark recessed face and subtle metallic outer arc.
        drawArc(
            color = Color(0xFF26313D),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = w * 0.006f)
        )
        drawArc(
            color = Color(0xFF9AA5B1),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 1.045f, cy - radius * 1.045f),
            size = Size(radius * 2.09f, radius * 2.09f),
            style = Stroke(width = w * 0.003f)
        )

        // Seventy individual radial bars; illumination stops exactly at the needle.
        for (index in 0 until segments) {
            val segmentFraction = (index + 0.5f) / segments
            val angle = 180f + 180f * segmentFraction
            val radians = Math.toRadians(angle.toDouble())
            val center = Offset(
                x = cx + cos(radians).toFloat() * radius * 0.91f,
                y = cy + sin(radians).toFloat() * radius * 0.91f
            )
            val filled = segmentFraction <= fraction
            val zoneColor = when {
                !filled -> Color(0xFF303A46)
                segmentFraction <= 7f / 35f -> Color(0xFFFF432F)
                segmentFraction <= 22f / 35f -> Color(0xFFE2E8EF)
                else -> Color(0xFF9AA8B7)
            }
            val glow = filled && segmentFraction <= 7f / 35f
            if (glow) {
                drawLine(
                    color = Color(0x66FF3D2E),
                    start = Offset(cx + cos(radians).toFloat() * radius * 0.84f, cy + sin(radians).toFloat() * radius * 0.84f),
                    end = Offset(cx + cos(radians).toFloat() * radius * 0.98f, cy + sin(radians).toFloat() * radius * 0.98f),
                    strokeWidth = segmentWidth * 2.1f
                )
            }
            rotate(degrees = angle + 90f, pivot = center) {
                drawRoundRect(
                    color = zoneColor,
                    topLeft = Offset(center.x - segmentWidth / 2f, center.y - segmentLength / 2f),
                    size = Size(segmentWidth, segmentLength),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(segmentWidth * 0.16f)
                )
                if (filled) {
                    drawRoundRect(
                        color = if (segmentFraction <= 7f / 35f) Color(0xFFFFA18A) else Color(0x99FFFFFF),
                        topLeft = Offset(center.x - segmentWidth * 0.12f, center.y - segmentLength * 0.42f),
                        size = Size(segmentWidth * 0.24f, segmentLength * 0.84f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(segmentWidth * 0.1f)
                    )
                }
            }
        }

        // Numeric scale: 0, 5, 10, 15, 20, 25, 30, 35.
        val native = drawContext.canvas.nativeCanvas
        val oldSize = numeralPaint.textSize
        for (number in 0..35 step 5) {
            val angle = Math.toRadians((180f + number / 35f * 180f).toDouble())
            val labelRadius = radius * 0.69f
            val x = cx + cos(angle).toFloat() * labelRadius
            val y = cy + sin(angle).toFloat() * labelRadius + oldSize * 0.28f
            numeralPaint.textSize = (w * 0.035f).coerceIn(11.dp.toPx(), 18.dp.toPx())
            numeralPaint.color = if (number <= 7) android.graphics.Color.rgb(255, 112, 78)
                else android.graphics.Color.rgb(235, 239, 244)
            native.drawText(number.toString(), x, y, numeralPaint)
        }
        numeralPaint.textSize = (w * 0.024f).coerceIn(9.dp.toPx(), 12.dp.toPx())
        numeralPaint.color = android.graphics.Color.rgb(174, 184, 196)
        native.drawText("km/L", cx - radius * 0.83f, cy - radius * 0.03f, numeralPaint)
        native.drawText("km/L", cx + radius * 0.83f, cy - radius * 0.03f, numeralPaint)
        numeralPaint.textSize = oldSize

        // Single silver needle, anchored at the bottom center and pointing to the value.
        val needleAngle = Math.toRadians((180f + fraction * 180f).toDouble())
        val nx = cos(needleAngle).toFloat()
        val ny = sin(needleAngle).toFloat()
        val tip = Offset(cx + nx * radius * 0.89f, cy + ny * radius * 0.89f)
        val side = Offset(-ny, nx)
        val base = radius * 0.055f
        val halfWidth = radius * 0.018f
        val needle = Path().apply {
            moveTo(cx + nx * base + side.x * halfWidth, cy + ny * base + side.y * halfWidth)
            lineTo(tip.x, tip.y)
            lineTo(cx + nx * base - side.x * halfWidth, cy + ny * base - side.y * halfWidth)
            close()
        }
        drawPath(needle, Color(0xFFE7EDF4))
        drawLine(
            color = Color(0xFFFF781F),
            start = Offset(cx + nx * (base + radius * 0.01f), cy + ny * (base + radius * 0.01f)),
            end = tip,
            strokeWidth = w * 0.0028f
        )
        drawCircle(Color(0xFF080C12), radius * 0.052f, Offset(cx, cy))
        drawCircle(Color(0xFFBFC8D2), radius * 0.035f, Offset(cx, cy))
        drawCircle(Color(0xFFFF781F), radius * 0.012f, Offset(cx, cy))
    }
}
