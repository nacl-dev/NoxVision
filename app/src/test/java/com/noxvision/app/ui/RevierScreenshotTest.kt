package com.noxvision.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.noxvision.app.hunting.WindSector
import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.weather.HourlyForecast
import com.noxvision.app.hunting.weather.WeatherCodes
import com.noxvision.app.ui.hunting.BagCard
import com.noxvision.app.ui.hunting.StandsCard
import com.noxvision.app.ui.hunting.TodayCard
import com.noxvision.app.ui.hunting.WindCard
import com.noxvision.app.ui.theme.NoxTheme
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders the reworked hunting overview with sample data to `app/build/outputs/screenshots/`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-w400dp-h1600dp-xhdpi")
class RevierScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val now = System.currentTimeMillis()

    private val weather = CachedWeather(
        timestamp = now, latitude = 49.45, longitude = 11.08, temperature = 3.0, feelsLike = 0.0,
        humidity = 86, pressure = 1016, windSpeed = 3.2, windDirection = 231, windGust = 7.9,
        cloudiness = 90, visibility = 15000, description = "", icon = WeatherCodes.iconKey(3, false),
        sunrise = 0, sunset = 0,
        hourlyJson = Json.encodeToString(
            (0 until 10).map { h ->
                HourlyForecast(now + h * 3_600_000L, 3.0 + h * 0.3, 225 + h * 6, 3.0 - h * 0.4, 20)
            }
        )
    )

    private val stands = listOf(
        HuntingStand(1, "Eichenkanzel", 49.45, 11.08, HuntingStandType.KANZEL, null,
            WindSector.toMask(listOf(WindSector.SW, WindSector.W))),
        HuntingStand(2, "Wiesenleiter", 49.45, 11.08, HuntingStandType.HOCHSITZ, null,
            WindSector.toMask(listOf(WindSector.NE, WindSector.E))),
        HuntingStand(3, "Suhle Nord", 49.45, 11.08, HuntingStandType.ANSITZ, null, 0)
    )

    private fun record(type: String, gender: String) = HuntRecord(
        timestamp = now, latitude = null, longitude = null, wildlifeType = type, gender = gender,
        estimatedWeight = null, notes = null, thermalImagePath = null, moonPhase = null,
        weatherSnapshot = null, bundesland = null
    )

    private val records = listOf(
        record("Rehwild", "Bock"), record("Rehwild", "Bock"), record("Rehwild", "Ricke"),
        record("Schwarzwild", "Frischling"), record("Schwarzwild", "Frischling"), record("Raubwild", "Fuchs")
    )

    @Test
    fun overviewDark() = capture("revier_overview_dark") { Overview(redLight = false) }

    @Test
    fun overviewRedLight() = capture("revier_overview_redlight") { Overview(redLight = true) }

    @Composable
    private fun Overview(redLight: Boolean) {
        NoxTheme(redLight = redLight) {
            Column(
                Modifier
                    .width(400.dp)
                    .background(NoxTheme.colors.background)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TodayCard(weather = weather, loaded = true, onOpenWeather = {})
                WindCard(weather)
                StandsCard(stands = stands, weather = weather, onUpdateStand = {})
                BagCard(records = records, onOpenBagList = {})
            }
        }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/outputs/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(bitmap.width > 0)
    }
}
