package com.upkeep.app.core.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.upkeep.app.core.database.UpkeepDatabase
import com.upkeep.app.core.database.dao.DocumentDao
import com.upkeep.app.core.database.dao.ItemDao
import com.upkeep.app.core.database.dao.RoomDao
import com.upkeep.app.core.database.dao.ServiceLogDao
import com.upkeep.app.core.database.dao.TaskDao
import com.upkeep.app.core.database.entity.DocumentEntity
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.DocumentSource
import com.upkeep.app.core.model.DocumentType
import com.upkeep.app.core.model.IntervalUnit
import com.upkeep.app.core.model.ItemCategory
import com.upkeep.app.core.model.RoomIcon
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** What went into a backup file. */
data class BackupSummary(
    val items: Int,
    val tasks: Int,
    val documents: Int,
    val media: Int,
)

/** What a restore actually added. */
data class RestoreSummary(
    val items: Int,
    val tasks: Int,
    val logs: Int,
    val documents: Int,
    val media: Int,
)

sealed interface RestoreOutcome {
    data class Restored(val summary: RestoreSummary) : RestoreOutcome
    data class Rejected(val reason: BackupRejectReason) : RestoreOutcome
}

/**
 * A backup is one ZIP: `backup.json` plus the images it names.
 *
 * Two properties are worth the code they cost:
 *
 * 1. **Nothing is written until everything is verified.** The ZIP is read into memory, the
 *    envelope is parsed, and [BackupValidator] decides — references, versions, date shapes, key
 *    shapes — before the first row or file is touched. A damaged file therefore cannot leave a
 *    half-restored library behind; it returns while the old one is exactly as it was.
 * 2. **A restore adds, it never removes.** Rooms are matched by name and reused, everything else
 *    is inserted under fresh ids with its relationships remapped. Reinstalling gives an empty
 *    library, so the result is exactly the backup; restoring on top of a full one gives a copy,
 *    which is recoverable, instead of a merge that deleted something.
 *
 * Media files are written before the row transaction. If the transaction then fails, the files
 * that arrived are orphans, and the app's existing sweep (see `DocumentRepository.runMaintenance`)
 * deletes files no row refers to — the same path a crash between a copy and a save already takes.
 */
@Singleton
class BackupService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: UpkeepDatabase,
    private val roomDao: RoomDao,
    private val itemDao: ItemDao,
    private val taskDao: TaskDao,
    private val logDao: ServiceLogDao,
    private val documentDao: DocumentDao,
) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun export(target: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val rooms = roomDao.getAllOrdered()
        val items = itemDao.getAll()
        val tasks = taskDao.getAll()
        val logs = logDao.getAll()
        val documents = documentDao.getAll()

        val media = linkedMapOf<String, File>()

        fun mediaKey(path: String?, directory: String): String? {
            if (path.isNullOrBlank()) return null
            val name = File(path).name
            if (name.isBlank()) return null
            val key = "$directory/$name"
            media[key] = File(path)
            return key
        }

        val backup = BackupFile(
            createdAt = Instant.now().toString(),
            rooms = rooms.map { room ->
                BackupRoom(id = room.id, name = room.name, icon = room.icon.name, order = room.order)
            },
            items = items.map { item ->
                BackupItem(
                    id = item.id,
                    name = item.name,
                    category = item.category.name,
                    roomId = item.roomId,
                    brand = item.brand,
                    model = item.model,
                    serialNumber = item.serialNumber,
                    purchaseDate = item.purchaseDate?.toString(),
                    priceMinor = item.priceMinor,
                    currencyCode = item.currencyCode,
                    store = item.store,
                    warrantyEndDate = item.warrantyEndDate?.toString(),
                    photo = mediaKey(item.photoPath, PHOTOS),
                    notes = item.notes,
                    technicianContact = item.technicianContact,
                )
            },
            tasks = tasks.map { task ->
                BackupTask(
                    id = task.id,
                    itemId = task.itemId,
                    title = task.title,
                    intervalValue = task.intervalValue,
                    intervalUnit = task.intervalUnit.name,
                    nextDueDate = task.nextDueDate.toString(),
                    anchorDate = task.anchorDate?.toString(),
                    reminderLeadDays = task.reminderLeadDays,
                    estimatedCostMinor = task.estimatedCostMinor,
                    currencyCode = task.currencyCode,
                    partSize = task.partSize,
                    fixedSchedule = task.fixedSchedule,
                )
            },
            logs = logs.map { log ->
                BackupLog(
                    id = log.id,
                    taskId = log.taskId,
                    dateDone = log.dateDone.toString(),
                    costMinor = log.costMinor,
                    currencyCode = log.currencyCode,
                    performedBy = log.performedBy,
                    note = log.note,
                    photo = mediaKey(log.photoPath, PHOTOS),
                )
            },
            documents = documents.map { document ->
                BackupDocumentRecord(
                    id = document.id,
                    itemId = document.itemId,
                    type = document.type.name,
                    file = mediaKey(document.filePath, DOCUMENTS).orEmpty(),
                    mimeType = document.mimeType,
                    sizeBytes = document.sizeBytes,
                    pageCount = document.pageCount,
                    source = document.source.name,
                    thumbnail = mediaKey(document.thumbnailPath, THUMBNAILS),
                    storeName = document.storeName,
                    documentDate = document.documentDate?.toString(),
                    totalMinor = document.totalMinor,
                    currencyCode = document.currencyCode,
                    recognizedText = document.recognizedText,
                    addedAt = document.addedAt.toString(),
                )
            },
        )

        // A destination that cannot be opened is a failure, not an empty backup: saying
        // "0 things backed up" would be a lie the user could not act on.
        val output = context.contentResolver.openOutputStream(target)
            ?: error("The chosen file could not be opened for writing.")

        var written = 0
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            zip.putNextEntry(ZipEntry(ENTRY_JSON))
            zip.write(json.encodeToString(BackupFile.serializer(), backup).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            media.forEach { (key, file) ->
                if (!file.isFile) return@forEach
                zip.putNextEntry(ZipEntry("$MEDIA_PREFIX$key"))
                file.inputStream().use { source -> source.copyTo(zip) }
                zip.closeEntry()
                written++
            }
        }

        BackupSummary(
            items = backup.items.size,
            tasks = backup.tasks.size,
            documents = backup.documents.size,
            media = written,
        )
    }

    suspend fun restore(source: Uri): RestoreOutcome = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(source)
            ?: return@withContext RestoreOutcome.Rejected(BackupRejectReason.NOT_A_BACKUP)

        var envelope: String? = null
        val media = linkedMapOf<String, ByteArray>()
        var bytes = 0L

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val current = entry
                if (!current.isDirectory) {
                    when {
                        current.name == ENTRY_JSON -> {
                            val chunk = zip.readLimited(MAX_JSON_BYTES)
                                ?: return@withContext RestoreOutcome.Rejected(
                                    BackupRejectReason.TOO_LARGE,
                                )
                            envelope = chunk.toString(Charsets.UTF_8)
                        }

                        current.name.startsWith(MEDIA_PREFIX) -> {
                            val key = current.name.removePrefix(MEDIA_PREFIX)
                            val chunk = zip.readLimited(MAX_TOTAL_BYTES - bytes)
                                ?: return@withContext RestoreOutcome.Rejected(
                                    BackupRejectReason.TOO_LARGE,
                                )
                            bytes += chunk.size
                            if (media.size >= MAX_MEDIA_ENTRIES) {
                                return@withContext RestoreOutcome.Rejected(
                                    BackupRejectReason.TOO_LARGE,
                                )
                            }
                            media[key] = chunk
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val text = envelope ?: return@withContext RestoreOutcome.Rejected(
            BackupRejectReason.NOT_A_BACKUP,
        )
        val backup = runCatching {
            json.decodeFromString(BackupFile.serializer(), text)
        }.getOrNull() ?: return@withContext RestoreOutcome.Rejected(BackupRejectReason.DAMAGED)

        when (val check = BackupValidator.check(backup, media.keys)) {
            is BackupCheck.Rejected -> return@withContext RestoreOutcome.Rejected(check.reason)
            BackupCheck.Ok -> Unit
        }

        // Verified. Only now does anything on disk change.
        val absoluteByKey = media.mapValues { (key, content) ->
            val target = File(context.filesDir, key)
            target.parentFile?.mkdirs()
            target.writeBytes(content)
            target.absolutePath
        }

        val summary = database.withTransaction {
            val roomIds = mutableMapOf<Long, Long>()
            backup.rooms.forEach { room ->
                val existing = roomDao.findByName(room.name)
                val id = existing?.id ?: roomDao.insert(
                    RoomEntity(
                        name = room.name,
                        icon = room.icon.toRoomIcon(),
                        order = room.order,
                    ),
                )
                roomIds[room.id] = id
            }

            val itemIds = mutableMapOf<Long, Long>()
            backup.items.forEach { item ->
                val id = itemDao.insert(
                    ItemEntity(
                        name = item.name,
                        category = item.category.toItemCategory(),
                        roomId = item.roomId?.let { old -> roomIds[old] },
                        brand = item.brand,
                        model = item.model,
                        serialNumber = item.serialNumber,
                        purchaseDate = item.purchaseDate.toLocalDate(),
                        priceMinor = item.priceMinor,
                        currencyCode = item.currencyCode,
                        store = item.store,
                        warrantyEndDate = item.warrantyEndDate.toLocalDate(),
                        photoPath = item.photo?.let { key -> absoluteByKey[key] },
                        notes = item.notes,
                        technicianContact = item.technicianContact,
                    ),
                )
                itemIds[item.id] = id
            }

            val taskIds = mutableMapOf<Long, Long>()
            backup.tasks.forEach { task ->
                val id = taskDao.insert(
                    TaskEntity(
                        itemId = task.itemId?.let { old -> itemIds[old] },
                        title = task.title,
                        intervalValue = task.intervalValue,
                        intervalUnit = task.intervalUnit.toIntervalUnit(),
                        nextDueDate = LocalDate.parse(task.nextDueDate),
                        anchorDate = task.anchorDate.toLocalDate(),
                        reminderLeadDays = task.reminderLeadDays,
                        estimatedCostMinor = task.estimatedCostMinor,
                        currencyCode = task.currencyCode,
                        partSize = task.partSize,
                        fixedSchedule = task.fixedSchedule,
                    ),
                )
                taskIds[task.id] = id
            }

            var logs = 0
            backup.logs.forEach { log ->
                val taskId = taskIds[log.taskId] ?: return@forEach
                logDao.insert(
                    ServiceLogEntity(
                        taskId = taskId,
                        dateDone = LocalDate.parse(log.dateDone),
                        costMinor = log.costMinor,
                        currencyCode = log.currencyCode,
                        performedBy = log.performedBy,
                        note = log.note,
                        photoPath = log.photo?.let { key -> absoluteByKey[key] },
                    ),
                )
                logs++
            }

            var documents = 0
            backup.documents.forEach { document ->
                val itemId = itemIds[document.itemId] ?: return@forEach
                documentDao.insert(
                    DocumentEntity(
                        itemId = itemId,
                        type = document.type.toDocumentType(),
                        filePath = absoluteByKey[document.file].orEmpty(),
                        mimeType = document.mimeType,
                        sizeBytes = document.sizeBytes,
                        pageCount = document.pageCount,
                        source = document.source.toDocumentSource(),
                        thumbnailPath = document.thumbnail?.let { key -> absoluteByKey[key] },
                        storeName = document.storeName,
                        documentDate = document.documentDate.toLocalDate(),
                        totalMinor = document.totalMinor,
                        currencyCode = document.currencyCode,
                        recognizedText = document.recognizedText,
                        addedAt = document.addedAt.toLocalDate() ?: LocalDate.now(),
                    ),
                )
                documents++
            }

            RestoreSummary(
                items = itemIds.size,
                tasks = taskIds.size,
                logs = logs,
                documents = documents,
                media = absoluteByKey.size,
            )
        }

        RestoreOutcome.Restored(summary)
    }

    /** Reads one ZIP entry, refusing to buffer more than [limit] bytes. */
    private fun ZipInputStream.readLimited(limit: Long): ByteArray? {
        if (limit <= 0L) return null
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var read = 0L
        while (true) {
            val count = read(buffer)
            if (count <= 0) break
            read += count
            if (read > limit) return null
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun String?.toLocalDate(): LocalDate? = this?.let { raw ->
        runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    private fun String.toItemCategory(): ItemCategory =
        ItemCategory.entries.firstOrNull { it.name == this } ?: ItemCategory.OTHER

    private fun String.toRoomIcon(): RoomIcon =
        RoomIcon.entries.firstOrNull { it.name == this } ?: RoomIcon.OTHER

    private fun String.toIntervalUnit(): IntervalUnit =
        IntervalUnit.entries.firstOrNull { it.name == this } ?: IntervalUnit.MONTHS

    private fun String.toDocumentType(): DocumentType =
        DocumentType.entries.firstOrNull { it.name == this } ?: DocumentType.OTHER

    private fun String.toDocumentSource(): DocumentSource =
        DocumentSource.entries.firstOrNull { it.name == this } ?: DocumentSource.FILE

    private companion object {
        const val ENTRY_JSON = "backup.json"
        const val MEDIA_PREFIX = "media/"
        const val PHOTOS = "photos"
        const val DOCUMENTS = "documents"
        const val THUMBNAILS = "thumbnails"

        /** No real library has a 4 MB index; anything bigger is not our file. */
        const val MAX_JSON_BYTES = 4L * 1024 * 1024

        /** And no real library has 200 MB of media. Refused before it can fill the device. */
        const val MAX_TOTAL_BYTES = 200L * 1024 * 1024

        const val MAX_MEDIA_ENTRIES = 2_000
    }
}
