package com.example.blocbeta

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import java.text.DateFormat
import java.util.Date

class ProfileFragment : Fragment() {
    private var sort = 0
    private var filter = "All"
    private var climbs = emptyList<Climb>()
    private var shown = emptyList<Climb>()
    private var savedId = 0L

    private var stats: TextView? = null
    private var choices: TextView? = null
    private var list: ListView? = null

    private val editor = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            savedId = result.data?.getLongExtra(
                "saved_id",
                0L
            ) ?: 0L

            loadClimbs()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sort = savedInstanceState?.getInt("sort") ?: 0
        filter = savedInstanceState?.getString("filter") ?: "All"
        savedId = savedInstanceState?.getLong("saved_id") ?: 0L

        parentFragmentManager.setFragmentResultListener(
            "climb_sort",
            this
        ) { _, data ->
            sort = data.getInt("sort")
            render()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val context = requireContext()
        val root = column(context)

        root.heading("BlocBeta", 28f)
        root.heading("My climbing log", 18f)

        stats = TextView(context).also {
            root.addView(it)
        }

        root.action("Log a climb") {
            editor.launch(
                Intent(context, ClimbEditorActivity::class.java)
            )
        }

        root.action("Sort climbs") {
            val dialog = SortClimbsFragment().apply {
                arguments = Bundle().apply {
                    putInt("sort", sort)
                }
            }

            dialog.show(parentFragmentManager, "sort_dialog")
        }

        root.action("Filter by status") {
            val options = listOf("All") + ClimbStore.STATUSES

            AlertDialog.Builder(context)
                .setTitle("Show climbs")
                .setSingleChoiceItems(
                    options.toTypedArray(),
                    options.indexOf(filter)
                ) { dialog, choice ->
                    filter = options[choice]
                    render()
                    dialog.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        choices = TextView(context).also {
            it.setPadding(
                0,
                context.dp(8),
                0,
                context.dp(8)
            )
            root.addView(it)
        }

        list = ListView(context).also { rows ->
            root.addView(
                rows,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )

            rows.setOnItemClickListener { _, _, position, _ ->
                val intent = Intent(
                    context,
                    ClimbEditorActivity::class.java
                ).apply {
                    putExtra("climb_id", shown[position].id)
                }

                editor.launch(intent)
            }
        }

        return root
    }

    override fun onResume() {
        super.onResume()
        loadClimbs()
    }

    private fun loadClimbs() {
        val store = ClimbStore.get(requireContext())
        val owner = viewLifecycleOwner

        store.runAsync({ store.all() }) { result ->
            if (view == null || viewLifecycleOwner !== owner) {
                return@runAsync
            }

            result.onSuccess {
                climbs = it
                render()
            }.onFailure {
                Toast.makeText(
                    requireContext(),
                    "Could not load climbs. Reopen this screen to retry.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun render() {
        val completed = climbs.filter {
            it.status == "Completed"
        }

        val best = completed.maxByOrNull {
            it.grade
        }?.gradeLabel ?: "None yet"

        stats?.text =
            "${climbs.size} climbs · ${completed.size} completed\nBest grade: $best"

        val filtered = climbs.filter {
            filter == "All" || it.status == filter
        }

        shown = when (sort) {
            1 -> filtered.sortedWith(
                compareBy<Climb> { it.createdAt }.thenBy { it.id }
            )
            2 -> filtered.sortedByDescending { it.grade }
            3 -> filtered.sortedBy { it.name.lowercase() }
            else -> filtered
        }

        choices?.text = if (shown.isEmpty()) {
            "No climbs to show. Add a climb or change the filter."
        } else {
            "$filter · ${SortClimbsFragment.OPTIONS[sort]}\nTap a climb to edit it."
        }

        val date = DateFormat.getDateInstance(DateFormat.MEDIUM)

        val rows = shown.map {
            "${it.name}   ${it.gradeLabel}\n" +
                    "${it.status} · ${date.format(Date(it.createdAt))}"
        }

        list?.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_list_item_1,
            rows
        )

        val position = shown.indexOfFirst {
            it.id == savedId
        }

        if (position >= 0) {
            list?.setSelection(position)
            savedId = 0L
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("sort", sort)
        outState.putString("filter", filter)
        outState.putLong("saved_id", savedId)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        stats = null
        choices = null
        list = null
        super.onDestroyView()
    }
}