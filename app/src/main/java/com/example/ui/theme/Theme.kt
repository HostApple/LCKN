package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MonochromeColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = VoidBlack,
    primaryContainer = SurfaceDark,
    onPrimaryContainer = PureWhite,
    secondary = SoftWhite,
    onSecondary = VoidBlack,
    secondaryContainer = CardDark,
    onSecondaryContainer = SoftWhite,
    tertiary = MutedGray,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = PureWhite,
    surface = CardDark,
    onSurface = PureWhite,
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = MutedGray,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = TerminalBg,
    surfaceContainer = CardDark,
    surfaceContainerHigh = SurfaceDark,
    surfaceContainerHighest = ObjectDark,
    outline = TerminalBorderStrong,
    outlineVariant = TerminalBorder,
    error = PureWhite,
    onError = VoidBlack,
    errorContainer = SurfaceDark,
    onErrorContainer = PureWhite
)

private val AppleMinimalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LockInTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MonochromeColorScheme,
        typography = LockInTypography,
        shapes = AppleMinimalShapes,
        content = content
    )
}
