package com.example.mobile_productivity_app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun findById(id: Long): TaskEntity?

    @Query("UPDATE tasks SET name = :name, scheduled_epoch_day = :scheduledDate WHERE id = :id")
    suspend fun update(id: Long, name: String, scheduledDate: LocalDate): Int

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("UPDATE tasks SET isCompleted = 1 WHERE id = :id AND isCompleted = 0")
    suspend fun markCompleted(id: Long): Int

    @Query("SELECT * FROM tasks WHERE isCompleted = :completed ORDER BY id DESC")
    fun observeTasks(completed: Boolean): Flow<List<TaskEntity>>
}
