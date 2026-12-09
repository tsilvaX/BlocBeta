package com.example.blocbeta

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import androidx.core.graphics.PathParser

/** The B is taken from the app mark. The other letters share its softened, chipped corners. */
internal class BlocLetters(context: Context) {
    private val ink = context.getColor(R.color.bloc_ink)
    private val offsetInk = context.getColor(R.color.bloc_deep_teal)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun shape(data: String) = PathParser.createPathFromPathData(data).apply {
        fillType = Path.FillType.EVEN_ODD
    }

    private val b = shape(
        "M11,15L19,7H32C44,7 49,20 40,26C51,32 46,46 33,47H19L11,39Z " +
        "M25,18L33,15C38,15 38,20 34,22L26,23Z " +
        "M24,32L33,29C40,28 40,34 35,37L25,39Z M15,26L18,24L21,26L21,29L18,31L15,29Z"
    ).apply {
        transform(Matrix().apply { setTranslate(-11f, -7f); postScale(1f, 1.08f) })
    }
    private val l = shape("M1,8 L9,1 16,0 15,30 30,28 Q35,27 35,32 L31,41 9,44 0,37 Z")
    private val o = shape("M3,10 L11,2 26,0 Q34,1 37,11 L38,29 Q37,39 29,42 L12,44 3,38 0,28 Z M14,12 L10,18 11,29 16,33 24,31 27,26 26,15 22,11 Z")
    private val c = shape("M2,11 L11,3 27,0 Q35,1 38,9 L35,17 26,19 25,12 16,13 11,18 11,27 16,33 24,31 28,26 36,27 37,34 28,42 12,44 2,37 0,26 Z")
    private val e = shape("M1,8 L9,2 31,0 Q37,0 37,6 L33,12 14,14 14,18 28,16 32,19 28,27 13,29 13,33 34,30 36,34 32,41 9,44 1,36 Z")
    private val t = shape("M1,8 L9,2 34,0 Q39,0 39,5 L36,13 25,14 23,38 16,44 9,41 10,15 2,16 0,13 Z")
    private val a = shape("M8,9 L17,1 27,0 Q31,2 33,9 L40,37 33,43 26,41 24,31 12,33 10,41 2,44 0,37 Z M18,12 L14,23 23,22 20,12 Z")
    private val first = listOf(b to 0f, l to 39f, o to 76f, c to 118f)
    private val second = listOf(b to 0f, e to 39f, t to 78f, a to 119f)

    fun drawStack(canvas: Canvas) {
        drawLine(canvas, first, 0f, 0f)
        drawLine(canvas, second, 2f, 48f)
    }

    fun drawRow(canvas: Canvas) {
        drawLine(canvas, first, 0f, 0f)
        drawLine(canvas, second, 166f, 0f)
    }

    private fun drawLine(canvas: Canvas, line: List<Pair<Path, Float>>, start: Float, y: Float) {
        for ((path, x) in line) {
            canvas.save()
            canvas.translate(x + start, y)
            paint.color = offsetInk
            canvas.save()
            canvas.translate(1.8f, 2.3f)
            canvas.drawPath(path, paint)
            canvas.restore()
            paint.color = ink
            canvas.drawPath(path, paint)
            canvas.restore()
        }
    }
}

internal class BlocNameView(context: Context) : View(context) {
    private val letters = BlocLetters(context)

    init {
        contentDescription = context.getString(R.string.app_name)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width / 329f, height / 48f)
        canvas.save()
        canvas.translate(0f, (height - 46f * scale) / 2f)
        canvas.scale(scale, scale)
        letters.drawRow(canvas)
        canvas.restore()
    }
}
