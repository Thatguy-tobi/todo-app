package com.daily.todo.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.ui.graphics.Color
import com.daily.todo.R
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.Task
import com.daily.todo.data.TimeBlock
import com.daily.todo.data.time
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** One colour per activity. Same in light and dark mode. */
val TASK_COLORS = listOf(
    Color(0xFF3DBE7A), // green
    Color(0xFFFF7A59), // coral
    Color(0xFF4C9BFF), // blue
    Color(0xFFF5B83D), // amber
    Color(0xFF9B7BFF), // purple
    Color(0xFFFF6FA8), // pink
    Color(0xFF2EC4C4), // teal
    Color(0xFF8BC34A), // lime
)

fun taskColor(index: Int): Color = TASK_COLORS[index.mod(TASK_COLORS.size)]

/** Colour for a day's result: green = all done, amber = at least half, coral = less. */
val StatusGreen = Color(0xFF3DBE7A)
val StatusAmber = Color(0xFFF5B83D)
val StatusCoral = Color(0xFFFF7A59)

fun statusColor(progress: DailyLogic.Progress): Color? = when {
    progress.total == 0 -> null
    progress.allDone -> StatusGreen
    progress.done * 2 >= progress.total -> StatusAmber
    else -> StatusCoral
}

fun blockLabel(block: TimeBlock): Int = when (block) {
    TimeBlock.MORNING -> R.string.block_morning
    TimeBlock.AFTERNOON -> R.string.block_afternoon
    TimeBlock.EVENING -> R.string.block_evening
    TimeBlock.ANYTIME -> R.string.block_anytime
}

/** "07:30" or "7:30 AM", following the phone's 24-hour setting. */
fun formatTime(context: Context, time: LocalTime): String =
    time.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"))

/** "10 min", "1 h", "1 h 30 min". */
fun formatDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** "07:00 · 10 min", or null when the task has neither. */
fun timeLine(context: Context, task: Task): String? =
    listOfNotNull(task.time()?.let { formatTime(context, it) }, task.durationMinutes?.let(::formatDuration))
        .takeIf { it.isNotEmpty() }?.joinToString(" · ")
