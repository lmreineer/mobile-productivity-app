package com.example.mobile_productivity_app

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mobile_productivity_app.TaskCreationViewModel.State
import com.example.mobile_productivity_app.data.TaskRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.LocalDate

class AddTaskDialog : DialogFragment() {
    private var date = LocalDate.now()
    private var picker: DatePickerDialog? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val host = requireActivity() as MainActivity
        val factory = viewModelFactory {
            initializer { TaskCreationViewModel(TaskRepository.from(host.applicationContext)) }
        }
        val model = ViewModelProvider(host, factory)[TaskCreationViewModel::class.java]
        if (savedInstanceState == null && model.state.value is State.Failed) model.reset()
        val content = host.layoutInflater.inflate(R.layout.dialog_add_task, null)
        val input = content.findViewById<EditText>(R.id.etTaskName)
        val selectDate = content.findViewById<Button>(R.id.btnSelectDate)
        val error = content.findViewById<TextView>(R.id.taskSaveError)

        savedInstanceState?.getString("date")?.let { date = LocalDate.parse(it) }
        selectDate.text = host.getRelativeDateString(date)
        selectDate.setOnClickListener {
            picker = DatePickerDialog(
                host,
                { _, year, month, day ->
                    date = LocalDate.of(year, month + 1, day)
                    selectDate.text = host.getRelativeDateString(date)
                },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).also { it.show() }
        }

        val alert = MaterialAlertDialogBuilder(host)
            .setTitle(R.string.add_new_task)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.add, null)
            .create()

        alert.setOnShowListener {
            alert.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString()
                if (name.isBlank()) {
                    input.error = getString(R.string.task_name_required)
                    input.requestFocus()
                } else {
                    model.save(name, date)
                }
            }
        }

        // An activity-scoped save survives rotation. Only the current dialog consumes it.
        model.state.observe(this) { state ->
            if (!alert.isShowing) return@observe
            if (state is State.Saved) {
                host.showCreatedTask(state.id, state.name, state.date)
                dismiss()
                model.reset()
                return@observe
            }

            val saving = state == State.Saving
            isCancelable = !saving
            input.isEnabled = !saving
            selectDate.isEnabled = !saving
            alert.getButton(DialogInterface.BUTTON_NEGATIVE).isEnabled = !saving
            alert.getButton(DialogInterface.BUTTON_POSITIVE).apply {
                isEnabled = !saving
                setText(if (saving) R.string.saving_task else R.string.add)
            }
            error.isVisible = state is State.Failed
            if (state is State.Failed) error.setText(state.message)
        }
        return alert
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("date", date.toString())
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        picker?.dismiss()
        picker = null
        super.onDestroyView()
    }
}
