package com.example.blocbeta

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ProgressBar
import com.google.android.material.button.MaterialButton
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class ProfileFragment : Fragment() {
    private var sort = 0
    private var filter = "All"
    private var progressOpen = false
    private var search = ""
    private var savedId = 0L
    private var climbs = emptyList<Climb>()
    private var loading = true
    private var loadError = false

    private var stats: TextView? = null
    private var bestGrade: TextView? = null
    private var goalBar: ProgressBar? = null
    private var featured: LinearLayout? = null
    private var featuredKey: Pair<Long, String>? = null
    private var goal: TextView? = null
    private var choices: TextView? = null
    private var rows: LinearLayout? = null
    private var sortTool: MaterialButton? = null
    private var filterTool: MaterialButton? = null

    private val editor = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            savedId = result.data?.getLongExtra("saved_id", 0L) ?: 0L

            if (view != null) {
                loadClimbs()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sort = savedInstanceState?.getInt("sort") ?: 0
        filter = savedInstanceState?.getString("filter") ?: "All"
        progressOpen = savedInstanceState?.getBoolean("progress_open") ?: false
        search = savedInstanceState?.getString("search") ?: ""
        savedId = savedInstanceState?.getLong("saved_id") ?: 0L

        parentFragmentManager.setFragmentResultListener(
            "climb_sort",
            this
        ) { _, data ->
            sort = data.getInt("sort").coerceIn(0, 3)
            render()
        }

        parentFragmentManager.setFragmentResultListener(
            "climbing_goal",
            this
        ) { _, data ->
            preferences().edit()
                .putInt("goal_count", data.getInt("count"))
                .putInt("goal_grade", data.getInt("grade"))
                .apply()

            render()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val context = requireContext()
        val shell = column(context).apply {
            setPadding(0, 0, 0, 0)
            setBackgroundColor(context.getColor(R.color.bloc_background))
            isFocusableInTouchMode = true
        }
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(16), context.dp(7), context.dp(16), context.dp(7))
        }
        header.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_bloc_mark)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(context.dp(42), context.dp(42)))
        val headerName = label(context, "BlocBeta", 31f, heavy = true).apply {
            typeface = context.inkDisplay()
            letterSpacing = .01f
            setPadding(context.dp(10), 0, 0, 0)
        }
        header.addView(headerName, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        shell.addView(header)

        val journal = journalPage(context)
        val progress = progressPage(context)
        val journalScroll = scrollPage(context, journal, 44301)
        val progressScroll = scrollPage(context, progress, 44302)
        val stage = FrameLayout(context)
        stage.addView(journalScroll, FrameLayout.LayoutParams(-1, -1))
        stage.addView(progressScroll, FrameLayout.LayoutParams(-1, -1))
        shell.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))

        val dock = LinearLayout(context).apply {
            setPadding(context.dp(10), context.dp(5), context.dp(10), context.dp(5))
            setBackgroundColor(context.getColor(R.color.bloc_ink))
            gravity = Gravity.CENTER_VERTICAL
        }
        val journalButton = dockButton(context, "Journal")
        val logButton = dockButton(context, "+ Log climb")
        val progressButton = dockButton(context, "Progress")
        for (button in listOf(journalButton, logButton, progressButton)) {
            dock.addView(button, LinearLayout.LayoutParams(0, -2, if (button == logButton) 1.3f else 1f).apply {
                marginStart = context.dp(3)
                marginEnd = context.dp(3)
            })
        }
        fun showPage(inProgress: Boolean) {
            progressOpen = inProgress
            headerName.visibility = if (inProgress) View.VISIBLE else View.GONE
            journalScroll.visibility = if (inProgress) View.GONE else View.VISIBLE
            progressScroll.visibility = if (inProgress) View.VISIBLE else View.GONE
            journalButton.isSelected = !inProgress
            progressButton.isSelected = inProgress
            paintDock(context, journalButton, !inProgress)
            paintDock(context, progressButton, inProgress)
        }
        journalButton.setOnClickListener { showPage(false) }
        progressButton.setOnClickListener { showPage(true) }
        logButton.setOnClickListener { openClimb() }
        paintDock(context, logButton, selected = false, primary = true)
        showPage(progressOpen)
        shell.addView(dock)
        shell.requestFocus()
        return shell
    }

    private fun journalPage(context: Context): LinearLayout {
        val root = column(context).apply {
            setPadding(context.dp(16), context.dp(7), context.dp(16), context.dp(16))
        }
        root.addView(RouteHero(context))
        featured = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        root.addView(featured)
        val section = label(context, "Climb history", 32f, heavy = true).apply {
            typeface = context.inkDisplay()
        }
        section.setPadding(context.dp(4), context.dp(12), 0, context.dp(6))
        root.addView(section)
        val searchInput = EditText(context).apply {
            id = 44001
            hint = "Search climbs or notes"
            contentDescription = "Search climbs or notes"
            cruxSearch()
            setSingleLine(true)
            setText(search)
            doAfterTextChanged {
                search = it.toString()
                render()
            }
        }
        root.addView(searchInput, LinearLayout.LayoutParams(-1, -2))

        val controls = actionRow(context)
        sortTool = rowAction(controls, "Sort", CruxIcon.SORT) {
            if (parentFragmentManager.findFragmentByTag("sort_dialog") == null) {
                SortClimbsFragment().apply {
                    arguments = Bundle().apply { putInt("sort", sort) }
                }.show(parentFragmentManager, "sort_dialog")
            }
        }
        filterTool = rowAction(controls, "Filter", CruxIcon.FILTER) {
            val options = listOf("All") + ClimbStore.STATUSES
            AlertDialog.Builder(context).cruxTitle("Show climbs")
                .setSingleChoiceItems(options.toTypedArray(), options.indexOf(filter)) { dialog, position ->
                    filter = options[position]
                    render()
                    dialog.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .showCrux()
        }
        rowAction(controls, "Refresh", CruxIcon.REFRESH) { loadClimbs() }
        root.addView(controls)
        choices = label(context, "", 13f, R.color.bloc_muted).apply {
            setPadding(0, context.dp(9), 0, context.dp(6))
        }
        root.addView(choices)
        rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        root.addView(rows)
        return root
    }

    private fun progressPage(context: Context): LinearLayout {
        val root = column(context).apply {
            setPadding(context.dp(16), context.dp(12), context.dp(16), context.dp(16))
        }
        root.addView(makeInkPoster(context, "Progress"))
        val record = column(context).apply {
            background = context.inkCut(R.color.bloc_ink, 18)
        }
        record.addView(kicker(context, "PERSONAL BEST / COMPLETED", R.color.bloc_cyan))
        bestGrade = label(context, "—", 62f, R.color.bloc_on_ink, true).apply { typeface = context.inkDisplay() }
        record.addView(bestGrade)
        stats = label(context, "", 15f, R.color.bloc_on_ink_soft)
        record.addView(stats)
        root.addView(record)
        root.heading("My goal", 23f)
        goal = label(context, "", 15f)
        root.addView(goal)
        goalBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(context.getColor(R.color.bloc_blue))
            progressBackgroundTintList = ColorStateList.valueOf(context.getColor(R.color.bloc_outline))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        root.addView(goalBar, LinearLayout.LayoutParams(-1, context.dp(9)).apply {
            topMargin = context.dp(10)
            bottomMargin = context.dp(5)
        })
        root.action("Set or change goal") {
            if (parentFragmentManager.findFragmentByTag("goal_dialog") == null) {
                val prefs = preferences()
                GoalFragment().apply {
                    arguments = Bundle().apply {
                        putInt("count", prefs.getInt("goal_count", 5))
                        putInt("grade", prefs.getInt("goal_grade", 0))
                    }
                }.show(parentFragmentManager, "goal_dialog")
            }
        }
        root.action("View statistics") { showStatistics() }
        root.action("Share my progress") { shareProgress() }
        return root
    }

    private fun openClimb(id: Long? = null) {
        val intent = Intent(requireContext(), ClimbEditorActivity::class.java)
        if (id != null) intent.putExtra("climb_id", id)
        editor.launch(intent)
    }

    private fun scrollPage(context: Context, content: View, stateId: Int) = ScrollView(context).apply {
        id = stateId
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        addView(content, ViewGroup.LayoutParams(-1, -2))
    }

    private fun actionRow(context: Context) = LinearLayout(context).apply {
        setPadding(0, context.dp(6), 0, 0)
        orientation = if (resources.configuration.fontScale > 1.35f) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
    }

    private fun rowAction(row: LinearLayout, text: String, tool: CruxIcon, onClick: () -> Unit): MaterialButton {
        val context = row.context
        val button = dockButton(context, text).apply {
            cruxTool(tool)
            setOnClickListener { onClick() }
        }
        val wide = row.orientation == LinearLayout.VERTICAL
        row.addView(button, LinearLayout.LayoutParams(if (wide) -1 else 0, -2, if (wide) 0f else 1f).apply {
            if (wide) bottomMargin = context.dp(5)
            else if (row.childCount > 0) marginStart = context.dp(6)
        })
        return button
    }

    private fun dockButton(context: Context, title: String) = MaterialButton(context).apply {
        text = title
        isAllCaps = false
        minHeight = context.dp(52)
        minimumWidth = 0
        minWidth = 0
        maxLines = 2
        cornerRadius = context.dp(7)
        insetTop = 0
        insetBottom = 0
        setPadding(context.dp(4), context.dp(6), context.dp(4), context.dp(6))
        typeface = context.inkDisplay()
        textSize = 19f
    }

    private fun paintDock(context: Context, button: MaterialButton, selected: Boolean, primary: Boolean = false) {
        val fill = if (primary) R.color.bloc_cyan else R.color.bloc_ink
        if (primary) {
            button.shapeAppearanceModel = button.shapeAppearanceModel.toBuilder()
                .setTopRightCorner(com.google.android.material.shape.CutCornerTreatment())
                .setTopRightCornerSize(context.dp(12).toFloat())
                .setBottomLeftCorner(com.google.android.material.shape.CutCornerTreatment())
                .setBottomLeftCornerSize(context.dp(12).toFloat())
                .build()
            button.typeface = context.inkDisplay()
            button.textSize = 21f
        }
        val ink = when {
            primary -> R.color.bloc_ink
            selected -> R.color.bloc_cyan
            else -> R.color.bloc_on_ink
        }
        button.backgroundTintList = ColorStateList.valueOf(context.getColor(fill))
        button.setTextColor(context.getColor(ink))
        button.rippleColor = ColorStateList.valueOf(context.getColor(R.color.bloc_outline))
    }

    private fun label(context: Context, value: String, size: Float, color: Int = R.color.bloc_text, heavy: Boolean = false) =
        TextView(context).apply {
            text = value
            textSize = size
            typeface = Typeface.create(if (heavy) "sans-serif-black" else "sans-serif", Typeface.NORMAL)
            setTextColor(context.getColor(color))
        }

    private fun kicker(context: Context, value: String, color: Int) = label(context, value, 11f, color).apply {
        typeface = Typeface.create("monospace", Typeface.BOLD)
        letterSpacing = 0.09f
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)
        render()
    }

    override fun onResume() {
        super.onResume()
        loadClimbs()
    }

    private fun preferences() =
        requireContext().getSharedPreferences(
            "blocbeta_preferences",
            Context.MODE_PRIVATE
        )

    private fun loadClimbs() {
        if (view == null) return

        val store = ClimbStore.get(requireContext())
        val owner = viewLifecycleOwner

        loading = true
        loadError = false
        render()

        store.runAsync({ store.all() }) { result ->
            if (view == null || viewLifecycleOwner !== owner) {
                return@runAsync
            }

            loading = false

            result.onSuccess {
                climbs = it
                loadError = false

                val saved = climbs.firstOrNull { climb ->
                    climb.id == savedId
                }

                if (saved != null) {
                    Toast.makeText(
                        requireContext(),
                        "Saved ${saved.name}",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                savedId = 0L
            }.onFailure {
                loadError = true
            }

            render()
        }
    }

    private fun render() {
        val container = rows ?: return
        sortTool?.apply {
            val active = sort != 0
            if (isSelected != active) {
                isSelected = active
                cruxTool(CruxIcon.SORT, active)
            }
        }
        filterTool?.apply {
            val active = filter != "All"
            if (isSelected != active) {
                isSelected = active
                cruxTool(CruxIcon.FILTER, active)
            }
        }

        val completed = climbs.filter {
            it.status == "Completed"
        }
        val projects = climbs.count {
            it.status == "In progress"
        }
        val best = completed.maxByOrNull {
            it.grade
        }?.gradeLabel ?: "None yet"

        bestGrade?.text = if (completed.isEmpty()) "—" else best
        stats?.text = "${climbs.size} logged · ${completed.size} sent · $projects projects"
        renderFeatured()

        val prefs = preferences()
        val target = prefs.getInt("goal_count", 0)
        val grade = prefs.getInt("goal_grade", 0)
        val gradeLabel = if (grade == -1) "VB" else "V$grade"

        val progress = completed.count {
            it.grade >= grade
        }

        goalBar?.visibility = if (target > 0) View.VISIBLE else View.GONE
        if (target > 0) goalBar?.progress = (progress * 100 / target).coerceIn(0, 100)
        goal?.text = when {
            target == 0 -> "Set a goal for completed climbs."
            progress >= target ->
                "Goal reached! $progress of $target climbs at $gradeLabel or higher."
            else ->
                "$progress of $target climbs completed at $gradeLabel or higher."
        }

        container.removeAllViews()

        if (loading) {
            choices?.text = "Loading climbs..."
            return
        }

        if (loadError) {
            choices?.text = "Could not load climbs. Tap Refresh climbs to retry."
            return
        }

        val matching = climbs.filter {
            val matchesStatus = filter == "All" || it.status == filter
            val matchesSearch =
                it.name.contains(search.trim(), ignoreCase = true) ||
                it.notes.contains(search.trim(), ignoreCase = true)

            matchesStatus && matchesSearch
        }

        val shown = when (sort) {
            1 -> matching.sortedWith(
                compareBy<Climb> { it.createdAt }.thenBy { it.id }
            )
            2 -> matching.sortedByDescending { it.grade }
            3 -> matching.sortedBy {
                it.name.lowercase(Locale.ROOT)
            }
            else -> matching
        }

        choices?.text = when {
            climbs.isEmpty() ->
                "No climbs yet. Tap + Log climb after your first attempt."
            shown.isEmpty() ->
                "No matching climbs. Change the search or status filter."
            else ->
                "$filter  /  ${SortClimbsFragment.OPTIONS[sort]}  /  ${shown.size}"
        }

        val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)

        val context = requireContext()
        for ((index, climb) in shown.withIndex()) {
            val content = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(12), context.dp(12), context.dp(12), context.dp(12))
            }
            val gradeTag = label(context, climb.gradeLabel, 32f, heavy = true).apply {
                background = context.inkCut(if (index % 2 == 0) R.color.bloc_cyan else R.color.bloc_stock, 9)
                typeface = context.inkDisplay()
                rotation = if (index % 2 == 0) -4f else 3f
                gravity = Gravity.CENTER
                setPadding(context.dp(9), context.dp(5), context.dp(9), context.dp(5))
                minWidth = context.dp(52)
            }
            content.addView(gradeTag)
            val detail = column(context).apply {
                setPadding(context.dp(12), 0, 0, 0)
                addView(label(context, climb.name, 17f, heavy = true))
                addView(label(context, "${climb.status}  ·  ${dateFormat.format(Date(climb.createdAt))}", 13f, R.color.bloc_muted).apply {
                    setPadding(0, context.dp(4), 0, 0)
                })
                if (climb.notes.isNotBlank()) addView(label(context, climb.notes, 13f, R.color.bloc_muted).apply {
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
            }
            content.addView(detail, LinearLayout.LayoutParams(0, -2, 1f))
            val ruled = column(context).apply {
                setPadding(0, 0, 0, 0)
                isClickable = true
                isFocusable = true
                val value = android.util.TypedValue()
                if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true)) {
                    setBackgroundResource(value.resourceId)
                }
                addView(View(context).apply {
                    setBackgroundColor(context.getColor(R.color.bloc_outline))
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(-1, context.dp(1)))
                addView(content)
                setOnClickListener { openClimb(climb.id) }
            }
            container.addView(ruled, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun renderFeatured() {
        val target = featured ?: return
        val withPhoto = featuredClimb(climbs)
        val photoName = withPhoto?.photoName
        if (withPhoto == null || photoName == null) {
            target.removeAllViews()
            target.visibility = View.GONE
            featuredKey = null
            return
        }
        val context = target.context
        val key = withPhoto.id to photoName
        if (featuredKey == key && target.childCount > 0) {
            (target.getChildAt(0) as? TextView)?.text = withPhoto.name
            (target.getChildAt(1) as? FrameLayout)?.let { photoFrame ->
                photoFrame.contentDescription = "Open featured climb: ${withPhoto.name}"
                (photoFrame.getChildAt(1) as? TextView)?.text = withPhoto.gradeLabel
            }
            return
        }
        featuredKey = key
        target.removeAllViews()
        target.visibility = View.VISIBLE
        target.addView(label(context, withPhoto.name, 28f, heavy = true).apply {
            typeface = context.inkDisplay()
            setPadding(context.dp(6), context.dp(8), 0, context.dp(6))
        })
        val frame = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            contentDescription = "Open featured climb: ${withPhoto.name}"
            clipChildren = false
            setOnClickListener { openClimb(withPhoto.id) }
        }
        val preview = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        frame.addView(preview, FrameLayout.LayoutParams(-1, context.dp(166)).apply {
            marginStart = context.dp(8)
            marginEnd = context.dp(5)
        })
        frame.addView(label(context, withPhoto.gradeLabel, 43f, heavy = true).apply {
            background = context.inkCut(R.color.bloc_cyan, 12)
            typeface = context.inkDisplay()
            rotation = -5f
            setPadding(context.dp(16), context.dp(2), context.dp(16), context.dp(2))
        }, FrameLayout.LayoutParams(-2, -2, Gravity.START or Gravity.BOTTOM).apply {
            marginStart = context.dp(3)
            bottomMargin = context.dp(5)
        })
        target.addView(frame, LinearLayout.LayoutParams(-1, context.dp(184)))
        ClimbPhotos.loadPreview(context, photoName, preview, maxEdge = 720)
    }

    private fun statisticsText(): String {
        val completed = climbs.filter {
            it.status == "Completed"
        }
        val projects = climbs.count {
            it.status == "In progress"
        }
        val abandoned = climbs.count {
            it.status == "Gave up"
        }
        val rate = if (climbs.isEmpty()) {
            0
        } else {
            completed.size * 100 / climbs.size
        }

        val best = completed.maxByOrNull {
            it.grade
        }?.gradeLabel ?: "None yet"

        val breakdown = completed
            .groupBy { it.grade }
            .toSortedMap()
            .map { (grade, entries) ->
                val label = if (grade == -1) "VB" else "V$grade"
                "$label: ${entries.size}"
            }
            .joinToString("\n")
            .ifEmpty { "No completed climbs yet." }

        return """
            Total climbs: ${climbs.size}
            Completed: ${completed.size}
            In progress: $projects
            Gave up: $abandoned
            Completion rate: $rate%
            Highest completed grade: $best

            Completed climbs by grade
            $breakdown
        """.trimIndent()
    }

    private fun readyForStatistics(): Boolean {
        if (loading || loadError) {
            Toast.makeText(
                requireContext(),
                "Load your climbs first using Refresh climbs.",
                Toast.LENGTH_SHORT
            ).show()
            return false
        }

        return true
    }

    private fun showStatistics() {
        if (!readyForStatistics()) return

        AlertDialog.Builder(requireContext())
            .cruxTitle("My statistics")
            .setMessage(statisticsText())
            .setPositiveButton("Close", null)
            .showCrux()
    }

    private fun shareProgress() {
        if (!readyForStatistics()) return

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "My BlocBeta progress\n\n${statisticsText()}"
            )
        }

        try {
            startActivity(
                Intent.createChooser(intent, "Share climbing progress")
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                requireContext(),
                "No sharing app is available on this device.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("sort", sort)
        outState.putString("filter", filter)
        outState.putBoolean("progress_open", progressOpen)
        outState.putString("search", search)
        outState.putLong("saved_id", savedId)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        stats = null
        bestGrade = null
        goalBar = null
        featured = null
        featuredKey = null
        goal = null
        choices = null
        rows = null
        sortTool = null
        filterTool = null
        super.onDestroyView()
    }
}
