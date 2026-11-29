package com.noxvision.app.ui

import com.noxvision.app.ui.theme.NoxTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxvision.app.CameraCapabilities
import com.noxvision.app.DeviceInfo
import com.noxvision.app.R
import com.noxvision.app.ui.components.NoxButton
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.NoxChoiceChips
import com.noxvision.app.ui.components.NoxSlider

/**
 * The value strings are "Label: value" in every language (e.g. "Emissivität: %1$.2f").
 * The sliders show label and value apart, as in the live view, so split at the first ": ".
 */
private fun splitLabelValue(formatted: String): Pair<String, String> {
    val i = formatted.indexOf(": ")
    return if (i < 0) formatted to "" else formatted.substring(0, i) to formatted.substring(i + 2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThermalSettingsScreen(
    deviceInfo: DeviceInfo?,
    capabilities: CameraCapabilities?,
    emissivity: Float,
    measureDistance: Float,
    humidity: Float,
    reflectTemperature: Float,
    isShutterInProgress: Boolean,
    onClose: () -> Unit,
    onEmissivityChange: (Float) -> Unit,
    onDistanceChange: (Float) -> Unit,
    onHumidityChange: (Float) -> Unit,
    onReflectTempChange: (Float) -> Unit,
    onShutterClick: () -> Unit,
    onApplySettings: () -> Unit
) {
    // Emissivity preset row
    var showEmissivityPresets by remember { mutableStateOf(false) }
    val emissivityLabel = splitLabelValue(stringResource(R.string.emissivity, 0f)).first
    val distanceLabel = splitLabelValue(stringResource(R.string.distance, 0f)).first
    val humidityLabel = splitLabelValue(stringResource(R.string.humidity, 0f)).first
    val reflectLabel = splitLabelValue(stringResource(R.string.reflect_temperature, 0f)).first
    val res = androidx.compose.ui.platform.LocalResources.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.thermal_settings),
                            color = NightColors.onSurface,
                            fontSize = 18.sp
                        )
                        if (deviceInfo != null) {
                            Text(
                                text = "${deviceInfo.deviceName} • ${deviceInfo.videoWidth}x${deviceInfo.videoHeight}",
                                fontSize = 12.sp,
                                color = NightColors.onBackground
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = NightColors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NightColors.background
                )
            )
        },
        containerColor = NightColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Device Info Section (if available)
            if (deviceInfo != null && capabilities != null) {
                NoxCard(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.camera_features),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = NightColors.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (capabilities.hasRadiometry) {
                                Text("🌡️ ${stringResource(R.string.radiometry)}", fontSize = 11.sp, color = NightColors.success)
                            }
                            if (capabilities.hasFocus) {
                                Text("🔍 ${stringResource(R.string.focus)}", fontSize = 11.sp, color = NightColors.success)
                            }
                            if (capabilities.hasGps) {
                                Text("📍 ${stringResource(R.string.gps)}", fontSize = 11.sp, color = NightColors.success)
                            }
                        }
                    }
                }
            }

            // Shutter / NUC: secondary, the main action of this page is "apply".
            NoxButton(
                text = stringResource(if (isShutterInProgress) R.string.calibrating else R.string.shutter_nuc),
                onClick = onShutterClick,
                icon = Icons.Filled.Refresh,
                enabled = !isShutterInProgress,
                loading = isShutterInProgress,
                secondary = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = NightColors.surface)

            // Same slider style as brightness/contrast in the live view.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NoxSlider(
                    label = emissivityLabel,
                    value = emissivity,
                    range = 0.1f..1.0f,
                    onValueChange = onEmissivityChange,
                    valueText = { splitLabelValue(res.getString(R.string.emissivity, it)).second },
                    modifier = Modifier.fillMaxWidth(),
                    trailing = {
                        // Compact link so this row is as tall as the other slider headers.
                        Text(
                            stringResource(R.string.presets),
                            color = NoxTheme.colors.primary,
                            style = NoxTheme.type.bodySmall,
                            modifier = Modifier
                                .clip(com.noxvision.app.ui.theme.NoxShapes.small)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                    showEmissivityPresets = !showEmissivityPresets
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                )

                if (showEmissivityPresets) {
                    val presets = listOf(
                        stringResource(R.string.skin) to 0.98f,
                        stringResource(R.string.wood) to 0.94f,
                        stringResource(R.string.steel) to 0.80f,
                        stringResource(R.string.aluminum) to 0.30f
                    )
                    NoxChoiceChips(
                        options = presets.map { "${it.first} ${"%.2f".format(it.second)}" },
                        selectedIndex = presets.indexOfFirst { kotlin.math.abs(it.second - emissivity) < 0.005f },
                        onSelect = {
                            onEmissivityChange(presets[it].second)
                            showEmissivityPresets = false
                        }
                    )
                }
            }

            NoxSlider(
                label = distanceLabel,
                value = measureDistance,
                range = 1f..100f,
                onValueChange = onDistanceChange,
                valueText = { splitLabelValue(res.getString(R.string.distance, it)).second },
                modifier = Modifier.fillMaxWidth()
            )

            NoxSlider(
                label = humidityLabel,
                value = humidity,
                range = 0f..100f,
                onValueChange = onHumidityChange,
                valueText = { splitLabelValue(res.getString(R.string.humidity, it)).second },
                modifier = Modifier.fillMaxWidth()
            )

            NoxSlider(
                label = reflectLabel,
                value = reflectTemperature,
                range = -20f..120f,
                onValueChange = onReflectTempChange,
                valueText = { splitLabelValue(res.getString(R.string.reflect_temperature, it)).second },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            NoxButton(
                text = stringResource(R.string.apply_settings),
                onClick = onApplySettings,
                icon = Icons.AutoMirrored.Filled.Send,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
