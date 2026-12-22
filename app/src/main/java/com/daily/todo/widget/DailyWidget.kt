package com.daily.todo.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.daily.todo.MainActivity
import com.daily.todo.R
import com.daily.todo.data.Completion
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.Task
import com.daily.todo.data.nowFlow
import com.daily.todo.data.time
import com.daily.todo.repository
import com.daily.todo.ui.formatTime
import com.daily.todo.ui.taskColor
import com.daily.todo.work.BoundaryScheduler
import java.time.LocalDateTime

/** The 4×2 list widget. */
class DailyWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.repository
        val initialTasks = repo.getTasks()
        val initialDone = repo.getCompletions()
        provideContent {
            val tasks by remember { repo.observeTasks() }.collectAsState(initialTasks)
            val completions by remember { repo.observeCompletions() }.collectAsState(initialDone)
            val now by remember { nowFlow() }.collectAsState(LocalDateTime.now())
            ListContent(context, tasks, completions, now)
        }
    }
}

@Composable
private fun ListContent(context: Context, tasks: List<Task>, completions: List<Completion>, now: LocalDateTime) {
    val today = now.toLocalDate()
    val doneIds = completions.filter { it.date == today }.map { it.taskId }.toSet()
    val ordered = DailyLogic.widgetOrder(tasks, doneIds, today, now.toLocalTime())
    val progress = DailyLogic.progress(tasks, doneIds, today)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(24.dp)
            .background(ImageProvider(R.drawable.widget_background))
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
    ) {
        // Header: day, date and progress (opens the app) ........ (+)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
            Column(GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())) {
                Text(
                    dayName(today),
                    style = TextStyle(color = W.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        today.dayOfMonth.toString(),
                        style = TextStyle(color = W.text, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        if (progress.allDone) context.getString(R.string.all_done)
                        else context.getString(R.string.progress_line, progress.done, progress.total),
                        style = TextStyle(color = if (progress.allDone) W.green else W.sub, fontSize = 13.sp),
                        modifier = GlanceModifier.padding(bottom = 3.dp),
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .size(34.dp)
                    .cornerRadius(17.dp)
                    .background(ImageProvider(R.drawable.widget_fab_bg))
                    .clickable(actionStartActivity<AddTaskActivity>()),
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_add),
                    contentDescription = context.getString(R.string.add_task),
                    colorFilter = ColorFilter.tint(W.fabIcon),
                    modifier = GlanceModifier.size(20.dp),
                )
            }
        }
        Spacer(GlanceModifier.height(8.dp))
        LinearProgressIndicator(
            progress = progress.fraction,
            color = if (progress.allDone) W.green else W.text,
            backgroundColor = W.track,
            modifier = GlanceModifier.fillMaxWidth().height(5.dp).cornerRadius(3.dp),
        )
        Spacer(GlanceModifier.height(4.dp))

        if (ordered.isEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = GlanceModifier.fillMaxSize()) {
                Text(context.getString(R.string.widget_empty), style = TextStyle(color = W.sub, fontSize = 14.sp))
            }
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(ordered, itemId = { it.id }) { task ->
                    TaskRow(context, task, task.id in doneIds)
                }
            }
        }
    }
}

@Composable
private fun TaskRow(context: Context, task: Task, done: Boolean) {
    val color = W.fixed(taskColor(task.colorIndex))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
        CheckBox(
            checked = done,
            onCheckedChange = actionRunCallback<ToggleTaskAction>(actionParametersOf(TaskIdKey to task.id)),
            text = task.title,
            style = TextStyle(
                color = if (done) W.sub else W.text,
                fontSize = 14.sp,
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
            ),
            colors = CheckboxDefaults.colors(checkedColor = color, uncheckedColor = color),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        task.time()?.let {
            Text(
                formatTime(context, it),
                style = TextStyle(color = W.sub, fontSize = 12.sp),
                modifier = GlanceModifier.padding(start = 6.dp, end = 4.dp),
            )
        }
    }
}

val TaskIdKey = ActionParameters.Key<Long>("taskId")

/** Ticks or unticks a task straight from the widget, without opening the app. */
class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskIdKey] ?: return
        context.repository.toggle(id) // also refreshes both widgets
    }
}

class DailyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        BoundaryScheduler.schedule(context)
    }
}
