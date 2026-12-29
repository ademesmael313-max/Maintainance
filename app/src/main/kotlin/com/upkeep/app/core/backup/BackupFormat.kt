package com.upkeep.app.core.backup

import kotlinx.serialization.Serializable

/** The envelope every backup must carry, so a stranger's ZIP is rejected by name as well as by shape. */
const val BACKUP_FORMAT = "upkeep-backup"

/**
 * Version 1: everything in the app except the entitlement.
 *
 * A backup is a data file, not a licence. The unlock lives in DataStore, tied to a Google
 * account; it is deliberately absent here so that a ZIP cannot be edited into a purchase.
 */
const val BACKUP_VERSION = 1

@Serializable
data class BackupFile(
    val format: String = BACKUP_FORMAT,
    val version: Int = BACKUP_VERSION,
    val createdAt: String = "",
    val rooms: List<BackupRoom> = emptyList(),
    val items: List<BackupItem> = emptyList(),
    val tasks: List<BackupTask> = emptyList(),
    val logs: List<BackupLog> = emptyList(),
    val documents: List<BackupDocumentRecord> = emptyList(),
)

@Serializable
data class BackupRoom(
    val id: Long,
    val name: String,
    val icon: String = "OTHER",
    val order: Int = 0,
)

@Serializable
data class BackupItem(
    val id: Long,
    val name: String,
    val category: String = "OTHER",
    val roomId: Long? = null,
    val brand: String? = null,
    val model: String? = null,
    val serialNumber: String? = null,
    val purchaseDate: String? = null,
    val priceMinor: Long? = null,
    val currencyCode: String? = null,
    val store: String? = null,
    val warrantyEndDate: String? = null,
    /** Media key such as `photos/photo-<uuid>.jpg`, or null. */
    val photo: String? = null,
    val notes: String? = null,
    val technicianContact: String? = null,
)

@Serializable
data class BackupTask(
    val id: Long,
    val itemId: Long? = null,
    val title: String,
    val intervalValue: Int = 3,
    val intervalUnit: String = "MONTHS",
    val nextDueDate: String,
    val anchorDate: String? = null,
    val reminderLeadDays: Int = 3,
    val estimatedCostMinor: Long? = null,
    val currencyCode: String? = null,
    val partSize: String? = null,
    val fixedSchedule: Boolean = false,
)

@Serializable
data class BackupLog(
    val id: Long,
    val taskId: Long,
    val dateDone: String,
    val costMinor: Long? = null,
    val currencyCode: String? = null,
    val performedBy: String? = null,
    val note: String? = null,
    val photo: String? = null,
)

@Serializable
data class BackupDocumentRecord(
    val id: Long,
    val itemId: Long,
    val type: String = "RECEIPT",
    val file: String,
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0,
    val pageCount: Int = 1,
    val source: String = "FILE",
    val thumbnail: String? = null,
    val storeName: String? = null,
    val documentDate: String? = null,
    val totalMinor: Long? = null,
    val currencyCode: String? = null,
    val recognizedText: String? = null,
    val addedAt: String = "",
)

/** Why a ZIP was refused. Each maps to a sentence the user can act on. */
enum class BackupRejectReason {
    /** Not a ZIP we wrote, or the ZIP has no `backup.json`. */
    NOT_A_BACKUP,

    /** Written by a newer version of Upkeep than this one understands. */
    NEWER_VERSION,

    /** The envelope names a file that is not in the ZIP, or a row that points nowhere. */
    DAMAGED,

    /** Bigger than any real library: refused before anything is unpacked into memory. */
    TOO_LARGE,
}

sealed interface BackupCheck {
    data object Ok : BackupCheck
    data class Rejected(val reason: BackupRejectReason) : BackupCheck
}

/**
 * Everything that can be decided before a single row or file is touched.
 *
 * The restore path runs this first and only then writes. That is the whole mechanism behind
 * "a damaged ZIP is rejected without touching existing data": the decision is made in memory,
 * on the parsed envelope, and a rejection simply returns while every byte of the library is
 * still where it was.
 */
object BackupValidator {

    /**
     * A media key is a relative path inside the ZIP this app wrote: a known directory and one
     * flat file name. No `..`, no absolute path, nothing that could escape the app's own
     * private directories when a key is turned back into a file.
     */
    private val MEDIA_KEY = Regex("^(photos|documents|thumbnails)/[A-Za-z0-9._-]+$")

    fun check(file: BackupFile, mediaKeys: Set<String>): BackupCheck {
        if (file.format != BACKUP_FORMAT) return BackupCheck.Rejected(BackupRejectReason.NOT_A_BACKUP)
        if (file.version < 1 || file.version > BACKUP_VERSION) {
            return BackupCheck.Rejected(BackupRejectReason.NEWER_VERSION)
        }

        if (mediaKeys.any { key -> !MEDIA_KEY.matches(key) }) {
            return BackupCheck.Rejected(BackupRejectReason.DAMAGED)
        }

        val referenced = buildSet {
            file.items.mapNotNullTo(this) { item -> item.photo }
            file.logs.mapNotNullTo(this) { log -> log.photo }
            file.documents.forEach { document ->
                add(document.file)
                document.thumbnail?.let { thumbnail -> add(thumbnail) }
            }
        }
        if (!mediaKeys.containsAll(referenced)) {
            return BackupCheck.Rejected(BackupRejectReason.DAMAGED)
        }

        // A row whose parent is missing would be dropped silently by the restore: refuse instead,
        // so the user hears about it rather than quietly losing part of their history.
        val itemIds = file.items.mapTo(mutableSetOf()) { item -> item.id }
        if (file.tasks.any { task -> task.itemId != null && task.itemId !in itemIds }) {
            return BackupCheck.Rejected(BackupRejectReason.DAMAGED)
        }
        if (file.documents.any { document -> document.itemId !in itemIds }) {
            return BackupCheck.Rejected(BackupRejectReason.DAMAGED)
        }
        val taskIds = file.tasks.mapTo(mutableSetOf()) { task -> task.id }
        if (file.logs.any { log -> log.taskId !in taskIds }) {
            return BackupCheck.Rejected(BackupRejectReason.DAMAGED)
        }

        // A date that does not parse would silently become "today" during the restore, which is
        // the one kind of quiet corruption a backup must never introduce.
        val requiredDates = file.tasks.map { task -> task.nextDueDate } +
            file.logs.map { log -> log.dateDone }
        if (requiredDates.any { raw -> runCatching { java.time.LocalDate.parse(raw) }.isFailure }) {
            return BackupCheck.Rejected(BackupRejectReason.DAMAGED)
        }

        return BackupCheck.Ok
    }
}
