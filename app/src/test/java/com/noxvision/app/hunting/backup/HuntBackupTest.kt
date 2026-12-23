package com.noxvision.app.hunting.backup

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.room.Room
import com.noxvision.app.hunting.HuntPhotoStore
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.hunting.database.entities.HuntRecord
import com.noxvision.app.hunting.database.entities.HuntingStand
import com.noxvision.app.hunting.database.entities.HuntingStandType
import com.noxvision.app.hunting.database.entities.TrackPoint
import com.noxvision.app.hunting.database.entities.Waypoint
import com.noxvision.app.hunting.database.entities.WaypointType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HuntBackupTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private lateinit var oldPhone: HuntingDatabase
    private lateinit var newPhone: HuntingDatabase
    private val photo = ByteArray(5_000) { (it % 251).toByte() }

    private fun database() = Room.inMemoryDatabaseBuilder(context, HuntingDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @Before
    fun setUp() {
        oldPhone = database()
        newPhone = database()
    }

    @After
    fun tearDown() {
        oldPhone.close()
        newPhone.close()
        HuntPhotoStore.directory(context).deleteRecursively()
    }

    private fun record(timestamp: Long, photo: String? = null, standId: Long? = null) = HuntRecord(
        timestamp = timestamp, latitude = 49.1, longitude = 10.2, wildlifeType = "Rehwild", gender = "Bock",
        estimatedWeight = 17, notes = "Blattschuss; äöü \"Zitat\"", thermalImagePath = photo, moonPhase = "Vollmond",
        weatherSnapshot = null, bundesland = "Bayern", standId = standId, shotDistance = 80, caliber = ".308",
        gameTagNumber = "A1", trackingRequired = true
    )

    private fun photos(): List<File> = HuntPhotoStore.directory(context).listFiles().orEmpty().toList()

    private suspend fun fillOldPhone() {
        // Shifts the ids, so the import has to translate them.
        oldPhone.huntRecordDao().insert(record(1L)).also { oldPhone.huntRecordDao().deleteById(it) }
        val stand = oldPhone.huntingStandDao().insert(
            HuntingStand(name = "Eichenkanzel", latitude = 49.0, longitude = 10.0,
                type = HuntingStandType.KANZEL, notes = null, goodWindMask = 5)
        )
        val path = HuntPhotoStore.save(context, ByteArrayInputStream(photo))
        val hunt = oldPhone.huntRecordDao().insert(record(1_000L, path, stand))
        oldPhone.huntRecordDao().insert(record(2_000L))
        oldPhone.waypointDao().insert(
            Waypoint(huntRecordId = hunt, latitude = 49.2, longitude = 10.3, type = WaypointType.ANSCHUSS,
                timestamp = 1_100L, compassBearing = 12f, notes = null)
        )
        oldPhone.trackPointDao().insert(
            TrackPoint(trackId = 1_200L, huntRecordId = hunt, latitude = 49.2, longitude = 10.3,
                timestamp = 1_200L, accuracy = 4f)
        )
    }

    private suspend fun export(): ByteArray =
        ByteArrayOutputStream().also { HuntBackup(context, oldPhone).export(it) }.toByteArray()

    @Test
    fun movesEverythingToAnotherPhone() = runBlocking {
        fillOldPhone()
        val file = export()
        val result = HuntBackup(context, newPhone).import(ByteArrayInputStream(file))
        assertEquals(HuntBackup.ImportResult(records = 2, stands = 1, waypoints = 1, skipped = 0), result)

        val hunt = newPhone.huntRecordDao().getAllRecords().first().single { it.timestamp == 1_000L }
        val stand = newPhone.huntingStandDao().getAllStands().first().single()
        assertEquals(stand.id, hunt.standId)
        assertEquals(5, stand.goodWindMask)
        val original = oldPhone.huntRecordDao().getAllRecords().first().single { it.timestamp == 1_000L }
        assertEquals(
            original.copy(id = 0, standId = null, thermalImagePath = null),
            hunt.copy(id = 0, standId = null, thermalImagePath = null)
        )
        // A copy of its own, not the old phone's file.
        assertFalse(original.thermalImagePath == hunt.thermalImagePath)
        assertArrayEquals(photo, HuntPhotoStore.fileFor(context, hunt.thermalImagePath)!!.readBytes())

        assertEquals(hunt.id, newPhone.waypointDao().getAllWaypoints().first().single().huntRecordId)
        assertEquals(hunt.id, newPhone.trackPointDao().getAll().first().single().huntRecordId)
    }

    @Test
    fun importingTwiceAddsNothingAndLeavesNoPhotosBehind() = runBlocking {
        fillOldPhone()
        val file = export()
        val backup = HuntBackup(context, newPhone)
        backup.import(ByteArrayInputStream(file))
        val photosBefore = photos().size

        val second = backup.import(ByteArrayInputStream(file))
        assertEquals(HuntBackup.ImportResult(records = 0, stands = 0, waypoints = 0, skipped = 4), second)
        assertEquals(2, newPhone.huntRecordDao().getCount())
        assertEquals(1, newPhone.trackPointDao().getAll().first().size)
        assertEquals(photosBefore, photos().size)
    }

    @Test
    fun aLostPhotoDoesNotStopTheExport() = runBlocking {
        oldPhone.huntRecordDao().insert(record(1_000L, Uri.fromFile(File(context.filesDir, "gone.img")).toString()))
        val output = ByteArrayOutputStream()
        assertEquals(1, HuntBackup(context, oldPhone).export(output).missingPhotos)
        HuntBackup(context, newPhone).import(ByteArrayInputStream(output.toByteArray()))
        assertNull(newPhone.huntRecordDao().getAllRecords().first().single().thermalImagePath)
    }

    @Test
    fun foreignFilesChangeNothing() = runBlocking {
        val files = listOf(
            "not a zip".toByteArray(),
            zip("photos/../../evil" to "x"),
            zip(HuntBackup.JSON_NAME to "{\"formatVersion\":99,\"createdAt\":0}"),
            zip("photos/0" to "x", HuntBackup.JSON_NAME to "no json")
        )
        files.forEach { file ->
            try {
                HuntBackup(context, newPhone).import(ByteArrayInputStream(file))
                fail("Import should have failed")
            } catch (_: HuntBackup.UnreadableBackupException) {
            }
        }
        assertEquals(0, newPhone.huntRecordDao().getCount())
        assertTrue(photos().isEmpty())
    }

    @Test
    fun onlyFilesOfThePhotoStoreAreDeleted() = runBlocking {
        val other = File(context.filesDir, "other.img").apply { writeText("x") }
        HuntPhotoStore.delete(context, other.toUri().toString())
        HuntPhotoStore.delete(context, "content://media/1")
        HuntPhotoStore.delete(context, null)
        assertTrue(other.delete())

        val own = HuntPhotoStore.importPhoto(context, File(context.filesDir, "source.img").apply { writeBytes(photo) }.toUri())
        assertTrue(HuntPhotoStore.isOwn(context, own))
        HuntPhotoStore.delete(context, own)
        assertTrue(photos().isEmpty())
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()
}
