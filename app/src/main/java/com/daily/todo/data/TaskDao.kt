package com.daily.todo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TaskDao {
    // ---- tasks ----

    @Query("SELECT * FROM tasks ORDER BY position, id")
    fun observeTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY position, id")
    suspend fun getTasks(): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getTask(id: Long): Task?

    @Query("SELECT COALESCE(MAX(position), -1) FROM tasks")
    suspend fun maxPosition(): Int

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int

    @Insert
    suspend fun insert(task: Task): Long

    @Insert
    suspend fun insertAll(tasks: List<Task>)

    @Update
    suspend fun update(task: Task)

    @Query("UPDATE tasks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Transaction
    suspend fun reorder(idsInOrder: List<Long>) {
        idsInOrder.forEachIndexed { index, id -> setPosition(id, index) }
    }

    // ---- ticks (history) ----

    @Query("SELECT * FROM completions")
    fun observeCompletions(): Flow<List<Completion>>

    @Query("SELECT * FROM completions")
    suspend fun getCompletions(): List<Completion>

    @Query("SELECT taskId FROM completions WHERE date = :date")
    suspend fun doneIdsOn(date: LocalDate): List<Long>

    @Query("SELECT EXISTS(SELECT 1 FROM completions WHERE taskId = :taskId AND date = :date)")
    suspend fun isDone(taskId: Long, date: LocalDate): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(completion: Completion)

    @Query("DELETE FROM completions WHERE taskId = :taskId AND date = :date")
    suspend fun deleteCompletion(taskId: Long, date: LocalDate)
}
