package com.example.blocbeta

import android.app.Dialog
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment

class GoalFragment : DialogFragment() {
    private lateinit var countInput: EditText
    private lateinit var gradeInput: Spinner

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context = requireContext()
        val root = column(context)

        root.heading("Number of completed climbs", 16f)

        countInput = EditText(context).apply {
            id = 43001
            blocField()
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(3))
            setSelectAllOnFocus(true)
            setText(
                savedInstanceState?.getString("count")
                    ?: requireArguments().getInt("count", 5).toString()
            )
        }
        root.addView(countInput)

        root.heading("Minimum grade", 16f)

        gradeInput = Spinner(context).apply {
            id = 43002
            cruxSpinner()
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("VB") + (0..17).map { "V$it" }
            )

            val grade = savedInstanceState?.getInt("grade")
                ?: requireArguments().getInt("grade", 0)

            setSelection((grade + 1).coerceIn(0, 18))
        }
        root.addView(gradeInput)

        root.heading(
            "Completed climbs already in your log count toward this goal.",
            14f
        )

        return AlertDialog.Builder(context)
            .cruxTitle("Climbing goal")
            .setView(root)
            .setPositiveButton("Save", null)
            .setNeutralButton("Remove goal") { _, _ ->
                parentFragmentManager.setFragmentResult(
                    "climbing_goal",
                    Bundle().apply {
                        putInt("count", 0)
                        putInt("grade", 0)
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .create()
    }

    override fun onStart() {
        super.onStart()

        val dialog = requireDialog() as AlertDialog
        dialog.cruxButtons()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            .setOnClickListener {
                val count = countInput.text.toString().toIntOrNull()

                if (count == null || count !in 1..999) {
                    countInput.error = "Enter a number from 1 to 999"
                    return@setOnClickListener
                }

                parentFragmentManager.setFragmentResult(
                    "climbing_goal",
                    Bundle().apply {
                        putInt("count", count)
                        putInt("grade", gradeInput.selectedItemPosition - 1)
                    }
                )

                dismiss()
            }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::countInput.isInitialized) {
            outState.putString("count", countInput.text.toString())
            outState.putInt(
                "grade",
                gradeInput.selectedItemPosition - 1
            )
        }

        super.onSaveInstanceState(outState)
    }
}
