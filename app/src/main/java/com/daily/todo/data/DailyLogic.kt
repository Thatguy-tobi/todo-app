package com.daily.todo.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/** Pure rules for days, history and time blocks. No Android code, so it is easy to unit test. */
object DailyLogic {

    // ---- which tasks belong to which day ----

    fun isActiveOn(task: Task, day: LocalDate): Boolean =
        !day.isBefore(task.startDate) && (task.endDate == null || day.isBefore(task.endDate))

    private val displayOrder = compareBy<Task>(
        { it.block.ordinal },
        { it.timeMinutes ?: Int.MAX_VALUE },
        { it.position },
        { it.id },
    )

    /** Tasks for [day]: grouped by block, timed ones first by time, then the user's order. */
    fun tasksOn(tasks: List<Task>, day: LocalDate): List<Task> =
        tasks.filter { isActiveOn(it, day) }.sortedWith(displayOrder)

    data class Progress(val done: Int, val total: Int) {
        val allDone: Boolean get() = total > 0 && done == total
        val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
    }

    fun progress(tasks: List<Task>, doneIds: Set<Long>, day: LocalDate): Progress {
        val list = tasksOn(tasks, day)
        return Progress(done = list.count { it.id in doneIds }, total = list.size)
    }

    /** Groups completion rows by day. */
    fun doneByDay(completions: List<Completion>): Map<LocalDate, Set<Long>> =
        completions.groupBy({ it.date }, { it.taskId }).mapValues { it.value.toSet() }

    // ---- creating, editing and deleting ----

    /** End date for a "Just today" task created on [today]. */
    fun justTodayEnd(today: LocalDate): LocalDate = today.plusDays(1)

    /** End date after deleting on [today]: gone from today on, kept in earlier history. */
    fun endAfterDelete(task: Task, today: LocalDate): LocalDate =
        if (task.endDate != null && task.endDate.isBefore(today)) task.endDate else today

    /** New end date when the user switches between "Every day" and "Just today". */
    fun endAfterEdit(task: Task, recurring: Boolean, today: LocalDate): LocalDate? = when {
        recurring -> null
        !task.recurring -> task.endDate
        else -> justTodayEnd(today)
    }

    /** The daily routine: every-day tasks that haven't been removed, in display order. */
    fun routine(tasks: List<Task>): List<Task> =
        tasks.filter { it.recurring && it.endDate == null }.sortedWith(displayOrder)

    /** Removing from the routine keeps today (and its tick) and stops from tomorrow. */
    fun endAfterRoutineRemoval(task: Task, today: LocalDate): LocalDate {
        val tomorrow = today.plusDays(1)
        return if (task.endDate != null && task.endDate.isBefore(tomorrow)) task.endDate else tomorrow
    }

    // ---- time blocks ----

    fun blockFor(time: LocalTime): TimeBlock = when {
        time.hour < 12 -> TimeBlock.MORNING
        time.hour < 17 -> TimeBlock.AFTERNOON
        else -> TimeBlock.EVENING
    }

    /** Total planned minutes for a list of tasks (tasks without a duration count as 0). */
    fun totalMinutes(tasks: List<Task>): Int = tasks.sumOf { it.durationMinutes ?: 0 }

    /**
     * Widget order: open tasks first, starting with the current block, then later blocks,
     * then "Anytime", then earlier blocks. Done tasks drop to the bottom.
     */
    fun widgetOrder(tasks: List<Task>, doneIds: Set<Long>, day: LocalDate, now: LocalTime): List<Task> {
        val current = blockFor(now)
        fun rank(block: TimeBlock) = when {
            block == TimeBlock.ANYTIME -> 3
            block.ordinal >= current.ordinal -> block.ordinal - current.ordinal
            else -> 4 + block.ordinal
        }
        return tasksOn(tasks, day).sortedWith(compareBy({ it.id in doneIds }, { rank(it.block) }))
    }

    // ---- scheduling ----

    /** Next moment the widget should redraw: midnight, 12:00 or 17:00 (block changes). */
    fun nextBoundary(now: ZonedDateTime): ZonedDateTime {
        val today = now.toLocalDate()
        return listOf(
            ZonedDateTime.of(today, LocalTime.NOON, now.zone),
            ZonedDateTime.of(today, LocalTime.of(17, 0), now.zone),
            today.plusDays(1).atStartOfDay(now.zone),
        ).first { it.isAfter(now) }
    }

    /** When the next reminder for [task] should fire, or null if none is due today or tomorrow. */
    fun nextReminder(task: Task, now: LocalDateTime, doneToday: Boolean): LocalDateTime? {
        if (!task.reminder) return null
        val time = task.time() ?: return null
        val today = now.toLocalDate()
        if (isActiveOn(task, today) && !doneToday && time.isAfter(now.toLocalTime())) {
            return today.atTime(time)
        }
        val tomorrow = today.plusDays(1)
        return if (isActiveOn(task, tomorrow)) tomorrow.atTime(time) else null
    }
}
