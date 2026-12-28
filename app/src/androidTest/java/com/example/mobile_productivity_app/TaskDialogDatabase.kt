package com.example.mobile_productivity_app

import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.mobile_productivity_app.TaskCreationViewModel.State
import com.example.mobile_productivity_app.data.TaskRepository
import com.example.mobile_productivity_app.data.local.AppDatabase
import com.example.mobile_productivity_app.data.local.TaskDao
import com.example.mobile_productivity_app.data.local.TaskEntity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal class TaskDialogDatabase : AutoCloseable {
    private val context = ApplicationProvider.getApplicationContext<TestProductivityApplication>()
    private val filename = "add-task-${UUID.randomUUID()}.db"
    var database = AppDatabase.open(context, filename)
        private set

    fun launch(dao: TaskDao = database.taskDao()): ActivityScenario<MainActivity> {
        context.testRepository = TaskRepository(dao, context.resources.getInteger(R.integer.task_name_limit))
        return ActivityScenario.launch(MainActivity::class.java)
    }

    fun insert(name: String, date: LocalDate, completed: Boolean = false): TaskEntity = runBlocking {
        val task = TaskEntity(name = name, scheduledDate = date, isCompleted = completed)
        val id = withTimeout(5_000) { database.taskDao().insert(task) }
        task.copy(id = id)
    }

    // Inspect all rows directly, independently of the card and repository filters.
    fun rows(): List<TaskEntity> {
        val sql = "SELECT id, name, scheduled_epoch_day, isCompleted FROM tasks ORDER BY id"
        return database.openHelper.readableDatabase.query(sql).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(TaskEntity(cursor.getLong(0), cursor.getString(1),
                        LocalDate.ofEpochDay(cursor.getLong(2)), cursor.getInt(3) != 0))
                }
            }
        }
    }

    fun reopen() {
        context.testRepository = null
        database.close()
        database = AppDatabase.open(context, filename)
    }

    override fun close() {
        context.testRepository = null
        database.close()
        context.deleteDatabase(filename)
    }
}

internal fun ActivityScenario<MainActivity>.awaitSave() {
    val finished = CountDownLatch(1)
    onActivity { activity ->
        val model = ViewModelProvider(activity)[TaskCreationViewModel::class.java]
        model.state.observe(activity, object : Observer<State> {
            override fun onChanged(value: State) {
                if (value != State.Saving) {
                    model.state.removeObserver(this)
                    finished.countDown()
                }
            }
        })
    }
    assertTrue("Task save did not finish", finished.await(10, TimeUnit.SECONDS))
}
