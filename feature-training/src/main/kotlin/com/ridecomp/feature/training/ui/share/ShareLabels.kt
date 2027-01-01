package com.ridecomp.feature.training.ui.share

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.engine.events.ChallengeKind
import com.ridecomp.core.engine.events.ShareEvent
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareColors
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.ShareFont
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.GalleryCard

@Suppress("CyclomaticComplexMethod") // One name per design, exhaustive so none is missed.
@StringRes
internal fun ShareDesign.labelRes(): Int = when (this) {
    ShareDesign.EVENT_ROUTE, ShareDesign.EVENT_NUMBERS, ShareDesign.EVENT_RESULT -> eventLabelRes()
    ShareDesign.TRACK_LINE -> R.string.share_design_track_line
    ShareDesign.PEAKS -> R.string.share_design_peaks
    ShareDesign.RACE_NUMBER -> R.string.share_design_race_number
    ShareDesign.TRAVEL_CARD -> R.string.share_design_travel_card
    ShareDesign.SPEED_COLORS -> R.string.share_design_speed_colors
    ShareDesign.CHART_CARD -> R.string.share_design_chart_card
    ShareDesign.SPLIT_BOARD -> R.string.share_design_split_board
    ShareDesign.RECORD -> R.string.share_design_record
    ShareDesign.GLASS_PHOTO -> R.string.share_design_glass_photo
    ShareDesign.GLASS_ROUTE -> R.string.share_design_glass_route
    ShareDesign.GLASS_TILES -> R.string.share_design_glass_tiles
    ShareDesign.GLASS_CHART -> R.string.share_design_glass_chart
    ShareDesign.ROUTE_STICKER -> R.string.share_design_route_sticker
    ShareDesign.LABELS -> R.string.share_design_labels
    ShareDesign.HILL -> R.string.share_design_hill
    ShareDesign.CHART_STICKER -> R.string.share_design_chart_sticker
    ShareDesign.STICKER -> R.string.share_design_sticker
    ShareDesign.DATE_TICKET -> R.string.share_design_date_ticket
    ShareDesign.ROUTE_SIDE_STATS -> R.string.share_design_route_side_stats
    ShareDesign.SIDE_STATS -> R.string.share_design_side_stats
    ShareDesign.ROUTE_DOTTED_LIST -> R.string.share_design_route_dotted_list
    ShareDesign.DOTTED_LIST -> R.string.share_design_dotted_list
    ShareDesign.CENTER_STACK -> R.string.share_design_center_stack
    ShareDesign.ROUTE_UNDER_STACK -> R.string.share_design_route_under_stack
    ShareDesign.PILLS -> R.string.share_design_pills
    ShareDesign.STAT_ROW -> R.string.share_design_stat_row
    ShareDesign.ROUTE_BESIDE_STATS -> R.string.share_design_route_beside_stats
    ShareDesign.STAT_GRID -> R.string.share_design_stat_grid
    ShareDesign.ROUTE_OVER_ROW -> R.string.share_design_route_over_row
    ShareDesign.BIG_STATS -> R.string.share_design_big_stats
    ShareDesign.ROUTE_LOGO -> R.string.share_design_route_logo
    ShareDesign.STATS_SMALL_ROUTE -> R.string.share_design_stats_small_route
    ShareDesign.PHOTO_FRAME -> R.string.share_design_photo_frame
    ShareDesign.PHOTO_CHART -> R.string.share_design_photo_chart
    ShareDesign.MAP_LIGHT -> R.string.share_design_map_light
    ShareDesign.MAP_DARK -> R.string.share_design_map_dark
}

/** With a place for the name of the event. */
private fun ShareDesign.eventLabelRes(): Int = when (this) {
    ShareDesign.EVENT_ROUTE -> R.string.share_design_event_route
    ShareDesign.EVENT_NUMBERS -> R.string.share_design_event_numbers
    else -> R.string.share_design_event_result
}

/** "Ramadan angka"; only the event designs say whose they are. */
@Composable
internal fun CardSource.nameOf(card: GalleryCard): String = stringResource(
    card.design.labelRes(),
    state.eventOf(card)?.event?.texts?.name?.inLanguage(facts.language).orEmpty(),
)

/** What opens the result of an event: "3 ride lagi". */
@Composable
internal fun ShareEvent.leftText(): String = when (event.challenge.kind) {
    ChallengeKind.RIDES -> pluralStringResource(R.plurals.share_event_rides_left, left, left)
    ChallengeKind.TOTAL_KM -> stringResource(R.string.share_event_km_left, left)
    ChallengeKind.LONGEST_KM -> stringResource(R.string.share_event_longest, event.challenge.target)
}

/** Null = every category. */
@StringRes
internal fun ShareCategory?.labelRes(): Int = when (this) {
    null -> R.string.share_category_all
    ShareCategory.EVENT -> R.string.share_category_event
    ShareCategory.CARD -> R.string.share_category_card
    ShareCategory.GLASS -> R.string.share_category_glass
    ShareCategory.TRANSPARENT -> R.string.share_category_transparent
    ShareCategory.PHOTO -> R.string.share_category_photo
    ShareCategory.MAP -> R.string.share_category_map
}

@StringRes
internal fun ShareFormat.labelRes(): Int = when (this) {
    ShareFormat.STORY -> R.string.share_format_story
    ShareFormat.SQUARE -> R.string.share_format_square
}

/** Name of a ready-made pair of colours. */
@StringRes
internal fun ShareColors.labelRes(): Int = when (this) {
    ShareColors.NAVY -> R.string.share_color_navy
    ShareColors.GRAPHITE -> R.string.share_color_graphite
    ShareColors.FOREST -> R.string.share_color_forest
    ShareColors.MAROON -> R.string.share_color_maroon
    ShareColors.STEEL -> R.string.share_color_steel
    else -> R.string.share_color_paper
}

@StringRes
internal fun ShareElement.labelRes(design: ShareDesign): Int = when (this) {
    ShareElement.TITLE -> R.string.share_element_title
    ShareElement.DATE -> design.dateLabelRes()
    ShareElement.HERO -> if (design.isDistanceHero) R.string.share_stat_distance else R.string.share_element_hero
    ShareElement.ROUTE -> R.string.share_element_route
    ShareElement.CHART -> R.string.share_element_chart
    ShareElement.MEDAL -> R.string.share_element_medal
    ShareElement.STATS -> R.string.share_element_stats
    ShareElement.STAT_1 -> R.string.share_element_stat_1
    ShareElement.STAT_2 -> R.string.share_element_stat_2
    ShareElement.STAT_3 -> R.string.share_element_stat_3
    ShareElement.PANEL -> R.string.share_element_panel
    ShareElement.LOGO -> R.string.share_element_logo
}

/** An event may have a sentence of its own there. */
private fun ShareDesign.dateLabelRes(): Int =
    if (category == ShareCategory.EVENT) R.string.share_element_small_text else R.string.share_element_date

@StringRes
internal fun ShareFont.labelRes(): Int = when (this) {
    ShareFont.OUTFIT -> R.string.share_font_outfit
    ShareFont.CONDENSED -> R.string.share_font_condensed
    ShareFont.SERIF -> R.string.share_font_serif
    ShareFont.MONO -> R.string.share_font_mono
}
