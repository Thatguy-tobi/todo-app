package com.daily.todo

import android.app.Application
import android.content.Context
import com.daily.todo.data.DailyDatabase
import com.daily.todo.data.TaskRepository
import com.daily.todo.reminder.ReminderScheduler
import com.daily.todo.work.BoundaryScheduler

class DailyApp : Application() {
    val database by lazy { DailyDatabase.create(this) }
    val repository by lazy { TaskRepository(this, database.taskDao()) }

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.createChannel(this)
        BoundaryScheduler.schedule(this)
    }
}

val Context.repository: TaskRepository
    get() = (applicationContext as DailyApp).repository
