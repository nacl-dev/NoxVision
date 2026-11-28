package com.noxvision.app.ui.hunting

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.noxvision.app.R
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.hunting.sun.SunCalculator
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.SectionLabel
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.TimeZone

/**
 * Top of the hunting tab: sunrise, sunset and wind for today, from the last weather lookup.
 * Sun times are computed offline for today, so they stay correct even if the weather is old.
 */
@Composable
fun RevierTodayCard(onOpenWeather: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = NoxTheme.colors
    var weather by remember { mutableStateOf<CachedWeather?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        weather = withContext(Dispatchers.IO) {
            runCatching { HuntingDatabase.getDatabase(context).weatherDao().getCachedWeather() }.getOrNull()
        }
        loaded = true
    }

    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { DateFormat.getTimeFormat(context) }
    fun formatTime(millis: Long): String = timeFormat.format(Date(millis))

    NoxCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(NoxSpacing.l),
            verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)
        ) {
            SectionLabel(stringResource(R.string.today_title))

            val w = weather
            if (w == null) {
                if (loaded) {
                    Text(
                        stringResource(R.string.today_no_location),
                        style = NoxTheme.type.bodySmall,
                        color = colors.onSurfaceMuted
                    )
                    TextButton(onClick = onOpenWeather) {
                        Text(stringResource(R.string.open_weather), color = colors.primary)
                    }
                }
                return@Column
            }

            val sunDay = remember(w) {
                SunCalculator.sunDay(System.currentTimeMillis(), w.latitude, w.longitude, TimeZone.getDefault())
            }
            val (sunrise, sunset) = when (sunDay) {
                is SunCalculator.SunDay.Normal -> formatTime(sunDay.sunriseMillis) to formatTime(sunDay.sunsetMillis)
                else -> "—" to "—"
            }

            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(stringResource(R.string.sunrise))
                    Text(sunrise, style = NoxTheme.type.display, color = colors.onBackground)
                }
                Column(Modifier.weight(1f)) {
                    SectionLabel(stringResource(R.string.sunset))
                    Text(sunset, style = NoxTheme.type.display, color = colors.onBackground)
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(stringResource(R.string.wind))
                    Text(
                        String.format(locale, "%.0f m/s · %d°", w.windSpeed, w.windDirection),
                        style = NoxTheme.type.heading,
                        color = colors.onBackground
                    )
                    Text(
                        String.format(locale, "%.0f °C · %d %%", w.temperature, w.humidity),
                        style = NoxTheme.type.bodySmall,
                        color = colors.onSurfaceMuted
                    )
                }
                // Meteorological direction is where the wind comes from; the arrow shows where it goes.
                Icon(
                    Icons.Filled.Navigation,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier
                        .size(32.dp)
                        .rotate(w.windDirection + 180f)
                )
            }

            Text(
                stringResource(R.string.last_updated, formatTime(w.timestamp)),
                style = NoxTheme.type.bodySmall,
                color = colors.onSurfaceMuted
            )
        }
    }
}
