package com.example.blocbeta

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import androidx.core.graphics.PathParser
import androidx.core.view.ViewCompat

/** Journal cover. The print blends into the same blue as the page, not a separate card. */
internal class RouteHero(context: Context) : View(context) {
    private val art = BitmapFactory.decodeResource(resources, R.drawable.bloc_three_hold_route)
    private val paper = context.getColor(R.color.bloc_background)
    private val navy = context.getColor(R.color.bloc_ink)
    private val cyan = context.getColor(R.color.bloc_cyan)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val frame = RectF()
    private var horizontalFade: LinearGradient? = null
    private var verticalFade: LinearGradient? = null

    // Original lettering. Wide, bevelled shoulders, open counters, and a fast forward lean.
    private val b = glyph("M1,0 H30 L36,5 V18 L31,23 L37,29 V42 L31,49 H0 V37 H3 V11 H1 Z M15,10 V18 H23 L25,16 V12 L23,10 Z M15,28 V38 H24 L26,36 V31 L23,28 Z")
    private val l = glyph("M2,0 H18 L16,7 V36 H31 L37,29 V43 L31,49 H1 L3,42 V9 Z")
    private val o = glyph("M8,0 H30 L37,7 V40 L28,49 H7 L0,42 V9 Z M13,11 L11,14 V35 L14,38 H23 L26,34 V13 L24,11 Z")
    private val c = glyph("M8,0 H33 L38,6 V13 L28,21 V13 L25,10 H15 L11,14 V35 L14,38 H25 L28,35 V31 H38 V42 L30,49 H7 L0,42 V9 Z")
    private val e = glyph("M2,0 H39 L32,11 H14 V18 H34 L28,29 H14 V38 H38 L31,49 H0 L3,42 V8 Z")
    private val t = glyph("M1,0 H41 L35,11 H26 V42 L21,49 H13 V11 H0 Z")
    private val a = glyph("M11,0 H31 L39,42 V49 H26 L24,38 H12 L10,49 H0 V43 Z M18,9 L14,28 H23 L20,9 Z")
    private val top = listOf(b to 0f, l to 41f, o to 77f, c to 118f)
    private val bottom = listOf(b to 0f, e to 41f, t to 82f, a to 119f)
    private val tape = glyph("M2,104 L157,101 146,109 43,112 22,118 25,113 0,114 Z")
    private val slash = glyph("M138,112 L155,111 148,116 131,118 Z")

    init {
        contentDescription = context.getString(R.string.app_name)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setAccessibilityHeading(this, true)
    }

    private fun glyph(data: String) = PathParser.createPathFromPathData(data).apply {
        fillType = Path.FillType.EVEN_ODD
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val idealHeight = (width * .552f).toInt().coerceIn(context.dp(142), context.dp(226))
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), resolveSize(idealHeight, heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        // Keep the hold shapes undistorted on compact and wide screens.
        val bitmapScale = minOf(w.toFloat() / art.width, h.toFloat() / art.height)
        val imageWidth = art.width * bitmapScale
        val imageHeight = art.height * bitmapScale
        val left = w - imageWidth
        val top = (h - imageHeight) / 2f
        frame.set(left, top, w.toFloat(), top + imageHeight)
        val clear = paper and 0x00ffffff
        horizontalFade = LinearGradient(frame.left, 0f, frame.right, 0f,
            intArrayOf(paper, clear, clear, paper), floatArrayOf(0f, .24f, .91f, 1f),
            Shader.TileMode.CLAMP)
        verticalFade = LinearGradient(0f, frame.top, 0f, frame.bottom,
            intArrayOf(paper, clear, clear, paper), floatArrayOf(0f, .10f, .87f, 1f),
            Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(paper)
        paint.shader = null
        paint.color = paper
        canvas.drawBitmap(art, null, frame, paint)
        paint.shader = horizontalFade
        canvas.drawRect(frame, paint)
        paint.shader = verticalFade
        canvas.drawRect(frame, paint)
        paint.shader = null

        val scale = minOf(width * .44f / 164f, height * .80f / 118f)
        canvas.save()
        canvas.translate(width * .041f, (height - 118f * scale) * .49f)
        canvas.scale(scale, scale)

        paint.color = cyan
        canvas.drawPath(tape, paint)
        paint.color = navy
        canvas.drawPath(slash, paint)
        drawLine(canvas, top, 0f)
        drawLine(canvas, bottom, 50f)
        canvas.restore()
    }

    private fun drawLine(canvas: Canvas, line: List<Pair<Path, Float>>, offset: Float) {
        canvas.save()
        canvas.translate(10f, offset)
        canvas.skew(-.20f, 0f)
        for ((path, x) in line) {
            canvas.save()
            canvas.translate(x, 0f)
            paint.color = cyan
            canvas.save()
            canvas.translate(2.6f, 3f)
            canvas.drawPath(path, paint)
            canvas.restore()
            paint.color = navy
            canvas.drawPath(path, paint)
            canvas.restore()
        }
        canvas.restore()
    }
}
