package com.ridecomp.ui.map

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ridecomp.ui.theme.RideCompTheme

/** Kinds of places a map names (T27.7), most important first. [icon] is a picture of [MapLabelIcons]. */
enum class PlaceKind(internal val icon: String) {
    BIKE("bike"),
    REPAIR("repair"),
    SHOP("shop"),
    WORSHIP("worship_muslim"),
    FUEL("fuel"),
    HEALTH("health"),
    CAR_REPAIR("car_repair"),
    FOOD("food"),
    SCHOOL("school"),
    LODGING("lodging"),
    MONEY("money"),
    PARK("park"),

    /** Stations and police, which the map draws like [OTHER]. */
    PUBLIC("other"),
    OTHER("other"),
}

/** What a map names at [level], from the tiers of the map style itself. */
fun placeKinds(level: MapLabelLevel): List<PlaceKind> = MapLabelStyle.kinds(level)

/** The picture the map shows for [kind]. */
@Composable
fun PlaceKindIcon(kind: PlaceKind, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors.map.placeIcons
    val density = LocalDensity.current
    val picture = remember(kind, colors, density) { MapLabelIcons.draw(kind.icon, colors, density).asImageBitmap() }
    Image(picture, contentDescription = null, modifier = modifier.size(MapLabelIcons.SIZE_DP.dp))
}
