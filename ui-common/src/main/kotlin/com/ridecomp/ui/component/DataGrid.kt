package com.ridecomp.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** Most fields in one row of the grid (02-DESIGN §3.4: 2 columns). */
private const val COLUMNS = 2

/**
 * Grid of data fields following 02-DESIGN §3.4: 1 → full, 2 → one column, otherwise two columns; with
 * [isFirstFullWidth] (or an odd count) the first field gets its own full-width row. Thin dividers come
 * from the background showing through the spacing. Rows that would get lower than [minRowHeight] give way,
 * last ones first: fewer whole values beat many cut ones.
 */
@Composable
fun DataGrid(
    count: Int,
    modifier: Modifier = Modifier,
    isFirstFullWidth: Boolean = false,
    /** Height of a full-width first row relative to the others (hero field: 1.5, 13-UI-SCREENS #6). */
    firstRowWeight: Float = 1f,
    minRowHeight: Dp = RideCompDimens.none,
    cell: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val allRows = gridRows(count, isFirstFullWidth)
    val firstWeight = if (isFirstFullWidth && allRows.firstOrNull()?.size == 1) firstRowWeight else 1f
    // Flat rounded cards on the page background (Fase 20): no shadow, blur or gradient on the ride screen.
    val gap = RideCompDimens.cardGap
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    val cellBackground = RideCompTheme.colors.surface
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingXs),
    ) {
        val rows = allRows.take(rowsThatFit(allRows.size, maxHeight, gap, minRowHeight, firstWeight))
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            rows.forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(if (rowIndex == 0) firstWeight else 1f),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    row.forEach { index ->
                        cell(index, Modifier.weight(1f).fillMaxHeight().clip(shape).background(cellBackground))
                    }
                }
            }
        }
    }
}

/** How many of [count] rows get at least [minRow] each in [height]; one always stays. */
internal fun rowsThatFit(count: Int, height: Dp, gap: Dp, minRow: Dp, firstRowWeight: Float): Int =
    (count downTo 1).firstOrNull { rows ->
        (height - gap * (rows - 1)) / (firstRowWeight + rows - 1) >= minRow
    } ?: count.coerceAtMost(1)

/** Indices per row. */
internal fun gridRows(count: Int, isFirstFullWidth: Boolean): List<List<Int>> = when {
    count <= 0 -> emptyList()
    // Two fields stack in one column (02-DESIGN §3.4).
    count == COLUMNS -> listOf(listOf(0), listOf(1))
    isFirstFullWidth || count % COLUMNS == 1 -> listOf(listOf(0)) + (1 until count).chunked(COLUMNS)
    else -> (0 until count).chunked(COLUMNS)
}

@ThemePreviews
@Composable
private fun DataGridPreview() {
    RideCompPreview {
        DataGrid(count = 6, isFirstFullWidth = true) { index, cellModifier ->
            DataField(label = "Field $index", value = "${index * 7}.4", modifier = cellModifier)
        }
    }
}
