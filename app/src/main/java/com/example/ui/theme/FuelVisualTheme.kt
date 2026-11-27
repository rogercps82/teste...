package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.domain.model.OpeningFuelVisualTheme

/**
 * Identidade cromática dinâmica seletiva por combustível do AUTOVEX 2.0:
 * - Gasolina comum: #FF7900 (imagem dedicada `img_splash_gasolina`)
 * - Gasolina aditivada: #79502F (marrom seletivo, preservando a mesma família estatística e arte `img_splash_gasolina` com gradação marrom)
 * - Etanol: #35A86B (imagem dedicada `img_splash_etanol`)
 * - Diesel: #3688C9 (imagem dedicada `img_splash_diesel`)
 * - GNV: #20BFCB (imagem dedicada `img_splash_gnv`)
 * - Outros combustíveis: #A879D6 (lilás seletivo sobre `img_splash_autovex_neutral`)
 * - Neutro: #AEB5BA (aço escovado neutro sobre `img_splash_autovex_neutral`)
 */
@Immutable
data class FuelVisualTheme(
    val themeKey: OpeningFuelVisualTheme,
    val canonicalName: String,
    val badgeLabel: String,
    @DrawableRes val imageRes: Int,
    @StringRes val imageCdRes: Int,
    val primary: Color,
    val secondary: Color,
    val highlight: Color,
    val deepAmbient: Color,
    val borderStart: Color,
    val borderMid: Color,
    val borderEnd: Color,
    val liquidTop: Color,
    val liquidMid: Color,
    val liquidBottom: Color,
    val badgeSurface: Color,
    val imageTintOverlay: Color = Color.Transparent
) {
    companion object {
        val Gasolina = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.GASOLINA,
            canonicalName = "Gasolina Comum",
            badgeLabel = "GASOLINA COMUM",
            imageRes = R.drawable.img_splash_gasolina,
            imageCdRes = R.string.smart_opening_hero_cd_gasolina,
            primary = Color(0xFFFF7900),
            secondary = Color(0xFFD65800),
            highlight = Color(0xFFFFC45E),
            deepAmbient = Color(0xFF14100C),
            borderStart = Color(0xFFFFD88E),
            borderMid = Color(0xFFFF8800),
            borderEnd = Color(0xFFC24D00),
            liquidTop = Color(0xFFFFB43B),
            liquidMid = Color(0xFFFF8200),
            liquidBottom = Color(0xFFB34600),
            badgeSurface = Color(0xEB1A130D),
            imageTintOverlay = Color.Transparent
        )

        val GasolinaAditivada = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.GASOLINA,
            canonicalName = "Gasolina Aditivada",
            badgeLabel = "GASOLINA ADITIVADA",
            imageRes = R.drawable.img_splash_gasolina,
            imageCdRes = R.string.smart_opening_hero_cd_gasolina,
            primary = Color(0xFF79502F),
            secondary = Color(0xFF5D3A1E),
            highlight = Color(0xFFD9A375),
            deepAmbient = Color(0xFF14100D),
            borderStart = Color(0xFFE3BA98),
            borderMid = Color(0xFF8C5D38),
            borderEnd = Color(0xFF52321A),
            liquidTop = Color(0xFFC28C60),
            liquidMid = Color(0xFF875A36),
            liquidBottom = Color(0xFF4A2C16),
            badgeSurface = Color(0xEB1C140E),
            imageTintOverlay = Color(0x4A79502F)
        )

        val Etanol = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.ETANOL,
            canonicalName = "Etanol",
            badgeLabel = "ETANOL • BIOCOMBUSTÍVEL",
            imageRes = R.drawable.img_splash_etanol,
            imageCdRes = R.string.smart_opening_hero_cd_etanol,
            primary = Color(0xFF35A86B),
            secondary = Color(0xFF1A874F),
            highlight = Color(0xFF82FFBA),
            deepAmbient = Color(0xFF0C1410),
            borderStart = Color(0xFFA8FFD0),
            borderMid = Color(0xFF22E27C),
            borderEnd = Color(0xFF167342),
            liquidTop = Color(0xFF59F29E),
            liquidMid = Color(0xFF24D677),
            liquidBottom = Color(0xFF136E3E),
            badgeSurface = Color(0xEB0D1B14),
            imageTintOverlay = Color.Transparent
        )

        val Diesel = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.DIESEL,
            canonicalName = "Diesel",
            badgeLabel = "DIESEL • TORQUE & FORÇA",
            imageRes = R.drawable.img_splash_diesel,
            imageCdRes = R.string.smart_opening_hero_cd_diesel,
            primary = Color(0xFF3688C9),
            secondary = Color(0xFF1760B8),
            highlight = Color(0xFF78D0FF),
            deepAmbient = Color(0xFF0B1218),
            borderStart = Color(0xFFA6E0FF),
            borderMid = Color(0xFF1E98FF),
            borderEnd = Color(0xFF145299),
            liquidTop = Color(0xFF54B6FF),
            liquidMid = Color(0xFF1E8EFF),
            liquidBottom = Color(0xFF114B91),
            badgeSurface = Color(0xEB0C151E),
            imageTintOverlay = Color.Transparent
        )

        val Gnv = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.GNV,
            canonicalName = "GNV",
            badgeLabel = "GNV • GÁS NATURAL",
            imageRes = R.drawable.img_splash_gnv,
            imageCdRes = R.string.smart_opening_hero_cd_gnv,
            primary = Color(0xFF20BFCB),
            secondary = Color(0xFF0E939E),
            highlight = Color(0xFF80FAFF),
            deepAmbient = Color(0xFF0A1416),
            borderStart = Color(0xFFADFCFF),
            borderMid = Color(0xFF10DCE8),
            borderEnd = Color(0xFF0D7B85),
            liquidTop = Color(0xFF52F0FA),
            liquidMid = Color(0xFF10D4E0),
            liquidBottom = Color(0xFF0B6D75),
            badgeSurface = Color(0xEB0B1B1D),
            imageTintOverlay = Color(0x1C10DCE8)
        )

        val Outros = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.NEUTRAL,
            canonicalName = "Outros",
            badgeLabel = "OUTRO COMBUSTÍVEL",
            imageRes = R.drawable.img_splash_autovex_neutral,
            imageCdRes = R.string.smart_opening_hero_cd_neutral,
            primary = Color(0xFFA879D6),
            secondary = Color(0xFF7F4DB5),
            highlight = Color(0xFFE3C4FF),
            deepAmbient = Color(0xFF120E17),
            borderStart = Color(0xFFEDD9FF),
            borderMid = Color(0xFFB580EB),
            borderEnd = Color(0xFF6B3E9C),
            liquidTop = Color(0xFFCFAAFA),
            liquidMid = Color(0xFFB07CE8),
            liquidBottom = Color(0xFF5F368A),
            badgeSurface = Color(0xEB17111F),
            imageTintOverlay = Color(0x30B37EEB)
        )

        val Neutral = FuelVisualTheme(
            themeKey = OpeningFuelVisualTheme.NEUTRAL,
            canonicalName = "Combustível",
            badgeLabel = "STANDBY TELEMÉTRICO",
            imageRes = R.drawable.img_splash_autovex_neutral,
            imageCdRes = R.string.smart_opening_hero_cd_neutral,
            primary = Color(0xFFAEB5BA),
            secondary = Color(0xFF7C8791),
            highlight = Color(0xFFE8EEF4),
            deepAmbient = Color(0xFF0D1014),
            borderStart = Color(0xFFF0F5FA),
            borderMid = Color(0xFFB8C1C9),
            borderEnd = Color(0xFF606A75),
            liquidTop = Color(0xFFD8E0E8),
            liquidMid = Color(0xFFB6C0C9),
            liquidBottom = Color(0xFF58626C),
            badgeSurface = Color(0xEB161A20),
            imageTintOverlay = Color.Transparent
        )

        fun fromOpeningTheme(
            theme: OpeningFuelVisualTheme,
            isActive: Boolean = true
        ): FuelVisualTheme = when (theme) {
            OpeningFuelVisualTheme.GASOLINA -> Gasolina
            OpeningFuelVisualTheme.ETANOL -> Etanol
            OpeningFuelVisualTheme.DIESEL -> Diesel
            OpeningFuelVisualTheme.GNV -> Gnv
            OpeningFuelVisualTheme.NEUTRAL -> Neutral.copy(
                badgeLabel = if (isActive) "CICLO MONITORADO" else "STANDBY TELEMÉTRICO"
            )
        }

        fun fromFuelName(fuelName: String?, isActive: Boolean = true): FuelVisualTheme {
            val norm = fuelName?.trim()?.lowercase().orEmpty()
            return when {
                norm.isEmpty() || norm.contains("misto") || norm == "todos" || norm == "neutro" ->
                    fromOpeningTheme(OpeningFuelVisualTheme.NEUTRAL, isActive)
                norm.contains("aditivad") && (norm.contains("gasolina") || norm.startsWith("aditivad")) ->
                    GasolinaAditivada
                norm.contains("gasolina") -> Gasolina
                norm.contains("etanol") || norm.contains("álcool") || norm.contains("alcool") -> Etanol
                norm.contains("diesel") -> Diesel
                norm.contains("gnv") || norm.contains("gás natural") || norm.contains("gas natural") -> Gnv
                else -> Outros.copy(
                    canonicalName = fuelName?.trim()?.takeIf { it.isNotEmpty() } ?: "Outros"
                )
            }
        }
    }
}

/**
 * Paleta animada reativa vinculada ao estado real do combustível.
 * Usa `animateColorAsState` para transições suaves sem estados antigos presos em `remember`.
 */
@Immutable
data class AnimatedFuelVisualTheme(
    val source: FuelVisualTheme,
    val primary: Color,
    val secondary: Color,
    val highlight: Color,
    val deepAmbient: Color,
    val borderStart: Color,
    val borderMid: Color,
    val borderEnd: Color,
    val liquidTop: Color,
    val liquidMid: Color,
    val liquidBottom: Color,
    val badgeSurface: Color,
    val imageTintOverlay: Color = source.imageTintOverlay
)

@Composable
fun rememberAnimatedFuelTheme(
    targetTheme: FuelVisualTheme,
    durationMs: Int = 460
): AnimatedFuelVisualTheme {
    val motionEnabled = LocalMotionEnabled.current
    val spec = if (motionEnabled) {
        tween<Color>(durationMillis = durationMs, easing = FastOutSlowInEasing)
    } else {
        snap()
    }

    val primary by animateColorAsState(targetValue = targetTheme.primary, animationSpec = spec, label = "fuel_primary")
    val secondary by animateColorAsState(targetValue = targetTheme.secondary, animationSpec = spec, label = "fuel_secondary")
    val highlight by animateColorAsState(targetValue = targetTheme.highlight, animationSpec = spec, label = "fuel_highlight")
    val deepAmbient by animateColorAsState(targetValue = targetTheme.deepAmbient, animationSpec = spec, label = "fuel_ambient")
    val borderStart by animateColorAsState(targetValue = targetTheme.borderStart, animationSpec = spec, label = "fuel_b_start")
    val borderMid by animateColorAsState(targetValue = targetTheme.borderMid, animationSpec = spec, label = "fuel_b_mid")
    val borderEnd by animateColorAsState(targetValue = targetTheme.borderEnd, animationSpec = spec, label = "fuel_b_end")
    val liquidTop by animateColorAsState(targetValue = targetTheme.liquidTop, animationSpec = spec, label = "fuel_l_top")
    val liquidMid by animateColorAsState(targetValue = targetTheme.liquidMid, animationSpec = spec, label = "fuel_l_mid")
    val liquidBottom by animateColorAsState(targetValue = targetTheme.liquidBottom, animationSpec = spec, label = "fuel_l_bot")
    val badgeSurface by animateColorAsState(targetValue = targetTheme.badgeSurface, animationSpec = spec, label = "fuel_badge")
    val imageTintOverlay by animateColorAsState(targetValue = targetTheme.imageTintOverlay, animationSpec = spec, label = "fuel_img_tint")

    return AnimatedFuelVisualTheme(
        source = targetTheme,
        primary = primary,
        secondary = secondary,
        highlight = highlight,
        deepAmbient = deepAmbient,
        borderStart = borderStart,
        borderMid = borderMid,
        borderEnd = borderEnd,
        liquidTop = liquidTop,
        liquidMid = liquidMid,
        liquidBottom = liquidBottom,
        badgeSurface = badgeSurface,
        imageTintOverlay = imageTintOverlay
    )
}

fun FuelVisualTheme.toStaticAnimated(): AnimatedFuelVisualTheme = AnimatedFuelVisualTheme(
    source = this,
    primary = primary,
    secondary = secondary,
    highlight = highlight,
    deepAmbient = deepAmbient,
    borderStart = borderStart,
    borderMid = borderMid,
    borderEnd = borderEnd,
    liquidTop = liquidTop,
    liquidMid = liquidMid,
    liquidBottom = liquidBottom,
    badgeSurface = badgeSurface,
    imageTintOverlay = imageTintOverlay
)

/**
 * Fonte única centralizada de identidade cromática seletiva do combustível ativo em toda a árvore Compose.
 * Nas telas financeiras é isolada em [FuelVisualTheme.Neutral] para não herdar cores de combustível.
 */
val LocalFuelVisualTheme = androidx.compose.runtime.compositionLocalOf {
    FuelVisualTheme.Neutral.toStaticAnimated()
}
