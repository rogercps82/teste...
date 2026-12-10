package com.example.features.trips

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal val ClusterBlack = Color(0xFF000000)
internal val ClusterMetallicFrame = Color(0xFF3A414D)
internal val ClusterMetallicTrack = Color(0xFF151921)
internal val ClusterNeonOrange = Color(0xFFFF781F)
internal val ClusterAmber = Color(0xFFFFB800)
internal val ClusterRedline = Color(0xFFFF2A2A)
internal val ClusterNeonGreen = Color(0xFF39FF14)
internal val ClusterMutedLabel = Color(0xFF9EA7B5)
internal val ClusterGold = Color(0xFFD4AF37)
internal val ClusterGoldBright = Color(0xFFF6D97A)
internal val ClusterGoldDark = Color(0xFF7D5C16)

/**
 * Gera ladrilho exclusivo do Trip Performance em fibra de carbono 2x2 diagonal twill 3D escura
 * com micro-filamentos e reflexo rasante dourado, substituindo o fundo preto plano apenas no cluster.
 */
internal fun buildDarkGoldCarbonShaderBrush(tileSizePx: Int): ShaderBrush {
    val rawSize = tileSizePx.coerceIn(40, 80)
    val size = (((rawSize + 2) / 4) * 4).coerceIn(40, 80)
    val cell = size / 4
    val cellF = cell.toFloat()
    val pixels = IntArray(size * size)

    val lx = -0.66f
    val ly = -0.60f
    val lz = 0.45f
    val lLen = sqrt(lx * lx + ly * ly + lz * lz)
    val nlx = lx / lLen
    val nly = ly / lLen
    val nlz = lz / lLen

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

            val phase = (col - row + 4) % 4
            val isHorizontalTow = phase < 2

            val u: Float
            val longPos: Float
            if (isHorizontalTow) {
                u = lyLocal
                longPos = (phase * 0.5f) + lxLocal * 0.5f
            } else {
                u = lxLocal
                longPos = ((phase - 2) * 0.5f) + lyLocal * 0.5f
            }

            val crossSin = sin(PI * u).toFloat().coerceIn(0f, 1f)
            val crossArch = crossSin.pow(0.50f)
            val dCross = (cos(PI * u).toFloat()) * 1.42f

            val longSin = sin(PI * longPos).toFloat().coerceIn(0f, 1f)
            val longArch = 0.24f + 0.76f * longSin.pow(0.56f)
            val dLong = (cos(PI * longPos).toFloat()) * 0.90f

            var nx: Float
            var ny: Float
            val nz = 0.90f
            if (isHorizontalTow) {
                nx = -dLong * 0.78f
                ny = -dCross
            } else {
                nx = -dCross
                ny = -dLong * 0.78f
            }
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            nx /= nLen
            ny /= nLen
            val nnz = nz / nLen

            val ndotl = (nx * nlx + ny * nly + nnz * nlz).coerceIn(0f, 1f)
            val ndoth = (nx * nhx + ny * nhy + nnz * nhz).coerceIn(0f, 1f)
            val spec = ndoth.pow(8.5f)

            val grazingRim = if (isHorizontalTow) {
                ((1f - u).coerceIn(0f, 1f).pow(2.3f) * longSin.pow(0.65f) * 0.095f)
            } else {
                ((1f - u).coerceIn(0f, 1f).pow(2.8f) * longSin.pow(0.8f) * 0.032f)
            }

            val filament = 0.86f + 0.14f * sin(u * PI * 6.0).toFloat()

            val edgeSeamOcclusion = crossArch.pow(1.26f)
            val crossingCastShadow = if (longPos < 0.24f) {
                0.34f + 0.66f * (longPos / 0.24f)
            } else if (longPos > 0.78f) {
                0.48f + 0.52f * ((1f - longPos) / 0.22f)
            } else {
                1.0f
            }
            val tuckOcclusion = (0.22f + 0.78f * longSin.pow(0.46f)).coerceIn(0.14f, 1f) * crossingCastShadow
            val cavityShade = edgeSeamOcclusion * tuckOcclusion

            val orientationGain = if (isHorizontalTow) 1.18f else 0.52f
            val specGain = if (isHorizontalTow) 1.24f else 0.36f

            val baseAmbient = if (isHorizontalTow) 0.044f else 0.024f
            val diffuseEnergy = ndotl * 0.185f * orientationGain
            val specEnergy = spec * 0.185f * specGain
            val rawLum = (baseAmbient + (diffuseEnergy + specEnergy) * filament + grazingRim) * cavityShade +
                (if (isHorizontalTow) 0.018f else 0.003f) * longArch * crossArch

            val goldStrandDist = abs(u - 0.80f)
            val isGoldMicroWeft = isHorizontalTow && phase == 0 && goldStrandDist < 0.105f
            val goldThreadStrength = if (isGoldMicroWeft) {
                (1f - goldStrandDist / 0.105f).pow(1.3f) * longSin.pow(0.55f) * (0.55f + 0.45f * spec)
            } else {
                0f
            }
            val warmGoldRim = (grazingRim * 1.85f + spec * specGain * 0.06f) * cavityShade

            val finalR = rawLum + warmGoldRim * 0.62f + goldThreadStrength * 0.26f
            val finalG = rawLum * 0.97f + warmGoldRim * 0.48f + goldThreadStrength * 0.19f
            val finalB = rawLum * 0.94f + warmGoldRim * 0.14f + goldThreadStrength * 0.04f

            val r = (finalR * 255f).toInt().coerceIn(3, 148)
            val g = (finalG * 255f).toInt().coerceIn(3, 118)
            val b = (finalB * 255f).toInt().coerceIn(4, 72)

            pixels[py * size + px] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    val tileBitmap: ImageBitmap = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    return ShaderBrush(
        ImageShader(
            image = tileBitmap,
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated
        )
    )
}

/**
 * Mostrador Principal Realista (Coluna Central — Estilo Supercarro 720S):
 * - Aro externo usinado em aço/titânio escuro com chanfro especular e sulco interno.
 * - Canal de escala de ALTURA COMPLETA (de `scaleInnerR` até `scaleOuterR`), totalmente preenchido
 *   pelo degradê luminoso laranja/âmbar/vermelho dentro de toda a altura das escalas.
 * - Textura radial micro-segmentada de painel automotivo TFT/OLED, zona de corte vermelha (7.5–9),
 *   marcações principais/intermediárias/finas e numerais retroiluminados conforme o avanço do ponteiro.
 * - Ponteiro cônico tridimensional com núcleo branco luminoso e halo quente.
 * - Cavidade central escura em vidro fumê com velocímetro digital, marcha e arco START/STOP.
 */
@Composable
internal fun PrimaryRpmSpeedClusterDial(
    rpm: Float?,
    speedDisplay: String,
    gearDisplay: String,
    isStartStopReady: Boolean,
    modifier: Modifier = Modifier,
    speedUnitLabel: String = "KM/H",
    isEfficiencyMode: Boolean = false,
    efficiencyValue: Float? = null,
    efficiencyMaxValue: Float = 30f,
    efficiencyAccentColor: Color = ClusterNeonOrange,
    efficiencyGlowColor: Color = ClusterNeonOrange,
    showGearIndicator: Boolean = true,
    showStartStopBadge: Boolean = true,
    scaleWakeProgress: Float = 1f,
    ignitionPulseProgress: Float = 0f,
    displayWakeProgress: Float = 1f
) {
    val context = LocalContext.current
    val orbitronTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.orbitron_bold) }.getOrNull()
    }
    val numeralPaint = remember(orbitronTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = orbitronTypeface ?: Typeface.DEFAULT_BOLD
            isSubpixelText = true
        }
    }
    val numeralShadowPaint = remember(orbitronTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = orbitronTypeface ?: Typeface.DEFAULT_BOLD
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            isSubpixelText = true
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("cluster_primary_dial"),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = minOf(maxWidth, maxHeight)
        val scaleFactor = (dialSize.value / 230f).coerceIn(0.75f, 1.35f)
        val speedFontSp = (34f * scaleFactor).sp
        val unitFontSp = (10.5f * scaleFactor).sp
        val gearFontSp = (23f * scaleFactor).sp
        val gearLabelSp = (7.5f * scaleFactor).sp
        val startStopFontSp = (8.8f * scaleFactor).sp

        val sweepClipPath = remember { Path() }
        val glassClipPath = remember { Path() }
        val densityPx = LocalDensity.current.density
        val carbonDialBrush = remember(densityPx) {
            buildDarkGoldCarbonShaderBrush((15f * densityPx).toInt().coerceIn(40, 80))
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            if (minDim <= 24f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)

            // Geometria radial 3D com aro externo espesso em aço escovado + preenchimento completo das escalas
            val outerHousingR = minDim * 0.494f
            val bezelOuterR = minDim * 0.486f
            val bezelInnerR = minDim * 0.432f
            val bezelStrokeW = bezelOuterR - bezelInnerR

            val scaleOuterR = minDim * 0.424f
            val scaleInnerR = minDim * 0.250f
            val scaleMidR = (scaleOuterR + scaleInnerR) * 0.5f
            val scaleBandHeight = scaleOuterR - scaleInnerR

            val innerRingOuterR = minDim * 0.248f
            val innerRingInnerR = minDim * 0.226f
            val innerCavityR = innerRingInnerR - 1.5.dp.toPx()

            val startAngleDeg = 140f
            val totalSweepDeg = 260f
            val safeEfficiencyMax = efficiencyMaxValue.takeIf { it.isFinite() && it > 0f } ?: 30f
            val hasDialValue = if (isEfficiencyMode) efficiencyValue != null else rpm != null
            val rpmFraction = if (isEfficiencyMode) {
                ((efficiencyValue ?: 0f) / safeEfficiencyMax).coerceIn(0f, 1f)
            } else {
                ((rpm ?: 0f) / 9000f).coerceIn(0f, 1f)
            }
            val activeSweep = totalSweepDeg * rpmFraction
            // A paleta do mostrador é a mesma do Trip Performance, sem adaptação por combustível.
            val activeDialColor = ClusterNeonOrange
            val activeDialGlow = ClusterNeonOrange

            // 1. Sombra projetada e fundo em fibra de carbono 3D escura com detalhes dourados sob o aro 3D
            drawCircle(
                color = Color(0xD8010204),
                radius = bezelOuterR + 2.2.dp.toPx(),
                center = Offset(center.x + 1.2.dp.toPx(), center.y + 2.0.dp.toPx())
            )
            drawCircle(
                brush = carbonDialBrush,
                radius = outerHousingR,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0x18000000),
                        0.68f to Color(0x52020304),
                        0.92f to Color(0xA6020203),
                        1.0f to Color(0xDC020203)
                    ),
                    center = center,
                    radius = outerHousingR
                ),
                radius = outerHousingR,
                center = center
            )

            // 2. ARO EXTERNO DE AÇO ESCOVADO 3D (3 planos: chanfro externo, face frontal, parede interna rebaixada)
            drawClusterMachinedBezel3D(
                center = center,
                bezelOuterR = bezelOuterR,
                bezelInnerR = bezelInnerR,
                drawScrews = true,
                activeSweepStartDeg = startAngleDeg,
                activeSweepDeg = activeSweep,
                activeReflectionColor = if (!isEfficiencyMode && rpmFraction >= 0.82f) ClusterRedline else activeDialColor,
                hasActiveSweep = hasDialValue && rpmFraction > 0.004f
            )

            // 3. CANAL DA ESCALA DE ALTURA COMPLETA (trilha rebaixada da escala 0..9)
            val bandTopLeft = Offset(center.x - scaleMidR, center.y - scaleMidR)
            val bandSize = Size(scaleMidR * 2f, scaleMidR * 2f)

            // Fundo escuro com profundidade radial dentro de toda a altura da escala
            drawArc(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF06080C),
                        (scaleInnerR / scaleOuterR) to Color(0xFF090C11),
                        ((scaleInnerR + scaleBandHeight * 0.45f) / scaleOuterR) to Color(0xFF121720),
                        1.00f to Color(0xFF191F2B)
                    ),
                    center = center,
                    radius = scaleOuterR
                ),
                startAngle = startAngleDeg,
                sweepAngle = totalSweepDeg,
                useCenter = false,
                topLeft = bandTopLeft,
                size = bandSize,
                style = Stroke(width = scaleBandHeight, cap = StrokeCap.Butt)
            )

            // Zona vermelha (7.5 a 9) em altura completa já visível em repouso como instrumento real
            val redZoneStart = startAngleDeg + totalSweepDeg * (7.5f / 9f)
            val redZoneSweep = totalSweepDeg * (1.5f / 9f)
            if (!isEfficiencyMode) drawArc(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        (scaleInnerR / scaleOuterR) to Color(0x443B0508),
                        ((scaleInnerR + scaleBandHeight * 0.6f) / scaleOuterR) to Color(0x667D0B14),
                        1.00f to Color(0x88A8101C)
                    ),
                    center = center,
                    radius = scaleOuterR
                ),
                startAngle = redZoneStart,
                sweepAngle = redZoneSweep,
                useCenter = false,
                topLeft = bandTopLeft,
                size = bandSize,
                style = Stroke(width = scaleBandHeight, cap = StrokeCap.Butt)
            )

            // 4. PREENCHIMENTO LUMINOSO DE ALTURA COMPLETA DENTRO DAS ESCALAS (0 -> RPM ATUAL)
            if (rpmFraction > 0.004f) {
                // Halo externo sutil vazando para o chanfro interno do aro
                val haloColor = if (!isEfficiencyMode && rpmFraction >= 0.82f) {
                    ClusterRedline.copy(alpha = 0.24f)
                } else {
                    activeDialGlow.copy(alpha = 0.22f)
                }
                drawArc(
                    color = haloColor,
                    startAngle = startAngleDeg,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - (scaleOuterR - 2.dp.toPx()), center.y - (scaleOuterR - 2.dp.toPx())),
                    size = Size((scaleOuterR - 2.dp.toPx()) * 2f, (scaleOuterR - 2.dp.toPx()) * 2f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Butt)
                )

                // Clip exato em formato de anel setorial (altura completa de scaleInnerR até scaleOuterR)
                sweepClipPath.reset()
                sweepClipPath.arcTo(
                    rect = Rect(
                        left = center.x - scaleOuterR,
                        top = center.y - scaleOuterR,
                        right = center.x + scaleOuterR,
                        bottom = center.y + scaleOuterR
                    ),
                    startAngleDegrees = startAngleDeg,
                    sweepAngleDegrees = activeSweep,
                    forceMoveTo = true
                )
                sweepClipPath.arcTo(
                    rect = Rect(
                        left = center.x - scaleInnerR,
                        top = center.y - scaleInnerR,
                        right = center.x + scaleInnerR,
                        bottom = center.y + scaleInnerR
                    ),
                    startAngleDegrees = startAngleDeg + activeSweep,
                    sweepAngleDegrees = -activeSweep,
                    forceMoveTo = false
                )
                sweepClipPath.close()

                clipPath(sweepClipPath) {
                    // Camada A: Gradiente angular rico (laranja queimado -> McLaren orange -> âmbar -> vermelho)
                    // Nota: SweepGradient começa em 0° (direita). startAngleDeg = 140° (0.389f), fim = 400° (40°).
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0.00f to Color(0xFFFF4518),
                            0.12f to ClusterRedline,
                            0.39f to Color(0xFFCC4400),
                            0.55f to ClusterNeonOrange,
                            0.75f to ClusterAmber,
                            0.90f to Color(0xFFFF7018),
                            1.00f to Color(0xFFFF4518),
                            center = center
                        ),
                        radius = scaleOuterR,
                        center = center
                    )

                    // Camada B: Sombreamento radial de profundidade (mais profundo na parede interna,
                    // núcleo incandescente no terço superior e brilho quente na borda das escalas)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                (scaleInnerR / scaleOuterR) to Color(0xBB3B1100),
                                ((scaleInnerR + scaleBandHeight * 0.30f) / scaleOuterR) to Color(0x448A2A00),
                                ((scaleInnerR + scaleBandHeight * 0.68f) / scaleOuterR) to Color(0x22FFD070),
                                ((scaleInnerR + scaleBandHeight * 0.90f) / scaleOuterR) to Color(0x55FFE4A0),
                                1.00f to Color(0x77FFF0C4)
                            ),
                            center = center,
                            radius = scaleOuterR
                        ),
                        radius = scaleOuterR,
                        center = center
                    )

                    // Camada C: Intensidade vermelha progressiva acima de 7.500 RPM
                    if (!isEfficiencyMode && rpmFraction > (7.5f / 9f)) {
                        val redEndAngle = startAngleDeg + activeSweep
                        val redActiveSweep = (redEndAngle - redZoneStart).coerceAtLeast(0f)
                        drawArc(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    (scaleInnerR / scaleOuterR) to Color(0xCC5C0208),
                                    ((scaleInnerR + scaleBandHeight * 0.65f) / scaleOuterR) to Color(0xEEFF1A1A),
                                    1.00f to Color(0xFFFF6666)
                                ),
                                center = center,
                                radius = scaleOuterR
                            ),
                            startAngle = redZoneStart,
                            sweepAngle = redActiveSweep,
                            useCenter = false,
                            topLeft = bandTopLeft,
                            size = bandSize,
                            style = Stroke(width = scaleBandHeight, cap = StrokeCap.Butt)
                        )
                    }

                    // Camada D: Brilho concentrado logo atrás da ponta do ponteiro (efeito fósforo/OLED real)
                    val tipGlowStart = (startAngleDeg + activeSweep - 18f).coerceAtLeast(startAngleDeg)
                    val tipGlowSweep = (startAngleDeg + activeSweep - tipGlowStart).coerceAtLeast(0f)
                    if (tipGlowSweep > 0.5f) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.22f),
                            startAngle = tipGlowStart,
                            sweepAngle = tipGlowSweep,
                            useCenter = false,
                            topLeft = bandTopLeft,
                            size = bandSize,
                            style = Stroke(width = scaleBandHeight, cap = StrokeCap.Butt)
                        )
                    }
                }
            }

            // 5. Micro-segmentos radiais sutis sobre toda a altura da escala (acabamento OLED automotivo real)
            val louverStepDeg = 2.5f
            var louverAngle = startAngleDeg + louverStepDeg
            while (louverAngle < startAngleDeg + totalSweepDeg) {
                val rad = Math.toRadians(louverAngle.toDouble())
                val c = cos(rad).toFloat()
                val s = sin(rad).toFloat()
                drawLine(
                    color = Color(0x3D000000),
                    start = Offset(center.x + (scaleInnerR + 0.5f) * c, center.y + (scaleInnerR + 0.5f) * s),
                    end = Offset(center.x + (scaleOuterR - 0.5f) * c, center.y + (scaleOuterR - 0.5f) * s),
                    strokeWidth = 0.8.dp.toPx()
                )
                louverAngle += louverStepDeg
            }

            // Moldura fina interna e externa delimitando a altura exata do canal de escalas
            drawArc(
                color = Color(0x99FFFFFF).copy(alpha = 0.20f),
                startAngle = startAngleDeg,
                sweepAngle = totalSweepDeg,
                useCenter = false,
                topLeft = Offset(center.x - scaleOuterR, center.y - scaleOuterR),
                size = Size(scaleOuterR * 2f, scaleOuterR * 2f),
                style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Butt)
            )
            drawArc(
                color = if (rpmFraction > 0.02f && hasDialValue) {
                    activeDialColor.copy(alpha = 0.65f)
                } else {
                    ClusterMetallicFrame.copy(alpha = 0.85f)
                },
                startAngle = startAngleDeg,
                sweepAngle = totalSweepDeg,
                useCenter = false,
                topLeft = Offset(center.x - scaleInnerR, center.y - scaleInnerR),
                size = Size(scaleInnerR * 2f, scaleInnerR * 2f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Butt)
            )

            // 6. ESCALA DE 0 A 9: ticks principais, intermediários, microdivisões e numerais retroiluminados
            val majorDivisions = if (isEfficiencyMode) 6 else 9
            val totalSubSteps = majorDivisions * 10
            val numeralRadius = scaleInnerR + scaleBandHeight * 0.41f
            numeralPaint.textSize = (minDim * 0.068f).coerceIn(16f, 44f)
            numeralShadowPaint.textSize = numeralPaint.textSize
            numeralShadowPaint.strokeWidth = (minDim * 0.012f).coerceIn(2f, 5f)

            for (step in 0..totalSubSteps) {
                val frac = step / totalSubSteps.toFloat()
                val angleDeg = startAngleDeg + frac * totalSweepDeg
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()

                val isMajor = step % 10 == 0
                val isHalf = !isMajor && step % 5 == 0
                val majorIndex = step / 10
                // No modo km/L, a faixa de alerta vai de 0 a 7,5 km/L (25% da escala).
                // No conta-giros original, permanece a zona vermelha a partir de 7,5/9.
                val isRedZone = if (isEfficiencyMode) {
                    frac <= (7.5f / safeEfficiencyMax)
                } else {
                    step >= 75
                }
                val isLit = hasDialValue && (
                    frac <= rpmFraction + 0.005f ||
                        (isEfficiencyMode && frac <= scaleWakeProgress.coerceIn(0f, 1f))
                    )

                val tickOuter = scaleOuterR - 0.8.dp.toPx()
                val tickInner = when {
                    isMajor -> scaleOuterR - scaleBandHeight * 0.30f
                    isHalf -> scaleOuterR - scaleBandHeight * 0.21f
                    else -> scaleOuterR - scaleBandHeight * 0.12f
                }

                val tickColor = when {
                    isRedZone && isEfficiencyMode -> ClusterRedline.copy(alpha = if (isMajor) 0.98f else 0.82f)
                    isRedZone && isLit -> Color(0xFFFFE5E5)
                    isRedZone -> ClusterRedline.copy(alpha = if (isMajor) 0.96f else 0.72f)
                    isMajor && isLit -> Color.White
                    isMajor -> Color(0xFFDDE4EE)
                    isHalf && isLit -> Color.White.copy(alpha = 0.90f)
                    isHalf -> Color(0xFFAAB4C4).copy(alpha = 0.78f)
                    isLit -> Color.White.copy(alpha = 0.65f)
                    else -> Color(0xFF7D8796).copy(alpha = 0.50f)
                }

                // Sombra de contraste sob ticks principais para legibilidade sobre o preenchimento laranja/âmbar
                if (isMajor || isHalf) {
                    drawLine(
                        color = Color(0x99000000),
                        start = Offset(center.x + tickInner * cosA + 0.8f, center.y + tickInner * sinA + 1.0f),
                        end = Offset(center.x + tickOuter * cosA + 0.8f, center.y + tickOuter * sinA + 1.0f),
                        strokeWidth = if (isMajor) 3.0.dp.toPx() else 1.8.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                }
                drawLine(
                    color = tickColor,
                    start = Offset(center.x + tickInner * cosA, center.y + tickInner * sinA),
                    end = Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
                    strokeWidth = when {
                        isMajor -> 2.1.dp.toPx()
                        isHalf -> 1.3.dp.toPx()
                        else -> 0.85.dp.toPx()
                    },
                    cap = StrokeCap.Butt
                )

                if (isMajor && majorIndex in 0..majorDivisions) {
                    val lx = center.x + numeralRadius * cosA
                    val ly = center.y + numeralRadius * sinA
                    val isMajorInRedZone = if (isEfficiencyMode) {
                        (majorIndex * (safeEfficiencyMax / majorDivisions)) <= 7.5f
                    } else {
                        majorIndex >= 8
                    }
                    val textColor = when {
                        isMajorInRedZone && isEfficiencyMode -> android.graphics.Color.parseColor("#FFFF3333")
                        isMajorInRedZone -> android.graphics.Color.parseColor(if (isLit) "#FFF2F2" else "#FF3333")
                        isLit -> android.graphics.Color.WHITE
                        else -> android.graphics.Color.parseColor("#CBD3DF")
                    }
                    numeralShadowPaint.color = android.graphics.Color.argb(195, 0, 0, 0)
                    numeralPaint.color = textColor
                    val fm = numeralPaint.fontMetrics
                    val baselineY = ly - (fm.ascent + fm.descent) / 2f
                    val numeralLabel = if (isEfficiencyMode) {
                        (majorIndex * (safeEfficiencyMax / majorDivisions)).toInt().toString()
                    } else {
                        majorIndex.toString()
                    }
                    drawContext.canvas.nativeCanvas.drawText(numeralLabel, lx, baselineY, numeralShadowPaint)
                    drawContext.canvas.nativeCanvas.drawText(numeralLabel, lx, baselineY, numeralPaint)
                }
            }

            // 7. CAVIDADE CENTRAL EM BAIXO-RELEVO DE FIBRA DE CARBONO 3D + ANEL METÁLICO E DOURADO 3D
            drawCircle(
                brush = carbonDialBrush,
                radius = innerCavityR,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0x28000000),
                        0.64f to Color(0x5E020203),
                        1.00f to Color(0xCE010203)
                    ),
                    center = center,
                    radius = innerCavityR
                ),
                radius = innerCavityR,
                center = center
            )
            // Anel interno usinado em 3D (aço escovado limpo sem filetes amarelos/dourados)
            val innerRingMidR = (innerRingOuterR + innerRingInnerR) * 0.5f
            val innerRingW = (innerRingOuterR - innerRingInnerR).coerceAtLeast(2.dp.toPx())
            drawCircle(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF4C5563),
                        0.15f to Color(0xFF9BA6B6),
                        0.38f to Color(0xFF282E38),
                        0.65f to Color(0xFF7D8898),
                        0.85f to Color(0xFF20252E),
                        1.00f to Color(0xFF4C5563)
                    ),
                    center = center
                ),
                radius = innerRingMidR,
                center = center,
                style = Stroke(width = innerRingW)
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xAADCE6F2),
                        Color(0x667B8694),
                        Color(0x442E3642),
                        Color(0x889BA6B6)
                    ),
                    start = Offset(center.x - innerRingOuterR, center.y - innerRingOuterR),
                    end = Offset(center.x + innerRingOuterR, center.y + innerRingOuterR)
                ),
                radius = innerRingOuterR,
                center = center,
                style = Stroke(width = 1.05.dp.toPx())
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xCC020305), Color(0x666B7686)),
                    start = Offset(center.x - innerRingInnerR, center.y - innerRingInnerR),
                    end = Offset(center.x + innerRingInnerR, center.y + innerRingInnerR)
                ),
                radius = innerRingInnerR,
                center = center,
                style = Stroke(width = 1.3.dp.toPx())
            )

            // Pulso eletrônico de partida no anel interno, sincronizado com a animação de ignição.
            if (isEfficiencyMode && ignitionPulseProgress > 0f) {
                drawCircle(
                    color = activeDialGlow.copy(alpha = 0.42f * ignitionPulseProgress.coerceIn(0f, 1f)),
                    radius = innerRingMidR,
                    center = center,
                    style = Stroke(width = (2.2f + 2.0f * ignitionPulseProgress).dp.toPx())
                )
            }

            // 8. PONTEIRO CÔNICO 3D REALISTA (atravessa toda a altura da escala até a ponta dos ticks)
            val needleAngleDeg = startAngleDeg + rpmFraction * totalSweepDeg
            val needleRad = Math.toRadians(needleAngleDeg.toDouble())
            val cosN = cos(needleRad).toFloat()
            val sinN = sin(needleRad).toFloat()
            val perpX = -sinN
            val perpY = cosN

            val needleBaseR = scaleInnerR * 0.91f
            val needleTipR = scaleOuterR * 0.992f
            val baseHalfW = (minDim * 0.015f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
            val tipHalfW = 0.75.dp.toPx()

            val needlePath = Path().apply {
                moveTo(center.x + needleBaseR * cosN + perpX * baseHalfW, center.y + needleBaseR * sinN + perpY * baseHalfW)
                lineTo(center.x + needleTipR * cosN + perpX * tipHalfW, center.y + needleTipR * sinN + perpY * tipHalfW)
                lineTo(center.x + needleTipR * cosN - perpX * tipHalfW, center.y + needleTipR * sinN - perpY * tipHalfW)
                lineTo(center.x + needleBaseR * cosN - perpX * baseHalfW, center.y + needleBaseR * sinN - perpY * baseHalfW)
                close()
            }

            // Halo luminoso quente sob o ponteiro
            drawLine(
                color = if (hasDialValue) {
                    (if (!isEfficiencyMode && rpmFraction >= 0.82f) ClusterRedline else activeDialColor).copy(alpha = 0.62f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                },
                start = Offset(center.x + needleBaseR * cosN, center.y + needleBaseR * sinN),
                end = Offset(center.x + needleTipR * cosN, center.y + needleTipR * sinN),
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Corpo cônico do ponteiro com núcleo branco brilhante
            drawPath(
                path = needlePath,
                brush = Brush.linearGradient(
                    colors = if (hasDialValue) {
                        listOf(activeDialGlow.copy(alpha = 0.95f), Color.White)
                    } else {
                        listOf(Color(0xFF8C96A4), Color(0xFFD0D8E3))
                    },
                    start = Offset(center.x + needleBaseR * cosN, center.y + needleBaseR * sinN),
                    end = Offset(center.x + needleTipR * cosN, center.y + needleTipR * sinN)
                )
            )
            // Filamento central nítido do ponteiro
            drawLine(
                color = if (hasDialValue) Color.White else Color.White.copy(alpha = 0.55f),
                start = Offset(center.x + (needleBaseR + 2.dp.toPx()) * cosN, center.y + (needleBaseR + 2.dp.toPx()) * sinN),
                end = Offset(center.x + needleTipR * cosN, center.y + needleTipR * sinN),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 9. Arco laranja inferior (START/STOP) acompanhando exatamente a abertura da escala
            val bottomArcRadius = scaleOuterR * 0.985f
            drawArc(
                color = activeDialColor.copy(alpha = if (isStartStopReady || isEfficiencyMode) 0.95f else 0.42f),
                startAngle = 64f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = Offset(center.x - bottomArcRadius, center.y - bottomArcRadius),
                size = Size(bottomArcRadius * 2f, bottomArcRadius * 2f),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // 10. Reflexo sutil de lente de vidro antirreflexo (canto superior esquerdo)
            glassClipPath.reset()
            glassClipPath.addOval(
                Rect(
                    left = center.x - bezelInnerR,
                    top = center.y - bezelInnerR,
                    right = center.x + bezelInnerR,
                    bottom = center.y + bezelInnerR
                )
            )
            clipPath(glassClipPath) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x16FFFFFF), Color.Transparent),
                        start = Offset(center.x - bezelInnerR, center.y - bezelInnerR),
                        end = Offset(center.x, center.y)
                    ),
                    startAngle = 190f,
                    sweepAngle = 110f,
                    useCenter = true,
                    topLeft = Offset(center.x - bezelInnerR, center.y - bezelInnerR),
                    size = Size(bezelInnerR * 2f, bezelInnerR * 2f),
                    blendMode = BlendMode.Screen
                )
            }
        }

        // Velocímetro Digital bem no centro da cavidade escura
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(y = (-4 * scaleFactor).dp)
                .graphicsLayer {
                    alpha = if (isEfficiencyMode) displayWakeProgress.coerceIn(0f, 1f) else 1f
                }
        ) {
            Text(
                text = speedDisplay,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedFontSp,
                    lineHeight = speedFontSp * 1.02f,
                    color = Color.White,
                    letterSpacing = 1.sp
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag(
                    if (isEfficiencyMode) "speedometer_efficiency_value" else "cluster_digital_speed_value"
                )
            )
            Text(
                text = speedUnitLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (if (speedUnitLabel.length > 5) 8.4f * scaleFactor else unitFontSp.value).sp,
                    lineHeight = unitFontSp * 1.05f,
                    letterSpacing = if (speedUnitLabel.length > 5) 0.9.sp else 1.6.sp,
                    color = if (speedUnitLabel.contains("OBD")) ClusterNeonOrange else ClusterMutedLabel
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag(
                    if (isEfficiencyMode) "speedometer_efficiency_unit" else "cluster_speed_source_label"
                )
            )
            Text(
                text = if (isEfficiencyMode) "CONSUMO MÉDIO" else "x1000 RPM",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (8.0f * scaleFactor).sp,
                    lineHeight = (8.5f * scaleFactor).sp,
                    letterSpacing = 0.9.sp,
                    color = ClusterMutedLabel.copy(alpha = 0.65f)
                )
            )
        }

        // Indicador de marcha exclusivo do cluster Trip Performance.
        if (showGearIndicator) Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(
                    x = (dialSize * 0.195f),
                    y = (dialSize * 0.252f)
                )
        ) {
            Text(
                text = "MARCHA",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = gearLabelSp,
                    lineHeight = gearLabelSp * 1.05f,
                    letterSpacing = 0.6.sp,
                    color = ClusterMutedLabel.copy(alpha = 0.78f)
                ),
                maxLines = 1
            )
            Text(
                text = gearDisplay,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = gearFontSp,
                    lineHeight = gearFontSp * 1.0f,
                    color = ClusterNeonOrange
                ),
                maxLines = 1,
                modifier = Modifier.testTag("cluster_gear_value")
            )
        }

        // Base do círculo: badge START/STOP exclusivo do cluster Trip Performance.
        if (showStartStopBadge) Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (24.5f * scaleFactor).dp)
                .testTag("cluster_start_stop_badge")
        ) {
            val startStopTint = ClusterNeonOrange.copy(alpha = if (isStartStopReady) 1.0f else 0.65f)
            Canvas(modifier = Modifier.size((10.5f * scaleFactor).dp)) {
                val c = Offset(size.width / 2f, size.height / 2f + 0.5.dp.toPx())
                val r = size.minDimension * 0.40f
                val strokeW = 1.4.dp.toPx()
                drawArc(
                    color = startStopTint,
                    startAngle = -54f,
                    sweepAngle = 288f,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                drawLine(
                    color = startStopTint,
                    start = Offset(c.x, c.y - r * 1.18f),
                    end = Offset(c.x, c.y - r * 0.08f),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            Text(
                text = "START/STOP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = startStopFontSp,
                    lineHeight = startStopFontSp * 1.05f,
                    letterSpacing = 0.7.sp,
                    color = startStopTint
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Mostrador circular secundário (Coluna Direita) com dinâmica de cor em degradê:
 * - Metade esquerda (Consumo Instantâneo — C. INST.): arco em degradê conforme eficiência Sandero 1.0
 *   (Vermelho <= 7,0 | Laranja/Âmbar 7,1..10,5 | Verde 10,6..14,5 | Verde-Ciano > 14,5 km/L).
 * - Metade direita (Temperatura do Motor): arco em degradê dinâmico
 *   (Azul <= 50 °C | Verde 51..90 °C | Vermelho > 90 °C).
 */
@Composable
internal fun SecondaryDualArcTelemetryDial(
    instantConsumptionKmL: Double?,
    coolantTempC: Int?,
    modifier: Modifier = Modifier
) {
    val consumptionFraction = if (instantConsumptionKmL != null && instantConsumptionKmL.isFinite()) {
        (instantConsumptionKmL / Sandero10TelemetryPhysics.MAX_INSTANT_KML).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }
    val tempFraction = if (coolantTempC != null) {
        (coolantTempC / 125f).coerceIn(0.08f, 1f)
    } else {
        0f
    }

    val consumptionGradient = Sandero10TelemetryPhysics.resolveInstantConsumptionGradient(instantConsumptionKmL)
    val tempGradient = Sandero10TelemetryPhysics.resolveCoolantTempGradient(coolantTempC)

    val consumptionValueStr = if (instantConsumptionKmL != null && instantConsumptionKmL.isFinite()) {
        String.format(Locale("pt", "BR"), "%.1f", instantConsumptionKmL)
    } else {
        "--"
    }
    val tempValueStr = coolantTempC?.toString() ?: "--"

    val densityPx = LocalDensity.current.density
    val carbonDialBrush = remember(densityPx) {
        buildDarkGoldCarbonShaderBrush((14f * densityPx).toInt().coerceIn(40, 80))
    }

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .testTag("cluster_secondary_dual_dial"),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = minOf(maxWidth, maxHeight)
        val scale = (dialSize.value / 120f).coerceIn(0.75f, 1.4f)
        val innerDiameter = dialSize * 0.56f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val bezelOuterR = minDim * 0.486f
            val bezelInnerR = minDim * 0.436f
            val scaleOuterR = minDim * 0.428f
            val scaleInnerR = minDim * 0.300f
            val ringRadius = (scaleOuterR + scaleInnerR) * 0.5f
            val strokePx = scaleOuterR - scaleInnerR
            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

            // Base em fibra de carbono 3D escura e aro externo 3D em aço escovado
            drawCircle(
                brush = carbonDialBrush,
                radius = bezelOuterR,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x28000000), Color(0x66020304), Color(0xC4020203)),
                    center = center,
                    radius = bezelOuterR
                ),
                radius = bezelOuterR,
                center = center
            )
            drawClusterMachinedBezel3D(
                center = center,
                bezelOuterR = bezelOuterR,
                bezelInnerR = bezelInnerR,
                drawScrews = false,
                activeSweepStartDeg = 0f,
                activeSweepDeg = 0f,
                activeReflectionColor = consumptionGradient.accentColor,
                hasActiveSweep = false
            )

            // Metade esquerda — Consumo Instantâneo em degradê dinâmico (116° até 244°)
            val leftStart = 116f
            val leftSpan = 128f
            drawArc(
                color = ClusterMetallicTrack,
                startAngle = leftStart,
                sweepAngle = leftSpan,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
            if (consumptionFraction > 0.01f) {
                val activeLeftSweep = leftSpan * consumptionFraction
                drawArc(
                    color = consumptionGradient.accentColor.copy(alpha = 0.25f),
                    startAngle = leftStart,
                    sweepAngle = activeLeftSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 1.38f, cap = StrokeCap.Butt)
                )
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = consumptionGradient.colors.reversed(),
                        startY = center.y - scaleOuterR,
                        endY = center.y + scaleOuterR
                    ),
                    startAngle = leftStart,
                    sweepAngle = activeLeftSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            }

            // Metade direita — Temperatura do Motor em degradê dinâmico (64° até -64°)
            val rightStart = 64f
            val rightSpan = -128f
            drawArc(
                color = ClusterMetallicTrack,
                startAngle = rightStart,
                sweepAngle = rightSpan,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
            if (tempFraction > 0.01f) {
                val activeRightSweep = rightSpan * tempFraction
                drawArc(
                    color = tempGradient.accentColor.copy(alpha = 0.25f),
                    startAngle = rightStart,
                    sweepAngle = activeRightSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 1.38f, cap = StrokeCap.Butt)
                )
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = tempGradient.colors.reversed(),
                        startY = center.y - scaleOuterR,
                        endY = center.y + scaleOuterR
                    ),
                    startAngle = rightStart,
                    sweepAngle = activeRightSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            }

            // Segmentação sutil de escala em ambos os arcos
            for (i in 0..8) {
                val frac = i / 8f
                val lRad = Math.toRadians((leftStart + leftSpan * frac).toDouble())
                val rRad = Math.toRadians((rightStart + rightSpan * frac).toDouble())
                val isEnd = i == 0 || i == 8
                val tickCol = if (isEnd) Color.White.copy(alpha = 0.65f) else Color(0x88000000)
                val tickW = if (isEnd) 1.4.dp.toPx() else 1.0.dp.toPx()
                drawLine(
                    color = tickCol,
                    start = Offset(center.x + scaleInnerR * cos(lRad).toFloat(), center.y + scaleInnerR * sin(lRad).toFloat()),
                    end = Offset(center.x + scaleOuterR * cos(lRad).toFloat(), center.y + scaleOuterR * sin(lRad).toFloat()),
                    strokeWidth = tickW
                )
                drawLine(
                    color = tickCol,
                    start = Offset(center.x + scaleInnerR * cos(rRad).toFloat(), center.y + scaleInnerR * sin(rRad).toFloat()),
                    end = Offset(center.x + scaleOuterR * cos(rRad).toFloat(), center.y + scaleOuterR * sin(rRad).toFloat()),
                    strokeWidth = tickW
                )
            }

            // Contorno interno em aço escovado limpo (sem filete amarelo)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x998C98A8), Color(0x55343C48)),
                    start = Offset(center.x - scaleInnerR, center.y - scaleInnerR),
                    end = Offset(center.x + scaleInnerR, center.y + scaleInnerR)
                ),
                radius = scaleInnerR - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 1.05.dp.toPx())
            )

            // Linha vertical divisória central sutil em aço acetinado
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x888C98A8), Color.Transparent),
                    startY = center.y - minDim * 0.21f,
                    endY = center.y + minDim * 0.16f
                ),
                start = Offset(center.x, center.y - minDim * 0.21f),
                end = Offset(center.x, center.y + minDim * 0.16f),
                strokeWidth = 1.0.dp.toPx()
            )

            // Ícones vetoriais centralizados sob suas respectivas colunas internas (sem encostar no aro)
            drawFuelDropIcon(
                center = Offset(center.x - minDim * 0.135f, center.y + minDim * 0.185f),
                radius = minDim * 0.048f,
                tint = consumptionGradient.accentColor
            )

            drawThermometerIcon(
                center = Offset(center.x + minDim * 0.135f, center.y + minDim * 0.185f),
                heightPx = minDim * 0.115f,
                tint = tempGradient.accentColor
            )
        }

        // Leituras digitais esquerda (C. INST. km/L) e direita (TEMP. °C) centralizadas dentro do anel interno
        Row(
            modifier = Modifier
                .width(innerDiameter)
                .offset(y = -(dialSize * 0.065f)),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "C. INST.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (6.6f * scale).sp,
                        lineHeight = (7.2f * scale).sp,
                        letterSpacing = 0.2.sp,
                        color = ClusterMutedLabel
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = consumptionValueStr,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (10.5f * scale).sp,
                        lineHeight = (11.5f * scale).sp,
                        color = Color.White
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("cluster_instant_consumption_value")
                )
                Text(
                    text = "km/L",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (7.5f * scale).sp,
                        lineHeight = (8.0f * scale).sp,
                        color = consumptionGradient.accentColor
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "TEMP.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (6.6f * scale).sp,
                        lineHeight = (7.2f * scale).sp,
                        letterSpacing = 0.2.sp,
                        color = ClusterMutedLabel
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = tempValueStr,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (10.5f * scale).sp,
                        lineHeight = (11.5f * scale).sp,
                        color = Color.White
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("cluster_coolant_temp_value")
                )
                Text(
                    text = "°C",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (8.0f * scale).sp,
                        lineHeight = (8.5f * scale).sp,
                        color = tempGradient.accentColor
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Barra de Combustível (parte inferior direita — base Sandero 1.0 tanque de referência 45 L):
 * Ícone de bomba com cor dinâmica + nove segmentos de preenchimento progressivo
 * (Reserva 1–2 Vermelho | Médio 3–4 Laranja/Âmbar | Bom/Cheio 5–9 Verde) + litros estimados e autonomia em km.
 */
@Composable
internal fun SegmentedFuelBar(
    litBlocks: Int?,
    progressBars: Double? = null,
    autonomyKm: Double?,
    fuelLiters: Double? = null,
    modifier: Modifier = Modifier
) {
    val safeProgress = (progressBars ?: litBlocks?.toDouble() ?: 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 9.0) ?: 0.0
    val fuelGradient = Sandero10TelemetryPhysics.resolveFuelGradient(litBlocks)
    val autonomyText = if (autonomyKm != null && autonomyKm.isFinite()) {
        "${autonomyKm.toInt()} km"
    } else {
        "-- km"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cluster_fuel_bar"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LocalGasStation,
                contentDescription = "Nível de combustível",
                tint = if (litBlocks != null) fuelGradient.accentColor else Color.White,
                modifier = Modifier.size(15.dp)
            )

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(13.dp)
            ) {
                val totalBlocks = 9
                val gapPx = 2.5.dp.toPx()
                val blockW = ((size.width - gapPx * (totalBlocks - 1)) / totalBlocks).coerceAtLeast(3f)
                val blockH = size.height * 0.78f
                val topY = (size.height - blockH) / 2f
                val corner = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())

                for (idx in 0 until totalBlocks) {
                    val x = idx * (blockW + gapPx)
                    val fillFraction = (safeProgress - idx).coerceIn(0.0, 1.0).toFloat()
                    val isLit = (litBlocks != null || progressBars != null) && fillFraction > 0.005f
                    if (isLit) {
                        val filledWidth = (blockW * fillFraction).coerceAtLeast(0.5f)
                        drawRoundRect(
                            color = fuelGradient.accentColor.copy(alpha = 0.28f),
                            topLeft = Offset(x - 1f, topY - 1.5f),
                            size = Size(filledWidth + 2f, blockH + 3f),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = fuelGradient.colors,
                                startX = 0f,
                                endX = blockW
                            ),
                            topLeft = Offset(x, topY),
                            size = Size(filledWidth, blockH),
                            cornerRadius = corner
                        )
                        // Brilho especular superior sutil em cada segmento aceso
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                                startY = topY,
                                endY = topY + blockH * 0.55f
                            ),
                            topLeft = Offset(x, topY),
                            size = Size(filledWidth, blockH * 0.55f),
                            cornerRadius = corner
                        )
                    } else {
                        drawRoundRect(
                            color = Color(0xFF21262E),
                            topLeft = Offset(x, topY),
                            size = Size(blockW, blockH),
                            cornerRadius = corner
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = autonomyText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    color = Color.White
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("cluster_autonomy_value")
            )
        }

        val volumeCaption = if (fuelLiters != null && fuelLiters.isFinite()) {
            "ESTIMADO • ~${String.format(Locale("pt", "BR"), "%.1f", fuelLiters)} L RESTANTES"
        } else {
            "COMBUSTÍVEL ESTIMADO • -- L"
        }
        Text(
            text = volumeCaption,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                color = if (litBlocks != null) fuelGradient.accentColor.copy(alpha = 0.90f) else ClusterMutedLabel
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.End)
                .testTag("cluster_fuel_liters_caption")
        )
    }
}

private fun DrawScope.drawFuelDropIcon(
    center: Offset,
    radius: Float,
    tint: Color
) {
    val dropPath = Path().apply {
        moveTo(center.x, center.y - radius * 1.15f)
        cubicTo(
            center.x + radius * 0.95f,
            center.y - radius * 0.15f,
            center.x + radius * 0.92f,
            center.y + radius * 0.95f,
            center.x,
            center.y + radius * 1.05f
        )
        cubicTo(
            center.x - radius * 0.92f,
            center.y + radius * 0.95f,
            center.x - radius * 0.95f,
            center.y - radius * 0.15f,
            center.x,
            center.y - radius * 1.15f
        )
        close()
    }
    drawPath(path = dropPath, color = tint)
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = radius * 0.22f,
        center = Offset(center.x - radius * 0.24f, center.y + radius * 0.28f)
    )
}

private fun DrawScope.drawThermometerIcon(
    center: Offset,
    heightPx: Float,
    tint: Color
) {
    val bulbR = heightPx * 0.24f
    val bulbCenter = Offset(center.x - heightPx * 0.08f, center.y + heightPx * 0.22f)
    val stemTop = center.y - heightPx * 0.42f
    val stemStroke = (heightPx * 0.16f).coerceIn(1.8.dp.toPx(), 2.8.dp.toPx())

    // Haste e bulbo proporcionais com marcações de leitura térmica à direita
    drawLine(
        color = tint,
        start = Offset(bulbCenter.x, bulbCenter.y),
        end = Offset(bulbCenter.x, stemTop),
        strokeWidth = stemStroke,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = tint,
        radius = bulbR,
        center = bulbCenter
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = bulbR * 0.36f,
        center = Offset(bulbCenter.x - bulbR * 0.22f, bulbCenter.y - bulbR * 0.18f)
    )
    val tickX1 = bulbCenter.x + stemStroke * 0.95f
    val tickX2 = tickX1 + heightPx * 0.22f
    for (i in 0..2) {
        val ty = stemTop + heightPx * (0.08f + i * 0.16f)
        drawLine(
            color = tint.copy(alpha = 0.85f),
            start = Offset(tickX1, ty),
            end = Offset(tickX2, ty),
            strokeWidth = 1.0.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Renderiza aro metálico 3D em aço escovado acetinado em 3 planos físicos
 * (chanfro externo, face frontal escovada com reflexo direcional e parede interna descendo
 * para o mostrador em baixo-relevo), além de sulco escuro e parafusos usinados.
 */
private fun DrawScope.drawClusterMachinedBezel3D(
    center: Offset,
    bezelOuterR: Float,
    bezelInnerR: Float,
    drawScrews: Boolean,
    activeSweepStartDeg: Float,
    activeSweepDeg: Float,
    activeReflectionColor: Color,
    hasActiveSweep: Boolean
) {
    val bezelStrokeW = (bezelOuterR - bezelInnerR).coerceAtLeast(3.dp.toPx())
    val outerChamferW = (bezelStrokeW * 0.18f).coerceIn(1.5.dp.toPx(), 2.8.dp.toPx())
    val innerWallW = (bezelStrokeW * 0.24f).coerceIn(1.8.dp.toPx(), 3.6.dp.toPx())
    val frontFaceOuterR = bezelOuterR - outerChamferW * 0.65f
    val frontFaceInnerR = bezelInnerR + innerWallW * 0.70f
    val frontFaceMidR = (frontFaceOuterR + frontFaceInnerR) * 0.5f
    val frontFaceW = (frontFaceOuterR - frontFaceInnerR).coerceAtLeast(bezelStrokeW * 0.44f)

    // 1. Chanfro externo elevado (alto-relevo)
    drawCircle(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFDCE6F2),
                0.35f to Color(0xFF7B8796),
                0.72f to Color(0xFF242C36),
                1.00f to Color(0xFF10141A)
            ),
            start = Offset(center.x - bezelOuterR, center.y - bezelOuterR),
            end = Offset(center.x + bezelOuterR, center.y + bezelOuterR)
        ),
        radius = bezelOuterR - outerChamferW * 0.5f,
        center = center,
        style = Stroke(width = outerChamferW)
    )

    // 2. Face frontal em aço escovado radial anisotrópico
    drawCircle(
        brush = Brush.sweepGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF646E7C),
                0.10f to Color(0xFFC8D2DE),
                0.22f to Color(0xFF838E9C),
                0.36f to Color(0xFF343C48),
                0.48f to Color(0xFFAAB6C4),
                0.62f to Color(0xFF535D6B),
                0.75f to Color(0xFF262D38),
                0.87f to Color(0xFFC2CDD9),
                1.00f to Color(0xFF646E7C)
            ),
            center = center
        ),
        radius = frontFaceMidR,
        center = center,
        style = Stroke(width = frontFaceW)
    )

    // Reflexo direcional superior-esquerdo sobre o aço escovado
    drawCircle(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0x58FFFFFF),
                0.34f to Color(0x14DCE7F4),
                0.68f to Color(0x4E060A10),
                1.00f to Color(0x284D5866)
            ),
            start = Offset(center.x - bezelOuterR, center.y - bezelOuterR),
            end = Offset(center.x + bezelOuterR, center.y + bezelOuterR)
        ),
        radius = frontFaceMidR,
        center = center,
        style = Stroke(width = frontFaceW)
    )

    // Micro-linhas concêntricas de usinagem no metal
    for (i in 1..4) {
        val r = frontFaceInnerR + frontFaceW * (i / 5f)
        drawCircle(
            color = if (i % 2 == 0) Color(0x1EFFFFFF) else Color(0x2406090D),
            radius = r,
            center = center,
            style = Stroke(width = 0.55.dp.toPx())
        )
    }

    // 3. Parede interna chanfrada descendo para o mostrador em baixo-relevo
    drawCircle(
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF151B24),
                0.45f to Color(0xFF35404E),
                0.80f to Color(0xFF8997A8),
                1.00f to Color(0xFFBAC6D4)
            ),
            start = Offset(center.x - bezelInnerR, center.y - bezelInnerR),
            end = Offset(center.x + bezelInnerR, center.y + bezelInnerR)
        ),
        radius = bezelInnerR + innerWallW * 0.5f,
        center = center,
        style = Stroke(width = innerWallW)
    )

    // Arestas chanfradas em aço usinado e sulco escuro de encaixe interno (sem borda amarela)
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xCCF0F6FF), Color(0x4A44505E)),
            start = Offset(center.x - bezelOuterR, center.y - bezelOuterR),
            end = Offset(center.x + bezelOuterR, center.y + bezelOuterR)
        ),
        radius = bezelOuterR,
        center = center,
        style = Stroke(width = 1.05.dp.toPx())
    )
    // Filete de aço escovado entre o chanfro externo e a face frontal
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xB8DCE6F2),
                Color(0xFF6B7686),
                Color(0xFF333B46),
                Color(0xAA9BA6B6)
            ),
            start = Offset(center.x - frontFaceOuterR, center.y - frontFaceOuterR),
            end = Offset(center.x + frontFaceOuterR, center.y + frontFaceOuterR)
        ),
        radius = frontFaceOuterR,
        center = center,
        style = Stroke(width = 1.05.dp.toPx())
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0x998C98A8),
                Color(0x662B323D)
            ),
            start = Offset(center.x - frontFaceInnerR, center.y - frontFaceInnerR),
            end = Offset(center.x + frontFaceInnerR, center.y + frontFaceInnerR)
        ),
        radius = frontFaceInnerR,
        center = center,
        style = Stroke(width = 0.90.dp.toPx())
    )
    drawCircle(
        color = Color(0xEE04060A),
        radius = bezelInnerR,
        center = center,
        style = Stroke(width = 2.0.dp.toPx())
    )

    // Reflexo dinâmico da iluminação ativa na parede interna chanfrada do aro 3D
    if (hasActiveSweep && activeSweepDeg > 0.5f) {
        val bevelCatchR = bezelInnerR + innerWallW * 0.45f
        drawArc(
            color = activeReflectionColor.copy(alpha = 0.28f),
            startAngle = activeSweepStartDeg,
            sweepAngle = activeSweepDeg,
            useCenter = false,
            topLeft = Offset(center.x - bevelCatchR, center.y - bevelCatchR),
            size = Size(bevelCatchR * 2f, bevelCatchR * 2f),
            style = Stroke(width = innerWallW * 0.72f, cap = StrokeCap.Round)
        )
    }

    // 6 Parafusos metálicos 3D simétricos respeitando o setor inferior START/STOP (64°..116°)
    if (drawScrews) {
        val midR = (bezelOuterR + bezelInnerR) * 0.5f
        val screwR = (bezelStrokeW * 0.25f).coerceIn(1.8.dp.toPx(), 3.0.dp.toPx())
        val screwAngles = floatArrayOf(240f, 300f, 355f, 50f, 130f, 185f)
        for (angle in screwAngles) {
            val rad = Math.toRadians(angle.toDouble())
            val sx = center.x + cos(rad).toFloat() * midR
            val sy = center.y + sin(rad).toFloat() * midR
            drawClusterMachinedScrew(
                screwCenter = Offset(sx, sy),
                screwRadius = screwR
            )
        }
    }
}

private fun DrawScope.drawClusterMachinedScrew(
    screwCenter: Offset,
    screwRadius: Float
) {
    drawCircle(
        color = Color(0xE006080C),
        radius = screwRadius * 1.32f,
        center = screwCenter
    )
    // Anel metálico usinado ao redor do parafuso (aço acetinado)
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFC8D2DE), Color(0xFF6B7686), Color(0xFF28303B)),
            start = Offset(screwCenter.x - screwRadius, screwCenter.y - screwRadius),
            end = Offset(screwCenter.x + screwRadius, screwCenter.y + screwRadius)
        ),
        radius = screwRadius * 1.18f,
        center = screwCenter,
        style = Stroke(width = (screwRadius * 0.24f).coerceAtLeast(0.75.dp.toPx()))
    )
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFEAF2FA), Color(0xFF7B8694), Color(0xFF28303B)),
            start = Offset(screwCenter.x - screwRadius, screwCenter.y - screwRadius),
            end = Offset(screwCenter.x + screwRadius, screwCenter.y + screwRadius)
        ),
        radius = screwRadius * 0.94f,
        center = screwCenter
    )
    drawCircle(
        color = Color(0xFF1A2029),
        radius = screwRadius * 0.42f,
        center = screwCenter
    )
    drawCircle(
        color = Color(0xAAC8D2DE),
        radius = screwRadius * 0.18f,
        center = Offset(screwCenter.x - screwRadius * 0.12f, screwCenter.y - screwRadius * 0.12f)
    )
}
