package com.noxvision.app.hunting.maps

import androidx.annotation.StringRes
import com.noxvision.app.R
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.MapTileIndex
import java.util.Calendar

/** Map the user can choose, with the attribution its licence requires on the map. */
enum class MapSource(
    @param:StringRes val labelRes: Int,
    /** Areas may be saved in advance. Not allowed on OpenStreetMap's own tile servers. */
    val allowsOfflineAreas: Boolean
) {
    OPEN_STREET_MAP(R.string.map_source_osm, allowsOfflineAreas = false),

    /**
     * Official web map of the Federal Agency for Cartography and Geodesy (BKG): world to zoom 13,
     * Europe to 16, Germany and its borders to 18. Data licence dl-de/by-2-0.
     */
    TOP_PLUS_OPEN(R.string.map_source_bkg, allowsOfflineAreas = true);

    val tileSource: OnlineTileSourceBase
        get() = when (this) {
            OPEN_STREET_MAP -> TileSourceFactory.MAPNIK
            TOP_PLUS_OPEN -> TopPlusOpenTiles
        }

    /** Text parts of the attribution with the page each one links to (null = plain text). */
    fun attribution(): List<Pair<String, String?>> = when (this) {
        OPEN_STREET_MAP -> listOf(
            "© OpenStreetMap contributors" to "https://www.openstreetmap.org/copyright"
        )
        TOP_PLUS_OPEN -> listOf(
            "Kartendarstellung: © " to null,
            "BKG" to "https://www.bkg.bund.de",
            " (${Calendar.getInstance().get(Calendar.YEAR)}) " to null,
            "dl-de/by-2-0" to "https://www.govdata.de/dl-de/by-2-0",
            ", " to null,
            "Datenquellen" to
                "https://sgx.geodatenzentrum.de/web_public/gdz/datenquellen/datenquellen_topplusopen.html"
        )
    }
}

private object TopPlusOpenTiles : OnlineTileSourceBase(
    "TopPlusOpen", 0, 18, 256, ".png",
    arrayOf("https://sgx.geodatenzentrum.de/wmts_topplus_open/tile/1.0.0/web/default/WEBMERCATOR/"),
    "© BKG dl-de/by-2-0"
) {
    // WMTS order: row before column.
    override fun getTileURLString(pMapTileIndex: Long): String =
        baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" + MapTileIndex.getY(pMapTileIndex) + "/" +
            MapTileIndex.getX(pMapTileIndex) + mImageFilenameEnding
}
