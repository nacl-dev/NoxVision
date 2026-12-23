package com.noxvision.app.camera

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.SurfaceView
import com.noxvision.app.CameraApiClient
import com.noxvision.app.CameraSettings
import com.noxvision.app.DeviceInfo
import com.noxvision.app.network.WiFiAutoConnect
import com.noxvision.app.util.AppLogger
import com.noxvision.app.util.createVideoFile
import com.noxvision.app.util.saveVideoToGallery
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.io.File

/** Where the live connection currently stands. */
enum class StreamStatus {
    /** No stream. */
    IDLE,

    /** Waiting for the camera Wi-Fi (system dialog, association). */
    CONNECTING_WIFI,

    /** RTSP session is being opened. */
    OPENING,

    /** Stream is open but buffering. */
    BUFFERING,

    /** Frames are arriving. */
    LIVE,

    /** The last attempt failed; see [StreamState.error]. */
    ERROR
}

enum class StreamError { WIFI_FAILED, STREAM_FAILED }

data class StreamState(
    val status: StreamStatus = StreamStatus.IDLE,
    val bufferPercent: Float = 0f,
    val error: StreamError? = null,
    val isRecording: Boolean = false,
    /** [SystemClock.elapsedRealtime] when the current recording started. */
    val recordingStartedAt: Long? = null,
    val deviceInfo: DeviceInfo? = null,
    /** Round trip to the camera in milliseconds, measured every few seconds while live. */
    val latencyMs: Int? = null,
    /** Number of the running attempt to restore a dropped stream, 0 otherwise. */
    val reconnectAttempt: Int = 0
) {
    /** A stream is open or being opened (the video surface should be shown). */
    val isPlaying: Boolean
        get() = status == StreamStatus.OPENING || status == StreamStatus.BUFFERING || status == StreamStatus.LIVE

    /** Connection is in progress and can be cancelled. */
    val isConnecting: Boolean
        get() = status == StreamStatus.CONNECTING_WIFI || status == StreamStatus.OPENING

    /** The stream dropped and is being restored without the user. */
    val isReconnecting: Boolean
        get() = isConnecting && reconnectAttempt > 0
}

/** One-shot messages for the UI (shown as toasts). */
sealed interface SessionEvent {
    data class ConnectManually(val ssid: String) : SessionEvent
    data object WifiFailed : SessionEvent
    data class VideoSaved(val sizeKb: Long) : SessionEvent
    data object VideoTooSmall : SessionEvent
}

/**
 * What the UI layer needs from a camera connection. Implemented by [CameraSession]; tests use
 * a fake so the ViewModel can be exercised without LibVLC or a camera.
 */
interface CameraSessionController {
    val state: StateFlow<StreamState>
    val events: SharedFlow<SessionEvent>
    val api: CameraApiClient

    fun reloadEndpoint()
    fun updateWifiCredentials(ssid: String, password: String)
    fun attachSurface(view: SurfaceView)
    fun setWindowSize(width: Int, height: Int)
    /** Detach [view], but only if it is still the attached one (see [attachSurface]). */
    fun detachSurface(view: SurfaceView)
    fun connect()
    suspend fun disconnect()
    fun startRecording(): Boolean
    suspend fun stopRecording()
    fun release()
}

/** Creates the session for a ViewModel; replaced in tests. */
typealias CameraSessionFactory = (
    context: Context,
    scope: CoroutineScope,
    onCameraIdentified: suspend (DeviceInfo, CameraApiClient) -> Unit
) -> CameraSessionController

/**
 * Owns everything that must outlive a single composition or Activity instance: the LibVLC
 * player, the camera Wi-Fi request, the REST client and a running recording.
 *
 * Created and released by the ViewModel, so the stream survives rotation, theme or language
 * changes; the UI only attaches and detaches its video surface. All public methods are meant
 * to be called from the main thread.
 *
 * @param onCameraIdentified runs inside the connection job after the camera answered with its
 *   device info, e.g. to read the reticle and re-apply saved image controls. It is cancelled
 *   together with the connection.
 */
class CameraSession(
    context: Context,
    private val scope: CoroutineScope,
    private val onCameraIdentified: suspend (DeviceInfo, CameraApiClient) -> Unit
) : CameraSessionController {
    private val appContext = context.applicationContext

    private val libVLC = LibVLC(
        appContext,
        arrayListOf(
            "--rtsp-tcp",
            "--network-caching=300",
            "--rtsp-frame-buffer-size=500000",
            "--live-caching=300",
            "--file-caching=300"
        )
    )

    private val player = MediaPlayer(libVLC).apply {
        setEventListener(::onPlayerEvent)
        videoScale = MediaPlayer.ScaleType.SURFACE_FILL
    }

    private val wifi = WiFiAutoConnect(
        appContext,
        CameraSettings.getWifiSsid(appContext),
        CameraSettings.getWifiPassword(appContext)
    )

    private val _state = MutableStateFlow(
        StreamState(deviceInfo = CameraSettings.getCachedDeviceInfo(appContext))
    )
    override val state: StateFlow<StreamState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 8)
    override val events: SharedFlow<SessionEvent> = _events.asSharedFlow()

    private var rtspUrl: String = ""

    /** REST client for the current camera address. Replaced when the address changes. */
    override var api: CameraApiClient = createApiClient()
        private set

    private var connectionJob: Job? = null
    private val reconnect = ReconnectPolicy()

    /** Last sign that the stream still advances; see [startLatencyProbe]. */
    private var lastProgressAt = 0L
    private var recording: Recording? = null
    private var released = false

    private sealed interface Recording {
        /** The live player writes the stream it already receives into [directory]. */
        class Inline(val directory: File) : Recording

        /** Fallback: a second RTSP session writes to [file]. */
        class Separate(val player: MediaPlayer, val file: File) : Recording
    }

    /** Completed with the file path once the live player has closed its recording. */
    private var inlineRecordDone: CompletableDeferred<String?>? = null
    private var latencyJob: Job? = null
    private var connectStartedAt = 0L
    private var streamStartedAt = 0L

    private fun elapsedSince(start: Long): String =
        String.format(java.util.Locale.US, "%.1f s", (SystemClock.elapsedRealtime() - start) / 1000.0)
    private var cameraHost: String = ""
    private var cameraPort: Int = 80

    // ==================== Configuration ====================

    private fun createApiClient(): CameraApiClient {
        val ip = CameraSettings.getCameraIp(appContext)
        rtspUrl = CameraSettings.getRtspUrl(ip)
        cameraHost = ip
        cameraPort = CameraSettings.getHttpPort(appContext)
        return CameraApiClient(CameraSettings.getBaseUrl(appContext, ip))
    }

    /** Re-read camera IP and HTTP port; takes effect for the next connection and API call. */
    override fun reloadEndpoint() {
        api = createApiClient()
    }

    override fun updateWifiCredentials(ssid: String, password: String) {
        wifi.updateCredentials(ssid, password)
    }

    // ==================== Video surface ====================

    /**
     * After a rotation the new activity's surface is usually created before the old one is
     * destroyed. Remembering which view is attached keeps the old view's late
     * [detachSurface] from tearing down the new one (black picture after rotating).
     */
    private var attachedView: SurfaceView? = null

    override fun attachSurface(view: SurfaceView) {
        if (released) return
        val vout = player.vlcVout
        val wasPlaying = player.isPlaying
        if (vout.areViewsAttached()) vout.detachViews()
        vout.setVideoView(view)
        vout.attachViews()
        attachedView = view
        if (wasPlaying) {
            // LibVLC 3 does not always restart the video output on a new surface while
            // playing; re-selecting the video track makes it render to the new one.
            runCatching {
                player.setVideoTrackEnabled(false)
                player.setVideoTrackEnabled(true)
            }
        }
    }

    override fun setWindowSize(width: Int, height: Int) {
        if (released) return
        player.vlcVout.setWindowSize(width, height)
    }

    override fun detachSurface(view: SurfaceView) {
        if (released || attachedView !== view) return
        attachedView = null
        val vout = player.vlcVout
        if (vout.areViewsAttached()) vout.detachViews()
    }

    // ==================== Connection ====================

    override fun connect() {
        if (released) return
        reconnect.reset()
        connectionJob?.cancel()
        _state.update {
            it.copy(status = StreamStatus.CONNECTING_WIFI, error = null, bufferPercent = 0f, reconnectAttempt = 0)
        }
        connectionJob = scope.launch { establish() }
    }

    private suspend fun establish() {
        connectStartedAt = SystemClock.elapsedRealtime()
        val wifiReady = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifi.connectToCamera()
        } else {
            // Apps cannot join a Wi-Fi network on Android 9 and older; assume the user did.
            if (reconnect.attempt == 0) _events.tryEmit(SessionEvent.ConnectManually(wifi.currentSsid))
            true
        }

        if (!wifiReady) {
            // No further retry: the system already searched for a minute, or the user declined.
            reconnect.reset()
            _state.update {
                it.copy(status = StreamStatus.ERROR, error = StreamError.WIFI_FAILED, reconnectAttempt = 0)
            }
            _events.tryEmit(SessionEvent.WifiFailed)
            return
        }

        AppLogger.log("WLAN bereit nach ${elapsedSince(connectStartedAt)}", AppLogger.LogType.INFO)
        streamStartedAt = SystemClock.elapsedRealtime()
        try {
            openStream()
        } catch (e: Exception) {
            AppLogger.log("Stream Error: ${e.message}", AppLogger.LogType.ERROR)
            _state.update { it.copy(status = StreamStatus.ERROR, error = StreamError.STREAM_FAILED) }
            return
        }

        identifyCamera()
    }

    /**
     * The stream ended without the user's doing: save a running recording, then connect again
     * after a growing delay. Returns false if the caller should report the failure instead.
     */
    private fun scheduleReconnect(): Boolean {
        if (released) return false
        val delayMs = reconnect.onLost(SystemClock.elapsedRealtime()) ?: return false
        val attempt = reconnect.attempt
        AppLogger.log("Verbindung unterbrochen, Versuch $attempt in ${delayMs / 1000} s", AppLogger.LogType.INFO)
        _state.update {
            it.copy(
                status = StreamStatus.CONNECTING_WIFI,
                error = null,
                bufferPercent = 0f,
                latencyMs = null,
                reconnectAttempt = attempt
            )
        }
        // Not part of the connection job: cancelling the retry must not lose the recording.
        val saving = scope.launch { stopRecording() }
        connectionJob?.cancel()
        connectionJob = scope.launch {
            saving.join()
            player.stop()
            delay(delayMs)
            establish()
        }
        return true
    }

    private fun openStream() {
        _state.update { it.copy(status = StreamStatus.OPENING) }
        val media = Media(libVLC, Uri.parse(rtspUrl)).apply {
            addOption(":network-caching=300")
            addOption(":rtsp-tcp")
        }
        player.media = media
        media.release()
        player.play()
    }

    private suspend fun identifyCamera() {
        val client = api
        val info = try {
            client.getDeviceInfo()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
        if (info == null) {
            AppLogger.log("Device-Info nicht verfügbar", AppLogger.LogType.INFO)
            return
        }

        val cached = CameraSettings.getCachedDeviceInfo(appContext)
        val merged = if (cached != null &&
            (info.deviceName == info.projectCode ||
                info.deviceName == "Guide Camera" ||
                info.deviceName == "Unknown")
        ) {
            info.copy(deviceName = cached.deviceName)
        } else {
            info
        }
        CameraSettings.saveDeviceInfo(appContext, merged)
        _state.update { it.copy(deviceInfo = merged) }
        AppLogger.log("Kamera erkannt: ${merged.deviceName}", AppLogger.LogType.SUCCESS)

        onCameraIdentified(merged, client)
    }

    /**
     * Stop the stream (finishing a running recording first) and release the camera network.
     */
    override suspend fun disconnect() {
        reconnect.reset()
        connectionJob?.cancel()
        connectionJob = null
        if (released) return

        stopRecording()
        stopLatencyProbe()
        player.stop()
        wifi.disconnect()
        _state.update {
            it.copy(status = StreamStatus.IDLE, bufferPercent = 0f, error = null, reconnectAttempt = 0)
        }
        AppLogger.log("Camera disconnected", AppLogger.LogType.INFO)
    }

    private fun onPlayerEvent(event: MediaPlayer.Event) {
        when (event.type) {
            MediaPlayer.Event.Opening -> _state.update {
                if (it.status == StreamStatus.IDLE) it else it.copy(status = StreamStatus.OPENING)
            }

            MediaPlayer.Event.Playing -> {
                if (streamStartedAt > 0L) {
                    AppLogger.log(
                        "Bild nach ${elapsedSince(connectStartedAt)} (Stream ${elapsedSince(streamStartedAt)})",
                        AppLogger.LogType.SUCCESS
                    )
                    streamStartedAt = 0L
                }
                val now = SystemClock.elapsedRealtime()
                reconnect.onLive(now)
                lastProgressAt = now
                _state.update {
                    it.copy(status = StreamStatus.LIVE, bufferPercent = 0f, error = null, reconnectAttempt = 0)
                }
                startLatencyProbe()
            }

            MediaPlayer.Event.TimeChanged -> lastProgressAt = SystemClock.elapsedRealtime()

            MediaPlayer.Event.RecordChanged -> if (!event.recording) {
                inlineRecordDone?.complete(event.recordPath)
            }

            MediaPlayer.Event.Buffering -> _state.update {
                if (!it.isPlaying) {
                    it
                } else if (event.buffering < 100f) {
                    it.copy(status = StreamStatus.BUFFERING, bufferPercent = event.buffering)
                } else {
                    it.copy(status = StreamStatus.LIVE, bufferPercent = 0f)
                }
            }

            MediaPlayer.Event.EncounteredError -> {
                stopLatencyProbe()
                AppLogger.log("Stream error reported by player", AppLogger.LogType.ERROR)
                // A second event for the same drop: the retry is already scheduled.
                if (_state.value.status == StreamStatus.CONNECTING_WIFI || scheduleReconnect()) return
                _state.update {
                    it.copy(
                        status = StreamStatus.ERROR,
                        error = StreamError.STREAM_FAILED,
                        bufferPercent = 0f,
                        reconnectAttempt = 0
                    )
                }
            }

            MediaPlayer.Event.Stopped, MediaPlayer.Event.EndReached -> {
                stopLatencyProbe()
                inlineRecordDone?.complete(null)
                // EndReached = the camera closed the stream; Stopped only follows our own stop().
                if (event.type == MediaPlayer.Event.EndReached && _state.value.isPlaying && scheduleReconnect()) return
                _state.update {
                    if (it.isPlaying) it.copy(status = StreamStatus.IDLE, bufferPercent = 0f) else it
                }
            }
        }
    }

    // ==================== Latency ====================

    /**
     * Measures the round trip to the camera every few seconds with a TCP handshake on its
     * HTTP port (no request is sent, so the camera has nothing to process).
     *
     * It also notices a camera that vanished without closing the connection (switched off, out
     * of range), which the player only reports after a long time: the camera answered before,
     * now stays silent several times in a row, and the stream no longer advances.
     */
    private fun startLatencyProbe() {
        if (latencyJob?.isActive == true) return
        val host = cameraHost
        val port = cameraPort
        latencyJob = scope.launch {
            var answered = false
            var silent = 0
            while (true) {
                val ms = withContext(Dispatchers.IO) { measureRoundTrip(host, port) }
                if (ms != null) {
                    answered = true
                    silent = 0
                } else {
                    silent++
                }
                val stalled = SystemClock.elapsedRealtime() - lastProgressAt > STALLED_AFTER_MS
                if (answered && silent >= SILENT_PROBES && stalled && _state.value.isPlaying) {
                    AppLogger.log("Kamera antwortet nicht mehr", AppLogger.LogType.ERROR)
                    if (scheduleReconnect()) return@launch
                }
                _state.update { if (it.status == StreamStatus.LIVE || it.status == StreamStatus.BUFFERING) it.copy(latencyMs = ms) else it }
                delay(LATENCY_INTERVAL_MS)
            }
        }
    }

    private fun stopLatencyProbe() {
        latencyJob?.cancel()
        latencyJob = null
        _state.update { it.copy(latencyMs = null) }
    }

    // ==================== Recording ====================

    /**
     * Record the camera stream.
     *
     * The live player writes the packets it already receives to a file, so the camera keeps
     * serving a single client. Only if that is not possible does a second RTSP session record.
     */
    override fun startRecording(): Boolean {
        if (released || recording != null || !_state.value.isPlaying) return false

        val directory = File(
            appContext.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES) ?: appContext.cacheDir,
            "rec_${System.currentTimeMillis()}"
        )
        val inline = directory.mkdirs() && runCatching { player.record(directory.absolutePath) }.getOrDefault(false)
        recording = if (inline) {
            inlineRecordDone = CompletableDeferred()
            Recording.Inline(directory)
        } else {
            directory.delete()
            startSeparateRecording()
        }

        _state.update { it.copy(isRecording = true, recordingStartedAt = SystemClock.elapsedRealtime()) }
        AppLogger.log(
            if (inline) "Recording started" else "Recording started (second stream)",
            AppLogger.LogType.INFO
        )
        return true
    }

    private fun startSeparateRecording(): Recording.Separate {
        val file = createVideoFile(appContext)
        val recPlayer = MediaPlayer(libVLC)
        val media = Media(libVLC, Uri.parse(rtspUrl)).apply {
            addOption(":rtsp-tcp")
            addOption(":network-caching=300")
            addOption(":sout=#std{access=file,mux=mp4,dst='${file.absolutePath}'}")
            addOption(":sout-keep")
        }
        recPlayer.media = media
        media.release()
        recPlayer.play()
        return Recording.Separate(recPlayer, file)
    }

    /**
     * Stop a running recording, wait until the file is complete, then copy it to the gallery.
     * Does nothing if no recording is running.
     */
    override suspend fun stopRecording() {
        val current = recording ?: return
        recording = null
        _state.update { it.copy(isRecording = false, recordingStartedAt = null) }

        val file: File? = when (current) {
            is Recording.Inline -> {
                val done = inlineRecordDone
                runCatching { player.record(null) }
                val path = withTimeoutOrNull(RECORDING_STOP_TIMEOUT_MS) { done?.await() }
                inlineRecordDone = null
                path?.let(::File)?.takeIf { it.exists() }
                    ?: withContext(Dispatchers.IO) {
                        current.directory.listFiles()?.filter { it.isFile }?.maxByOrNull { it.length() }
                    }
            }
            is Recording.Separate -> {
                stopSeparateRecording(current)
                current.file
            }
        }

        val sizeBytes = withContext(Dispatchers.IO) { file?.takeIf { it.exists() }?.length() ?: 0L }
        if (file != null && sizeBytes > MIN_VIDEO_BYTES) {
            withContext(Dispatchers.IO) { saveVideoToGallery(appContext, file) }
            _events.tryEmit(SessionEvent.VideoSaved(sizeBytes / 1024))
            AppLogger.log("Video saved (${sizeBytes / 1024} KB, ${file.extension})", AppLogger.LogType.SUCCESS)
        } else {
            _events.tryEmit(SessionEvent.VideoTooSmall)
        }
        withContext(Dispatchers.IO) {
            file?.delete()
            if (current is Recording.Inline) current.directory.deleteRecursively()
        }
    }

    private suspend fun stopSeparateRecording(current: Recording.Separate) {
        val stopped = CompletableDeferred<Unit>()
        current.player.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Stopped,
                MediaPlayer.Event.EndReached,
                MediaPlayer.Event.EncounteredError -> stopped.complete(Unit)
            }
        }
        try {
            current.player.stop()
        } catch (e: Exception) {
            AppLogger.log("Recording stop error: ${e.message}", AppLogger.LogType.ERROR)
            stopped.complete(Unit)
        }
        // The mp4 muxer writes its index when the stream output closes.
        withTimeoutOrNull(RECORDING_STOP_TIMEOUT_MS) { stopped.await() }
        current.player.release()
    }

    // ==================== Lifecycle ====================

    /**
     * Release native resources. A recording still running at this point is stopped without
     * being saved; callers should [disconnect] first while the app is still in the foreground.
     */
    override fun release() {
        if (released) return
        released = true
        connectionJob?.cancel()
        latencyJob?.cancel()
        when (val current = recording) {
            is Recording.Separate -> try {
                current.player.stop()
                current.player.release()
            } catch (_: Exception) {
            }
            is Recording.Inline -> runCatching { player.record(null) }
            null -> Unit
        }
        recording = null
        player.setEventListener(null)
        player.release()
        libVLC.release()
        wifi.disconnect()
    }

    private companion object {
        const val RECORDING_STOP_TIMEOUT_MS = 3_000L
        const val MIN_VIDEO_BYTES = 1024L
        const val LATENCY_INTERVAL_MS = 5_000L
        const val SILENT_PROBES = 3
        const val STALLED_AFTER_MS = 5_000L
    }
}

/** Duration of a TCP handshake with [host]:[port] in milliseconds, or null if it failed. */
internal fun measureRoundTrip(host: String, port: Int, timeoutMs: Int = 1_500): Int? = try {
    java.net.Socket().use { socket ->
        val start = System.nanoTime()
        socket.connect(java.net.InetSocketAddress(host, port), timeoutMs)
        ((System.nanoTime() - start) / 1_000_000L).toInt()
    }
} catch (_: java.io.IOException) {
    null
}
