package com.ridecomp.data.json

import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.Workout
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** T23.2a: workout items JSON — round trip, and damaged input never half-decodes. */
class WorkoutsJsonTest {
    private val items = listOf(
        WorkoutItem.Single(WorkoutStep(StepKind.WARMUP, StepEnd.Time(900), StepTarget.HeartRate(100, 130))),
        WorkoutItem.Repeat(
            2,
            listOf(
                WorkoutStep(StepKind.WORK, StepEnd.Time(1_200), StepTarget.Power(230, 250)),
                WorkoutStep(StepKind.RECOVERY, StepEnd.Distance(1_000.0), StepTarget.Cadence(85, 95)),
            ),
        ),
        WorkoutItem.Single(WorkoutStep(StepKind.WORK, StepEnd.Distance(2_500.5), StepTarget.Speed(8.5, 9.75))),
        WorkoutItem.Single(WorkoutStep(StepKind.COOLDOWN, StepEnd.Time(600), StepTarget.None)),
    )

    @Test
    fun `items survive a round trip`() {
        assertEquals(items, WorkoutsJson.decode(WorkoutsJson.encode(items)))
    }

    @Test
    fun `damaged or unknown input decodes to null`() {
        val valid = WorkoutsJson.encode(items)
        listOf(
            null,
            "",
            "not json",
            "[]",
            """{"v":99,"items":[]}""",
            valid.replace("\"work\"", "\"sprint\""),
            valid.replace("\"power\"", "\"lactate\""),
            valid.replace("\"dist\"", "\"laps\""),
            valid.replace("\"repeat\"", "\"loop\""),
            valid.replace("\"lo\":230,", ""),
            valid.replace("\"n\":2", "\"n\":\"2\""),
            valid.replace("\"ev\":1200", "\"ev\":1200.5"),
        ).forEach { assertNull(WorkoutsJson.decode(it), "$it") }
    }

    @Test
    fun `the copy on a ride keeps the name and steps but not the id`() {
        val copy = WorkoutsJson.encodeSnapshot(Workout(7, "Tempo", items))

        assertEquals(Workout(0, "Tempo", items), WorkoutsJson.decodeSnapshot(copy))
    }

    @Test
    fun `a missing, damaged or invalid copy decodes to null`() {
        val valid = WorkoutsJson.encodeSnapshot(Workout(name = "Tempo", items = items))
        listOf(
            null,
            "{",
            WorkoutsJson.encode(items),
            valid.replace("\"Tempo\"", "7"),
            valid.replace("\"Tempo\"", "\" \""),
            WorkoutsJson.encodeSnapshot(Workout(name = "Tempo", items = emptyList())),
        ).forEach { assertNull(WorkoutsJson.decodeSnapshot(it), "$it") }
    }

    @Test
    fun `empty list round trips`() {
        assertEquals(emptyList(), WorkoutsJson.decode(WorkoutsJson.encode(emptyList())))
    }
}
