package com.ridecomp.core.engine.metrics

import com.ridecomp.core.config.AutoPauseConfig
import com.ridecomp.core.config.GpsConfig
import com.ridecomp.core.config.RecordingConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.recording.SensorRideMetrics
import com.ridecomp.core.engine.sensors.SensorSnapshot
import com.ridecomp.core.model.RiderProfile
import java.io.File
import java.util.Locale
import kotlin.math.abs

/** One recorded second; [distanceM] and [timeS] count from the start of the ride. */
internal data class PowerSecond(
    val timeS: Long,
    val distanceM: Double,
    val powerW: Int,
    val cadenceRpm: Int,
    val altitudeM: Double,
)

/** A ride with a real power meter. */
internal class PowerRide(val name: String, val weightKg: Double, val seconds: List<PowerSecond>) {
    companion object {
        /** First line `weight,<kg>`, then `secs,km,power,hr,cad,alt` (see `scripts/power/get_rides.py`). */
        fun parse(name: String, text: String): PowerRide {
            val lines = text.trim().lines()
            val seconds = lines.drop(2).map { line ->
                val fields = line.split(',').map { it.toDoubleOrNull() ?: 0.0 }
                PowerSecond(
                    timeS = fields[0].toLong(),
                    distanceM = fields[1] * Units.METERS_PER_KM,
                    powerW = fields[2].toInt(),
                    cadenceRpm = fields[4].toInt(),
                    altitudeM = fields[5],
                )
            }
            return PowerRide(name, lines.first().substringAfter(',').toDouble(), seconds)
        }
    }
}

internal enum class Terrain { FLAT, CLIMB, DESCENT }

/** Averages over [seconds] moving seconds, those without pedalling included. */
internal data class PowerAverages(val seconds: Int, val powerW: Double, val estimateW: Double) {
    val errorPercent: Double get() = (estimateW - powerW) / powerW * Units.PERCENT
}

internal data class PowerResult(
    val name: String,
    val all: PowerAverages,
    /** The average POWER EST the app shows for the ride. */
    val shownW: Int,
    /** Mean difference of 30 s averages, in percent of the average power: how well it follows the effort. */
    val followErrorPercent: Double,
    val terrain: Map<Terrain, PowerAverages>,
) {
    val errorPercent: Double get() = all.errorPercent
    val shownErrorPercent: Double get() = (shownW - all.powerW) / all.powerW * Units.PERCENT
}

/** Replays rides through the app's own speed, grade and POWER EST code (T38.1). */
internal object PowerEstimateBenchmark {
    private const val TERRAIN_GRADE_PERCENT = 2.0
    private const val FOLLOW_WINDOW_S = 30
    private const val TARGET_PERCENT = 10.0

    private data class Second(val powerW: Int, val estimateW: Int, val terrain: Terrain)

    fun measure(ride: PowerRide, hasCadenceSensor: Boolean): PowerResult {
        // The rest as in a new profile: bike weight, road, on the hoods. The data does not have the real values.
        val sensors = SensorRideMetrics(RiderProfile(weightKg = ride.weightKg), ageYears = null)
        val elevation = ElevationTracker(AltitudeSource.BAROMETER)
        val climbRate = ClimbRate()
        val speed = ExponentialSmoother(GpsConfig.SPEED_EMA_ALPHA)
        val alpha = GpsConfig.speedAlphaFor(GpsConfig.SPEED_EMA_GOOD_ACCURACY_M)
        val seconds = ride.seconds.zipWithNext().mapNotNull { (previous, now) ->
            val durationS = now.timeS - previous.timeS
            if (durationS <= 0 || durationS * Units.MS_PER_SECOND > RecordingConfig.SAMPLE_MAX_AGE_MS) {
                return@mapNotNull null
            }
            val speedMps = speed.add((now.distanceM - previous.distanceM) / durationS, alpha)
            val isMoving = speedMps >= AutoPauseConfig.SPEED_THRESHOLD_MPS
            // As GPS altitude too: without one the app does not know how thin the air is.
            val climb = elevation.add(now.altitudeM, now.altitudeM, now.distanceM, isMoving)
            val timeMs = now.timeS * Units.MS_PER_SECOND
            climbRate.add(now.altitudeM, timeMs)
            if (!isMoving) return@mapNotNull null
            val snapshot = SensorSnapshot(
                cadenceRpm = now.cadenceRpm.takeIf { hasCadenceSensor },
                hasCadenceSensor = hasCadenceSensor,
            )
            val gradePercent = climbRate.gradePercent(timeMs, speedMps) ?: climb.gradePercent
            sensors.measure(snapshot, speedMps, gradePercent, climb.altitudeM)
                .also(sensors::add)
                .estPowerW
                ?.let { Second(now.powerW, it, terrainOf(climb.gradePercent)) }
        }
        val all = seconds.averages()
        return PowerResult(
            name = ride.name,
            all = all,
            shownW = sensors.live(SensorSnapshot()).avgEstimatedPowerW ?: 0,
            followErrorPercent = seconds.chunked(FOLLOW_WINDOW_S)
                .map { it.averages() }
                .map { abs(it.estimateW - it.powerW) }
                .average() / all.powerW * Units.PERCENT,
            terrain = seconds.groupBy { it.terrain }.mapValues { it.value.averages() },
        )
    }

    /** Measures `<folder>/tune` and `<folder>/check`; writes report.txt and one csv line per ride. */
    fun report(folder: File) {
        val text = StringBuilder()
        val csv = StringBuilder("group,cadence,ride,seconds,power,estimate,shown,error,shown_error,follow_error\n")
        for (group in listOf("tune", "check")) {
            val rides = File(folder, group).listFiles().orEmpty().filter { it.extension == "csv" }.sorted()
                .map { PowerRide.parse(it.nameWithoutExtension, it.readText()) }
            if (rides.isEmpty()) continue
            for (hasCadence in listOf(true, false)) {
                val results = rides.map { measure(it, hasCadence) }
                text.appendSummary("$group, ${if (hasCadence) "with" else "without"} cadence sensor", results)
                results.forEach { csv.appendResult(group, hasCadence, it) }
            }
        }
        File(folder, "report.txt").writeText(text.toString())
        File(folder, "rides.csv").writeText(csv.toString())
    }

    private fun terrainOf(gradePercent: Double?): Terrain = when {
        gradePercent == null -> Terrain.FLAT
        gradePercent >= TERRAIN_GRADE_PERCENT -> Terrain.CLIMB
        gradePercent <= -TERRAIN_GRADE_PERCENT -> Terrain.DESCENT
        else -> Terrain.FLAT
    }

    private fun List<Second>.averages() =
        PowerAverages(size, map { it.powerW }.average(), map { it.estimateW }.average())

    private fun StringBuilder.appendSummary(title: String, results: List<PowerResult>) {
        fun line(name: String, errors: List<Double>) {
            val median = errors.map(::abs).median().text()
            val hits = errors.count { abs(it) <= TARGET_PERCENT }
            appendLine("  $name: median |error| $median %, mean ${errors.average().text()} %, within 10 %: $hits")
        }
        appendLine("$title: ${results.size} rides, ${results.distinctBy { it.name.substringBefore('-') }.size} riders")
        line("average", results.map { it.errorPercent })
        line("average as shown", results.map { it.shownErrorPercent })
        appendLine("  30 s follow error: median ${results.map { it.followErrorPercent }.median().text()} %")
        Terrain.entries.forEach { terrain ->
            val parts = results.mapNotNull { it.terrain[terrain] }
            val total = parts.sumOf { it.seconds }
            val share = total * Units.PERCENT / results.sumOf { it.all.seconds }
            val real = parts.sumOf { it.powerW * it.seconds } / total
            val estimate = parts.sumOf { it.estimateW * it.seconds } / total
            appendLine(
                "  $terrain: ${share.text()} % of the time, real ${real.text()} W, estimate ${estimate.text()} W",
            )
        }
    }

    private fun StringBuilder.appendResult(group: String, hasCadence: Boolean, result: PowerResult) {
        val numbers = with(result) {
            listOf(all.powerW, all.estimateW, shownW.toDouble(), errorPercent, shownErrorPercent, followErrorPercent)
        }
        appendLine("$group,$hasCadence,${result.name},${result.all.seconds},${numbers.joinToString(",") { it.text() }}")
    }

    private fun Double.text() = "%.1f".format(Locale.ROOT, this)

    private fun List<Double>.median(): Double = sorted().let { (it[(size - 1) / 2] + it[size / 2]) / 2 }
}
