package com.upkeep.app.core.data

import androidx.room.withTransaction
import com.upkeep.app.core.database.UpkeepDatabase
import com.upkeep.app.core.database.dao.ServiceLogDao
import com.upkeep.app.core.database.dao.SearchDao
import com.upkeep.app.core.database.dao.TaskDao
import com.upkeep.app.core.database.entity.ServiceLogEntity
import com.upkeep.app.core.database.entity.TaskEntity
import com.upkeep.app.core.model.TaskCounts
import com.upkeep.app.core.model.cost.CostLedger
import com.upkeep.app.core.model.cost.CurrencyTotal
import com.upkeep.app.core.model.recurrence.RecurrenceCalculator
import com.upkeep.app.core.model.timeline.TimelineTask
import com.upkeep.app.core.widget.WidgetUpdater
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Everything Undo needs to reverse a snooze. */
data class TaskSnooze(
    val taskId: Long,
    val taskTitle: String,
    val previousDueDate: LocalDate,
    val newDueDate: LocalDate,
)

/** Everything Undo needs to reverse a completion. */
data class TaskCompletion(
    val taskId: Long,
    val taskTitle: String,
    val logId: Long,
    val previousDueDate: LocalDate,
    val nextDueDate: LocalDate,
)

@Singleton
class TaskRepository @Inject constructor(
    private val database: UpkeepDatabase,
    private val taskDao: TaskDao,
    private val serviceLogDao: ServiceLogDao,
    private val searchDao: SearchDao,
    private val widgetUpdater: WidgetUpdater,
) {

    fun observeTasksForItem(itemId: Long): Flow<List<TaskEntity>> = taskDao.observeForItem(itemId)

    /** Every task, for reports that describe the whole household. */
    fun observeAllTasks(): Flow<List<TaskEntity>> = taskDao.observeAll()

    fun observeTask(taskId: Long): Flow<TaskEntity?> = taskDao.observeById(taskId)

    fun observeLogsForItem(itemId: Long): Flow<List<ServiceLogEntity>> =
        serviceLogDao.observeForItem(itemId)

    /** What a thing has cost, per currency. Never one number: two currencies cannot be added. */
    fun observeTotalSpent(itemId: Long): Flow<List<CurrencyTotal>> =
        serviceLogDao.observeCostsForItem(itemId).map { rows ->
            CostLedger.totalsOf(
                rows.map { row -> CostLedger.Amount(row.costMinor, row.currencyCode) },
            )
        }

    /** Every priced completion with its thing, for the cost view. */
    fun observeCostLedger(): Flow<List<CostLedger.Line>> =
        serviceLogDao.observeCostLogs().map { rows ->
            rows.map { row ->
                CostLedger.Line(
                    itemId = row.itemId,
                    itemName = row.itemName,
                    date = row.dateDone,
                    amountMinor = row.costMinor,
                    currencyCode = row.currencyCode,
                )
            }
        }

    /** Tasks due on or before [endDate], overdue included, with their item names. */
    fun observeTimeline(endDate: LocalDate): Flow<List<TimelineTask>> =
        taskDao.observeTimeline(endDate)

    fun observeCounts(today: LocalDate): Flow<TaskCounts> = taskDao.observeCounts(today)

    /** Read once, for the daily reminder worker. */
    suspend fun getTimelineUntil(endDate: LocalDate): List<TimelineTask> =
        taskDao.getTimelineUntil(endDate)

    suspend fun getTask(taskId: Long): TaskEntity? = taskDao.getById(taskId)

    /** The soonest tasks, for the home-screen widget. */
    suspend fun getNextTasks(limit: Int): List<TaskEntity> = taskDao.getNext(limit)

    /** Inserts a new task (id 0) or updates an existing one. Returns the row id. */
    suspend fun saveTask(task: TaskEntity): Long {
        val id = if (task.id == 0L) {
            taskDao.insert(task)
        } else {
            taskDao.update(task)
            task.id
        }
        widgetUpdater.refresh()
        return id
    }

    suspend fun deleteTask(task: TaskEntity) {
        database.withTransaction {
            taskDao.delete(task)
            searchDao.deleteForTask(task.id)
        }
        widgetUpdater.refresh()
    }

    /**
     * Completion is one transaction: the ServiceLog row and the task's new due date land
     * together or not at all, so a crash can never record "done" without rescheduling, or
     * reschedule without recording.
     */
    suspend fun completeTask(
        taskId: Long,
        completedOn: LocalDate,
        costMinor: Long? = null,
        currencyCode: String? = null,
        performedBy: String? = null,
        note: String? = null,
        photoPath: String? = null,
    ): TaskCompletion? {
        val completion = database.withTransaction {
            val task = taskDao.getById(taskId) ?: return@withTransaction null
            val nextDueDate = RecurrenceCalculator.nextDueDate(task.toSchedule(), completedOn)
            val logId = serviceLogDao.insert(
                ServiceLogEntity(
                    taskId = taskId,
                    dateDone = completedOn,
                    costMinor = costMinor,
                    currencyCode = currencyCode ?: task.currencyCode,
                    performedBy = performedBy,
                    note = note,
                    photoPath = photoPath,
                ),
            )
            taskDao.updateNextDueDate(taskId, nextDueDate)
            TaskCompletion(
                taskId = taskId,
                taskTitle = task.title,
                logId = logId,
                previousDueDate = task.nextDueDate,
                nextDueDate = nextDueDate,
            )
        }
        if (completion != null) widgetUpdater.refresh()
        return completion
    }

    /**
     * Snoozing only moves the due date: nothing was done, so nothing is logged. Undo needs the
     * old date, which is what [TaskSnooze] carries.
     */
    suspend fun snoozeTask(taskId: Long, until: LocalDate): TaskSnooze? {
        val snooze = database.withTransaction {
            val task = taskDao.getById(taskId) ?: return@withTransaction null
            if (!until.isAfter(task.nextDueDate)) return@withTransaction null
            taskDao.updateNextDueDate(taskId, until)
            TaskSnooze(
                taskId = taskId,
                taskTitle = task.title,
                previousDueDate = task.nextDueDate,
                newDueDate = until,
            )
        }
        if (snooze != null) widgetUpdater.refresh()
        return snooze
    }

    suspend fun undoSnooze(snooze: TaskSnooze) {
        database.withTransaction {
            taskDao.updateNextDueDate(snooze.taskId, snooze.previousDueDate)
        }
        widgetUpdater.refresh()
    }

    /**
     * Reverses a completion in one transaction: the ServiceLog is removed and the previous
     * due date restored.
     */
    suspend fun undoCompletion(completion: TaskCompletion) {
        database.withTransaction {
            serviceLogDao.deleteById(completion.logId)
            taskDao.updateNextDueDate(completion.taskId, completion.previousDueDate)
        }
        widgetUpdater.refresh()
    }
}
