@file:Suppress("MagicNumber") // RULE-EXCEPTION (KT-06, D-303): sizes of the approved mockup, in card units.

package com.ridecomp.feature.training.ui.share

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.get
import com.ridecomp.core.engine.events.ShareEvent
import com.ridecomp.core.engine.share.ShareColors
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.model.RideTotals
import kotlin.math.abs
import kotlin.math.roundToInt

/** The three event designs (T39.6b): the event's own picture, colours and words around the ride. */

/** An event as its cards show it; the pictures are null while they are read. */
@Immutable
internal data class CardEvent(
    val shared: ShareEvent,
    val language: String,
    /** As large as the card. */
    val picture: ImageBitmap?,
    val medal: ImageBitmap?,
) {
    private val style = shared.event.style

    /** The middle is kept plain for the text, so its colour stands for the whole picture. */
    val background: Color = picture?.asAndroidBitmap()?.let { Color(it[it.width / 2, it.height / 2]) }
        ?: Color(ShareColors.NAVY.background)
    val titleColor: Color = Color(style.titleColor)
    val hashtag: String = style.hashtag
    val isLoading: Boolean get() = picture == null || medal == null

    val title: String = shared.event.texts.cardTitle.inLanguage(language)
    val subtitle: String? = shared.event.texts.cardSubtitle?.inLanguage(language)
    val badge: String = shared.event.texts.badge.inLanguage(language)

    fun colors(): CardColors {
        val own = ShareColors(background.toArgb(), style.accentColor)
        return CardColors(
            background = background,
            ink = Color(own.ink),
            soft = Color(style.mutedColor),
            line = Color(style.accentColor),
            fill = Color(own.fill),
        )
    }
}

internal fun CardBuilder.eventRoute() = event { event ->
    eventHead(event)
    if (isSquare) {
        put(ShareElement.ROUTE, 224f, 86f, route(112f, 106f, 4.5f))
    } else {
        put(ShareElement.ROUTE, LEFT, 192f, route(CONTENT, 152f, 5f))
    }
    put(ShareElement.HERO, by(26f, 22f), by(348f, 113f), hero(by(74f, 66f), by(CONTENT, 196f)))
    eventStats(by(432f, 200f))
}

internal fun CardBuilder.eventNumbers() = event { event ->
    eventHead(event)
    if (isSquare) {
        put(ShareElement.HERO, 22f, 94f, hero(94f, 314f))
    } else {
        val unit = text(facts.word(facts.longUnitRes), 24f, colors.soft, 500)
        put(ShareElement.HERO, 25f, 203f, column(listOf(hero(112f, CONTENT, unit = ""), unit), gap = -4f))
    }
    eventStats(by(363f, 200f))
}

/** The medal and what the rides of the event add up to. */
internal fun CardBuilder.eventResult() = event { event ->
    val title = headline(event.badge, by(34f, 24f), event.titleColor, CENTER)
    val titleY = by(324f, 162f) - title.height
    put(ShareElement.TITLE, (CARD_WIDTH - title.width) / 2, titleY, title)
    // A title on two lines takes its room from the medal.
    val medalY = by(92f, 16f)
    val medal = (titleY - medalY - 10f).coerceAtMost(by(180f, 112f))
    put(ShareElement.MEDAL, (CARD_WIDTH - medal) / 2, medalY, picture(event.medal, medal))
    event.shared.doneAtMs?.let { doneAtMs ->
        val done = text(facts.doneOn(doneAtMs), by(16f, 12f), colors.soft, 500)
        put(ShareElement.DATE, (CARD_WIDTH - done.width) / 2, by(330f, 168f), done)
    }
    put(ShareElement.STATS, LEFT, by(382f, 193f), eventTotals(event.shared.totals))
}

private fun CardBuilder.event(content: CardBuilder.(CardEvent) -> Unit) {
    val event = requireNotNull(input.event) { "An event design without its event" }
    val whole = IntSize(CARD_WIDTH.toInt(), height.toInt())
    val hashtag = fitted(text(event.hashtag, by(13f, 12f), colors.line, 600), 200f)
    val edge = by(LEFT, SQUARE_LEFT)
    val foot = height - by(24f, 18f)
    base = { event.picture?.let { drawImage(it, dstSize = whole, filterQuality = FilterQuality.Medium) } }
    backdrop = { draw(hashtag, CARD_WIDTH - edge - hashtag.width, foot - hashtag.height / 2) }
    content(event)
    val logo = logo(by(14f, 13f), event.titleColor)
    put(ShareElement.LOGO, edge - 2, foot - logo.height / 2, logo)
}

/** The event's own title and sentence; without a sentence the day of the ride. */
private fun CardBuilder.eventHead(event: CardEvent) {
    val edge = by(LEFT, SQUARE_LEFT)
    val title = headline(event.title, by(38f, 28f), event.titleColor)
    put(ShareElement.TITLE, edge, by(155f, 58f) - title.height, title)
    val line = fitted(text(event.subtitle ?: facts.dateFull, by(14f, 13f), colors.soft, 500), by(CONTENT, 250f))
    put(ShareElement.DATE, edge, by(161f, 63f), line)
}

/** On one line, or a long one on two smaller ones, never cut off. */
private fun CardBuilder.headline(value: String, size: Float, color: Color, align: Float = START): Piece {
    val width = by(CONTENT, if (align == CENTER) CONTENT else 250f)
    val whole = type.text(value, size, color, 800, tracking = -0.02f)
    val words = value.split(' ')
    if (whole.width <= width * 1.25f || words.size == 1) return fitted(whole, width)
    val lines = (1 until words.size)
        .map { at -> listOf(words.take(at).joinToString(" "), words.drop(at).joinToString(" ")) }
        .minBy { (first, second) -> abs(first.length - second.length) }
    return column(lines.map { fitted(type.text(it, size * 0.7f, color, 800, tracking = -0.02f), width) }, 2f, align)
}

private fun CardBuilder.eventStats(y: Float) =
    put(ShareElement.STATS, by(LEFT, SQUARE_LEFT), y, statsRow(CARD_WIDTH - 2 * by(LEFT, SQUARE_LEFT), by(22f, 20f)))

/** Three sums, each in the middle of a third of the card. */
private fun CardBuilder.eventTotals(totals: RideTotals): Piece {
    val size = by(25f, 20f)
    val third = CONTENT / 3
    val blocks = facts.totals(totals).map { (value, label) ->
        val number = fitted(type.text(value, size, colors.ink, 600, tracking = -0.02f), third - 6)
        column(listOf(number, fitted(text(label, size * 0.52f, colors.soft, 500), third - 6)), 7f, CENTER)
    }
    return Piece(CONTENT, blocks.maxOf { it.height }) {
        blocks.forEachIndexed { i, block -> draw(block, third * i + (third - block.width) / 2, 0f) }
    }
}

private fun picture(image: ImageBitmap?, size: Float): Piece = Piece(size, size) {
    val whole = size.roundToInt()
    image?.let { drawImage(it, dstSize = IntSize(whole, whole), filterQuality = FilterQuality.Medium) }
}

private const val LEFT = 28f
private const val SQUARE_LEFT = 24f
private const val CONTENT = CardBuilder.CONTENT_WIDTH
