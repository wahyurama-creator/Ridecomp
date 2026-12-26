package com.ridecomp.feature.settings.viewmodel

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.ridecomp.core.engine.map.MapCacheLimit
import com.ridecomp.core.engine.map.MapDetailAdvice
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapImportError
import com.ridecomp.core.engine.map.MapPack
import com.ridecomp.core.engine.map.MapRegionMatch
import com.ridecomp.core.engine.map.MapRegionSearch
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.OfflineMap
import com.ridecomp.core.engine.map.OfflineMapLimit
import com.ridecomp.core.engine.map.OnlineMapMode
import com.ridecomp.core.engine.map.Province
import com.ridecomp.core.engine.map.ProvinceDownload
import com.ridecomp.core.usecase.ClearMapCacheUseCase
import com.ridecomp.core.usecase.DeleteMapRegionUseCase
import com.ridecomp.core.usecase.DeleteOfflineMapUseCase
import com.ridecomp.core.usecase.GetFreeStorageUseCase
import com.ridecomp.core.usecase.GetMapCacheInfoUseCase
import com.ridecomp.core.usecase.GetMapDetailAdviceUseCase
import com.ridecomp.core.usecase.HasBarometerUseCase
import com.ridecomp.core.usecase.ImportOfflineMapUseCase
import com.ridecomp.core.usecase.MapPackDownloads
import com.ridecomp.core.usecase.ObserveMapMobileDataUseCase
import com.ridecomp.core.usecase.ObserveOfflineMapsUseCase
import com.ridecomp.core.usecase.ObserveProvincesUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.SaveRideSettingsUseCase
import com.ridecomp.core.usecase.SetMapCacheLimitUseCase
import com.ridecomp.core.usecase.SetMapMobileDataUseCase
import com.ridecomp.core.util.Outcome
import com.ridecomp.ui.udf.NoEffect
import com.ridecomp.ui.udf.UdfViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Immutable
data class OfflineMapsUiState(
    val maps: ImmutableList<OfflineMap> = persistentListOf(),
    val freeBytes: Long? = null,
    val isImporting: Boolean = false,
    val error: MapImportError? = null,
    val deleteCandidate: OfflineMap? = null,
    val isLoaded: Boolean = false,
    /** When the online map may load tiles (D-90). */
    val onlineMapMode: OnlineMapMode = OnlineMapMode.ALWAYS,
    /** Space the tile cache uses now (T11.11); null until read. */
    val cacheBytes: Long? = null,
    /** The cache holds tiles; "clear" is offered only then. */
    val hasCachedTiles: Boolean = false,
    val cacheLimit: MapCacheLimit = MapCacheLimit.DEFAULT,
    /** Space all offline maps may use (T11.14). */
    val offlineMapLimit: OfflineMapLimit = OfflineMapLimit.DEFAULT,
    val isClearCacheAsked: Boolean = false,
    val isClearingCache: Boolean = false,
    val isMobileDataAllowed: Boolean = false,
    /** How much the maps name (T27.7). */
    val mapDetail: MapDetailChoice = MapDetailChoice.DEFAULT,
    /** What this phone can handle; null until read. */
    val mapDetailAdvice: MapDetailAdvice? = null,
    /** Map, climb data and place names per province (T27.4, T27.7). */
    val provinces: ProvincesUiState = ProvincesUiState(),
) {
    /** Maps, climb data and place names share one limit. */
    val usedBytes: Long
        get() = maps.sumOf { it.sizeBytes } +
            provinces.all.sumOf { (it.climbs?.storedBytes ?: 0L) + (it.places?.storedBytes ?: 0L) }

    /** Imported files only: downloaded province maps are listed with their province. */
    val importedMaps: List<OfflineMap>
        get() {
            val packNames = provinces.all.flatMap { it.map?.region?.files.orEmpty() }.map { it.mapName }.toSet()
            return maps.filterNot { it.name in packNames }
        }
}

/** The provinces (T27.4, D-258): search, or the rider's and stored ones with the rest behind "more". */
@Immutable
data class ProvincesUiState(
    /** By name, the rider's province first. */
    val all: ImmutableList<Province> = persistentListOf(),
    val hasBarometer: Boolean = false,
    val query: String = "",
    val isExpanded: Boolean = false,
    /** The province the rider picks a [ProvinceDownload] for. */
    val choice: Province? = null,
    val deleteCandidate: Province? = null,
) {
    /** One download at a time: the others wait until it is done or cancelled. */
    val isDownloading: Boolean get() = all.any { it.download is MapDownload.Running }

    /** Provinces shown without asking for more: here and stored, and while the list is closed also downloads. */
    val top: List<Province>
        get() = all.filter { it.isHere || it.stored.isNotEmpty() || (!isExpanded && it.download != null) }

    val others: List<Province> get() = all - top.toSet()

    val isSearching: Boolean get() = query.any { it.isLetterOrDigit() }

    val matches: List<MapRegionMatch> get() = MapRegionSearch.find(query, all)
}

sealed interface OfflineMapsUiEvent {
    /** A document was picked with SAF; [fallbackName] names it when its own name is unusable. */
    data class Import(val uri: String, val fallbackName: String) : OfflineMapsUiEvent

    data class AskDelete(val map: OfflineMap) : OfflineMapsUiEvent

    data object ConfirmDelete : OfflineMapsUiEvent

    data object DismissDelete : OfflineMapsUiEvent

    data object ErrorShown : OfflineMapsUiEvent

    data class OnlineMode(val mode: OnlineMapMode) : OfflineMapsUiEvent

    data class CacheLimit(val limit: MapCacheLimit) : OfflineMapsUiEvent

    data class OfflineLimit(val limit: OfflineMapLimit) : OfflineMapsUiEvent

    /** The screen is in front again: battery saver may have changed. */
    data object Resumed : OfflineMapsUiEvent

    data object AskClearCache : OfflineMapsUiEvent

    data object ConfirmClearCache : OfflineMapsUiEvent

    data object DismissClearCache : OfflineMapsUiEvent
}

/** Events of the province list (T27.4). */
sealed interface ProvinceEvent : OfflineMapsUiEvent {
    /** Download, update or resume; asks what to fetch when nothing is there yet. */
    data class Download(val province: Province) : ProvinceEvent

    data class Choose(val what: ProvinceDownload) : ProvinceEvent

    data object DismissChoice : ProvinceEvent

    /** The part that is not on this phone yet. */
    data class AddMissing(val province: Province) : ProvinceEvent

    data class Cancel(val province: Province) : ProvinceEvent

    data class AskDelete(val province: Province) : ProvinceEvent

    data object ConfirmDelete : ProvinceEvent

    data object DismissDelete : ProvinceEvent

    data class Search(val query: String) : ProvinceEvent

    data object ToggleList : ProvinceEvent

    data class MobileData(val isAllowed: Boolean) : ProvinceEvent
}

/** Use cases of the offline maps screen. */
data class OfflineMapsUseCases(
    val observe: ObserveOfflineMapsUseCase,
    val import: ImportOfflineMapUseCase,
    val delete: DeleteOfflineMapUseCase,
    val freeStorage: GetFreeStorageUseCase,
    val observeSettings: ObserveRideSettingsUseCase,
    val saveSettings: SaveRideSettingsUseCase,
    val cacheInfo: GetMapCacheInfoUseCase,
    val setCacheLimit: SetMapCacheLimitUseCase,
    val clearCache: ClearMapCacheUseCase,
    val detailAdvice: GetMapDetailAdviceUseCase,
    val regions: OfflineMapRegionUseCases,
)

/** Province maps (T11.12), climb data (T27.3b) and place names (T27.7), one item per province (T27.4). */
data class OfflineMapRegionUseCases(
    val observe: ObserveProvincesUseCase,
    val downloads: MapPackDownloads,
    val delete: DeleteMapRegionUseCase,
    val observeMobileData: ObserveMapMobileDataUseCase,
    val setMobileData: SetMapMobileDataUseCase,
    val hasBarometer: HasBarometerUseCase,
)

/**
 * Maps (T3.4, D-90; 13-UI-SCREENS #26): the online map setting, the tile cache with its limit and "clear"
 * (T11.11), province maps to download (T11.12), and offline region files to import, list and delete with
 * confirmation.
 */
class OfflineMapsViewModel(private val useCases: OfflineMapsUseCases) :
    UdfViewModel<OfflineMapsUiState, OfflineMapsUiEvent, NoEffect>(OfflineMapsUiState()) {
    init {
        viewModelScope.launch {
            useCases.observeSettings().collect { settings ->
                updateState {
                    copy(
                        onlineMapMode = settings.onlineMapMode,
                        cacheLimit = settings.mapCacheLimit,
                        offlineMapLimit = settings.offlineMapLimit,
                        mapDetail = settings.mapDetail,
                    )
                }
            }
        }
        refreshDetailAdvice()
        refreshCache()
        viewModelScope.launch {
            useCases.observe().collect { maps ->
                updateState { copy(maps = maps.toImmutableList(), isLoaded = true) }
                refreshFree()
            }
        }
        viewModelScope.launch {
            useCases.regions.observe().collect { all ->
                updateState { copy(provinces = provinces.copy(all = all.toImmutableList())) }
            }
        }
        updateState { copy(provinces = provinces.copy(hasBarometer = useCases.regions.hasBarometer())) }
        viewModelScope.launch {
            useCases.regions.observeMobileData().collect { updateState { copy(isMobileDataAllowed = it) } }
        }
    }

    override fun onEvent(event: OfflineMapsUiEvent) {
        when (event) {
            is OfflineMapsUiEvent.Import -> import(event)
            is OfflineMapsUiEvent.AskDelete -> updateState { copy(deleteCandidate = event.map) }
            OfflineMapsUiEvent.ConfirmDelete -> deleteImported()
            OfflineMapsUiEvent.DismissDelete -> updateState { copy(deleteCandidate = null) }
            OfflineMapsUiEvent.ErrorShown -> updateState { copy(error = null) }
            is OfflineMapsUiEvent.OnlineMode -> viewModelScope.launch {
                useCases.saveSettings(useCases.observeSettings().first().copy(onlineMapMode = event.mode))
            }
            is OfflineMapsUiEvent.CacheLimit -> viewModelScope.launch { useCases.setCacheLimit(event.limit) }
            is OfflineMapsUiEvent.OfflineLimit -> viewModelScope.launch {
                useCases.saveSettings(useCases.observeSettings().first().copy(offlineMapLimit = event.limit))
            }
            OfflineMapsUiEvent.Resumed -> refreshDetailAdvice()
            OfflineMapsUiEvent.AskClearCache -> updateState { copy(isClearCacheAsked = true) }
            OfflineMapsUiEvent.DismissClearCache -> updateState { copy(isClearCacheAsked = false) }
            OfflineMapsUiEvent.ConfirmClearCache -> clearCache()
            is ProvinceEvent -> onProvinceEvent(event)
        }
    }

    private fun deleteImported() {
        val map = currentState.deleteCandidate ?: return
        updateState { copy(deleteCandidate = null) }
        viewModelScope.launch { useCases.delete(map.name) }
    }

    private fun onProvinceEvent(event: ProvinceEvent) {
        when (event) {
            is ProvinceEvent.Download -> downloadOrAsk(event.province)
            is ProvinceEvent.Choose -> downloadChoice(event.what)
            ProvinceEvent.DismissChoice -> updateProvinces { copy(choice = null) }
            is ProvinceEvent.AddMissing -> download(event.province.missing)
            is ProvinceEvent.Cancel -> cancel(event.province)
            is ProvinceEvent.AskDelete -> updateProvinces { copy(deleteCandidate = event.province) }
            ProvinceEvent.DismissDelete -> updateProvinces { copy(deleteCandidate = null) }
            ProvinceEvent.ConfirmDelete -> deleteCandidate()
            is ProvinceEvent.Search -> updateProvinces { copy(query = event.query) }
            ProvinceEvent.ToggleList -> updateProvinces { copy(isExpanded = !isExpanded) }
            is ProvinceEvent.MobileData -> viewModelScope.launch {
                useCases.regions.setMobileData(event.isAllowed)
            }
        }
    }

    private fun downloadOrAsk(province: Province) {
        province.nextDownload?.let(::download) ?: updateProvinces { copy(choice = province) }
    }

    private fun downloadChoice(what: ProvinceDownload) {
        val province = currentState.provinces.choice?.let(::latest) ?: return
        updateProvinces { copy(choice = null) }
        val parts = province.partsFor(what)
        // A part refused before and not picked now is no longer wanted.
        (province.parts - parts.toSet()).forEach { useCases.regions.downloads.cancel(it.region) }
        download(parts)
    }

    /** All its parts, also files too damaged to be listed as stored, and what a stopped download left behind. */
    private fun deleteCandidate() {
        val province = currentState.provinces.deleteCandidate?.let(::latest) ?: return
        updateProvinces { copy(deleteCandidate = null) }
        cancel(province)
        viewModelScope.launch { province.parts.forEach { useCases.regions.delete(it.region) } }
    }

    /** The province as it is now: a download may have finished while a question was open. */
    private fun latest(province: Province): Province =
        currentState.provinces.all.firstOrNull { it.id == province.id } ?: province

    private fun updateProvinces(change: ProvincesUiState.() -> ProvincesUiState) {
        updateState { copy(provinces = provinces.change()) }
    }

    private fun download(parts: List<MapRegionState>) {
        useCases.regions.downloads.start(parts.map { MapPack(it.region, it.version) })
    }

    private fun cancel(province: Province) {
        province.parts.forEach { useCases.regions.downloads.cancel(it.region) }
    }

    private fun clearCache() {
        updateState { copy(isClearCacheAsked = false, isClearingCache = true) }
        viewModelScope.launch {
            useCases.clearCache()
            updateState { copy(isClearingCache = false) }
            refreshCache()
        }
    }

    private fun refreshDetailAdvice() {
        viewModelScope.launch {
            val advice = useCases.detailAdvice()
            updateState { copy(mapDetailAdvice = advice) }
        }
    }

    private fun refreshCache() {
        viewModelScope.launch {
            val info = useCases.cacheInfo()
            updateState { copy(cacheBytes = info.sizeBytes, hasCachedTiles = info.hasTiles) }
        }
    }

    private fun import(event: OfflineMapsUiEvent.Import) {
        updateState { copy(isImporting = true, error = null) }
        viewModelScope.launch {
            val result = useCases.import(event.uri, event.fallbackName)
            updateState { copy(isImporting = false, error = (result as? Outcome.Failure)?.error) }
        }
    }

    private fun refreshFree() {
        viewModelScope.launch {
            val free = useCases.freeStorage()
            updateState { copy(freeBytes = free) }
        }
    }
}
