package com.noxvision.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.noxvision.app.CameraSettings
import com.noxvision.app.R
import com.noxvision.app.hunting.calendar.HuntingSeasonData.Bundesland
import com.noxvision.app.hunting.maps.MapSource
import com.noxvision.app.ui.hunting.BackupScreen
import com.noxvision.app.ui.hunting.CalendarScreen
import com.noxvision.app.ui.hunting.MapAttribution
import com.noxvision.app.ui.hunting.NachsucheScreen
import com.noxvision.app.ui.theme.NoxTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the hunting tools of 2.2.0 to `app/build/outputs/screenshots/`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-w400dp-h2400dp-xhdpi")
class HuntingToolsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun seasonsShowTheDisclaimerWithoutScrolling() {
        CameraSettings.setHuntingState(context, Bundesland.NIEDERSACHSEN)
        capture("seasons") { CalendarScreen(onBack = {}) }
        compose.onNodeWithText(context.getString(R.string.seasons_disclaimer_text)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-w400dp-h800dp-xhdpi")
    fun disclaimerIsVisibleOnANormalPhone() {
        capture("seasons_phone") { CalendarScreen(onBack = {}) }
        compose.onNodeWithText(context.getString(R.string.seasons_disclaimer_text)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "de-w400dp-h1100dp-xhdpi")
    fun tracking() = capture("tracking") { NachsucheScreen(onBack = {}) }

    @Test
    @Config(qualifiers = "de-w400dp-h800dp-xhdpi")
    fun backup() = capture("backup") { BackupScreen(onBack = {}) }

    @Test
    @Config(qualifiers = "de-w400dp-h200dp-xhdpi")
    fun attribution() = capture("map_attribution") {
        Column(
            Modifier.background(NoxTheme.colors.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MapSource.entries.forEach { MapAttribution(it) }
        }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.setContent { NoxTheme(redLight = false) { content() } }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/outputs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
