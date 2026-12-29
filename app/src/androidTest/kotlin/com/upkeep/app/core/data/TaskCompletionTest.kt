package com.upkeep.app.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upkeep.app.core.database.UpkeepDatabase
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.TaskEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Completion and Undo against real SQLite: the ServiceLog and the moved due date must land
 * together, and Undo must reverse both.
 */
@RunWith(AndroidJUnit4::class)
class TaskCompletionTest {

    private lateinit var database: UpkeepDatabase
    private lateinit var repository: TaskRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            UpkeepDatabase::class.java,
        ).build()
        repository = TaskRepository(database, database.taskDao(), database.serviceLogDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun insertTask(nextDueDate: LocalDate, fixed: Boolean = false): Long {
        val itemId = database.itemDao().insert(ItemEntity(name = "Fridge"))
        return database.taskDao().insert(
            TaskEntity(
                itemId = itemId,
                title = "Replace filter",
                intervalValue = 1,
                nextDueDate = nextDueDate,
                anchorDate = if (fixed) nextDueDate else null,
                fixedSchedule = fixed,
            ),
        )
    }

    @Test
    fun completingATaskWritesTheLogAndMovesTheDueDate() = runBlocking {
        val completedOn = LocalDate.of(2025, 1, 31)
        val taskId = insertTask(nextDueDate = completedOn)

        val completion = repository.completeTask(
            taskId = taskId,
            completedOn = completedOn,
            costMinor = 12_50,
        )

        assertNotNull(completion)
        assertEquals(LocalDate.of(2025, 2, 28), completion?.nextDueDate)

        val task = database.taskDao().getById(taskId)
        assertEquals(LocalDate.of(2025, 2, 28), task?.nextDueDate)

        val logs = database.serviceLogDao().observeForTask(taskId).first()
        assertEquals(1, logs.size)
        assertEquals(completedOn, logs.first().dateDone)
        assertEquals(12_50L, logs.first().costMinor)
    }

    @Test
    fun undoRemovesTheLogAndRestoresThePreviousDueDate() = runBlocking {
        val completedOn = LocalDate.of(2025, 1, 31)
        val taskId = insertTask(nextDueDate = completedOn)

        val completion = repository.completeTask(taskId = taskId, completedOn = completedOn)
        assertNotNull(completion)

        repository.undoCompletion(completion!!)

        val task = database.taskDao().getById(taskId)
        assertEquals(completedOn, task?.nextDueDate)
        assertTrue(database.serviceLogDao().observeForTask(taskId).first().isEmpty())
    }

    @Test
    fun undoTwiceIsHarmless() = runBlocking {
        val completedOn = LocalDate.of(2026, 3, 1)
        val taskId = insertTask(nextDueDate = completedOn)
        val completion = repository.completeTask(taskId, completedOn)!!

        repository.undoCompletion(completion)
        repository.undoCompletion(completion)

        val task = database.taskDao().getById(taskId)
        assertEquals(completedOn, task?.nextDueDate)
        assertTrue(database.serviceLogDao().observeForTask(taskId).first().isEmpty())
    }

    @Test
    fun totalSpentSumsEveryLogForTheItem() = runBlocking {
        val taskId = insertTask(nextDueDate = LocalDate.of(2026, 1, 1))
        val itemId = database.taskDao().getById(taskId)!!.itemId!!

        repository.completeTask(taskId, LocalDate.of(2026, 1, 1), costMinor = 2_000)
        repository.completeTask(taskId, LocalDate.of(2026, 2, 1), costMinor = 500)

        assertEquals(2_500L, database.serviceLogDao().observeTotalCostForItem(itemId).first())
    }

    @Test
    fun completingAMissingTaskChangesNothing() = runBlocking {
        val completion = repository.completeTask(taskId = 999L, completedOn = LocalDate.now())

        assertEquals(null, completion)
        assertTrue(database.serviceLogDao().observeAll().first().isEmpty())
    }
}
