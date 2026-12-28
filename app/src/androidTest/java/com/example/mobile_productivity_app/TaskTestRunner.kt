package com.example.mobile_productivity_app

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.example.mobile_productivity_app.data.TaskRepository

class TaskTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, TestProductivityApplication::class.java.name, context)
}

class TestProductivityApplication : ProductivityApplication() {
    @Volatile
    var testRepository: TaskRepository? = null

    // A missing fixture must fail the test, even on the very first startup read.
    override val taskRepository: TaskRepository
        get() = checkNotNull(testRepository) { "Launch MainActivity through TaskDialogDatabase" }
}
