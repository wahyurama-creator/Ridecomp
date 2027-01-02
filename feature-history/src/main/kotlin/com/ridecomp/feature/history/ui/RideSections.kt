package com.ridecomp.feature.history.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.Bike
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.usecase.AnalysisSectionKind
import com.ridecomp.core.usecase.AnalysisStatKind
import com.ridecomp.core.usecase.FtpEstimate
import com.ridecomp.core.usecase.FtpSource
import com.ridecomp.core.usecase.ZoneTimeSlice
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiEvent
import com.ridecomp.feature.history.viewmodel.ActivityDetailUiState
import com.ridecomp.feature.history.viewmodel.DetailPowerZones
import com.ridecomp.feature.history.viewmodel.DetailSection
import com.ridecomp.feature.history.viewmodel.DetailSpeedSplits
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.AnalysisCard
import com.ridecomp.ui.component.AnalysisCardTexts
import com.ridecomp.ui.component.ChartBand
import com.ridecomp.ui.component.ChartColumn
import com.ridecomp.ui.component.ColumnChart
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.RideChart
import com.ridecomp.ui.component.RideChartLabels
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SplitChart
import com.ridecomp.ui.component.SplitChartLabels
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The bike and what the rider wrote about the ride (T10.32); both are changed from the pencil above. */
@Composable
internal fun RideNoteCard(bike: Bike?, note: String) {
    if (bike == null && note.isEmpty()) return
    RideCompCard {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            bike?.let {
                val style = RideCompTheme.typography.bodyStrong
                IconLine(UiR.drawable.ic_bike, stringResource(R.string.edit_ride_bike), it.displayName(), style)
            }
            if (bike != null && note.isNotEmpty()) {
                HorizontalDivider(color = RideCompTheme.colors.divider, thickness = RideCompDimens.dividerThickness)
            }
            if (note.isNotEmpty()) {
                val style = RideCompTheme.typography.body
                IconLine(UiR.drawable.ic_note, stringResource(R.string.edit_ride_note), note, style)
            }
        }
    }
}

@Composable
private fun IconLine(@DrawableRes iconRes: Int, label: String, text: String, style: TextStyle) {
    val colors = RideCompTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = colors.textSecondary,
            // As high as one line, so it stays beside the first one at every text size.
            modifier = Modifier.size(with(LocalDensity.current) { RideCompDimens.bodyLineHeight.toDp() }),
        )
        Text(text = text, style = style, color = colors.textPrimary)
    }
}

/** The ride at a glance (T27.5): distance large, then moving time, average speed and climb. */
@Composable
internal fun RideHeadline(totals: RideTotals, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        NumberWithLabel(
            format.distance(totals.distanceM),
            format.distanceUnit,
            stringResource(R.string.detail_distance),
            RideCompTheme.typography.display,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            val style = RideCompTheme.typography.cardTitle
            val cell = Modifier.weight(1f)
            val moving = format.duration(totals.movingS * Units.MS_PER_SECOND)
            NumberWithLabel(moving, "", stringResource(R.string.detail_moving), style, cell)
            NumberWithLabel(
                format.speed(totals.avgSpeedMps),
                format.speedUnit,
                stringResource(R.string.detail_stat_avg),
                style,
                cell,
            )
            NumberWithLabel(
                format.elevation(totals.ascentM),
                format.elevationUnit,
                stringResource(R.string.detail_ascent),
                style,
                cell,
            )
        }
        HorizontalDivider(color = colors.divider, thickness = RideCompDimens.dividerThickness)
        val calories = totals.calories?.let {
            withUnit(format.integer(it), stringResource(R.string.detail_unit_kcal))
        }
        val elapsed = stringResource(
            R.string.detail_total_time,
            format.duration(totals.elapsedS * Units.MS_PER_SECOND),
        )
        Caption(listOfNotNull(elapsed, calories).joinToString(SEPARATOR))
    }
}

/** A section of the page: its own chart for what it is about, then its main numbers (T27.5). */
@Composable
internal fun SectionCard(
    state: ActivityDetailUiState,
    section: DetailSection,
    format: UnitFormatter,
    onEvent: (ActivityDetailUiEvent) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMaps: () -> Unit,
) {
    when (section.kind) {
        AnalysisSectionKind.SPEED -> SpeedCard(section, state.speedSplits, format)
        AnalysisSectionKind.ELEVATION -> ElevationCard(section, format) {
            ClimbFooter(state, format, { onEvent(ActivityDetailUiEvent.RecalculateClimb) }, onOpenMaps)
        }
        AnalysisSectionKind.HEART_RATE -> HeartRateCard(state, section, format, onOpenProfile)
        AnalysisSectionKind.POWER -> PowerCard(state, section, format, onOpenProfile)
        AnalysisSectionKind.CADENCE -> CadenceCard(section, state.cadence, format)
    }
}

/** Title and explanation of a section around its [content]. */
@Composable
private fun CardFrame(kind: AnalysisSectionKind, content: @Composable () -> Unit) {
    val title = stringResource(kind.titleRes())
    AnalysisCard(
        texts = AnalysisCardTexts(
            title = title,
            info = stringResource(kind.infoRes()),
            infoLabel = stringResource(R.string.detail_section_info_label, title),
        ),
        rows = persistentListOf(),
        chart = content,
    )
}

/** Elevation: the ride as a hill. */
@Composable
private fun ElevationCard(section: DetailSection, format: UnitFormatter, footer: @Composable () -> Unit) {
    val colors = RideCompTheme.colors
    val unit = format.elevationUnit
    fun text(kind: AnalysisStatKind) = section.value(kind)?.let { number(it, 0) }
    val numbers = listOfNotNull(
        text(AnalysisStatKind.ASCENT)?.let {
            HeroNumber(it, unit, stringResource(R.string.detail_stat_up), UiR.drawable.ic_arrow_up, colors.accent)
        },
        text(AnalysisStatKind.DESCENT)?.let {
            HeroNumber(it, unit, stringResource(R.string.detail_stat_down), UiR.drawable.ic_arrow_down, colors.ok)
        },
    )
    CardFrame(section.kind) {
        DistanceChart(section, format, numbers, colors.track, isFilled = true)
        HeroNumbers(numbers)
        val low = section.value(AnalysisStatKind.MIN)
        val high = section.value(AnalysisStatKind.MAX)
        if (low != null && high != null) {
            // Kept on one line with its unit when the text wraps on a small screen.
            val difference = withUnit(number(high - low, 0), unit).replace(' ', NO_BREAK_SPACE)
            LowHighLine(
                number(low, 0),
                number(high, 0),
                unit,
                stringResource(R.string.detail_elevation_difference, difference),
            )
        }
        footer()
    }
}

/** Speed: a bar per kilometer (or longer on a long ride), the fastest bright. */
@Composable
private fun SpeedCard(section: DetailSection, splits: DetailSpeedSplits?, format: UnitFormatter) {
    val color = RideCompTheme.colors.accent
    val numbers = averageAndMax(section, format, UiR.drawable.ic_speed, color, R.string.detail_stat_fastest)
    CardFrame(section.kind) {
        if (splits == null) {
            DistanceChart(section, format, numbers, color)
        } else {
            val unit = format.distanceUnit
            val every = if (splits.step == 1.0) unit else withUnit(splitNumber(splits.step), unit)
            Caption(stringResource(R.string.detail_split_caption, every))
            SplitChart(
                values = splits.speeds,
                step = splits.step,
                labels = SplitChartLabels(format.speedUnit, unit, spoken(section.kind, numbers)),
                detail = { index ->
                    val speed = splits.speeds[index]?.let { withUnit(number(it, 1), format.speedUnit) } ?: NO_VALUE
                    "$unit ${splitRange(index, splits.step, section.values.lastOrNull()?.x)}$SEPARATOR$speed"
                },
                color = color,
                highlighted = splits.fastest,
                average = section.value(AnalysisStatKind.AVG),
            )
        }
        HeroNumbers(numbers)
        val moving = section.value(AnalysisStatKind.MOVING_TIME)?.toLong()
        val elapsed = section.value(AnalysisStatKind.ELAPSED_TIME)?.toLong()
        if (moving != null && elapsed != null) MovingBar(moving, (elapsed - moving).coerceAtLeast(0), format)
    }
}

/** Heart rate: its line over the zones, then the time in each; without an HR max the invitation to fill it. */
@Composable
private fun HeartRateCard(
    state: ActivityDetailUiState,
    section: DetailSection,
    format: UnitFormatter,
    onOpenProfile: () -> Unit,
) {
    val colors = RideCompTheme.colors
    val zones = state.heartRateZones
    val numbers = averageAndMax(section, format, UiR.drawable.ic_heart, colors.danger, R.string.detail_stat_highest)
    CardFrame(section.kind) {
        DistanceChart(
            section = section,
            format = format,
            numbers = numbers,
            color = colors.textPrimary,
            bands = zones?.zones.orEmpty()
                .map { ChartBand(it.low.toDouble(), zoneLabel(it.zone), colors.zones[it.zone - 1]) }
                .toImmutableList(),
            top = zones?.hrMaxBpm?.toDouble(),
        )
        HeroNumbers(numbers)
        if (zones != null) {
            ZoneShares(zones.zones, format)
            val source =
                if (zones.isEstimated) R.string.detail_zones_based_on_age else R.string.detail_zones_based_on
            Caption(stringResource(source, zones.hrMaxBpm))
            LinkText(text = stringResource(R.string.detail_zones_edit_profile), onClick = onOpenProfile)
        } else if (state.isHrMaxMissing) {
            Caption(stringResource(R.string.detail_zones_missing_hr_max))
            LinkText(text = stringResource(R.string.detail_zones_open_profile), onClick = onOpenProfile)
        }
    }
}

/** Power: time in each zone; over the distance when no time in zones was counted. */
@Composable
private fun PowerCard(
    state: ActivityDetailUiState,
    section: DetailSection,
    format: UnitFormatter,
    onOpenProfile: () -> Unit,
) {
    val color = RideCompTheme.colors.warnText
    val zones = state.powerZones?.takeUnless { it.isEstimatedPower }
    val numbers = averageAndMax(section, format, UiR.drawable.ic_power, color, R.string.detail_stat_highest)
    CardFrame(section.kind) {
        if (zones == null) DistanceChart(section, format, numbers, color) else PowerZoneColumns(zones, format)
        HeroNumbers(numbers)
        section.value(AnalysisStatKind.NORMALIZED)?.let {
            val watts = withUnit(number(it, 0), stringResource(R.string.detail_unit_watt))
            Caption(stringResource(R.string.detail_stat_normalized, watts))
        }
        if (zones != null) {
            LinkText(text = stringResource(R.string.detail_zones_edit_profile), onClick = onOpenProfile)
        }
    }
}

/** Without a power meter: the zones of the estimated power, said so in the title and the ⓘ (T11.6). */
@Composable
internal fun EstimatedPowerZonesCard(zones: DetailPowerZones, format: UnitFormatter, onOpenProfile: () -> Unit) {
    val title = stringResource(R.string.detail_estimated_power_zones_title)
    AnalysisCard(
        texts = AnalysisCardTexts(
            title = title,
            info = stringResource(R.string.detail_info_estimated_power_zones),
            infoLabel = stringResource(R.string.detail_section_info_label, title),
        ),
        rows = persistentListOf(),
    ) {
        PowerZoneColumns(zones, format)
        LinkText(text = stringResource(R.string.detail_zones_edit_profile), onClick = onOpenProfile)
    }
}

/** What the zones are based on, then a column of time for each. */
@Composable
private fun PowerZoneColumns(zones: DetailPowerZones, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    Caption(ftpCaption(zones.ftp))
    val columns = zones.zones.map { zone ->
        val time = format.duration(zone.seconds * Units.MS_PER_SECOND)
        val name = stringResource(POWER_ZONE_NAMES[zone.zone - 1])
        ChartColumn(
            value = zone.seconds.toDouble(),
            valueLabel = time,
            label = zoneLabel(zone.zone),
            detail = listOf(name, powerRange(zone), time).joinToString(SEPARATOR),
            color = colors.zones[zone.zone - 1],
        )
    }.toImmutableList()
    ColumnChart(columns, description = columns.joinToString(", ") { it.detail })
}

/** Cadence: time in each range while pedaling, the usual one bright. */
@Composable
private fun CadenceCard(section: DetailSection, slices: ImmutableList<ZoneTimeSlice>, format: UnitFormatter) {
    val color = RideCompTheme.colors.ok
    val unit = section.kind.unit(format)
    val numbers = averageAndMax(section, format, UiR.drawable.ic_cadence, color, R.string.detail_stat_highest)
    CardFrame(section.kind) {
        val usual = slices.maxByOrNull { it.seconds }
        if (usual == null) {
            DistanceChart(section, format, numbers, color)
        } else {
            Caption(stringResource(R.string.detail_cadence_caption, withUnit(cadenceRange(usual), unit)))
            val columns = slices.map { slice ->
                val time = format.duration(slice.seconds * Units.MS_PER_SECOND)
                ChartColumn(
                    value = slice.seconds.toDouble(),
                    valueLabel = time,
                    label = if (slice.zone == 1 || slice.high == null) cadenceRange(slice) else slice.low.toString(),
                    detail = withUnit(cadenceRange(slice), unit) + SEPARATOR + time,
                    color = color,
                )
            }.toImmutableList()
            ColumnChart(columns, description = columns.joinToString(", ") { it.detail }, hasHighlight = true)
        }
        HeroNumbers(numbers)
    }
}

/** "<50", "80–89", "100+". */
private fun cadenceRange(slice: ZoneTimeSlice): String {
    val high = slice.high
    return when {
        high == null -> "${slice.low}+"
        slice.zone == 1 -> "<${high + 1}"
        else -> "${slice.low}–$high"
    }
}

/** A section's value along the ride. */
@Composable
@Suppress("LongParameterList") // The section, its texts and the look of its chart.
private fun DistanceChart(
    section: DetailSection,
    format: UnitFormatter,
    numbers: List<HeroNumber>,
    color: Color,
    isFilled: Boolean = false,
    bands: ImmutableList<ChartBand> = persistentListOf(),
    top: Double? = null,
) {
    val kind = section.kind
    val unit = kind.unit(format)
    val distanceDecimals = if ((section.values.lastOrNull()?.x ?: 0.0) < SHORT_RIDE_DISTANCE) 2 else 1
    RideChart(
        values = section.values,
        labels = RideChartLabels(yUnit = unit, xUnit = format.distanceUnit, description = spoken(kind, numbers)),
        formatX = { withUnit(number(it, distanceDecimals), format.distanceUnit) },
        formatY = { value ->
            val band = bands.lastOrNull { value >= it.from }
            listOfNotNull(withUnit(number(value, kind.decimals()), unit), band?.label).joinToString(SEPARATOR)
        },
        color = color,
        isFilled = isFilled,
        bands = bands,
        top = top,
    )
}

@Composable
private fun averageAndMax(
    section: DetailSection,
    format: UnitFormatter,
    @DrawableRes iconRes: Int,
    color: Color,
    @StringRes maxLabelRes: Int,
): List<HeroNumber> {
    val unit = section.kind.unit(format)
    val decimals = section.kind.decimals()
    return listOfNotNull(
        section.value(AnalysisStatKind.AVG)?.let {
            HeroNumber(number(it, decimals), unit, stringResource(R.string.detail_stat_avg), iconRes, color)
        },
        section.value(AnalysisStatKind.MAX)?.let {
            HeroNumber(number(it, decimals), unit, stringResource(maxLabelRes), UiR.drawable.ic_highest, color)
        },
    )
}

/** Read aloud as "Speed, Average 20.9 km/h, Fastest 50.4 km/h". */
@Composable
private fun spoken(kind: AnalysisSectionKind, numbers: List<HeroNumber>): String =
    (listOf(stringResource(kind.titleRes())) + numbers.map { "${it.label} ${withUnit(it.value, it.unit)}" })
        .joinToString(", ")

@Composable
private fun Caption(text: String) {
    Text(text = text, style = RideCompTheme.typography.caption, color = RideCompTheme.colors.textSecondary)
}

private fun DetailSection.value(kind: AnalysisStatKind): Double? = stats.firstOrNull { it.kind == kind }?.value

/** "9" for the ninth kilometer, "40–45" for a longer or shorter stretch, the last one up to the ride's [end]. */
private fun splitRange(index: Int, step: Double, end: Double?): String {
    val to = (index + 1) * step
    return if (step == 1.0) "${index + 1}" else "${splitNumber(index * step)}–${splitNumber(minOf(to, end ?: to))}"
}

private fun splitNumber(value: Double): String = number(value, if (value % 1.0 == 0.0) 0 else 1)

private val POWER_ZONE_NAMES = listOf(
    R.string.detail_power_zone_1,
    R.string.detail_power_zone_2,
    R.string.detail_power_zone_3,
    R.string.detail_power_zone_4,
    R.string.detail_power_zone_5,
    R.string.detail_power_zone_6,
    R.string.detail_power_zone_7,
)

@Composable
private fun powerRange(slice: ZoneTimeSlice): String {
    val high = slice.high
    return when {
        high == null -> stringResource(R.string.detail_power_zone_range_above, slice.low)
        slice.low == 0 -> stringResource(R.string.detail_power_zone_range_up_to, high)
        else -> stringResource(R.string.detail_power_zone_range, slice.low, high)
    }
}

@Composable
private fun ftpCaption(ftp: FtpEstimate): String = when (ftp.source) {
    FtpSource.PROFILE -> stringResource(R.string.detail_ftp_profile, ftp.ftpW)
    FtpSource.BEST_20_MIN -> stringResource(R.string.detail_ftp_best_20_min, ftp.ftpW)
    // Whole kilograms without decimals ("70"), else one ("68,5").
    FtpSource.WEIGHT -> stringResource(
        R.string.detail_ftp_weight,
        number(ftp.weightKg, if (ftp.weightKg % 1.0 == 0.0) 0 else 1),
        ftp.ftpW,
    )
}

private fun number(value: Double, decimals: Int): String =
    String.format(Locale.getDefault(), if (decimals == 0) NO_DECIMAL else "%.${decimals}f", value)

/** Below this (km or mi) the distance axis shows two decimals. */
private const val SHORT_RIDE_DISTANCE = 10.0

private fun withUnit(value: String, unit: String): String = if (unit.isEmpty()) value else "$value $unit"

@StringRes
private fun AnalysisSectionKind.titleRes(): Int = when (this) {
    AnalysisSectionKind.SPEED -> R.string.detail_section_speed
    AnalysisSectionKind.ELEVATION -> R.string.detail_section_elevation
    AnalysisSectionKind.HEART_RATE -> R.string.detail_section_heart_rate
    AnalysisSectionKind.POWER -> R.string.detail_section_power
    AnalysisSectionKind.CADENCE -> R.string.detail_section_cadence
}

@StringRes
private fun AnalysisSectionKind.infoRes(): Int = when (this) {
    AnalysisSectionKind.SPEED -> R.string.detail_info_speed
    AnalysisSectionKind.ELEVATION -> R.string.detail_info_elevation
    AnalysisSectionKind.HEART_RATE -> R.string.detail_info_heart_rate
    AnalysisSectionKind.POWER -> R.string.detail_info_power
    AnalysisSectionKind.CADENCE -> R.string.detail_info_cadence
}

@Composable
private fun AnalysisSectionKind.unit(format: UnitFormatter): String = when (this) {
    AnalysisSectionKind.SPEED -> format.speedUnit
    AnalysisSectionKind.ELEVATION -> format.elevationUnit
    AnalysisSectionKind.HEART_RATE -> stringResource(R.string.detail_unit_bpm)
    AnalysisSectionKind.CADENCE -> stringResource(R.string.detail_unit_rpm)
    AnalysisSectionKind.POWER -> stringResource(R.string.detail_unit_watt)
}

/** Speed reads to 0.1; the others are whole numbers. */
private fun AnalysisSectionKind.decimals(): Int = if (this == AnalysisSectionKind.SPEED) 1 else 0

private const val NO_DECIMAL = "%.0f"
private const val NO_VALUE = "--"
private const val NO_BREAK_SPACE = '\u00A0'
private const val SEPARATOR = " · "
