package com.ridecomp.core.usecase

import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.WorkoutItem
import com.ridecomp.core.model.WorkoutStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkoutEditingTest {
    private fun step(seconds: Long) = WorkoutStep(StepKind.WORK, StepEnd.Time(seconds), StepTarget.None)

    private val a = step(1)
    private val b = step(2)
    private val c = step(3)
    private val d = step(4)
    private val block = WorkoutItem.Repeat(2, listOf(b, c))
    private val items = listOf(WorkoutItem.Single(a), block, WorkoutItem.Single(d))

    @Test
    fun `moving reorders and ignores indices that do not exist`() {
        assertEquals(listOf(2, 3, 1), listOf(1, 2, 3).moved(0, 2))
        assertEquals(listOf(3, 1, 2), listOf(1, 2, 3).moved(2, 0))
        assertEquals(listOf(1, 2), listOf(1, 2).moved(0, 5))
        assertEquals(listOf(1, 2), listOf(1, 2).moved(-1, 0))
    }

    @Test
    fun `a step is found only through a matching reference`() {
        assertEquals(a, WorkoutEditing.stepAt(items, StepRef(0)))
        assertEquals(c, WorkoutEditing.stepAt(items, StepRef(1, 1)))
        assertNull(WorkoutEditing.stepAt(items, StepRef(0, 0)))
        assertNull(WorkoutEditing.stepAt(items, StepRef(1)))
        assertNull(WorkoutEditing.stepAt(items, StepRef(9)))
    }

    @Test
    fun `replacing touches one step, alone or inside a block`() {
        assertEquals(WorkoutItem.Single(d), WorkoutEditing.replaceStep(items, StepRef(0), d)[0])
        assertEquals(block.copy(steps = listOf(b, a)), WorkoutEditing.replaceStep(items, StepRef(1, 1), a)[1])
        assertEquals(items, WorkoutEditing.replaceStep(items, StepRef(1, 7), a))
    }

    @Test
    fun `removing the last step of a block removes the block`() {
        val once = WorkoutEditing.removeStep(items, StepRef(1, 0))
        assertEquals(block.copy(steps = listOf(c)), once[1])
        assertEquals(
            listOf<WorkoutItem>(WorkoutItem.Single(a), WorkoutItem.Single(d)),
            WorkoutEditing.removeStep(once, StepRef(1, 0)),
        )
        assertEquals(items.drop(1), WorkoutEditing.removeStep(items, StepRef(0)))
        assertEquals(items, WorkoutEditing.removeStep(items, StepRef(5)))
    }

    @Test
    fun `block steps reorder and the repeat count stays in range`() {
        assertEquals(block.copy(steps = listOf(c, b)), WorkoutEditing.moveStepInBlock(items, 1, 0, 1)[1])
        assertEquals(items, WorkoutEditing.moveStepInBlock(items, 0, 0, 1))
        assertEquals(block.copy(count = 3), WorkoutEditing.changeRepeat(items, 1, 1)[1])
        assertEquals(block.copy(count = 1), WorkoutEditing.changeRepeat(items, 1, -9)[1])
        assertEquals(block.copy(count = WorkoutConfig.MAX_REPEAT), WorkoutEditing.changeRepeat(items, 1, 99)[1])
        assertEquals(items, WorkoutEditing.changeRepeat(items, 0, 1))
    }

    @Test
    fun `a step joins the block above or below and can leave it again`() {
        assertTrue(WorkoutEditing.canJoinBlock(items, StepRef(0)))
        assertFalse(WorkoutEditing.canJoinBlock(items, StepRef(1, 0)))
        assertFalse(WorkoutEditing.canJoinBlock(listOf(WorkoutItem.Single(a)), StepRef(0)))

        assertEquals(
            listOf(block.copy(steps = listOf(a, b, c)), WorkoutItem.Single(d)),
            WorkoutEditing.joinBlock(items, StepRef(0)),
        )
        assertEquals(
            listOf(WorkoutItem.Single(a), block.copy(steps = listOf(b, c, d))),
            WorkoutEditing.joinBlock(items, StepRef(2)),
        )
        assertEquals(items, WorkoutEditing.joinBlock(items, StepRef(1, 0)))

        assertEquals(
            listOf(WorkoutItem.Single(a), block.copy(steps = listOf(c)), WorkoutItem.Single(b), WorkoutItem.Single(d)),
            WorkoutEditing.leaveBlock(items, StepRef(1, 0)),
        )
        val single = listOf(WorkoutItem.Repeat(2, listOf(a)))
        assertEquals(listOf<WorkoutItem>(WorkoutItem.Single(a)), WorkoutEditing.leaveBlock(single, StepRef(0, 0)))
        assertEquals(items, WorkoutEditing.leaveBlock(items, StepRef(0)))
    }

    @Test
    fun `the zone of a target needs HR max or FTP`() {
        assertEquals(4, StepTarget.HeartRate(160, 179).zone(hrMaxBpm = 200, ftpW = null))
        assertEquals(4, StepTarget.Power(230, 250).zone(hrMaxBpm = null, ftpW = 250))
        assertNull(StepTarget.Power(230, 250).zone(hrMaxBpm = 200, ftpW = null))
        assertNull(StepTarget.Cadence(85, 95).zone(200, 250))
    }
}
