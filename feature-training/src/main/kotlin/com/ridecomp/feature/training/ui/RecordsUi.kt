package com.ridecomp.feature.training.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.efforts.BestEffort
import com.ridecomp.core.engine.efforts.BestEffortKey
import com.ridecomp.core.engine.efforts.BestEffortType
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.core.repository.PersonalRecord
import com.ridecomp.core.repository.RideEffort
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.model.label
import com.ridecomp.feature.training.model.labelRes
import com.ridecomp.feature.training.model.shortLabel
import com.ridecomp.feature.training.model.titleRes
import com.ridecomp.feature.training.model.valueParts
import com.ridecomp.feature.training.model.valueText
import com.ridecomp.feature.training.viewmodel.NewRecordsUiState
import com.ridecomp.feature.training.viewmodel.NewRecordsViewModel
import com.ridecomp.feature.training.viewmodel.RecordsUiEvent
import com.ridecomp.feature.training.viewmodel.RecordsUiState
import com.ridecomp.feature.training.viewmodel.RecordsViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.CardTone
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceChips
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ListCardRow
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.ValueWithUnit
import com.ridecomp.ui.component.shortDate
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isNarrow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Records tab of History (T4.1, 13-UI-SCREENS #20 note): personal records per profile kind. */
@Composable
fun RecordsRoute(
    onOpenActivity: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecordsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RecordsContent(state = state, onEvent = viewModel::onEvent, onOpenActivity = onOpenActivity, modifier = modifier)
}

/** Stateless records list: kind chips (when the rider has several kinds), then one card per record group. */
@Composable
fun RecordsContent(
    state: RecordsUiState,
    onEvent: (RecordsUiEvent) -> Unit,
    onOpenActivity: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.isLoaded && state.records.isEmpty()) {
        EmptyState(message = stringResource(R.string.records_empty), modifier = modifier)
        return
    }
    val formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    val groups = remember(state.records) { state.records.groupBy { it.key.type } }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.screenPaddingHorizontal,
            bottom = RideCompDimens.screenPaddingBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
    ) {
        val selected = state.selectedKind
        if (state.kinds.size > 1 && selected != null) {
            item(key = KINDS_KEY) {
                val choices = state.kinds.map { Choice(it, stringResource(it.labelRes())) }.toImmutableList()
                ChoiceChips(
                    label = stringResource(R.string.records_kind),
                    choices = choices,
                    selected = selected,
                    onSelect = { onEvent(RecordsUiEvent.SelectKind(it)) },
                    horizontalPadding = RideCompDimens.none,
                )
            }
        }
        BestEffortType.entries.forEach { type ->
            val records = groups[type].orEmpty()
            if (records.isEmpty()) return@forEach
            item(key = type.name) {
                SectionHeader(stringResource(type.titleRes()), horizontalPadding = RideCompDimens.none)
                if (type == BestEffortType.DISTANCE) {
                    RecordTiles(records, state, formatter, onOpenActivity)
                } else {
                    ListCard {
                        records.forEachIndexed { index, record ->
                            RecordRow(record, state, formatter, hasDivider = index < records.lastIndex) {
                                onOpenActivity(record.activityId)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Best times over a distance, two beside each other when there is room. */
@Composable
private fun RecordTiles(
    records: List<PersonalRecord>,
    state: RecordsUiState,
    formatter: UnitFormatter,
    onOpenActivity: (Long) -> Unit,
) {
    val columns = if (isNarrow()) 1 else TILE_COLUMNS
    Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        records.chunked(columns).forEach { pair ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
            ) {
                pair.forEach { record ->
                    RecordTile(record, state, formatter, Modifier.weight(1f).fillMaxHeight()) {
                        onOpenActivity(record.activityId)
                    }
                }
                repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RecordTile(
    record: PersonalRecord,
    state: RecordsUiState,
    formatter: UnitFormatter,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = RideCompTheme.colors
    val (value, unit) = record.key.valueParts(record.value, formatter)
    RideCompCard(modifier = modifier, onClick = onClick) {
        Column {
            Row {
                Text(
                    text = record.key.shortLabel(),
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                if (record.isNew(state)) {
                    Text(
                        text = stringResource(R.string.record_new),
                        style = RideCompTheme.typography.caption,
                        color = colors.ok,
                    )
                }
            }
            ValueWithUnit(value, unit)
            Text(
                text = record.setOn(state),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun RecordRow(
    record: PersonalRecord,
    state: RecordsUiState,
    formatter: UnitFormatter,
    hasDivider: Boolean,
    onClick: () -> Unit,
) {
    val (value, unit) = record.key.valueParts(record.value, formatter)
    ListCardRow(
        title = record.key.shortLabel(),
        titleNote = if (record.isNew(state)) stringResource(R.string.record_new) else null,
        subtitle = record.setOn(state),
        hasDivider = hasDivider,
        onClick = onClick,
        trailing = { ValueWithUnit(value, unit, style = RideCompTheme.typography.cardTitle) },
    )
}

private fun PersonalRecord.isNew(state: RecordsUiState): Boolean = activityId == state.lastRideId

/** "Gowes Pagi · 19 Des". */
@Composable
private fun PersonalRecord.setOn(state: RecordsUiState): String =
    stringResource(R.string.records_set_on, activityName, shortDate(startedAtMs, state.nowMs))

/** Summary card "2 PR baru" (13-UI-SCREENS #10); hidden when the ride sets no record. */
@Composable
fun NewRecordsCard(activityId: Long, modifier: Modifier = Modifier) {
    val viewModel: NewRecordsViewModel = koinViewModel(key = activityId.toString()) { parametersOf(activityId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    NewRecordsCardContent(state, modifier)
}

@Composable
fun NewRecordsCardContent(state: NewRecordsUiState, modifier: Modifier = Modifier) {
    if (state.records.isEmpty()) return
    val formatter = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
    val colors = RideCompTheme.colors
    RideCompCard(modifier = modifier, tone = CardTone.ACCENT) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
        ) {
            Icon(
                painter = painterResource(UiR.drawable.ic_trophy),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
            Text(
                text = pluralStringResource(R.plurals.records_new, state.records.size, state.records.size),
                style = RideCompTheme.typography.cardTitle,
                color = colors.textPrimary,
            )
        }
        state.records.forEach { (effort) ->
            Row {
                Text(
                    text = effort.key.label(),
                    style = RideCompTheme.typography.body,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = effort.key.valueText(effort.value, formatter),
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.accent,
                )
            }
        }
    }
}

private const val KINDS_KEY = "kinds"
private const val TILE_COLUMNS = 2

@ThemePreviews
@Composable
private fun RecordsPreview() {
    RideCompPreview {
        RecordsContent(
            state = RecordsUiState(
                kinds = persistentListOf(ActivityKind.ROAD, ActivityKind.INDOOR),
                selectedKind = ActivityKind.ROAD,
                records = persistentListOf(
                    PersonalRecord(BestEffortKey.FASTEST_10_KM, 1_274.0, 1, "Gowes Pagi", 0),
                    PersonalRecord(BestEffortKey.POWER_5_MIN, 268.0, 2, "Kaliurang", 0),
                    PersonalRecord(BestEffortKey.LONGEST_RIDE, 82_400.0, 3, "Borobudur", 0),
                ),
                isLoaded = true,
                lastRideId = 1,
            ),
            onEvent = {},
            onOpenActivity = {},
        )
    }
}

@ThemePreviews
@Composable
private fun NewRecordsPreview() {
    RideCompPreview {
        NewRecordsCardContent(
            NewRecordsUiState(
                records = persistentListOf(
                    RideEffort(BestEffort(BestEffortKey.FASTEST_10_KM, 1_274.0, null, null), isPr = true),
                    RideEffort(BestEffort(BestEffortKey.LONGEST_RIDE, 42_100.0, null, null), isPr = true),
                ),
            ),
        )
    }
}
