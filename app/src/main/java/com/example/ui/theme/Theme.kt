package com.example.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class VehicleThemeColor(
    val id: String,
    val label: String,
    val primaryColor: Color,
    val glowColor: Color,
    val lightGlow: Color,
    val darkShade: Color
) {
    ORANGE(
        id = "ORANGE",
        label = "Laranja",
        primaryColor = Color(0xFFFF7D00),
        glowColor = Color(0xFFFFAE42),
        lightGlow = Color(0xFFFFD88E),
        darkShade = Color(0xFF9C4300)
    ),
    YELLOW(
        id = "YELLOW",
        label = "Amarelo",
        primaryColor = Color(0xFFFFB81C),
        glowColor = Color(0xFFFFD15C),
        lightGlow = Color(0xFFFFE9A8),
        darkShade = Color(0xFF9E6A00)
    ),
    GREEN(
        id = "GREEN",
        label = "Verde",
        primaryColor = Color(0xFF22E27C),
        glowColor = Color(0xFF63F2A3),
        lightGlow = Color(0xFFA8FFD0),
        darkShade = Color(0xFF147843)
    ),
    RED(
        id = "RED",
        label = "Vermelho",
        primaryColor = Color(0xFFFF2448),
        glowColor = Color(0xFFFF5C77),
        lightGlow = Color(0xFFFF9EAD),
        darkShade = Color(0xFF940820)
    ),
    PURPLE(
        id = "PURPLE",
        label = "Roxo",
        primaryColor = Color(0xFFD926FF),
        glowColor = Color(0xFFE66BFF),
        lightGlow = Color(0xFFF2B3FF),
        darkShade = Color(0xFF620080)
    ),
    BLUE(
        id = "BLUE",
        label = "Azul",
        primaryColor = Color(0xFF169EFF),
        glowColor = Color(0xFF5CBFFF),
        lightGlow = Color(0xFFA3DEFF),
        darkShade = Color(0xFF0A4D8C)
    );

    companion object {
        fun fromId(id: String?): VehicleThemeColor {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ORANGE
        }
    }
}

val LocalVehicleThemeColor = staticCompositionLocalOf { VehicleThemeColor.ORANGE }
val LocalMotionEnabled = staticCompositionLocalOf { true }
val LocalCardBorderAnimationEnabled = staticCompositionLocalOf { false }

private fun isSystemAnimatorEnabled(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        ) > 0f
    }.getOrDefault(true)
}

private val AutovexDarkColorScheme = darkColorScheme(
    primary = IndustrialOrange,
    onPrimary = TitaniumWhite,
    primaryContainer = IndustrialOrangeGlow,
    onPrimaryContainer = TitaniumWhite,

    secondary = LiquidCyan,
    onSecondary = TitaniumWhite,
    secondaryContainer = NeonCyanGlow,
    onSecondaryContainer = TitaniumWhite,

    tertiary = LiquidViolet,
    onTertiary = TitaniumWhite,
    tertiaryContainer = LiquidVioletDeep,
    onTertiaryContainer = TitaniumWhite,

    background = ObsidianBlack,
    onBackground = TextPrimary,

    surface = GraphiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = TitaniumCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = GraphiteDark,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = TitaniumCard,
    surfaceContainerHighest = TitaniumCardElevated,

    outline = BrushedMetalBorder,
    outlineVariant = BrushedMetalLight
)

@Composable
fun AutovexTheme(
    accentColor: VehicleThemeColor = VehicleThemeColor.ORANGE,
    motionEnabledOverride: Boolean? = null,
    cardBorderAnimationEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val motionEnabled = motionEnabledOverride ?: remember(context) { isSystemAnimatorEnabled(context) }

    val dynamicColorScheme = AutovexDarkColorScheme.copy(
        primary = accentColor.primaryColor,
        primaryContainer = accentColor.glowColor
    )

    CompositionLocalProvider(
        LocalVehicleThemeColor provides accentColor,
        LocalMotionEnabled provides motionEnabled,
        LocalCardBorderAnimationEnabled provides cardBorderAnimationEnabled
    ) {
        MaterialTheme(
            colorScheme = dynamicColorScheme,
            typography = AutovexTypography,
            content = content
        )
    }
}
