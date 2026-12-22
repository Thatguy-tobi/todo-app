package com.daily.todo.widget

import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.daily.todo.MainActivity
import com.daily.todo.R
import com.daily.todo.data.Completion
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.Task
import com.daily.todo.data.nowFlow
import com.daily.todo.data.time
import com.daily.todo.repository
import com.daily.todo.ui.StatusGreen
import com.daily.todo.ui.formatTime
import com.daily.todo.work.BoundaryScheduler
import java.time.LocalDateTime

private val TINY = DpSize(40.dp, 40.dp)     // 1×1 / lock-screen square: ring with count
private val WIDE = DpSize(110.dp, 40.dp)    // 2×1 / lock-screen wide: next activity
private val SQUARE = DpSize(110.dp, 110.dp) // 2×2 and bigger: big date

/**
 * Progress widget with three looks depending on its size:
 * 1×1 ring with "2/7", 2×1 next activity, 2×2 big date. On a lock screen it uses a
 * see-through grey card with white text, like Samsung's own lock-screen widgets.
 */
class SmallWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(TINY, WIDE, SQUARE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = context.repository
        val initialTasks = repo.getTasks()
        val initialDone = repo.getCompletions()
        provideContent {
            val tasks by remember { repo.observeTasks() }.collectAsState(initialTasks)
            val completions by remember { repo.observeCompletions() }.collectAsState(initialDone)
            val now by remember { nowFlow() }.collectAsState(LocalDateTime.now())
            SmallContent(context, tasks, completions, now)
        }
    }
}

private class Look(val text: androidx.glance.unit.ColorProvider, val sub: androidx.glance.unit.ColorProvider, val background: Int)

@Composable
private fun SmallContent(context: Context, tasks: List<Task>, completions: List<Completion>, now: LocalDateTime) {
    val today = now.toLocalDate()
    val doneIds = completions.filter { it.date == today }.map { it.taskId }.toSet()
    val progress = DailyLogic.progress(tasks, doneIds, today)
    val next = DailyLogic.widgetOrder(tasks, doneIds, today, now.toLocalTime()).firstOrNull { it.id !in doneIds }
    val size = LocalSize.current

    val onLockScreen = LocalAppWidgetOptions.current.getInt(
        android.appwidget.AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, -1,
    ) == AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD
    val look = if (onLockScreen) {
        Look(W.fixed(Color.White), W.fixed(Color(0xCCFFFFFF)), R.drawable.widget_lock_background)
    } else {
        Look(W.text, W.sub, R.drawable.widget_background)
    }
    val accent = if (onLockScreen) W.fixed(Color.White) else W.accent

    val base = GlanceModifier
        .fillMaxSize()
        .appWidgetBackground()
        .cornerRadius(if (size.width < WIDE.width) 20.dp else 24.dp)
        .background(ImageProvider(look.background))
        .clickable(actionStartActivity<MainActivity>())

    val count = "${progress.done}/${progress.total}"
    val doneLabel = if (progress.allDone) context.getString(R.string.all_done_short)
    else "$count ${context.getString(R.string.done)}"
    val doneStyle = TextStyle(
        color = if (progress.allDone) W.green else look.text, fontSize = 15.sp, fontWeight = FontWeight.Bold,
    )
    val nextLine = next?.let { task ->
        context.getString(R.string.next_task, task.title) +
            (task.time()?.let { " · " + formatTime(context, it) } ?: "")
    }

    when {
        // 1×1: a ring with the count inside, like Samsung's battery circle.
        size.width < WIDE.width -> Box(contentAlignment = Alignment.Center, modifier = base.padding(6.dp)) {
            Ring(progress.fraction, 60)
            Text(
                if (progress.allDone) "✓" else count,
                style = TextStyle(
                    color = if (progress.allDone) W.green else look.text,
                    fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                ),
            )
        }

        // 2×1: ring, date, progress and the next activity.
        size.height < SQUARE.height -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = base.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Ring(progress.fraction, 40)
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(dayName(today), style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium))
                    Text(
                        " ${today.dayOfMonth}",
                        style = TextStyle(color = look.text, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    )
                }
                Text(doneLabel, style = doneStyle, maxLines = 1)
                if (nextLine != null) {
                    Text(nextLine, style = TextStyle(color = look.sub, fontSize = 12.sp), maxLines = 1)
                }
            }
        }

        // 2×2: big date with the ring underneath.
        else -> Column(base.padding(14.dp)) {
            Text(dayName(today), style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            Text(
                today.dayOfMonth.toString(),
                style = TextStyle(color = look.text, fontSize = 34.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(progress.fraction, 34)
                Spacer(GlanceModifier.width(8.dp))
                Text(doneLabel, style = doneStyle.copy(fontSize = 14.sp), maxLines = 2)
            }
        }
    }
}

@Composable
private fun Ring(fraction: Float, sizeDp: Int) {
    Image(
        provider = ImageProvider(ringBitmap(fraction, StatusGreen)),
        contentDescription = null,
        modifier = GlanceModifier.size(sizeDp.dp),
    )
}

class SmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        BoundaryScheduler.schedule(context)
    }
}
