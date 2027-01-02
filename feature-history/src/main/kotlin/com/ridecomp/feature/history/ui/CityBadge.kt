package com.ridecomp.feature.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.config.Units.METERS_PER_KM
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.cities.CityPlace
import com.ridecomp.core.engine.cities.Emblem
import com.ridecomp.core.engine.cities.EmblemColor
import com.ridecomp.core.engine.cities.EmblemShape
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.feature.history.R
import com.ridecomp.ui.component.MedalArt
import com.ridecomp.ui.component.MedalArts
import com.ridecomp.ui.component.MedalInk
import com.ridecomp.ui.component.MedalShape
import com.ridecomp.ui.component.Shield
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.ShieldColors
import com.ridecomp.ui.theme.ShieldPalette

/** The badge of a spot, or of a whole city (T39.10b); a bike where the list with its picture is gone. */
@Composable
internal fun CityShield(slot: BadgeSlot, modifier: Modifier, description: String?) {
    val emblem = slot.place?.spot?.emblem
    val isWhole = slot.group == BadgeGroup.CITY
    val count = if (isWhole) wholeCount(slot) else ""
    val art = remember(emblem, isWhole, count) {
        if (isWhole) MedalArts.wholeCity(count) else emblem?.toArt() ?: MedalArts.bike("")
    }
    val palette = when {
        !slot.isEarned -> ShieldColors.locked(RideCompTheme.colors.isDark)
        isWhole -> ShieldColors.WholeCity
        else -> emblem?.toPalette() ?: ShieldColors.Unknown
    }
    Shield(art, palette, modifier, description)
}

/** "8 DARI 8"; empty when the city has more spots by now than the rider had to reach. */
@Composable
private fun wholeCount(slot: BadgeSlot): String = slot.place?.takeIf { !slot.isEarned || it.earned == it.total }
    ?.let { stringResource(R.string.badge_medal_city, it.total) }
    .orEmpty()

private fun Emblem.toArt() = MedalArt(shapes.map { it.toShape() })

private fun EmblemShape.toShape(): MedalShape {
    val ink = when (color) {
        EmblemColor.SKY -> MedalInk.FACE
        EmblemColor.GROUND -> MedalInk.RING
        EmblemColor.INK -> MedalInk.INK
        EmblemColor.LIGHT -> MedalInk.HIGHLIGHT
        EmblemColor.ACCENT -> MedalInk.FLAG
    }
    return strokeWidth?.let { MedalShape.Line(path, it, ink) } ?: MedalShape.Area(path, ink)
}

private fun Emblem.toPalette(): ShieldPalette {
    fun color(of: EmblemColor) = Color(colors.getValue(of))
    return ShieldColors.of(
        sky = color(EmblemColor.SKY),
        ground = color(EmblemColor.GROUND),
        ink = color(EmblemColor.INK),
        light = color(EmblemColor.LIGHT),
        accent = color(EmblemColor.ACCENT),
    )
}

/** "Tanjakan Gombel" or "Semarang tuntas". */
@Composable
internal fun cityBadgeName(slot: BadgeSlot): String {
    val stored = slot.earned?.title?.here().orEmpty()
    return if (slot.group == BadgeGroup.CITY) {
        stringResource(R.string.badge_name_city, slot.place?.city?.name ?: stored)
    } else {
        slot.place?.spot?.title?.here() ?: stored
    }
}

/** What the rider did for it, or still has to do. */
@Composable
internal fun cityBadgeText(slot: BadgeSlot): String {
    val climb = slot.climb
    val place = slot.place
    return when {
        slot.group == BadgeGroup.CITY && !slot.isEarned && place != null -> cityToGo(place)
        slot.group == BadgeGroup.CITY ->
            stringResource(R.string.badge_text_city, place?.city?.name ?: slot.earned?.title?.here().orEmpty())
        slot.isEarned && climb != null -> stringResource(
            R.string.badge_text_climb,
            oneDecimal(climb.lengthM / METERS_PER_KM),
            oneDecimal(climb.gradePercent),
        )
        slot.isEarned -> stringResource(R.string.badge_text_place)
        climb != null -> stringResource(R.string.badge_how_climb)
        else -> stringResource(R.string.badge_how_place)
    }
}

internal val BadgeSlot.climb: SpotGoal.Climb? get() = place?.spot?.goal as? SpotGoal.Climb

/** "Kumpulkan 5 badge lagi". */
@Composable
internal fun cityToGo(place: CityPlace): String {
    val toGo = place.total - place.earned
    return pluralStringResource(R.plurals.city_to_go, toGo, toGo)
}

@Composable
internal fun oneDecimal(value: Double): String = String.format(appLocale(), "%.1f", value)

/** One box for each badge of a city. */
@Composable
internal fun StepBar(done: Int, total: Int, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.stepBarGap),
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(RideCompDimens.stepBarHeight)
                    .background(if (index < done) colors.accent else colors.divider, CircleShape),
            )
        }
    }
}
