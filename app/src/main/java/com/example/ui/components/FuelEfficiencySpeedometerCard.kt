package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.util.Formatters
import com.example.domain.model.OpeningEfficiencyGaugeState
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.theme.AnimatedFuelVisualTheme
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Geometria fiel ao mostrador automotivo de luxo com anéis concêntricos de cromo e alumínio escovado:
// Escala simétrica de 264° (138° no zero inferior esquerdo até 402°/42° no máximo inferior direito)
private const val DIAL_START_ANGLE_DEG = 138f
private const val DIAL_SWEEP_ANGLE_DEG = 264f

// Curvas automotivas sedosas para varredura de ignição de luxo (0 -> topo -> 0 -> subida suave até a medição)
private val LuxurySweepUpEasing = CubicBezierEasing(0.38f, 0.00f, 0.24f, 1.00f)
private val LuxurySweepDownToZeroEasing = CubicBezierEasing(0.36f, 0.00f, 0.22f, 1.00f)
private val LuxuryRiseToValueEasing = CubicBezierEasing(0.18f, 0.86f, 0.26f, 1.00f)

// Paleta assinatura do ponteiro esportivo iluminado (vermelho rubi de supercarro)
private val LuxuryNeedleRedCore = Color(0xFFFF1E2E)
private val LuxuryNeedleRedBright = Color(0xFFFF5A66)
private val LuxuryNeedleRedDeep = Color(0xFFB80A18)
private val LuxuryIceHalo = Color(0xFFAAD8FF)

/**
 * Instrumento automotivo de luxo Sport Premium 3D de eficiência atual (km/L), modelado com base
 * em painel concêntrico de alto padrão:
 * - Aro externo escultórico em cromo espelhado + cavidade profunda em fibra de carbono
 * - Anel de escala em alumínio escovado flanqueado por guias de luz LED (Dynamic Fuel Lighting)
 * - Mostrador côncavo acetinado escuro com numeração limpa e unidade km/L às 6h
 * - Anel interno concêntrico largo em alumínio torneado escovado com brilho anisotrópico vivo
 * - Tela circular central OLED rebaixada com leitura numérica principal, micro-arcos laterais,
 *   ícones telemétricos e indicador de combustível/modo
 * - Ponteiro esportivo vermelho rubi iluminado em 3D com cubo central cromado e sombra projetada
 * - Varredura de ignição sincronizada (0 -> topo -> retorno suave ao 0 -> subida progressiva até a média real),
 *   wake-up escalonado das guias de luz/OLED, reflexo metálico vivo e toque para replay.
 */
@Composable
fun FuelEfficiencySpeedometerCard(
    gaugeState: OpeningEfficiencyGaugeState,
    fuelTheme: AnimatedFuelVisualTheme = LocalFuelVisualTheme.current,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier
) {
    val displayedKmL: Double? = when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> gaugeState.kmPerLiter
        is OpeningEfficiencyGaugeState.OngoingMeasurement -> gaugeState.lastCycleKmPerLiter
        is OpeningEfficiencyGaugeState.InsufficientData -> null
    }

    val scaleMaxInt = gaugeState.scaleMaxKmL.roundToInt().coerceAtLeast(20)
    val scaleMaxKmL = scaleMaxInt.toDouble()
    // Arredonda para décimos (mesma precisão 0,1 do display digital) para alinhamento milimétrico entre ponteiro, decimais e traços
    val settledKmL: Double? = displayedKmL
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?.let { (it * 10.0).roundToInt() / 10.0 }
    val targetFraction = if (settledKmL != null && settledKmL > 0.0) {
        (settledKmL / scaleMaxKmL).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    val motionEnabled = LocalMotionEnabled.current
    val lifecycleActive = rememberLifecycleActive()
    val liveAmbientMotion = motionEnabled && lifecycleActive

    // Estados de animação do instrumento
    val needleAnimatable = remember { Animatable(if (motionEnabled) 0f else targetFraction) }
    val ringIgnitionAnimatable = remember { Animatable(if (motionEnabled) 0.15f else 1f) }
    val oledPowerAnimatable = remember { Animatable(if (motionEnabled) 0.0f else 1f) }
    var isSweeping by remember { mutableStateOf(false) }
    var hasCompletedInitialSweep by remember { mutableStateOf(false) }
    var lastSettledKmL by remember { mutableStateOf<Double?>(null) }
    var lastSettledScaleMax by remember { mutableDoubleStateOf(scaleMaxKmL) }
    var manualReplayNonce by remember { mutableIntStateOf(0) }
    var lastHandledReplayNonce by remember { mutableIntStateOf(0) }

    // Sequência automotiva suave de ignição:
    // wake-up LED + OLED -> 0 até o topo -> pausa -> retorno suave ao 0 -> subida progressiva até a média real
    LaunchedEffect(isLoading, displayedKmL, scaleMaxKmL, motionEnabled, manualReplayNonce) {
        if (!motionEnabled) {
            isSweeping = false
            needleAnimatable.snapTo(targetFraction)
            ringIgnitionAnimatable.snapTo(1f)
            oledPowerAnimatable.snapTo(1f)
            hasCompletedInitialSweep = true
            lastSettledKmL = displayedKmL
            lastSettledScaleMax = scaleMaxKmL
            lastHandledReplayNonce = manualReplayNonce
            return@LaunchedEffect
        }

        if (isLoading) {
            if (!hasCompletedInitialSweep) {
                needleAnimatable.snapTo(0f)
                ringIgnitionAnimatable.snapTo(0.22f)
                oledPowerAnimatable.snapTo(0.18f)
            }
            return@LaunchedEffect
        }

        val isManualReplay = manualReplayNonce != lastHandledReplayNonce
        val previousKmL = lastSettledKmL
        val scaleChanged = abs(scaleMaxKmL - lastSettledScaleMax) > 0.5
        val transitionedFromStandby = previousKmL == null && displayedKmL != null
        val transitionedToStandby = previousKmL != null && displayedKmL == null
        val significantAverageChange = previousKmL != null &&
            displayedKmL != null &&
            abs(displayedKmL - previousKmL) >= 0.15

        val shouldRunFullIgnitionSweep = !hasCompletedInitialSweep ||
            isManualReplay ||
            transitionedFromStandby ||
            significantAverageChange ||
            scaleChanged

        val shouldRunGentleAdjust = !shouldRunFullIgnitionSweep && (
            transitionedToStandby ||
                (previousKmL != null && displayedKmL != null && abs(displayedKmL - previousKmL) >= 0.01)
            )

        if (shouldRunFullIgnitionSweep) {
            lastHandledReplayNonce = manualReplayNonce
            isSweeping = true

            // Estágio 0: Acendimento progressivo e suave dos anéis de luz e do display OLED central
            val lightingJob = launch {
                if (!hasCompletedInitialSweep || isManualReplay) {
                    ringIgnitionAnimatable.snapTo(0.26f)
                    ringIgnitionAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                    )
                } else if (ringIgnitionAnimatable.value < 0.99f) {
                    ringIgnitionAnimatable.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                }
            }
            val oledJob = launch {
                if (!hasCompletedInitialSweep) {
                    delay(120L)
                    oledPowerAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                    )
                } else {
                    oledPowerAnimatable.snapTo(1f)
                }
            }

            // 1. Ponteiro posicionado suavemente no marco zero (0)
            if (!hasCompletedInitialSweep || transitionedFromStandby) {
                needleAnimatable.snapTo(0f)
            } else if (needleAnimatable.value > 0.02f) {
                needleAnimatable.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 420, easing = LuxurySweepDownToZeroEasing)
                )
            }

            // 2. Varredura suave e fluida de 0 até o limite máximo da escala (topo)
            needleAnimatable.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = LuxurySweepUpEasing)
            )

            // 3. Breve sustentação suave no topo da escala (inércia mecânica)
            delay(160L)

            // 4. Retorno contínuo e sedoso do topo até o 0
            needleAnimatable.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 1020, easing = LuxurySweepDownToZeroEasing)
            )

            // 5. Pausa breve no zero e subida suave com desaceleração progressiva até a medição real
            if (targetFraction > 0.001f) {
                delay(130L)
                val riseDurationMs = (950 + (targetFraction * 400f).roundToInt()).coerceIn(950, 1350)
                needleAnimatable.animateTo(
                    targetValue = targetFraction,
                    animationSpec = tween(durationMillis = riseDurationMs, easing = LuxuryRiseToValueEasing)
                )
            }

            lightingJob.join()
            oledJob.join()
            needleAnimatable.snapTo(targetFraction)
            ringIgnitionAnimatable.snapTo(1f)
            oledPowerAnimatable.snapTo(1f)
            isSweeping = false
            hasCompletedInitialSweep = true
            lastSettledKmL = displayedKmL
            lastSettledScaleMax = scaleMaxKmL
        } else if (shouldRunGentleAdjust) {
            isSweeping = true
            needleAnimatable.animateTo(
                targetValue = targetFraction,
                animationSpec = tween(durationMillis = 780, easing = LuxuryRiseToValueEasing)
            )
            needleAnimatable.snapTo(targetFraction)
            isSweeping = false
            lastSettledKmL = displayedKmL
            lastSettledScaleMax = scaleMaxKmL
        }
    }

    // Animações ambientais sutis (reflexo do cromo/alumínio escovado + respiração luminosa das guias LED)
    val staticSheenState = remember { mutableFloatStateOf(0f) }
    val staticPulseState = remember { mutableFloatStateOf(1f) }
    val staticScanAngleState = remember { mutableFloatStateOf(0f) }

    val metalSheenDegState: State<Float>
    val livePulseState: State<Float>
    val haloOrbitDegState: State<Float>
    if (liveAmbientMotion) {
        val luxuryAmbient = rememberInfiniteTransition(label = "luxury_concentric_cluster_ambient")
        metalSheenDegState = luxuryAmbient.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 13000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "brushed_aluminum_sheen"
        )
        livePulseState = luxuryAmbient.animateFloat(
            initialValue = 0.80f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "halo_breathing_pulse"
        )
        haloOrbitDegState = luxuryAmbient.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "oled_light_orbit"
        )
    } else {
        metalSheenDegState = staticSheenState
        livePulseState = staticPulseState
        haloOrbitDegState = staticScanAngleState
    }

    // Contador digital central sincronizado em décimos (0,1 km/L) com a ponta do ponteiro e cada traço da escala
    val displayedDigitalText = remember(settledKmL, isSweeping, needleAnimatable.value, scaleMaxKmL) {
        when {
            settledKmL == null -> "--,-"
            isSweeping -> {
                val liveTenthsKmL = ((needleAnimatable.value.toDouble() * scaleMaxKmL) * 10.0)
                    .roundToInt()
                    .coerceIn(0, scaleMaxInt * 10) / 10.0
                Formatters.formatNumber(liveTenthsKmL, 1)
            }
            else -> Formatters.formatNumber(settledKmL, 1)
        }
    }

    val badgeLabel: String
    val ledColor: Color
    val originHeadline: String
    val originDetail: String
    val subtitleFuelLabel: String
    val centerModeCode: String

    when (gaugeState) {
        is OpeningEfficiencyGaugeState.ValidMeasurement -> {
            badgeLabel = "MEDIÇÃO VÁLIDA"
            ledColor = StatusGreen
            subtitleFuelLabel = "${gaugeState.fuelName.uppercase()} • ESCALA 0–${scaleMaxKmL.roundToInt()} KM/L"
            originHeadline = "Ciclo #${gaugeState.cycleNumber} concluído • ${gaugeState.fuelName}"
            originDetail = "Apuração real entre tanques cheios: " +
                "${Formatters.formatNumber(gaugeState.distanceKm, 0)} km percorridos com " +
                "${Formatters.formatLiters(gaugeState.totalLiters)}."
            centerModeCode = resolveFuelModeCode(gaugeState.fuelName)
        }

        is OpeningEfficiencyGaugeState.OngoingMeasurement -> {
            badgeLabel = "REFERÊNCIA ATIVA"
            ledColor = fuelTheme.highlight
            subtitleFuelLabel = "${gaugeState.fuelName.uppercase()} • ESCALA 0–${scaleMaxKmL.roundToInt()} KM/L"
            originHeadline = "Ciclo atual em andamento • Último ciclo válido (#${gaugeState.referenceCycleNumber})"
            originDetail = "Exibindo a eficiência apurada do último ciclo completo de ${gaugeState.fuelName} " +
                "(${Formatters.formatNumber(gaugeState.referenceDistanceKm, 0)} km / " +
                "${Formatters.formatLiters(gaugeState.referenceTotalLiters)}). O ciclo aberto de " +
                "${gaugeState.activeFuelName} será apurado ao completar o tanque cheio."
            centerModeCode = resolveFuelModeCode(gaugeState.fuelName)
        }

        is OpeningEfficiencyGaugeState.InsufficientData -> {
            badgeLabel = "STANDBY"
            ledColor = TextMuted
            subtitleFuelLabel = "LUXURY CHRONO • ESCALA 0–${scaleMaxKmL.roundToInt()} KM/L"
            originHeadline = gaugeState.reasonLabel
            originDetail = gaugeState.detail
            centerModeCode = "S"
        }
    }

    val isActiveMeasurement = gaugeState !is OpeningEfficiencyGaugeState.InsufficientData
    val cardAccent = if (isActiveMeasurement) fuelTheme.primary else fuelTheme.secondary

    // Cor da guia de luz LED: harmoniza o azul-gelo de luxo da referência com a Dynamic Fuel Lighting ativa
    val dialGlowPrimary = if (isActiveMeasurement) {
        lerpColor(LuxuryIceHalo, fuelTheme.primary, 0.58f)
    } else {
        LuxuryIceHalo
    }
    val dialGlowHighlight = if (isActiveMeasurement) {
        lerpColor(Color(0xFFE6F4FF), fuelTheme.highlight, 0.52f)
    } else {
        Color(0xFFE2F2FF)
    }

    val accessibilityDescription = if (displayedKmL != null) {
        "Eficiência atual: ${Formatters.formatNumber(displayedKmL, 1)} quilômetros por litro. $originHeadline"
    } else {
        "Eficiência atual indisponível. $originHeadline"
    }

    Autovex3DTile(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibilityDescription }
            .testTag("smart_opening_efficiency_speedometer"),
        cutCornerSize = 14.dp,
        extrudeX = 6.dp,
        extrudeY = 7.dp,
        accentColor = cardAccent,
        hasWarmBottomGlow = true,
        contentPadding = 16.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Cabeçalho executivo do instrumento principal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF2B3442), Color(0xFF10151D))
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xCCE8F2FC),
                                        dialGlowPrimary.copy(alpha = 0.78f),
                                        Color(0xFF1E2530)
                                    )
                                ),
                                shape = CutCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = dialGlowHighlight,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "EFICIÊNCIA ATUAL",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 1.15.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleFuelLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.7.sp,
                                color = if (isActiveMeasurement) {
                                    fuelTheme.highlight.copy(alpha = 0.88f)
                                } else {
                                    TextSecondary
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CutCornerShape(5.dp))
                        .drawBehind {
                            drawMachinedRecessedCavity(
                                cutPx = 5.dp.toPx(),
                                accentColor = if (isActiveMeasurement) cardAccent else TextMuted,
                                isFocused = isActiveMeasurement,
                                accentIntensity = if (isActiveMeasurement) 0.78f else 0.28f
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .graphicsLayer {
                                    alpha = if (isActiveMeasurement) livePulseState.value else 0.72f
                                }
                                .clip(CircleShape)
                                .background(ledColor)
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.5.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("speedometer_efficiency_status")
                        )
                    }
                }
            }

            // 2. Instrumento Circular Concêntrico de Luxo (Cromo + Alumínio Escovado + OLED Central + Ponteiro 3D Vermelho)
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val dialSize = minOf(maxWidth, 326.dp).coerceAtLeast(248.dp)

                Box(
                    modifier = Modifier
                        .size(dialSize)
                        .clip(CircleShape)
                        .pointerInput(motionEnabled, isLoading, isSweeping) {
                            if (motionEnabled && !isLoading && !isSweeping) {
                                detectTapGestures(
                                    onTap = { manualReplayNonce += 1 }
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    // Camada Base: Aro de Cromo + Anel Escovado Externo + Escala + Anel Interno de Alumínio + OLED Central
                    LuxuryConcentricDialBaseCanvas(
                        needleFractionProvider = { needleAnimatable.value },
                        ringIgnitionProvider = { ringIgnitionAnimatable.value },
                        oledPowerProvider = { oledPowerAnimatable.value },
                        metalSheenDegProvider = { metalSheenDegState.value },
                        livePulseProvider = { livePulseState.value },
                        haloOrbitDegProvider = { haloOrbitDegState.value },
                        scaleMaxKmL = scaleMaxKmL,
                        hasMeasurement = displayedKmL != null,
                        isSweeping = isSweeping,
                        centerModeCode = centerModeCode,
                        glowPrimary = dialGlowPrimary,
                        glowHighlight = dialGlowHighlight,
                        fuelAccent = fuelTheme.primary,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("speedometer_dial_canvas")
                    )

                    // Display Digital Central dentro da metade superior da tela circular OLED (acima do cubo do ponteiro)
                    val oledVerticalShift = -(dialSize * 0.112f)
                    val valueFontSp = if (dialSize >= 295.dp) 22.sp else 19.sp
                    val unitFontSp = if (dialSize >= 295.dp) 10.sp else 9.sp

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .offset(y = oledVerticalShift)
                            .graphicsLayer {
                                val p = oledPowerAnimatable.value.coerceIn(0f, 1f)
                                alpha = p
                                val s = 0.94f + 0.06f * p
                                scaleX = s
                                scaleY = s
                            }
                    ) {
                        Text(
                            text = displayedDigitalText,
                            style = AutovexNumericTypography.odometerHero.copy(
                                fontFamily = OxaniumFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = valueFontSp,
                                lineHeight = valueFontSp * 1.04f,
                                letterSpacing = 0.6.sp,
                                fontFeatureSettings = "tnum",
                                color = if (displayedKmL != null) Color(0xFFFFFFFF) else Color(0xFF9EB0C4)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("speedometer_efficiency_value")
                        )
                        Text(
                            text = "km/L",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = unitFontSp,
                                lineHeight = unitFontSp * 1.05f,
                                letterSpacing = 0.8.sp,
                                color = if (displayedKmL != null) {
                                    dialGlowHighlight.copy(alpha = 0.94f)
                                } else {
                                    TextSecondary
                                }
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("speedometer_efficiency_unit")
                        )
                    }

                    // Camada Frontal Física: Ponteiro 3D Vermelho Rubi Iluminado + Cubo Central Cromado + Reflexo Safira
                    LuxuryConcentricNeedleOverlayCanvas(
                        needleFractionProvider = { needleAnimatable.value },
                        ringIgnitionProvider = { ringIgnitionAnimatable.value },
                        livePulseProvider = { livePulseState.value },
                        hasMeasurement = displayedKmL != null,
                        isSweeping = isSweeping,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 3. Rodapé discreto de origem real da apuração
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("speedometer_efficiency_origin"),
                cutCornerSize = 6.dp,
                accentColor = cardAccent,
                hasAccentSeam = isActiveMeasurement,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = originHeadline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.1.sp,
                            color = if (displayedKmL != null) fuelTheme.highlight else TextPrimary
                        )
                    )
                    Text(
                        text = originDetail,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.1.sp,
                            color = TextSecondary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LuxuryConcentricDialBaseCanvas(
    needleFractionProvider: () -> Float,
    ringIgnitionProvider: () -> Float,
    oledPowerProvider: () -> Float,
    metalSheenDegProvider: () -> Float,
    livePulseProvider: () -> Float,
    haloOrbitDegProvider: () -> Float,
    scaleMaxKmL: Double,
    hasMeasurement: Boolean,
    isSweeping: Boolean,
    centerModeCode: String,
    glowPrimary: Color,
    glowHighlight: Color,
    fuelAccent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val numeralTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.inter_medium)
                ?: ResourcesCompat.getFont(context, R.font.oxanium_semibold)
                ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }
    val modeTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.oxanium_bold) ?: Typeface.DEFAULT_BOLD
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
    val lowerUnitPaint = remember(numeralTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = numeralTypeface
            isSubpixelText = true
        }
    }
    val centerModePaint = remember(modeTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = modeTypeface
            isSubpixelText = true
        }
    }

    val oledClipPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 24f || h <= 24f) return@Canvas

        val needleFraction = needleFractionProvider().coerceIn(0f, 1f)
        val ringPower = ringIgnitionProvider().coerceIn(0f, 1f)
        val oledPower = oledPowerProvider().coerceIn(0f, 1f)
        val metalSheenDeg = metalSheenDegProvider()
        val livePulse = livePulseProvider().coerceIn(0.7f, 1f)
        val haloOrbitDeg = haloOrbitDegProvider()
        val showActiveLight = hasMeasurement || isSweeping

        val radius = minOf(w, h) * 0.5f
        val center = Offset(w * 0.5f, h * 0.5f)

        // Proporções radiais fiéis ao painel de luxo concêntrico da referência
        val outerSocketR = radius * 0.99f
        val outerChromeCenterR = radius * 0.915f
        val outerChromeStrokeW = radius * 0.115f
        val innerChamberR = radius * 0.858f

        val scaleBandOuterR = radius * 0.818f
        val scaleBandInnerR = radius * 0.728f
        val scaleBandMidR = (scaleBandOuterR + scaleBandInnerR) * 0.5f
        val scaleBandStrokeW = scaleBandOuterR - scaleBandInnerR

        val numeralR = radius * 0.616f

        val innerAlumOuterR = radius * 0.486f
        val innerAlumInnerR = radius * 0.362f
        val innerAlumMidR = (innerAlumOuterR + innerAlumInnerR) * 0.5f
        val innerAlumStrokeW = innerAlumOuterR - innerAlumInnerR

        val oledR = radius * 0.346f

        // =========================================================================
        // 1. Alojamento Escuro Profundo + Aro Externo Escultórico em Cromo Espelhado
        // =========================================================================
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.82f to Color(0xFF0A0D12),
                    0.94f to Color(0xFF151920),
                    1.00f to Color(0xFF050608)
                ),
                center = center,
                radius = outerSocketR
            ),
            radius = outerSocketR,
            center = center
        )

        // Reflexo cromado rotativo suave no aro externo
        rotate(degrees = metalSheenDeg * 0.55f, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF6B7480),
                        0.09f to Color(0xFFF6FAFF),
                        0.16f to Color(0xFF9EA8B5),
                        0.26f to Color(0xFF1D222A),
                        0.36f to Color(0xFF8C97A6),
                        0.46f to Color(0xFFE9F1FA),
                        0.55f to Color(0xFF4C5562),
                        0.68f to Color(0xFF161B22),
                        0.79f to Color(0xFFDBE5F2),
                        0.89f to Color(0xFF535D6B),
                        1.00f to Color(0xFF6B7480)
                    ),
                    center = center
                ),
                radius = outerChromeCenterR,
                center = center,
                style = Stroke(width = outerChromeStrokeW)
            )
        }

        // Iluminação fixa de estúdio no aro cromado (topo super luminoso -> base direita sombreada)
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xAAFFFFFF),
                    0.28f to Color(0x28DCE6F2),
                    0.65f to Color(0x6606080C),
                    0.88f to Color(0x389AA6B5),
                    1.00f to Color(0x55222832)
                ),
                start = Offset(center.x - radius, center.y - radius),
                end = Offset(center.x + radius, center.y + radius)
            ),
            radius = outerChromeCenterR,
            center = center,
            style = Stroke(width = outerChromeStrokeW)
        )

        // Filetes cromados externo e interno do aro principal (chanfro espelhado)
        drawCircle(
            color = Color(0xB8F0F6FC),
            radius = outerChromeCenterR + outerChromeStrokeW * 0.48f,
            center = center,
            style = Stroke(width = 1.2.dp.toPx())
        )
        drawCircle(
            color = Color(0xE007090D),
            radius = innerChamberR + 1.2.dp.toPx(),
            center = center,
            style = Stroke(width = 3.2.dp.toPx())
        )

        // =========================================================================
        // 2. Fundo Côncavo Preto Acetinado do Mostrador
        // =========================================================================
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF1D232B),
                    0.56f to Color(0xFF171B22),
                    0.86f to Color(0xFF0E1218),
                    1.00f to Color(0xFF05070A)
                ),
                center = Offset(center.x - radius * 0.08f, center.y - radius * 0.14f),
                radius = innerChamberR
            ),
            radius = innerChamberR,
            center = center
        )

        // Sombra profunda sob a parede interna do aro cromado
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.82f to Color.Transparent,
                    0.94f to Color(0x99020408),
                    1.00f to Color(0xE8010204)
                ),
                center = center,
                radius = innerChamberR
            ),
            radius = innerChamberR,
            center = center
        )

        // =========================================================================
        // 3. Anel Externo em Alumínio Escovado + Guias Luminosas LED Duplas
        // =========================================================================
        // 3a. Aura externa suave das guias de luz sobre o mostrador preto
        drawCircle(
            color = glowPrimary.copy(alpha = 0.24f * ringPower * livePulse),
            radius = scaleBandOuterR + 1.5.dp.toPx(),
            center = center,
            style = Stroke(width = 6.5.dp.toPx())
        )
        drawCircle(
            color = glowPrimary.copy(alpha = 0.20f * ringPower * livePulse),
            radius = scaleBandInnerR - 1.5.dp.toPx(),
            center = center,
            style = Stroke(width = 6.dp.toPx())
        )

        // 3b. Banda circular de alumínio escovado da escala (efeito metal escovado anisotrópico)
        rotate(degrees = metalSheenDeg * 0.35f, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF9EA8B4),
                        0.15f to Color(0xFFDCE4EE),
                        0.30f to Color(0xFF7B8592),
                        0.48f to Color(0xFFC8D2DE),
                        0.66f to Color(0xFF6B7582),
                        0.82f to Color(0xFFD5DEE9),
                        1.00f to Color(0xFF9EA8B4)
                    ),
                    center = center
                ),
                radius = scaleBandMidR,
                center = center,
                style = Stroke(width = scaleBandStrokeW)
            )
        }

        // Micro-linhas concêntricas de torneamento no anel de alumínio externo
        val outerGrooveSteps = 5
        for (g in 1..outerGrooveSteps) {
            val t = g.toFloat() / (outerGrooveSteps + 1).toFloat()
            val gr = scaleBandInnerR + scaleBandStrokeW * t
            drawCircle(
                color = if (g % 2 == 0) Color(0x28FFFFFF) else Color(0x260A0E14),
                radius = gr,
                center = center,
                style = Stroke(width = 0.65.dp.toPx())
            )
        }

        // Luz dinâmica que acompanha a ponta do ponteiro sobre o anel de alumínio escovado
        val needleAngleDeg = DIAL_START_ANGLE_DEG + DIAL_SWEEP_ANGLE_DEG * needleFraction
        if (showActiveLight && (needleFraction > 0.005f || isSweeping)) {
            val glowRad = Math.toRadians(needleAngleDeg.toDouble())
            val tipLightCenter = Offset(
                center.x + cos(glowRad).toFloat() * scaleBandMidR,
                center.y + sin(glowRad).toFloat() * scaleBandMidR
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to LuxuryNeedleRedBright.copy(alpha = 0.42f * ringPower),
                        0.45f to glowPrimary.copy(alpha = 0.24f * ringPower),
                        1.00f to Color.Transparent
                    ),
                    center = tipLightCenter,
                    radius = radius * 0.24f
                ),
                radius = radius * 0.24f,
                center = tipLightCenter
            )
        }

        // 3c. Guias de luz LED nítidas (borda externa e borda interna do anel de alumínio)
        drawCircle(
            color = glowHighlight.copy(alpha = 0.92f * ringPower),
            radius = scaleBandOuterR,
            center = center,
            style = Stroke(width = 1.65.dp.toPx())
        )
        drawCircle(
            color = glowHighlight.copy(alpha = 0.88f * ringPower),
            radius = scaleBandInnerR,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )

        // Trilha luminosa ativa percorrendo o arco de 0 até o ponteiro (Dynamic Fuel Lighting)
        val activeSweep = DIAL_SWEEP_ANGLE_DEG * needleFraction
        if (showActiveLight && activeSweep > 0.8f) {
            val activeOuterTL = Offset(center.x - scaleBandOuterR, center.y - scaleBandOuterR)
            val activeOuterSize = Size(scaleBandOuterR * 2f, scaleBandOuterR * 2f)
            drawArc(
                color = fuelAccent.copy(alpha = 0.55f * ringPower * livePulse),
                startAngle = DIAL_START_ANGLE_DEG,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = activeOuterTL,
                size = activeOuterSize,
                style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFFFFFFFF).copy(alpha = 0.88f * ringPower),
                startAngle = DIAL_START_ANGLE_DEG,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = activeOuterTL,
                size = activeOuterSize,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // =========================================================================
        // 4. Marcações Usinadas sobre o Anel de Alumínio (Principais, Unidades e Meios-Décimos 0,5)
        //    Sincronizadas exatamente com os décimos (0,1 km/L) do mostrador digital central
        // =========================================================================
        val maxTickInt = scaleMaxKmL.roundToInt().coerceAtLeast(20)
        val majorStep = if (maxTickInt > 40) 10 else 5
        val useHalfDecimalTicks = maxTickInt <= 30
        val unitsPerKmL = if (useHalfDecimalTicks) 2 else 1
        val minorStepUnits = if (maxTickInt > 40) 2 else 1
        val totalStepUnits = maxTickInt * unitsPerKmL

        // Valor exato em décimos (0,1 km/L) correspondente ao que o digital exibe neste exato frame
        val liveDigitalTenthsKmL = ((needleFraction.toDouble() * maxTickInt.toDouble()) * 10.0)
            .roundToInt()
            .coerceIn(0, maxTickInt * 10) / 10.0

        val textSizePx = (radius * 0.148f).coerceIn(13.sp.toPx(), 20.sp.toPx())
        numeralShadowPaint.textSize = textSizePx
        numeralShadowPaint.strokeWidth = 2.6.dp.toPx()
        numeralShadowPaint.color = Color(0xC805070B).toArgb()

        numeralFillPaint.textSize = textSizePx
        val fm = numeralFillPaint.fontMetrics
        val baselineOffset = -(fm.ascent + fm.descent) * 0.5f

        var stepIdx = 0
        while (stepIdx <= totalStepUnits) {
            val tickValueKmL = stepIdx.toDouble() / unitsPerKmL.toDouble()
            val frac = (stepIdx.toFloat() / totalStepUnits.toFloat()).coerceIn(0f, 1f)
            val angleDeg = DIAL_START_ANGLE_DEG + DIAL_SWEEP_ANGLE_DEG * frac
            val rad = Math.toRadians(angleDeg.toDouble())
            val ux = cos(rad).toFloat()
            val uy = sin(rad).toFloat()

            val isWholeUnit = stepIdx % unitsPerKmL == 0
            val wholeValue = stepIdx / unitsPerKmL
            val isMajor = isWholeUnit && (wholeValue % majorStep == 0)

            // Acende o traço EXATAMENTE quando o digital (0,1 km/L) alcança o valor daquele traço (sem antecipação)
            val passedByNeedle = showActiveLight &&
                liveDigitalTenthsKmL > 0.0 &&
                liveDigitalTenthsKmL + 1e-4 >= tickValueKmL

            if (isMajor) {
                val pIn = Offset(center.x + ux * (scaleBandInnerR + 0.6.dp.toPx()), center.y + uy * (scaleBandInnerR + 0.6.dp.toPx()))
                val pOut = Offset(center.x + ux * (scaleBandOuterR - 0.6.dp.toPx()), center.y + uy * (scaleBandOuterR - 0.6.dp.toPx()))
                // Contorno escuro usinado para contraste máximo sobre o alumínio escovado
                drawLine(
                    color = Color(0xD805080D),
                    start = pIn,
                    end = pOut,
                    strokeWidth = 4.6.dp.toPx(),
                    cap = StrokeCap.Butt
                )
                // Halo luminoso do traço principal
                drawLine(
                    color = (if (passedByNeedle) glowHighlight else glowPrimary).copy(alpha = 0.56f * ringPower),
                    start = pIn,
                    end = pOut,
                    strokeWidth = 5.4.dp.toPx(),
                    cap = StrokeCap.Butt
                )
                // Barra branca luminosa principal (marcos 0, 5, 10, 15, 20...)
                drawLine(
                    color = Color(0xFFFFFFFF).copy(alpha = (0.98f * ringPower).coerceIn(0.45f, 1f)),
                    start = pIn,
                    end = pOut,
                    strokeWidth = 2.9.dp.toPx(),
                    cap = StrokeCap.Butt
                )

                // Numeral limpo e elegante logo abaixo do anel de alumínio
                val lx = center.x + ux * numeralR
                val ly = center.y + uy * numeralR + baselineOffset
                val numText = wholeValue.toString()
                drawContext.canvas.nativeCanvas.drawText(numText, lx, ly, numeralShadowPaint)

                numeralFillPaint.color = if (passedByNeedle) {
                    Color(0xFFFFFFFF).copy(alpha = (0.99f * ringPower).coerceIn(0.5f, 1f)).toArgb()
                } else {
                    Color(0xFFE2EAF2).copy(alpha = (0.90f * ringPower).coerceIn(0.45f, 0.92f)).toArgb()
                }
                drawContext.canvas.nativeCanvas.drawText(numText, lx, ly, numeralFillPaint)
            } else if (isWholeUnit) {
                // Traços intermediários de unidade inteira (1, 2, 3, 4...) de alto contraste
                val innerInset = scaleBandInnerR + scaleBandStrokeW * 0.12f
                val outerInset = scaleBandOuterR - scaleBandStrokeW * 0.12f
                val pIn = Offset(center.x + ux * innerInset, center.y + uy * innerInset)
                val pOut = Offset(center.x + ux * outerInset, center.y + uy * outerInset)

                drawLine(
                    color = Color(0xF506090F),
                    start = pIn,
                    end = pOut,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Butt
                )
                if (passedByNeedle) {
                    drawLine(
                        color = glowHighlight.copy(alpha = 0.62f * ringPower),
                        start = pIn,
                        end = pOut,
                        strokeWidth = 3.9.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                }
                drawLine(
                    color = if (passedByNeedle) {
                        Color(0xFFFFFFFF).copy(alpha = (0.99f * ringPower).coerceIn(0.5f, 1f))
                    } else {
                        Color(0xFFF2F7FF).copy(alpha = (0.94f * ringPower).coerceIn(0.45f, 0.96f))
                    },
                    start = pIn,
                    end = pOut,
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Butt
                )
            } else {
                // Micro-traços decimais intermediários (0,5 / 1,5 / 2,5...) sincronizados com os décimos do digital
                val innerInset = scaleBandInnerR + scaleBandStrokeW * 0.16f
                val outerInset = scaleBandInnerR + scaleBandStrokeW * 0.54f
                val pIn = Offset(center.x + ux * innerInset, center.y + uy * innerInset)
                val pOut = Offset(center.x + ux * outerInset, center.y + uy * outerInset)

                drawLine(
                    color = Color(0xE8070A10),
                    start = pIn,
                    end = pOut,
                    strokeWidth = 2.1.dp.toPx(),
                    cap = StrokeCap.Butt
                )
                if (passedByNeedle) {
                    drawLine(
                        color = glowPrimary.copy(alpha = 0.55f * ringPower),
                        start = pIn,
                        end = pOut,
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Butt
                    )
                }
                drawLine(
                    color = if (passedByNeedle) {
                        Color(0xFFFFFFFF).copy(alpha = (0.96f * ringPower).coerceIn(0.45f, 1f))
                    } else {
                        Color(0xFFDDE7F2).copy(alpha = (0.82f * ringPower).coerceIn(0.35f, 0.85f))
                    },
                    start = pIn,
                    end = pOut,
                    strokeWidth = 1.0.dp.toPx(),
                    cap = StrokeCap.Butt
                )
            }
            stepIdx += minorStepUnits
        }

        // Unidade "km/L" limpa na base às 6 horas (mesma posição refinada do "km/h" da imagem)
        lowerUnitPaint.textSize = (radius * 0.088f).coerceIn(9.5.sp.toPx(), 13.sp.toPx())
        lowerUnitPaint.color = Color(0xFFC8D2DE).copy(alpha = 0.82f * ringPower).toArgb()
        drawContext.canvas.nativeCanvas.drawText(
            "km/L",
            center.x,
            center.y + radius * 0.625f,
            lowerUnitPaint
        )

        // =========================================================================
        // 5. ANEL INTERNO CONCÊNTRICO EM ALUMÍNIO TORNEADO ESCOVADO (Assinatura da Foto!)
        // =========================================================================
        // Sombra de projeção do anel metálico interno sobre o mostrador escuro
        drawCircle(
            color = Color(0xB8020305),
            radius = innerAlumOuterR + 3.dp.toPx(),
            center = Offset(center.x + 1.dp.toPx(), center.y + 2.5.dp.toPx())
        )

        // Brilho anisotrópico giratório simulando alumínio torneado no torno CNC
        rotate(degrees = -metalSheenDeg * 0.45f, pivot = center) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF77808B),
                        0.12f to Color(0xFFE7EEF6),
                        0.24f to Color(0xFFA2ACB8),
                        0.36f to Color(0xFF5A636E),
                        0.49f to Color(0xFFDEE6F0),
                        0.63f to Color(0xFF8C96A3),
                        0.76f to Color(0xFF555E6A),
                        0.89f to Color(0xFFEAF2FA),
                        1.00f to Color(0xFF77808B)
                    ),
                    center = center
                ),
                radius = innerAlumMidR,
                center = center,
                style = Stroke(width = innerAlumStrokeW)
            )
        }

        // Gradiente direcional de relevo chanfrado sobre o anel interno
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x52FFFFFF),
                    0.45f to Color(0x10FFFFFF),
                    1.00f to Color(0x4A06080C)
                ),
                start = Offset(center.x - innerAlumOuterR, center.y - innerAlumOuterR),
                end = Offset(center.x + innerAlumOuterR, center.y + innerAlumOuterR)
            ),
            radius = innerAlumMidR,
            center = center,
            style = Stroke(width = innerAlumStrokeW)
        )

        // Ranhuras circulares finas de alumínio torneado (textura característica do anel interno da foto!)
        val innerGrooveCount = 9
        for (i in 1..innerGrooveCount) {
            val t = i.toFloat() / (innerGrooveCount + 1).toFloat()
            val gr = innerAlumInnerR + innerAlumStrokeW * t
            drawCircle(
                color = if (i % 2 == 0) Color(0x2AFFFFFF) else Color(0x28090C11),
                radius = gr,
                center = center,
                style = Stroke(width = 0.65.dp.toPx())
            )
        }

        // Borda cromada externa e degrau interno rebaixado do anel de alumínio
        drawCircle(
            color = Color(0xD8EEF5FC),
            radius = innerAlumOuterR,
            center = center,
            style = Stroke(width = 1.25.dp.toPx())
        )
        drawCircle(
            color = Color(0xFF141820),
            radius = innerAlumOuterR + 1.5.dp.toPx(),
            center = center,
            style = Stroke(width = 1.4.dp.toPx())
        )
        drawCircle(
            color = Color(0xFF0A0D12),
            radius = innerAlumInnerR,
            center = center,
            style = Stroke(width = 2.6.dp.toPx())
        )
        drawCircle(
            color = Color(0xAA8E9BA8),
            radius = innerAlumInnerR + 1.3.dp.toPx(),
            center = center,
            style = Stroke(width = 0.9.dp.toPx())
        )

        // =========================================================================
        // 6. TELA CIRCULAR CENTRAL OLED (Micro-Arcos + Ícones + Barra Inferior + Modo)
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
            // Fundo OLED profundo com brilho radial vivo
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to glowPrimary.copy(alpha = 0.42f * oledPower * livePulse),
                        0.52f to lerpColor(Color(0xFF0C1A2B), glowPrimary, 0.24f)
                            .copy(alpha = (0.94f * oledPower).coerceIn(0.45f, 1f)),
                        0.88f to Color(0xFF070D16),
                        1.00f to Color(0xFF04070C)
                    ),
                    center = Offset(center.x, center.y - oledR * 0.14f),
                    radius = oledR * 1.12f
                ),
                radius = oledR,
                center = center
            )

            // Brilho orbital sutil no contorno interno da tela OLED (animação premium viva)
            if (showActiveLight && oledPower > 0.3f) {
                rotate(degrees = haloOrbitDeg, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.12f to glowHighlight.copy(alpha = 0.45f * oledPower),
                                0.24f to Color.Transparent,
                                0.50f to Color.Transparent,
                                0.62f to glowPrimary.copy(alpha = 0.30f * oledPower),
                                0.74f to Color.Transparent,
                                1.00f to Color.Transparent
                            ),
                            center = center
                        ),
                        radius = oledR - 1.5.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            // Anel interno fino da tela OLED
            val oledRingR = oledR * 0.875f
            val oledRingTL = Offset(center.x - oledRingR, center.y - oledRingR)
            val oledRingSize = Size(oledRingR * 2f, oledRingR * 2f)
            drawCircle(
                color = glowPrimary.copy(alpha = 0.42f * oledPower),
                radius = oledRingR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Micro-marcas superiores sutis na tela OLED (11h, 12h, 1h — fiel à referência)
            val topOledAngles = floatArrayOf(215f, 270f, 325f)
            for (ang in topOledAngles) {
                val r = Math.toRadians(ang.toDouble())
                val vx = cos(r).toFloat()
                val vy = sin(r).toFloat()
                drawLine(
                    color = glowHighlight.copy(alpha = 0.62f * oledPower),
                    start = Offset(center.x + vx * (oledRingR - 5.dp.toPx()), center.y + vy * (oledRingR - 5.dp.toPx())),
                    end = Offset(center.x + vx * oledRingR, center.y + vy * oledRingR),
                    strokeWidth = 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Micro-arcos laterais esquerdo e direito dentro do OLED (preenchendo junto com o ponteiro!)
            val sideArcStroke = (oledR * 0.095f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
            val sideArcR = oledR * 0.785f
            val sideArcTL = Offset(center.x - sideArcR, center.y - sideArcR)
            val sideArcSize = Size(sideArcR * 2f, sideArcR * 2f)

            // Trilha esquerda (122° -> 182°, 60° sweep) e trilha direita (58° -> -2°, -60° sweep)
            drawArc(
                color = Color(0xFF152538).copy(alpha = oledPower),
                startAngle = 122f,
                sweepAngle = 58f,
                useCenter = false,
                topLeft = sideArcTL,
                size = sideArcSize,
                style = Stroke(width = sideArcStroke, cap = StrokeCap.Butt)
            )
            drawArc(
                color = Color(0xFF152538).copy(alpha = oledPower),
                startAngle = 58f,
                sweepAngle = -58f,
                useCenter = false,
                topLeft = sideArcTL,
                size = sideArcSize,
                style = Stroke(width = sideArcStroke, cap = StrokeCap.Butt)
            )

            val fillFrac = if (showActiveLight) needleFraction.coerceIn(0.08f, 1f) else 0.14f
            drawArc(
                color = glowPrimary.copy(alpha = 0.90f * oledPower),
                startAngle = 122f,
                sweepAngle = 58f * fillFrac,
                useCenter = false,
                topLeft = sideArcTL,
                size = sideArcSize,
                style = Stroke(width = sideArcStroke, cap = StrokeCap.Butt)
            )
            drawArc(
                color = glowPrimary.copy(alpha = 0.85f * oledPower),
                startAngle = 58f,
                sweepAngle = -58f * fillFrac,
                useCenter = false,
                topLeft = sideArcTL,
                size = sideArcSize,
                style = Stroke(width = sideArcStroke, cap = StrokeCap.Butt)
            )

            // Batentes brancos laterais horizontais (9h e 3h no OLED, igual à foto!)
            drawLine(
                color = Color(0xFFEAF4FF).copy(alpha = 0.85f * oledPower),
                start = Offset(center.x - sideArcR - 2.dp.toPx(), center.y),
                end = Offset(center.x - sideArcR + 5.dp.toPx(), center.y),
                strokeWidth = 1.2.dp.toPx()
            )
            drawLine(
                color = Color(0xFFEAF4FF).copy(alpha = 0.85f * oledPower),
                start = Offset(center.x + sideArcR - 5.dp.toPx(), center.y),
                end = Offset(center.x + sideArcR + 2.dp.toPx(), center.y),
                strokeWidth = 1.2.dp.toPx()
            )

            // Linha horizontal divisória discreta acima do indicador inferior (igual à foto)
            val dividerY = center.y + oledR * 0.40f
            drawLine(
                color = glowPrimary.copy(alpha = 0.40f * oledPower),
                start = Offset(center.x - oledR * 0.24f, dividerY),
                end = Offset(center.x + oledR * 0.24f, dividerY),
                strokeWidth = 0.9.dp.toPx()
            )

            // Barra inferior luminosa segmentada dentro do OLED (preenche sincronizada com a eficiência!)
            val bottomBarR = oledR * 0.82f
            val bottomBarStroke = (oledR * 0.088f).coerceIn(2.6.dp.toPx(), 4.dp.toPx())
            val bottomBarTL = Offset(center.x - bottomBarR, center.y - bottomBarR)
            val bottomBarSize = Size(bottomBarR * 2f, bottomBarR * 2f)
            drawArc(
                color = Color(0xFF142233).copy(alpha = oledPower),
                startAngle = 114f,
                sweepAngle = -48f,
                useCenter = false,
                topLeft = bottomBarTL,
                size = bottomBarSize,
                style = Stroke(width = bottomBarStroke, cap = StrokeCap.Butt)
            )
            drawArc(
                color = glowHighlight.copy(alpha = 0.92f * oledPower),
                startAngle = 114f,
                sweepAngle = -48f * (if (showActiveLight) needleFraction.coerceIn(0.18f, 1f) else 0.35f),
                useCenter = false,
                topLeft = bottomBarTL,
                size = bottomBarSize,
                style = Stroke(width = bottomBarStroke, cap = StrokeCap.Butt)
            )

            // Indicador central inferior de modo/combustível (ex: G, E, D, N, S) + micro-ícones laterais
            val rowY = center.y + oledR * 0.56f
            centerModePaint.textSize = (oledR * 0.30f).coerceIn(10.sp.toPx(), 15.sp.toPx())
            centerModePaint.color = Color(0xFFFFFFFF).copy(alpha = 0.96f * oledPower).toArgb()
            val modeFm = centerModePaint.fontMetrics
            val modeBaseline = -(modeFm.ascent + modeFm.descent) * 0.5f
            drawContext.canvas.nativeCanvas.drawText(
                centerModeCode,
                center.x,
                rowY + modeBaseline,
                centerModePaint
            )

            // Micro-ícone de velocímetro à esquerda do indicador central
            drawMiniOledSpeedIcon(
                iconCenter = Offset(center.x - oledR * 0.36f, rowY),
                iconRadius = (oledR * 0.115f).coerceIn(4.dp.toPx(), 6.5.dp.toPx()),
                color = Color(0xFFDCEBF8).copy(alpha = 0.88f * oledPower)
            )

            // Micro-ícone de bomba de combustível à direita do indicador central
            drawMiniOledFuelPumpIcon(
                iconCenter = Offset(center.x + oledR * 0.36f, rowY),
                iconSize = (oledR * 0.19f).coerceIn(6.5.dp.toPx(), 10.5.dp.toPx()),
                color = glowHighlight.copy(alpha = 0.92f * oledPower)
            )
        }
    }
}

/**
 * Camada física frontal desenhada sobre o mostrador e a tela OLED:
 * - Ponteiro esportivo vermelho rubi iluminado 3D (com base metálica prateada + halo + sombra projetada)
 * - Cubo central esférico em cromo polido 3D
 * - Reflexo óptico curvo de cristal safira antirreflexo no quadrante superior esquerdo
 */
@Composable
private fun LuxuryConcentricNeedleOverlayCanvas(
    needleFractionProvider: () -> Float,
    ringIgnitionProvider: () -> Float,
    livePulseProvider: () -> Float,
    hasMeasurement: Boolean,
    isSweeping: Boolean,
    modifier: Modifier = Modifier
) {
    val needleShadowPath = remember { Path() }
    val needleTailMetalPath = remember { Path() }
    val needleRedBodyPath = remember { Path() }
    val needleHotCorePath = remember { Path() }
    val glassClipPath = remember { Path() }
    val glassGlarePath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 24f || h <= 24f) return@Canvas

        val needleFraction = needleFractionProvider().coerceIn(0f, 1f)
        val ringPower = ringIgnitionProvider().coerceIn(0f, 1f)
        val livePulse = livePulseProvider().coerceIn(0.75f, 1f)
        val showActiveLight = hasMeasurement || isSweeping

        val radius = minOf(w, h) * 0.5f
        val center = Offset(w * 0.5f, h * 0.5f)
        val innerChamberR = radius * 0.858f

        val needleAngleDeg = DIAL_START_ANGLE_DEG + DIAL_SWEEP_ANGLE_DEG * needleFraction
        val rad = Math.toRadians(needleAngleDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uy = sin(rad).toFloat()
        val px = -uy
        val py = ux

        // O ponteiro estende-se desde o contrapeso prateado central até a borda externa da escala em alumínio!
        val tipLen = radius * 0.808f
        val tailLen = radius * 0.165f
        val halfTailW = (radius * 0.028f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
        val halfMidW = (radius * 0.019f).coerceIn(1.9.dp.toPx(), 2.9.dp.toPx())
        val halfTipW = 0.75.dp.toPx()

        val tipCenter = Offset(center.x + ux * tipLen, center.y + uy * tipLen)
        val tailCenter = Offset(center.x - ux * tailLen, center.y - uy * tailLen)

        val tailLeft = Offset(tailCenter.x + px * halfTailW, tailCenter.y + py * halfTailW)
        val tailRight = Offset(tailCenter.x - px * halfTailW, tailCenter.y - py * halfTailW)
        val hubLeft = Offset(center.x + px * halfMidW, center.y + py * halfMidW)
        val hubRight = Offset(center.x - px * halfMidW, center.y - py * halfMidW)
        val tipLeft = Offset(tipCenter.x + px * halfTipW, tipCenter.y + py * halfTipW)
        val tipRight = Offset(tipCenter.x - px * halfTipW, tipCenter.y - py * halfTipW)

        // 1. Sombra projetada realista do ponteiro sobre o anel de alumínio e o mostrador
        val sx = 2.4.dp.toPx()
        val sy = 3.8.dp.toPx()
        needleShadowPath.reset()
        needleShadowPath.moveTo(tailLeft.x + sx, tailLeft.y + sy)
        needleShadowPath.lineTo(hubLeft.x + sx, hubLeft.y + sy)
        needleShadowPath.lineTo(tipLeft.x + sx, tipLeft.y + sy)
        needleShadowPath.lineTo(tipRight.x + sx, tipRight.y + sy)
        needleShadowPath.lineTo(hubRight.x + sx, hubRight.y + sy)
        needleShadowPath.lineTo(tailRight.x + sx, tailRight.y + sy)
        needleShadowPath.close()
        drawPath(path = needleShadowPath, color = Color(0x96000000))

        // 2. Brilho vermelho luminoso (halo óptico de fibra iluminada do ponteiro esportivo)
        val haloAlpha = (if (showActiveLight) 0.36f * livePulse else 0.20f) * ringPower
        drawLine(
            color = LuxuryNeedleRedCore.copy(alpha = haloAlpha),
            start = tailCenter,
            end = tipCenter,
            strokeWidth = 7.2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // 3. Cubo Central Cromado Polido em 3D (sob o colar do ponteiro, igual à foto!)
        val hubR = (radius * 0.102f).coerceIn(9.5.dp.toPx(), 15.dp.toPx())
        drawCircle(
            color = Color(0xCC020305),
            radius = hubR * 1.18f,
            center = Offset(center.x + 1.2.dp.toPx(), center.y + 2.0.dp.toPx())
        )
        // Aro externo escuro + cromo espelhado do cubo central
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFFFFFF),
                    0.34f to Color(0xFFAAB5C2),
                    0.70f to Color(0xFF28303B),
                    1.00f to Color(0xFF6B7685)
                ),
                start = Offset(center.x - hubR, center.y - hubR),
                end = Offset(center.x + hubR, center.y + hubR)
            ),
            radius = hubR,
            center = center
        )
        // Cúpula interna metálica convexa
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFF4F8FC),
                    0.35f to Color(0xFFA2AEBC),
                    0.75f to Color(0xFF313945),
                    1.00f to Color(0xFF141920)
                ),
                center = Offset(center.x - hubR * 0.26f, center.y - hubR * 0.26f),
                radius = hubR * 0.92f
            ),
            radius = hubR * 0.80f,
            center = center
        )

        // 4. Borda prateada usinada envolvendo a base do ponteiro (detalhe característico da foto!)
        val capTransition = Offset(center.x + ux * (hubR * 1.18f), center.y + uy * (hubR * 1.18f))
        val capHalfW = halfMidW * 1.28f
        needleTailMetalPath.reset()
        needleTailMetalPath.moveTo(tailCenter.x + px * (halfTailW * 1.18f), tailCenter.y + py * (halfTailW * 1.18f))
        needleTailMetalPath.lineTo(capTransition.x + px * capHalfW, capTransition.y + py * capHalfW)
        needleTailMetalPath.lineTo(capTransition.x - px * capHalfW, capTransition.y - py * capHalfW)
        needleTailMetalPath.lineTo(tailCenter.x - px * (halfTailW * 1.18f), tailCenter.y - py * (halfTailW * 1.18f))
        needleTailMetalPath.close()
        drawPath(
            path = needleTailMetalPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF2F7FC), Color(0xFF727E8D), Color(0xFFDDE5EE)),
                start = tailLeft,
                end = tailRight
            )
        )

        // 5. Corpo principal do ponteiro em vermelho rubi esportivo iluminado
        needleRedBodyPath.reset()
        needleRedBodyPath.moveTo(tailCenter.x + px * (halfTailW * 0.72f), tailCenter.y + py * (halfTailW * 0.72f))
        needleRedBodyPath.lineTo(hubLeft.x, hubLeft.y)
        needleRedBodyPath.lineTo(tipLeft.x, tipLeft.y)
        needleRedBodyPath.lineTo(tipRight.x, tipRight.y)
        needleRedBodyPath.lineTo(hubRight.x, hubRight.y)
        needleRedBodyPath.lineTo(tailCenter.x - px * (halfTailW * 0.72f), tailCenter.y - py * (halfTailW * 0.72f))
        needleRedBodyPath.close()
        drawPath(
            path = needleRedBodyPath,
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to LuxuryNeedleRedDeep,
                    0.18f to LuxuryNeedleRedCore,
                    0.78f to LuxuryNeedleRedBright,
                    1.00f to Color(0xFFFF7A85)
                ),
                start = tailCenter,
                end = tipCenter
            )
        )

        // 6. Núcleo luminoso central super nítido do ponteiro (efeito fibra óptica acesa)
        val coreHalfW = 0.75.dp.toPx()
        needleHotCorePath.reset()
        needleHotCorePath.moveTo(tailCenter.x + px * coreHalfW, tailCenter.y + py * coreHalfW)
        needleHotCorePath.lineTo(tipCenter.x + px * 0.35.dp.toPx(), tipCenter.y + py * 0.35.dp.toPx())
        needleHotCorePath.lineTo(tipCenter.x - px * 0.35.dp.toPx(), tipCenter.y - py * 0.35.dp.toPx())
        needleHotCorePath.lineTo(tailCenter.x - px * coreHalfW, tailCenter.y - py * coreHalfW)
        needleHotCorePath.close()
        drawPath(
            path = needleHotCorePath,
            color = Color(0xFFFFB5BC).copy(alpha = 0.78f * ringPower)
        )

        // 7. Reflexo curvo sutil de cristal safira no quadrante superior esquerdo (sem embaçar a leitura)
        glassClipPath.reset()
        glassClipPath.addOval(
            Rect(
                left = center.x - innerChamberR,
                top = center.y - innerChamberR,
                right = center.x + innerChamberR,
                bottom = center.y + innerChamberR
            )
        )
        clipPath(glassClipPath) {
            glassGlarePath.reset()
            glassGlarePath.moveTo(center.x - innerChamberR * 0.96f, center.y + innerChamberR * 0.08f)
            glassGlarePath.quadraticTo(
                center.x - innerChamberR * 0.35f,
                center.y - innerChamberR * 0.48f,
                center.x + innerChamberR * 0.72f,
                center.y - innerChamberR * 0.66f
            )
            glassGlarePath.lineTo(center.x + innerChamberR, center.y - innerChamberR)
            glassGlarePath.lineTo(center.x - innerChamberR, center.y - innerChamberR)
            glassGlarePath.close()

            drawPath(
                path = glassGlarePath,
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0x20FFFFFF),
                        0.45f to Color(0x0EE6F2FF),
                        1.00f to Color.Transparent
                    ),
                    start = Offset(center.x - innerChamberR * 0.75f, center.y - innerChamberR * 0.85f),
                    end = Offset(center.x + innerChamberR * 0.10f, center.y - innerChamberR * 0.05f)
                )
            )
        }
    }
}

private fun DrawScope.drawMiniOledSpeedIcon(
    iconCenter: Offset,
    iconRadius: Float,
    color: Color
) {
    drawArc(
        color = color,
        startAngle = 145f,
        sweepAngle = 250f,
        useCenter = false,
        topLeft = Offset(iconCenter.x - iconRadius, iconCenter.y - iconRadius),
        size = Size(iconRadius * 2f, iconRadius * 2f),
        style = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round)
    )
    // Ponteirinho interno inclinado para 2h
    drawLine(
        color = color,
        start = iconCenter,
        end = Offset(iconCenter.x + iconRadius * 0.62f, iconCenter.y - iconRadius * 0.45f),
        strokeWidth = 1.1.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(color = color, radius = 1.1.dp.toPx(), center = iconCenter)
}

private fun DrawScope.drawMiniOledFuelPumpIcon(
    iconCenter: Offset,
    iconSize: Float,
    color: Color
) {
    val bodyW = iconSize * 0.62f
    val bodyH = iconSize * 0.86f
    val left = iconCenter.x - bodyW * 0.62f
    val top = iconCenter.y - bodyH * 0.5f

    // Corpo da bomba de combustível
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
        style = Stroke(width = 1.1.dp.toPx())
    )
    // Visor superior da bomba
    drawRect(
        color = color.copy(alpha = 0.75f),
        topLeft = Offset(left + bodyW * 0.18f, top + bodyH * 0.16f),
        size = Size(bodyW * 0.64f, bodyH * 0.28f)
    )
    // Mangueira lateral direita
    val hoseStartX = left + bodyW
    val hoseMidX = hoseStartX + bodyW * 0.34f
    drawLine(
        color = color,
        start = Offset(hoseStartX, top + bodyH * 0.36f),
        end = Offset(hoseMidX, top + bodyH * 0.36f),
        strokeWidth = 1.05.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(hoseMidX, top + bodyH * 0.36f),
        end = Offset(hoseMidX, top + bodyH * 0.80f),
        strokeWidth = 1.05.dp.toPx(),
        cap = StrokeCap.Round
    )
}

private fun resolveFuelModeCode(fuelName: String): String {
    val normalized = fuelName.trim().lowercase()
    return when {
        normalized.contains("etanol") || normalized.contains("álcool") || normalized.contains("alcool") -> "E"
        normalized.contains("diesel") -> "D"
        normalized.contains("gnv") || normalized.contains("gás") || normalized.contains("gas natural") -> "N"
        normalized.contains("gasolina") || normalized.contains("aditivad") -> "G"
        else -> "A"
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f
    )
}
