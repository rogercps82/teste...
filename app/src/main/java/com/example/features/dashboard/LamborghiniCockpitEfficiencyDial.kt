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
import androidx.compose.ui.graphics.Brush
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

        // Very subtle recessed honeycomb texture on the instrument face.
        val hexRadius = (w * 0.012f).coerceAtLeast(2.dp.toPx())
        val hexStepX = hexRadius * 2.8f
        val hexStepY = hexRadius * 2.42f
        var rowIndex = 0
        var hexY = h * 0.12f
        while (hexY < h * 0.82f) {
            var hexX = if (rowIndex % 2 == 0) w * 0.035f else w * 0.035f + hexStepX / 2f
            while (hexX < w * 0.965f) {
                val hex = Path()
                for (side in 0..5) {
                    val a = Math.toRadians((60.0 * side) - 30.0)
                    val px = hexX + cos(a).toFloat() * hexRadius
                    val py = hexY + sin(a).toFloat() * hexRadius
                    if (side == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                }
                hex.close()
                drawPath(hex, Color(0x0C9AAAB9))
                hexX += hexStepX
            }
            hexY += hexStepY
            rowIndex++
        }

        val current = value?.takeIf { it.isFinite() }?.coerceIn(0f, 18f)
        val fraction = current?.div(18f) ?: 0f
        val segments = 54
        val segmentLength = radius * 0.125f
        val segmentWidth = (w * 0.019f).coerceIn(5.5.dp.toPx(), 9.dp.toPx())

        // Dark instrument bowl with a visible machined-metal rim.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1B242E), Color(0xFF080C11), Color(0xFF020305)),
                center = Offset(cx, cy - radius * 0.28f),
                radius = radius * 1.28f
            ),
            radius = radius * 1.04f,
            center = Offset(cx, cy)
        )
        // Cast shadow under the bezel, then outer alloy, black separation groove and inner lip.
        drawArc(
            color = Color(0xEE000000),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 1.055f, cy - radius * 1.055f + 2.dp.toPx()),
            size = Size(radius * 2.11f, radius * 2.11f),
            style = Stroke(width = (radius * 0.095f).coerceAtLeast(7.dp.toPx()))
        )
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFE6EBEF), Color(0xFF7C8995), Color(0xFF303A45), Color(0xFFBAC4CD)),
                start = Offset(cx - radius, cy - radius),
                end = Offset(cx + radius, cy + radius)
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 1.025f, cy - radius * 1.025f),
            size = Size(radius * 2.05f, radius * 2.05f),
            style = Stroke(width = (radius * 0.075f).coerceAtLeast(6.dp.toPx()))
        )
        drawArc(
            color = Color(0xFF080B0F),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.982f, cy - radius * 0.982f),
            size = Size(radius * 1.964f, radius * 1.964f),
            style = Stroke(width = (radius * 0.027f).coerceAtLeast(2.dp.toPx()))
        )
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF667482), Color(0xFF151C24), Color(0xFFB7C1CA)),
                start = Offset(cx - radius, cy),
                end = Offset(cx + radius, cy)
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.952f, cy - radius * 0.952f),
            size = Size(radius * 1.904f, radius * 1.904f),
            style = Stroke(width = (radius * 0.012f).coerceAtLeast(1.dp.toPx()))
        )
        drawArc(
            color = Color(0xFF020407),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - radius * 0.82f, cy - radius * 0.82f),
            size = Size(radius * 1.64f, radius * 1.64f),
            style = Stroke(width = (radius * 0.014f).coerceAtLeast(1.dp.toPx()))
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
            val isWarning = segmentFraction <= 7f / 18f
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
                // Each bar is a raised metal insert: contact shadow, dark sidewall, face and catchlight.
                drawRoundRect(
                    color = Color(0xE8000000),
                    topLeft = Offset(center.x - segmentWidth / 2f + 1.8.dp.toPx(), center.y - segmentLength / 2f + 2.dp.toPx()),
                    size = Size(segmentWidth, segmentLength),
                    cornerRadius = CornerRadius(segmentWidth * 0.16f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF05070A), Color(0xFF66727E), Color(0xFF111820))
                    ),
                    topLeft = Offset(center.x - segmentWidth / 2f - 0.7.dp.toPx(), center.y - segmentLength / 2f - 0.7.dp.toPx()),
                    size = Size(segmentWidth + 1.4.dp.toPx(), segmentLength + 1.4.dp.toPx()),
                    cornerRadius = CornerRadius(segmentWidth * 0.18f)
                )
                // Recessed empty slot on the right of the pointer; only reached segments receive a face.
                if (reached) {
                    drawRoundRect(
                        brush = if (isWarning) {
                            Brush.verticalGradient(
                                listOf(Color(0xFFFFB9AD), Color(0xFFFF5145), Color(0xFFE52222), Color(0xFF700A0A))
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(Color(0xFFFFFFFF), Color(0xFFE4EAF0), Color(0xFF9AA7B3), Color(0xFF53616E))
                            )
                        },
                        topLeft = Offset(center.x - segmentWidth / 2f, center.y - segmentLength / 2f),
                        size = Size(segmentWidth, segmentLength),
                        cornerRadius = CornerRadius(segmentWidth * 0.16f)
                    )
                    // Bevel highlight and lower contact shadow echo the simulator's machined bars.
                    drawRoundRect(
                        color = if (isWarning) Color(0xAAFFE2DC) else Color(0xCCFFFFFF),
                        topLeft = Offset(center.x - segmentWidth * 0.30f, center.y - segmentLength * 0.43f),
                        size = Size(segmentWidth * 0.18f, segmentLength * 0.78f),
                        cornerRadius = CornerRadius(segmentWidth * 0.08f)
                    )
                    drawLine(
                        color = if (isWarning) Color(0xFF700A0A) else Color(0xFF52606D),
                        start = Offset(center.x - segmentWidth * 0.34f, center.y + segmentLength * 0.43f),
                        end = Offset(center.x + segmentWidth * 0.34f, center.y + segmentLength * 0.43f),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }
        }

        // Fine white index marks between the main numbered graduations.
        for (index in 0..36) {
            val angle = Math.toRadians((180f + index / 36f * 180f).toDouble())
            val ux = cos(angle).toFloat()
            val uy = sin(angle).toFloat()
            val major = index % 6 == 0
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
        for (number in 0..18 step 3) {
            val angle = Math.toRadians((180f + number / 18f * 180f).toDouble())
            val labelRadius = radius * 0.685f
            val x = cx + cos(angle).toFloat() * labelRadius
            val y = cy + sin(angle).toFloat() * labelRadius + numeralPaint.textSize * 0.34f
            numeralPaint.color = if (number <= 6) {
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
            val perpendicular = Offset(-ny, nx)
            val needleBase = Offset(cx - nx * radius * 0.035f, cy - ny * radius * 0.035f)
            val needleTip = Offset(cx + nx * radius * 0.835f, cy + ny * radius * 0.57f)
            val halfWidth = radius * 0.019f
            val needleEdge = Path().apply {
                moveTo(needleBase.x + perpendicular.x * halfWidth * 1.65f, needleBase.y + perpendicular.y * halfWidth * 1.65f)
                lineTo(needleTip.x, needleTip.y)
                lineTo(needleBase.x - perpendicular.x * halfWidth * 1.65f, needleBase.y - perpendicular.y * halfWidth * 1.65f)
                close()
            }
            val needleShape = Path().apply {
                moveTo(needleBase.x + perpendicular.x * halfWidth, needleBase.y + perpendicular.y * halfWidth)
                lineTo(needleTip.x, needleTip.y)
                lineTo(needleBase.x - perpendicular.x * halfWidth, needleBase.y - perpendicular.y * halfWidth)
                close()
            }
            val needleShadow = Path().apply {
                moveTo(needleBase.x + 1.8.dp.toPx(), needleBase.y + 1.8.dp.toPx())
                lineTo(needleTip.x + 1.8.dp.toPx(), needleTip.y + 1.8.dp.toPx())
                lineTo(needleBase.x - perpendicular.x * halfWidth * 1.65f + 1.8.dp.toPx(), needleBase.y - perpendicular.y * halfWidth * 1.65f + 1.8.dp.toPx())
                close()
            }
            drawPath(needleShadow, Color(0xF5000000))
            drawPath(
                needleEdge,
                Brush.linearGradient(
                    listOf(Color(0xFF303A44), Color(0xFF070A0E), Color(0xFF8794A0)),
                    start = needleBase,
                    end = needleTip
                )
            )
            drawPath(
                needleShape,
                Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFD7DFE6), Color(0xFF778592), Color(0xFFEAF0F5)),
                    start = needleBase,
                    end = needleTip
                )
            )
            drawLine(
                color = Color(0xFFFF781F),
                start = Offset(cx + nx * radius * 0.045f, cy + ny * radius * 0.045f),
                end = needleTip,
                strokeWidth = w * 0.0025f,
                cap = StrokeCap.Round
            )
        }

        // Recessed bearing seat and raised machined center cap.
        drawCircle(Color(0xF5000000), radius * 0.082f, Offset(cx, cy + 1.dp.toPx()))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFEDF2F6), Color(0xFF7C8995), Color(0xFF171E26)),
                center = Offset(cx - radius * 0.018f, cy - radius * 0.025f),
                radius = radius * 0.09f
            ),
            radius = radius * 0.071f,
            center = Offset(cx, cy)
        )
        drawCircle(Color(0xFF05080C), radius * 0.050f, Offset(cx, cy))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFBFC9D2), Color(0xFF586572), Color(0xFF111820)),
                center = Offset(cx - radius * 0.012f, cy - radius * 0.015f),
                radius = radius * 0.05f
            ),
            radius = radius * 0.044f,
            center = Offset(cx, cy)
        )
        drawCircle(Color(0xFFFF781F), radius * 0.012f, Offset(cx, cy))
        drawCircle(
            color = Color(0x99FFFFFF),
            radius = radius * 0.063f,
            center = Offset(cx - radius * 0.006f, cy - radius * 0.006f),
            style = Stroke(width = 0.7.dp.toPx())
        )
    }
}
