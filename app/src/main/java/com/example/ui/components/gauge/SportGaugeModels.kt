package com.example.ui.components.gauge

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.roundToInt

/**
 * Constantes geométricas e de escala oficiais do Sport Premium 3D Consumption Gauge (0 a 30 km/L).
 *
 * Distribuição angular simétrica de 270°:
 * - 0 km/L  -> 135° (inferior esquerdo)
 * - 5 km/L  -> 180° (9h)
 * - 10 km/L -> 225° (10h30)
 * - 15 km/L -> 270° (12h — topo central exato)
 * - 20 km/L -> 315° (1h30)
 * - 25 km/L -> 360° (3h)
 * - 30 km/L -> 405° / 45° (inferior direito)
 */
object SportGaugeConstants {
    const val MIN_KML: Double = 0.0
    const val MAX_KML: Double = 30.0
    const val MAJOR_STEP_KML: Int = 5
    const val START_ANGLE_DEG: Float = 135f
    const val SWEEP_ANGLE_DEG: Float = 270f

    const val DEFAULT_ENTER_VISIBILITY_THRESHOLD: Float = 0.25f
    const val DEFAULT_EXIT_VISIBILITY_THRESHOLD: Float = 0.01f

    // Temporizações oficiais Sport Hybrid Performance (Electronic Startup ~2.200 ms + Varredura Suave)
    const val STARTUP_INTERNAL_LIGHT_MS: Int = 900
    const val STARTUP_HUD_DELAY_MS: Long = 220L
    const val STARTUP_HUD_DURATION_MS: Int = 820
    const val STARTUP_PULSE_DELAY_MS: Long = 420L
    const val STARTUP_PULSE_DURATION_MS: Int = 1280
    const val STARTUP_SCALE_DELAY_MS: Long = 680L
    const val STARTUP_SCALE_DURATION_MS: Int = 1120
    const val STARTUP_DISPLAY_DELAY_MS: Long = 1250L
    const val STARTUP_DISPLAY_DURATION_MS: Int = 750
    const val STARTUP_POST_SETTLE_MS: Long = 200L
    const val STARTUP_TOTAL_DURATION_MS: Long = 2200L

    const val SWEEP_TO_MAX_DURATION_MS: Int = 2200
    const val APEX_HOLD_DURATION_MS: Long = 120L
    const val RETURN_TO_ZERO_DURATION_MS: Int = 2800
    const val ZERO_PAUSE_DURATION_MS: Long = 350L
    const val FINAL_RISE_DURATION_MS: Int = 1600
}

/**
 * Classificação oficial de consumo dos 4 marcadores LED internos do visor central.
 * Limites estritamente definidos sem sobreposição:
 * - 0 a 5 km/L          -> Consumo elevado (Vermelho)
 * - Acima de 5 até 10   -> Consumo médio   (Laranja)
 * - Acima de 10 até 15  -> Consumo normal  (Verde)
 * - Acima de 15 até 30+ -> Ótimo consumo   (Azul)
 */
@Immutable
enum class ConsumptionClassificationBand(
    val label: String,
    val shortLabel: String,
    val primaryColor: Color,
    val glowColor: Color
) {
    HIGH_CONSUMPTION(
        label = "Consumo elevado",
        shortLabel = "ELEVADO",
        primaryColor = Color(0xFFE53935),
        glowColor = Color(0xFFFF6B6B)
    ),
    MEDIUM_CONSUMPTION(
        label = "Consumo médio",
        shortLabel = "MÉDIO",
        primaryColor = Color(0xFFFB8C00),
        glowColor = Color(0xFFFFB74D)
    ),
    NORMAL_CONSUMPTION(
        label = "Consumo normal",
        shortLabel = "NORMAL",
        primaryColor = Color(0xFF2EAD65),
        glowColor = Color(0xFF69F0AE)
    ),
    OPTIMAL_CONSUMPTION(
        label = "Ótimo consumo",
        shortLabel = "ÓTIMO",
        primaryColor = Color(0xFF1E90FF),
        glowColor = Color(0xFF64D2FF)
    ),
    NO_MEASUREMENT(
        label = "Sem medição",
        shortLabel = "STANDBY",
        primaryColor = Color(0xFF3E4A59),
        glowColor = Color(0xFF64748B)
    )
}

/**
 * Matemática pura do instrumento: garante correspondência absoluta entre valor digital,
 * ângulo do ponteiro, marcações da escala e classificação dos 4 marcadores.
 */
object SportGaugeMath {

    /**
     * Arredonda para décimos (0,1 km/L) garantindo que valor digital e ângulo do ponteiro
     * partam exatamente do mesmo número final.
     */
    fun roundToTenths(kmPerLiter: Double): Double {
        if (!kmPerLiter.isFinite() || kmPerLiter < 0.0) return 0.0
        return (kmPerLiter * 10.0).roundToInt() / 10.0
    }

    /**
     * Restringe o valor à escala visual obrigatória de 0 a 30 km/L.
     */
    fun clampToScale(kmPerLiter: Double): Double {
        if (!kmPerLiter.isFinite()) return SportGaugeConstants.MIN_KML
        return kmPerLiter.coerceIn(SportGaugeConstants.MIN_KML, SportGaugeConstants.MAX_KML)
    }

    /**
     * Converte km/L em fração normalizada [0f..1f] sobre a escala 0..30 km/L.
     */
    fun valueToFraction(kmPerLiter: Double): Float {
        val clamped = clampToScale(kmPerLiter)
        return (clamped / SportGaugeConstants.MAX_KML).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Converte km/L no ângulo exato em graus no Canvas (135° em 0 km/L .. 405° em 30 km/L).
     */
    fun valueToAngleDeg(kmPerLiter: Double): Float {
        return SportGaugeConstants.START_ANGLE_DEG +
            SportGaugeConstants.SWEEP_ANGLE_DEG * valueToFraction(kmPerLiter)
    }

    /**
     * Classifica o consumo em uma das quatro faixas obrigatórias sem sobreposição.
     * Retorna [ConsumptionClassificationBand.NO_MEASUREMENT] quando não há medição válida.
     */
    fun classifyConsumption(kmPerLiter: Double?): ConsumptionClassificationBand {
        if (kmPerLiter == null || !kmPerLiter.isFinite() || kmPerLiter < 0.0) {
            return ConsumptionClassificationBand.NO_MEASUREMENT
        }
        val rounded = roundToTenths(kmPerLiter)
        return when {
            rounded <= 5.0 -> ConsumptionClassificationBand.HIGH_CONSUMPTION
            rounded <= 10.0 -> ConsumptionClassificationBand.MEDIUM_CONSUMPTION
            rounded <= 15.0 -> ConsumptionClassificationBand.NORMAL_CONSUMPTION
            else -> ConsumptionClassificationBand.OPTIMAL_CONSUMPTION
        }
    }

    /**
     * Lista fixa dos marcos numéricos principais (0, 5, 10, 15, 20, 25, 30).
     */
    val majorScaleValues: List<Int> = listOf(0, 5, 10, 15, 20, 25, 30)
}

/**
 * Máquina de estados pura de visibilidade por rolagem vertical com histerese.
 *
 * Regras:
 * - Entra em estado visível quando [visibleFraction] >= [enterThreshold] (tanto vindo de cima quanto de baixo).
 * - Permanece visível durante pequenos ajustes de rolagem enquanto [visibleFraction] > [exitThreshold],
 *   evitando reinicializações repetitivas.
 * - Sai do estado visível apenas quando deixa completamente a área visível ([visibleFraction] <= [exitThreshold]),
 *   armando o instrumento para executar novamente a animação na próxima entrada.
 */
object ScrollVisibilityHysteresis {

    fun computeVisibleFraction(
        itemTopInScrollPx: Float,
        itemHeightPx: Float,
        scrollOffsetPx: Float,
        viewportHeightPx: Float
    ): Float {
        if (itemHeightPx <= 0f || viewportHeightPx <= 0f) return 0f
        val itemBottom = itemTopInScrollPx + itemHeightPx
        val viewportTop = scrollOffsetPx
        val viewportBottom = scrollOffsetPx + viewportHeightPx
        val intersectionTop = maxOf(itemTopInScrollPx, viewportTop)
        val intersectionBottom = minOf(itemBottom, viewportBottom)
        val visibleHeight = (intersectionBottom - intersectionTop).coerceAtLeast(0f)
        return (visibleHeight / itemHeightPx).coerceIn(0f, 1f)
    }

    fun nextVisibilityState(
        wasVisible: Boolean,
        visibleFraction: Float,
        enterThreshold: Float = SportGaugeConstants.DEFAULT_ENTER_VISIBILITY_THRESHOLD,
        exitThreshold: Float = SportGaugeConstants.DEFAULT_EXIT_VISIBILITY_THRESHOLD
    ): Boolean {
        val clamped = visibleFraction.coerceIn(0f, 1f)
        return if (!wasVisible) {
            clamped >= enterThreshold
        } else {
            clamped > exitThreshold
        }
    }
}

/**
 * Especificação de iluminação ambiente sutil do velocímetro conforme o combustível ativo.
 */
@Immutable
data class FuelGaugeLightingSpec(
    val ambientColor: Color,
    val rimHighlightColor: Color,
    val intensityMultiplier: Float
)

/**
 * Paleta híbrida digital (Sport Hybrid Performance) unificando a assinatura tecnológica azul-ciano
 * com a classificação real de consumo (Vermelho / Laranja / Verde / Azul) e reflexos metálicos sutis.
 */
@Immutable
data class SportHybridLightingPalette(
    val techCyanCore: Color,
    val techCyanBright: Color,
    val arcStartColor: Color,
    val arcEndColor: Color,
    val arcCrestHighlight: Color,
    val metallicReflectionColor: Color,
    val intensity: Float
)

/**
 * Hierarquia visual das marcações da escala 0..30 km/L para diferenciação nítida em alto-relevo 3D.
 */
enum class ScaleTickTier {
    MAJOR,
    UNIT,
    HALF_UNIT
}

/**
 * Especificação geométrica do alto-relevo 3D metálico das marcações da escala:
 * face em aço escovado prata + laterais chanfradas metálicas + sulco de separação + sombra complementar + reflexo superior-esquerdo.
 */
@Immutable
data class ScaleTickReliefSpec(
    val bodyWidthDp: Float,
    val bevelDepthDp: Float,
    val grooveWidthDp: Float,
    val highlightWidthDp: Float,
    val shadowWidthDp: Float,
    val shadowOffsetXDp: Float,
    val shadowOffsetYDp: Float,
    val highlightOffsetXDp: Float,
    val highlightOffsetYDp: Float
)

/**
 * Estado calculado do pulso circular de ignição azul-ciano no aro interno durante o Electronic Startup.
 * Inativo (alpha = 0) fora do intervalo (0..1), garantindo ausência de animação contínua após a partida.
 */
@Immutable
data class IgnitionPulseState(
    val isActive: Boolean,
    val headAngleDeg: Float,
    val trailSweepDeg: Float,
    val alpha: Float
)

/**
 * Helpers puros de iluminação híbrida, pulso de ignição, ambiente por combustível, alto-relevo da escala e direção de sombra do ponteiro.
 */
object SportGaugeLighting {

    val HybridCyanCore = Color(0xFF00C8FF)
    val HybridCyanBright = Color(0xFF88ECFF)

    /**
     * Resolve a especificação de alto-relevo 3D usinado para cada nível da escala (0 a 30 km/L),
     * entregando peças metálicas claramente elevadas com chanfros definidos e sulco de separação sem virar blocos grosseiros.
     */
    fun resolveScaleTickRelief(tier: ScaleTickTier): ScaleTickReliefSpec = when (tier) {
        ScaleTickTier.MAJOR -> ScaleTickReliefSpec(
            bodyWidthDp = 3.25f,
            bevelDepthDp = 1.12f,
            grooveWidthDp = 4.25f,
            highlightWidthDp = 1.10f,
            shadowWidthDp = 3.65f,
            shadowOffsetXDp = 1.95f,
            shadowOffsetYDp = 2.30f,
            highlightOffsetXDp = -0.66f,
            highlightOffsetYDp = -0.76f
        )
        ScaleTickTier.UNIT -> ScaleTickReliefSpec(
            bodyWidthDp = 2.05f,
            bevelDepthDp = 0.76f,
            grooveWidthDp = 2.85f,
            highlightWidthDp = 0.72f,
            shadowWidthDp = 2.35f,
            shadowOffsetXDp = 1.38f,
            shadowOffsetYDp = 1.62f,
            highlightOffsetXDp = -0.45f,
            highlightOffsetYDp = -0.52f
        )
        ScaleTickTier.HALF_UNIT -> ScaleTickReliefSpec(
            bodyWidthDp = 1.30f,
            bevelDepthDp = 0.48f,
            grooveWidthDp = 1.95f,
            highlightWidthDp = 0.48f,
            shadowWidthDp = 1.52f,
            shadowOffsetXDp = 0.94f,
            shadowOffsetYDp = 1.10f,
            highlightOffsetXDp = -0.30f,
            highlightOffsetYDp = -0.36f
        )
    }

    /**
     * Resolve posição angular, cauda e intensidade controlada do pulso azul-ciano de ignição.
     * Percorre 360° uma única vez com entrada e saída progressivas e zera completamente em 0 e 1.
     */
    fun resolveIgnitionPulse(progress: Float): IgnitionPulseState {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f || p >= 0.999f) {
            return IgnitionPulseState(
                isActive = false,
                headAngleDeg = SportGaugeConstants.START_ANGLE_DEG,
                trailSweepDeg = 0f,
                alpha = 0f
            )
        }
        val fadeIn = (p / 0.16f).coerceIn(0f, 1f)
        val fadeOut = ((1f - p) / 0.22f).coerceIn(0f, 1f)
        val envelope = (fadeIn * fadeOut).coerceIn(0f, 1f)
        return IgnitionPulseState(
            isActive = envelope > 0.01f,
            headAngleDeg = SportGaugeConstants.START_ANGLE_DEG + p * 360f,
            trailSweepDeg = 54f + 26f * envelope,
            alpha = envelope
        )
    }

    /**
     * Resolve a iluminação dinâmica Sport Hybrid Performance:
     * - Durante varredura diagnóstica (0 -> 30 -> 0) ou standby sem medição: assinatura tecnológica azul-ciano pura.
     * - Durante a subida sincronizada e estado final: integra azul-ciano tecnológico com a cor da
     *   classificação real de consumo (0–5 Vermelho, >5–10 Laranja, >10–15 Verde, >15–30 Azul).
     */
    fun resolveHybridLighting(
        classificationPrimary: Color,
        classificationGlow: Color,
        isDiagnosticSweep: Boolean,
        hasActiveMeasurement: Boolean
    ): SportHybridLightingPalette {
        if (!hasActiveMeasurement) {
            return SportHybridLightingPalette(
                techCyanCore = HybridCyanCore,
                techCyanBright = HybridCyanBright,
                arcStartColor = HybridCyanCore,
                arcEndColor = HybridCyanCore,
                arcCrestHighlight = HybridCyanBright,
                metallicReflectionColor = HybridCyanCore,
                intensity = 0.42f
            )
        }
        if (isDiagnosticSweep) {
            return SportHybridLightingPalette(
                techCyanCore = HybridCyanCore,
                techCyanBright = HybridCyanBright,
                arcStartColor = HybridCyanCore,
                arcEndColor = HybridCyanBright,
                arcCrestHighlight = Color(0xFFD8F9FF),
                metallicReflectionColor = HybridCyanCore,
                intensity = 0.88f
            )
        }
        val hybridOrigin = lerp(HybridCyanCore, classificationPrimary, 0.32f)
        val metallicTint = lerp(HybridCyanCore, classificationGlow, 0.56f)
        return SportHybridLightingPalette(
            techCyanCore = HybridCyanCore,
            techCyanBright = HybridCyanBright,
            arcStartColor = hybridOrigin,
            arcEndColor = classificationPrimary,
            arcCrestHighlight = classificationGlow,
            metallicReflectionColor = metallicTint,
            intensity = 1.0f
        )
    }

    /**
     * Resolve uma paleta de iluminação ambiente sutil para o velocímetro de acordo com o combustível,
     * preservando contraste sobre grafite escuro (elevando suavemente tons muito escuros como
     * Gasolina Aditivada sem perder a identidade cromática do combustível).
     */
    fun resolveFuelLighting(
        primary: Color,
        highlight: Color,
        isNeutralStandby: Boolean
    ): FuelGaugeLightingSpec {
        if (isNeutralStandby) {
            return FuelGaugeLightingSpec(
                ambientColor = primary,
                rimHighlightColor = highlight,
                intensityMultiplier = 0.45f
            )
        }
        val liftedAmbient = if (primary.luminance() < 0.20f) {
            lerp(primary, highlight, 0.38f)
        } else {
            primary
        }
        val rimHighlight = lerp(liftedAmbient, highlight, 0.65f)
        return FuelGaugeLightingSpec(
            ambientColor = liftedAmbient,
            rimHighlightColor = rimHighlight,
            intensityMultiplier = 1.0f
        )
    }

    /**
     * Calcula o deslocamento vetorial da sombra do ponteiro sempre projetada para o lado direito
     * (+X positivo em qualquer ângulo da escala 0..30 km/L), mantendo continuidade suave sem saltos.
     */
    fun rightSideShadowOffset(
        baseOffsetXPx: Float,
        baseOffsetYPx: Float
    ): Offset = Offset(
        x = kotlin.math.abs(baseOffsetXPx),
        y = baseOffsetYPx
    )
}
