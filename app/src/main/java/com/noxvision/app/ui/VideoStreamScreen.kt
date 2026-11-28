package com.noxvision.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.noxvision.app.CameraSettings
import com.noxvision.app.CrosshairStyle
import com.noxvision.app.getCapabilities
import com.noxvision.app.isKnownReticleUnsupported
import com.noxvision.app.R
import com.noxvision.app.camera.SessionEvent
import com.noxvision.app.camera.StreamError
import com.noxvision.app.camera.StreamStatus
import com.noxvision.app.detection.DetectedObject
import com.noxvision.app.detection.KNOWN_OBJECTS
import com.noxvision.app.ui.components.DarkButton
import com.noxvision.app.ui.components.PaletteButton
import com.noxvision.app.ui.dialogs.GalleryDialog
import com.noxvision.app.ui.dialogs.WelcomeDialog
import com.noxvision.app.ui.dialogs.WhatsNewDialog
import com.noxvision.app.util.AppLogger
import com.noxvision.app.util.captureScreenshot
import com.noxvision.app.util.findActivity
import com.noxvision.app.util.formatDuration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private val STREAM_PALETTES = listOf(
    Triple("whitehot", "White Hot", R.drawable.stream_palette_whitehot),
    Triple("blackhot", "Black Hot", R.drawable.stream_palette_blackhot),
    Triple("redhot", "Red Hot", R.drawable.stream_palette_tint2),
    Triple("iron", "Iron", R.drawable.stream_palette_ironred),
    Triple("bluehot", "Blue", R.drawable.stream_palette_bluehot),
    Triple("greenhot", "Green", R.drawable.stream_palette_greenhot),
    Triple("darkbrown", "Brown", R.drawable.stream_palette_dark_brown)
)

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun VideoStreamScreen(viewModel: LiveViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val stream by viewModel.stream.collectAsState()
    val controls by viewModel.controls.collectAsState()
    val nightMode by viewModel.nightMode.collectAsState()
    val autoNightLocationKnown by viewModel.autoNightLocationKnown.collectAsState()

    // Read-only views on ViewModel state, named like the former local variables.
    val isPlaying = stream.isPlaying
    val isConnecting = stream.isConnecting
    val isRecording = stream.isRecording
    val bufferPercent = stream.bufferPercent
    val deviceInfo = stream.deviceInfo
    val cameraCapabilities = remember(deviceInfo) { deviceInfo?.getCapabilities() }
    val crosshairEnabled = controls.crosshairEnabled
    val crosshairStyle = controls.crosshairStyle
    val objectDetectionEnabled = controls.objectDetectionEnabled
    val selectedPalette = controls.palette
    val loadingPaletteId = controls.loadingPaletteId
    val baseUrl = remember(controls.cameraIp) { viewModel.cameraBaseUrl() }

    val statusText = when (stream.status) {
        StreamStatus.OPENING, StreamStatus.CONNECTING_WIFI -> stringResource(R.string.connecting)
        StreamStatus.LIVE -> stringResource(R.string.live)
        StreamStatus.BUFFERING -> stringResource(R.string.buffering, bufferPercent.toInt())
        StreamStatus.ERROR -> if (stream.error == StreamError.WIFI_FAILED) {
            stringResource(R.string.wifi_connection_failed)
        } else {
            stringResource(R.string.error)
        }
        StreamStatus.IDLE -> ""
    }

    var surfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var detectedObjects by remember { mutableStateOf<List<DetectedObject>>(emptyList()) }

    // Slider position while dragging; committed to the camera on release.
    var zoomLevel by remember(controls.zoomLevel) { mutableFloatStateOf(controls.zoomLevel) }

    var recordingDuration by remember { mutableIntStateOf(0) }
    LaunchedEffect(stream.recordingStartedAt) {
        val startedAt = stream.recordingStartedAt
        recordingDuration = 0
        while (startedAt != null) {
            recordingDuration = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
            delay(500.milliseconds)
        }
    }

    var showSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showGalleryDialog by rememberSaveable { mutableStateOf(false) }
    var showThermalSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var galleryRefreshKey by rememberSaveable { mutableIntStateOf(0) }

    // First Run / What's New
    var showWelcomeDialog by rememberSaveable { mutableStateOf(false) }
    var showWhatsNewDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val currentVersionCode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionCode
            }
        } catch (_: Exception) {
            1
        }

        if (CameraSettings.isFirstRun(context)) {
            showWelcomeDialog = true
        } else {
            val lastVersion = CameraSettings.getLastVersionCode(context)
            if (lastVersion != -1 && lastVersion < currentVersionCode) {
                showWhatsNewDialog = true
            } else {
                CameraSettings.setLastVersionCode(context, currentVersionCode)
            }
        }
    }

    // One-shot messages from the camera session.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is SessionEvent.ConnectManually ->
                    context.getString(R.string.wifi_connect_manually, event.ssid)
                SessionEvent.WifiFailed -> context.getString(R.string.wifi_connection_failed)
                is SessionEvent.VideoSaved -> {
                    galleryRefreshKey++
                    "Video saved (${event.sizeKb}KB)"
                }
                SessionEvent.VideoTooSmall -> context.getString(R.string.video_too_small)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (!allGranted) {
            Toast.makeText(context, context.getString(R.string.permissions_required), Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        AppLogger.log("App gestartet", AppLogger.LogType.INFO)

        // Only runtime ("dangerous") permissions need a request. Network/Wi-Fi permissions are
        // granted at install time, Wi-Fi pairing via WifiNetworkSpecifier needs no location, and
        // the hunting screens request location themselves when the user opens them.
        // Below Android 10, saving photos/videos to the gallery needs storage access.
        val permissions = buildList {
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        val needPermissions = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needPermissions.isNotEmpty()) {
            permissionLauncher.launch(needPermissions.toTypedArray())
        }
    }

    // AI Object Detection
    LaunchedEffect(objectDetectionEnabled, isPlaying) {
        if (objectDetectionEnabled && isPlaying) {
            var cachedBitmap: Bitmap? = null
            val mainHandler = Handler(Looper.getMainLooper())

            try {
                while (isActive) {
                    delay(1500.milliseconds)

                    val view = surfaceView ?: continue
                    if (view.width <= 0 || view.height <= 0) continue

                    // Re-use cached bitmap or create new if size changed
                    val reusable = cachedBitmap
                    val bitmap = if (reusable != null && reusable.width == view.width && reusable.height == view.height) {
                        reusable
                    } else {
                        reusable?.recycle()
                        createBitmap(view.width, view.height).also { cachedBitmap = it }
                    }

                    try {
                        // NonCancellable: the copy must finish before the bitmap can be reused or recycled.
                        val copyResult = withContext(NonCancellable) {
                            suspendCancellableCoroutine { cont ->
                                try {
                                    PixelCopy.request(
                                        view.holder.surface,
                                        bitmap,
                                        { result ->
                                            if (cont.isActive) {
                                                cont.resume(result)
                                            }
                                        },
                                        mainHandler
                                    )
                                } catch (e: Exception) {
                                    if (cont.isActive) {
                                        cont.resumeWithException(e)
                                    }
                                }
                            }
                        }

                        if (copyResult == PixelCopy.SUCCESS) {
                            detectedObjects = viewModel.detect(bitmap)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        AppLogger.log("Frame Capture Error: ${e.message}", AppLogger.LogType.ERROR)
                    }
                }
            } finally {
                // detect() returns only after inference finished, so the bitmap is no longer in use.
                cachedBitmap?.recycle()
                detectedObjects = emptyList()
            }
        } else {
            detectedObjects = emptyList()
        }
    }

    // Stop the stream when the app goes to the background; keep it across rotation.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onStop(
                    isChangingConfigurations = context.findActivity()?.isChangingConfigurations == true
                )
                Lifecycle.Event.ON_START -> viewModel.onStart()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NightColors.background)
            // Edge-to-edge: keep content clear of status bar, navigation bar and cutouts.
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        IconButton(
            onClick = { showSettingsDialog = true },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = stringResource(R.string.settings),
                tint = NightColors.onSurface
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(32.dp)
                        .padding(bottom = 12.dp),
                    color = NightColors.primary,
                    strokeWidth = 3.dp
                )
                Text(
                    text = stringResource(R.string.connecting_to_camera),
                    fontSize = 12.sp,
                    color = NightColors.onBackground,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            } else if (isRecording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(NightColors.recording, shape = RoundedCornerShape(50))
                    )
                    Text(
                        text = stringResource(R.string.rec, formatDuration(recordingDuration)),
                        fontSize = 12.sp,
                        color = NightColors.recording,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (statusText.isNotEmpty() && !isPlaying) {
                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    color = NightColors.onBackground,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .background(Color.Black)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .align(Alignment.Center)
                        .background(Color.Black)
                ) {
                    if (isPlaying) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceView(ctx).apply {
                                    surfaceView = this
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    holder.addCallback(object :
                                        android.view.SurfaceHolder.Callback {
                                        override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                                            viewModel.attachSurface(this@apply)
                                        }

                                        override fun surfaceChanged(
                                            holder: android.view.SurfaceHolder,
                                            format: Int,
                                            width: Int,
                                            height: Int
                                        ) {
                                            viewModel.setWindowSize(width, height)
                                        }

                                        override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {
                                            viewModel.detachSurface()
                                        }
                                    })
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (crosshairEnabled) {
                            CrosshairOverlay(style = crosshairStyle)
                        }

                        // Canvas overlay for AI detections
                        if (objectDetectionEnabled && detectedObjects.isNotEmpty()) {
                            // Pre-allocate Paint and Rect outside the Canvas scope to prevent
                            // memory allocation and GC churn on every frame
                            val boxColor = NightColors.primary
                            val textPaint = remember(boxColor) {
                                android.graphics.Paint().apply {
                                    color = boxColor.toArgb()
                                    textSize = 40f
                                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                                }
                            }
                            val textBounds = remember { android.graphics.Rect() }
                            val boxStroke = remember { Stroke(width = 4f) }

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                detectedObjects.forEach { obj ->
                                    drawRect(
                                        color = boxColor,
                                        topLeft = Offset(obj.boundingBox.left, obj.boundingBox.top),
                                        size = Size(obj.boundingBox.width(), obj.boundingBox.height()),
                                        style = boxStroke
                                    )

                                    val germanLabel = KNOWN_OBJECTS[obj.label]?.label ?: obj.label
                                    val distanceText = obj.estimatedDistance?.let {
                                        " • %.1fm".format(it)
                                    } ?: ""
                                    val confidenceText = " (%.0f%%)".format(obj.confidence * 100)
                                    val fullText = "$germanLabel$distanceText$confidenceText"

                                    textPaint.getTextBounds(fullText, 0, fullText.length, textBounds)

                                    val textX = obj.boundingBox.left.coerceAtLeast(0f)
                                    val textY = (obj.boundingBox.top - 12f).coerceAtLeast(textBounds.height().toFloat())

                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.7f),
                                        topLeft = Offset(textX, textY - textBounds.height()),
                                        size = Size(textBounds.width().toFloat() + 16f, textBounds.height().toFloat() + 8f)
                                    )

                                    drawIntoCanvas { canvas ->
                                        canvas.nativeCanvas.drawText(
                                            fullText,
                                            textX + 8f,
                                            textY,
                                            textPaint
                                        )
                                    }
                                }
                            }
                        }

                    } else if (!isConnecting) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = stringResource(R.string.offline),
                                modifier = Modifier.size(48.dp),
                                tint = NightColors.onSurface.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.offline),
                                fontSize = 13.sp,
                                color = NightColors.onBackground
                            )
                        }
                    }

                    if (bufferPercent > 0f && bufferPercent < 100f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.8f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    progress = { bufferPercent / 100f },
                                    modifier = Modifier.size(44.dp),
                                    color = NightColors.primary,
                                    strokeWidth = 3.dp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "${bufferPercent.toInt()}%",
                                    fontSize = 13.sp,
                                    color = NightColors.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.ZoomIn,
                            contentDescription = null,
                            tint = NightColors.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.zoom),
                            fontSize = 12.sp,
                            color = NightColors.onSurface
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomLevel / 10),
                        fontSize = 12.sp,
                        color = NightColors.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Slider(
                    value = zoomLevel,
                    onValueChange = { zoomLevel = it },
                    onValueChangeFinished = { viewModel.setZoom(zoomLevel) },
                    valueRange = 10f..40f,
                    steps = 29,
                    colors = SliderDefaults.colors(
                        thumbColor = NightColors.primaryDim,
                        activeTrackColor = NightColors.primaryDim,
                        inactiveTrackColor = NightColors.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Palette selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.Palette,
                            contentDescription = null,
                            tint = NightColors.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.palette),
                            fontSize = 11.sp,
                            color = NightColors.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STREAM_PALETTES.forEach { (id, name, imageRes) ->
                        PaletteButton(
                            imageRes = imageRes,
                            name = name,
                            isSelected = selectedPalette == id,
                            isLoading = loadingPaletteId == id,
                            onClick = { viewModel.selectPalette(id) },
                            modifier = Modifier.width(65.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DarkButton(
                        text = when {
                            isConnecting -> stringResource(R.string.cancel)
                            isPlaying -> stringResource(R.string.disconnect)
                            else -> stringResource(R.string.connect)
                        },
                        icon = when {
                            isConnecting -> Icons.Filled.Close
                            isPlaying -> Icons.Filled.Stop
                            else -> Icons.Filled.PlayArrow
                        },
                        onClick = { viewModel.toggleConnection() },
                        enabled = true,
                        modifier = Modifier.weight(1f),
                        isRecording = isConnecting
                    )

                    DarkButton(
                        text = stringResource(R.string.gallery),
                        icon = Icons.Filled.PhotoLibrary,
                        onClick = {
                            showGalleryDialog = true
                        },
                        enabled = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DarkButton(
                        text = if (isRecording) stringResource(R.string.stop_rec) else stringResource(R.string.record),
                        icon = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                        onClick = { viewModel.toggleRecording() },
                        enabled = isPlaying,
                        modifier = Modifier.weight(1f),
                        isRecording = isRecording
                    )

                    DarkButton(
                        text = stringResource(R.string.photo),
                        icon = Icons.Filled.Camera,
                        onClick = {
                            scope.launch {
                                surfaceView?.let { view ->
                                    captureScreenshot(context, view)
                                    galleryRefreshKey++
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.photo_saved),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        enabled = isPlaying && !isRecording,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }


        if (showSettingsDialog) {
            Dialog(
                onDismissRequest = { showSettingsDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                SettingsScreen(
                    audioEnabled = controls.audioEnabled,
                    hotspotEnabled = controls.hotspotEnabled,
                    brightness = controls.brightness,
                    contrast = controls.contrast,
                    crosshairEnabled = controls.crosshairEnabled,
                    crosshairStyle = controls.crosshairStyle,
                    deviceReticleEnabled = controls.deviceReticleEnabled,
                    deviceReticleSupported = cameraCapabilities?.reticle?.hasDeviceReticle == true,
                    deviceReticleKnownUnsupported = deviceInfo?.isKnownReticleUnsupported() == true,
                    deviceReticleConnected = isPlaying,
                    deviceReticleType = controls.deviceReticleType,
                    deviceReticleColor = controls.deviceReticleColor,
                    deviceReticleBrightness = controls.deviceReticleBrightness,
                    enhancementEnabled = controls.enhancementEnabled,
                    objectDetectionEnabled = controls.objectDetectionEnabled,
                    huntingAssistantEnabled = controls.huntingAssistantEnabled,
                    huntingAssistantCountry = controls.huntingAssistantCountry,
                    cameraIp = controls.cameraIp,
                    onClose = { showSettingsDialog = false },
                    onAudioChange = viewModel::setAudio,
                    onHotspotChange = viewModel::setHotspot,
                    onBrightnessChange = viewModel::setBrightness,
                    onContrastChange = viewModel::setContrast,
                    onCrosshairEnabledChange = viewModel::setCrosshairEnabled,
                    onCrosshairStyleChange = viewModel::setCrosshairStyle,
                    onDeviceReticleEnabledChange = viewModel::setDeviceReticleEnabled,
                    onDeviceReticleTypeChange = viewModel::setDeviceReticleType,
                    onDeviceReticleColorChange = viewModel::setDeviceReticleColor,
                    onDeviceReticleBrightnessChange = viewModel::setDeviceReticleBrightness,
                    onEnhancementChange = viewModel::setEnhancement,
                    onObjectDetectionChange = viewModel::setObjectDetection,
                    onHuntingAssistantEnabledChange = viewModel::setHuntingAssistantEnabled,
                    onHuntingAssistantCountryChange = viewModel::setHuntingAssistantCountry,
                    onCameraIpChange = viewModel::setCameraIp,
                    onShowThermalSettings = {
                        showSettingsDialog = false
                        showThermalSettingsDialog = true
                    },
                    onWifiSsidChange = viewModel::setWifiSsid,
                    onWifiPasswordChange = viewModel::setWifiPassword,
                    onHttpPortChange = viewModel::setHttpPort,
                    onAutoConnectChange = viewModel::setAutoConnect,
                    nightMode = nightMode,
                    nightModeAutoLocationKnown = autoNightLocationKnown,
                    onNightModeChange = viewModel::setNightMode
                )
            }
        }

        if (showWelcomeDialog) {
            WelcomeDialog(
                huntingAssistantEnabled = controls.huntingAssistantEnabled,
                onHuntingAssistantEnabledChange = viewModel::setHuntingAssistantEnabled,
                onDismiss = {
                    val currentVersionCode = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
                        } else {
                            @Suppress("DEPRECATION")
                            context.packageManager.getPackageInfo(context.packageName, 0).versionCode
                        }
                    } catch (_: Exception) {
                        1
                    }

                    CameraSettings.setFirstRunCompleted(context)
                    CameraSettings.setLastVersionCode(context, currentVersionCode)
                    showWelcomeDialog = false
                }
            )
        }

        if (showWhatsNewDialog) {
            WhatsNewDialog(onDismiss = {
                val currentVersionCode = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
                    } else {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(context.packageName, 0).versionCode
                    }
                } catch (_: Exception) {
                    1
                }

                CameraSettings.setLastVersionCode(context, currentVersionCode)
                showWhatsNewDialog = false
            })
        }

        if (showGalleryDialog) {
            key(galleryRefreshKey) {
                GalleryDialog(
                    baseUrl = baseUrl,
                    onDismiss = { showGalleryDialog = false }
                )
            }
        }

        if (showThermalSettingsDialog) {
            Dialog(
                onDismissRequest = { showThermalSettingsDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                ThermalSettingsScreen(
                    deviceInfo = deviceInfo,
                    capabilities = cameraCapabilities,
                    emissivity = controls.emissivity,
                    measureDistance = controls.measureDistance,
                    humidity = controls.humidity,
                    reflectTemperature = controls.reflectTemperature,
                    isShutterInProgress = controls.isShutterInProgress,
                    onClose = { showThermalSettingsDialog = false },
                    onEmissivityChange = viewModel::setEmissivity,
                    onDistanceChange = viewModel::setMeasureDistance,
                    onHumidityChange = viewModel::setHumidity,
                    onReflectTempChange = viewModel::setReflectTemperature,
                    onShutterClick = viewModel::triggerShutter,
                    onApplySettings = viewModel::applyThermalSettings
                )
            }
        }
    }
}

@Composable
private fun CrosshairOverlay(style: CrosshairStyle) {
    // Pre-allocate Path outside the Canvas scope to prevent memory allocation and GC churn on every frame
    val chevronPath = remember { Path() }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val strokeStyle = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2
        val cy = size.height / 2
        val color = Color.Red.copy(alpha = 0.8f)
        val strokeWidthPx = strokeStyle.width

        when (style) {
            CrosshairStyle.SIMPLE -> {
                val len = 20.dp.toPx()
                drawLine(color, Offset(cx - len, cy), Offset(cx + len, cy), strokeWidthPx)
                drawLine(color, Offset(cx, cy - len), Offset(cx, cy + len), strokeWidthPx)
            }
            CrosshairStyle.GAP -> {
                val gap = 8.dp.toPx()
                val len = 24.dp.toPx()
                drawLine(color, Offset(cx - len, cy), Offset(cx - gap, cy), strokeWidthPx)
                drawLine(color, Offset(cx + gap, cy), Offset(cx + len, cy), strokeWidthPx)
                drawLine(color, Offset(cx, cy - len), Offset(cx, cy - gap), strokeWidthPx)
                drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + len), strokeWidthPx)
            }
            CrosshairStyle.CIRCLE_DOT -> {
                val dotRadius = 2.dp.toPx()
                val circleRadius = 16.dp.toPx()
                drawCircle(color, radius = dotRadius, center = Offset(cx, cy))
                drawCircle(color, radius = circleRadius, center = Offset(cx, cy), style = strokeStyle)
            }
            CrosshairStyle.CHEVRON -> {
                val w = 12.dp.toPx()
                val h1 = 4.dp.toPx()
                val h2 = 8.dp.toPx()

                chevronPath.reset()
                chevronPath.moveTo(cx - w, cy + h1)
                chevronPath.lineTo(cx, cy - h2)
                chevronPath.lineTo(cx + w, cy + h1)

                drawPath(chevronPath, color, style = strokeStyle)
            }
        }
    }
}
