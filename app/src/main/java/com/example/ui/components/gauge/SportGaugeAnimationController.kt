package com.example.ui.components.gauge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.core.util.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Estágios da animação coordenada única do Sport Premium 3D Consumption Gauge.
 */
enum class SportGaugeAnimationPhase {
    OFFSCREEN_ARMED,
    NO_MEASUREMENT,
    STAGE_1_SWEEP_TO_MAX,
    STAGE_2_RETURN_TO_ZERO,
    STAGE_3_COORDINATED_RISE,
    SETTLED
}

// Curvas automotivas suaves: aceleração inicial natural, contagem legível e desaceleração precisa
private val SweepUpEasing = CubicBezierEasing(0.36f, 0.00f, 0.22f, 1.00f)
private val SweepDownEasing = CubicBezierEasing(0.34f, 0.00f, 0.22f, 1.00f)
private val CoordinatedRiseEasing = CubicBezierEasing(0.24f, 0.04f, 0.20f, 1.00f)

/**
 * Controlador único de animação do velocímetro Sport Premium 3D.
 *
 * Coordena simultaneamente em um único frame clock:
 * 1. Ponteiro analógico vermelho (0 -> 30 -> 0 -> média real)
 * 2. Iluminação interna sutil na cor do combustível acompanhando a varredura do ponteiro
 * 3. Display digital central tipo cronômetro (0,0 -> média real em sincronia 1:1 com o ponteiro)
 * 4. Quatro marcadores LED coloridos de classificação do consumo (com transição suave)
 *
 * Sem loops infinitos, sem timers permanentes e sem reinicializações em recomposições.
 */
@Stable
class SportGaugeAnimationController(
    private val needleKmLAnimatable: Animatable<Float, *>,
    private val ledPowerAnimatable: Animatable<Float, *>,
    val currentDigitalKmLState: State<Double?>,
    val formattedDigitalValueState: State<String>,
    val activeClassificationBandState: State<ConsumptionClassificationBand>,
    val markerPrimaryColorState: State<Color>,
    val markerGlowColorState: State<Color>,
    phaseProvider: () -> SportGaugeAnimationPhase,
    runCountProvider: () -> Int
) {
    private val _phaseProvider = phaseProvider
    private val _runCountProvider = runCountProvider

    val phase: SportGaugeAnimationPhase
        get() = _phaseProvider()

    val animationRunCount: Int
        get() = _runCountProvider()

    /**
     * Valor atual do ponteiro na escala 0..30 km/L (lido na fase de desenho sem recompor o layout).
     */
    val needleKmL: Float
        get() = needleKmLAnimatable.value.coerceIn(0f, SportGaugeConstants.MAX_KML.toFloat())

    /**
     * Intensidade da iluminação LED interna do instrumento [0f..1f].
     */
    val ledPower: Float
        get() = ledPowerAnimatable.value.coerceIn(0f, 1f)

    /**
     * Valor digital atual em km/L sincronizado frame a frame com o ponteiro (null quando sem medição).
     */
    val currentDigitalKmL: Double?
        get() = currentDigitalKmLState.value

    /**
     * Texto formatado do visor digital central (sempre 1 casa decimal ou "--,-" sem medição).
     */
    val formattedDigitalValue: String
        get() = formattedDigitalValueState.value

    /**
     * Faixa de classificação ativa para os 4 marcadores luminosos.
     */
    val activeClassificationBand: ConsumptionClassificationBand
        get() = activeClassificationBandState.value
}

/**
 * Cria e gerencia o [SportGaugeAnimationController] único, controlado por:
 * - Visibilidade real no scroll ([isVisibleInViewport]) — executa ao entrar por cima ou por baixo,
 *   não reinicia enquanto permanece visível e rearma ao sair completamente da tela.
 * - Atualização real relevante da média de consumo enquanto visível.
 * - Preferência de redução de movimento do sistema ([motionEnabled]).
 */
@Composable
fun rememberSportGaugeAnimationController(
    realAverageKmL: Double?,
    isLoading: Boolean,
    isVisibleInViewport: Boolean,
    motionEnabled: Boolean
): SportGaugeAnimationController {
    val settledTargetKmL: Double? = realAverageKmL
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?.let { SportGaugeMath.roundToTenths(it) }
    val latestSettledTargetState = rememberUpdatedState(settledTargetKmL)

    val needleAnimatable = remember {
        Animatable(
            if (!motionEnabled && settledTargetKmL != null) {
                SportGaugeMath.clampToScale(settledTargetKmL).toFloat()
            } else {
                0f
            }
        )
    }
    val ledPowerAnimatable = remember {
        Animatable(if (!motionEnabled || isVisibleInViewport) 1f else 0.25f)
    }

    var phase by remember {
        mutableStateOf(
            when {
                settledTargetKmL == null -> SportGaugeAnimationPhase.NO_MEASUREMENT
                !motionEnabled -> SportGaugeAnimationPhase.SETTLED
                else -> SportGaugeAnimationPhase.OFFSCREEN_ARMED
            }
        )
    }
    val liveDigitalKmLState = remember {
        mutableStateOf<Double?>(
            when {
                settledTargetKmL == null -> null
                !motionEnabled -> settledTargetKmL
                else -> 0.0
            }
        )
    }

    var armedForViewportEntry by remember { mutableStateOf(true) }
    var lastCompletedTargetKmL by remember { mutableStateOf<Double?>(null) }
    var hasEverSettledWithMeasurement by remember { mutableStateOf(false) }
    var animationRunCount by remember { mutableIntStateOf(0) }
    var lastObservedTarget by remember { mutableDoubleStateOf(-1.0) }

    val currentDigitalKmLState: State<Double?> = remember {
        derivedStateOf {
            val target = latestSettledTargetState.value ?: return@derivedStateOf null
            when (phase) {
                SportGaugeAnimationPhase.NO_MEASUREMENT -> null
                SportGaugeAnimationPhase.OFFSCREEN_ARMED,
                SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX,
                SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO -> 0.0
                SportGaugeAnimationPhase.STAGE_3_COORDINATED_RISE -> liveDigitalKmLState.value ?: 0.0
                SportGaugeAnimationPhase.SETTLED -> target
            }
        }
    }

    val formattedDigitalValueState: State<String> = remember {
        derivedStateOf {
            val current = currentDigitalKmLState.value ?: return@derivedStateOf "--,-"
            Formatters.formatNumber(current, 1)
        }
    }

    val activeClassificationBandState: State<ConsumptionClassificationBand> = remember {
        derivedStateOf {
            val target = latestSettledTargetState.value ?: return@derivedStateOf ConsumptionClassificationBand.NO_MEASUREMENT
            when (phase) {
                SportGaugeAnimationPhase.NO_MEASUREMENT,
                SportGaugeAnimationPhase.OFFSCREEN_ARMED,
                SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX,
                SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO -> ConsumptionClassificationBand.NO_MEASUREMENT
                SportGaugeAnimationPhase.STAGE_3_COORDINATED_RISE -> {
                    SportGaugeMath.classifyConsumption(currentDigitalKmLState.value ?: 0.0)
                }
                SportGaugeAnimationPhase.SETTLED -> SportGaugeMath.classifyConsumption(target)
            }
        }
    }

    val targetBand = activeClassificationBandState.value
    val colorAnimSpec = if (motionEnabled) {
        tween<Color>(durationMillis = 220, easing = FastOutSlowInEasing)
    } else {
        snap()
    }
    val markerPrimaryColorState = animateColorAsState(
        targetValue = targetBand.primaryColor,
        animationSpec = colorAnimSpec,
        label = "sport_gauge_marker_primary"
    )
    val markerGlowColorState = animateColorAsState(
        targetValue = targetBand.glowColor,
        animationSpec = colorAnimSpec,
        label = "sport_gauge_marker_glow"
    )

    // Controlador reativo de entrada/saída do scroll + atualização real de média
    LaunchedEffect(isVisibleInViewport, isLoading, settledTargetKmL, motionEnabled) {
        // 1. Fora da área visível: cancela qualquer animação em curso e rearma para a próxima entrada
        if (!isVisibleInViewport) {
            armedForViewportEntry = true
            needleAnimatable.snapTo(0f)
            ledPowerAnimatable.snapTo(0.25f)
            liveDigitalKmLState.value = if (settledTargetKmL == null) null else 0.0
            phase = if (settledTargetKmL == null) {
                SportGaugeAnimationPhase.NO_MEASUREMENT
            } else {
                SportGaugeAnimationPhase.OFFSCREEN_ARMED
            }
            return@LaunchedEffect
        }

        // 2. Aguardando carregamento inicial real dos dados do AUTOVEX
        if (isLoading) {
            needleAnimatable.snapTo(0f)
            ledPowerAnimatable.snapTo(0.35f)
            liveDigitalKmLState.value = null
            return@LaunchedEffect
        }

        // 3. Sem medição válida (estado real dos dados):
        //    executa apenas a varredura diagnóstica 0 -> 30 -> 0, encerra em zero, sem contagem digital,
        //    sem valores fictícios e mantendo os 4 indicadores cardinais em NO_MEASUREMENT.
        if (settledTargetKmL == null) {
            val hadPreviousMeasurement = lastCompletedTargetKmL != null
            lastCompletedTargetKmL = null
            lastObservedTarget = -1.0
            liveDigitalKmLState.value = null

            if (!motionEnabled) {
                armedForViewportEntry = false
                needleAnimatable.snapTo(0f)
                ledPowerAnimatable.snapTo(1f)
                phase = SportGaugeAnimationPhase.NO_MEASUREMENT
                return@LaunchedEffect
            }

            if (!armedForViewportEntry) {
                if (hadPreviousMeasurement) {
                    needleAnimatable.snapTo(0f)
                    ledPowerAnimatable.snapTo(1f)
                    phase = SportGaugeAnimationPhase.NO_MEASUREMENT
                }
                return@LaunchedEffect
            }

            try {
                armedForViewportEntry = false
                animationRunCount += 1

                needleAnimatable.snapTo(0f)
                liveDigitalKmLState.value = null
                ledPowerAnimatable.snapTo(0.28f)

                val ledJob = launch {
                    ledPowerAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                    )
                }

                // VARREDURA DIAGNÓSTICA SEM MEDIÇÃO: 0 -> 30 -> 0 (sem Etapa 3, sem contagem digital)
                phase = SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX
                needleAnimatable.animateTo(
                    targetValue = SportGaugeConstants.MAX_KML.toFloat(),
                    animationSpec = tween(durationMillis = 860, easing = SweepUpEasing)
                )
                delay(110L)

                phase = SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO
                needleAnimatable.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 780, easing = SweepDownEasing)
                )

                ledJob.join()

                // Encerramento limpo em zero com estado visual de ausência de medição
                needleAnimatable.snapTo(0f)
                liveDigitalKmLState.value = null
                ledPowerAnimatable.snapTo(1f)
                phase = SportGaugeAnimationPhase.NO_MEASUREMENT
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
            return@LaunchedEffect
        }

        val clampedScaleTarget = SportGaugeMath.clampToScale(settledTargetKmL).toFloat()

        // 4. Redução de animações ativada no sistema: posicionamento instantâneo e exato
        if (!motionEnabled) {
            val shouldCountRun = armedForViewportEntry ||
                !hasEverSettledWithMeasurement ||
                lastObservedTarget != settledTargetKmL
            armedForViewportEntry = false
            needleAnimatable.snapTo(clampedScaleTarget)
            ledPowerAnimatable.snapTo(1f)
            liveDigitalKmLState.value = settledTargetKmL
            phase = SportGaugeAnimationPhase.SETTLED
            if (shouldCountRun) {
                animationRunCount += 1
            }
            hasEverSettledWithMeasurement = true
            lastCompletedTargetKmL = settledTargetKmL
            lastObservedTarget = settledTargetKmL
            return@LaunchedEffect
        }

        // 5. Verifica se deve executar a animação completa (nova entrada no scroll OU alteração real relevante da média)
        val previous = lastCompletedTargetKmL
        val transitionedFromEmpty = previous == null
        val relevantAverageUpdate = previous != null && abs(settledTargetKmL - previous) >= 0.1
        val shouldExecuteFullSequence = armedForViewportEntry || transitionedFromEmpty || relevantAverageUpdate

        if (!shouldExecuteFullSequence) {
            // Já visível e sem mudança real relevante: preserva estabilidade absoluta sem reiniciar em recomposições
            return@LaunchedEffect
        }

        try {
            armedForViewportEntry = false
            animationRunCount += 1

            // Preparação inicial exatamente em zero (ponteiro e display em 0,0)
            needleAnimatable.snapTo(0f)
            liveDigitalKmLState.value = 0.0
            ledPowerAnimatable.snapTo(0.28f)

            val ledJob = launch {
                ledPowerAnimatable.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                )
            }

            // ETAPA 1 — VARREDURA: ponteiro e iluminação interna sobem de 0 até o topo (30 km/L)
            phase = SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX
            needleAnimatable.animateTo(
                targetValue = SportGaugeConstants.MAX_KML.toFloat(),
                animationSpec = tween(durationMillis = 860, easing = SweepUpEasing)
            )
            delay(110L)

            // ETAPA 2 — RETORNO: ponteiro e iluminação interna retornam suavemente de 30 até 0 km/L
            phase = SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO
            needleAnimatable.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 780, easing = SweepDownEasing)
            )
            delay(110L)

            // ETAPA 3 — SUBIDA SINCRONIZADA 1:1 (PONTEIRO + ILUMINAÇÃO INTERNA + CRONÔMETRO DIGITAL)
            // Um único Animatable atualiza o ponteiro e o número digital no mesmo frame, sem desvio.
            phase = SportGaugeAnimationPhase.STAGE_3_COORDINATED_RISE
            liveDigitalKmLState.value = 0.0
            val targetFraction = SportGaugeMath.valueToFraction(settledTargetKmL)
            val riseDurationMs = (1150 + (targetFraction * 400f).roundToInt()).coerceIn(1150, 1550)

            if (clampedScaleTarget > 0f) {
                needleAnimatable.animateTo(
                    targetValue = clampedScaleTarget,
                    animationSpec = tween(
                        durationMillis = riseDurationMs,
                        easing = CoordinatedRiseEasing
                    )
                ) {
                    val progress = (value / clampedScaleTarget).coerceIn(0f, 1f)
                    liveDigitalKmLState.value = SportGaugeMath.roundToTenths(
                        settledTargetKmL * progress.toDouble()
                    )
                }
            }

            ledJob.join()

            // Travamento final de precisão absoluta: ponteiro e digital garantidamente idênticos
            needleAnimatable.snapTo(clampedScaleTarget)
            liveDigitalKmLState.value = settledTargetKmL
            ledPowerAnimatable.snapTo(1f)
            phase = SportGaugeAnimationPhase.SETTLED
            hasEverSettledWithMeasurement = true
            lastCompletedTargetKmL = settledTargetKmL
            lastObservedTarget = settledTargetKmL
        } catch (cancelled: CancellationException) {
            // Cancelamento limpo quando o usuário rola para fora da tela durante a animação
            throw cancelled
        }
    }

    return remember(needleAnimatable, ledPowerAnimatable) {
        SportGaugeAnimationController(
            needleKmLAnimatable = needleAnimatable,
            ledPowerAnimatable = ledPowerAnimatable,
            currentDigitalKmLState = currentDigitalKmLState,
            formattedDigitalValueState = formattedDigitalValueState,
            activeClassificationBandState = activeClassificationBandState,
            markerPrimaryColorState = markerPrimaryColorState,
            markerGlowColorState = markerGlowColorState,
            phaseProvider = { phase },
            runCountProvider = { animationRunCount }
        )
    }
}
