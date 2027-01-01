package com.ridecomp.feature.training.ui.share

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.SharePageColors
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The chosen card on top of the next two. Thrown to either side it flies off and goes to the back of the pile;
 * let go too early it springs back. Compose ends the animations at once when the phone has them turned off.
 */
@Composable
internal fun CardStack(
    source: CardSource,
    front: GalleryCard,
    onEvent: (ShareCardUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    /** Over the front card, exactly as large. It takes the finger, so the card cannot be thrown meanwhile. */
    overlay: (@Composable (CardScene) -> Unit)? = null,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val pile = listOf(front) + source.state.following(front, CARDS_BEHIND)
        val top = RideCompDimens.shareStackPeek * CARDS_BEHIND
        val format = source.state.style.format
        val ratio = format.widthPx.toFloat() / format.heightPx
        val width = minOf(maxWidth - RideCompDimens.shareStackMargin * 2, (maxHeight - top) * ratio)
        if (width < MIN_WIDTH) return@BoxWithConstraints
        val cardSize = DpSize(width, width / ratio)
        val widthPx = with(LocalDensity.current) { width.toPx() }
        val offset = remember(front) { Animatable(Offset.Zero, Offset.VectorConverter) }
        val canThrow = overlay == null && pile.size > 1 && !source.state.isBusy
        for (index in pile.indices.reversed()) {
            val card = pile[index]
            key(card) {
                Box(
                    Modifier
                        .offset(y = top)
                        .size(cardSize)
                        .graphicsLayer {
                            if (index == 0) {
                                translationX = offset.value.x
                                translationY = offset.value.y
                                rotationZ = MAX_TILT * offset.value.x / size.width
                            } else {
                                // The cards behind move up as the front one leaves.
                                val gone = (abs(offset.value.x) / size.width / THROW_SHARE).coerceAtMost(1f)
                                val depth = index - gone
                                transformOrigin = TransformOrigin(HALF, 0f)
                                scaleX = 1 - depth * DEPTH_SCALE
                                scaleY = scaleX
                                translationY = -depth * RideCompDimens.shareStackPeek.toPx()
                            }
                        }
                        .then(
                            if (index == 0) {
                                Modifier.frontCard(source, card, onEvent, canThrow, offset, widthPx)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    LiveCard(source, card, overlay = overlay?.takeIf { index == 0 })
                }
            }
        }
    }
}

@Composable
private fun Modifier.frontCard(
    source: CardSource,
    card: GalleryCard,
    onEvent: (ShareCardUiEvent) -> Unit,
    canThrow: Boolean,
    offset: Animatable<Offset, *>,
    widthPx: Float,
): Modifier {
    val scope = rememberCoroutineScope()
    val name = stringResource(R.string.share_card_description, source.nameOf(card))
    val next = stringResource(R.string.share_next_design)
    val previous = stringResource(R.string.share_previous_design)
    val described = semantics {
        contentDescription = name
        if (canThrow) {
            customActions = listOf(
                CustomAccessibilityAction(next) { onEvent(ShareCardUiEvent.NextDesign).let { true } },
                CustomAccessibilityAction(previous) { onEvent(ShareCardUiEvent.PreviousDesign).let { true } },
            )
        }
    }
    if (!canThrow) return described
    return described.pointerInput(card, widthPx) {
        val velocity = VelocityTracker()
        detectDragGestures(
            onDragStart = { velocity.resetTracking() },
            onDragCancel = { scope.launch { offset.animateTo(Offset.Zero) } },
            onDragEnd = {
                val speed = velocity.calculateVelocity().x
                val at = offset.value.x
                val isThrown = abs(at) > widthPx * THROW_SHARE || (abs(speed) > THROW_SPEED && sign(speed) == sign(at))
                scope.launch {
                    if (isThrown) {
                        offset.animateTo(Offset(sign(at) * widthPx * FAR_AWAY, offset.value.y))
                        onEvent(ShareCardUiEvent.NextDesign)
                    } else {
                        offset.animateTo(Offset.Zero)
                    }
                }
            },
            onDrag = { change, amount ->
                change.consume()
                // The card itself moves, so the finger's place is measured against the page.
                velocity.addPosition(change.uptimeMillis, offset.value + amount)
                scope.launch { offset.snapTo(offset.value + amount) }
            },
        )
    }
}

/** The card itself, drawn directly so it follows every change at once (D-302). */
@Composable
internal fun LiveCard(
    source: CardSource,
    card: GalleryCard,
    modifier: Modifier = Modifier,
    overlay: (@Composable (CardScene) -> Unit)? = null,
) {
    val input = source.input(card)
    val blurred = rememberBlur(source, input)
    val measurer = remember(source.renderer) { source.renderer.measurer(TEXT_CACHE) }
    val scene = remember(input, blurred) { layoutCard(input.copy(blurred = blurred), measurer) }
    val corner = CardScene.cardRadius(input.style)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val shape = RoundedCornerShape(maxWidth * (corner / CARD_WIDTH))
        val isBare = card.design.isTransparent && input.photo == null
        val edge = Modifier.border(RideCompDimens.borderThin, SharePageColors.CardEdge, shape)
        Canvas(
            Modifier.fillMaxSize().then(edge).clip(shape).then(if (isBare) Modifier.checkerboard() else Modifier),
        ) {
            scene.drawOn(this)
        }
        overlay?.invoke(scene)
    }
}

/** What the glass shows. Made again off the main thread; while a slider moves only the newest value counts. */
@Composable
private fun rememberBlur(source: CardSource, input: CardInput): ImageBitmap? {
    if (!input.design.needsBlur) return null
    var blurred by remember { mutableStateOf<ImageBitmap?>(null) }
    val current by rememberUpdatedState(input)
    LaunchedEffect(source.renderer, source.background) {
        snapshotFlow { current.behindGlass() }.distinctUntilChanged().conflate().collect { behind ->
            runCatchingCancellable { withContext(source.background) { source.renderer.blur(behind) } }
                .onSuccess { blurred = it }
        }
    }
    return blurred
}

/** The same for every change that the blurred picture does not show. */
private fun CardInput.behindGlass(): CardInput = copy(
    style = style.copy(
        title = null,
        stats = null,
        placements = emptyMap(),
        darkPercent = 0,
        cardCornerPercent = 0,
        contentCornerPercent = 0,
    ),
)

internal const val CARDS_BEHIND = 2
private const val HALF = 0.5f
private const val DEPTH_SCALE = 0.07f

/** Degrees at one card width. */
private const val MAX_TILT = 14f

/** Dragged this share of its width, the card is thrown when it is let go. */
private const val THROW_SHARE = 0.3f

/** Pixels per second of a quick flick. */
private const val THROW_SPEED = 900f

/** Card widths from the middle at which a thrown card is out of sight. */
private const val FAR_AWAY = 1.7f
private const val TEXT_CACHE = 64
private val MIN_WIDTH = 40.dp
