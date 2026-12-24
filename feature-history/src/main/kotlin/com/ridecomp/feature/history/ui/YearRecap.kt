package com.ridecomp.feature.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.ridecomp.core.model.MonthTotals
import com.ridecomp.core.model.YearSummary
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/**
 * The year's recap (T22.5): total distance, bars per month, climbing, records and the longest ride.
 * [modifier] sizes the bars, the only part that can stretch.
 */
@Composable
internal fun ColumnScope.YearRecap(summary: YearSummary, format: UnitFormatter, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    val locale = LocalConfiguration.current.locales[0]
    Column {
        Row {
            Text(
                text = format.totalDistance(summary.totalDistanceM),
                modifier = Modifier.alignByBaseline(),
                style = typography.hugeNumber.copy(fontSize = RideCompTheme.dimens.pauseTimeSize),
                color = colors.textPrimary,
            )
            Text(
                text = " " + format.distanceUnit,
                modifier = Modifier.alignByBaseline(),
                style = typography.title,
                color = colors.textPrimary,
            )
        }
        Text(
            text = pluralStringResource(
                R.plurals.year_in_ride_from,
                summary.rideCount,
                summary.rideCount,
                format.duration(summary.totalMovingS * MS_PER_S),
            ),
            style = typography.body,
            color = colors.textTertiary,
        )
    }
    summary.bestMonth?.takeIf { it.distanceM > 0 }?.let { best ->
        BestMonthLine(best, format, locale)
        MonthBars(summary.months, best, format, locale, modifier)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
        YearStat(
            value = format.totalElevation(summary.totalAscentM),
            unit = format.elevationUnit,
            label = stringResource(R.string.year_in_ride_climbing),
            modifier = Modifier.weight(1f),
        )
        YearStat(
            value = summary.prCount.toString(),
            unit = null,
            label = stringResource(R.string.year_in_ride_prs),
            modifier = Modifier.weight(1f),
        )
    }
    summary.longestRide?.let { ride ->
        HorizontalDivider(color = colors.divider)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.year_in_ride_longest_ride),
                    style = typography.body,
                    color = colors.textSecondary,
                )
                Text(text = ride.name, style = typography.cardTitle, color = colors.textPrimary)
            }
            Text(
                text = distanceText(ride.distanceM, format),
                style = typography.cardTitle,
                color = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun BestMonthLine(best: MonthTotals, format: UnitFormatter, locale: Locale) {
    val value = stringResource(
        R.string.year_in_ride_best_value,
        monthName(best.month, TextStyle.FULL_STANDALONE, locale),
        format.totalDistance(best.distanceM),
        format.distanceUnit,
    )
    val line = stringResource(R.string.year_in_ride_best, value)
    val start = line.indexOf(value)
    val highlight = SpanStyle(color = RideCompTheme.colors.accent, fontWeight = FontWeight.Bold)
    Text(
        text = buildAnnotatedString {
            append(line)
            addStyle(highlight, start, start + value.length)
        },
        style = RideCompTheme.typography.body,
        color = RideCompTheme.colors.textTertiary,
    )
}

/** Twelve bars, the best month in the accent colour; months without rides keep a thin line. */
@Composable
private fun MonthBars(
    months: List<MonthTotals>,
    best: MonthTotals,
    format: UnitFormatter,
    locale: Locale,
    modifier: Modifier,
) {
    val distances = months.associate { it.month to it.distanceM }
    val spoken = months.sortedBy { it.month }.map {
        monthName(it.month, TextStyle.FULL_STANDALONE, locale) + " " + distanceText(it.distanceM, format)
    }.joinToString()
    val isTight = RideCompTheme.widthClass == WindowWidthClass.COMPACT ||
        LocalDensity.current.fontScale > MAX_SHORT_NAME_FONT_SCALE
    val labelStyle = if (isTight) TextStyle.NARROW_STANDALONE else TextStyle.SHORT_STANDALONE
    Row(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.chartLabelGap),
    ) {
        Month.entries.forEach { month ->
            MonthBar(
                label = monthName(month.value, labelStyle, locale),
                fraction = ((distances[month.value] ?: 0.0) / best.distanceM).toFloat(),
                isBest = month.value == best.month,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MonthBar(label: String, fraction: Float, isBest: Boolean, modifier: Modifier) {
    val colors = RideCompTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.chartLabelGap),
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.BottomCenter) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = RideCompDimens.dividerThicknessLight)
                    .fillMaxHeight(fraction)
                    .clip(RoundedCornerShape(RideCompDimens.chartBarRadius))
                    .background(if (isBest) colors.accent else colors.indicatorInactive),
            )
        }
        Text(
            text = label,
            style = RideCompTheme.typography.navLabel,
            color = if (isBest) colors.textPrimary else colors.textSecondary,
            softWrap = false,
            maxLines = 1,
        )
    }
}

@Composable
private fun YearStat(value: String, unit: String?, label: String, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(
            text = listOfNotNull(value, unit).joinToString(" "),
            style = RideCompTheme.typography.statValue,
            color = RideCompTheme.colors.textPrimary,
        )
        Text(text = label, style = RideCompTheme.typography.body, color = RideCompTheme.colors.textSecondary)
    }
}

@Composable
private fun distanceText(distanceM: Double, format: UnitFormatter): String =
    stringResource(R.string.year_in_ride_distance_value, format.totalDistance(distanceM), format.distanceUnit)

private fun monthName(month: Int, style: TextStyle, locale: Locale): String =
    Month.of(month).getDisplayName(style, locale)

private const val MS_PER_S = 1_000L

/** Above this font size "Mar" no longer fits under its bar: first letters instead. */
private const val MAX_SHORT_NAME_FONT_SCALE = 1.15f
