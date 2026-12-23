package com.noxvision.app.ui.hunting

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.noxvision.app.R
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.TrackPoint
import com.noxvision.app.hunting.database.entities.Waypoint
import com.noxvision.app.hunting.database.entities.WaypointType
import com.noxvision.app.hunting.location.CompassData
import com.noxvision.app.hunting.location.CompassSensor
import com.noxvision.app.hunting.location.HuntingLocationManager
import com.noxvision.app.hunting.location.TrackRecorder
import com.noxvision.app.ui.NightColors
import com.noxvision.app.ui.SettingsSectionHeader
import com.noxvision.app.ui.components.NoxButton
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NachsucheScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { HuntingDatabase.getDatabase(context) }
    val locationManager = remember { HuntingLocationManager(context) }
    val compassSensor = remember { CompassSensor(context) }

    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var compassData by remember { mutableStateOf<CompassData?>(null) }
    var selectedWaypoint by remember { mutableStateOf<Waypoint?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(WaypointType.ANSCHUSS) }

    // The kill this search belongs to; null = not assigned.
    var selectedHuntId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Start time of the running recording. Its points are stored as they come in.
    var recordingTrackId by rememberSaveable { mutableStateOf<Long?>(null) }
    var assignTarget by remember { mutableStateOf<AssignTarget?>(null) }

    val hunts by db.huntRecordDao().getAllRecords().collectAsState(initial = emptyList())
    val allWaypoints by db.waypointDao().getAllWaypoints().collectAsState(initial = emptyList())
    val allTrackPoints by db.trackPointDao().getAll().collectAsState(initial = emptyList())
    val waypoints = remember(allWaypoints, selectedHuntId) {
        allWaypoints.filter { it.huntRecordId == selectedHuntId }
    }
    val tracks = remember(allTrackPoints, selectedHuntId) {
        allTrackPoints.filter { it.huntRecordId == selectedHuntId }.groupBy { it.trackId }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            locationManager.getLocationUpdates(2000).collect { currentLocation = it }
        }
    }

    // Record the walked track while this screen is open. Location is foreground only, so the
    // display stays on during a recording.
    val view = LocalView.current
    DisposableEffect(view, recordingTrackId) {
        view.keepScreenOn = recordingTrackId != null
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(recordingTrackId) {
        val trackId = recordingTrackId ?: return@LaunchedEffect
        val huntId = selectedHuntId
        var last = db.trackPointDao().getAll().first().lastOrNull { it.trackId == trackId }
        snapshotFlow { currentLocation }.filterNotNull().collect { location ->
            if (TrackRecorder.shouldRecord(last, location.latitude, location.longitude, location.accuracy)) {
                val point = TrackPoint(
                    trackId = trackId,
                    huntRecordId = huntId,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    timestamp = System.currentTimeMillis(),
                    accuracy = location.accuracy
                )
                db.trackPointDao().insert(point)
                last = point
            }
        }
    }

    // Start compass updates
    LaunchedEffect(Unit) {
        if (compassSensor.isAvailable) {
            scope.launch {
                compassSensor.getCompassUpdates().collect { data ->
                    compassData = data
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tracking),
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
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (hasLocationPermission) {
                        showAddDialog = true
                    } else {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                containerColor = NightColors.primary,
                modifier = Modifier.padding(bottom = 32.dp)
            ) {
                Icon(Icons.Filled.AddLocation, contentDescription = stringResource(R.string.add_waypoint))
            }
        },
        containerColor = NightColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            HuntSelector(
                hunts = hunts,
                selectedId = selectedHuntId,
                // A running track belongs to the kill it was started for.
                enabled = recordingTrackId == null,
                onSelect = {
                    selectedHuntId = it
                    selectedWaypoint = null
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Compass Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NightColors.surface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (compassSensor.isAvailable && compassData != null) {
                        val bearing = selectedWaypoint?.let { wp ->
                            currentLocation?.let { loc ->
                                HuntingLocationManager.calculateBearing(
                                    loc.latitude, loc.longitude,
                                    wp.latitude, wp.longitude
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.size(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TrackingCompass(
                                compassAzimuth = compassData!!.azimuth,
                                targetBearing = bearing
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "${compassData!!.azimuth.toInt()}\u00B0 ${compassData!!.direction}",
                            color = NightColors.onSurface,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium
                        )

                        if (selectedWaypoint != null && currentLocation != null) {
                            val distance = HuntingLocationManager.calculateDistance(
                                currentLocation!!.latitude, currentLocation!!.longitude,
                                selectedWaypoint!!.latitude, selectedWaypoint!!.longitude
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = HuntingLocationManager.formatDistance(distance),
                                color = NightColors.primary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(
                                    R.string.target,
                                    stringResource(selectedWaypoint!!.type.displayNameRes)
                                ),
                                color = NightColors.onBackground,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Icon(
                            Icons.Filled.ExploreOff,
                            contentDescription = null,
                            tint = NightColors.onBackground,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.compass_unavailable),
                            color = NightColors.onBackground,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Current position
            if (currentLocation != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = NightColors.surface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.MyLocation,
                            contentDescription = null,
                            tint = NightColors.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.current_position),
                                color = NightColors.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = HuntingLocationManager.formatCoordinates(
                                    currentLocation!!.latitude,
                                    currentLocation!!.longitude
                                ),
                                color = NightColors.onBackground,
                                fontSize = 12.sp
                            )
                            Text(
                                text = stringResource(R.string.accuracy, currentLocation!!.accuracy.toInt()),
                                color = NightColors.onBackground,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Walked track
            SettingsSectionHeader(
                icon = {
                    Icon(
                        Icons.Filled.Route,
                        contentDescription = null,
                        tint = NightColors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                title = stringResource(R.string.track_section)
            )

            NoxButton(
                text = stringResource(if (recordingTrackId == null) R.string.track_start else R.string.track_stop),
                icon = if (recordingTrackId == null) Icons.Filled.PlayArrow else Icons.Filled.Stop,
                secondary = recordingTrackId == null,
                onClick = {
                    when {
                        recordingTrackId != null -> recordingTrackId = null
                        hasLocationPermission -> recordingTrackId = System.currentTimeMillis()
                        else -> locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = stringResource(R.string.track_hint),
                color = NightColors.onBackground,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            tracks.forEach { (trackId, points) ->
                key(trackId) {
                    TrackCard(
                        trackId = trackId,
                        points = points,
                        isRecording = trackId == recordingTrackId,
                        onAssign = { assignTarget = AssignTarget.Track(trackId) },
                        onDelete = { scope.launch { db.trackPointDao().deleteTrack(trackId) } }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Waypoints list
            SettingsSectionHeader(
                icon = {
                    Icon(
                        Icons.Filled.PinDrop,
                        contentDescription = null,
                        tint = NightColors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                title = stringResource(R.string.waypoints)
            )

            if (waypoints.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = NightColors.surface),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.no_waypoints),
                            color = NightColors.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.tap_to_add_waypoint),
                            color = NightColors.onBackground,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                waypoints.forEach { waypoint ->
                    key(waypoint.id) {
                        WaypointCard(
                            waypoint = waypoint,
                            isSelected = selectedWaypoint?.id == waypoint.id,
                            currentLocation = currentLocation,
                            onSelect = { selectedWaypoint = waypoint },
                            onAssign = { assignTarget = AssignTarget.Point(waypoint) },
                            onDelete = {
                                scope.launch {
                                    db.waypointDao().delete(waypoint)
                                    if (selectedWaypoint?.id == waypoint.id) {
                                        selectedWaypoint = null
                                    }
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    assignTarget?.let { target ->
        AssignDialog(
            hunts = hunts,
            onAssign = { huntId ->
                assignTarget = null
                scope.launch {
                    when (target) {
                        is AssignTarget.Point -> {
                            db.waypointDao().update(target.waypoint.copy(huntRecordId = huntId))
                            if (selectedWaypoint?.id == target.waypoint.id) selectedWaypoint = null
                        }
                        is AssignTarget.Track -> db.trackPointDao().assignTrack(target.trackId, huntId)
                    }
                }
            },
            onDismiss = { assignTarget = null }
        )
    }

    // Add waypoint dialog
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.add_waypoint)) },
            text = {
                Column {
                    Text(stringResource(R.string.select_type))
                    Spacer(modifier = Modifier.height(12.dp))

                    WaypointType.entries.forEach { type ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = NightColors.primary,
                                    unselectedColor = NightColors.onBackground
                                )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(type.displayNameRes))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        currentLocation?.let { loc ->
                            scope.launch {
                                val waypoint = Waypoint(
                                    huntRecordId = selectedHuntId,
                                    latitude = loc.latitude,
                                    longitude = loc.longitude,
                                    type = selectedType,
                                    timestamp = System.currentTimeMillis(),
                                    compassBearing = compassData?.azimuth,
                                    notes = null
                                )
                                db.waypointDao().insert(waypoint)
                            }
                        }
                        showAddDialog = false
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/** What the assign dialog moves to another kill. */
private sealed interface AssignTarget {
    data class Point(val waypoint: Waypoint) : AssignTarget
    data class Track(val trackId: Long) : AssignTarget
}

/** "Rehwild Bock, 12.10.2026 18:40" */
private fun HuntRecord.label(): String {
    val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(timestamp))
    return "${listOfNotNull(wildlifeType, gender).joinToString(" ")}, $date"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HuntSelector(
    hunts: List<HuntRecord>,
    selectedId: Long?,
    enabled: Boolean,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            value = hunts.find { it.id == selectedId }?.label() ?: stringResource(R.string.no_kill_assigned),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.tracking_for_kill)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = enabled),
            colors = huntingTextFieldColors()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.no_kill_assigned)) },
                onClick = {
                    expanded = false
                    onSelect(null)
                }
            )
            hunts.forEach { hunt ->
                DropdownMenuItem(
                    text = { Text(hunt.label()) },
                    onClick = {
                        expanded = false
                        onSelect(hunt.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun AssignDialog(
    hunts: List<HuntRecord>,
    onAssign: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.assign_to_kill)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                TextButton(onClick = { onAssign(null) }) { Text(stringResource(R.string.no_kill_assigned)) }
                hunts.forEach { hunt ->
                    TextButton(onClick = { onAssign(hunt.id) }) { Text(hunt.label()) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun TrackCard(
    trackId: Long,
    points: List<TrackPoint>,
    isRecording: Boolean,
    onAssign: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }
    val length = remember(points) { TrackRecorder.length(points) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = NightColors.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HuntingLocationManager.formatDistance(length),
                    color = if (isRecording) NightColors.primary else NightColors.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = dateFormat.format(Date(trackId)),
                    color = NightColors.onBackground,
                    fontSize = 12.sp
                )
            }
            if (!isRecording) {
                IconButton(onClick = onAssign) {
                    Icon(
                        Icons.Filled.Link,
                        contentDescription = stringResource(R.string.assign_to_kill),
                        tint = NightColors.onSurface
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = NightColors.error
                    )
                }
            }
        }
    }
}

@Composable
private fun WaypointCard(
    waypoint: Waypoint,
    isSelected: Boolean,
    currentLocation: Location?,
    onSelect: () -> Unit,
    onAssign: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) NightColors.primary.copy(alpha = 0.2f) else NightColors.surface
        ),
        shape = RoundedCornerShape(12.dp),
        onClick = onSelect
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = getWaypointColor(waypoint.type),
                modifier = Modifier.size(12.dp)
            ) {}

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(waypoint.type.displayNameRes),
                    color = NightColors.onSurface,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = dateFormat.format(Date(waypoint.timestamp)),
                    color = NightColors.onBackground,
                    fontSize = 12.sp
                )
                currentLocation?.let { loc ->
                    val distance = HuntingLocationManager.calculateDistance(
                        loc.latitude, loc.longitude,
                        waypoint.latitude, waypoint.longitude
                    )
                    Text(
                        text = HuntingLocationManager.formatDistance(distance),
                        color = NightColors.primary,
                        fontSize = 12.sp
                    )
                }
            }

            IconButton(onClick = onAssign) {
                Icon(
                    Icons.Filled.Link,
                    contentDescription = stringResource(R.string.assign_to_kill),
                    tint = NightColors.onSurface
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = NightColors.error
                )
            }
        }
    }
}

@Composable
private fun TrackingCompass(
    compassAzimuth: Float,
    targetBearing: Float?
) {
    val primaryColor = NightColors.primary
    val backgroundColor = NightColors.onBackground
    val targetColor = NightColors.error

    val strokeStyle = remember { androidx.compose.ui.graphics.drawscope.Stroke(width = 2f) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension / 2

        // Draw compass circle
        drawCircle(
            color = backgroundColor.copy(alpha = 0.3f),
            radius = radius,
            center = center,
            style = strokeStyle
        )

        // Draw cardinal direction markers (fixed, compass rotates)
        rotate(-compassAzimuth, center) {
            for (i in 0 until 8) {
                val angle = i * 45f
                rotate(angle, center) {
                    drawLine(
                        color = if (i == 0) primaryColor else backgroundColor,
                        start = Offset(center.x, center.y - radius + 8),
                        end = Offset(center.x, center.y - radius + if (i % 2 == 0) 20 else 14),
                        strokeWidth = if (i == 0) 4f else 2f
                    )
                }
            }

            // Draw N marker
            drawCircle(
                color = primaryColor,
                radius = 8f,
                center = Offset(center.x, center.y - radius + 28)
            )
        }

        // Draw target direction arrow if we have a target
        if (targetBearing != null) {
            val relativeBearing = targetBearing - compassAzimuth
            rotate(relativeBearing, center) {
                // Target arrow
                drawLine(
                    color = targetColor,
                    start = center,
                    end = Offset(center.x, center.y - radius * 0.7f),
                    strokeWidth = 6f
                )
                // Arrow head
                drawLine(
                    color = targetColor,
                    start = Offset(center.x, center.y - radius * 0.7f),
                    end = Offset(center.x - 12, center.y - radius * 0.5f),
                    strokeWidth = 6f
                )
                drawLine(
                    color = targetColor,
                    start = Offset(center.x, center.y - radius * 0.7f),
                    end = Offset(center.x + 12, center.y - radius * 0.5f),
                    strokeWidth = 6f
                )
            }
        }

        // Center dot
        drawCircle(
            color = primaryColor,
            radius = 6f,
            center = center
        )
    }
}

private fun getWaypointColor(type: WaypointType): Color {
    return when (type) {
        WaypointType.ANSCHUSS -> Color(0xFFFF5722)
        WaypointType.LAST_SEEN -> Color(0xFFFFEB3B)
        WaypointType.BLOOD_TRAIL -> Color(0xFFF44336)
        WaypointType.RECOVERY -> Color(0xFF4CAF50)
        WaypointType.CUSTOM -> Color(0xFF2196F3)
    }
}
