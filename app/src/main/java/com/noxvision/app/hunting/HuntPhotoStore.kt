package com.noxvision.app.hunting

import android.content.Context
import android.net.Uri
import androidx.core.net.toFile
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/**
 * Photos of kill records, kept in the app's private storage. A picked `content://` address stops
 * being readable once the app restarts, so the record stores the `file://` address of a copy.
 */
object HuntPhotoStore {
    private const val DIRECTORY = "hunt_photos"

    fun directory(context: Context): File = File(context.filesDir, DIRECTORY)

    /** Copies [source] into the store. Returns the address for the record, or null on failure. */
    suspend fun importPhoto(context: Context, source: Uri): String? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(source)?.use { save(context, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /** Writes [input] to a new file; an incomplete file is removed again. */
    @Throws(IOException::class)
    fun save(context: Context, input: InputStream): String {
        val directory = directory(context)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create $directory")
        val file = File(directory, "${UUID.randomUUID()}.img")
        try {
            val bytes = file.outputStream().use { input.copyTo(it) }
            if (bytes == 0L) throw IOException("Empty photo")
        } catch (e: IOException) {
            file.delete()
            throw e
        }
        return file.toUri().toString()
    }

    /** The stored file behind a record's photo address, or null if it is not one of ours. */
    fun fileFor(context: Context, path: String?): File? {
        val uri = path?.toUri()?.takeIf { it.scheme == "file" } ?: return null
        val file = uri.toFile().canonicalFile
        return file.takeIf { it.parentFile == directory(context).canonicalFile }
    }

    fun isOwn(context: Context, path: String?): Boolean = fileFor(context, path) != null

    /** Deletes the copy; does nothing for addresses outside the store. */
    suspend fun delete(context: Context, path: String?) {
        withContext(Dispatchers.IO) { fileFor(context, path)?.delete() }
    }
}
