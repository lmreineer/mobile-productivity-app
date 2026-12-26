package com.example.mobile_productivity_app.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mobile_productivity_app.R
import com.example.mobile_productivity_app.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TaskPersistenceTest {
    @Test
    fun completedTaskSurvivesCloseAndReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val filename = "persistence-${UUID.randomUUID()}.db"
        val limit = context.resources.getInteger(R.integer.task_name_limit)
        val date = LocalDate.of(2027, 1, 1)
        val name = "Submit project"

        suspend fun <T> withRepository(block: suspend (TaskRepository) -> T): T {
            val database = AppDatabase.open(context, filename)
            try {
                return block(TaskRepository(database.taskDao(), limit))
            } finally {
                database.close()
            }
        }

        try {
            val id = withRepository { repository ->
                val initial = withTimeout(5_000) { repository.observeTasks(false).first() }
                assertTrue(initial.isEmpty())
                val insertedId = repository.create(name, date)
                assertTrue(insertedId > 0L)
                assertEquals(1, repository.markCompleted(insertedId))
                insertedId
            }

            withRepository { repository ->
                val expected = TaskEntity(id, name, date, isCompleted = true)
                assertEquals(expected, repository.findById(id))
            }
        } finally {
            context.deleteDatabase(filename)
        }
    }
}
