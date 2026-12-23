package com.noxvision.app.hunting.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.osmdroid.util.MapTileIndex
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MapSourceTest {

    @Test
    fun bkgAddressHasRowBeforeColumn() {
        val url = MapSource.TOP_PLUS_OPEN.tileSource.getTileURLString(MapTileIndex.getTileIndex(10, 550, 335))
        assertEquals(
            "https://sgx.geodatenzentrum.de/wmts_topplus_open/tile/1.0.0/web/default/WEBMERCATOR/10/335/550.png",
            url
        )
    }

    @Test
    fun onlySourcesThatPermitItAllowSavingAreas() {
        assertFalse(MapSource.OPEN_STREET_MAP.allowsOfflineAreas)
        MapSource.entries.filter { it.allowsOfflineAreas }.forEach {
            assertTrue("$it", it.tileSource.tileSourcePolicy.acceptsBulkDownload())
        }
    }

    @Test
    fun everySourceNamesItsOrigin() {
        MapSource.entries.forEach { source ->
            assertTrue("$source", source.attribution().any { (text, url) -> text.isNotBlank() && url != null })
        }
    }
}
