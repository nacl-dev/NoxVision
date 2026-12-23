package com.noxvision.app.ui.hunting

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.noxvision.app.CameraSettings
import com.noxvision.app.R
import com.noxvision.app.HuntingAssistantCountry
import com.noxvision.app.hunting.HuntPhotoStore
import com.noxvision.app.hunting.calendar.HuntingSeasonData
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.WindSector
import com.noxvision.app.hunting.needsTrichinaSample
import com.noxvision.app.hunting.database.entities.WildlifeTypes
import com.noxvision.app.hunting.location.HuntingLocationManager
import com.noxvision.app.hunting.maps.OfflineMapManager
import com.noxvision.app.hunting.moon.MoonPhaseCalculator
import com.noxvision.app.ui.NightColors
import com.noxvision.app.ui.SettingsSectionHeader
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbschussFormScreen(
    recordId: Long?,
    selectedCountry: HuntingAssistantCountry = HuntingAssistantCountry.GERMANY,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val db = remember { HuntingDatabase.getDatabase(context) }

    var wildlifeType by remember { mutableStateOf("Rehwild") }
    var gender by remember { mutableStateOf<String?>(null) }
    var estimatedWeight by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var bundesland by remember { mutableStateOf(CameraSettings.getHuntingState(context)) }
    var existingRegion by remember { mutableStateOf<String?>(null) }
    val showGermanStateSelector = selectedCountry.supportsGermanSeasons
    var isLoading by remember { mutableStateOf(false) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    // Photo path in the stored record; the picture itself is copied when the entry is saved.
    var storedPhotoPath by remember { mutableStateOf<String?>(null) }

    // Streckenliste / game-meat records (schema v2)
    var killTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var standId by remember { mutableStateOf<Long?>(null) }
    var shotDistance by remember { mutableStateOf("") }
    var caliber by remember { mutableStateOf("") }
    var gameTagNumber by remember { mutableStateOf("") }
    var trichinaSampleNumber by remember { mutableStateOf("") }
    var trackingRequired by remember { mutableStateOf(false) }
    // Kept from the stored record so editing does not overwrite them with today's values.
    var storedMoonPhase by remember { mutableStateOf<String?>(null) }
    var storedWeatherSnapshot by remember { mutableStateOf<String?>(null) }
    val stands by db.huntingStandDao().getAllStands().collectAsState(initial = emptyList())

    // Load existing record if editing
    LaunchedEffect(recordId) {
        if (recordId != null) {
            val record = db.huntRecordDao().getRecordById(recordId)
            record?.let {
                wildlifeType = it.wildlifeType
                gender = it.gender
                estimatedWeight = it.estimatedWeight?.toString() ?: ""
                notes = it.notes ?: ""
                latitude = it.latitude
                longitude = it.longitude
                existingRegion = it.bundesland
                if (showGermanStateSelector) {
                    it.bundesland?.let { bl ->
                        HuntingSeasonData.Bundesland.entries.find { b -> b.displayName == bl }?.let { found ->
                            bundesland = found
                        }
                    }
                }
                storedPhotoPath = it.thermalImagePath
                it.thermalImagePath?.let { path ->
                    photoUri = path.toUri()
                }
                killTime = it.timestamp
                standId = it.standId
                shotDistance = it.shotDistance?.toString() ?: ""
                caliber = it.caliber ?: ""
                gameTagNumber = it.gameTagNumber ?: ""
                trichinaSampleNumber = it.trichinaSampleNumber ?: ""
                trackingRequired = it.trackingRequired
                storedMoonPhase = it.moonPhase
                storedWeatherSnapshot = it.weatherSnapshot
            }
        } else {
            // Most hunters shoot the same rifle: prefill the calibre of the last entry.
            db.huntRecordDao().getLatestCaliber()?.let { caliber = it }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (recordId == null) stringResource(R.string.new_kill) else stringResource(R.string.edit_kill),
                        color = NightColors.onSurface
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = NightColors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NightColors.background
                )
            )
        },
        containerColor = NightColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            WildlifeSection(
                wildlifeType = wildlifeType,
                onWildlifeTypeChange = {
                    wildlifeType = it
                    gender = null // Reset gender when type changes
                },
                gender = gender,
                onGenderChange = { gender = it },
                estimatedWeight = estimatedWeight,
                onEstimatedWeightChange = { estimatedWeight = it }
            )

            KillTimeSection(killTime = killTime, onKillTimeChange = { killTime = it })

            HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 4.dp))

            ProofSection(
                wildlifeType = wildlifeType,
                gender = gender,
                stands = stands,
                standId = standId,
                onStandIdChange = { standId = it },
                shotDistance = shotDistance,
                onShotDistanceChange = { shotDistance = it },
                caliber = caliber,
                onCaliberChange = { caliber = it },
                gameTagNumber = gameTagNumber,
                onGameTagNumberChange = { gameTagNumber = it },
                trichinaSampleNumber = trichinaSampleNumber,
                onTrichinaSampleNumberChange = { trichinaSampleNumber = it },
                trackingRequired = trackingRequired,
                onTrackingRequiredChange = { trackingRequired = it }
            )

            HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 4.dp))

            LocationSection(
                latitude = latitude,
                longitude = longitude,
                onLocationChange = { lat, lon ->
                    latitude = lat
                    longitude = lon
                },
                bundesland = bundesland,
                onBundeslandChange = { bundesland = it },
                showBundeslandSelector = showGermanStateSelector
            )

            HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 4.dp))

            PhotoSection(
                photoUri = photoUri,
                onPhotoUriChange = { photoUri = it }
            )

            HorizontalDivider(color = NightColors.surface, modifier = Modifier.padding(vertical = 4.dp))

            NotesSection(
                notes = notes,
                onNotesChange = { notes = it }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Save Button
            com.noxvision.app.ui.components.NoxButton(
                text = stringResource(R.string.save),
                icon = Icons.Filled.Save,
                loading = isLoading,
                onClick = {
                    isLoading = true
                    scope.launch {
                        // Picked photos are only readable until the app restarts: keep a copy.
                        val picked = photoUri
                        val photoPath = when {
                            picked == null -> null
                            HuntPhotoStore.isOwn(context, picked.toString()) -> picked.toString()
                            else -> HuntPhotoStore.importPhoto(context, picked)
                                // Entries of older versions may point to a photo that is gone.
                                ?: picked.toString().takeIf { it == storedPhotoPath }
                        }
                        if (picked != null && photoPath == null) {
                            isLoading = false
                            Toast.makeText(context, resources.getString(R.string.photo_copy_failed), Toast.LENGTH_LONG).show()
                            return@launch
                        }

                        val moonPhase = storedMoonPhase
                            ?: MoonPhaseCalculator.calculateMoonPhase(killTime).phase.germanName
                        val weatherSnapshot = storedWeatherSnapshot
                            ?: weatherSnapshotFor(db.weatherDao().getCachedWeather(), killTime)

                        val record = HuntRecord(
                            id = recordId ?: 0,
                            timestamp = killTime,
                            latitude = latitude,
                            longitude = longitude,
                            wildlifeType = wildlifeType,
                            gender = gender,
                            estimatedWeight = estimatedWeight.toIntOrNull(),
                            notes = notes.ifBlank { null },
                            thermalImagePath = photoPath,
                            moonPhase = moonPhase,
                            weatherSnapshot = weatherSnapshot,
                            bundesland = if (showGermanStateSelector) bundesland.displayName else existingRegion,
                            standId = standId,
                            shotDistance = shotDistance.toIntOrNull(),
                            caliber = caliber.trim().ifBlank { null },
                            gameTagNumber = gameTagNumber.trim().ifBlank { null },
                            trichinaSampleNumber = trichinaSampleNumber.trim()
                                .ifBlank { null }
                                ?.takeIf { needsTrichinaSample(wildlifeType, gender) },
                            trackingRequired = trackingRequired
                        )

                        if (recordId != null) {
                            db.huntRecordDao().update(record)
                        } else {
                            db.huntRecordDao().insert(record)
                        }

                        if (storedPhotoPath != photoPath) HuntPhotoStore.delete(context, storedPhotoPath)

                        isLoading = false
                        onSaved()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WildlifeSection(
    wildlifeType: String,
    onWildlifeTypeChange: (String) -> Unit,
    gender: String?,
    onGenderChange: (String?) -> Unit,
    estimatedWeight: String,
    onEstimatedWeightChange: (String) -> Unit
) {
    var wildlifeTypeExpanded by remember { mutableStateOf(false) }
    var genderExpanded by remember { mutableStateOf(false) }
    val genderOptions = WildlifeTypes.getGendersForType(wildlifeType)

    SettingsSectionHeader(
        icon = {
            Icon(
                Icons.Filled.Pets,
                contentDescription = null,
                tint = NightColors.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        title = stringResource(R.string.wildlife)
    )

    ExposedDropdownMenuBox(
        expanded = wildlifeTypeExpanded,
        onExpandedChange = { wildlifeTypeExpanded = it }
    ) {
        OutlinedTextField(
            value = wildlifeType,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.wildlife_type)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = wildlifeTypeExpanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true),
            colors = huntingTextFieldColors()
        )
        ExposedDropdownMenu(
            expanded = wildlifeTypeExpanded,
            onDismissRequest = { wildlifeTypeExpanded = false }
        ) {
            WildlifeTypes.ALL_TYPES.keys.forEach { type ->
                DropdownMenuItem(
                    text = { Text(type) },
                    onClick = {
                        onWildlifeTypeChange(type)
                        wildlifeTypeExpanded = false
                    }
                )
            }
        }
    }

    if (genderOptions.isNotEmpty()) {
        ExposedDropdownMenuBox(
            expanded = genderExpanded,
            onExpandedChange = { genderExpanded = it }
        ) {
            OutlinedTextField(
                value = gender ?: stringResource(R.string.not_specified),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.gender_age)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genderExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true),
                colors = huntingTextFieldColors()
            )
            ExposedDropdownMenu(
                expanded = genderExpanded,
                onDismissRequest = { genderExpanded = false }
            ) {
                genderOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onGenderChange(option)
                            genderExpanded = false
                        }
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = estimatedWeight,
        onValueChange = { if (it.all { c -> c.isDigit() }) onEstimatedWeightChange(it) },
        label = { Text(stringResource(R.string.estimated_weight)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        colors = huntingTextFieldColors()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("ClickableViewAccessibility", "LocalContextGetResourceValueCall")
@Composable
private fun LocationSection(
    latitude: Double?,
    longitude: Double?,
    onLocationChange: (Double?, Double?) -> Unit,
    bundesland: HuntingSeasonData.Bundesland,
    onBundeslandChange: (HuntingSeasonData.Bundesland) -> Unit,
    showBundeslandSelector: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationManager = remember { HuntingLocationManager(context) }
    val mapManager = remember { OfflineMapManager(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var mapView by remember { mutableStateOf<MapView?>(null) }
    var locationLoading by remember { mutableStateOf(false) }
    var bundeslandExpanded by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            locationLoading = true
            scope.launch {
                val location = locationManager.getCurrentLocation()
                location?.let {
                    onLocationChange(it.latitude, it.longitude)
                }
                locationLoading = false
            }
        }
    }

    // Lifecycle handling for MapView
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Update map marker when location changes (only if map is visible)
    LaunchedEffect(latitude, longitude, mapView) {
        if (latitude != null && longitude != null && mapView != null) {
            val map = mapView!!
            val point = GeoPoint(latitude, longitude)

            // Allow parent scroll only if not dragging
            map.setOnTouchListener { v, event ->
                v.parent.requestDisallowInterceptTouchEvent(true)
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    v.performClick()
                }
                false
            }

            // Find existing marker or create new one
            var marker = map.overlays.filterIsInstance<Marker>().firstOrNull { it.id == "location_marker" }

            if (marker == null) {
                marker = Marker(map)
                marker.id = "location_marker"
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                marker.title = context.getString(R.string.position)
                marker.isDraggable = true

                marker.setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                    override fun onMarkerDrag(marker: Marker) {}
                    override fun onMarkerDragEnd(marker: Marker) {
                        onLocationChange(marker.position.latitude, marker.position.longitude)
                    }
                    override fun onMarkerDragStart(marker: Marker) {
                        // Prevent map scrolling while dragging
                        map.parent.requestDisallowInterceptTouchEvent(true)
                    }
                })
                map.overlays.add(marker)
            }

            // Only update position if it differs significantly (to avoid loops during drag)
            val currentPos = marker.position
            if (currentPos.latitude != latitude || currentPos.longitude != longitude) {
                marker.position = point
                map.controller.animateTo(point)
            }

            map.invalidate()
        }
    }

    SettingsSectionHeader(
        icon = {
            Icon(
                Icons.Filled.LocationOn,
                contentDescription = null,
                tint = NightColors.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        title = stringResource(R.string.position)
    )

    if (latitude != null && longitude != null) {
        // Show Map with Pin
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, NightColors.surface, RoundedCornerShape(12.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    mapManager.createMapView(ctx).apply {
                        setMultiTouchControls(true)
                        controller.setZoom(16.0)
                        minZoomLevel = OfflineMapManager.MIN_ZOOM
                        maxZoomLevel = OfflineMapManager.MAX_ZOOM

                        // Disable parent scroll when touching map
                        setOnTouchListener { v, event ->
                            v.parent.requestDisallowInterceptTouchEvent(true)
                            if (event.actionMasked == MotionEvent.ACTION_UP) {
                                v.performClick()
                            }
                            false
                        }

                        mapView = this
                    }
                },
                update = { map ->
                    // Initial update handled by LaunchedEffect
                    map.controller.setCenter(GeoPoint(latitude, longitude))
                }
            )

            MapAttribution(mapManager.source, Modifier.align(Alignment.BottomStart))

            // Button to clear location / retake
            IconButton(
                onClick = {
                    onLocationChange(null, null)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(NightColors.surface.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = NightColors.error
                )
            }
        }

        Text(
            text = HuntingLocationManager.formatCoordinates(latitude, longitude),
            color = NightColors.onBackground,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
    } else {
        com.noxvision.app.ui.components.NoxButton(
            text = stringResource(R.string.capture_gps),
            icon = Icons.Filled.MyLocation,
            loading = locationLoading,
            secondary = true,
            onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    locationLoading = true
                    scope.launch {
                        val location = locationManager.getCurrentLocation()
                        location?.let {
                            onLocationChange(it.latitude, it.longitude)
                        }
                        locationLoading = false
                    }
                } else {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            },
            enabled = !locationLoading,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showBundeslandSelector) {
        ExposedDropdownMenuBox(
            expanded = bundeslandExpanded,
            onExpandedChange = { bundeslandExpanded = it }
        ) {
            OutlinedTextField(
                value = bundesland.label,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.bundesland)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bundeslandExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true),
                colors = huntingTextFieldColors()
            )
            ExposedDropdownMenu(
                expanded = bundeslandExpanded,
                onDismissRequest = { bundeslandExpanded = false }
            ) {
                HuntingSeasonData.Bundesland.entries.forEach { bl ->
                    DropdownMenuItem(
                        text = { Text(bl.label) },
                        onClick = {
                            onBundeslandChange(bl)
                            bundeslandExpanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoSection(
    photoUri: Uri?,
    onPhotoUriChange: (Uri?) -> Unit
) {
    // Image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { onPhotoUriChange(it) }
    }

    SettingsSectionHeader(
        icon = {
            Icon(
                Icons.Filled.PhotoCamera,
                contentDescription = null,
                tint = NightColors.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        title = stringResource(R.string.photo_section)
    )

    if (photoUri != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, NightColors.surface, RoundedCornerShape(12.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { imagePickerLauncher.launch("image/*") }
        ) {
            AsyncImage(
                model = photoUri,
                contentDescription = stringResource(R.string.photo),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            IconButton(
                onClick = { onPhotoUriChange(null) },
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.remove_photo),
                    tint = NightColors.error
                )
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NightColors.surface)
                .border(1.dp, NightColors.onBackground.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { imagePickerLauncher.launch("image/*") },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.AddAPhoto,
                    contentDescription = null,
                    tint = NightColors.onBackground,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.add_photo),
                    color = NightColors.onBackground,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun NotesSection(
    notes: String,
    onNotesChange: (String) -> Unit
) {
    SettingsSectionHeader(
        icon = {
            Icon(
                Icons.AutoMirrored.Filled.Notes,
                contentDescription = null,
                tint = NightColors.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        title = stringResource(R.string.notes)
    )

    OutlinedTextField(
        value = notes,
        onValueChange = onNotesChange,
        label = { Text(stringResource(R.string.additional_notes)) },
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        colors = huntingTextFieldColors()
    )
}

@Composable
internal fun huntingTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NightColors.primary,
    unfocusedBorderColor = NightColors.onBackground,
    focusedLabelColor = NightColors.primary,
    unfocusedLabelColor = NightColors.onBackground,
    cursorColor = NightColors.primary,
    focusedTextColor = NightColors.onSurface,
    unfocusedTextColor = NightColors.onSurface
)

/**
 * Short weather note for the record, taken from the cache only if it is close to the kill time
 * (within 3 hours). Format is language-neutral: "12 °C · 3 m/s 225°".
 */
private fun weatherSnapshotFor(weather: CachedWeather?, killTime: Long): String? {
    if (weather == null || kotlin.math.abs(weather.timestamp - killTime) > 3 * 3_600_000L) return null
    return String.format(
        java.util.Locale.ROOT,
        "%.0f °C · %.0f m/s %d° (%s)",
        weather.temperature,
        weather.windSpeed,
        weather.windDirection,
        WindSector.fromDegrees(weather.windDirection).name
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KillTimeSection(killTime: Long, onKillTimeChange: (Long) -> Unit) {
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val calendar = remember(killTime) { java.util.Calendar.getInstance().apply { timeInMillis = killTime } }
    val dateText = remember(killTime) { android.text.format.DateFormat.getMediumDateFormat(context).format(java.util.Date(killTime)) }
    val timeText = remember(killTime) { android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(killTime)) }

    SettingsSectionHeader(
        icon = { Icon(Icons.Filled.Event, contentDescription = null, tint = NightColors.primary, modifier = Modifier.size(18.dp)) },
        title = stringResource(R.string.kill_time)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
            Text(dateText, color = NightColors.onSurface)
        }
        OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.weight(1f)) {
            Text(timeText, color = NightColors.onSurface)
        }
    }

    if (showDatePicker) {
        // DatePicker works in UTC midnight millis; keep the local time of day.
        val utcMidnight = remember(killTime) {
            java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH), calendar.get(java.util.Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = utcMidnight,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis()
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { selected ->
                        val picked = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = selected }
                        val updated = java.util.Calendar.getInstance().apply {
                            timeInMillis = killTime
                            set(picked.get(java.util.Calendar.YEAR), picked.get(java.util.Calendar.MONTH), picked.get(java.util.Calendar.DAY_OF_MONTH))
                        }
                        onKillTimeChange(updated.timeInMillis)
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) } }
        ) { DatePicker(state = state) }
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(
            initialHour = calendar.get(java.util.Calendar.HOUR_OF_DAY),
            initialMinute = calendar.get(java.util.Calendar.MINUTE),
            is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val updated = java.util.Calendar.getInstance().apply {
                        timeInMillis = killTime
                        set(java.util.Calendar.HOUR_OF_DAY, state.hour)
                        set(java.util.Calendar.MINUTE, state.minute)
                    }
                    onKillTimeChange(updated.timeInMillis)
                    showTimePicker = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.cancel)) } },
            text = { TimePicker(state = state) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProofSection(
    wildlifeType: String,
    gender: String?,
    stands: List<HuntingStand>,
    standId: Long?,
    onStandIdChange: (Long?) -> Unit,
    shotDistance: String,
    onShotDistanceChange: (String) -> Unit,
    caliber: String,
    onCaliberChange: (String) -> Unit,
    gameTagNumber: String,
    onGameTagNumberChange: (String) -> Unit,
    trichinaSampleNumber: String,
    onTrichinaSampleNumberChange: (String) -> Unit,
    trackingRequired: Boolean,
    onTrackingRequiredChange: (Boolean) -> Unit
) {
    SettingsSectionHeader(
        icon = { Icon(Icons.Filled.Assignment, contentDescription = null, tint = NightColors.primary, modifier = Modifier.size(18.dp)) },
        title = stringResource(R.string.proof_section)
    )

    if (stands.isNotEmpty()) {
        var expanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = stands.firstOrNull { it.id == standId }?.name ?: stringResource(R.string.no_stand),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.stand_used)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true),
                colors = huntingTextFieldColors()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.no_stand)) }, onClick = {
                    onStandIdChange(null)
                    expanded = false
                })
                stands.forEach { stand ->
                    DropdownMenuItem(text = { Text(stand.name) }, onClick = {
                        onStandIdChange(stand.id)
                        expanded = false
                    })
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = shotDistance,
            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) onShotDistanceChange(it) },
            label = { Text(stringResource(R.string.shot_distance)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = huntingTextFieldColors()
        )
        OutlinedTextField(
            value = caliber,
            onValueChange = onCaliberChange,
            label = { Text(stringResource(R.string.caliber)) },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
            colors = huntingTextFieldColors()
        )
    }

    OutlinedTextField(
        value = gameTagNumber,
        onValueChange = onGameTagNumberChange,
        label = { Text(stringResource(R.string.game_tag_number)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = huntingTextFieldColors()
    )

    if (needsTrichinaSample(wildlifeType, gender)) {
        OutlinedTextField(
            value = trichinaSampleNumber,
            onValueChange = onTrichinaSampleNumberChange,
            label = { Text(stringResource(R.string.trichina_sample)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = huntingTextFieldColors()
        )
    }

    com.noxvision.app.ui.components.NoxSwitchRow(
        label = stringResource(R.string.tracking_required),
        checked = trackingRequired,
        onCheckedChange = onTrackingRequiredChange
    )
}
