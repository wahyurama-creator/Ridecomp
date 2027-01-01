@file:Suppress("MagicNumber") // RULE-EXCEPTION (KT-06, D-303): sizes of the approved mockup, in card units.

package com.ridecomp.feature.training.ui.share

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareColors
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.feature.training.R
import kotlin.math.roundToInt

/** Collects the parts of one card; the designs are extension functions on it. */
internal class CardBuilder(val input: CardInput, measurer: TextMeasurer) {
    val facts: CardFacts = input.facts
    val isSquare: Boolean = input.style.format == ShareFormat.SQUARE
    val height: Float = CARD_WIDTH * input.style.format.heightPx / input.style.format.widthPx
    val colors: CardColors = colors()
    val type = CardType(measurer, input.style.font.family())
    val stats: List<CardStat> = input.style.statsFor(input.design, facts.availableStats).map(facts::stat)
    private val items = mutableListOf<CardItem>()
    var photoArea: Rect = Rect(0f, 0f, CARD_WIDTH, height)
    var base: DrawScope.() -> Unit = {}
    var backdrop: DrawScope.() -> Unit = {}
    var front: DrawScope.() -> Unit = {}
    var credit: Rect = Rect.Zero

    /** Picks the size for the story or the square card. */
    fun by(story: Float, square: Float): Float = if (isSquare) square else story

    fun isShown(element: ShareElement): Boolean = input.style.isShown(element)

    fun radius(base: Float): Float = CardScene.contentRadius(base, input.style)

    /** Puts [piece] at [x], [y] unless the rider hid it. */
    fun put(element: ShareElement, x: Float, y: Float, piece: Piece, glass: List<Rect> = emptyList()) {
        if (!isShown(element) || piece.width <= 0f) return
        val plates = glass.map { it.translate(Offset(x, y)) }
        items += CardItem(element, Rect(Offset(x, y), Size(piece.width, piece.height)), plates) { draw(piece, x, y) }
    }

    /** Several parts that move together, drawn inside a box of this size. */
    fun group(width: Float, height: Float, content: PartScope.() -> Unit): Piece {
        val parts = mutableListOf<Triple<Float, Float, Piece>>()
        PartScope { element, x, y, piece -> if (isShown(element)) parts += Triple(x, y, piece) }.content()
        return Piece(width, height) { parts.forEach { (x, y, piece) -> draw(piece, x, y) } }
    }

    fun interface PartScope {
        fun part(element: ShareElement, x: Float, y: Float, piece: Piece)
    }

    fun scene(): CardScene =
        CardScene(input, height, colors, photoArea, items, CardLayers(base, backdrop, front, credit))

    private fun colors(): CardColors {
        input.event?.let { return it.colors() }
        val own = input.style.colors ?: input.design.ownColors(facts)
        val photo = input.style.photo
        val chosenLine = input.style.colors?.let { Color(it.line) }
        return when {
            input.design.category == ShareCategory.GLASS -> CardColors.onPhoto(
                own,
                chosenLine ?: if (input.design == ShareDesign.GLASS_CHART) Color(own.line) else Color.White,
                fill = GLASS_FILL,
            )
            input.design.isBareSticker -> CardColors.onPhoto(
                own,
                chosenLine ?: if (input.design == ShareDesign.ROUTE_STICKER) Color.White else Color(own.line),
                isDarkText = input.style.colors?.isLight == true,
            )
            input.design.category == ShareCategory.CARD && photo != null && photo.blendPercent < MIN_TINTED ->
                CardColors.onPhoto(own, Color(own.line))
            else -> CardColors.of(own)
        }
    }

    // ----- Parts used by several designs -----

    fun text(value: String, size: Float, color: Color = colors.ink, weight: Int = 400, maxWidth: Float = WIDE): Piece =
        type.text(value, size, color, weight, maxWidth, shadow = colors.shadow)

    fun title(size: Float = 19f, maxWidth: Float = CONTENT_WIDTH, color: Color = colors.ink): Piece =
        text(input.style.title ?: facts.name, size, color, 600, maxWidth)

    fun date(size: Float = 13f, color: Color = colors.soft, maxWidth: Float = CONTENT_WIDTH): Piece =
        text(facts.dateFull, size, color, maxWidth = maxWidth)

    /** The gauge and the name (D-299: on every card). */
    fun logo(size: Float = 16f, color: Color = colors.ink, dial: Color = color, shadow: Color? = colors.shadow): Piece {
        val side = size + 6
        val mark = Piece(side, side) {
            shadow?.let { drawMark(side, it.copy(alpha = it.alpha / 2), it.copy(alpha = it.alpha / 2), 4f) }
            drawMark(side, color, dial, 0f)
        }
        val name = type.text(facts.word(R.string.share_footer), size, color, 600, shadow = shadow)
        return row(listOf(mark, name), gap = 5f)
    }

    /** The brand mark, as `ic_ridecomp_mark` on its 108 grid. */
    private fun DrawScope.drawMark(side: Float, needle: Color, dial: Color, extra: Float) =
        scale(side / 108f * 1.25f, Offset(side / 2, side / 2)) {
            val shift = side / 2 - 54f
            val cap = StrokeCap.Round
            drawArc(
                dial,
                135f,
                270f,
                false,
                Offset(shift + 22.1f, shift + 24.1f),
                Size(63.8f, 63.8f),
                style = Stroke(10.15f + extra, cap = cap),
            )
            drawLine(needle, Offset(shift + 54f, shift + 56f), Offset(shift + 67.3f, shift + 42.7f), 7.25f + extra, cap)
            drawCircle(needle, 7.25f + extra / 2, Offset(shift + 54f, shift + 56f))
        }

    /** The one large number with its unit on the same baseline, made smaller when it does not fit. */
    fun hero(
        size: Float,
        maxWidth: Float = CARD_WIDTH - 2 * 24f,
        value: String = facts.distance,
        unit: String = facts.distanceUnit,
        ink: Color = colors.ink,
        soft: Color = colors.soft,
    ): Piece {
        val number = type.text(value, size, ink, 600, tracking = -0.045f, shadow = colors.shadow)
        if (unit.isEmpty()) return fitted(number, maxWidth)
        val word = type.text(unit, size * 0.24f, soft, 500, shadow = colors.shadow)
        val gap = maxOf(5f, size / 16)
        return fitted(
            Piece(number.width + gap + word.width, number.height, number.baseline) {
                number.paint(this)
                draw(word, number.width + gap, number.baseline - word.baseline)
            },
            maxWidth,
        )
    }

    /** The statistics next to each other over [width]; fewer than three keep to the left. */
    fun statsRow(
        width: Float = CONTENT_WIDTH,
        size: Float = 24f,
        ink: Color = colors.ink,
        soft: Color = colors.soft,
        shown: List<CardStat> = stats,
    ): Piece {
        val blocks = shown.map {
            val value = type.text(it.value, size, ink, 500, tracking = -0.02f, shadow = colors.shadow)
            column(listOf(value, text(it.label, size * 0.54f, soft)), gap = 6f)
        }
        val used = blocks.sumOf { it.width.toDouble() }.toFloat()
        val gap = if (blocks.size < 3) 34f else maxOf(12f, (width - used) / (blocks.size - 1))
        return fitted(row(blocks, gap, START), width)
    }

    /** The route's shape, as large as fits in [width] × [height] with its proportions kept. */
    @Suppress("LongParameterList") // Size and look of one line.
    fun route(
        width: Float,
        height: Float,
        stroke: Float,
        color: Color = colors.line,
        isPaced: Boolean = false,
        casing: Color? = colors.shadow?.let { it.copy(alpha = it.alpha * 0.45f) },
    ): Piece {
        val points = input.line.points
        if (points.size < 2) return NOTHING
        val left = points.minOf { it.x }
        val top = points.minOf { it.y }
        val spanX = points.maxOf { it.x } - left
        val spanY = points.maxOf { it.y } - top
        val side = minOf(
            (width - stroke) / spanX.coerceAtLeast(SMALLEST_SPAN),
            (height - stroke) / spanY.coerceAtLeast(SMALLEST_SPAN),
        )
        val startX = (width - spanX * side) / 2
        val startY = (height - spanY * side) / 2
        val placed = points.map { Offset(startX + (it.x - left) * side, startY + (it.y - top) * side) }
        val path = placed.toPath()
        return Piece(width, height) {
            casing?.let { drawLine(path, it, stroke * 1.8f) }
            if (isPaced) {
                for (i in 1 until placed.size) {
                    drawLine(colors.pace(points[i].pace), placed[i - 1], placed[i], stroke, StrokeCap.Round)
                }
            } else {
                drawLine(path, color, stroke)
            }
        }
    }

    /** The altitude line over [width], [height] high at the summit. */
    fun hills(width: Float, height: Float): List<Offset> {
        val low = facts.elevation.minOrNull() ?: return emptyList()
        val range = (facts.elevation.max() - low).coerceAtLeast(FLAT_RANGE_M / 4)
        return facts.elevation.mapIndexed { i, e ->
            Offset(i * width / facts.elevation.lastIndex, height - (e - low) / range * height)
        }
    }

    fun icon(image: ImageBitmap, size: Float, color: Color): Piece = Piece(size, size) {
        drawImage(
            image,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.roundToInt(), size.roundToInt()),
            colorFilter = ColorFilter.tint(color),
        )
    }

    companion object {
        const val WIDE = Float.POSITIVE_INFINITY
        const val CONTENT_WIDTH = 304f
        const val FLAT_RANGE_M = 100f

        /** Below this blend the photo, not the card's colour, is what text lies on. */
        const val MIN_TINTED = 40
        private val GLASS_FILL = Color(0x38FFFFFF)
        private const val SMALLEST_SPAN = 0.02f
        val NOTHING = Piece(0f, 0f) {}
    }
}

/** Text straight on the rider's photo: the route sticker and the owner's Strava references. */
internal val ShareDesign.isBareSticker: Boolean
    get() = isTransparent && this != ShareDesign.LABELS && this != ShareDesign.HILL && this != ShareDesign.CHART_STICKER

/** The colours a design comes with (D-297). */
internal fun ShareDesign.ownColors(facts: CardFacts): ShareColors = when (this) {
    ShareDesign.PEAKS -> ShareColors.FOREST
    ShareDesign.RACE_NUMBER -> ShareColors.STEEL
    ShareDesign.TRAVEL_CARD, ShareDesign.PHOTO_CHART -> ShareColors.PAPER
    ShareDesign.SPLIT_BOARD -> ShareColors.MAROON
    ShareDesign.RECORD -> ShareColors.GOLD
    ShareDesign.CHART_CARD, ShareDesign.CHART_STICKER -> if (facts.isFlat) ShareColors.FOREST else ShareColors.NAVY
    ShareDesign.TRACK_LINE, ShareDesign.LABELS, ShareDesign.GLASS_PHOTO, ShareDesign.GLASS_ROUTE,
    ShareDesign.GLASS_TILES, ShareDesign.GLASS_CHART, ShareDesign.MAP_LIGHT, ShareDesign.MAP_DARK,
    -> ShareColors.NAVY
    else -> ShareColors.GRAPHITE
}

internal val CardFacts.isFlat: Boolean
    get() = (elevation.maxOrNull() ?: 0f) - (elevation.minOrNull() ?: 0f) < CardBuilder.FLAT_RANGE_M
