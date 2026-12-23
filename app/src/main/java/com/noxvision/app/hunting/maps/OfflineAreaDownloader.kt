package com.noxvision.app.hunting.maps

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.osmdroid.tileprovider.modules.IFilesystemCache
import org.osmdroid.util.MapTileIndex

/** Saves all tiles of an [OfflineArea] into the map's tile cache, one after the other. */
class OfflineAreaDownloader(context: Context, private val cache: IFilesystemCache) {
    private val appContext = context.applicationContext

    data class Progress(val done: Int, val failed: Int, val total: Int) {
        val isFinished: Boolean get() = done == total
    }

    /**
     * Cancelling the collection stops the download; tiles already saved are kept. Stops early when
     * nothing at all can be loaded (no connection), with the remaining tiles counted as failed.
     */
    fun download(source: MapSource, area: OfflineArea): Flow<Progress> = flow {
        require(source.allowsOfflineAreas) { "$source does not allow saving areas" }
        val tileSource = source.tileSource
        val downloader = RoutedTileDownloader(appContext)
        val total = area.tileCount
        var done = 0
        var failed = 0
        var failedInARow = 0
        emit(Progress(0, 0, total))
        for (tile in area.tiles()) {
            val index = MapTileIndex.getTileIndex(tile.zoom, tile.x, tile.y)
            val saved = isFresh(cache.getExpirationTimestamp(tileSource, index)) ||
                downloader.downloadTile(index, cache, tileSource) != null
            done++
            if (saved) {
                failedInARow = 0
            } else {
                failed++
                failedInARow++
            }
            if (failedInARow >= GIVE_UP_AFTER) {
                emit(Progress(total, failed + total - done, total))
                return@flow
            }
            if (done % EMIT_EVERY == 0 || done == total) emit(Progress(done, failed, total))
        }
    }.flowOn(Dispatchers.IO)

    /** [expires] is null for a tile that is not cached. */
    private fun isFresh(expires: Long?): Boolean = expires != null && expires > System.currentTimeMillis()

    private companion object {
        const val GIVE_UP_AFTER = 10
        const val EMIT_EVERY = 5
    }
}
