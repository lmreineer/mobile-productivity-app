package com.example.mobile_productivity_app

import android.view.View
import android.widget.DatePicker
import android.widget.LinearLayout
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom
import androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withTagKey
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.equalTo
import org.junit.Assert.assertTrue
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

internal fun enter(name: String) {
    onView(withId(R.id.addTaskFab)).perform(click())
    onView(withId(R.id.etTaskName)).perform(replaceText(name), closeSoftKeyboard())
}

internal fun chooseDate(date: LocalDate) {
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

internal fun submit(scenario: ActivityScenario<MainActivity>) {
    onView(withId(android.R.id.button1)).perform(click())
    scenario.awaitSave()
}

internal fun onCard(id: Long, viewId: Int) = onView(
    allOf(withId(viewId), isDescendantOfA(withTagKey(R.id.task_record_id, equalTo<Any>(id))))
)

internal fun MainActivity.cardIds(container: Int) =
    findViewById<LinearLayout>(container).children.map { it.getTag(R.id.task_record_id) }.toList()

internal fun ActivityScenario<MainActivity>.awaitLists(
    active: List<Long> = emptyList(),
    completed: List<Long> = emptyList()
) {
    awaitUi("Active IDs $active and completed IDs $completed") { activity ->
        with(activity) {
            !findViewById<View>(R.id.loadingTasks).isVisible &&
                !findViewById<View>(R.id.loadingCompletedTasks).isVisible &&
                !findViewById<View>(R.id.retryTasks).isVisible &&
                !findViewById<View>(R.id.retryCompletedTasks).isVisible &&
                findViewById<View>(R.id.noTasksMessage).isVisible == active.isEmpty() &&
                findViewById<View>(R.id.noCompletedTasksMessage).isVisible == completed.isEmpty() &&
                cardIds(R.id.tasksContainer) == active && cardIds(R.id.completedSection) == completed
        }
    }
}

// Room invalidation, query delivery and the checkbox fade can all finish after a write.
internal fun ActivityScenario<MainActivity>.awaitUi(
    description: String,
    ready: (MainActivity) -> Boolean
) {
    val rendered = CountDownLatch(1)
    lateinit var check: Runnable
    onActivity { activity ->
        val root = activity.window.decorView
        check = object : Runnable {
            override fun run() {
                if (ready(activity)) rendered.countDown() else root.postOnAnimation(this)
            }
        }
        check.run()
    }
    try {
        assertTrue("Timed out waiting for $description", rendered.await(10, TimeUnit.SECONDS))
    } finally {
        onActivity { it.window.decorView.removeCallbacks(check) }
    }
}
