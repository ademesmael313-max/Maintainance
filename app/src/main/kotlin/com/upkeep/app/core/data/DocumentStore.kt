package com.upkeep.app.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.os.ParcelFileDescriptor
import com.upkeep.app.core.model.document.DocumentMeta
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The vault's files, kept in app-private storage with the path in the database.
 *
 * Everything here is IO and every entry point runs on [Dispatchers.IO]: copying a 40 MB PDF or
 * decoding a 12 megapixel photograph on the main thread is exactly how an app freezes. Copies
 * are bounded by [MAX_BYTES] so a hostile or accidental huge file cannot fill the disk, and a
 * copy that fails half way deletes its partial file rather than leaving a corpse.
 *
 * Thumbnails exist so the grid never decodes the original: a 512 px JPEG is enough for a card
 * and keeps a hundred receipts scrollable.
 */
@Singleton
class DocumentStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val documentsDir: File
        get() = File(context.filesDir, "documents")

    private val thumbnailsDir: File
        get() = File(context.filesDir, "thumbnails")

    /** A copy the app now owns. */
    data class CopiedDocument(
        val filePath: String,
        val mimeType: String,
        val sizeBytes: Long,
    )

    /** What a picked file claims to be, before anything is copied. */
    data class PickedFile(
        val mimeType: String,
        val sizeBytes: Long?,
        val displayName: String?,
    ) {
        val isTooLarge: Boolean get() = sizeBytes != null && sizeBytes > MAX_BYTES
    }

    /**
     * Asks the resolver what a picked file is, without copying it: the editor refuses an
     * unsupported type or an oversized file *before* writing anything to disk, which is cheaper
     * than discovering it half way through a 400 MB copy.
     */
    suspend fun inspect(uri: Uri, displayNameHint: String? = null): PickedFile? =
        withContext(Dispatchers.IO) {
            runCatching {
                val name = displayNameHint ?: queryDisplayName(uri)
                val resolverType = runCatching {
                    context.contentResolver.getType(uri)
                }.getOrNull()
                val mimeType = DocumentMeta.normaliseMimeType(resolverType, name)
                    ?: return@runCatching null
                PickedFile(
                    mimeType = mimeType,
                    sizeBytes = querySize(uri),
                    displayName = name,
                )
            }.getOrNull()
        }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    private fun querySize(uri: Uri): Long? {
        val fromColumns = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
                }
        }.getOrNull()
        if (fromColumns != null && fromColumns > 0L) return fromColumns
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                descriptor.length.takeIf { length -> length > 0L }
            }
        }.getOrNull()
    }

    /**
     * Copies [uri] into private storage. Returns null for an unsupported or unreadable file, or
     * one larger than [MAX_BYTES] — refusal, never a half-written file.
     */
    suspend fun copyFrom(
        uri: Uri,
        reportedMimeType: String? = null,
        displayName: String? = null,
    ): CopiedDocument? = withContext(Dispatchers.IO) {
        runCatching {
            val resolverType = reportedMimeType ?: runCatching {
                context.contentResolver.getType(uri)
            }.getOrNull()
            val mimeType = DocumentMeta.normaliseMimeType(resolverType, displayName)
                ?: return@runCatching null

            val directory = documentsDir
            if (!directory.exists() && !directory.mkdirs()) return@runCatching null

            val target = File(
                directory,
                "doc-${UUID.randomUUID()}.${DocumentMeta.extensionFor(mimeType)}",
            )
            var written = 0L
            var tooBig = false

            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@runCatching null
                input.use { source ->
                    target.outputStream().use { sink ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = source.read(buffer)
                            if (read <= 0) break
                            written += read
                            if (written > MAX_BYTES) {
                                tooBig = true
                                break
                            }
                            sink.write(buffer, 0, read)
                        }
                    }
                }
            } catch (error: Exception) {
                target.delete()
                return@runCatching null
            }

            if (tooBig || written <= 0L) {
                target.delete()
                return@runCatching null
            }

            CopiedDocument(
                filePath = target.absolutePath,
                mimeType = mimeType,
                sizeBytes = written,
            )
        }.getOrNull()
    }

    /**
     * Writes a small JPEG for the grid. Images are downsampled while decoding (never decoded at
     * full size), PDFs render their first page. Null when there is nothing to draw or the file
     * is beyond what this device can decode.
     */
    suspend fun createThumbnail(filePath: String, mimeType: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = File(filePath)
                if (!source.isFile) return@runCatching null

                val bitmap = if (DocumentMeta.isPdf(mimeType)) {
                    renderPage(source, pageIndex = 0, targetWidth = THUMBNAIL_WIDTH)
                } else {
                    decodeSampled(source, THUMBNAIL_WIDTH)
                } ?: return@runCatching null

                val directory = thumbnailsDir
                if (!directory.exists() && !directory.mkdirs()) {
                    bitmap.recycle()
                    return@runCatching null
                }
                val target = File(directory, "thumb-${UUID.randomUUID()}.jpg")
                val saved = try {
                    target.outputStream().use { output ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, output)
                    }
                } finally {
                    bitmap.recycle()
                }
                if (saved && target.length() > 0L) target.absolutePath else null
            }.getOrNull()
        }

    /** 1 for an image; the page count for a PDF; 1 when the file cannot be read. */
    suspend fun pageCount(filePath: String, mimeType: String): Int = withContext(Dispatchers.IO) {
        if (!DocumentMeta.isPdf(mimeType)) return@withContext 1
        runCatching {
            openPdf(File(filePath)) { renderer -> renderer.pageCount }
        }.getOrDefault(1)
    }

    /**
     * Renders one PDF page to a bitmap at [targetWidth], for the viewer and for text recognition.
     * Caller owns the bitmap. Rendered pages are the only large allocations in the viewer, so the
     * width is capped rather than trusting the page's own size.
     */
    suspend fun renderPage(filePath: String, pageIndex: Int, targetWidth: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching { renderPage(File(filePath), pageIndex, targetWidth) }.getOrNull()
        }

    private fun renderPage(source: File, pageIndex: Int, targetWidth: Int): Bitmap? =
        openPdf(source) { renderer ->
            if (pageIndex !in 0 until renderer.pageCount) return@openPdf null
            renderer.openPage(pageIndex).use { page ->
                if (page.width <= 0 || page.height <= 0) return@openPdf null
                val width = targetWidth.coerceAtLeast(1)
                val height = (page.height.toLong() * width / page.width)
                    .coerceAtLeast(1L)
                    .coerceAtMost(MAX_RENDER_HEIGHT.toLong())
                    .toInt()
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                // PDF pages render with transparent backgrounds; paper is white.
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }

    private fun <T> openPdf(source: File, block: (PdfRenderer) -> T): T? = runCatching {
        ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer -> block(renderer) }
        }
    }.getOrNull()

    private fun decodeSampled(source: File, targetWidth: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= targetWidth) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(source.absolutePath, options) ?: return@runCatching null
        val scale = targetWidth.toFloat() / decoded.width
        if (scale >= 1f) {
            decoded
        } else {
            val scaled = Bitmap.createScaledBitmap(
                decoded,
                targetWidth,
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            if (scaled !== decoded) decoded.recycle()
            scaled
        }
    }.getOrElse { error ->
        // A decoder that runs out of memory on a huge photo must not take the app with it.
        if (error is OutOfMemoryError) null else throw error
    }

    /** Best-effort unlink; a failure must never roll back a delete the user asked for. */
    suspend fun delete(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        runCatching { File(path).delete() }
        Unit
    }

    /**
     * Removes files in app-private document storage that no row refers to: what is left when a
     * process dies between copying a file and saving the row, or between deleting the row and
     * unlinking. Only ever touches the two directories this class owns.
     */
    suspend fun sweepOrphans(referenced: Set<String>): Int = withContext(Dispatchers.IO) {
        var removed = 0
        listOf(documentsDir, thumbnailsDir).forEach { directory ->
            val children = directory.listFiles() ?: return@forEach
            children.forEach { file ->
                if (file.isFile && file.absolutePath !in referenced) {
                    if (file.delete()) removed++
                }
            }
        }
        removed
    }

    companion object {
        /** 40 MB: comfortably more than a scanned multi-page receipt, far from a full disk. */
        const val MAX_BYTES: Long = 40L * 1024 * 1024

        private const val THUMBNAIL_WIDTH = 512
        private const val THUMBNAIL_QUALITY = 80

        /** A pathological page must not ask for a 20,000 px tall bitmap. */
        private const val MAX_RENDER_HEIGHT = 3000
    }
}
