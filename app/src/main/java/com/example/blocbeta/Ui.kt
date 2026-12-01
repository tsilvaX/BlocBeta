package com.example.blocbeta

import android.content.Context
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

fun Context.dp(value: Int): Int {
    return (value * resources.displayMetrics.density).toInt()
}

fun column(context: Context): LinearLayout {
    return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val padding = context.dp(20)
        setPadding(padding, padding, padding, padding)
    }
}

fun LinearLayout.heading(text: String, size: Float = 24f) {
    val label = TextView(context).apply {
        this.text = text
        textSize = size
        setPadding(0, context.dp(12), 0, context.dp(12))
    }

    addView(label)
}

fun LinearLayout.action(text: String, clicked: () -> Unit): Button {
    val button = Button(context).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener { clicked() }
    }

    addView(button)
    return button
}

fun applySystemInsets(view: View) {
    ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        target.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }

    ViewCompat.requestApplyInsets(view)
}