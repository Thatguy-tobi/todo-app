package com.daily.todo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyLogicTest {

    private val today = LocalDate.of(2026, 11, 22)
    private val yesterday = today.minusDays(1)
    private val tomorrow = today.plusDays(1)
    private val longAgo = today.minusDays(30)

    private fun task(
        id: Long,
        recurring: Boolean = true,
        start: LocalDate = longAgo,
        end: LocalDate? = null,
        block: TimeBlock = TimeBlock.ANYTIME,
        time: Int? = null,
        duration: Int? = null,
        reminder: Boolean = false,
        position: Int = id.toInt(),
    ) = Task(id, "Task $id", recurring, start, end, position, 0, block, time, duration, reminder)

    // ---- done today vs done yesterday / day rollover (history) ----

    @Test fun tickIsPerDay_yesterdaysTickDoesNotCountToday() {
        val tasks = listOf(task(1), task(2))
        val done = DailyLogic.doneByDay(listOf(Completion(1, yesterday), Completion(2, today)))
        assertEquals(DailyLogic.Progress(1, 2), DailyLogic.progress(tasks, done[yesterday].orEmpty(), yesterday))
        assertEquals(DailyLogic.Progress(1, 2), DailyLogic.progress(tasks, done[today].orEmpty(), today))
        assertEquals(setOf(2L), done[today])
    }

    @Test fun rollover_newDayStartsEmpty_butHistoryKeepsYesterday() {
        val tasks = listOf(task(1))
        val done = DailyLogic.doneByDay(listOf(Completion(1, today)))
        assertTrue(DailyLogic.progress(tasks, done[today].orEmpty(), today).allDone)
        assertEquals(0, DailyLogic.progress(tasks, done[tomorrow].orEmpty(), tomorrow).done)
        assertTrue(DailyLogic.progress(tasks, done[today].orEmpty(), today).allDone) // still there
    }

    @Test fun progress_allDone_needsAtLeastOneTask() {
        assertFalse(DailyLogic.progress(emptyList(), emptySet(), today).allDone)
        assertEquals(0f, DailyLogic.Progress(0, 0).fraction)
    }

    // ---- active days: "Just today", delete, task created later ----

    @Test fun justToday_onlyOnItsDay() {
        val t = task(1, recurring = false, start = today, end = DailyLogic.justTodayEnd(today))
        assertFalse(DailyLogic.isActiveOn(t, yesterday))
        assertTrue(DailyLogic.isActiveOn(t, today))
        assertFalse(DailyLogic.isActiveOn(t, tomorrow))
    }

    @Test fun everyDay_activeFromStartOnwards() {
        val t = task(1, start = today)
        assertFalse(DailyLogic.isActiveOn(t, yesterday))
        assertTrue(DailyLogic.isActiveOn(t, today.plusDays(400)))
    }

    @Test fun delete_hidesFromTodayButKeepsHistory() {
        val t = task(1)
        val deleted = t.copy(endDate = DailyLogic.endAfterDelete(t, today))
        assertTrue(DailyLogic.isActiveOn(deleted, yesterday))
        assertFalse(DailyLogic.isActiveOn(deleted, today))
    }

    @Test fun delete_ofTaskAlreadyEnded_keepsEarlierEnd() {
        val t = task(1, recurring = false, start = longAgo, end = longAgo.plusDays(1))
        assertEquals(longAgo.plusDays(1), DailyLogic.endAfterDelete(t, today))
    }

    @Test fun edit_everyDayToJustToday_keepsHistory_endsTomorrow() {
        val t = task(1)
        val end = DailyLogic.endAfterEdit(t, recurring = false, today = today)
        assertEquals(tomorrow, end)
        val edited = t.copy(recurring = false, endDate = end)
        assertTrue(DailyLogic.isActiveOn(edited, yesterday))
        assertTrue(DailyLogic.isActiveOn(edited, today))
        assertFalse(DailyLogic.isActiveOn(edited, tomorrow))
    }

    @Test fun edit_justTodayToEveryDay_hasNoEnd() {
        val t = task(1, recurring = false, start = today, end = tomorrow)
        assertNull(DailyLogic.endAfterEdit(t, recurring = true, today = today))
    }

    // ---- daily routine ----

    @Test fun routine_onlyEveryDayTasksNotRemoved() {
        val tasks = listOf(
            task(1),
            task(2, recurring = false, start = today, end = tomorrow), // just today
            task(3, end = tomorrow),                                   // removed from routine
            task(4, start = today),                                    // added today
        )
        assertEquals(listOf(1L, 4L), DailyLogic.routine(tasks).map { it.id })
    }

    @Test fun removeFromRoutine_keepsTodayStopsTomorrow() {
        val t = task(1)
        val removed = t.copy(endDate = DailyLogic.endAfterRoutineRemoval(t, today))
        assertTrue(DailyLogic.isActiveOn(removed, yesterday))
        assertTrue(DailyLogic.isActiveOn(removed, today))
        assertFalse(DailyLogic.isActiveOn(removed, tomorrow))
    }

    @Test fun defaultRoutine_isInTheUsersOrder() {
        val tasks = DEFAULT_TASKS.mapIndexed { i, d ->
            Task(i.toLong() + 1, d.title, true, longAgo, null, i, i, d.block, d.timeMinutes, d.durationMinutes)
        }
        assertEquals(
            listOf("Pray", "Jump rope", "Bath", "Exercise", "Orion", "Read Incanto"),
            DailyLogic.tasksOn(tasks, today).map { it.title },
        )
    }

    // ---- ordering and time blocks ----

    @Test fun tasksOn_groupsByBlock_thenTime_thenPosition() {
        val tasks = listOf(
            task(1, block = TimeBlock.EVENING, time = 21 * 60),
            task(2, block = TimeBlock.MORNING, position = 9),
            task(3, block = TimeBlock.MORNING, time = 7 * 60),
            task(4, block = TimeBlock.ANYTIME),
            task(5, block = TimeBlock.MORNING, position = 1),
        )
        assertEquals(listOf(3L, 5L, 2L, 1L, 4L), DailyLogic.tasksOn(tasks, today).map { it.id })
    }

    @Test fun blockFor_time() {
        assertEquals(TimeBlock.MORNING, DailyLogic.blockFor(LocalTime.of(6, 0)))
        assertEquals(TimeBlock.AFTERNOON, DailyLogic.blockFor(LocalTime.NOON))
        assertEquals(TimeBlock.EVENING, DailyLogic.blockFor(LocalTime.of(17, 0)))
    }

    @Test fun widgetOrder_currentBlockFirst_doneLast() {
        val tasks = listOf(
            task(1, block = TimeBlock.MORNING),
            task(2, block = TimeBlock.AFTERNOON),
            task(3, block = TimeBlock.EVENING),
            task(4, block = TimeBlock.ANYTIME),
            task(5, block = TimeBlock.AFTERNOON),
        )
        val order = DailyLogic.widgetOrder(tasks, doneIds = setOf(5L), day = today, now = LocalTime.of(13, 0))
        assertEquals(listOf(2L, 3L, 4L, 1L, 5L), order.map { it.id })
    }

    @Test fun totalMinutes_ignoresMissingDurations() {
        assertEquals(40, DailyLogic.totalMinutes(listOf(task(1, duration = 10), task(2), task(3, duration = 30))))
    }

    // ---- scheduling ----

    private val london = ZoneId.of("Europe/London")

    @Test fun nextBoundary_morningGoesToNoon() {
        val now = ZonedDateTime.of(2026, 11, 22, 9, 0, 0, 0, london)
        assertEquals(ZonedDateTime.of(2026, 11, 22, 12, 0, 0, 0, london), DailyLogic.nextBoundary(now))
    }

    @Test fun nextBoundary_eveningGoesToMidnight() {
        val now = ZonedDateTime.of(2026, 11, 22, 18, 0, 0, 0, london)
        assertEquals(ZonedDateTime.of(2026, 11, 23, 0, 0, 0, 0, london), DailyLogic.nextBoundary(now))
    }

    @Test fun nextBoundary_daylightSavingDay() {
        // Clocks go forward on 29 March 2026 in the UK; midnight still comes next.
        val now = ZonedDateTime.of(2026, 3, 29, 20, 0, 0, 0, london)
        assertEquals(ZonedDateTime.of(2026, 3, 30, 0, 0, 0, 0, london), DailyLogic.nextBoundary(now))
    }

    @Test fun nextReminder_laterToday() {
        val t = task(1, time = 21 * 60, reminder = true)
        assertEquals(today.atTime(21, 0), DailyLogic.nextReminder(t, today.atTime(9, 0), doneToday = false))
    }

    @Test fun nextReminder_alreadyDone_goesToTomorrow() {
        val t = task(1, time = 21 * 60, reminder = true)
        assertEquals(tomorrow.atTime(21, 0), DailyLogic.nextReminder(t, today.atTime(9, 0), doneToday = true))
    }

    @Test fun nextReminder_timePassed_goesToTomorrow() {
        val t = task(1, time = 7 * 60, reminder = true)
        assertEquals(tomorrow.atTime(7, 0), DailyLogic.nextReminder(t, LocalDateTime.of(today, LocalTime.of(8, 0)), false))
    }

    @Test fun nextReminder_justToday_noReminderTomorrow() {
        val t = task(1, recurring = false, start = today, end = tomorrow, time = 7 * 60, reminder = true)
        assertNull(DailyLogic.nextReminder(t, today.atTime(8, 0), doneToday = false))
    }

    @Test fun nextReminder_offOrNoTime_isNull() {
        assertNull(DailyLogic.nextReminder(task(1, time = 7 * 60, reminder = false), today.atTime(6, 0), false))
        assertNull(DailyLogic.nextReminder(task(1, reminder = true), today.atTime(6, 0), false))
    }
}
