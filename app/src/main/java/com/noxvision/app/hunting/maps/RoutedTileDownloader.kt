package com.noxvision.app.hunting.maps

import android.content.Context
import android.graphics.drawable.Drawable
import com.noxvision.app.network.InternetAccess
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.IFilesystemCache
import org.osmdroid.tileprovider.modules.INetworkAvailablityCheck
import org.osmdroid.tileprovider.modules.MapTileDownloader
import org.osmdroid.tileprovider.modules.TileDownloader
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloads map tiles over mobile data while the app is bound to the camera hotspot (which has
 * no internet). Without that binding it behaves exactly like osmdroid's own downloader.
 */
class RoutedTileDownloader(private val context: Context) : TileDownloader() {

    override fun downloadTile(
        pMapTileIndex: Long,
        pRedirectCount: Int,
        pTargetUrl: String?,
        pFilesystemCache: IFilesystemCache?,
        pTileSource: OnlineTileSourceBase?
    ): Drawable? {
        val network = InternetAccess.internetNetwork(context)
        if (network == null || pTargetUrl == null || pTileSource == null) {
            return super.downloadTile(pMapTileIndex, pRedirectCount, pTargetUrl, pFilesystemCache, pTileSource)
        }
        if (pRedirectCount > MAX_REDIRECTS) return null
        val connection = network.openConnection(URL(pTargetUrl)) as HttpURLConnection
        return try {
            val config = Configuration.getInstance()
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty(config.userAgentHttpHeader, config.userAgentValue)
            config.additionalHttpRequestProperties.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val bytes = connection.inputStream.use { it.readBytes() }
                    val expires = computeExpirationTime(
                        connection.getHeaderField("Expires"),
                        connection.getHeaderField("Cache-Control"),
                        System.currentTimeMillis()
                    )
                    pFilesystemCache?.saveFile(pTileSource, pMapTileIndex, ByteArrayInputStream(bytes), expires)
                    pTileSource.getDrawable(ByteArrayInputStream(bytes))
                }
                301, 302, 303, 307, 308 -> connection.getHeaderField("Location")?.let { location ->
                    downloadTile(pMapTileIndex, pRedirectCount + 1, location, pFilesystemCache, pTileSource)
                }
                else -> {
                    android.util.Log.d(TAG, "Tile HTTP $code")
                    null
                }
            }
        } catch (e: IOException) {
            android.util.Log.d(TAG, "Tile download failed: ${e.message}")
            null
        } catch (e: Exception) {
            android.util.Log.w(TAG, "Tile decode failed", e)
            null
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "RoutedTileDownloader"
        const val MAX_REDIRECTS = 3
    }
}

/** osmdroid tile provider that downloads through [RoutedTileDownloader]. */
class RoutedTileProvider(context: Context, source: ITileSource) : MapTileProviderBasic(context, source) {

    override fun createDownloaderProvider(
        networkCheck: INetworkAvailablityCheck?,
        source: ITileSource?
    ): MapTileDownloader = super.createDownloaderProvider(networkCheck, source).also {
        // Called from the super constructor, before this class's own fields exist.
        appContext?.let { ctx -> it.setTileDownloader(RoutedTileDownloader(ctx)) }
    }

    companion object {
        @Volatile
        internal var appContext: Context? = null
    }
}
