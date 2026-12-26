package com.example.mobile_productivity_app

import android.app.DatePickerDialog
import android.content.DialogInterface
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.children
import androidx.core.view.descendants
import androidx.core.view.isEmpty
import androidx.core.view.isVisible
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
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
        addTaskFab.setOnClickListener { showAddTaskDialog() }
        tasksContainer.children.forEach { bindCheckbox(it) }
        checkTasksVisibility()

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

    private fun showAddTaskDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_task, null)
        val taskNameInput = dialogView.findViewById<EditText>(R.id.etTaskName)
        val selectDateButton = dialogView.findViewById<Button>(R.id.btnSelectDate)
        var date = LocalDate.now()
        selectDateButton.text = getRelativeDateString(date)
        selectDateButton.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    date = LocalDate.of(year, month + 1, day)
                    selectDateButton.text = getRelativeDateString(date)
                },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).show()
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_new_task)
            .setView(dialogView)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.add, null)
            .show()

        // Override the default button behavior so invalid input keeps the dialog open.
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val name = taskNameInput.text.toString()
            if (name.isBlank()) {
                taskNameInput.error = getString(R.string.task_name_required)
                taskNameInput.requestFocus()
                return@setOnClickListener
            }
            addNewTask(name, date)
            dialog.dismiss()
        }
    }

    /** Creates and adds a new task card to the UI */
    private fun addNewTask(name: String, date: LocalDate) {
        val taskCard = layoutInflater.inflate(
            R.layout.task_card_template,
            tasksContainer,
            false
        ) as MaterialCardView

        val taskNameView = taskCard.findViewById<TextView>(R.id.task_template_name)
        val dateView = taskCard.findViewById<TextView>(R.id.task_template_date)

        taskNameView.text = name
        dateView.text = getRelativeDateString(date)

        taskCard.tag = date
        taskCard.findViewById<MaterialCheckBox>(R.id.task_template_checkbox).contentDescription = name
        bindCheckbox(taskCard)
        tasksContainer.addView(taskCard, 0)
        checkTasksVisibility()
    }

    private fun checkTasksVisibility() {
        noTasksMessage.isVisible = tasksContainer.isEmpty()
        noCompletedTasksMessage.isVisible = completedSection.isEmpty()
    }

    private fun bindCheckbox(card: View) {
        if (card !is MaterialCardView) return
        val checkbox = card.descendants.filterIsInstance<MaterialCheckBox>().firstOrNull() ?: return
        checkbox.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                checkbox.isEnabled = false
                card.animate().alpha(0f).setDuration(300).withEndAction {
                    moveTaskToCompleted(card, checkbox)
                }.start()
            }
        }
    }

    private fun moveTaskToCompleted(card: MaterialCardView, checkbox: MaterialCheckBox) {
        tasksContainer.removeView(card)
        card.alpha = 1f
        val gray = getColor(R.color.gray_dark)
        checkbox.buttonTintList = ColorStateList.valueOf(gray)
        card.descendants.filterIsInstance<TextView>().forEach { it.setTextColor(gray) }
        completedSection.addView(card)
        checkTasksVisibility()
    }

    private fun getRelativeDateString(date: LocalDate): String {
        val days = date.daysFrom(LocalDate.now())
        return when (days) {
            0L -> getString(R.string.scheduled_today)
            1L -> getString(R.string.scheduled_tomorrow)
            in 2L..7L -> resources.getQuantityString(R.plurals.scheduled_in_days, days.toInt(), days)
            else -> date.format(DateTimeFormatter.ofPattern("MMMM dd, yyyy"))
        }
    }
}
