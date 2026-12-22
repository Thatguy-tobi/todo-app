package com.daily.todo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.daily.todo.ui.DailyTheme
import com.daily.todo.ui.HistoryScreen
import com.daily.todo.ui.MainViewModel
import com.daily.todo.ui.RoutineScreen
import com.daily.todo.ui.TodayScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            DailyTheme {
                val vm: MainViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                // Three screens: Today, History (opened on a given day) and Daily routine.
                var historyDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
                var showRoutine by rememberSaveable { mutableStateOf(false) }
                BackHandler(enabled = historyDay != null || showRoutine) {
                    historyDay = null
                    showRoutine = false
                }
                val day = historyDay
                when {
                    showRoutine -> RoutineScreen(state, vm, onBack = { showRoutine = false })
                    day != null -> HistoryScreen(state, vm, initialDay = day, onBack = { historyDay = null })
                    else -> TodayScreen(
                        state, vm,
                        onOpenHistory = { historyDay = it },
                        onOpenRoutine = { showRoutine = true },
                    )
                }
            }
        }
    }
}
