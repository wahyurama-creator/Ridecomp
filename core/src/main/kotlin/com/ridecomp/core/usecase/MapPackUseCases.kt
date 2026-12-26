package com.ridecomp.core.usecase

import com.ridecomp.core.engine.map.MapDownload
import com.ridecomp.core.engine.map.MapFileTransfer
import com.ridecomp.core.engine.map.MapPack
import com.ridecomp.core.engine.map.MapPackError
import com.ridecomp.core.engine.map.MapPackFile
import com.ridecomp.core.engine.map.MapPackKind
import com.ridecomp.core.engine.map.MapRegion
import com.ridecomp.core.engine.map.MapRegionIndex
import com.ridecomp.core.engine.map.MapRegionState
import com.ridecomp.core.engine.map.MapRegionStatus
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.engine.map.Province
import com.ridecomp.core.repository.ElevationPackRepository
import com.ridecomp.core.repository.MapPackStateRepository
import com.ridecomp.core.repository.OfflineMapRepository
import com.ridecomp.core.repository.PackRepository
import com.ridecomp.core.repository.PlacePackRepository
import com.ridecomp.core.repository.RidePositionRepository
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.MapPackDownloader
import com.ridecomp.core.source.MapRegionIndexSource
import com.ridecomp.core.source.NetworkStatusSource
import com.ridecomp.core.source.RideController
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Region pack downloads (T11.12, D-130), one after the other, owned by the app (single instance): only while
 * the app is open (the app pauses them when it leaves, BAT-05) and never during a ride. Wi‑Fi only unless the
 * rider allows mobile data. A pause keeps the partial files; the next start resumes them.
 * A province's map, climb data and place names go as one download with one progress (T27.4, D-258).
 */
public class MapPackDownloads(
    private val downloader: MapPackDownloader,
    private val state: MapPackStateRepository,
    private val network: NetworkStatusSource,
    private val rides: RideController,
    private val limits: MapLimitCheck,
    private val scope: CoroutineScope,
) {
    /** Guards [running], [job] and changes of [progress]: a stopped download must not report any more. */
    private val lock = Any()
    private val progress = MutableStateFlow<Map<String, MapDownload>>(emptyMap())
    private var running: Run? = null

    /** The last work on files; the next one waits for it, as a cancelled transfer may take a while to stop. */
    private var job: Job? = null

    /** Cancelled regions whose partial files are still being deleted: not to be found again as paused. */
    private val discarding = mutableSetOf<String>()

    /** What a started download still has to fetch. */
    private class Run(var pending: List<MapPack>) {
        var totalBytes: Long = pending.sumOf { it.region.sizeBytes }
            private set
        var finishedBytes: Long = 0

        /** Goes on with only [packs]. */
        fun keep(packs: List<MapPack>) {
            pending = packs
            totalBytes = finishedBytes + packs.sumOf { it.region.sizeBytes }
        }

        fun has(regionId: String): Boolean = pending.any { it.region.id == regionId }
    }

    /** Region id → its download, for regions started or paused in this process. */
    public val downloads: StateFlow<Map<String, MapDownload>> = progress.asStateFlow()

    public fun start(region: MapRegion, version: String) {
        start(listOf(MapPack(region, version)))
    }

    public fun start(packs: List<MapPack>): Unit = synchronized(lock) {
        if (packs.isEmpty() || running != null) return
        val run = Run(packs)
        val first = packs.first().region.id
        val resumedBytes = (progress.value[first] as? MapDownload.Paused)?.downloadedBytes ?: 0L
        running = run
        progress.update { it + (first to MapDownload.Running(resumedBytes, run.totalBytes)) }
        job = afterPrevious { download(run) }
    }

    /** The app left or a ride started: stop, keeping what is downloaded. */
    public fun pause(): Unit = synchronized(lock) {
        val run = running ?: return
        running = null
        job?.cancel()
        progress.update { current ->
            current + run.pending.map { it.region }.associate { region ->
                val shown = (current[region.id] as? MapDownload.Running)?.downloadedBytes ?: run.finishedBytes
                region.id to MapDownload.Paused(shown - run.finishedBytes, region.sizeBytes)
            }
        }
    }

    /** "Cancel": stop and delete the partial files. */
    public fun cancel(region: MapRegion): Unit = synchronized(lock) {
        if (running?.has(region.id) == true) {
            running = null
            job?.cancel()
        }
        progress.update { it - region.id }
        discarding += region.id
        val discard: suspend () -> Unit = {
            region.files.forEach { downloader.discardPartial(it) }
            synchronized(lock) { discarding -= region.id }
        }
        // Another region may be downloading: its job stays the one to stop.
        if (running == null) job = afterPrevious(discard) else scope.launch { discard() }
    }

    /** After a restart: regions with partial files show as paused, ready to resume. */
    public suspend fun restorePaused(regions: List<MapRegion>) {
        val known = synchronized(lock) { progress.value.keys + discarding }
        regions.filter { it.id !in known }.forEach { region ->
            val done = region.files.sumOf { downloader.partialBytes(it) }
            synchronized(lock) {
                if (done > 0 && region.id !in progress.value && running?.has(region.id) != true) {
                    progress.update { it + (region.id to MapDownload.Paused(done, region.sizeBytes)) }
                }
            }
        }
    }

    private fun afterPrevious(work: suspend () -> Unit): Job {
        val previous = job
        return scope.launch {
            previous?.join()
            work()
        }
    }

    /** Changes the progress only while [run] is the download going on. */
    private fun report(run: Run, change: (Map<String, MapDownload>) -> Map<String, MapDownload>) {
        synchronized(lock) { if (running === run) progress.update(change) }
    }

    private suspend fun download(run: Run) {
        // A ride starting meanwhile pauses the download (never during a ride).
        var watchRide: Job? = null
        try {
            val error = blockReason()
                ?: MapPackError.TOTAL_LIMIT.takeUnless { fitLimit(run) }
                ?: run {
                    watchRide = scope.launch { rides.activeActivityId.filter { it != null }.first().let { pause() } }
                    transferAll(run)
                }
            if (error != null) fail(run, error)
        } catch (_: IOException) {
            // The settings or the installed list could not be read or written: another try may work.
            fail(run, MapPackError.DOWNLOAD_FAILED)
        } finally {
            watchRide?.cancel()
            synchronized(lock) { if (running === run) running = null }
        }
    }

    /**
     * Whether what [run] fetches fits the limit, if needed without its place names (T27.7): those fail alone, so
     * they never cost the rider the map.
     */
    private suspend fun fitLimit(run: Run): Boolean {
        if (limits.fits(run.pending.map { it.region })) return true
        val (places, others) = run.pending.partition { pack ->
            pack.region.files.all { it.kind == MapPackKind.PLACES }
        }
        val canGoOn = others.isNotEmpty() && limits.fits(others.map { it.region })
        if (canGoOn) skip(run, places, others)
        return canGoOn
    }

    private fun skip(run: Run, places: List<MapPack>, others: List<MapPack>) {
        synchronized(lock) {
            // A pause meanwhile has already marked all of it.
            if (running === run) {
                run.keep(others)
                progress.update { shown ->
                    shown + places.associate { it.region.id to MapDownload.Failed(MapPackError.TOTAL_LIMIT) }
                }
            }
        }
    }

    private fun fail(run: Run, error: MapPackError) {
        report(run) { all -> all + run.pending.associate { it.region.id to MapDownload.Failed(error) } }
    }

    /** Returns the error that stopped it; packs finished before that stay installed. */
    private suspend fun transferAll(run: Run): MapPackError? {
        for (pack in run.pending) {
            var before = run.finishedBytes
            for (file in pack.region.files) {
                transfer(run, pack.region, file, before)?.let { return it }
                before += file.sizeBytes
            }
            // A stop right here must not leave a finished pack half recorded.
            withContext(NonCancellable) { state.setInstalled(pack.region.id, pack.version) }
            finish(run, pack, before)
        }
        return null
    }

    private fun finish(run: Run, pack: MapPack, finishedBytes: Long) {
        synchronized(lock) {
            run.pending = run.pending - pack
            run.finishedBytes = finishedBytes
            val next = run.pending.firstOrNull()?.takeIf { running === run }?.let {
                it.region.id to MapDownload.Running(finishedBytes, run.totalBytes)
            }
            // Also when it was paused at the last moment: there is nothing left to resume.
            if (running === run || running?.has(pack.region.id) != true) {
                progress.update { it - pack.region.id + listOfNotNull(next) }
            }
        }
    }

    /** Copies one file; returns the error that stopped it, null when it was added as an offline map. */
    private suspend fun transfer(run: Run, region: MapRegion, file: MapPackFile, before: Long): MapPackError? {
        var error: MapPackError? = null
        downloader.download(file).collect { step ->
            when (step) {
                is MapFileTransfer.Progress -> report(run) {
                    it + (region.id to MapDownload.Running(before + step.downloadedBytes, run.totalBytes))
                }
                MapFileTransfer.Done -> Unit
                is MapFileTransfer.Failed -> error = step.error
            }
        }
        return error
    }

    private suspend fun blockReason(): MapPackError? {
        val status = network.observe().first()
        return when {
            rides.activeActivityId.value != null -> MapPackError.RIDING
            !status.isConnected -> MapPackError.NO_NETWORK
            !status.isUnmetered && !state.observeMobileDataAllowed().first() -> MapPackError.NEEDS_WIFI
            else -> null
        }
    }
}

/**
 * Whether regions fit the total offline map limit, counting their own files as replaced (T11.14). Climb data
 * (T27.3b) and place names (T27.7) count too.
 */
public class MapLimitCheck(
    private val maps: OfflineMapRepository,
    private val elevation: ElevationPackRepository,
    private val places: PlacePackRepository,
    private val settings: SettingsRepository,
) {
    public suspend fun fits(regions: List<MapRegion>): Boolean {
        val limit = settings.getRideSettings().offlineMapLimit
        val stored = maps.observeAll().first() + elevation.observeAll().first() + places.observeAll().first()
        val own = regions.flatMap { it.files }.map { it.mapName }.toSet()
        val others = stored.filterNot { it.name in own }.sumOf { it.sizeBytes }
        return others + regions.sumOf { it.sizeBytes } <= limit.bytes
    }
}

/** The index, read once per collection and validated. */
public class LoadMapRegionIndexUseCase(private val source: MapRegionIndexSource) {
    public suspend operator fun invoke(): MapRegionIndex = source.load().validated()
}

/**
 * Every region of the index with its state, the one holding the last ride's end marked [MapRegionState.isHere]
 * (no GPS request, D-113). Installed = all its files are offline maps and the version was recorded.
 */
/** The index version and every region's state. */
public data class MapRegions(val version: String, val regions: List<MapRegionState>) {
    val here: MapRegionState? get() = regions.firstOrNull { it.isHere }

    public companion object {
        public val EMPTY: MapRegions = MapRegions("", emptyList())
    }
}

public class ObserveMapRegionsUseCase(
    private val loadIndex: LoadMapRegionIndexUseCase,
    private val packs: PackRepository,
    private val state: MapPackStateRepository,
    private val positions: RidePositionRepository,
    private val downloads: MapPackDownloads,
) {
    public operator fun invoke(): Flow<MapRegions> = flow {
        val index = loadIndex()
        // Partial files of regions no longer offered and imports cut off by the app being killed (T11.14).
        packs.cleanTemporary(index.regions.flatMap { region -> region.files.map { it.mapName } }.toSet())
        downloads.restorePaused(index.regions)
        emit(index)
    }.let { indexFlow ->
        combine(
            indexFlow,
            packs.observeAll(),
            state.observeInstalled(),
            positions.observeLastPosition(),
            downloads.downloads,
        ) { index, stored, installed, position, running ->
            val sizes = stored.associate { it.name to it.sizeBytes }
            val here = position?.let { MapRegion.at(index.regions, it.latDeg, it.lonDeg) }
            val states = index.regions.map { region ->
                val hasFiles = region.files.all { it.mapName in sizes }
                val status = when {
                    !hasFiles -> MapRegionStatus.NOT_INSTALLED
                    installed[region.id] == index.version -> MapRegionStatus.INSTALLED
                    else -> MapRegionStatus.UPDATE_AVAILABLE
                }
                val storedBytes = region.files.sumOf { sizes[it.mapName] ?: 0L }
                MapRegionState(region, status, running[region.id], region.id == here?.id, storedBytes, index.version)
            }
            MapRegions(index.version, states)
        }.distinctUntilChanged()
    }
}

/** The provinces with climb data (T27.3b), like [ObserveMapRegionsUseCase] for province maps. */
public class ObserveElevationRegionsUseCase(private val regions: ObserveMapRegionsUseCase) {
    public operator fun invoke(): Flow<MapRegions> = regions()
}

/** The provinces with place names (T27.7), like [ObserveMapRegionsUseCase] for province maps. */
public class ObservePlaceRegionsUseCase(private val regions: ObserveMapRegionsUseCase) {
    public operator fun invoke(): Flow<MapRegions> = regions()
}

/** Every province with its map, climb data and place names as one item (T27.4, D-258). */
public class ObserveProvincesUseCase(
    private val maps: ObserveMapRegionsUseCase,
    private val climbs: ObserveElevationRegionsUseCase,
    private val places: ObservePlaceRegionsUseCase,
) {
    public operator fun invoke(): Flow<List<Province>> = combine(maps(), climbs(), places()) { maps, climbs, places ->
        Province.pair(maps.regions, climbs.regions, places.regions)
    }.distinctUntilChanged()
}

/** What the home strip offers (T11.12): the region here if missing or outdated, not downloading and not declined. */
public data class MapRegionOffer(val state: MapRegionState, val version: String)

public class ObserveMapRegionOfferUseCase(
    private val regions: ObserveMapRegionsUseCase,
    private val state: MapPackStateRepository,
    private val rides: RideController,
) {
    public operator fun invoke(): Flow<MapRegionOffer?> =
        combine(regions(), state.observeDismissed(), rides.activeActivityId) { all, dismissed, ride ->
            all.here
                ?.takeIf { ride == null }
                ?.takeIf { it.status != MapRegionStatus.INSTALLED && it.download !is MapDownload.Running }
                ?.takeIf { offerKey(it.region, all.version) !in dismissed }
                ?.let { MapRegionOffer(it, all.version) }
        }.distinctUntilChanged()
}

/** "Later": not offered again for this region and version; another region is offered when the rider is there. */
public class DismissMapRegionOfferUseCase(private val state: MapPackStateRepository) {
    public suspend operator fun invoke(offer: MapRegionOffer) {
        state.dismiss(offerKey(offer.state.region, offer.version))
    }
}

/** Deletes a region's files and forgets it. */
public class DeleteMapRegionUseCase(
    private val offlineMaps: OfflineMapRepository,
    private val elevation: ElevationPackRepository,
    private val places: PlacePackRepository,
    private val state: MapPackStateRepository,
) {
    public suspend operator fun invoke(region: MapRegion) {
        region.files.forEach { file ->
            val packs = when (file.kind) {
                MapPackKind.MAP -> offlineMaps
                MapPackKind.CLIMBS -> elevation
                MapPackKind.PLACES -> places
            }
            packs.delete(file.mapName)
        }
        state.setInstalled(region.id, null)
    }
}

public class ObserveMapMobileDataUseCase(private val state: MapPackStateRepository) {
    public operator fun invoke(): Flow<Boolean> = state.observeMobileDataAllowed()
}

public class SetMapMobileDataUseCase(private val state: MapPackStateRepository) {
    public suspend operator fun invoke(isAllowed: Boolean) {
        state.setMobileDataAllowed(isAllowed)
    }
}

/** Whether the network allows a pack download now (for the button state). */
public fun NetworkStatus.allowsPackDownload(isMobileDataAllowed: Boolean): Boolean =
    isConnected && (isUnmetered || isMobileDataAllowed)

private fun offerKey(region: MapRegion, version: String): String = "${region.id}@$version"
