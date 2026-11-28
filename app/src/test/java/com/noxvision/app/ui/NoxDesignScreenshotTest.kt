package com.noxvision.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.noxvision.app.ui.components.HudChip
import com.noxvision.app.ui.components.HudIconButton
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.NoxSegmentedControl
import com.noxvision.app.ui.components.RecordButton
import com.noxvision.app.ui.components.SectionLabel
import com.noxvision.app.ui.components.SettingsValueRow
import com.noxvision.app.ui.components.ShutterButton
import com.noxvision.app.ui.components.StatusStepper
import com.noxvision.app.ui.components.Step
import com.noxvision.app.ui.components.StepStatus
import com.noxvision.app.ui.components.ZoomRail
import com.noxvision.app.ui.theme.NoxTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the design-system components in both palettes and writes PNGs to
 * `app/build/outputs/screenshots/` for visual review. The tests fail only if rendering fails.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xhdpi")
class NoxDesignScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun componentsDark() = capture("components_dark") { ComponentGallery(redLight = false) }

    @Test
    fun componentsRedLight() = capture("components_redlight") { ComponentGallery(redLight = true) }

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/outputs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
    }
}

@Composable
private fun ComponentGallery(redLight: Boolean) {
    NoxTheme(redLight = redLight) {
        val c = NoxTheme.colors
        Column(
            Modifier
                .width(400.dp)
                .background(c.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("NoxVision", style = NoxTheme.type.title, color = c.onBackground)

            // HUD over a fake thermal frame
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFE8E8E8), Color(0xFF555555), Color(0xFF1E1E1E)),
                            radius = 420f
                        )
                    )
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        HudChip("LIVE · TE211M", dotColor = c.success)
                        HudChip("38 ms", monospace = true)
                        HudIconButton(Icons.Filled.Settings, "Settings", onClick = {})
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudChip("White Hot", icon = Icons.Filled.Palette, onClick = {})
                        HudChip("Kreuz", icon = Icons.Filled.CenterFocusStrong, active = true, onClick = {})
                        HudChip("REC 00:42", dotColor = c.recording, monospace = true)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecordButton(isRecording = false, onClick = {}, contentDescription = "Record")
                        ShutterButton(onClick = {}, contentDescription = "Photo")
                        RecordButton(isRecording = true, onClick = {}, contentDescription = "Stop")
                        ZoomRail(listOf(1f, 2f, 4f), selected = 2f, onSelect = {})
                    }
                }
            }

            NoxSegmentedControl(listOf("Aus", "An", "Automatisch"), selectedIndex = if (redLight) 1 else 2, onSelect = {}, modifier = Modifier.fillMaxWidth())

            com.noxvision.app.ui.components.NoxSlider("Helligkeit", 4, 1..5, {}, Modifier.fillMaxWidth())
            com.noxvision.app.ui.components.NoxSlider("Kontrast", 2, 1..5, {}, Modifier.fillMaxWidth())

            NoxCard(Modifier.fillMaxWidth()) {
                SectionLabel("Kamera", Modifier.padding(start = 16.dp, top = 12.dp))
                SettingsValueRow("Verbindung & WLAN", onClick = {}, value = "NoxCam_TE211M")
                SettingsValueRow("Messung", onClick = {}, value = "Emissivität 0,95 · 50 m")
            }

            NoxCard(Modifier.fillMaxWidth()) {
                StatusStepper(
                    listOf(
                        Step("WLAN „NoxCam_TE211M“", "Verbunden · −48 dBm", StepStatus.DONE),
                        Step("Kamera-API", "TE211M · Firmware 2.3.8", StepStatus.DONE),
                        Step("Videostream starten", "RTSP über TCP", StepStatus.RUNNING),
                        Step("Absehen laden", "Nicht erreichbar", StepStatus.FAILED)
                    ),
                    Modifier.padding(16.dp)
                )
            }

            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column {
                    SectionLabel("Sonnenuntergang")
                    Text("16:21", style = NoxTheme.type.display, color = c.onBackground)
                }
                Column {
                    SectionLabel("Mond")
                    Text("68 %", style = NoxTheme.type.display, color = c.onBackground)
                }
            }
        }
    }
}
