package com.noxvision.app.hunting.backup

import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.database.entities.TrackPoint
import com.noxvision.app.hunting.database.entities.Waypoint
import com.noxvision.app.hunting.database.entities.WaypointType
import kotlinx.serialization.Serializable

/**
 * Content of `backup.json`. Kept apart from the Room entities so that a changed database does not
 * change the file format; new fields need a default so that older backups stay readable.
 * Ids are only valid inside the file.
 */
@Serializable
data class BackupData(
    val formatVersion: Int,
    val createdAt: Long,
    val records: List<BackupRecord> = emptyList(),
    val stands: List<BackupStand> = emptyList(),
    val waypoints: List<BackupWaypoint> = emptyList(),
    val trackPoints: List<BackupTrackPoint> = emptyList()
)

@Serializable
data class BackupRecord(
    val id: Long,
    val timestamp: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val wildlifeType: String,
    val gender: String? = null,
    val estimatedWeight: Int? = null,
    val notes: String? = null,
    /** Name of the zip entry with the photo. */
    val photo: String? = null,
    val moonPhase: String? = null,
    val weatherSnapshot: String? = null,
    val bundesland: String? = null,
    val standId: Long? = null,
    val shotDistance: Int? = null,
    val caliber: String? = null,
    val gameTagNumber: String? = null,
    val trichinaSampleNumber: String? = null,
    val trackingRequired: Boolean = false
) {
    fun toEntity(standId: Long?, photoPath: String?) = HuntRecord(
        timestamp = timestamp, latitude = latitude, longitude = longitude,
        wildlifeType = wildlifeType, gender = gender, estimatedWeight = estimatedWeight, notes = notes,
        thermalImagePath = photoPath, moonPhase = moonPhase, weatherSnapshot = weatherSnapshot,
        bundesland = bundesland, standId = standId, shotDistance = shotDistance, caliber = caliber,
        gameTagNumber = gameTagNumber, trichinaSampleNumber = trichinaSampleNumber,
        trackingRequired = trackingRequired
    )

    companion object {
        fun from(r: HuntRecord, photo: String?) = BackupRecord(
            id = r.id, timestamp = r.timestamp, latitude = r.latitude, longitude = r.longitude,
            wildlifeType = r.wildlifeType, gender = r.gender, estimatedWeight = r.estimatedWeight,
            notes = r.notes, photo = photo, moonPhase = r.moonPhase, weatherSnapshot = r.weatherSnapshot,
            bundesland = r.bundesland, standId = r.standId, shotDistance = r.shotDistance, caliber = r.caliber,
            gameTagNumber = r.gameTagNumber, trichinaSampleNumber = r.trichinaSampleNumber,
            trackingRequired = r.trackingRequired
        )
    }
}

@Serializable
data class BackupStand(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val type: String,
    val notes: String? = null,
    val goodWindMask: Int = 0
) {
    fun toEntity() = HuntingStand(
        name = name, latitude = latitude, longitude = longitude,
        type = HuntingStandType.entries.find { it.name == type } ?: HuntingStandType.CUSTOM,
        notes = notes, goodWindMask = goodWindMask
    )

    companion object {
        fun from(s: HuntingStand) =
            BackupStand(s.id, s.name, s.latitude, s.longitude, s.type.name, s.notes, s.goodWindMask)
    }
}

@Serializable
data class BackupWaypoint(
    val huntRecordId: Long? = null,
    val latitude: Double,
    val longitude: Double,
    val type: String,
    val timestamp: Long,
    val compassBearing: Float? = null,
    val notes: String? = null
) {
    fun toEntity(huntRecordId: Long?) = Waypoint(
        huntRecordId = huntRecordId, latitude = latitude, longitude = longitude,
        type = WaypointType.entries.find { it.name == type } ?: WaypointType.CUSTOM,
        timestamp = timestamp, compassBearing = compassBearing, notes = notes
    )

    companion object {
        fun from(w: Waypoint) = BackupWaypoint(
            w.huntRecordId, w.latitude, w.longitude, w.type.name, w.timestamp, w.compassBearing, w.notes
        )
    }
}

@Serializable
data class BackupTrackPoint(
    val trackId: Long,
    val huntRecordId: Long? = null,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val accuracy: Float = 0f
) {
    fun toEntity(huntRecordId: Long?) = TrackPoint(
        trackId = trackId, huntRecordId = huntRecordId, latitude = latitude, longitude = longitude,
        timestamp = timestamp, accuracy = accuracy
    )

    companion object {
        fun from(p: TrackPoint) =
            BackupTrackPoint(p.trackId, p.huntRecordId, p.latitude, p.longitude, p.timestamp, p.accuracy)
    }
}
