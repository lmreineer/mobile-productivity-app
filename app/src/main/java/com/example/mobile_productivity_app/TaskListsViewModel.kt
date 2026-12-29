package com.example.mobile_productivity_app

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mobile_productivity_app.data.TaskRepository
import com.example.mobile_productivity_app.data.local.TaskEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

internal class TaskListsViewModel(private val repository: TaskRepository) : ViewModel() {
    enum class Completion(@get:StringRes val message: Int? = null) {
        PENDING,
        WRITE_FAILED(R.string.task_completion_failed),
        READ_FAILED(R.string.task_status_failed)
    }

    private val states = MutableStateFlow<Map<Long, Completion>>(emptyMap())
    val completions = states.asStateFlow()

    val active = TaskList { repository.observeTasks(false) }
    val completed = TaskList { repository.observeTasks(true) }

    fun complete(id: Long) {
        if (states.value[id] == Completion.PENDING) return
        // Ignore any queued click from a card that has already left Tasks.
        if (active.rows.none { it.id == id } || completed.rows.any { it.id == id }) return
        states.value += id to Completion.PENDING
        viewModelScope.launch {
            val updated = try {
                repository.markCompleted(id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("TaskLists", "Could not complete task", error)
                states.value += id to Completion.WRITE_FAILED
                return@launch
            }
            // Keep the checkbox locked until a Room result removes the active card.
            if (updated == 1) return@launch

            val stored = try {
                repository.findById(id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("TaskLists", "Could not check task status", error)
                states.value += id to Completion.READ_FAILED
                return@launch
            }
            if (stored != null && !stored.isCompleted) {
                states.value += id to Completion.WRITE_FAILED
            } else {
                // A no-op update need not invalidate either query. Refresh stale snapshots.
                active.retry()
                if (stored != null) completed.retry()
            }
        }
    }

    fun reconcileLists(): Pair<List<TaskEntity>, List<TaskEntity>> {
        // The two queries can deliver a change at different times. A stored completion wins.
        val storedIds = completed.rows.mapTo(mutableSetOf()) { it.id }
        val remaining = active.rows.filterNot { it.id in storedIds }
        if (states.value.isNotEmpty()) {
            val activeIds = remaining.mapTo(mutableSetOf()) { it.id }
            states.value = states.value.filterKeys { it in activeIds }
        }
        return remaining to completed.rows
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
