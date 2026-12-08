package com.example.ui.animations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.AutovexMotionTokens
import kotlin.math.abs

/**
 * Curva de desaceleração esportiva inspirada em ponteiros automotivos digitais:
 * resposta rápida no início e assentamento preciso sem vibração excessiva.
 */
val AutovexDecelEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** Indica se o contêiner que hospeda o indicador já entrou na área visível da tela. */
val LocalAutovexViewportVisible = compositionLocalOf { true }

/**
 * Observa se o ciclo de vida está em STARTED (primeiro plano) para pausar animações contínuas
 * em segundo plano, economizando CPU e bateria em aparelhos de 2 GB de RAM.
 */
@Composable
fun rememberLifecycleActive(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return isStarted
}

/**
 * Anima um valor numérico real em [Double] entre 700ms e 1300ms (padrão 950ms),
 * preservando precisão decimal do odômetro/valores financeiros e evitando reiniciar do zero
 * quando o componente recompõe com o mesmo valor.
 */
@Composable
fun rememberAutovexAnimatedDouble(
    targetValue: Double,
    durationMs: Int = AutovexMotionTokens.COUNTER_DURATION_MS,
    startFromZeroOnFirstMount: Boolean = true
): Double {
    val sanitizedTarget = if (targetValue.isFinite()) targetValue else 0.0
    val viewportVisible = LocalAutovexViewportVisible.current
    var fromValue by remember { mutableDoubleStateOf(if (startFromZeroOnFirstMount) 0.0 else sanitizedTarget) }
    var activeTarget by remember { mutableDoubleStateOf(sanitizedTarget) }
    var lastObservedTarget by remember { mutableDoubleStateOf(sanitizedTarget) }
    var isFirstRun by remember { mutableStateOf(true) }
    var wasViewportVisible by remember { mutableStateOf(viewportVisible) }
    val progress = remember { Animatable(if (startFromZeroOnFirstMount && abs(sanitizedTarget) > 1e-6) 0f else 1f) }

    LaunchedEffect(sanitizedTarget, viewportVisible) {
        if (!viewportVisible) {
            if (wasViewportVisible) progress.snapTo(1f)
            wasViewportVisible = false
            return@LaunchedEffect
        }
        val becameVisible = !wasViewportVisible
        val currentRendered = fromValue + (activeTarget - fromValue) * progress.value
        val changed = abs(sanitizedTarget - lastObservedTarget) > 1e-6
        if (isFirstRun || changed || becameVisible) {
            fromValue = if ((isFirstRun || becameVisible) && startFromZeroOnFirstMount) 0.0 else currentRendered
            activeTarget = sanitizedTarget
            lastObservedTarget = sanitizedTarget
            isFirstRun = false
            wasViewportVisible = true
            if (abs(activeTarget - fromValue) > 1e-6) {
                progress.snapTo(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = durationMs.coerceIn(700, 1300),
                        easing = AutovexDecelEasing
                    )
                )
            } else {
                progress.snapTo(1f)
            }
        }
    }

    return fromValue + (activeTarget - fromValue) * progress.value.coerceIn(0f, 1f)
}

@Composable
fun rememberAnimatedCounterText(
    targetValue: Double?,
    nullFallback: String = "--",
    durationMs: Int = AutovexMotionTokens.COUNTER_DURATION_MS,
    formatter: (Double) -> String
): String {
    if (targetValue == null || !targetValue.isFinite()) return nullFallback
    val animated = rememberAutovexAnimatedDouble(
        targetValue = targetValue,
        durationMs = durationMs,
        startFromZeroOnFirstMount = true
    )
    return formatter(animated)
}

/**
 * Progresso cinematográfico 0f..1f para revelar gráficos em Canvas sem reiniciar em recomposições simples.
 * Reanima suavemente somente na primeira montagem ou quando [revealKey] muda.
 */
@Composable
fun rememberChartRevealProgress(
    revealKey: Any?,
    durationMs: Int = AutovexMotionTokens.BAR_CHART_DURATION_MS
): Float {
    val progress = remember { Animatable(0f) }
    val viewportVisible = LocalAutovexViewportVisible.current
    var wasViewportVisible by remember { mutableStateOf(viewportVisible) }
    LaunchedEffect(revealKey, viewportVisible) {
        if (!viewportVisible) {
            if (wasViewportVisible) progress.snapTo(1f)
            wasViewportVisible = false
            return@LaunchedEffect
        }
        wasViewportVisible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = FastOutSlowInEasing
            )
        )
    }
    return progress.value.coerceIn(0f, 1f)
}

/**
 * Microinteração tátil esportiva: comprime levemente o componente no toque (0.97x)
 * com compressão tátil visível e retorno elástico curto.
 */
@Composable
fun Modifier.autovexPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.94f
): Modifier {
    if (!enabled) return this

    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(stiffness = 760f, dampingRatio = 0.72f),
        label = "autovex_press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Entrada fluida Liquid Glass 3D (translação sutil + escala 0.982 -> 1.0 + alpha)
 * executada uma única vez na montagem do elemento.
 */
@Composable
fun Modifier.autovexHybridEntrance(
    delayMillis: Int = 0
): Modifier = autovexLiquidGlassEntrance(delayMillis = delayMillis)

@Composable
fun Modifier.autovexLiquidGlassEntrance(
    delayMillis: Int = 0
): Modifier {
    val progress = remember { Animatable(0f) }
    val viewportVisible = LocalAutovexViewportVisible.current
    var wasViewportVisible by remember { mutableStateOf(viewportVisible) }
    LaunchedEffect(viewportVisible, delayMillis) {
        if (!viewportVisible) {
            if (wasViewportVisible) progress.snapTo(1f)
            wasViewportVisible = false
            return@LaunchedEffect
        }
        wasViewportVisible = true
        progress.snapTo(0f)
        if (delayMillis > 0) {
            kotlinx.coroutines.delay(delayMillis.toLong())
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = AutovexMotionTokens.CARD_ENTRANCE_MS,
                easing = AutovexDecelEasing
            )
        )
    }
    val p = progress.value.coerceIn(0f, 1f)
    return this.graphicsLayer {
        alpha = 0.28f + 0.72f * p
        val s = 0.982f + 0.018f * p
        scaleX = s
        scaleY = s
        translationY = (1f - p) * 12f
    }
}

/**
 * Entrada de painel em aço escovado com deslocamento, escala e opacidade perceptíveis.
 * Executa uma vez por montagem; o efeito termina em repouso sem animação contínua.
 */
@Composable
fun Modifier.autovexMetallicEntrance(
    isVisible: Boolean = true,
    delayMillis: Int = 0
): Modifier {
    val progress = remember { Animatable(0f) }
    var wasVisible by remember { mutableStateOf(isVisible) }
    LaunchedEffect(isVisible, delayMillis) {
        if (!isVisible) {
            if (wasVisible) progress.snapTo(1f)
            wasVisible = false
            return@LaunchedEffect
        }
        wasVisible = true
        progress.snapTo(0f)
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 780, easing = AutovexDecelEasing)
        )
    }
    val p = progress.value.coerceIn(0f, 1f)
    return graphicsLayer {
        alpha = 0.06f + 0.94f * p
        val scale = 0.92f + 0.08f * p
        scaleX = scale
        scaleY = scale
        translationY = (1f - p) * 38f
    }
}

/**
 * Funções matemáticas puras reutilizadas em gráficos e validadas por testes unitários.
 */
object AutovexChartMath {

    /**
     * Normaliza séries numéricas para [0f..1f] garantindo estabilidade mesmo em séries planas.
     */
    fun normalizeSeries(values: List<Double>): List<Float> {
        if (values.isEmpty()) return emptyList()
        val finite = values.map { if (it.isFinite()) it else 0.0 }
        val minVal = finite.minOrNull() ?: 0.0
        val maxVal = finite.maxOrNull() ?: 0.0
        val range = maxVal - minVal
        return if (range <= 1e-9) {
            List(finite.size) { 0.5f }
        } else {
            finite.map { ((it - minVal) / range).toFloat().coerceIn(0f, 1f) }
        }
    }

    /**
     * Calcula porcentagens de um gráfico de pizza/donut em décimos (ex: 50.0, 50.0)
     * garantindo fechamento exato em 100.0% quando o total positivo > 0.
     */
    fun computeExactPercentShares(values: List<Double>): List<Double> {
        if (values.isEmpty()) return emptyList()
        val sanitized = values.map { if (it.isFinite() && it > 0.0) it else 0.0 }
        val total = sanitized.sum()
        if (total <= 1e-9) return List(values.size) { 0.0 }

        val tenths = sanitized.map { ((it / total) * 1000.0).toInt() }.toMutableList()
        val remainders = sanitized.mapIndexed { idx, v ->
            val exact = (v / total) * 1000.0
            idx to (exact - tenths[idx])
        }.sortedByDescending { it.second }

        var missing = 1000 - tenths.sum()
        var cursor = 0
        while (missing > 0 && remainders.isNotEmpty()) {
            val targetIdx = remainders[cursor % remainders.size].first
            if (sanitized[targetIdx] > 0.0) {
                tenths[targetIdx] += 1
                missing--
            }
            cursor++
            if (cursor > remainders.size * 2) break
        }
        return tenths.map { it / 10.0 }
    }
}
