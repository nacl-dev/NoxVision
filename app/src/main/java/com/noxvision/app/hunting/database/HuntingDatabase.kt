package com.noxvision.app.hunting.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.noxvision.app.hunting.database.dao.HuntRecordDao
import com.noxvision.app.hunting.database.dao.HuntingStandDao
import com.noxvision.app.hunting.database.dao.TrackPointDao
import com.noxvision.app.hunting.database.dao.WaypointDao
import com.noxvision.app.hunting.database.dao.WeatherDao
import com.noxvision.app.hunting.database.entities.CachedWeather
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.database.entities.TrackPoint
import com.noxvision.app.hunting.database.entities.Waypoint
import com.noxvision.app.hunting.database.entities.WaypointType

class Converters {
    @TypeConverter
    fun fromWaypointType(value: WaypointType): String = value.name

    @TypeConverter
    fun toWaypointType(value: String): WaypointType = WaypointType.valueOf(value)

    @TypeConverter
    fun fromHuntingStandType(value: HuntingStandType): String = value.name

    @TypeConverter
    fun toHuntingStandType(value: String): HuntingStandType = HuntingStandType.valueOf(value)
}

@Database(
    entities = [
        HuntRecord::class,
        Waypoint::class,
        TrackPoint::class,
        HuntingStand::class,
        CachedWeather::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class HuntingDatabase : RoomDatabase() {
    abstract fun huntRecordDao(): HuntRecordDao
    abstract fun waypointDao(): WaypointDao
    abstract fun trackPointDao(): TrackPointDao
    abstract fun huntingStandDao(): HuntingStandDao
    abstract fun weatherDao(): WeatherDao

    companion object {
        @Volatile
        private var INSTANCE: HuntingDatabase? = null

        fun getDatabase(context: Context): HuntingDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HuntingDatabase::class.java,
                    "hunting_database"
                )
                    // No destructive fallback: a missing migration must fail in testing instead
                    // of silently deleting the user's shot log. Add a Migration for every
                    // version bump and test it against the exported schema in app/schemas/.
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

/**
 * v1 → v2: wind directions per stand, Streckenliste fields per kill, hourly forecast cache.
 * Only adds columns, so existing entries are kept unchanged.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE hunting_stands ADD COLUMN goodWindMask INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE hunt_records ADD COLUMN standId INTEGER")
        db.execSQL("ALTER TABLE hunt_records ADD COLUMN shotDistance INTEGER")
        db.execSQL("ALTER TABLE hunt_records ADD COLUMN caliber TEXT")
        db.execSQL("ALTER TABLE hunt_records ADD COLUMN gameTagNumber TEXT")
        db.execSQL("ALTER TABLE hunt_records ADD COLUMN trichinaSampleNumber TEXT")
        db.execSQL("ALTER TABLE hunt_records ADD COLUMN trackingRequired INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE cached_weather ADD COLUMN hourlyJson TEXT NOT NULL DEFAULT ''")
    }
}

/** v2 → v3: walked follow-up tracks in a new table; existing tables are unchanged. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `track_points` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`trackId` INTEGER NOT NULL, `huntRecordId` INTEGER, `latitude` REAL NOT NULL, " +
                "`longitude` REAL NOT NULL, `timestamp` INTEGER NOT NULL, `accuracy` REAL NOT NULL, " +
                "FOREIGN KEY(`huntRecordId`) REFERENCES `hunt_records`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_points_huntRecordId` ON `track_points` (`huntRecordId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_points_trackId` ON `track_points` (`trackId`)")
    }
}
