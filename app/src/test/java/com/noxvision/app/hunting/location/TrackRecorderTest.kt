package com.noxvision.app.hunting.location

import com.noxvision.app.hunting.database.entities.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackRecorderTest {

    private fun point(latitude: Double) = TrackPoint(
        trackId = 1, huntRecordId = null, latitude = latitude, longitude = 11.0, timestamp = 0, accuracy = 5f
    )

    @Test
    fun startsWithTheFirstAccurateFix() {
        assertFalse(TrackRecorder.shouldRecord(null, 49.0, 11.0, accuracy = 80f))
        assertTrue(TrackRecorder.shouldRecord(null, 49.0, 11.0, accuracy = 10f))
    }

    @Test
    fun ignoresStandingStill() {
        val last = point(49.0)
        assertFalse(TrackRecorder.shouldRecord(last, 49.00001, 11.0, accuracy = 5f)) // about 1 m
        assertTrue(TrackRecorder.shouldRecord(last, 49.0001, 11.0, accuracy = 5f)) // about 11 m
    }

    @Test
    fun lengthAddsUpAllParts() {
        assertEquals(0.0, TrackRecorder.length(listOf(point(49.0))), 0.0)
        // There and back again: 2 x 111 m
        val length = TrackRecorder.length(listOf(point(49.0), point(49.001), point(49.0)))
        assertEquals(222.4, length, 1.0)
    }
}
