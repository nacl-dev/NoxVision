package com.noxvision.app.ui

import com.noxvision.app.ui.components.NoxSwitchRow
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxvision.app.ui.theme.LocalNoxColors

/**
 * Legacy color accessors, kept so existing screens follow the active [NoxTheme] palette
 * (dark or red-light) without changes. New code should use `NoxTheme.colors` directly.
 */
object NightColors {
    val background: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.background
    val surface: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.surface
    val primary: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.primary
    val primaryDim: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.primaryDim
    val onBackground: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.onBackground
    val onSurface: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.onSurface
    val recording: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.recording
    val success: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.success
    val error: Color
        @Composable @ReadOnlyComposable get() = LocalNoxColors.current.error
}

/**
 * Section header with icon and title
 */
@Composable
fun SettingsSectionHeader(
    icon: @Composable () -> Unit,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        icon()
        Text(
            text = title,
            color = NightColors.primary,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

/**
 * Settings toggle row with icon, label and switch. Same look as the toggles in the live
 * view's image sheet ([NoxSwitchRow]).
 */
@Composable
fun SettingsToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    NoxSwitchRow(
        label = label,
        checked = checked,
        onCheckedChange = onCheckedChange,
        icon = icon,
        enabled = enabled
    )
}
