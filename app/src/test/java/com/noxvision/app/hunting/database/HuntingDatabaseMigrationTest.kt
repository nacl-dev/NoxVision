package com.noxvision.app.hunting.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.noxvision.app.hunting.database.entities.HuntingStandType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * Creates a database exactly as schema v1 (from the exported `app/schemas/.../1.json`), fills it
 * with data, then opens it with the current Room version and all migrations. Room validates
 * the migrated schema against the current version on open; the test then checks that no data was lost.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HuntingDatabaseMigrationTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val dbName = "migration-test.db"

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun createVersion1() {
        val schema = Json.parseToJsonElement(
            File("schemas/com.noxvision.app.hunting.database.HuntingDatabase/1.json").readText()
        ).jsonObject["database"]!!.jsonObject

        val file = context.getDatabasePath(dbName).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            schema["entities"]!!.jsonArray.forEach { entity ->
                val e = entity.jsonObject
                val table = e["tableName"]!!.jsonPrimitive.content
                db.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                e["indices"]?.jsonArray?.forEach { index ->
                    db.execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }

            db.execSQL(
                "INSERT INTO hunt_records (id, timestamp, latitude, longitude, wildlifeType, gender, estimatedWeight, " +
                    "notes, thermalImagePath, moonPhase, weatherSnapshot, bundesland) " +
                    "VALUES (1, 1700000000000, 49.1, 10.2, 'Rehwild', 'Bock', 17, 'Blattschuss', NULL, 'Vollmond', NULL, 'Bayern')"
            )
            db.execSQL(
                "INSERT INTO hunting_stands (id, name, latitude, longitude, type, notes) " +
                    "VALUES (1, 'Eichenkanzel', 49.1, 10.2, 'KANZEL', NULL)"
            )
            db.version = 1
        }
    }

    @Test
    fun migratesFromVersion1WithoutLosingData() = runBlocking {
        createVersion1()

        val db = Room.databaseBuilder(context, HuntingDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val record = db.huntRecordDao().getRecordById(1)!!
            assertEquals("Rehwild", record.wildlifeType)
            assertEquals("Bock", record.gender)
            assertEquals(17, record.estimatedWeight)
            assertEquals("Blattschuss", record.notes)
            assertEquals(1700000000000L, record.timestamp)
            // New v2 fields start empty
            assertNull(record.standId)
            assertNull(record.caliber)
            assertFalse(record.trackingRequired)

            val stand = db.huntingStandDao().getAllStands().first().single()
            assertEquals("Eichenkanzel", stand.name)
            assertEquals(HuntingStandType.KANZEL, stand.type)
            assertEquals(0, stand.goodWindMask)

            // New v3 table exists and is empty
            assertEquals(0, db.trackPointDao().getAll().first().size)
        } finally {
            db.close()
        }
    }
}
