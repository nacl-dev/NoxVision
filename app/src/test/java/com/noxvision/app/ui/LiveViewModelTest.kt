package com.noxvision.app.ui

import android.app.Application
import android.os.Looper
import android.view.SurfaceView
import com.noxvision.app.CameraApiClient
import com.noxvision.app.CameraSettings
import com.noxvision.app.DeviceInfo
import com.noxvision.app.NightMode
import com.noxvision.app.camera.CameraSessionController
import com.noxvision.app.camera.SessionEvent
import com.noxvision.app.camera.StreamState
import com.noxvision.app.camera.StreamStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Records calls and lets the test drive the stream state. */
private class FakeSession : CameraSessionController {
    override val state = MutableStateFlow(StreamState())
    override val events = MutableSharedFlow<SessionEvent>()
    override var api = CameraApiClient("http://192.168.42.1")

    var connectCalls = 0
    var disconnectCalls = 0
    var reloadCalls = 0
    var released = false
    var credentials: Pair<String, String>? = null

    override fun reloadEndpoint() { reloadCalls++ }
    override fun updateWifiCredentials(ssid: String, password: String) { credentials = ssid to password }
    override fun attachSurface(view: SurfaceView) = Unit
    override fun setWindowSize(width: Int, height: Int) = Unit
    override fun detachSurface(view: SurfaceView) = Unit

    override fun connect() {
        connectCalls++
        state.update { it.copy(status = StreamStatus.LIVE) }
    }

    override suspend fun disconnect() {
        disconnectCalls++
        state.update { it.copy(status = StreamStatus.IDLE) }
    }

    override fun startRecording(): Boolean {
        state.update { it.copy(isRecording = true, recordingStartedAt = 1L) }
        return true
    }

    override suspend fun stopRecording() {
        state.update { it.copy(isRecording = false, recordingStartedAt = null) }
    }

    override fun release() { released = true }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveViewModelTest {

    private lateinit var app: Application
    private lateinit var session: FakeSession
    private lateinit var viewModel: LiveViewModel

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        CameraSettings.setNightMode(app, NightMode.OFF)
        session = FakeSession()
        viewModel = LiveViewModel(app) { _, _, _ -> session }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun rotationKeepsTheStream() {
        viewModel.connect()
        viewModel.onStop(isChangingConfigurations = true)
        idle()

        assertEquals(0, session.disconnectCalls)
        assertTrue(viewModel.stream.value.isPlaying)
    }

    @Test
    fun backgroundStopsAndForegroundResumes() {
        viewModel.connect()
        viewModel.onStop(isChangingConfigurations = false)
        idle()
        assertEquals(1, session.disconnectCalls)
        assertFalse(viewModel.stream.value.isPlaying)

        viewModel.onStart()
        idle()
        assertEquals(2, session.connectCalls)
        assertTrue(viewModel.stream.value.isPlaying)
    }

    @Test
    fun foregroundDoesNotConnectWhenNothingWasPlaying() {
        viewModel.onStop(isChangingConfigurations = false)
        viewModel.onStart()
        idle()

        assertEquals(0, session.connectCalls)
        assertEquals(0, session.disconnectCalls)
    }

    @Test
    fun autoConnectWaitsForTheFirstRealConnection() {
        CameraSettings.setAutoConnectEnabled(app, true)
        viewModel.autoConnectOnLaunch()
        assertEquals(0, session.connectCalls)

        rememberCamera()
        viewModel.autoConnectOnLaunch()
        assertEquals(1, session.connectCalls)

        // Already connected: nothing to do.
        viewModel.autoConnectOnLaunch()
        assertEquals(1, session.connectCalls)
    }

    @Test
    fun autoConnectRespectsTheSwitch() {
        rememberCamera()
        CameraSettings.setAutoConnectEnabled(app, false)
        viewModel.autoConnectOnLaunch()
        assertEquals(0, session.connectCalls)
    }

    private fun rememberCamera() = CameraSettings.saveDeviceInfo(
        app,
        DeviceInfo(
            deviceName = "TE211M", cameraName = "", videoWidth = 256, videoHeight = 192, videoFps = 25,
            measureGear = 0, cameraLens = "", measureRange = ""
        )
    )

    @Test
    fun toggleConnectionSwitchesBetweenConnectAndDisconnect() {
        viewModel.toggleConnection()
        idle()
        assertEquals(1, session.connectCalls)

        viewModel.toggleConnection()
        idle()
        assertEquals(1, session.disconnectCalls)
    }

    @Test
    fun toggleRecordingStartsAndStops() {
        viewModel.connect()
        viewModel.toggleRecording()
        idle()
        assertTrue(viewModel.stream.value.isRecording)

        viewModel.toggleRecording()
        idle()
        assertFalse(viewModel.stream.value.isRecording)
    }

    @Test
    fun cameraIpIsValidatedBeforeTheEndpointChanges() {
        viewModel.setCameraIp("8.8.8.8")
        assertEquals(0, session.reloadCalls)

        viewModel.setCameraIp("192.168.1.50")
        assertEquals(1, session.reloadCalls)
        assertEquals("192.168.1.50", viewModel.controls.value.cameraIp)
        assertEquals("192.168.1.50", CameraSettings.getCameraIp(app))
    }

    @Test
    fun wifiCredentialsReachTheSession() {
        viewModel.setWifiSsid("TE Mini-1234")
        viewModel.setWifiPassword("secret-pw")

        assertEquals("TE Mini-1234" to "secret-pw", session.credentials)
    }

    @Test
    fun redLightFollowsTheNightModeSetting() {
        val collected = mutableListOf<Boolean>()
        idle()
        collected += viewModel.redLightActive.value

        viewModel.setNightMode(NightMode.ON)
        idle()
        collected += viewModel.redLightActive.value

        viewModel.setNightMode(NightMode.OFF)
        idle()
        collected += viewModel.redLightActive.value

        assertEquals(listOf(false, true, false), collected)
        assertEquals(NightMode.OFF, CameraSettings.getNightMode(app))
    }

    @Test
    fun autoRedLightUsesTheStoredApproximateLocation() {
        // Fresh view model so the AUTO flow starts with the stored location.
        CameraSettings.setSunLocation(app, 52.52, 13.40)
        CameraSettings.setNightMode(app, NightMode.AUTO)
        val vm = LiveViewModel(app) { _, _, _ -> FakeSession() }
        idle()
        val expected = com.noxvision.app.hunting.sun.SunCalculator.isNight(
            System.currentTimeMillis(), 52.52, 13.40, java.util.TimeZone.getDefault()
        )
        assertEquals(expected, vm.redLightActive.value)
        assertTrue(vm.autoNightLocationKnown.value)
        assertEquals(52.52 to 13.40, CameraSettings.getSunLocation(app))
    }

    @Test
    fun crosshairSettingIsPersisted() {
        viewModel.setCrosshairEnabled(true)
        assertTrue(CameraSettings.isCrosshairEnabled(app))
        viewModel.setCrosshairEnabled(false)
        assertFalse(viewModel.controls.value.crosshairEnabled)
        assertFalse(CameraSettings.isCrosshairEnabled(app))
    }
}
