package com.example.blocbeta

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.graphics.PathParser
import androidx.core.view.ViewCompat
import com.google.android.material.button.MaterialButton

/** One family of line marks for tool labels, not substitutes for their text. */
internal enum class CruxIcon(val lines: String) {
    SEARCH("M15,9 A6,6 0 1,1 3,9 A6,6 0 1,1 15,9 M13.5,13.5 L20,20"),
    SORT("M3,6 H14 M3,11 H11 M3,16 H8 M17,6 V18 M14,15 L17,18 20,15"),
    FILTER("M3,6 H19 M3,11 H19 M3,16 H19 M8,4 V8 M15,9 V13 M9,14 V18"),
    REFRESH("M19,10 A8,8 0 1,0 17.5,16.5 M19,4 V10 H13"),
    DOWN("M4,8 L11,15 18,8");

    fun drawable(context: Context, color: Int, size: Int = 20) = object : Drawable() {
        private val path = PathParser.createPathFromPathData(lines)
        private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = context.getColor(color)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 1.75f
        }

        override fun draw(canvas: Canvas) {
            val checkpoint = canvas.save()
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            canvas.scale(bounds.width() / 22f, bounds.height() / 22f)
            canvas.drawPath(path, pen)
            canvas.restoreToCount(checkpoint)
        }

        override fun getIntrinsicWidth(): Int = context.dp(size)
        override fun getIntrinsicHeight(): Int = context.dp(size)
        override fun setAlpha(alpha: Int) { pen.alpha = alpha; invalidateSelf() }
        override fun setColorFilter(colorFilter: ColorFilter?) { pen.colorFilter = colorFilter; invalidateSelf() }
        @Deprecated("Required by Drawable")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}

internal fun EditText.cruxSearch() {
    backgroundTintList = null
    background = context.inkCut(R.color.bloc_ink, 13)
    setTextColor(context.getColor(R.color.bloc_on_ink))
    setHintTextColor(context.getColor(R.color.bloc_on_ink_soft))
    setPaddingRelative(context.dp(15), context.dp(12), context.dp(17), context.dp(12))
    textSize = 16f
    minHeight = context.dp(52)
    compoundDrawablePadding = context.dp(11)
    setCompoundDrawablesRelativeWithIntrinsicBounds(
        CruxIcon.SEARCH.drawable(context, R.color.bloc_cyan, 21), null, null, null
    )
}

internal fun Spinner.cruxSpinner() {
    backgroundTintList = null
    background = LayerDrawable(arrayOf(
        context.inkCut(R.color.bloc_field, 10),
        CruxIcon.DOWN.drawable(context, R.color.bloc_blue, 18)
    )).apply {
        setLayerWidth(1, context.dp(18))
        setLayerHeight(1, context.dp(18))
        setLayerGravity(1, Gravity.END or Gravity.CENTER_VERTICAL)
        setLayerInsetRelative(1, 0, 0, context.dp(12), 0)
    }
    minimumHeight = context.dp(48)
    setPaddingRelative(context.dp(7), context.dp(2), context.dp(39), context.dp(2))
}

internal fun MaterialButton.cruxTool(tool: CruxIcon, active: Boolean = false) {
    val fill = if (active) R.color.bloc_blue else if (tool == CruxIcon.REFRESH) R.color.bloc_stock else R.color.bloc_cyan
    val foreground = if (active) R.color.bloc_on_ink else R.color.bloc_ink
    val shape = when (tool) {
        CruxIcon.SORT -> HoldShape.CRIMP
        CruxIcon.FILTER -> HoldShape.PINCH
        else -> HoldShape.SLOPER
    }
    styleHold(shape, fill, foreground)
    typeface = context.inkDisplay()
    textSize = if (resources.configuration.screenWidthDp < 360) 17f else 19f
    minHeight = context.dp(52)
    icon = tool.drawable(context, foreground)
    iconTint = ColorStateList.valueOf(context.getColor(foreground))
    iconSize = context.dp(18)
    iconPadding = context.dp(4)
    iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
}

internal fun AlertDialog.Builder.cruxTitle(title: String): AlertDialog.Builder =
    setCustomTitle(TextView(context).apply {
        text = title
        typeface = context.inkDisplay()
        textSize = 32f
        setTextColor(context.getColor(R.color.bloc_ink))
        background = context.inkCut(R.color.bloc_cyan, 18)
        setPaddingRelative(context.dp(23), context.dp(11), context.dp(21), context.dp(12))
        ViewCompat.setAccessibilityHeading(this, true)
    })

internal fun AlertDialog.cruxButtons() {
    window?.setBackgroundDrawable(context.inkCut(R.color.bloc_surface, 16))
    for (id in listOf(AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE)) {
        getButton(id)?.apply {
            typeface = context.inkDisplay()
            textSize = 18f
            isAllCaps = false
            minHeight = context.dp(48)
            setPaddingRelative(context.dp(12), context.dp(6), context.dp(12), context.dp(5))
            styleHold(
                if (id == AlertDialog.BUTTON_POSITIVE) HoldShape.PINCH else HoldShape.RAIL,
                if (id == AlertDialog.BUTTON_POSITIVE) R.color.bloc_cyan else R.color.bloc_stock,
                quiet = true
            )
        }
    }
}

internal fun AlertDialog.Builder.showCrux(): AlertDialog = show().apply { cruxButtons() }
