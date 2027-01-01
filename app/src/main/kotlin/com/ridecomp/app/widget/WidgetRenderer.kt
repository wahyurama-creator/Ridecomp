package com.ridecomp.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.StringRes
import com.ridecomp.app.MainActivity
import com.ridecomp.app.R
import com.ridecomp.core.usecase.WidgetState
import com.ridecomp.core.usecase.WidgetStreak
import com.ridecomp.core.usecase.WidgetWeek
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R as HistoryR
import java.time.format.TextStyle

/**
 * Draws one [WidgetState] at one [WidgetSize] (T33.6); which state it is comes from :core. [streak] is the small
 * number in the corner (T39.11), or null.
 */
internal class WidgetRenderer(
    private val context: Context,
    private val formatter: UnitFormatter,
    private val size: WidgetSize,
    private val streak: WidgetStreak?,
) {
    private val art = WidgetArt(context)
    private val isSquare = size == WidgetSize.SQUARE
    private val cards = WidgetCards(context, formatter, size, art)
    private val isWide = size == WidgetSize.WIDE

    fun render(state: WidgetState): RemoteViews = when {
        state is WidgetState.Partial && !isSquare -> partialTiles(state)
        state is WidgetState.FreeRide && !isSquare -> freeTiles(state)
        else -> cards.of(state)?.let(::card) ?: startButton()
    }

    private fun card(card: Card): RemoteViews {
        val layout = if (isSquare && card.isCentered) R.layout.widget_square else R.layout.widget_card
        return RemoteViews(context.packageName, layout).apply {
            setInt(R.id.widget_root, "setBackgroundResource", card.background)
            line(R.id.widget_status, card.status, size.text.textDp)
            line(R.id.widget_title, card.title, if (card.isBig) size.text.bigDp else size.text.titleDp)
            runningClock(card.clockMs, card.clockNote)
            line(R.id.widget_time, card.time, size.text.timeDp)
            line(R.id.widget_note, card.note, size.text.textDp)
            corner()
            // Where a second picture or a button invites the tap, a screen reader names only that one.
            val isOnly = card.endArt == null && card.button == null
            picture(R.id.widget_start_art, card.startArt, card.tap.takeIf { isOnly })
            picture(R.id.widget_end_art, card.endArt, card.tap)
            picture(R.id.widget_line, card.line, tap = null)
            picture(R.id.widget_week, card.week?.takeUnless { isSquare }?.let(art::week), tap = null)
            card.week?.let { setContentDescription(R.id.widget_week, weekText(it)) }
            button(R.id.widget_button, card.button, card.hasPlayIcon)
            button(R.id.widget_end_button, card.endButton, card.hasPlayIcon)
            // The whole card does what its button does, so a tap never lands beside it.
            setOnClickPendingIntent(R.id.widget_root, open(card.tap))
        }
    }

    private fun partialTiles(state: WidgetState.Partial) = tiles(Tap.START).apply {
        val zone = context.getString(R.string.widget_zone_today, state.session.intensity.zone)
        line(R.id.widget_status, cards.secondary(zone), size.text.textDp)
        line(
            R.id.widget_title,
            cards.number(state.leftMin.toString(), context.getString(R.string.widget_minutes_unit)),
            size.text.bigDp,
        )
        setProgressBar(R.id.widget_bar, PERCENT, (state.fraction * PERCENT).toInt(), false)
        setImageViewBitmap(R.id.widget_start_tile, art.disc(WidgetCards.PLAY, size.iconDp))
        setContentDescription(R.id.widget_start_tile, context.getString(R.string.widget_start_ride))
        setViewVisibility(R.id.widget_numbers, View.GONE)
    }

    private fun freeTiles(state: WidgetState.FreeRide) = tiles(Tap.RIDE).apply {
        line(R.id.widget_status, cards.recording(), size.text.textDp)
        line(R.id.widget_title, cards.big(state.ride), size.text.bigDp)
        setViewVisibility(R.id.widget_bar, View.GONE)
        setViewVisibility(R.id.widget_start_tile, View.GONE)
        line(
            R.id.widget_clock_label,
            cards.secondary(context.getString(R.string.widget_time)).takeIf { isWide },
            size.text.textDp,
        )
        runningClock(state.ride.movingMs, note = null)
        line(
            R.id.widget_speed_label,
            cards.secondary(context.getString(R.string.widget_average)).takeIf { isWide },
            size.text.textDp,
        )
        line(
            R.id.widget_speed,
            cards.number(formatter.speed(state.avgSpeedMps), formatter.speedUnit),
            size.text.textDp + TILE_EXTRA_DP,
        )
        setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_DIP, scaled(size.text.textDp + TILE_EXTRA_DP))
    }

    private fun tiles(tap: Tap) = RemoteViews(context.packageName, R.layout.widget_tiles).apply {
        corner()
        setOnClickPendingIntent(R.id.widget_root, open(tap))
    }

    private fun RemoteViews.corner() {
        setViewVisibility(R.id.widget_corner, if (streak == null) View.GONE else View.VISIBLE)
        if (streak == null) return
        setImageViewResource(R.id.widget_corner_flame, WidgetArt.flameIcon(streak.isRiddenThisWeek))
        line(R.id.widget_corner_weeks, Line(streak.weeks.toString()), CORNER_TEXT_DP)
        val weeks = context.resources.getQuantityString(HistoryR.plurals.streak_weeks, streak.weeks, streak.weeks)
        val empty = context.getString(R.string.widget_week_none).takeUnless { streak.isRiddenThisWeek }
        setContentDescription(R.id.widget_corner_weeks, listOfNotNull(weeks, empty).joinToString())
    }

    private fun startButton() = RemoteViews(context.packageName, R.layout.widget_start).apply {
        setTextViewText(R.id.widget_title, context.getString(R.string.widget_start_ride))
        setTextViewTextSize(R.id.widget_title, TypedValue.COMPLEX_UNIT_DIP, scaled(size.text.titleDp))
        val (start, top) = if (isSquare) 0 to R.drawable.widget_play else R.drawable.widget_play to 0
        setTextViewCompoundDrawablesRelative(R.id.widget_title, start, top, 0, 0)
        setOnClickPendingIntent(R.id.widget_root, open(Tap.START))
    }

    private fun RemoteViews.line(id: Int, line: Line?, sizeDp: Float) {
        setViewVisibility(id, if (line == null) View.GONE else View.VISIBLE)
        if (line == null) return
        setTextViewText(id, line.text)
        setTextColor(id, context.getColor(line.color))
        setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, scaled(sizeDp))
    }

    /** The launcher counts on by itself; every update sets the right time again. */
    private fun RemoteViews.runningClock(movingMs: Long?, note: String?) {
        setViewVisibility(R.id.widget_clock, if (movingMs == null) View.GONE else View.VISIBLE)
        // A clock that is not shown must not keep ticking in the launcher.
        val base = SystemClock.elapsedRealtime() - (movingMs ?: 0)
        val format = note?.let { CLOCK_FORMAT + SEPARATOR + it }
        setChronometer(R.id.widget_clock, base, format, movingMs != null)
        setTextColor(R.id.widget_clock, context.getColor(R.color.widget_text))
        setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_DIP, scaled(size.text.timeDp))
    }

    private fun RemoteViews.picture(id: Int, picture: Bitmap?, tap: Tap?) {
        setViewVisibility(id, if (picture == null) View.GONE else View.VISIBLE)
        if (picture == null) return
        setImageViewBitmap(id, picture)
        setContentDescription(id, tap?.let { context.getString(it.label) })
    }

    private fun RemoteViews.button(id: Int, @StringRes label: Int?, hasPlayIcon: Boolean) {
        setViewVisibility(id, if (label == null) View.GONE else View.VISIBLE)
        if (label == null) return
        setTextViewText(id, context.getString(label))
        setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, scaled(BUTTON_TEXT_DP))
        // On the 2×2 card the button is as wide as the card, and an icon would stand far from its text.
        val icon = if (hasPlayIcon && !isSquare) R.drawable.widget_play else 0
        setTextViewCompoundDrawablesRelative(id, icon, 0, 0, 0)
    }

    private fun scaled(sizeDp: Float) =
        sizeDp * context.resources.configuration.fontScale.coerceAtMost(WidgetSize.MAX_FONT_SCALE)

    private fun weekText(week: WidgetWeek): String {
        if (week.ridden.isEmpty()) return context.getString(R.string.widget_week_none)
        val locale = context.resources.configuration.locales[0]
        return context.getString(
            R.string.widget_week,
            week.ridden.sorted().joinToString { it.getDisplayName(TextStyle.FULL, locale) },
        )
    }

    /** The widget only opens the app (explicit, immutable); it never pauses or saves by itself. */
    private fun open(tap: Tap): PendingIntent = PendingIntent.getActivity(
        context,
        WidgetConfig.REQUEST_OPEN,
        Intent(context, MainActivity::class.java).setAction(tap.action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val BUTTON_TEXT_DP = 15f
        const val CORNER_TEXT_DP = 15f
        const val TILE_EXTRA_DP = 2f
        const val PERCENT = 100
        const val SEPARATOR = " · "

        /** Where a Chronometer puts its time. */
        const val CLOCK_FORMAT = "%s"
    }
}
