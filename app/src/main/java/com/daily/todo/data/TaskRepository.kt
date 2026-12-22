package com.daily.todo.data

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.daily.todo.reminder.ReminderScheduler
import com.daily.todo.widget.DailyWidget
import com.daily.todo.widget.SmallWidget
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

/** What the add/edit dialog produces. */
data class TaskDraft(
    val title: String = "",
    val recurring: Boolean = true,
    val block: TimeBlock = TimeBlock.ANYTIME,
    val time: LocalTime? = null,
    val durationMinutes: Int? = null,
    val colorIndex: Int = 0,
    val reminder: Boolean = false,
)

fun Task.toDraft() = TaskDraft(title, recurring, block, time(), durationMinutes, colorIndex, reminder)

/**
 * The one place that changes data. Every write refreshes both home-screen widgets and
 * reschedules reminders, so the app, widgets and notifications always agree.
 */
class TaskRepository(
    private val context: Context,
    private val dao: TaskDao,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    fun observeTasks(): Flow<List<Task>> = dao.observeTasks()
    fun observeCompletions(): Flow<List<Completion>> = dao.observeCompletions()

    suspend fun getTasks(): List<Task> = dao.getTasks()
    suspend fun getCompletions(): List<Completion> = dao.getCompletions()
    suspend fun getTask(id: Long): Task? = dao.getTask(id)
    suspend fun doneIdsOn(date: LocalDate): Set<Long> = dao.doneIdsOn(date).toSet()

    suspend fun nextColorIndex(): Int = dao.count() % TASK_COLOR_COUNT

    /** Ticks or unticks a task for [date] (today by default; history allows past days). */
    suspend fun toggle(id: Long, date: LocalDate = today()) {
        if (date.isAfter(today())) return
        if (dao.isDone(id, date)) dao.deleteCompletion(id, date)
        else dao.insertCompletion(Completion(id, date))
        refresh()
    }

    suspend fun markDone(id: Long, date: LocalDate = today()) {
        dao.insertCompletion(Completion(id, date))
        refresh()
    }

    suspend fun add(draft: TaskDraft) {
        val title = draft.title.trim()
        if (title.isEmpty()) return
        val day = today()
        dao.insert(
            Task(
                title = title,
                recurring = draft.recurring,
                startDate = day,
                endDate = if (draft.recurring) null else DailyLogic.justTodayEnd(day),
                position = dao.maxPosition() + 1,
                colorIndex = draft.colorIndex,
                block = draft.block,
                timeMinutes = draft.time?.let { it.hour * 60 + it.minute },
                durationMinutes = draft.durationMinutes,
                reminder = draft.reminder && draft.time != null,
            )
        )
        refresh()
    }

    suspend fun edit(task: Task, draft: TaskDraft) {
        val title = draft.title.trim()
        if (title.isEmpty()) return
        dao.update(
            task.copy(
                title = title,
                recurring = draft.recurring,
                endDate = DailyLogic.endAfterEdit(task, draft.recurring, today()),
                colorIndex = draft.colorIndex,
                block = draft.block,
                timeMinutes = draft.time?.let { it.hour * 60 + it.minute },
                durationMinutes = draft.durationMinutes,
                reminder = draft.reminder && draft.time != null,
            )
        )
        refresh()
    }

    /** Hides the task from today on (history keeps it). Pass the same task to [restore] to undo. */
    suspend fun delete(task: Task) {
        dao.update(task.copy(endDate = DailyLogic.endAfterDelete(task, today())))
        refresh()
    }

    /** Stops an every-day task from tomorrow; today and history are kept. Undo with [restore]. */
    suspend fun removeFromRoutine(task: Task) {
        dao.update(task.copy(endDate = DailyLogic.endAfterRoutineRemoval(task, today())))
        refresh()
    }

    suspend fun restore(original: Task) {
        dao.update(original)
        refresh()
    }

    suspend fun reorder(idsInOrder: List<Long>) {
        dao.reorder(idsInOrder)
        refresh()
    }

    /** Adds back any default activity missing from today's list. Returns how many were added. */
    suspend fun restoreDefaults(): Int {
        val day = today()
        val existing = DailyLogic.tasksOn(dao.getTasks(), day).map { it.title.trim().lowercase() }.toSet()
        var position = dao.maxPosition() + 1
        var color = dao.count()
        val missing = DEFAULT_TASKS
            .filter { it.title.lowercase() !in existing }
            .map {
                Task(
                    title = it.title, startDate = day, position = position++,
                    colorIndex = color++ % TASK_COLOR_COUNT, block = it.block,
                    timeMinutes = it.timeMinutes, durationMinutes = it.durationMinutes,
                )
            }
        if (missing.isNotEmpty()) {
            dao.insertAll(missing)
            refresh()
        }
        return missing.size
    }

    /** Redraws both widgets and reschedules reminders. */
    suspend fun refresh() {
        DailyWidget().updateAll(context)
        SmallWidget().updateAll(context)
        ReminderScheduler.sync(context, this)
    }
}
