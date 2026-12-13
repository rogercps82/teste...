package com.example.features.maintenance

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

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

/**
 * Diagrama vetorial de aparência tridimensional. Os quatro pneus são alvos
 * independentes de toque; a seleção coletiva é explícita e acessível.
 */
@Composable
fun TireVehicleDiagram(
    selectedTires: Set<TirePosition>,
    onTireClick: (TirePosition) -> Unit,
    onSelectAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(0xFFFF781F)
    val selected = selectedTires
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF20262C), Color(0xFF0B0E11), Color(0xFF171C21))
                    )
                )
                .border(1.dp, Color(0xFF59636C), RoundedCornerShape(18.dp))
                .padding(horizontal = 12.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.05f)
                    .semantics {
                        contentDescription =
                            "Vista superior tridimensional do veículo. Toque em um dos quatro pneus para selecioná-lo."
                    }
                    .pointerInput(selectedTires) {
                        detectTapGestures { point ->
                            val nx = (point.x / size.width).coerceIn(0f, 1f)
                            val ny = (point.y / size.height).coerceIn(0f, 1f)
                            val wheel = wheelAt(nx, ny)
                            if (wheel != null) onTireClick(wheel)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val bodyW = w * 0.39f
                val bodyLeft = cx - bodyW / 2f
                val bodyTop = h * 0.045f
                val bodyHeight = h * 0.91f

                // Sombra projetada e chassi em camadas para dar profundidade.
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.72f),
                    topLeft = Offset(bodyLeft - w * 0.018f, bodyTop + h * 0.012f),
                    size = Size(bodyW + w * 0.036f, bodyHeight),
                    cornerRadius = CornerRadius(w * 0.12f)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF303941), Color(0xFF9AA4AC), Color(0xFF3A444C))
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyHeight),
                    cornerRadius = CornerRadius(w * 0.115f)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF66727B), Color(0xFFE0E5E8), Color(0xFF69747D))
                    ),
                    topLeft = Offset(bodyLeft + w * 0.012f, bodyTop + h * 0.018f),
                    size = Size(bodyW - w * 0.024f, bodyHeight - h * 0.036f),
                    cornerRadius = CornerRadius(w * 0.105f)
                )

                // Capô dianteiro, teto e traseira com volumes destacados.
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFE4E8EA), Color(0xFF7C8992), Color(0xFF4D5962))
                    ),
                    topLeft = Offset(bodyLeft + w * 0.035f, bodyTop + h * 0.025f),
                    size = Size(bodyW - w * 0.07f, h * 0.19f),
                    cornerRadius = CornerRadius(w * 0.065f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF26323B), Color(0xFF101820), Color(0xFF35414A))
                    ),
                    topLeft = Offset(bodyLeft + w * 0.055f, bodyTop + h * 0.235f),
                    size = Size(bodyW - w * 0.11f, h * 0.49f),
                    cornerRadius = CornerRadius(w * 0.075f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF7E8B94), Color(0xFF25313A), Color(0xFF87939B))
                    ),
                    topLeft = Offset(bodyLeft + w * 0.075f, bodyTop + h * 0.255f),
                    size = Size(bodyW - w * 0.15f, h * 0.205f),
                    cornerRadius = CornerRadius(w * 0.045f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF87939B), Color(0xFF26323B), Color(0xFF6E7A83))
                    ),
                    topLeft = Offset(bodyLeft + w * 0.075f, bodyTop + h * 0.505f),
                    size = Size(bodyW - w * 0.15f, h * 0.195f),
                    cornerRadius = CornerRadius(w * 0.045f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF46525B), Color(0xFFD0D6DA), Color(0xFF59656E))
                    ),
                    topLeft = Offset(bodyLeft + w * 0.04f, bodyTop + h * 0.755f),
                    size = Size(bodyW - w * 0.08f, h * 0.16f),
                    cornerRadius = CornerRadius(w * 0.055f)
                )

                // Vincos laterais, faróis e lanternas.
                drawLine(Color.White.copy(alpha = 0.62f), Offset(bodyLeft + w * 0.025f, bodyTop + h * 0.20f), Offset(bodyLeft + w * 0.025f, bodyTop + h * 0.77f), strokeWidth = w * 0.006f)
                drawLine(Color(0xFF27313A), Offset(bodyLeft + bodyW - w * 0.025f, bodyTop + h * 0.20f), Offset(bodyLeft + bodyW - w * 0.025f, bodyTop + h * 0.77f), strokeWidth = w * 0.006f)
                drawRoundRect(Color(0xFFFFF0C8), Offset(bodyLeft + w * 0.045f, bodyTop + h * 0.015f), Size(w * 0.07f, h * 0.018f), CornerRadius(w * 0.012f))
                drawRoundRect(Color(0xFFFFF0C8), Offset(bodyLeft + bodyW - w * 0.115f, bodyTop + h * 0.015f), Size(w * 0.07f, h * 0.018f), CornerRadius(w * 0.012f))
                drawRoundRect(Color(0xFFB52D25), Offset(bodyLeft + w * 0.045f, bodyTop + h * 0.895f), Size(w * 0.07f, h * 0.018f), CornerRadius(w * 0.012f))
                drawRoundRect(Color(0xFFB52D25), Offset(bodyLeft + bodyW - w * 0.115f, bodyTop + h * 0.895f), Size(w * 0.07f, h * 0.018f), CornerRadius(w * 0.012f))

                // Quatro pneus com aro metálico; seleção acende o contorno laranja.
                TirePosition.entries.forEach { tire ->
                    val (x, y) = wheelCenter(tire)
                    val wheelW = w * 0.145f
                    val wheelH = h * 0.19f
                    val left = x * w - wheelW / 2f
                    val top = y * h - wheelH / 2f
                    drawRoundRect(
                        color = Color(0xFF050708),
                        topLeft = Offset(left - w * 0.008f, top - h * 0.008f),
                        size = Size(wheelW + w * 0.016f, wheelH + h * 0.016f),
                        cornerRadius = CornerRadius(w * 0.045f)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF343B40), Color(0xFF080A0C), Color(0xFF20272C))
                        ),
                        topLeft = Offset(left, top),
                        size = Size(wheelW, wheelH),
                        cornerRadius = CornerRadius(w * 0.04f)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFB8C0C5), Color(0xFF4B555C), Color(0xFF161B1F))
                        ),
                        topLeft = Offset(left + wheelW * 0.22f, top + wheelH * 0.13f),
                        size = Size(wheelW * 0.56f, wheelH * 0.74f),
                        cornerRadius = CornerRadius(w * 0.035f)
                    )
                    if (tire in selected) {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(left - w * 0.015f, top - h * 0.015f),
                            size = Size(wheelW + w * 0.03f, wheelH + h * 0.03f),
                            cornerRadius = CornerRadius(w * 0.05f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.012f)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TirePosition.entries.forEach { tire ->
                val isSelected = tire in selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (isSelected) Color(0xFF3A2418) else Color(0xFF20262C))
                        .border(
                            1.dp,
                            if (isSelected) accent else Color(0xFF56616A),
                            RoundedCornerShape(9.dp)
                        )
                        .clickable { onTireClick(tire) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        tire.shortLabel,
                        color = if (isSelected) accent else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        tire.label,
                        color = Color(0xFFB6C0C7),
                        fontSize = 9.sp
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF343B42))
                .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                .clickable(onClick = onSelectAll)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "SELECIONAR OS 4 PNEUS",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}

private fun wheelCenter(tire: TirePosition): Pair<Float, Float> = when (tire) {
    TirePosition.FRONT_LEFT -> 0.285f to 0.265f
    TirePosition.FRONT_RIGHT -> 0.715f to 0.265f
    TirePosition.REAR_LEFT -> 0.285f to 0.735f
    TirePosition.REAR_RIGHT -> 0.715f to 0.735f
}

private fun wheelAt(x: Float, y: Float): TirePosition? {
    return TirePosition.entries.minByOrNull { tire ->
        val (cx, cy) = wheelCenter(tire)
        val dx = abs(x - cx) / 0.16f
        val dy = abs(y - cy) / 0.22f
        dx * dx + dy * dy
    }?.takeIf { tire ->
        val (cx, cy) = wheelCenter(tire)
        abs(x - cx) <= 0.105f && abs(y - cy) <= 0.145f
    }
}
