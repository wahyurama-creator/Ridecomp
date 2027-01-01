package com.ridecomp.feature.history.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ridecomp.core.config.Units.METERS_PER_KM
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.cities.CityPlace
import com.ridecomp.core.engine.cities.EmblemColor
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.feature.history.R
import com.ridecomp.ui.theme.ShieldColors

/** The badge of a place or a whole city before hills in its own colour (T39.10b, mockup 07). */
@Composable
internal fun PlaceCard(slot: BadgeSlot, place: CityPlace, sizes: CardSizes) {
    val colors = place.spot?.emblem?.colors
    val whole = ShieldColors.WholeCity.picture
    val ground = colors?.get(EmblemColor.GROUND)?.let(::Color) ?: whole.ring
    val light = (colors?.get(EmblemColor.LIGHT)?.let(::Color) ?: whole.highlight)
        // The colours come from the site: the words must be readable with any of them.
        .takeIf { it.luminance() > MIN_WORD_LUMINANCE } ?: Color.White
    val ink = CardInk(name = Color.White, text = light, note = light)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(ground.at(SKY_VALUE))
            .drawBehind {
                drawHill(FarHill, ground.at(FAR_VALUE))
                drawHill(NearHill, ground.at(NEAR_VALUE))
            }
            .padding(top = sizes.top * PLACE_TOP_SHARE, bottom = sizes.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BadgeMedal(slot, Modifier.size(sizes.picture), isClosed = false)
        val climb = slot.climb
        CardWords(
            name = badgeName(slot),
            text = if (place.spot == null) badgeText(slot) else place.city.name,
            sizes = sizes,
            ink = ink,
        ) {
            if (climb == null) {
                CardNote(slot.earned?.let { longDate(it) }.orEmpty(), sizes, ink)
            } else {
                ClimbNumbers(climb, sizes, ink)
            }
        }
    }
}

@Composable
private fun ClimbNumbers(climb: SpotGoal.Climb, sizes: CardSizes, ink: CardInk) {
    val km = stringResource(R.string.badge_card_length_km, oneDecimal(climb.lengthM / METERS_PER_KM))
    val grade = stringResource(R.string.badge_card_grade_percent, oneDecimal(climb.gradePercent))
    Row(
        modifier = Modifier.padding(top = sizes.top * NUMBERS_TOP_SHARE),
        horizontalArrangement = Arrangement.spacedBy(NUMBERS_GAP),
    ) {
        listOf(km to R.string.badge_card_length, grade to R.string.badge_card_grade).forEach { (value, nameRes) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, color = ink.name, style = cardStyle(sizes.text * NUMBER_SHARE, FontWeight.Bold))
                Text(
                    stringResource(nameRes),
                    color = ink.note,
                    style = cardStyle(sizes.text * NUMBER_NAME_SHARE, FontWeight.Medium),
                )
            }
        }
    }
}

/** The same colour as dark as the words on it need. */
private fun Color.at(value: Float): Color {
    val hsv = FloatArray(HSV_PARTS)
    AndroidColor.colorToHSV(toArgb(), hsv)
    return Color.hsv(hsv[0], hsv[1], value)
}

/** From edge to edge; [hill] are its heights at the left side, its top and the right side. */
private fun DrawScope.drawHill(hill: Hill, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, size.height * hill.left)
        lineTo(size.width * hill.topAt, size.height * hill.top)
        lineTo(size.width, size.height * hill.right)
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

/** Shares of the card, from its top and its left side. */
private class Hill(val left: Float, val topAt: Float, val top: Float, val right: Float)

private val FarHill = Hill(left = 0.734f, topAt = 0.694f, top = 0.39f, right = 0.469f)
private val NearHill = Hill(left = 0.875f, topAt = 0.833f, top = 0.581f, right = 0.619f)

private const val SKY_VALUE = 0.23f
private const val FAR_VALUE = 0.35f
private const val NEAR_VALUE = 0.43f
private const val HSV_PARTS = 3
private const val MIN_WORD_LUMINANCE = 0.5f

/** The shield stands higher than a medal, which has its rings around it. */
private const val PLACE_TOP_SHARE = 0.65f

/** Little room on the square card, more on the story. */
private const val NUMBERS_TOP_SHARE = 0.22f
private val NUMBERS_GAP = 56.dp
private const val NUMBER_SHARE = 1.35f
private const val NUMBER_NAME_SHARE = 0.76f
