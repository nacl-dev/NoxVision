package com.noxvision.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.noxvision.app.ui.theme.NoxTheme

/** One tab in [NoxBottomDock]. */
@Immutable
data class DockItem(
    val icon: ImageVector,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

/**
 * Height the floating dock covers at the bottom of the screen (0 when it is hidden). Screens
 * draw behind the translucent dock and add this as bottom padding *inside* their scrollable
 * content, so the last item can still be scrolled above the dock.
 */
val LocalDockPadding = compositionLocalOf<Dp> { 0.dp }

/** State of the round connect button in the middle of the dock. */
enum class DockConnectState { IDLE, CONNECTING, ERROR }

/** Iron palette stops ("cold" violet → "hot" yellow) used for the selection glow. */
private val IronGradient = listOf(Color(0xFF7A1FA2), Color(0xFFE8541E), Color(0xFFFFD24A))

private val DockHeight = 72.dp
private val DockShape = RoundedCornerShape(36.dp)

/**
 * Floating bottom navigation shown while no camera is connected: a rounded dock with the tabs
 * split left and right around a round connect button. The selected tab gets its label and a
 * thermal-gradient glow bar; in red-light mode everything stays in the red palette.
 */
@Composable
fun NoxBottomDock(
    items: List<DockItem>,
    connectState: DockConnectState,
    connectLabel: String,
    cancelLabel: String,
    onConnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoxTheme.colors
    val leftCount = (items.size + 1) / 2
    val left = items.take(leftCount)
    val right = items.drop(leftCount)

    Box(
        modifier
            .fillMaxWidth()
            // Content scrolls behind the dock: fade it towards the background at the bottom
            // edge so the dock stays legible over bright thumbnails (invisible on black).
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to colors.background.copy(alpha = 0.6f),
                    1f to colors.background.copy(alpha = 0.9f)
                )
            )
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DockHeight)
                .clip(DockShape)
                // Glass: a translucent tint instead of an opaque slab, so the dock blends into
                // whatever is behind it rather than sitting on top as a grey block.
                .background(
                    Brush.verticalGradient(
                        listOf(colors.surfaceRaised.copy(alpha = 0.72f), colors.surface.copy(alpha = 0.6f))
                    )
                )
                // Light catches the upper edge only, the lower edge fades out.
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            (if (colors.isRedLight) colors.primary else colors.onSurface).copy(alpha = 0.18f),
                            colors.primary.copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    ),
                    shape = DockShape
                )
                .padding(horizontal = 6.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockGroup(left)
            ConnectButton(
                state = connectState,
                contentDescription = if (connectState == DockConnectState.CONNECTING) cancelLabel else connectLabel,
                onClick = onConnectClick,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            DockGroup(right)
        }
    }
}

@Composable
private fun RowScope.DockGroup(items: List<DockItem>) {
    Row(Modifier.weight(1f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { DockTab(it) }
    }
}

@Composable
private fun RowScope.DockTab(item: DockItem) {
    val colors = NoxTheme.colors
    val haptics = LocalHapticFeedback.current
    val tint by animateColorAsState(
        if (item.selected) colors.primary else colors.onSurfaceMuted,
        label = "dockTint"
    )
    val iconScale by animateFloatAsState(
        if (item.selected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "dockScale"
    )
    val barWidth by animateDpAsState(if (item.selected) 22.dp else 0.dp, label = "dockBar")
    val barBrush = remember(colors.isRedLight, colors.primary) {
        if (colors.isRedLight) Brush.horizontalGradient(listOf(colors.primaryDim, colors.primary, colors.primaryDim))
        else Brush.horizontalGradient(IronGradient)
    }
    val glowColor = if (colors.isRedLight) colors.primary else IronGradient[1]

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .selectable(
                selected = item.selected,
                role = Role.Tab,
                onClick = {
                    if (!item.selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    item.onClick()
                }
            )
            .semantics { contentDescription = item.label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp).scale(iconScale))
        AnimatedVisibility(
            visible = item.selected,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Text(
                item.label,
                style = NoxTheme.type.bodySmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .width(barWidth)
                .height(3.dp)
                .drawBehind {
                    // Soft glow under the bar, like heat bleeding out of a thermal image.
                    if (size.width > 0f) {
                        val spread = 8.dp.toPx()
                        drawOval(
                            brush = Brush.radialGradient(
                                listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                                center = center,
                                radius = size.width / 2 + spread
                            ),
                            topLeft = Offset(-spread, -spread),
                            size = Size(size.width + spread * 2, size.height + spread * 2)
                        )
                    }
                }
                .clip(CircleShape)
                .background(barBrush)
        )
    }
}

@Composable
private fun ConnectButton(
    state: DockConnectState,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NoxTheme.colors
    val connecting = state == DockConnectState.CONNECTING
    val transition = rememberInfiniteTransition(label = "connectPulse")
    // Idle: slow "breathing" ring that invites a tap. Connecting: fast radar ping.
    val period = if (connecting) 1100 else 2600
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing)),
        label = "spin"
    )
    val ringColor = if (state == DockConnectState.ERROR) colors.error else colors.primary
    val maxRing = if (connecting) 0.75f else 0.45f

    Box(
        modifier
            .size(52.dp)
            .drawBehind {
                val base = size.minDimension / 2
                drawCircle(
                    color = ringColor.copy(alpha = (1f - pulse) * if (connecting) 0.55f else 0.35f),
                    radius = base * (1f + pulse * maxRing),
                    style = Stroke(width = 2.dp.toPx())
                )
                if (connecting) {
                    drawArc(
                        color = colors.onPrimary.copy(alpha = 0.55f),
                        startAngle = spin,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            }
            .shadow(10.dp, CircleShape, ambientColor = colors.primary, spotColor = colors.primary)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(colors.primary, colors.primary.copy(alpha = 0.82f).compositeOver(colors.primaryDim))
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = colors.onPrimary),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (connecting) Icons.Filled.Close else Icons.Filled.Sensors,
            contentDescription = null,
            tint = colors.onPrimary,
            modifier = Modifier.size(26.dp)
        )
        if (state == DockConnectState.ERROR) {
            StatusDot(
                color = colors.error,
                size = 10.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .border(1.5.dp, colors.primary, CircleShape)
            )
        }
    }
}

// ==================== Previews ====================

@Composable
private fun previewItems(selected: Int) = listOf(
    DockItem(Icons.Filled.Videocam, "Live", selected == 0) {},
    DockItem(Icons.Filled.PhotoLibrary, "Galerie", selected == 1) {},
    DockItem(Icons.Filled.Forest, "Revier", selected == 2) {},
    DockItem(Icons.Filled.MoreHoriz, "Mehr", selected == 3) {}
)

@Preview(name = "Dock", backgroundColor = 0xFF000000, showBackground = true, widthDp = 380)
@Composable
private fun DockPreview() {
    NoxTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NoxBottomDock(previewItems(0), DockConnectState.IDLE, "Verbinden", "Abbrechen", {})
            NoxBottomDock(previewItems(1).take(2) + previewItems(1).last(), DockConnectState.CONNECTING, "Verbinden", "Abbrechen", {})
            NoxBottomDock(previewItems(3), DockConnectState.ERROR, "Verbinden", "Abbrechen", {})
        }
    }
}

@Preview(name = "Dock red light", backgroundColor = 0xFF000000, showBackground = true, widthDp = 380)
@Composable
private fun DockRedLightPreview() {
    NoxTheme(redLight = true) {
        NoxBottomDock(previewItems(2), DockConnectState.IDLE, "Verbinden", "Abbrechen", {})
    }
}
