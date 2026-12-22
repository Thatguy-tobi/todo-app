package com.daily.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import com.daily.todo.R
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.Task
import com.daily.todo.data.TaskDraft
import com.daily.todo.data.TimeBlock
import com.daily.todo.data.toDraft
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: AppState,
    vm: MainViewModel,
    onOpenHistory: (LocalDate) -> Unit,
    onOpenRoutine: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    val deletedMsg = stringResource(R.string.deleted)
    val undoLabel = stringResource(R.string.undo)
    val restoredNone = stringResource(R.string.restored_none)

    fun deleteWithUndo(task: Task) {
        vm.delete(task)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("$deletedMsg \"${task.title}\"", undoLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.undoDelete(task)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Column {
                        Text(
                            state.today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(stringResource(R.string.today), fontWeight = FontWeight.SemiBold)
                    }
                },
                actions = {
                    IconButton(onClick = { onOpenHistory(state.today) }) {
                        Icon(painterResource(R.drawable.ic_calendar), stringResource(R.string.history))
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.edit_routine)) },
                                onClick = { menuOpen = false; onOpenRoutine() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.restore_defaults)) },
                                onClick = {
                                    menuOpen = false
                                    scope.launch {
                                        val added = vm.restoreDefaults()
                                        snackbar.showSnackbar(
                                            if (added == 0) restoredNone
                                            else "Added $added routine activit${if (added == 1) "y" else "ies"} back"
                                        )
                                    }
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
            ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_task)) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        TodayList(
            state = state,
            contentPadding = padding,
            onToggle = { vm.toggle(it) },
            onEdit = { editing = it },
            onDelete = ::deleteWithUndo,
            onReorder = vm::reorder,
            onOpenDay = onOpenHistory,
        )
    }

    if (showAdd) {
        TaskDialog(
            title = stringResource(R.string.add_task),
            confirmLabel = stringResource(R.string.add),
            initial = TaskDraft(colorIndex = state.tasks.size),
            onDismiss = { showAdd = false },
            onConfirm = { vm.add(it); showAdd = false },
        )
    }
    editing?.let { task ->
        TaskDialog(
            title = stringResource(R.string.edit_task),
            confirmLabel = stringResource(R.string.save),
            initial = task.toDraft(),
            onDismiss = { editing = null },
            onConfirm = { vm.edit(task, it); editing = null },
            onDelete = { editing = null; deleteWithUndo(task) },
        )
    }
}

@Composable
private fun TodayList(
    state: AppState,
    contentPadding: PaddingValues,
    onToggle: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onReorder: (List<Long>) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val today = state.today
    val tasks = state.tasksOn(today)
    val doneIds = state.doneOn(today)
    val progress = state.progress(today)
    val currentBlock = DailyLogic.blockFor(state.now.toLocalTime())

    // Local copy so drag-and-drop feels instant; saved when the drag ends.
    var items by remember { mutableStateOf(tasks) }
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val a = items.indexOfFirst { it.id == from.key }
        val b = items.indexOfFirst { it.id == to.key }
        // Only untimed tasks move, and only within their own time block.
        if (a >= 0 && b >= 0 && items[a].block == items[b].block && items[b].timeMinutes == null) {
            items = items.toMutableList().apply { add(b, removeAt(a)) }
        }
    }
    LaunchedEffect(tasks) { if (!reorderState.isAnyItemDragging) items = tasks }
    LaunchedEffect(reorderState) {
        snapshotFlow { reorderState.isAnyItemDragging }.drop(1).collect { dragging ->
            if (!dragging) {
                val ids = items.map { it.id }
                if (ids != tasks.map { it.id }) onReorder(ids)
            }
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "week") { WeekStrip(state, onOpenDay) }
        item(key = "progress") { ProgressHeader(progress) }

        if (state.loaded && items.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                )
            }
        }

        for (block in TimeBlock.entries) {
            val inBlock = items.filter { it.block == block }
            if (inBlock.isEmpty()) continue
            item(key = "h_${block.name}") {
                BlockHeader(block, DailyLogic.totalMinutes(inBlock), isNow = block == currentBlock)
            }
            items(inBlock, key = { it.id }) { task ->
                val done = task.id in doneIds
                if (task.timeMinutes == null) {
                    ReorderableItem(reorderState, key = task.id) { dragging ->
                        SwipeToDelete(onDelete = { onDelete(task) }) {
                            TaskCard(task, done, dragging, { onToggle(task) }, { onEdit(task) }) {
                                Icon(
                                    painterResource(R.drawable.ic_drag),
                                    contentDescription = stringResource(R.string.reorder),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.draggableHandle().padding(12.dp).size(20.dp),
                                )
                            }
                        }
                    }
                } else {
                    SwipeToDelete(onDelete = { onDelete(task) }) {
                        TaskCard(task, done, false, { onToggle(task) }, { onEdit(task) }, handle = null)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun WeekStrip(state: AppState, onOpenDay: (LocalDate) -> Unit) {
    val today = state.today
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
    ) {
        for (i in 0..6) {
            val day = monday.plusDays(i.toLong())
            val isToday = day == today
            val enabled = !day.isAfter(today)
            val dot = if (day.isBefore(today)) statusColor(state.progress(day)) else null
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable(enabled = enabled) { onOpenDay(day) }
                    .padding(vertical = 8.dp),
            ) {
                val fg = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    Modifier.padding(top = 3.dp).size(5.dp).clip(CircleShape)
                        .background(dot ?: Color.Transparent)
                )
            }
        }
    }
}

@Composable
private fun ProgressHeader(progress: DailyLogic.Progress) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.progress_line, progress.done, progress.total),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (progress.allDone) {
                Text(stringResource(R.string.all_done), style = MaterialTheme.typography.titleSmall, color = StatusGreen)
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress.fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = if (progress.allDone) StatusGreen else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            drawStopIndicator = {},
            gapSize = 0.dp,
        )
    }
}

@Composable
private fun BlockHeader(block: TimeBlock, minutes: Int, isNow: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp, start = 4.dp),
    ) {
        Text(
            stringResource(blockLabel(block)),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (minutes > 0) {
            Text(
                "  ·  ~${formatDuration(minutes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isNow) {
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.now),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        onDismiss = { value -> if (value == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Text(stringResource(R.string.delete), color = Color.White) }
        },
    ) { content() }
}

@Composable
private fun TaskCard(
    task: Task,
    done: Boolean,
    elevated: Boolean,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    handle: (@Composable () -> Unit)?,
) {
    val context = LocalContext.current
    val color = taskColor(task.colorIndex)
    val base = MaterialTheme.colorScheme.surfaceContainer
    val tint = color.copy(alpha = if (isSystemInDarkTheme()) 0.16f else 0.12f).compositeOver(base)
    val sub = listOfNotNull(
        timeLine(context, task),
        if (!task.recurring) stringResource(R.string.just_today) else null,
    ).joinToString("  ·  ")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (elevated) color.copy(alpha = 0.3f).compositeOver(base) else tint)
            .combinedClickable(onClick = onToggle, onLongClick = onLongPress)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = if (handle == null) 14.dp else 0.dp),
    ) {
        ColorCheck(done, color, onToggle)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub.isNotEmpty()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (task.reminder) {
            Icon(
                painterResource(R.drawable.ic_bell),
                contentDescription = stringResource(R.string.reminder_on),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp).size(16.dp),
            )
        }
        handle?.invoke()
    }
}
