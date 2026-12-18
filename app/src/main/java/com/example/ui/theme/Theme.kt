package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LanteraExtendedColors(
    val heroStart: Color = LanternNavyDark,
    val heroEnd: Color = LanternNavyMid,
    val goldAccent: Color = LanternGoldBright,
    val pending: Color = StatusPending,
    val pendingContainer: Color = StatusPendingBg,
    val processing: Color = StatusProcessing,
    val processingContainer: Color = StatusProcessingBg,
    val approved: Color = StatusApproved,
    val approvedContainer: Color = StatusApprovedBg,
    val completed: Color = StatusCompleted,
    val completedContainer: Color = StatusCompletedBg,
    val rejected: Color = StatusRejected,
    val rejectedContainer: Color = StatusRejectedBg,
    val whatsApp: Color = WhatsAppGreen,
)

val LocalLanteraColors = staticCompositionLocalOf { LanteraExtendedColors() }

private val LightColorScheme = lightColorScheme(
    primary = LanternNavy,
    onPrimary = Color.White,
    primaryContainer = LanternNavyContainer,
    onPrimaryContainer = OnLanternNavyContainer,
    secondary = MekarsariEmerald,
    onSecondary = Color.White,
    secondaryContainer = MekarsariEmeraldContainer,
    onSecondaryContainer = OnMekarsariEmeraldContainer,
    tertiary = LanternGold,
    onTertiary = Color.White,
    tertiaryContainer = LanternGoldContainer,
    onTertiaryContainer = OnLanternGoldContainer,
    error = CivicCrimson,
    onError = Color.White,
    errorContainer = CivicCrimsonContainer,
    onErrorContainer = OnCivicCrimsonContainer,
    background = WarmIvoryBackground,
    onBackground = InkOnSurface,
    surface = PureSurface,
    onSurface = InkOnSurface,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = InkOnSurfaceVariant,
    surfaceContainerLowest = PureSurface,
    surfaceContainerLow = SoftSlateSurfaceLow,
    surfaceContainer = SoftSlateSurface,
    surfaceContainerHigh = SoftSlateSurfaceHigh,
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkNavyPrimary,
    onPrimary = DarkOnNavyPrimary,
    primaryContainer = DarkNavyContainer,
    onPrimaryContainer = LanternNavyContainer,
    secondary = DarkEmeraldSecondary,
    onSecondary = DarkOnEmeraldSecondary,
    secondaryContainer = DarkEmeraldContainer,
    onSecondaryContainer = MekarsariEmeraldContainer,
    tertiary = DarkGoldTertiary,
    onTertiary = DarkOnGoldTertiary,
    tertiaryContainer = DarkGoldContainer,
    onTertiaryContainer = LanternGoldContainer,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

private val LanteraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LanteraMekarsariTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = LanteraExtendedColors()
    CompositionLocalProvider(LocalLanteraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LanteraTypography,
            shapes = LanteraShapes,
            content = content,
        )
    }
}

object LanteraTheme {
    val extended: LanteraExtendedColors
        @Composable
        get() = LocalLanteraColors.current
}
