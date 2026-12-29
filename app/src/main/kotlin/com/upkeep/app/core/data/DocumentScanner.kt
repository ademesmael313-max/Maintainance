package com.upkeep.app.core.data

import android.app.Activity
import android.content.IntentSender
import android.content.Intent
import android.net.Uri
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

/**
 * The ML Kit Document Scanner, isolated in one place.
 *
 * It is the only part of the app that depends on Google Play services, so it is also the only
 * part that can be missing on a device: every call is wrapped, [isSupported] answers honestly,
 * and the editor always offers the photo picker and the file picker as well. Nothing else in the
 * app breaks when the scanner is uninstalled.
 *
 * The scanner runs on-device and returns content URIs in a temporary location — the app copies
 * them into its own storage immediately, so a cancelled or abandoned scan leaves nothing behind.
 */
object DocumentScanner {

    /** A page limit keeps a 60 page scan from becoming a 200 MB copy. */
    private const val PAGE_LIMIT = 10

    private fun options(): GmsDocumentScannerOptions =
        (GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(PAGE_LIMIT)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build())

    fun isSupported(): Boolean = runCatching {
        GmsDocumentScanning.getClient(options())
        true
    }.getOrDefault(false)

    /**
     * The intent sender the scanner's activity is launched with. Null when Play services has
     * aged out or the module is unavailable — the caller then shows the explain-why message.
     */
    fun startIntentSender(activity: Activity): IntentSender? = runCatching {
        GmsDocumentScanning.getClient(options())
            .getStartScanIntent(activity)
            .let { task -> com.google.android.gms.tasks.Tasks.await(task) }
    }.getOrNull()

    /** What the scanner produced: a PDF or the first page image, plus the page count. */
    data class ScanResult(val uri: Uri, val mimeType: String, val pageCount: Int)

    /** Reads the activity result back into something the editor can copy. */
    fun parseResult(resultCode: Int, data: Intent?): ScanResult? {
        if (resultCode != Activity.RESULT_OK || data == null) return null
        return runCatching {
            val result = GmsDocumentScanningResult.fromActivityResultIntent(data) ?: return null
            val pdf = result.pdf
            if (pdf != null) {
                ScanResult(pdf.uri, "application/pdf", pdf.pageCount)
            } else {
                val page = result.pages?.firstOrNull() ?: return null
                ScanResult(page.uri, "image/jpeg", result.pages.size)
            }
        }.getOrNull()
    }
}
