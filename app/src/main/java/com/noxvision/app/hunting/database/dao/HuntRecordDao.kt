package com.noxvision.app.hunting.database.dao

import androidx.room.*
import com.noxvision.app.hunting.database.entities.HuntRecord
import kotlinx.coroutines.flow.Flow
import kotlin.jvm.JvmSuppressWildcards

@JvmSuppressWildcards
@Dao
interface HuntRecordDao {
    @Query("SELECT * FROM hunt_records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<HuntRecord>>

    @Query("SELECT * FROM hunt_records WHERE id = :id")
    suspend fun getRecordById(id: Long): HuntRecord?

    @Query("SELECT * FROM hunt_records WHERE wildlifeType = :type ORDER BY timestamp DESC")
    fun getRecordsByType(type: String): Flow<List<HuntRecord>>

    @Query("SELECT * FROM hunt_records WHERE bundesland = :bundesland ORDER BY timestamp DESC")
    fun getRecordsByBundesland(bundesland: String): Flow<List<HuntRecord>>

    @Query("SELECT * FROM hunt_records WHERE timestamp BETWEEN :startTime AND :endTime ORDER BY timestamp DESC")
    fun getRecordsByDateRange(startTime: Long, endTime: Long): Flow<List<HuntRecord>>

    @Query("SELECT wildlifeType, COUNT(*) as count FROM hunt_records GROUP BY wildlifeType")
    suspend fun getStatsByWildlifeType(): List<WildlifeTypeCount>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: HuntRecord): Long

    @Update
    suspend fun update(record: HuntRecord): Int

    @Delete
    suspend fun delete(record: HuntRecord): Int

    @Query("DELETE FROM hunt_records WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("SELECT caliber FROM hunt_records WHERE caliber IS NOT NULL AND caliber != '' ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestCaliber(): String?

    @Query("SELECT COUNT(*) FROM hunt_records")
    suspend fun getCount(): Int
}

data class WildlifeTypeCount(
    val wildlifeType: String,
    val count: Int
)
