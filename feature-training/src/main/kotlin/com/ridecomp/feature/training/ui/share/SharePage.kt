package com.ridecomp.feature.training.ui.share

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.share.ShareCardConfig
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareFormat
import com.ridecomp.core.engine.share.ShareStyle
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.cardFileName
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.feature.training.R
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareAction
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import com.ridecomp.feature.training.viewmodel.ShareCardUiState
import com.ridecomp.feature.training.viewmodel.ShareCardViewModel
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.EventPictureKind
import com.ridecomp.ui.component.LocalEventPictures
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.map.rememberRouteSnapshot
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.theme.ThemeMode
import kotlin.coroutines.CoroutineContext
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

/** Draws any card of this ride as the page currently has it. */
@Stable
internal class CardSource(
    val renderer: CardRenderer,
    val state: ShareCardUiState,
    val facts: CardFacts,
    private val maps: Map<ShareDesign, CardMap?>,
    private val eventPictures: Map<Pair<String, EventPictureKind>, ImageBitmap>,
    /** Few at a time: a picture is several megabytes while it is made. */
    val background: CoroutineContext,
) {
    fun input(card: GalleryCard, style: ShareStyle = state.styleOf(card)): CardInput = CardInput(
        design = card.design,
        style = style,
        facts = facts,
        icons = renderer.icons,
        line = state.lineOf(style).line,
        photo = state.photo.takeIf { style.photo != null && style.photo?.uri == state.photoUri },
        map = maps[card.design].takeIf {
            // One map is kept, made for the open look.
            style.format == state.style.format && style.isEndsHidden == state.style.isEndsHidden
        },
        event = state.eventOf(card)?.let { shared ->
            val id = shared.event.id
            val picture = eventPictures[id to style.format.eventPicture]
            CardEvent(shared, facts.language, picture, eventPictures[id to EventPictureKind.BADGE])
        },
    )
}

private val ShareFormat.eventPicture: EventPictureKind
    get() = if (this == ShareFormat.SQUARE) EventPictureKind.SQUARE else EventPictureKind.STORY

/** Share page (Phase 34, 12-FEATURE-SPECS §11): the gallery, then the chosen design with its settings. */
@Composable
fun ShareCardRoute(
    activityId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ShareCardViewModel = koinViewModel(key = "share-$activityId") { parametersOf(activityId) },
    dispatchers: DispatcherProvider = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.onEvent(ShareCardUiEvent.PhotoPicked(it.toString())) }
    }
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ShareCardConfig.MIME_TYPE),
    ) { uri -> uri?.let { viewModel.onEvent(ShareCardUiEvent.Export(ShareAction.Save(it.toString()))) } }
    val source = rememberCardSource(state, remember(dispatchers) { dispatchers.default.limitedParallelism(DRAWERS) })
    // Dark in both app themes: the cards are the only colour on the page.
    RideCompTheme(themeMode = ThemeMode.DARK) {
        LightSystemIcons()
        ShareCardScreen(
            state = state,
            source = source,
            actions = ShareCardActions(
                onEvent = viewModel::onEvent,
                onBack = onBack,
                onPickPhoto = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onSave = {
                    if (state.canSaveToGallery) {
                        viewModel.onEvent(ShareCardUiEvent.Export(ShareAction.Save()))
                    } else {
                        documentPicker.launch(cardFileName(state.data?.activity?.startedAtMs ?: 0L))
                    }
                },
            ),
            modifier = modifier,
        )
    }
    if (source != null) CardExport(source, viewModel::onEvent)
}

/** What the page can ask for. */
internal class ShareCardActions(
    val onEvent: (ShareCardUiEvent) -> Unit,
    val onBack: () -> Unit,
    val onPickPhoto: () -> Unit,
    val onSave: () -> Unit,
)

@Composable
internal fun ShareCardScreen(
    state: ShareCardUiState,
    source: CardSource?,
    actions: ShareCardActions,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = state.design != null) { actions.onEvent(ShareCardUiEvent.BackToGallery) }
    when {
        state.isMissing -> ScreenScaffold(
            modifier = modifier.pageColor(RideCompTheme.colors.bg),
            title = stringResource(R.string.share_title),
            onBack = actions.onBack,
            backLabel = stringResource(R.string.segment_back),
        ) { EmptyState(message = stringResource(R.string.share_missing)) }
        source == null -> Box(modifier.fillMaxSize().pageColor(RideCompTheme.colors.bg))
        state.card == null -> ShareGallery(source, actions, modifier)
        else -> ShareEditor(source, state.card, actions, modifier)
    }
}

/** Fills the page and the system bars around it, which the app's scaffold leaves out. */
internal fun Modifier.pageColor(color: Color): Modifier = drawBehind {
    val bars = BARS.toPx()
    drawRect(color, Offset(-bars, -bars), Size(size.width + 2 * bars, size.height + 2 * bars))
}

/** Shrinks the page when the title is typed; the app's scaffold already kept clear of the navigation bar. */
@Composable
internal fun Modifier.aboveKeyboard(): Modifier = consumeWindowInsets(WindowInsets.navigationBars).imePadding()

/** Fills the lower half and the navigation bar under it, for a sheet with rounded top corners. */
internal fun Modifier.downToTheEdge(color: Color): Modifier = drawBehind {
    drawRect(color, Offset(0f, size.height / 2), Size(size.width, size.height / 2 + BARS.toPx()))
}

@Composable
private fun rememberCardSource(state: ShareCardUiState, background: CoroutineContext): CardSource? {
    val context = LocalContext.current
    val resources = LocalResources.current
    val renderer = remember(context) { CardRenderer(context) }
    val data = state.data ?: return null
    val facts = remember(data, state.unitSystem, resources, resources.configuration) {
        CardFacts(data, state.unitSystem, resources)
    }
    val maps = mapOf(
        ShareDesign.MAP_LIGHT to rememberCardMap(state, isDark = false),
        ShareDesign.MAP_DARK to rememberCardMap(state, isDark = true),
    )
    val eventPictures = rememberEventPictures(state)
    return remember(renderer, state, facts, maps, eventPictures, background) {
        CardSource(renderer, state, facts, maps, eventPictures, background)
    }
}

/** The pictures the event cards on the page need, each in the size it has now; the others are let go (MEM-06). */
@Composable
private fun rememberEventPictures(state: ShareCardUiState): Map<Pair<String, EventPictureKind>, ImageBitmap> {
    val pictures = LocalEventPictures.current
    val open = state.card
    val shown = if (open == null) state.gallery else listOf(open) + state.following(open, CARDS_BEHIND)
    // The saved looks are shown on the open card, each in its own size.
    val saved = if (open == null) emptyList() else state.savedStyles.map { open to it.style.format }
    val wanted = (shown.map { it to state.styleOf(it).format } + saved).flatMap { (card, format) ->
        val id = card.eventId ?: return@flatMap emptyList()
        listOf(id to format.eventPicture, id to EventPictureKind.BADGE)
    }.toSet()
    val loaded by produceState(emptyMap(), pictures, wanted) {
        value = wanted.mapNotNull { key ->
            (value[key] ?: pictures?.load(key.first, key.second))?.let { key to it }
        }.toMap()
    }
    return loaded
}

/** The map picture, made once per format and only when it can be seen (D-90 rules); null until it is ready. */
@Composable
private fun rememberCardMap(state: ShareCardUiState, isDark: Boolean): CardMap? {
    val isWanted = state.pile.any { it.design.category == ShareCategory.MAP }
    val style = state.style
    val panel = if (style.format == ShareFormat.SQUARE) MAP_PANEL_SQUARE else MAP_PANEL_STORY
    val snapshot = rememberRouteSnapshot(
        if (isWanted) state.lineOf(style).trail else persistentListOf(),
        state.isMapOnline,
        state.mapRegions,
        style.format.widthPx,
        style.format.heightPx,
        isDark = isDark,
        coveredShare = panel * style.format.widthPx / CARD_WIDTH / style.format.heightPx,
    )
    val credit = stringResource(
        if (state.isMapOnline) UiR.string.map_attribution_online else UiR.string.map_attribution,
    )
    return remember(snapshot, credit) { snapshot?.let { CardMap(it, credit) } }
}

/** Draws the card at its real size when it is shared or saved. */
@Composable
private fun CardExport(source: CardSource, onEvent: (ShareCardUiEvent) -> Unit) {
    val card = source.state.card ?: return
    val pending = source.state.pending ?: return
    LaunchedEffect(pending) {
        val input = source.input(card)
        val image = runCatchingCancellable {
            withContext(source.background) { source.renderer.render(input, input.style.format.widthPx) }
        }.getOrNull()
        onEvent(ShareCardUiEvent.Drawn(image))
    }
}

/** White status bar icons on this dark page, whatever the app theme. */
@Composable
private fun LightSystemIcons() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val (status, navigation) = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

/** Taller than any system bar. */
private val BARS = 200.dp
private const val DRAWERS = 2
