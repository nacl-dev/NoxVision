package com.noxvision.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** Spacing scale. Use these instead of ad-hoc dp values. */
object NoxSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Minimum touch target; field use with gloves. */
    val touchTarget = 48.dp
}

/** Corner radii by role. */
object NoxShapes {
    val small = RoundedCornerShape(8.dp)
    val medium = RoundedCornerShape(12.dp)
    val large = RoundedCornerShape(18.dp)
    val sheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val pill = RoundedCornerShape(50)
}

private val LocalNoxType = staticCompositionLocalOf { NoxTypeScale }

/**
 * App theme. [redLight] switches every token to the night-vision palette.
 */
@Composable
fun NoxTheme(
    redLight: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = if (redLight) NoxRedLightColors else NoxDarkColors
    val materialColors = remember(colors) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryDim,
            onPrimaryContainer = colors.onBackground,
            secondary = colors.primary,
            onSecondary = colors.onPrimary,
            secondaryContainer = colors.surfaceRaised,
            onSecondaryContainer = colors.onSurface,
            tertiary = colors.primary,
            background = colors.background,
            onBackground = colors.onBackground,
            surface = colors.surface,
            onSurface = colors.onSurface,
            surfaceVariant = colors.surfaceRaised,
            onSurfaceVariant = colors.onSurfaceMuted,
            surfaceContainerLowest = colors.background,
            surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface,
            surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerHighest = colors.surfaceRaised,
            outline = colors.outline,
            outlineVariant = colors.outline,
            error = colors.error,
            onError = colors.onPrimary,
            scrim = colors.hudScrim
        )
    }

    CompositionLocalProvider(
        LocalNoxColors provides colors,
        LocalNoxType provides NoxTypeScale
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = NoxMaterialTypography,
            shapes = Shapes(
                extraSmall = NoxShapes.small,
                small = NoxShapes.small,
                medium = NoxShapes.medium,
                large = NoxShapes.large,
                extraLarge = NoxShapes.large
            ),
            content = content
        )
    }
}

/** Accessors for the current theme values, analogous to [MaterialTheme]. */
object NoxTheme {
    val colors: NoxColors
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current

    val type: NoxType
        @Composable @ReadOnlyComposable get() = LocalNoxType.current
}
