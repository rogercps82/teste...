package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Sistema centralizado de tokens visuais INDUSTRIAIS AUTOMOTIVOS (AUTOVEX 2.0):
 * - Fundo geral em fibra de carbono escura com trama diagonal técnica.
 * - Cards e botões em aço escovado tridimensional (alto-relevo pronunciado com espessura física,
 *   sombra projetada inferior/direita e chanfros metálicos claros no topo/esquerda).
 * - Campos numéricos, métricas e entradas em baixo-relevo profundo (cavidade escura opaca com
 *   sombras internas fortes no topo/esquerda e catchlight metálico na base/direita).
 * - Aplicação seletiva das cores de combustível sem tingir a interface inteira.
 * - Exceção semântica preservada para Manutenção Corretiva (fundo vermelho claro + texto vermelho escuro).
 */
object AutovexColors {
    val BackgroundPrimary = ObsidianBlack
    val BackgroundDeep = Color(0xFF080A0D)
    val SurfaceDark = GraphiteDark
    val SurfaceCard = TitaniumCard
    val SurfaceTitanium = Color(0xFF232A34)
    val SurfaceElevated = TitaniumCardElevated
    val SurfaceInset = Color(0xFF0C0F14)

    val BorderBrushed = BrushedMetalBorder
    val BorderSubtle = Color(0xFF424B57)
    val BorderLightMetal = Color(0xFFADB7C2)
    val ChromeHighlight = SteelHighlight

    val OrangePrimary = IndustrialOrange
    val OrangeBright = IndustrialOrangeBright
    val OrangeSoft = Color(0xFFFFC76E)
    val CyanNeon = LiquidCyan
    val CyanSoft = NeonCyanDim
    val VioletAccent = LiquidViolet

    val SuccessGreen = StatusGreen
    val WarningAmber = StatusAmber
    val DangerRed = StatusRed
    val DangerCoral = Color(0xFFFF596F)
    val InfoBlue = ElectricBlue

    // Exceção Semântica Obrigatória: Manutenção Corretiva
    val CorrectiveSurface = CorrectiveBgLightRed
    val CorrectiveSurfaceSoft = CorrectiveBgLightRedSoft
    val CorrectiveBorder = CorrectiveBorderRed
    val CorrectiveText = CorrectiveTextDarkRed
    val CorrectiveSubtext = CorrectiveSubtextDarkRed

    // Hierarquia Global de Textos de Alto Contraste
    val TextPrimary = com.example.ui.theme.TextPrimary
    val TextSecondary = com.example.ui.theme.TextSecondary
    val TextMuted = com.example.ui.theme.TextMuted
    val TextSubtle = com.example.ui.theme.TextSubtle
    val Steel = SteelHighlight
}

/**
 * Tokens estruturais do acabamento metálico industrial 3D (nomes preservados para compatibilidade total).
 */
object AutovexLiquidGlassTokens {
    // Superfície opaca de aço escovado chumbo (ALTO-RELEVO)
    val GlassSurfaceTop = Color(0xFF38424F)            // Topo iluminado de chapa de aço escovado chumbo
    val GlassSurfaceMid = Color(0xFF242B35)            // Núcleo metálico sólido
    val GlassSurfaceBottom = Color(0xFF161B23)         // Base metálica sombreada
    val GlassSurfaceBounce = Color(0xFF2D3542)         // Transição metálica intermediária
    val GlassSurfaceElevatedTop = Color(0xFF404B59)    // Topo elevado de aço escovado chumbo
    val GlassSurfaceElevatedBottom = Color(0xFF1A2029) // Base elevada sólida
    val GlassModalBackdrop = Color(0xF7161B22)         // Superfície opaca de modal industrial

    // Micro-reflexos metálicos controlados (sem aspecto de vidro)
    val CrystalDomeTop = Color(0x24FFFFFF)
    val CrystalDomeMid = Color(0x0EE4EBF2)
    val CrystalDiagonalPrimary = Color(0x14FFFFFF)
    val CrystalDiagonalSecondary = Color(0x0CE2E8F0)
    val CrystalFresnelCyan = Color(0x38AEB5BA)
    val CrystalFresnelViolet = Color(0x1A20262E)

    // Espessura física 3D de placa metálica chanfrada (Alto-relevo)
    val CrystalBevelLedgeDark = Color(0xFF0A0C10)
    val CrystalBevelLedgeCyan = Color(0xFF2E3540)
    val CrystalBevelLedgeWhite = Color(0xFF5A6472)

    // Bordas metálicas usinadas (topo/esquerda brilhantes, base/direita escuras)
    val BorderTopWhite = Color(0xFFE0E6ED)
    val BorderLeftWhite = Color(0xFF9EA9B6)
    val BorderBottomRightWhite = Color(0xFF101318)
    val BorderBottomCyan = Color(0xFF171C22)
    val InnerTopRimWhite = Color(0x99EBF0F6)
    val InnerBottomCyanGlow = Color(0x6606080B)
    val DropShadowAmbient = Color(0xB8000000)

    // Tokens preservados para compatibilidade semântica
    val PrismCrystal = BorderTopWhite
    val PrismIceWhite = BorderLeftWhite
    val PrismCyan = Color(0xFF8C97A4)
    val PrismDeepBlue = Color(0xFF404955)
    val PrismViolet = Color(0xFF262C35)

    // Reflexos metálicos discretos
    val SpecularCoatingStart = CrystalDomeTop
    val SpecularCoatingMid = CrystalDomeMid
    val SpecularDomeTop = CrystalDomeTop
    val SpecularDomeUpperMid = CrystalDomeMid
    val SpecularDomeShelf = Color.Transparent
    val SpecularDomeMid = CrystalDomeMid
    val SpecularSweepPeak = Color(0x24FFFFFF)
    val SpecularSweepEdge = Color(0x10DCE4EC)
    val SpecularSecondaryStreak = Color(0x14AEB5BA)
    val CausticCyan = Color(0x24AEB5BA)
    val CausticViolet = Color(0x141A2028)
    val BottomRefractionBounce = InnerBottomCyanGlow

    // Sombras e extrusão 3D metálica
    val ExtrusionSideTop = Color(0xFF2A313A)
    val ExtrusionSideMid = Color(0xFF1B2027)
    val ExtrusionSideBottom = Color(0xFF0E1116)
    val ExtrusionBottomLeft = Color(0xFF14181E)
    val ExtrusionBottomCenter = Color(0xFF262D36)
    val ExtrusionBottomRight = Color(0xFF0B0D11)
    val AmbientShadowDeep = Color(0xFF000000)

    // Baixo-relevo 3D profundo (cavidades metálicas escuras opacas)
    val InsetBedTop = Color(0xFF070A0E)                // Fundo mais escuro no topo sob sombra interna
    val InsetBedMid = Color(0xFF0C1118)                // Núcleo escuro opaco de máxima legibilidade
    val InsetBedBottom = Color(0xFF121822)             // Base interna levemente iluminada pelo chanfro
    val InsetInnerShadow = Color(0xF5000000)           // Oclusão interna profunda no topo/esquerda
    val InsetCatchlightCrystal = Color(0xFFD6E2EF)     // Quina metálica iluminada na base/direita

    // Botões mecânicos em alto-relevo
    val InactiveCapsuleFill = Color(0xFF343C47)
    val InactiveCapsuleTint = Color(0xFF232931)
    val InactiveCapsuleBorder = Color(0xFF8C97A4)
    val AmberCrystalStart = Color(0xFFFF9838)
    val AmberCrystalEnd = Color(0xFFD66000)
    val AmberCrystalGlow = Color(0x52FF7900)

    // Geometria industrial 3D
    val PanelCornerRadius: Dp = 16.dp
    val CardCornerRadius: Dp = 14.dp
    val InsetCornerRadius: Dp = 10.dp
    val PanelExtrudeX: Dp = 1.5.dp
    val PanelExtrudeY: Dp = 3.2.dp
    val CardExtrudeX: Dp = 1.5.dp
    val CardExtrudeY: Dp = 3.0.dp
    val ButtonExtrudeX: Dp = 1.2.dp
    val ButtonExtrudeY: Dp = 3.2.dp
    val AmbientOrbBlurRadius: Dp = 20.dp
    val ModalSurfaceBlurRadius: Dp = 20.dp
}

/**
 * Tokens preservados redirecionados para aço escovado e fibra de carbono industrial.
 */
object AutovexHybridTokens {
    val TitaniumFrameLight = Color(0xFFD6DEE8)
    val TitaniumFrameMid = Color(0xFF7B8694)
    val TitaniumFrameDark = Color(0xFF171C23)
    val TitaniumCatchlight = SteelHighlight

    val GlassPaneTop = AutovexLiquidGlassTokens.GlassSurfaceTop
    val GlassPaneMid = AutovexLiquidGlassTokens.GlassSurfaceMid
    val GlassPaneBottom = AutovexLiquidGlassTokens.GlassSurfaceBottom
    val GlassSheenHighlight = GlassSpecularWhite
    val GlassInnerRimTop = AutovexLiquidGlassTokens.InnerTopRimWhite
    val GlassInnerRimBottom = AutovexLiquidGlassTokens.InnerBottomCyanGlow

    val CarbonWeaveCellLight = CarbonWeaveLight
    val CarbonWeaveCellMid = Color(0xFF12161C)
    val CarbonWeaveCellDark = CarbonWeaveDark

    val DarkGrayMetalLight = Color(0xFF3B434F)
    val DarkGrayMetalMid = Color(0xFF272D36)
    val DarkGrayMetalDark = Color(0xFF11151B)
    val DarkGrayAccent = com.example.ui.theme.DarkGrayAccent
    val DarkGrayGlow = Color(0xFFAEB5BA)
    val DarkGraySpecular = SteelHighlight

    val AmbientOrange = IndustrialOrange
    val AmbientCyan = LiquidCyan
    val AmbientViolet = LiquidViolet
}

data class FuelColorSpec(
    val canonicalName: String,
    val accent: Color,
    val glow: Color,
    val softFill: Color,
    val tagLabel: String
)

/**
 * Paleta oficial seletiva por combustível do AUTOVEX 2.0:
 * - Gasolina comum: #FF7900
 * - Gasolina aditivada: #79502F (distinção visual marrom, preservando a mesma família estatística)
 * - Etanol: #35A86B
 * - Diesel: #3688C9
 * - GNV: #20BFCB
 * - Outros combustíveis: #A879D6 (lilás)
 * - Neutro: #AEB5BA (aço escovado neutro)
 */
object AutovexFuelPalette {
    val Gasolina = FuelColorSpec(
        canonicalName = "Gasolina Comum",
        accent = Color(0xFFFF7900),
        glow = Color(0xFFFFC35C),
        softFill = Color(0x36FF7900),
        tagLabel = "GASOLINA COMUM"
    )
    val GasolinaComum: FuelColorSpec = Gasolina

    val GasolinaAditivada = FuelColorSpec(
        canonicalName = "Gasolina Aditivada",
        accent = Color(0xFF79502F),
        glow = Color(0xFFD49E72),
        softFill = Color(0x3D79502F),
        tagLabel = "GASOLINA ADITIVADA"
    )

    val Etanol = FuelColorSpec(
        canonicalName = "Etanol",
        accent = Color(0xFF35A86B),
        glow = Color(0xFF7EFFB8),
        softFill = Color(0x3622E27C),
        tagLabel = "ETANOL • BIOCOMBUSTÍVEL"
    )

    val Diesel = FuelColorSpec(
        canonicalName = "Diesel",
        accent = Color(0xFF3688C9),
        glow = Color(0xFF74CCFF),
        softFill = Color(0x361E98FF),
        tagLabel = "DIESEL • TORQUE & FORÇA"
    )

    val Gnv = FuelColorSpec(
        canonicalName = "GNV",
        accent = Color(0xFF20BFCB),
        glow = Color(0xFF7CF7FF),
        softFill = Color(0x3610DCE8),
        tagLabel = "GNV • GÁS NATURAL"
    )

    val Outros = FuelColorSpec(
        canonicalName = "Outros",
        accent = Color(0xFFA879D6),
        glow = Color(0xFFE4C6FF),
        softFill = Color(0x36B37EEB),
        tagLabel = "OUTRO COMBUSTÍVEL"
    )

    val Neutral = FuelColorSpec(
        canonicalName = "Combustível",
        accent = Color(0xFFAEB5BA),
        glow = Color(0xFFE6ECF2),
        softFill = Color(0x2CAEB5BA),
        tagLabel = "TELEMETRIA VEICULAR"
    )

    fun forFuelName(fuelName: String?): FuelColorSpec {
        val norm = fuelName?.trim()?.lowercase().orEmpty()
        return when {
            norm.isEmpty() || norm.contains("misto") || norm == "todos" || norm == "neutro" -> Neutral
            norm.contains("aditivad") && (norm.contains("gasolina") || norm.startsWith("aditivad")) -> GasolinaAditivada
            norm.contains("gasolina") -> Gasolina
            norm.contains("etanol") || norm.contains("álcool") || norm.contains("alcool") -> Etanol
            norm.contains("diesel") -> Diesel
            norm.contains("gnv") || norm.contains("gás natural") || norm.contains("gas natural") -> Gnv
            else -> Outros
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
    val cutSmall: Dp = 10.dp
    val cutMedium: Dp = 14.dp
    val cutLarge: Dp = 16.dp
    val cutHero: Dp = 18.dp
    val cardRounded: Dp = 16.dp
    val pill: Dp = 24.dp
}

object AutovexElevation {
    val hairlineBorder: Dp = 1.2.dp
    val activeBorder: Dp = 1.6.dp
    val subtleGlowAlpha: Float = 0.20f
    val activeGlowAlpha: Float = 0.42f
    val peakGlowAlpha: Float = 0.78f
}

object AutovexGradients {
    fun cardMetal(elevated: Boolean = false): Brush = Brush.verticalGradient(
        if (elevated) {
            listOf(
                AutovexLiquidGlassTokens.GlassSurfaceElevatedTop,
                AutovexLiquidGlassTokens.GlassSurfaceMid,
                AutovexLiquidGlassTokens.GlassSurfaceElevatedBottom
            )
        } else {
            listOf(
                AutovexLiquidGlassTokens.GlassSurfaceTop,
                AutovexLiquidGlassTokens.GlassSurfaceMid,
                AutovexLiquidGlassTokens.GlassSurfaceBottom
            )
        }
    )

    fun smokedGlass(elevated: Boolean = false): Brush = cardMetal(elevated)

    fun brushedTitanium(): Brush = Brush.linearGradient(
        listOf(
            AutovexLiquidGlassTokens.GlassSurfaceTop,
            AutovexLiquidGlassTokens.GlassSurfaceMid,
            AutovexLiquidGlassTokens.GlassSurfaceBottom
        )
    )

    fun prismBorder(accent: Color = Color(0xFFAEB5BA)): Brush = Brush.linearGradient(
        listOf(
            AutovexLiquidGlassTokens.BorderTopWhite,
            AutovexLiquidGlassTokens.BorderLeftWhite,
            accent.copy(alpha = 0.42f),
            AutovexLiquidGlassTokens.BorderBottomRightWhite
        )
    )

    fun insetSurface(): Brush = Brush.verticalGradient(
        listOf(
            AutovexLiquidGlassTokens.InsetBedTop,
            AutovexLiquidGlassTokens.InsetBedMid,
            AutovexLiquidGlassTokens.InsetBedBottom
        )
    )

    fun accentHalo(accent: Color): Brush = Brush.horizontalGradient(
        listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.38f), accent.copy(alpha = 0.14f))
    )
}

object AutovexMotionTokens {
    const val MICRO_PRESS_MS = 140
    const val CHIP_STATE_MS = 240
    const val NAV_TRANSITION_MS = 320
    const val CARD_ENTRANCE_MS = 340
    const val COUNTER_DURATION_MS = 1050
    const val BAR_CHART_DURATION_MS = 1100
    const val DONUT_CHART_DURATION_MS = 1150
    const val LINE_CHART_DURATION_MS = 1200
    const val PANEL_PULSE_MS = 6400
    const val OPENING_PERIMETER_PULSE_MS = 10500
    const val SHIMMER_CYCLE_MS = 2800
}
