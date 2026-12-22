package com.ridecomp.feature.training

import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.WorkoutStep
import com.ridecomp.feature.training.model.DraftError
import com.ridecomp.feature.training.model.StepDraft
import com.ridecomp.feature.training.model.TargetType
import com.ridecomp.feature.training.model.findErrors
import com.ridecomp.feature.training.model.numberInput
import com.ridecomp.feature.training.model.toStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StepDraftTest {
    private val metric = UnitSystem.METRIC

    @Test
    fun `every kind of step survives the trip through the sheet`() {
        listOf(
            WorkoutStep(StepKind.WARMUP, StepEnd.Time(925), StepTarget.None),
            WorkoutStep(StepKind.WORK, StepEnd.Time(1_200), StepTarget.Power(230, 250)),
            WorkoutStep(StepKind.WORK, StepEnd.Time(60), StepTarget.HeartRate(0, 119)),
            WorkoutStep(StepKind.RECOVERY, StepEnd.Distance(1_000.0), StepTarget.Cadence(85, 95)),
        ).forEach { step -> assertEquals(step, StepDraft.of(step, metric).toStep(metric)) }
    }

    @Test
    fun `distance and speed are typed in the rider's units`() {
        val draft =
            StepDraft(
                isDistance = true,
                distance = "1,5",
                targetType = TargetType.SPEED,
                targetMin = "18",
                targetMax = "36",
            )
        val step = assertNotNull(draft.toStep(metric))
        assertEquals(1_500.0, (step.end as StepEnd.Distance).distanceM, 1e-6)
        assertEquals(10.0, (step.target as StepTarget.Speed).maxMps, 1e-6)

        val imperial = assertNotNull(draft.toStep(UnitSystem.IMPERIAL))
        assertEquals(2_414.016, (imperial.end as StepEnd.Distance).distanceM, 1e-6)
        assertEquals("1.5", StepDraft.of(imperial, UnitSystem.IMPERIAL).distance)
        assertEquals("36", StepDraft.of(imperial, UnitSystem.IMPERIAL).targetMax)
    }

    @Test
    fun `numbers left alone keep their exact value`() {
        val speed = StepTarget.Speed(7.123456, 8.654321)
        listOf(125.0, 4.0, 0.4, 402.0).forEach { distanceM ->
            val step = WorkoutStep(StepKind.WORK, StepEnd.Distance(distanceM), speed)
            UnitSystem.entries.forEach { units ->
                assertEquals(step, StepDraft.of(step, units).toStep(units))
                assertEquals(speed, StepDraft.of(step, units).copy(distance = "2").toStep(units)?.target)
            }
        }
        val opened = StepDraft.of(WorkoutStep(StepKind.WORK, StepEnd.Distance(125.0), speed), metric)
        assertEquals("0.125", opened.distance)
        assertEquals(StepEnd.Distance(2_000.0), opened.copy(distance = "2").toStep(metric)?.end)
    }

    @Test
    fun `number fields keep digits of any script`() {
        assertEquals("120", numberInput("١٢٠", isDecimal = false))
        assertEquals("12", numberInput("1.2-", isDecimal = false))
        assertEquals("1,25", numberInput("1,25 km", isDecimal = true))
        assertEquals(StepDraft.MAX_DIGITS, numberInput("1".repeat(20), isDecimal = false).length)
    }

    @Test
    fun `an empty box counts as zero but the whole time can't be zero`() {
        assertEquals(StepEnd.Time(1_200), StepDraft(minutes = "20").toStep(metric)?.end)
        assertEquals(StepEnd.Time(30), StepDraft(seconds = "30").toStep(metric)?.end)
        assertNull(StepDraft().toStep(metric))
    }

    @Test
    fun `broken numbers give the matching error`() {
        listOf(
            StepDraft(minutes = "1", seconds = "60"),
            StepDraft(minutes = "999999"),
            StepDraft(isDistance = true, distance = "0"),
            StepDraft(isDistance = true, distance = "1.2.3"),
            StepDraft(isDistance = true, distance = "999999"),
        ).forEach { assertEquals(setOf(DraftError.END), it.findErrors(metric), it.toString()) }

        val ok = StepDraft(minutes = "5", targetType = TargetType.HEART_RATE)
        listOf("" to "", "150" to "", "160" to "150", "0" to "0", "100" to "999").forEach { (min, max) ->
            val draft = ok.copy(targetMin = min, targetMax = max)
            assertEquals(setOf(DraftError.TARGET), draft.findErrors(metric), "$min-$max")
            assertNull(draft.toStep(metric))
        }
    }
}
