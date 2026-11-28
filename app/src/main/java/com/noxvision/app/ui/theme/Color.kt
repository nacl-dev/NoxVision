package com.noxvision.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Color tokens for NoxVision. Every screen takes its colors from here (directly via
 * [NoxTheme.colors] or through the legacy `NightColors` accessors), so switching between the
 * dark and the red-light palette recolors the whole app.
 */
@Immutable
data class NoxColors(
    /** Page background behind everything. */
    val background: Color,
    /** Cards, dialogs, sheets. */
    val surface: Color,
    /** Elements raised on a surface (inputs, selected rows). */
    val surfaceRaised: Color,
    /** Hairlines and outlines. */
    val outline: Color,
    /** Accent for primary actions, selection and focus. */
    val primary: Color,
    /** Low-emphasis container in the accent hue (secondary buttons). */
    val primaryDim: Color,
    /** Text and icons on [primary]. */
    val onPrimary: Color,
    /** High-emphasis text on [background]. */
    val onBackground: Color,
    /** Default text and icons on [surface]. */
    val onSurface: Color,
    /** Secondary text, captions, inactive icons. */
    val onSurfaceMuted: Color,
    val recording: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    /** Translucent fill behind HUD elements drawn over the video. */
    val hudScrim: Color,
    /** True for the red-light palette; lets components drop non-red highlights. */
    val isRedLight: Boolean
)

/** Default palette: true black with neutral graphite surfaces and an amber accent (thermal "heat"). */
val NoxDarkColors = NoxColors(
    background = Color(0xFF000000),
    surface = Color(0xFF111111),
    surfaceRaised = Color(0xFF1C1C1C),
    outline = Color(0xFF2B2B2B),
    primary = Color(0xFFF0A43A),
    primaryDim = Color(0xFF3A2A10),
    onPrimary = Color(0xFF1A1205),
    onBackground = Color(0xFFF2F2F2),
    onSurface = Color(0xFFD9D9D9),
    onSurfaceMuted = Color(0xFF8E8E8E),
    recording = Color(0xFFFF3B3B),
    success = Color(0xFF4CC38A),
    warning = Color(0xFFF0A43A),
    error = Color(0xFFFF6B6B),
    hudScrim = Color(0xB3000000),
    isRedLight = false
)

/**
 * Night-vision palette: only deep red at low luminance, so the eye's dark adaptation is kept
 * while using the phone in the field. No white, no blue, no green.
 */
val NoxRedLightColors = NoxColors(
    background = Color(0xFF000000),
    surface = Color(0xFF0D0303),
    surfaceRaised = Color(0xFF170505),
    outline = Color(0xFF2E0B0B),
    primary = Color(0xFFE0322E),
    primaryDim = Color(0xFF3A0C0B),
    onPrimary = Color(0xFF000000),
    onBackground = Color(0xFFD03C38),
    onSurface = Color(0xFFB83532),
    onSurfaceMuted = Color(0xFF732220),
    recording = Color(0xFFFF2A22),
    success = Color(0xFFB83532),
    warning = Color(0xFFE0322E),
    error = Color(0xFFFF4D45),
    hudScrim = Color(0xB3000000),
    isRedLight = true
)

val LocalNoxColors = staticCompositionLocalOf { NoxDarkColors }
