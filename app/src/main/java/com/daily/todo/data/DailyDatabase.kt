package com.daily.todo.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate

@Database(entities = [Task::class, Completion::class], version = 3, exportSchema = false)
@TypeConverters(DateConverters::class)
abstract class DailyDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    companion object {
        fun create(context: Context): DailyDatabase =
            Room.databaseBuilder(context, DailyDatabase::class.java, "daily.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(SeedCallback)
                .build()
    }

    /** Seeds the default activities once, when the database file is first created. */
    private object SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            val today = LocalDate.now().toEpochDay()
            DEFAULT_TASKS.forEachIndexed { index, d ->
                val values = ContentValues().apply {
                    put("title", d.title)
                    put("recurring", 1)
                    put("startDate", today)
                    putNull("endDate")
                    put("position", index)
                    put("colorIndex", index % TASK_COLOR_COUNT)
                    put("block", d.block.name)
                    put("timeMinutes", d.timeMinutes)
                    put("durationMinutes", d.durationMinutes)
                    put("reminder", 0)
                }
                db.insert("tasks", SQLiteDatabase.CONFLICT_NONE, values)
            }
        }
    }
}

/**
 * Version 1 stored only the last day each task was ticked. Version 2 keeps every tick
 * (history), soft-deletes tasks, and adds colour, time block, time, duration and reminder.
 * Existing tasks and today's ticks are kept.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tasks_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `recurring` INTEGER NOT NULL, `startDate` INTEGER NOT NULL, " +
                "`endDate` INTEGER, `position` INTEGER NOT NULL, `colorIndex` INTEGER NOT NULL, " +
                "`block` TEXT NOT NULL, `timeMinutes` INTEGER, `durationMinutes` INTEGER, " +
                "`reminder` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO tasks_new (id, title, recurring, startDate, endDate, position, colorIndex, " +
                "block, timeMinutes, durationMinutes, reminder) " +
                "SELECT id, title, recurring, createdDate, " +
                "CASE WHEN recurring = 0 THEN createdDate + 1 ELSE NULL END, " +
                "position, position % $TASK_COLOR_COUNT, 'ANYTIME', NULL, NULL, 0 FROM tasks"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `completions` (`taskId` INTEGER NOT NULL, " +
                "`date` INTEGER NOT NULL, PRIMARY KEY(`taskId`, `date`))"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_completions_date` ON `completions` (`date`)")
        db.execSQL(
            "INSERT INTO completions (taskId, date) " +
                "SELECT id, lastCompletedDate FROM tasks WHERE lastCompletedDate IS NOT NULL"
        )
        db.execSQL("DROP TABLE tasks")
        db.execSQL("ALTER TABLE tasks_new RENAME TO tasks")
        // Give the built-in activities their suggested time block, time and duration.
        DEFAULT_TASKS.forEach { d ->
            db.execSQL(
                "UPDATE tasks SET block = ?, timeMinutes = ?, durationMinutes = ? WHERE title = ?",
                arrayOf<Any?>(d.block.name, d.timeMinutes, d.durationMinutes, d.title),
            )
        }
    }
}

/**
 * Version 3 swaps the old sample list for your own routine. Old samples stop from today
 * (their history stays); routine activities that already exist are updated, missing ones
 * are added. Anything you added yourself is left alone.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val today = LocalDate.now().toEpochDay()
        val routineTitles = DEFAULT_TASKS.map { it.title.lowercase() }.toSet()

        OLD_SAMPLE_TITLES.filter { it.lowercase() !in routineTitles }.forEach { title ->
            db.execSQL(
                "UPDATE tasks SET endDate = ? WHERE lower(title) = lower(?) AND recurring = 1 " +
                    "AND (endDate IS NULL OR endDate > ?)",
                arrayOf<Any?>(today, title, today),
            )
        }

        var color = db.query("SELECT COUNT(*) FROM tasks").use { it.moveToFirst(); it.getInt(0) }
        DEFAULT_TASKS.forEachIndexed { index, d ->
            val position = index - 100 // routine first, in your order
            val existingId = db.query(
                "SELECT id FROM tasks WHERE lower(title) = lower(?) AND recurring = 1 AND endDate IS NULL",
                arrayOf<Any?>(d.title),
            ).use { if (it.moveToFirst()) it.getLong(0) else null }
            if (existingId != null) {
                db.execSQL(
                    "UPDATE tasks SET block = ?, timeMinutes = ?, durationMinutes = ?, position = ? WHERE id = ?",
                    arrayOf<Any?>(d.block.name, d.timeMinutes, d.durationMinutes, position, existingId),
                )
            } else {
                db.insert("tasks", SQLiteDatabase.CONFLICT_NONE, ContentValues().apply {
                    put("title", d.title)
                    put("recurring", 1)
                    put("startDate", today)
                    putNull("endDate")
                    put("position", position)
                    put("colorIndex", color++ % TASK_COLOR_COUNT)
                    put("block", d.block.name)
                    put("timeMinutes", d.timeMinutes)
                    put("durationMinutes", d.durationMinutes)
                    put("reminder", 0)
                })
            }
        }
    }
}
