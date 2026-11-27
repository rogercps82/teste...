package com.example.ui.components

import android.graphics.Bitmap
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Evita empilhamento duplicado de fundos full-screen quando o AutovexNavHost já fornece
 * o plano de fundo fixo em fibra de carbono, mantendo compatibilidade para telas isoladas
 * em previews e testes Robolectric.
 */
private val LocalHasAutovexHudBackground = compositionLocalOf { false }

/**
 * Gera um ladrilho contínuo de fibra de carbono 2x2 DIAGONAL TWILL 3D automotiva por cálculo
 * de superfície tridimensional (executado uma única vez dentro de `drawWithCache`):
 * - Matriz 4x4 real de sarja 2x2 (`[H, H, V, V]` deslocada diagonalmente a cada linha) criando
 *   nervuras diagonais contínuas a 45° — sem aparência plana de grade quadriculada.
 * - Cada feixe percorre 2 células formando um arco cilíndrico contínuo (`sin(PI * longPos)`):
 *   emerge de sob a trama cruzada com sombra de oclusão, atinge crista iluminada e mergulha novamente.
 * - Normal 3D por pixel com luz direcional superior-esquerda, micro-filamentos paralelos e
 *   sulcos profundos em resina epóxi (#030406) entre os feixes.
 */
private fun buildCarbonFiberTile(tileSizePx: Int): ImageBitmap {
    // Múltiplo exato de 4 para alinhamento perfeito da matriz 4x4 twill 2x2
    val rawSize = tileSizePx.coerceIn(36, 72)
    val size = (((rawSize + 2) / 4) * 4).coerceIn(36, 72)
    val cell = size / 4
    val cellF = cell.toFloat()
    val pixels = IntArray(size * size)

    // Vetor de luz rasante superior-esquerda (cabine automotiva — realça relevo mesmo em brilho reduzido)
    val lx = -0.68f
    val ly = -0.58f
    val lz = 0.44f
    val lLen = sqrt(lx * lx + ly * ly + lz * lz)
    val nlx = lx / lLen
    val nly = ly / lLen
    val nlz = lz / lLen

    // Half-vector para brilho especular rasante acetinado (V = (0, 0, 1))
    val hx = nlx
    val hy = nly
    val hz = nlz + 1f
    val hLen = sqrt(hx * hx + hy * hy + hz * hz)
    val nhx = hx / hLen
    val nhy = hy / hLen
    val nhz = hz / hLen

    for (py in 0 until size) {
        val row = (py / cell).coerceIn(0, 3)
        val lyLocal = (py % cell + 0.5f) / cellF

        for (px in 0 until size) {
            val col = (px / cell).coerceIn(0, 3)
            val lxLocal = (px % cell + 0.5f) / cellF

            // Sarja 2x2 diagonal: phase 0,1 = urdimbre horizontal (H) elevada; phase 2,3 = trama vertical (V) rebaixada
            val phase = (col - row + 4) % 4
            val isHorizontalTow = phase < 2

            // u = coordenada transversal ao feixe [0..1]; longPos = posição ao longo da ponte de 2 células [0..1]
            val u: Float
            val longPos: Float
            if (isHorizontalTow) {
                u = lyLocal
                longPos = (phase * 0.5f) + lxLocal * 0.5f
            } else {
                u = lxLocal
                longPos = ((phase - 2) * 0.5f) + lyLocal * 0.5f
            }

            // Perfil cilíndrico pronunciado (sulcos profundos em resina nas bordas u=0 e u=1)
            val crossSin = sin(PI * u).toFloat().coerceIn(0f, 1f)
            val crossArch = crossSin.pow(0.52f)
            val dCross = (cos(PI * u).toFloat()) * 1.32f

            // Arco longitudinal contínuo: emerge sob o cruzamento, atinge crista e mergulha sob o próximo
            val longSin = sin(PI * longPos).toFloat().coerceIn(0f, 1f)
            val longArch = 0.28f + 0.72f * longSin.pow(0.58f)
            val dLong = (cos(PI * longPos).toFloat()) * 0.86f

            // Normal 3D da superfície no espaço da tela
            var nx: Float
            var ny: Float
            val nz = 0.92f
            if (isHorizontalTow) {
                nx = -dLong * 0.76f
                ny = -dCross
            } else {
                nx = -dCross
                ny = -dLong * 0.76f
            }
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            nx /= nLen
            ny /= nLen
            val nnz = nz / nLen

            val ndotl = (nx * nlx + ny * nly + nnz * nlz).coerceIn(0f, 1f)
            val ndoth = (nx * nhx + ny * nhy + nnz * nhz).coerceIn(0f, 1f)
            val spec = ndoth.pow(9.5f)
            // Brilho rasante fino na aresta iluminada da fibra elevada
            val grazingRim = if (isHorizontalTow) {
                ((1f - u).coerceIn(0f, 1f).pow(2.4f) * longSin.pow(0.7f) * 0.085f)
            } else {
                ((1f - u).coerceIn(0f, 1f).pow(2.8f) * longSin.pow(0.8f) * 0.032f)
            }

            // Micro-filamentos longitudinais paralelos de fibra de carbono
            val filament = 0.88f + 0.12f * sin(u * PI * 6.0).toFloat()

            // Sombra sutil nos cruzamentos onde um feixe passa sob o feixe ortogonal (mais intensa na entrada/saída)
            val edgeSeamOcclusion = crossArch.pow(1.22f)
            val crossingCastShadow = if (longPos < 0.24f) {
                0.38f + 0.62f * (longPos / 0.24f)
            } else if (longPos > 0.78f) {
                0.52f + 0.48f * ((1f - longPos) / 0.22f)
            } else {
                1.0f
            }
            val tuckOcclusion = (0.24f + 0.76f * longSin.pow(0.48f)).coerceIn(0.16f, 1f) * crossingCastShadow
            val cavityShade = edgeSeamOcclusion * tuckOcclusion

            // Alternância clara entre fibras elevadas (H) e fibras rebaixadas (V)
            val orientationGain = if (isHorizontalTow) 1.12f else 0.56f
            val specGain = if (isHorizontalTow) 1.14f else 0.38f

            val baseAmbient = if (isHorizontalTow) 0.048f else 0.030f
            val diffuseEnergy = ndotl * 0.175f * orientationGain
            val specEnergy = spec * 0.170f * specGain
            val rawLum = (baseAmbient + (diffuseEnergy + specEnergy) * filament + grazingRim) * cavityShade +
                (if (isHorizontalTow) 0.018f else 0.004f) * longArch * crossArch

            // Tonalidade grafite-carbono fria automotiva legível mesmo em brilho reduzido
            val r = ((rawLum * 0.88f) * 255f).toInt().coerceIn(3, 98)
            val g = ((rawLum * 0.96f) * 255f).toInt().coerceIn(4, 108)
            val b = ((rawLum * 1.12f) * 255f).toInt().coerceIn(5, 124)

            pixels[py * size + px] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    val androidBitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    return androidBitmap.asImageBitmap()
}

/**
 * Substrato Industrial Automotivo em Fibra de Carbono 3D — AUTOVEX 2.0:
 * - Fundo escuro opaco em fibra de carbono 2x2 diagonal twill com relevo de trama evidente.
 * - Iluminação direcional superior-esquerda controlada + reflexo acetinado diagonal + vinheta profunda
 *   para separar visualmente cards em alto-relevo e preservar legibilidade absoluta de textos.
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
                    val tilePx = (22f * density).toInt().coerceIn(36, 72)
                    val carbonTile = buildCarbonFiberTile(tilePx)
                    val carbonBrush = ShaderBrush(
                        ImageShader(
                            image = carbonTile,
                            tileModeX = TileMode.Repeated,
                            tileModeY = TileMode.Repeated
                        )
                    )

                    // Iluminação direcional superior-esquerda 3D (realça a crista das fibras sem lavar)
                    val directionalSheen = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0x1EE0ECF8),
                            0.24f to Color(0x0AD2E0EE),
                            0.58f to Color(0x1C000000),
                            1.00f to Color(0x61000000)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.92f, h)
                    )

                    // Reflexo especular diagonal controlado cruzando a trama 2x2
                    val specularBand = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.30f to Color(0x0AE2ECF6),
                            0.46f to Color(0x14EEF4FB),
                            0.62f to Color.Transparent,
                            1.00f to Color.Transparent
                        ),
                        start = Offset(w * 0.08f, 0f),
                        end = Offset(w, h * 0.68f)
                    )

                    // Vinheta lateral discreta para profundidade estrutural sem ocultar a fibra nas bordas
                    val sideVignette = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0x52000000),
                            0.12f to Color.Transparent,
                            0.88f to Color.Transparent,
                            1.00f to Color(0x52000000)
                        ),
                        startX = 0f,
                        endX = w
                    )

                    onDrawBehind {
                        drawRect(color = Color(0xFF040508), size = Size(w, h))
                        drawRect(brush = carbonBrush, size = Size(w, h))
                        drawRect(brush = directionalSheen, size = Size(w, h))
                        drawRect(brush = specularBand, size = Size(w, h))
                        drawRect(brush = sideVignette, size = Size(w, h))
                    }
                },
            content = content
        )
    }
}
