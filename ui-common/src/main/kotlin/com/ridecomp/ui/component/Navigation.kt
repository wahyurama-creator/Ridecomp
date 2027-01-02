package com.ridecomp.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.ridecomp.ui.R
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Icon of the [TopBarBack] button: back arrow, or a cross where leaving cancels (pre-ride). */
enum class TopBarIcon(@param:DrawableRes val iconRes: Int) {
    BACK(R.drawable.ic_arrow_back),
    CLOSE(R.drawable.ic_close),
}

/** TopBarBack (13-UI-SCREENS §2): square back button on `surface` + title (optional subtitle), [note] at the end. */
@Composable
fun TopBarBack(
    title: String,
    onBack: () -> Unit,
    backLabel: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: TopBarIcon = TopBarIcon.BACK,
    note: String? = null,
    /** A button at the end, e.g. an [OverflowMenu]. */
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        IconSquareButton(
            iconRes = icon.iconRes,
            contentDescription = backLabel,
            onClick = onBack,
            tint = RideCompTheme.colors.textPrimary,
        )
        Column(modifier = Modifier.weight(TITLE_TO_NOTE)) {
            Text(
                text = title,
                style = RideCompTheme.typography.title,
                color = RideCompTheme.colors.textPrimary,
                // Beside buttons stands a name the rider typed; a long one would fill a narrow screen.
                maxLines = if (action == null) Int.MAX_VALUE else MAX_NAME_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = RideCompTheme.typography.caption,
                    color = RideCompTheme.colors.textSecondary,
                )
            }
        }
        if (note != null) {
            Text(
                text = note,
                style = RideCompTheme.typography.caption,
                color = RideCompTheme.colors.textSecondary,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        action?.invoke()
    }
}

/** Room for the title of a [TopBarBack] for each part its note gets. */
private const val TITLE_TO_NOTE = 1.5f

private const val MAX_NAME_LINES = 3

/** One destination of [RideCompBottomNav]; [selectedIconRes] replaces the icon while its page is open. */
@Immutable
data class BottomNavItem(
    val label: String,
    @param:DrawableRes val iconRes: Int,
    val isSelected: Boolean,
    @param:DrawableRes val selectedIconRes: Int = iconRes,
)

/**
 * BottomNav (T35.3, D-305): a rounded card with four regular tabs ([items]) and [centerItem] (Ride) as a round
 * button that rises above it. The rise lies over the page, so pages end with `screenPaddingBottom`.
 */
@Composable
fun RideCompBottomNav(
    items: ImmutableList<BottomNavItem>,
    onSelect: (Int) -> Unit,
    centerItem: BottomNavItem,
    onCenterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusHero)
    FittingLabels(
        labels = items.map { it.label } + centerItem.label,
        // Bold is the widest: the size stays when another tab is chosen.
        style = RideCompTheme.typography.navLabel.copy(fontWeight = FontWeight.Bold),
        labelWidth = { (it - RideCompDimens.spacingXs * 2) / (items.size + 1) - RideCompDimens.spacingXs },
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg)
            .navigationBarsPadding()
            .padding(horizontal = RideCompDimens.spacingM)
            .padding(bottom = RideCompDimens.spacingSm),
    ) { labelStyle ->
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface, shape)
                    .border(RideCompDimens.borderThin, colors.divider, shape)
                    .heightIn(min = RideCompDimens.navBarHeight)
                    .padding(horizontal = RideCompDimens.spacingXs)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val half = items.size / 2
                items.subList(0, half).forEachIndexed { index, item ->
                    NavTab(item, labelStyle, modifier = Modifier.weight(1f)) { onSelect(index) }
                }
                Spacer(modifier = Modifier.weight(1f))
                items.subList(half, items.size).forEachIndexed { offset, item ->
                    NavTab(item, labelStyle, modifier = Modifier.weight(1f)) { onSelect(half + offset) }
                }
            }
            NavRideButton(
                item = centerItem,
                labelStyle = labelStyle,
                // Taller than the card: it sticks out at the top.
                modifier = Modifier.matchParentSize().wrapContentSize(Alignment.BottomCenter, unbounded = true),
                onClick = onCenterClick,
            )
        }
    }
}

@Composable
private fun NavTab(item: BottomNavItem, labelStyle: TextStyle, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    val tint = if (item.isSelected) colors.accent else colors.textSecondary
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .background(if (item.isSelected) colors.accentTint else colors.surface)
            .heightIn(min = RideCompDimens.touchTargetMin)
            .selectable(selected = item.isSelected, role = Role.Tab, onClick = onClick)
            .padding(vertical = RideCompDimens.spacingXs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs, Alignment.CenterVertically),
    ) {
        // Decorative: the label below names the tab.
        Icon(
            painter = painterResource(if (item.isSelected) item.selectedIconRes else item.iconRes),
            contentDescription = null,
            tint = tint,
        )
        NavLabel(item, labelStyle, tint)
    }
}

/** The Ride button: a disc with a ring in the page color, cut out of the card, and its label inside the card. */
@Composable
private fun NavRideButton(item: BottomNavItem, labelStyle: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(topStartPercent = PERCENT_ROUND, topEndPercent = PERCENT_ROUND))
            .selectable(selected = item.isSelected, role = Role.Tab, onClick = onClick)
            .padding(bottom = RideCompDimens.spacingS),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .background(colors.bg, CircleShape)
                .padding(RideCompDimens.spacingXs)
                .size(RideCompDimens.navRideSize)
                .background(colors.accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(item.iconRes),
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(RideCompDimens.navRideIconSize),
            )
        }
        NavLabel(item, labelStyle, tint = if (item.isSelected) colors.accent else colors.textSecondary)
    }
}

@Composable
private fun NavLabel(item: BottomNavItem, style: TextStyle, tint: Color) {
    Text(
        text = item.label,
        style = style.copy(fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.SemiBold),
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private const val PERCENT_ROUND = 50

/** SegmentedTabs (13-UI-SCREENS §2): `surface` track, the active tab white with dark text. */
@Composable
fun SegmentedTabs(
    tabs: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusSmall)
    val gap = RideCompDimens.spacingXs
    FittingLabels(
        labels = tabs,
        style = RideCompTheme.typography.buttonSmall,
        // One gap before, between and after the tabs, and one more beside each label.
        labelWidth = { (it - gap * (tabs.size + 1)) / tabs.size - gap },
        modifier = modifier,
    ) { labelStyle ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .padding(RideCompDimens.spacingXs)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs),
        ) {
            tabs.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = RideCompDimens.chipHeight)
                        .clip(shape)
                        .background(if (isSelected) colors.textPrimary else colors.surface)
                        .selectable(selected = isSelected, role = Role.Tab) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = labelStyle,
                        color = if (isSelected) colors.bg else colors.textTertiary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** PageIndicator (13-UI-SCREENS §2): the active page is a wide pill, the others small dots. */
@Composable
fun PageIndicator(count: Int, current: Int, description: String, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = RideCompDimens.spacingS)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS, Alignment.CenterHorizontally),
    ) {
        repeat(count) { index ->
            val isActive = index == current
            Box(
                modifier = Modifier
                    .height(RideCompDimens.pageDotSize)
                    .width(if (isActive) RideCompDimens.pageDotActiveWidth else RideCompDimens.pageDotSize)
                    .clip(RoundedCornerShape(RideCompDimens.pageDotSize))
                    .background(if (isActive) colors.textPrimary else colors.indicatorInactive),
            )
        }
    }
}

/** Onboarding progress: one bar per step, filled one after the other; [label] says it in words (TalkBack). */
@Composable
fun OnboardingProgress(step: Int, total: Int, label: String, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    val shown by animateFloatAsState(step.toFloat(), label = "onboardingProgress")
    val shape = RoundedCornerShape(RideCompDimens.onboardingProgressHeight)
    Row(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(RideCompDimens.onboardingProgressHeight)
                    .clip(shape)
                    .background(colors.divider),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((shown - index).coerceIn(0f, 1f))
                        .background(colors.accent),
                )
            }
        }
    }
}

/** Clickable text in the accent color (e.g. "Ganti", "Buka pengaturan baterai"), ≥ 56 dp tall (UI-07). */
@Composable
fun LinkText(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** `TopStart` puts it close to the line above; the touch target keeps its height. */
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    Box(
        modifier = modifier
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = contentAlignment,
    ) {
        Text(text = text, style = RideCompTheme.typography.bodyStrong, color = RideCompTheme.colors.accent)
    }
}

@ThemePreviews
@Composable
private fun NavigationPreview() {
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
            TopBarBack(title = "Sensor", subtitle = "2 tersimpan", onBack = {}, backLabel = "Kembali")
            OnboardingProgress(step = 2, total = 3, label = "LANGKAH 2 DARI 3")
            SegmentedTabs(persistentListOf("Aktivitas", "Rekor", "Segmen", "Latihan"), selectedIndex = 0, onSelect = {})
            PageIndicator(count = 4, current = 0, description = "Halaman 1 dari 4")
            Box(modifier = Modifier.size(RideCompDimens.spacingXs))
            RideCompBottomNav(
                items = persistentListOf(
                    BottomNavItem("Riwayat", R.drawable.ic_nav_history, true, R.drawable.ic_nav_history_filled),
                    BottomNavItem("Latihan", R.drawable.ic_nav_training, isSelected = false),
                    BottomNavItem("Rute", R.drawable.ic_nav_routes, isSelected = false),
                    BottomNavItem("Setelan", R.drawable.ic_nav_settings, isSelected = false),
                ),
                onSelect = {},
                centerItem = BottomNavItem("Ride", R.drawable.ic_nav_gauge, isSelected = false),
                onCenterClick = {},
            )
        }
    }
}
