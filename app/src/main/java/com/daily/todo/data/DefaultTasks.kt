package com.daily.todo.data

import com.daily.todo.data.TimeBlock.ANYTIME
import com.daily.todo.data.TimeBlock.EVENING
import com.daily.todo.data.TimeBlock.MORNING

data class DefaultTask(
    val title: String,
    val block: TimeBlock,
    val timeMinutes: Int? = null,
    val durationMinutes: Int? = null,
)

/** Your daily routine: added on first launch and by "Restore default activities". */
val DEFAULT_TASKS = listOf(
    DefaultTask("Pray", MORNING, timeMinutes = 6 * 60),
    DefaultTask("Jump rope", MORNING, durationMinutes = 10),
    DefaultTask("Bath", MORNING),
    DefaultTask("Orion", ANYTIME),
    DefaultTask("Read Incanto", ANYTIME, durationMinutes = 10),
    DefaultTask("Exercise", EVENING),
)

/** The sample list from earlier versions; retired by the version 3 database upgrade. */
internal val OLD_SAMPLE_TITLES = listOf(
    "Drink water", "Meditate", "Exercise", "Tidy up", "Read 20 minutes", "Plan tomorrow", "Stretch",
)
