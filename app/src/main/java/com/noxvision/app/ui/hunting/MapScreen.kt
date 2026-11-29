package com.noxvision.app.ui.hunting

import com.noxvision.app.hunting.WindSector
import androidx.compose.runtime.mutableIntStateOf
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.noxvision.app.R
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.location.HuntingLocationManager
import com.noxvision.app.hunting.maps.OfflineMapManager
import com.noxvision.app.ui.NightColors
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.util.Locale

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val db = remember { HuntingDatabase.getDatabase(context) }
    val mapManager = remember { OfflineMapManager(context) }
    val locationManager = remember { HuntingLocationManager(context) }

    var mapView by remember { mutableStateOf<MapView?>(null) }
    var showAddStandDialog by remember { mutableStateOf(false) }
    var longPressLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var cacheSize by remember { mutableLongStateOf(mapManager.getCacheSize()) }

    val huntingStands by db.huntingStandDao().getAllStands().collectAsState(initial = emptyList())
    val waypoints by db.waypointDao().getAllWaypoints().collectAsState(initial = emptyList())

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            mapView?.let { map ->
                val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), map)
                locationOverlay.enableMyLocation()
                locationOverlay.enableFollowLocation()
                map.overlays.add(locationOverlay)
                map.invalidate()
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

    // Update markers when data changes
    LaunchedEffect(huntingStands, waypoints) {
        mapView?.let { map ->
            // Remove existing markers (keep other overlays)
            map.overlays.removeAll { it is Marker }

            // Add hunting stand markers
            huntingStands.forEach { stand ->
                val marker = Marker(map)
                marker.position = GeoPoint(stand.latitude, stand.longitude)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                marker.title = stand.name
                marker.snippet = context.getString(stand.type.displayNameRes)
                map.overlays.add(marker)
            }

            // Add waypoint markers
            waypoints.forEach { waypoint ->
                val marker = Marker(map)
                marker.position = GeoPoint(waypoint.latitude, waypoint.longitude)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                marker.title = context.getString(waypoint.type.displayNameRes)
                map.overlays.add(marker)
            }

            map.invalidate()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.map),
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
                actions = {
                    IconButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                scope.launch {
                                    val location = locationManager.getCurrentLocation()
                                    location?.let { loc ->
                                        mapView?.controller?.animateTo(GeoPoint(loc.latitude, loc.longitude))
                                        mapView?.controller?.setZoom(15.0)
                                    }
                                }
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        }
                    ) {
                        Icon(
                            Icons.Filled.MyLocation,
                            contentDescription = stringResource(R.string.my_location),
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // OSMDroid MapView
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    mapManager.createMapView(ctx).apply {
                        setMultiTouchControls(true)
                        controller.setZoom(OfflineMapManager.DEFAULT_ZOOM)
                        controller.setCenter(OfflineMapManager.DEFAULT_CENTER)
                        minZoomLevel = OfflineMapManager.MIN_ZOOM
                        maxZoomLevel = OfflineMapManager.MAX_ZOOM

                        // Add long press handler for adding hunting stands
                        val mapEventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false

                            override fun longPressHelper(p: GeoPoint?): Boolean {
                                p?.let {
                                    longPressLocation = it
                                    showAddStandDialog = true
                                }
                                return true
                            }
                        })
                        overlays.add(0, mapEventsOverlay)

                        // Add location overlay if permission granted
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                            val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(ctx), this)
                            locationOverlay.enableMyLocation()
                            overlays.add(locationOverlay)
                        }

                        mapView = this
                    }
                },
                update = { }
            )

            // Zoom controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FloatingActionButton(
                    onClick = { mapView?.controller?.zoomIn() },
                    containerColor = NightColors.surface,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.zoom_in))
                }
                FloatingActionButton(
                    onClick = { mapView?.controller?.zoomOut() },
                    containerColor = NightColors.surface,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.zoom_out))
                }
            }

            // Info card
            Card(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                colors = CardDefaults.cardColors(containerColor = NightColors.surface.copy(alpha = 0.9f)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = stringResource(R.string.hunting_stands, huntingStands.size),
                        color = NightColors.onSurface,
                        fontSize = 12.sp
                    )
                    Text(
                        text = stringResource(R.string.waypoints_count, waypoints.size),
                        color = NightColors.onSurface,
                        fontSize = 12.sp
                    )
                    Text(
                        text = stringResource(R.string.cache_size, mapManager.formatCacheSize(cacheSize)),
                        color = NightColors.onBackground,
                        fontSize = 10.sp
                    )
                    Text(
                        text = stringResource(R.string.long_press_hint),
                        color = NightColors.onBackground,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }

    // Add hunting stand dialog
    val standLocation = longPressLocation
    if (showAddStandDialog && standLocation != null) {
        var standName by remember { mutableStateOf("") }
        var standType by remember { mutableStateOf(HuntingStandType.HOCHSITZ) }
        var standWindMask by remember { mutableIntStateOf(0) }
        var standTypeExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showAddStandDialog = false
                longPressLocation = null
            },
            title = { Text(stringResource(R.string.add_hunting_stand)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = standName,
                        onValueChange = { standName = it },
                        label = { Text(stringResource(R.string.stand_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = standTypeExpanded,
                        onExpandedChange = { standTypeExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = stringResource(standType.displayNameRes),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.stand_type)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = standTypeExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = true)
                        )
                        ExposedDropdownMenu(
                            expanded = standTypeExpanded,
                            onDismissRequest = { standTypeExpanded = false }
                        ) {
                            HuntingStandType.entries.forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(type.displayNameRes)) },
                                    onClick = {
                                        standType = type
                                        standTypeExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Which wind (where it comes from) keeps the scent away from the game.
                    Text(stringResource(R.string.stand_good_winds), fontSize = 12.sp)
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WindSector.entries.forEach { sector ->
                            FilterChip(
                                selected = standWindMask and sector.bit != 0,
                                onClick = { standWindMask = standWindMask xor sector.bit },
                                label = { Text(stringResource(sector.labelRes)) }
                            )
                        }
                    }

                    Text(
                        text = stringResource(
                            R.string.stand_position,
                            "${String.format(Locale.US, "%.5f", standLocation.latitude)}, ${String.format(Locale.US, "%.5f", standLocation.longitude)}"
                        ),
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (standName.isNotBlank()) {
                            // Build the stand before launching: longPressLocation is reset
                            // below, before the coroutine runs.
                            val stand = HuntingStand(
                                name = standName,
                                latitude = standLocation.latitude,
                                longitude = standLocation.longitude,
                                type = standType,
                                notes = null,
                                goodWindMask = standWindMask
                            )
                            scope.launch {
                                db.huntingStandDao().insert(stand)
                            }
                        }
                        showAddStandDialog = false
                        longPressLocation = null
                    },
                    enabled = standName.isNotBlank()
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddStandDialog = false
                        longPressLocation = null
                    }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
