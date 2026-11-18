package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sistema centralizado de tokens visuais Esportivo Premium — AUTOVEX 2.0.
 * Unifica paleta automotiva escura, cores dinâmicas por combustível, gradientes,
 * espaçamentos em grid de 8dp, raios/chanfros, elevação e tokens de movimento.
 */
object AutovexColors {
    val BackgroundPrimary = Color(0xFF07090C)
    val BackgroundDeep = Color(0xFF090B0E)
    val SurfaceDark = Color(0xFF101317)
    val SurfaceCard = Color(0xFF161A20)
    val SurfaceTitanium = Color(0xFF1D222A)
    val SurfaceElevated = Color(0xFF242A34)
    val SurfaceInset = Color(0xFF10151E)

    val BorderBrushed = Color(0xFF3F4A5B)
    val BorderSubtle = Color(0xFF283444)
    val BorderLightMetal = Color(0xFF2F3744)
    val ChromeHighlight = Color(0xFFA5B7CD)

    val OrangePrimary = IndustrialOrange
    val OrangeBright = IndustrialOrangeBright
    val OrangeSoft = Color(0xFFFF9900)
    val CyanNeon = NeonCyan
    val CyanSoft = NeonCyanDim

    val SuccessGreen = Color(0xFF00E676)
    val WarningAmber = Color(0xFFFFB300)
    val DangerRed = Color(0xFFFF3344)
    val DangerCoral = Color(0xFFFF5252)
    val InfoBlue = Color(0xFF00B0FF)

    val TextPrimary = com.example.ui.theme.TextPrimary
    val TextSecondary = com.example.ui.theme.TextSecondary
    val TextMuted = com.example.ui.theme.TextMuted
    val Steel = SteelHighlight
}

data class FuelColorSpec(
    val canonicalName: String,
    val accent: Color,
    val glow: Color,
    val softFill: Color,
    val tagLabel: String
)

/**
 * Paleta dinâmica semântica por combustível do AUTOVEX 2.0:
 * - Etanol: Verde esmeralda (#00E676)
 * - Gasolina: Âmbar / Laranja (#FF8800)
 * - Diesel: Azul cobalto / Gelo (#00B0FF)
 * - GNV: Ciano elétrico (#00E5FF)
 * - Outros / Misto: Prata / Laranja industrial
 */
object AutovexFuelPalette {
    val Etanol = FuelColorSpec(
        canonicalName = "Etanol",
        accent = Color(0xFF00E676),
        glow = Color(0xFF69F0AE),
        softFill = Color(0x2800E676),
        tagLabel = "ETANOL • BIOCOMBUSTÍVEL"
    )
    val Gasolina = FuelColorSpec(
        canonicalName = "Gasolina",
        accent = Color(0xFFFF8800),
        glow = Color(0xFFFFB74D),
        softFill = Color(0x28FF8800),
        tagLabel = "GASOLINA • ALTA ENERGIA"
    )
    val Diesel = FuelColorSpec(
        canonicalName = "Diesel",
        accent = Color(0xFF00B0FF),
        glow = Color(0xFF80D8FF),
        softFill = Color(0x2800B0FF),
        tagLabel = "DIESEL • TORQUE & FORÇA"
    )
    val Gnv = FuelColorSpec(
        canonicalName = "GNV",
        accent = Color(0xFF00E5FF),
        glow = Color(0xFF84FFFF),
        softFill = Color(0x2800E5FF),
        tagLabel = "GNV • GÁS NATURAL"
    )
    val Neutral = FuelColorSpec(
        canonicalName = "Combustível",
        accent = Color(0xFFFF6600),
        glow = Color(0xFFFF9E40),
        softFill = Color(0x28FF6600),
        tagLabel = "TELEMETRIA VEICULAR"
    )

    fun forFuelName(fuelName: String?): FuelColorSpec {
        val norm = fuelName?.trim()?.lowercase().orEmpty()
        return when {
            norm.contains("etanol") || norm.contains("álcool") || norm.contains("alcool") -> Etanol
            norm.contains("gasolina") -> Gasolina
            norm.contains("diesel") -> Diesel
            norm.contains("gnv") || norm.contains("gás") || norm.contains("gas natural") -> Gnv
            else -> Neutral
        }
    }
}

object AutovexSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val minTouchTarget: Dp = 48.dp
}

object AutovexRadii {
    val cutSmall: Dp = 6.dp
    val cutMedium: Dp = 10.dp
    val cutLarge: Dp = 14.dp
    val cutHero: Dp = 16.dp
    val cardRounded: Dp = 14.dp
    val pill: Dp = 20.dp
}

object AutovexElevation {
    val hairlineBorder: Dp = 1.dp
    val activeBorder: Dp = 1.5.dp
    val subtleGlowAlpha: Float = 0.22f
    val activeGlowAlpha: Float = 0.45f
    val peakGlowAlpha: Float = 0.85f
}

object AutovexGradients {
    fun cardMetal(elevated: Boolean = false): Brush = Brush.verticalGradient(
        if (elevated) {
            listOf(AutovexColors.SurfaceElevated, AutovexColors.SurfaceTitanium)
        } else {
            listOf(AutovexColors.SurfaceCard, AutovexColors.SurfaceDark)
        }
    )

    fun insetSurface(): Brush = Brush.verticalGradient(
        listOf(Color(0xFF131922), Color(0xFF0C1016))
    )

    fun accentHalo(accent: Color): Brush = Brush.horizontalGradient(
        listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.34f), accent.copy(alpha = 0.14f))
    )
}

object AutovexMotionTokens {
    const val MICRO_PRESS_MS = 200
    const val CHIP_STATE_MS = 320
    const val NAV_TRANSITION_MS = 600
    const val CARD_ENTRANCE_MS = 750
    const val COUNTER_DURATION_MS = 2500
    const val BAR_CHART_DURATION_MS = 2800
    const val DONUT_CHART_DURATION_MS = 3000
    const val LINE_CHART_DURATION_MS = 3200
    const val PANEL_PULSE_MS = 7000
    const val OPENING_PERIMETER_PULSE_MS = 12000
    const val SHIMMER_CYCLE_MS = 3500
}
