package com.noxvision.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.noxvision.app.R

/** Condensed display face for titles and large readouts (Barlow Condensed, OFL). */
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold)
)

/** Monospaced utility face for measurements, timers and labels (IBM Plex Mono, OFL). */
val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium)
)

/**
 * NoxVision type scale. Body text stays on the system face (Roboto) for readability and
 * language coverage (Cyrillic for Ukrainian); display and data use the bundled faces.
 */
@Immutable
data class NoxType(
    /** Big readouts: sunset time, temperature, zoom level. */
    val display: TextStyle,
    /** Screen titles. */
    val title: TextStyle,
    /** Section and card titles. */
    val heading: TextStyle,
    val body: TextStyle,
    val bodySmall: TextStyle,
    /** Uppercase eyebrow labels ("WIND", "KAMERA"). Use with uppercase text. */
    val label: TextStyle,
    /** Numbers that change or line up: timers, latency, measurements. */
    val data: TextStyle
)

private val noLineHeightTrim = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

val NoxTypeScale = NoxType(
    display = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 36.sp),
    title = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp),
    heading = TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Medium, fontSize = 19.sp, lineHeight = 22.sp),
    body = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    label = TextStyle(
        fontFamily = PlexMono,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.2.sp,
        lineHeightStyle = noLineHeightTrim
    ),
    data = TextStyle(
        fontFamily = PlexMono,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
)

/** Material typography mapped onto the Nox scale, so stock Material components match. */
val NoxMaterialTypography = Typography(
    displaySmall = NoxTypeScale.display,
    headlineMedium = NoxTypeScale.title,
    headlineSmall = NoxTypeScale.title.copy(fontSize = 22.sp, lineHeight = 26.sp),
    titleLarge = NoxTypeScale.title.copy(fontSize = 22.sp, lineHeight = 26.sp),
    titleMedium = NoxTypeScale.heading,
    bodyLarge = NoxTypeScale.body,
    bodyMedium = NoxTypeScale.bodySmall.copy(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = NoxTypeScale.bodySmall,
    labelSmall = NoxTypeScale.label
)
