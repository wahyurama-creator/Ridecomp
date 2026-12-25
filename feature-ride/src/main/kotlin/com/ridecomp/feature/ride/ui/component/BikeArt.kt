package com.ridecomp.feature.ride.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.util.lerp
import com.ridecomp.core.model.ActivityKind
import com.ridecomp.ui.component.ArtBox
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompColors
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * A bike of this [kind] in the place it is ridden (D-265). Picking another type bends the frame, wheels and handlebar
 * into the new shape while the wheels turn and the surroundings change.
 */
@Composable
fun BikeArt(kind: ActivityKind, description: String, modifier: Modifier = Modifier) {
    var from by remember { mutableStateOf(kind.look()) }
    var to by remember { mutableStateOf(kind.look()) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(kind) {
        val target = kind.look()
        if (target === to) return@LaunchedEffect
        // From what is on screen now, so quick taps do not jump.
        from = to.copy(shape = lerp(from.shape, to.shape, progress.value))
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, spring(BOUNCE, Spring.StiffnessLow))
    }
    val colors = RideCompTheme.colors
    ArtBox(RideCompDimens.setupArtHeight, description, modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val moved = progress.value
            val shown = moved.coerceIn(0f, 1f)
            val unit = density
            val left = (size.width - RideCompDimens.artWidth.toPx()) / 2
            withTransform({
                translate(left)
                scale(unit, unit, Offset.Zero)
            }) {
                if (shown < 1f) drawScene(from.scene, colors, 1f - shown)
                drawScene(to.scene, colors, shown)
                drawLine(colors.divider, GROUND_START, GROUND_END, LINE)
                drawBike(lerp(from.shape, to.shape, moved), colors, turnDeg = moved * WHEEL_TURN_DEG)
            }
        }
    }
}

/** Slightly past the new shape and back. */
private const val BOUNCE = 0.7f

/** The spokes look the same after this turn, so the start and the end match. */
private const val WHEEL_TURN_DEG = 180f

/**
 * The bike's points in a 408 × 236 card, the ground at y = 208. Every type has the same points, so any two can be
 * mixed. [bar] is a curve: stem, reach, two control points, end. The last values are strengths from 0 (absent) to 1.
 */
private data class BikeShape(
    val rear: Offset,
    val front: Offset,
    val crank: Offset,
    val seat: Offset,
    val headTop: Offset,
    val headLow: Offset,
    val saddle: Offset,
    val bar: List<Offset>,
    val wheelRadius: Float,
    val tyre: Float,
    val tread: Float = 0f,
    val suspension: Float = 0f,
    val carrier: Float = 0f,
    val trainer: Float = 0f,
    val hinge: Float = 0f,
)

private fun lerp(a: BikeShape, b: BikeShape, t: Float): BikeShape {
    // Strengths and thicknesses stay in range when the spring overshoots.
    val inRange = t.coerceIn(0f, 1f)
    return BikeShape(
        rear = lerp(a.rear, b.rear, t),
        front = lerp(a.front, b.front, t),
        crank = lerp(a.crank, b.crank, t),
        seat = lerp(a.seat, b.seat, t),
        headTop = lerp(a.headTop, b.headTop, t),
        headLow = lerp(a.headLow, b.headLow, t),
        saddle = lerp(a.saddle, b.saddle, t),
        bar = a.bar.zip(b.bar) { p, q -> lerp(p, q, t) },
        wheelRadius = lerp(a.wheelRadius, b.wheelRadius, inRange),
        tyre = lerp(a.tyre, b.tyre, inRange),
        tread = lerp(a.tread, b.tread, inRange),
        suspension = lerp(a.suspension, b.suspension, inRange),
        carrier = lerp(a.carrier, b.carrier, inRange),
        trainer = lerp(a.trainer, b.trainer, inRange),
        hinge = lerp(a.hinge, b.hinge, inRange),
    )
}

private data class BikeLook(val shape: BikeShape, val scene: Path)

private fun ActivityKind.look(): BikeLook = when (this) {
    ActivityKind.ROAD, ActivityKind.CUSTOM -> ROAD
    ActivityKind.GRAVEL -> GRAVEL
    ActivityKind.MTB -> MTB
    ActivityKind.INDOOR -> INDOOR
    ActivityKind.COMMUTE -> COMMUTE
    ActivityKind.FOLDING -> FOLDING
}

private fun scene(data: String): Path = PathParser().parsePathString(data).toPath()

private val DROP_BAR =
    listOf(Offset(268f, 48f), Offset(290f, 46f), Offset(310f, 46f), Offset(310f, 74f), Offset(288f, 74f))
private val ROAD_SHAPE = BikeShape(
    rear = Offset(106f, 150f),
    front = Offset(304f, 150f),
    crank = Offset(192f, 154f),
    seat = Offset(164f, 72f),
    headTop = Offset(272f, 66f),
    headLow = Offset(277f, 86f),
    saddle = Offset(158f, 48f),
    bar = DROP_BAR,
    wheelRadius = 58f,
    tyre = 5f,
)

/** Rolling hills. */
private val ROAD =
    BikeLook(
        ROAD_SHAPE,
        scene("M-300 150C-180 90 -90 100 0 160C70 90 150 80 230 130C300 80 350 90 408 130S600 90 700 150"),
    )

/** Low sun over fields, stones on the ground. */
private val GRAVEL = BikeLook(
    ROAD_SHAPE.copy(
        seat = Offset(168f, 82f),
        headTop = Offset(270f, 62f),
        headLow = Offset(276f, 86f),
        saddle = Offset(161f, 50f),
        bar = listOf(Offset(266f, 44f), Offset(286f, 42f), Offset(304f, 42f), Offset(312f, 66f), Offset(298f, 74f)),
        tyre = 10f,
        tread = 0.6f,
    ),
    scene(
        "M-300 140H700M330 140a34 34 0 0 1 68 0M20 140V112M10 122L20 112L30 122M50 140V104M38 116L50 104L62 116" +
            "M30 222h10M96 226h6M170 221h12M246 226h6M318 222h10M380 226h6",
    ),
)

/** Mountains and pines; the fork has suspension. */
private val MTB = BikeLook(
    BikeShape(
        rear = Offset(100f, 148f),
        front = Offset(316f, 148f),
        crank = Offset(192f, 148f),
        seat = Offset(172f, 92f),
        headTop = Offset(262f, 58f),
        headLow = Offset(270f, 82f),
        saddle = Offset(162f, 54f),
        bar = listOf(Offset(258f, 42f), Offset(252f, 34f), Offset(246f, 33f), Offset(238f, 32f), Offset(230f, 34f)),
        wheelRadius = 58f,
        tyre = 13f,
        tread = 1f,
        suspension = 1f,
    ),
    scene(
        "M-300 160L-160 60L-60 150L70 30L130 100L200 20L300 140L350 80L420 150L560 60L700 160" +
            "M50 54L72 66L88 52M182 41L202 54L220 44" +
            "M22 206V170M8 186L22 160L36 186M386 206V170M372 186L386 160L400 186",
    ),
)

/** A trainer under the rear wheel, a window and a screen with a route. */
private val INDOOR = BikeLook(
    ROAD_SHAPE.copy(trainer = 1f),
    scene("M20 22H92V96H20ZM56 22V96M20 59H92M330 22H400V70H330ZM365 70V84M350 84H380M340 58L356 40L368 50L390 32"),
)

/** Upright with swept bars, mudguards and a rear rack, between buildings. */
private val COMMUTE = BikeLook(
    ROAD_SHAPE.copy(
        seat = Offset(166f, 78f),
        headTop = Offset(264f, 58f),
        headLow = Offset(272f, 84f),
        saddle = Offset(160f, 50f),
        bar = listOf(Offset(258f, 34f), Offset(256f, 24f), Offset(248f, 18f), Offset(236f, 20f), Offset(222f, 28f)),
        tyre = 8f,
        carrier = 1f,
    ),
    scene(
        "M-300 206V120H-200V206M-190 206V60H-110V206M-100 206V100H-10V206M4 206V70H64V206M74 206V24H138V206" +
            "M286 206V36H342V206M352 206V84H404V206M414 206V50H500V206M510 206V110H700" +
            "M18 90h10M40 90h10M18 114h10M40 114h10M90 46h10M112 46h10M90 70h10M112 70h10M300 58h10M320 58h10" +
            "M366 104h10M384 104h8",
    ),
)

/** Small wheels, a long seat post and a hinge, beside a train. */
private val FOLDING = BikeLook(
    BikeShape(
        rear = Offset(120f, 172f),
        front = Offset(294f, 172f),
        crank = Offset(200f, 166f),
        seat = Offset(184f, 122f),
        headTop = Offset(268f, 112f),
        headLow = Offset(273f, 132f),
        saddle = Offset(170f, 48f),
        bar = listOf(Offset(257f, 42f), Offset(255f, 36f), Offset(250f, 34f), Offset(244f, 34f), Offset(236f, 36f)),
        wheelRadius = 36f,
        tyre = 8f,
        hinge = 1f,
    ),
    scene(
        "M-300 30H330C368 30 392 76 400 130V176H-300M20 56H78V100H20ZM98 56H156V100H98ZM176 56H234V100H176Z " +
            "M254 56H312V100H254ZM332 56C352 60 366 80 372 100H332ZM-300 126H398",
    ),
)

private val GROUND_START = Offset(-300f, 208f)
private val GROUND_END = Offset(700f, 208f)
private const val LINE = 4f
private const val FRAME = 8f
private const val PART = 6f
private const val THIN = 1.5f
private const val SPOKE_LINES = 6
private const val HALF_TURN_DEG = 180f
private const val HUB = 5f
private const val CHAINRING = 13f
private const val CRANK_LENGTH = 22f
private const val PEDAL = 8f
private const val SADDLE_BACK = 18f
private const val SADDLE_NOSE = 20f
private const val TREAD_ON = 5f
private const val TREAD_OFF = 6f
private const val TREAD_WIDTH = 5f
private const val SCENE_FILL = 4f

private fun DrawScope.drawScene(scene: Path, colors: RideCompColors, alpha: Float) {
    drawPath(scene, colors.divider, alpha, Stroke(SCENE_FILL, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawBike(bike: BikeShape, colors: RideCompColors, turnDeg: Float) {
    if (bike.trainer > 0f) drawTrainer(bike, colors)
    drawWheel(bike, bike.rear, colors, turnDeg)
    drawWheel(bike, bike.front, colors, turnDeg)
    if (bike.carrier > 0f) drawCarrier(bike, colors)
    val frame = Path().apply {
        line(listOf(bike.rear, bike.seat, bike.headTop, bike.headLow, bike.crank, bike.rear))
        line(listOf(bike.crank, bike.seat))
        line(listOf(bike.headTop, bike.headLow, bike.front))
    }
    drawPath(frame, colors.accent, style = Stroke(FRAME, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (bike.suspension > 0f) {
        val top = lerp(bike.headLow, bike.front, SUSPENSION_FROM)
        val end = lerp(bike.headLow, bike.front, SUSPENSION_TO)
        drawLine(colors.textPrimary, top, end, FRAME + PART, StrokeCap.Round, alpha = bike.suspension)
    }
    if (bike.hinge > 0f) {
        val hinge = lerp(bike.crank, bike.headLow, HINGE_AT)
        drawCircle(colors.textPrimary, FRAME * bike.hinge, hinge)
        drawCircle(colors.accent, FRAME * bike.hinge / 2, hinge)
    }
    drawCockpit(bike, colors)
    drawCrank(bike.crank, colors, turnDeg)
}

private const val SUSPENSION_FROM = 0.12f
private const val SUSPENSION_TO = 0.6f
private const val HINGE_AT = 0.5f

/** Saddle, seat post and handlebar. */
private fun DrawScope.drawCockpit(bike: BikeShape, colors: RideCompColors) {
    val stroke = Stroke(PART, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val saddle = bike.saddle
    val bar = bike.bar
    val parts = Path().apply {
        line(listOf(bike.seat, saddle))
        line(listOf(saddle - Offset(SADDLE_BACK, 0f), saddle + Offset(SADDLE_NOSE, 0f)))
        line(listOf(bike.headTop) + bar.take(2))
        val (bend, drop, end) = bar.drop(2)
        cubicTo(bend.x, bend.y, drop.x, drop.y, end.x, end.y)
    }
    drawPath(parts, colors.textPrimary, style = stroke)
}

private fun DrawScope.drawCrank(center: Offset, colors: RideCompColors, turnDeg: Float) {
    drawCircle(colors.textPrimary, CHAINRING, center, style = Stroke(LINE))
    rotate(CRANK_REST_DEG + turnDeg * 2, center) {
        val arm = Offset(CRANK_LENGTH, 0f)
        drawLine(colors.textPrimary, center - arm, center + arm, LINE, StrokeCap.Round)
    }
    // The pedals stay level while the crank turns.
    listOf(0f, HALF_TURN_DEG).forEach { side ->
        val angle = Math.toRadians((CRANK_REST_DEG + turnDeg * 2 + side).toDouble())
        val pedal = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * CRANK_LENGTH
        drawLine(colors.textPrimary, pedal - Offset(PEDAL, 0f), pedal + Offset(PEDAL, 0f), LINE, StrokeCap.Round)
    }
}

private const val CRANK_REST_DEG = 60f

private fun DrawScope.drawWheel(bike: BikeShape, center: Offset, colors: RideCompColors, turnDeg: Float) {
    // The tyre's outside stays on the ground, whatever its thickness.
    val radius = bike.wheelRadius - bike.tyre / 2
    rotate(turnDeg, center) {
        repeat(SPOKE_LINES) { index ->
            rotate(index * HALF_TURN_DEG / SPOKE_LINES, center) {
                val spoke = Offset(radius, 0f)
                drawLine(colors.disabled, center - spoke, center + spoke, THIN)
            }
        }
        drawCircle(colors.textTertiary, radius, center, style = Stroke(bike.tyre))
        if (bike.tread > 0f) {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(TREAD_ON, TREAD_OFF))
            drawCircle(
                colors.textTertiary,
                radius + bike.tyre / 2,
                center,
                alpha = bike.tread,
                style = Stroke(TREAD_WIDTH * bike.tread, pathEffect = dashes),
            )
        }
    }
    drawCircle(colors.textPrimary, HUB, center)
}

/** Mudguards over both wheels and a rack behind the saddle. */
private fun DrawScope.drawCarrier(bike: BikeShape, colors: RideCompColors) {
    val radius = bike.wheelRadius + GUARD_GAP
    listOf(bike.rear to REAR_GUARD_DEG, bike.front to FRONT_GUARD_DEG).forEach { (center, start) ->
        drawArc(
            color = colors.track,
            startAngle = start,
            sweepAngle = GUARD_SWEEP_DEG * bike.carrier,
            useCenter = false,
            topLeft = center - Offset(radius, radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(LINE, cap = StrokeCap.Round),
        )
    }
    val rackEnd = Offset(bike.rear.x - RACK_LENGTH, bike.rear.y - radius - PART)
    val rackStart = Offset(bike.seat.x - RACK_INSET, rackEnd.y)
    val rack = Path().apply {
        line(listOf(rackStart, rackEnd))
        line(listOf(bike.rear, lerp(rackStart, rackEnd, HINGE_AT)))
    }
    drawPath(rack, colors.textPrimary, bike.carrier, Stroke(LINE, cap = StrokeCap.Round))
}

private const val GUARD_GAP = 5f
private const val REAR_GUARD_DEG = 190f
private const val FRONT_GUARD_DEG = 215f
private const val GUARD_SWEEP_DEG = 110f
private const val RACK_LENGTH = 40f
private const val RACK_INSET = 6f

/** Legs from the rear axle to the floor and the flywheel between them. */
private fun DrawScope.drawTrainer(bike: BikeShape, colors: RideCompColors) {
    val floor = GROUND_START.y
    val spread = Offset(TRAINER_SPREAD * bike.trainer, 0f)
    val foot = Offset(bike.rear.x, floor)
    val legs = Path().apply {
        line(listOf(foot - spread, bike.rear, foot + spread))
        line(listOf(foot - spread, foot + spread))
    }
    drawPath(legs, colors.track, bike.trainer, Stroke(PART, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val flywheel = Offset(bike.rear.x - bike.wheelRadius - FLYWHEEL / 2, floor - FLYWHEEL)
    drawCircle(colors.track, FLYWHEEL * bike.trainer, flywheel, alpha = bike.trainer)
}

private const val TRAINER_SPREAD = 46f
private const val FLYWHEEL = 18f

private fun Path.line(points: List<Offset>) {
    points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
}

@ThemePreviews
@Composable
private fun BikeArtPreview() {
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
            ActivityKind.entries.forEach { BikeArt(it, description = it.name) }
        }
    }
}
