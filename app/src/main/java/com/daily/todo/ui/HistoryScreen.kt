package com.daily.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.daily.todo.R
import com.daily.todo.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(state: AppState, vm: MainViewModel, initialDay: LocalDate, onBack: () -> Unit) {
    var month by rememberSaveable { mutableStateOf(YearMonth.from(initialDay)) }
    var selected by rememberSaveable { mutableStateOf(initialDay) }
    val today = state.today
    val thisMonth = YearMonth.from(today)
    val firstMonth = state.firstDay?.let(YearMonth::from) ?: thisMonth

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                },
                title = { Text(stringResource(R.string.history), fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "month") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { month = month.minusMonths(1) }, enabled = month > firstMonth) {
                        Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_month))
                    }
                    IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < thisMonth) {
                        Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_month))
                    }
                }
                MonthSummary(state, month)
            }
            item(key = "grid") {
                MonthGrid(state, month, selected) { selected = it }
            }
            item(key = "day") { DayHeader(state, selected) }
            val dayTasks = state.tasksOn(selected)
            val doneIds = state.doneOn(selected)
            items(dayTasks, key = { it.id }) { task ->
                HistoryRow(task, task.id in doneIds, missed = selected.isBefore(today), canToggle = !selected.isAfter(today)) {
                    vm.toggle(task, selected)
                }
            }
        }
    }
}

@Composable
private fun MonthSummary(state: AppState, month: YearMonth) {
    val days = (1..month.lengthOfMonth()).map(month::atDay)
        .filter { !it.isAfter(state.today) && state.progress(it).total > 0 }
    if (days.isEmpty()) {
        Text(
            stringResource(R.string.history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        return
    }
    val progresses = days.map(state::progress)
    val percent = (100.0 * progresses.sumOf { it.done } / progresses.sumOf { it.total }).roundToInt()
    val perfect = progresses.count { it.allDone }
    Text(
        "$percent% done  ·  $perfect perfect day${if (perfect == 1) "" else "s"}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun MonthGrid(state: AppState, month: YearMonth, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val today = state.today
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1 // Monday first
    val cells = offset + month.lengthOfMonth()
    val rows = (cells + 6) / 7

    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach {
                Text(
                    it.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(bottom = 6.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0..6) {
                    val dayNum = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (dayNum in 1..month.lengthOfMonth()) {
                            val day = month.atDay(dayNum)
                            DayCell(state, day, isSelected = day == selected, isToday = day == today) { onSelect(day) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(state: AppState, day: LocalDate, isSelected: Boolean, isToday: Boolean, onClick: () -> Unit) {
    val future = day.isAfter(state.today)
    val progress = state.progress(day)
    val ring = if (future) null else statusColor(progress)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .then(if (isSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
            .clickable(enabled = !future, onClick = onClick),
    ) {
        if (ring != null) {
            ProgressRing(progress.fraction, ring, Modifier.size(34.dp))
        }
        Text(
            day.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (future) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun DayHeader(state: AppState, day: LocalDate) {
    val p = state.progress(day)
    val title = when (day) {
        state.today -> stringResource(R.string.today)
        state.today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            if (p.total == 0) stringResource(R.string.nothing_planned) else "${p.done} of ${p.total} done",
            style = MaterialTheme.typography.bodyMedium,
            color = statusColor(p) ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryRow(task: Task, done: Boolean, missed: Boolean, canToggle: Boolean, onToggle: () -> Unit) {
    val context = LocalContext.current
    val color = taskColor(task.colorIndex)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = canToggle, onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        ColorCheck(done, color, if (canToggle) onToggle else null, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            timeLine(context, task)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!done && missed) {
            Text(
                stringResource(R.string.missed),
                style = MaterialTheme.typography.labelMedium,
                color = StatusCoral,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .background(StatusCoral.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
    Spacer(Modifier.height(6.dp))
}
