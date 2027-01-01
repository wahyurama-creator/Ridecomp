package com.ridecomp.feature.training.viewmodel

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.events.ShareEvent
import com.ridecomp.core.engine.share.EditHistory
import com.ridecomp.core.engine.share.PacedLine
import com.ridecomp.core.engine.share.SavedShareStyle
import com.ridecomp.core.engine.share.ShareCardConfig
import com.ridecomp.core.engine.share.ShareCardLine
import com.ridecomp.core.engine.share.ShareCategory
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.engine.share.ShareElement
import com.ridecomp.core.engine.share.ShareNeed
import com.ridecomp.core.engine.share.SharePhoto
import com.ridecomp.core.engine.share.ShareStat
import com.ridecomp.core.engine.share.ShareStyle
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.DeleteShareStyleUseCase
import com.ridecomp.core.usecase.LoadShareCardUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveShareEventsUseCase
import com.ridecomp.core.usecase.ObserveShareStylesUseCase
import com.ridecomp.core.usecase.SaveShareCardUseCase
import com.ridecomp.core.usecase.SaveShareStyleUseCase
import com.ridecomp.core.usecase.ShareCardData
import com.ridecomp.core.usecase.ShareCardImageUseCase
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.ui.map.MapPoint
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import java.io.ByteArrayOutputStream
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What happens with the finished card. */
sealed interface ShareAction {
    /** The Android share sheet. */
    data object Share : ShareAction

    /** "Simpan": the document the rider picked, or straight to the gallery when null (Android 10+). */
    data class Save(val uri: String? = null) : ShareAction
}

/** Shown once above the buttons. */
enum class ShareMessage { SAVED, FAILED, PHOTO_FAILED }

/** Loads the rider's photo upright, its longest side at most [maxSidePx] (memory, MEM-06). */
fun interface SharePhotoLoader {
    suspend fun load(uri: String, maxSidePx: Int): ImageBitmap?
}

/** The ride's line as drawn, and with its coordinates to place the map; both without the hidden ends. */
@Immutable
data class ShareLine(
    val line: PacedLine = PacedLine(emptyList()),
    val trail: ImmutableList<MapPoint> = persistentListOf(),
)

/** One card of the gallery; the event designs are there once for every event of the ride, by its id. */
@Immutable
data class GalleryCard(val design: ShareDesign, val eventId: String? = null)

@Immutable
data class ShareCardUiState(
    val data: ShareCardData? = null,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    /** Privacy (§11): the line without its first and last 500 m, and the whole line. */
    val trimmedLine: ShareLine = ShareLine(),
    val wholeLine: ShareLine = ShareLine(),
    /** Online tiles when allowed, else offline regions. */
    val isMapOnline: Boolean = false,
    val mapRegions: ImmutableList<String> = persistentListOf(),
    /** The events this ride belongs to (T39.6b). */
    val events: ImmutableList<ShareEvent> = persistentListOf(),
    /** The gallery's filter; null = all. */
    val category: ShareCategory? = null,
    /** The card being edited; null = the gallery. */
    val card: GalleryCard? = null,
    /** Undo steps of every card opened while this page is open. */
    val edits: Map<GalleryCard, EditHistory<ShareStyle>> = emptyMap(),
    /** What a card that was not opened yet takes over: format, title, privacy and photo. */
    val lastStyle: ShareStyle = ShareStyle(),
    val photo: ImageBitmap? = null,
    val photoUri: String? = null,
    val selected: ShareElement? = null,
    val savedStyles: ImmutableList<SavedShareStyle> = persistentListOf(),
    /** The card is being drawn for this action; nothing can change meanwhile. */
    val pending: ShareAction? = null,
    val message: ShareMessage? = null,
    /** Android 10+: "Simpan" needs no question where to. */
    val canSaveToGallery: Boolean = false,
    val isMissing: Boolean = false,
) {
    val isBusy: Boolean get() = pending != null

    /** The look asks for another photo than the one in memory. */
    val isPhotoLoading: Boolean get() = style.photo?.let { it.uri != photoUri } == true

    val design: ShareDesign? get() = card?.design

    /** The cards this ride has the data for, those of the events first. */
    val available: ImmutableList<GalleryCard>
        get() {
            val has = data?.let(::needs) ?: return persistentListOf()
            val ofAnEvent = ShareDesign.available(has + ShareNeed.EVENT).filter { ShareNeed.EVENT in it.needs }
            val ofEvents = events.flatMap { event ->
                ofAnEvent.map { GalleryCard(it, event.event.id) }.filterNot { event.isOver && isLocked(it) }
            }
            return (ofEvents + ShareDesign.available(has).map(::GalleryCard)).toImmutableList()
        }

    /** [available] within the chosen category. */
    val gallery: ImmutableList<GalleryCard>
        get() = available.filter { category == null || it.design.category == category }.toImmutableList()

    /** The cards of [gallery] that can be opened. */
    val pile: List<GalleryCard> get() = gallery.filterNot(::isLocked)

    val stats: List<ShareStat> get() = data?.shareStats().orEmpty()

    val style: ShareStyle get() = card?.let(::styleOf) ?: lastStyle
    val canUndo: Boolean get() = edits[card]?.canUndo == true
    val canRedo: Boolean get() = edits[card]?.canRedo == true

    fun styleOf(card: GalleryCard): ShareStyle = edits[card]?.present ?: lastStyle.inheritedBy(card.design)

    fun eventOf(card: GalleryCard): ShareEvent? = events.find { it.event.id == card.eventId }

    /** The result of an event is a reward: it opens with its challenge. */
    fun isLocked(card: GalleryCard): Boolean =
        card.design == ShareDesign.EVENT_RESULT && eventOf(card)?.doneAtMs == null

    fun lineOf(style: ShareStyle): ShareLine = if (style.isEndsHidden) trimmedLine else wholeLine

    /** The [count] cards after [from] in the pile; the pile goes round. */
    fun following(from: GalleryCard, count: Int): List<GalleryCard> {
        val cards = pile
        val at = cards.indexOf(from)
        return if (at < 0) emptyList() else (1..minOf(count, cards.size - 1)).map { cards[(at + it) % cards.size] }
    }

    private fun needs(data: ShareCardData): Set<ShareNeed> = buildSet {
        val splits = if (unitSystem == UnitSystem.METRIC) data.details.splitsKm else data.details.splitsMi
        if (trimmedLine.line.points.size >= 2) add(ShareNeed.ROUTE)
        if (data.details.elevationM.count { it != null } >= 2) add(ShareNeed.ELEVATION)
        if (splits.size >= MIN_SPLITS) add(ShareNeed.SPLITS)
        if (data.details.record != null) add(ShareNeed.RECORD)
        if (trimmedLine.trail.size >= 2 && (isMapOnline || mapRegions.isNotEmpty())) add(ShareNeed.MAP)
    }

    private companion object {
        /** Fewer splits than this say nothing in a chart. */
        const val MIN_SPLITS = 3
    }
}

/** The first look of a design the rider opens after editing another one. */
private fun ShareStyle.inheritedBy(design: ShareDesign): ShareStyle = ShareStyle(
    format = format,
    title = title,
    isEndsHidden = isEndsHidden,
    photo = photo?.let { newPhoto(it.uri, design) },
)

/** A full card keeps its colour over the photo; everywhere else the photo is shown as it is. */
private fun newPhoto(uri: String, design: ShareDesign) =
    SharePhoto(uri, blendPercent = if (design.category == ShareCategory.CARD) CARD_BLEND_PERCENT else 0)

/** Statistics with data: heart rate and power only when measured (estimated power never shows, §11). */
internal fun ShareCardData.shareStats(): List<ShareStat> = ShareStat.entries.filter { stat ->
    val totals = activity.totals
    when (stat) {
        ShareStat.DISTANCE, ShareStat.TIME, ShareStat.AVG_SPEED -> true
        ShareStat.ASCENT -> totals.ascentM > 0 || details.elevationM.any { it != null }
        ShareStat.AVG_HEART_RATE -> totals.avgHeartRateBpm != null
        ShareStat.AVG_POWER -> totals.avgPowerW != null
        ShareStat.CALORIES -> totals.calories != null
    }
}

sealed interface ShareCardUiEvent {
    /** Changes the look of the open design, or steps through its changes. */
    sealed interface StyleEvent : ShareCardUiEvent

    data class SetCategory(val category: ShareCategory?) : ShareCardUiEvent

    /** Opens a card from the gallery. */
    data class Open(val card: GalleryCard) : ShareCardUiEvent

    data object BackToGallery : ShareCardUiEvent

    /** The front card was thrown away: it goes to the back of the pile. */
    data object NextDesign : ShareCardUiEvent

    data object PreviousDesign : ShareCardUiEvent

    /**
     * Any change of the look. Changes with the same [gesture] in a row are one undo step until
     * [EndGesture], so a drag is undone at once.
     */
    class Edit(val gesture: String? = null, val change: ShareStyle.() -> ShareStyle) : StyleEvent

    data object EndGesture : StyleEvent

    data object Undo : StyleEvent

    data object Redo : StyleEvent

    data object Reset : StyleEvent

    data class Select(val element: ShareElement?) : ShareCardUiEvent

    /** A photo picked with the Photo Picker (no permission needed). */
    data class PhotoPicked(val uri: String) : ShareCardUiEvent

    data class SaveStyle(val name: String) : ShareCardUiEvent

    data class UseStyle(val saved: SavedShareStyle) : StyleEvent

    data class DeleteStyle(val name: String) : ShareCardUiEvent

    /** Share or save: the card is drawn at full size, then [Drawn]. */
    data class Export(val action: ShareAction) : ShareCardUiEvent

    /** The card at its real pixel size; null when it could not be drawn. */
    data class Drawn(val image: ImageBitmap?) : ShareCardUiEvent
}

/** Use cases of the share page. */
data class ShareCardUseCases(
    val load: LoadShareCardUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
    val share: ShareCardImageUseCase,
    val save: SaveShareCardUseCase,
    val observeMapTiles: ObserveMapTilesUseCase,
    val observeStyles: ObserveShareStylesUseCase,
    val saveStyle: SaveShareStyleUseCase,
    val deleteStyle: DeleteShareStyleUseCase,
    val observeEvents: ObserveShareEventsUseCase,
)

class ShareCardViewModel(
    activityId: Long,
    private val useCases: ShareCardUseCases,
    private val photos: SharePhotoLoader,
    private val dispatchers: DispatcherProvider,
) : UdfViewModel<ShareCardUiState, ShareCardUiEvent, NoEffect>(
    ShareCardUiState(canSaveToGallery = useCases.save.canSaveToGallery),
) {
    private var photoLoading: Job? = null

    init {
        viewModelScope.launch {
            val data = useCases.load(activityId)
            if (data == null) {
                updateState { copy(isMissing = true) }
                return@launch
            }
            val (trimmed, whole) = withContext(dispatchers.default) { data.line(true) to data.line(false) }
            updateState { copy(data = data, trimmedLine = trimmed, wholeLine = whole) }
        }
        viewModelScope.launch {
            useCases.observeSettings().collect { settings -> updateState { copy(unitSystem = settings.unitSystem) } }
        }
        viewModelScope.launch {
            useCases.observeMapTiles().collect { tiles ->
                updateState { copy(isMapOnline = tiles.isOnline, mapRegions = tiles.regionPaths.toImmutableList()) }
            }
        }
        viewModelScope.launch {
            useCases.observeEvents(activityId).collect { events ->
                updateState { copy(events = events.toImmutableList()) }
            }
        }
        viewModelScope.launch {
            useCases.observeStyles().collect { styles -> updateState { copy(savedStyles = styles.toImmutableList()) } }
        }
    }

    private fun ShareCardData.line(isEndsHidden: Boolean) = ShareLine(
        ShareCardLine.paced(line, isEndsHidden),
        ShareCardLine.trimmed(line, isEndsHidden).map { MapPoint(it.latDeg, it.lonDeg) }.toImmutableList(),
    )

    @Suppress("CyclomaticComplexMethod") // One line per event, exhaustive so none is missed.
    override fun onEvent(event: ShareCardUiEvent) {
        // The card is being drawn: nothing changes, so the image matches the preview.
        if (currentState.isBusy && event !is ShareCardUiEvent.Drawn) return
        when (event) {
            is ShareCardUiEvent.SetCategory -> updateState { copy(category = event.category) }
            is ShareCardUiEvent.Open -> if (!currentState.isLocked(event.card)) open(event.card)
            ShareCardUiEvent.BackToGallery -> updateState { copy(card = null, selected = null, message = null) }
            ShareCardUiEvent.NextDesign -> step(1)
            ShareCardUiEvent.PreviousDesign -> step(currentState.pile.size)
            is ShareCardUiEvent.StyleEvent -> edit(event)
            is ShareCardUiEvent.Select -> updateState { copy(selected = event.element) }
            is ShareCardUiEvent.PhotoPicked -> pick(event.uri)
            is ShareCardUiEvent.SaveStyle -> saveStyle(event.name)
            is ShareCardUiEvent.DeleteStyle -> deleteStyle(event.name)
            is ShareCardUiEvent.Export -> export(event.action)
            is ShareCardUiEvent.Drawn -> finish(event.image)
        }
    }

    private fun open(card: GalleryCard) {
        updateState {
            val history = (edits[card] ?: EditHistory(styleOf(card))).endGesture()
            copy(
                card = card,
                edits = edits + (card to history),
                lastStyle = history.present,
                selected = null,
                message = null,
            )
        }
        loadPhoto()
    }

    /** The pile goes round, so its whole length forward ends one design back. */
    private fun step(count: Int) {
        currentState.card?.let { currentState.following(it, count) }?.lastOrNull()?.let(::open)
    }

    private fun edit(event: ShareCardUiEvent.StyleEvent) {
        val card = currentState.card ?: return
        updateState {
            val history = edits[card] ?: EditHistory(styleOf(card))
            val next = when (event) {
                is ShareCardUiEvent.Edit -> history.edit(event.change(history.present), event.gesture)
                is ShareCardUiEvent.UseStyle -> history.edit(event.saved.applyTo(history.present, card.design))
                ShareCardUiEvent.Reset -> history.edit(ShareStyle())
                ShareCardUiEvent.EndGesture -> history.endGesture()
                ShareCardUiEvent.Undo -> history.undo()
                ShareCardUiEvent.Redo -> history.redo()
            }
            copy(edits = edits + (card to next), lastStyle = next.present, message = null)
        }
        loadPhoto()
    }

    /** The photo is loaded first, so a broken file never becomes a step. */
    private fun pick(uri: String) {
        photoLoading?.cancel()
        photoLoading = viewModelScope.launch {
            val photo = load(uri)
            val design = currentState.design
            when {
                photo == null -> updateState { copy(message = ShareMessage.PHOTO_FAILED) }
                design != null -> {
                    updateState { copy(photo = photo, photoUri = uri) }
                    onEvent(
                        ShareCardUiEvent.Edit { copy(photo = this.photo?.copy(uri = uri) ?: newPhoto(uri, design)) },
                    )
                }
            }
        }
    }

    /** Undo, redo or another design can ask for a photo that is not the one in memory. */
    private fun loadPhoto() {
        val uri = currentState.style.photo?.uri ?: return
        if (uri == currentState.photoUri) return
        photoLoading?.cancel()
        photoLoading = viewModelScope.launch {
            val photo = load(uri)
            // Meanwhile the rider may have moved on to a look with another photo.
            if (currentState.style.photo?.uri != uri) return@launch
            updateState {
                copy(photo = photo, photoUri = uri, message = if (photo == null) ShareMessage.PHOTO_FAILED else message)
            }
        }
    }

    private suspend fun load(uri: String): ImageBitmap? =
        runCatchingCancellable { photos.load(uri, ShareCardConfig.STORY_HEIGHT_PX) }.getOrNull()

    private fun saveStyle(name: String) {
        val design = currentState.design ?: return
        if (name.isBlank()) return
        val style = currentState.style
        viewModelScope.launch { useCases.saveStyle(SavedShareStyle(name, design, style)) }
    }

    private fun deleteStyle(name: String) {
        viewModelScope.launch { useCases.deleteStyle(name) }
    }

    /** Only what is on the page can be drawn: after a restart by the system the gallery is open. */
    private fun export(action: ShareAction) {
        if (currentState.data == null || currentState.design == null || currentState.isPhotoLoading) return
        updateState { copy(pending = action, message = null) }
    }

    /** A failure (memory, storage, no app to share with) is shown, never a crash; the buttons come back. */
    private fun finish(image: ImageBitmap?) {
        val action = currentState.pending ?: return
        viewModelScope.launch {
            val isDone = runCatchingCancellable {
                val png = encodePng(requireNotNull(image) { "Card not drawn" })
                when (action) {
                    ShareAction.Share -> useCases.share(png).let { true }
                    is ShareAction.Save -> useCases.save(action.uri, png)
                }
            }.getOrNull() == true
            val message = when {
                !isDone -> ShareMessage.FAILED
                action is ShareAction.Save -> ShareMessage.SAVED
                else -> null
            }
            updateState { copy(pending = null, message = message) }
        }
    }

    private suspend fun encodePng(image: ImageBitmap): ByteArray = withContext(dispatchers.default) {
        ByteArrayOutputStream().use { out ->
            image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
            out.toByteArray()
        }
    }
}

/** The card's own colour stays clearly visible over a new photo (mockup). */
private const val CARD_BLEND_PERCENT = 70

/** PNG is lossless; the value is ignored by the encoder but required by the API. */
private const val PNG_QUALITY = 100
