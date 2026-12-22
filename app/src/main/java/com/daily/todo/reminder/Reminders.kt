package com.daily.todo.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.daily.todo.MainActivity
import com.daily.todo.R
import com.daily.todo.data.DailyLogic
import com.daily.todo.data.TaskRepository
import com.daily.todo.repository
import com.daily.todo.ui.blockLabel
import com.daily.todo.ui.taskColor
import com.daily.todo.ui.timeLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Optional per-activity reminders. Uses inexact alarms (no exact-alarm permission): they
 * fire close to the set time, also in battery saver, but may be a few minutes late.
 */
object ReminderScheduler {
    const val CHANNEL_ID = "reminders"
    private const val ACTION_REMIND = "com.daily.todo.REMIND"
    const val ACTION_DONE = "com.daily.todo.DONE"
    const val EXTRA_TASK_ID = "taskId"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, context.getString(R.string.reminders_channel), NotificationManager.IMPORTANCE_DEFAULT,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Re-arms one alarm per activity that has a reminder; cancels the rest. */
    suspend fun sync(context: Context, repo: TaskRepository) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val now = LocalDateTime.now()
        val doneToday = repo.doneIdsOn(now.toLocalDate())
        for (task in repo.getTasks()) {
            existingIntent(context, task.id)?.let(alarms::cancel)
            val at = DailyLogic.nextReminder(task, now, task.id in doneToday) ?: continue
            val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, remindIntent(context, task.id, create = true)!!)
        }
    }

    private fun existingIntent(context: Context, id: Long) = remindIntent(context, id, create = false)

    private fun remindIntent(context: Context, id: Long, create: Boolean): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_REMIND).putExtra(EXTRA_TASK_ID, id)
        val flags = PendingIntent.FLAG_IMMUTABLE or
            if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context, id.toInt(), intent, flags)
    }

    internal fun isRemind(intent: Intent) = intent.action == ACTION_REMIND
}

/** Shows the reminder notification, and handles its "Done" button. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L)
        if (id < 0) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = context.repository
                when {
                    ReminderScheduler.isRemind(intent) -> {
                        val task = repo.getTask(id)
                        val today = LocalDate.now()
                        if (task != null && task.reminder && DailyLogic.isActiveOn(task, today) &&
                            id !in repo.doneIdsOn(today)
                        ) {
                            notify(context, id, task.title, timeLine(context, task)
                                ?: context.getString(blockLabel(task.block)), taskColor(task.colorIndex).toArgb())
                        }
                        ReminderScheduler.sync(context, repo) // arm the next one
                    }
                    intent.action == ReminderScheduler.ACTION_DONE -> {
                        NotificationManagerCompat.from(context).cancel(id.toInt())
                        repo.markDone(id) // also refreshes widgets
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun notify(context: Context, id: Long, title: String, text: String, color: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val done = PendingIntent.getBroadcast(
            context, id.toInt(),
            Intent(context, ReminderReceiver::class.java)
                .setAction(ReminderScheduler.ACTION_DONE).putExtra(ReminderScheduler.EXTRA_TASK_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(color)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.mark_done), done)
            .build()
        NotificationManagerCompat.from(context).notify(id.toInt(), notification)
    }
}
