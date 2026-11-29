package com.noxvision.app.ui

import androidx.compose.runtime.saveable.rememberSaveable
import com.noxvision.app.NightMode
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.NoxSegmentedControl
import com.noxvision.app.ui.theme.NoxTheme
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxvision.app.CameraSettings
import com.noxvision.app.CrosshairStyle
import com.noxvision.app.DeviceReticleColor
import com.noxvision.app.HuntingAssistantCountry
import com.noxvision.app.R
import com.noxvision.app.ui.dialogs.AboutDialogContent
import com.noxvision.app.ui.dialogs.LanguageDialog
import com.noxvision.app.ui.dialogs.LogDialogContent
import com.noxvision.app.ui.dialogs.WhatsNewDialog
import com.noxvision.app.ui.hunting.HuntingHubScreen
import com.noxvision.app.util.LocaleHelper

/**
 * Settings navigation state
 */
private enum class SettingsPage {
    MAIN,
    CONNECTION,
    CAMERA,
    APP_FEATURES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    audioEnabled: Boolean,
    hotspotEnabled: Boolean,
    brightness: Int,
    contrast: Int,
    crosshairEnabled: Boolean,
    crosshairStyle: CrosshairStyle,
    deviceReticleEnabled: Boolean = false,
    deviceReticleSupported: Boolean = false,
    deviceReticleKnownUnsupported: Boolean = false,
    deviceReticleConnected: Boolean = true,
    deviceReticleType: Int = 1,
    deviceReticleColor: DeviceReticleColor = DeviceReticleColor.WHITE,
    deviceReticleBrightness: Int = 3,
    enhancementEnabled: Boolean,
    objectDetectionEnabled: Boolean,
    huntingAssistantEnabled: Boolean,
    huntingAssistantCountry: HuntingAssistantCountry,
    cameraIp: String,
    onClose: () -> Unit,
    onAudioChange: (Boolean) -> Unit,
    onHotspotChange: (Boolean) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onContrastChange: (Int) -> Unit,
    onCrosshairEnabledChange: (Boolean) -> Unit,
    onCrosshairStyleChange: (CrosshairStyle) -> Unit,
    onDeviceReticleEnabledChange: (Boolean) -> Unit = {},
    onDeviceReticleTypeChange: (Int) -> Unit = {},
    onDeviceReticleColorChange: (DeviceReticleColor) -> Unit = {},
    onDeviceReticleBrightnessChange: (Int) -> Unit = {},
    onEnhancementChange: (Boolean) -> Unit,
    onObjectDetectionChange: (Boolean) -> Unit,
    onHuntingAssistantEnabledChange: (Boolean) -> Unit,
    onHuntingAssistantCountryChange: (HuntingAssistantCountry) -> Unit,
    onCameraIpChange: (String) -> Unit,
    onShowThermalSettings: () -> Unit,
    onWifiSsidChange: (String) -> Unit,
    onWifiPasswordChange: (String) -> Unit,
    onHttpPortChange: (Int) -> Unit,
    onAutoConnectChange: (Boolean) -> Unit,
    nightMode: NightMode = NightMode.OFF,
    nightModeAutoLocationKnown: Boolean = true,
    onNightModeChange: (NightMode) -> Unit = {},
    /** False when shown as a navigation tab: the main page then has no back arrow. */
    showBackOnMain: Boolean = true,
    /** Opens the tip page; the entry is hidden when null. */
    onShowSupport: (() -> Unit)? = null
) {
    var currentPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }

    androidx.activity.compose.BackHandler(enabled = currentPage != SettingsPage.MAIN) {
        currentPage = SettingsPage.MAIN
    }

    // Internal dialog states - shown on top of settings
    var showLogDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }
    var showHuntingHub by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (currentPage) {
                            SettingsPage.MAIN -> stringResource(R.string.settings)
                            SettingsPage.CONNECTION -> stringResource(R.string.connection)
                            SettingsPage.CAMERA -> stringResource(R.string.camera)
                            SettingsPage.APP_FEATURES -> stringResource(R.string.app_features)
                        },
                        color = NightColors.onSurface
                    )
                },
                navigationIcon = {
                    if (currentPage != SettingsPage.MAIN || showBackOnMain) {
                        IconButton(onClick = {
                            if (currentPage == SettingsPage.MAIN) {
                                onClose()
                            } else {
                                currentPage = SettingsPage.MAIN
                            }
                        }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = NightColors.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NightColors.background
                )
            )
        },
        containerColor = NightColors.background
    ) { paddingValues ->
        when (currentPage) {
            SettingsPage.MAIN -> MainSettingsPage(
                paddingValues = paddingValues,
                onNavigateToConnection = { currentPage = SettingsPage.CONNECTION },
                onNavigateToCamera = { currentPage = SettingsPage.CAMERA },
                onNavigateToAppFeatures = { currentPage = SettingsPage.APP_FEATURES },
                onShowThermalSettings = onShowThermalSettings,
                onShowLog = { showLogDialog = true },
                onShowAbout = { showAboutDialog = true },
                onShowWhatsNew = { showWhatsNewDialog = true },
                onShowLanguage = { showLanguageDialog = true },
                onShowSupport = onShowSupport
            )
            SettingsPage.CONNECTION -> ConnectionSettingsPage(
                paddingValues = paddingValues,
                cameraIp = cameraIp,
                onCameraIpChange = onCameraIpChange,
                onWifiSsidChange = onWifiSsidChange,
                onWifiPasswordChange = onWifiPasswordChange,
                onHttpPortChange = onHttpPortChange,
                onAutoConnectChange = onAutoConnectChange
            )
            SettingsPage.CAMERA -> CameraSettingsPage(
                paddingValues = paddingValues,
                audioEnabled = audioEnabled,
                hotspotEnabled = hotspotEnabled,
                brightness = brightness,
                contrast = contrast,
                crosshairEnabled = crosshairEnabled,
                crosshairStyle = crosshairStyle,
                deviceReticleEnabled = deviceReticleEnabled,
                deviceReticleSupported = deviceReticleSupported,
                deviceReticleKnownUnsupported = deviceReticleKnownUnsupported,
                deviceReticleConnected = deviceReticleConnected,
                deviceReticleType = deviceReticleType,
                deviceReticleColor = deviceReticleColor,
                deviceReticleBrightness = deviceReticleBrightness,
                enhancementEnabled = enhancementEnabled,
                onAudioChange = onAudioChange,
                onHotspotChange = onHotspotChange,
                onBrightnessChange = onBrightnessChange,
                onContrastChange = onContrastChange,
                onCrosshairEnabledChange = onCrosshairEnabledChange,
                onCrosshairStyleChange = onCrosshairStyleChange,
                onDeviceReticleEnabledChange = onDeviceReticleEnabledChange,
                onDeviceReticleTypeChange = onDeviceReticleTypeChange,
                onDeviceReticleColorChange = onDeviceReticleColorChange,
                onDeviceReticleBrightnessChange = onDeviceReticleBrightnessChange,
                onEnhancementChange = onEnhancementChange,
                onShowThermalSettings = onShowThermalSettings
            )
            SettingsPage.APP_FEATURES -> AppFeaturesPage(
                paddingValues = paddingValues,
                objectDetectionEnabled = objectDetectionEnabled,
                huntingAssistantEnabled = huntingAssistantEnabled,
                huntingAssistantCountry = huntingAssistantCountry,
                nightMode = nightMode,
                nightModeAutoLocationKnown = nightModeAutoLocationKnown,
                onNightModeChange = onNightModeChange,
                onObjectDetectionChange = onObjectDetectionChange,
                onHuntingAssistantEnabledChange = onHuntingAssistantEnabledChange,
                onHuntingAssistantCountryChange = onHuntingAssistantCountryChange,
                onShowHuntingHub = { showHuntingHub = true }
            )
        }
    }

    // Dialogs shown on top of settings (not replacing them)
    if (showLogDialog) {
        LogDialogContent(onDismiss = { showLogDialog = false })
    }

    if (showAboutDialog) {
        AboutDialogContent(onDismiss = { showAboutDialog = false })
    }

    if (showWhatsNewDialog) {
        WhatsNewDialog(onDismiss = { showWhatsNewDialog = false })
    }

    if (showHuntingHub) {
        HuntingHubScreen(
            onClose = { showHuntingHub = false },
            selectedCountry = huntingAssistantCountry
        )
    }

    if (showLanguageDialog) {
        LanguageDialog(
            onDismiss = { showLanguageDialog = false },
            onLanguageSelected = { languageCode ->
                LocaleHelper.setLocale(languageCode)
            }
        )
    }
}

@Composable
private fun MainSettingsPage(
    paddingValues: PaddingValues,
    onNavigateToConnection: () -> Unit,
    onNavigateToCamera: () -> Unit,
    onNavigateToAppFeatures: () -> Unit,
    onShowThermalSettings: () -> Unit,
    onShowLog: () -> Unit,
    onShowAbout: () -> Unit,
    onShowWhatsNew: () -> Unit,
    onShowLanguage: () -> Unit,
    onShowSupport: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            // Inside the scroll: content passes behind the dock but can scroll clear of it.
            .padding(bottom = com.noxvision.app.ui.components.LocalDockPadding.current),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Each row shows the current value, as in the design mockup.
        val context = androidx.compose.ui.platform.LocalContext.current
        val connectionValue = "${CameraSettings.getWifiSsid(context)} · ${CameraSettings.getCameraIp(context)}"
        val thermalValue = String.format(
            androidx.compose.ui.platform.LocalConfiguration.current.locales[0],
            "ε %.2f · %d m",
            CameraSettings.getEmissivity(context),
            CameraSettings.getDistance(context).toInt()
        )
        val nightModeValue = stringResource(R.string.night_mode_title) + " · " + stringResource(
            when (CameraSettings.getNightMode(context)) {
                NightMode.OFF -> R.string.night_mode_off
                NightMode.ON -> R.string.night_mode_on
                NightMode.AUTO -> R.string.night_mode_auto
            }
        )

        // ═══════════════════════════════════════════════════════════
        // HAUPTKATEGORIEN
        // ═══════════════════════════════════════════════════════════

        SettingsCategoryCard(
            icon = Icons.Filled.Wifi,
            title = stringResource(R.string.connection),
            subtitle = connectionValue,
            onClick = onNavigateToConnection
        )

        SettingsCategoryCard(
            icon = Icons.Filled.CameraAlt,
            title = stringResource(R.string.camera),
            subtitle = stringResource(R.string.camera_subtitle),
            onClick = onNavigateToCamera
        )

        SettingsCategoryCard(
            icon = Icons.Filled.Thermostat,
            title = stringResource(R.string.thermal_settings),
            subtitle = thermalValue,
            onClick = onShowThermalSettings
        )

        SettingsCategoryCard(
            icon = Icons.Filled.AutoAwesome,
            title = stringResource(R.string.app_features),
            subtitle = nightModeValue,
            onClick = onNavigateToAppFeatures
        )

        SettingsCategoryCard(
            icon = Icons.Filled.Language,
            title = stringResource(R.string.language),
            subtitle = LocaleHelper.getSelectedLanguageDisplayName(),
            onClick = onShowLanguage
        )

        if (onShowSupport != null) {
            SettingsCategoryCard(
                icon = Icons.Filled.Favorite,
                title = stringResource(R.string.support_title),
                subtitle = stringResource(R.string.support_menu_subtitle),
                onClick = onShowSupport
            )
        }

        HorizontalDivider(
            color = NightColors.surface,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        // ═══════════════════════════════════════════════════════════
        // SYSTEM & INFO
        // ═══════════════════════════════════════════════════════════

        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.system_info)
        )

        SettingsActionItem(
            icon = Icons.Filled.Description,
            title = stringResource(R.string.system_log),
            onClick = onShowLog
        )

        SettingsActionItem(
            icon = Icons.Filled.NewReleases,
            title = stringResource(R.string.whats_new),
            onClick = onShowWhatsNew
        )

        SettingsActionItem(
            icon = Icons.Filled.Info,
            title = stringResource(R.string.about_noxvision),
            onClick = onShowAbout
        )

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun SettingsCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button),
        colors = CardDefaults.cardColors(containerColor = NightColors.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = NightColors.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = NightColors.onSurface,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp
                )
                Text(
                    text = subtitle,
                    color = NightColors.onBackground,
                    fontSize = 12.sp
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = NightColors.onBackground
            )
        }
    }
}

@Composable
private fun SettingsActionItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Button)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = NightColors.onSurface,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            color = NightColors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = NightColors.onBackground
        )
    }
}

// ═══════════════════════════════════════════════════════════
// CONNECTION SETTINGS PAGE
// ═══════════════════════════════════════════════════════════

@Composable
private fun ConnectionSettingsPage(
    paddingValues: PaddingValues,
    cameraIp: String,
    onCameraIpChange: (String) -> Unit,
    onWifiSsidChange: (String) -> Unit,
    onWifiPasswordChange: (String) -> Unit,
    onHttpPortChange: (Int) -> Unit,
    onAutoConnectChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var editingIp by remember { mutableStateOf(cameraIp) }
    var ipError by remember { mutableStateOf(false) }
    var editingSsid by remember { mutableStateOf(CameraSettings.getWifiSsid(context)) }
    var editingPassword by remember { mutableStateOf(CameraSettings.getWifiPassword(context)) }
    var editingPort by remember { mutableStateOf(CameraSettings.getHttpPort(context).toString()) }
    var autoConnectEnabled by remember { mutableStateOf(CameraSettings.isAutoConnectEnabled(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            // Inside the scroll: content passes behind the dock but can scroll clear of it.
            .padding(bottom = com.noxvision.app.ui.components.LocalDockPadding.current),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // IP-Adresse
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Router,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.camera_address)
        )

        OutlinedTextField(
            value = editingIp,
            onValueChange = { newValue ->
                editingIp = newValue
                ipError = !CameraSettings.isValidIp(newValue)
            },
            label = { Text(stringResource(R.string.ip_address)) },
            isError = ipError,
            supportingText = {
                if (ipError) {
                    Text(text = stringResource(R.string.invalid_ip), color = NightColors.error)
                }
            },
            trailingIcon = {
                if (editingIp != cameraIp && !ipError) {
                    IconButton(onClick = { onCameraIpChange(editingIp) }) {
                        Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.save), tint = NightColors.success)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = nightTextFieldColors()
        )

        if (editingIp != CameraSettings.getDefaultIp()) {
            TextButton(
                onClick = {
                    editingIp = CameraSettings.getDefaultIp()
                    ipError = false
                    onCameraIpChange(CameraSettings.getDefaultIp())
                }
            ) {
                Text(text = stringResource(R.string.reset_to_default, CameraSettings.getDefaultIp()), color = NightColors.primary, fontSize = 12.sp)
            }
        }

        OutlinedTextField(
            value = editingPort,
            onValueChange = {
                if (it.all { char -> char.isDigit() }) {
                    editingPort = it
                    it.toIntOrNull()?.let { port -> onHttpPortChange(port) }
                }
            },
            label = { Text(stringResource(R.string.http_api_port)) },
            supportingText = { Text(stringResource(R.string.default_port)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = nightTextFieldColors()
        )

        HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 8.dp))

        // WiFi Auto-Connect
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Wifi,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.wifi_auto_connect)
        )

        SettingsToggleRow(
            icon = Icons.Filled.Wifi,
            label = stringResource(R.string.auto_connect),
            checked = autoConnectEnabled,
            onCheckedChange = {
                autoConnectEnabled = it
                onAutoConnectChange(it)
            }
        )

        if (autoConnectEnabled) {
            OutlinedTextField(
                value = editingSsid,
                onValueChange = {
                    editingSsid = it
                    onWifiSsidChange(it)
                },
                label = { Text(stringResource(R.string.wifi_ssid)) },
                supportingText = { Text(stringResource(R.string.wifi_ssid_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = nightTextFieldColors()
            )

            OutlinedTextField(
                value = editingPassword,
                onValueChange = {
                    editingPassword = it
                    onWifiPasswordChange(it)
                },
                label = { Text(stringResource(R.string.wifi_password)) },
                supportingText = { Text(stringResource(R.string.wifi_password_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = nightTextFieldColors()
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ═══════════════════════════════════════════════════════════
// CAMERA SETTINGS PAGE
// ═══════════════════════════════════════════════════════════

@Composable
private fun CameraSettingsPage(
    paddingValues: PaddingValues,
    audioEnabled: Boolean,
    hotspotEnabled: Boolean,
    brightness: Int,
    contrast: Int,
    crosshairEnabled: Boolean,
    crosshairStyle: CrosshairStyle,
    deviceReticleEnabled: Boolean,
    deviceReticleSupported: Boolean,
    deviceReticleKnownUnsupported: Boolean,
    deviceReticleConnected: Boolean,
    deviceReticleType: Int,
    deviceReticleColor: DeviceReticleColor,
    deviceReticleBrightness: Int,
    enhancementEnabled: Boolean,
    onAudioChange: (Boolean) -> Unit,
    onHotspotChange: (Boolean) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onContrastChange: (Int) -> Unit,
    onCrosshairEnabledChange: (Boolean) -> Unit,
    onCrosshairStyleChange: (CrosshairStyle) -> Unit,
    onDeviceReticleEnabledChange: (Boolean) -> Unit,
    onDeviceReticleTypeChange: (Int) -> Unit,
    onDeviceReticleColorChange: (DeviceReticleColor) -> Unit,
    onDeviceReticleBrightnessChange: (Int) -> Unit,
    onEnhancementChange: (Boolean) -> Unit,
    onShowThermalSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            // Inside the scroll: content passes behind the dock but can scroll clear of it.
            .padding(bottom = com.noxvision.app.ui.components.LocalDockPadding.current),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Audio & Anzeige
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.audio_display)
        )

        SettingsToggleRow(
            icon = if (audioEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            label = stringResource(R.string.enable_audio),
            checked = audioEnabled,
            onCheckedChange = onAudioChange
        )

        SettingsToggleRow(
            icon = Icons.Filled.MyLocation,
            label = stringResource(R.string.show_hotspot),
            checked = hotspotEnabled,
            onCheckedChange = onHotspotChange
        )

        HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 8.dp))

        // Crosshair: app overlay + device reticle
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.CenterFocusStrong,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.crosshair_settings)
        )

        SettingsToggleRow(
            icon = Icons.Filled.CenterFocusStrong,
            label = stringResource(R.string.enable_crosshair),
            checked = crosshairEnabled,
            onCheckedChange = onCrosshairEnabledChange
        )

        Text(
            text = stringResource(R.string.app_crosshair_hint),
            fontSize = 12.sp,
            color = NightColors.onBackground.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )

        if (crosshairEnabled) {
            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp)) {
                Text(
                    text = stringResource(R.string.crosshair_style),
                    fontSize = 12.sp,
                    color = NightColors.onBackground,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CrosshairStyle.entries.forEach { style ->
                        FilterChip(
                            selected = crosshairStyle == style,
                            onClick = { onCrosshairStyleChange(style) },
                            label = { Text(stringResource(style.displayNameRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NightColors.primaryDim,
                                selectedLabelColor = NightColors.onSurface
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val deviceReticleInteractive = deviceReticleConnected &&
            deviceReticleSupported &&
            !deviceReticleKnownUnsupported
        val deviceReticleMuted = deviceReticleKnownUnsupported ||
            (!deviceReticleConnected && !deviceReticleSupported)
        val sectionTint = if (deviceReticleMuted) {
            NightColors.onBackground.copy(alpha = 0.5f)
        } else {
            NightColors.primary
        }

        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Adjust,
                    contentDescription = null,
                    tint = sectionTint,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.device_reticle_settings)
        )

        SettingsToggleRow(
            icon = Icons.Filled.Adjust,
            label = stringResource(R.string.enable_device_reticle),
            checked = deviceReticleEnabled,
            enabled = deviceReticleInteractive,
            onCheckedChange = onDeviceReticleEnabledChange
        )

        Text(
            text = stringResource(R.string.device_reticle_hint),
            fontSize = 12.sp,
            color = NightColors.onBackground.copy(alpha = if (deviceReticleMuted) 0.5f else 0.7f),
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )

        when {
            deviceReticleKnownUnsupported -> {
                Text(
                    text = stringResource(R.string.device_reticle_unsupported_hint),
                    fontSize = 12.sp,
                    color = NightColors.onBackground.copy(alpha = 0.5f),
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }
            deviceReticleSupported && deviceReticleConnected -> {
                Text(
                    text = stringResource(R.string.device_reticle_experimental_hint),
                    fontSize = 12.sp,
                    color = NightColors.onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }
            !deviceReticleConnected -> {
                Text(
                    text = stringResource(R.string.device_reticle_connect_hint),
                    fontSize = 12.sp,
                    color = NightColors.onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                )
            }
        }

        if (deviceReticleEnabled && deviceReticleInteractive) {
            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp)) {
                Text(
                    text = stringResource(R.string.device_reticle_type),
                    fontSize = 12.sp,
                    color = NightColors.onBackground,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..5).forEach { type ->
                        FilterChip(
                            selected = deviceReticleType == type,
                            onClick = { onDeviceReticleTypeChange(type) },
                            enabled = deviceReticleInteractive,
                            label = { Text("$type") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NightColors.primaryDim,
                                selectedLabelColor = NightColors.onSurface
                            )
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                Text(
                    text = stringResource(R.string.device_reticle_color),
                    fontSize = 12.sp,
                    color = NightColors.onBackground,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceReticleColor.entries.forEach { color ->
                        FilterChip(
                            selected = deviceReticleColor == color,
                            onClick = { onDeviceReticleColorChange(color) },
                            enabled = deviceReticleInteractive,
                            label = { Text(stringResource(color.displayNameRes())) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NightColors.primaryDim,
                                selectedLabelColor = NightColors.onSurface
                            )
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                Text(
                    text = stringResource(R.string.device_reticle_brightness),
                    fontSize = 12.sp,
                    color = NightColors.onBackground,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..5).forEach { level ->
                        FilterChip(
                            selected = deviceReticleBrightness == level,
                            onClick = { onDeviceReticleBrightnessChange(level) },
                            enabled = deviceReticleInteractive,
                            label = {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text("$level")
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NightColors.primaryDim,
                                selectedLabelColor = NightColors.onSurface
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 8.dp))

        // Bildeinstellungen
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Brightness6,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.image_settings)
        )

        // Helligkeit
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Brightness6, contentDescription = null, tint = NightColors.onSurface)
                Text(text = stringResource(R.string.brightness), color = NightColors.onSurface)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..5).forEach { level ->
                    FilterChip(
                        selected = brightness == level,
                        onClick = { onBrightnessChange(level) },
                        label = {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("$level")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Kontrast
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Contrast, contentDescription = null, tint = NightColors.onSurface)
                Text(text = stringResource(R.string.contrast), color = NightColors.onSurface)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..5).forEach { level ->
                    FilterChip(
                        selected = contrast == level,
                        onClick = { onContrastChange(level) },
                        label = {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text("$level")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 8.dp))

        // Image enhancement
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.AutoFixHigh,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.image_enhancement)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = NightColors.surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingsToggleRow(
                    icon = Icons.Filled.AutoFixHigh,
                    label = stringResource(R.string.enable_image_enhancement),
                    checked = enhancementEnabled,
                    onCheckedChange = onEnhancementChange
                )

                if (enhancementEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.image_enhancement_desc),
                        color = NightColors.onBackground,
                        fontSize = 12.sp
                    )
                }
            }
        }

        HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 8.dp))

        // Thermal Settings Link
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Thermostat,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.advanced)
        )

        Button(
            onClick = onShowThermalSettings,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NightColors.primary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Filled.Thermostat, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.thermal_settings))
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ═══════════════════════════════════════════════════════════
// APP FEATURES PAGE
// ═══════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppFeaturesPage(
    paddingValues: PaddingValues,
    objectDetectionEnabled: Boolean,
    huntingAssistantEnabled: Boolean,
    huntingAssistantCountry: HuntingAssistantCountry,
    nightMode: NightMode,
    nightModeAutoLocationKnown: Boolean,
    onNightModeChange: (NightMode) -> Unit,
    onObjectDetectionChange: (Boolean) -> Unit,
    onHuntingAssistantEnabledChange: (Boolean) -> Unit,
    onHuntingAssistantCountryChange: (HuntingAssistantCountry) -> Unit,
    onShowHuntingHub: () -> Unit
) {
    var countryExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
            // Inside the scroll: content passes behind the dock but can scroll clear of it.
            .padding(bottom = com.noxvision.app.ui.components.LocalDockPadding.current),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Appearance: red-light mode
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.DarkMode,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.appearance)
        )

        NoxCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.night_mode_title),
                    style = NoxTheme.type.body,
                    color = NoxTheme.colors.onBackground
                )
                Text(
                    text = stringResource(R.string.night_mode_description),
                    style = NoxTheme.type.bodySmall,
                    color = NoxTheme.colors.onSurfaceMuted
                )
                val modes = NightMode.entries
                NoxSegmentedControl(
                    options = modes.map { mode ->
                        when (mode) {
                            NightMode.OFF -> stringResource(R.string.night_mode_off)
                            NightMode.ON -> stringResource(R.string.night_mode_on)
                            NightMode.AUTO -> stringResource(R.string.night_mode_auto)
                        }
                    },
                    selectedIndex = modes.indexOf(nightMode),
                    onSelect = { onNightModeChange(modes[it]) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (nightMode == NightMode.AUTO) {
                    Text(
                        text = stringResource(
                            if (nightModeAutoLocationKnown) R.string.night_mode_auto_hint
                            else R.string.night_mode_auto_no_location
                        ),
                        style = NoxTheme.type.bodySmall,
                        color = if (nightModeAutoLocationKnown) NoxTheme.colors.onSurfaceMuted
                        else NoxTheme.colors.warning
                    )
                }
            }
        }

        // Hunting Assistant
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Forest,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.hunting)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = NightColors.surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingsToggleRow(
                    icon = Icons.Filled.Forest,
                    label = stringResource(R.string.enable_hunting_assistant),
                    checked = huntingAssistantEnabled,
                    onCheckedChange = onHuntingAssistantEnabledChange
                )

                if (huntingAssistantEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.hunting_assistant_subtitle),
                        color = NightColors.onBackground,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsCategoryCard(
                        icon = Icons.Filled.Forest,
                        title = stringResource(R.string.hunting_assistant),
                        subtitle = stringResource(R.string.hunting_assistant_subtitle),
                        onClick = onShowHuntingHub
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ExposedDropdownMenuBox(
                        expanded = countryExpanded,
                        onExpandedChange = { countryExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = stringResource(huntingAssistantCountry.displayNameRes),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.hunting_country)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true),
                            colors = nightTextFieldColors()
                        )

                        ExposedDropdownMenu(
                            expanded = countryExpanded,
                            onDismissRequest = { countryExpanded = false }
                        ) {
                            HuntingAssistantCountry.entries.forEach { country ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(country.displayNameRes)) },
                                    onClick = {
                                        onHuntingAssistantCountryChange(country)
                                        countryExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    if (!huntingAssistantCountry.supportsGermanSeasons) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(
                                R.string.hunting_seasons_not_available_for_country,
                                stringResource(huntingAssistantCountry.displayNameRes)
                            ),
                            color = NightColors.onBackground,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 8.dp))

        // AI Features
        SettingsSectionHeader(
            icon = {
                Icon(
                    Icons.Filled.Psychology,
                    contentDescription = null,
                    tint = NightColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            title = stringResource(R.string.ai_features)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = NightColors.surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SettingsToggleRow(
                    icon = Icons.Filled.Visibility,
                    label = stringResource(R.string.ai_object_detection),
                    checked = objectDetectionEnabled,
                    onCheckedChange = onObjectDetectionChange
                )

                if (objectDetectionEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.ai_detection_desc),
                        color = NightColors.onBackground,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ═══════════════════════════════════════════════════════════
@Composable
private fun nightTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NightColors.primary,
    unfocusedBorderColor = NightColors.onBackground,
    focusedLabelColor = NightColors.primary,
    unfocusedLabelColor = NightColors.onBackground,
    cursorColor = NightColors.primary,
    focusedTextColor = NightColors.onSurface,
    unfocusedTextColor = NightColors.onSurface,
    focusedSupportingTextColor = NightColors.onBackground,
    unfocusedSupportingTextColor = NightColors.onBackground
)

@Composable
private fun DeviceReticleColor.displayNameRes(): Int = when (this) {
    DeviceReticleColor.BLACK -> R.string.device_reticle_color_black
    DeviceReticleColor.WHITE -> R.string.device_reticle_color_white
    DeviceReticleColor.YELLOW -> R.string.device_reticle_color_yellow
    DeviceReticleColor.GREEN -> R.string.device_reticle_color_green
    DeviceReticleColor.BLUE -> R.string.device_reticle_color_blue
    DeviceReticleColor.RED -> R.string.device_reticle_color_red
}
