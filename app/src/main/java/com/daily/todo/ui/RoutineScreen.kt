package com.daily.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daily.todo.R
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.Task
import com.daily.todo.data.TaskDraft
import com.daily.todo.data.TimeBlock
import com.daily.todo.data.toDraft
import kotlinx.coroutines.launch

/**
 * Your daily routine: the activities that show up every day. Adding starts today;
 * removing stops from tomorrow, so today's list and your history stay as they are.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineScreen(state: AppState, vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    val routine = DailyLogic.routine(state.tasks)
    val removedMsg = stringResource(R.string.routine_removed)
    val undoLabel = stringResource(R.string.undo)

    fun remove(task: Task) {
        vm.removeFromRoutine(task)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(removedMsg.format(task.title), undoLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.undoDelete(task)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                },
                title = { Text(stringResource(R.string.routine), fontWeight = FontWeight.SemiBold) },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { adding = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
            ) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_to_routine)) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "intro") {
                Text(
                    stringResource(R.string.routine_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            for (block in TimeBlock.entries) {
                val inBlock = routine.filter { it.block == block }
                if (inBlock.isEmpty()) continue
                item(key = "h_${block.name}") {
                    Text(
                        stringResource(blockLabel(block)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp, start = 4.dp),
                    )
                }
                items(inBlock, key = { it.id }) { task ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .clickable { editing = task }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(taskColor(task.colorIndex)))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.bodyLarge)
                            timeLine(context, task)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (task.reminder) {
                            Icon(
                                painterResource(R.drawable.ic_bell), stringResource(R.string.reminder_on),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (adding) {
        TaskDialog(
            title = stringResource(R.string.add_to_routine),
            confirmLabel = stringResource(R.string.add),
            initial = TaskDraft(colorIndex = state.tasks.size),
            showRepeatChoice = false,
            onDismiss = { adding = false },
            onConfirm = { vm.add(it.copy(recurring = true)); adding = false },
        )
    }
    editing?.let { task ->
        TaskDialog(
            title = stringResource(R.string.edit_task),
            confirmLabel = stringResource(R.string.save),
            initial = task.toDraft(),
            showRepeatChoice = false,
            onDismiss = { editing = null },
            onConfirm = { vm.edit(task, it.copy(recurring = true)); editing = null },
            onDelete = { editing = null; remove(task) },
            deleteLabel = stringResource(R.string.remove_from_routine),
        )
    }
}
