package com.noxvision.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.noxvision.app.CameraSettings
import com.noxvision.app.R
import com.noxvision.app.WhatsNewRepository
import com.noxvision.app.camera.SessionEvent
import com.noxvision.app.isKnownReticleUnsupported
import com.noxvision.app.getCapabilities
import com.noxvision.app.ui.components.DockConnectState
import com.noxvision.app.ui.components.DockItem
import com.noxvision.app.ui.components.LocalDockPadding
import com.noxvision.app.ui.components.NoxBottomDock
import com.noxvision.app.ui.dialogs.GalleryScreen
import com.noxvision.app.ui.onboarding.OnboardingScreen
import com.noxvision.app.ui.support.SupportScreen
import com.noxvision.app.ui.dialogs.WhatsNewDialog
import com.noxvision.app.ui.hunting.HuntingHubScreen
import com.noxvision.app.ui.live.LiveScreen
import com.noxvision.app.ui.theme.NoxTheme
import com.noxvision.app.util.AppLogger
import com.noxvision.app.util.findActivity
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// ==================== Routes ====================

@Serializable
data object LiveRoute

@Serializable
data object GalleryRoute

@Serializable
data object RevierRoute

@Serializable
data object MoreRoute

@Serializable
data object ThermalRoute

@Serializable
data object SupportRoute

private data class TopLevelTab(
    val route: Any,
    val routeClass: KClass<*>,
    val icon: ImageVector,
    val labelRes: Int
)

/** Navigate to a bottom-bar tab: one copy per tab, state kept when switching back. */
private fun NavController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * App shell: bottom navigation (Live, Gallery, Hunt, More) around a NavHost. The navigation
 * bar is hidden on the live view in landscape so the video gets the full screen.
 */
@Composable
fun NoxApp(viewModel: LiveViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val controls by viewModel.controls.collectAsState()
    val stream by viewModel.stream.collectAsState()
    val nightMode by viewModel.nightMode.collectAsState()
    val autoNightLocationKnown by viewModel.autoNightLocationKnown.collectAsState()
    val tipsAvailable by viewModel.tipsAvailable.collectAsState()
    val selectNightMode = rememberNightModeSelector(viewModel)

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var galleryRefreshKey by rememberSaveable { mutableIntStateOf(0) }

    val tabs = buildList {
        add(TopLevelTab(LiveRoute, LiveRoute::class, Icons.Filled.Videocam, R.string.nav_live))
        add(TopLevelTab(GalleryRoute, GalleryRoute::class, Icons.Filled.PhotoLibrary, R.string.gallery))
        if (controls.huntingAssistantEnabled) {
            add(TopLevelTab(RevierRoute, RevierRoute::class, Icons.Filled.Forest, R.string.nav_revier))
        }
        add(TopLevelTab(MoreRoute, MoreRoute::class, Icons.Filled.MoreHoriz, R.string.nav_more))
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val onLive = destination?.hasRoute(LiveRoute::class) == true
    val onThermal = destination?.hasRoute(ThermalRoute::class) == true
    val onSupport = destination?.hasRoute(SupportRoute::class) == true
    // While a stream is open the live HUD has its own buttons (gallery, settings, disconnect),
    // so the bar is hidden and the picture gets the full screen. Without a stream it stays.
    val showNavigationBar = !onThermal && !onSupport && !(onLive && (isLandscape || stream.isPlaying))

    // First start: full-screen setup (camera Wi-Fi, IP, features) instead of the old dialog.
    var showOnboarding by rememberSaveable { mutableStateOf(CameraSettings.isFirstRun(context)) }

    AppSideEffects(viewModel, onMediaSaved = { galleryRefreshKey++ }, firstRun = showOnboarding)

    Scaffold(
        containerColor = NoxTheme.colors.background,
        // Screens handle their own top insets; the bar handles the bottom one.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showNavigationBar) {
                NoxBottomDock(
                    items = tabs.map { tab ->
                        DockItem(
                            icon = tab.icon,
                            label = stringResource(tab.labelRes),
                            selected = destination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true,
                            onClick = { navController.navigateToTab(tab.route) }
                        )
                    },
                    connectState = when {
                        stream.isConnecting -> DockConnectState.CONNECTING
                        stream.error != null -> DockConnectState.ERROR
                        else -> DockConnectState.IDLE
                    },
                    connectLabel = stringResource(R.string.connect),
                    cancelLabel = stringResource(R.string.cancel),
                    onConnectClick = {
                        // Connecting always lands on the live view, where the progress is shown.
                        if (!onLive) navController.navigateToTab(LiveRoute)
                        viewModel.toggleConnection()
                    }
                )
            }
        }
    ) { padding ->
        // Content runs behind the translucent dock; screens pad their scroll content by
        // LocalDockPadding instead, so it shows through the dock while scrolling.
        CompositionLocalProvider(LocalDockPadding provides padding.calculateBottomPadding()) {
        NavHost(
            navController = navController,
            startDestination = LiveRoute,
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .consumeWindowInsets(padding)
        ) {
            composable<LiveRoute> {
                LiveScreen(
                    viewModel = viewModel,
                    isLandscape = isLandscape,
                    onOpenGallery = { navController.navigateToTab(GalleryRoute) },
                    onOpenSettings = { navController.navigateToTab(MoreRoute) },
                    onMediaSaved = { galleryRefreshKey++ },
                    mediaRefreshKey = galleryRefreshKey,
                    onOpenSupport = { navController.navigate(SupportRoute) }
                )
            }
            composable<GalleryRoute> {
                GalleryScreen(
                    baseUrl = remember(controls.cameraIp) { viewModel.cameraBaseUrl() },
                    refreshKey = galleryRefreshKey
                )
            }
            composable<RevierRoute> {
                HuntingHubScreen(
                    onClose = { navController.navigateToTab(LiveRoute) },
                    selectedCountry = controls.huntingAssistantCountry
                )
            }
            composable<MoreRoute> {
                val deviceInfo = stream.deviceInfo
                val capabilities = remember(deviceInfo) { deviceInfo?.getCapabilities() }
                SettingsScreen(
                    audioEnabled = controls.audioEnabled,
                    hotspotEnabled = controls.hotspotEnabled,
                    brightness = controls.brightness,
                    contrast = controls.contrast,
                    crosshairEnabled = controls.crosshairEnabled,
                    crosshairStyle = controls.crosshairStyle,
                    deviceReticleEnabled = controls.deviceReticleEnabled,
                    deviceReticleSupported = capabilities?.reticle?.hasDeviceReticle == true,
                    deviceReticleKnownUnsupported = deviceInfo?.isKnownReticleUnsupported() == true,
                    deviceReticleConnected = stream.isPlaying,
                    deviceReticleType = controls.deviceReticleType,
                    deviceReticleColor = controls.deviceReticleColor,
                    deviceReticleBrightness = controls.deviceReticleBrightness,
                    enhancementEnabled = controls.enhancementEnabled,
                    objectDetectionEnabled = controls.objectDetectionEnabled,
                    huntingAssistantEnabled = controls.huntingAssistantEnabled,
                    huntingAssistantCountry = controls.huntingAssistantCountry,
                    cameraIp = controls.cameraIp,
                    onClose = { navController.navigateToTab(LiveRoute) },
                    onAudioChange = viewModel::setAudio,
                    onHotspotChange = viewModel::setHotspot,
                    onBrightnessChange = viewModel::setBrightness,
                    onContrastChange = viewModel::setContrast,
                    onCrosshairEnabledChange = viewModel::setCrosshairEnabled,
                    onCrosshairStyleChange = viewModel::setCrosshairStyle,
                    onDeviceReticleEnabledChange = viewModel::setDeviceReticleEnabled,
                    onDeviceReticleTypeChange = viewModel::setDeviceReticleType,
                    onDeviceReticleColorChange = viewModel::setDeviceReticleColor,
                    onDeviceReticleBrightnessChange = viewModel::setDeviceReticleBrightness,
                    onEnhancementChange = viewModel::setEnhancement,
                    onObjectDetectionChange = viewModel::setObjectDetection,
                    onHuntingAssistantEnabledChange = viewModel::setHuntingAssistantEnabled,
                    onHuntingAssistantCountryChange = viewModel::setHuntingAssistantCountry,
                    onCameraIpChange = viewModel::setCameraIp,
                    onShowThermalSettings = { navController.navigate(ThermalRoute) },
                    onWifiSsidChange = viewModel::setWifiSsid,
                    onWifiPasswordChange = viewModel::setWifiPassword,
                    onHttpPortChange = viewModel::setHttpPort,
                    onAutoConnectChange = viewModel::setAutoConnect,
                    nightMode = nightMode,
                    nightModeAutoLocationKnown = autoNightLocationKnown,
                    onNightModeChange = selectNightMode,
                    showBackOnMain = false,
                    // Hidden until Play offers the tip products.
                    onShowSupport = if (tipsAvailable) {
                        { navController.navigate(SupportRoute) }
                    } else {
                        null
                    }
                )
            }
            composable<SupportRoute> {
                SupportScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
            }
            composable<ThermalRoute> {
                val deviceInfo = stream.deviceInfo
                ThermalSettingsScreen(
                    deviceInfo = deviceInfo,
                    capabilities = remember(deviceInfo) { deviceInfo?.getCapabilities() },
                    emissivity = controls.emissivity,
                    measureDistance = controls.measureDistance,
                    humidity = controls.humidity,
                    reflectTemperature = controls.reflectTemperature,
                    isShutterInProgress = controls.isShutterInProgress,
                    onClose = { navController.popBackStack() },
                    onEmissivityChange = viewModel::setEmissivity,
                    onDistanceChange = viewModel::setMeasureDistance,
                    onHumidityChange = viewModel::setHumidity,
                    onReflectTempChange = viewModel::setReflectTemperature,
                    onShutterClick = viewModel::triggerShutter,
                    onApplySettings = viewModel::applyThermalSettings
                )
            }
        }
        }
    }

    if (showOnboarding) {
        OnboardingScreen(viewModel = viewModel) { connectNow ->
            CameraSettings.setFirstRunCompleted(context)
            CameraSettings.setLastVersionCode(context, appVersionCode(context))
            showOnboarding = false
            if (connectNow) viewModel.connect()
        }
    }
}

private fun appVersionCode(context: android.content.Context): Int = try {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode.toInt()
    } else {
        @Suppress("DEPRECATION")
        info.versionCode
    }
} catch (_: Exception) {
    1
}

/**
 * App-wide effects: what's-new dialog, runtime permissions, session toasts,
 * and stopping the stream when the app goes to the background.
 */
@Composable
private fun AppSideEffects(viewModel: LiveViewModel, onMediaSaved: () -> Unit, firstRun: Boolean) {
    val context = LocalContext.current
    // Configuration-aware resources (language changes recompose).
    val resources = LocalResources.current
    val controls by viewModel.controls.collectAsState()

    var showWhatsNewDialog by rememberSaveable { mutableStateOf(false) }

    val currentVersionCode = remember { appVersionCode(context) }

    LaunchedEffect(Unit) {
        // Runs again after a rotation (new activity); the ViewModel knows the real start.
        if (!viewModel.onAppLaunched()) return@LaunchedEffect
        AppLogger.log("App gestartet", AppLogger.LogType.INFO)
        // Finish tips that were paid while the app was closed, so Play does not refund them.
        viewModel.startTipJar()
        if (!firstRun) {
            val lastVersion = CameraSettings.getLastVersionCode(context)
            if (lastVersion != -1 && lastVersion < WhatsNewRepository.NOTES_VERSION_CODE) {
                showWhatsNewDialog = true
            } else {
                CameraSettings.setLastVersionCode(context, currentVersionCode)
                viewModel.autoConnectOnLaunch()
            }
        }
    }

    // Only runtime permissions need a request. Wi-Fi pairing needs no location, the hunting
    // screens request location themselves, and below Android 10 saving to the gallery needs
    // storage access.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (!result.values.all { it }) {
            Toast.makeText(context, resources.getString(R.string.permissions_required), Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { res ->
            Toast.makeText(context, resources.getString(res), Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is SessionEvent.ConnectManually -> resources.getString(R.string.wifi_connect_manually, event.ssid)
                SessionEvent.WifiFailed -> resources.getString(R.string.wifi_connection_failed)
                is SessionEvent.VideoSaved -> {
                    onMediaSaved()
                    resources.getString(R.string.video_saved_size, event.sizeKb.toInt())
                }
                SessionEvent.VideoTooSmall -> resources.getString(R.string.video_too_small)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    // Stop the stream when the app goes to the background; keep it across rotation.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onStop(
                    isChangingConfigurations = context.findActivity()?.isChangingConfigurations == true
                )
                Lifecycle.Event.ON_START -> viewModel.onStart()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showWhatsNewDialog) {
        WhatsNewDialog(onDismiss = {
            CameraSettings.setLastVersionCode(context, currentVersionCode)
            showWhatsNewDialog = false
        })
    }
}
