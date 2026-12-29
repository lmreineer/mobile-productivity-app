package com.example.mobile_productivity_app

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mobile_productivity_app.TaskList.Status
import com.example.mobile_productivity_app.TaskListsViewModel.Completion
import com.example.mobile_productivity_app.data.local.TaskEntity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private lateinit var topAppBar: MaterialToolbar
    private lateinit var btnCompleted: MaterialButton
    private lateinit var scrollView: ScrollView
    private lateinit var completedSection: LinearLayout
    private lateinit var todayTasksTitle: TextView
    private lateinit var addTaskFab: FloatingActionButton
    private lateinit var tasksContainer: LinearLayout
    private lateinit var noTasksMessage: TextView
    private lateinit var noCompletedTasksMessage: TextView
    private lateinit var bottomNavigation: BottomNavigationView
    private lateinit var settingsPage: LinearLayout
    private lateinit var calendarPage: ScrollView
    private lateinit var completedPage: ScrollView
    private lateinit var calendarDateTitle: TextView
    private lateinit var monthCalendarView: CalendarView

    internal val taskRepository get() = (application as ProductivityApplication).taskRepository
    private val taskLists by viewModels<TaskListsViewModel> {
        viewModelFactory { initializer { TaskListsViewModel(taskRepository) } }
    }

    private var selectedDate: LocalDate? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        topAppBar = findViewById(R.id.topAppBar)
        btnCompleted = findViewById(R.id.btnCompleted)
        scrollView = findViewById(R.id.scrollView)
        completedSection = findViewById(R.id.completedSection)
        todayTasksTitle = findViewById(R.id.todayTasksTitle)
        addTaskFab = findViewById(R.id.addTaskFab)
        tasksContainer = findViewById(R.id.tasksContainer)
        noTasksMessage = findViewById(R.id.noTasksMessage)
        noCompletedTasksMessage = findViewById(R.id.noCompletedTasksMessage)
        bottomNavigation = findViewById(R.id.bottomNavigation)
        settingsPage = findViewById(R.id.settingsPage)
        calendarPage = findViewById(R.id.calendarPage)
        completedPage = findViewById(R.id.completedPage)
        calendarDateTitle = findViewById(R.id.calendarDateTitle)
        monthCalendarView = findViewById(R.id.monthCalendarView)

        btnCompleted.setOnClickListener { showPage(R.id.nav_tasks, completed = true) }
        topAppBar.setNavigationOnClickListener { showPage(R.id.nav_tasks) }
        addTaskFab.setOnClickListener {
            AddTaskDialog().showNow(supportFragmentManager, "addTask")
        }
        findViewById<View>(R.id.retryTasks).setOnClickListener { taskLists.active.retry() }
        findViewById<View>(R.id.retryCompletedTasks).setOnClickListener { taskLists.completed.retry() }
        renderTaskLists()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { taskLists.active.collect(::renderTaskLists) }
                launch { taskLists.completed.collect(::renderTaskLists) }
                launch { taskLists.completions.collect { renderTaskLists() } }
            }
        }

        selectedDate = savedInstanceState?.getString("selectedDate")?.let { LocalDate.parse(it) }
        val date = selectedDate ?: LocalDate.now()
        monthCalendarView.date = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        updateCalendarTitle(date)
        monthCalendarView.setOnDateChangeListener { _, year, month, day ->
            val selection = LocalDate.of(year, month + 1, day)
            selectedDate = selection
            updateCalendarTitle(selection)
        }

        val page = savedInstanceState?.getInt("page", R.id.nav_tasks) ?: R.id.nav_tasks
        bottomNavigation.selectedItemId = page
        showPage(page, savedInstanceState?.getBoolean("completed") == true)
        bottomNavigation.setOnItemSelectedListener {
            showPage(it.itemId)
            true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("page", bottomNavigation.selectedItemId)
        outState.putBoolean("completed", completedPage.isVisible)
        outState.putString("selectedDate", selectedDate?.toString())
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        todayTasksTitle.text = LocalDate.now().taskHeading()
        for (container in listOf(tasksContainer, completedSection)) {
            container.children.forEach { card ->
                val date = card.tag as? LocalDate ?: return@forEach
                card.findViewById<TextView>(R.id.task_template_date).text = getRelativeDateString(date)
            }
        }
    }

    private fun updateCalendarTitle(date: LocalDate) {
        calendarDateTitle.text = date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy"))
    }

    private fun showPage(page: Int, completed: Boolean = false) {
        val tasks = page == R.id.nav_tasks && !completed
        val title = when {
            completed -> R.string.completed_tasks
            page == R.id.nav_calendar -> R.string.calendar
            page == R.id.nav_settings -> R.string.settings
            else -> R.string.tasks
        }
        topAppBar.setTitle(title)
        topAppBar.setTitleTextAppearance(
            this,
            if (completed) R.style.TextAppearance_ProductivityApp_Title_Completed
            else R.style.TextAppearance_ProductivityApp_Title
        )
        if (completed) topAppBar.setNavigationIcon(R.drawable.ic_arrow_back)
        else topAppBar.navigationIcon = null

        if (tasks) todayTasksTitle.text = LocalDate.now().taskHeading()
        if (completed != completedPage.isVisible && page == R.id.nav_tasks) {
            val entering = if (completed) completedPage else scrollView
            entering.alpha = 0f
            entering.animate().alpha(1f).setDuration(200).start()
        }
        todayTasksTitle.isVisible = tasks
        btnCompleted.isVisible = tasks
        addTaskFab.isVisible = tasks
        scrollView.isVisible = tasks
        completedPage.isVisible = completed
        calendarPage.isVisible = page == R.id.nav_calendar
        settingsPage.isVisible = page == R.id.nav_settings
    }

    private fun renderTaskLists() {
        val (active, completed) = taskLists.reconcileLists()
        renderCards(tasksContainer, active, completed = false)
        renderCards(completedSection, completed, completed = true)

        val activeStatus = taskLists.active.status
        noTasksMessage.isVisible = activeStatus == Status.READY && active.isEmpty()
        findViewById<View>(R.id.loadingTasks).isVisible = activeStatus == Status.LOADING
        findViewById<View>(R.id.retryTasks).isVisible = activeStatus == Status.FAILED

        val completedStatus = taskLists.completed.status
        noCompletedTasksMessage.isVisible = completedStatus == Status.READY && completed.isEmpty()
        findViewById<View>(R.id.loadingCompletedTasks).isVisible = completedStatus == Status.LOADING
        findViewById<View>(R.id.retryCompletedTasks).isVisible = completedStatus == Status.FAILED
    }

    private fun renderCards(container: LinearLayout, rows: List<TaskEntity>, completed: Boolean) {
        val cards = container.children.associateBy { it.getTag(R.id.task_record_id) as Long }
        val ids = rows.mapTo(mutableSetOf()) { it.id }
        for ((id, card) in cards) {
            if (id !in ids) {
                card.animate().cancel()
                container.removeView(card)
            }
        }

        // Retained rows already have the DAO's descending ID order.
        rows.forEachIndexed { index, task ->
            val card = cards[task.id] ?: createCard(container, task.id, completed).also {
                container.addView(it, index)
            }
            card.tag = task.scheduledDate
            card.findViewById<TextView>(R.id.task_template_name).text = task.name
            card.findViewById<TextView>(R.id.task_template_date).text =
                getRelativeDateString(task.scheduledDate)
            val state = taskLists.completions.value[task.id]
            val pending = state == Completion.PENDING
            card.findViewById<MaterialCheckBox>(R.id.task_template_checkbox).apply {
                contentDescription = task.name
                isChecked = completed || pending
                isEnabled = !completed && !pending
            }
            val error = card.findViewById<TextView>(R.id.task_completion_error)
            val message = state?.message
            error.isVisible = message != null
            if (message != null) {
                card.animate().cancel()
                card.alpha = 1f
                error.setText(message)
            }
        }
    }

    private fun createCard(parent: LinearLayout, id: Long, completed: Boolean): View {
        val card = layoutInflater.inflate(R.layout.task_card_template, parent, false)
        card.setTag(R.id.task_record_id, id)
        // Template IDs repeat. Restore each checkbox from its record, never another row's view state.
        card.isSaveFromParentEnabled = false
        val checkbox = card.findViewById<MaterialCheckBox>(R.id.task_template_checkbox)
        if (completed) {
            val gray = getColor(R.color.task_secondary_text)
            checkbox.buttonTintList = ColorStateList.valueOf(gray)
            card.findViewById<TextView>(R.id.task_template_name).setTextColor(gray)
            card.findViewById<TextView>(R.id.task_template_date).setTextColor(gray)
        } else {
            // A click listener ignores programmatic changes when rebinding reused cards.
            checkbox.setOnClickListener {
                checkbox.isChecked = true
                checkbox.isEnabled = false
                card.animate().alpha(0.5f).setDuration(300).start()
                taskLists.complete(id)
            }
        }
        return card
    }

    internal fun getRelativeDateString(date: LocalDate): String {
        val days = date.daysFrom(LocalDate.now())
        return when (days) {
            0L -> getString(R.string.scheduled_today)
            1L -> getString(R.string.scheduled_tomorrow)
            in 2L..7L -> resources.getQuantityString(R.plurals.scheduled_in_days, days.toInt(), days)
            else -> date.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy"))
        }
    }
}
