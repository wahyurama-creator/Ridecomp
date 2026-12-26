package com.ridecomp.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailRule
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.map.MapLabelLevel
import com.ridecomp.ui.map.PlaceKind
import com.ridecomp.ui.map.placeKinds

@StringRes
internal fun MapDetail.nameRes(): Int = when (this) {
    MapDetail.OFF -> R.string.map_detail_off
    MapDetail.LIGHT -> R.string.map_detail_light
    MapDetail.MEDIUM -> R.string.map_detail_medium
    MapDetail.FULL -> R.string.map_detail_full
}

@StringRes
internal fun MapDetail.hintRes(): Int = when (this) {
    MapDetail.OFF -> R.string.map_detail_off_hint
    MapDetail.LIGHT -> R.string.map_detail_light_hint
    MapDetail.MEDIUM -> R.string.map_detail_medium_hint
    MapDetail.FULL -> R.string.map_detail_full_hint
}

@StringRes
internal fun MapDetail.weightRes(): Int = when (this) {
    MapDetail.OFF -> R.string.map_detail_off_weight
    MapDetail.LIGHT -> R.string.map_detail_light_weight
    MapDetail.MEDIUM, MapDetail.FULL -> R.string.map_detail_heavy_weight
}

/** What the level does to smoothness, battery and memory. */
@Composable
internal fun MapDetail.effectText(): String = when (this) {
    MapDetail.OFF -> stringResource(R.string.map_detail_off_effect)
    MapDetail.LIGHT -> stringResource(R.string.map_detail_light_effect)
    MapDetail.MEDIUM -> stringResource(R.string.map_detail_medium_effect)
    MapDetail.FULL ->
        stringResource(R.string.map_detail_full_effect, stringResource(MapDetail.MEDIUM.nameRes()))
}

/** The phones the level is for, with the memory of [MapDetailRule]. */
@Composable
internal fun MapDetail.fitsText(): String {
    val ramGb = MapDetailRule.minimumRamGb(this)
    return when (this) {
        MapDetail.OFF ->
            stringResource(R.string.map_detail_off_fits, MapDetailRule.minimumRamGb(MapDetail.LIGHT) - 1)
        MapDetail.LIGHT -> stringResource(R.string.map_detail_light_fits, ramGb)
        MapDetail.MEDIUM, MapDetail.FULL -> stringResource(R.string.map_detail_heavy_fits, ramGb)
    }
}

/** What automatic does on this phone, and what battery saver changes about it. */
@Composable
internal fun MapDetailAdvice.automaticText(): String {
    val ramGb = this.ramGb ?: return stringResource(R.string.map_detail_auto_unknown)
    val suitedText = stringResource(R.string.map_detail_auto_ram, ramGb, stringResource(suited.nameRes()))
    val saverRes = if (isPowerSaveOn) R.string.map_detail_auto_saving else R.string.map_detail_auto_saver
    return if (suited == MapDetail.OFF) suitedText else "$suitedText ${stringResource(saverRes)}"
}

/** What the maps name at this level, read from the map style. */
internal fun MapDetail.placeKinds(): List<PlaceKind> = placeKinds(
    when (this) {
        MapDetail.OFF -> MapLabelLevel.OFF
        MapDetail.LIGHT -> MapLabelLevel.LIGHT
        MapDetail.MEDIUM -> MapLabelLevel.MEDIUM
        MapDetail.FULL -> MapLabelLevel.FULL
    },
)

@Suppress("CyclomaticComplexMethod") // One name per kind.
@StringRes
internal fun PlaceKind.nameRes(): Int = when (this) {
    PlaceKind.BIKE -> R.string.place_kind_bike
    PlaceKind.REPAIR -> R.string.place_kind_repair
    PlaceKind.SHOP -> R.string.place_kind_shop
    PlaceKind.WORSHIP -> R.string.place_kind_worship
    PlaceKind.FUEL -> R.string.place_kind_fuel
    PlaceKind.HEALTH -> R.string.place_kind_health
    PlaceKind.CAR_REPAIR -> R.string.place_kind_car_repair
    PlaceKind.FOOD -> R.string.place_kind_food
    PlaceKind.SCHOOL -> R.string.place_kind_school
    PlaceKind.LODGING -> R.string.place_kind_lodging
    PlaceKind.MONEY -> R.string.place_kind_money
    PlaceKind.PARK -> R.string.place_kind_park
    PlaceKind.PUBLIC -> R.string.place_kind_public
    PlaceKind.OTHER -> R.string.place_kind_other
}
