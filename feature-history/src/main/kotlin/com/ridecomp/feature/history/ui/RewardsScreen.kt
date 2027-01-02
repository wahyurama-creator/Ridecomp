package com.ridecomp.feature.history.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.NextBadge
import com.ridecomp.core.engine.badges.StreakOverview
import com.ridecomp.core.usecase.MissionReward
import com.ridecomp.feature.history.R
import com.ridecomp.feature.history.viewmodel.RewardPage
import com.ridecomp.feature.history.viewmodel.RewardsEffect
import com.ridecomp.feature.history.viewmodel.RewardsUiEvent
import com.ridecomp.feature.history.viewmodel.RewardsUiState
import com.ridecomp.feature.history.viewmodel.RewardsViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import com.ridecomp.ui.util.isNarrow
import com.ridecomp.ui.util.thenIf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** What [rideId] brought: the streak, then its new badges; without a ride every badge not opened yet (T39.4). */
@Composable
fun RewardsRoute(
    rideId: Long?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RewardsViewModel = koinViewModel { parametersOf(rideId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            RewardsEffect.Done -> onDone()
        }
    }
    RewardsScreen(state, viewModel::onEvent, modifier)
}

@Composable
fun RewardsScreen(state: RewardsUiState, onEvent: (RewardsUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val onNext = { onEvent(RewardsUiEvent.Next) }
    ScreenScaffold(modifier = modifier) {
        // A page of its own for each: the next medal starts closed.
        key(state.index) {
            when (val page = state.page) {
                null -> Unit
                is RewardPage.Streak -> StreakPage(page.overview, state.almostThere, state.bikeNames, onNext)
                is RewardPage.Mission -> MissionPage(page.reward, state.almostThere, state.bikeNames, onNext)
                is RewardPage.Badges -> BadgePage(page.slots, state, onEvent)
            }
        }
    }
}

@Composable
private fun ColumnScope.StreakPage(
    overview: StreakOverview,
    almostThere: NextBadge?,
    bikeNames: Map<String, String>,
    onNext: () -> Unit,
) {
    val weeks = overview.streak.weeks
    Centered { side ->
        Flame(isLit = true, side * FLAME_SHARE)
        Words(
            title = weeksInARow(weeks),
            text = stringResource(if (weeks > 1) R.string.reward_streak_safe else R.string.reward_streak_started),
        )
        WeekDays(overview, Modifier.padding(top = RideCompDimens.spacingL))
    }
    Foot {
        almostThere?.let { AlmostThereCard(it, bikeNames) }
        BigButton(stringResource(R.string.reward_next), onNext, size = BigButtonSize.SECONDARY)
    }
}

@Composable
private fun ColumnScope.MissionPage(
    reward: MissionReward,
    almostThere: NextBadge?,
    bikeNames: Map<String, String>,
    onNext: () -> Unit,
) {
    Centered { side ->
        Image(
            painter = painterResource(UiR.drawable.ic_mission_done),
            contentDescription = null,
            modifier = Modifier.size(side * FLAME_SHARE),
        )
        Words(title = stringResource(R.string.mission_done), text = missionRewardText(reward))
    }
    Foot {
        if (reward.next != null) NextMissionBadge(reward) else almostThere?.let { AlmostThereCard(it, bikeNames) }
        BigButton(stringResource(R.string.reward_next), onNext, size = BigButtonSize.SECONDARY)
    }
}

/** Closed until the tap; then the medal turns over, or all of them where there are many. */
@Composable
private fun ColumnScope.BadgePage(
    slots: ImmutableList<BadgeSlot>,
    state: RewardsUiState,
    onEvent: (RewardsUiEvent) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val onOpen = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onEvent(RewardsUiEvent.Open)
    }
    val opening = remember { Animatable(if (state.isOpen) 1f else 0f) }
    // At once when animations are off in the phone's settings.
    LaunchedEffect(state.isOpen) { if (state.isOpen) opening.animateTo(1f, tween(OPENING_MS, easing = LinearEasing)) }
    val turning = Modifier.graphicsLayer { if (state.isOpen) turnOver(opening.value) }
    val single = slots.singleOrNull()
    val mission = state.mission.takeIf { single?.group == BadgeGroup.MISSION }
    val openLabel = stringResource(R.string.reward_open)
    val tap = Modifier.thenIf(!state.isOpen) {
        clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
    }
    if (single != null) {
        Centered(tap) { side ->
            val rays = RideCompTheme.colors.accent
            Box(
                modifier = Modifier.size(side).drawBehind { if (state.isOpen) drawRays(rays, opening.value) },
                contentAlignment = Alignment.Center,
            ) { BadgePicture(single, Modifier.size(side * MEDAL_SHARE).then(turning), isClosed = !state.isOpen) }
            if (state.isOpen) BadgeWords(single, state.bikeNames, mission) else ClosedWords(count = 1)
        }
    } else {
        BadgeGrid(slots, state.bikeNames, tap.weight(1f), isClosed = !state.isOpen, picture = turning) {
            if (state.isOpen) Words(newBadges(slots.size)) else ClosedWords(slots.size)
        }
    }
    Foot {
        if (state.isOpen) {
            val city = single?.takeIf { it.group == BadgeGroup.SPOT }?.place
            when {
                city != null -> CityProgressCard(city)
                mission?.next != null -> NextMissionBadge(mission)
                else -> state.almostThere?.let { AlmostThereCard(it, state.bikeNames) }
            }
            OpenedButtons(single, state.bikeNames) { onEvent(RewardsUiEvent.Next) }
        } else {
            BigButton(
                stringResource(R.string.reward_later),
                onClick = { onEvent(RewardsUiEvent.Next) },
                style = BigButtonStyle.TEXT,
                size = BigButtonSize.TERTIARY,
            )
        }
    }
}

/** [slot]: the one badge of the page, which can be shared. */
@Composable
private fun OpenedButtons(slot: BadgeSlot?, bikeNames: Map<String, String>, onNext: () -> Unit) {
    var isSharing by rememberSaveable { mutableStateOf(false) }
    val share: @Composable (Modifier) -> Unit = { modifier ->
        BigButton(
            stringResource(R.string.badges_share),
            onClick = { isSharing = true },
            modifier = modifier,
            style = BigButtonStyle.RAISED,
            size = BigButtonSize.TERTIARY,
            iconRes = UiR.drawable.ic_share,
        )
    }
    val next: @Composable (Modifier) -> Unit = { modifier ->
        BigButton(stringResource(R.string.reward_next), onNext, modifier, size = BigButtonSize.TERTIARY)
    }
    when {
        slot == null -> next(Modifier)
        isNarrow() -> {
            share(Modifier)
            next(Modifier)
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap)) {
            share(Modifier.weight(1f))
            next(Modifier.weight(1f))
        }
    }
    if (isSharing && slot != null) BadgeShareSheet(slot, onDismiss = { isSharing = false }, bikeNames)
}

@Composable
private fun ClosedWords(count: Int) {
    Words(title = newBadges(count), text = stringResource(R.string.reward_tap))
}

@Composable
private fun newBadges(count: Int): String = if (count == 1) {
    stringResource(R.string.reward_new)
} else {
    pluralStringResource(R.plurals.reward_new_many, count, count)
}

/**
 * "Semeru", "Perak" and what it took; the passport's name over a stamp, that of the city over a place. Under the badge
 * of a [mission] the mission itself.
 */
@Composable
private fun BadgeWords(slot: BadgeSlot, bikeNames: Map<String, String>, mission: MissionReward?) {
    val city = slot.place?.takeIf { it.spot != null }?.city
    Words(
        title = badgeName(slot, bikeNames),
        kind = when {
            slot.city != null -> stringResource(R.string.passport_title)
            city != null -> city.name
            else -> tierName(slot)
        },
        text = mission?.let { missionRewardText(it) } ?: badgeText(slot),
        kindColor = if (city != null) RideCompTheme.colors.accent else RideCompTheme.colors.textSecondary,
    )
}

@Composable
private fun Words(
    title: String,
    text: String? = null,
    kind: String? = null,
    kindColor: Color = RideCompTheme.colors.textSecondary,
) {
    val colors = RideCompTheme.colors
    val typography = RideCompTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = RideCompDimens.spacingS),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
    ) {
        Text(
            text = title,
            style = typography.display,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        kind?.let { Text(it, style = typography.bodyStrong, color = kindColor) }
        text?.let {
            Text(
                text = it,
                // No single word left on the last line.
                style = typography.body.copy(lineBreak = LineBreak.Heading),
                color = colors.textTertiary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The middle of a page, which scrolls where it is too high; [content] gets the side of its picture. */
@Composable
private fun ColumnScope.Centered(modifier: Modifier = Modifier, content: @Composable ColumnScope.(side: Dp) -> Unit) {
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth().then(modifier)) {
        val side = minOf(maxWidth, maxHeight * PICTURE_SHARE, RideCompDimens.rewardPicture)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RideCompDimens.screenPaddingHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) { content(side) }
    }
}

@Composable
internal fun Foot(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
            .padding(top = RideCompDimens.cardGap, bottom = RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.cardGap),
        content = content,
    )
}

/** One turn and a half, growing to its size. */
private fun GraphicsLayerScope.turnOver(progress: Float) {
    val turned = TurnEasing.transform((progress * OPENING_MS / TURN_MS).coerceAtMost(1f))
    rotationY = TURN_DEG * (1 - turned)
    scaleX = TURN_START_SCALE + (1 - TURN_START_SCALE) * turned
    scaleY = scaleX
    cameraDistance = CAMERA_DISTANCE * density
}

/** Around the medal, long and short in turn, once it has nearly turned over. */
private fun DrawScope.drawRays(color: Color, progress: Float) {
    val shown = EaseOut.transform(
        ((progress * OPENING_MS - RAYS_AFTER_MS) / (OPENING_MS - RAYS_AFTER_MS)).coerceIn(0f, 1f),
    )
    val unit = size.minDimension / RAY_BOX * (RAYS_START_SCALE + (1 - RAYS_START_SCALE) * shown)
    repeat(RAYS) { index ->
        val angle = (2 * PI * index / RAYS + RAYS_TURN).toFloat()
        val isLong = index % 2 == 0
        val direction = Offset(sin(angle), -cos(angle)) * unit
        drawLine(
            color = color,
            start = center + direction * RAY_FROM,
            end = center + direction * if (isLong) LONG_RAY_TO else SHORT_RAY_TO,
            strokeWidth = unit * if (isLong) LONG_RAY_WIDTH else SHORT_RAY_WIDTH,
            cap = StrokeCap.Round,
            alpha = shown,
        )
    }
}

/** Of the height of the page's middle. */
private const val PICTURE_SHARE = 0.55f
private const val FLAME_SHARE = 0.62f
private const val MEDAL_SHARE = 0.63f

private const val TURN_MS = 620
private const val RAYS_AFTER_MS = 180
private const val OPENING_MS = 680
private const val TURN_DEG = 540f
private const val TURN_START_SCALE = 0.7f
private const val CAMERA_DISTANCE = 16f
private val TurnEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)

/** The rays in a box of 340. */
private const val RAY_BOX = 340f
private const val RAYS = 24
private const val RAYS_TURN = 0.06f
private const val RAYS_START_SCALE = 0.55f
private const val RAY_FROM = 128f
private const val LONG_RAY_TO = 166f
private const val SHORT_RAY_TO = 152f
private const val LONG_RAY_WIDTH = 6f
private const val SHORT_RAY_WIDTH = 4f

@ThemePreviews
@Composable
private fun StreakPagePreview() {
    RideCompPreview {
        RewardsScreen(
            RewardsUiState(persistentListOf(RewardPage.Streak(previewBadges().streak)), almostThere = previewNext()),
            onEvent = {},
        )
    }
}

@ThemePreviews
@Composable
private fun BadgePagePreview() {
    val badge = RewardPage.Badges(previewBadges().earned.take(1).toImmutableList())
    RideCompPreview {
        RewardsScreen(
            RewardsUiState(persistentListOf(badge), isOpen = true, almostThere = previewNext()),
            onEvent = {},
        )
    }
}

@ThemePreviews
@Composable
private fun ManyBadgesPreview() {
    val badges = RewardPage.Badges(previewBadges().earned.take(5).toImmutableList())
    RideCompPreview { RewardsScreen(RewardsUiState(persistentListOf(badges)), onEvent = {}) }
}

@ThemePreviews
@Composable
private fun MissionPagePreview() {
    val reward = MissionReward(Mission(MissionKind.WEEK_KM, 45), 47.2, done = 2, next = 5)
    RideCompPreview { RewardsScreen(RewardsUiState(persistentListOf(RewardPage.Mission(reward))), onEvent = {}) }
}
