package com.ridecomp.ui.component

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.MedalColors
import com.ridecomp.ui.theme.MedalPalette
import com.ridecomp.ui.theme.OutfitFont
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.ShieldColors
import com.ridecomp.ui.theme.ShieldPalette
import com.ridecomp.ui.util.thenIf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A badge as a chainring (D-378), as wide as [modifier] allows. Without a [description] it is decoration. */
@Composable
fun Medal(art: MedalArt, palette: MedalPalette, modifier: Modifier = Modifier, description: String? = null) {
    BadgeDrawing(art, palette, modifier, description) { drawChainring(palette) }
}

/** The badge of a place as a shield (T39.10b), in the same box as a [Medal]. */
@Composable
fun Shield(art: MedalArt, palette: ShieldPalette, modifier: Modifier = Modifier, description: String? = null) {
    BadgeDrawing(art, palette.picture, modifier, description) { drawShield(palette) }
}

/** [art] on the [frame] of its kind. */
@Composable
private fun BadgeDrawing(
    art: MedalArt,
    palette: MedalPalette,
    modifier: Modifier,
    description: String?,
    frame: DrawScope.() -> Unit,
) {
    val typeface = badgeTypeface()
    Spacer(
        modifier = modifier
            .aspectRatio(1f)
            .thenIf(description != null) {
                semantics {
                    contentDescription = description.orEmpty()
                    role = Role.Image
                }
            }
            .drawWithCache {
                val isSmall = size.minDimension < RideCompDimens.medalSmallBelow.toPx()
                val parts = (if (isSmall) art.small else art.large).map { it.toPart() }
                val paint = badgePaint(typeface)
                onDrawBehind {
                    scale(size.minDimension / BADGE_BOX, pivot = Offset.Zero) {
                        frame()
                        parts.forEach { drawPart(it, palette, paint) }
                    }
                }
            },
    )
}

/** Outfit, as on the share cards. */
@Composable
internal fun badgeTypeface(): Typeface {
    val typeface by LocalFontFamilyResolver.current.resolve(OutfitFont, FontWeight.ExtraBold)
    return typeface as? Typeface ?: Typeface.DEFAULT_BOLD
}

internal fun badgePaint(typeface: Typeface): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    this.typeface = typeface
    textAlign = Paint.Align.CENTER
}

/** A word centred on [x] in the units of the badge's box: no font scale, it is part of the drawing. */
internal fun DrawScope.drawWord(word: MedalShape.Word, color: Color, paint: Paint, x: Float = BADGE_BOX / 2) {
    paint.color = color.toArgb()
    paint.textSize = word.size
    paint.letterSpacing = word.spacing / word.size
    drawContext.canvas.nativeCanvas.drawText(word.text, x, word.baseline, paint)
}

internal fun parsePath(data: String): Path = PathParser().parsePathString(data).toPath()

/** Side of the box medals and stamps are drawn in. */
internal const val BADGE_BOX = 100f

private class Part(val shape: MedalShape, val path: Path?)

private fun MedalShape.toPart(): Part = Part(
    this,
    when (this) {
        is MedalShape.Area -> path.toPathOrNull()
        is MedalShape.Line -> path.toPathOrNull()
        is MedalShape.Dot, is MedalShape.Word, is MedalShape.Bike -> null
    },
)

/** The picture of a place comes from the project's site: a shape that is no path is left out. */
private fun String.toPathOrNull(): Path? = runCatching { parsePath(this) }.getOrNull()

private fun DrawScope.drawPart(part: Part, palette: MedalPalette, paint: Paint) {
    when (val shape = part.shape) {
        is MedalShape.Area -> part.path?.let { drawPath(it, palette.color(shape.ink)) }
        is MedalShape.Line -> part.path?.let {
            drawPath(it, palette.color(shape.ink), style = roundStroke(shape.width))
        }
        is MedalShape.Dot -> drawCircle(palette.color(shape.ink), shape.radius, Offset(shape.x, shape.y))
        is MedalShape.Word -> drawWord(shape, palette.ink, paint)
        is MedalShape.Bike -> withTransform({
            translate(shape.x, shape.y)
            scale(shape.scale, pivot = Offset.Zero)
        }) { drawPath(Chainring.bike, palette.ink, style = roundStroke(shape.width)) }
    }
}

private fun roundStroke(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun MedalPalette.color(ink: MedalInk): Color = when (ink) {
    MedalInk.INK -> this.ink
    MedalInk.FACE -> face
    MedalInk.RING -> ring
    MedalInk.HIGHLIGHT -> highlight
    MedalInk.FLAG -> flag
}

private fun DrawScope.drawChainring(palette: MedalPalette) {
    val center = Offset(BADGE_BOX / 2, BADGE_BOX / 2)
    drawPath(Chainring.teeth, palette.edge)
    drawCircle(palette.ring, Chainring.RING_RADIUS, center)
    Chainring.bolts.forEach { drawCircle(palette.edge, Chainring.BOLT_RADIUS, it) }
    drawCircle(palette.edge, Chainring.FACE_RADIUS + Chainring.FACE_EDGE, center)
    drawCircle(palette.face, Chainring.FACE_RADIUS, center)
    if (palette.hasSheen) drawPath(Chainring.sheen, palette.highlight, alpha = Chainring.SHEEN_ALPHA)
}

private fun DrawScope.drawShield(palette: ShieldPalette) {
    drawPath(ShieldFrame.outer, palette.picture.edge)
    scale(ShieldFrame.RIM_SCALE, pivot = Offset(BADGE_BOX / 2, BADGE_BOX / 2)) {
        drawPath(ShieldFrame.outer, palette.rim)
    }
    drawPath(ShieldFrame.inner, palette.picture.face)
}

/** Shapes every shield shares, in its box. */
private object ShieldFrame {
    const val RIM_SCALE = 0.955f
    val outer: Path = parsePath("M50 3C62 9 76 12 90 12V50C90 73 73 88 50 97C27 88 10 73 10 50V12C24 12 38 9 50 3Z")
    val inner: Path = parsePath(
        "M50 9.6C60.3 14.7 72.4 17.3 84.4 17.3V50C84.4 69.8 69.8 82.7 50 90.4" +
            "C30.2 82.7 15.6 69.8 15.6 50V17.3C27.6 17.3 39.7 14.7 50 9.6Z",
    )
}

/** Shapes every medal shares, in its box. */
private object Chainring {
    const val RING_RADIUS = 42.5f
    const val FACE_RADIUS = 31.5f
    const val FACE_EDGE = 2f
    const val BOLT_RADIUS = 1.9f
    const val SHEEN_ALPHA = 0.32f
    private const val TEETH = 30
    private const val TOOTH_TOP = 48.5f
    private const val TOOTH_FOOT = 44.5f
    private const val BOLTS = 5
    private const val BOLT_CIRCLE = 38f

    /** Foot, top, top, foot of a tooth, as a share of its step around the ring. */
    private val TOOTH = listOf(-0.34f to TOOTH_FOOT, -0.16f to TOOTH_TOP, 0.16f to TOOTH_TOP, 0.34f to TOOTH_FOOT)

    val teeth: Path = Path().apply {
        repeat(TEETH) { tooth ->
            TOOTH.forEachIndexed { corner, (share, radius) ->
                val at = around((tooth + share) / TEETH, radius)
                if (tooth == 0 && corner == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y)
            }
        }
        close()
    }
    val bolts: List<Offset> = List(BOLTS) { around(it.toFloat() / BOLTS, BOLT_CIRCLE) }
    val sheen: Path = parsePath("M27.7 72.3A31.5 31.5 0 0 1 72.3 27.7Z")
    val bike: Path = parsePath(
        "M3 20a8 8 0 1 0 16 0a8 8 0 1 0 -16 0zM31 20a8 8 0 1 0 16 0a8 8 0 1 0 -16 0z" +
            " M11 20L18 7H34L39 20M18 7L24 20H11M24 20L34 7M15.5 3.5H21M17 3.5L18 7M34 7L33 2H37.5",
    )

    /** [turn] of a whole turn from the top, clockwise. */
    private fun around(turn: Float, radius: Float): Offset {
        val angle = 2 * PI * turn
        return Offset(
            x = (BADGE_BOX / 2 + radius * sin(angle)).toFloat(),
            y = (BADGE_BOX / 2 - radius * cos(angle)).toFloat(),
        )
    }
}

@ThemePreviews
@Composable
private fun MedalPreview() {
    RideCompPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            val size = Modifier.size(RideCompDimens.medalRecent)
            Medal(MedalArts.Semeru, MedalColors.Silver, size)
            Medal(MedalArts.number("50", "KM"), MedalColors.Bronze, size)
            Medal(MedalArts.bike("1.000 KM"), MedalColors.Bike, size)
            Medal(MedalArts.Everest, MedalColors.locked(RideCompTheme.colors.isDark), size)
            Medal(MedalArts.Closed, MedalColors.closed(RideCompTheme.colors.isDark), size)
            Shield(MedalArts.wholeCity("8 DARI 8"), ShieldColors.WholeCity, size)
            Shield(MedalArts.wholeCity("8 DARI 8"), ShieldColors.locked(RideCompTheme.colors.isDark), size)
        }
    }
}
