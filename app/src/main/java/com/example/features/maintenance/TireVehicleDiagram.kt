package com.example.features.maintenance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class TirePosition(val label: String, val shortLabel: String) {
    FRONT_LEFT("Dianteiro esquerdo", "DE"),
    FRONT_RIGHT("Dianteiro direito", "DD"),
    REAR_LEFT("Traseiro esquerdo", "TE"),
    REAR_RIGHT("Traseiro direito", "TD");

    companion object {
        val all: Set<TirePosition> = entries.toSet()
        fun fromNormalizedPoint(x: Float, y: Float): TirePosition? {
            val left = x < 0.5f
            val front = y < 0.5f
            return when {
                front && left -> FRONT_LEFT
                front && !left -> FRONT_RIGHT
                !front && left -> REAR_LEFT
                else -> REAR_RIGHT
            }
        }
    }
}

/** Vista superior técnica e holográfica, com quatro pneus individualmente selecionáveis. */
@Composable
fun TireVehicleDiagram(
    selectedTires: Set<TirePosition>,
    onTireClick: (TirePosition) -> Unit,
    onSelectAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cyan = Color(0xFF63D7E8)
    val orange = Color(0xFFFF781F)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF101B22), Color(0xFF05090D), Color(0xFF111920))))
                .border(1.dp, Color(0xFF46616B), RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier.fillMaxWidth().aspectRatio(1.08f)
                    .semantics { contentDescription = "Diagrama holográfico técnico do Sandero em vista superior. Toque em um dos quatro pneus para selecionar." }
                    .pointerInput(selectedTires) {
                        detectTapGestures { point ->
                            val nx = (point.x / size.width).coerceIn(0f, 1f)
                            val ny = (point.y / size.height).coerceIn(0f, 1f)
                            wheelAt(nx, ny)?.let(onTireClick)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val grid = Color(0xFF4B9EAD).copy(alpha = 0.13f)
                for (i in 1..7) drawLine(grid, Offset(w * i / 8f, h * 0.035f), Offset(w * i / 8f, h * 0.965f), w * 0.0018f)
                for (i in 1..8) drawLine(grid, Offset(w * 0.035f, h * i / 9f), Offset(w * 0.965f, h * i / 9f), w * 0.0018f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF2A8FA2).copy(alpha = 0.2f), Color.Transparent), Offset(cx, h * 0.5f), w * 0.48f), w * 0.48f, Offset(cx, h * 0.5f))
                drawCircle(cyan.copy(alpha = 0.2f), w * 0.43f, Offset(cx, h * 0.5f), style = Stroke(w * 0.0018f))

                val body = Path().apply {
                    moveTo(cx, h * 0.055f)
                    cubicTo(w * 0.405f, h * 0.055f, w * 0.335f, h * 0.085f, w * 0.312f, h * 0.185f)
                    lineTo(w * 0.285f, h * 0.315f)
                    lineTo(w * 0.285f, h * 0.735f)
                    cubicTo(w * 0.285f, h * 0.855f, w * 0.355f, h * 0.925f, cx, h * 0.94f)
                    cubicTo(w * 0.645f, h * 0.925f, w * 0.715f, h * 0.855f, w * 0.715f, h * 0.735f)
                    lineTo(w * 0.715f, h * 0.315f)
                    lineTo(w * 0.688f, h * 0.185f)
                    cubicTo(w * 0.665f, h * 0.085f, w * 0.595f, h * 0.055f, cx, h * 0.055f)
                    close()
                }
                drawPath(body, Brush.horizontalGradient(listOf(Color(0xFF263A43), Color(0xFF8DA8B0), Color(0xFF344B55))))
                drawPath(body, cyan.copy(alpha = 0.82f), style = Stroke(w * 0.006f))
                drawPath(body, Color.White.copy(alpha = 0.22f), style = Stroke(w * 0.0018f))

                val hood = Path().apply {
                    moveTo(w * 0.355f, h * 0.105f); quadraticTo(cx, h * 0.075f, w * 0.645f, h * 0.105f)
                    lineTo(w * 0.625f, h * 0.245f); quadraticTo(cx, h * 0.275f, w * 0.375f, h * 0.245f); close()
                }
                drawPath(hood, Brush.verticalGradient(listOf(Color(0xFFB5CBD0), Color(0xFF536D76), Color(0xFF243A43))))
                drawPath(hood, cyan.copy(alpha = 0.48f), style = Stroke(w * 0.0025f))
                val glass = Path().apply {
                    moveTo(w * 0.365f, h * 0.285f); quadraticTo(cx, h * 0.255f, w * 0.635f, h * 0.285f)
                    lineTo(w * 0.615f, h * 0.435f); quadraticTo(cx, h * 0.455f, w * 0.385f, h * 0.435f); close()
                }
                drawPath(glass, Brush.verticalGradient(listOf(Color(0xFF8ABBC5), Color(0xFF18323D), Color(0xFF0B1820))))
                drawPath(glass, cyan.copy(alpha = 0.68f), style = Stroke(w * 0.003f))
                val roof = Path().apply {
                    moveTo(w * 0.385f, h * 0.465f); quadraticTo(cx, h * 0.445f, w * 0.615f, h * 0.465f)
                    lineTo(w * 0.615f, h * 0.655f); quadraticTo(cx, h * 0.675f, w * 0.385f, h * 0.655f); close()
                }
                drawPath(roof, Brush.horizontalGradient(listOf(Color(0xFF233C46), Color(0xFF78949D), Color(0xFF233C46))))
                drawPath(roof, cyan.copy(alpha = 0.54f), style = Stroke(w * 0.0028f))
                val rear = Path().apply {
                    moveTo(w * 0.385f, h * 0.685f); quadraticTo(cx, h * 0.665f, w * 0.615f, h * 0.685f)
                    lineTo(w * 0.635f, h * 0.805f); quadraticTo(cx, h * 0.835f, w * 0.365f, h * 0.805f); close()
                }
                drawPath(rear, Brush.verticalGradient(listOf(Color(0xFF203A45), Color(0xFF8EBBC3), Color(0xFF152A33))))
                drawPath(rear, cyan.copy(alpha = 0.55f), style = Stroke(w * 0.0028f))
                drawLine(cyan.copy(alpha = 0.54f), Offset(w * 0.305f, h * 0.3f), Offset(w * 0.305f, h * 0.72f), w * 0.0025f)
                drawLine(cyan.copy(alpha = 0.54f), Offset(w * 0.695f, h * 0.3f), Offset(w * 0.695f, h * 0.72f), w * 0.0025f)
                drawLine(Color(0xFFFFE3B8), Offset(w * 0.385f, h * 0.073f), Offset(w * 0.615f, h * 0.073f), w * 0.007f)
                drawLine(Color(0xFFFF5D48), Offset(w * 0.385f, h * 0.925f), Offset(w * 0.615f, h * 0.925f), w * 0.007f)

                TirePosition.entries.forEach { tire ->
                    val (nx, ny) = wheelCenter(tire)
                    val center = Offset(nx * w, ny * h)
                    val ww = w * 0.142f
                    val wh = h * 0.178f
                    val left = center.x - ww / 2f
                    val top = center.y - wh / 2f
                    val active = tire in selectedTires
                    if (active) drawRoundRect(
                        Brush.radialGradient(listOf(orange.copy(alpha = 0.44f), orange.copy(alpha = 0.04f), Color.Transparent), center, ww * 1.35f),
                        Offset(left - ww * 0.25f, top - wh * 0.18f), Size(ww * 1.5f, wh * 1.36f), CornerRadius(w * 0.045f)
                    )
                    drawRoundRect(Color(0xFF020507), Offset(left - w * 0.006f, top - h * 0.006f), Size(ww + w * 0.012f, wh + h * 0.012f), CornerRadius(w * 0.035f))
                    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF080C10), Color(0xFF343E44), Color(0xFF080C10))), Offset(left, top), Size(ww, wh), CornerRadius(w * 0.032f))
                    for (groove in 1..7) {
                        val gy = top + wh * groove / 8f
                        drawLine(Color(0xFF8B969B).copy(alpha = 0.46f), Offset(left + ww * 0.12f, gy), Offset(left + ww * 0.88f, gy), w * 0.0022f)
                    }
                    val rr = min(ww, wh) * 0.31f
                    drawCircle(Color(0xFF101B21), rr * 1.17f, center)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFD4E3E7), Color(0xFF71858D), Color(0xFF263840)), center, rr * 1.25f), rr, center)
                    drawCircle(Color(0xFF18272E), rr * 0.72f, center)
                    for (spoke in 0 until 8) {
                        val angle = spoke * (Math.PI / 4.0)
                        val dx = cos(angle).toFloat(); val dy = sin(angle).toFloat()
                        drawLine(Color(0xFFD6E4E7).copy(alpha = 0.82f), Offset(center.x + dx * rr * 0.18f, center.y + dy * rr * 0.18f), Offset(center.x + dx * rr * 0.66f, center.y + dy * rr * 0.66f), w * 0.0032f)
                    }
                    drawCircle(Color(0xFFE0EAEC), rr * 0.17f, center)
                    drawRoundRect(if (active) orange else cyan.copy(alpha = 0.62f), Offset(left - w * if (active) 0.014f else 0.004f, top - h * if (active) 0.014f else 0.004f), Size(ww + w * if (active) 0.028f else 0.008f, wh + h * if (active) 0.028f else 0.008f), CornerRadius(w * 0.04f), style = Stroke(w * if (active) 0.006f else 0.002f))
                }
                drawLine(cyan.copy(alpha = 0.55f), Offset(cx, h * 0.015f), Offset(cx, h * 0.045f), w * 0.002f)
                drawLine(cyan.copy(alpha = 0.55f), Offset(cx, h * 0.955f), Offset(cx, h * 0.985f), w * 0.002f)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TirePosition.entries.forEach { tire ->
                val active = tire in selectedTires
                Column(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (active) Color(0xFF382316) else Color(0xFF18232A))
                        .border(1.dp, if (active) orange else Color(0xFF42606A), RoundedCornerShape(8.dp))
                        .clickable { onTireClick(tire) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(tire.shortLabel, color = if (active) orange else cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(tire.label, color = Color(0xFFBAC8CD), fontSize = 9.sp)
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                .background(Color(0xFF1B2A32)).border(1.dp, orange.copy(alpha = 0.8f), RoundedCornerShape(9.dp))
                .clickable(onClick = onSelectAll).padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("SELECIONAR OS 4 PNEUS", color = Color(0xFFFFC08E), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

private fun wheelCenter(tire: TirePosition): Pair<Float, Float> = when (tire) {
    TirePosition.FRONT_LEFT -> 0.245f to 0.265f
    TirePosition.FRONT_RIGHT -> 0.755f to 0.265f
    TirePosition.REAR_LEFT -> 0.245f to 0.735f
    TirePosition.REAR_RIGHT -> 0.755f to 0.735f
}
private fun wheelAt(x: Float, y: Float): TirePosition? = TirePosition.entries.firstOrNull { tire ->
    val (cx, cy) = wheelCenter(tire)
    abs(x - cx) <= 0.105f && abs(y - cy) <= 0.135f
}
