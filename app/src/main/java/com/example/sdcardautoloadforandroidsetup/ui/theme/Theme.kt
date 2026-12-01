package com.example.sdcardautoloadforandroidsetup.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = GoldDark,
    onPrimary = OnGoldDark,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = OnGoldContainerDark,
    inversePrimary = GoldContainerDark,
    secondary = BrassDark,
    onSecondary = OnBrassDark,
    secondaryContainer = BrassContainerDark,
    onSecondaryContainer = OnBrassContainerDark,
    tertiary = TealDark,
    onTertiary = OnTealDark,
    tertiaryContainer = TealContainerDark,
    onTertiaryContainer = OnTealContainerDark,
    background = InkDark,
    onBackground = OnInkDark,
    surface = InkDark,
    onSurface = OnInkDark,
    surfaceVariant = InkVariantDark,
    onSurfaceVariant = OnInkVariantDark,
    surfaceTint = GoldDark,
    inverseSurface = OnInkDark,
    inverseOnSurface = CardHighDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    scrim = Color.Black,
    surfaceBright = CardHighestDark,
    surfaceDim = InkDark,
    surfaceContainerLowest = CardLowestDark,
    surfaceContainerLow = CardLowDark,
    surfaceContainer = CardDark,
    surfaceContainerHigh = CardHighDark,
    surfaceContainerHighest = CardHighestDark,
)

/** Squarer than Material's defaults: closer to a cartridge or a handheld's menu tiles. */
private val GoldenShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

/** Colours Material's scheme has no slot for. */
@Immutable
data class StatusColors(
    val ok: Color,
    val warn: Color,
    /** Focus highlight for controller / D-pad navigation (3:1 or more on every surface). */
    val focus: Color,
)

private val DarkStatus = StatusColors(ok = OkDark, warn = WarnDark, focus = FocusDark)

val LocalStatusColors = staticCompositionLocalOf { DarkStatus }

object GoldenTheme {
    val status: StatusColors
        @Composable get() = LocalStatusColors.current
}

@Composable
fun SDCardAutoloadForAndroidSetupTheme(
    content: @Composable () -> Unit
) {
    // No wallpaper-based dynamic colour: its own look (and its checked contrast) always applies.
    CompositionLocalProvider(LocalStatusColors provides DarkStatus) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = Typography,
            shapes = GoldenShapes,
            content = content
        )
    }
}
