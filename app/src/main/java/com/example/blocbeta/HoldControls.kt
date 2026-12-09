package com.example.blocbeta

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.widget.Button
import androidx.core.graphics.PathParser

/** Flat silhouettes based on real hold shapes. The rectangular tap target stays larger than the ink. */
internal enum class HoldShape(val contour: String, val boltX: Float, val boltY: Float) {
    CRIMP("M3,13 L106,3 L117,15 L109,44 L62,39 L28,47 L2,26 Z", 103f, 13f),
    PINCH("M4,25 C7,11 20,5 42,6 C57,7 65,2 85,4 C105,5 118,15 117,30 C116,44 108,51 90,45 C65,36 54,35 27,43 C7,51 0,41 4,25 Z", 101f, 12f),
    SLOPER("M3,33 C10,17 30,8 51,6 C68,5 91,5 107,10 C118,14 119,27 115,39 C113,46 109,48 101,45 C69,32 38,32 15,45 C5,51 0,43 3,33 Z", 99f, 14f),
    JUG("M4,21 C10,8 26,3 44,7 C63,11 74,10 91,5 C108,1 118,11 118,26 C119,39 109,48 94,46 C78,43 67,42 53,45 C28,50 13,48 6,41 C0,35 0,27 4,21 Z", 26f, 13f),
    RAIL("M3,19 L12,8 L42,5 L88,6 L109,3 L117,13 L116,35 L107,46 L85,43 L54,45 L12,47 L3,38 Z", 106f, 14f)
}

private class HoldFace(
    private val context: Context,
    private val shape: HoldShape,
    private val fill: Int,
    private val mask: Boolean = false,
    private val quiet: Boolean = false
) : Drawable() {
    private val base = PathParser.createPathFromPathData(shape.contour)
    private val outline = Path()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = context.getColor(R.color.bloc_ink)
    private val pale = context.getColor(R.color.bloc_on_ink)
    private val muted = context.getColor(R.color.bloc_control_outline)
    private var boltX = 0f
    private var boltY = 0f
    private var disabled = false

    override fun onBoundsChange(bounds: Rect) {
        val side = context.dp(2).toFloat()
        val w = (bounds.width() - side * 2).coerceAtLeast(1f)
        val h = (bounds.height() - side * 2).coerceAtLeast(1f)
        val matrix = Matrix().apply {
            setScale(w / 120f, h / 50f)
            postTranslate(bounds.left + side, bounds.top + side)
        }
        base.transform(matrix, outline)
        boltX = bounds.left + side + shape.boltX / 120f * w
        boltY = bounds.top + side + shape.boltY / 50f * h
    }

    override fun draw(canvas: Canvas) {
        pen.style = Paint.Style.FILL
        pen.color = if (disabled) context.getColor(R.color.bloc_field) else fill
        canvas.drawPath(outline, pen)
        if (mask) return

        pen.style = Paint.Style.STROKE
        pen.strokeWidth = context.resources.displayMetrics.density * if (quiet) 1.15f else 1.85f
        pen.strokeJoin = Paint.Join.ROUND
        pen.color = if (disabled) muted else ink
        canvas.drawPath(outline, pen)

        val bolt = context.resources.displayMetrics.density * if (quiet) 2.6f else 3.5f
        pen.style = Paint.Style.FILL
        canvas.drawCircle(boltX, boltY, bolt, pen)
        pen.color = pale
        canvas.drawCircle(boltX, boltY, bolt * .65f, pen)
        pen.color = ink
        canvas.drawCircle(boltX, boltY, bolt * .28f, pen)

        if (shape == HoldShape.JUG) {
            // Off-center pocket, away from the primary action label.
            val x = bounds.left + bounds.width() * .81f
            val y = bounds.top + bounds.height() * .24f
            canvas.save()
            canvas.rotate(13f, x, y)
            canvas.drawOval(x - bolt * 2.0f, y - bolt, x + bolt * 2.0f, y + bolt, pen)
            canvas.restore()
        }
    }

    override fun isStateful(): Boolean = !mask
    override fun onStateChange(state: IntArray): Boolean {
        val next = !mask && android.R.attr.state_enabled !in state
        if (next == disabled) return false
        disabled = next
        invalidateSelf()
        return true
    }

    override fun setAlpha(alpha: Int) { pen.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { pen.colorFilter = colorFilter }
    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

internal fun Button.styleHold(
    shape: HoldShape,
    fill: Int,
    foreground: Int = R.color.bloc_ink,
    quiet: Boolean = false
) {
    backgroundTintList = null
    val color = context.getColor(fill)
    background = RippleDrawable(
        ColorStateList.valueOf(0x452663a4),
        HoldFace(context, shape, color, quiet = quiet),
        HoldFace(context, shape, color, mask = true)
    )
    stateListAnimator = null
    setTextColor(ColorStateList(
        arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
        intArrayOf(context.getColor(R.color.bloc_muted), context.getColor(foreground))
    ))
}
