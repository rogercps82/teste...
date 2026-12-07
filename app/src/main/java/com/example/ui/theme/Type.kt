package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Sombra óptica sutil e nítida apenas para valores e títulos de destaque sobre vidro cristalino.
 * Sem blur excessivo para evitar aspecto borrado ou pixelado em textos médios e pequenos.
 */
val OpticalTextShadow = Shadow(
    color = Color(0x52000000),
    offset = Offset(0f, 1f),
    blurRadius = 1.0f
)

/**
 * OXANIUM — Painel digital futurista e instrumentação automotiva.
 * FontWeight.Black (900) é mapeado diretamente para ExtraBold (800) para evitar negrito sintético.
 */
val OxaniumFontFamily = FontFamily(
    Font(R.font.oxanium_extralight, FontWeight.ExtraLight),
    Font(R.font.oxanium_regular, FontWeight.Light),
    Font(R.font.oxanium_regular, FontWeight.Normal),
    Font(R.font.oxanium_medium, FontWeight.Medium),
    Font(R.font.oxanium_semibold, FontWeight.SemiBold),
    Font(R.font.oxanium_bold, FontWeight.Bold),
    Font(R.font.oxanium_extrabold, FontWeight.ExtraBold),
    Font(R.font.oxanium_extrabold, FontWeight.Black)
)

/**
 * RAJDHANI — Identidade automotiva esportiva para títulos, cabeçalhos e botões industriais.
 * FontWeight.ExtraBold (800) e FontWeight.Black (900) mapeiam diretamente para Bold (700).
 */
val RajdhaniFontFamily = FontFamily(
    Font(R.font.rajdhani_light, FontWeight.Light),
    Font(R.font.rajdhani_regular, FontWeight.Normal),
    Font(R.font.rajdhani_medium, FontWeight.Medium),
    Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
    Font(R.font.rajdhani_bold, FontWeight.Bold),
    Font(R.font.rajdhani_bold, FontWeight.ExtraBold),
    Font(R.font.rajdhani_bold, FontWeight.Black)
)

/**
 * ORBITRON — Tipografia geométrica automotiva reservada exclusivamente a valores
 * numéricos/tabulares e datas compactas aprovadas (ex.: [AutovexNumericTypography.tabularAmount]).
 * Possui todos os 6 pesos estáticos empacotados (400..900) sem fallback para Roboto.
 */
val OrbitronFontFamily = FontFamily(
    Font(R.font.orbitron_regular, FontWeight.ExtraLight),
    Font(R.font.orbitron_regular, FontWeight.Light),
    Font(R.font.orbitron_regular, FontWeight.Normal),
    Font(R.font.orbitron_medium, FontWeight.Medium),
    Font(R.font.orbitron_semibold, FontWeight.SemiBold),
    Font(R.font.orbitron_bold, FontWeight.Bold),
    Font(R.font.orbitron_extrabold, FontWeight.ExtraBold),
    Font(R.font.orbitron_black, FontWeight.Black)
)

/**
 * INTER — Tipografia de leitura limpa e alta legibilidade em baixas luminosidades para textos
 * informativos, descrições, formulários, rótulos funcionais e cavidades de baixo-relevo.
 * Utiliza os 3 pesos estáticos empacotados (400 Regular, 500 Medium, 600 SemiBold).
 */
val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.ExtraLight),
    Font(R.font.inter_regular, FontWeight.Light),
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_semibold, FontWeight.Bold),
    Font(R.font.inter_semibold, FontWeight.ExtraBold),
    Font(R.font.inter_semibold, FontWeight.Black)
)

/**
 * Hierarquia tipográfica completa do Material 3 (todos os 15 slots cobertos sem fallback para Roboto).
 */
val AutovexTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 33.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.55.sp,
        shadow = OpticalTextShadow
    ),
    displayMedium = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = 0.45.sp,
        shadow = OpticalTextShadow
    ),
    displaySmall = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.35.sp,
        shadow = OpticalTextShadow
    ),
    headlineLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.4.sp,
        shadow = OpticalTextShadow
    ),
    headlineMedium = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.35.sp,
        shadow = OpticalTextShadow
    ),
    headlineSmall = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.3.sp
    ),
    titleLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.35.sp,
        shadow = OpticalTextShadow
    ),
    titleMedium = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.25.sp
    ),
    titleSmall = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.25.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.05.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.05.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.5.sp,
        letterSpacing = 0.05.sp
    ),
    labelLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.5.sp,
        letterSpacing = 0.65.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 17.5.sp,
        letterSpacing = 0.1.sp
    )
)

/**
 * Extensão semântica para tipografia numérica e instrumentação digital sem uso indiscriminado
 * de FontFamily.Monospace.
 */
object AutovexNumericTypography {
    val odometerHero = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 29.sp,
        lineHeight = 33.sp,
        letterSpacing = 1.0.sp,
        shadow = OpticalTextShadow
    )

    val kpiValue = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.45.sp,
        shadow = OpticalTextShadow
    )

    val autonomyValue = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.5.sp,
        shadow = OpticalTextShadow
    )

    val tabularAmount = TextStyle(
        fontFamily = OrbitronFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp,
        fontFeatureSettings = "tnum"
    )

    val plateCode = TextStyle(
        fontFamily = OxaniumFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 17.sp,
        letterSpacing = 1.6.sp
    )
}

/**
 * Tipografia dedicada a textos informativos, rótulos, mensagens e formulários dentro de
 * cavidades de baixo-relevo (Inter 400 / 500 / 600), garantindo leitura confortável e alto
 * contraste sem alterar números/datas (Oxanium/Orbitron) nem títulos/botões (Rajdhani).
 */
object AutovexCavityTypography {
    /** Inter Regular 400: textos descritivos, orientações e informações secundárias. */
    val infoSecondary = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.5.sp,
        letterSpacing = 0.1.sp
    )

    /** Inter Medium 500: informações principais, textos de campos e conteúdo ativo. */
    val infoPrimary = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    )

    /** Inter SemiBold 600: rótulos internos, informações importantes e pequenos destaques. */
    val infoLabel = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 17.5.sp,
        letterSpacing = 0.15.sp
    )
}
