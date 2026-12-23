package com.noxvision.app.ui.live

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import com.noxvision.app.R
import com.noxvision.app.camera.StreamError
import com.noxvision.app.camera.StreamState
import com.noxvision.app.camera.StreamStatus
import com.noxvision.app.detection.DetectedObject
import com.noxvision.app.ui.CameraControls
import com.noxvision.app.ui.LiveViewModel
import com.noxvision.app.ui.components.HudChip
import com.noxvision.app.ui.components.HudIconButton
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.RecordButton
import com.noxvision.app.ui.components.ShutterButton
import com.noxvision.app.ui.components.StatusStepper
import com.noxvision.app.ui.components.Step
import com.noxvision.app.ui.components.StepStatus
import com.noxvision.app.ui.components.ZoomRail
import com.noxvision.app.ui.theme.NoxShapes
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme
import com.noxvision.app.util.AppLogger
import com.noxvision.app.util.captureScreenshot
import com.noxvision.app.util.formatDuration
import com.noxvision.app.util.fetchPhoneMedia
import com.noxvision.app.data.PhoneFolder
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Zoom steps on the rail, as display factors; the camera API takes tenths (10…40). */
private val ZOOM_STEPS = listOf(1f, 2f, 3f, 4f)

/** How long the HUD stays visible without interaction while the stream is live. */
private val HUD_TIMEOUT = 5.seconds

/**
 * Live view: full-screen video with a HUD on top. Shows the connection steps when no stream is
 * open. Works in portrait (controls at the bottom) and landscape (controls in side rails).
 */
@Composable
fun LiveScreen(
    viewModel: LiveViewModel,
    isLandscape: Boolean,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onMediaSaved: () -> Unit,
    /** Changes whenever a photo or video was saved; refreshes the gallery thumbnail. */
    mediaRefreshKey: Int = 0,
    onOpenSupport: () -> Unit = {}
) {
    val context = LocalContext.current
    // Configuration-aware resources (language changes recompose).
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val stream by viewModel.stream.collectAsState()
    val controls by viewModel.controls.collectAsState()
    val showSupportHint by viewModel.showSupportHint.collectAsState()

    var surfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var detectedObjects by remember { mutableStateOf<List<DetectedObject>>(emptyList()) }
    var showImageSheet by rememberSaveable { mutableStateOf(false) }

    // Latest photo for the gallery button, as in the mockup.
    var lastPhoto by remember { mutableStateOf<android.net.Uri?>(null) }
    LaunchedEffect(mediaRefreshKey) {
        lastPhoto = runCatching {
            fetchPhoneMedia(context, PhoneFolder.NOXVISION).firstOrNull { !it.isVideo }?.uri
        }.getOrNull()
    }

    // HUD visibility: tap the video to toggle; hides itself after a few seconds while live.
    var hudVisible by rememberSaveable { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    val touch: (() -> Unit) -> Unit = { action ->
        interactionTick++
        action()
    }
    LaunchedEffect(hudVisible, interactionTick, stream.status, showImageSheet) {
        if (hudVisible && stream.status == StreamStatus.LIVE && !showImageSheet) {
            delay(HUD_TIMEOUT)
            hudVisible = false
        } else if (!stream.isPlaying) {
            hudVisible = true
        }
    }

    var recordingSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(stream.recordingStartedAt) {
        val startedAt = stream.recordingStartedAt
        recordingSeconds = 0
        while (startedAt != null) {
            recordingSeconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
            delay(500.milliseconds)
        }
    }

    DetectionLoop(
        enabled = controls.objectDetectionEnabled && stream.isPlaying,
        surfaceView = surfaceView,
        detect = viewModel::detect,
        onResult = { detectedObjects = it }
    )

    val takePhoto: () -> Unit = {
        surfaceView?.let { view ->
            scope.launch {
                captureScreenshot(context, view)
                onMediaSaved()
                Toast.makeText(context, resources.getString(R.string.photo_saved), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // The phone is not touched for minutes while watching; reconnecting belongs to watching.
    val view = LocalView.current
    val keepScreenOn = stream.isPlaying || stream.isReconnecting
    DisposableEffect(view, keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    if (!stream.isPlaying) {
        ConnectPanel(
            stream = stream,
            ssid = remember { viewModel.wifiSsid() },
            cameraIp = controls.cameraIp,
            supportHint = showSupportHint,
            onOpenSupport = onOpenSupport,
            onDismissSupportHint = viewModel::dismissSupportHint,
            onConnect = viewModel::connect,
            onCancel = viewModel::disconnect
        )
        return
    }

    val videoRatio = stream.deviceInfo
        ?.takeIf { it.videoWidth > 0 && it.videoHeight > 0 }
        ?.let { it.videoWidth.toFloat() / it.videoHeight }
        ?: (4f / 3f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.show_controls)
            ) { touch { hudVisible = !hudVisible } }
    ) {
        // Image bleed: blurred copy of the stream fills the bars around the video.
        if (controls.ambientBackdrop) {
            AmbientBackdrop(surfaceView = surfaceView)
        }

        // Video keeps its aspect ratio; letterboxed on black or on the backdrop.
        Box(
            Modifier
                .align(Alignment.Center)
                .then(
                    if (isLandscape) {
                        Modifier.fillMaxHeight().aspectRatio(videoRatio, matchHeightConstraintsFirst = true)
                    } else {
                        Modifier.fillMaxWidth().aspectRatio(videoRatio)
                    }
                )
        ) {
            VideoSurface(viewModel = viewModel, onSurfaceView = { surfaceView = it })
            if (controls.ambientBackdrop) VideoEdgeFeather(isLandscape)
            if (controls.crosshairEnabled) CrosshairOverlay(controls.crosshairStyle)
            if (controls.objectDetectionEnabled && detectedObjects.isNotEmpty()) {
                DetectionOverlay(detectedObjects)
            }
            if (stream.status == StreamStatus.BUFFERING || stream.status == StreamStatus.OPENING) {
                BufferingOverlay(stream)
            }
        }

        // Status that must stay visible even when the HUD is hidden.
        if (stream.isRecording) {
            HudChip(
                text = stringResource(R.string.rec, formatDuration(recordingSeconds)),
                dotColor = NoxTheme.colors.recording,
                monospace = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = if (isLandscape) 72.dp else NoxSpacing.m, top = 52.dp)
            )
        }

        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val hud = HudActions(
                    onPalette = { touch { showImageSheet = true } },
                    onCrosshair = { touch { viewModel.setCrosshairEnabled(!controls.crosshairEnabled) } },
                    onDetection = { touch { viewModel.setObjectDetection(!controls.objectDetectionEnabled) } },
                    onNuc = { touch { viewModel.triggerShutter() } },
                    onDisconnect = { touch { viewModel.disconnect() } },
                    onSettings = onOpenSettings,
                    onGallery = onOpenGallery,
                    onPhoto = { touch(takePhoto) },
                    onRecord = { touch { viewModel.toggleRecording() } },
                    onZoom = { factor -> touch { viewModel.setZoom(factor * 10f) } }
                )
                if (isLandscape) {
                    LandscapeHud(stream, controls, hud, lastPhoto)
                } else {
                    PortraitHud(stream, controls, hud, lastPhoto)
                }
            }
        }
    }

    if (showImageSheet) {
        ImageSheet(
            controls = controls,
            onPalette = viewModel::selectPalette,
            onBrightness = viewModel::setBrightness,
            onContrast = viewModel::setContrast,
            onHotspot = viewModel::setHotspot,
            onEnhancement = viewModel::setEnhancement,
            onAmbientBackdrop = viewModel::setAmbientBackdrop,
            onDismiss = { showImageSheet = false }
        )
    }
}

internal class HudActions(
    val onPalette: () -> Unit,
    val onCrosshair: () -> Unit,
    val onDetection: () -> Unit,
    val onNuc: () -> Unit,
    val onDisconnect: () -> Unit,
    val onSettings: () -> Unit,
    val onGallery: () -> Unit,
    val onPhoto: () -> Unit,
    val onRecord: () -> Unit,
    val onZoom: (Float) -> Unit
)

@Composable
private fun statusChipText(stream: StreamState): String = when (stream.status) {
    StreamStatus.LIVE -> listOfNotNull(
        stringResource(R.string.live),
        stream.deviceInfo?.deviceName?.takeIf { it.isNotBlank() },
        stream.latencyMs?.let { stringResource(R.string.latency_ms, it) }
    ).joinToString(" · ")
    StreamStatus.BUFFERING -> stringResource(R.string.buffering, stream.bufferPercent.toInt())
    else -> stringResource(R.string.connecting)
}

@Composable
internal fun BoxScope.PortraitHud(
    stream: StreamState,
    controls: CameraControls,
    hud: HudActions,
    lastPhoto: android.net.Uri? = null
) {
    val colors = NoxTheme.colors

    HudChip(
        text = statusChipText(stream),
        dotColor = if (stream.status == StreamStatus.LIVE) colors.success else colors.warning,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(NoxSpacing.m)
    )

    Row(
        Modifier
            .align(Alignment.TopEnd)
            .padding(NoxSpacing.s),
        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.xs)
    ) {
        HudIconButton(Icons.Filled.PowerSettingsNew, stringResource(R.string.disconnect), hud.onDisconnect)
        HudIconButton(Icons.Filled.Settings, stringResource(R.string.settings), hud.onSettings)
    }

    ZoomRail(
        levels = ZOOM_STEPS,
        selected = nearestZoomStep(controls.zoomLevel),
        onSelect = hud.onZoom,
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = NoxSpacing.m)
    )

    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.Transparent, colors.background.copy(alpha = 0.85f))
                )
            )
            .padding(top = NoxSpacing.xl, bottom = NoxSpacing.m),
        verticalArrangement = Arrangement.spacedBy(NoxSpacing.m),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = NoxSpacing.m),
            horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s)
        ) {
            ToolChips(controls, hud)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = NoxSpacing.xl),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GalleryThumb(lastPhoto, hud.onGallery)
            ShutterButton(
                onClick = hud.onPhoto,
                contentDescription = stringResource(R.string.photo),
                enabled = stream.status == StreamStatus.LIVE && !stream.isRecording
            )
            RecordButton(
                isRecording = stream.isRecording,
                onClick = hud.onRecord,
                contentDescription = stringResource(if (stream.isRecording) R.string.stop_rec else R.string.record),
                enabled = stream.status == StreamStatus.LIVE || stream.isRecording
            )
        }
    }
}

@Composable
private fun ToolChips(controls: CameraControls, hud: HudActions) {
    HudChip(
        text = paletteName(controls.palette),
        icon = Icons.Filled.Palette,
        onClick = hud.onPalette
    )
    HudChip(
        text = stringResource(R.string.crosshair_short),
        icon = Icons.Filled.CenterFocusStrong,
        active = controls.crosshairEnabled,
        onClick = hud.onCrosshair
    )
    HudChip(
        text = stringResource(R.string.ai_short),
        icon = Icons.Filled.DocumentScanner,
        active = controls.objectDetectionEnabled,
        onClick = hud.onDetection
    )
    if (controls.nucSupported) {
        HudChip(
            text = if (controls.isShutterInProgress) stringResource(R.string.calibrating) else "NUC",
            icon = Icons.Filled.Sync,
            onClick = hud.onNuc
        )
    }
}

@Composable
internal fun BoxScope.LandscapeHud(
    stream: StreamState,
    controls: CameraControls,
    hud: HudActions,
    lastPhoto: android.net.Uri? = null
) {
    val colors = NoxTheme.colors

    Column(
        Modifier
            .align(Alignment.CenterStart)
            .padding(start = NoxSpacing.m),
        verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)
    ) {
        HudIconButton(Icons.Filled.Palette, stringResource(R.string.palette), hud.onPalette)
        HudIconButton(
            Icons.Filled.CenterFocusStrong,
            stringResource(R.string.crosshair_short),
            hud.onCrosshair,
            active = controls.crosshairEnabled
        )
        HudIconButton(
            Icons.Filled.DocumentScanner,
            stringResource(R.string.ai_short),
            hud.onDetection,
            active = controls.objectDetectionEnabled
        )
        if (controls.nucSupported) {
            HudIconButton(Icons.Filled.Sync, stringResource(R.string.shutter_nuc), hud.onNuc)
        }
        HudIconButton(Icons.Filled.Settings, stringResource(R.string.settings), hud.onSettings)
        HudIconButton(Icons.Filled.PowerSettingsNew, stringResource(R.string.disconnect), hud.onDisconnect)
    }

    Row(
        Modifier
            .align(Alignment.TopCenter)
            .padding(top = NoxSpacing.s),
        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s)
    ) {
        HudChip(
            text = statusChipText(stream),
            dotColor = if (stream.status == StreamStatus.LIVE) colors.success else colors.warning
        )
        HudChip(text = paletteName(controls.palette), monospace = false)
    }

    ZoomRail(
        levels = ZOOM_STEPS,
        selected = nearestZoomStep(controls.zoomLevel),
        onSelect = hud.onZoom,
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 104.dp)
    )

    Column(
        Modifier
            .align(Alignment.CenterEnd)
            .padding(end = NoxSpacing.l),
        verticalArrangement = Arrangement.spacedBy(NoxSpacing.l),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RecordButton(
            isRecording = stream.isRecording,
            onClick = hud.onRecord,
            contentDescription = stringResource(if (stream.isRecording) R.string.stop_rec else R.string.record),
            enabled = stream.status == StreamStatus.LIVE || stream.isRecording
        )
        ShutterButton(
            onClick = hud.onPhoto,
            contentDescription = stringResource(R.string.photo),
            enabled = stream.status == StreamStatus.LIVE && !stream.isRecording
        )
        GalleryThumb(lastPhoto, hud.onGallery)
    }
}

private fun nearestZoomStep(zoomTenths: Float): Float =
    ZOOM_STEPS.minBy { kotlin.math.abs(it * 10f - zoomTenths) }

@Composable
private fun BufferingOverlay(stream: StreamState) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (stream.status == StreamStatus.BUFFERING && stream.bufferPercent > 0f) {
                CircularProgressIndicator(
                    progress = { stream.bufferPercent / 100f },
                    modifier = Modifier.size(44.dp),
                    color = NoxTheme.colors.primary,
                    strokeWidth = 3.dp
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = NoxTheme.colors.primary,
                    strokeWidth = 3.dp
                )
            }
            Spacer(Modifier.height(NoxSpacing.s))
            Text(statusChipText(stream), style = NoxTheme.type.data, color = NoxTheme.colors.onBackground)
        }
    }
}

@Composable
private fun VideoSurface(viewModel: LiveViewModel, onSurfaceView: (SurfaceView?) -> Unit) {
    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                onSurfaceView(this)
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        viewModel.attachSurface(this@apply)
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                        viewModel.setWindowSize(width, height)
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        viewModel.detachSurface(this@apply)
                    }
                })
            }
        },
        onRelease = { onSurfaceView(null) },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Copies a frame from the video surface every 1.5 s and runs object detection on it.
 */
@Composable
private fun DetectionLoop(
    enabled: Boolean,
    surfaceView: SurfaceView?,
    detect: suspend (Bitmap) -> List<DetectedObject>,
    onResult: (List<DetectedObject>) -> Unit
) {
    LaunchedEffect(enabled, surfaceView) {
        if (!enabled || surfaceView == null) {
            onResult(emptyList())
            return@LaunchedEffect
        }
        val view = surfaceView
        var cachedBitmap: Bitmap? = null
        val mainHandler = Handler(Looper.getMainLooper())
        try {
            while (isActive) {
                delay(1500.milliseconds)
                if (view.width <= 0 || view.height <= 0) continue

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
                                    { result -> if (cont.isActive) cont.resume(result) },
                                    mainHandler
                                )
                            } catch (e: Exception) {
                                if (cont.isActive) cont.resumeWithException(e)
                            }
                        }
                    }
                    if (copyResult == PixelCopy.SUCCESS) {
                        onResult(detect(bitmap))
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
            onResult(emptyList())
        }
    }
}

// ==================== Connection panel ====================

private const val CONNECTION_HELP_URL = "https://github.com/nacl-dev/NoxVision/blob/main/docs/FAQ.md#how-do-i-connect-noxvision-to-my-camera"

@Composable
internal fun ConnectPanel(
    stream: StreamState,
    ssid: String,
    cameraIp: String,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
    supportHint: Boolean = false,
    onOpenSupport: () -> Unit = {},
    onDismissSupportHint: () -> Unit = {}
) {
    val colors = NoxTheme.colors
    val wifiStep = when (stream.status) {
        StreamStatus.CONNECTING_WIFI -> StepStatus.RUNNING
        StreamStatus.ERROR -> if (stream.error == StreamError.WIFI_FAILED) StepStatus.FAILED else StepStatus.DONE
        StreamStatus.IDLE -> StepStatus.WAITING
        else -> StepStatus.DONE
    }
    val streamStep = when {
        stream.status == StreamStatus.ERROR && stream.error == StreamError.STREAM_FAILED -> StepStatus.FAILED
        stream.status == StreamStatus.OPENING || stream.status == StreamStatus.BUFFERING -> StepStatus.RUNNING
        stream.status == StreamStatus.LIVE -> StepStatus.DONE
        else -> StepStatus.WAITING
    }
    val errorText = when {
        stream.status != StreamStatus.ERROR -> null
        stream.error == StreamError.WIFI_FAILED -> stringResource(R.string.step_failed_wifi)
        else -> stringResource(R.string.step_failed_stream)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(bottom = com.noxvision.app.ui.components.LocalDockPadding.current)
            .padding(NoxSpacing.l),
        verticalArrangement = Arrangement.spacedBy(NoxSpacing.l)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(NoxSpacing.xs)) {
            Text(stringResource(R.string.connect_title), style = NoxTheme.type.title, color = colors.onBackground)
            Text(stringResource(R.string.connect_hint), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)
        }

        NoxCard(Modifier.fillMaxWidth()) {
            StatusStepper(
                steps = listOf(
                    Step(
                        title = stringResource(R.string.step_wifi, ssid),
                        detail = if (wifiStep == StepStatus.DONE) stringResource(R.string.step_wifi_done) else null,
                        status = wifiStep
                    ),
                    Step(
                        title = stringResource(R.string.step_stream),
                        detail = stringResource(R.string.step_stream_detail, cameraIp),
                        status = streamStep
                    )
                ),
                modifier = Modifier.padding(NoxSpacing.l)
            )
        }

        if (stream.isReconnecting) {
            Text(
                stringResource(R.string.stream_reconnecting, stream.reconnectAttempt),
                style = NoxTheme.type.bodySmall,
                color = colors.primary
            )
        }

        if (errorText != null) {
            Text(errorText, style = NoxTheme.type.bodySmall, color = colors.error)
        }

        stream.deviceInfo?.deviceName?.takeIf { it.isNotBlank() }?.let { name ->
            Text(
                stringResource(R.string.last_camera, name),
                style = NoxTheme.type.bodySmall,
                color = colors.onSurfaceMuted
            )
        }

        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        androidx.compose.material3.TextButton(
            onClick = { uriHandler.openUri(CONNECTION_HELP_URL) },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) {
            Text(stringResource(R.string.connect_help), style = NoxTheme.type.bodySmall, color = colors.primary)
        }

        Spacer(Modifier.weight(1f))

        // Shown once after real use; dismissible for good.
        if (supportHint && !stream.isConnecting) {
            NoxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
                    Text(stringResource(R.string.support_hint_text), style = NoxTheme.type.bodySmall, color = colors.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
                        androidx.compose.material3.TextButton(onClick = onOpenSupport) {
                            Text(stringResource(R.string.support_hint_action), color = colors.primary)
                        }
                        androidx.compose.material3.TextButton(onClick = onDismissSupportHint) {
                            Text(stringResource(R.string.support_hint_dismiss), color = colors.onSurfaceMuted)
                        }
                    }
                }
            }
        }

        Button(
            onClick = if (stream.isConnecting) onCancel else onConnect,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = NoxShapes.medium,
            colors = if (stream.isConnecting) {
                ButtonDefaults.buttonColors(containerColor = colors.surfaceRaised, contentColor = colors.onBackground)
            } else {
                ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
            }
        ) {
            Text(
                text = stringResource(
                    when {
                        stream.isConnecting -> R.string.cancel
                        stream.status == StreamStatus.ERROR -> R.string.retry
                        else -> R.string.connect
                    }
                ),
                style = NoxTheme.type.body
            )
        }
    }
}

/** Gallery button: thumbnail of the latest photo, or the gallery icon if there is none. */
@Composable
private fun GalleryThumb(photo: android.net.Uri?, onClick: () -> Unit) {
    if (photo == null) {
        HudIconButton(Icons.Filled.PhotoLibrary, stringResource(R.string.gallery), onClick)
        return
    }
    val colors = NoxTheme.colors
    coil.compose.AsyncImage(
        model = photo,
        contentDescription = stringResource(R.string.gallery),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier
            .size(NoxSpacing.touchTarget)
            .clip(NoxShapes.small)
            .border(1.5.dp, colors.onBackground.copy(alpha = 0.6f), NoxShapes.small)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
    )
}
