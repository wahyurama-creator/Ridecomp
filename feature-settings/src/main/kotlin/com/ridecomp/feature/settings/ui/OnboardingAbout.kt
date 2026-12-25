package com.ridecomp.feature.settings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.ridecomp.core.config.ProfileDefaults
import com.ridecomp.core.model.RiderLevel
import com.ridecomp.core.usecase.ProfileField
import com.ridecomp.core.util.toDecimalOrNull
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.ProfileUiEvent
import com.ridecomp.feature.settings.viewmodel.ProfileUiState
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.SetupStep
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** #2: weight (calories, power) and experience (how many tips show, Phase 4G). The rest stays in Settings. */
@Composable
internal fun AboutStep(
    profile: ProfileUiState,
    onProfileEvent: (ProfileUiEvent) -> Unit,
    level: RiderLevel,
    onLevel: (RiderLevel) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SetupStep(
        title = stringResource(R.string.onboarding_about_title),
        text = stringResource(R.string.onboarding_about_text),
        buttonText = stringResource(R.string.onboarding_next),
        onButton = onNext,
        isButtonEnabled = profile.isLoaded && !profile.isSaving,
        modifier = modifier,
        art = {
            WeightCard(
                weightKg = (profile.weightKg.toDecimalOrNull() ?: ProfileDefaults.WEIGHT_KG).roundToInt(),
                onChange = { onProfileEvent(ProfileUiEvent.FieldChanged(ProfileField.WEIGHT, it.toString())) },
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            GroupLabel(stringResource(R.string.onboarding_level_question))
            Row(
                modifier = Modifier.height(IntrinsicSize.Min).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
            ) {
                RiderLevel.entries.forEach { option -> LevelChoice(option, option == level) { onLevel(option) } }
            }
            Text(
                text = stringResource(R.string.onboarding_level_note),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
            )
        }
    }
}

private val WEIGHTS = ceil(ProfileDefaults.MIN_WEIGHT_KG).toInt()..ProfileDefaults.MAX_WEIGHT_KG.toInt()

/** A big number between − and +, over a ruler that can be dragged; both slide to the new weight. */
@Composable
private fun WeightCard(weightKg: Int, onChange: (Int) -> Unit) {
    val colors = RideCompTheme.colors
    fun set(value: Int) = onChange(value.coerceIn(WEIGHTS))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusHero))
            .background(colors.surface)
            .padding(vertical = RideCompDimens.spacingM),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RideCompDimens.spacingM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(UiR.drawable.ic_minus, stringResource(R.string.onboarding_weight_less)) { set(weightKg - 1) }
            val spoken = stringResource(R.string.onboarding_weight_value, weightKg)
            Column(
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
                    contentDescription = spoken
                    liveRegion = LiveRegionMode.Polite
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RollingNumber(weightKg)
                Text(
                    text = stringResource(R.string.unit_kg),
                    style = RideCompTheme.typography.bodyStrong,
                    color = colors.textSecondary,
                )
            }
            RoundButton(UiR.drawable.ic_plus, stringResource(R.string.onboarding_weight_more)) { set(weightKg + 1) }
        }
        Ruler(weightKg, onChange = ::set)
    }
}

/** The new number pushes the old one out: up when it grows, down when it shrinks. */
@Composable
private fun RollingNumber(value: Int) {
    val style = RideCompTheme.typography.hugeNumber.copy(
        color = RideCompTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
    )
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInVertically { direction * it / 2 } + fadeIn())
                .togetherWith(slideOutVertically { -direction * it / 2 } + fadeOut())
        },
        label = "weight",
    ) { shown ->
        BasicText(
            text = shown.toString(),
            style = style,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = RideCompDimens.titleSize,
                maxFontSize = RideCompTheme.dimens.setupNumberSize,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RoundButton(iconRes: Int, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(RideCompDimens.touchTargetMin)
            .background(RideCompTheme.colors.surfaceRaised, CircleShape),
    ) {
        Icon(painterResource(iconRes), contentDescription = label, tint = RideCompTheme.colors.textPrimary)
    }
}

/** One tick per kilogram, a longer one every five; the pointer stays in the middle. */
@Composable
private fun Ruler(weightKg: Int, onChange: (Int) -> Unit) {
    val colors = RideCompTheme.colors
    val shown by animateFloatAsState(weightKg.toFloat(), label = "ruler")
    val current by rememberUpdatedState(weightKg)
    val change by rememberUpdatedState(onChange)
    val tickPx = with(LocalDensity.current) { RideCompDimens.spacingSm.toPx() }
    var pulledPx by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { delta ->
        pulledPx += delta
        val steps = (pulledPx / tickPx).toInt()
        if (steps != 0) {
            pulledPx -= steps * tickPx
            change(current - steps)
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(RideCompTheme.dimens.rulerHeight)
            .draggable(drag, Orientation.Horizontal, onDragStarted = { pulledPx = 0f }),
    ) {
        val reach = (center.x / tickPx).toInt() + 1
        val middle = shown.roundToInt()
        for (kg in maxOf(middle - reach, WEIGHTS.first)..minOf(middle + reach, WEIGHTS.last)) {
            val isLong = kg % LONG_TICK_EVERY == 0
            val x = center.x + (kg - shown) * tickPx
            drawLine(
                color = if (isLong) colors.textTertiary else colors.disabled,
                start = Offset(x, size.height * if (isLong) LONG_TICK_TOP else SHORT_TICK_TOP),
                end = Offset(x, size.height),
                strokeWidth = RideCompDimens.dividerThicknessLight.toPx(),
                // Fades towards the edges, so the ruler reads as one that goes on.
                alpha = 1f - abs(x - center.x) / center.x.coerceAtLeast(1f) * EDGE_FADE,
            )
        }
        drawLine(
            color = colors.accent,
            start = Offset(center.x, size.height * POINTER_TOP),
            end = Offset(center.x, size.height),
            strokeWidth = RideCompDimens.spacingXs.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private const val LONG_TICK_EVERY = 5
private const val LONG_TICK_TOP = 0.35f
private const val SHORT_TICK_TOP = 0.6f
private const val POINTER_TOP = 0.15f
private const val EDGE_FADE = 0.7f

@Composable
private fun RowScope.LevelChoice(level: RiderLevel, isSelected: Boolean, onClick: () -> Unit) {
    ChoiceCard(isSelected, onClick, Modifier.weight(1f).fillMaxHeight()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
        ) {
            LevelBars(filled = level.ordinal + 1, isSelected = isSelected)
            Text(
                text = stringResource(level.shortNameRes()),
                style = RideCompTheme.typography.bodyStrong,
                color = RideCompTheme.colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(level.timeRes()),
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textTertiary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Three bars of growing height; the chosen level's ones turn orange. */
@Composable
private fun LevelBars(filled: Int, isSelected: Boolean) {
    val colors = RideCompTheme.colors
    val color by animateColorAsState(if (isSelected) colors.accent else colors.textTertiary, label = "levelBars")
    Row(
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(RiderLevel.entries.size) { index ->
            Box(
                modifier = Modifier
                    .size(RideCompDimens.levelBarWidth, RideCompDimens.spacingSm + RideCompDimens.levelBarStep * index)
                    .background(
                        if (index < filled) color else colors.divider,
                        RoundedCornerShape(RideCompDimens.chartBarRadius),
                    ),
            )
        }
    }
}

/** A choice with a border that turns orange when picked; used for the levels and the goals. */
@Composable
internal fun ChoiceCard(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusButton)
    val border by animateColorAsState(if (isSelected) colors.accent else colors.divider, label = "choiceBorder")
    val background by animateColorAsState(if (isSelected) colors.accentTint else colors.bg, label = "choice")
    Column(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(RideCompDimens.borderSelected, border, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingS, vertical = RideCompDimens.spacingM),
        content = content,
    )
}

private fun RiderLevel.shortNameRes(): Int = when (this) {
    RiderLevel.BEGINNER -> R.string.guide_level_beginner
    RiderLevel.INTERMEDIATE -> R.string.guide_level_intermediate
    RiderLevel.EXPERIENCED -> R.string.onboarding_level_long
}

private fun RiderLevel.timeRes(): Int = when (this) {
    RiderLevel.BEGINNER -> R.string.onboarding_level_beginner_time
    RiderLevel.INTERMEDIATE -> R.string.onboarding_level_intermediate_time
    RiderLevel.EXPERIENCED -> R.string.onboarding_level_long_time
}

@ThemePreviews
@Composable
private fun AboutStepPreview() {
    RideCompPreview {
        AboutStep(ProfileUiState(weightKg = "70", isLoaded = true), {}, RiderLevel.BEGINNER, {}, {})
    }
}
