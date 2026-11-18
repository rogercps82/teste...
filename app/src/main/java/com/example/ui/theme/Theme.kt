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
        primaryColor = Color(0xFFFF6600),
        glowColor = Color(0xFFFF8800),
        lightGlow = Color(0xFFFFDD44),
        darkShade = Color(0xFF882200)
    ),
    YELLOW(
        id = "YELLOW",
        label = "Amarelo",
        primaryColor = Color(0xFFFFD600),
        glowColor = Color(0xFFFFEA00),
        lightGlow = Color(0xFFFFFF77),
        darkShade = Color(0xFF886600)
    ),
    GREEN(
        id = "GREEN",
        label = "Verde",
        primaryColor = Color(0xFF00E676),
        glowColor = Color(0xFF69F0AE),
        lightGlow = Color(0xFFB9F6CA),
        darkShade = Color(0xFF006622)
    ),
    RED(
        id = "RED",
        label = "Vermelho",
        primaryColor = Color(0xFFFF1744),
        glowColor = Color(0xFFFF5252),
        lightGlow = Color(0xFFFF8A80),
        darkShade = Color(0xFF880011)
    ),
    PURPLE(
        id = "PURPLE",
        label = "Roxo",
        primaryColor = Color(0xFFD500F9),
        glowColor = Color(0xFFE040FB),
        lightGlow = Color(0xFFEA80FC),
        darkShade = Color(0xFF550066)
    ),
    BLUE(
        id = "BLUE",
        label = "Azul",
        primaryColor = Color(0xFF00B0FF),
        glowColor = Color(0xFF40C4FF),
        lightGlow = Color(0xFF80D8FF),
        darkShade = Color(0xFF004488)
    );

    companion object {
        fun fromId(id: String?): VehicleThemeColor {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ORANGE
        }
    }
}

val LocalVehicleThemeColor = staticCompositionLocalOf { VehicleThemeColor.ORANGE }
val LocalMotionEnabled = staticCompositionLocalOf { true }
val LocalCardBorderAnimationEnabled = staticCompositionLocalOf { true }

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
    onPrimary = ObsidianBlack,
    primaryContainer = IndustrialOrangeGlow,
    onPrimaryContainer = IndustrialOrangeBright,

    secondary = NeonCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = NeonCyanGlow,
    onSecondaryContainer = NeonCyanBright,

    tertiary = SteelHighlight,
    onTertiary = ObsidianBlack,

    background = ObsidianBlack,
    onBackground = TextPrimary,

    surface = GraphiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = TitaniumCard,
    onSurfaceVariant = TextSecondary,

    outline = BrushedMetalBorder,
    outlineVariant = BrushedMetalLight
)

@Composable
fun AutovexTheme(
    accentColor: VehicleThemeColor = VehicleThemeColor.ORANGE,
    motionEnabledOverride: Boolean? = null,
    cardBorderAnimationEnabled: Boolean = true,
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
