package com.example.mobile_productivity_app

import android.content.Context
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.mobile_productivity_app.TaskCreationViewModel.State
import com.example.mobile_productivity_app.data.TaskRepository
import com.example.mobile_productivity_app.data.local.AppDatabase
import com.example.mobile_productivity_app.data.local.TaskDao
import org.junit.Assert.assertTrue
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal class TaskDialogDatabase : AutoCloseable {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val filename = "add-task-${UUID.randomUUID()}.db"
    var database = AppDatabase.open(context, filename)
        private set

    fun launch(dao: TaskDao = database.taskDao()): ActivityScenario<MainActivity> {
        val repository = TaskRepository(dao, context.resources.getInteger(R.integer.task_name_limit))
        val factory = viewModelFactory {
            initializer { TaskCreationViewModel(repository) }
        }
        // Seed the activity's store before opening Add. The dialog reuses this model on rotation.
        return ActivityScenario.launch(MainActivity::class.java).onActivity {
            ViewModelProvider(it, factory)[TaskCreationViewModel::class.java]
        }
    }

    fun reopen() {
        database.close()
        database = AppDatabase.open(context, filename)
    }

    override fun close() {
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
