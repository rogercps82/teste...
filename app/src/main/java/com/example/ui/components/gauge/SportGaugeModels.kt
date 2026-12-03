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
 * espessura elegante preservada + sombra projetada sutil/nítida + iluminação direcional na borda superior.
 */
@Immutable
data class ScaleTickReliefSpec(
    val bodyWidthDp: Float,
    val highlightWidthDp: Float,
    val shadowWidthDp: Float,
    val shadowOffsetXDp: Float,
    val shadowOffsetYDp: Float,
    val highlightOffsetXDp: Float,
    val highlightOffsetYDp: Float
)

/**
 * Helpers puros de iluminação híbrida, ambiente por combustível, alto-relevo da escala e direção de sombra do ponteiro.
 */
object SportGaugeLighting {

    val HybridCyanCore = Color(0xFF00C8FF)
    val HybridCyanBright = Color(0xFF88ECFF)

    /**
     * Resolve a especificação de alto-relevo 3D para cada nível de marcação da escala (0 a 30 km/L),
     * mantendo espessuras elegantes e diferenciando claramente marcos principais, unitários e subdivisões.
     */
    fun resolveScaleTickRelief(tier: ScaleTickTier): ScaleTickReliefSpec = when (tier) {
        ScaleTickTier.MAJOR -> ScaleTickReliefSpec(
            bodyWidthDp = 2.45f,
            highlightWidthDp = 0.85f,
            shadowWidthDp = 2.70f,
            shadowOffsetXDp = 1.35f,
            shadowOffsetYDp = 1.60f,
            highlightOffsetXDp = -0.48f,
            highlightOffsetYDp = -0.56f
        )
        ScaleTickTier.UNIT -> ScaleTickReliefSpec(
            bodyWidthDp = 1.50f,
            highlightWidthDp = 0.56f,
            shadowWidthDp = 1.72f,
            shadowOffsetXDp = 0.96f,
            shadowOffsetYDp = 1.15f,
            highlightOffsetXDp = -0.34f,
            highlightOffsetYDp = -0.40f
        )
        ScaleTickTier.HALF_UNIT -> ScaleTickReliefSpec(
            bodyWidthDp = 0.95f,
            highlightWidthDp = 0.40f,
            shadowWidthDp = 1.12f,
            shadowOffsetXDp = 0.66f,
            shadowOffsetYDp = 0.80f,
            highlightOffsetXDp = -0.24f,
            highlightOffsetYDp = -0.28f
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
