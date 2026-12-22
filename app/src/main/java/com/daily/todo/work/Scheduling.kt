package com.daily.todo.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.daily.todo.data.DailyLogic
import com.daily.todo.repository
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Redraws the widgets at midnight, 12:00 and 17:00 (when the day or time block changes)
 * and reschedules reminders. Ticks are stored by date, so if this runs late (phone off,
 * battery saver) nothing is wrong; the widget is just redrawn a little later.
 */
class BoundaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.repository.refresh()
        BoundaryScheduler.scheduleNext(applicationContext)
        return Result.success()
    }
}

object BoundaryScheduler {
    private const val WORK_NAME = "daily_boundary_refresh"

    /** (Re)schedules the next run. Call on app start, widget added, boot and clock changes. */
    fun schedule(context: Context) = enqueue(context, ExistingWorkPolicy.REPLACE)

    /** Used by the worker itself: queues the next run after the current one finishes. */
    internal fun scheduleNext(context: Context) = enqueue(context, ExistingWorkPolicy.APPEND_OR_REPLACE)

    private fun enqueue(context: Context, policy: ExistingWorkPolicy) {
        val now = ZonedDateTime.now()
        val delay = Duration.between(now, DailyLogic.nextBoundary(now)).toMillis() + 30_000L
        val request = OneTimeWorkRequestBuilder<BoundaryWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, policy, request)
    }
}

/** One-off refresh of widgets and reminders. */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.repository.refresh()
        return Result.success()
    }
}

/**
 * After a reboot, app update or clock/time-zone change: redraw widgets, re-arm reminders
 * (alarms are cleared on reboot) and recompute the next boundary run.
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                BoundaryScheduler.schedule(context)
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "daily_refresh_now",
                    ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<RefreshWorker>().build(),
                )
            }
        }
    }
}
