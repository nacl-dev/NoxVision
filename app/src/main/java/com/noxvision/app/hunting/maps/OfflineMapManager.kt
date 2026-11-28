package com.noxvision.app.hunting.maps

import android.content.Context
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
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

        // Set tile cache location
        val tileCache = File(context.cacheDir, "osmdroid/tiles")
        if (!tileCache.exists()) {
            tileCache.mkdirs()
        }
        Configuration.getInstance().osmdroidTileCache = tileCache
    }

    fun getTileSource(): ITileSource = TileSourceFactory.MAPNIK

    /** A MapView whose missing tiles load over mobile data even while the camera is connected. */
    fun createMapView(context: Context): MapView =
        MapView(context, RoutedTileProvider(appContext, getTileSource()))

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
        const val MIN_ZOOM = 4.0
        const val MAX_ZOOM = 19.0
    }
}
