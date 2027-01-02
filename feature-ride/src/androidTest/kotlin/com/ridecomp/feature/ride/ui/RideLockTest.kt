package com.ridecomp.feature.ride.ui

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ridecomp.core.engine.recording.ActiveReminder
import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.ReminderType
import com.ridecomp.core.engine.safety.IncidentAction
import com.ridecomp.core.engine.safety.IncidentState
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.ui.theme.RideCompTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The locked ride screen (T10.30): a sleeve, rain or a pocket may touch it anywhere. */
@RunWith(AndroidJUnit4::class)
class RideLockTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val live = mutableStateOf(LiveRide(status = RideStatus.RECORDING, hasGpsFix = true))
    private val actions = mutableListOf<Any>()

    @Before
    fun showTheRide() {
        compose.setContent {
            RideCompTheme {
                RideScreen(
                    live = live,
                    formatter = UnitFormatter(UnitSystem.METRIC),
                    onAction = { actions += it },
                    onIncident = { actions += it },
                    isSosAvailable = true,
                )
            }
        }
    }

    @Test
    fun without_the_lock_everything_answers() {
        compose.onRoot().performTouchInput { swipeLeft() }
        page(2).assertIsDisplayed()
        text(R.string.ride_lap).performClick()

        assertEquals(1, actions.size)
    }

    @Test
    fun locked_neither_a_swipe_nor_a_button_does_anything() {
        live.value = live.value.copy(reminder = ActiveReminder(ReminderType.DRINK, shownAtMs = 0))
        lock()

        compose.onRoot().performTouchInput { swipeLeft() }
        text(R.string.ride_reminder_done).performTouchInput { click() }

        page(1).assertIsDisplayed()
        text(R.string.ride_pause).assertDoesNotExist()
        text(R.string.ride_lap).assertDoesNotExist()
        assertEquals(emptyList<Any>(), actions)
    }

    @Test
    fun only_a_full_second_unlocks() {
        lock()

        text(R.string.ride_unlock).performTouchInput { click() }
        text(R.string.ride_unlock).performTouchInput { longClick(durationMillis = TOO_SHORT_MS) }
        label(R.string.ride_locked).assertIsDisplayed()

        text(R.string.ride_unlock).performTouchInput { longClick(durationMillis = LONG_ENOUGH_MS) }
        label(R.string.ride_lock).assertIsDisplayed()
        text(R.string.ride_lap).performClick()
        assertEquals(1, actions.size)
    }

    /** A wet sleeve brushes over the bar: it ends outside it, long before the second is over. */
    @Test
    fun a_finger_that_slides_off_does_not_unlock() {
        lock()

        text(R.string.ride_unlock).performTouchInput { slideOff() }

        label(R.string.ride_locked).assertIsDisplayed()
    }

    @Test
    fun a_finger_that_slides_off_sos_sends_nothing() {
        live.value = live.value.copy(status = RideStatus.PAUSED)

        label(R.string.incident_sos_hold).performTouchInput { slideOff() }

        assertEquals(emptyList<Any>(), actions)
    }

    /** The volume button pauses a locked ride. */
    @Test
    fun paused_while_locked_only_sos_answers() {
        lock()
        live.value = live.value.copy(status = RideStatus.PAUSED)

        text(R.string.ride_resume).performTouchInput { click() }
        text(R.string.ride_finish_save).performTouchInput { click() }
        assertEquals(emptyList<Any>(), actions)

        label(R.string.incident_sos_hold).performTouchInput { longClick(durationMillis = SOS_MS) }
        assertEquals(listOf<Any>(IncidentAction.SOS), actions)
        text(R.string.ride_unlock).performTouchInput { longClick(durationMillis = LONG_ENOUGH_MS) }
        text(R.string.ride_resume).performClick()
        assertEquals(2, actions.size)
    }

    @Test
    fun an_incident_is_answered_through_the_lock_and_leaves_it_on() {
        lock()
        live.value = live.value.copy(incident = IncidentState.Countdown(deadlineMs = COUNTDOWN_MS, isManual = false))
        text(R.string.incident_ok).performTouchInput { click() }
        assertEquals(listOf<Any>(IncidentAction.CANCEL), actions)

        live.value = live.value.copy(incident = IncidentState.None)
        label(R.string.ride_locked).assertIsDisplayed()
    }

    @Test
    fun the_back_gesture_does_not_leave_a_locked_ride() {
        lock()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        compose.activityRule.scenario.onActivity { assertFalse(it.isFinishing) }
    }

    private fun TouchInjectionScope.slideOff() {
        down(center)
        moveTo(Offset(center.x, -height.toFloat()), delayMillis = BRUSH_MS)
        up()
    }

    private fun lock() {
        label(R.string.ride_lock).performClick()
        label(R.string.ride_locked).assertIsDisplayed()
    }

    private fun text(@StringRes id: Int) = compose.onNodeWithText(compose.activity.getString(id))

    private fun label(@StringRes id: Int) = compose.onNodeWithContentDescription(compose.activity.getString(id))

    private fun page(number: Int) = compose.onNodeWithContentDescription(
        compose.activity.getString(R.string.ride_page_indicator, number, PAGES),
    )

    private companion object {
        const val PAGES = 4
        const val TOO_SHORT_MS = 800L
        const val LONG_ENOUGH_MS = 1_100L
        const val BRUSH_MS = 100L
        const val SOS_MS = 3_200L
        const val COUNTDOWN_MS = 30_000L
    }
}
