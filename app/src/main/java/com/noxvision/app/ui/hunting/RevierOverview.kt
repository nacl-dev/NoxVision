package com.noxvision.app.ui.hunting

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.noxvision.app.R
import com.noxvision.app.hunting.BagList
import com.noxvision.app.hunting.HuntingTimes
import com.noxvision.app.hunting.HuntingYear
import com.noxvision.app.hunting.StandAdvisor
import com.noxvision.app.hunting.StandWindFit
import com.noxvision.app.hunting.WindSector
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.location.HuntingLocationManager
import com.noxvision.app.hunting.moon.MoonPhaseCalculator
import com.noxvision.app.hunting.sun.SunCalculator
import com.noxvision.app.hunting.weather.HourlyForecast
import com.noxvision.app.hunting.weather.WeatherApiClient
import com.noxvision.app.hunting.weather.WeatherCache
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.SectionLabel
import com.noxvision.app.ui.components.StatusDot
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Top of the hunting tab, ordered by what matters before and during a sit:
 * legal shooting time and light, wind now and over the evening, which stand suits that wind,
 * and the bag of the current hunting year.
 */
@Composable
fun RevierOverview(
    onOpenWeather: () -> Unit,
    onOpenBagList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { HuntingDatabase.getDatabase(context) }
    val weatherCache = remember { WeatherCache(context) }
    val locationManager = remember { HuntingLocationManager(context) }

    var weather by remember { mutableStateOf<CachedWeather?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        weather = weatherCache.getCachedWeather()
        loaded = true
        // Refresh in the background when location is allowed; the cache limits real requests
        // to one every 30 minutes.
        if (locationManager.hasLocationPermission()) {
            try {
                locationManager.getCurrentLocation()?.let { location ->
                    weatherCache.getWeather(location.latitude, location.longitude)?.let { weather = it }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the cached weather; the weather screen shows errors in detail.
            }
        }
    }

    val stands by db.huntingStandDao().getAllStands().collectAsState(initial = emptyList())
    val records by db.huntRecordDao().getAllRecords().collectAsState(initial = emptyList())

    Column(modifier, verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
        TodayCard(weather = weather, loaded = loaded, onOpenWeather = onOpenWeather)
        weather?.let { WindCard(it) }
        StandsCard(
            stands = stands,
            weather = weather,
            onUpdateStand = { updated ->
                scope.launch(Dispatchers.IO) { db.huntingStandDao().update(updated) }
            }
        )
        BagCard(records = records, onOpenBagList = onOpenBagList)
    }
}

// ==================== Today: legal time, light, moon ====================

@Composable
internal fun TodayCard(weather: CachedWeather?, loaded: Boolean, onOpenWeather: () -> Unit) {
    val context = LocalContext.current
    val colors = NoxTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { DateFormat.getTimeFormat(context) }
    fun time(millis: Long) = timeFormat.format(Date(millis))
    val moon = remember { MoonPhaseCalculator.calculateMoonPhase() }

    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
            SectionLabel(stringResource(R.string.today_title))

            if (weather == null) {
                if (loaded) {
                    Text(stringResource(R.string.today_no_location), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
                    TextButton(onClick = onOpenWeather) {
                        Text(stringResource(R.string.open_weather), color = colors.primary)
                    }
                }
                return@Column
            }

            // Sun times are computed for today at the weather location, so they stay right
            // even when the cached weather is old.
            val sunDay = remember(weather.latitude, weather.longitude) {
                SunCalculator.sunDay(System.currentTimeMillis(), weather.latitude, weather.longitude, TimeZone.getDefault())
            }

            if (sunDay is SunCalculator.SunDay.Normal) {
                val legal = HuntingTimes.legalDaytime(sunDay)
                Column {
                    SectionLabel(stringResource(R.string.legal_daytime_title))
                    Text(
                        "${time(legal.startMillis)} – ${time(legal.endMillis)}",
                        style = NoxTheme.type.display,
                        color = colors.onBackground
                    )
                    Text(stringResource(R.string.legal_daytime_hint), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
                }
                Row(Modifier.fillMaxWidth()) {
                    LabeledValue(stringResource(R.string.sunrise), time(sunDay.sunriseMillis), Modifier.weight(1f))
                    LabeledValue(stringResource(R.string.sunset), time(sunDay.sunsetMillis), Modifier.weight(1f))
                }
                LabeledValue(
                    stringResource(R.string.moon_short),
                    "${moon.phase.icon} ${moon.illuminationPercent.toInt().coerceIn(0, 100)} %"
                )
            } else {
                LabeledValue(
                    stringResource(R.string.moon_short),
                    "${moon.phase.icon} ${moon.illuminationPercent.toInt().coerceIn(0, 100)} %"
                )
            }
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        SectionLabel(label)
        Text(value, style = NoxTheme.type.heading, color = NoxTheme.colors.onBackground)
    }
}

// ==================== Wind now and over the next hours ====================

@Composable
internal fun WindCard(weather: CachedWeather) {
    val colors = NoxTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val forecast = remember(weather) { WeatherApiClient().decodeHourly(weather) }
    val now = remember(weather) { System.currentTimeMillis() }
    val upcoming = remember(forecast, now) { forecast.filter { it.time >= now - 30 * 60_000L }.take(10) }
    val sector = WindSector.fromDegrees(weather.windDirection)

    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
            SectionLabel(stringResource(R.string.wind))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
                WindArrow(weather.windDirection, Modifier.size(36.dp))
                Column {
                    Text(
                        if (weather.windSpeed < 0.5) stringResource(R.string.calm)
                        else stringResource(R.string.wind_from, String.format(locale, "%.0f", weather.windSpeed), stringResource(sector.labelRes)),
                        style = NoxTheme.type.heading,
                        color = colors.onBackground
                    )
                    weather.windGust?.let {
                        Text(
                            stringResource(R.string.wind_gusts, String.format(locale, "%.0f", it)),
                            style = NoxTheme.type.bodySmall,
                            color = colors.onSurfaceMuted
                        )
                    }
                }
            }

            if (upcoming.isNotEmpty()) {
                SectionLabel(stringResource(R.string.wind_forecast))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)
                ) {
                    upcoming.forEach { hour -> ForecastHour(hour, locale) }
                }
            }

            Text(stringResource(R.string.weather_attribution), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
        }
    }
}

@Composable
private fun ForecastHour(hour: HourlyForecast, locale: Locale) {
    val context = LocalContext.current
    val hourFormat = remember(locale) { DateFormat.getTimeFormat(context) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(44.dp)) {
        Text(hourFormat.format(Date(hour.time)), style = NoxTheme.type.data, color = NoxTheme.colors.onSurfaceMuted, maxLines = 1)
        WindArrow(hour.windDirection, Modifier.size(22.dp))
        Text(String.format(locale, "%.0f", hour.windSpeed), style = NoxTheme.type.data, color = NoxTheme.colors.onBackground)
        Text(stringResource(WindSector.fromDegrees(hour.windDirection).labelRes), style = NoxTheme.type.label, color = NoxTheme.colors.onSurfaceMuted)
    }
}

/** Arrow pointing where the wind blows TO (meteorological degrees give where it comes from). */
@Composable
private fun WindArrow(fromDegrees: Int, modifier: Modifier = Modifier) {
    Icon(
        Icons.Filled.Navigation,
        contentDescription = null,
        tint = NoxTheme.colors.primary,
        modifier = modifier.rotate(fromDegrees + 180f)
    )
}

// ==================== Stands for the current wind ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StandsCard(
    stands: List<HuntingStand>,
    weather: CachedWeather?,
    onUpdateStand: (HuntingStand) -> Unit
) {
    val colors = NoxTheme.colors
    var expandedId by rememberSaveable { mutableStateOf<Long?>(null) }

    val rated = remember(stands, weather) {
        stands.map { stand ->
            stand to (weather?.let { StandAdvisor.fit(stand, it.windSpeed, it.windDirection) } ?: StandWindFit.UNKNOWN)
        }.sortedBy { (_, fit) ->
            when (fit) {
                StandWindFit.GOOD -> 0
                StandWindFit.CALM -> 1
                StandWindFit.UNKNOWN -> 2
                StandWindFit.BAD -> 3
            }
        }
    }

    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = NoxSpacing.m)) {
            SectionLabel(stringResource(R.string.stands_title), Modifier.padding(horizontal = NoxSpacing.l))
            if (stands.isEmpty()) {
                Text(
                    stringResource(R.string.stands_empty),
                    style = NoxTheme.type.bodySmall,
                    color = colors.onSurfaceMuted,
                    modifier = Modifier.padding(horizontal = NoxSpacing.l, vertical = NoxSpacing.s)
                )
                return@Column
            }
            rated.forEachIndexed { index, (stand, fit) ->
                if (index > 0) HorizontalDivider(color = colors.outline)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = NoxSpacing.touchTarget)
                        .clickable(role = Role.Button) { expandedId = if (expandedId == stand.id) null else stand.id }
                        .padding(horizontal = NoxSpacing.l, vertical = NoxSpacing.s),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stand.name, style = NoxTheme.type.body, color = colors.onBackground)
                        val winds = WindSector.fromMask(stand.goodWindMask)
                        Text(
                            if (winds.isEmpty()) stringResource(stand.type.displayNameRes)
                            else stringResource(stand.type.displayNameRes) + " · " + winds.map { stringResource(it.labelRes) }.joinToString(", "),
                            style = NoxTheme.type.bodySmall,
                            color = colors.onSurfaceMuted
                        )
                    }
                    FitBadge(fit)
                }
                if (expandedId == stand.id) {
                    Column(Modifier.padding(horizontal = NoxSpacing.l, vertical = NoxSpacing.s)) {
                        Text(stringResource(R.string.stand_good_winds), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
                            WindSector.entries.forEach { sector ->
                                val selected = stand.goodWindMask and sector.bit != 0
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateStand(stand.copy(goodWindMask = stand.goodWindMask xor sector.bit)) },
                                    label = { Text(stringResource(sector.labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primary,
                                        selectedLabelColor = colors.onPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FitBadge(fit: StandWindFit) {
    val colors = NoxTheme.colors
    val (color, label) = when (fit) {
        StandWindFit.GOOD -> colors.success to stringResource(R.string.stand_fit_good)
        StandWindFit.BAD -> colors.error to stringResource(R.string.stand_fit_bad)
        StandWindFit.CALM -> colors.warning to stringResource(R.string.stand_fit_calm)
        StandWindFit.UNKNOWN -> Color.Transparent to stringResource(R.string.stand_fit_unknown)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NoxSpacing.xs)) {
        if (color != Color.Transparent) StatusDot(color)
        Text(label, style = NoxTheme.type.bodySmall, color = if (fit == StandWindFit.UNKNOWN) colors.primary else colors.onBackground)
    }
}

// ==================== Bag of the current hunting year ====================

@Composable
internal fun BagCard(records: List<HuntRecord>, onOpenBagList: () -> Unit) {
    val colors = NoxTheme.colors
    val zone = remember { TimeZone.getDefault() }
    val year = remember { HuntingYear.of(System.currentTimeMillis(), zone) }
    val lines = remember(records) { BagList.summarize(records, year, zone) }
    val total = lines.sumOf { it.count }

    NoxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
            SectionLabel(stringResource(R.string.bag_title, year.label))
            if (lines.isEmpty()) {
                Text(stringResource(R.string.bag_empty), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
            } else {
                lines.take(6).forEach { line ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            listOfNotNull(line.wildlifeType, line.gender).joinToString(" · "),
                            style = NoxTheme.type.body,
                            color = colors.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${line.count}", style = NoxTheme.type.data, color = colors.onBackground)
                    }
                }
                Text(stringResource(R.string.bag_total, total), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
            }
            TextButton(onClick = onOpenBagList) {
                Text(stringResource(R.string.bag_list), color = colors.primary)
            }
        }
    }
}
