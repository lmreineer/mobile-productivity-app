package com.example.mobile_productivity_app

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.mobile_productivity_app.data.TaskRepository
import com.example.mobile_productivity_app.data.local.TaskEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

internal class TaskListsViewModel(repository: TaskRepository) : ViewModel() {
    val active = TaskList { repository.observeTasks(false) }
    val completed = TaskList { repository.observeTasks(true) }

    // Issue #4 will replace these session-only checks with a Room update.
    private val temporarilyCompleted = mutableSetOf<Long>()

    fun temporarilyComplete(id: Long) {
        temporarilyCompleted.add(id)
    }

    fun visibleLists(): Pair<List<TaskEntity>, List<TaskEntity>> {
        // The two queries can deliver a change at different times. A stored completion wins.
        val storedIds = completed.rows.mapTo(mutableSetOf()) { it.id }
        val (checked, remaining) = active.rows
            .filterNot { it.id in storedIds }
            .partition { it.id in temporarilyCompleted }
        val done = if (checked.isEmpty()) {
            completed.rows
        } else {
            (completed.rows + checked).sortedByDescending { it.id }
        }
        return remaining to done
    }
}

internal class TaskList(private val query: () -> Flow<List<TaskEntity>>) {
    enum class Status { LOADING, READY, FAILED }

    private val requests = MutableStateFlow(0)
    var rows = emptyList<TaskEntity>()
        private set
    var status = Status.LOADING
        private set

    fun retry() {
        requests.value++
    }

    // The caller's STARTED lifecycle owns collection. Keep the last good rows on failure.
    suspend fun collect(onChange: () -> Unit) {
        requests.collectLatest {
            if (status == Status.FAILED) {
                status = Status.LOADING
                onChange()
            }
            flow { emitAll(query()) }
                .catch { error ->
                    if (error !is Exception || error is CancellationException) throw error
                    Log.e("TaskList", "Could not retrieve tasks", error)
                    status = Status.FAILED
                    onChange()
                }
                .collect { result ->
                    // Room invalidates both queries even when only one list has changed.
                    if (status != Status.READY || rows != result) {
                        rows = result
                        status = Status.READY
                        onChange()
                    }
                }
        }
    }
}
