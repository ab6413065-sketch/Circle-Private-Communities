package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class CircleThemeAccent(val displayName: String) {
    MIDNIGHT_INDIGO("Midnight Indigo"),
    CHAMPAGNE_GOLD("Champagne Gold"),
    ROYAL_EMERALD("Royal Emerald"),
    ROSE_QUARTZ("Rose Quartz");

    companion object {
        fun fromStored(raw: String?): CircleThemeAccent = when (raw) {
            "MIDNIGHT_INDIGO", "CLASSIC_NAVY" -> MIDNIGHT_INDIGO
            "CHAMPAGNE_GOLD", "WARM_ESPRESSO" -> CHAMPAGNE_GOLD
            "ROYAL_EMERALD" -> ROYAL_EMERALD
            "ROSE_QUARTZ" -> ROSE_QUARTZ
            else -> MIDNIGHT_INDIGO
        }
    }
}

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val CircleShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun CircleTheme(
    darkTheme: Boolean = true,
    accent: CircleThemeAccent = CircleThemeAccent.MIDNIGHT_INDIGO,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val lightPrimary = when (accent) {
        CircleThemeAccent.MIDNIGHT_INDIGO -> ClassicNavy
        CircleThemeAccent.CHAMPAGNE_GOLD -> Color(0xFF8C6720)
        CircleThemeAccent.ROYAL_EMERALD -> RoyalEmerald
        CircleThemeAccent.ROSE_QUARTZ -> RoseQuartz
    }
    val lightPrimaryContainer = when (accent) {
        CircleThemeAccent.MIDNIGHT_INDIGO -> ClassicNavyContainer
        CircleThemeAccent.CHAMPAGNE_GOLD -> ChampagneGoldContainer
        CircleThemeAccent.ROYAL_EMERALD -> RoyalEmeraldContainer
        CircleThemeAccent.ROSE_QUARTZ -> RoseQuartzContainer
    }
    val darkPrimary = when (accent) {
        CircleThemeAccent.MIDNIGHT_INDIGO -> MidnightIndigo
        CircleThemeAccent.CHAMPAGNE_GOLD -> ChampagneGoldBright
        CircleThemeAccent.ROYAL_EMERALD -> RoyalEmeraldBright
        CircleThemeAccent.ROSE_QUARTZ -> RoseQuartzBright
    }
    val darkPrimaryContainer = when (accent) {
        CircleThemeAccent.MIDNIGHT_INDIGO -> MidnightIndigoContainer
        CircleThemeAccent.CHAMPAGNE_GOLD -> Color(0xFF382C16)
        CircleThemeAccent.ROYAL_EMERALD -> Color(0xFF12362D)
        CircleThemeAccent.ROSE_QUARTZ -> Color(0xFF401B2C)
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = darkPrimary,
            onPrimary = Color(0xFF0A0F1A),
            primaryContainer = darkPrimaryContainer,
            onPrimaryContainer = IvoryInk,
            secondary = ChampagneGoldBright,
            onSecondary = ObsidianVoid,
            secondaryContainer = Color(0xFF2D2518),
            onSecondaryContainer = ChampagneGoldContainer,
            tertiary = RoyalEmeraldBright,
            onTertiary = ObsidianVoid,
            tertiaryContainer = Color(0xFF143129),
            onTertiaryContainer = RoyalEmeraldContainer,
            background = ObsidianBg,
            onBackground = IvoryInk,
            surface = SlateCard,
            onSurface = IvoryInk,
            surfaceVariant = SlateSurfaceVariant,
            onSurfaceVariant = SilverMuted,
            outline = DarkHairline,
            outlineVariant = GlassBorderDark,
            error = Color(0xFFF28B92),
            onError = Color(0xFF410E12),
            errorContainer = Color(0xFF4D1A20),
            onErrorContainer = Color(0xFFFFDAD9)
        )
    } else {
        lightColorScheme(
            primary = lightPrimary,
            onPrimary = Color.White,
            primaryContainer = lightPrimaryContainer,
            onPrimaryContainer = OnClassicNavyContainer,
            secondary = ChampagneGold,
            onSecondary = Color.White,
            secondaryContainer = ChampagneGoldContainer,
            onSecondaryContainer = OnChampagneGoldContainer,
            tertiary = SageOlive,
            onTertiary = Color.White,
            tertiaryContainer = SageOliveContainer,
            onTertiaryContainer = OnSageOliveContainer,
            background = IvoryPaper,
            onBackground = InkCharcoal,
            surface = PureWhiteCard,
            onSurface = InkCharcoal,
            surfaceVariant = SoftStoneSurface,
            onSurfaceVariant = InkMuted,
            outline = WarmHairline,
            outlineVariant = GlassBorderLight,
            error = CrimsonError,
            onError = Color.White,
            errorContainer = CrimsonErrorContainer,
            onErrorContainer = Color(0xFF5F1418)
        )
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CircleTypography,
            shapes = CircleShapes,
            content = content
        )
    }
}
