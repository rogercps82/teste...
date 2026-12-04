package com.example.ui.components.gauge

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.util.Formatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class LifecycleForegroundSignal(
    val isForeground: Boolean,
    val sessionEpoch: Int
)

/**
 * Estágios da animação coordenada única do Sport Hybrid Performance Consumption Gauge.
 */
enum class SportGaugeAnimationPhase {
    OFFSCREEN_ARMED,
    NO_MEASUREMENT,
    STAGE_0_ELECTRONIC_STARTUP,
    STAGE_1_SWEEP_TO_MAX,
    STAGE_2_RETURN_TO_ZERO,
    STAGE_3_COORDINATED_RISE,
    SETTLED
}

// Curvas automotivas suaves: aceleração progressiva, controle eletrônico e desaceleração precisa sem saltos
private val IgnitionPulseEasing = CubicBezierEasing(0.30f, 0.02f, 0.24f, 1.00f)
private val SweepUpEasing = CubicBezierEasing(0.32f, 0.00f, 0.18f, 1.00f)
private val SweepDownEasing = CubicBezierEasing(0.30f, 0.00f, 0.16f, 1.00f)
private val CoordinatedRiseEasing = CubicBezierEasing(0.22f, 0.04f, 0.18f, 1.00f)

/**
 * Controlador único de animação do velocímetro Sport Hybrid Performance.
 *
 * Coordena em um único controlador sem concorrência nem duplicação de lógica:
 * 0. Electronic Startup: iluminação interna gradual -> pulso azul-ciano único no aro interno ->
 *    acendimento progressivo da escala -> ativação do display digital central
 * 1. Varredura diagnóstica suave 0 -> 30 km/L (2.200 ms) e retorno 30 -> 0 km/L (2.800 ms)
 * 2. Sem medição válida: encerra em zero, sem Etapa 3, sem contagem digital ("--,-") e 4 indicadores em NO_MEASUREMENT
 * 3. Com medição válida: pausa em zero (350 ms) e subida sincronizada 1:1 (1.600 ms) até o consumo médio real
 *
 * Sem loops infinitos, sem animações permanentes após a partida e sem reinicializações em recomposições.
 */
@Stable
class SportGaugeAnimationController(
    private val needleKmLAnimatable: Animatable<Float, *>,
    private val ledPowerAnimatable: Animatable<Float, *>,
    private val hudWakeAnimatable: Animatable<Float, *>,
    private val ignitionPulseAnimatable: Animatable<Float, *>,
    private val scaleWakeAnimatable: Animatable<Float, *>,
    private val displayWakeAnimatable: Animatable<Float, *>,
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
     * Progresso de acendimento suave dos elementos Precision HUD durante o Electronic Startup [0f..1f].
     */
    val hudWakeProgress: Float
        get() = hudWakeAnimatable.value.coerceIn(0f, 1f)

    /**
     * Progresso do pulso azul-ciano único no aro interno durante o Electronic Startup [0f..1f].
     * Permanece em 0f fora da partida eletrônica.
     */
    val ignitionPulseProgress: Float
        get() = ignitionPulseAnimatable.value.coerceIn(0f, 1f)

    /**
     * Progresso de acendimento sequencial das marcações da escala 0..30 km/L durante o Startup [0f..1f].
     */
    val scaleWakeProgress: Float
        get() = scaleWakeAnimatable.value.coerceIn(0f, 1f)

    /**
     * Progresso de energização suave do display digital central durante o Startup [0f..1f].
     */
    val displayWakeProgress: Float
        get() = displayWakeAnimatable.value.coerceIn(0f, 1f)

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

    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleSignalFlow = remember(lifecycleOwner) {
        MutableStateFlow(
            LifecycleForegroundSignal(
                isForeground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
                sessionEpoch = 0
            )
        )
    }

    DisposableEffect(lifecycleOwner, lifecycleSignalFlow) {
        var wasStopped = !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        var currentEpoch = lifecycleSignalFlow.value.sessionEpoch
        lifecycleSignalFlow.value = LifecycleForegroundSignal(
            isForeground = !wasStopped,
            sessionEpoch = currentEpoch
        )
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    // App saiu efetivamente para segundo plano: interrompe animações e rearma ciclo completo
                    wasStopped = true
                    lifecycleSignalFlow.value = LifecycleForegroundSignal(
                        isForeground = false,
                        sessionEpoch = currentEpoch
                    )
                }
                Lifecycle.Event.ON_START -> {
                    // App retornou efetivamente ao primeiro plano após ON_STOP: libera nova execução completa única
                    if (wasStopped) {
                        wasStopped = false
                        currentEpoch += 1
                        lifecycleSignalFlow.value = LifecycleForegroundSignal(
                            isForeground = true,
                            sessionEpoch = currentEpoch
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
        Animatable(if (!motionEnabled || isVisibleInViewport) 1f else 0.20f)
    }
    val hudWakeAnimatable = remember { Animatable(if (!motionEnabled) 1f else 0f) }
    val ignitionPulseAnimatable = remember { Animatable(0f) }
    val scaleWakeAnimatable = remember { Animatable(if (!motionEnabled) 1f else 0f) }
    val displayWakeAnimatable = remember { Animatable(if (!motionEnabled) 1f else 0f) }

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
    var lastHandledForegroundEpoch by remember(lifecycleOwner) { mutableIntStateOf(0) }

    val currentDigitalKmLState: State<Double?> = remember {
        derivedStateOf {
            val target = latestSettledTargetState.value ?: return@derivedStateOf null
            when (phase) {
                SportGaugeAnimationPhase.NO_MEASUREMENT -> null
                SportGaugeAnimationPhase.OFFSCREEN_ARMED,
                SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP,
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
                SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP,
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

    // Controlador reativo único de ciclo de vida (2º -> 1º plano) + entrada/saída do scroll + Electronic Startup + varredura diagnóstica + medição real
    LaunchedEffect(lifecycleSignalFlow, isVisibleInViewport, isLoading, settledTargetKmL, motionEnabled) {
        lifecycleSignalFlow.collectLatest { signal ->
            // 0. App em segundo plano (ON_STOP): cancela animação anterior com segurança, zera estado em background e rearma ciclo completo
            if (!signal.isForeground) {
                armedForViewportEntry = true
                needleAnimatable.snapTo(0f)
                ledPowerAnimatable.snapTo(0.08f)
                hudWakeAnimatable.snapTo(0f)
                ignitionPulseAnimatable.snapTo(0f)
                scaleWakeAnimatable.snapTo(0f)
                displayWakeAnimatable.snapTo(0f)
                liveDigitalKmLState.value = if (settledTargetKmL == null) null else 0.0
                phase = if (settledTargetKmL == null) {
                    SportGaugeAnimationPhase.NO_MEASUREMENT
                } else {
                    SportGaugeAnimationPhase.OFFSCREEN_ARMED
                }
                return@collectLatest
            }

            if (signal.sessionEpoch > lastHandledForegroundEpoch) {
                lastHandledForegroundEpoch = signal.sessionEpoch
                armedForViewportEntry = true
            }

            // 1. Fora da área visível: interrompe efeitos e rearma para a próxima entrada real
            if (!isVisibleInViewport) {
                armedForViewportEntry = true
                needleAnimatable.snapTo(0f)
                ledPowerAnimatable.snapTo(0.20f)
                hudWakeAnimatable.snapTo(0f)
                ignitionPulseAnimatable.snapTo(0f)
                scaleWakeAnimatable.snapTo(0f)
                displayWakeAnimatable.snapTo(0f)
                liveDigitalKmLState.value = if (settledTargetKmL == null) null else 0.0
                phase = if (settledTargetKmL == null) {
                    SportGaugeAnimationPhase.NO_MEASUREMENT
                } else {
                    SportGaugeAnimationPhase.OFFSCREEN_ARMED
                }
                return@collectLatest
            }

            // 2. Aguardando carregamento inicial real dos dados do AUTOVEX
            if (isLoading) {
                needleAnimatable.snapTo(0f)
                ledPowerAnimatable.snapTo(0.35f)
                hudWakeAnimatable.snapTo(0.35f)
                ignitionPulseAnimatable.snapTo(0f)
                scaleWakeAnimatable.snapTo(0.35f)
                displayWakeAnimatable.snapTo(0.35f)
                liveDigitalKmLState.value = null
                return@collectLatest
            }

            // 3. Redução de animações ativada no sistema: posicionamento instantâneo e exato
            if (!motionEnabled) {
                ignitionPulseAnimatable.snapTo(0f)
                ledPowerAnimatable.snapTo(1f)
                hudWakeAnimatable.snapTo(1f)
                scaleWakeAnimatable.snapTo(1f)
                displayWakeAnimatable.snapTo(1f)

                if (settledTargetKmL == null) {
                    armedForViewportEntry = false
                    lastCompletedTargetKmL = null
                    lastObservedTarget = -1.0
                    needleAnimatable.snapTo(0f)
                    liveDigitalKmLState.value = null
                    phase = SportGaugeAnimationPhase.NO_MEASUREMENT
                    return@collectLatest
                }

                val clampedScaleTarget = SportGaugeMath.clampToScale(settledTargetKmL).toFloat()
                val shouldCountRun = armedForViewportEntry ||
                    !hasEverSettledWithMeasurement ||
                    lastObservedTarget != settledTargetKmL
                armedForViewportEntry = false
                needleAnimatable.snapTo(clampedScaleTarget)
                liveDigitalKmLState.value = settledTargetKmL
                phase = SportGaugeAnimationPhase.SETTLED
                if (shouldCountRun) {
                    animationRunCount += 1
                }
                hasEverSettledWithMeasurement = true
                lastCompletedTargetKmL = settledTargetKmL
                lastObservedTarget = settledTargetKmL
                return@collectLatest
            }

            // 4. Verifica se deve executar a sequência (nova entrada real no scroll, retorno do 2º plano OU atualização real da média)
            val previous = lastCompletedTargetKmL
            val shouldExecuteSequence = if (settledTargetKmL == null) {
                if (!armedForViewportEntry) {
                    if (previous != null) {
                        // Dados foram limpos enquanto visível: retorna suavemente ao estado de espera sem inventar valores
                        lastCompletedTargetKmL = null
                        lastObservedTarget = -1.0
                        needleAnimatable.snapTo(0f)
                        ignitionPulseAnimatable.snapTo(0f)
                        ledPowerAnimatable.snapTo(1f)
                        hudWakeAnimatable.snapTo(1f)
                        scaleWakeAnimatable.snapTo(1f)
                        displayWakeAnimatable.snapTo(1f)
                        liveDigitalKmLState.value = null
                        phase = SportGaugeAnimationPhase.NO_MEASUREMENT
                    }
                    false
                } else {
                    true
                }
            } else {
                val transitionedFromEmpty = previous == null
                val relevantAverageUpdate = previous != null && abs(settledTargetKmL - previous) >= 0.1
                armedForViewportEntry || transitionedFromEmpty || relevantAverageUpdate
            }

            if (!shouldExecuteSequence) {
                // Já visível e sem mudança real relevante: preserva estabilidade absoluta sem reiniciar em recomposições
                return@collectLatest
            }

            try {
                armedForViewportEntry = false
                animationRunCount += 1

                // Preparação inicial exatamente em zero (sem valores fictícios quando sem medição)
                needleAnimatable.snapTo(0f)
                liveDigitalKmLState.value = if (settledTargetKmL == null) null else 0.0
                ledPowerAnimatable.snapTo(0.08f)
                hudWakeAnimatable.snapTo(0f)
                ignitionPulseAnimatable.snapTo(0f)
                scaleWakeAnimatable.snapTo(0f)
                displayWakeAnimatable.snapTo(0f)

                // =========================================================================
                // ETAPA 0 — ELECTRONIC STARTUP (~2.200 ms, energização progressiva e imersiva)
                // 1. Ativação progressiva da iluminação interna
                // 2. Acendimento suave dos elementos HUD
                // 3. Pulso eletrônico de ignição em ciano, discreto e controlado (passagem única)
                // 4. Iluminação progressiva das divisões da escala 0 -> 30
                // 5. Ativação do display central
                // 6. Conclusão da inicialização antes da varredura diagnóstica
                // =========================================================================
                phase = SportGaugeAnimationPhase.STAGE_0_ELECTRONIC_STARTUP

                val internalLightJob = launch {
                    ledPowerAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SportGaugeConstants.STARTUP_INTERNAL_LIGHT_MS,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
                val hudWakeJob = launch {
                    delay(SportGaugeConstants.STARTUP_HUD_DELAY_MS)
                    hudWakeAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SportGaugeConstants.STARTUP_HUD_DURATION_MS,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
                val ignitionPulseJob = launch {
                    delay(SportGaugeConstants.STARTUP_PULSE_DELAY_MS)
                    ignitionPulseAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SportGaugeConstants.STARTUP_PULSE_DURATION_MS,
                            easing = IgnitionPulseEasing
                        )
                    )
                }
                val scaleWakeJob = launch {
                    delay(SportGaugeConstants.STARTUP_SCALE_DELAY_MS)
                    scaleWakeAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SportGaugeConstants.STARTUP_SCALE_DURATION_MS,
                            easing = FastOutSlowInEasing
                        )
                    )
                }
                val displayWakeJob = launch {
                    delay(SportGaugeConstants.STARTUP_DISPLAY_DELAY_MS)
                    displayWakeAnimatable.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = SportGaugeConstants.STARTUP_DISPLAY_DURATION_MS,
                            easing = FastOutSlowInEasing
                        )
                    )
                }

                internalLightJob.join()
                hudWakeJob.join()
                ignitionPulseJob.join()
                scaleWakeJob.join()
                displayWakeJob.join()

                // Garante encerramento definitivo do pulso azul-ciano + pausa breve de conclusão do Startup (total ~2.200 ms)
                ignitionPulseAnimatable.snapTo(0f)
                ledPowerAnimatable.snapTo(1f)
                hudWakeAnimatable.snapTo(1f)
                scaleWakeAnimatable.snapTo(1f)
                displayWakeAnimatable.snapTo(1f)
                delay(SportGaugeConstants.STARTUP_POST_SETTLE_MS)

                // =========================================================================
                // ETAPA 1 — VARREDURA DIAGNÓSTICA SUAVE: 0 -> 30 km/L (2.200 ms)
                // =========================================================================
                phase = SportGaugeAnimationPhase.STAGE_1_SWEEP_TO_MAX
                needleAnimatable.animateTo(
                    targetValue = SportGaugeConstants.MAX_KML.toFloat(),
                    animationSpec = tween(
                        durationMillis = SportGaugeConstants.SWEEP_TO_MAX_DURATION_MS,
                        easing = SweepUpEasing
                    )
                )
                delay(SportGaugeConstants.APEX_HOLD_DURATION_MS)

                // =========================================================================
                // ETAPA 2 — RETORNO SUAVE AO ZERO: 30 -> 0 km/L (2.800 ms)
                // =========================================================================
                phase = SportGaugeAnimationPhase.STAGE_2_RETURN_TO_ZERO
                needleAnimatable.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = SportGaugeConstants.RETURN_TO_ZERO_DURATION_MS,
                        easing = SweepDownEasing
                    )
                )

                // =========================================================================
                // AUSÊNCIA REAL DE MEDIÇÃO: encerra em zero, sem Etapa 3, sem contagem digital
                // =========================================================================
                if (settledTargetKmL == null) {
                    needleAnimatable.snapTo(0f)
                    liveDigitalKmLState.value = null
                    phase = SportGaugeAnimationPhase.NO_MEASUREMENT
                    lastCompletedTargetKmL = null
                    lastObservedTarget = -1.0
                    return@collectLatest
                }

                // =========================================================================
                // ETAPA 3 — PAUSA EM ZERO (350 ms) + SUBIDA SINCRONIZADA 1:1 (1.600 ms)
                // Um único Animatable atualiza ponteiro, arco luminoso e número digital no mesmo frame.
                // =========================================================================
                delay(SportGaugeConstants.ZERO_PAUSE_DURATION_MS)
                phase = SportGaugeAnimationPhase.STAGE_3_COORDINATED_RISE
                liveDigitalKmLState.value = 0.0

                val clampedScaleTarget = SportGaugeMath.clampToScale(settledTargetKmL).toFloat()
                if (clampedScaleTarget > 0f) {
                    needleAnimatable.animateTo(
                        targetValue = clampedScaleTarget,
                        animationSpec = tween(
                            durationMillis = SportGaugeConstants.FINAL_RISE_DURATION_MS,
                            easing = CoordinatedRiseEasing
                        )
                    ) {
                        val progress = (value / clampedScaleTarget).coerceIn(0f, 1f)
                        liveDigitalKmLState.value = SportGaugeMath.roundToTenths(
                            settledTargetKmL * progress.toDouble()
                        )
                    }
                }

                // Travamento final de precisão absoluta: ponteiro, arco e digital garantidamente idênticos
                needleAnimatable.snapTo(clampedScaleTarget)
                liveDigitalKmLState.value = settledTargetKmL
                ledPowerAnimatable.snapTo(1f)
                hudWakeAnimatable.snapTo(1f)
                ignitionPulseAnimatable.snapTo(0f)
                scaleWakeAnimatable.snapTo(1f)
                displayWakeAnimatable.snapTo(1f)
                phase = SportGaugeAnimationPhase.SETTLED
                hasEverSettledWithMeasurement = true
                lastCompletedTargetKmL = settledTargetKmL
                lastObservedTarget = settledTargetKmL
            } catch (cancelled: CancellationException) {
                // Cancelamento limpo quando o usuário rola para fora da tela ou envia o app ao segundo plano
                throw cancelled
            }
        }
    }

    return remember(
        needleAnimatable,
        ledPowerAnimatable,
        hudWakeAnimatable,
        ignitionPulseAnimatable,
        scaleWakeAnimatable,
        displayWakeAnimatable
    ) {
        SportGaugeAnimationController(
            needleKmLAnimatable = needleAnimatable,
            ledPowerAnimatable = ledPowerAnimatable,
            hudWakeAnimatable = hudWakeAnimatable,
            ignitionPulseAnimatable = ignitionPulseAnimatable,
            scaleWakeAnimatable = scaleWakeAnimatable,
            displayWakeAnimatable = displayWakeAnimatable,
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
