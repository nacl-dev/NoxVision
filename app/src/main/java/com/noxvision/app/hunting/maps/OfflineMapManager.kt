package com.noxvision.app.hunting.maps

import android.content.Context
import com.noxvision.app.CameraSettings
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import java.io.File

class OfflineMapManager(context: Context) {

    private val appContext = context.applicationContext

    init {
        RoutedTileProvider.appContext = appContext
        // Initialize OSMDroid configuration
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = "NoxVision/${context.packageManager.getPackageInfo(context.packageName, 0).versionName}"

        // Saved areas must survive "clear cache" and low storage, so tiles are not in cacheDir.
        val tileCache = File(context.filesDir, "osmdroid/tiles")
        if (!tileCache.exists()) {
            tileCache.parentFile?.mkdirs()
            // Location up to 2.1.x; keep what is already there.
            val oldCache = File(context.cacheDir, "osmdroid/tiles")
            if (!oldCache.renameTo(tileCache)) tileCache.mkdirs()
        }
        Configuration.getInstance().osmdroidTileCache = tileCache
    }

    /** The map chosen by the user. */
    var source: MapSource = CameraSettings.getMapSource(appContext)
        private set

    fun selectSource(newSource: MapSource) {
        source = newSource
        CameraSettings.setMapSource(appContext, newSource)
    }

    fun getTileSource(): ITileSource = source.tileSource

    /** A MapView whose missing tiles load over mobile data even while the camera is connected. */
    fun createMapView(context: Context): MapView =
        MapView(context, RoutedTileProvider(appContext, getTileSource()))

    private val positionPrefs = appContext.getSharedPreferences("map_position", Context.MODE_PRIVATE)

    /** Center and zoom the map was left at, or null on first use. */
    fun lastPosition(): Pair<GeoPoint, Double>? {
        if (!positionPrefs.contains("lat")) return null
        val lat = positionPrefs.getFloat("lat", 0f).toDouble()
        val lon = positionPrefs.getFloat("lon", 0f).toDouble()
        val zoom = positionPrefs.getFloat("zoom", DEFAULT_ZOOM.toFloat()).toDouble()
        return GeoPoint(lat, lon) to zoom
    }

    fun savePosition(center: GeoPoint, zoom: Double) {
        positionPrefs.edit()
            .putFloat("lat", center.latitude.toFloat())
            .putFloat("lon", center.longitude.toFloat())
            .putFloat("zoom", zoom.toFloat())
            .apply()
    }

    fun getCacheSize(): Long {
        val cacheDir = Configuration.getInstance().osmdroidTileCache
        return cacheDir?.let { calculateDirSize(it) } ?: 0L
    }

    private fun calculateDirSize(dir: File): Long {
        var size = 0L
        dir.listFiles()?.forEach { file ->
            size += if (file.isDirectory) {
                calculateDirSize(file)
            } else {
                file.length()
            }
        }
        return size
    }

    fun formatCacheSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> "${bytes / (1024 * 1024)} MB"
        }
    }

    companion object {
        val DEFAULT_CENTER = GeoPoint(51.1657, 10.4515) // Center of Germany
        const val DEFAULT_ZOOM = 6.0
        /** Zoom when centering on the user: a few hundred metres around the stand. */
        const val USER_ZOOM = 16.0
        const val MIN_ZOOM = 4.0
        const val MAX_ZOOM = 19.0
    }
}
