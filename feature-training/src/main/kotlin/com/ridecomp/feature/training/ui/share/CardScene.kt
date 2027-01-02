@file:Suppress("MagicNumber") // RULE-EXCEPTION (KT-06, D-303): sizes of the approved mockup, in card units.

package com.ridecomp.feature.training.ui.share

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ridecomp.core.engine.share.ElementBox
import com.ridecomp.core.engine.share.ElementPlacement
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareColors
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.SharePhoto
import com.ridecomp.core.engine.share.ShareStyle
import kotlin.math.roundToInt

/** One part of a card where the design puts it; the rider's placement is applied when it is drawn. */
internal class CardItem(
    val element: ShareElement,
    val box: Rect,
    /** Glass plates under this part, in card units before it is moved. */
    val glass: List<Rect> = emptyList(),
    val paint: DrawScope.() -> Unit,
) {
    val elementBox: ElementBox get() = ElementBox(box.left, box.top, box.right, box.bottom)
}

/** What a design draws besides its movable parts. */
internal class CardLayers(
    /** Behind the photo and seen through the glass. */
    val base: DrawScope.() -> Unit = {},
    /** Under the parts. */
    val backdrop: DrawScope.() -> Unit = {},
    /** Over everything, such as the map's source. */
    val front: DrawScope.() -> Unit = {},
    /** Where the map's source stands: nothing may cover it, and it may not cover the logo. */
    val credit: Rect = Rect.Zero,
)

/** A finished layout: what is behind, the parts in drawing order, and what always stays on top. */
internal class CardScene(
    val input: CardInput,
    val height: Float,
    val colors: CardColors,
    /** Where the rider's photo goes: the whole card, or a frame. */
    val photoArea: Rect,
    items: List<CardItem>,
    private val layers: CardLayers,
) {
    private val style: ShareStyle get() = input.style
    val credit: Rect get() = layers.credit

    /** The logo comes last, so no panel, tile or photo ever covers it (D-299). */
    val items: List<CardItem> = items.sortedBy { it.element == ShareElement.LOGO }

    /**
     * How [item] was moved, brought back onto the card: the stored position may come from the other format
     * or from a damaged file.
     */
    fun placement(item: CardItem): ElementPlacement {
        val stored = style.placements[item.element] ?: return ElementPlacement()
        val kept = stored.keptInside(item.elementBox, CARD_WIDTH, height)
        val box = kept.matrix(item.box.center).map(item.box)
        val isUnderCredit = item.element == ShareElement.LOGO && !credit.isEmpty && box.overlaps(credit)
        return if (isUnderCredit) kept.copy(dy = kept.dy - (box.bottom - credit.top)) else kept
    }

    /** The upright box around [item] where the rider put it. */
    fun placed(item: CardItem): Rect = placement(item).matrix(item.box.center).map(item.box)

    /** Draws the card over the whole canvas. */
    fun drawOn(scope: DrawScope) = scope.scale(scope.size.width / CARD_WIDTH, Offset.Zero) {
        drawBase(this)
        layers.backdrop(this)
        items.forEach { drawItem(it) }
        layers.front(this)
    }

    /** Everything the glass blurs: colour, photo and shapes. */
    fun drawBase(scope: DrawScope) = with(scope) {
        if (!input.design.isTransparent) drawRect(colors.background, size = Size(CARD_WIDTH, height))
        layers.base(this)
        val placed = style.photo
        val picture = input.photo
        if (placed != null && picture != null && input.design.canHavePhoto) drawPhoto(picture, placed)
    }

    private fun DrawScope.drawPhoto(picture: ImageBitmap, placed: SharePhoto) {
        val blend = placed.blendPercent / 100f
        val area = photoArea
        val radius = if (input.design.category == ShareCategory.PHOTO) contentRadius(FRAME_RADIUS) else 0f
        masked(roundRect(area, radius)) {
            val crop = PhotoCrop.of(picture.width, picture.height, area, placed)
            val greyed = ColorMatrix().apply { setToSaturation(1 - 0.55f * blend) }
            drawImage(
                picture,
                dstOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
                dstSize = IntSize(crop.width.roundToInt(), crop.height.roundToInt()),
                colorFilter = if (blend > 0) ColorFilter.colorMatrix(greyed) else null,
                filterQuality = FilterQuality.Medium,
            )
            if (blend > 0) {
                val tint = colors.background
                drawRect(tint, area.topLeft, area.size, alpha = 0.76f * blend, blendMode = BlendMode.Multiply)
                val fade = Brush.verticalGradient(
                    0f to tint.copy(alpha = blend),
                    0.38f to tint.copy(alpha = 0.25f * blend),
                    0.58f to tint.copy(alpha = 0.42f * blend),
                    0.82f to tint.copy(alpha = (1.3f * blend).coerceAtMost(1f)),
                    startY = area.top,
                    endY = area.bottom,
                )
                drawRect(fade, area.topLeft, area.size)
            }
            drawRect(Color.Black, area.topLeft, area.size, alpha = placed.dimPercent / 100f)
        }
    }

    private fun DrawScope.drawItem(item: CardItem) {
        val placement = placement(item)
        if (item.glass.isNotEmpty()) drawGlass(item, placement)
        withTransform({
            translate(placement.dx, placement.dy)
            rotate(placement.rotationDeg, item.box.center)
            scale(placement.scale, placement.scale, item.box.center)
        }) { item.paint(this) }
    }

    /** The blurred picture behind, seen through the moved plates, a little darker, with a light rim. */
    private fun DrawScope.drawGlass(item: CardItem, placement: ElementPlacement) {
        val matrix = placement.matrix(item.box.center)
        val plates = Path()
        item.glass.forEach { plates.addPath(roundRect(it, contentRadius(GLASS_RADIUS))) }
        plates.transform(matrix)
        masked(plates) {
            input.blurred?.let { blurred ->
                drawImage(
                    blurred,
                    dstSize = IntSize(CARD_WIDTH.toInt(), height.toInt()),
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.3f) }),
                    filterQuality = FilterQuality.Medium,
                )
            }
            drawRect(GLASS_SHADE, size = Size(CARD_WIDTH, height), alpha = style.darkPercent / 100f)
            item.glass.forEach { plate ->
                val moved = matrix.map(plate)
                drawRect(
                    Brush.linearGradient(listOf(GLASS_LIGHT, GLASS_CLEAR), moved.topLeft, moved.bottomRight),
                    moved.topLeft,
                    moved.size,
                )
            }
        }
        drawPath(plates, GLASS_RIM, style = Stroke(1.2f))
    }

    /** "Sudut isi": [base] is the design's own radius, reached at half way. */
    fun contentRadius(base: Float): Float = contentRadius(base, style)

    companion object {
        const val FRAME_RADIUS = 22f
        const val GLASS_RADIUS = 26f

        /** "Sudut kartu" at 100 percent. */
        private const val MAX_CARD_RADIUS = 90f
        private val GLASS_SHADE = Color(0xFF0E1626)
        private val GLASS_LIGHT = Color(0x42FFFFFF)
        private val GLASS_CLEAR = Color(0x0FFFFFFF)
        private val GLASS_RIM = Color(0x73FFFFFF)

        fun contentRadius(base: Float, style: ShareStyle): Float =
            base * style.contentCornerPercent / ShareStyle.DEFAULT_CONTENT_CORNER

        fun cardRadius(style: ShareStyle): Float = MAX_CARD_RADIUS * style.cardCornerPercent / ShareStyle.PERCENT_MAX
    }
}

internal fun ElementPlacement.matrix(center: Offset): Matrix = Matrix().also {
    it.translate(center.x + dx, center.y + dy)
    it.rotateZ(rotationDeg)
    it.scale(scale, scale)
    it.translate(-center.x, -center.y)
}

/** Where the whole photo lies so that it always covers its area, whatever the rider's zoom and shift. */
internal object PhotoCrop {
    fun of(widthPx: Int, heightPx: Int, area: Rect, placed: SharePhoto): Rect {
        val cover = maxOf(area.width / widthPx, area.height / heightPx) * placed.zoom.coerceIn(1f, SharePhoto.MAX_ZOOM)
        val width = widthPx * cover
        val height = heightPx * cover
        val spareX = (width - area.width) / 2
        val spareY = (height - area.height) / 2
        val left = area.center.x - width / 2 + placed.x.coerceIn(-spareX, spareX)
        val top = area.center.y - height / 2 + placed.y.coerceIn(-spareY, spareY)
        return Rect(left, top, left + width, top + height)
    }

    /** Without the part of the shift that has no effect, so dragging back works at once. */
    fun kept(picture: ImageBitmap, area: Rect, placed: SharePhoto?): SharePhoto? = placed?.let {
        val crop = of(picture.width, picture.height, area, it)
        it.copy(x = crop.center.x - area.center.x, y = crop.center.y - area.center.y)
    }
}

/** The colours a card is drawn with, from the rider's choice or the design's own. */
internal class CardColors(
    val background: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val fill: Color,
    /** Behind text that lies on a photo; null on a plain background. */
    val shadow: Color? = null,
) {
    /** Dark text, so the background is light. */
    val isLight: Boolean = ink.luminance() < 0.5f

    /** Slow to fast; the middle is the card's own line colour. */
    fun pace(share: Float): Color {
        val slow = if (isLight) Color(0xFF8FB0D3) else Color(0xFF4F7FC0)
        val middle = if (isLight) mix(line, background, 0.45f) else line
        val fast = if (isLight) line else mix(line, ink, 0.62f)
        return if (share < 0.5f) mix(slow, middle, share * 2) else mix(middle, fast, share * 2 - 1)
    }

    companion object {
        fun of(colors: ShareColors): CardColors = CardColors(
            background = Color(colors.background),
            ink = Color(colors.ink),
            soft = Color(colors.soft),
            line = Color(colors.line),
            fill = Color(colors.fill),
        )

        /** White with a soft shadow, readable on any photo. */
        fun onPhoto(
            colors: ShareColors,
            line: Color,
            isDarkText: Boolean = false,
            fill: Color = Color(colors.fill),
        ): CardColors = CardColors(
            background = Color(colors.background),
            ink = Color(if (isDarkText) ShareColors.BLACK else ShareColors.WHITE),
            soft = if (isDarkText) Color(0xFF3C444C) else Color(0xFFE3E8EF),
            line = line,
            fill = fill,
            shadow = if (isDarkText) Color(0x99FFFFFF) else Color(0x80000000),
        )
    }
}

internal fun mix(from: Color, to: Color, share: Float): Color = androidx.compose.ui.graphics.lerp(from, to, share)
