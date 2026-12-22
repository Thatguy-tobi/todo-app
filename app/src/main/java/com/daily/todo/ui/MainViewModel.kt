package com.daily.todo.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.Task
import com.daily.todo.data.TaskDraft
import com.daily.todo.data.nowFlow
import com.daily.todo.repository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

data class AppState(
    val now: LocalDateTime = LocalDateTime.now(),
    val tasks: List<Task> = emptyList(),
    val done: Map<LocalDate, Set<Long>> = emptyMap(),
    val loaded: Boolean = false,
) {
    val today: LocalDate get() = now.toLocalDate()
    fun doneOn(day: LocalDate): Set<Long> = done[day].orEmpty()
    fun tasksOn(day: LocalDate): List<Task> = DailyLogic.tasksOn(tasks, day)
    fun progress(day: LocalDate): DailyLogic.Progress = DailyLogic.progress(tasks, doneOn(day), day)
    /** First day anything was on the list (history starts here). */
    val firstDay: LocalDate? get() = tasks.minOfOrNull { it.startDate }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repository

    val state: StateFlow<AppState> =
        combine(repo.observeTasks(), repo.observeCompletions(), nowFlow()) { tasks, completions, now ->
            AppState(now, tasks, DailyLogic.doneByDay(completions), loaded = true)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppState())

    init {
        viewModelScope.launch { repo.refresh() } // widgets + reminders up to date on open
    }

    fun toggle(task: Task, day: LocalDate = LocalDate.now()) = viewModelScope.launch { repo.toggle(task.id, day) }
    fun add(draft: TaskDraft) = viewModelScope.launch { repo.add(draft) }
    fun edit(task: Task, draft: TaskDraft) = viewModelScope.launch { repo.edit(task, draft) }
    fun delete(task: Task) = viewModelScope.launch { repo.delete(task) }
    fun removeFromRoutine(task: Task) = viewModelScope.launch { repo.removeFromRoutine(task) }
    fun undoDelete(original: Task) = viewModelScope.launch { repo.restore(original) }
    fun reorder(ids: List<Long>) = viewModelScope.launch { repo.reorder(ids) }
    suspend fun restoreDefaults(): Int = repo.restoreDefaults()
}
