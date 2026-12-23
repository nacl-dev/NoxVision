package com.noxvision.app.hunting.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One position of a walked follow-up track (Nachsuche). */
@Entity(
    tableName = "track_points",
    foreignKeys = [
        ForeignKey(
            entity = HuntRecord::class,
            parentColumns = ["id"],
            childColumns = ["huntRecordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("huntRecordId"), Index("trackId")]
)
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Start time of the recording; the same for all points of one track. */
    val trackId: Long,
    val huntRecordId: Long?,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    /** Reported GPS accuracy in metres. */
    val accuracy: Float
)
