package com.noxvision.app.hunting.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.noxvision.app.hunting.database.entities.TrackPoint
import kotlinx.coroutines.flow.Flow
import kotlin.jvm.JvmSuppressWildcards

@JvmSuppressWildcards
@Dao
interface TrackPointDao {
    @Query("SELECT * FROM track_points ORDER BY trackId DESC, timestamp ASC, id ASC")
    fun getAll(): Flow<List<TrackPoint>>

    @Insert
    suspend fun insert(point: TrackPoint): Long

    @Query("UPDATE track_points SET huntRecordId = :huntRecordId WHERE trackId = :trackId")
    suspend fun assignTrack(trackId: Long, huntRecordId: Long?): Int

    @Query("DELETE FROM track_points WHERE trackId = :trackId")
    suspend fun deleteTrack(trackId: Long): Int
}
