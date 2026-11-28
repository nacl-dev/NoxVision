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
import com.noxvision.app.ui.components.NoxSegmentedControl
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
    val boxColor = NoxTheme.colors.primary
    val labelBackground = NoxTheme.colors.background.copy(alpha = 0.75f)
    val density = LocalDensity.current
    val textPaint = remember(boxColor, density) {
        android.graphics.Paint().apply {
            color = boxColor.toArgb()
            textSize = with(density) { 13.dp.toPx() }
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
    }
    val textBounds = remember { android.graphics.Rect() }
    val boxStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        objects.forEach { obj ->
            drawRect(
                color = boxColor,
                topLeft = Offset(obj.boundingBox.left, obj.boundingBox.top),
                size = Size(obj.boundingBox.width(), obj.boundingBox.height()),
                style = boxStroke
            )

            val label = KNOWN_OBJECTS[obj.label]?.label ?: obj.label
            val distance = obj.estimatedDistance?.let { " · %.1f m".format(it) } ?: ""
            val confidence = " %.0f %%".format(obj.confidence * 100)
            val text = "$label$distance$confidence"
            textPaint.getTextBounds(text, 0, text.length, textBounds)

            val pad = 4.dp.toPx()
            val textX = obj.boundingBox.left.coerceAtLeast(0f)
            val textY = (obj.boundingBox.top - pad * 2).coerceAtLeast(textBounds.height() + pad)
            drawRect(
                color = labelBackground,
                topLeft = Offset(textX, textY - textBounds.height() - pad),
                size = Size(textBounds.width() + pad * 2, textBounds.height() + pad * 2)
            )
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(text, textX + pad, textY, textPaint)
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

        SectionLabel(stringResource(R.string.brightness))
        NoxSegmentedControl(
            options = (1..5).map { it.toString() },
            selectedIndex = (controls.brightness - 1).coerceIn(0, 4),
            onSelect = { onBrightness(it + 1) },
            modifier = Modifier.fillMaxWidth()
        )

        SectionLabel(stringResource(R.string.contrast))
        NoxSegmentedControl(
            options = (1..5).map { it.toString() },
            selectedIndex = (controls.contrast - 1).coerceIn(0, 4),
            onSelect = { onContrast(it + 1) },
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
