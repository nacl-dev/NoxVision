package com.noxvision.app.ui

import android.graphics.Bitmap
import android.os.Looper
import android.view.SurfaceView
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.noxvision.app.CameraApiClient
import com.noxvision.app.camera.CameraSessionController
import com.noxvision.app.camera.SessionEvent
import com.noxvision.app.camera.StreamState
import com.noxvision.app.ui.onboarding.OnboardingScreen
import com.noxvision.app.ui.theme.NoxTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private class IdleSession : CameraSessionController {
    override val state = MutableStateFlow(StreamState())
    override val events = MutableSharedFlow<SessionEvent>()
    override val api = CameraApiClient("http://192.168.42.1")
    override fun reloadEndpoint() = Unit
    override fun updateWifiCredentials(ssid: String, password: String) = Unit
    override fun attachSurface(view: SurfaceView) = Unit
    override fun setWindowSize(width: Int, height: Int) = Unit
    override fun detachSurface(view: SurfaceView) = Unit
    override fun connect() = Unit
    override suspend fun disconnect() = Unit
    override fun startRecording() = false
    override suspend fun stopRecording() = Unit
    override fun release() = Unit
}

/** Renders the first-run setup to `app/build/outputs/screenshots/`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-w412dp-h915dp-xxhdpi")
class OnboardingScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show() {
        val vm = LiveViewModel(RuntimeEnvironment.getApplication()) { _, _, _ -> IdleSession() }
        compose.setContent { NoxTheme { OnboardingScreen(vm) { } } }
    }

    @Test
    fun welcomeAndCameraSteps() {
        show()
        save("onboarding_1_welcome")
        compose.onNodeWithText("Weiter").performClick()
        shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
        save("onboarding_2_camera")
        compose.onNodeWithText("Weiter").performClick()
        compose.waitForIdle()
        save("onboarding_3_features")
        compose.onNodeWithText("Weiter").performClick()
        compose.waitForIdle()
        save("onboarding_4_done")
    }

    private fun save(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/outputs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(bitmap.width > 0)
    }
}
