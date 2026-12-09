package com.example.blocbeta

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment

class SortClimbsFragment : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val selected = requireArguments().getInt("sort")

        return AlertDialog.Builder(requireContext())
            .cruxTitle("Sort climbs")
            .setSingleChoiceItems(
                OPTIONS.toTypedArray(),
                selected
            ) { _, choice ->
                val result = Bundle().apply {
                    putInt("sort", choice)
                }

                parentFragmentManager.setFragmentResult(
                    "climb_sort",
                    result
                )

                dismiss()
            }
            .setNegativeButton("Cancel", null)
            .create()
    }

    override fun onStart() {
        super.onStart()
        (requireDialog() as AlertDialog).cruxButtons()
    }

    companion object {
        val OPTIONS = listOf(
            "Newest first",
            "Oldest first",
            "Highest grade",
            "Name"
        )
    }
}