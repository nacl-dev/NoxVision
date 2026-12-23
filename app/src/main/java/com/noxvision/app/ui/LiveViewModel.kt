package com.noxvision.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.noxvision.app.CameraApiClient
import com.noxvision.app.CommandResult
import com.noxvision.app.R
import com.noxvision.app.CameraSettings
import com.noxvision.app.CrosshairStyle
import com.noxvision.app.DeviceInfo
import com.noxvision.app.DeviceReticleColor
import com.noxvision.app.HuntingAssistantCountry
import com.noxvision.app.NightMode
import com.noxvision.app.billing.TipJar
import com.noxvision.app.billing.TipJarState
import com.noxvision.app.billing.TipOffer
import com.noxvision.app.camera.CameraSession
import com.noxvision.app.camera.StreamStatus
import com.noxvision.app.camera.CameraSessionController
import com.noxvision.app.camera.CameraSessionFactory
import com.noxvision.app.camera.SessionEvent
import com.noxvision.app.camera.StreamState
import com.noxvision.app.detection.DetectedObject
import com.noxvision.app.detection.ThermalObjectDetector
import com.noxvision.app.getCapabilities
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.location.HuntingLocationManager
import com.noxvision.app.hunting.sun.SunCalculator
import com.noxvision.app.isKnownReticleUnsupported
import com.noxvision.app.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.TimeZone
import kotlin.time.Duration.Companion.minutes

private const val DEVICE_RETICLE_TAG = "DeviceReticle"
private val AUTO_NIGHT_CHECK_INTERVAL = 1.minutes
private const val SUPPORT_HINT_AFTER_SESSIONS = 20

/** Camera and app settings shown and changed on the live screen and its settings dialogs. */
data class CameraControls(
    val palette: String,
    val loadingPaletteId: String? = null,
    val hotspotEnabled: Boolean,
    val brightness: Int,
    val contrast: Int,
    val enhancementEnabled: Boolean,
    val audioEnabled: Boolean = true,
    /** Camera zoom in tenths (10 = 1.0x … 40 = 4.0x). */
    val zoomLevel: Float = 10f,
    val crosshairEnabled: Boolean,
    val crosshairStyle: CrosshairStyle,
    /** Blurred stream copy filling the letterbox areas around the video. */
    val ambientBackdrop: Boolean = true,
    val deviceReticleEnabled: Boolean,
    val deviceReticleType: Int = 1,
    val deviceReticleColor: DeviceReticleColor = DeviceReticleColor.WHITE,
    val deviceReticleBrightness: Int = 3,
    val objectDetectionEnabled: Boolean = false,
    val emissivity: Float,
    val measureDistance: Float,
    val humidity: Float,
    val reflectTemperature: Float,
    val isShutterInProgress: Boolean = false,
    /** False once the connected camera answered that it has no NUC endpoint. */
    val nucSupported: Boolean = true,
    val cameraIp: String,
    val huntingAssistantEnabled: Boolean,
    val huntingAssistantCountry: HuntingAssistantCountry
)

/**
 * State holder for the live screen. Survives configuration changes, so the stream, a running
 * recording and the loaded detection model are kept when the device rotates.
 */
class LiveViewModel @JvmOverloads constructor(
    application: Application,
    sessionFactory: CameraSessionFactory = ::CameraSession
) : AndroidViewModel(application) {

    private val app: Application get() = getApplication()

    private val session: CameraSessionController =
        sessionFactory(application, viewModelScope, ::onCameraIdentified)

    val stream: StateFlow<StreamState> = session.state
    val events: SharedFlow<SessionEvent> = session.events

    private val _controls = MutableStateFlow(loadControls())
    val controls: StateFlow<CameraControls> = _controls.asStateFlow()

    private var wasPlayingBeforeStop = false

    // ==================== Red-light mode ====================

    private val _nightMode = MutableStateFlow(CameraSettings.getNightMode(application))
    val nightMode: StateFlow<NightMode> = _nightMode.asStateFlow()

    private val _autoNightLocationKnown = MutableStateFlow(true)

    /** False when AUTO is selected but no location is known yet. */
    val autoNightLocationKnown: StateFlow<Boolean> = _autoNightLocationKnown.asStateFlow()

    /** Bumped when a new location is stored, so AUTO re-evaluates at once. */
    private val _sunLocationVersion = MutableStateFlow(0)

    /** Whether the red-light palette is active right now. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val redLightActive: StateFlow<Boolean> = combine(_nightMode, _sunLocationVersion) { mode, _ -> mode }
        .flatMapLatest { mode ->
            when (mode) {
                NightMode.OFF -> flowOf(false)
                NightMode.ON -> flowOf(true)
                NightMode.AUTO -> flow {
                    while (true) {
                        emit(isNightAtLastLocation())
                        delay(AUTO_NIGHT_CHECK_INTERVAL)
                    }
                }
            }
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _nightMode.value == NightMode.ON)

    fun setNightMode(mode: NightMode) {
        _nightMode.value = mode
        CameraSettings.setNightMode(app, mode)
    }

    /**
     * Fetches an approximate position once and stores it for the sun calculation.
     * Call after the location permission was granted (setup or settings).
     */
    fun updateSunLocation() {
        viewModelScope.launch {
            val location = HuntingLocationManager(app).getApproximateLocation()
            if (location != null) {
                CameraSettings.setSunLocation(app, location.latitude, location.longitude)
                _sunLocationVersion.update { it + 1 }
            } else {
                AppLogger.log("Red-light auto: location not available", AppLogger.LogType.INFO)
                _autoNightLocationKnown.value = CameraSettings.getSunLocation(app) != null
            }
        }
    }

    /**
     * Location for the sun calculation: the stored approximate position, else the location of
     * the last weather lookup.
     */
    private suspend fun isNightAtLastLocation(): Boolean {
        val location = CameraSettings.getSunLocation(app) ?: withContext(Dispatchers.IO) {
            try {
                HuntingDatabase.getDatabase(app).weatherDao().getCachedWeather()?.let { it.latitude to it.longitude }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }
        _autoNightLocationKnown.value = location != null
        location ?: return false
        return SunCalculator.isNight(
            System.currentTimeMillis(),
            location.first,
            location.second,
            TimeZone.getDefault()
        )
    }

    private val detectorMutex = Mutex()
    private var detector: ThermalObjectDetector? = null

    private val api: CameraApiClient get() = session.api

    private fun loadControls() = CameraControls(
        palette = CameraSettings.getPalette(app),
        hotspotEnabled = CameraSettings.isHotspotEnabled(app),
        brightness = CameraSettings.getBrightness(app),
        contrast = CameraSettings.getContrast(app),
        enhancementEnabled = CameraSettings.isImageEnhancementEnabled(app),
        crosshairEnabled = CameraSettings.isCrosshairEnabled(app),
        crosshairStyle = CameraSettings.getCrosshairStyle(app),
        ambientBackdrop = CameraSettings.isAmbientBackdropEnabled(app),
        deviceReticleEnabled = CameraSettings.isDeviceReticleEnabled(app),
        emissivity = CameraSettings.getEmissivity(app),
        measureDistance = CameraSettings.getDistance(app),
        humidity = CameraSettings.getHumidity(app),
        reflectTemperature = CameraSettings.getReflectTemperature(app),
        cameraIp = CameraSettings.getCameraIp(app),
        huntingAssistantEnabled = CameraSettings.isHuntingAssistantEnabled(app),
        huntingAssistantCountry = CameraSettings.getHuntingAssistantCountry(app)
    )

    // ==================== Connection ====================

    fun connect() = session.connect()

    fun disconnect() {
        viewModelScope.launch { session.disconnect() }
    }

    fun toggleConnection() {
        val state = stream.value
        if (state.isConnecting || state.isPlaying) disconnect() else connect()
    }

    private var launched = false

    /** True only the first time the UI is shown in this process, not after a rotation. */
    fun onAppLaunched(): Boolean {
        if (launched) return false
        launched = true
        return true
    }

    /**
     * "Connect automatically" at app start. Waits until a camera has been connected once:
     * before that the Wi-Fi name is only the factory default and the system would search in vain.
     */
    fun autoConnectOnLaunch() {
        if (!CameraSettings.isAutoConnectEnabled(app)) return
        if (CameraSettings.getCachedDeviceInfo(app) == null) return
        if (stream.value.isPlaying || stream.value.isConnecting) return
        connect()
    }

    /** Activity became visible again: resume a stream that was stopped in [onStop]. */
    fun onStart() {
        if (wasPlayingBeforeStop) {
            wasPlayingBeforeStop = false
            connect()
        }
    }

    /**
     * Activity is no longer visible. A configuration change keeps the stream; leaving the app
     * stops it and releases the camera Wi-Fi so the phone can return to its normal network.
     */
    fun onStop(isChangingConfigurations: Boolean) {
        if (isChangingConfigurations) return
        if (stream.value.isPlaying || stream.value.isConnecting) {
            wasPlayingBeforeStop = true
            disconnect()
        }
    }

    private var lastIdentifiedDevice: String? = null

    // ==================== Support (tips) ====================

    private var tipJar: TipJar? = null

    private fun tipJar(): TipJar = tipJar ?: TipJar(app) { onTipReceived() }.also { tipJar = it }

    /** Offers and availability of the tip jar; starts billing on first access. */
    val tipJarState: StateFlow<TipJarState> get() = tipJar().state

    private val _isSupporter = MutableStateFlow(CameraSettings.isSupporter(application))
    val isSupporter: StateFlow<Boolean> = _isSupporter.asStateFlow()

    private val _showSupportHint = MutableStateFlow(false)

    /**
     * True once Play returned the tip products. Without them (no merchant account or products yet,
     * or a build not installed from Play) the support entry and hint stay hidden.
     */
    val tipsAvailable: StateFlow<Boolean> = tipJarState
        .map { it is TipJarState.Ready }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Shown once on the connection screen after real use (20 live streams), never again once dismissed. */
    val showSupportHint: StateFlow<Boolean> = combine(_showSupportHint, tipsAvailable) { hint, available ->
        hint && available
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Connect billing: loads offers and finishes tips paid while the app was closed. */
    fun startTipJar() = tipJar().start()

    fun buyTip(activity: android.app.Activity, offer: TipOffer) = tipJar().launch(activity, offer)

    fun dismissSupportHint() {
        CameraSettings.setSupportHintDismissed(app)
        _showSupportHint.value = false
    }

    private fun onTipReceived() {
        CameraSettings.setSupporter(app)
        _isSupporter.value = true
        _showSupportHint.value = false
        _messages.tryEmit(R.string.tip_thanks)
    }

    private fun onLiveSessionStarted() {
        val count = CameraSettings.incrementLiveSessions(app)
        _showSupportHint.value = count >= SUPPORT_HINT_AFTER_SESSIONS &&
            !CameraSettings.isSupportHintDismissed(app) &&
            !_isSupporter.value
    }

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)

    init {
        viewModelScope.launch {
            stream.map { it.status == StreamStatus.LIVE }.distinctUntilChanged().collect { live ->
                if (live) onLiveSessionStarted()
            }
        }
    }

    /** One-shot messages (string resources) for the UI. */
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private suspend fun onCameraIdentified(info: DeviceInfo, client: CameraApiClient) {
        if (info.deviceName != lastIdentifiedDevice) {
            // Another camera: capabilities found for the previous one no longer apply.
            lastIdentifiedDevice = info.deviceName
            _controls.update { it.copy(nucSupported = true) }
        }
        if (info.isKnownReticleUnsupported() && _controls.value.deviceReticleEnabled) {
            _controls.update { it.copy(deviceReticleEnabled = false) }
            CameraSettings.setDeviceReticleEnabled(app, false)
        }
        if (info.getCapabilities().reticle.hasDeviceReticle) {
            client.getReticleType()?.let { type -> _controls.update { it.copy(deviceReticleType = type) } }
            client.getReticleColor()?.let { color -> _controls.update { it.copy(deviceReticleColor = color) } }
            client.getReticleBrightness()?.let { level -> _controls.update { it.copy(deviceReticleBrightness = level) } }
        }
        applySavedImageControls(client)
    }

    private suspend fun applySavedImageControls(client: CameraApiClient) {
        val c = _controls.value
        client.setPalette(c.palette)
        client.setHotspot(c.hotspotEnabled)
        client.setBrightness(c.brightness)
        client.setContrast(c.contrast)
        client.setImageEnhancement(c.enhancementEnabled)
    }

    // ==================== Recording ====================

    fun toggleRecording() {
        viewModelScope.launch {
            if (stream.value.isRecording) session.stopRecording() else session.startRecording()
        }
    }

    // ==================== Video surface ====================

    fun attachSurface(view: android.view.SurfaceView) = session.attachSurface(view)
    fun setWindowSize(width: Int, height: Int) = session.setWindowSize(width, height)
    fun detachSurface(view: android.view.SurfaceView) = session.detachSurface(view)

    // ==================== Image controls ====================

    fun selectPalette(id: String) {
        if (_controls.value.loadingPaletteId != null) return
        _controls.update { it.copy(loadingPaletteId = id) }
        viewModelScope.launch {
            try {
                if (api.setPalette(id)) {
                    _controls.update { it.copy(palette = id) }
                    CameraSettings.setPalette(app, id)
                }
            } finally {
                _controls.update { it.copy(loadingPaletteId = null) }
            }
        }
    }

    fun setZoom(level: Float) {
        _controls.update { it.copy(zoomLevel = level) }
        viewModelScope.launch { api.setZoom(level.toInt()) }
    }

    fun setAudio(enabled: Boolean) = launchSetting {
        if (api.setAudio(if (enabled) "on" else "off")) {
            _controls.update { it.copy(audioEnabled = enabled) }
        }
    }

    fun setHotspot(enabled: Boolean) = launchSetting {
        if (api.setHotspot(enabled)) {
            _controls.update { it.copy(hotspotEnabled = enabled) }
            CameraSettings.setHotspotEnabled(app, enabled)
        }
    }

    fun setBrightness(level: Int) = launchSetting {
        if (api.setBrightness(level)) {
            _controls.update { it.copy(brightness = level) }
            CameraSettings.setBrightness(app, level)
        }
    }

    fun setContrast(level: Int) = launchSetting {
        if (api.setContrast(level)) {
            _controls.update { it.copy(contrast = level) }
            CameraSettings.setContrast(app, level)
        }
    }

    fun setEnhancement(enabled: Boolean) = launchSetting {
        if (api.setImageEnhancement(enabled)) {
            _controls.update { it.copy(enhancementEnabled = enabled) }
            CameraSettings.setImageEnhancementEnabled(app, enabled)
        }
    }

    private fun launchSetting(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    // ==================== Crosshair / device reticle ====================

    fun setCrosshairEnabled(enabled: Boolean) {
        _controls.update { it.copy(crosshairEnabled = enabled) }
        CameraSettings.setCrosshairEnabled(app, enabled)
    }

    fun setAmbientBackdrop(enabled: Boolean) {
        _controls.update { it.copy(ambientBackdrop = enabled) }
        CameraSettings.setAmbientBackdropEnabled(app, enabled)
    }

    fun setCrosshairStyle(style: CrosshairStyle) {
        _controls.update { it.copy(crosshairStyle = style) }
        CameraSettings.setCrosshairStyle(app, style)
    }

    private fun canUseDeviceReticle(): Boolean {
        val info = stream.value.deviceInfo
        if (info?.isKnownReticleUnsupported() == true) {
            Log.d(DEVICE_RETICLE_TAG, "Ignored — device reticle not supported on this model")
            return false
        }
        if (info?.getCapabilities()?.reticle?.hasDeviceReticle != true) {
            Log.d(DEVICE_RETICLE_TAG, "Ignored — device reticle not supported")
            return false
        }
        if (!stream.value.isPlaying) {
            Log.d(DEVICE_RETICLE_TAG, "Ignored — camera not connected")
            return false
        }
        return true
    }

    fun setDeviceReticleEnabled(enabled: Boolean) {
        if (!canUseDeviceReticle()) return
        val previous = _controls.value.deviceReticleEnabled
        _controls.update { it.copy(deviceReticleEnabled = enabled) }
        viewModelScope.launch {
            val c = _controls.value
            val success = if (enabled) {
                api.applyDeviceReticle(c.deviceReticleType, c.deviceReticleColor, c.deviceReticleBrightness)
            } else {
                api.setReticleEnabled(false)
            }
            if (success) {
                CameraSettings.setDeviceReticleEnabled(app, enabled)
                AppLogger.log("Geräte-Fadenkreuz: ${if (enabled) "EIN" else "AUS"}", AppLogger.LogType.SUCCESS)
            } else {
                _controls.update { it.copy(deviceReticleEnabled = previous) }
                AppLogger.log(
                    "Geräte-Fadenkreuz ${if (enabled) "aktivieren" else "deaktivieren"} fehlgeschlagen",
                    AppLogger.LogType.ERROR
                )
            }
        }
    }

    fun setDeviceReticleType(index: Int) {
        if (!canUseDeviceReticle()) return
        launchSetting {
            if (api.setReticleType(index)) {
                _controls.update { it.copy(deviceReticleType = index) }
                AppLogger.log("Geräte-Reticle Typ: $index", AppLogger.LogType.SUCCESS)
            } else {
                AppLogger.log("Geräte-Reticle Typ fehlgeschlagen", AppLogger.LogType.ERROR)
            }
        }
    }

    fun setDeviceReticleColor(color: DeviceReticleColor) {
        if (!canUseDeviceReticle()) return
        launchSetting {
            if (api.setReticleColor(color)) {
                _controls.update { it.copy(deviceReticleColor = color) }
                AppLogger.log("Geräte-Reticle Farbe: ${color.apiValue}", AppLogger.LogType.SUCCESS)
            } else {
                AppLogger.log("Geräte-Reticle Farbe fehlgeschlagen", AppLogger.LogType.ERROR)
            }
        }
    }

    fun setDeviceReticleBrightness(level: Int) {
        if (!canUseDeviceReticle()) return
        launchSetting {
            if (api.setReticleBrightness(level)) {
                _controls.update { it.copy(deviceReticleBrightness = level) }
                AppLogger.log("Geräte-Reticle Helligkeit: $level", AppLogger.LogType.SUCCESS)
            } else {
                AppLogger.log("Geräte-Reticle Helligkeit fehlgeschlagen", AppLogger.LogType.ERROR)
            }
        }
    }

    // ==================== Object detection ====================

    fun setObjectDetection(enabled: Boolean) {
        _controls.update { it.copy(objectDetectionEnabled = enabled) }
        AppLogger.log("AI Erkennung ${if (enabled) "EIN" else "AUS"}", AppLogger.LogType.INFO)
    }

    /**
     * Run detection on [bitmap]. The model is loaded on first use, off the main thread, so app
     * start is not slowed down for users who never enable detection.
     */
    suspend fun detect(bitmap: Bitmap): List<DetectedObject> = withContext(Dispatchers.Default) {
        detectorMutex.withLock {
            val d = detector ?: ThermalObjectDetector(app).also { detector = it }
            d.detectObjects(bitmap)
        }
    }

    // ==================== Thermal measurement ====================

    fun setEmissivity(value: Float) {
        _controls.update { it.copy(emissivity = value) }
        CameraSettings.setEmissivity(app, value)
    }

    fun setMeasureDistance(value: Float) {
        _controls.update { it.copy(measureDistance = value) }
        CameraSettings.setDistance(app, value)
    }

    fun setHumidity(value: Float) {
        _controls.update { it.copy(humidity = value) }
        CameraSettings.setHumidity(app, value)
    }

    fun setReflectTemperature(value: Float) {
        _controls.update { it.copy(reflectTemperature = value) }
        CameraSettings.setReflectTemperature(app, value)
    }

    fun triggerShutter() {
        if (_controls.value.isShutterInProgress) return
        _controls.update { it.copy(isShutterInProgress = true) }
        viewModelScope.launch {
            try {
                AppLogger.log("Starte Shutter/NUC Kalibrierung...", AppLogger.LogType.INFO)
                when (api.triggerShutter()) {
                    CommandResult.OK -> AppLogger.log("Shutter/NUC erfolgreich", AppLogger.LogType.SUCCESS)
                    CommandResult.UNSUPPORTED -> {
                        _controls.update { it.copy(nucSupported = false) }
                        _messages.tryEmit(R.string.nuc_unsupported)
                    }
                    CommandResult.FAILED -> AppLogger.log("Shutter/NUC Fehler", AppLogger.LogType.ERROR)
                }
            } finally {
                _controls.update { it.copy(isShutterInProgress = false) }
            }
        }
    }

    fun applyThermalSettings() {
        viewModelScope.launch {
            val c = _controls.value
            AppLogger.log("Sende Einstellungen an Kamera...", AppLogger.LogType.INFO)
            var successCount = 0
            if (api.setEmission(c.emissivity)) successCount++
            if (api.setDistance(c.measureDistance)) successCount++
            if (api.setHumidity(c.humidity)) successCount++
            if (api.setReflectTemperature(c.reflectTemperature)) successCount++
            if (successCount > 0) {
                AppLogger.log("$successCount/4 Einstellungen übertragen", AppLogger.LogType.SUCCESS)
            } else {
                AppLogger.log("Einstellungen konnten nicht übertragen werden", AppLogger.LogType.ERROR)
            }
        }
    }

    // ==================== App / connection settings ====================

    fun setHuntingAssistantEnabled(enabled: Boolean) {
        _controls.update { it.copy(huntingAssistantEnabled = enabled) }
        CameraSettings.setHuntingAssistantEnabled(app, enabled)
    }

    fun setHuntingAssistantCountry(country: HuntingAssistantCountry) {
        _controls.update { it.copy(huntingAssistantCountry = country) }
        CameraSettings.setHuntingAssistantCountry(app, country)
    }

    fun setCameraIp(ip: String) {
        if (CameraSettings.setCameraIp(app, ip)) {
            _controls.update { it.copy(cameraIp = ip) }
            session.reloadEndpoint()
            AppLogger.log("Kamera-IP geändert: $ip", AppLogger.LogType.SUCCESS)
        } else {
            AppLogger.log("Ungültige IP-Adresse abgelehnt: $ip", AppLogger.LogType.ERROR)
        }
    }

    fun setHttpPort(port: Int) {
        CameraSettings.setHttpPort(app, port)
        session.reloadEndpoint()
    }

    fun setWifiSsid(ssid: String) {
        CameraSettings.setWifiSsid(app, ssid)
        session.updateWifiCredentials(ssid, CameraSettings.getWifiPassword(app))
    }

    fun setWifiPassword(password: String) {
        CameraSettings.setWifiPassword(app, password)
        session.updateWifiCredentials(CameraSettings.getWifiSsid(app), password)
    }

    fun setAutoConnect(enabled: Boolean) {
        CameraSettings.setAutoConnectEnabled(app, enabled)
    }

    /** SSID the app connects to, shown in the connection steps. */
    fun wifiSsid(): String = CameraSettings.getWifiSsid(app)

    /** Base URL for gallery downloads from the camera. */
    fun cameraBaseUrl(): String = CameraSettings.getBaseUrl(app, _controls.value.cameraIp)

    override fun onCleared() {
        session.release()
        tipJar?.close()
        // Close the model after any running inference has finished.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            withContext(NonCancellable) {
                detectorMutex.withLock {
                    detector?.close()
                    detector = null
                }
            }
        }
        super.onCleared()
    }
}
