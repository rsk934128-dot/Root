package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AccentPreset

private val RootDeskShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RootDeskTheme(
    darkTheme: Boolean = true,
    amoledBlack: Boolean = false,
    accentPreset: AccentPreset = AccentPreset.EMERALD,
    content: @Composable () -> Unit
) {
    val primaryDark = when (accentPreset) {
        AccentPreset.EMERALD -> SignalEmerald
        AccentPreset.AMBER -> TacticalAmber
        AccentPreset.CYAN -> CyberCyan
    }
    val primaryContainerDark = when (accentPreset) {
        AccentPreset.EMERALD -> SignalEmeraldSoft
        AccentPreset.AMBER -> TacticalAmberSoft
        AccentPreset.CYAN -> CyberCyanSoft
    }
    val primaryLight = when (accentPreset) {
        AccentPreset.EMERALD -> SignalEmeraldDeep
        AccentPreset.AMBER -> TacticalAmberDeep
        AccentPreset.CYAN -> CyberCyanDeep
    }
    val primaryContainerLight = when (accentPreset) {
        AccentPreset.EMERALD -> Color(0xFFD6F7E7)
        AccentPreset.AMBER -> Color(0xFFFFEBC7)
        AccentPreset.CYAN -> Color(0xFFD3F1FB)
    }

    val colorScheme = if (darkTheme) {
        val bg = if (amoledBlack) AmoledBlack else ObsidianBase
        val surf = if (amoledBlack) AmoledSurface else ConsoleSurface
        val surfHigh = if (amoledBlack) AmoledSurfaceHigh else ConsoleSurfaceHigh
        val surfHighest = if (amoledBlack) AmoledSurfaceHighest else ConsoleSurfaceHighest
        val border = if (amoledBlack) AmoledBorder else ConsoleBorder

        darkColorScheme(
            primary = primaryDark,
            onPrimary = bg,
            primaryContainer = primaryContainerDark,
            onPrimaryContainer = primaryDark,
            secondary = CyberCyan,
            onSecondary = bg,
            secondaryContainer = CyberCyanSoft,
            onSecondaryContainer = CyberCyan,
            tertiary = TacticalAmber,
            onTertiary = bg,
            tertiaryContainer = TacticalAmberSoft,
            onTertiaryContainer = TacticalAmber,
            error = AlertCoral,
            onError = bg,
            background = bg,
            onBackground = ConsoleTextPrimary,
            surface = surf,
            onSurface = ConsoleTextPrimary,
            surfaceVariant = surfHigh,
            onSurfaceVariant = ConsoleTextSecondary,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surf,
            surfaceContainer = surfHigh,
            surfaceContainerHigh = surfHighest,
            outline = border,
            outlineVariant = border.copy(alpha = 0.65f)
        )
    } else {
        lightColorScheme(
            primary = primaryLight,
            onPrimary = Color.White,
            primaryContainer = primaryContainerLight,
            onPrimaryContainer = primaryLight,
            secondary = CyberCyanDeep,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD6F0F9),
            onSecondaryContainer = CyberCyanDeep,
            tertiary = TacticalAmberDeep,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFEAC4),
            onTertiaryContainer = TacticalAmberDeep,
            error = AlertCoralDeep,
            onError = Color.White,
            background = PaperBase,
            onBackground = PaperTextPrimary,
            surface = PaperSurface,
            onSurface = PaperTextPrimary,
            surfaceVariant = PaperSurfaceHigh,
            onSurfaceVariant = PaperTextSecondary,
            surfaceContainerLowest = PaperSurface,
            surfaceContainerLow = PaperBase,
            surfaceContainer = PaperSurfaceHigh,
            surfaceContainerHigh = PaperSurfaceHighest,
            outline = PaperBorder,
            outlineVariant = PaperBorder.copy(alpha = 0.7f)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RootDeskTypography,
        shapes = RootDeskShapes,
        content = content
    )
}
