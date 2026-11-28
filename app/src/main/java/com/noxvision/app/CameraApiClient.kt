package com.noxvision.app

import android.util.Log
import com.noxvision.app.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * REST API client for Guide Sensmart thermal cameras.
 * 
 * This client provides access to the /api/v1/measure/ endpoints
 * available on Guide thermal cameras for device info, palette control,
 * thermal measurement settings, and camera control.
 * 
 * Usage:
 * ```
 * val client = CameraApiClient("http://192.168.42.1")
 * val deviceInfo = client.getDeviceInfo()
 * client.setPaletteId(2)
 * client.setEmission(0.95f)
 * ```
 */
class CameraApiClient(private val baseUrl: String) {
    
    companion object {
        private const val TAG = "CameraApiClient"
        /** HTTP codes with which the firmware says it does not implement an endpoint. */
        private val UNSUPPORTED_CODES = setOf(404, 405, 501)

        private const val CONNECT_TIMEOUT_MS = 3000L
        private const val READ_TIMEOUT_MS = 5000L

        private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()
        private val CUSTOM_DATA_MEDIA_TYPE = "application/customdata".toMediaType()

        /**
         * One client for all camera requests so connections to the camera are reused.
         * Sockets follow the process network binding set by WiFiAutoConnect.
         */
        private val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .writeTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
        
        // API Endpoints
        private const val ENDPOINT_DEVICE_INFO = "/api/v1/measure/getDeviceInfo"

        private const val ENDPOINT_SET_EMISSION = "/api/v1/measure/setEmission"

        private const val ENDPOINT_SET_DISTANCE = "/api/v1/measure/setDistance"

        private const val ENDPOINT_SET_HUMIDITY = "/api/v1/measure/setHumidity"

        private const val ENDPOINT_SET_REFLECT_TEMP = "/api/v1/measure/setReflectTemperature"

        private const val ENDPOINT_SHUTTER = "/api/v1/measure/shutter"
        private const val ENDPOINT_CUSTOM_DATA = "/api/v1/files/customdata"
        private const val ENDPOINT_SEEK_ZOOM = "/api/v1/camera/seekzoom"
        private const val ENDPOINT_AUDIO_STATUS = "/api/v1/peripheral/audio_status"

        // Reticle / OSD endpoints (Guide camera REST API)
        private const val ENDPOINT_MISC_DEVICE_INFO = "/api/v1/misc/deviceinfo"
        private const val ENDPOINT_RETICLE_TYPE = "/api/v1/peripheral/dashtype"
        private const val ENDPOINT_RETICLE_COLOR = "/api/v1/peripheral/dashcolor"
        private const val ENDPOINT_RETICLE_BRIGHTNESS = "/api/v1/peripheral/dashlight"
        private const val ENDPOINT_RETICLE_COLOR_ALT = "/api/v1/peripheral/reticlecolor"
        private const val ENDPOINT_SIMULATE_RETICLE = "/api/v1/camera/simulatereticle"
        private const val ENDPOINT_OSD_STATE = "/api/v1/peripheral/osd_state"
        private const val ENDPOINT_OSD_GATE = "/api/v1/camera/osdgate"
        private const val ENDPOINT_RETICLE_LIST = "/api/v1/peripheral/dashlist"
    }

    // ==================== HTTP Helpers ====================

    private fun Request.Builder.commonHeaders(): Request.Builder = this
        .header("Accept", "application/json")
        // OkHttp adds Accept-Encoding: gzip itself and decompresses transparently.
        .header("User-Agent", "okhttp/4.11.0")

    private fun formatHttpError(method: String, endpoint: String, code: Int, body: String): String {
        val detail = body.take(300).ifBlank { "(empty body)" }
        return "$method $endpoint failed: HTTP $code body=$detail"
    }

    /**
     * Execute [request] and parse the JSON body. Non-2xx responses and network errors become
     * [Result.failure] and are logged.
     */
    private suspend fun executeJson(
        method: String,
        endpoint: String,
        request: Request
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    val error = formatHttpError(method, endpoint, response.code, body)
                    Log.w(TAG, error)
                    if (response.code in UNSUPPORTED_CODES) {
                        // The firmware does not implement this endpoint; not an error of the app.
                        AppLogger.log("$method $endpoint: not supported by this camera (HTTP ${response.code})", AppLogger.LogType.INFO)
                    } else {
                        AppLogger.log(error, AppLogger.LogType.ERROR)
                    }
                    return@withContext Result.failure(CameraHttpException(response.code, error))
                }
                Log.d(TAG, "$method $endpoint ok: ${body.take(200).ifBlank { "(empty)" }}")
                Result.success(if (body.isNotBlank()) JSONObject(body) else JSONObject())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = "$method $endpoint failed: ${e.message}"
            Log.w(TAG, error, e)
            AppLogger.log(error, AppLogger.LogType.ERROR)
            Result.failure(e)
        }
    }

    /**
     * Perform a GET request and parse JSON response.
     */
    private suspend fun httpGet(endpoint: String): Result<JSONObject> {
        val request = Request.Builder()
            .url("$baseUrl$endpoint")
            .get()
            .commonHeaders()
            .build()
        return executeJson("GET", endpoint, request)
    }

    /**
     * Perform a PUT request with JSON body (Guide camera peripheral APIs).
     */
    private suspend fun httpPutJson(endpoint: String, params: Map<String, Any>): Result<JSONObject> =
        writeJsonRequest(endpoint, params, "PUT")

    /**
     * Perform a POST request with JSON body.
     */
    private suspend fun httpPostJson(endpoint: String, params: Map<String, Any>): Result<JSONObject> =
        writeJsonRequest(endpoint, params, "POST")

    private suspend fun writeJsonRequest(
        endpoint: String,
        params: Map<String, Any>,
        method: String
    ): Result<JSONObject> {
        val jsonBody = JSONObject(params).toString()
        Log.d(TAG, "$method $endpoint body=$jsonBody")
        val request = Request.Builder()
            .url("$baseUrl$endpoint")
            .method(method, jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .commonHeaders()
            .build()
        return executeJson(method, endpoint, request)
    }

    private fun parseValueResponse(json: JSONObject): String? {
        if (json.has("value") && !json.isNull("value")) {
            return json.opt("value")?.toString()?.takeIf { it.isNotBlank() }
        }
        return null
    }

    /**
     * Check if response indicates success.
     */
    private fun isSuccess(json: JSONObject): Boolean {
        return json.optString("retmsg", "") == "success"
    }

    private fun isPeripheralSuccess(json: JSONObject): Boolean {
        if (json.length() == 0) return true
        if (isSuccess(json)) return true
        if (json.has("value")) return true
        val retmsg = json.optString("retmsg", "")
        return retmsg.isBlank()
    }

    private suspend fun putValue(endpoint: String, value: String): Boolean {
        val result = httpPutJson(endpoint, mapOf("value" to value))
        return result.getOrNull()?.let { isPeripheralSuccess(it) } ?: false
    }

    private suspend fun tryPutValues(endpoint: String, values: List<String>): Boolean {
        for (value in values) {
            if (putValue(endpoint, value)) {
                Log.d(TAG, "tryPutValues $endpoint ok with value=$value")
                return true
            }
        }
        Log.w(TAG, "tryPutValues $endpoint failed for $values")
        return false
    }

    private suspend fun getValue(endpoint: String): String? {
        return httpGet(endpoint).getOrNull()?.let { json ->
            if (isSuccess(json) || json.has("value")) parseValueResponse(json) else null
        }
    }
    
    // ==================== Device Information ====================
    
    /**
     * Get device information including model, resolution, and capabilities.
     * Falls back to `/api/v1/misc/deviceinfo` when the measure endpoint is unavailable.
     */
    suspend fun getDeviceInfo(): DeviceInfo? {
        val fromMeasure = httpGet(ENDPOINT_DEVICE_INFO).getOrNull()?.let { parseMeasureDeviceInfo(it) }
        if (fromMeasure != null) return enrichWithMiscInfo(fromMeasure)
        return deviceInfoFromMiscOnly()
    }

    private fun parseMeasureDeviceInfo(json: JSONObject): DeviceInfo? {
        if (!isSuccess(json)) return null

        return try {
            DeviceInfo(
                deviceName = json.optString("device_name", "Unknown"),
                cameraName = json.optString("camera_name", "Unknown"),
                videoWidth = json.optInt("video_width", 256),
                videoHeight = json.optInt("video_height", 192),
                videoFps = json.optInt("video_fps", 25),
                measureGear = json.optInt("measure_gear", 0),
                cameraLens = json.optString("camera_lens", ""),
                measureRange = json.optString("measure_range", ""),
                projectCode = json.optString("project_code", json.optString("projectCode", "")),
                reservationCode = json.optString(
                    "device_identifier_code_reservation",
                    json.optString("reservation", "")
                )
            )
        } catch (e: Exception) {
            AppLogger.log("Failed to parse device info: ${e.message}", AppLogger.LogType.ERROR)
            null
        }
    }

    private suspend fun deviceInfoFromMiscOnly(): DeviceInfo? {
        val misc = getMiscDeviceInfo() ?: return null
        return DeviceInfo(
            deviceName = misc.projectCode.ifBlank { "Guide Camera" },
            cameraName = misc.projectCode,
            videoWidth = 256,
            videoHeight = 192,
            videoFps = 50,
            measureGear = 0,
            cameraLens = "",
            measureRange = "",
            projectCode = misc.projectCode,
            reservationCode = misc.reservationCode
        )
    }

    /**
     * Load project/reservation codes from /api/v1/misc/deviceinfo when missing.
     */
    suspend fun enrichWithMiscInfo(info: DeviceInfo): DeviceInfo {
        if (info.projectCode.isNotBlank() && info.reservationCode.isNotBlank()) return info
        val misc = getMiscDeviceInfo() ?: return info
        return info.copy(
            projectCode = info.projectCode.ifBlank { misc.projectCode },
            reservationCode = info.reservationCode.ifBlank { misc.reservationCode }
        )
    }

    suspend fun getMiscDeviceInfo(): MiscDeviceInfo? {
        val json = httpGet(ENDPOINT_MISC_DEVICE_INFO).getOrNull() ?: return null
        val hasKnownFields = json.has("project_code") || json.has("projectCode") ||
            json.has("value") || json.has("id")
        if (!isSuccess(json) && !hasKnownFields) return null

        val projectCode = when {
            json.has("project_code") -> json.optString("project_code")
            json.has("projectCode") -> json.optString("projectCode")
            json.has("value") -> json.optString("value")
            else -> ""
        }

        val reservationCode = when {
            json.has("device_identifier_code_reservation") ->
                json.optString("device_identifier_code_reservation")
            json.has("reservation") -> json.optString("reservation")
            json.has("id") -> {
                val id = json.optString("id", "")
                id.split("_").lastOrNull()?.takeIf { it.length == 4 } ?: ""
            }
            else -> ""
        }

        if (projectCode.isBlank() && reservationCode.isBlank()) return null
        return MiscDeviceInfo(projectCode = projectCode, reservationCode = reservationCode)
    }

    // ==================== Palette and image controls ====================

    /**
     * POST a raw Guide control frame to `/api/v1/files/customdata`.
     * Success is HTTP 200, matching the previous stream-screen client.
     */
    private suspend fun postCustomData(data: ByteArray): Int = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl$ENDPOINT_CUSTOM_DATA")
            .post(data.toRequestBody(CUSTOM_DATA_MEDIA_TYPE))
            .build()
        httpClient.newCall(request).execute().use { it.code }
    }

    private suspend fun postCustomCommand(
        data: ByteArray,
        successMessage: String,
        httpErrorPrefix: String,
        exceptionPrefix: String
    ): Boolean {
        return try {
            val code = postCustomData(data)
            if (code == 200) {
                AppLogger.log(successMessage, AppLogger.LogType.SUCCESS)
                true
            } else {
                AppLogger.log("$httpErrorPrefix: HTTP $code", AppLogger.LogType.ERROR)
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.log("$exceptionPrefix Exception: ${e.message}", AppLogger.LogType.ERROR)
            false
        }
    }

    /**
     * Set a named thermal palette. Unknown names are rejected and not sent.
     */
    suspend fun setPalette(paletteName: String): Boolean {
        val paletteId = GuideControlFrames.paletteId(paletteName) ?: run {
            AppLogger.log("Unbekannte Palette: $paletteName", AppLogger.LogType.ERROR)
            return false
        }
        AppLogger.log("Setze Palette: $paletteName (ID=$paletteId)", AppLogger.LogType.INFO)
        val data = GuideControlFrames.paletteFrame(paletteId)
        val hexStr = data.joinToString(" ") { "%02x".format(it) }
        AppLogger.log("Frame: $hexStr", AppLogger.LogType.INFO)
        return postCustomCommand(data, "Palette: $paletteName", "Palette error", "Palette")
    }

    /** Show or hide the camera hotspot marker (hottest point). */
    suspend fun setHotspot(enabled: Boolean): Boolean {
        AppLogger.log("Setze Hotspot: ${if (enabled) "ON" else "OFF"}", AppLogger.LogType.INFO)
        return postCustomCommand(
            GuideControlFrames.hotspotFrame(enabled),
            "Hotspot: ${if (enabled) "EIN" else "AUS"}",
            "Hotspot error",
            "Hotspot"
        )
    }

    /** Brightness level 1–5. Out-of-range values are clamped before sending. */
    suspend fun setBrightness(level: Int): Boolean {
        val clampedLevel = level.coerceIn(1, 5)
        AppLogger.log("Setze Helligkeit: $clampedLevel", AppLogger.LogType.INFO)
        return postCustomCommand(
            GuideControlFrames.brightnessFrame(clampedLevel),
            "Helligkeit: $clampedLevel",
            "Brightness error",
            "Helligkeit"
        )
    }

    /** Contrast level 1–5. Out-of-range values are clamped before sending. */
    suspend fun setContrast(level: Int): Boolean {
        val clampedLevel = level.coerceIn(1, 5)
        AppLogger.log("Setze Kontrast: $clampedLevel", AppLogger.LogType.INFO)
        return postCustomCommand(
            GuideControlFrames.contrastFrame(clampedLevel),
            "Kontrast: $clampedLevel",
            "Contrast error",
            "Kontrast"
        )
    }

    /** Enable or disable the camera's detail enhancement. */
    suspend fun setImageEnhancement(enabled: Boolean): Boolean {
        AppLogger.log(
            "Setze Bildverbesserung: ${if (enabled) "EIN" else "AUS"}",
            AppLogger.LogType.INFO
        )
        return postCustomCommand(
            GuideControlFrames.enhancementFrame(enabled),
            "Bildverbesserung: ${if (enabled) "EIN" else "AUS"}",
            "Image enhancement error",
            "Bildverbesserung"
        )
    }

    /**
     * Set digital zoom. [level] is tenths (10 = 1.0x), same as the previous stream control.
     */
    suspend fun setZoom(level: Int): Boolean {
        AppLogger.log("Setze Zoom auf $level", AppLogger.LogType.INFO)
        val result = httpPutJson(ENDPOINT_SEEK_ZOOM, mapOf("value" to level.toString()))
        if (result.isFailure) return false
        val zoomDisplay = String.format(Locale.US, "%.1f", level / 10.0)
        AppLogger.log("Zoom: ${zoomDisplay}x", AppLogger.LogType.SUCCESS)
        return true
    }

    /**
     * Set camera audio. [status] is `"on"` or `"off"`.
     */
    suspend fun setAudio(status: String): Boolean {
        AppLogger.log("Setze Audio auf $status", AppLogger.LogType.INFO)
        val result = httpPutJson(ENDPOINT_AUDIO_STATUS, mapOf("value" to status))
        if (result.isFailure) return false
        AppLogger.log(
            "Audio: ${if (status == "on") "Ein" else "Aus"}",
            AppLogger.LogType.SUCCESS
        )
        return true
    }

    // ==================== Thermal Measurement Settings ====================

    /**
     * Set emissivity (0.01 - 1.0).
     * @param value Emissivity value
     * @param index Measurement zone index (0 for global)
     */
    suspend fun setEmission(value: Float, index: Int = 0): Boolean {
        require(value in 0.01f..1.0f) { "Emissivity must be between 0.01 and 1.0" }
        val result = httpPostJson(ENDPOINT_SET_EMISSION, mapOf(
            "emission" to value.toString(),
            "index" to index.toString()
        ))
        return result.getOrNull()?.let { isSuccess(it) } ?: false
    }

    /**
     * Set measurement distance in meters.
     */
    suspend fun setDistance(meters: Float): Boolean {
        require(meters >= 0) { "Distance must be non-negative" }
        val result = httpPostJson(ENDPOINT_SET_DISTANCE, mapOf("distance" to meters.toString()))
        return result.getOrNull()?.let { isSuccess(it) } ?: false
    }

    /**
     * Set humidity percentage (0-100).
     */
    suspend fun setHumidity(percent: Float): Boolean {
        require(percent in 0f..100f) { "Humidity must be between 0 and 100" }
        val result = httpPostJson(ENDPOINT_SET_HUMIDITY, mapOf("humidity" to percent.toString()))
        return result.getOrNull()?.let { isSuccess(it) } ?: false
    }

    /**
     * Set reflected temperature in Celsius.
     */
    suspend fun setReflectTemperature(celsius: Float): Boolean {
        val result = httpPostJson(ENDPOINT_SET_REFLECT_TEMP, mapOf("reflect_temp" to celsius.toString()))
        return result.getOrNull()?.let { isSuccess(it) } ?: false
    }

    // ==================== Camera Control ====================
    
    /**
     * Trigger shutter (NUC calibration).
     * @param mode Shutter mode (0=manual, 1=auto)
     */
    suspend fun triggerShutter(mode: ShutterMode = ShutterMode.MANUAL): CommandResult {
        val result = httpPostJson(ENDPOINT_SHUTTER, mapOf("shutter_mode" to mode.value.toString()))
        return when {
            result.getOrNull()?.let { isSuccess(it) } == true -> CommandResult.OK
            (result.exceptionOrNull() as? CameraHttpException)?.isUnsupported == true -> CommandResult.UNSUPPORTED
            else -> CommandResult.FAILED
        }
    }

    // ==================== Device Reticle (Guide camera REST API) ====================

    /** Current reticle type index (1-based, from dashtype — TE211M dashlist: "1"…"5"). */
    suspend fun getReticleType(): Int? = getValue(ENDPOINT_RETICLE_TYPE)?.toIntOrNull()

    /** Set reticle type by index (PUT dashtype). Index is 1-based on real hardware. */
    suspend fun setReticleType(index: Int): Boolean {
        require(index in 1..5) { "Reticle type must be between 1 and 5" }
        return putValue(ENDPOINT_RETICLE_TYPE, index.toString())
    }

    /** Current reticle color (dashcolor). */
    suspend fun getReticleColor(): DeviceReticleColor? =
        DeviceReticleColor.fromApiValue(getValue(ENDPOINT_RETICLE_COLOR))

    /** Set reticle color (PUT dashcolor). */
    suspend fun setReticleColor(color: DeviceReticleColor): Boolean =
        putValue(ENDPOINT_RETICLE_COLOR, color.apiValue)

    /** Set reticle color via alternate endpoint (POST reticlecolor). */
    suspend fun setReticleColorAlt(color: DeviceReticleColor): Boolean {
        val result = httpPostJson(ENDPOINT_RETICLE_COLOR_ALT, mapOf("value" to color.apiValue))
        return result.getOrNull()?.let { isPeripheralSuccess(it) } ?: false
    }

    /** Current reticle brightness level (1-based, from dashlight). */
    suspend fun getReticleBrightness(): Int? = getValue(ENDPOINT_RETICLE_BRIGHTNESS)?.toIntOrNull()

    /** Set reticle brightness (1-based index, PUT dashlight). */
    suspend fun setReticleBrightness(level: Int): Boolean {
        require(level in 1..5) { "Brightness level must be between 1 and 5" }
        return putValue(ENDPOINT_RETICLE_BRIGHTNESS, level.toString())
    }

    /** Available reticle type indices from dashlist (may be empty if unsupported). */
    suspend fun getReticleTypeList(): List<Int> {
        val json = httpGet(ENDPOINT_RETICLE_LIST).getOrNull() ?: return emptyList()
        if (!isSuccess(json)) return emptyList()
        val list = json.optJSONArray("list") ?: json.optJSONArray("value") ?: return emptyList()
        return buildList {
            for (i in 0 until list.length()) {
                list.opt(i)?.toString()?.toIntOrNull()?.let { add(it) }
            }
        }
    }

    /** Mock reticle position (simulatereticle). Coordinates are pixel offsets as strings. */
    suspend fun getSimulateReticle(): SimulateReticle? {
        val json = httpGet(ENDPOINT_SIMULATE_RETICLE).getOrNull() ?: return null
        if (!isSuccess(json) && !json.has("x")) return null
        val x = json.optString("x", "").toIntOrNull() ?: return null
        val y = json.optString("y", "").toIntOrNull() ?: return null
        return SimulateReticle(x, y)
    }

    suspend fun setSimulateReticle(x: Int, y: Int): Boolean {
        val params = mapOf("x" to x.toString(), "y" to y.toString())
        val postResult = httpPostJson(ENDPOINT_SIMULATE_RETICLE, params)
        if (postResult.getOrNull()?.let { isPeripheralSuccess(it) } == true) return true
        val putResult = httpPutJson(ENDPOINT_SIMULATE_RETICLE, params)
        return putResult.getOrNull()?.let { isPeripheralSuccess(it) } ?: false
    }

    /** OSD overlay state string (GET osd_state). */
    suspend fun getOsdState(): String? = getValue(ENDPOINT_OSD_STATE)

    suspend fun setOsdState(value: String): Boolean = putValue(ENDPOINT_OSD_STATE, value)

    /**
     * OSD watermark gate (date/time/logo) — not the live reticle toggle.
     * Uses {"osd":"date"|"time"|"off"}, not {"value":"on"}.
     */
    suspend fun getOsdGate(): String? = getValue(ENDPOINT_OSD_GATE)

    suspend fun setOsdGate(value: String): Boolean = putValue(ENDPOINT_OSD_GATE, value)

    /** True if dashtype responds (fallback when projectCode is missing). */
    suspend fun probeReticleSupport(): Boolean = getReticleType() != null

    /**
     * Live device reticle uses dashtype/dashcolor/dashlight only.
     * There is no osdgate on/off for device reticle visibility.
     */
    suspend fun setReticleEnabled(enabled: Boolean): Boolean {
        if (enabled) {
            Log.w(TAG, "setReticleEnabled(true) requires type/color/brightness — use applyDeviceReticle()")
            return false
        }
        // Hide reticle by setting an out-of-range type index (device-specific fallback order).
        val hidden = tryPutValues(
            ENDPOINT_RETICLE_TYPE,
            listOf("255", "-1", "99")
        )
        Log.d(TAG, "setReticleEnabled(false) hidden=$hidden")
        return hidden
    }

    /** Apply type/color/brightness via dash* endpoints. */
    suspend fun applyDeviceReticleSettings(
        type: Int,
        color: DeviceReticleColor,
        brightness: Int
    ): Boolean {
        val typeOk = setReticleType(type)
        val colorOk = setReticleColor(color)
        val brightnessOk = setReticleBrightness(brightness)
        val applied = typeOk || colorOk || brightnessOk
        Log.d(
            TAG,
            "applyDeviceReticleSettings(type=$type, color=${color.apiValue}, brightness=$brightness) " +
                "typeOk=$typeOk colorOk=$colorOk brightnessOk=$brightnessOk"
        )
        return applied
    }

    suspend fun applyDeviceReticle(
        type: Int,
        color: DeviceReticleColor,
        brightness: Int
    ): Boolean {
        val typeOk = setReticleType(type)
        if (typeOk) {
            setReticleColor(color)
            setReticleBrightness(brightness)
        }
        Log.d(TAG, "applyDeviceReticle typeOk=$typeOk (type=$type)")
        return typeOk
    }
}

/** Position of the mock/simulated reticle overlay. */
data class SimulateReticle(val x: Int, val y: Int)

/** Project/reservation identifiers from misc deviceinfo. */
data class MiscDeviceInfo(
    val projectCode: String,
    val reservationCode: String
)

/** Non-2xx answer from the camera REST API. */
class CameraHttpException(val code: Int, message: String) : Exception(message) {
    /** The camera firmware does not offer this function. */
    val isUnsupported: Boolean get() = code == 404 || code == 405 || code == 501
}

enum class CommandResult { OK, UNSUPPORTED, FAILED }
