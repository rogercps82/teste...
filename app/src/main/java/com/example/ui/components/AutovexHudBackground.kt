package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode

/**
 * Evita empilhamento duplicado de fundos full-screen quando o AutovexNavHost já fornece
 * o plano de fundo fixo em fibra de carbono, mantendo compatibilidade para telas isoladas
 * em previews e testes Robolectric.
 */
private val LocalHasAutovexHudBackground = compositionLocalOf { false }

/**
 * Gera um ladrilho de fibra de carbono 2x2 diagonal twill automotiva de alto contraste técnico:
 * - Sulcos profundos de resina preta (#040608) contrastando contra filamentos trançados
 *   em diagonal (#181F28 -> #2D3846 -> #1A222C), tornando a trama inconfundivelmente visível
 *   entre e ao redor das placas metálicas usinadas.
 */
private fun buildCarbonFiberTile(tileSizePx: Int): ImageBitmap {
    val size = tileSizePx.coerceIn(14, 36)
    val s = size.toFloat()
    val half = s / 2f
    val bitmap = ImageBitmap(size, size, ImageBitmapConfig.Argb8888)
    val canvas = Canvas(bitmap)

    // 1. Base escura profunda da matriz de resina epóxi
    val basePaint = Paint().apply { color = Color(0xFF06080B) }
    canvas.drawRect(0f, 0f, s, s, basePaint)

    // Cores dos filamentos da trama 2x2 diagonal
    val trenchPaint = Paint().apply { color = Color(0xFF030406) }
    val darkStrandPaint = Paint().apply { color = Color(0xFF10151C) }
    val darkStrandSheenPaint = Paint().apply { color = Color(0xFF1A222D) }
    val brightStrandBasePaint = Paint().apply { color = Color(0xFF1D2530) }
    val brightStrandPeakPaint = Paint().apply { color = Color(0xFF303B4A) }
    val brightStrandEdgePaint = Paint().apply { color = Color(0xFF242E3B) }

    // Quadrante superior esquerdo: feixe iluminado diagonal (alto brilho metálico de fibra)
    canvas.drawRect(0.5f, 0.5f, half - 0.5f, half - 0.5f, brightStrandBasePaint)
    canvas.drawRect(1.0f, 1.0f, half - 1.0f, half * 0.62f, brightStrandPeakPaint)
    canvas.drawRect(1.0f, half * 0.62f, half - 1.0f, half - 1.0f, brightStrandEdgePaint)
    canvas.drawRect(0f, half - 1.0f, half, half, trenchPaint)
    canvas.drawRect(half - 1.0f, 0f, half, half, trenchPaint)

    // Quadrante inferior direito: continuidade do feixe iluminado diagonal
    canvas.drawRect(half + 0.5f, half + 0.5f, s - 0.5f, s - 0.5f, brightStrandBasePaint)
    canvas.drawRect(half + 1.0f, half + 1.0f, s - 1.0f, half + half * 0.62f, brightStrandPeakPaint)
    canvas.drawRect(half + 1.0f, half + half * 0.62f, s - 1.0f, s - 1.0f, brightStrandEdgePaint)
    canvas.drawRect(half, s - 1.0f, s, s, trenchPaint)
    canvas.drawRect(s - 1.0f, half, s, s, trenchPaint)

    // Quadrante superior direito: feixe cruzado em sombra
    canvas.drawRect(half + 0.5f, 0.5f, s - 0.5f, half - 0.5f, darkStrandPaint)
    canvas.drawRect(half + 1.0f, half * 0.25f, s - 1.0f, half * 0.72f, darkStrandSheenPaint)
    canvas.drawRect(half, 0f, half + 1.0f, half, trenchPaint)
    canvas.drawRect(half, half - 0.8f, s, half, trenchPaint)

    // Quadrante inferior esquerdo: feixe cruzado em sombra
    canvas.drawRect(0.5f, half + 0.5f, half - 0.5f, s - 0.5f, darkStrandPaint)
    canvas.drawRect(1.0f, half + half * 0.25f, half - 1.0f, half + half * 0.72f, darkStrandSheenPaint)
    canvas.drawRect(0f, half, 1.0f, s, trenchPaint)
    canvas.drawRect(0f, s - 0.8f, half, s, trenchPaint)

    // Micro-bisel diagonal sutil para reforçar o entrelaçamento 45° da fibra
    val weavePath = Path().apply {
        moveTo(0f, 0f)
        lineTo(half * 0.35f, 0f)
        lineTo(0f, half * 0.35f)
        close()
    }
    canvas.drawPath(weavePath, trenchPaint)

    return bitmap
}

/**
 * Substrato Industrial Automotivo em Fibra de Carbono Escura Trançada — AUTOVEX 2.0:
 * - Fundo escuro opaco em fibra de carbono 2x2 diagonal com trama claramente legível.
 * - Iluminação técnica superior neutra e vinheta lateral profunda para destacar o volume 3D
 *   das placas metálicas usinadas parafusadas sobre o chassi.
 */
@Composable
fun AutovexHudBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    if (LocalHasAutovexHudBackground.current) {
        Box(modifier = modifier.fillMaxSize(), content = content)
        return
    }

    CompositionLocalProvider(LocalHasAutovexHudBackground provides true) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val tilePx = (9.0f * density).toInt().coerceIn(14, 28)
                    val carbonTile = buildCarbonFiberTile(tilePx)
                    val carbonBrush = ShaderBrush(
                        ImageShader(
                            image = carbonTile,
                            tileModeX = TileMode.Repeated,
                            tileModeY = TileMode.Repeated
                        )
                    )

                    // Iluminação ambiente neutra de painel técnico (sem tingimento global)
                    val overheadSheen = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0x22DCE6F2),
                            0.16f to Color(0x0ADCE6F2),
                            0.55f to Color(0x14000000),
                            1.00f to Color(0x52000000)
                        ),
                        startY = 0f,
                        endY = h
                    )

                    // Vinheta lateral industrial para profundidade estrutural
                    val sideVignette = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0x5A000000),
                            0.12f to Color.Transparent,
                            0.88f to Color.Transparent,
                            1.00f to Color(0x5A000000)
                        ),
                        startX = 0f,
                        endX = w
                    )

                    onDrawBehind {
                        drawRect(color = Color(0xFF06080B), size = Size(w, h))
                        drawRect(brush = carbonBrush, size = Size(w, h))
                        drawRect(brush = overheadSheen, size = Size(w, h))
                        drawRect(brush = sideVignette, size = Size(w, h))
                    }
                },
            content = content
        )
    }
}
