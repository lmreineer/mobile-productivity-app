package com.example.mobile_productivity_app

import android.view.View
import android.widget.LinearLayout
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
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.todayTasksTitle)).check(matches(withText(LocalDate.now().taskHeading())))
            onView(withId(R.id.addTaskFab)).perform(click())
            onView(withId(R.id.etTaskName)).perform(replaceText("   "))
            onView(withId(android.R.id.button1)).perform(click())
            onView(withId(R.id.etTaskName)).check(matches(isDisplayed()))

            val name = "12345678901234567890"
            onView(withId(R.id.etTaskName)).perform(replaceText(name + "1"))
            onView(withId(R.id.etTaskName)).check(matches(withText(name)))
            onView(withId(android.R.id.button1)).perform(click())
            onView(withId(R.id.task_template_name)).check(matches(withText(name)))
            onView(withId(R.id.task_template_checkbox)).check(matches(withContentDescription(name)))
            onView(withId(R.id.task_template_date)).check(matches(withText(R.string.scheduled_today)))
        }
    }

    @Test
    fun searchUsesBlackTextAndClosesOnEveryTab() {
        ActivityScenario.launch(MainActivity::class.java).use {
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
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.nav_calendar)).perform(click())
            scenario.recreate()
            onView(withId(R.id.nav_calendar)).check(matches(isSelected()))
            onView(withId(R.id.calendarPage)).check(matches(isDisplayed()))
            onView(withId(R.id.nav_settings)).perform(click())
            scenario.recreate()
            onView(withId(R.id.settingsPage)).check(matches(isDisplayed()))
            onView(withId(R.id.nav_tasks)).perform(click())
            onView(withId(R.id.btnCompleted)).perform(click())
            onView(withText(R.string.no_completed_tasks)).check(matches(isDisplayed()))
            scenario.recreate()
            onView(withText(R.string.no_completed_tasks)).check(matches(isDisplayed()))
            onView(withId(R.id.completedPage)).check(matches(isDisplayed()))
            onView(withText(R.string.completed_tasks)).check(matches(isDisplayed()))
        }
    }

    @Test
    fun completedListScrollsToTheLastCard() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            repeat(10) { index ->
                onView(withId(R.id.addTaskFab)).perform(click())
                onView(withId(R.id.etTaskName)).perform(replaceText("Task $index"))
                onView(withId(android.R.id.button1)).perform(click())
                onView(withContentDescription("Task $index")).perform(click())
                awaitCompletedCount(scenario, index + 1)
            }
            onView(withId(R.id.btnCompleted)).perform(click())
            onView(withText("Task 9")).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withText("Task 0")).perform(scrollTo()).check(matches(isDisplayed()))
        }
    }

    @Test
    fun completionLocksTheCheckboxAndMovesExactlyOneCard() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.examCheckbox)).check(matches(withContentDescription(R.string.study_for_final_exam)))
            scenario.onActivity { activity ->
                val checkbox = activity.findViewById<View>(R.id.groceriesCheckbox)
                checkbox.performClick()
                assertFalse(checkbox.isEnabled)
            }
            onView(withId(R.id.btnCompleted)).perform(click())
            awaitCompletedCount(scenario, 1)
            onView(withId(R.id.noCompletedTasksMessage))
                .check(matches(withEffectiveVisibility(Visibility.GONE)))
            onView(withId(R.id.groceriesCheckbox)).check(matches(isChecked()))
            onView(withId(R.id.groceriesTextView)).check(matches(isDisplayed()))
        }
    }

    private fun awaitCompletedCount(scenario: ActivityScenario<MainActivity>, expected: Int) {
        // Wait for the fade to finish without assuming a device animation speed.
        val deadline = android.os.SystemClock.uptimeMillis() + 3000
        var count = 0
        while (count < expected && android.os.SystemClock.uptimeMillis() < deadline) {
            android.os.SystemClock.sleep(50)
            scenario.onActivity {
                count = it.findViewById<LinearLayout>(R.id.completedSection).childCount
            }
        }
        assertEquals(expected, count)
    }
}
