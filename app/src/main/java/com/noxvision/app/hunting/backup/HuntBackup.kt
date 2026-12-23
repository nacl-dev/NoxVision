package com.noxvision.app.hunting.backup

import android.content.Context
import androidx.core.net.toUri
import androidx.room.withTransaction
import com.noxvision.app.hunting.HuntPhotoStore
import com.noxvision.app.hunting.database.HuntingDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup of kill records with photos, stands, waypoints and tracks in one zip file: `backup.json`
 * first, then `photos/<n>`. Android's own backup is switched off for this app, so this file is the
 * only way to move the data to a new phone.
 */
class HuntBackup(private val context: Context, private val db: HuntingDatabase) {

    data class ExportResult(val records: Int, val stands: Int, val missingPhotos: Int)

    data class ImportResult(val records: Int, val stands: Int, val waypoints: Int, val skipped: Int)

    /** The file is no backup of this app, or was written by a newer version. */
    class UnreadableBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)

    suspend fun export(output: OutputStream): ExportResult = withContext(Dispatchers.IO) {
        val records = db.huntRecordDao().getAllRecords().first()
        val stands = db.huntingStandDao().getAllStands().first()

        // Photos are opened up front: the json must only name the ones that can be read.
        val photos = mutableListOf<Pair<String, String>>()
        var missing = 0
        val backupRecords = records.map { record ->
            val path = record.thermalImagePath
            val name = path?.let { if (canRead(it)) "$PHOTO_DIRECTORY${photos.size}" else null }
            if (name != null) photos += name to path else if (path != null) missing++
            BackupRecord.from(record, name)
        }
        val data = BackupData(
            formatVersion = FORMAT_VERSION,
            createdAt = System.currentTimeMillis(),
            records = backupRecords,
            stands = stands.map(BackupStand::from),
            waypoints = db.waypointDao().getAllWaypoints().first().map(BackupWaypoint::from),
            trackPoints = db.trackPointDao().getAll().first().map(BackupTrackPoint::from)
        )

        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(JSON_NAME))
            zip.write(json.encodeToString(BackupData.serializer(), data).toByteArray())
            zip.closeEntry()
            photos.forEach { (name, path) ->
                zip.putNextEntry(ZipEntry(name))
                open(path)?.use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        ExportResult(records.size, stands.size, missing)
    }

    /**
     * Adds the content of a backup to the existing data. Nothing is deleted or overwritten;
     * entries that already exist are skipped, so importing the same file twice is harmless.
     */
    suspend fun import(input: InputStream): ImportResult = withContext(Dispatchers.IO) {
        val photoFiles = mutableMapOf<String, String>()
        val used = mutableSetOf<String>()
        try {
            val data = readZip(input, photoFiles)
            db.withTransaction { insert(data, photoFiles, used) }
        } catch (e: Throwable) {
            used.clear()
            throw e
        } finally {
            // Photos of skipped entries, or all of them if the import failed.
            photoFiles.values.filterNot { it in used }.forEach { HuntPhotoStore.fileFor(context, it)?.delete() }
        }
    }

    private fun readZip(input: InputStream, photoFiles: MutableMap<String, String>): BackupData {
        var data: BackupData? = null
        ZipInputStream(input).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                when {
                    entry.name == JSON_NAME -> data = parse(LimitedInputStream(zip, MAX_JSON_BYTES).readBytes())
                    // Entry names are only used as keys, never as file names.
                    entry.name.startsWith(PHOTO_DIRECTORY) && !entry.isDirectory -> {
                        if (photoFiles.size >= MAX_PHOTOS) throw UnreadableBackupException("Too many photos")
                        photoFiles[entry.name] =
                            HuntPhotoStore.save(context, LimitedInputStream(zip, MAX_PHOTO_BYTES))
                    }
                }
            }
        }
        return data ?: throw UnreadableBackupException("No $JSON_NAME in file")
    }

    private fun parse(bytes: ByteArray): BackupData {
        val data = try {
            json.decodeFromString(BackupData.serializer(), bytes.decodeToString())
        } catch (e: SerializationException) {
            throw UnreadableBackupException("Invalid $JSON_NAME", e)
        }
        if (data.formatVersion > FORMAT_VERSION) {
            throw UnreadableBackupException("Format ${data.formatVersion} is newer than $FORMAT_VERSION")
        }
        return data
    }

    private suspend fun insert(
        data: BackupData,
        photoFiles: Map<String, String>,
        usedPhotos: MutableSet<String>
    ): ImportResult {
        var skipped = 0

        // Id in the file -> id in the database.
        val standIds = mutableMapOf<Long, Long>()
        val existingStands = db.huntingStandDao().getAllStands().first()
            .associateBy { listOf(it.name, it.latitude, it.longitude) }
        var stands = 0
        data.stands.forEach { stand ->
            val existing = existingStands[listOf(stand.name, stand.latitude, stand.longitude)]
            standIds[stand.id] = if (existing != null) {
                skipped++
                existing.id
            } else {
                stands++
                db.huntingStandDao().insert(stand.toEntity())
            }
        }

        val recordIds = mutableMapOf<Long, Long>()
        val existingRecords = db.huntRecordDao().getAllRecords().first()
            .associateBy { listOf(it.timestamp, it.wildlifeType, it.gender) }
        var records = 0
        data.records.forEach { record ->
            val existing = existingRecords[listOf(record.timestamp, record.wildlifeType, record.gender)]
            recordIds[record.id] = if (existing != null) {
                skipped++
                existing.id
            } else {
                records++
                val photo = record.photo?.let(photoFiles::get)?.also { usedPhotos += it }
                db.huntRecordDao().insert(record.toEntity(record.standId?.let(standIds::get), photo))
            }
        }

        val existingWaypoints = db.waypointDao().getAllWaypoints().first()
            .mapTo(mutableSetOf()) { Triple(it.timestamp, it.latitude, it.longitude) }
        var waypoints = 0
        data.waypoints.forEach { waypoint ->
            if (existingWaypoints.add(Triple(waypoint.timestamp, waypoint.latitude, waypoint.longitude))) {
                waypoints++
                db.waypointDao().insert(waypoint.toEntity(waypoint.huntRecordId?.let(recordIds::get)))
            } else {
                skipped++
            }
        }

        val existingTracks = db.trackPointDao().getAll().first().mapTo(mutableSetOf()) { it.trackId }
        data.trackPoints.filterNot { it.trackId in existingTracks }.forEach { point ->
            db.trackPointDao().insert(point.toEntity(point.huntRecordId?.let(recordIds::get)))
        }
        return ImportResult(records, stands, waypoints, skipped)
    }

    private fun canRead(path: String): Boolean = try {
        open(path)?.use { it.read() != -1 } ?: false
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        // Address of an older version whose permission is gone.
        false
    }

    private fun open(path: String): InputStream? {
        val own: File? = HuntPhotoStore.fileFor(context, path)
        return own?.inputStream() ?: context.contentResolver.openInputStream(path.toUri())
    }

    /** Stops a damaged or crafted file from filling the phone's storage. */
    private class LimitedInputStream(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
        override fun read(): Int = super.read().also { if (it >= 0) count(1) }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) count(it) }

        /** The zip stream stays open for the next entry. */
        override fun close() = Unit

        private fun count(bytes: Int) {
            remaining -= bytes
            if (remaining < 0) throw UnreadableBackupException("Entry too large")
        }
    }

    companion object {
        const val MIME_TYPE = "application/zip"
        internal const val FORMAT_VERSION = 1
        internal const val JSON_NAME = "backup.json"
        private const val PHOTO_DIRECTORY = "photos/"
        private const val MAX_JSON_BYTES = 50L * 1024 * 1024
        private const val MAX_PHOTO_BYTES = 50L * 1024 * 1024
        private const val MAX_PHOTOS = 5_000
        private val json = Json { ignoreUnknownKeys = true }
    }
}
