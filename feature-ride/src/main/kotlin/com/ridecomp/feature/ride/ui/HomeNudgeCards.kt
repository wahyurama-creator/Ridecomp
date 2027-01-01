package com.ridecomp.feature.ride.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.engine.events.AppEvent
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventChallenge
import com.ridecomp.core.engine.events.EventProgress
import com.ridecomp.core.engine.events.EventStyle
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.events.EventTexts
import com.ridecomp.core.usecase.EventNudge
import com.ridecomp.core.usecase.StreakNudge
import com.ridecomp.feature.ride.R
import com.ridecomp.feature.ride.viewmodel.HomeNudgeUiEvent
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.EventPicture
import com.ridecomp.ui.component.EventPictureKind
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.component.RideCompCard
import com.ridecomp.ui.component.SheetAction
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor

/** "Jaga 6 minggu beruntunmu", at the weekend (T39.6a, mockup 01). START RIDE is right below it. */
@Composable
internal fun StreakNudgeCard(nudge: StreakNudge, onEvent: (HomeNudgeUiEvent) -> Unit) {
    val colors = RideCompTheme.colors
    ClosableCard(stringResource(R.string.ride_back_close), onClose = { onEvent(HomeNudgeUiEvent.CloseStreak) }) {
        Box(
            modifier = Modifier
                .size(RideCompDimens.iconTileSize)
                .clip(RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
                .background(colors.surfaceRaised),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(UiR.drawable.ic_streak_unlit),
                contentDescription = null,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pluralStringResource(R.plurals.home_streak_title, nudge.weeks, nudge.weeks),
                style = RideCompTheme.typography.cardTitle,
                color = colors.textPrimary,
            )
            Text(
                text = pluralStringResource(R.plurals.home_streak_body, nudge.daysLeft, nudge.daysLeft),
                style = RideCompTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
    }
}

/** "Ramadan: 2 dari 5 ride" with the days that are left (T39.6a, mockup 05); opens [EventSheet]. */
@Composable
internal fun EventNudgeCard(nudge: EventNudge, onEvent: (HomeNudgeUiEvent) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val event = nudge.progress.event
    ClosableCard(
        stringResource(R.string.ride_back_close),
        onClose = { onEvent(HomeNudgeUiEvent.CloseEvent) },
        onClick = { isOpen = true },
    ) {
        EventPicture(event.id, EventPictureKind.BADGE, Modifier.size(RideCompDimens.medalBesideText))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
            Text(
                text = stringResource(R.string.home_event_title, event.texts.name.here(), progressText(nudge.progress)),
                style = RideCompTheme.typography.cardTitle,
                color = RideCompTheme.colors.textPrimary,
            )
            ChallengeMarks(nudge.progress) {
                Text(
                    text = daysLeftText(nudge),
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                )
            }
        }
    }
    if (isOpen) {
        EventSheet(
            nudge,
            onTurnOff = {
                isOpen = false
                onEvent(HomeNudgeUiEvent.TurnEventsOff)
            },
            onDismiss = { isOpen = false },
        )
    }
}

/** What the event is about and how far the rider is. */
@Composable
private fun EventSheet(nudge: EventNudge, onTurnOff: () -> Unit, onDismiss: () -> Unit) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    val event = nudge.progress.event
    RideCompBottomSheet(
        onDismissRequest = onDismiss,
        closeLabel = stringResource(R.string.ride_back_close),
        quietAction = SheetAction(stringResource(R.string.event_turn_off), onTurnOff),
        header = { EventBanner(event.id) },
    ) {
        Text(
            text = event.texts.title.here(),
            style = typography.title,
            color = colors.textPrimary,
            modifier = Modifier.padding(top = RideCompDimens.spacingSm).semantics { heading() },
        )
        Text(
            text = stringResource(R.string.event_dates_and_left, eventDates(event), daysLeftText(nudge)),
            style = typography.caption,
            color = colors.textSecondary,
        )
        Text(
            text = event.texts.description.here(),
            style = typography.body,
            color = colors.textTertiary,
            modifier = Modifier.padding(vertical = RideCompDimens.spacingM),
        )
        RideCompCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
            ) {
                EventPicture(
                    event.id,
                    EventPictureKind.BADGE,
                    Modifier.size(RideCompDimens.medalOnShelfMax),
                    isGrey = true,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
                ) {
                    Text(progressText(nudge.progress), style = typography.cardTitle, color = colors.textPrimary)
                    ChallengeMarks(nudge.progress)
                    Text(
                        text = stringResource(R.string.event_reward),
                        style = typography.caption,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

/** As wide as the sheet, but never so high that the text is pushed away on a phone held sideways. */
@Composable
private fun EventBanner(eventId: String) {
    val windowHeight = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        EventPicture(
            eventId,
            EventPictureKind.BANNER,
            Modifier.fillMaxWidth().height(minOf(maxWidth * BANNER_HEIGHT_SHARE, windowHeight * BANNER_WINDOW_SHARE)),
        )
    }
}

/** A dot for each ride, or a bar for km and for many rides; [beside] them while there is room. */
@Composable
private fun ChallengeMarks(progress: EventProgress, beside: @Composable () -> Unit = {}) {
    val colors = RideCompTheme.colors
    val challenge = progress.event.challenge
    // The accent of the event is made for its dark pictures.
    val accent = if (colors.isDark) Color(progress.event.style.accentColor) else colors.accent
    if (challenge.kind != ChallengeKind.RIDES || challenge.target > MAX_DOTS) {
        LinearProgressIndicator(
            progress = { (progress.value / challenge.target).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = accent,
            trackColor = colors.divider,
        )
        beside()
        return
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
            repeat(challenge.target) { index ->
                val dot = Modifier.size(RideCompDimens.challengeDot)
                Box(
                    if (index < progress.value) {
                        dot.background(accent, CircleShape)
                    } else {
                        dot.border(RideCompDimens.challengeDotStroke, colors.textSecondary, CircleShape)
                    },
                )
            }
        }
        beside()
    }
}

@Composable
private fun daysLeftText(nudge: EventNudge): String {
    val days = nudge.progress.event.days
    return when {
        days.start == days.endInclusive -> stringResource(R.string.event_today_only)
        nudge.daysToGo == 0 -> stringResource(R.string.event_last_day)
        else -> pluralStringResource(R.plurals.event_days_to_go, nudge.daysToGo, nudge.daysToGo)
    }
}

/** "2 dari 5 ride", never rounded up to the target; km also for a rider who uses miles (D-385). */
@Composable
private fun progressText(progress: EventProgress): String {
    val numbers = NumberFormat.getIntegerInstance(locale())
    val target = progress.event.challenge.target
    val done = numbers.format(floor(progress.value).toInt())
    return when (progress.event.challenge.kind) {
        ChallengeKind.RIDES -> pluralStringResource(R.plurals.event_rides, target, done, numbers.format(target))
        ChallengeKind.TOTAL_KM -> stringResource(R.string.event_total_km, done, numbers.format(target))
        ChallengeKind.LONGEST_KM -> stringResource(R.string.event_longest_km, done, numbers.format(target))
    }
}

/** "8 Februari sampai 9 Maret". */
@Composable
private fun eventDates(event: AppEvent): String {
    val format = DateTimeFormatter.ofPattern(DAY_AND_MONTH, locale())
    val first: LocalDate = event.days.start
    val last: LocalDate = event.days.endInclusive
    return if (first == last) {
        format.format(first)
    } else {
        stringResource(R.string.event_dates, format.format(first), format.format(last))
    }
}

@Composable
private fun EventText.here(): String = inLanguage(locale().language)

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

@Suppress("MagicNumber")
@ThemePreviews
@Composable
private fun HomeNudgeCardsPreview() {
    fun text(both: String) = EventText(both, both)
    val event = AppEvent(
        id = "ramadan-2027",
        days = LocalDate.of(2027, 2, 8)..LocalDate.of(2027, 3, 9),
        texts = EventTexts(
            name = text("Ramadan"),
            title = text("Ramadan 1448 H"),
            description = text("Selesaikan 5 ride selama Ramadan."),
            cardTitle = text("Gowes Ramadan"),
            cardSubtitle = null,
            badge = text("5 ride Ramadan"),
        ),
        style = EventStyle(titleColor = -1, accentColor = 0xFFFFDE8A.toInt(), mutedColor = -1, hashtag = "#RideComp"),
        challenge = EventChallenge(ChallengeKind.RIDES, target = 5),
        images = emptyMap(),
    )
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            StreakNudgeCard(StreakNudge(weeks = 6, daysLeft = 2, monday = LocalDate.of(2027, 2, 8))) {}
            EventNudgeCard(EventNudge(EventProgress(event, 2.0, null), daysToGo = 26)) {}
        }
    }
}

private const val DAY_AND_MONTH = "d MMMM"
private const val MAX_DOTS = 10
private const val BANNER_HEIGHT_SHARE = 450f / 1_080f
private const val BANNER_WINDOW_SHARE = 0.25f
