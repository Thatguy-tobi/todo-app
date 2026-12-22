package com.daily.todo.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalTime

/** Part of the day an activity belongs to. The order here is the order on screen. */
enum class TimeBlock { MORNING, AFTERNOON, EVENING, ANYTIME }

/**
 * One activity on the daily checklist.
 *
 * A task is shown on every day from [startDate] up to (not including) [endDate].
 * "Every day" tasks have no end date. "Just today" tasks end the next day. Deleting a
 * task sets the end date to today, so it disappears from now on but stays in history.
 *
 * @property timeMinutes optional clock time, as minutes after midnight (07:30 = 450).
 * @property colorIndex index into the app's colour palette.
 */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val recurring: Boolean = true,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val position: Int = 0,
    val colorIndex: Int = 0,
    val block: TimeBlock = TimeBlock.ANYTIME,
    val timeMinutes: Int? = null,
    val durationMinutes: Int? = null,
    val reminder: Boolean = false,
)

fun Task.time(): LocalTime? = timeMinutes?.let { LocalTime.of(it / 60, it % 60) }

/** "This task was ticked on this day." One row per tick, so the full history is kept. */
@Entity(tableName = "completions", primaryKeys = ["taskId", "date"], indices = [Index("date")])
data class Completion(val taskId: Long, val date: LocalDate)

class DateConverters {
    @TypeConverter
    fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()

    @TypeConverter
    fun fromEpochDay(epochDay: Long?): LocalDate? = epochDay?.let(LocalDate::ofEpochDay)
}

const val TASK_COLOR_COUNT = 8
