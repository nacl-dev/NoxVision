package com.noxvision.app.hunting.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hunt_records")
data class HuntRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val latitude: Double?,
    val longitude: Double?,
    val wildlifeType: String,
    val gender: String?,
    val estimatedWeight: Int?,
    val notes: String?,
    val thermalImagePath: String?,
    val moonPhase: String?,
    val weatherSnapshot: String?,
    val bundesland: String?,
    // Added in schema v2: fields hunters need for the Streckenliste and game-meat records.
    /** Stand the shot was taken from, if recorded. */
    val standId: Long? = null,
    /** Shot distance in metres. */
    val shotDistance: Int? = null,
    /** Calibre and bullet, free text (e.g. ".308 Win, 10,7 g bleifrei"). */
    val caliber: String? = null,
    /** Tag / Wildursprungsschein number. */
    val gameTagNumber: String? = null,
    /** Trichinella sample number (Schwarzwild, Dachs). */
    val trichinaSampleNumber: String? = null,
    /** A follow-up search (Nachsuche) was needed. */
    @ColumnInfo(defaultValue = "0") val trackingRequired: Boolean = false
)

object WildlifeTypes {
    val REHWILD = listOf("Bock", "Ricke", "Kitz")
    val SCHWARZWILD = listOf("Keiler", "Bache", "Frischling", "Ueberlaeufer")
    val ROTWILD = listOf("Hirsch", "Tier", "Kalb")
    val DAMWILD = listOf("Hirsch", "Tier", "Kalb")
    val MUFFELWILD = listOf("Widder", "Schaf", "Lamm")
    val RAUBWILD = listOf("Fuchs", "Dachs", "Waschbaer", "Marderhund", "Marder")
    val NIEDERWILD = listOf("Hase", "Wildkaninchen")
    val FEDERWILD = listOf("Fasan", "Wildente", "Wildgans", "Taube", "Kraehe")

    val ALL_TYPES = mapOf(
        "Rehwild" to REHWILD,
        "Schwarzwild" to SCHWARZWILD,
        "Rotwild" to ROTWILD,
        "Damwild" to DAMWILD,
        "Muffelwild" to MUFFELWILD,
        "Raubwild" to RAUBWILD,
        "Niederwild" to NIEDERWILD,
        "Federwild" to FEDERWILD
    )

    fun getGendersForType(type: String): List<String> {
        return ALL_TYPES[type] ?: emptyList()
    }
}
