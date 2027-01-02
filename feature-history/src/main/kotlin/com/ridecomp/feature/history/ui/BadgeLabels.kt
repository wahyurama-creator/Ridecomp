package com.ridecomp.feature.history.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeShelf
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.BadgeTier
import com.ridecomp.core.engine.badges.MomentBadge
import com.ridecomp.core.engine.badges.PassportCity
import com.ridecomp.core.engine.badges.PassportRoute
import com.ridecomp.core.engine.badges.SecretBadge
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.feature.history.R
import com.ridecomp.ui.component.EventPicture
import com.ridecomp.ui.component.EventPictureKind
import com.ridecomp.ui.component.Medal
import com.ridecomp.ui.component.MedalArt
import com.ridecomp.ui.component.MedalArts
import com.ridecomp.ui.theme.MedalColors
import com.ridecomp.ui.theme.MedalPalette
import com.ridecomp.ui.theme.RideCompTheme
import java.text.NumberFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

/**
 * The medal of a badge: grey while the rider does not have it, [closed][isClosed] until they have opened it.
 * Decoration without a [description].
 */
@Composable
internal fun BadgeMedal(
    slot: BadgeSlot,
    modifier: Modifier = Modifier,
    description: String? = null,
    isClosed: Boolean = slot.isUnopened,
) {
    when {
        isClosed -> Medal(MedalArts.Closed, MedalColors.closed(RideCompTheme.colors.isDark), modifier, description)
        slot.group == BadgeGroup.EVENT ->
            EventPicture(slot.key, EventPictureKind.BADGE, modifier.aspectRatio(1f), description, !slot.isEarned)
        slot.group == BadgeGroup.SPOT || slot.group == BadgeGroup.CITY -> CityShield(slot, modifier, description)
        else -> RideMedal(slot, modifier, description)
    }
}

/** A medal this version of the app has the picture of. */
@Composable
private fun RideMedal(slot: BadgeSlot, modifier: Modifier, description: String?) {
    val caption = medalCaption(slot)
    val locale = appLocale()
    val art = remember(slot.group, slot.key, slot.isEarned, caption, locale) { medalArt(slot, caption, locale) }
    Medal(art, medalPalette(slot), modifier, description)
}

/** The word on the medal; empty on a medal without one. */
@Composable
private fun medalCaption(slot: BadgeSlot): String = when (slot.group) {
    BadgeGroup.LONGEST_RIDE -> stringResource(R.string.badge_medal_km)
    BadgeGroup.RIDES -> pluralStringResource(R.plurals.badge_medal_rides, slot.target ?: 0)
    BadgeGroup.STREAK -> stringResource(R.string.badge_medal_weeks)
    BadgeGroup.MONTH -> slot.month?.let { shortMonth(it) }.orEmpty()
    BadgeGroup.BIKE -> stringResource(R.string.badge_medal_bike, wholeNumber(BadgeConfig.BIKE_KM))
    BadgeGroup.PASSPORT -> stringResource(R.string.badge_medal_merauke)
    BadgeGroup.MOMENT, BadgeGroup.SECRET -> slot.special?.captionRes?.let { stringResource(it) }.orEmpty()
    BadgeGroup.ASCENT, BadgeGroup.MISSION, BadgeGroup.STAMP, BadgeGroup.EVENT, BadgeGroup.SPOT, BadgeGroup.CITY -> ""
}

private fun medalArt(slot: BadgeSlot, caption: String, locale: Locale): MedalArt = when (slot.group) {
    BadgeGroup.LONGEST_RIDE, BadgeGroup.RIDES, BadgeGroup.STREAK -> MedalArts.number(slot.key, caption)
    BadgeGroup.ASCENT -> Mountain.of(slot)?.art
    BadgeGroup.MONTH -> MedalArts.month(caption, slot.challenges)
    BadgeGroup.MISSION -> MedalArts.missions(slot.key)
    BadgeGroup.BIKE, BadgeGroup.PASSPORT -> MedalArts.bike(caption)
    BadgeGroup.MOMENT, BadgeGroup.SECRET -> slot.special?.art(caption, locale)
    BadgeGroup.STAMP, BadgeGroup.EVENT, BadgeGroup.SPOT, BadgeGroup.CITY -> null
} ?: MedalArts.Unknown

@Composable
private fun medalPalette(slot: BadgeSlot): MedalPalette = when {
    !slot.isEarned -> MedalColors.locked(RideCompTheme.colors.isDark)
    slot.tier == BadgeTier.BRONZE -> MedalColors.Bronze
    slot.tier == BadgeTier.SILVER -> MedalColors.Silver
    slot.tier == BadgeTier.GOLD -> MedalColors.Gold
    else -> slot.special?.palette ?: MedalColors.Bike
}

/** What the rider calls the badge; [bikeNames] as in the overview. A secret one only has a name once earned. */
@Composable
internal fun badgeName(slot: BadgeSlot, bikeNames: Map<String, String> = emptyMap()): String = when (slot.group) {
    BadgeGroup.LONGEST_RIDE -> stringResource(R.string.badge_name_km, slot.key)
    BadgeGroup.ASCENT -> Mountain.of(slot)?.let { stringResource(it.nameRes) }.orEmpty()
    BadgeGroup.RIDES, BadgeGroup.MISSION -> countBadgeName(slot)
    BadgeGroup.STREAK -> stringResource(R.string.badge_name_weeks, slot.key)
    BadgeGroup.MONTH -> slot.month?.let { monthAndYear(it) }.orEmpty()
    BadgeGroup.BIKE -> bikeBadgeName(slot, bikeNames)
    BadgeGroup.MOMENT, BadgeGroup.SECRET -> slot.special?.let { stringResource(it.nameRes) }.orEmpty()
    BadgeGroup.STAMP ->
        stringResource(R.string.badge_name_stamp, slot.city?.name.orEmpty())
    BadgeGroup.PASSPORT -> stringResource(R.string.badge_name_passport)
    BadgeGroup.EVENT, BadgeGroup.SPOT, BadgeGroup.CITY -> siteBadgeName(slot)
}

/** For a number of rides or of missions. */
@Composable
private fun countBadgeName(slot: BadgeSlot): String = if (slot.group == BadgeGroup.RIDES) {
    firstOrMany(slot, R.string.badge_name_first_ride, R.string.badge_name_rides)
} else {
    firstOrMany(slot, R.string.badge_name_first_mission, R.string.badge_name_missions)
}

/** From a list of the project's site. */
@Composable
private fun siteBadgeName(slot: BadgeSlot): String =
    if (slot.group == BadgeGroup.EVENT) eventBadgeName(slot) else cityBadgeName(slot)

/** That of the bike, as long as the rider has it. */
@Composable
private fun bikeBadgeName(slot: BadgeSlot, bikeNames: Map<String, String>): String =
    bikeNames[slot.key]?.ifBlank { stringResource(R.string.badge_name_my_bike) }
        ?: stringResource(R.string.badge_name_bike, wholeNumber(BadgeConfig.BIKE_KM))

/** "Perak", under the name; null for a badge with colours of its own. */
@Composable
internal fun tierName(slot: BadgeSlot): String? = when (slot.tier) {
    BadgeTier.BRONZE -> R.string.badge_tier_bronze
    BadgeTier.SILVER -> R.string.badge_tier_silver
    BadgeTier.GOLD -> R.string.badge_tier_gold
    null -> null
}?.let { stringResource(it) }

/** What goes with a deleted ride: "Desember 2026 (3 dari 3)", as the month may stay with fewer challenges. */
@Composable
internal fun lostBadgeName(slot: BadgeSlot): String = if (slot.group == BadgeGroup.MONTH) {
    stringResource(R.string.badge_lost_month, badgeName(slot), outOf(slot.challenges, MONTH_CHALLENGES))
} else {
    badgeName(slot)
}

/** What it takes, or took. */
@Composable
internal fun badgeText(slot: BadgeSlot): String = when (slot.group) {
    BadgeGroup.LONGEST_RIDE -> stringResource(R.string.badge_text_longest, slot.key)
    BadgeGroup.ASCENT -> stringResource(R.string.badge_text_ascent, badgeName(slot), wholeNumber(slot.target ?: 0))
    BadgeGroup.RIDES, BadgeGroup.MISSION -> countBadgeText(slot)
    BadgeGroup.STREAK -> stringResource(R.string.badge_text_streak, slot.key)
    BadgeGroup.MONTH -> stringResource(R.string.badge_text_month, slot.challenges, badgeName(slot))
    BadgeGroup.BIKE -> stringResource(R.string.badge_text_bike, wholeNumber(BadgeConfig.BIKE_KM))
    BadgeGroup.MOMENT, BadgeGroup.SECRET -> slot.special?.let { stringResource(it.textRes) }.orEmpty()
    BadgeGroup.PASSPORT -> stringResource(R.string.badge_text_passport, wholeNumber(PassportRoute.cities.last().km))
    BadgeGroup.STAMP -> stringResource(R.string.badge_text_stamp, wholeNumber(slot.city?.km ?: 0))
    BadgeGroup.EVENT, BadgeGroup.SPOT, BadgeGroup.CITY -> siteBadgeText(slot)
}

@Composable
private fun countBadgeText(slot: BadgeSlot): String = if (slot.group == BadgeGroup.RIDES) {
    firstOrMany(slot, R.string.badge_text_first_ride, R.string.badge_text_rides)
} else {
    firstOrMany(slot, R.string.badge_text_first_mission, R.string.badge_text_missions)
}

@Composable
private fun siteBadgeText(slot: BadgeSlot): String =
    if (slot.group == BadgeGroup.EVENT) eventBadgeText(slot) else cityBadgeText(slot)

/** The city of a stamp. */
internal val BadgeSlot.city: PassportCity?
    get() = if (group == BadgeGroup.STAMP) PassportRoute.cities.find { it.id == key } else null

/** "52 dari 100 km" towards [slot]; null where there is nothing to count. Never rounded up to the target. */
@Composable
internal fun badgeProgress(shelf: BadgeShelf, slot: BadgeSlot): String? {
    val target = slot.target
    val value = shelf.valueFor(slot)
    if (target == null || value == null) return null
    val done = wholeNumber(floor(value).toInt())
    return when (shelf.group) {
        BadgeGroup.LONGEST_RIDE, BadgeGroup.BIKE -> stringResource(
            R.string.badge_progress_km,
            done,
            wholeNumber(target),
        )
        BadgeGroup.ASCENT -> stringResource(R.string.badge_progress_m, done, wholeNumber(target))
        BadgeGroup.STREAK -> stringResource(R.string.badge_progress_weeks, done, wholeNumber(target))
        BadgeGroup.RIDES, BadgeGroup.MONTH, BadgeGroup.MISSION, BadgeGroup.MOMENT, BadgeGroup.SECRET,
        BadgeGroup.STAMP, BadgeGroup.PASSPORT, BadgeGroup.SPOT, BadgeGroup.CITY,
        -> stringResource(R.string.badge_progress, done, wholeNumber(target))
        BadgeGroup.EVENT -> eventBadgeProgress(slot, done, target)
    }
}

/** Beside the title of a shelf. */
@Composable
internal fun shelfProgress(shelf: BadgeShelf, bikeNames: Map<String, String>): String {
    val earned = shelf.slots.count { it.isEarned }
    val next = shelf.next
    return when {
        // The running month, also once it has all three: a shelf of months is never full.
        shelf.group == BadgeGroup.MONTH -> stringResource(
            R.string.badge_progress_named,
            shelf.slots.last().month?.let { monthName(it) }.orEmpty(),
            outOf((shelf.value ?: 0.0).toInt(), MONTH_CHALLENGES),
        )
        shelf.group == BadgeGroup.SPOT -> cityShelfProgress(shelf)
        // Another event may come.
        shelf.group == BadgeGroup.EVENT && next == null ->
            pluralStringResource(R.plurals.badge_event_count, earned, earned)
        next == null -> stringResource(R.string.badges_complete)
        shelf.group == BadgeGroup.EVENT -> stringResource(
            R.string.badge_progress_named,
            next.event?.event?.texts?.name?.here().orEmpty(),
            badgeProgress(shelf, next).orEmpty(),
        )
        shelf.group == BadgeGroup.SECRET && earned == 0 -> stringResource(R.string.badge_secret_none)
        shelf.group == BadgeGroup.BIKE -> stringResource(
            R.string.badge_progress_named,
            badgeName(next, bikeNames),
            badgeProgress(shelf, next).orEmpty(),
        )
        else -> badgeProgress(shelf, next) ?: outOf(earned, shelf.slots.size)
    }
}

/** "Semarang: 3 dari 8", also with all of them; the number of badges alone without the list of cities. */
@Composable
private fun cityShelfProgress(shelf: BadgeShelf): String {
    val place = shelf.slots.first().place
        ?: return pluralStringResource(R.plurals.badge_event_count, shelf.slots.size, shelf.slots.size)
    return stringResource(R.string.badge_progress_named, place.city.name, outOf(place.earned, place.total))
}

@Composable
private fun outOf(count: Int, total: Int): String =
    stringResource(R.string.badge_progress, wholeNumber(count), wholeNumber(total))

@StringRes
internal fun BadgeGroup.titleRes(): Int = when (this) {
    BadgeGroup.LONGEST_RIDE -> R.string.badge_group_longest
    BadgeGroup.ASCENT -> R.string.badge_group_ascent
    BadgeGroup.RIDES -> R.string.badge_group_rides
    BadgeGroup.STREAK -> R.string.badge_group_streak
    BadgeGroup.MONTH -> R.string.badge_group_month
    BadgeGroup.MISSION -> R.string.badge_group_mission
    BadgeGroup.MOMENT -> R.string.badge_group_moment
    BadgeGroup.BIKE -> R.string.badge_group_bike
    BadgeGroup.SECRET -> R.string.badge_group_secret
    BadgeGroup.STAMP, BadgeGroup.PASSPORT -> R.string.passport_title
    BadgeGroup.EVENT -> R.string.badge_group_event
    BadgeGroup.SPOT, BadgeGroup.CITY -> R.string.badge_group_city
}

/** In the order of [BadgeConfig.TOTAL_ASCENT_M]. */
internal enum class Mountain(@param:StringRes val nameRes: Int, val art: MedalArt) {
    MONAS(R.string.badge_name_monas, MedalArts.Monas),
    BROMO(R.string.badge_name_bromo, MedalArts.Bromo),
    SEMERU(R.string.badge_name_semeru, MedalArts.Semeru),
    PUNCAK_JAYA(R.string.badge_name_puncak_jaya, MedalArts.PuncakJaya),
    EVEREST(R.string.badge_name_everest, MedalArts.Everest),
    ;

    companion object {
        fun of(slot: BadgeSlot): Mountain? = entries.getOrNull(BadgeConfig.TOTAL_ASCENT_M.indexOf(slot.target))
    }
}

@Composable
private fun firstOrMany(slot: BadgeSlot, @StringRes firstRes: Int, @StringRes manyRes: Int): String =
    if (slot.target == 1) stringResource(firstRes) else stringResource(manyRes, slot.key)

/** A badge with a look of its own: the moments and the secrets. */
private class Special(
    @param:StringRes val nameRes: Int,
    @param:StringRes val textRes: Int,
    val palette: MedalPalette,
    @param:StringRes val captionRes: Int? = null,
    val art: (caption: String, locale: Locale) -> MedalArt,
)

/** Null for the other groups; a secret one says nothing until the rider has it. */
private val BadgeSlot.special: Special?
    get() = when (group) {
        BadgeGroup.MOMENT -> MomentBadge.entries.find { it.key == key }?.special()
        BadgeGroup.SECRET -> SecretBadge.entries.find { it.key == key && isEarned }?.special() ?: StillSecret
        BadgeGroup.LONGEST_RIDE, BadgeGroup.ASCENT, BadgeGroup.RIDES, BadgeGroup.STREAK, BadgeGroup.MONTH,
        BadgeGroup.MISSION, BadgeGroup.BIKE, BadgeGroup.STAMP, BadgeGroup.PASSPORT, BadgeGroup.EVENT,
        BadgeGroup.SPOT, BadgeGroup.CITY,
        -> null
    }

private val StillSecret = Special(
    R.string.badge_name_secret,
    R.string.badge_text_secret,
    MedalColors.Secret,
) { _, _ -> MedalArts.Unknown }

private fun MomentBadge.special(): Special = when (this) {
    MomentBadge.DAWN -> Special(
        R.string.badge_name_dawn,
        R.string.badge_text_dawn,
        MedalColors.Dawn,
    ) { _, _ -> MedalArts.Dawn }
    MomentBadge.NIGHT -> Special(
        R.string.badge_name_night,
        R.string.badge_text_night,
        MedalColors.Night,
    ) { _, _ -> MedalArts.Night }
    MomentBadge.NEW_YEAR -> Special(
        R.string.badge_name_new_year,
        R.string.badge_text_new_year,
        MedalColors.Year,
        R.string.badge_medal_january,
    ) { caption, _ -> MedalArts.newYear(caption) }
    MomentBadge.ONE_YEAR -> Special(
        R.string.badge_name_one_year,
        R.string.badge_text_one_year,
        MedalColors.Year,
        R.string.badge_medal_days,
    ) { caption, _ -> MedalArts.year(caption) }
}

private fun SecretBadge.special(): Special = when (this) {
    SecretBadge.MARATHON -> Special(
        R.string.badge_name_marathon,
        R.string.badge_text_marathon,
        MedalColors.Secret,
        R.string.badge_medal_marathon,
    ) { caption, _ -> MedalArts.caption(MARATHON_KM, caption) }
    SecretBadge.THREE_RIDES -> Special(
        R.string.badge_name_three_rides,
        R.string.badge_text_three_rides,
        MedalColors.Secret,
        R.string.badge_medal_one_day,
    ) { caption, _ -> MedalArts.caption(THREE_TIMES, caption) }
    SecretBadge.TWIN -> Special(
        R.string.badge_name_twin,
        R.string.badge_text_twin,
        MedalColors.Secret,
        R.string.badge_medal_twin,
    ) { caption, locale -> MedalArts.caption(String.format(locale, ONE_DECIMAL, TWIN_KM), caption) }
}

@Composable
private fun eventBadgeName(slot: BadgeSlot): String =
    (slot.earned?.title ?: slot.event?.event?.texts?.badge)?.here().orEmpty()

/** The event itself only says something while it goes on. */
@Composable
private fun eventBadgeText(slot: BadgeSlot): String =
    slot.event?.event?.texts?.description?.here() ?: stringResource(R.string.badge_text_event)

@Composable
private fun eventBadgeProgress(slot: BadgeSlot, done: String, target: Int): String {
    val of = wholeNumber(target)
    return when (slot.event?.event?.challenge?.kind) {
        ChallengeKind.TOTAL_KM -> stringResource(R.string.badge_progress_km, done, of)
        ChallengeKind.LONGEST_KM -> stringResource(R.string.almost_longest, done, of)
        ChallengeKind.RIDES, null -> pluralStringResource(R.plurals.badge_progress_rides, target, done, of)
    }
}

@Composable
internal fun EventText.here(): String = inLanguage(appLocale().language)

@Composable
internal fun appLocale(): Locale = LocalConfiguration.current.locales[0]

/** "1.682" in the rider's language. */
@Composable
internal fun wholeNumber(value: Int): String = NumberFormat.getIntegerInstance(appLocale()).format(value)

@Composable
internal fun monthName(month: YearMonth): String = month.month.getDisplayName(TextStyle.FULL_STANDALONE, appLocale())

@Composable
private fun monthAndYear(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern(MONTH_AND_YEAR, appLocale()))

/** "JAN" on the calendar page. */
@Composable
private fun shortMonth(month: YearMonth): String =
    month.month.getDisplayName(TextStyle.SHORT, appLocale()).take(SHORT_MONTH_LETTERS).uppercase(appLocale())

private const val MONTH_AND_YEAR = "LLLL yyyy"
private const val SHORT_MONTH_LETTERS = 3
private const val MONTH_CHALLENGES = 3
private const val MARATHON_KM = "42"
private const val THREE_TIMES = "3×"
private const val TWIN_KM = 22.2
private const val ONE_DECIMAL = "%.1f"
