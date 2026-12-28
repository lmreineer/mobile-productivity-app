package com.example.mobile_productivity_app

import android.database.SQLException
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mobile_productivity_app.data.TaskRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

internal class TaskCreationViewModel(private val repository: TaskRepository) : ViewModel() {
    sealed interface State {
        data object Editing : State
        data object Saving : State
        data class Failed(val message: Int) : State
        data object Saved : State
    }

    private val current = MutableLiveData<State>(State.Editing)
    val state: LiveData<State> = current

    fun save(name: String, date: LocalDate) {
        if (current.value == State.Saving || current.value == State.Saved) return
        current.value = State.Saving
        viewModelScope.launch {
            current.value = try {
                if (repository.create(name, date) > 0) State.Saved
                else State.Failed(R.string.task_save_failed)
            } catch (_: IllegalArgumentException) {
                State.Failed(R.string.task_name_invalid)
            } catch (_: SQLException) {
                State.Failed(R.string.task_save_failed)
            }
        }
    }

    fun reset() {
        if (current.value != State.Saving) current.value = State.Editing
    }
}
