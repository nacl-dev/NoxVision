package com.noxvision.app.ui.hunting

import com.noxvision.app.hunting.WindSector
import androidx.compose.runtime.mutableIntStateOf
import android.Manifest
import android.annotation.SuppressLint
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.noxvision.app.R
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.location.HuntingLocationManager
import com.noxvision.app.hunting.maps.MapMarkerIcons
import com.noxvision.app.hunting.maps.MapSource
import com.noxvision.app.hunting.maps.OfflineArea
import com.noxvision.app.hunting.maps.OfflineAreaDownloader
import com.noxvision.app.hunting.maps.OfflineMapManager
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.toArgb
import com.noxvision.app.ui.NightColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.util.Locale

/** Map tiles average about 20 KB. */
private const val TILES_PER_MB = 50

@SuppressLint("LocalContextGetResourceValueCall")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val db = remember { HuntingDatabase.getDatabase(context) }
    val mapManager = remember { OfflineMapManager(context) }
    val locationManager = remember { HuntingLocationManager(context) }

    var mapView by remember { mutableStateOf<MapView?>(null) }
    var locationOverlay by remember { mutableStateOf<MyLocationNewOverlay?>(null) }
    var markerZoomBucket by remember { mutableIntStateOf(-1) }
    var showAddStandDialog by remember { mutableStateOf(false) }
    var longPressLocation by remember { mutableStateOf<GeoPoint?>(null) }
    var mapSource by remember { mutableStateOf(mapManager.source) }
    var showLayerMenu by remember { mutableStateOf(false) }
    var plannedArea by remember { mutableStateOf<OfflineArea?>(null) }
    var areaTooLarge by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf<OfflineAreaDownloader.Progress?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var cacheSize by remember { mutableLongStateOf(mapManager.getCacheSize()) }

    val huntingStands by db.huntingStandDao().getAllStands().collectAsState(initial = emptyList())
    val waypoints by db.waypointDao().getAllWaypoints().collectAsState(initial = emptyList())
    val trackPoints by db.trackPointDao().getAll().collectAsState(initial = emptyList())

    val accentColor = com.noxvision.app.ui.theme.NoxTheme.colors.primary.toArgb()
    val onAccentColor = com.noxvision.app.ui.theme.NoxTheme.colors.onPrimary.toArgb()

    /** Blue "you are here" dot; added once, as soon as location permission exists. */
    fun ensureLocationOverlay(map: MapView): MyLocationNewOverlay? {
        if (!locationManager.hasApproximateLocationPermission()) return null
        locationOverlay?.let { return it }
        return MyLocationNewOverlay(GpsMyLocationProvider(context), map).also {
            it.enableMyLocation()
            map.overlays.add(it)
            locationOverlay = it
            map.invalidate()
        }
    }

    /**
     * Centers on the user: the last known fix is instant; without one, wait for the first GPS
     * fix of the location overlay.
     */
    fun centerOnUser(map: MapView, animate: Boolean) {
        val overlay = ensureLocationOverlay(map) ?: return
        scope.launch {
            val loc = locationManager.getCurrentLocation() ?: locationManager.getApproximateLocation()
            if (loc != null) {
                val point = GeoPoint(loc.latitude, loc.longitude)
                if (animate) {
                    map.controller.animateTo(point, OfflineMapManager.USER_ZOOM, 600L)
                } else {
                    map.controller.setZoom(OfflineMapManager.USER_ZOOM)
                    map.controller.setCenter(point)
                }
            } else {
                // Runs on a background thread, possibly after the screen was left.
                overlay.runOnFirstFix {
                    val fix = overlay.myLocation ?: return@runOnFirstFix
                    map.post {
                        if (map.isAttachedToWindow) {
                            map.controller.animateTo(fix, OfflineMapManager.USER_ZOOM, 600L)
                        }
                    }
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) mapView?.let { centerOnUser(it, animate = true) }
    }

    // On open: center on the user instead of the whole of Germany. Ask once if needed.
    var askedForLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(mapView) {
        val map = mapView ?: return@LaunchedEffect
        if (locationManager.hasApproximateLocationPermission()) {
            centerOnUser(map, animate = false)
        } else if (!askedForLocation) {
            askedForLocation = true
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun savePosition() = mapView?.let { map ->
        runCatching { mapManager.savePosition(GeoPoint(map.mapCenter), map.zoomLevelDouble) }
    }

    // Lifecycle handling for MapView
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    savePosition()
                    mapView?.onPause()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Leaving the map screen: keep the position, stop GPS and release the MapView. Without
    // onDetach() the tile loader threads and the location provider outlive the screen and can
    // call back into a map that is gone.
    DisposableEffect(Unit) {
        onDispose {
            // Reopen where the user was if no GPS fix is available next time.
            savePosition()
            locationOverlay?.disableMyLocation()
            mapView?.onDetach()
            locationOverlay = null
            mapView = null
        }
    }

    // Rebuild markers when data, map, theme or zoom bucket change. Icons scale with the zoom
    // level so stands do not shrink against the map when zooming in.
    LaunchedEffect(huntingStands, waypoints, trackPoints, mapView, markerZoomBucket, accentColor) {
        mapView?.let { map ->
            val sizeDp = MapMarkerIcons.sizeDpFor(map.zoomLevelDouble)
            val standIcon = MapMarkerIcons.stand(context.resources, accentColor, onAccentColor, sizeDp)
            val waypointIcon = MapMarkerIcons.waypoint(context.resources, accentColor, onAccentColor, sizeDp)

            // Remove existing markers (keep other overlays)
            map.overlays.removeAll { it is Marker || it is Polyline }

            // Walked follow-up tracks, below the markers
            trackPoints.groupBy { it.trackId }.values.forEach { points ->
                val line = Polyline(map)
                line.outlinePaint.color = accentColor
                line.outlinePaint.strokeWidth = 3f * context.resources.displayMetrics.density
                line.setPoints(points.map { GeoPoint(it.latitude, it.longitude) })
                line.infoWindow = null
                map.overlays.add(line)
            }

            // Add hunting stand markers
            huntingStands.forEach { stand ->
                val marker = Marker(map)
                marker.position = GeoPoint(stand.latitude, stand.longitude)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                marker.icon = standIcon
                marker.title = stand.name
                marker.snippet = context.getString(stand.type.displayNameRes)
                map.overlays.add(marker)
            }

            // Add waypoint markers
            waypoints.forEach { waypoint ->
                val marker = Marker(map)
                marker.position = GeoPoint(waypoint.latitude, waypoint.longitude)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                marker.icon = waypointIcon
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
                    Box {
                        IconButton(onClick = { showLayerMenu = true }) {
                            Icon(
                                Icons.Filled.Layers,
                                contentDescription = stringResource(R.string.map_source),
                                tint = NightColors.onSurface
                            )
                        }
                        DropdownMenu(expanded = showLayerMenu, onDismissRequest = { showLayerMenu = false }) {
                            MapSource.entries.forEach { source ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(source.labelRes)) },
                                    leadingIcon = {
                                        RadioButton(selected = source == mapSource, onClick = null)
                                    },
                                    onClick = {
                                        showLayerMenu = false
                                        mapManager.selectSource(source)
                                        mapSource = source
                                        mapView?.setTileSource(source.tileSource)
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(stringResource(R.string.map_save_area))
                                        if (!mapSource.allowsOfflineAreas) {
                                            Text(stringResource(R.string.map_save_area_bkg_only), fontSize = 12.sp)
                                        }
                                    }
                                },
                                leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                enabled = mapSource.allowsOfflineAreas && downloadJob?.isActive != true,
                                onClick = {
                                    showLayerMenu = false
                                    val box = mapView?.boundingBox
                                    plannedArea = box?.let {
                                        OfflineArea.plan(it.latNorth, it.latSouth, it.lonWest, it.lonEast)
                                    }
                                    areaTooLarge = plannedArea == null
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (locationManager.hasApproximateLocationPermission()) {
                                mapView?.let { centerOnUser(it, animate = true) }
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
                        // Tiles at physical size: labels and map symbols were tiny on
                        // high-density screens.
                        isTilesScaledToDpi = true
                        // Start where the map was left; the GPS fix then centers on the user.
                        val (center, zoom) = mapManager.lastPosition()
                            ?: (OfflineMapManager.DEFAULT_CENTER to OfflineMapManager.DEFAULT_ZOOM)
                        controller.setZoom(zoom)
                        controller.setCenter(center)
                        minZoomLevel = OfflineMapManager.MIN_ZOOM
                        maxZoomLevel = OfflineMapManager.MAX_ZOOM
                        addMapListener(object : org.osmdroid.events.MapListener {
                            override fun onScroll(event: org.osmdroid.events.ScrollEvent?) = false
                            override fun onZoom(event: org.osmdroid.events.ZoomEvent?): Boolean {
                                val bucket = zoomLevelDouble.toInt()
                                if (bucket != markerZoomBucket) markerZoomBucket = bucket
                                return false
                            }
                        })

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

                        mapView = this
                    }
                },
                update = { }
            )

            MapAttribution(mapSource, Modifier.align(Alignment.BottomStart))

            download?.let { progress ->
                OfflineDownloadCard(
                    progress = progress,
                    onClose = {
                        downloadJob?.cancel()
                        download = null
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 80.dp, bottom = 40.dp)
                )
            }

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

    plannedArea?.let { area ->
        AlertDialog(
            onDismissRequest = { plannedArea = null },
            title = { Text(stringResource(R.string.map_save_area)) },
            text = {
                Text(stringResource(R.string.map_save_area_text, area.tileCount, area.tileCount / TILES_PER_MB + 1))
            },
            confirmButton = {
                TextButton(onClick = {
                    plannedArea = null
                    val cache = mapView?.tileProvider?.tileWriter ?: return@TextButton
                    downloadJob = scope.launch {
                        // Phones turn the screen off during a longer download.
                        view.keepScreenOn = true
                        try {
                            OfflineAreaDownloader(context, cache).download(mapSource, area).collect { download = it }
                        } finally {
                            view.keepScreenOn = false
                        }
                        cacheSize = withContext(Dispatchers.IO) { mapManager.getCacheSize() }
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { plannedArea = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (areaTooLarge) {
        AlertDialog(
            onDismissRequest = { areaTooLarge = false },
            title = { Text(stringResource(R.string.map_save_area)) },
            text = { Text(stringResource(R.string.map_area_too_large)) },
            confirmButton = {
                TextButton(onClick = { areaTooLarge = false }) { Text(stringResource(R.string.ok)) }
            }
        )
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

@Composable
private fun OfflineDownloadCard(
    progress: OfflineAreaDownloader.Progress,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = NightColors.surface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = when {
                    !progress.isFinished ->
                        stringResource(R.string.map_download_progress, progress.done, progress.total)
                    progress.failed == 0 -> stringResource(R.string.map_download_done)
                    else -> stringResource(R.string.map_download_incomplete, progress.failed, progress.total)
                },
                color = if (progress.isFinished && progress.failed > 0) NightColors.error else NightColors.onSurface,
                fontSize = 13.sp
            )
            if (!progress.isFinished) {
                LinearProgressIndicator(
                    progress = { progress.done.toFloat() / progress.total },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            TextButton(onClick = onClose) {
                Text(stringResource(if (progress.isFinished) R.string.close else R.string.cancel))
            }
        }
    }
}
