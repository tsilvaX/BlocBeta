package com.example.blocbeta

import android.app.Activity
import android.content.Intent
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
    private lateinit var photoPreview: ImageView
    private lateinit var photoHint: TextView
    private lateinit var cameraButton: Button
    private lateinit var pickerButton: Button
    private lateinit var removePhotoButton: Button
    private var pendingCapture: String? = null

    private val camera = registerForActivityResult(ActivityResultContracts.TakePicture()) { accepted ->
        val name = pendingCapture ?: return@registerForActivityResult
        pendingCapture = null
        if (!accepted) {
            ClimbPhotos.discardCapture(this, name)
            refreshControls()
            return@registerForActivityResult
        }
        val uri = runCatching { ClimbPhotos.captureUri(this, name) }.getOrElse {
            ClimbPhotos.discardCapture(this, name)
            showPhotoError("Could not open the camera photo.")
            refreshControls()
            return@registerForActivityResult
        }
        write.importPhoto(store, applicationContext, uri, name)
    }

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) write.importPhoto(store, applicationContext, uri)
    }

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
        pendingCapture = savedInstanceState?.getString("pending_capture")
            ?.takeIf(ClimbPhotos::isPhotoName)
        write.restorePhoto(
            savedInstanceState?.getString("current_photo"),
            savedInstanceState?.getString("unsaved_photo")
        )

        val root = column(this)
        root.addView(makeInkPoster(
            this, if (climbId == 0L) "Log a climb" else "Edit climb"
        ))
        root.heading("Climb name", 16f)
        nameInput = EditText(this).apply {
            id = 42001
            hint = "Blue overhang"
            blocField()
            setSingleLine(true)
            filters = arrayOf(InputFilter.LengthFilter(80))
        }
        root.addView(nameInput)

        root.heading("Grade", 16f)
        gradeInput = Spinner(this).apply {
            id = 42002
            cruxSpinner()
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
            cruxSpinner()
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
            blocField()
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE
            gravity = Gravity.TOP
            minLines = 4
            filters = arrayOf(InputFilter.LengthFilter(2000))
        }
        root.addView(notesInput)

        addPhotoSection(root)
        saveButton = root.action("Save climb", primary = true) {
            save()
        }

        if (climbId != 0L) {
            deleteButton = root.action("Delete climb") {
                AlertDialog.Builder(this)
                    .cruxTitle("Delete this climb?")
                    .setMessage("This will also remove its notes and photo.")
                    .setNegativeButton("Keep climb", null)
                    .setPositiveButton("Delete") { _, _ ->
                        delete()
                    }
                    .showCrux()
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
            refreshControls()
        }

        write.readingPhoto.observe(this) {
            refreshControls()
            renderPhoto()
        }
        write.photoChanged.observe(this) { renderPhoto() }
        write.photoError.observe(this) {
            if (it) {
                showPhotoError("Could not add that photo. Try another.")
                write.photoError.value = false
            }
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

        renderPhoto()
        refreshControls()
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
                    write.changePhoto(applicationContext, climb.photoName, false)
                    refreshControls()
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
            createdAt = createdAt,
            photoName = write.photoName
        )

        setBusy(true)

        val database = store
        write.execute(database, savedPhoto = climb.photoName) {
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

    private fun refreshControls() {
        setBusy(loading || write.busy.value == true || write.readingPhoto.value == true || pendingCapture != null)
    }

    private fun setBusy(value: Boolean) {
        busy = value
        saveButton.isEnabled = !value
        deleteButton?.isEnabled = !value
        nameInput.isEnabled = !value
        notesInput.isEnabled = !value
        gradeInput.isEnabled = !value
        statusInput.isEnabled = !value
        cameraButton.isEnabled = !value
        pickerButton.isEnabled = !value
        removePhotoButton.isEnabled = !value
    }

    private fun addPhotoSection(root: LinearLayout) {
        val panel = column(this).apply {
            background = inkCut(R.color.bloc_stock, 20)
        }
        root.addView(panel, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(18); bottomMargin = dp(8) })
        panel.addView(TextView(this).apply {
            text = "Climb photo"
            textSize = 34f
            typeface = inkDisplay()
            setTextColor(getColor(R.color.bloc_ink))
            setPadding(0, dp(4), 0, dp(3))
        })
        photoHint = TextView(this).apply {
            textSize = 14f
            setTextColor(getColor(R.color.bloc_muted))
            setPadding(0, 0, 0, this@ClimbEditorActivity.dp(8))
        }
        panel.addView(photoHint)
        photoPreview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Photo attached to this climb"
            maxHeight = this@ClimbEditorActivity.dp(360)
            visibility = View.GONE
        }
        panel.addView(
            photoPreview,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        cameraButton = panel.action("Take photo") { openCamera() }
        pickerButton = panel.action("Choose from gallery") {
            runCatching {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }.onFailure { showPhotoError("No photo picker is available.") }
        }
        removePhotoButton = panel.action("Remove photo") {
            write.changePhoto(applicationContext, null, false)
        }
    }

    private fun openCamera() {
        val capture = runCatching { ClimbPhotos.newCapture(this) }.getOrElse {
            showPhotoError("Could not prepare the camera.")
            return
        }
        pendingCapture = capture
        refreshControls()
        runCatching { camera.launch(ClimbPhotos.captureUri(this, capture)) }.onFailure {
            pendingCapture = null
            ClimbPhotos.discardCapture(this, capture)
            refreshControls()
            showPhotoError("No camera is available. You can choose a photo instead.")
        }
    }

    private fun renderPhoto() {
        val photo = write.photoName
        val available = photo != null && ClimbPhotos.exists(this, photo)
        photoHint.text = when {
            write.readingPhoto.value == true -> "Preparing photo…"
            photo == null -> "Optional. Keep a reference for your next attempt."
            !available -> "Photo unavailable. You can replace or remove it."
            else -> "Photo attached · stored on this device"
        }
        photoPreview.visibility = if (available) View.VISIBLE else View.GONE
        removePhotoButton.visibility = if (photo != null) View.VISIBLE else View.GONE
        ClimbPhotos.loadPreview(this, if (available) photo else null, photoPreview)
    }

    private fun showPhotoError(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        if (isFinishing) {
            pendingCapture?.let { ClimbPhotos.discardCapture(this, it) }
            write.releaseDraft(applicationContext)
        }
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("draft_name", nameInput.text.toString())
        outState.putInt("draft_grade", gradeInput.selectedItemPosition)
        outState.putInt("draft_status", statusInput.selectedItemPosition)
        outState.putString("draft_notes", notesInput.text.toString())
        outState.putLong("created_at", createdAt)
        outState.putBoolean("loading", loading)
        outState.putString("pending_capture", pendingCapture)
        outState.putString("current_photo", write.photoName)
        outState.putString("unsaved_photo", write.unsavedPhoto)
        super.onSaveInstanceState(outState)
    }
}

class ClimbWriteModel : ViewModel() {
    val busy = MutableLiveData(false)
    val result = MutableLiveData<Result<Long>>()

    val readingPhoto = MutableLiveData(false)
    val photoChanged = MutableLiveData<Unit>()
    val photoError = MutableLiveData(false)
    var photoName: String? = null
        private set
    var unsavedPhoto: String? = null
        private set
    private var photoRestored = false
    private var released = false
    private var discardAfterWrite = false

    fun restorePhoto(current: String?, unsaved: String?) {
        if (photoRestored) return
        photoRestored = true
        photoName = current?.takeIf(ClimbPhotos::isPhotoName)
        unsavedPhoto = unsaved?.takeIf { it == photoName }
    }

    fun changePhoto(context: Context, name: String?, unsaved: Boolean) {
        if (unsavedPhoto != name) ClimbPhotos.delete(context, unsavedPhoto)
        photoName = name
        unsavedPhoto = name.takeIf { unsaved }
        photoChanged.value = Unit
    }

    fun importPhoto(store: ClimbStore, context: Context, uri: Uri, capture: String? = null) {
        readingPhoto.value = true
        store.runAsync({
            try {
                ClimbPhotos.importPhoto(context, uri)
            } finally {
                capture?.let { ClimbPhotos.discardCapture(context, it) }
            }
        }) { outcome ->
            if (released) outcome.getOrNull()?.let { ClimbPhotos.delete(context, it) }
            else outcome.onSuccess { changePhoto(context, it, true) }
                .onFailure { photoError.value = true }
            readingPhoto.value = false
        }
    }

    fun releaseDraft(context: Context) {
        released = true
        if (busy.value == true) {
            discardAfterWrite = true
        } else {
            ClimbPhotos.delete(context, unsavedPhoto)
            unsavedPhoto = null
        }
    }

    fun execute(store: ClimbStore, savedPhoto: String? = null, operation: () -> Long) {
        if (busy.value == true) return

        busy.value = true

        store.runAsync(operation) { outcome ->
            if (outcome.isSuccess && savedPhoto == unsavedPhoto) unsavedPhoto = null
            if (discardAfterWrite) {
                store.deleteDraftPhoto(unsavedPhoto)
                unsavedPhoto = null
            }
            busy.value = false
            result.value = outcome
        }
    }
}
