package com.upkeep.app.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upkeep.app.core.database.entity.ItemEntity
import com.upkeep.app.core.database.entity.RoomEntity
import com.upkeep.app.core.database.entity.TaskEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Smoke tests for the current schema in real SQLite: relations, cascades and projections.
 *
 * The Room projectors run here too, which is the only place that catches a query that does
 * not match a column. The 1 to 2 migration is additive and covered once exported schemas are
 * checked in (phase 6 runs migrations against real snapshots).
 */
@RunWith(AndroidJUnit4::class)
class UpkeepDatabaseTest {

    private lateinit var database: UpkeepDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            UpkeepDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun roomsProjectTheirItemCount() = runBlocking {
        val kitchenId = database.roomDao().insert(RoomEntity(name = "Kitchen", order = 0))
        database.roomDao().insert(RoomEntity(name = "Garage", order = 1))
        database.itemDao().insert(ItemEntity(name = "Fridge", roomId = kitchenId))
        database.itemDao().insert(ItemEntity(name = "Dishwasher", roomId = kitchenId))

        val rooms = database.roomDao().observeWithItemCounts().first()

        assertEquals(2, rooms.size)
        // Rooms are ordered by their sort_order, then by name.
        assertEquals("Kitchen", rooms[0].name)
        assertEquals(2, rooms[0].itemCount)
        assertEquals("Garage", rooms[1].name)
        assertEquals(0, rooms[1].itemCount)
    }

    @Test
    fun deletingARoomDetachesItsItemsInsteadOfDeletingThem() = runBlocking {
        val roomId = database.roomDao().insert(RoomEntity(name = "Laundry"))
        val itemId = database.itemDao().insert(ItemEntity(name = "Dryer", roomId = roomId))

        database.roomDao().deleteById(roomId)

        val item = database.itemDao().getById(itemId)
        assertTrue(item != null)
        assertNull(item?.roomId)
    }

    @Test
    fun deletingAnItemCascadesToItsTasks() = runBlocking {
        val roomId = database.roomDao().insert(RoomEntity(name = "Kitchen"))
        val itemId = database.itemDao().insert(ItemEntity(name = "Fridge", roomId = roomId))
        database.taskDao().insert(
            TaskEntity(
                itemId = itemId,
                title = "Replace water filter",
                nextDueDate = LocalDate.of(2027, 3, 1),
            ),
        )

        database.itemDao().delete(database.itemDao().getById(itemId)!!)

        assertTrue(database.taskDao().observeAll().first().isEmpty())
    }

    @Test
    fun tasksDueBeforeADateAreReturnedInDateOrder() = runBlocking {
        val today = LocalDate.of(2026, 12, 29)
        database.taskDao().insert(
            TaskEntity(title = "Later", nextDueDate = today.plusDays(40)),
        )
        database.taskDao().insert(
            TaskEntity(title = "Sooner", nextDueDate = today.plusDays(2)),
        )
        database.taskDao().insert(
            TaskEntity(title = "Overdue", nextDueDate = today.minusDays(3)),
        )

        val due = database.taskDao().getDueBy(today.plusDays(7))

        assertEquals(listOf("Overdue", "Sooner"), due.map { it.title })
    }
}
