package com.noxvision.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.noxvision.app.CameraSettings
import com.noxvision.app.NightMode
import com.noxvision.app.R
import com.noxvision.app.ui.LiveViewModel
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.NoxSegmentedControl
import com.noxvision.app.ui.components.StatusDot
import com.noxvision.app.ui.theme.NoxShapes
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme

private const val STEP_COUNT = 4

/**
 * First-run setup as a full screen: welcome, camera Wi-Fi and IP, features, done.
 * Content is top-aligned and sized to what it shows; settings are saved when a step is left.
 *
 * @param onFinish called with `true` when the user wants to connect right away.
 */
@Composable
fun OnboardingScreen(viewModel: LiveViewModel, onFinish: (connectNow: Boolean) -> Unit) {
    val context = LocalContext.current
    val controls by viewModel.controls.collectAsState()
    val nightMode by viewModel.nightMode.collectAsState()
    val autoNightLocationKnown by viewModel.autoNightLocationKnown.collectAsState()
    val selectNightMode = com.noxvision.app.ui.rememberNightModeSelector(viewModel)

    var step by rememberSaveable { mutableIntStateOf(0) }
    var ssid by rememberSaveable { mutableStateOf(viewModel.wifiSsid()) }
    var password by rememberSaveable { mutableStateOf(CameraSettings.getWifiPassword(context)) }
    var ip by rememberSaveable { mutableStateOf(controls.cameraIp) }

    val ipValid = CameraSettings.isValidIp(ip.trim())
    val cameraStepValid = ssid.isNotBlank() && ipValid

    fun saveCamera() {
        viewModel.setWifiSsid(ssid.trim())
        viewModel.setWifiPassword(password)
        viewModel.setCameraIp(ip.trim())
    }

    fun next() {
        if (step == 1) saveCamera()
        if (step < STEP_COUNT - 1) step++
    }

    BackHandler(enabled = step > 0) { step-- }

    val colors = NoxTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = NoxSpacing.xl, vertical = NoxSpacing.l)
        ) {
            StepIndicator(current = step)
            Spacer(Modifier.height(NoxSpacing.xl))

            AnimatedContent(
                targetState = step,
                label = "onboardingStep",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { current ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NoxSpacing.l)
                ) {
                    when (current) {
                        0 -> WelcomeStep()
                        1 -> CameraStep(
                            ssid = ssid, onSsidChange = { ssid = it },
                            password = password, onPasswordChange = { password = it },
                            ip = ip, onIpChange = { ip = it }, ipValid = ipValid
                        )
                        2 -> FeaturesStep(
                            huntingEnabled = controls.huntingAssistantEnabled,
                            onHuntingChange = viewModel::setHuntingAssistantEnabled,
                            nightMode = nightMode,
                            autoLocationKnown = autoNightLocationKnown,
                            onNightModeChange = selectNightMode
                        )
                        else -> DoneStep()
                    }
                }
            }

            Spacer(Modifier.height(NoxSpacing.l))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step == STEP_COUNT - 1) {
                    TextButton(onClick = { onFinish(false) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.onboarding_later), color = colors.onSurface)
                    }
                    PrimaryButton(stringResource(R.string.onboarding_connect_now), Modifier.weight(1.4f)) { onFinish(true) }
                } else {
                    if (step > 0) {
                        TextButton(onClick = { step-- }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.back), color = colors.onSurface)
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    PrimaryButton(
                        text = stringResource(R.string.next),
                        modifier = Modifier.weight(1.4f),
                        enabled = step != 1 || cameraStepValid,
                        onClick = ::next
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = NoxTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = NoxShapes.medium,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceRaised,
            disabledContentColor = colors.onSurfaceMuted
        )
    ) { Text(text, style = NoxTheme.type.body) }
}

@Composable
private fun StepIndicator(current: Int) {
    val colors = NoxTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s), verticalAlignment = Alignment.CenterVertically) {
        repeat(STEP_COUNT) { index ->
            Box(
                Modifier
                    .height(4.dp)
                    .weight(1f)
                    .background(if (index <= current) colors.primary else colors.surfaceRaised, NoxShapes.pill)
            )
        }
    }
}

@Composable
private fun StepHeader(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
        Text(title, style = NoxTheme.type.title, color = NoxTheme.colors.onBackground)
        Text(text, style = NoxTheme.type.body, color = NoxTheme.colors.onSurfaceMuted)
    }
}

@Composable
private fun WelcomeStep() {
    StepHeader(stringResource(R.string.welcome_title), stringResource(R.string.onboarding_welcome_text))
    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.l)) {
            FeatureLine(Icons.Filled.Videocam, stringResource(R.string.onboarding_point_live))
            FeatureLine(Icons.Filled.DarkMode, stringResource(R.string.onboarding_point_redlight))
            FeatureLine(Icons.Filled.Forest, stringResource(R.string.onboarding_point_hunt))
        }
    }
}

@Composable
private fun FeatureLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
        Icon(icon, contentDescription = null, tint = NoxTheme.colors.primary, modifier = Modifier.size(24.dp))
        Text(text, style = NoxTheme.type.body, color = NoxTheme.colors.onBackground)
    }
}

@Composable
private fun CameraStep(
    ssid: String, onSsidChange: (String) -> Unit,
    password: String, onPasswordChange: (String) -> Unit,
    ip: String, onIpChange: (String) -> Unit, ipValid: Boolean
) {
    var showPassword by rememberSaveable { mutableStateOf(false) }
    val colors = NoxTheme.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.primary,
        focusedLabelColor = colors.primary,
        cursorColor = colors.primary,
        unfocusedBorderColor = colors.outline,
        focusedTextColor = colors.onBackground,
        unfocusedTextColor = colors.onBackground,
        unfocusedLabelColor = colors.onSurfaceMuted
    )

    StepHeader(stringResource(R.string.onboarding_camera_title), stringResource(R.string.onboarding_camera_text))

    OutlinedTextField(
        value = ssid,
        onValueChange = onSsidChange,
        label = { Text(stringResource(R.string.wifi_ssid)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = fieldColors
    )
    OutlinedTextField(
        value = password,
        onValueChange = onPasswordChange,
        label = { Text(stringResource(R.string.wifi_password)) },
        singleLine = true,
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
                Icon(
                    if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = stringResource(R.string.show_password)
                )
            }
        },
        supportingText = { Text(stringResource(R.string.wifi_password_hint)) },
        modifier = Modifier.fillMaxWidth(),
        colors = fieldColors
    )
    OutlinedTextField(
        value = ip,
        onValueChange = onIpChange,
        label = { Text(stringResource(R.string.ip_address)) },
        singleLine = true,
        isError = !ipValid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        supportingText = {
            Text(if (ipValid) stringResource(R.string.camera_ip_hint) else stringResource(R.string.invalid_ip))
        },
        modifier = Modifier.fillMaxWidth(),
        colors = fieldColors
    )
}

@Composable
private fun FeaturesStep(
    huntingEnabled: Boolean,
    onHuntingChange: (Boolean) -> Unit,
    nightMode: NightMode,
    autoLocationKnown: Boolean,
    onNightModeChange: (NightMode) -> Unit
) {
    val colors = NoxTheme.colors
    StepHeader(stringResource(R.string.onboarding_features_title), stringResource(R.string.welcome_hunting_toggle_hint))

    NoxCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = huntingEnabled, role = Role.Switch, onValueChange = onHuntingChange)
                .padding(NoxSpacing.l),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.enable_hunting_assistant), style = NoxTheme.type.body, color = colors.onBackground)
                Text(stringResource(R.string.onboarding_point_hunt), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
            }
            Switch(
                checked = huntingEnabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.primary, checkedThumbColor = colors.onPrimary)
            )
        }
    }

    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
            Text(stringResource(R.string.night_mode_title), style = NoxTheme.type.body, color = colors.onBackground)
            Text(stringResource(R.string.night_mode_description), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
            val modes = NightMode.entries
            NoxSegmentedControl(
                options = modes.map {
                    when (it) {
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
                    stringResource(if (autoLocationKnown) R.string.night_mode_auto_hint else R.string.night_mode_auto_no_location),
                    style = NoxTheme.type.bodySmall,
                    color = if (autoLocationKnown) colors.onSurfaceMuted else colors.warning
                )
            }
        }
    }
}

@Composable
private fun DoneStep() {
    StepHeader(stringResource(R.string.onboarding_done_title), stringResource(R.string.onboarding_done_text))
    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
            listOf(R.string.onboarding_check_power, R.string.onboarding_check_hotspot, R.string.onboarding_check_change_later).forEach { res ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
                    StatusDot(NoxTheme.colors.primary)
                    Text(stringResource(res), style = NoxTheme.type.body, color = NoxTheme.colors.onBackground)
                }
            }
        }
    }
}
