package com.ridecomp.feature.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.core.engine.badges.EarnedBadge
import com.ridecomp.core.engine.badges.PassportCity
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.feature.history.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.Stamp
import com.ridecomp.ui.component.StampShape
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.OutfitFont
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Width of a card in its own dp, whatever the phone: 1080 px at [BADGE_CARD_DENSITY]. */
internal const val BADGE_CARD_WIDTH_DP = 360
internal const val BADGE_CARD_DENSITY = 3f

/** Sizes in the card's own dp (mockup 04, story; the square keeps the same look lower). */
internal class CardSizes(
    val top: Dp,
    val picture: Dp,
    val name: TextUnit,
    val nameLines: Int,
    val text: TextUnit,
    val bottom: Dp,
)

private val StorySizes =
    CardSizes(top = 108.dp, picture = 248.dp, name = 52.sp, nameLines = 2, text = 17.sp, bottom = 34.dp)
private val SquareSizes =
    CardSizes(top = 26.dp, picture = 172.dp, name = 34.sp, nameLines = 1, text = 14.sp, bottom = 18.dp)

internal class CardInk(val name: Color, val text: Color, val note: Color)

private val MedalInks = CardInk(name = Color.White, text = Color(0xFFB9C4CE), note = Color(0xFF8D99A5))
private val PaperInks = CardInk(name = Color(0xFF2A1D12), text = Color(0xFF6A563F), note = Color(0xFF6A563F))
private val CardNight = Color(0xFF15181C)
private val CardRing = Color(0xFF20252B)
private val CardPaper = Color(0xFFF1E9D8)
private val CardLand = Color(0xFFDDD0B6)
private val CardStampInk = Color(0xFFB3361E)

/**
 * The picture that is shared: a medal on its chainrings, a stamp on the map, or the shield of a place in its colours.
 * The same in both app themes.
 */
@Composable
internal fun BadgeShareCard(slot: BadgeSlot, format: ShareFormat, bikeNames: Map<String, String>) {
    val sizes = when (format) {
        ShareFormat.STORY -> StorySizes
        ShareFormat.SQUARE -> SquareSizes
    }
    val city = slot.city
    val place = slot.place
    when {
        city != null -> StampCard(city, sizes)
        place != null -> PlaceCard(slot, place, sizes)
        else -> MedalCard(slot, sizes, bikeNames)
    }
}

@Composable
private fun MedalCard(slot: BadgeSlot, sizes: CardSizes, bikeNames: Map<String, String>) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(CardNight)
            .drawBehind {
                val radius = sizes.picture.toPx() / 2
                val center = Offset(size.width / 2, sizes.top.toPx() + radius)
                RING_SHARES.forEach { drawCircle(CardRing, radius * it, center, style = Stroke(RING_WIDTH.toPx())) }
            }
            .padding(top = sizes.top, bottom = sizes.bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BadgeMedal(slot, Modifier.size(sizes.picture), isClosed = false)
        CardWords(
            name = badgeName(slot, bikeNames),
            text = badgeText(slot),
            sizes = sizes,
            ink = MedalInks,
        ) { CardNote(slot.earned?.let { longDate(it) }.orEmpty(), sizes, MedalInks) }
    }
}

@Composable
private fun StampCard(city: PassportCity, sizes: CardSizes) {
    Box(modifier = Modifier.fillMaxSize().clipToBounds().background(CardPaper)) {
        Icon(
            painter = painterResource(R.drawable.map_indonesia),
            contentDescription = null,
            tint = CardLand,
            modifier = Modifier
                .offset(y = sizes.top + sizes.picture * MAP_TOP_SHARE)
                .fillMaxWidth()
                .aspectRatio(MapFrame.WIDTH / MapFrame.HEIGHT),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(top = sizes.top, bottom = sizes.bottom),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val km = wholeNumber(city.km)
            Stamp(
                city = city.shortName,
                distance = stringResource(R.string.passport_stamp_km, km),
                shape = StampShape.CIRCLE,
                color = CardStampInk,
                description = stringResource(R.string.passport_stamp_earned, city.name, km),
                modifier = Modifier.size(sizes.picture),
                turnDeg = STAMP_TURN_DEG,
            )
            CardWords(
                name = stringResource(R.string.badge_card_stamp, city.name),
                text = stringResource(R.string.badge_text_stamp, km),
                sizes = sizes,
                ink = PaperInks,
            ) { CardNote(stringResource(R.string.passport_title), sizes, PaperInks) }
        }
    }
}

/** Name, text and what comes [below] them in the room between the picture and the RideComp mark. */
@Composable
internal fun ColumnScope.CardWords(
    name: String,
    text: String,
    sizes: CardSizes,
    ink: CardInk,
    below: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = CARD_MARGIN),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = name,
            color = ink.name,
            style = cardStyle(sizes.name, FontWeight.ExtraBold).copy(lineHeight = NAME_LINE_HEIGHT),
            textAlign = TextAlign.Center,
            // A single word is never cut in two.
            maxLines = name.split(' ').size.coerceAtMost(sizes.nameLines),
            autoSize = TextAutoSize.StepBased(minFontSize = NAME_MIN, maxFontSize = sizes.name),
        )
        Text(
            text = text,
            color = ink.text,
            style = cardStyle(sizes.text, FontWeight.Medium),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = WORD_GAP),
        )
        below()
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MARK_GAP)) {
        Icon(
            painter = painterResource(UiR.drawable.ic_ridecomp_mark),
            contentDescription = null,
            tint = ink.name,
            modifier = Modifier.size(MARK_SIZE),
        )
        Text(
            text = stringResource(R.string.badge_card_app),
            color = ink.name,
            style = cardStyle(MARK_TEXT, FontWeight.SemiBold),
        )
    }
}

/** A date or the like, the quietest line of a card. */
@Composable
internal fun CardNote(text: String, sizes: CardSizes, ink: CardInk) {
    Text(
        text = text,
        color = ink.note,
        style = cardStyle(sizes.text * NOTE_SHARE, FontWeight.Medium),
        modifier = Modifier.padding(top = WORD_GAP * 2),
    )
}

internal fun cardStyle(size: TextUnit, weight: FontWeight) =
    TextStyle(fontFamily = OutfitFont, fontSize = size, fontWeight = weight)

/** "11 Februari 2027". */
@Composable
internal fun longDate(badge: EarnedBadge): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(appLocale())
        .format(Instant.ofEpochMilli(badge.earnedAtMs).atZone(ZoneId.systemDefault()))

/** Of the medal's radius. */
private val RING_SHARES = listOf(1.42f, 1.73f, 2.03f, 2.34f)
private val RING_WIDTH = 10.dp
private const val MAP_TOP_SHARE = 0.67f
private const val STAMP_TURN_DEG = -8f
private val CARD_MARGIN = 18.dp
private val NAME_MIN = 20.sp
private val NAME_LINE_HEIGHT = 1.05.em
private val WORD_GAP = 8.dp
private const val NOTE_SHARE = 0.88f
private val MARK_GAP = 6.dp
private val MARK_SIZE = 22.dp
private val MARK_TEXT = 16.sp

@ThemePreviews
@Composable
private fun BadgeShareCardPreview() {
    RideCompPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(CARD_MARGIN)) {
            val semeru = BadgeSlot(BadgeGroup.ASCENT, "3676", EarnedBadge("ascent:3676", 0, null, null))
            BadgeCardPreview(semeru, ShareFormat.STORY, emptyMap(), Modifier.size(180.dp, 320.dp))
            val gombel = previewBadges().earned.first { it.group == BadgeGroup.SPOT }
            BadgeCardPreview(gombel, ShareFormat.STORY, emptyMap(), Modifier.size(180.dp, 320.dp))
            BadgeCardPreview(
                BadgeSlot(BadgeGroup.STAMP, "medan"),
                ShareFormat.SQUARE,
                emptyMap(),
                Modifier.size(180.dp),
            )
        }
    }
}
