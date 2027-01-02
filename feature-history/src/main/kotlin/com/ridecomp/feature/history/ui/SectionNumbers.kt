package com.ridecomp.feature.history.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.ridecomp.core.config.Units
import com.ridecomp.core.usecase.ZoneTimeSlice
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.history.R
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** A main number of a section: value and unit, what it is, and its icon. */
@Immutable
internal data class HeroNumber(
    val value: String,
    val unit: String,
    val label: String,
    @param:DrawableRes val iconRes: Int,
    val color: Color,
)

/** The one or two numbers a section is about, side by side (T27.5, mockup style C1). */
@Composable
internal fun HeroNumbers(numbers: List<HeroNumber>) {
    Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        numbers.forEach { number ->
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
            ) {
                Icon(
                    painter = painterResource(number.iconRes),
                    contentDescription = null,
                    tint = number.color,
                    modifier = Modifier.size(RideCompDimens.iconSize),
                )
                NumberWithLabel(number.value, number.unit, number.label, RideCompTheme.typography.title)
            }
        }
    }
}

/** A value with its smaller unit, over its label. */
@Composable
internal fun NumberWithLabel(
    value: String,
    unit: String,
    label: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    color: Color = RideCompTheme.colors.textPrimary,
) {
    Column(modifier = modifier) {
        Text(
            text = valueText(value, unit),
            style = style,
            color = color,
            textAlign = textAlign,
            modifier = Modifier.align(if (textAlign == TextAlign.End) Alignment.End else Alignment.Start),
        )
        Text(
            text = label,
            style = RideCompTheme.typography.caption,
            color = RideCompTheme.colors.textSecondary,
            textAlign = textAlign,
            modifier = Modifier.align(if (textAlign == TextAlign.End) Alignment.End else Alignment.Start),
        )
    }
}

@Composable
private fun valueText(value: String, unit: String): AnnotatedString {
    val unitStyle = RideCompTheme.typography.caption.toSpanStyle().copy(color = RideCompTheme.colors.textSecondary)
    return buildAnnotatedString {
        append(value)
        if (unit.isNotEmpty()) withStyle(unitStyle) { append(" $unit") }
    }
}

/** Lowest and highest point with the difference between them. */
@Composable
internal fun LowHighLine(low: String, high: String, unit: String, difference: String) {
    val color = RideCompTheme.colors.track
    SectionDivider()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        val style = RideCompTheme.typography.bodyStrong
        NumberWithLabel(low, unit, stringResource(R.string.detail_stat_lowest), style)
        Dot(color)
        // One weighted block, so the numbers and dots get their width first on a small screen.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
            modifier = Modifier.weight(1f),
        ) {
            Line(color)
            Text(
                text = difference,
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
            Line(color)
        }
        Dot(color)
        NumberWithLabel(high, unit, stringResource(R.string.detail_stat_highest), style, textAlign = TextAlign.End)
    }
}

@Composable
private fun RowScope.Line(color: Color) {
    Box(Modifier.weight(1f).height(RideCompDimens.chartStroke).background(color))
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(RideCompDimens.zoneBarHeight).background(color, CircleShape))
}

/** Moving against standing time. */
@Composable
internal fun MovingBar(movingS: Long, stoppedS: Long, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    SectionDivider()
    ShareBar(listOf(movingS to colors.ok, stoppedS to colors.divider))
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        val style = RideCompTheme.typography.bodyStrong
        NumberWithLabel(
            format.duration(movingS * Units.MS_PER_SECOND),
            "",
            stringResource(R.string.detail_moving),
            style,
        )
        NumberWithLabel(
            format.duration(stoppedS * Units.MS_PER_SECOND),
            "",
            stringResource(R.string.detail_stopped),
            style,
            textAlign = TextAlign.End,
        )
    }
}

/** Time in heart-rate zones as one bar, each zone's time below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ZoneShares(zones: List<ZoneTimeSlice>, format: UnitFormatter) {
    val colors = RideCompTheme.colors
    SectionDivider()
    ShareBar(zones.map { it.seconds to colors.zones[it.zone - 1] })
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        modifier = Modifier.fillMaxWidth(),
    ) {
        zones.forEach { zone ->
            Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
                ) {
                    Box(Modifier.size(RideCompDimens.spacingS).background(colors.zones[zone.zone - 1], CircleShape))
                    Text(
                        text = zoneLabel(zone.zone),
                        style = RideCompTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                Text(
                    text = format.duration(zone.seconds * Units.MS_PER_SECOND),
                    style = RideCompTheme.typography.navLabel,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

/** Parts of a whole side by side; empty parts are left out. */
@Composable
private fun ShareBar(parts: List<Pair<Long, Color>>) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.chartStroke),
        modifier = Modifier
            .fillMaxWidth()
            .height(RideCompDimens.zoneBarHeight)
            .clip(CircleShape),
    ) {
        parts.filter { it.first > 0 }.forEach { (value, color) ->
            Box(Modifier.weight(value.toFloat()).fillMaxHeight().background(color))
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(color = RideCompTheme.colors.divider, thickness = RideCompDimens.dividerThickness)
}

internal fun zoneLabel(zone: Int): String = "Z$zone"
