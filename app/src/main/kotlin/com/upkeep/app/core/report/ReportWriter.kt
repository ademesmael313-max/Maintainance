package com.upkeep.app.core.report

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes a report into app-private storage and hands back a URI something else can read.
 *
 * A report is a snapshot, not a record: the app never reads it back, so it lives in
 * `files/reports/` and only the newest one is kept — generating a second report deletes the
 * first, and nothing accumulates in the app's storage because a user pressed Share twice. The
 * URI is a [FileProvider] grant, so the receiving app gets read access to that one file and to
 * nothing else in the app's private directories.
 */
@Singleton
class ReportWriter @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val reportsDir: File
        get() = File(context.filesDir, DIRECTORY)

    /** Renders and writes a report, replacing any earlier one. Returns the file. */
    suspend fun write(sections: List<ReportSection>): File = withContext(Dispatchers.IO) {
        val directory = reportsDir.apply { mkdirs() }
        // One report at a time: an older copy is stale the moment a new one exists.
        directory.listFiles()?.forEach { stale -> stale.delete() }

        val file = File(directory, "upkeep-handover-${LocalDate.now()}.pdf")
        file.writeBytes(HandoverPdf.render(sections))
        file
    }

    /** The shareable URI for a file this writer produced. */
    fun uriFor(file: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}$AUTHORITY_SUFFIX",
        file,
    )

    private companion object {
        const val DIRECTORY = "reports"
        const val AUTHORITY_SUFFIX = ".fileprovider"
    }
}
