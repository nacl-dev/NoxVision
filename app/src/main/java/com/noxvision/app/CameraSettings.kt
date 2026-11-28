package com.noxvision.app

import android.content.Context
import androidx.core.content.edit
import com.noxvision.app.util.SecretCipher

enum class CrosshairStyle(val displayNameRes: Int, val id: Int) {
    SIMPLE(R.string.crosshair_simple, 0),
    GAP(R.string.crosshair_gap, 1),
    CIRCLE_DOT(R.string.crosshair_circle_dot, 2),
    CHEVRON(R.string.crosshair_chevron, 3);

    companion object {
        fun fromId(id: Int): CrosshairStyle {
            return entries.find { it.id == id } ?: SIMPLE
        }
    }
}

enum class HuntingAssistantCountry(
    val code: String,
    val displayNameRes: Int,
    val supportsGermanSeasons: Boolean
) {
    GERMANY("DE", R.string.hunting_country_germany, true),
    FRANCE("FR", R.string.hunting_country_france, false),
    SPAIN("ES", R.string.hunting_country_spain, false),
    ITALY("IT", R.string.hunting_country_italy, false),
    NETHERLANDS("NL", R.string.hunting_country_netherlands, false),
    POLAND("PL", R.string.hunting_country_poland, false),
    UKRAINE("UA", R.string.hunting_country_ukraine, false),
    INTERNATIONAL("INTL", R.string.hunting_country_international, false);

    companion object {
        fun fromCode(code: String?): HuntingAssistantCountry {
            return entries.find { it.code == code } ?: GERMANY
        }
    }
}

/**
 * Manages camera connection and thermal measurement settings with SharedPreferences persistence.
 */
/** Red-light (night-vision) palette for the whole UI. */
enum class NightMode(val key: String) {
    OFF("off"),
    ON("on"),

    /** Red light between sunset and sunrise at the last known location. */
    AUTO("auto");

    companion object {
        fun fromKey(key: String?): NightMode = entries.firstOrNull { it.key == key } ?: OFF
    }
}

object CameraSettings {
    private const val PREFS_NAME = "noxvision_settings"
    private const val KEY_NIGHT_MODE = "night_mode"
    private const val KEY_AMBIENT_BACKDROP = "ambient_backdrop"
    private const val KEY_SUN_LAT = "sun_location_lat"
    private const val KEY_SUPPORTER = "supporter"
    private const val KEY_LIVE_SESSIONS = "live_sessions"
    private const val KEY_SUPPORT_HINT_DISMISSED = "support_hint_dismissed"
    private const val KEY_SUN_LON = "sun_location_lon"

    // Crosshair settings
    private const val KEY_CROSSHAIR_ENABLED = "crosshair_enabled"
    private const val KEY_CROSSHAIR_STYLE = "crosshair_style"
    private const val KEY_DEVICE_RETICLE_ENABLED = "device_reticle_enabled"

    // Hunting assistant settings
    private const val KEY_HUNTING_ASSISTANT_HOME_ENABLED = "hunting_assistant_home_enabled"
    private const val KEY_HUNTING_COUNTRY = "hunting_country"
    
    // Connection settings
    private const val KEY_CAMERA_IP = "camera_ip"
    private const val DEFAULT_IP = "192.168.42.1"
    private const val KEY_FIRST_RUN = "first_run"
    private const val KEY_LAST_VERSION_CODE = "last_version_code"
    
    // Stream image controls
    private const val KEY_PALETTE = "stream_palette"
    private const val KEY_HOTSPOT_ENABLED = "hotspot_enabled"
    private const val KEY_BRIGHTNESS = "brightness"
    private const val KEY_CONTRAST = "contrast"
    private const val KEY_IMAGE_ENHANCEMENT = "image_enhancement"

    // Thermal measurement settings
    private const val KEY_EMISSIVITY = "emissivity"
    private const val KEY_DISTANCE = "distance"
    private const val KEY_HUMIDITY = "humidity"
    private const val KEY_REFLECT_TEMP = "reflect_temp"
    
    // Device info cache
    private const val KEY_DEVICE_NAME = "device_name"
    private const val KEY_CAMERA_NAME = "camera_name"
    private const val KEY_VIDEO_WIDTH = "video_width"
    private const val KEY_VIDEO_HEIGHT = "video_height"
    private const val KEY_PROJECT_CODE = "project_code"
    private const val KEY_RESERVATION_CODE = "reservation_code"
    
    // Wi-Fi and Connection settings
    private const val KEY_WIFI_SSID = "wifi_ssid"
    private const val KEY_WIFI_PASSWORD = "wifi_password"
    private const val KEY_HTTP_PORT = "http_port"
    private const val KEY_AUTOCONNECT_ENABLED = "autoconnect_enabled"
    
    // Default thermal values
    private const val DEFAULT_EMISSIVITY = 0.95f
    private const val DEFAULT_DISTANCE = 1.0f
    private const val DEFAULT_HUMIDITY = 50.0f
    private const val DEFAULT_REFLECT_TEMP = 23.0f
    private const val DEFAULT_PALETTE = GuideControlFrames.DEFAULT_PALETTE
    private const val DEFAULT_BRIGHTNESS = 3
    private const val DEFAULT_CONTRAST = 3
    
    // Default Wi-Fi/Port values
    private const val DEFAULT_WIFI_SSID = "TE Mini-089F"
    private const val DEFAULT_WIFI_PASSWORD = "12345678"
    private const val DEFAULT_HTTP_PORT = 80
    private const val DEFAULT_AUTOCONNECT_ENABLED = true
    private const val DEFAULT_HUNTING_ASSISTANT_ENABLED = false
    
    // ==================== Connection Settings ====================
    
    /**
     * Get the saved camera IP address or return the default.
     */
    fun getCameraIp(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CAMERA_IP, DEFAULT_IP) ?: DEFAULT_IP
    }
    
    /**
     * Save the camera IP address. Validates the IP format before saving to prevent SSRF and injection.
     * Returns true if successful, false if the IP is invalid.
     */
    fun setCameraIp(context: Context, ip: String): Boolean {
        if (!isValidIp(ip)) {
            return false
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_CAMERA_IP, ip) }
        return true
    }
    
    /**
     * Build the RTSP URL from the given IP address.
     */
    fun getRtspUrl(ip: String): String {
        return "rtsp://$ip:8554/video"
    }
    
    /**
     * Build the HTTP base URL from the given IP address and port.
     */
    fun getBaseUrl(context: Context, ip: String): String {
        val port = getHttpPort(context)
        return if (port == 80) "http://$ip" else "http://$ip:$port"
    }
    
    /**
     * Get the saved Wi-Fi SSID.
     */
    fun getWifiSsid(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_WIFI_SSID, DEFAULT_WIFI_SSID) ?: DEFAULT_WIFI_SSID
    }
    
    /**
     * Set the Wi-Fi SSID.
     */
    fun setWifiSsid(context: Context, ssid: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_WIFI_SSID, ssid) }
    }
    
    /**
     * Get the saved Wi-Fi Password.
     */
    fun getWifiPassword(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_WIFI_PASSWORD, null) ?: return DEFAULT_WIFI_PASSWORD

        if (SecretCipher.isEncrypted(stored)) {
            // Undecryptable (Keystore key lost, e.g. after a restore): fall back to the default.
            return SecretCipher.decrypt(stored) ?: DEFAULT_WIFI_PASSWORD
        }

        // Migrate a plain-text password written by an earlier version.
        SecretCipher.encrypt(stored)?.let { encrypted ->
            prefs.edit { putString(KEY_WIFI_PASSWORD, encrypted) }
        }
        return stored
    }
    
    /**
     * Set the Wi-Fi Password. Stored encrypted with a Keystore key; if the Keystore is
     * unavailable the value is kept in plain text (private app storage, excluded from backup).
     */
    fun setWifiPassword(context: Context, password: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = SecretCipher.encrypt(password) ?: password
        prefs.edit { putString(KEY_WIFI_PASSWORD, value) }
    }
    
    /**
     * Get the saved HTTP Port.
     */
    fun getHttpPort(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_HTTP_PORT, DEFAULT_HTTP_PORT)
    }
    
    /**
     * Set the HTTP Port.
     */
    fun setHttpPort(context: Context, port: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putInt(KEY_HTTP_PORT, port) }
    }
    
    /**
     * Check if Wi-Fi Auto-Connect is enabled.
     */
    fun isAutoConnectEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTOCONNECT_ENABLED, DEFAULT_AUTOCONNECT_ENABLED)
    }
    
    /**
     * Set Wi-Fi Auto-Connect enabled state.
     */
    fun setAutoConnectEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_AUTOCONNECT_ENABLED, enabled) }
    }

    /**
     * Validate IP address format using simple regex.
     * Returns true if the IP format is valid (basic check for x.x.x.x pattern).
     */
    fun isValidIp(ip: String): Boolean {
        val ipPattern = Regex(
            "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
        )
        return ipPattern.matches(ip) && isPrivateIpv4(ip)
    }

    /**
     * Cameras are only reachable on a local network. The camera REST API runs over plain HTTP,
     * which the network security config permits; restricting the address to private IPv4 ranges
     * (RFC 1918) keeps that cleartext traffic off the public internet.
     */
    internal fun isPrivateIpv4(ip: String): Boolean {
        val octets = ip.split('.').mapNotNull { it.toIntOrNull() }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        val (a, b) = octets
        return a == 10 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }
    
    /**
     * Get the default IP address.
     */
    fun getDefaultIp(): String = DEFAULT_IP
    
    // ==================== Stream image controls ====================

    fun getPalette(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_PALETTE, DEFAULT_PALETTE) ?: DEFAULT_PALETTE
        return if (GuideControlFrames.paletteId(saved) != null) saved else DEFAULT_PALETTE
    }

    fun setPalette(context: Context, paletteName: String) {
        if (GuideControlFrames.paletteId(paletteName) == null) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_PALETTE, paletteName) }
    }

    fun isHotspotEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HOTSPOT_ENABLED, false)
    }

    fun setHotspotEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_HOTSPOT_ENABLED, enabled) }
    }

    fun getBrightness(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BRIGHTNESS, DEFAULT_BRIGHTNESS).coerceIn(1, 5)
    }

    fun setBrightness(context: Context, level: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putInt(KEY_BRIGHTNESS, level.coerceIn(1, 5)) }
    }

    fun getContrast(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_CONTRAST, DEFAULT_CONTRAST).coerceIn(1, 5)
    }

    fun setContrast(context: Context, level: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putInt(KEY_CONTRAST, level.coerceIn(1, 5)) }
    }

    fun isImageEnhancementEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_IMAGE_ENHANCEMENT, false)
    }

    fun setImageEnhancementEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_IMAGE_ENHANCEMENT, enabled) }
    }

    // ==================== Thermal Measurement Settings ====================
    
    /**
     * Get saved emissivity value (0.01 - 1.0).
     */
    fun getEmissivity(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_EMISSIVITY, DEFAULT_EMISSIVITY)
    }
    
    /**
     * Save emissivity value.
     */
    fun setEmissivity(context: Context, value: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putFloat(KEY_EMISSIVITY, value.coerceIn(0.01f, 1.0f)) }
    }
    
    /**
     * Get saved measurement distance in meters.
     */
    fun getDistance(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_DISTANCE, DEFAULT_DISTANCE)
    }
    
    /**
     * Save measurement distance.
     */
    fun setDistance(context: Context, meters: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putFloat(KEY_DISTANCE, meters.coerceAtLeast(0f)) }
    }
    
    /**
     * Get saved humidity percentage (0-100).
     */
    fun getHumidity(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_HUMIDITY, DEFAULT_HUMIDITY)
    }
    
    /**
     * Save humidity percentage.
     */
    fun setHumidity(context: Context, percent: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putFloat(KEY_HUMIDITY, percent.coerceIn(0f, 100f)) }
    }
    
    /**
     * Get saved reflected temperature in Celsius.
     */
    fun getReflectTemperature(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_REFLECT_TEMP, DEFAULT_REFLECT_TEMP)
    }
    
    /**
     * Save reflected temperature.
     */
    fun setReflectTemperature(context: Context, celsius: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putFloat(KEY_REFLECT_TEMP, celsius) }
    }

    // ==================== Device Info Cache ====================
    
    /**
     * Save device info for offline access.
     */
    fun saveDeviceInfo(context: Context, deviceInfo: DeviceInfo) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_DEVICE_NAME, deviceInfo.deviceName)
            putString(KEY_CAMERA_NAME, deviceInfo.cameraName)
            putInt(KEY_VIDEO_WIDTH, deviceInfo.videoWidth)
            putInt(KEY_VIDEO_HEIGHT, deviceInfo.videoHeight)
            putString(KEY_PROJECT_CODE, deviceInfo.projectCode)
            putString(KEY_RESERVATION_CODE, deviceInfo.reservationCode)
        }
    }
    
    /**
     * Get cached device info (maybe null if never connected).
     */
    fun getCachedDeviceInfo(context: Context): DeviceInfo? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val deviceName = prefs.getString(KEY_DEVICE_NAME, null) ?: return null
        
        return DeviceInfo(
            deviceName = deviceName,
            cameraName = prefs.getString(KEY_CAMERA_NAME, "") ?: "",
            videoWidth = prefs.getInt(KEY_VIDEO_WIDTH, 256),
            videoHeight = prefs.getInt(KEY_VIDEO_HEIGHT, 192),
            videoFps = 25,
            measureGear = 0,
            cameraLens = "",
            measureRange = "",
            projectCode = prefs.getString(KEY_PROJECT_CODE, "") ?: "",
            reservationCode = prefs.getString(KEY_RESERVATION_CODE, "") ?: ""
        )
    }

    /**
     * Check if this is the first run of the app.
     */
    fun isFirstRun(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_FIRST_RUN, true)
    }

    /**
     * Mark the first run guide as completed.
     */
    fun setFirstRunCompleted(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_FIRST_RUN, false) }
    }

    /**
     * Get the last version code that was run.
     */
    fun getLastVersionCode(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_LAST_VERSION_CODE, -1)
    }

    /**
     * Save the current version code.
     */
    fun setLastVersionCode(context: Context, versionCode: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putInt(KEY_LAST_VERSION_CODE, versionCode) }
    }

    // ==================== Crosshair Settings ====================

    fun isCrosshairEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_CROSSHAIR_ENABLED, false)
    }

    fun setCrosshairEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_CROSSHAIR_ENABLED, enabled) }
    }

    fun getCrosshairStyle(context: Context): CrosshairStyle {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getInt(KEY_CROSSHAIR_STYLE, CrosshairStyle.SIMPLE.id)
        return CrosshairStyle.fromId(id)
    }

    fun setCrosshairStyle(context: Context, style: CrosshairStyle) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putInt(KEY_CROSSHAIR_STYLE, style.id) }
    }

    fun isDeviceReticleEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DEVICE_RETICLE_ENABLED, false)
    }

    fun setDeviceReticleEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_DEVICE_RETICLE_ENABLED, enabled) }
    }

    // ==================== Hunting Assistant Settings ====================

    fun isHuntingAssistantEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HUNTING_ASSISTANT_HOME_ENABLED, DEFAULT_HUNTING_ASSISTANT_ENABLED)
    }

    fun setHuntingAssistantEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_HUNTING_ASSISTANT_HOME_ENABLED, enabled) }
    }

    fun getHuntingAssistantCountry(context: Context): HuntingAssistantCountry {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val code = prefs.getString(KEY_HUNTING_COUNTRY, HuntingAssistantCountry.GERMANY.code)
        return HuntingAssistantCountry.fromCode(code)
    }

    fun setHuntingAssistantCountry(context: Context, country: HuntingAssistantCountry) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_HUNTING_COUNTRY, country.code) }
    }

    // ==================== Appearance ====================

    fun getNightMode(context: Context): NightMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return NightMode.fromKey(prefs.getString(KEY_NIGHT_MODE, null))
    }

    fun setNightMode(context: Context, mode: NightMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putString(KEY_NIGHT_MODE, mode.key) }
    }

    /** Blurred copy of the stream behind the letterboxed video. On by default. */
    fun isAmbientBackdropEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AMBIENT_BACKDROP, true)
    }

    fun setAmbientBackdropEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit { putBoolean(KEY_AMBIENT_BACKDROP, enabled) }
    }

    /**
     * Approximate position used only to compute sunrise/sunset for the automatic red-light
     * mode. Stored rounded to two decimals (~1 km).
     */
    fun getSunLocation(context: Context): Pair<Double, Double>? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_SUN_LAT) || !prefs.contains(KEY_SUN_LON)) return null
        fun twoDecimals(value: Float) = Math.round(value.toDouble() * 100) / 100.0
        return twoDecimals(prefs.getFloat(KEY_SUN_LAT, 0f)) to twoDecimals(prefs.getFloat(KEY_SUN_LON, 0f))
    }

    fun setSunLocation(context: Context, latitude: Double, longitude: Double) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putFloat(KEY_SUN_LAT, (Math.round(latitude * 100) / 100.0).toFloat())
            putFloat(KEY_SUN_LON, (Math.round(longitude * 100) / 100.0).toFloat())
        }
    }

    // ==================== Support ====================

    /** True after at least one tip. Unlocks nothing; only changes the thank-you text. */
    fun isSupporter(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SUPPORTER, false)

    fun setSupporter(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putBoolean(KEY_SUPPORTER, true) }
    }

    /** Counts streams that reached LIVE; used to show the support hint once after real use. */
    fun incrementLiveSessions(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_LIVE_SESSIONS, 0) + 1
        prefs.edit { putInt(KEY_LIVE_SESSIONS, count) }
        return count
    }

    fun isSupportHintDismissed(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean(KEY_SUPPORT_HINT_DISMISSED, false)

    fun setSupportHintDismissed(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putBoolean(KEY_SUPPORT_HINT_DISMISSED, true) }
    }
}
