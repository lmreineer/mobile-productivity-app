package com.example.mobile_productivity_app

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isEmpty
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import androidx.core.view.isVisible

class MainActivity : AppCompatActivity() {

    private lateinit var topAppBar: MaterialToolbar
    private lateinit var btnCompleted: MaterialButton
    private lateinit var scrollView: ScrollView
    private lateinit var completedSection: LinearLayout
    private lateinit var todayTasksTitle: TextView
    private lateinit var addTaskFab: FloatingActionButton
    private lateinit var tasksContainer: LinearLayout
    private lateinit var noTasksMessage: TextView
    private lateinit var bottomNavigation: BottomNavigationView
    private lateinit var settingsPage: LinearLayout
    private lateinit var calendarPage: LinearLayout
    private lateinit var taskListForDate: LinearLayout
    private lateinit var calendarDateTitle: TextView
    private lateinit var monthCalendarView: CalendarView

    private var showingCompleted = false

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
        bottomNavigation = findViewById(R.id.bottomNavigation)
        settingsPage = findViewById(R.id.settingsPage)
        calendarPage = findViewById(R.id.calendarPage)
        taskListForDate = findViewById(R.id.taskListForDate)
        calendarDateTitle = findViewById(R.id.calendarDateTitle)
        monthCalendarView = findViewById(R.id.monthCalendarView)

        btnCompleted.setOnClickListener {
            if (!showingCompleted) showCompletedTasks()
        }

        addTaskFab.setOnClickListener {
            showAddTaskDialog()
        }

        // set up checkbox listeners for all tasks inside tasksContainer
        setupTaskCheckboxes(tasksContainer)

        // bottom navigation listener
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_tasks -> {
                    showMainTasks()
                    true
                }

                R.id.nav_calendar -> {
                    showCalendarView()
                    true
                }

                R.id.nav_settings -> {
                    showSettingsPage()
                    true
                }

                else -> false
            }
        }

        // initial check when the app loads
        checkTasksVisibility()
    }

    /** Show main tasks list */
    private fun showMainTasks() {
        showingCompleted = false
        topAppBar.title = "Tasks"
        topAppBar.setTitleTextAppearance(this, R.style.TextAppearance_ProductivityApp_Title)
        topAppBar.navigationIcon = null

        // hide calendar and settings
        calendarPage.visibility = View.GONE
        settingsPage.visibility = View.GONE

        // hide completedSection and show main scrollView and FAB
        // use fadeViews to animate completed -> main. If completed was already gone fadeViews will do a direct show
        fadeViews(completedSection, scrollView)

        todayTasksTitle.visibility = View.VISIBLE
        btnCompleted.visibility = View.VISIBLE
        addTaskFab.visibility = View.VISIBLE
        completedSection.visibility = View.GONE // make sure it's hidden after switching
        scrollView.visibility = View.VISIBLE
    }

    /** Shows a dialog to add a new task */
    private fun showAddTaskDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_task, null)
        val taskNameInput = dialogView.findViewById<EditText>(R.id.etTaskName)
        val selectDateButton = dialogView.findViewById<Button>(R.id.btnSelectDate)
        val calendar = Calendar.getInstance()

        selectDateButton.text = getRelativeDateString(calendar)

        selectDateButton.setOnClickListener {
            val datePickerDialog = DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    calendar.set(year, month, dayOfMonth)
                    selectDateButton.text = getRelativeDateString(calendar)
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
            datePickerDialog.show()
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Add New Task")
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                val taskName = taskNameInput.text.toString()
                if (taskName.isNotBlank()) {
                    if (taskName.length > 20) {
                        Toast.makeText(
                            this,
                            "Task name cannot exceed 20 characters.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    addNewTask(taskName, calendar)
                }
            }
            .show()
    }

    /** Creates and adds a new task card to the UI */
    private fun addNewTask(name: String, date: Calendar) {
        val inflater = LayoutInflater.from(this)
        val taskCard = inflater.inflate(
            R.layout.task_card_template,
            tasksContainer,
            false
        ) as MaterialCardView

        val taskNameView = taskCard.findViewById<TextView>(R.id.task_template_name)
        val dateView = taskCard.findViewById<TextView>(R.id.task_template_date)

        taskNameView.text = name
        dateView.text = getRelativeDateString(date)

        tasksContainer.addView(taskCard, 0)

        setupTaskCheckboxes(tasksContainer)
        checkTasksVisibility()
    }

    /** Checks if there are any tasks in the tasksContainer and shows a message if not */
    private fun checkTasksVisibility() {
        if (tasksContainer.isEmpty()) {
            noTasksMessage.visibility = View.VISIBLE
        } else {
            noTasksMessage.visibility = View.GONE
        }
    }

    /** Show completed tasks */
    private fun showCompletedTasks() {
        showingCompleted = true
        topAppBar.title = "Completed Tasks"
        topAppBar.setTitleTextAppearance(
            this,
            R.style.TextAppearance_ProductivityApp_Title_Completed
        )

        // back arrow to return to Tasks
        topAppBar.setNavigationIcon(R.drawable.ic_arrow_back)
        topAppBar.setNavigationOnClickListener {
            bottomNavigation.selectedItemId = R.id.nav_tasks
            showMainTasks()
        }

        // make sure everything else is hidden
        scrollView.visibility = View.GONE
        todayTasksTitle.visibility = View.GONE
        btnCompleted.visibility = View.GONE
        addTaskFab.visibility = View.GONE
        settingsPage.visibility = View.GONE
        calendarPage.visibility = View.GONE

        // show completed section (use fade to make transition smooth)
        // before fading make sure completedSection is VISIBLE so fadeViews can animate correctly
        completedSection.visibility = View.VISIBLE
        fadeViews(scrollView, completedSection)
    }

    /** Moves a task card to the completed section */
    @SuppressLint("DiscouragedApi")
    private fun moveTaskToCompleted(taskCard: View) {
        taskCard.alpha = 1f
        (taskCard.parent as? ViewGroup)?.removeView(taskCard)

        val checkbox =
            (taskCard as? ViewGroup)?.findViewsWithType(MaterialCheckBox::class.java)?.firstOrNull()
        checkbox?.apply {
            isChecked = true
            buttonTintList = ColorStateList.valueOf(getColor(R.color.gray_dark))
            setTextColor(getColor(R.color.gray_dark))
            isEnabled = false
        }

        val textViews = (taskCard as ViewGroup).findViewsWithType(TextView::class.java)
        textViews.forEach { it.setTextColor(getColor(R.color.gray_dark)) }

        completedSection.addView(taskCard)
        checkTasksVisibility()
    }

    /** Shows the calendar view and hides other views */
    private fun showCalendarView() {
        // Update app bar
        topAppBar.title = "Calendar"
        topAppBar.navigationIcon = null

        // hide ALL other pages
        scrollView.visibility = View.GONE
        todayTasksTitle.visibility = View.GONE
        btnCompleted.visibility = View.GONE
        addTaskFab.visibility = View.GONE
        completedSection.visibility = View.GONE
        settingsPage.visibility = View.GONE

        // show only the calendar page
        calendarPage.visibility = View.VISIBLE

        // update the current date label
        val today = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        calendarDateTitle.text = dateFormat.format(today.time)

        // CalendarView starts at the current month
        monthCalendarView.date = today.timeInMillis

        monthCalendarView.setOnDateChangeListener { _, year, month, dayOfMonth ->
            val selected = Calendar.getInstance()
            selected.set(year, month, dayOfMonth)

            val selectedFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
            calendarDateTitle.text = selectedFormat.format(selected.time)
        }
    }

    /** Shows the settings page and hides other views */
    private fun showSettingsPage() {
        topAppBar.title = "Settings"
        topAppBar.navigationIcon = null

        // hide everything else
        scrollView.visibility = View.GONE
        todayTasksTitle.visibility = View.GONE
        btnCompleted.visibility = View.GONE
        addTaskFab.visibility = View.GONE
        completedSection.visibility = View.GONE
        calendarPage.visibility = View.GONE

        // show only settings
        settingsPage.visibility = View.VISIBLE
    }

    /** Attach listeners to each MaterialCheckBox inside the task cards */
    @SuppressLint("DiscouragedApi")
    private fun setupTaskCheckboxes(container: LinearLayout) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            if (child is MaterialCardView) {
                val checkbox = child.findViewsWithType(MaterialCheckBox::class.java).firstOrNull()
                checkbox?.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        val fadeOut = AlphaAnimation(1f, 0f).apply {
                            duration = 300
                            setAnimationListener(object : Animation.AnimationListener {
                                override fun onAnimationStart(animation: Animation?) {}
                                override fun onAnimationRepeat(animation: Animation?) {}
                                override fun onAnimationEnd(animation: Animation?) {
                                    moveTaskToCompleted(child)
                                }
                            })
                        }
                        child.startAnimation(fadeOut)
                    }
                }
            }
        }
    }

    /** Fade animation helper */
    private fun fadeViews(hideView: View, showView: View) {
        // if same view, just ensure visibility
        if (hideView == showView) {
            showView.visibility = View.VISIBLE
            return
        }

        val fadeOut = AlphaAnimation(1f, 0f).apply { duration = 200 }
        val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 200 }

        // when fade out ends set hideView gone and start fade in on showView
        fadeOut.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(animation: Animation?) {}
            override fun onAnimationRepeat(animation: Animation?) {}
            override fun onAnimationEnd(animation: Animation?) {
                hideView.visibility = View.GONE

                // make sure showView is visible before animating it in
                showView.visibility = View.VISIBLE
                showView.startAnimation(fadeIn)
            }
        })

        // start fade out if hideView is visible. otherwise directly show the showView
        if (hideView.isVisible) {
            hideView.startAnimation(fadeOut)
        } else {
            showView.visibility = View.VISIBLE
            showView.startAnimation(fadeIn)
        }
    }

    /** Extension to get all views of a specific type in a ViewGroup */
    private fun <T : View> ViewGroup.findViewsWithType(type: Class<T>): List<T> {
        val views = mutableListOf<T>()
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (type.isInstance(child)) {
                views.add(type.cast(child)!!)
            }
            if (child is ViewGroup) {
                views.addAll(child.findViewsWithType(type))
            }
        }
        return views
    }

    private fun getRelativeDateString(date: Calendar): String {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val taskDate = (date.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val diff = taskDate.timeInMillis - today.timeInMillis
        val days = TimeUnit.MILLISECONDS.toDays(diff)

        return when (days) {
            0L -> "Scheduled Today"
            1L -> "Scheduled Tomorrow"
            in 2..7 -> "Scheduled in $days days"
            else -> {
                val dateFormat = SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault())
                dateFormat.format(date.time)
            }
        }
    }
}
