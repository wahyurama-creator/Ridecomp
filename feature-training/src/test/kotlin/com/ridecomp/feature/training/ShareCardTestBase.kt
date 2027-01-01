package com.ridecomp.feature.training

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.ridecomp.core.engine.map.NetworkStatus
import com.ridecomp.core.engine.share.ShareDesign
import com.ridecomp.core.model.Activity
import com.ridecomp.core.model.ActivityStatus
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.model.RideTotals
import com.ridecomp.core.testing.FakeActivityProfileRepository
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBadgeRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeEvents
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeOfflineMapRepository
import com.ridecomp.core.testing.FakeProfileRepository
import com.ridecomp.core.testing.FakeSegmentRepository
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeShareCardFiles
import com.ridecomp.core.testing.FakeShareStyleRepository
import com.ridecomp.core.testing.TestDispatcherProvider
import com.ridecomp.core.usecase.DeleteShareStyleUseCase
import com.ridecomp.core.usecase.GetActivityKindUseCase
import com.ridecomp.core.usecase.GetLoadInputsUseCase
import com.ridecomp.core.usecase.LoadShareCardUseCase
import com.ridecomp.core.usecase.ObserveEventsUseCase
import com.ridecomp.core.usecase.ObserveMapTilesUseCase
import com.ridecomp.core.usecase.ObserveRideSettingsUseCase
import com.ridecomp.core.usecase.ObserveShareEventsUseCase
import com.ridecomp.core.usecase.ObserveShareStylesUseCase
import com.ridecomp.core.usecase.ReadRideTrackUseCase
import com.ridecomp.core.usecase.SaveShareCardUseCase
import com.ridecomp.core.usecase.SaveShareStyleUseCase
import com.ridecomp.core.usecase.ShareCardImageUseCase
import com.ridecomp.core.usecase.TrainingCalendar
import com.ridecomp.feature.training.viewmodel.GalleryCard
import com.ridecomp.feature.training.viewmodel.ShareCardUiEvent
import com.ridecomp.feature.training.viewmodel.ShareCardUiState
import com.ridecomp.feature.training.viewmodel.ShareCardUseCases
import com.ridecomp.feature.training.viewmodel.ShareCardViewModel
import java.time.ZoneOffset
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** A ride, its events and the share page over them. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ShareCardTestBase {
    protected val dispatcher = UnconfinedTestDispatcher()
    protected val dispatchers = TestDispatcherProvider(dispatcher)
    protected val activities = FakeActivityRepository()
    protected val files = FakeShareCardFiles()
    protected val styles = FakeShareStyleRepository()
    protected val badges = FakeBadgeRepository(activities)
    protected val calendar = TrainingCalendar(FakeClock(0)) { ZoneOffset.UTC }
    protected val events = FakeEvents(calendar)
    protected var slowPhoto = CompletableDeferred(Unit)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        ride(points = 401)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** A straight ride with a point every 10 m, climbing 1 m each. */
    protected fun ride(points: Int, hasPosition: Boolean = true, hasAltitude: Boolean = true) {
        val totals = RideTotals(distanceM = points * 10.0, avgHeartRateBpm = 140)
        activities.put(Activity(1, "u1", "Gowes Pagi", ActivityStatus.FINISHED, 0, null, totals, 0))
        activities.samples[1] = (0 until points).map {
            RideSample(
                timeMs = it * 1_000L,
                latDeg = if (hasPosition) -7.8 + it * 10.0 / 111_320.0 else null,
                lonDeg = if (hasPosition) 110.37 else null,
                altitudeM = if (hasAltitude) it.toDouble() else null,
                distanceM = it * 10.0,
            )
        }.toMutableList()
    }

    protected fun viewModel(isOnline: Boolean = true) = ShareCardViewModel(
        1,
        ShareCardUseCases(
            LoadShareCardUseCase(
                activities,
                FakeBestEffortRepository(activities),
                FakeSegmentRepository(activities),
                GetActivityKindUseCase(FakeActivityProfileRepository()),
                GetLoadInputsUseCase(FakeProfileRepository(), FakeClock()),
                ReadRideTrackUseCase(activities, dispatchers),
                dispatchers,
            ),
            ObserveRideSettingsUseCase(FakeSettingsRepository()),
            ShareCardImageUseCase(files, FakeClock()),
            SaveShareCardUseCase(files, FakeClock()),
            ObserveMapTilesUseCase(
                FakeNetworkStatusSource(NetworkStatus(isConnected = isOnline, isUnmetered = isOnline)),
                FakeSettingsRepository(),
                FakeOfflineMapRepository(),
            ),
            ObserveShareStylesUseCase(styles),
            SaveShareStyleUseCase(styles),
            DeleteShareStyleUseCase(styles),
            ObserveShareEventsUseCase(
                activities,
                ObserveEventsUseCase(events.book, calendar, dispatchers),
                badges,
                calendar,
                dispatchers,
            ),
        ),
        { uri, _ ->
            if (uri == SLOW) slowPhoto.await()
            if (uri == BROKEN) null else FakeImage
        },
        dispatchers,
    )

    protected val ShareCardViewModel.state: ShareCardUiState get() = uiState.value

    protected fun open(design: ShareDesign) = ShareCardUiEvent.Open(GalleryCard(design))

    /** Pixels are never read in these tests. */
    protected object FakeImage : ImageBitmap {
        override val width = 1
        override val height = 1
        override val colorSpace = ColorSpaces.Srgb
        override val hasAlpha = false
        override val config = androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888

        override fun readPixels(
            buffer: IntArray,
            startX: Int,
            startY: Int,
            width: Int,
            height: Int,
            bufferOffset: Int,
            stride: Int,
        ) = Unit

        override fun prepareToDraw() = Unit
    }

    protected companion object {
        const val BROKEN = "broken"
        const val SLOW = "slow"
    }
}
