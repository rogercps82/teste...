package com.example.features.dashboard

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Cockpit-only Huracan-inspired efficiency instrument.
 * The needle value is supplied already animated by HomeLamborghiniEfficiencyGauge;
 * this component is deliberately independent from the Trip Performance cluster.
 */
@Composable
internal fun LamborghiniCockpitEfficiencyDial(
    value: Float?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val numeralTypeface = androidx.compose.runtime.remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.oxanium_extrabold) }
            .getOrNull() ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    val labelPaint = androidx.compose.runtime.remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(236, 239, 244)
            textAlign = Paint.Align.CENTER
            typeface = numeralTypeface
        }
    }
    Box(modifier = modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val d = min(size.width, size.height)
            if (d < 30.dp.toPx()) return@Canvas
            val c = Offset(size.width / 2f, size.height / 2f)
            val outer = d * 0.485f
            val inner = d * 0.405f
            val face = d * 0.385f
            val sweep = 270f
            val start = 135f
            val fraction = ((value ?: 0f) / 7.5f).coerceIn(0f, 1f)

            // Machined titanium housing and recessed dial face.
            drawCircle(Color(0xFF080B10), outer, c)
            drawCircle(
                Brush.linearGradient(
                    listOf(Color(0xFFE1E5E9), Color(0xFF68717C), Color(0xFF202832), Color(0xFFB6BEC7)),
                    Offset(c.x - outer, c.y - outer),
                    Offset(c.x + outer, c.y + outer)
                ),
                outer * 0.985f, c, style = Stroke(d * 0.045f)
            )
            drawCircle(Color(0xFF10151D), inner, c)
            drawCircle(
                Brush.sweepGradient(
                    listOf(Color(0xFFFFB15C), Color(0xFFFF781F), Color(0xFFD73524), Color(0xFFFF781F))
                ),
                face, c, style = Stroke(d * 0.012f)
            )

            // Lamborghini-inspired continuous scale with crisp major divisions.
            for (i in 0..75) {
                val f = i / 75f
                val angle = Math.toRadians((start + sweep * f).toDouble())
                val ux = cos(angle).toFloat()
                val uy = sin(angle).toFloat()
                val major = i % 10 == 0
                val medium = i % 5 == 0
                val r1 = if (major) d * 0.318f else if (medium) d * 0.335f else d * 0.348f
                val r2 = d * 0.374f
                drawLine(
                    color = if (i <= fraction * 75f) Color(0xFFFF8A32) else Color(0xFFB45A35),
                    start = Offset(c.x + ux * r1, c.y + uy * r1),
                    end = Offset(c.x + ux * r2, c.y + uy * r2),
                    strokeWidth = if (major) d * 0.0065f else d * 0.0024f
                )
            }

            val native = drawContext.canvas.nativeCanvas
            val oldSize = labelPaint.textSize
            labelPaint.textSize = d * 0.060f
            for (i in 0..7) {
                val f = i / 7.5f
                val angle = Math.toRadians((start + sweep * f).toDouble())
                val r = d * 0.275f
                val x = c.x + cos(angle).toFloat() * r
                val y = c.y + sin(angle).toFloat() * r + labelPaint.textSize * 0.34f
                labelPaint.color = if (i >= 6) android.graphics.Color.rgb(255, 112, 48)
                    else android.graphics.Color.rgb(238, 241, 245)
                native.drawText(i.toString(), x, y, labelPaint)
            }
            labelPaint.textSize = oldSize

            // Animated, tapered metallic pointer with orange edge and bright core.
            val needleAngle = Math.toRadians((start + sweep * fraction).toDouble())
            val nx = cos(needleAngle).toFloat()
            val ny = sin(needleAngle).toFloat()
            val px = -ny
            val py = nx
            val baseR = d * 0.055f
            val tipR = d * 0.355f
            val halfBase = d * 0.012f
            val needle = Path().apply {
                moveTo(c.x + nx * baseR + px * halfBase, c.y + ny * baseR + py * halfBase)
                lineTo(c.x + nx * tipR, c.y + ny * tipR)
                lineTo(c.x + nx * baseR - px * halfBase, c.y + ny * baseR - py * halfBase)
                close()
            }
            drawPath(needle, Color(0xFFFF781F))
            drawLine(
                Color(0xFFFFF2DF),
                Offset(c.x + nx * (d * 0.075f), c.y + ny * (d * 0.075f)),
                Offset(c.x + nx * tipR, c.y + ny * tipR),
                strokeWidth = d * 0.0045f
            )
            drawCircle(Color(0xFF080B10), d * 0.040f, c)
            drawCircle(Color(0xFFBBC4CE), d * 0.026f, c)
            drawCircle(Color(0xFFFF781F), d * 0.010f, c)
        }
    }
}
