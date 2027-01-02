package com.ridecomp.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.ridecomp.app.R
import com.ridecomp.core.engine.share.SharePoint
import com.ridecomp.core.usecase.WidgetWeek
import com.ridecomp.ui.R as UiR
import java.time.DayOfWeek
import java.time.format.TextStyle

/** Small pictures for the widget (T33.6): a launcher shows only plain views, so rings and lines are drawn here. */
internal class WidgetArt(private val context: Context) {
    private val pxPerDp = context.resources.displayMetrics.density

    data class Disc(@param:DrawableRes val icon: Int, @param:ColorRes val iconColor: Int, @param:ColorRes val fill: Int)

    /** A round icon of [sizeDp]. */
    fun disc(disc: Disc, sizeDp: Int): Bitmap = picture(sizeDp, sizeDp) { side, _ -> drawDisc(disc, side, side / 2) }

    /** The streak's flame, grey while this week has no ride. */
    fun flame(isLit: Boolean, sizeDp: Int): Bitmap = picture(sizeDp, sizeDp) { side, _ ->
        ContextCompat.getDrawable(context, flameIcon(isLit))?.run {
            setBounds(0, 0, side.toInt(), side.toInt())
            draw(this@picture)
        }
    }

    /** [disc] inside a ring filled up to [progress] (0..1). */
    fun ring(disc: Disc, progress: Float, @ColorRes color: Int, sizeDp: Int): Bitmap =
        picture(sizeDp, sizeDp) { side, _ ->
            val inset = side * RING_WIDTH / 2
            drawDisc(disc, side, side / 2 - side * (RING_WIDTH + RING_GAP))
            val paint = stroke(R.color.widget_track, side * RING_WIDTH)
            drawArc(inset, inset, side - inset, side - inset, RING_START_DEG, FULL_CIRCLE_DEG, false, paint)
            paint.color = context.getColor(color)
            val sweep = FULL_CIRCLE_DEG * progress.coerceIn(0f, 1f)
            drawArc(inset, inset, side - inset, side - inset, RING_START_DEG, sweep, false, paint)
        }

    /** The route's shape, orange up to [progress] (0..1) and grey after it. */
    fun line(points: List<SharePoint>, progress: Float, sizeDp: Int): Bitmap = picture(sizeDp, sizeDp) { side, _ ->
        val width = side * LINE_WIDTH
        val room = side - width
        val whole = Path()
        points.forEachIndexed { i, point ->
            val x = width / 2 + point.x * room
            val y = width / 2 + point.y * room
            if (i == 0) whole.moveTo(x, y) else whole.lineTo(x, y)
        }
        drawPath(whole, stroke(R.color.widget_track, width))
        val measure = PathMeasure(whole, false)
        val done = Path()
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), done, true)
        drawPath(done, stroke(R.color.widget_accent, width))
    }

    /** Monday to Sunday: orange with a ride, a white ring around today. */
    fun week(week: WidgetWeek): Bitmap {
        val days = DayOfWeek.entries
        return picture(days.size * DAY_DP + (days.size - 1) * DAY_GAP_DP, DAY_DP) { _, side ->
            val locale = context.resources.configuration.locales[0]
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val letter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = side * DAY_TEXT
                typeface = Typeface.DEFAULT_BOLD
            }
            val today = stroke(R.color.widget_text, side * DAY_RING)
            days.forEachIndexed { i, day ->
                val x = side / 2 + i * (DAY_DP + DAY_GAP_DP) * pxPerDp
                val isRidden = day in week.ridden
                fill.color = context.getColor(if (isRidden) R.color.widget_accent else R.color.widget_track)
                letter.color =
                    context.getColor(if (isRidden) R.color.widget_on_color else R.color.widget_text_secondary)
                drawCircle(x, side / 2, side / 2, fill)
                if (day == week.today) drawCircle(x, side / 2, side * (1 - DAY_RING) / 2, today)
                val baseline = (side - letter.ascent() - letter.descent()) / 2
                drawText(day.getDisplayName(TextStyle.NARROW, locale), x, baseline, letter)
            }
        }
    }

    private fun Canvas.drawDisc(disc: Disc, side: Float, radius: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(disc.fill) }
        drawCircle(side / 2, side / 2, radius, paint)
        val icon = ContextCompat.getDrawable(context, disc.icon)?.mutate() ?: return
        val half = radius * ICON_SIZE
        icon.setTint(context.getColor(disc.iconColor))
        icon.setBounds(
            (side / 2 - half).toInt(),
            (side / 2 - half).toInt(),
            (side / 2 + half).toInt(),
            (side / 2 + half).toInt(),
        )
        icon.draw(this)
    }

    private fun stroke(@ColorRes colorRes: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = width
        color = context.getColor(colorRes)
    }

    private fun picture(widthDp: Int, heightDp: Int, draw: Canvas.(Float, Float) -> Unit): Bitmap {
        val width = (widthDp * pxPerDp).toInt()
        val height = (heightDp * pxPerDp).toInt()
        // The bitmap carries the screen's density, so the launcher shows it at the size it was drawn for.
        return Bitmap.createBitmap(context.resources.displayMetrics, width, height, Bitmap.Config.ARGB_8888)
            .also { Canvas(it).draw(width.toFloat(), height.toFloat()) }
    }

    /** Parts of the picture's side, unless named otherwise. */
    companion object {
        @DrawableRes
        fun flameIcon(isLit: Boolean): Int = if (isLit) UiR.drawable.ic_streak_lit else UiR.drawable.ic_streak_unlit

        private const val RING_WIDTH = 0.08f
        private const val RING_GAP = 0.06f
        private const val RING_START_DEG = -90f
        private const val FULL_CIRCLE_DEG = 360f
        private const val LINE_WIDTH = 0.06f

        /** Half the icon as a part of the disc's radius. */
        private const val ICON_SIZE = 0.45f
        private const val DAY_DP = 20
        private const val DAY_GAP_DP = 4
        private const val DAY_TEXT = 0.5f
        private const val DAY_RING = 0.1f
    }
}
