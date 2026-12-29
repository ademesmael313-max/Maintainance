package com.upkeep.app.core.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {

    private fun item(id: Long = 1, photo: String? = "photos/a.jpg") = BackupItem(
        id = id,
        name = "Boiler",
        photo = photo,
    )

    private fun task(id: Long = 1, itemId: Long? = 1) = BackupTask(
        id = id,
        itemId = itemId,
        title = "Flush",
        nextDueDate = "2026-03-02",
    )

    private fun document(id: Long = 1, itemId: Long = 1) = BackupDocumentRecord(
        id = id,
        itemId = itemId,
        file = "documents/r.jpg",
    )

    private fun file(
        version: Int = BACKUP_VERSION,
        format: String = BACKUP_FORMAT,
        items: List<BackupItem> = listOf(item()),
        tasks: List<BackupTask> = listOf(task()),
        logs: List<BackupLog> = emptyList(),
        documents: List<BackupDocumentRecord> = emptyList(),
    ) = BackupFile(
        format = format,
        version = version,
        items = items,
        tasks = tasks,
        logs = logs,
        documents = documents,
    )

    private fun reason(check: BackupCheck): BackupRejectReason? =
        (check as? BackupCheck.Rejected)?.reason

    @Test
    fun `a complete backup passes`() {
        val check = BackupValidator.check(
            file(documents = listOf(document())),
            mediaKeys = setOf("photos/a.jpg", "documents/r.jpg"),
        )

        assertEquals(BackupCheck.Ok, check)
    }

    @Test
    fun `a foreign zip is refused by name`() {
        val check = BackupValidator.check(file(format = "someone-elses"), mediaKeys = setOf("photos/a.jpg"))

        assertEquals(BackupRejectReason.NOT_A_BACKUP, reason(check))
    }

    @Test
    fun `a newer version is refused rather than half-read`() {
        val check = BackupValidator.check(
            file(version = BACKUP_VERSION + 1),
            mediaKeys = setOf("photos/a.jpg"),
        )

        assertEquals(BackupRejectReason.NEWER_VERSION, reason(check))
    }

    @Test
    fun `a referenced image that is not in the zip is a damaged backup`() {
        val check = BackupValidator.check(file(), mediaKeys = emptySet())

        assertEquals(BackupRejectReason.DAMAGED, reason(check))
    }

    @Test
    fun `a dangling parent reference is refused`() {
        val check = BackupValidator.check(
            file(items = emptyList(), tasks = emptyList(), documents = listOf(document(itemId = 99))),
            mediaKeys = setOf("photos/a.jpg", "documents/r.jpg"),
        )

        assertEquals(BackupRejectReason.DAMAGED, reason(check))
    }

    @Test
    fun `a log that points at a missing task is refused`() {
        val check = BackupValidator.check(
            file(
                tasks = emptyList(),
                logs = listOf(
                    BackupLog(id = 1, taskId = 42, dateDone = "2026-03-02"),
                ),
            ),
            mediaKeys = setOf("photos/a.jpg"),
        )

        assertEquals(BackupRejectReason.DAMAGED, reason(check))
    }

    @Test
    fun `a standalone task with no thing is legitimate`() {
        val check = BackupValidator.check(
            file(tasks = listOf(task(itemId = null))),
            mediaKeys = setOf("photos/a.jpg"),
        )

        assertTrue(check == BackupCheck.Ok)
    }

    @Test
    fun `a media key that could escape the app's directories is refused`() {
        val check = BackupValidator.check(file(), mediaKeys = setOf("photos/../../secrets.db"))

        assertEquals(BackupRejectReason.DAMAGED, reason(check))
    }

    @Test
    fun `an unparseable due date is refused rather than read as today`() {
        val check = BackupValidator.check(
            file(tasks = listOf(task().copy(nextDueDate = "next tuesday"))),
            mediaKeys = setOf("photos/a.jpg"),
        )

        assertEquals(BackupRejectReason.DAMAGED, reason(check))
    }

    @Test
    fun `an item without a photo needs no media`() {
        val check = BackupValidator.check(
            file(items = listOf(item(photo = null)), tasks = emptyList()),
            mediaKeys = emptySet(),
        )

        assertEquals(BackupCheck.Ok, check)
    }
}
