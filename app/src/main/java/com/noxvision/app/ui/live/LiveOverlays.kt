package com.noxvision.app.ui.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.noxvision.app.CrosshairStyle
import com.noxvision.app.R
import com.noxvision.app.detection.DetectedObject
import com.noxvision.app.detection.KNOWN_OBJECTS
import com.noxvision.app.ui.CameraControls
import com.noxvision.app.ui.components.NoxBottomSheet
import com.noxvision.app.ui.components.NoxSlider
import com.noxvision.app.ui.components.SectionLabel
import com.noxvision.app.ui.theme.NoxShapes
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme

/** Stream palettes: camera API id, display name, preview image. */
internal data class StreamPalette(val id: String, val name: String, val imageRes: Int)

internal val STREAM_PALETTES = listOf(
    StreamPalette("whitehot", "White Hot", R.drawable.stream_palette_whitehot),
    StreamPalette("blackhot", "Black Hot", R.drawable.stream_palette_blackhot),
    StreamPalette("redhot", "Red Hot", R.drawable.stream_palette_tint2),
    StreamPalette("iron", "Iron", R.drawable.stream_palette_ironred),
    StreamPalette("bluehot", "Blue", R.drawable.stream_palette_bluehot),
    StreamPalette("greenhot", "Green", R.drawable.stream_palette_greenhot),
    StreamPalette("darkbrown", "Brown", R.drawable.stream_palette_dark_brown)
)

internal fun paletteName(id: String): String =
    STREAM_PALETTES.firstOrNull { it.id == id }?.name ?: id

// ==================== Crosshair ====================

@Composable
internal fun CrosshairOverlay(style: CrosshairStyle) {
    // Pre-allocated so the Canvas does not allocate on every frame.
    val chevronPath = remember { Path() }
    val density = LocalDensity.current
    val strokeStyle = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2
        val cy = size.height / 2
        // The reticle stays red in both palettes: it is an aiming mark, not UI chrome.
        val color = Color.Red.copy(alpha = 0.8f)
        val strokeWidthPx = strokeStyle.width

        when (style) {
            CrosshairStyle.SIMPLE -> {
                val len = 20.dp.toPx()
                drawLine(color, Offset(cx - len, cy), Offset(cx + len, cy), strokeWidthPx)
                drawLine(color, Offset(cx, cy - len), Offset(cx, cy + len), strokeWidthPx)
            }
            CrosshairStyle.GAP -> {
                val gap = 8.dp.toPx()
                val len = 24.dp.toPx()
                drawLine(color, Offset(cx - len, cy), Offset(cx - gap, cy), strokeWidthPx)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + len, cy), strokeWidthPx)
                drawLine(color, Offset(cx, cy - len), Offset(cx, cy - gap), strokeWidthPx)
                drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + len), strokeWidthPx)
            }
            CrosshairStyle.CIRCLE_DOT -> {
                drawCircle(color, radius = 2.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color, radius = 16.dp.toPx(), center = Offset(cx, cy), style = strokeStyle)
            }
            CrosshairStyle.CHEVRON -> {
                val w = 12.dp.toPx()
                val h1 = 4.dp.toPx()
                val h2 = 8.dp.toPx()
                chevronPath.reset()
                chevronPath.moveTo(cx - w, cy + h1)
                chevronPath.lineTo(cx, cy - h2)
                chevronPath.lineTo(cx + w, cy + h1)
                drawPath(chevronPath, color, style = strokeStyle)
            }
        }
    }
}

// ==================== Object detection ====================

@Composable
internal fun DetectionOverlay(objects: List<DetectedObject>) {
    // Mockup style: thin accent frame, filled accent label with dark text above it.
    val boxColor = NoxTheme.colors.primary
    val labelTextColor = NoxTheme.colors.onPrimary
    val density = LocalDensity.current
    val textPaint = remember(labelTextColor, density) {
        android.graphics.Paint().apply {
            color = labelTextColor.toArgb()
            textSize = with(density) { 11.dp.toPx() }
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            isAntiAlias = true
        }
    }
    val textBounds = remember { android.graphics.Rect() }
    val boxStroke = remember(density) { Stroke(width = with(density) { 1.5.dp.toPx() }) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val corner = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
        objects.forEach { obj ->
            val box = obj.boundingBox
            drawRoundRect(
                color = boxColor,
                topLeft = Offset(box.left, box.top),
                size = Size(box.width(), box.height()),
                cornerRadius = corner,
                style = boxStroke
            )

            val label = KNOWN_OBJECTS[obj.label]?.label ?: obj.label
            val text = buildString {
                append(label)
                append(" · ")
                append("%.0f %%".format(obj.confidence * 100))
                obj.estimatedDistance?.let { append(" · %.0f m".format(it)) }
            }
            textPaint.getTextBounds(text, 0, text.length, textBounds)

            val padH = 4.dp.toPx()
            val padV = 2.dp.toPx()
            val labelHeight = textBounds.height() + padV * 2
            val labelLeft = box.left.coerceAtLeast(0f)
            // Above the frame; inside it when there is no room at the top.
            val labelTop = (box.top - labelHeight - 2.dp.toPx()).takeIf { it >= 0f } ?: box.top
            drawRoundRect(
                color = boxColor,
                topLeft = Offset(labelLeft, labelTop),
                size = Size(textBounds.width() + padH * 2, labelHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            )
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(text, labelLeft + padH, labelTop + padV - textBounds.top, textPaint)
            }
        }
    }
}

// ==================== Image sheet ====================

/** Palette, brightness, contrast and image options, shown over the live view. */
@Composable
internal fun ImageSheet(
    controls: CameraControls,
    onPalette: (String) -> Unit,
    onBrightness: (Int) -> Unit,
    onContrast: (Int) -> Unit,
    onHotspot: (Boolean) -> Unit,
    onEnhancement: (Boolean) -> Unit,
    onAmbientBackdrop: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NoxTheme.colors
    NoxBottomSheet(onDismiss = onDismiss, title = stringResource(R.string.image_sheet_title)) {
        SectionLabel(stringResource(R.string.palette))
        STREAM_PALETTES.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
                row.forEach { palette ->
                    val selected = palette.id == controls.palette
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(NoxShapes.small)
                            .selectable(selected = selected, role = Role.RadioButton) { onPalette(palette.id) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(NoxSpacing.xs)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(palette.imageRes),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.25f)
                                    .clip(NoxShapes.small)
                                    .border(
                                        width = 2.dp,
                                        color = if (selected) colors.primary else Color.Transparent,
                                        shape = NoxShapes.small
                                    )
                            )
                            if (controls.loadingPaletteId == palette.id) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                            }
                        }
                        Text(
                            palette.name,
                            style = NoxTheme.type.bodySmall,
                            color = if (selected) colors.onBackground else colors.onSurfaceMuted,
                            maxLines = 1
                        )
                    }
                }
                // Keep tiles the same width in a short last row.
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        NoxSlider(
            label = stringResource(R.string.brightness),
            value = controls.brightness.coerceIn(1, 5),
            range = 1..5,
            onValueChange = onBrightness,
            modifier = Modifier.fillMaxWidth()
        )
        NoxSlider(
            label = stringResource(R.string.contrast),
            value = controls.contrast.coerceIn(1, 5),
            range = 1..5,
            onValueChange = onContrast,
            modifier = Modifier.fillMaxWidth()
        )

        SheetToggle(stringResource(R.string.show_hotspot), controls.hotspotEnabled, onHotspot)
        SheetToggle(stringResource(R.string.enable_image_enhancement), controls.enhancementEnabled, onEnhancement)
        SheetToggle(stringResource(R.string.ambient_backdrop), controls.ambientBackdrop, onAmbientBackdrop)
    }
}

@Composable
private fun SheetToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = NoxTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = NoxSpacing.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = NoxTheme.type.body, color = colors.onBackground, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.onSurfaceMuted,
                uncheckedTrackColor = colors.surfaceRaised,
                uncheckedBorderColor = colors.outline
            )
        )
    }
}
