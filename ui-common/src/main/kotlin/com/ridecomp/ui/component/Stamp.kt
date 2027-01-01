package com.ridecomp.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** Outline of a passport stamp, its thin inner line, and the room for a name in box units times its letters. */
enum class StampShape(internal val outer: String, internal val inner: String, internal val nameRoom: Float) {
    CIRCLE(
        "M4 50a46 46 0 1 0 92 0a46 46 0 1 0 -92 0z",
        "M9.5 50a40.5 40.5 0 1 0 81 0a40.5 40.5 0 1 0 -81 0z",
        nameRoom = 118f,
    ),
    TICKET(
        "M13 17H87a10 10 0 0 1 10 10V73a10 10 0 0 1 -10 10H13a10 10 0 0 1 -10 -10V27a10 10 0 0 1 10 -10z",
        "M14.5 22.5H85.5a6 6 0 0 1 6 6V71.5a6 6 0 0 1 -6 6H14.5a6 6 0 0 1 -6 -6V28.5a6 6 0 0 1 6 -6z",
        nameRoom = 122f,
    ),
    OVAL(
        "M2.5 50a47.5 35 0 1 0 95 0a47.5 35 0 1 0 -95 0z",
        "M8 50a42 29.5 0 1 0 84 0a42 29.5 0 1 0 -84 0z",
        nameRoom = 122f,
    ),
    HEXAGON(
        "M28 7H72L96 50L72 93H28L4 50Z",
        "M31 13H69L89.5 50L69 87H31L10.5 50Z",
        nameRoom = 112f,
    ),
}

/** A stamp of the passport (T39.1): [city] over [distance]; dashed until the rider gets there. */
@Composable
fun Stamp(
    city: String,
    distance: String,
    shape: StampShape,
    color: Color,
    description: String,
    modifier: Modifier = Modifier,
    isEarned: Boolean = true,
    turnDeg: Float = 0f,
) {
    val typeface = badgeTypeface()
    Spacer(
        modifier = modifier
            .aspectRatio(1f)
            .semantics {
                contentDescription = description
                role = Role.Image
            }
            .drawWithCache {
                val outer = parsePath(shape.outer)
                val inner = parsePath(shape.inner)
                val wave = parsePath(WAVE)
                val words = stampWords(city, distance, shape)
                // The wave has no room above a name on two lines, except in the tall shapes.
                val waveRise = if (words.size > 2) WAVE_RISE else 0f
                val hasWave = isEarned && (words.size == 2 || shape == StampShape.CIRCLE || shape == StampShape.HEXAGON)
                val paint = badgePaint(typeface)
                onDrawBehind {
                    scale(size.minDimension / BADGE_BOX, pivot = Offset.Zero) {
                        rotate(if (isEarned) turnDeg else 0f, pivot = Offset(BADGE_BOX / 2, BADGE_BOX / 2)) {
                            drawPath(outer, color, style = outline(isEarned))
                            if (isEarned) drawPath(inner, color, style = Stroke(INNER_WIDTH))
                            if (hasWave) {
                                drawContext.transform.translate(0f, -waveRise)
                                drawPath(wave, color, style = Stroke(WAVE_WIDTH, cap = StrokeCap.Round))
                                drawContext.transform.translate(0f, waveRise)
                            }
                            words.forEach { drawWord(it, color, paint) }
                        }
                    }
                }
            },
    )
}

private fun outline(isEarned: Boolean) = Stroke(
    width = OUTER_WIDTH,
    join = StrokeJoin.Round,
    pathEffect = if (isEarned) null else PathEffect.dashPathEffect(floatArrayOf(DASH, DASH)),
)

/** The name on one line, or on two when it is long and has two words, then the distance. */
internal fun stampWords(city: String, distance: String, shape: StampShape): List<MedalShape.Word> {
    val lines = if (city.length > MAX_ON_ONE_LINE) city.split(' ') else listOf(city)
    val isTwoLines = lines.size > 1
    val fitting = shape.nameRoom / lines.maxOf { it.length }
    val size = fitting.coerceAtMost(if (isTwoLines) NAME_SIZE_TWO_LINES else NAME_SIZE)
    val firstBaseline = if (isTwoLines) NAME_BASELINE_TWO_LINES else NAME_BASELINE
    return lines.mapIndexed { index, line -> MedalShape.Word(line, firstBaseline + index * LINE_HEIGHT, size) } +
        MedalShape.Word(
            distance,
            if (isTwoLines) DISTANCE_BASELINE_TWO_LINES else DISTANCE_BASELINE,
            DISTANCE_SIZE,
            DISTANCE_SPACING,
        )
}

private const val WAVE = "M36 31q3.5 -4 7 0t7 0t7 0t7 0"
private const val WAVE_RISE = 5f
private const val WAVE_WIDTH = 1.8f
private const val OUTER_WIDTH = 3f
private const val INNER_WIDTH = 1.2f
private const val DASH = 4f
private const val MAX_ON_ONE_LINE = 10
private const val NAME_SIZE = 15.5f
private const val NAME_SIZE_TWO_LINES = 14f
private const val NAME_BASELINE = 52f
private const val NAME_BASELINE_TWO_LINES = 44f
private const val LINE_HEIGHT = 14f
private const val DISTANCE_SIZE = 11f
private const val DISTANCE_SPACING = 0.4f
private const val DISTANCE_BASELINE = 68f
private const val DISTANCE_BASELINE_TWO_LINES = 71f

@ThemePreviews
@Composable
private fun StampPreview() {
    RideCompPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            val size = Modifier.size(RideCompDimens.medalRecent)
            val colors = RideCompTheme.colors
            Stamp("Medan", "KM 490", StampShape.CIRCLE, colors.accent, "Medan", size, turnDeg = -7f)
            Stamp("Lhokseumawe", "KM 244", StampShape.OVAL, colors.ok, "Lhokseumawe", size)
            Stamp("Bandar Lampung", "KM 1.960", StampShape.HEXAGON, colors.textSecondary, "", size, isEarned = false)
        }
    }
}
