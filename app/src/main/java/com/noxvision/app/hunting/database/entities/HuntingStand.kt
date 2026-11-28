package com.noxvision.app.hunting.database.entities

import androidx.annotation.StringRes
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.noxvision.app.R

@Entity(tableName = "hunting_stands")
data class HuntingStand(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val type: HuntingStandType,
    val notes: String?,
    /**
     * Wind directions (where the wind comes from) at which this stand can be used without the
     * game getting the hunter's scent. Bitmask of [com.noxvision.app.hunting.WindSector]; 0 = not set.
     */
    @ColumnInfo(defaultValue = "0") val goodWindMask: Int = 0
)

enum class HuntingStandType(@param:StringRes val displayNameRes: Int) {
    HOCHSITZ(R.string.stand_hochsitz),
    KANZEL(R.string.stand_kanzel),
    DRUCKJAGD(R.string.stand_druckjagd),
    ANSITZ(R.string.stand_ansitz),
    CUSTOM(R.string.stand_custom)
}
