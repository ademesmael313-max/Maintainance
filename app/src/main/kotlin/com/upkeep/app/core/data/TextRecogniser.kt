package com.upkeep.app.core.data

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.upkeep.app.core.model.document.DocumentMeta
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * On-device text recognition, so a word printed on a receipt can find it later.
 *
 * The bundled Latin recogniser is used: it ships inside the APK, needs no network, and reads
 * Latin-script text (English, French, German, Spanish, Italian, Portuguese, Dutch and friends).
 * It does **not** read handwriting, and it does not read other scripts — Amharic, Arabic,
 * Chinese, Japanese, Korean and Devanagari would each need their own recogniser model, so the
 * app says what it can read and keeps every field typeable by hand.
 *
 * Recognition never blocks the main thread and is bounded: a PDF is read up to
 * [MAX_PDF_PAGES] pages, and each page is rendered at a fixed width before being handed over.
 */
@Singleton
class TextRecogniser @Inject constructor(
    @ApplicationContext private val context: Context,
    private val documentStore: DocumentStore,
) {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /** The recognised text, or null when nothing legible was found. Never throws. */
    suspend fun recognise(filePath: String, mimeType: String): String? =
        withContext(Dispatchers.Default) {
            runCatching {
                val text = if (DocumentMeta.isPdf(mimeType)) {
                    recognisePdf(filePath)
                } else {
                    recogniseImage(filePath)
                }
                text?.trim()?.takeIf { value -> value.isNotEmpty() }
            }.getOrNull()
        }

    private suspend fun recogniseImage(filePath: String): String? {
        val file = File(filePath)
        if (!file.isFile) return null
        val image = runCatching {
            InputImage.fromFilePath(context, Uri.fromFile(file))
        }.getOrNull() ?: return null
        return extract(image)
    }

    private suspend fun recognisePdf(filePath: String): String? {
        val pages = documentStore.pageCount(filePath, DocumentMeta.PDF_MIME_TYPE)
            .coerceAtMost(MAX_PDF_PAGES)
        if (pages <= 0) return null

        val parts = mutableListOf<String>()
        for (page in 0 until pages) {
            val bitmap = documentStore.renderPage(filePath, page, PDF_PAGE_WIDTH) ?: continue
            try {
                extract(InputImage.fromBitmap(bitmap, 0))?.let { text ->
                    if (text.isNotBlank()) parts += text
                }
            } finally {
                bitmap.recycle()
            }
        }
        return parts.joinToString(separator = "\n").takeIf { value -> value.isNotBlank() }
    }

    private suspend fun extract(image: InputImage): String? = suspendCancellableCoroutine { continuation ->
        recognizer.process(image)
            .addOnSuccessListener { text ->
                if (continuation.isActive) continuation.resume(text.text)
            }
            .addOnFailureListener {
                // A photo the model cannot read is a normal outcome, not an error worth showing.
                if (continuation.isActive) continuation.resume(null)
            }
    }

    companion object {
        /** Long enough for a receipt's first pages, short enough to stay interactive. */
        const val MAX_PDF_PAGES = 3

        private const val PDF_PAGE_WIDTH = 1600
    }
}
