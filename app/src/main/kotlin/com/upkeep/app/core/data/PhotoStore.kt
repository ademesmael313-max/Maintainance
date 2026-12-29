package com.upkeep.app.core.data

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Photos live in app-private storage; the database only ever holds the path. Nothing here
 * touches shared storage, so no storage permission is needed and deleting a photo can never
 * delete the user's original.
 */
@Singleton
class PhotoStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val photosDir: File
        get() = File(context.filesDir, "photos")

    /** Copies a picked image into private storage and returns its path, or null on failure. */
    suspend fun saveFrom(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val directory = photosDir
            if (!directory.exists() && !directory.mkdirs()) return@runCatching null
            val target = File(directory, "photo-${UUID.randomUUID()}.jpg")
            val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            input.use { source ->
                target.outputStream().use { sink -> source.copyTo(sink) }
            }
            if (target.length() > 0L) target.absolutePath else null
        }.getOrNull()
    }

    /**
     * Deletes photos no row refers to — the ruin left by a crash between copying a file and
     * saving its row. Only ever touches the photos directory this class owns.
     */
    suspend fun sweepOrphans(referenced: Set<String>): Int = withContext(Dispatchers.IO) {
        var removed = 0
        val children = photosDir.listFiles() ?: return@withContext 0
        children.forEach { file ->
            if (file.isFile && file.absolutePath !in referenced && file.delete()) removed++
        }
        removed
    }

    /** Best-effort unlink. A failure here must never roll back a delete the user asked for. */
    suspend fun delete(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching { File(path).delete() }
        Unit
    }
}
