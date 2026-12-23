package com.noxvision.app.hunting.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineAreaTest {

    @Test
    fun tileNumbersMatchTheStandardScheme() {
        // Reference value of the OpenStreetMap wiki formula for Berlin, zoom 10.
        assertEquals(550, OfflineArea.tileX(13.4, 10))
        assertEquals(335, OfflineArea.tileY(52.52, 10))
    }

    @Test
    fun aHuntingGroundIsSavedInDetailAndWithinTheLimit() {
        // About 4 x 4 km
        val area = OfflineArea.plan(north = 49.47, south = 49.43, west = 11.05, east = 11.11)
        assertNotNull(area)
        assertEquals(OfflineArea.MAX_ZOOM, area!!.maxZoom)
        assertTrue(area.tileCount <= OfflineArea.MAX_TILES)
        val tiles = area.tiles().toList()
        assertEquals(area.tileCount, tiles.size)
        assertEquals(tiles.size, tiles.toSet().size)
    }

    @Test
    fun aWholeStateIsRefused() {
        assertNull(OfflineArea.plan(north = 50.5, south = 47.3, west = 9.0, east = 13.8))
    }

    @Test
    fun anEmptyOrInvertedViewIsRefused() {
        assertNull(OfflineArea.plan(north = 49.0, south = 49.0, west = 11.0, east = 11.1))
        assertNull(OfflineArea.plan(north = 49.1, south = 49.0, west = 179.0, east = -179.0))
    }
}
