package com.noxvision.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxvision.app.ui.theme.NoxShapes
import kotlin.math.roundToInt
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme

// ==================== Labels ====================

/** Uppercase eyebrow label above a group ("KAMERA", "WIND"). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = NoxTheme.type.label,
        color = NoxTheme.colors.onSurfaceMuted,
        modifier = modifier
    )
}

/** Small filled dot for state (live, recording, error). */
@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 7.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

// ==================== HUD (drawn over the video) ====================

/**
 * Translucent chip shown over the stream: connection state, latency, active tools.
 * With [onClick] it becomes a toggle-like button; [active] highlights it in the accent.
 */
@Composable
fun HudChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dotColor: Color? = null,
    active: Boolean = false,
    monospace: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = NoxTheme.colors
    val content = if (active) colors.primary else colors.onBackground
    val border = if (active) colors.primary else colors.onBackground.copy(alpha = 0.10f)

    Row(
        modifier = modifier
            // Tappable chips get a 48 dp touch target; the visible pill stays compact.
            .then(if (onClick != null) Modifier.minimumInteractiveComponentSize() else Modifier)
            .clip(NoxShapes.pill)
            .background(colors.hudScrim)
            .border(1.dp, border, NoxShapes.pill)
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(role = Role.Button, onClick = onClick)
                        .heightIn(min = 36.dp)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dotColor != null) StatusDot(dotColor)
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        }
        Text(
            text = text,
            style = if (monospace) NoxTheme.type.data else NoxTheme.type.bodySmall,
            color = content,
            maxLines = 1
        )
    }
}

/** Round icon button for the HUD (settings, tools in landscape rail). */
@Composable
fun HudIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val colors = NoxTheme.colors
    Box(
        modifier = modifier
            .size(NoxSpacing.touchTarget)
            .clip(CircleShape)
            .background(colors.hudScrim)
            .border(1.dp, colors.onBackground.copy(alpha = 0.10f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (active) colors.primary else colors.onBackground,
            modifier = Modifier.size(22.dp)
        )
    }
}

// ==================== Capture controls ====================

/** Large photo shutter. 72 dp so it can be hit with gloves. */
@Composable
fun ShutterButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val ring = NoxTheme.colors.onBackground.copy(alpha = if (enabled) 1f else 0.35f)
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(CircleShape)
            .border(3.dp, ring, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(ring)
        )
    }
}

/** Record toggle: red dot when idle, red rounded square while recording. */
@Composable
fun RecordButton(
    isRecording: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = NoxTheme.colors
    val innerSize by animateDpAsState(if (isRecording) 18.dp else 22.dp, label = "recordInner")
    val alpha = if (enabled) 1f else 0.35f
    Box(
        modifier = modifier
            .size(NoxSpacing.touchTarget + 4.dp)
            .clip(CircleShape)
            .border(2.dp, colors.onBackground.copy(alpha = 0.55f * alpha), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            // Callers pass a description that reflects the state ("Record" / "Stop recording").
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(innerSize)
                .clip(if (isRecording) NoxShapes.small else CircleShape)
                .background(colors.recording.copy(alpha = alpha))
        )
    }
}

/**
 * Vertical zoom steps on the right edge of the video. [levels] are display factors (1f, 2f…),
 * highest first is drawn at the top.
 */
@Composable
fun ZoomRail(
    levels: List<Float>,
    selected: Float,
    onSelect: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoxTheme.colors
    Column(
        modifier = modifier.selectableGroup(),
        // The 48 dp touch area already leaves 8 dp between the 40 dp circles.
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        levels.sortedDescending().forEach { level ->
            val isSelected = level == selected
            val label = if (level % 1f == 0f) "${level.toInt()}×" else "$level×"
            // Same round style as HudIconButton, a bit smaller (40 dp visible, 48 dp touch area);
            // the active step is filled with the accent.
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.primary else colors.hudScrim)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) colors.primary else colors.onBackground.copy(alpha = 0.10f),
                        shape = CircleShape
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(level) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = NoxTheme.type.data.copy(fontSize = 12.sp),
                    color = if (isSelected) colors.onPrimary else colors.onBackground
                )
            }
        }
    }
}

// ==================== Inputs ====================

/** Single-choice segmented control, e.g. Off / On / Auto. */
@Composable
fun NoxSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoxTheme.colors
    Row(
        modifier = modifier
            .clip(NoxShapes.medium)
            .background(colors.surfaceRaised)
            .padding(NoxSpacing.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.xs)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(NoxShapes.small)
                    .background(if (isSelected) colors.primary else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = NoxSpacing.s),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option,
                    style = NoxTheme.type.bodySmall,
                    color = if (isSelected) colors.onPrimary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Labelled stepped slider as in the mockups: uppercase label left, value right, thin accent
 * track below. [onValueChange] fires once when the thumb is released, so the camera is not
 * flooded with commands while dragging.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun NoxSlider(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Material 3 only offers custom thumb/track on the SliderState-based overload.
    val sliderState = remember(value, range) {
        SliderState(
            value = value.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            trackRange = range.first.toFloat()..range.last.toFloat()
        )
    }
    NoxSliderLayout(
        label = label,
        valueText = sliderState.value.roundToInt().toString(),
        sliderState = sliderState,
        onValueChangeFinished = {
            val result = sliderState.value.roundToInt().coerceIn(range)
            if (result != value) onValueChange(result)
        },
        modifier = modifier
    )
}

/**
 * Continuous variant of [NoxSlider] (emissivity, distance, temperature) with the same look.
 * [valueText] formats the live value; [onValueChange] fires once on release.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun NoxSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    valueText: (Float) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val sliderState = remember(value, range) {
        SliderState(value = value.coerceIn(range), trackRange = range)
    }
    NoxSliderLayout(
        label = label,
        valueText = valueText(sliderState.value),
        sliderState = sliderState,
        onValueChangeFinished = { if (sliderState.value != value) onValueChange(sliderState.value) },
        modifier = modifier,
        enabled = enabled,
        trailing = trailing
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun NoxSliderLayout(
    label: String,
    valueText: String,
    sliderState: SliderState,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = NoxTheme.colors
    val alpha = if (enabled) 1f else 0.4f
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(label, Modifier.weight(1f))
            trailing?.invoke()
            Text(valueText, style = NoxTheme.type.data, color = colors.onBackground.copy(alpha = alpha))
        }
        Slider(
            state = sliderState,
            enabled = enabled,
            onValueChange = { sliderState.value = it },
            onValueChangeFinished = onValueChangeFinished,
            // Mockup style: round white thumb on a thin track instead of the Material 3 bar.
            thumb = {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.onBackground.copy(alpha = alpha))
                )
            },
            track = { state ->
                val span = state.trackRange.endInclusive - state.trackRange.start
                val fraction = if (span > 0f) (state.value - state.trackRange.start) / span else 0f
                androidx.compose.foundation.Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                ) {
                    val y = size.height / 2
                    val stroke = size.height
                    drawLine(colors.surfaceRaised, Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
                    drawLine(colors.primary.copy(alpha = alpha), Offset(0f, y), Offset(size.width * fraction, y), stroke, StrokeCap.Round)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Switch colors of the live view's image sheet; every switch in the app uses these. */
@Composable
fun noxSwitchColors() = NoxTheme.colors.let { colors ->
    SwitchDefaults.colors(
        checkedThumbColor = colors.onPrimary,
        checkedTrackColor = colors.primary,
        uncheckedThumbColor = colors.onSurfaceMuted,
        uncheckedTrackColor = colors.surfaceRaised,
        uncheckedBorderColor = colors.outline,
        disabledCheckedThumbColor = colors.onSurfaceMuted,
        disabledCheckedTrackColor = colors.primaryDim,
        disabledUncheckedThumbColor = colors.outline,
        disabledUncheckedTrackColor = colors.surface,
        disabledUncheckedBorderColor = colors.outline
    )
}

/**
 * Full-width toggle row as in the live view's image sheet: optional icon, label, switch.
 * The whole row is the touch target.
 */
@Composable
fun NoxSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val colors = NoxTheme.colors
    val textColor = if (enabled) colors.onBackground else colors.onSurfaceMuted
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = NoxSpacing.touchTarget)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) colors.onSurface else colors.onSurfaceMuted, modifier = Modifier.size(22.dp))
        }
        Text(label, style = NoxTheme.type.body, color = textColor, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = noxSwitchColors())
    }
}

/**
 * Single choice for sets too large for [NoxSegmentedControl] (reticle colors, crosshair
 * styles): wrapping pills in the same accent style as the segmented control.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoxChoiceChips(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = NoxTheme.colors
    FlowRow(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s),
        verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selectedIndex
            val alpha = if (enabled) 1f else 0.4f
            Box(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(NoxShapes.small)
                    .background(if (isSelected) colors.primary.copy(alpha = alpha) else colors.surfaceRaised)
                    .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton) { onSelect(index) }
                    .padding(horizontal = NoxSpacing.l),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option,
                    style = NoxTheme.type.bodySmall,
                    color = (if (isSelected) colors.onPrimary else colors.onSurface).copy(alpha = alpha),
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Main action button as on the connect screen: 56dp high, accent fill. [secondary] gives the
 * muted variant used for cancel; [loading] swaps the icon for a spinner.
 */
@Composable
fun NoxButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    secondary: Boolean = false,
    loading: Boolean = false
) {
    val colors = NoxTheme.colors
    androidx.compose.material3.Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = NoxShapes.medium,
        colors = if (secondary) {
            androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = colors.surfaceRaised,
                contentColor = colors.onBackground,
                disabledContainerColor = colors.surface,
                disabledContentColor = colors.onSurfaceMuted
            )
        } else {
            androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                disabledContainerColor = colors.primaryDim,
                disabledContentColor = colors.onSurfaceMuted
            )
        }
    ) {
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = if (secondary) colors.onBackground else colors.onPrimary
            )
            icon != null -> Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        if (loading || icon != null) Spacer(Modifier.width(NoxSpacing.s))
        Text(text, style = NoxTheme.type.body)
    }
}

/** Settings list row: title, current value underneath, chevron. */
@Composable
fun SettingsValueRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    icon: ImageVector? = null
) {
    val colors = NoxTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = NoxSpacing.l, vertical = NoxSpacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = NoxTheme.type.body, color = colors.onBackground)
            if (value != null) {
                Text(value, style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceMuted
        )
    }
}

/** Grouped card for settings rows or info blocks. */
@Composable
fun NoxCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = NoxShapes.medium,
        color = NoxTheme.colors.surface,
        border = BorderStroke(1.dp, NoxTheme.colors.outline)
    ) {
        Column(content = content)
    }
}

// ==================== Status ====================

enum class StepStatus { DONE, RUNNING, WAITING, FAILED }

data class Step(val title: String, val detail: String? = null, val status: StepStatus)

/** Vertical list of connection steps (Wi-Fi → API → stream) with their state. */
@Composable
fun StatusStepper(steps: List<Step>, modifier: Modifier = Modifier) {
    val colors = NoxTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
        steps.forEach { step ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m),
                modifier = Modifier.semantics(mergeDescendants = true) {}
            ) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    when (step.status) {
                        StepStatus.DONE -> Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.success),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Check, null, tint = colors.onPrimary, modifier = Modifier.size(14.dp))
                        }
                        StepStatus.RUNNING -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary
                        )
                        StepStatus.WAITING -> Box(
                            Modifier
                                .size(20.dp)
                                .border(1.5.dp, colors.outline, CircleShape)
                        )
                        StepStatus.FAILED -> Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("!", style = NoxTheme.type.data, color = colors.onPrimary)
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        step.title,
                        style = NoxTheme.type.body,
                        color = if (step.status == StepStatus.WAITING) colors.onSurfaceMuted else colors.onBackground
                    )
                    if (step.detail != null) {
                        Text(
                            step.detail,
                            style = NoxTheme.type.bodySmall,
                            color = if (step.status == StepStatus.FAILED) colors.error else colors.onSurfaceMuted
                        )
                    }
                }
            }
        }
    }
}

// ==================== Sheets ====================

/** Bottom sheet in Nox styling (palette and image settings over the live view). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoxBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = NoxTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = NoxShapes.sheet,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        scrimColor = Color.Black.copy(alpha = 0.45f)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = NoxSpacing.l)
                .padding(bottom = NoxSpacing.l)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)
        ) {
            if (title != null) {
                Text(title, style = NoxTheme.type.heading, color = colors.onBackground)
            }
            content()
        }
    }
}

// ==================== Previews ====================

@Preview(name = "HUD", backgroundColor = 0xFF303030, showBackground = true)
@Composable
private fun HudPreview() {
    NoxTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudChip("LIVE · TE211M", dotColor = NoxTheme.colors.success)
                HudChip("38 ms", monospace = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudChip("White Hot", icon = Icons.Filled.Palette, onClick = {})
                HudChip("KI", active = true, onClick = {})
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                RecordButton(isRecording = false, onClick = {}, contentDescription = "Record")
                ShutterButton(onClick = {}, contentDescription = "Photo")
                RecordButton(isRecording = true, onClick = {}, contentDescription = "Stop")
                ZoomRail(listOf(1f, 2f, 4f), selected = 2f, onSelect = {})
            }
        }
    }
}

@Preview(name = "Settings + status", backgroundColor = 0xFF07090C, showBackground = true)
@Composable
private fun SettingsPreview() {
    NoxTheme {
        Column(Modifier.padding(16.dp).width(340.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            NoxSegmentedControl(listOf("Aus", "An", "Automatisch"), selectedIndex = 2, onSelect = {})
            NoxCard {
                SectionLabel("Kamera", Modifier.padding(start = 16.dp, top = 12.dp))
                SettingsValueRow("Verbindung & WLAN", onClick = {}, value = "NoxCam_TE211M")
                SettingsValueRow("Messung", onClick = {}, value = "Emissivität 0,95 · 50 m")
            }
            NoxCard {
                StatusStepper(
                    listOf(
                        Step("WLAN „NoxCam_TE211M“", "Verbunden", StepStatus.DONE),
                        Step("Kamera-API", "TE211M", StepStatus.DONE),
                        Step("Videostream starten", "RTSP über TCP", StepStatus.RUNNING),
                        Step("Absehen laden", null, StepStatus.WAITING)
                    ),
                    Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Preview(name = "Red light", backgroundColor = 0xFF000000, showBackground = true)
@Composable
private fun RedLightPreview() {
    NoxTheme(redLight = true) {
        Column(Modifier.padding(16.dp).width(340.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            NoxSegmentedControl(listOf("Aus", "An", "Automatisch"), selectedIndex = 1, onSelect = {})
            HudChip("LIVE · TE211M", dotColor = NoxTheme.colors.success)
            NoxCard {
                SettingsValueRow("Rotlicht-Modus", onClick = {}, value = "An")
            }
        }
    }
}
