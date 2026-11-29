package com.noxvision.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Forest
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.noxvision.app.CrosshairStyle
import com.noxvision.app.DeviceInfo
import com.noxvision.app.HuntingAssistantCountry
import com.noxvision.app.camera.StreamError
import com.noxvision.app.camera.StreamState
import com.noxvision.app.camera.StreamStatus
import com.noxvision.app.ui.components.DockConnectState
import com.noxvision.app.ui.components.DockItem
import com.noxvision.app.ui.components.NoxBottomDock
import com.noxvision.app.ui.live.AmbientBackdropImage
import com.noxvision.app.ui.live.VideoEdgeFeather
import com.noxvision.app.ui.live.ConnectPanel
import com.noxvision.app.ui.live.CrosshairOverlay
import com.noxvision.app.ui.live.DetectionOverlay
import com.noxvision.app.ui.live.HudActions
import com.noxvision.app.ui.live.LandscapeHud
import com.noxvision.app.ui.live.PortraitHud
import com.noxvision.app.ui.theme.NoxTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the Phase 4 live screen states to `app/build/outputs/screenshots/` for review. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class LiveScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val device = DeviceInfo(
        deviceName = "TE211M", cameraName = "TE211M", videoWidth = 256, videoHeight = 192,
        videoFps = 25, measureGear = 0, cameraLens = "", measureRange = "",
        projectCode = "TE211M", reservationCode = ""
    )

    private val controls = CameraControls(
        palette = "whitehot", hotspotEnabled = true, brightness = 3, contrast = 3,
        enhancementEnabled = false, zoomLevel = 20f, crosshairEnabled = true,
        crosshairStyle = CrosshairStyle.GAP, deviceReticleEnabled = false,
        objectDetectionEnabled = true, emissivity = 0.95f, measureDistance = 50f, humidity = 60f,
        reflectTemperature = 20f, cameraIp = "192.168.42.1", huntingAssistantEnabled = true,
        huntingAssistantCountry = HuntingAssistantCountry.GERMANY
    )

    private val noop = HudActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {})

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun livePortraitDark() = capture("live_portrait_dark") { LivePortrait(redLight = false) }

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun livePortraitRedLight() = capture("live_portrait_redlight") { LivePortrait(redLight = true) }

    @Test
    @Config(qualifiers = "w860dp-h400dp-xhdpi")
    fun liveLandscapeDark() = capture("live_landscape_dark") {
        NoxTheme {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.align(Alignment.Center).fillMaxHeight().aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)) {
                    FakeThermal()
                    CrosshairOverlay(CrosshairStyle.GAP)
                }
                LandscapeHud(StreamState(status = StreamStatus.LIVE, deviceInfo = device), controls, noop)
            }
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun connectError() = capture("connect_error") {
        NoxTheme {
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.weight(1f)) {
                    ConnectPanel(
                        stream = StreamState(status = StreamStatus.ERROR, error = StreamError.WIFI_FAILED, deviceInfo = device),
                        ssid = "TE Mini-089F",
                        cameraIp = "192.168.42.1",
                        onConnect = {},
                        onCancel = {}
                    )
                }
                FakeNavigationBar(selected = 0, connectState = DockConnectState.ERROR)
            }
        }
    }

    /** Stand and waypoint symbols at the smallest and largest zoom size, on a light map-like tile. */
    @Test
    @Config(qualifiers = "w400dp-h300dp-xhdpi")
    fun mapMarkers() = capture("map_markers") {
        val res = androidx.compose.ui.platform.LocalContext.current.resources
        NoxTheme {
            val accent = android.graphics.Color.rgb(0xF0, 0xA4, 0x3A)
            val on = android.graphics.Color.rgb(0x1A, 0x12, 0x05)
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxSize().background(Color(0xFFE8E4D8)).padding(24.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(12.0, 15.0, 18.0).forEach { zoom ->
                    val size = com.noxvision.app.hunting.maps.MapMarkerIcons.sizeDpFor(zoom)
                    Image(com.noxvision.app.hunting.maps.MapMarkerIcons.stand(res, accent, on, size).bitmap.asImageBitmap(), null)
                }
                Image(com.noxvision.app.hunting.maps.MapMarkerIcons.waypoint(res, accent, on, 46f).bitmap.asImageBitmap(), null)
            }
        }
    }

    /** Thermal settings with the shared slider/button style of the live view. */
    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun thermalSettings() = capture("thermal_settings") {
        NoxTheme {
            ThermalSettingsScreen(
                deviceInfo = device,
                capabilities = null,
                emissivity = 0.95f,
                measureDistance = 50f,
                humidity = 60f,
                reflectTemperature = 20f,
                isShutterInProgress = false,
                onClose = {},
                onEmissivityChange = {},
                onDistanceChange = {},
                onHumidityChange = {},
                onReflectTempChange = {},
                onShutterClick = {},
                onApplySettings = {}
            )
        }
    }

    /** Every shared control in one place, as used on the camera settings page. */
    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun unifiedControls() = capture("unified_controls") {
        NoxTheme {
            Column(
                Modifier.fillMaxSize().background(Color.Black).padding(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
            ) {
                com.noxvision.app.ui.components.NoxSwitchRow("Fadenkreuz anzeigen", true, {}, icon = Icons.Filled.Videocam)
                com.noxvision.app.ui.components.NoxSwitchRow("Audio aktivieren", false, {})
                com.noxvision.app.ui.components.NoxChoiceChips(
                    listOf("Einfach", "Mit Lücke", "Kreis mit Punkt", "Chevron"), 1, {}
                )
                com.noxvision.app.ui.components.NoxSegmentedControl(
                    listOf("1", "2", "3", "4", "5"), 2, {}, Modifier.fillMaxWidth()
                )
                com.noxvision.app.ui.components.NoxChoiceChips(
                    listOf("Schwarz", "Weiß", "Gelb", "Grün", "Blau", "Rot"), 5, {}
                )
                com.noxvision.app.ui.components.NoxSlider("Helligkeit", 3, 1..5, {}, Modifier.fillMaxWidth())
                com.noxvision.app.ui.components.NoxButton("Shutter / NUC", {}, Modifier.fillMaxWidth(), icon = Icons.Filled.Forest, secondary = true)
                com.noxvision.app.ui.components.NoxButton("Einstellungen anwenden", {}, Modifier.fillMaxWidth())
            }
        }
    }

    /** Gallery-like grid scrolled under the translucent dock: tiles must show through it. */
    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun dockOverContent() = capture("dock_over_content") {
        val frame = remember { fakeThermalFrame(160, 120).asImageBitmap() }
        NoxTheme {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(30) {
                        Image(
                            frame,
                            null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.aspectRatio(1f)
                        )
                    }
                }
                Box(Modifier.align(Alignment.BottomCenter)) { FakeNavigationBar(selected = 1) }
            }
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi", fontScale = 2.0f)
    fun livePortraitLargeFont() = capture("live_portrait_font200") { LivePortrait(redLight = false) }

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi", fontScale = 2.0f)
    fun connectLargeFont() = capture("connect_font200") {
        NoxTheme {
            ConnectPanel(
                stream = StreamState(status = StreamStatus.CONNECTING_WIFI, deviceInfo = device),
                ssid = "TE Mini-089F",
                cameraIp = "192.168.42.1",
                onConnect = {},
                onCancel = {}
            )
        }
    }

    /** Every tappable HUD element must be announced by TalkBack (text or content description). */
    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun hudControlsHaveAccessibleLabels() {
        compose.setContent { LivePortrait(redLight = false) }
        val clickable = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue("expected HUD controls", clickable.size >= 8)
        clickable.forEach { node ->
            val config = node.config
            val hasLabel = config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.isNotBlank() } == true ||
                config.getOrNull(SemanticsProperties.Text)?.any { it.isNotBlank() } == true
            assertTrue("unlabeled control: $config", hasLabel)
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun livePortraitAmbientDark() = capture("live_portrait_ambient_dark") { LivePortraitAmbient(redLight = false) }

    @Test
    @Config(qualifiers = "w400dp-h860dp-xhdpi")
    fun livePortraitAmbientRedLight() = capture("live_portrait_ambient_redlight") { LivePortraitAmbient(redLight = true) }

    @Test
    @Config(qualifiers = "w860dp-h400dp-xhdpi")
    fun liveLandscapeAmbient() = capture("live_landscape_ambient") {
        val frame = remember { fakeThermalFrame(640, 480) }
        val sample = remember { Bitmap.createScaledBitmap(frame, 32, 24, true).asImageBitmap() }
        NoxTheme {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                AmbientBackdropImage(sample)
                Box(Modifier.align(Alignment.Center).fillMaxHeight().aspectRatio(4f / 3f, matchHeightConstraintsFirst = true)) {
                    Image(frame.asImageBitmap(), null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    VideoEdgeFeather(isLandscape = true)
                    CrosshairOverlay(CrosshairStyle.GAP)
                }
                LandscapeHud(StreamState(status = StreamStatus.LIVE, deviceInfo = device), controls, noop)
            }
        }
    }

    /** Same as the live view: blurred backdrop sampled at 32×24, sharp 4:3 video on top. */
    @Composable
    private fun LivePortraitAmbient(redLight: Boolean) {
        val frame = remember { fakeThermalFrame(640, 480) }
        val sample = remember { Bitmap.createScaledBitmap(frame, 32, 24, true).asImageBitmap() }
        NoxTheme(redLight = redLight) {
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AmbientBackdropImage(sample)
                    Box(Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(4f / 3f)) {
                        Image(frame.asImageBitmap(), null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                        VideoEdgeFeather(isLandscape = false)
                        CrosshairOverlay(CrosshairStyle.GAP)
                        DetectionOverlay(
                            listOf(
                                com.noxvision.app.detection.DetectedObject(
                                    "Reh", 0.87f, android.graphics.RectF(260f, 330f, 520f, 520f), 64f
                                )
                            )
                        )
                    }
                    PortraitHud(StreamState(status = StreamStatus.LIVE, deviceInfo = device), controls, noop)
                }
                FakeNavigationBar(selected = 0)
            }
        }
    }

    /** White-hot style test scene: cool sky, warmer ground, two warm animals and a tree line. */
    private fun fakeThermalFrame(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF1A1A1A.toInt(), 0xFF2E2E2E.toInt(), 0xFF6B6B6B.toInt(), 0xFF8C8C8C.toInt()),
            floatArrayOf(0f, 0.45f, 0.75f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        // tree line
        p.color = 0xFF4A4A4A.toInt()
        for (i in 0 until 14) {
            val x = i * w / 13f
            c.drawCircle(x, h * 0.42f, w * 0.06f, p)
        }
        c.drawRect(0f, h * 0.42f, w.toFloat(), h * 0.5f, p)
        // two deer-like warm bodies
        fun animal(cx: Float, cy: Float, s: Float) {
            p.shader = android.graphics.RadialGradient(cx, cy, s * 1.4f, 0xFFFFFFFF.toInt(), 0xFFB0B0B0.toInt(), android.graphics.Shader.TileMode.CLAMP)
            c.drawOval(cx - s, cy - s * 0.45f, cx + s, cy + s * 0.45f, p)
            c.drawCircle(cx + s * 0.95f, cy - s * 0.55f, s * 0.28f, p)
            p.shader = null
            p.color = 0xFFDDDDDD.toInt()
            p.strokeWidth = s * 0.12f
            c.drawLine(cx - s * 0.6f, cy + s * 0.3f, cx - s * 0.6f, cy + s * 1.0f, p)
            c.drawLine(cx + s * 0.6f, cy + s * 0.3f, cx + s * 0.6f, cy + s * 1.0f, p)
        }
        animal(w * 0.38f, h * 0.62f, w * 0.09f)
        animal(w * 0.68f, h * 0.68f, w * 0.07f)
        return bmp
    }

    @Composable
    private fun LivePortrait(redLight: Boolean) {
        NoxTheme(redLight = redLight) {
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(4f / 3f)) {
                        FakeThermal()
                        CrosshairOverlay(CrosshairStyle.GAP)
                    }
                    PortraitHud(
                        StreamState(status = StreamStatus.LIVE, deviceInfo = device, isRecording = true, recordingStartedAt = 0L),
                        controls,
                        noop
                    )
                }
                FakeNavigationBar(selected = 0)
            }
        }
    }

    @Composable
    private fun FakeThermal() {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFF2F2F2), Color(0xFF8A8A8A), Color(0xFF2A2A2A), Color(0xFF151515))
                    )
                )
        )
    }

    @Composable
    private fun FakeNavigationBar(selected: Int, connectState: DockConnectState = DockConnectState.IDLE) {
        NoxBottomDock(
            items = listOf(
                Icons.Filled.Videocam to "Live",
                Icons.Filled.PhotoLibrary to "Galerie",
                Icons.Filled.Forest to "Revier",
                Icons.Filled.MoreHoriz to "Mehr"
            ).mapIndexed { index, (icon, label) -> DockItem(icon, label, index == selected) {} },
            connectState = connectState,
            connectLabel = "Verbinden",
            cancelLabel = "Abbrechen",
            onConnectClick = {}
        )
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/outputs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(bitmap.width > 0)
    }
}
