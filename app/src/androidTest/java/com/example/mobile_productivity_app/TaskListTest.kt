package com.example.mobile_productivity_app

import android.database.sqlite.SQLiteException
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mobile_productivity_app.data.local.TaskDao
import com.example.mobile_productivity_app.data.local.TaskEntity
import com.google.android.material.checkbox.MaterialCheckBox
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class TaskListTest {
    private val today = LocalDate.now()

    @Test
    fun loadingThenEmptyListsDoNotCreateSamples() {
        TaskDialogDatabase().use { store ->
            val gate = CompletableDeferred<Unit>()
            val real = store.database.taskDao()
            val delayed = object : TaskDao by real {
                override fun observeTasks(completed: Boolean) = flow {
                    gate.await()
                    emitAll(real.observeTasks(completed))
                }
            }

            store.launch(delayed).use { scenario ->
                onView(withId(R.id.loadingTasks)).check(matches(isDisplayed()))
                onView(withId(R.id.noTasksMessage)).check(matches(withEffectiveVisibility(Visibility.GONE)))
                onView(withId(R.id.btnCompleted)).perform(click())
                onView(withId(R.id.loadingCompletedTasks)).check(matches(isDisplayed()))
                onView(withId(R.id.noCompletedTasksMessage))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)))

                gate.complete(Unit)
                scenario.awaitLists()
                onView(withText(R.string.no_completed_tasks)).check(matches(isDisplayed()))
                onView(withId(R.id.nav_tasks)).perform(click())
                onView(withText(R.string.no_active_tasks)).check(matches(isDisplayed()))
                assertTrue(store.rows().isEmpty())
            }
        }
    }

    @Test
    fun savedRowsAndOneDialogInsertSurviveNavigationRecreationAndFileReopen() {
        TaskDialogDatabase().use { store ->
            val before = listOf(
                store.insert("Review", today.minusDays(1)),
                store.insert("Review", today.plusDays(3), completed = true),
                store.insert("Review", today),
                store.insert("Plan", today.plusDays(1)),
                store.insert("Report", today.plusDays(9), completed = true)
            )
            val after = store.launch().use { scenario ->
                assertCards(scenario, before)
                onView(withId(R.id.addTaskFab)).perform(click())
                onView(withId(R.id.etTaskName)).perform(replaceText("Review"), closeSoftKeyboard())
                onView(withId(android.R.id.button1)).perform(click())
                scenario.awaitSave()
                val rows = store.rows()
                assertEquals(before.size + 1, rows.size)
                assertEquals(before, rows.dropLast(1))
                val added = rows.last()
                assertTrue(added.id > before.last().id)
                assertEquals(TaskEntity(added.id, "Review", today), added)
                assertCards(scenario, rows)
                onCard(added.id, R.id.task_template_name).check(matches(isDisplayed()))

                onView(withId(R.id.btnCompleted)).perform(click())
                onCard(before.last().id, R.id.task_template_name).check(matches(isDisplayed()))
                scenario.recreate()
                onView(withId(R.id.completedPage)).check(matches(isDisplayed()))
                assertCards(scenario, rows)
                onView(withId(R.id.nav_calendar)).perform(click())
                onView(withId(R.id.nav_settings)).perform(click())
                onView(withId(R.id.nav_tasks)).perform(click())
                assertCards(scenario, rows)
                rows
            }

            // Reopen the very same file with a new Room instance and a fresh activity.
            store.reopen()
            assertEquals(after, store.rows())
            store.launch().use { scenario ->
                assertCards(scenario, after)
                onCard(after.last().id, R.id.task_template_name).check(matches(isDisplayed()))
                onView(withId(R.id.btnCompleted)).perform(click())
                onCard(before.last().id, R.id.task_template_name).check(matches(isDisplayed()))
                assertEquals(after, store.rows())
            }
        }
    }

    private fun assertCards(scenario: ActivityScenario<MainActivity>, rows: List<TaskEntity>) {
        val active = rows.filterNot { it.isCompleted }.reversed()
        val completed = rows.filter { it.isCompleted }.reversed()
        scenario.awaitLists(active.map { it.id }, completed.map { it.id })
        scenario.onActivity { activity ->
            fun checkList(containerId: Int, expected: List<TaskEntity>) {
                val list = activity.findViewById<LinearLayout>(containerId)
                assertEquals(expected.size, list.childCount)
                expected.forEachIndexed { index, task ->
                    val card = list.getChildAt(index)
                    val name = card.findViewById<TextView>(R.id.task_template_name)
                    val date = card.findViewById<TextView>(R.id.task_template_date)
                    val checkbox = card.findViewById<MaterialCheckBox>(R.id.task_template_checkbox)
                    val label = when (task.scheduledDate) {
                        today -> activity.getString(R.string.scheduled_today)
                        today.plusDays(1) -> activity.getString(R.string.scheduled_tomorrow)
                        today.plusDays(3) -> activity.resources.getQuantityString(R.plurals.scheduled_in_days, 3, 3)
                        else -> task.scheduledDate.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy"))
                    }
                    assertEquals(task.id, card.getTag(R.id.task_record_id))
                    assertEquals(task.scheduledDate, card.tag)
                    assertEquals(label, date.text.toString())
                    assertEquals(task.name, name.text.toString())
                    assertEquals(task.name, checkbox.contentDescription.toString())
                    assertEquals(task.isCompleted, checkbox.isChecked)
                    assertEquals(!task.isCompleted, checkbox.isEnabled)
                    val gray = activity.getColor(R.color.task_secondary_text)
                    assertEquals(gray, date.currentTextColor)
                    if (task.isCompleted) {
                        assertEquals(gray, name.currentTextColor)
                        assertEquals(gray, checkbox.buttonTintList?.defaultColor)
                    } else {
                        assertEquals(activity.getColor(R.color.task_text), name.currentTextColor)
                    }
                }
            }
            checkList(R.id.tasksContainer, active)
            checkList(R.id.completedSection, completed)
        }
    }

    @Test
    fun firstReadAndLaterRefreshCanFailAndRetryIndependently() {
        TaskDialogDatabase().use { store ->
            val active = store.insert("Visible on retry", today)
            val completed = store.insert("Still visible", today, completed = true)
            val failRefresh = CompletableDeferred<Unit>()
            val real = store.database.taskDao()
            val failing = object : TaskDao by real {
                var activeReads = 0
                var completedReads = 0

                override fun observeTasks(completed: Boolean): Flow<List<TaskEntity>> = flow {
                    if (!completed && ++activeReads == 1) throw SQLiteException("Test startup failure")
                    if (completed && ++completedReads == 1) {
                        emit(real.observeTasks(true).first())
                        failRefresh.await()
                        throw SQLiteException("Test refresh failure")
                    }
                    emitAll(real.observeTasks(completed))
                }
            }

            store.launch(failing).use { scenario ->
                scenario.awaitUi("active read error and healthy completed list") {
                    it.findViewById<View>(R.id.retryTasks).isVisible &&
                        it.cardIds(R.id.completedSection) == listOf(completed.id)
                }
                onView(withId(R.id.noTasksMessage)).check(matches(withEffectiveVisibility(Visibility.GONE)))
                onView(withId(R.id.loadingTasks)).check(matches(withEffectiveVisibility(Visibility.GONE)))
                onView(withText(R.string.retry_active_tasks)).check(matches(isDisplayed())).perform(click())
                scenario.awaitLists(listOf(active.id), listOf(completed.id))
                onView(withId(R.id.btnCompleted)).perform(click())

                failRefresh.complete(Unit)
                scenario.awaitUi("completed refresh error") {
                    it.findViewById<View>(R.id.retryCompletedTasks).isVisible
                }
                onView(withId(R.id.noCompletedTasksMessage))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)))
                onCard(completed.id, R.id.task_template_name).check(matches(isDisplayed()))
                assertEquals(listOf(active, completed), store.rows())
                val newer = store.insert("Also complete", today, completed = true)
                onView(withText(R.string.retry_completed_tasks)).check(matches(isDisplayed())).perform(click())
                scenario.awaitLists(listOf(active.id), listOf(newer.id, completed.id))
                assertEquals(2, failing.activeReads)
                assertEquals(2, failing.completedReads)
                assertEquals(listOf(active, completed, newer), store.rows())
            }
        }
    }

    @Test
    fun readersStopWithTheActivityAndDoNotAccumulateOnNavigationOrRecreation() {
        TaskDialogDatabase().use { store ->
            val real = store.database.taskDao()
            val starts = AtomicInteger()
            val readers = AtomicInteger()
            val stopped = CountDownLatch(2)
            val counting = object : TaskDao by real {
                override fun observeTasks(completed: Boolean) = flow {
                    starts.incrementAndGet()
                    readers.incrementAndGet()
                    try {
                        emitAll(real.observeTasks(completed))
                    } finally {
                        readers.decrementAndGet()
                        stopped.countDown()
                    }
                }
            }

            store.launch(counting).use { scenario ->
                scenario.awaitLists()
                onView(withId(R.id.btnCompleted)).perform(click())
                onView(withId(R.id.nav_calendar)).perform(click())
                onView(withId(R.id.nav_tasks)).perform(click())
                assertEquals(2, starts.get())
                assertEquals(2, readers.get())

                scenario.moveToState(Lifecycle.State.CREATED)
                assertTrue("Room readers still running", stopped.await(10, TimeUnit.SECONDS))
                assertEquals(0, readers.get())
                val active = store.insert("Restart", today)
                scenario.moveToState(Lifecycle.State.RESUMED)
                scenario.awaitLists(active = listOf(active.id))
                assertEquals(4, starts.get())

                scenario.recreate()
                val done = store.insert("New result", today, completed = true)
                scenario.awaitLists(listOf(active.id), listOf(done.id))
                assertEquals(6, starts.get())
                assertEquals(2, readers.get())
            }
        }
    }

    @Test
    fun temporaryCheckSurvivesInsertsAndRecreationWithoutWritingCompletion() {
        TaskDialogDatabase().use { store ->
            val done = store.insert("Review", today, completed = true)
            val checked = store.insert("Review", today)
            store.launch().use { scenario ->
                scenario.awaitLists(listOf(checked.id), listOf(done.id))
                onCard(checked.id, R.id.task_template_checkbox).perform(click())
                val added = store.insert("Review", today.plusDays(1))
                val visibleDone = listOf(checked.id, done.id)
                scenario.awaitLists(listOf(added.id), visibleDone)
                scenario.recreate()
                scenario.awaitLists(listOf(added.id), visibleDone)
                onView(withId(R.id.btnCompleted)).perform(click())
                onCard(checked.id, R.id.task_template_checkbox).check(matches(isChecked()))

                scenario.moveToState(Lifecycle.State.CREATED)
                val later = store.insert("While stopped", today)
                scenario.moveToState(Lifecycle.State.RESUMED)
                scenario.awaitLists(listOf(later.id, added.id), visibleDone)
                assertEquals(listOf(done, checked, added, later), store.rows())
            }

            // A new activity session should reflect only the persisted completion.
            val rows = store.rows()
            store.launch().use { scenario -> assertCards(scenario, rows) }
        }
    }
}
