package com.example.mobile_productivity_app

import android.util.Log
import android.view.View
import android.widget.DatePicker
import android.widget.LinearLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mobile_productivity_app.data.local.TaskDao
import com.example.mobile_productivity_app.data.local.TaskEntity
import kotlinx.coroutines.CompletableDeferred
import org.hamcrest.Matchers.not
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class TaskCreationTest {
    @Test
    fun selectedDateAndExactNameSurviveDatabaseReopen() {
        val name = "  Study Room  "
        val date = LocalDate.now().plusDays(1)
        TaskDialogDatabase().use { store ->
            var cardId = 0L
            store.launch().use { scenario ->
                enter(name)
                chooseDate(date)
                submit(scenario)
                cardId = store.rows().single().id
                assertTrue(cardId > 0)
                scenario.awaitLists(active = listOf(cardId))
                onCard(cardId, R.id.task_template_name)
                    .check(matches(withText(name))).check(matches(isDisplayed()))
                onCard(cardId, R.id.task_template_date).check(matches(withText(R.string.scheduled_tomorrow)))
                onCard(cardId, R.id.task_template_checkbox).check(matches(withContentDescription(name)))
                scenario.onActivity {
                    val card = it.findViewById<LinearLayout>(R.id.tasksContainer).getChildAt(0)
                    assertEquals(date, card.tag)
                    assertEquals(cardId, card.getTag(R.id.task_record_id))
                }
            }
            store.reopen()
            val row = store.rows().single()
            assertEquals(TaskEntity(cardId, name, date, isCompleted = false), row)
            Log.i("TaskCreationTest", "Reopened isolated database: $row")
        }
    }

    @Test
    fun blankAndCancelledDraftsWriteNothing() {
        TaskDialogDatabase().use { store ->
            store.launch().use { scenario ->
                scenario.awaitLists()
                enter("   ")
                onView(withId(android.R.id.button1)).perform(click())
                onView(withId(R.id.etTaskName)).check(matches(isDisplayed()))
                assertTrue(store.rows().isEmpty())
                onView(withId(R.id.etTaskName)).perform(replaceText("Cancel me"), closeSoftKeyboard())
                onView(withId(android.R.id.button2)).perform(click())
                onView(withId(R.id.etTaskName)).check(doesNotExist())
                onView(withId(R.id.task_template_name)).check(doesNotExist())
                assertTrue(store.rows().isEmpty())
            }
        }
    }

    @Test
    fun duplicateNamesGetDistinctIdsAndDefaultToToday() {
        TaskDialogDatabase().use { store ->
            store.launch().use { scenario ->
                val today = LocalDate.now()
                repeat(2) {
                    enter("Read")
                    submit(scenario)
                }
                val rows = store.rows()
                assertEquals(2, rows.size)
                assertTrue(rows.all { it.id > 0 && it.name == "Read" && it.scheduledDate == today })
                assertNotEquals(rows.first().id, rows.last().id)
                scenario.awaitLists(active = rows.map { it.id }.reversed())
                for (row in rows) {
                    onCard(row.id, R.id.task_template_name).check(matches(withText(row.name)))
                    onCard(row.id, R.id.task_template_date).check(matches(withText(R.string.scheduled_today)))
                }
            }
        }
    }

    @Test
    fun repeatedClicksAndRecreationDuringSaveInsertOnce() {
        TaskDialogDatabase().use { store ->
            val gate = CompletableDeferred<Unit>()
            val real = store.database.taskDao()
            val delayed = object : TaskDao by real {
                var calls = 0
                override suspend fun insert(task: TaskEntity): Long {
                    calls++
                    gate.await()
                    return real.insert(task)
                }
            }
            store.launch(delayed).use { scenario ->
                enter("Pending")
                onView(withId(android.R.id.button1)).perform(object : ViewAction {
                    override fun getConstraints() = isDisplayed()
                    override fun getDescription() = "Invoke Add twice before Room can finish"
                    override fun perform(uiController: UiController, view: View) {
                        view.performClick()
                        view.performClick()
                    }
                })
                scenario.recreate()
                onView(withId(android.R.id.button1)).check(matches(not(isEnabled())))
                onView(withId(android.R.id.button2)).check(matches(not(isEnabled())))
                onView(withId(R.id.etTaskName)).check(matches(withText("Pending")))
                assertTrue(store.rows().isEmpty())
                scenario.onActivity {
                    assertEquals(1, delayed.calls)
                    assertNull(it.findViewById<View>(R.id.task_template_name))
                }
                gate.complete(Unit)
                scenario.awaitSave()
                val row = store.rows().single()
                scenario.awaitLists(active = listOf(row.id))
                onCard(row.id, R.id.task_template_name).check(matches(withText("Pending")))
                assertEquals("Pending", row.name)
                assertEquals(1, delayed.calls)
            }
        }
    }

    @Test
    fun saveFinishingAfterDialogDismissalStillRendersOnce() {
        TaskDialogDatabase().use { store ->
            val gate = CompletableDeferred<Unit>()
            val real = store.database.taskDao()
            val delayed = object : TaskDao by real {
                override suspend fun insert(task: TaskEntity): Long {
                    gate.await()
                    return real.insert(task)
                }
            }
            store.launch(delayed).use { scenario ->
                enter("Background save")
                onView(withId(android.R.id.button1)).perform(click())
                scenario.onActivity {
                    (it.supportFragmentManager.findFragmentByTag("addTask") as AddTaskDialog).dismissNow()
                }
                gate.complete(Unit)
                scenario.awaitSave()
                val id = store.rows().single().id
                scenario.awaitLists(active = listOf(id))
                onCard(id, R.id.task_template_name).check(matches(withText("Background save")))
                onView(withId(R.id.addTaskFab)).perform(click())
                onView(withId(R.id.etTaskName)).check(matches(withText("")))
                onView(withId(android.R.id.button2)).perform(click())
            }
        }
    }

    @Test
    fun rejectedInsertKeepsDraftForRetry() {
        val date = LocalDate.now().plusDays(1)
        TaskDialogDatabase().use { store ->
            val db = store.database.openHelper.writableDatabase
            db.execSQL("CREATE TRIGGER reject_insert BEFORE INSERT ON tasks " +
                "BEGIN SELECT RAISE(ABORT, 'test write failure'); END")
            store.launch().use { scenario ->
                enter("Retry")
                chooseDate(date)
                submit(scenario)
                onView(withId(R.id.taskSaveError)).check(matches(withText(R.string.task_save_failed)))
                    .check(matches(isDisplayed()))
                onView(withId(R.id.etTaskName)).check(matches(withText("Retry")))
                onView(withId(R.id.btnSelectDate)).check(matches(withText(R.string.scheduled_tomorrow)))
                onView(withId(android.R.id.button1)).check(matches(isEnabled()))
                scenario.onActivity { assertNull(it.findViewById<View>(R.id.task_template_name)) }
                assertTrue(store.rows().isEmpty())

                db.execSQL("DROP TRIGGER reject_insert")
                submit(scenario)
                val row = store.rows().single()
                scenario.awaitLists(active = listOf(row.id))
                onCard(row.id, R.id.task_template_name).check(matches(withText("Retry")))
                assertEquals("Retry", row.name)
                assertEquals(date, row.scheduledDate)
            }
        }
    }

    private fun enter(name: String) {
        onView(withId(R.id.addTaskFab)).perform(click())
        onView(withId(R.id.etTaskName)).perform(replaceText(name), closeSoftKeyboard())
    }

    private fun chooseDate(date: LocalDate) {
        onView(withId(R.id.btnSelectDate)).perform(click())
        onView(isAssignableFrom(DatePicker::class.java)).perform(object : ViewAction {
            override fun getConstraints() = isAssignableFrom(DatePicker::class.java)
            override fun getDescription() = "Select $date in the platform date picker"
            override fun perform(uiController: UiController, view: View) {
                (view as DatePicker).updateDate(date.year, date.monthValue - 1, date.dayOfMonth)
            }
        })
        onView(withId(android.R.id.button1)).perform(click())
    }

    private fun submit(scenario: ActivityScenario<MainActivity>) {
        onView(withId(android.R.id.button1)).perform(click())
        scenario.awaitSave()
    }
}
