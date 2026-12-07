package com.example.ui.components.gauge

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Paleta industrial Sport Dark Brushed Steel + Fibra de Carbono + LED Branco Frio + Ponteiro Sport Vermelho
private val CarbonBaseDark = Color(0xFF0D1015)
private val CarbonFiberLightFacet = Color(0xFF232934)
private val CarbonFiberMidFacet = Color(0xFF171B23)
private val CoolWhiteLed = Color(0xFFD8EEFF)
private val CoolWhiteLedBright = Color(0xFFF4FAFF)

private const val CARDINAL_MARKER_SEGMENTS = 9
private const val CARDINAL_MARKER_SWEEP_DEG = 46f

/**
 * Camada base do instrumento circular Sport Premium 3D (iniciando na base de fibra de carbono para dentro):
 * - Base circular em fibra de carbono 3D trançada (preto grafite, sem volante ou couro externo)
 * - Aro externo em aço escovado prateado com 6 parafusos metálicos simétricos e luz branca fria interna
 * - Corpo circular grafite escuro com textura escovada discreta e escala de 0 a 30 km/L em alto-relevo
 * - Anel metálico interno escovado com 8 rebites/parafusos simétricos
 * - Visor circular digital central em grafite azulado profundo com 4 marcadores LED segmentados
 *   de classificação (Superior, Inferior, Esquerda e Direita)
 */
@Composable
internal fun SportPremiumGaugeBaseCanvas(
    controller: SportGaugeAnimationController,
    fuelLighting: FuelGaugeLightingSpec = FuelGaugeLightingSpec(
        ambientColor = Color(0xFFAEB5BA),
        rimHighlightColor = Color(0xFFE8EEF4),
        intensityMultiplier = 0.45f
    ),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val numeralTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.oxanium_semibold)
                ?: ResourcesCompat.getFont(context, R.font.inter_semibold)
                ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }
    val unitTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.rajdhani_bold) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }

    val numeralShadowPaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = numeralTypeface
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            isSubpixelText = true
        }
    }
    val numeralFillPaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = numeralTypeface
            style = Paint.Style.FILL
            isSubpixelText = true
        }
    }
    val bottomUnitPaint = remember(unitTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = unitTypeface
            letterSpacing = 0.14f
            isSubpixelText = true
        }
    }

    val carbonClipPath = remember { Path() }
    val dialClipPath = remember { Path() }
    val oledClipPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 24f || h <= 24f) return@Canvas

        val needleKmL = controller.needleKmL
        val ledPower = controller.ledPower
        val hudWakeProgress = controller.hudWakeProgress
        val ignitionPulseProgress = controller.ignitionPulseProgress
        val scaleWakeProgress = controller.scaleWakeProgress
        val displayWakeProgress = controller.displayWakeProgress
        val ignitionPulse = SportGaugeLighting.resolveIgnitionPulse(ignitionPulseProgress)
        val markerPrimary = controller.markerPrimaryColorState.value
        val markerGlow = controller.markerGlowColorState.value
        val phase = controller.phase
        val activeBand = controller.activeClassificationBandState.value
        val isDiagnosticSweep = phase == SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX ||
            phase == SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO
        val isMeasurementActive = activeBand != ConsumptionClassificationBand.NO_MEASUREMENT
        val hasMeasuredFlow = isDiagnosticSweep || isMeasurementActive

        // Iluminação dinâmica Sport Hybrid Performance: azul-ciano tecnológico integrado à classificação real
        val hybrid = SportGaugeLighting.resolveHybridLighting(
            classificationPrimary = markerPrimary,
            classificationGlow = markerGlow,
            isDiagnosticSweep = isDiagnosticSweep,
            hasActiveMeasurement = hasMeasuredFlow
        )
        val hudPower = (ledPower * (0.14f + 0.86f * hudWakeProgress)).coerceIn(0f, 1f)
        val displayHudPower = (ledPower * (0.16f + 0.84f * displayWakeProgress)).coerceIn(0f, 1f)
        // Toque sutil do combustível preservado apenas como nuance secundária discreta
        val ambientReflectionColor = lerp(
            hybrid.metallicReflectionColor,
            fuelLighting.ambientColor,
            0.18f * fuelLighting.intensityMultiplier
        )
        val sweptFraction = SportGaugeMath.valueToFraction(needleKmL.toDouble())
        val sweptAngleDeg = SportGaugeConstants.SWEEP_ANGLE_DEG * sweptFraction
        val needleAngleRad = Math.toRadians(SportGaugeMath.valueToAngleDeg(needleKmL.toDouble()).toDouble())
        val needleUx = cos(needleAngleRad).toFloat()
        val needleUy = sin(needleAngleRad).toFloat()

        val radius = minOf(w, h) * 0.5f
        val center = Offset(w * 0.5f, h * 0.5f)

        // Proporções radiais equilibradas (da base de fibra de carbono até o display central)
        val carbonOuterR = radius * 0.995f
        val bezelOuterR = radius * 0.905f
        val bezelInnerR = radius * 0.812f
        val bezelMidR = (bezelOuterR + bezelInnerR) * 0.5f
        val bezelStrokeW = bezelOuterR - bezelInnerR

        val dialFaceR = bezelInnerR - 1.dp.toPx()
        val ledRailR = radius * 0.768f
        val tickOuterR = radius * 0.742f
        val majorTickInnerR = radius * 0.658f
        val unitTickInnerR = radius * 0.684f
        val halfTickInnerR = radius * 0.708f
        val numeralR = radius * 0.588f

        val innerRingOuterR = radius * 0.480f
        val innerRingInnerR = radius * 0.382f
        val innerRingMidR = (innerRingOuterR + innerRingInnerR) * 0.5f
        val innerRingStrokeW = innerRingOuterR - innerRingInnerR

        val oledR = radius * 0.366f

        // =========================================================================
        // 1. BASE DE FIBRA DE CARBONO 3D TRANÇADA (Ponto inicial do instrumento)
        // =========================================================================
        carbonClipPath.reset()
        carbonClipPath.addOval(
            Rect(
                left = center.x - carbonOuterR,
                top = center.y - carbonOuterR,
                right = center.x + carbonOuterR,
                bottom = center.y + carbonOuterR
            )
        )
        clipPath(carbonClipPath) {
            drawCircle(
                color = CarbonBaseDark,
                radius = carbonOuterR,
                center = center
            )
            drawWovenCarbonFiberBase(
                center = center,
                outerRadius = carbonOuterR,
                innerRadius = bezelOuterR - 2.dp.toPx()
            )
            // Reflexo direcional controlado sobre o carbono (sem brilho plástico)
            drawCircle(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0x28DCE6F2),
                        0.32f to Color.Transparent,
                        0.72f to Color(0x52020306),
                        1.00f to Color(0x88010204)
                    ),
                    start = Offset(center.x - carbonOuterR, center.y - carbonOuterR),
                    end = Offset(center.x + carbonOuterR, center.y + carbonOuterR)
                ),
                radius = carbonOuterR,
                center = center
            )
        }
        // Contorno chanfrado escuro da borda da fibra de carbono
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x558A97A6), Color(0xCC06080C)),
                start = Offset(center.x - carbonOuterR, center.y - carbonOuterR),
                end = Offset(center.x + carbonOuterR, center.y + carbonOuterR)
            ),
            radius = carbonOuterR - 0.8.dp.toPx(),
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Profundidade entre a base de fibra de carbono e o aro de aço escovado
        drawCircle(
            color = Color(0xCC020305),
            radius = bezelOuterR + 2.2.dp.toPx(),
            center = Offset(center.x + 1.dp.toPx(), center.y + 2.dp.toPx())
        )

        // =========================================================================
        // 2. ARO EXTERNO DE AÇO ESCOVADO 3D (3 PLANOS: CHANFRO EXTERNO, FACE FRONTAL, PAREDE INTERNA)
        // =========================================================================
        val outerChamferW = (bezelStrokeW * 0.16f).coerceIn(1.8.dp.toPx(), 3.0.dp.toPx())
        val innerWallW = (bezelStrokeW * 0.22f).coerceIn(2.4.dp.toPx(), 4.0.dp.toPx())
        val frontFaceOuterR = bezelOuterR - outerChamferW * 0.65f
        val frontFaceInnerR = bezelInnerR + innerWallW * 0.72f
        val frontFaceMidR = (frontFaceOuterR + frontFaceInnerR) * 0.5f
        val frontFaceW = (frontFaceOuterR - frontFaceInnerR).coerceAtLeast(bezelStrokeW * 0.45f)

        // 2A. Lateral externa chanfrada (separa fisicamente o aro da fibra de carbono)
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFDCE6F2),
                    0.35f to Color(0xFF7B8796),
                    0.72f to Color(0xFF242C36),
                    1.00f to Color(0xFF141920)
                ),
                start = Offset(center.x - bezelOuterR, center.y - bezelOuterR),
                end = Offset(center.x + bezelOuterR, center.y + bezelOuterR)
            ),
            radius = bezelOuterR - outerChamferW * 0.5f,
            center = center,
            style = Stroke(width = outerChamferW)
        )

        // 2B. Face frontal principal em aço escovado acetinado (sem cromado artificial uniforme)
        drawCircle(
            brush = Brush.sweepGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF727D8B),
                    0.09f to Color(0xFFD3DDE8),
                    0.21f to Color(0xFF8E9AA8),
                    0.34f to Color(0xFF3A4350),
                    0.47f to Color(0xFFB7C2CE),
                    0.60f to Color(0xFF5D6775),
                    0.73f to Color(0xFF2D3541),
                    0.85f to Color(0xFFCBD6E2),
                    1.00f to Color(0xFF727D8B)
                ),
                center = center
            ),
            radius = frontFaceMidR,
            center = center,
            style = Stroke(width = frontFaceW)
        )
        // Reflexo direcional da face frontal (iluminação superior-esquerda -> queda controlada inferior-direita)
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x5EFFFFFF),
                    0.32f to Color(0x16DCE7F4),
                    0.68f to Color(0x4A080C12),
                    1.00f to Color(0x2A525E6C)
                ),
                start = Offset(center.x - bezelOuterR, center.y - bezelOuterR),
                end = Offset(center.x + bezelOuterR, center.y + bezelOuterR)
            ),
            radius = frontFaceMidR,
            center = center,
            style = Stroke(width = frontFaceW)
        )
        // Micro-linhas concêntricas finas de usinagem escovada na face frontal
        for (i in 1..5) {
            val r = frontFaceInnerR + frontFaceW * (i / 6f)
            drawCircle(
                color = if (i % 2 == 0) Color(0x20FFFFFF) else Color(0x24070A0F),
                radius = r,
                center = center,
                style = Stroke(width = 0.55.dp.toPx())
            )
        }

        // 2C. Parede lateral interna chanfrada descendo para o mostrador (gradiente invertido fisicamente realista)
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF1A212B),
                    0.42f to Color(0xFF394452),
                    0.78f to Color(0xFF8C9AAA),
                    1.00f to Color(0xFFBAC6D4)
                ),
                start = Offset(center.x - bezelInnerR, center.y - bezelInnerR),
                end = Offset(center.x + bezelInnerR, center.y + bezelInnerR)
            ),
            radius = bezelInnerR + innerWallW * 0.5f,
            center = center,
            style = Stroke(width = innerWallW)
        )

        // Arestas chanfradas definidas entre face frontal, borda externa e sulco interno
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xD8F2F8FF), Color(0x524A5664)),
                start = Offset(center.x - bezelOuterR, center.y - bezelOuterR),
                end = Offset(center.x + bezelOuterR, center.y + bezelOuterR)
            ),
            radius = bezelOuterR,
            center = center,
            style = Stroke(width = 1.15.dp.toPx())
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x98EBF4FC), Color(0x6612171E)),
                start = Offset(center.x - frontFaceInnerR, center.y - frontFaceInnerR),
                end = Offset(center.x + frontFaceInnerR, center.y + frontFaceInnerR)
            ),
            radius = frontFaceInnerR,
            center = center,
            style = Stroke(width = 0.95.dp.toPx())
        )
        drawCircle(
            color = Color(0xEA05070B),
            radius = bezelInnerR,
            center = center,
            style = Stroke(width = 2.4.dp.toPx())
        )

        // Borda interna do aro metálico: linha azul-ciano fria + reflexo metálico localizado no aço escovado
        drawCircle(
            color = lerp(CoolWhiteLed, hybrid.techCyanBright, 0.42f).copy(alpha = 0.52f * ledPower),
            radius = bezelInnerR - 1.2.dp.toPx(),
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
        if (sweptAngleDeg > 0.5f) {
            val bezelGlowR = bezelInnerR - 2.0.dp.toPx()
            val bezelGlowTL = Offset(center.x - bezelGlowR, center.y - bezelGlowR)
            val bezelGlowSize = Size(bezelGlowR * 2f, bezelGlowR * 2f)
            // Reflexo localizado na parede chanfrada interna do aro metálico acompanhando o arco luminoso
            val bevelCatchR = bezelInnerR + innerWallW * 0.48f
            drawArc(
                color = ambientReflectionColor.copy(alpha = 0.24f * hybrid.intensity * ledPower),
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = Offset(center.x - bevelCatchR, center.y - bevelCatchR),
                size = Size(bevelCatchR * 2f, bevelCatchR * 2f),
                style = Stroke(width = innerWallW * 0.72f, cap = StrokeCap.Round)
            )
            // Brilho metálico concentrado no setor próximo à ponta do ponteiro sobre o aço escovado
            val localBezelSpan = 34f.coerceAtMost(sweptAngleDeg)
            val localBezelStart = SportGaugeConstants.START_ANGLE_DEG + sweptAngleDeg - localBezelSpan
            drawArc(
                color = lerp(hybrid.techCyanBright, hybrid.arcCrestHighlight, 0.62f)
                    .copy(alpha = 0.34f * hybrid.intensity * ledPower),
                startAngle = localBezelStart,
                sweepAngle = localBezelSpan,
                useCenter = false,
                topLeft = Offset(center.x - bevelCatchR, center.y - bevelCatchR),
                size = Size(bevelCatchR * 2f, bevelCatchR * 2f),
                style = Stroke(width = innerWallW * 0.55f, cap = StrokeCap.Round)
            )
            drawArc(
                color = ambientReflectionColor.copy(alpha = 0.26f * hybrid.intensity * ledPower),
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = bezelGlowTL,
                size = bezelGlowSize,
                style = Stroke(width = 5.8.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = hybrid.arcCrestHighlight.copy(alpha = 0.56f * hybrid.intensity * ledPower),
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = bezelGlowTL,
                size = bezelGlowSize,
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // 6 Parafusos metálicos distribuídos simetricamente a cada 60° (fiel à referência)
        val outerScrewR = (bezelStrokeW * 0.24f).coerceIn(2.0.dp.toPx(), 3.3.dp.toPx())
        val outerScrewAngles = floatArrayOf(270f, 330f, 30f, 90f, 150f, 210f)
        for (angle in outerScrewAngles) {
            val rad = Math.toRadians(angle.toDouble())
            val sx = center.x + cos(rad).toFloat() * bezelMidR
            val sy = center.y + sin(rad).toFloat() * bezelMidR
            drawRecessedMachinedScrew(
                screwCenter = Offset(sx, sy),
                screwRadius = outerScrewR
            )
        }

        // =========================================================================
        // 3. CORPO INTERNO DO INSTRUMENTO (GRAFITE ESCURO + TEXTURA METÁLICA)
        // =========================================================================
        dialClipPath.reset()
        dialClipPath.addOval(
            Rect(
                left = center.x - dialFaceR,
                top = center.y - dialFaceR,
                right = center.x + dialFaceR,
                bottom = center.y + dialFaceR
            )
        )
        clipPath(dialClipPath) {
            // Fundo circular grafite escuro com profundidade radial
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF1E242D),
                        0.55f to Color(0xFF151A22),
                        0.84f to Color(0xFF0E1218),
                        1.00f to Color(0xFF06080C)
                    ),
                    center = Offset(center.x - dialFaceR * 0.08f, center.y - dialFaceR * 0.10f),
                    radius = dialFaceR * 1.05f
                ),
                radius = dialFaceR,
                center = center
            )

            // Textura metálica escovada muito discreta (anéis finos de usinagem no fundo)
            val subtleRings = 8
            for (rIdx in 1..subtleRings) {
                val frac = 0.50f + (rIdx.toFloat() / subtleRings.toFloat()) * 0.44f
                drawCircle(
                    color = if (rIdx % 2 == 0) Color(0x0AD8E4F2) else Color(0x0D020406),
                    radius = dialFaceR * frac,
                    center = center,
                    style = Stroke(width = 0.75.dp.toPx())
                )
            }

            // Brilho ambiente discreto Sport Hybrid refletido sobre o grafite metálico
            val dialLightScale = 0.32f + 0.68f * sweptFraction
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.80f to hybrid.techCyanCore.copy(alpha = 0.065f * dialLightScale * hybrid.intensity * ledPower),
                        0.95f to ambientReflectionColor.copy(alpha = 0.165f * dialLightScale * hybrid.intensity * ledPower),
                        1.00f to Color.Transparent
                    ),
                    center = center,
                    radius = dialFaceR
                ),
                radius = dialFaceR,
                center = center
            )

            // Reflexo óptico localizado acompanhando exatamente a ponta do ponteiro sobre o grafite metálico
            if (sweptFraction > 0.005f) {
                val glowCenter = Offset(
                    x = center.x + needleUx * (dialFaceR * 0.74f),
                    y = center.y + needleUy * (dialFaceR * 0.74f)
                )
                val glowR = dialFaceR * 0.42f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.00f to hybrid.arcCrestHighlight.copy(alpha = 0.24f * hybrid.intensity * ledPower),
                            0.46f to hybrid.arcEndColor.copy(alpha = 0.13f * hybrid.intensity * ledPower),
                            1.00f to Color.Transparent
                        ),
                        center = glowCenter,
                        radius = glowR
                    ),
                    radius = glowR,
                    center = glowCenter
                )
            }

            // Sombra interna de encaixe sob o aro externo (profundidade real)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.80f to Color.Transparent,
                        0.93f to Color(0x78020306),
                        1.00f to Color(0xD8010204)
                    ),
                    center = center,
                    radius = dialFaceR
                ),
                radius = dialFaceR,
                center = center
            )
        }

        // =========================================================================
        // 4. CAMADA DIGITAL INTEGRADA: ARCO LUMINOSO PROGRESSIVO + ESCALA FÍSICA 0 A 30 KM/L
        // =========================================================================
        val ledRailTopLeft = Offset(center.x - ledRailR, center.y - ledRailR)
        val ledRailSize = Size(ledRailR * 2f, ledRailR * 2f)

        // Canaleta óptica escura usinada sob a trilha digital (integração física-digital)
        drawArc(
            color = Color(0xCC04070C),
            startAngle = SportGaugeConstants.START_ANGLE_DEG,
            sweepAngle = SportGaugeConstants.SWEEP_ANGLE_DEG,
            useCenter = false,
            topLeft = ledRailTopLeft,
            size = ledRailSize,
            style = Stroke(width = 7.4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Trilha base azul-ciano tecnológica contínua (0 a 30 km/L)
        drawArc(
            color = hybrid.techCyanCore.copy(alpha = 0.22f * ledPower),
            startAngle = SportGaugeConstants.START_ANGLE_DEG,
            sweepAngle = SportGaugeConstants.SWEEP_ANGLE_DEG,
            useCenter = false,
            topLeft = ledRailTopLeft,
            size = ledRailSize,
            style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = lerp(CoolWhiteLed, hybrid.techCyanBright, 0.45f).copy(alpha = 0.56f * ledPower),
            startAngle = SportGaugeConstants.START_ANGLE_DEG,
            sweepAngle = SportGaugeConstants.SWEEP_ANGLE_DEG,
            useCenter = false,
            topLeft = ledRailTopLeft,
            size = ledRailSize,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Arco luminoso progressivo Sport Hybrid integrado à escala (acompanha exatamente 0 -> ponteiro)
        if (sweptAngleDeg > 0.5f) {
            val arcStartPt = Offset(
                x = center.x + cos(Math.toRadians(SportGaugeConstants.START_ANGLE_DEG.toDouble())).toFloat() * ledRailR,
                y = center.y + sin(Math.toRadians(SportGaugeConstants.START_ANGLE_DEG.toDouble())).toFloat() * ledRailR
            )
            val arcEndPt = Offset(
                x = center.x + needleUx * ledRailR,
                y = center.y + needleUy * ledRailR
            )
            val progressiveBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to hybrid.arcStartColor.copy(alpha = 0.88f * ledPower),
                    0.55f to hybrid.arcEndColor.copy(alpha = 0.94f * ledPower),
                    1.00f to hybrid.arcCrestHighlight.copy(alpha = 0.98f * ledPower)
                ),
                start = arcStartPt,
                end = arcEndPt
            )
            // Halo difuso tecnológico integrado ao mostrador
            drawArc(
                color = hybrid.arcEndColor.copy(alpha = 0.26f * hybrid.intensity * ledPower),
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = ledRailTopLeft,
                size = ledRailSize,
                style = Stroke(width = 9.4.dp.toPx(), cap = StrokeCap.Round)
            )
            // Núcleo luminoso progressivo (azul-ciano -> classificação real de consumo)
            drawArc(
                brush = progressiveBrush,
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = ledRailTopLeft,
                size = ledRailSize,
                style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round)
            )
            // Filamento óptico superior de alta definição
            drawArc(
                color = lerp(Color.White, hybrid.arcCrestHighlight, 0.55f).copy(alpha = 0.86f * ledPower),
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = ledRailTopLeft,
                size = ledRailSize,
                style = Stroke(width = 1.45.dp.toPx(), cap = StrokeCap.Round)
            )
            // Ponto óptico de acoplamento digital exatamente na ponta do arco com o ponteiro
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color.White.copy(alpha = 0.94f * ledPower),
                        0.40f to hybrid.arcCrestHighlight.copy(alpha = 0.65f * ledPower),
                        1.00f to Color.Transparent
                    ),
                    center = arcEndPt,
                    radius = 5.4.dp.toPx()
                ),
                radius = 5.4.dp.toPx(),
                center = arcEndPt
            )
        }

        // =========================================================================
        // 4B. PRECISION HUD EXTERNO E RADIAL (Microdivisões, referências e pontos azul-ciano)
        // =========================================================================
        drawPrecisionHudDetails(
            center = center,
            radius = radius,
            innerRingOuterR = innerRingOuterR,
            liveNeedleTenths = SportGaugeMath.roundToTenths(needleKmL.toDouble()),
            techCyanCore = hybrid.techCyanCore,
            techCyanBright = hybrid.techCyanBright,
            arcCrestHighlight = hybrid.arcCrestHighlight,
            hudPower = hudPower
        )

        // Marcações de 0 a 30 km/L com subdivisões de 1 km/L e micro-barreiras de 0,5 km/L em alto-relevo 3D
        val totalHalfSteps = (SportGaugeConstants.MAX_KML.roundToInt()) * 2 // 60 divisões uniformes de 4,5° cada
        val textSizePx = (radius * 0.138f).coerceIn(12.5.sp.toPx(), 19.sp.toPx())
        numeralShadowPaint.textSize = textSizePx
        numeralShadowPaint.strokeWidth = 2.4.dp.toPx()
        numeralShadowPaint.color = Color(0xD804060A).toArgb()

        numeralFillPaint.textSize = textSizePx
        val fm = numeralFillPaint.fontMetrics
        val numeralBaselineOffset = -(fm.ascent + fm.descent) * 0.5f

        val liveNeedleTenths = SportGaugeMath.roundToTenths(needleKmL.toDouble())
        val majorRelief = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.MAJOR)
        val unitRelief = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.UNIT)
        val halfRelief = SportGaugeLighting.resolveScaleTickRelief(ScaleTickTier.HALF_UNIT)

        for (stepIdx in 0..totalHalfSteps) {
            val tickKmL = stepIdx * 0.5
            val angleDeg = SportGaugeMath.valueToAngleDeg(tickKmL)
            val rad = Math.toRadians(angleDeg.toDouble())
            val ux = cos(rad).toFloat()
            val uy = sin(rad).toFloat()

            val isWholeKmL = stepIdx % 2 == 0
            val wholeKmL = stepIdx / 2
            val isMajor = isWholeKmL && (wholeKmL % SportGaugeConstants.MAJOR_STEP_KML == 0)
            val isPassed = liveNeedleTenths > 0.0 && liveNeedleTenths + 1e-4 >= tickKmL
            val passedTickGlow = lerp(CoolWhiteLedBright, hybrid.arcCrestHighlight, 0.58f)

            // Acendimento progressivo sequencial (0 -> 30) durante o Electronic Startup
            val tickFrac = (tickKmL / SportGaugeConstants.MAX_KML).toFloat().coerceIn(0f, 1f)
            val tickWake = if (scaleWakeProgress >= 0.999f) {
                1f
            } else {
                ((scaleWakeProgress * 1.20f - tickFrac * 0.92f) / 0.24f).coerceIn(0.16f, 1f)
            }
            val effectiveTickPower = (ledPower * tickWake).coerceIn(0.12f, 1f)

            when {
                isMajor -> {
                    val pIn = Offset(center.x + ux * majorTickInnerR, center.y + uy * majorTickInnerR)
                    val pOut = Offset(center.x + ux * tickOuterR, center.y + uy * tickOuterR)

                    drawRaised3DMetallicTick(
                        pIn = pIn,
                        pOut = pOut,
                        spec = majorRelief,
                        tier = ScaleTickTier.MAJOR,
                        isPassed = isPassed,
                        passedGlowColor = passedTickGlow,
                        techCyanCore = hybrid.techCyanCore,
                        ledPower = effectiveTickPower
                    )

                    // Número metálico prateado (0, 5, 10, 15, 20, 25, 30)
                    val lx = center.x + ux * numeralR
                    val ly = center.y + uy * numeralR + numeralBaselineOffset
                    val label = wholeKmL.toString()
                    drawContext.canvas.nativeCanvas.drawText(label, lx, ly, numeralShadowPaint)
                    numeralFillPaint.color = if (isPassed) {
                        lerp(Color.White, hybrid.arcCrestHighlight, 0.22f)
                            .copy(alpha = (0.99f * effectiveTickPower).coerceIn(0.45f, 1f)).toArgb()
                    } else {
                        Color(0xFFD6E0EC).copy(alpha = (0.92f * effectiveTickPower).coerceIn(0.32f, 0.94f)).toArgb()
                    }
                    drawContext.canvas.nativeCanvas.drawText(label, lx, ly, numeralFillPaint)
                }

                isWholeKmL -> {
                    // Barreira secundária de 1 km/L em alto-relevo metálico 3D
                    val pIn = Offset(center.x + ux * unitTickInnerR, center.y + uy * unitTickInnerR)
                    val pOut = Offset(center.x + ux * tickOuterR, center.y + uy * tickOuterR)

                    drawRaised3DMetallicTick(
                        pIn = pIn,
                        pOut = pOut,
                        spec = unitRelief,
                        tier = ScaleTickTier.UNIT,
                        isPassed = isPassed,
                        passedGlowColor = passedTickGlow,
                        techCyanCore = hybrid.techCyanCore,
                        ledPower = effectiveTickPower
                    )
                }

                else -> {
                    // Subdivisão fina uniforme de 0,5 km/L em alto-relevo 3D discreto
                    val pIn = Offset(center.x + ux * halfTickInnerR, center.y + uy * halfTickInnerR)
                    val pOut = Offset(center.x + ux * tickOuterR, center.y + uy * tickOuterR)

                    drawRaised3DMetallicTick(
                        pIn = pIn,
                        pOut = pOut,
                        spec = halfRelief,
                        tier = ScaleTickTier.HALF_UNIT,
                        isPassed = isPassed,
                        passedGlowColor = passedTickGlow,
                        techCyanCore = hybrid.techCyanCore,
                        ledPower = effectiveTickPower
                    )
                }
            }
        }

        // Unidade "KM/L" limpa na parte superior da abertura inferior entre 0 e 30, reservando a faixa inferior livre para a classificação
        bottomUnitPaint.textSize = (radius * 0.068f).coerceIn(8.0.sp.toPx(), 10.5.sp.toPx())
        bottomUnitPaint.color = Color(0xFFC5D0DC).copy(alpha = 0.84f * hudPower).toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            "KM/L",
            center.x,
            center.y + radius * 0.548f,
            bottomUnitPaint
        )

        // =========================================================================
        // 5. ANEL METÁLICO INTERNO ESCOVADO + 8 PARAFUSOS/REBITES SIMÉTRICOS
        // =========================================================================
        // Reflexo metálico híbrido discreto na ranhura externa do anel acompanhando o ponteiro
        if (sweptAngleDeg > 0.5f) {
            val innerGrooveR = innerRingOuterR + 1.8.dp.toPx()
            drawArc(
                color = ambientReflectionColor.copy(alpha = 0.28f * hybrid.intensity * ledPower),
                startAngle = SportGaugeConstants.START_ANGLE_DEG,
                sweepAngle = sweptAngleDeg,
                useCenter = false,
                topLeft = Offset(center.x - innerGrooveR, center.y - innerGrooveR),
                size = Size(innerGrooveR * 2f, innerGrooveR * 2f),
                style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        drawCircle(
            color = Color(0xBC020305),
            radius = innerRingOuterR + 2.5.dp.toPx(),
            center = Offset(center.x + 1.dp.toPx(), center.y + 2.2.dp.toPx())
        )
        drawCircle(
            brush = Brush.sweepGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF77818D),
                    0.12f to Color(0xFFE4ECF5),
                    0.26f to Color(0xFF96A1AE),
                    0.39f to Color(0xFF47505C),
                    0.52f to Color(0xFFD5DFEA),
                    0.66f to Color(0xFF7D8794),
                    0.79f to Color(0xFF3E4753),
                    0.91f to Color(0xFFDFE8F2),
                    1.00f to Color(0xFF77818D)
                ),
                center = center
            ),
            radius = innerRingMidR,
            center = center,
            style = Stroke(width = innerRingStrokeW)
        )
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x4EFFFFFF),
                    0.46f to Color.Transparent,
                    1.00f to Color(0x5205070B)
                ),
                start = Offset(center.x - innerRingOuterR, center.y - innerRingOuterR),
                end = Offset(center.x + innerRingOuterR, center.y + innerRingOuterR)
            ),
            radius = innerRingMidR,
            center = center,
            style = Stroke(width = innerRingStrokeW)
        )
        // Micro-linhas circulares de torneamento no anel metálico interno
        for (g in 1..6) {
            val r = innerRingInnerR + innerRingStrokeW * (g / 7f)
            drawCircle(
                color = if (g % 2 == 0) Color(0x26FFFFFF) else Color(0x24090D12),
                radius = r,
                center = center,
                style = Stroke(width = 0.6.dp.toPx())
            )
        }
        drawCircle(
            color = Color(0xD6ECF4FC),
            radius = innerRingOuterR,
            center = center,
            style = Stroke(width = 1.2.dp.toPx())
        )
        drawCircle(
            color = Color(0xFF0A0D12),
            radius = innerRingInnerR,
            center = center,
            style = Stroke(width = 2.4.dp.toPx())
        )
        drawCircle(
            color = Color(0xA89BA8B7),
            radius = innerRingInnerR + 1.2.dp.toPx(),
            center = center,
            style = Stroke(width = 0.9.dp.toPx())
        )

        // 8 Rebites/parafusos metálicos distribuídos simetricamente no anel interno (fiel à foto)
        val innerRivetR = (innerRingStrokeW * 0.19f).coerceIn(1.6.dp.toPx(), 2.6.dp.toPx())
        for (idx in 0 until 8) {
            val deg = 22.5f + idx * 45f
            val rad = Math.toRadians(deg.toDouble())
            val rx = center.x + cos(rad).toFloat() * innerRingMidR
            val ry = center.y + sin(rad).toFloat() * innerRingMidR
            drawRecessedMachinedScrew(
                screwCenter = Offset(rx, ry),
                screwRadius = innerRivetR,
                drawSlot = false
            )
        }

        // Pulso de ignição azul-ciano percorrendo o aro interno UMA ÚNICA VEZ durante o Electronic Startup
        if (ignitionPulse.isActive) {
            drawInnerRingIgnitionPulse(
                center = center,
                innerRingOuterR = innerRingOuterR,
                innerRingMidR = innerRingMidR,
                innerRingStrokeW = innerRingStrokeW,
                pulse = ignitionPulse,
                techCyanCore = hybrid.techCyanCore,
                techCyanBright = hybrid.techCyanBright
            )
        }

        // =========================================================================
        // 6. DISPLAY DIGITAL CIRCULAR CENTRAL + PRECISION HUD + 4 MARCADORES LED
        //    (Superior 270°, Inferior 90°, Esquerda 180°, Direita 0°)
        // =========================================================================
        oledClipPath.reset()
        oledClipPath.addOval(
            Rect(
                left = center.x - oledR,
                top = center.y - oledR,
                right = center.x + oledR,
                bottom = center.y + oledR
            )
        )
        clipPath(oledClipPath) {
            // Fundo preto azulado / grafite profundo com iluminação azul-branca discreta
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF15253A),
                        0.54f to Color(0xFF0C1522),
                        0.86f to Color(0xFF070C14),
                        1.00f to Color(0xFF04070B)
                    ),
                    center = Offset(center.x, center.y - oledR * 0.12f),
                    radius = oledR * 1.08f
                ),
                radius = oledR,
                center = center
            )

            // Halo azul-ciano tecnológico discreto no perímetro do display digital central
            drawCircle(
                color = hybrid.techCyanCore.copy(alpha = 0.26f * displayHudPower),
                radius = oledR - 1.5.dp.toPx(),
                center = center,
                style = Stroke(width = 2.4.dp.toPx())
            )
            drawCircle(
                color = lerp(CoolWhiteLed, hybrid.techCyanBright, 0.55f).copy(alpha = 0.44f * displayHudPower),
                radius = oledR - 1.2.dp.toPx(),
                center = center,
                style = Stroke(width = 1.0.dp.toPx())
            )

            // Contorno técnico HUD interno + 4 micro-marcas diagonais + pontos azul-ciano + divisores do visor
            val markerOrbitR = oledR * 0.875f
            drawCircle(
                color = hybrid.techCyanCore.copy(alpha = 0.24f * displayHudPower),
                radius = markerOrbitR,
                center = center,
                style = Stroke(width = 0.85.dp.toPx())
            )
            val hudDiagonals = floatArrayOf(45f, 135f, 225f, 315f)
            for (diagDeg in hudDiagonals) {
                val dRad = Math.toRadians(diagDeg.toDouble())
                val dux = cos(dRad).toFloat()
                val duy = sin(dRad).toFloat()
                val innerPt = Offset(center.x + dux * (markerOrbitR * 0.89f), center.y + duy * (markerOrbitR * 0.89f))
                val outerPt = Offset(center.x + dux * (markerOrbitR * 1.01f), center.y + duy * (markerOrbitR * 1.01f))
                drawLine(
                    color = hybrid.techCyanBright.copy(alpha = 0.42f * displayHudPower),
                    start = innerPt,
                    end = outerPt,
                    strokeWidth = 1.0.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = hybrid.techCyanBright.copy(alpha = 0.62f * displayHudPower),
                    radius = 1.15.dp.toPx(),
                    center = Offset(center.x + dux * (markerOrbitR * 1.06f), center.y + duy * (markerOrbitR * 1.06f))
                )
            }
            // Duas micro-linhas técnicas horizontais laterais enquadrando o eixo central entre estado superior e valor inferior
            val horizonStartR = oledR * 0.34f
            val horizonEndR = oledR * 0.72f
            drawLine(
                color = hybrid.techCyanCore.copy(alpha = 0.36f * displayHudPower),
                start = Offset(center.x - horizonEndR, center.y),
                end = Offset(center.x - horizonStartR, center.y),
                strokeWidth = 0.85.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = hybrid.techCyanCore.copy(alpha = 0.36f * displayHudPower),
                start = Offset(center.x + horizonStartR, center.y),
                end = Offset(center.x + horizonEndR, center.y),
                strokeWidth = 0.85.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 4 MARCADORES LED SEGMENTADOS SIMÉTRICOS DE CLASSIFICAÇÃO DO CONSUMO
            // Todos exibem a mesma classificação ativa (Vermelho / Laranja / Verde / Azul / Standby)
            val cardinalCenters = floatArrayOf(270f, 90f, 180f, 0f)
            for (cardinalDeg in cardinalCenters) {
                drawSegmentedLedClassificationMarker(
                    center = center,
                    orbitRadius = markerOrbitR,
                    centerAngleDeg = cardinalDeg,
                    isActive = isMeasurementActive,
                    primaryColor = markerPrimary,
                    glowColor = markerGlow,
                    ledPower = displayHudPower
                )
            }
        }
    }
}

/**
 * Camada frontal física do ponteiro Sport Vermelho 3D + Eixo Central Circular Metálico.
 * O ponteiro parte exatamente do eixo central geométrico e aponta com precisão para a escala 0..30 km/L.
 */
@Composable
internal fun SportPremiumGaugeNeedleOverlayCanvas(
    controller: SportGaugeAnimationController,
    modifier: Modifier = Modifier
) {
    val needleSoftShadowPath = remember { Path() }
    val needleShadowPath = remember { Path() }
    val needleSideAPath = remember { Path() }
    val needleSideBPath = remember { Path() }
    val needleHighlightPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 24f || h <= 24f) return@Canvas

        val needleKmL = controller.needleKmL
        val ledPower = controller.ledPower
        // A lâmina acompanha a classificação real de eficiência, sem alterar a geometria ou a animação.
        val needlePrimaryColor = controller.markerPrimaryColorState.value
        val needleGlowColor = controller.markerGlowColorState.value
        val needleCoreColor = lerp(needlePrimaryColor, Color.White, 0.10f)
        val needleBrightColor = lerp(needleGlowColor, Color.White, 0.34f)
        val radius = minOf(w, h) * 0.5f
        val center = Offset(w * 0.5f, h * 0.5f)

        val angleDeg = SportGaugeMath.valueToAngleDeg(needleKmL.toDouble())
        val rad = Math.toRadians(angleDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val px = -uy
        val py = ux

        // Ponteiro alongado e esportivo partindo exatamente do eixo central até a escala externa (0..30)
        val hubR = (radius * 0.056f).coerceIn(5.8.dp.toPx(), 8.8.dp.toPx())
        val tipLen = radius * 0.778f
        val tailLen = radius * 0.092f
        val halfBaseW = (radius * 0.022f).coerceIn(2.1.dp.toPx(), 3.2.dp.toPx())
        val halfTipW = 0.75.dp.toPx()

        val tailPt = Offset(center.x - ux * tailLen, center.y - uy * tailLen)
        val baseCollarPt = Offset(center.x + ux * (hubR * 0.55f), center.y + uy * (hubR * 0.55f))
        val tipPt = Offset(center.x + ux * tipLen, center.y + uy * tipLen)

        val baseSideA = Offset(tailPt.x + px * halfBaseW, tailPt.y + py * halfBaseW)
        val baseSideB = Offset(tailPt.x - px * halfBaseW, tailPt.y - py * halfBaseW)
        val tipSideA = Offset(tipPt.x + px * halfTipW, tipPt.y + py * halfTipW)
        val tipSideB = Offset(tipPt.x - px * halfTipW, tipPt.y - py * halfTipW)

        // 1. Sombra direcional 3D projetada SEMPRE para o lado direito (+X constante e contínuo)
        val softShadowOffset = SportGaugeLighting.rightSideShadowOffset(
            baseOffsetXPx = 5.2.dp.toPx(),
            baseOffsetYPx = 2.3.dp.toPx()
        )
        val coreShadowOffset = SportGaugeLighting.rightSideShadowOffset(
            baseOffsetXPx = 3.2.dp.toPx(),
            baseOffsetYPx = 1.4.dp.toPx()
        )
        val penumbraExpand = 0.85.dp.toPx()
        needleSoftShadowPath.reset()
        needleSoftShadowPath.moveTo(
            baseSideA.x + px * penumbraExpand + softShadowOffset.x,
            baseSideA.y + py * penumbraExpand + softShadowOffset.y
        )
        needleSoftShadowPath.lineTo(
            tipSideA.x + px * (penumbraExpand * 0.6f) + softShadowOffset.x,
            tipSideA.y + py * (penumbraExpand * 0.6f) + softShadowOffset.y
        )
        needleSoftShadowPath.lineTo(
            tipSideB.x - px * (penumbraExpand * 0.6f) + softShadowOffset.x,
            tipSideB.y - py * (penumbraExpand * 0.6f) + softShadowOffset.y
        )
        needleSoftShadowPath.lineTo(
            baseSideB.x - px * penumbraExpand + softShadowOffset.x,
            baseSideB.y - py * penumbraExpand + softShadowOffset.y
        )
        needleSoftShadowPath.close()
        drawPath(path = needleSoftShadowPath, color = Color(0x42000000))

        needleShadowPath.reset()
        needleShadowPath.moveTo(baseSideA.x + coreShadowOffset.x, baseSideA.y + coreShadowOffset.y)
        needleShadowPath.lineTo(tipSideA.x + coreShadowOffset.x, tipSideA.y + coreShadowOffset.y)
        needleShadowPath.lineTo(tipSideB.x + coreShadowOffset.x, tipSideB.y + coreShadowOffset.y)
        needleShadowPath.lineTo(baseSideB.x + coreShadowOffset.x, baseSideB.y + coreShadowOffset.y)
        needleShadowPath.close()
        drawPath(path = needleShadowPath, color = Color(0x9A000000))

        // 2. Iluminação LED vermelha contínua da BASE até a PONTA do ponteiro
        // Halo externo difuso ao longo de toda a extensão do ponteiro (base -> ponta)
        drawLine(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to needleCoreColor.copy(alpha = 0.30f * ledPower),
                    0.50f to SportNeedleRedCore.copy(alpha = 0.36f * ledPower),
                    1.00f to needleBrightColor.copy(alpha = 0.44f * ledPower)
                ),
                start = tailPt,
                end = tipPt
            ),
            start = tailPt,
            end = tipPt,
            strokeWidth = 8.4.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Halo LED concentrado contínuo da base até a ponta
        drawLine(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to SportNeedleRedCore.copy(alpha = 0.56f * ledPower),
                    0.55f to SportNeedleRedBright.copy(alpha = 0.64f * ledPower),
                    1.00f to Color(0xFFFF8894).copy(alpha = 0.74f * ledPower)
                ),
                start = baseCollarPt,
                end = tipPt
            ),
            start = baseCollarPt,
            end = tipPt,
            strokeWidth = 4.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Emissor LED de base (ponto onde a luz entra na lâmina acrílica junto ao eixo central)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFF9AA4).copy(alpha = 0.58f * ledPower),
                    0.48f to SportNeedleRedCore.copy(alpha = 0.34f * ledPower),
                    1.00f to Color.Transparent
                ),
                center = baseCollarPt,
                radius = hubR * 1.45f
            ),
            radius = hubR * 1.45f,
            center = baseCollarPt
        )

        // 3. Corpo principal 3D chanfrado do ponteiro (espessura prismática + contraste direcional nítido)
        val sideAShadeFactor = (-uy * 0.5f + 0.5f).coerceIn(0f, 1f)
        val sideBShadeFactor = 1f - sideAShadeFactor

        val litBase = lerp(needleCoreColor, Color.Black, 0.18f)
        val litMid = needleCoreColor
        val litTip = needleBrightColor
        val shadedBase = lerp(needleCoreColor, Color.Black, 0.72f)
        val shadedMid = lerp(needleCoreColor, Color.Black, 0.42f)
        val shadedTip = lerp(needleBrightColor, Color.Black, 0.24f)

        // Base de espessura metálica escura sob o corpo vermelho (profundidade lateral física da lâmina)
        val thicknessOffset = SportGaugeLighting.rightSideShadowOffset(
            baseOffsetXPx = 0.95.dp.toPx(),
            baseOffsetYPx = 0.65.dp.toPx()
        )
        drawLine(
            color = Color(0xD8000000),
            start = Offset(tailPt.x + thicknessOffset.x, tailPt.y + thicknessOffset.y),
            end = Offset(tipPt.x + thicknessOffset.x, tipPt.y + thicknessOffset.y),
            strokeWidth = (halfBaseW * 1.15f),
            cap = StrokeCap.Butt
        )

        needleSideAPath.reset()
        needleSideAPath.moveTo(tailPt.x, tailPt.y)
        needleSideAPath.lineTo(baseSideA.x, baseSideA.y)
        needleSideAPath.lineTo(tipSideA.x, tipSideA.y)
        needleSideAPath.lineTo(tipPt.x, tipPt.y)
        needleSideAPath.close()
        drawPath(
            path = needleSideAPath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to lerp(litBase, shadedBase, sideAShadeFactor),
                    0.35f to lerp(litMid, shadedMid, sideAShadeFactor),
                    1.00f to lerp(litTip, shadedTip, sideAShadeFactor)
                ),
                start = tailPt,
                end = tipPt
            )
        )

        needleSideBPath.reset()
        needleSideBPath.moveTo(tailPt.x, tailPt.y)
        needleSideBPath.lineTo(tipPt.x, tipPt.y)
        needleSideBPath.lineTo(tipSideB.x, tipSideB.y)
        needleSideBPath.lineTo(baseSideB.x, baseSideB.y)
        needleSideBPath.close()
        drawPath(
            path = needleSideBPath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to lerp(litBase, shadedBase, sideBShadeFactor),
                    0.35f to lerp(litMid, shadedMid, sideBShadeFactor),
                    1.00f to lerp(litTip, shadedTip, sideBShadeFactor)
                ),
                start = tailPt,
                end = tipPt
            )
        )

        // Contrapeso traseiro metálico escovado (transição mecânica entre cubo central e lâmina vermelha)
        val counterweightEnd = Offset(center.x + ux * (hubR * 1.25f), center.y + uy * (hubR * 1.25f))
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF47525F), Color(0xFFB7C3D0), Color(0xFF232B35)),
                start = tailPt,
                end = counterweightEnd
            ),
            start = tailPt,
            end = counterweightEnd,
            strokeWidth = (halfBaseW * 1.48f),
            cap = StrokeCap.Butt
        )
        // Aresta metálica direcional fina na lateral iluminada da lâmina vermelha
        val litEdgeSign = if (sideAShadeFactor < sideBShadeFactor) 1f else -1f
        drawLine(
            color = Color.White.copy(alpha = 0.68f * ledPower),
            start = Offset(
                baseCollarPt.x + px * (halfBaseW * 0.68f * litEdgeSign),
                baseCollarPt.y + py * (halfBaseW * 0.68f * litEdgeSign)
            ),
            end = Offset(
                tipPt.x + px * (halfTipW * 0.72f * litEdgeSign),
                tipPt.y + py * (halfTipW * 0.72f * litEdgeSign)
            ),
            strokeWidth = 0.65.dp.toPx(),
            cap = StrokeCap.Round
        )

        // 4. Filamento óptico LED central luminoso contínuo da base até a ponta
        val coreBaseHalfW = 0.85.dp.toPx()
        val coreTipHalfW = 0.38.dp.toPx()
        needleHighlightPath.reset()
        needleHighlightPath.moveTo(tailPt.x + px * coreBaseHalfW, tailPt.y + py * coreBaseHalfW)
        needleHighlightPath.lineTo(tipPt.x + px * coreTipHalfW, tipPt.y + py * coreTipHalfW)
        needleHighlightPath.lineTo(tipPt.x - px * coreTipHalfW, tipPt.y - py * coreTipHalfW)
        needleHighlightPath.lineTo(tailPt.x - px * coreBaseHalfW, tailPt.y - py * coreBaseHalfW)
        needleHighlightPath.close()
        drawPath(
            path = needleHighlightPath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFB5BC).copy(alpha = 0.84f * ledPower),
                    0.30f to Color(0xFFFFDCE0).copy(alpha = 0.92f * ledPower),
                    0.85f to Color(0xFFFFEEF0).copy(alpha = 0.96f * ledPower),
                    1.00f to Color(0xFFFFFFFF).copy(alpha = 0.98f * ledPower)
                ),
                start = tailPt,
                end = tipPt
            )
        )

        // Ponto LED vermelho concentrado na ponta do ponteiro
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFE4E7).copy(alpha = 0.95f * ledPower),
                    0.42f to SportNeedleRedCore.copy(alpha = 0.56f * ledPower),
                    1.00f to Color.Transparent
                ),
                center = tipPt,
                radius = 5.0.dp.toPx()
            ),
            radius = 5.0.dp.toPx(),
            center = tipPt
        )

        // 5. Eixo Central Circular Metálico Usinado (preservado exatamente no centro geométrico)
        val hubShadowOffset = SportGaugeLighting.rightSideShadowOffset(
            baseOffsetXPx = 2.4.dp.toPx(),
            baseOffsetYPx = 1.3.dp.toPx()
        )
        drawCircle(
            color = Color(0xD2020305),
            radius = hubR * 1.28f,
            center = Offset(center.x + hubShadowOffset.x, center.y + hubShadowOffset.y)
        )
        // Anel metálico escuro de encaixe + reflexo LED sutil sob a borda do cubo
        drawCircle(
            color = Color(0xFF151B24),
            radius = hubR * 1.12f,
            center = center
        )
        drawCircle(
            color = SportNeedleRedCore.copy(alpha = 0.32f * ledPower),
            radius = hubR * 1.12f,
            center = center,
            style = Stroke(width = 1.05.dp.toPx())
        )
        // Chanfro externo escovado do cubo metálico
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFF5FAFE),
                    0.38f to Color(0xFF93A0AE),
                    0.76f to Color(0xFF262F3A),
                    1.00f to Color(0xFF5D6977)
                ),
                start = Offset(center.x - hubR, center.y - hubR),
                end = Offset(center.x + hubR, center.y + hubR)
            ),
            radius = hubR,
            center = center
        )
        // Cúpula central usinada acetinada com brilho superior-esquerdo controlado
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFE7EFF7),
                    0.46f to Color(0xFF6B7786),
                    0.85f to Color(0xFF1F2630),
                    1.00f to Color(0xFF11161D)
                ),
                center = Offset(center.x - hubR * 0.28f, center.y - hubR * 0.28f),
                radius = hubR * 0.88f
            ),
            radius = hubR * 0.68f,
            center = center
        )
        drawCircle(
            color = Color(0x98FFFFFF),
            radius = hubR * 0.68f,
            center = center,
            style = Stroke(width = 0.65.dp.toPx())
        )
    }
}

/**
 * Desenha uma marcação da escala (0 a 30 km/L) como peça física metálica usinada em aço escovado prata:
 * - Sombra projetada complementar (sem depender exclusivamente de manchas escuras);
 * - Sulco de separação definido entre a peça e o mostrador grafite;
 * - Face lateral inferior-direita chanfrada em grafite metálico;
 * - Face lateral superior-esquerda chanfrada refletindo luz direcional;
 * - Face superior em aço escovado prata com alto contraste e aresta especular superior-esquerda.
 */
private fun DrawScope.drawRaised3DMetallicTick(
    pIn: Offset,
    pOut: Offset,
    spec: ScaleTickReliefSpec,
    tier: ScaleTickTier,
    isPassed: Boolean,
    passedGlowColor: Color,
    techCyanCore: Color,
    ledPower: Float
) {
    val bodyW = spec.bodyWidthDp.dp.toPx()
    val bevelPx = spec.bevelDepthDp.dp.toPx()
    val grooveW = spec.grooveWidthDp.dp.toPx()
    val highlightW = spec.highlightWidthDp.dp.toPx()
    val shadowW = spec.shadowWidthDp.dp.toPx()
    val shadowDx = spec.shadowOffsetXDp.dp.toPx()
    val shadowDy = spec.shadowOffsetYDp.dp.toPx()
    val hiDx = spec.highlightOffsetXDp.dp.toPx()
    val hiDy = spec.highlightOffsetYDp.dp.toPx()

    // 1. Sombra projetada complementar (controlada para dar altura sem escurecer artificialmente)
    val penumbraScale = 1.30f
    drawLine(
        color = when (tier) {
            ScaleTickTier.MAJOR -> Color(0x4C000000)
            ScaleTickTier.UNIT -> Color(0x3E000000)
            ScaleTickTier.HALF_UNIT -> Color(0x30000000)
        },
        start = Offset(pIn.x + shadowDx * penumbraScale, pIn.y + shadowDy * penumbraScale),
        end = Offset(pOut.x + shadowDx * penumbraScale, pOut.y + shadowDy * penumbraScale),
        strokeWidth = shadowW + 0.85.dp.toPx(),
        cap = StrokeCap.Butt
    )
    drawLine(
        color = when (tier) {
            ScaleTickTier.MAJOR -> Color(0xC8020408)
            ScaleTickTier.UNIT -> Color(0xB8020408)
            ScaleTickTier.HALF_UNIT -> Color(0x9C020408)
        },
        start = Offset(pIn.x + shadowDx, pIn.y + shadowDy),
        end = Offset(pOut.x + shadowDx, pOut.y + shadowDy),
        strokeWidth = shadowW,
        cap = StrokeCap.Butt
    )

    // 2. Sulco de separação usinado entre a peça metálica e o mostrador
    drawLine(
        color = Color(0xDC05080D),
        start = Offset(pIn.x + 0.22.dp.toPx(), pIn.y + 0.26.dp.toPx()),
        end = Offset(pOut.x + 0.22.dp.toPx(), pOut.y + 0.26.dp.toPx()),
        strokeWidth = grooveW,
        cap = StrokeCap.Butt
    )

    // 3. Face lateral chanfrada inferior-direita em grafite metálico (nítida e claramente identificável)
    val wallDx = bevelPx * 0.70f
    val wallDy = bevelPx * 0.82f
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF4C5968), Color(0xFF28323E), Color(0xFF1A222C)),
            start = pOut,
            end = pIn
        ),
        start = Offset(pIn.x + wallDx, pIn.y + wallDy),
        end = Offset(pOut.x + wallDx, pOut.y + wallDy),
        strokeWidth = bodyW,
        cap = StrokeCap.Butt
    )

    // 4. Face lateral chanfrada superior-esquerda refletindo luz direcional
    val catchDx = -bevelPx * 0.40f
    val catchDy = -bevelPx * 0.46f
    val alphaScale = ledPower.coerceIn(0.32f, 1f)
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFF8FCFF).copy(alpha = (if (tier == ScaleTickTier.MAJOR) 0.88f else 0.72f) * alphaScale),
                Color(0xFFC2D0DF).copy(alpha = (if (tier == ScaleTickTier.MAJOR) 0.76f else 0.58f) * alphaScale)
            ),
            start = pOut,
            end = pIn
        ),
        start = Offset(pIn.x + catchDx, pIn.y + catchDy),
        end = Offset(pOut.x + catchDx, pOut.y + catchDy),
        strokeWidth = bodyW * 0.94f,
        cap = StrokeCap.Butt
    )

    // 5. Reflexo híbrido integrado controlado (verde/azul-ciano/classificação) sem neon excessivo
    if (tier == ScaleTickTier.MAJOR) {
        drawLine(
            color = (if (isPassed) passedGlowColor else techCyanCore)
                .copy(alpha = (if (isPassed) 0.36f else 0.14f) * ledPower),
            start = pIn,
            end = pOut,
            strokeWidth = bodyW + 1.35.dp.toPx(),
            cap = StrokeCap.Butt
        )
    } else if (tier == ScaleTickTier.UNIT && isPassed) {
        drawLine(
            color = passedGlowColor.copy(alpha = 0.24f * ledPower),
            start = pIn,
            end = pOut,
            strokeWidth = bodyW + 0.85.dp.toPx(),
            cap = StrokeCap.Butt
        )
    }

    // 6. Face superior em aço escovado prata (alto contraste sobre grafite escuro)
    val bodyBrush = when (tier) {
        ScaleTickTier.MAJOR -> if (isPassed) {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFFFFF).copy(alpha = 0.99f * alphaScale),
                    0.46f to lerp(Color(0xFFEAF4FC), passedGlowColor, 0.24f).copy(alpha = 0.97f * alphaScale),
                    1.00f to lerp(Color(0xFFB4C3D4), passedGlowColor, 0.38f).copy(alpha = 0.94f * alphaScale)
                ),
                start = pOut,
                end = pIn
            )
        } else {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFF3F8FD).copy(alpha = 0.97f * alphaScale),
                    0.46f to Color(0xFFCBD7E4).copy(alpha = 0.94f * alphaScale),
                    1.00f to Color(0xFF96A5B5).copy(alpha = 0.90f * alphaScale)
                ),
                start = pOut,
                end = pIn
            )
        }

        ScaleTickTier.UNIT -> if (isPassed) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFF6FCFF).copy(alpha = 0.97f * alphaScale),
                    lerp(Color(0xFFCCDFEE), passedGlowColor, 0.55f).copy(alpha = 0.91f * alphaScale)
                ),
                start = pOut,
                end = pIn
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE3ECF5).copy(alpha = 0.92f * alphaScale),
                    Color(0xFF95A3B3).copy(alpha = 0.84f * alphaScale)
                ),
                start = pOut,
                end = pIn
            )
        }

        ScaleTickTier.HALF_UNIT -> if (isPassed) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFECF9FF).copy(alpha = 0.92f * alphaScale),
                    lerp(Color(0xFFC0D4E6), passedGlowColor, 0.45f).copy(alpha = 0.84f * alphaScale)
                ),
                start = pOut,
                end = pIn
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFC6D2DF).copy(alpha = 0.82f * alphaScale),
                    Color(0xFF8190A0).copy(alpha = 0.74f * alphaScale)
                ),
                start = pOut,
                end = pIn
            )
        }
    }
    drawLine(
        brush = bodyBrush,
        start = pIn,
        end = pOut,
        strokeWidth = bodyW,
        cap = StrokeCap.Butt
    )

    // 7. Reflexo metálico direcional nítido na aresta superior-esquerda
    val highlightColor = when (tier) {
        ScaleTickTier.MAJOR -> (if (isPassed) Color(0xFFFFFFFF) else Color(0xFFF7FBFF))
            .copy(alpha = (if (isPassed) 0.98f else 0.88f) * alphaScale)
        ScaleTickTier.UNIT -> (if (isPassed) Color(0xFFF9FDFF) else Color(0xFFECF4FC))
            .copy(alpha = (if (isPassed) 0.88f else 0.74f) * alphaScale)
        ScaleTickTier.HALF_UNIT -> (if (isPassed) Color(0xFFEFFAFF) else Color(0xFFE0EAF5))
            .copy(alpha = (if (isPassed) 0.76f else 0.60f) * alphaScale)
    }
    drawLine(
        color = highlightColor,
        start = Offset(pIn.x + hiDx, pIn.y + hiDy),
        end = Offset(pOut.x + hiDx, pOut.y + hiDy),
        strokeWidth = highlightW,
        cap = StrokeCap.Butt
    )
}

/**
 * Desenha o pulso luminoso azul-ciano de ignição percorrendo o aro interno metálico uma única vez
 * durante o Electronic Startup (com entrada/saída progressivas e reflexo sutil no aço escovado).
 */
private fun DrawScope.drawInnerRingIgnitionPulse(
    center: Offset,
    innerRingOuterR: Float,
    innerRingMidR: Float,
    innerRingStrokeW: Float,
    pulse: IgnitionPulseState,
    techCyanCore: Color,
    techCyanBright: Color
) {
    val alpha = pulse.alpha
    if (alpha <= 0.01f) return

    val headDeg = pulse.headAngleDeg
    val trailDeg = pulse.trailSweepDeg
    val outerTL = Offset(center.x - innerRingOuterR, center.y - innerRingOuterR)
    val outerSize = Size(innerRingOuterR * 2f, innerRingOuterR * 2f)
    val midTL = Offset(center.x - innerRingMidR, center.y - innerRingMidR)
    val midSize = Size(innerRingMidR * 2f, innerRingMidR * 2f)

    // Reflexo azul-ciano sutil varrendo a superfície escovada do anel metálico interno
    drawArc(
        color = techCyanCore.copy(alpha = 0.17f * alpha),
        startAngle = headDeg - trailDeg,
        sweepAngle = trailDeg,
        useCenter = false,
        topLeft = midTL,
        size = midSize,
        style = Stroke(width = innerRingStrokeW * 0.78f, cap = StrokeCap.Round)
    )

    // Halo óptico controlado na borda externa do aro interno
    drawArc(
        color = techCyanCore.copy(alpha = 0.25f * alpha),
        startAngle = headDeg - trailDeg,
        sweepAngle = trailDeg,
        useCenter = false,
        topLeft = outerTL,
        size = outerSize,
        style = Stroke(width = 7.0.dp.toPx(), cap = StrokeCap.Round)
    )

    // Cauda luminosa com decaimento progressivo em 4 segmentos leves (sem alocação de Shader por frame)
    val segments = 4
    val segSweep = trailDeg / segments.toFloat()
    for (i in 0 until segments) {
        val frac = (i + 1).toFloat() / segments.toFloat()
        val segStart = headDeg - trailDeg + i * segSweep
        drawArc(
            color = lerp(techCyanCore, techCyanBright, frac * 0.85f).copy(alpha = (0.18f + 0.68f * frac) * alpha),
            startAngle = segStart,
            sweepAngle = segSweep + 1.5f,
            useCenter = false,
            topLeft = outerTL,
            size = outerSize,
            style = Stroke(width = (1.6f + 1.6f * frac).dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Núcleo óptico de frente do pulso no aro interno
    val headRad = Math.toRadians(headDeg.toDouble())
    val headPt = Offset(
        x = center.x + cos(headRad).toFloat() * innerRingOuterR,
        y = center.y + sin(headRad).toFloat() * innerRingOuterR
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to Color.White.copy(alpha = 0.92f * alpha),
                0.38f to techCyanBright.copy(alpha = 0.68f * alpha),
                0.72f to techCyanCore.copy(alpha = 0.28f * alpha),
                1.00f to Color.Transparent
            ),
            center = headPt,
            radius = 5.8.dp.toPx()
        ),
        radius = 5.8.dp.toPx(),
        center = headPt
    )
}

/**
 * Desenha os detalhes técnicos Precision HUD integrados à geometria circular do mostrador:
 * - Microdivisões angulares precisas ao longo do perímetro externo da escala;
 * - Linhas técnicas radiais + pontos de referência azul-ciano alinhados aos 7 marcos principais junto ao aro interno;
 * - Segmentos luminosos simétricos e micro-marcas de calibração na base sem textos decorativos ou números fictícios.
 */
private fun DrawScope.drawPrecisionHudDetails(
    center: Offset,
    radius: Float,
    innerRingOuterR: Float,
    liveNeedleTenths: Double,
    techCyanCore: Color,
    techCyanBright: Color,
    arcCrestHighlight: Color,
    hudPower: Float
) {
    if (hudPower <= 0.02f) return

    // 1. Microdivisões angulares externas de precisão (alinhadas à curvatura 0..30 km/L, discretas fora da canaleta)
    val microOuterR = radius * 0.798f
    val microInnerR = radius * 0.785f
    val microSteps = 60 // 4,5° cada, mantendo simetria exata com a escala
    for (idx in 0..microSteps) {
        val deg = SportGaugeConstants.START_ANGLE_DEG + (SportGaugeConstants.SWEEP_ANGLE_DEG * idx / microSteps.toFloat())
        val rad = Math.toRadians(deg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val isMajorIndex = idx % 10 == 0
        drawLine(
            color = (if (isMajorIndex) techCyanBright else techCyanCore)
                .copy(alpha = (if (isMajorIndex) 0.44f else 0.20f) * hudPower),
            start = Offset(center.x + ux * microInnerR, center.y + uy * microInnerR),
            end = Offset(center.x + ux * microOuterR, center.y + uy * microOuterR),
            strokeWidth = (if (isMajorIndex) 1.05f else 0.65f).dp.toPx(),
            cap = StrokeCap.Butt
        )
    }

    // 2. Linhas técnicas radiais + pontos de referência azul-ciano alinhados aos 7 marcos principais (0..30)
    val radialStartR = innerRingOuterR + 3.2.dp.toPx()
    val radialEndR = innerRingOuterR + 8.0.dp.toPx()
    val dotR = innerRingOuterR + 10.2.dp.toPx()
    for (majorValue in SportGaugeMath.majorScaleValues) {
        val deg = SportGaugeMath.valueToAngleDeg(majorValue.toDouble())
        val rad = Math.toRadians(deg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val isPassed = liveNeedleTenths > 0.0 && liveNeedleTenths + 1e-4 >= majorValue.toDouble()
        val lineColor = if (isPassed) arcCrestHighlight else techCyanCore
        val dotColor = if (isPassed) lerp(Color.White, arcCrestHighlight, 0.45f) else techCyanBright

        drawLine(
            color = lineColor.copy(alpha = (if (isPassed) 0.62f else 0.30f) * hudPower),
            start = Offset(center.x + ux * radialStartR, center.y + uy * radialStartR),
            end = Offset(center.x + ux * radialEndR, center.y + uy * radialEndR),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = dotColor.copy(alpha = (if (isPassed) 0.88f else 0.46f) * hudPower),
            radius = (if (isPassed) 1.35f else 1.05f).dp.toPx(),
            center = Offset(center.x + ux * dotR, center.y + uy * dotR)
        )
    }

    // 3. Pequenos segmentos luminosos técnicos junto ao aro interno (arcos simétricos flanqueando 12h + base 6h)
    val collarR = innerRingOuterR + 2.8.dp.toPx()
    val collarTL = Offset(center.x - collarR, center.y - collarR)
    val collarSize = Size(collarR * 2f, collarR * 2f)
    val hudArcSpans = arrayOf(
        232f to 28f,
        280f to 28f,
        74f to 10f,
        96f to 10f
    )
    for ((startDeg, sweepDeg) in hudArcSpans) {
        drawArc(
            color = techCyanCore.copy(alpha = 0.36f * hudPower),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = collarTL,
            size = collarSize,
            style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // 4. Micro-marcas geométricas de calibração na zona inferior (flanqueando a abertura inferior sem cruzar a classificação nem KM/L)
    val bottomCalInnerR = radius * 0.720f
    val bottomCalOuterR = radius * 0.742f
    val bottomCalAngles = floatArrayOf(58f, 64f, 116f, 122f)
    for (calDeg in bottomCalAngles) {
        val rad = Math.toRadians(calDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        drawLine(
            color = techCyanCore.copy(alpha = 0.28f * hudPower),
            start = Offset(center.x + ux * bottomCalInnerR, center.y + uy * bottomCalInnerR),
            end = Offset(center.x + ux * bottomCalOuterR, center.y + uy * bottomCalOuterR),
            strokeWidth = 0.85.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Desenha uma barra LED segmentada em arco em uma das 4 posições cardinais (Superior, Inferior, Esquerda, Direita).
 */
private fun DrawScope.drawSegmentedLedClassificationMarker(
    center: Offset,
    orbitRadius: Float,
    centerAngleDeg: Float,
    isActive: Boolean,
    primaryColor: Color,
    glowColor: Color,
    ledPower: Float
) {
    val startDeg = centerAngleDeg - CARDINAL_MARKER_SWEEP_DEG * 0.5f
    val segStep = CARDINAL_MARKER_SWEEP_DEG / CARDINAL_MARKER_SEGMENTS.toFloat()
    val segGap = segStep * 0.24f
    val segSweep = segStep - segGap
    val barThickness = (orbitRadius * 0.115f).coerceIn(3.4.dp.toPx(), 5.4.dp.toPx())
    val arcTL = Offset(center.x - orbitRadius, center.y - orbitRadius)
    val arcSize = Size(orbitRadius * 2f, orbitRadius * 2f)

    // Canaleta escura automotiva de alojamento da barra LED
    drawArc(
        color = Color(0xD604070C),
        startAngle = startDeg - 1.5f,
        sweepAngle = CARDINAL_MARKER_SWEEP_DEG + 3f,
        useCenter = false,
        topLeft = arcTL,
        size = arcSize,
        style = Stroke(width = barThickness + 2.2.dp.toPx(), cap = StrokeCap.Butt)
    )

    // Halo LED discreto (sem ofuscar o número central)
    if (isActive) {
        drawArc(
            color = primaryColor.copy(alpha = 0.24f * ledPower),
            startAngle = startDeg,
            sweepAngle = CARDINAL_MARKER_SWEEP_DEG,
            useCenter = false,
            topLeft = arcTL,
            size = arcSize,
            style = Stroke(width = barThickness * 2.05f, cap = StrokeCap.Round)
        )
    }

    // Segmentos LED individuais simétricos
    for (i in 0 until CARDINAL_MARKER_SEGMENTS) {
        val segStart = startDeg + i * segStep + segGap * 0.5f
        val color = if (isActive) {
            // Centro da barra levemente mais brilhante para sensação real de LED automotivo
            val distFromMid = kotlin.math.abs(i - (CARDINAL_MARKER_SEGMENTS - 1) * 0.5f) /
                ((CARDINAL_MARKER_SEGMENTS - 1) * 0.5f)
            val coreAlpha = ((0.96f - 0.14f * distFromMid) * ledPower).coerceIn(0.35f, 1f)
            if (distFromMid < 0.45f) {
                glowColor.copy(alpha = coreAlpha)
            } else {
                primaryColor.copy(alpha = coreAlpha)
            }
        } else {
            Color(0xFF222C38).copy(alpha = 0.85f)
        }
        drawArc(
            color = color,
            startAngle = segStart,
            sweepAngle = segSweep,
            useCenter = false,
            topLeft = arcTL,
            size = arcSize,
            style = Stroke(width = barThickness, cap = StrokeCap.Butt)
        )
    }
}

/**
 * Desenha parafuso/rebite metálico em baixo-relevo com chanfro e cavidade realista.
 */
private fun DrawScope.drawRecessedMachinedScrew(
    screwCenter: Offset,
    screwRadius: Float,
    drawSlot: Boolean = true
) {
    // Cavidade escurecida usinada no metal
    drawCircle(
        color = Color(0xE007090D),
        radius = screwRadius * 1.28f,
        center = screwCenter
    )
    // Cabeça metálica chanfrada do parafuso
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFEAF2FA), Color(0xFF7B8694), Color(0xFF28303B)),
            start = Offset(screwCenter.x - screwRadius, screwCenter.y - screwRadius),
            end = Offset(screwCenter.x + screwRadius, screwCenter.y + screwRadius)
        ),
        radius = screwRadius,
        center = screwCenter
    )
    // Rebaixo interno hexagonal/central
    drawCircle(
        color = Color(0xFF1A2029),
        radius = screwRadius * 0.46f,
        center = screwCenter
    )
    if (drawSlot) {
        drawCircle(
            color = Color(0x55DCE6F2),
            radius = screwRadius * 0.20f,
            center = Offset(screwCenter.x - screwRadius * 0.12f, screwCenter.y - screwRadius * 0.12f)
        )
    }
}

/**
 * Desenha padrão realista de fibra de carbono 3D trançada (twill diagonal) restrito à coroa externa,
 * otimizado para alto desempenho em Android 11 / Moto E20.
 */
private fun DrawScope.drawWovenCarbonFiberBase(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float
) {
    val cell = 6.5.dp.toPx().coerceAtLeast(9f)
    val left = center.x - outerRadius
    val top = center.y - outerRadius
    val diameter = outerRadius * 2f
    val outerSq = (outerRadius + cell) * (outerRadius + cell)
    val innerSq = (innerRadius - cell).coerceAtLeast(0f).let { it * it }

    var y = top
    var row = 0
    while (y < top + diameter) {
        var x = left
        var col = 0
        while (x < left + diameter) {
            val dx = (x + cell * 0.5f) - center.x
            val dy = (y + cell * 0.5f) - center.y
            val distSq = dx * dx + dy * dy
            if (distSq <= outerSq && distSq >= innerSq) {
                val twillPhase = (row + col) % 4
                val facetColor = when (twillPhase) {
                    0 -> CarbonFiberLightFacet
                    1 -> CarbonFiberMidFacet
                    else -> CarbonBaseDark
                }
                if (facetColor != CarbonBaseDark) {
                    drawRect(
                        color = facetColor,
                        topLeft = Offset(x, y),
                        size = Size(cell * 0.88f, cell * 0.52f)
                    )
                }
            }
            x += cell
            col++
        }
        y += cell
        row++
    }
}
