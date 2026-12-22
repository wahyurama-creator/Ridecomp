package com.ridecomp.feature.ride

import com.ridecomp.core.engine.recording.LiveRide
import com.ridecomp.core.engine.recording.LiveSensors
import com.ridecomp.core.engine.sensors.SensorKind
import com.ridecomp.core.engine.sensors.SensorSnapshot
import com.ridecomp.core.engine.sensors.SensorState
import com.ridecomp.core.engine.training.WorkoutStatus
import com.ridecomp.core.model.FlatStep
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.model.format
import com.ridecomp.feature.ride.model.isLapOfWorkout
import com.ridecomp.feature.ride.model.shownTarget
import com.ridecomp.feature.ride.model.stepFraction
import com.ridecomp.feature.ride.model.targetPosition
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkoutLabelsTest {
    private fun status(
        target: StepTarget = StepTarget.None,
        end: StepEnd = StepEnd.Time(60),
        value: Double? = null,
        remainingMs: Long? = null,
        remainingM: Double? = null,
    ) = WorkoutStatus(
        name = "Tempo",
        stepIndex = 0,
        stepCount = 2,
        step = FlatStep(WorkoutStep(StepKind.WORK, end, target)),
        remainingMs = remainingMs,
        remainingM = remainingM,
        targetValue = value,
    )

    @Test
    fun `a target shows only when this ride can measure it`() {
        val power = StepTarget.Power(230, 250)
        val noMeter = LiveRide(workout = status(power))
        assertNull(noMeter.shownTarget())
        assertEquals(power, noMeter.withSensor(SensorKind.POWER).shownTarget())
        assertEquals(power, LiveRide(workout = status(power, value = 240.0)).shownTarget())

        // Speed comes from the phone; a short GPS gap must not make the page jump.
        val speed = StepTarget.Speed(8.0, 9.0)
        assertEquals(speed, LiveRide(workout = status(speed)).shownTarget())
        // Indoors there is no GPS: only a speed sensor (or a value from the trainer) can tell the speed.
        val indoor = LiveRide(workout = status(speed), isGpsEnabled = false)
        assertNull(indoor.shownTarget())
        assertNull(indoor.withSensor(SensorKind.HEART_RATE).shownTarget())
        assertEquals(speed, indoor.withSensor(SensorKind.SPEED_CADENCE).shownTarget())
        assertNull(LiveRide(workout = status()).shownTarget())
        assertNull(LiveRide().shownTarget())
    }

    @Test
    fun `the target range is the middle of the scale`() {
        assertEquals(0.4f, targetPosition(230.0, 230.0, 250.0), TOLERANCE)
        assertEquals(0.5f, targetPosition(240.0, 230.0, 250.0), TOLERANCE)
        assertEquals(0.6f, targetPosition(250.0, 230.0, 250.0), TOLERANCE)
        assertEquals(0f, targetPosition(0.0, 230.0, 250.0))
        assertEquals(1f, targetPosition(900.0, 230.0, 250.0))
        // A target of one value.
        assertEquals(listOf(0f, 0.5f, 1f), listOf(89.0, 90.0, 91.0).map { targetPosition(it, 90.0, 90.0) })
    }

    @Test
    fun `the progress bar fills while the step runs`() {
        assertEquals(0.75f, status(remainingMs = 15_000).stepFraction(), TOLERANCE)
        val distance = status(end = StepEnd.Distance(1_000.0), remainingM = 900.0)
        assertEquals(0.1f, distance.stepFraction(), TOLERANCE)
        assertEquals(1f, WorkoutStatus(name = "", stepIndex = 2, stepCount = 2).stepFraction())
    }

    @Test
    fun `laps after the last step are normal laps again`() {
        val live = LiveRide(workout = status())
        assertTrue(live.isLapOfWorkout(2))
        assertFalse(live.isLapOfWorkout(3))
        assertFalse(LiveRide().isLapOfWorkout(1))
    }

    @Test
    fun `values are formatted in the target's unit`() {
        val metric = UnitFormatter(UnitSystem.METRIC, Locale.US)
        assertEquals("28.8", StepTarget.Speed(8.0, 9.0).format(8.0, metric))
        assertEquals("156", StepTarget.HeartRate(150, 160).format(155.6, metric))
        assertEquals(UnitFormatter.NO_VALUE, StepTarget.Power(1, 2).format(null, metric))
    }

    private companion object {
        const val TOLERANCE = 0.001f
    }
}

private fun LiveRide.withSensor(kind: SensorKind): LiveRide =
    copy(sensors = LiveSensors(snapshot = SensorSnapshot(states = mapOf(kind to SensorState(false, null)))))
