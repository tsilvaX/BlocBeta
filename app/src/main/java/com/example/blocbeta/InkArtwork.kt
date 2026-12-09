package com.example.blocbeta

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import com.google.android.material.shape.CutCornerTreatment
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.shape.ShapeAppearanceModel

/** A small wall print drawn at a fixed aspect ratio, so the bolt holes stay circular. */
private class CruxPrint(private val context: Context, private val journal: Boolean) : Drawable() {
    private val brush = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paper = shape("M2,22 L42,14 88,14 117,6 143,11 181,4 197,24 194,110 167,119 106,115 71,123 5,118 Z")
    private val wash = shape("M7,47 L131,23 176,40 175,94 25,111 4,98 Z")
    private val tape = shape("M3,106 L86,100 94,110 68,115 10,121 Z")
    private val outline = shape("M25,21 L64,6 Q77,2 88,10 L121,34 Q129,41 127,54 L115,86 Q112,94 103,97 L70,109 Q59,112 49,105 L18,85 Q8,79 9,67 L13,38 Q15,27 25,21 Z")
    private val bevel = shape("M24,24 L63,9 Q76,4 86,12 L118,34 Q124,39 122,49 L112,70 Q109,78 99,82 L70,94 Q59,97 52,90 L20,70 Q13,65 14,57 L17,36 Q19,28 24,24 Z")
    private val facet = shape("M24,26 L60,14 Q70,9 79,13 L106,30 89,38 56,38 34,51 17,58 21,37 Z")
    private val basin = shape("M35,53 Q44,42 57,42 L85,40 Q97,38 104,44 L96,60 71,72 49,69 Q39,66 35,53 Z")
    private val lip = shape("M28,50 Q37,36 55,35 L81,32 Q93,31 103,39 L84,39 56,43 36,55 Z")
    private val chip = shape("M16,111 L35,104 49,110 43,122 22,125 11,119 Z")
    private val smallChip = shape("M108,10 L120,5 130,8 131,17 120,22 108,19 Z")
    private val hatch = shape("M18,72 l17,21 M24,79 l14,17 M31,84 l10,13 M91,91 l15,-13 M97,90 l12,-12 M64,101 l13,-9")
    private val seams = shape("M10,103 L134,103 180,79 M108,23 L153,75 199,54 M160,4 L155,119")
    private val paperGrain = Path().apply {
        for (row in 0..20) {
            for (col in 0..38) {
                if ((row * 17 + col * 13) % 7 < 3) {
                    val x = col * 5.3f + (row % 2) * 2.2f
                    val y = row * 6.3f + (col % 3) * .35f
                    addCircle(x, y, if ((row + col) % 4 == 0) .46f else .25f, Path.Direction.CW)
                }
            }
        }
    }
    private val lightGrain = Path()
    private val darkGrain = Path()
    private val brushColor get() = context.getColor(R.color.bloc_ink)

    init {
        for (i in 0..420) {
            val x = (i * 149 % 229) * .59f
            val y = (i * i * 19 + 17 * i) % 211 * .49f
            val grain = if (i % 3 == 0) darkGrain else lightGrain
            grain.addCircle(x, y, if (i % 7 == 0) .76f else .34f, Path.Direction.CW)
        }
    }

    private fun shape(data: String): Path = PathParser.createPathFromPathData(data)
    private fun fill(canvas: Canvas, path: Path, color: Int) {
        brush.color = color
        brush.style = Paint.Style.FILL
        canvas.drawPath(path, brush)
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val state = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        val background = canvas.save()
        canvas.scale(w / 200f, h / 125f)
        fill(canvas, paper, context.getColor(R.color.bloc_stock))
        fill(canvas, wash, context.getColor(R.color.bloc_cyan))
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = .45f
        brush.color = 0x452154A0
        val clip = canvas.save()
        canvas.clipPath(paper)
        canvas.drawPath(seams, brush)
        fill(canvas, paperGrain, 0x3b2154a0)
        canvas.restoreToCount(clip)
        if (journal) fill(canvas, tape, brushColor)
        canvas.restoreToCount(background)

        // The sloper has a real climbing-hold silhouette: a rounded, overhanging edge,
        // a recessed grip and an inset hex bolt. The two little footholds cap the route.
        val width = minOf(w * (if (journal) .49f else .31f), h * 1.08f)
        val size = width / 135f
        canvas.translate(w - width - w * .018f, (h - 127f * size) * .40f)
        canvas.scale(size, size)
        val shadow = canvas.save()
        canvas.translate(1f, 4f)
        fill(canvas, outline, 0x40214282)
        canvas.restoreToCount(shadow)
        fill(canvas, outline, brushColor)
        fill(canvas, bevel, context.getColor(R.color.bloc_signal))
        fill(canvas, basin, 0xff2144b7.toInt())
        fill(canvas, facet, 0xff5b7dff.toInt())
        fill(canvas, lip, 0xff9fb8ff.toInt())
        brush.color = 0xff8ab9fa.toInt()
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = .6f
        canvas.drawPath(hatch, brush)

        val grip = canvas.save()
        canvas.clipPath(bevel)
        fill(canvas, lightGrain, 0x6accdfff)
        fill(canvas, darkGrain, 0x55121c53)
        canvas.restoreToCount(grip)

        bolt(canvas, 72f, 56f, 11f)
        fill(canvas, chip, context.getColor(R.color.bloc_deep_teal))
        fill(canvas, smallChip, context.getColor(R.color.bloc_blue))
        bolt(canvas, 31f, 114.5f, 4.4f)
        bolt(canvas, 119f, 13.5f, 3.3f)
        canvas.restoreToCount(state)
    }

    private fun bolt(canvas: Canvas, x: Float, y: Float, radius: Float) {
        brush.style = Paint.Style.FILL
        brush.color = 0xff809efc.toInt()
        canvas.drawCircle(x, y + radius * .17f, radius, brush)
        brush.color = brushColor
        canvas.drawCircle(x, y, radius * .83f, brush)
        brush.color = 0xffc6ddf5.toInt()
        canvas.drawCircle(x, y, radius * .44f, brush)
        val r = radius * .29f
        val hex = Path().apply {
            moveTo(x, y-r)
            lineTo(x+r*.87f, y-r/2)
            lineTo(x+r*.87f, y+r/2)
            lineTo(x, y+r)
            lineTo(x-r*.87f, y+r/2)
            lineTo(x-r*.87f, y-r/2)
            close()
        }
        fill(canvas, hex, brushColor)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Required by Drawable")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

internal fun Context.inkDisplay(): Typeface =
    ResourcesCompat.getFont(this, R.font.barlow_ink)
        ?: Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)

internal fun Context.inkCut(fill: Int, cut: Int = 9): Drawable =
    MaterialShapeDrawable(inkShape(cut)).apply {
        fillColor = android.content.res.ColorStateList.valueOf(getColor(fill))
    }

internal fun Context.inkShape(cut: Int = 10): ShapeAppearanceModel =
    ShapeAppearanceModel.builder()
        .setTopRightCorner(CutCornerTreatment())
        .setTopRightCornerSize(dp(cut).toFloat())
        .setBottomLeftCorner(CutCornerTreatment())
        .setBottomLeftCornerSize(dp(cut).toFloat())
        .build()

internal fun makeInkPoster(context: Context, title: String, tall: Boolean = false): View {
    val scale = context.resources.configuration.fontScale
    val narrow = context.resources.configuration.screenWidthDp < 360
    val poster = FrameLayout(context).apply {
        minimumHeight = context.dp(if (tall) 207 else 92)
        background = CruxPrint(context, tall)
    }
    val headline = TextView(context).apply {
        text = title
        typeface = context.inkDisplay()
        textSize = when {
            tall && scale > 1.3f -> 48f
            tall && narrow -> 66f
            tall -> 77f
            scale > 1.3f || narrow -> 34f
            else -> 49f
        }
        includeFontPadding = false
        setLineSpacing(0f, .79f)
        setTextColor(context.getColor(R.color.bloc_ink))
        setPadding(context.dp(13), context.dp(if (tall) 14 else 8), context.dp(7), context.dp(if (tall) 22 else 8))
    }
    poster.addView(headline, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL).apply {
        marginEnd = context.dp(if (tall) 105 else 59)
    })
    androidx.core.view.ViewCompat.setAccessibilityHeading(headline, true)
    return poster
}
