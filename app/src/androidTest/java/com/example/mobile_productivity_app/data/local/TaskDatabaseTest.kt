package com.example.mobile_productivity_app.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mobile_productivity_app.R
import com.example.mobile_productivity_app.data.TaskRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class TaskDatabaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val limit = context.resources.getInteger(R.integer.task_name_limit)
    private val date = LocalDate.of(2026, 12, 31)
    private lateinit var database: AppDatabase
    private lateinit var repository: TaskRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = TaskRepository(database.taskDao(), limit)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun tasks(completed: Boolean) =
        withTimeout(5_000) { repository.observeTasks(completed).first() }

    @Test
    fun sameNameTasksStayIndependentThroughEditCompletionAndDeletion() = runBlocking {
        assertTrue(tasks(false).isEmpty())
        assertTrue(tasks(true).isEmpty())
        val firstId = repository.create("Study", date)
        val secondId = repository.create("Study", LocalDate.of(1969, 12, 31))
        assertTrue(firstId > 0L && secondId > firstId)
        val first = TaskEntity(firstId, "Study", date, isCompleted = false)
        val second = TaskEntity(secondId, "Study", LocalDate.of(1969, 12, 31), isCompleted = false)
        assertEquals(first, repository.findById(firstId))
        assertEquals(listOf(second, first), tasks(false))

        val edited = first.copy(name = " Study Kotlin ", scheduledDate = date.plusDays(1))
        assertEquals(1, repository.edit(firstId, edited.name, edited.scheduledDate))
        assertEquals(edited, repository.findById(firstId))
        assertEquals(1, repository.markCompleted(firstId))
        assertEquals(0, repository.markCompleted(firstId))
        assertEquals(listOf(second), tasks(false))
        assertEquals(listOf(edited.copy(isCompleted = true)), tasks(true))

        assertEquals(1, repository.delete(firstId))
        assertNull(repository.findById(firstId))
        assertEquals(0, repository.delete(firstId))
        assertEquals(0, repository.edit(firstId, "Missing", date))
        assertEquals(0, repository.markCompleted(firstId))
        assertTrue(tasks(true).isEmpty())
        assertEquals(listOf(second), tasks(false))
        assertEquals(second, repository.findById(secondId))
    }

    @Test
    fun activeObserverReceivesInsertAndCompletion() = runBlocking {
        withTimeout(10_000) {
            val active = repository.observeTasks(false).produceIn(this)
            try {
                assertTrue(active.receive().isEmpty())
                val id = repository.create("Review", date)
                assertEquals(listOf(TaskEntity(id, "Review", date)), active.receive())
                assertEquals(1, repository.markCompleted(id))
                assertTrue(active.receive().isEmpty())
            } finally {
                active.cancel()
            }
        }
    }

    @Test
    fun nameLimitAppliesToCreateAndEditWithoutChangingRejectedRecords() = runBlocking {
        val name = "a".repeat(limit)
        val id = repository.create(name, date)
        assertEquals(TaskEntity(id, name, date), repository.findById(id))
        val expected = TaskEntity(id, "b".repeat(limit), date)
        assertEquals(1, repository.edit(id, expected.name, date))
        assertEquals(expected, repository.findById(id))

        for (invalid in listOf("", "   ", name + "x")) {
            assertRejected { repository.create(invalid, date) }
            assertRejected { repository.edit(id, invalid, date.plusDays(1)) }
            assertEquals(listOf(expected), tasks(false))
            assertTrue(tasks(true).isEmpty())
        }
    }

    private suspend fun assertRejected(write: suspend () -> Unit) {
        try {
            write()
            fail("Expected an invalid name to be rejected")
        } catch (_: IllegalArgumentException) {
            // The repository rejects invalid names before executing SQL.
        }
    }
}
