package com.daily.todo.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.daily.todo.R
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.TaskDraft
import com.daily.todo.data.TimeBlock
import java.time.LocalTime

private val DURATIONS = listOf(null, 5, 10, 15, 20, 30, 45, 60)

/** Add or edit an activity. [onDelete] adds a Delete button (edit mode). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDialog(
    title: String,
    confirmLabel: String,
    initial: TaskDraft,
    onDismiss: () -> Unit,
    onConfirm: (TaskDraft) -> Unit,
    onDelete: (() -> Unit)? = null,
    deleteLabel: String? = null,
    showRepeatChoice: Boolean = true,
) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf(initial.title) }
    var recurring by rememberSaveable { mutableStateOf(initial.recurring) }
    var block by rememberSaveable { mutableStateOf(initial.block) }
    var timeMinutes by rememberSaveable { mutableStateOf(initial.time?.let { it.hour * 60 + it.minute }) }
    var duration by rememberSaveable { mutableStateOf(initial.durationMinutes) }
    var colorIndex by rememberSaveable { mutableStateOf(initial.colorIndex.mod(TASK_COLORS.size)) }
    var reminder by rememberSaveable { mutableStateOf(initial.reminder) }
    var pickingTime by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initial.title.isEmpty()) focus.requestFocus() }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminder = granted
        permissionDenied = !granted
    }
    fun setReminder(on: Boolean) {
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (on && needsPermission) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else reminder = on
    }

    val time = timeMinutes?.let { LocalTime.of(it / 60, it % 60) }
    val canSave = text.isNotBlank()
    val save = {
        if (canSave) onConfirm(
            TaskDraft(text.trim(), recurring, block, time, duration, colorIndex, reminder && time != null)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.task_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )

                if (showRepeatChoice) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(recurring, { recurring = true }, SegmentedButtonDefaults.itemShape(0, 2)) {
                            Text(stringResource(R.string.every_day))
                        }
                        SegmentedButton(!recurring, { recurring = false }, SegmentedButtonDefaults.itemShape(1, 2)) {
                            Text(stringResource(R.string.just_today))
                        }
                    }
                }

                Section(stringResource(R.string.time_of_day)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeBlock.entries.forEach { b ->
                            FilterChip(
                                selected = block == b,
                                onClick = { block = b },
                                label = { Text(stringResource(blockLabel(b))) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { pickingTime = true }) {
                            Text(time?.let { formatTime(context, it) } ?: stringResource(R.string.set_time))
                        }
                        if (time != null) {
                            IconButton(onClick = { timeMinutes = null; reminder = false }) {
                                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_time))
                            }
                        }
                    }
                }

                Section(stringResource(R.string.duration)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DURATIONS.forEach { d ->
                            FilterChip(
                                selected = duration == d,
                                onClick = { duration = d },
                                label = { Text(d?.let(::formatDuration) ?: stringResource(R.string.none)) },
                            )
                        }
                    }
                }

                Section(stringResource(R.string.colour)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TASK_COLORS.forEachIndexed { i, c ->
                            val selected = i == colorIndex
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .border(2.dp, if (selected) MaterialTheme.colorScheme.onSurface else c.copy(alpha = 0f), CircleShape)
                                    .padding(4.dp)
                                    .background(c, CircleShape)
                                    .selectable(selected, role = Role.RadioButton) { colorIndex = i },
                            ) {
                                if (selected) Icon(painterResource(R.drawable.ic_check), null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.remind_me), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when {
                                time == null -> stringResource(R.string.remind_needs_time)
                                permissionDenied -> stringResource(R.string.remind_denied)
                                else -> stringResource(R.string.remind_at, formatTime(context, time))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = reminder && time != null, onCheckedChange = ::setReminder, enabled = time != null)
                }
            }
        },
        confirmButton = { TextButton(onClick = save, enabled = canSave) { Text(confirmLabel) } },
        dismissButton = {
            if (onDelete != null) {
                TextButton(onClick = onDelete) {
                    Text(deleteLabel ?: stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )

    if (pickingTime) {
        val pickerState = rememberTimePickerState(
            initialHour = time?.hour ?: 7,
            initialMinute = time?.minute ?: 0,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val picked = LocalTime.of(pickerState.hour, pickerState.minute)
                    timeMinutes = picked.hour * 60 + picked.minute
                    block = DailyLogic.blockFor(picked) // a time decides the block
                    pickingTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickingTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Section(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}
