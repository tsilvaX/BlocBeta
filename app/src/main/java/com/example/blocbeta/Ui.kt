package com.example.blocbeta

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.widget.AppCompatButton

fun Context.dp(value: Int): Int {
    return (value * resources.displayMetrics.density).toInt()
}

fun column(context: Context): LinearLayout {
    return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val padding = context.dp(18)
        setPadding(padding, padding, padding, padding)
    }
}

fun LinearLayout.heading(text: String, size: Float = 24f) {
    addView(TextView(context).apply {
        this.text = text
        textSize = size
        if (size >= 16f) typeface = context.inkDisplay()
        if (size in 16f..19f) textSize = size + 4f
        androidx.core.view.ViewCompat.setAccessibilityHeading(this, size >= 16f)
        setTextColor(context.getColor(R.color.bloc_text))
        setPadding(0, context.dp(12), 0, context.dp(10))
    })
}

fun LinearLayout.action(
    text: String,
    primary: Boolean = false,
    clicked: () -> Unit
): Button {
    val button = AppCompatButton(context).apply {
        this.text = text
        isAllCaps = false
        typeface = context.inkDisplay()
        textSize = 20f
        minHeight = context.dp(53)
        setPaddingRelative(context.dp(18), context.dp(6), context.dp(18), context.dp(5))
        val shape = when {
            primary -> HoldShape.JUG
            this@action.childCount % 2 == 0 -> HoldShape.CRIMP
            else -> HoldShape.RAIL
        }
        styleHold(shape, if (primary) R.color.bloc_cyan else R.color.bloc_field, quiet = !primary)
        setOnClickListener { clicked() }
    }

    val params = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
    params.topMargin = context.dp(4)
    addView(button, params)

    return button
}

fun EditText.blocField() {
    backgroundTintList = null
    background = context.inkCut(R.color.bloc_field, 9)
    setPadding(context.dp(14), context.dp(11), context.dp(14), context.dp(11))
    minHeight = context.dp(48)
    setHintTextColor(context.getColor(R.color.bloc_muted))
}

fun applySystemInsets(view: View) {
    ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())

        target.setPadding(
            bars.left,
            bars.top,
            bars.right,
            maxOf(bars.bottom, keyboard.bottom)
        )

        insets
    }

    ViewCompat.requestApplyInsets(view)
}

fun Context.blocShape(fill: Int, radius: Int = 8, outline: Int? = null): GradientDrawable {
    return GradientDrawable().apply {
        setColor(getColor(fill))
        cornerRadius = dp(radius).toFloat()
        if (outline != null) setStroke(dp(1), getColor(outline))
    }
}
