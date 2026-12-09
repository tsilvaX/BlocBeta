package com.example.blocbeta

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import androidx.core.view.ViewCompat

/** Journal cover. The print blends into the same blue as the page, not a separate card. */
internal class RouteHero(context: Context) : View(context) {
    private val art = BitmapFactory.decodeResource(resources, R.drawable.bloc_woven_hero)
    private val paper = context.getColor(R.color.bloc_background)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val frame = RectF()
    private var horizontalFade: LinearGradient? = null
    private var verticalFade: LinearGradient? = null

    init {
        contentDescription = context.getString(R.string.app_name)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setAccessibilityHeading(this, true)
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
        val left = (w - imageWidth) / 2f
        val top = (h - imageHeight) / 2f
        frame.set(left, top, left + imageWidth, top + imageHeight)
        val clear = paper and 0x00ffffff
        horizontalFade = LinearGradient(frame.left, 0f, frame.right, 0f,
            intArrayOf(paper, clear, clear, paper), floatArrayOf(0f, .035f, .965f, 1f),
            Shader.TileMode.CLAMP)
        verticalFade = LinearGradient(0f, frame.top, 0f, frame.bottom,
            intArrayOf(paper, clear, clear, paper), floatArrayOf(0f, .035f, .95f, 1f),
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
    }
}
