package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexDarkColorScheme = darkColorScheme(
    primary = RacingCrimson,
    onPrimary = CrispTitanium,
    primaryContainer = RacingCrimsonDark,
    onPrimaryContainer = CrispTitanium,
    secondary = NitroCyan,
    onSecondary = CarbonAsphalt,
    secondaryContainer = NitroCyanDark,
    onSecondaryContainer = CrispTitanium,
    tertiary = ChampionshipGold,
    onTertiary = CarbonAsphalt,
    background = CarbonAsphalt,
    onBackground = CrispTitanium,
    surface = PitWallSurface,
    onSurface = CrispTitanium,
    surfaceVariant = TelemetryCard,
    onSurfaceVariant = TelemetrySlate,
    surfaceContainerLowest = CarbonAsphalt,
    surfaceContainerLow = PitWallSurface,
    surfaceContainer = TelemetryCard,
    surfaceContainerHigh = TelemetryCardElevated,
    outline = GridBorder,
    outlineVariant = MutedSteel,
    error = RacingCrimson,
    onError = CrispTitanium
)

val ApexShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ApexRushTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = ApexTypography,
        shapes = ApexShapes,
        content = content
    )
}
