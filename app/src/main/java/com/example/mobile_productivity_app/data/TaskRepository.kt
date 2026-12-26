package com.example.mobile_productivity_app.data

import android.content.Context
import com.example.mobile_productivity_app.R
import com.example.mobile_productivity_app.data.local.AppDatabase
import com.example.mobile_productivity_app.data.local.TaskDao
import com.example.mobile_productivity_app.data.local.TaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class TaskRepository(
    private val dao: TaskDao,
    private val nameLimit: Int
) {
    suspend fun create(name: String, scheduledDate: LocalDate): Long {
        validateName(name)
        return dao.insert(TaskEntity(name = name, scheduledDate = scheduledDate))
    }

    suspend fun findById(id: Long): TaskEntity? = dao.findById(id)

    suspend fun edit(id: Long, name: String, scheduledDate: LocalDate): Int {
        validateName(name)
        return dao.update(id, name, scheduledDate)
    }

    suspend fun delete(id: Long): Int = dao.delete(id)

    suspend fun markCompleted(id: Long): Int = dao.markCompleted(id)

    fun observeTasks(completed: Boolean): Flow<List<TaskEntity>> = dao.observeTasks(completed)

    private fun validateName(name: String) {
        require(name.isNotBlank()) { "Task name cannot be blank." }
        require(name.length <= nameLimit) { "Task name exceeds $nameLimit characters." }
    }

    companion object {
        fun from(context: Context): TaskRepository = TaskRepository(
            AppDatabase.getInstance(context).taskDao(),
            context.resources.getInteger(R.integer.task_name_limit)
        )
    }
}
