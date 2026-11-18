package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Fundo Automotivo Tecnológico Premium:
 * - Preto profundo automotivo (#06080A / #090C11).
 * - Linhas de circuito eletrônico com ângulos a 45 graus.
 * - Elementos HUD discretos (retículas de mira, anéis orbitais e grid de telemetria).
 * - Camadas de profundidade atmosférica com iluminação ciano e âmbar contida.
 */
@Composable
fun AutovexHudBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF090C10),
                        Color(0xFF050709),
                        Color(0xFF030406),
                        Color(0xFF070A0E)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Grid tecnológico com pontos e traços milimétricos discretos
            val step = 44f
            var gx = 0f
            while (gx < w) {
                drawLine(
                    color = Color(0x0700E5FF),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 0.8f
                )
                gx += step
            }

            var gy = 0f
            while (gy < h) {
                drawLine(
                    color = Color(0x0700E5FF),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 0.8f
                )
                gy += step
            }

            // 2. Anéis HUD orbitais na baía do veículo holográfico (topo direito)
            val bayCenter = Offset(w * 0.74f, h * 0.16f)

            // Anel externo com traços segmentados
            drawCircle(
                color = Color(0x2200E5FF),
                radius = 165f,
                center = bayCenter,
                style = Stroke(width = 1.2f)
            )
            drawCircle(
                color = Color(0x20FF6600),
                radius = 215f,
                center = bayCenter,
                style = Stroke(width = 1.5f)
            )
            drawCircle(
                color = Color(0x1000E5FF),
                radius = 280f,
                center = bayCenter,
                style = Stroke(width = 1f)
            )

            // Retícula de mira discreta no centro da baía
            drawLine(
                color = Color(0x2500E5FF),
                start = Offset(bayCenter.x - 40f, bayCenter.y),
                end = Offset(bayCenter.x + 40f, bayCenter.y),
                strokeWidth = 1f
            )
            drawLine(
                color = Color(0x2500E5FF),
                start = Offset(bayCenter.x, bayCenter.y - 40f),
                end = Offset(bayCenter.x, bayCenter.y + 40f),
                strokeWidth = 1f
            )

            // 3. Traçado de circuito automotivo angular a 45°
            val circuitPath1 = Path().apply {
                moveTo(w * 0.04f, h * 0.08f)
                lineTo(w * 0.32f, h * 0.08f)
                lineTo(w * 0.40f, h * 0.12f)
                lineTo(w * 0.82f, h * 0.12f)
            }
            drawPath(
                path = circuitPath1,
                brush = Brush.horizontalGradient(
                    listOf(Color(0x12FF6600), Color(0x24FF7700), Color(0x12FF6600))
                ),
                style = Stroke(width = 1.5f, cap = StrokeCap.Round)
            )

            val circuitPath2 = Path().apply {
                moveTo(w * 0.02f, h * 0.46f)
                lineTo(w * 0.18f, h * 0.46f)
                lineTo(w * 0.25f, h * 0.50f)
                lineTo(w * 0.60f, h * 0.50f)
            }
            drawPath(
                path = circuitPath2,
                brush = Brush.horizontalGradient(
                    listOf(Color(0x1000E5FF), Color(0x2200E5FF), Color(0x0800E5FF))
                ),
                style = Stroke(width = 1.2f, cap = StrokeCap.Round)
            )

            // Brilho difuso ambiental contido (gradientes radiais suaves)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1800E5FF), Color.Transparent),
                    center = bayCenter,
                    radius = 360f
                ),
                radius = 360f,
                center = bayCenter
            )

            val midGlow = Offset(w * 0.35f, h * 0.54f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x12FF6600), Color.Transparent),
                    center = midGlow,
                    radius = 380f
                ),
                radius = 380f,
                center = midGlow
            )
        }

        content()
    }
}
