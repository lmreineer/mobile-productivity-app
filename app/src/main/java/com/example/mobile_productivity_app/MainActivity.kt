package com.example.mobile_productivity_app

import android.os.Bundle
import android.view.View
import android.view.animation.AlphaAnimation
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton

class MainActivity : AppCompatActivity() {

    private lateinit var topAppBar: MaterialToolbar
    private lateinit var btnCompleted: MaterialButton
    private lateinit var scrollView: ScrollView
    private lateinit var completedSection: LinearLayout

    private var showingCompleted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        topAppBar = findViewById(R.id.topAppBar)
        btnCompleted = findViewById(R.id.btnCompleted)
        scrollView = findViewById(R.id.scrollView)
        completedSection = findViewById(R.id.completedSection)

        btnCompleted.setOnClickListener {
            if (!showingCompleted) showCompletedTasks()
        }
    }

    private fun showCompletedTasks() {
        showingCompleted = true

        // Toolbar changes
        topAppBar.title = "Completed Tasks"
        topAppBar.setTitleTextAppearance(
            this,
            R.style.TextAppearance_ProductivityApp_Title_Completed
        )
        topAppBar.setNavigationIcon(R.drawable.ic_arrow_back)
        topAppBar.setNavigationOnClickListener {
            showMainTasks()
        }

        // Animation
        fadeViews(scrollView, completedSection)

        // Show completed tasks
        completedSection.visibility = View.VISIBLE
        scrollView.visibility = View.GONE
    }

    private fun showMainTasks() {
        showingCompleted = false

        topAppBar.title = "Tasks"
        topAppBar.setTitleTextAppearance(this, R.style.TextAppearance_ProductivityApp_Title)
        topAppBar.navigationIcon = null

        fadeViews(completedSection, scrollView)

        scrollView.visibility = View.VISIBLE
        completedSection.visibility = View.GONE
    }

    private fun fadeViews(hideView: View, showView: View) {
        val fadeOut = AlphaAnimation(1f, 0f)
        fadeOut.duration = 200
        val fadeIn = AlphaAnimation(0f, 1f)
        fadeIn.duration = 200

        hideView.startAnimation(fadeOut)
        showView.startAnimation(fadeIn)
    }
}
