package com.example.mobile_productivity_app

import android.app.Application
import com.example.mobile_productivity_app.data.TaskRepository

open class ProductivityApplication : Application() {
    open val taskRepository by lazy { TaskRepository.from(this) }
}
