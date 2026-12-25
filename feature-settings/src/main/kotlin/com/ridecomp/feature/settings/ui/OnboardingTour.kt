package com.ridecomp.feature.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.RideCompBottomSheet
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.WindowWidthClass
import kotlinx.coroutines.launch

private const val PAGES = 3

/** One picture's animation; it runs once per visit, never loops. */
private const val TOUR_MS = 1_500

/** The picture takes at most this share of a page, the text gets the rest. */
private const val ART_SHARE = 0.62f

/** What RideComp does in three pages: navigate, train, look back (D-265). */
@Composable
internal fun TourStep(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == PAGES - 1
    fun goTo(page: Int) {
        scope.launch { pager.animateScrollToPage(page) }
    }
    BackHandler(enabled = pager.currentPage > 0) { goTo(pager.currentPage - 1) }
    Column(modifier = modifier.fillMaxSize().padding(vertical = RideCompDimens.spacingM)) {
        TourTopBar()
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            TourPage(page, isShown = pager.currentPage == page)
        }
        Dots(pager)
        Column(modifier = Modifier.padding(horizontal = RideCompDimens.screenPaddingHorizontal)) {
            BigButton(
                text = stringResource(if (isLast) R.string.welcome_start else R.string.onboarding_next),
                onClick = { if (isLast) onDone() else goTo(pager.currentPage + 1) },
                size = BigButtonSize.SECONDARY,
            )
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = RideCompDimens.buttonHeightTertiary),
                contentAlignment = Alignment.Center,
            ) {
                if (isLast) {
                    Text(
                        text = stringResource(R.string.welcome_feature_free),
                        style = RideCompTheme.typography.caption,
                        color = RideCompTheme.colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    BigButton(
                        text = stringResource(R.string.onboarding_skip),
                        onClick = onDone,
                        style = BigButtonStyle.TEXT,
                    )
                }
            }
        }
    }
}

@Composable
private fun TourPage(page: Int, isShown: Boolean) {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(isShown) { if (isShown) clock.animateTo(1f, tween(TOUR_MS, easing = LinearEasing)) }
    val progress = clock.value
    BoxWithConstraints {
        val artHeight = maxHeight * ART_SHARE
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RideCompDimens.screenPaddingHorizontal),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            TourArt(page, progress, artHeight)
            Column(
                modifier = Modifier.graphicsLayer {
                    val shown = progress.part(0f, TEXT_END)
                    alpha = shown
                    translationY = (1 - shown) * RideCompDimens.spacingM.toPx()
                },
                verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
            ) {
                Text(
                    text = stringResource(TITLES[page]),
                    style = RideCompTheme.typography.screenTitle,
                    color = RideCompTheme.colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(TEXTS[page]),
                    style = RideCompTheme.typography.body,
                    color = RideCompTheme.colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun TourArt(page: Int, progress: Float, maxHeight: Dp) = when (page) {
    0 -> NavigateArt(progress, maxHeight)
    1 -> TrainArt(progress, maxHeight)
    else -> LookBackArt(progress, maxHeight)
}

private val TITLES = listOf(R.string.tour_navigate_title, R.string.tour_train_title, R.string.tour_results_title)
private val TEXTS = listOf(R.string.tour_navigate_text, R.string.tour_train_text, R.string.tour_results_text)

/** The text has risen into place at this point of the animation. */
private const val TEXT_END = 0.35f

/** The mark, the name and the language button. */
@Composable
private fun TourTopBar() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(
            start = RideCompDimens.screenPaddingHorizontal,
            end = RideCompDimens.spacingS,
            bottom = RideCompDimens.spacingS,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        Image(
            // White needle on the dark theme, black on the light one (T11.10).
            painter = painterResource(
                if (RideCompTheme.colors.isDark) UiR.drawable.ic_ridecomp_mark else UiR.drawable.ic_ridecomp_mark_light,
            ),
            contentDescription = null,
            modifier = Modifier.size(RideCompDimens.iconTileSize),
        )
        Box(modifier = Modifier.weight(1f)) {
            // Below 360 dp the mark alone stands for the name: the language button needs the room.
            if (RideCompTheme.widthClass == WindowWidthClass.REGULAR) {
                Text(
                    text = stringResource(R.string.welcome_app_name),
                    style = RideCompTheme.typography.title,
                    color = RideCompTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LanguageButton()
    }
}

/** Language (D-88), applied on tap; Android redraws the screen, which also closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageButton() {
    var isOpen by remember { mutableStateOf(false) }
    val title = stringResource(R.string.language_title)
    Row(
        modifier = Modifier
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(CircleShape)
            .clickable(role = Role.Button) { isOpen = true }
            .padding(horizontal = RideCompDimens.spacingSm)
            .semantics { contentDescription = title },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        val tint = RideCompTheme.colors.textTertiary
        Icon(painterResource(UiR.drawable.ic_language), contentDescription = null, tint = tint)
        Text(
            text = stringResource(R.string.language_current),
            style = RideCompTheme.typography.bodyStrong,
            color = RideCompTheme.colors.textPrimary,
        )
        Icon(painterResource(UiR.drawable.ic_chevron_down), contentDescription = null, tint = tint)
    }
    if (isOpen) {
        RideCompBottomSheet(onDismissRequest = { isOpen = false }, title = title) { LanguagePicker() }
    }
}

@Composable
private fun Dots(pager: PagerState) {
    val label = stringResource(R.string.tour_page, pager.currentPage + 1, PAGES)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = RideCompDimens.spacingSm)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS, Alignment.CenterHorizontally),
    ) {
        repeat(PAGES) { index ->
            val isCurrent = index == pager.currentPage
            val width by animateDpAsState(
                if (isCurrent) RideCompDimens.pageDotActiveWidth else RideCompDimens.spacingS,
                label = "dot",
            )
            val color by animateColorAsState(
                if (isCurrent) RideCompTheme.colors.accent else RideCompTheme.colors.indicatorInactive,
                label = "dotColor",
            )
            Box(Modifier.width(width).height(RideCompDimens.spacingS).background(color, CircleShape))
        }
    }
}

@ThemePreviews
@Composable
private fun TourTopBarPreview() {
    RideCompPreview { TourTopBar() }
}
