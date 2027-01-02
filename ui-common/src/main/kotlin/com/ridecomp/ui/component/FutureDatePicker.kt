package com.ridecomp.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.ridecomp.ui.R
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.thenIf
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

/** Picks today or a later day, e.g. an event's date; [onPick] gets UTC midnight in epoch ms. */
@Composable
fun FutureDatePicker(initialMs: Long?, confirmLabel: String, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val today = remember { LocalDate.now() }
    var selectedDay by rememberSaveable {
        // A date that has passed is not offered again.
        val initial = initialMs?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
        mutableStateOf(initial?.takeIf { it >= today }?.toEpochDay())
    }
    val selected = selectedDay?.let(LocalDate::ofEpochDay)
    RideCompDialog(
        title = stringResource(R.string.date_picker_title),
        confirmLabel = confirmLabel,
        onConfirm = {
            selected?.let { onPick(it.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()) }
        },
        onDismiss = onDismiss,
        dismissLabel = stringResource(R.string.sheet_cancel),
        isConfirmEnabled = selected != null,
    ) {
        FutureCalendar(today, selected, onSelect = { selectedDay = it.toEpochDay() })
    }
}

@Composable
private fun FutureCalendar(today: LocalDate, selected: LocalDate?, onSelect: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val thisMonth = YearMonth.from(today)
    var monthOffset by rememberSaveable {
        mutableLongStateOf(selected?.let { ChronoUnit.MONTHS.between(thisMonth, YearMonth.from(it)) } ?: 0)
    }
    val month = thisMonth.plusMonths(monthOffset)
    val firstDay = WeekFields.of(locale).firstDayOfWeek
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = month.format(DateTimeFormatter.ofPattern(MONTH_PATTERN, locale)),
                style = RideCompTheme.typography.cardTitle,
                color = RideCompTheme.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconSquareButton(
                iconRes = R.drawable.ic_chevron_left,
                contentDescription = stringResource(R.string.date_picker_previous),
                onClick = { monthOffset-- },
                isEnabled = monthOffset > 0,
            )
            IconSquareButton(
                iconRes = R.drawable.ic_chevron_right,
                contentDescription = stringResource(R.string.date_picker_next),
                onClick = { monthOffset++ },
                modifier = Modifier.padding(start = RideCompDimens.spacingS),
            )
        }
        WeekdayRow(firstDay, locale)
        monthCells(month, firstDay).chunked(DayOfWeek.entries.size).forEach { week ->
            Row {
                week.forEach { day ->
                    Box(Modifier.weight(1f).heightIn(min = RideCompDimens.chipHeight)) {
                        if (day != null) DayCell(day, today, isSelected = day == selected, locale, onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayRow(firstDay: DayOfWeek, locale: Locale) {
    // Each day reads its full date, the letters would only be noise.
    Row(Modifier.padding(vertical = RideCompDimens.spacingS).clearAndSetSemantics {}) {
        DayOfWeek.entries.indices.forEach { index ->
            Text(
                text = firstDay.plus(index.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                style = RideCompTheme.typography.dataLabel,
                color = RideCompTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    today: LocalDate,
    isSelected: Boolean,
    locale: Locale,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall)
    val isOpen = day >= today
    val description = remember(day, locale) { fullDate(day, locale) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.chipHeight)
            .clip(shape)
            .background(if (isSelected) colors.accent else Color.Transparent)
            .thenIf(day == today && !isSelected) { border(RideCompDimens.borderSelected, colors.accent, shape) }
            .selectable(isSelected, enabled = isOpen, role = Role.RadioButton) { onSelect(day) }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            style = RideCompTheme.typography.bodyStrong,
            color = when {
                isSelected -> colors.onAccent
                isOpen -> colors.textPrimary
                else -> colors.disabled
            },
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * The days of [month] in weeks that start on [firstDay], null before the first and after the last. Always six
 * weeks, so the arrows do not move under the finger from one month to the next.
 */
internal fun monthCells(month: YearMonth, firstDay: DayOfWeek): List<LocalDate?> {
    val daysPerWeek = DayOfWeek.entries.size
    val blanks = Math.floorMod(month.atDay(1).dayOfWeek.value - firstDay.value, daysPerWeek)
    return List(WEEKS * daysPerWeek) { index ->
        (index - blanks + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
    }
}

private const val WEEKS = 6
private const val MONTH_PATTERN = "LLLL yyyy"

@ThemePreviews
@Composable
private fun FutureCalendarPreview() {
    val today = LocalDate.of(2026, 12, 28)
    RideCompPreview { FutureCalendar(today, selected = today.plusDays(3), onSelect = {}) }
}
