package com.example.mobile_productivity_app

import android.view.View
import android.widget.LinearLayout
import androidx.core.view.children
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BaselineTest {
    @Test
    fun blankNameKeepsDialogOpenAndLengthLimitIsEnforced() {
        withTaskDialog { scenario, store ->
            onView(withId(R.id.todayTasksTitle)).check(matches(withText(LocalDate.now().taskHeading())))
            onView(withId(R.id.addTaskFab)).perform(click())
            onView(withId(R.id.etTaskName)).perform(replaceText("   "))
            onView(withId(android.R.id.button1)).perform(click())
            onView(withId(R.id.etTaskName)).check(matches(isDisplayed()))

            val name = "12345678901234567890"
            onView(withId(R.id.etTaskName)).perform(replaceText(name + "1"))
            onView(withId(R.id.etTaskName)).check(matches(withText(name)))
            onView(withId(android.R.id.button1)).perform(click())
            scenario.awaitSave()
            val id = store.rows().single().id
            scenario.awaitLists(active = listOf(id))
            onCard(id, R.id.task_template_name).check(matches(withText(name)))
            onCard(id, R.id.task_template_checkbox).check(matches(withContentDescription(name)))
            onCard(id, R.id.task_template_date).check(matches(withText(R.string.scheduled_today)))
        }
    }

    @Test
    fun searchUsesBlackTextAndClosesOnEveryTab() {
        withTaskDialog { scenario, _ ->
            scenario.awaitLists()
            for (tab in listOf(R.id.nav_tasks, R.id.nav_calendar, R.id.nav_settings)) {
                onView(withId(tab)).perform(click())
                onView(withId(R.id.action_search)).perform(click())
                onView(withId(androidx.appcompat.R.id.search_src_text))
                    .perform(replaceText("Study"), closeSoftKeyboard())
                    .check(matches(withText("Study")))
                    .check(matches(hasTextColor(R.color.black)))
                onView(withContentDescription(androidx.appcompat.R.string.abc_toolbar_collapse_description))
                    .perform(click())
                onView(withId(tab)).check(matches(isSelected()))
                onView(withId(R.id.action_search)).check(matches(isDisplayed()))
            }
        }
    }

    @Test
    fun navigationRestoresVisiblePageAndToolbar() {
        withTaskDialog { scenario, _ ->
            onView(withId(R.id.nav_calendar)).perform(click())
            scenario.recreate()
            onView(withId(R.id.nav_calendar)).check(matches(isSelected()))
            onView(withId(R.id.calendarPage)).check(matches(isDisplayed()))
            onView(withId(R.id.nav_settings)).perform(click())
            scenario.recreate()
            onView(withId(R.id.settingsPage)).check(matches(isDisplayed()))
            onView(withId(R.id.nav_tasks)).perform(click())
            onView(withId(R.id.btnCompleted)).perform(click())
            scenario.awaitLists()
            onView(withText(R.string.no_completed_tasks)).check(matches(isDisplayed()))
            scenario.recreate()
            scenario.awaitLists()
            onView(withText(R.string.no_completed_tasks)).check(matches(isDisplayed()))
            onView(withId(R.id.completedPage)).check(matches(isDisplayed()))
            onView(withText(R.string.completed_tasks)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun completedListScrollsToTheLastCard() {
        withTaskDialog { scenario, store ->
            val completed = mutableListOf<Long>()
            repeat(10) { index ->
                onView(withId(R.id.addTaskFab)).perform(click())
                onView(withId(R.id.etTaskName)).perform(replaceText("Task $index"))
                onView(withId(android.R.id.button1)).perform(click())
                scenario.awaitSave()
                val id = store.rows().last().id
                scenario.awaitLists(active = listOf(id), completed = completed)
                onCard(id, R.id.task_template_checkbox).perform(click())
                completed.add(0, id)
                scenario.awaitLists(completed = completed)
            }
            onView(withId(R.id.btnCompleted)).perform(click())
            onCard(completed.first(), R.id.task_template_name).perform(scrollTo())
                .check(matches(withText("Task 9"))).check(matches(isDisplayed()))
            onCard(completed.last(), R.id.task_template_name).perform(scrollTo())
                .check(matches(withText("Task 0"))).check(matches(isDisplayed()))
        }
    }

    @Test
    fun completionLocksTheCheckboxAndMovesExactlyOneCard() {
        TaskDialogDatabase().use { store ->
            val today = LocalDate.now()
            val groceries = store.insert("Buy groceries", today)
            val exam = store.insert("Study for final exam", today.plusDays(3))
            store.launch().use { scenario ->
                scenario.awaitLists(active = listOf(exam.id, groceries.id))
                onCard(exam.id, R.id.task_template_checkbox)
                    .check(matches(withContentDescription(exam.name)))
                scenario.onActivity { activity ->
                    val card = activity.findViewById<LinearLayout>(R.id.tasksContainer).children
                        .single { it.getTag(R.id.task_record_id) == groceries.id }
                    val checkbox = card.findViewById<View>(R.id.task_template_checkbox)
                    checkbox.performClick()
                    assertFalse(checkbox.isEnabled)
                }
                onView(withId(R.id.btnCompleted)).perform(click())
                scenario.awaitLists(active = listOf(exam.id), completed = listOf(groceries.id))
                onView(withId(R.id.noCompletedTasksMessage))
                    .check(matches(withEffectiveVisibility(Visibility.GONE)))
                onCard(groceries.id, R.id.task_template_checkbox).check(matches(isChecked()))
                onCard(groceries.id, R.id.task_template_name).check(matches(isDisplayed()))
                assertEquals(listOf(groceries.copy(isCompleted = true), exam), store.rows())
            }
        }
    }

    private fun withTaskDialog(block: (ActivityScenario<MainActivity>, TaskDialogDatabase) -> Unit) {
        TaskDialogDatabase().use { store -> store.launch().use { block(it, store) } }
    }
}
