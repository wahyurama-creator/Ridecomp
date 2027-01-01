package com.ridecomp.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.ridecomp.app.R
import com.ridecomp.core.model.BuiltInPlan
import com.ridecomp.core.model.PlanRef
import com.ridecomp.core.model.TrainingPlan
import com.ridecomp.core.usecase.WidgetRide
import com.ridecomp.core.usecase.WidgetState
import com.ridecomp.core.usecase.WidgetStreak
import com.ridecomp.core.usecase.WidgetWeek
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R as RideR
import com.ridecomp.platform.R as PlatformR
import com.ridecomp.ui.R as UiR
import java.util.Date

internal data class Line(val text: CharSequence, @param:ColorRes val color: Int = R.color.widget_text)

/** What a tap opens, and how a screen reader names the picture that invites it. */
internal enum class Tap(val action: String?, @param:StringRes val label: Int) {
    START(WidgetConfig.ACTION_START_RIDE, R.string.widget_start_ride),
    RIDE(WidgetConfig.ACTION_OPEN_RIDE, R.string.widget_open_ride),
    TRAINING(WidgetConfig.ACTION_OPEN_TRAINING, R.string.widget_new_plan),
    APP(null, R.string.app_name),
}

/** One card; null parts are hidden. [clockMs] is a time that runs on by itself. */
internal data class Card(
    val tap: Tap,
    val title: Line?,
    val isBig: Boolean = false,
    val status: Line? = null,
    val clockMs: Long? = null,
    val clockNote: String? = null,
    val time: Line? = null,
    val note: Line? = null,
    val week: WidgetWeek? = null,
    val startArt: Bitmap? = null,
    val line: Bitmap? = null,
    val endArt: Bitmap? = null,
    @param:StringRes val button: Int? = null,
    @param:StringRes val endButton: Int? = null,
    val hasPlayIcon: Boolean = false,
    @param:DrawableRes val background: Int = R.drawable.widget_background,
    val isCentered: Boolean = true,
)

/** What each [WidgetState] says and shows as one card (T33.6). */
@Suppress("TooManyFunctions") // One small function per situation.
internal class WidgetCards(
    private val context: Context,
    private val formatter: UnitFormatter,
    private val size: WidgetSize,
    private val art: WidgetArt,
) {
    private val isSquare = size == WidgetSize.SQUARE
    private val isWide = size == WidgetSize.WIDE

    /** Null for [WidgetState.Unknown], which has no card but one large button. */
    fun of(state: WidgetState): Card? = when (state) {
        is WidgetState.NotStarted -> notStarted(state)
        is WidgetState.Partial -> partial(state)
        is WidgetState.Reached -> reached(state)
        WidgetState.RestDay -> restDay()
        is WidgetState.NoPlan -> noPlan(state)
        is WidgetState.Streak -> streak(state.streak)
        is WidgetState.PlanDone -> planDone(state.plan)
        is WidgetState.RouteRide -> routeRide(state)
        is WidgetState.FreeRide -> freeRide(state)
        is WidgetState.Paused -> paused(state)
        is WidgetState.AutoPaused -> autoPaused(state)
        is WidgetState.Unsaved -> unsaved(state)
        WidgetState.Unknown -> null
    }

    private fun notStarted(state: WidgetState.NotStarted): Card {
        val zone = state.session.intensity.zone
        val minutes = state.session.durationMin
        return Card(
            tap = Tap.START,
            startArt = art.ring(PLAY, progress = 0f, R.color.widget_accent, size.artDp),
            title = Line(
                if (isSquare) text(R.string.widget_zone_minutes, zone, minutes) else text(R.string.widget_zone, zone),
            ),
            note = secondary(text(R.string.widget_minutes_done, 0, minutes)).takeUnless { isSquare },
            week = state.week,
        )
    }

    private fun partial(state: WidgetState.Partial) = Card(
        tap = Tap.START,
        startArt = art.ring(PLAY, state.fraction, R.color.widget_accent, size.artDp),
        title = Line("${state.leftMin} ${text(R.string.widget_minutes_unit)}"),
    )

    private fun reached(state: WidgetState.Reached) = Card(
        tap = Tap.APP,
        startArt = art.disc(CHECK, size.iconDp),
        title = Line(text(R.string.widget_reached)),
        note = Line(
            if (isSquare) {
                text(R.string.widget_minutes, state.riddenMin)
            } else {
                text(R.string.widget_minutes_done, state.riddenMin, state.session.durationMin)
            },
            R.color.widget_ok,
        ),
        week = state.week,
        background = R.drawable.widget_green,
    )

    private fun restDay() = Card(
        tap = Tap.START,
        startArt = art.disc(MOON, size.iconDp),
        title = Line(text(R.string.widget_rest_day)),
        note = secondary(text(R.string.widget_rest_note)),
        endArt = art.disc(PLAY_QUIET, SMALL_BUTTON_DP).takeUnless { isSquare },
    )

    private fun noPlan(state: WidgetState.NoPlan): Card {
        val line = state.line.takeIf { it.isNotEmpty() }?.let { art.line(it, progress = 1f, lineDp()) }
        val hasButton = line != null && size != WidgetSize.FLAT
        val play = if (line == null) {
            art.ring(PLAY, progress = 0f, R.color.widget_accent, size.artDp)
        } else {
            art.disc(PLAY, size.iconDp).takeUnless { hasButton }
        }
        return Card(
            tap = Tap.START,
            title = Line(text(R.string.widget_no_plan)).takeUnless { isSquare && line != null },
            note = secondary(
                state.lastRideM?.let { text(R.string.widget_last_ride, distance(it)) }
                    ?: text(R.string.widget_first_ride),
            ).takeUnless { isSquare },
            line = line,
            startArt = play.takeIf { isSquare },
            endArt = play.takeUnless { isSquare },
            button = R.string.widget_start.takeIf { hasButton },
            hasPlayIcon = true,
        )
    }

    private fun streak(streak: WidgetStreak): Card {
        val daysLeft = streak.daysLeft
        val hasButton = daysLeft != null && size != WidgetSize.FLAT
        return Card(
            tap = Tap.START,
            startArt = art.flame(streak.isRiddenThisWeek, if (isSquare) size.artDp else size.iconDp),
            title = Line(
                when {
                    daysLeft == null -> count(R.plurals.widget_streak_weeks, streak.weeks)
                    isSquare -> text(R.string.widget_streak_keep_short)
                    else -> count(R.plurals.widget_streak_keep, streak.weeks)
                },
            ),
            note = secondary(
                when {
                    streak.isRiddenThisWeek -> text(R.string.widget_streak_safe)
                    daysLeft == null -> text(R.string.widget_streak_empty)
                    isWide -> count(RideR.plurals.home_streak_body, daysLeft)
                    else -> count(R.plurals.widget_days_left, daysLeft)
                },
            ),
            week = streak.week.takeIf { daysLeft == null },
            endArt = art.disc(PLAY, STREAK_PLAY_DP).takeUnless { isSquare || hasButton },
            button = R.string.widget_start.takeIf { hasButton },
            hasPlayIcon = true,
        )
    }

    private fun planDone(plan: TrainingPlan): Card {
        val trophy = art.disc(TROPHY, size.iconDp)
        return Card(
            tap = Tap.TRAINING,
            title = Line(text(R.string.widget_plan_done)),
            startArt = trophy.takeUnless { isWide },
            endArt = trophy.takeIf { isWide },
            note = if (isWide) {
                secondary(planName(plan))
            } else {
                Line(text(R.string.widget_new_plan), R.color.widget_accent)
            },
            button = R.string.widget_new_plan.takeIf { isWide },
        )
    }

    private fun routeRide(state: WidgetState.RouteRide): Card {
        val left = text(R.string.widget_route_left, distance(state.remainingM))
        val shape = if (state.line.isEmpty()) {
            art.ring(FLAG, state.progress, R.color.widget_accent, size.artDp)
        } else {
            art.line(state.line, state.progress, lineDp())
        }
        return Card(
            tap = Tap.RIDE,
            status = recording().takeUnless { isSquare },
            title = big(state.ride),
            isBig = !isSquare,
            clockMs = state.ride.movingMs,
            clockNote = left.takeIf { size == WidgetSize.FLAT },
            note = secondary(left).takeIf { isWide },
            line = shape,
        )
    }

    private fun freeRide(state: WidgetState.FreeRide) = Card(
        tap = Tap.RIDE,
        status = recording(),
        title = big(state.ride),
        isBig = true,
        clockMs = state.ride.movingMs,
        isCentered = false,
    )

    private fun paused(state: WidgetState.Paused): Card {
        val paused = context.getString(PlatformR.string.notification_title_paused)
        val since = state.sinceMs?.let { text(R.string.widget_paused_since, clock(it)) }
            ?: paused
        val play = art.disc(PLAY_ON_YELLOW, size.iconDp)
        return Card(
            tap = Tap.RIDE,
            status = Line(since, R.color.widget_on_color).takeUnless { isSquare },
            title = big(state.ride, R.color.widget_on_color, R.color.widget_on_color),
            isBig = !isSquare,
            time = Line(formatter.duration(state.ride.movingMs), R.color.widget_on_color).takeUnless { isSquare },
            note = Line("$paused ${state.sinceMs?.let(::clock).orEmpty()}".trim(), R.color.widget_on_color)
                .takeIf { isSquare },
            startArt = play.takeIf { isSquare },
            endArt = play.takeUnless { isSquare },
            background = R.drawable.widget_yellow,
        )
    }

    private fun autoPaused(state: WidgetState.AutoPaused): Card {
        val status = Line(DOT + context.getString(PlatformR.string.notification_title_auto_paused), R.color.widget_warn)
        return Card(
            tap = Tap.RIDE,
            startArt = art.ring(PAUSE, state.routeProgress ?: 0f, R.color.widget_warn, size.artDp),
            status = status.takeUnless { isSquare },
            title = big(state.ride),
            isBig = !isSquare,
            time = secondary(formatter.duration(state.ride.movingMs)).takeUnless { isSquare },
            note = state.sinceMs?.takeIf { isWide }?.let { secondary(text(R.string.widget_since, clock(it))) },
        )
    }

    private fun unsaved(state: WidgetState.Unsaved) = Card(
        tap = Tap.RIDE,
        status = Line(
            DOT + context.getString(PlatformR.string.notification_title_finished),
            R.color.widget_ok,
        ).takeUnless { isSquare },
        title = big(state.ride),
        isBig = !isSquare,
        time = secondary(formatter.duration(state.ride.movingMs)),
        line = state.line.takeIf { isWide && it.isNotEmpty() }?.let { art.line(it, progress = 1f, SMALL_LINE_DP) },
        button = R.string.widget_save.takeIf { isSquare },
        endButton = R.string.widget_save.takeUnless { isSquare },
    )

    fun recording() = Line(DOT + context.getString(PlatformR.string.notification_title_recording), R.color.widget_ok)

    fun secondary(text: String) = Line(text, R.color.widget_text_secondary)

    fun big(
        ride: WidgetRide,
        @ColorRes color: Int = R.color.widget_text,
        @ColorRes unitColor: Int = R.color.widget_text_secondary,
    ) = number(formatter.totalDistance(ride.distanceM), formatter.distanceUnit, color, unitColor)

    /** The value large, its unit small behind it. */
    fun number(
        value: String,
        unit: String,
        @ColorRes color: Int = R.color.widget_text,
        @ColorRes unitColor: Int = R.color.widget_text_secondary,
    ): Line {
        val text = SpannableStringBuilder(value).append(' ').append(unit)
        listOf(RelativeSizeSpan(UNIT_SCALE), ForegroundColorSpan(context.getColor(unitColor))).forEach {
            text.setSpan(it, value.length, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return Line(text, color)
    }

    private fun lineDp() = if (size == WidgetSize.FLAT) size.iconDp else size.artDp

    private fun distance(meters: Double) = "${formatter.totalDistance(meters)} ${formatter.distanceUnit}"

    private fun clock(timeMs: Long): String = DateFormat.getTimeFormat(context).format(Date(timeMs))

    private fun text(@StringRes res: Int, vararg values: Any): String = context.getString(res, *values)

    private fun count(@PluralsRes res: Int, count: Int): String = context.resources.getQuantityString(res, count, count)

    private fun planName(plan: TrainingPlan): String = when (val ref = plan.ref) {
        is PlanRef.BuiltIn -> context.getString(
            when (ref.plan) {
                BuiltInPlan.ZONE2_BASE -> RideR.string.session_plan_zone2_base
                BuiltInPlan.RACE_PREP -> RideR.string.session_plan_race_prep
                BuiltInPlan.GRAN_FONDO -> RideR.string.session_plan_gran_fondo
            },
        )
        is PlanRef.Custom -> plan.name.ifBlank { context.getString(RideR.string.session_plan_custom) }
    }

    companion object {
        val PLAY = WidgetArt.Disc(UiR.drawable.ic_play, R.color.widget_on_color, R.color.widget_accent)
        private val PLAY_QUIET = WidgetArt.Disc(UiR.drawable.ic_play, R.color.widget_accent, R.color.widget_accent_tint)
        private val PLAY_ON_YELLOW = WidgetArt.Disc(UiR.drawable.ic_play, R.color.widget_warn, R.color.widget_on_color)
        private val PAUSE = WidgetArt.Disc(UiR.drawable.ic_pause, R.color.widget_warn, R.color.widget_background)
        private val FLAG = WidgetArt.Disc(UiR.drawable.ic_flag, R.color.widget_accent, R.color.widget_background)
        private val CHECK = WidgetArt.Disc(UiR.drawable.ic_check, R.color.widget_on_color, R.color.widget_ok)
        private val MOON = WidgetArt.Disc(UiR.drawable.ic_rest, R.color.widget_rest, R.color.widget_rest_tint)
        private val TROPHY = WidgetArt.Disc(UiR.drawable.ic_trophy, R.color.widget_warn, R.color.widget_warn_tint)

        private const val SMALL_BUTTON_DP = 48

        /** Leaves room for the seven days beside it. */
        private const val STREAK_PLAY_DP = 56
        private const val SMALL_LINE_DP = 64
        private const val UNIT_SCALE = 0.6f
        private const val DOT = "● "
    }
}
