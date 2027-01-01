package com.ridecomp.feature.training.ui.share

import android.content.res.Resources
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.efforts.BestEffortKey
import com.ridecomp.core.engine.efforts.BestEffortType
import com.ridecomp.core.engine.share.PacedLine
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareFont
import com.ridecomp.core.engine.share.ShareRecord
import com.ridecomp.core.engine.share.ShareSplit
import com.ridecomp.core.engine.share.ShareStat
import com.ridecomp.core.engine.share.ShareStyle
import com.ridecomp.core.engine.share.SplitGroup
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.usecase.ShareCardData
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.model.label
import com.ridecomp.feature.training.model.valueText
import com.ridecomp.feature.training.viewmodel.shareStats
import com.ridecomp.ui.map.RouteSnapshot
import com.ridecomp.ui.theme.OutfitFont
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Everything one share card is drawn from; the same input gives the same picture at every size (D-302). */
@Immutable
internal data class CardInput(
    val design: ShareDesign,
    val style: ShareStyle,
    val facts: CardFacts,
    val icons: CardIcons,
    val line: PacedLine = PacedLine(emptyList()),
    val photo: ImageBitmap? = null,
    val map: CardMap? = null,
    /** What lies behind the glass, already blurred; null while it is being made. */
    val blurred: ImageBitmap? = null,
    /** Of the event designs only. */
    val event: CardEvent? = null,
)

/** The map picture with the source that must be printed on it. */
@Immutable
internal class CardMap(val snapshot: RouteSnapshot, val credit: String)

/** White pictures, tinted where they are drawn; plain bitmaps can be drawn on any thread. */
@Immutable
internal class CardIcons(val bike: ImageBitmap, val trophy: ImageBitmap, val picture: ImageBitmap)

/** One statistic: "684 m" + "climbed"; [title] is its name on the list layouts. */
internal data class CardStat(
    val stat: ShareStat,
    val value: String,
    val label: String,
    val title: String,
    val full: String,
)

/** The number of the record card: "48:12", "1:36 faster". */
internal data class CardRecord(val title: String, val value: String, val gain: String)

/** The ride in words and numbers, in the app's language and units. */
@Immutable
internal class CardFacts(private val data: ShareCardData, unitSystem: UnitSystem, private val resources: Resources) {
    private val isMetric = unitSystem == UnitSystem.METRIC
    private val locale: Locale = resources.configuration.locales[0]
    val language: String = locale.language
    private val formatter = UnitFormatter(unitSystem, locale)
    private val totals: RideTotals = data.activity.totals
    private val date =
        Instant.ofEpochMilli(data.activity.startedAtMs).atZone(ZoneId.systemDefault()).toLocalDate()

    val name: String = data.activity.name
    val dateFull: String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    val dateShort: String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val weekday: String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
    val dayMonth: String = date.format(DateTimeFormatter.ofPattern(DAY_MONTH_PATTERN, locale))

    val distance: String = decimal(totals.distanceM / if (isMetric) Units.METERS_PER_KM else Units.METERS_PER_MILE)
    val distanceUnit: String = formatter.distanceUnit
    val ascent: String = height(totals.ascentM)
    val ascentUnit: String = word(R.string.share_card_climbed_unit, formatter.elevationUnit)
    val speedUnit: String = formatter.speedUnit
    val longUnitRes: Int = if (isMetric) R.string.share_card_kilometres else R.string.share_card_miles
    val details = data.details
    val splits: List<ShareSplit> = if (isMetric) details.splitsKm else details.splitsMi

    /** Altitude with its gaps filled by the point before, in metres; empty without altitude. */
    val elevation: List<Float> = details.elevationM.let { all ->
        var last = all.firstNotNullOfOrNull { it } ?: return@let emptyList()
        all.map { value -> (value ?: last).also { last = it }.toFloat() }
    }
    val highest: String = "${height(elevation.maxOrNull()?.toDouble() ?: 0.0)} ${formatter.elevationUnit}"
    val zones: List<Long> = details.zonesS

    /** "2 new PRs · 1 segment", empty without records. */
    val badges: String = listOf(
        R.plurals.share_badge_records to details.records,
        R.plurals.share_badge_segments to details.segmentRecords,
    ).filter { it.second > 0 }.joinToString(" · ") { (id, count) -> resources.getQuantityString(id, count, count) }
    val record: CardRecord? = details.record?.let(::recordText)

    val availableStats: List<ShareStat> = data.shareStats()

    fun word(id: Int, vararg arguments: Any): String = resources.getString(id, *arguments)

    fun duration(seconds: Double): String = formatter.duration((seconds * Units.MS_PER_SECOND).roundToLong())

    fun speed(mps: Double): String = formatter.speed(mps)

    fun wholeSpeed(mps: Double): String = formatter.wholeSpeed(mps)

    fun climb(group: SplitGroup): String = group.split.climbM?.let { climbM ->
        val sign = when {
            climbM <= -HALF_METER -> UnitFormatter.MINUS_SIGN
            climbM >= HALF_METER -> UnitFormatter.PLUS_SIGN
            else -> ""
        }
        "$sign${height(abs(climbM))} ${formatter.elevationUnit}"
    }.orEmpty()

    fun stat(stat: ShareStat): CardStat {
        val value = when (stat) {
            ShareStat.DISTANCE -> "$distance $distanceUnit"
            ShareStat.TIME -> formatter.duration(totals.movingS * Units.MS_PER_SECOND)
            ShareStat.ASCENT -> "$ascent ${formatter.elevationUnit}"
            ShareStat.AVG_SPEED -> formatter.speed(totals.avgSpeedMps)
            ShareStat.AVG_HEART_RATE -> "${formatter.integer(totals.avgHeartRateBpm)} $BPM"
            ShareStat.AVG_POWER -> "${formatter.integer(totals.avgPowerW)} $WATT"
            ShareStat.CALORIES -> "${formatter.integer(totals.calories)} $KCAL"
        }
        val full = if (stat == ShareStat.AVG_SPEED) "$value $speedUnit" else value
        return CardStat(stat, value, statLabel(stat), word(stat.titleRes()), full)
    }

    /** The sums of several rides, each with what it is below it: "86,3", "km". */
    fun totals(of: RideTotals): List<Pair<String, String>> = listOf(
        decimal(of.distanceM / if (isMetric) Units.METERS_PER_KM else Units.METERS_PER_MILE) to distanceUnit,
        formatter.duration(of.movingS * Units.MS_PER_SECOND) to word(R.string.share_card_time),
        height(of.ascentM) to ascentUnit,
    )

    /** "Selesai 24 Februari 2027". */
    fun doneOn(atMs: Long): String {
        val day = Instant.ofEpochMilli(atMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return word(
            R.string.share_event_done_on,
            day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)),
        )
    }

    private fun statLabel(stat: ShareStat): String = when (stat) {
        ShareStat.DISTANCE -> word(R.string.share_card_distance)
        ShareStat.TIME -> word(R.string.share_card_time)
        ShareStat.ASCENT -> word(R.string.share_card_ascent)
        ShareStat.AVG_SPEED -> word(R.string.share_card_avg_speed, speedUnit)
        ShareStat.AVG_HEART_RATE, ShareStat.AVG_POWER -> word(R.string.share_card_average)
        ShareStat.CALORIES -> word(R.string.share_card_calories)
    }

    private fun recordText(record: ShareRecord): CardRecord {
        val difference = abs(record.value - record.previous)
        val text = record.key.valueText(difference, formatter)
        return CardRecord(
            title = record.key.label(resources),
            value = record.key.valueText(record.value, formatter),
            gain = word(record.key.gainRes(), text),
        )
    }

    private fun decimal(value: Double): String = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(value)

    private fun height(meters: Double): String = NumberFormat.getIntegerInstance(locale)
        .format((if (isMetric) meters else meters / Units.METERS_PER_FOOT).roundToInt())

    private companion object {
        const val DAY_MONTH_PATTERN = "d MMM"

        /** Less than this rounds to 0, which has no sign. */
        const val HALF_METER = 0.5
        const val BPM = "bpm"
        const val WATT = "W"
        const val KCAL = "kcal"
    }
}

private fun BestEffortKey.gainRes(): Int = when {
    this == BestEffortKey.LONGEST_RIDE -> R.string.share_card_farther
    this == BestEffortKey.FASTEST_AVG_SPEED -> R.string.share_card_faster
    type == BestEffortType.DISTANCE || type == BestEffortType.SPEED -> R.string.share_card_faster
    else -> R.string.share_card_more
}

internal fun ShareStat.titleRes(): Int = when (this) {
    ShareStat.DISTANCE -> R.string.share_stat_distance
    ShareStat.TIME -> R.string.share_stat_time
    ShareStat.ASCENT -> R.string.share_stat_ascent
    ShareStat.AVG_SPEED -> R.string.share_stat_speed
    ShareStat.AVG_HEART_RATE -> R.string.share_stat_heart_rate
    ShareStat.AVG_POWER -> R.string.share_stat_power
    ShareStat.CALORIES -> R.string.share_stat_calories
}

internal fun ShareFont.family(): FontFamily = when (this) {
    ShareFont.OUTFIT -> OutfitFont
    ShareFont.CONDENSED -> CONDENSED
    ShareFont.SERIF -> FontFamily.Serif
    ShareFont.MONO -> FontFamily.Monospace
}

private val CARD_WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)
private val CONDENSED = FontFamily(
    CARD_WEIGHTS.map { Font(DeviceFontFamilyName("sans-serif-condensed"), it) },
)
