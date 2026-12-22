package com.ridecomp.feature.training.model

import androidx.compose.runtime.Immutable
import com.ridecomp.core.config.Units
import com.ridecomp.core.config.WorkoutConfig
import com.ridecomp.core.config.WorkoutDefaults
import com.ridecomp.core.model.StepEnd
import com.ridecomp.core.model.StepKind
import com.ridecomp.core.model.StepTarget
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.model.WorkoutStep
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToInt

/** What a step aims at, as a chip in the step sheet. */
enum class TargetType { NONE, HEART_RATE, POWER, SPEED, CADENCE }

enum class DraftError { END, TARGET }

/** A step while it is edited: numbers stay text, in the rider's units, until saved (T23.2b, mockup 8.3). */
@Immutable
data class StepDraft(
    val kind: StepKind = StepKind.WORK,
    val isDistance: Boolean = false,
    val minutes: String = "",
    val seconds: String = "",
    val distance: String = "",
    val targetType: TargetType = TargetType.NONE,
    val targetMin: String = "",
    val targetMax: String = "",
    val errors: Set<DraftError> = emptySet(),
    /** The step this was opened from: numbers left alone keep its exact value instead of the rounded text. */
    val original: WorkoutStep? = null,
) {
    internal val endTexts get() = listOf(isDistance.toString(), minutes, seconds, distance)
    internal val targetTexts get() = listOf(targetType.name, targetMin, targetMax)

    /** The range currently typed, when it is a whole-number HR or power target (to mark its zone chip). */
    val range: Pair<Int, Int>?
        get() = targetMin.toIntOrNull()?.let { min -> targetMax.toIntOrNull()?.let { min to it } }

    fun withRange(target: StepTarget): StepDraft = when (target) {
        is StepTarget.HeartRate -> copy(targetMin = target.minBpm.toString(), targetMax = target.maxBpm.toString())
        is StepTarget.Power -> copy(targetMin = target.minW.toString(), targetMax = target.maxW.toString())
        is StepTarget.Cadence -> copy(targetMin = target.minRpm.toString(), targetMax = target.maxRpm.toString())
        is StepTarget.Speed, StepTarget.None -> this
    }

    companion object {
        /** Longest text accepted in a number field; anything longer is a typo. */
        const val MAX_DIGITS = 7
        val NEW = of(
            WorkoutStep(StepKind.WORK, StepEnd.Time(WorkoutDefaults.STEP_DURATION_S), StepTarget.None),
            UnitSystem.METRIC,
        )

        fun of(step: WorkoutStep, units: UnitSystem): StepDraft {
            val base = when (val end = step.end) {
                is StepEnd.Time -> StepDraft(
                    kind = step.kind,
                    original = step,
                    minutes = (end.durationS / Units.SECONDS_PER_MINUTE).toString(),
                    seconds = (end.durationS % Units.SECONDS_PER_MINUTE).toString(),
                )
                is StepEnd.Distance -> StepDraft(
                    kind = step.kind,
                    original = step,
                    isDistance = true,
                    distance = decimalText(end.distanceM / units.metersPerUnit, DISTANCE_DECIMALS),
                )
            }
            return when (val target = step.target) {
                StepTarget.None -> base
                is StepTarget.HeartRate -> base.copy(targetType = TargetType.HEART_RATE).withRange(target)
                is StepTarget.Power -> base.copy(targetType = TargetType.POWER).withRange(target)
                is StepTarget.Cadence -> base.copy(targetType = TargetType.CADENCE).withRange(target)
                is StepTarget.Speed -> base.copy(
                    targetType = TargetType.SPEED,
                    targetMin = decimalText(target.minMps * units.speedPerMps, SPEED_DECIMALS),
                    targetMax = decimalText(target.maxMps * units.speedPerMps, SPEED_DECIMALS),
                )
            }
        }

        private fun decimalText(value: Double, decimals: Int): String =
            BigDecimal(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

        /** One metre. */
        private const val DISTANCE_DECIMALS = 3
        private const val SPEED_DECIMALS = 2
    }
}

private val UnitSystem.metersPerUnit: Double
    get() = if (this == UnitSystem.METRIC) Units.METERS_PER_KM else Units.METERS_PER_MILE

private val UnitSystem.speedPerMps: Double
    get() = if (this == UnitSystem.METRIC) Units.KMH_PER_MPS else Units.MPH_PER_MPS

/** What the draft lacks or has out of range; empty = [toStep] gives a step. */
fun StepDraft.findErrors(units: UnitSystem): Set<DraftError> = buildSet {
    if (end(units) == null) add(DraftError.END)
    if (target(units) == null) add(DraftError.TARGET)
}

/** The step in SI units, or null when a number is missing or out of range (SEC-IN-02). */
fun StepDraft.toStep(units: UnitSystem): WorkoutStep? =
    end(units)?.let { end -> target(units)?.let { target -> WorkoutStep(kind, end, target) } }

private fun StepDraft.end(units: UnitSystem): StepEnd? =
    original?.takeIf { StepDraft.of(it, units).endTexts == endTexts }?.end ?: parseEnd(units)

private fun StepDraft.target(units: UnitSystem): StepTarget? =
    original?.takeIf { StepDraft.of(it, units).targetTexts == targetTexts }?.target ?: parseTarget(units)

private fun StepDraft.parseEnd(units: UnitSystem): StepEnd? = if (isDistance) {
    number(distance)?.let { it * units.metersPerUnit }
        ?.takeIf { it > 0.0 && it <= WorkoutConfig.MAX_STEP_DISTANCE_M }
        ?.let(StepEnd::Distance)
} else {
    // An empty box counts as zero: "20 min" needs no "0 s".
    val minutePart = if (minutes.isBlank()) 0L else minutes.toLongOrNull()
    val secondPart = if (seconds.isBlank()) 0L else seconds.toLongOrNull()
    if (minutePart == null || secondPart == null) {
        null
    } else {
        (minutePart * Units.SECONDS_PER_MINUTE + secondPart)
            .takeIf { secondPart in 0 until Units.SECONDS_PER_MINUTE && it in 1..WorkoutConfig.MAX_STEP_DURATION_S }
            ?.let(StepEnd::Time)
    }
}

private fun StepDraft.parseTarget(units: UnitSystem): StepTarget? = when (targetType) {
    TargetType.NONE -> StepTarget.None
    TargetType.HEART_RATE -> wholeRange(WorkoutConfig.MAX_HEART_RATE_BPM)?.let {
        StepTarget.HeartRate(it.first, it.last)
    }
    TargetType.POWER -> wholeRange(WorkoutConfig.MAX_POWER_W)?.let { StepTarget.Power(it.first, it.last) }
    TargetType.CADENCE -> wholeRange(WorkoutConfig.MAX_CADENCE_RPM)?.let { StepTarget.Cadence(it.first, it.last) }
    TargetType.SPEED -> decimalRange(WorkoutConfig.MAX_SPEED_MPS * units.speedPerMps)?.let { (min, max) ->
        StepTarget.Speed(min / units.speedPerMps, max / units.speedPerMps)
    }
}

private fun StepDraft.wholeRange(limit: Int): IntRange? =
    decimalRange(limit.toDouble())?.let { (min, max) -> min.roundToInt()..max.roundToInt() }

private fun StepDraft.decimalRange(limit: Double): Pair<Double, Double>? {
    val min = number(targetMin) ?: return null
    val max = number(targetMax)?.takeIf { it > 0.0 && it <= limit }
    return if (max != null && min in 0.0..max) min to max else null
}

/** What a number field keeps of typed [text]: digits of any script as 0-9, decimal signs when allowed. */
fun numberInput(text: String, isDecimal: Boolean): String = text
    .mapNotNull { sign -> sign.digitToIntOrNull()?.digitToChar() ?: sign.takeIf { isDecimal && it in DECIMAL_SIGNS } }
    .take(StepDraft.MAX_DIGITS)
    .joinToString("")

private const val DECIMAL_SIGNS = ".,"

/** Accepts a decimal comma or point. */
private fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
