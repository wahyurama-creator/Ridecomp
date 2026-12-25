package com.ridecomp.ui.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.time.LocalDate
import java.time.ZoneOffset

/** Picks today or a later day, e.g. an event's date; [onPick] gets UTC midnight in epoch ms. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FutureDatePicker(initialMs: Long?, confirmLabel: String, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val todayStartMs = remember { LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialMs,
        selectableDates = remember(todayStartMs) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayStartMs
            }
        },
    )
    val colors = DatePickerDefaults.colors(containerColor = RideCompTheme.colors.surface)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard),
        colors = colors,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let(onPick) ?: onDismiss() }) {
                Text(confirmLabel, color = RideCompTheme.colors.accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        // No headline: "Tanggal yang dipilih" does not fit its one line on a phone.
        DatePicker(state = state, colors = colors, headline = null, showModeToggle = false)
    }
}
