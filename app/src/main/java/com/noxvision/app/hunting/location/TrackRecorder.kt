package com.noxvision.app.hunting.location

import com.noxvision.app.hunting.database.entities.TrackPoint

/** Keeps the useful positions of a walked track and drops GPS noise. */
object TrackRecorder {
    /** Fixes worse than this jump around under trees more than they help. */
    const val MAX_ACCURACY_M = 30f
    const val MIN_DISTANCE_M = 5.0

    /** Whether a new fix belongs to the track that ends in [last] (null at the start). */
    fun shouldRecord(last: TrackPoint?, latitude: Double, longitude: Double, accuracy: Float): Boolean {
        if (accuracy > MAX_ACCURACY_M) return false
        last ?: return true
        val distance = HuntingLocationManager.calculateDistance(last.latitude, last.longitude, latitude, longitude)
        return distance >= MIN_DISTANCE_M
    }

    /** Walked distance in metres. */
    fun length(points: List<TrackPoint>): Double = points.zipWithNext { a, b ->
        HuntingLocationManager.calculateDistance(a.latitude, a.longitude, b.latitude, b.longitude)
    }.sum()
}
