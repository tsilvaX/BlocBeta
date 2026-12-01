package com.example.blocbeta

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class ClimbEditorActivity : AppCompatActivity() {
    private lateinit var nameInput: EditText
    private lateinit var notesInput: EditText
    private lateinit var gradeInput: Spinner
    private lateinit var statusInput: Spinner
    private lateinit var saveButton: Button

    private var deleteButton: Button? = null
    private var climbId = 0L
    private var createdAt = System.currentTimeMillis()
    private var busy = false
    private var loading = false

    private lateinit var store: ClimbStore
    private lateinit var write: ClimbWriteModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()

        store = ClimbStore.get(this)
        write = ViewModelProvider(this)[ClimbWriteModel::class.java]
        climbId = intent.getLongExtra("climb_id", 0L)
        createdAt = savedInstanceState?.getLong("created_at") ?: createdAt

        val root = column(this)
        root.heading(
            if (climbId == 0L) "Log a climb" else "Edit climb"
        )

        root.heading("Climb name", 16f)
        nameInput = EditText(this).apply {
            id = 42001
            hint = "Blue overhang"
            setSingleLine(true)
            filters = arrayOf(InputFilter.LengthFilter(80))
        }
        root.addView(nameInput)

        root.heading("Grade", 16f)
        gradeInput = Spinner(this).apply {
            id = 42002
            adapter = ArrayAdapter(
                this@ClimbEditorActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Select grade", "VB") +
                        (0..17).map { "V$it" }
            )
        }
        root.addView(gradeInput)

        root.heading("Status", 16f)
        statusInput = Spinner(this).apply {
            id = 42003
            adapter = ArrayAdapter(
                this@ClimbEditorActivity,
                android.R.layout.simple_spinner_dropdown_item,
                ClimbStore.STATUSES
            )
        }
        root.addView(statusInput)

        root.heading("Notes", 16f)
        notesInput = EditText(this).apply {
            id = 42004
            hint = "What worked? What will you try next?"
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE
            gravity = Gravity.TOP
            minLines = 4
            filters = arrayOf(InputFilter.LengthFilter(2000))
        }
        root.addView(notesInput)

        saveButton = root.action("Save climb") {
            save()
        }

        if (climbId != 0L) {
            deleteButton = root.action("Delete climb") {
                AlertDialog.Builder(this)
                    .setTitle("Delete this climb?")
                    .setMessage("This will remove its saved notes too.")
                    .setNegativeButton("Keep climb", null)
                    .setPositiveButton("Delete") { _, _ ->
                        delete()
                    }
                    .show()
            }
        }

        root.action("Cancel") {
            if (!busy) finish()
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        val host = FrameLayout(this)
        host.addView(scroll)

        setContentView(host)
        applySystemInsets(host)

        write.result.observe(this) { result ->
            result.onSuccess { savedId ->
                val data = Intent().putExtra("saved_id", savedId)
                setResult(Activity.RESULT_OK, data)
                finish()
            }.onFailure {
                setBusy(false)
                Toast.makeText(
                    this,
                    "Could not save changes. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        write.busy.observe(this) {
            setBusy(it || loading)
        }

        if (savedInstanceState != null) {
            nameInput.setText(
                savedInstanceState.getString("draft_name", "")
            )
            gradeInput.setSelection(
                savedInstanceState.getInt("draft_grade", 0)
            )
            statusInput.setSelection(
                savedInstanceState.getInt("draft_status", 0)
            )
            notesInput.setText(
                savedInstanceState.getString("draft_notes", "")
            )

            if (savedInstanceState.getBoolean("loading", false)) {
                load()
            }
        } else if (climbId != 0L) {
            load()
        }

        if (write.busy.value == true) {
            setBusy(true)
        }
    }

    private fun load() {
        loading = true
        setBusy(true)

        store.runAsync({
            store.all().firstOrNull { it.id == climbId }
        }) { result ->
            if (isFinishing || isDestroyed) {
                return@runAsync
            }

            loading = false

            result.onSuccess { climb ->
                if (climb == null) {
                    Toast.makeText(
                        this,
                        "This climb no longer exists.",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                } else {
                    createdAt = climb.createdAt
                    nameInput.setText(climb.name)
                    gradeInput.setSelection(climb.grade + 2)
                    statusInput.setSelection(
                        ClimbStore.STATUSES.indexOf(climb.status)
                    )
                    notesInput.setText(climb.notes)
                    setBusy(false)
                }
            }.onFailure {
                Toast.makeText(
                    this,
                    "Could not open this climb. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    private fun save() {
        if (busy) return

        val name = nameInput.text.toString().trim()

        if (name.isEmpty()) {
            nameInput.error = "Enter a climb name"
            return
        }

        if (gradeInput.selectedItemPosition == 0) {
            Toast.makeText(
                this,
                "Select a grade.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val climb = Climb(
            id = climbId,
            name = name,
            grade = gradeInput.selectedItemPosition - 2,
            status = statusInput.selectedItem.toString(),
            notes = notesInput.text.toString(),
            createdAt = createdAt
        )

        setBusy(true)

        val database = store
        write.execute(database) {
            database.save(climb)
        }
    }

    private fun delete() {
        if (busy) return

        setBusy(true)

        val database = store
        val id = climbId

        write.execute(database) {
            database.delete(id)
            0L
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value
        saveButton.isEnabled = !value
        deleteButton?.isEnabled = !value
        nameInput.isEnabled = !value
        notesInput.isEnabled = !value
        gradeInput.isEnabled = !value
        statusInput.isEnabled = !value
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("draft_name", nameInput.text.toString())
        outState.putInt("draft_grade", gradeInput.selectedItemPosition)
        outState.putInt("draft_status", statusInput.selectedItemPosition)
        outState.putString("draft_notes", notesInput.text.toString())
        outState.putLong("created_at", createdAt)
        outState.putBoolean("loading", loading)
        super.onSaveInstanceState(outState)
    }
}

class ClimbWriteModel : ViewModel() {
    val busy = MutableLiveData(false)
    val result = MutableLiveData<Result<Long>>()

    fun execute(store: ClimbStore, operation: () -> Long) {
        if (busy.value == true) return

        busy.value = true

        store.runAsync(operation) { outcome ->
            busy.value = false
            result.value = outcome
        }
    }
}