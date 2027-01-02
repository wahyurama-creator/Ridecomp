package com.ridecomp.app.di

import android.content.Context
import com.ridecomp.app.BuildConfig
import com.ridecomp.app.map.AndroidMapCacheSource
import com.ridecomp.app.widget.RideCompWidget
import com.ridecomp.core.config.SiteConfig
import com.ridecomp.core.engine.backup.BackupManifestCodec
import com.ridecomp.core.engine.recording.RecordingSession
import com.ridecomp.core.engine.safety.IncidentManager
import com.ridecomp.core.engine.sensors.BleScanner
import com.ridecomp.core.engine.sensors.PowerMeterCalibrator
import com.ridecomp.core.engine.sensors.SensorConnector
import com.ridecomp.core.engine.sensors.SensorProbe
import com.ridecomp.core.engine.sensors.SensorRepository
import com.ridecomp.core.engine.sensors.TrainerControl
import com.ridecomp.core.engine.site.SignedFiles
import com.ridecomp.core.model.StravaSetup
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.ElevationPackRepository
import com.ridecomp.core.repository.OfflineMapRepository
import com.ridecomp.core.repository.PlacePackRepository
import com.ridecomp.core.repository.ProfileRepository
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.source.AccelerometerSource
import com.ridecomp.core.source.AppLanguageStore
import com.ridecomp.core.source.AppRestarter
import com.ridecomp.core.source.BatteryLevelSource
import com.ridecomp.core.source.CityListReader
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DeviceCapabilitySource
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.DriveApi
import com.ridecomp.core.source.DriveAuthorizer
import com.ridecomp.core.source.DriveBackupStore
import com.ridecomp.core.source.EventListReader
import com.ridecomp.core.source.GpxDocumentSource
import com.ridecomp.core.source.IdGenerator
import com.ridecomp.core.source.LocationSource
import com.ridecomp.core.source.Logger
import com.ridecomp.core.source.MapCacheSource
import com.ridecomp.core.source.MapPackDownloader
import com.ridecomp.core.source.MapRegionIndexSource
import com.ridecomp.core.source.NetworkStatusSource
import com.ridecomp.core.source.PickedContactReader
import com.ridecomp.core.source.PressureSource
import com.ridecomp.core.source.RideController
import com.ridecomp.core.source.RideNameProvider
import com.ridecomp.core.source.RoadTileSource
import com.ridecomp.core.source.SafetyMessages
import com.ridecomp.core.source.SiteFiles
import com.ridecomp.core.source.SiteSource
import com.ridecomp.core.source.SmsGateway
import com.ridecomp.core.source.StravaAccountStore
import com.ridecomp.core.source.StravaApi
import com.ridecomp.core.source.StreakReminderScheduler
import com.ridecomp.core.source.TerrainSource
import com.ridecomp.core.source.TrainingReminderScheduler
import com.ridecomp.core.source.WeatherSource
import com.ridecomp.core.usecase.AppInfoSource
import com.ridecomp.core.usecase.BackupFiles
import com.ridecomp.core.usecase.ExportFitUseCase
import com.ridecomp.core.usecase.FindDueComponentsUseCase
import com.ridecomp.core.usecase.GetLiveSegmentsUseCase
import com.ridecomp.core.usecase.GetRideForecastUseCase
import com.ridecomp.core.usecase.GetRideProfileUseCase
import com.ridecomp.core.usecase.GetRouteGuidanceUseCase
import com.ridecomp.core.usecase.GetSelectedBikeUseCase
import com.ridecomp.core.usecase.GetWorkoutUseCase
import com.ridecomp.core.usecase.LoadGhostUseCase
import com.ridecomp.core.usecase.LoadRouteTimelineUseCase
import com.ridecomp.core.usecase.LoadSegmentPaceUseCase
import com.ridecomp.core.usecase.MarkComponentsNotifiedUseCase
import com.ridecomp.core.usecase.ReleaseSource
import com.ridecomp.core.usecase.ResolveRideStartUseCase
import com.ridecomp.core.usecase.RideSessionUseCase
import com.ridecomp.platform.backup.AndroidAppRestarter
import com.ridecomp.platform.backup.AndroidBackupFiles
import com.ridecomp.platform.backup.JsonBackupManifestCodec
import com.ridecomp.platform.ble.AndroidBleScanner
import com.ridecomp.platform.ble.AndroidPowerMeterCalibrator
import com.ridecomp.platform.ble.AndroidSensorConnector
import com.ridecomp.platform.ble.AndroidSensorProbe
import com.ridecomp.platform.city.CitiesJson
import com.ridecomp.platform.crash.CrashLogConfig
import com.ridecomp.platform.crash.CrashLogStore
import com.ridecomp.platform.device.AlertPlayer
import com.ridecomp.platform.device.AndroidBatteryLevelSource
import com.ridecomp.platform.device.AndroidDeviceCapabilitySource
import com.ridecomp.platform.device.AndroidRideNameProvider
import com.ridecomp.platform.device.UuidIdGenerator
import com.ridecomp.platform.drive.AndroidDriveBackupStore
import com.ridecomp.platform.drive.GoogleDriveAuthorizer
import com.ridecomp.platform.drive.HttpDriveApi
import com.ridecomp.platform.event.EventsJson
import com.ridecomp.platform.locale.AndroidAppLanguageStore
import com.ridecomp.platform.location.AndroidLocationSource
import com.ridecomp.platform.location.AndroidPressureSource
import com.ridecomp.platform.map.AndroidElevationPackStore
import com.ridecomp.platform.map.AndroidMapPackDownloader
import com.ridecomp.platform.map.AndroidMapRegionIndexSource
import com.ridecomp.platform.map.AndroidNetworkStatusSource
import com.ridecomp.platform.map.AndroidOfflineMapStore
import com.ridecomp.platform.map.AndroidPlacePackStore
import com.ridecomp.platform.map.AndroidRoadTileSource
import com.ridecomp.platform.reminder.AlarmManagerStreakReminderScheduler
import com.ridecomp.platform.reminder.AlarmManagerTrainingReminderScheduler
import com.ridecomp.platform.reminder.ComponentServiceCheck
import com.ridecomp.platform.route.AndroidGpxDocumentSource
import com.ridecomp.platform.safety.AndroidAccelerometerSource
import com.ridecomp.platform.safety.AndroidPickedContactReader
import com.ridecomp.platform.safety.AndroidSafetyMessages
import com.ridecomp.platform.safety.AndroidSmsGateway
import com.ridecomp.platform.service.RecordingDependencies
import com.ridecomp.platform.service.RideStateHolder
import com.ridecomp.platform.service.RideWidget
import com.ridecomp.platform.service.ServiceRideController
import com.ridecomp.platform.site.AndroidSiteFiles
import com.ridecomp.platform.strava.AndroidStravaAccountStore
import com.ridecomp.platform.strava.HttpStravaApi
import com.ridecomp.platform.system.AndroidClock
import com.ridecomp.platform.system.AndroidLogger
import com.ridecomp.platform.system.HttpSiteSource
import com.ridecomp.platform.system.StandardDispatcherProvider
import com.ridecomp.platform.update.AndroidAppInfoSource
import com.ridecomp.platform.update.GitHubReleaseSource
import com.ridecomp.platform.weather.OpenMeteoSource
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.core.scope.Scope
import org.koin.dsl.module

/** Binds :core source interfaces to their :platform implementations (ARCH-03). */
val platformModule = module {
    single<Clock> { AndroidClock() }
    single<DispatcherProvider> { StandardDispatcherProvider() }
    single<Logger> { AndroidLogger(isDebugEnabled = BuildConfig.DEBUG) }
    single {
        val context = androidContext()
        CrashLogStore({ File(context.filesDir, CrashLogConfig.DIRECTORY_NAME) }, get())
    }
    single<LocationSource> { gpsSource() }
    single<PressureSource> { AndroidPressureSource(androidContext(), get()) }
    single<BatteryLevelSource> { AndroidBatteryLevelSource(androidContext()) }
    single<DeviceCapabilitySource> { AndroidDeviceCapabilitySource(androidContext()) }
    single<IdGenerator> { UuidIdGenerator() }
    single<StravaAccountStore> { AndroidStravaAccountStore(androidContext(), get(), get()) }
    single<AppLanguageStore> { AndroidAppLanguageStore(androidContext()) }
    single { StravaSetup(BuildConfig.STRAVA_CLIENT_ID, BuildConfig.STRAVA_TOKEN_SERVER_URL) }
    single<StravaApi> { HttpStravaApi(get(), get(), get(), get()) }
    single<RideNameProvider> { AndroidRideNameProvider(androidContext()) }
    single<WeatherSource> { OpenMeteoSource(get(), get(), get()) }
    single<ReleaseSource> { GitHubReleaseSource(get(), get()) }
    single<SiteSource> { HttpSiteSource(get(), get()) }
    single<SiteFiles> { AndroidSiteFiles(androidContext(), AndroidSiteFiles.EVENTS, get(), get()) }
    single<SiteFiles>(CITY_FILES) { AndroidSiteFiles(androidContext(), AndroidSiteFiles.CITIES, get(), get()) }
    single<EventListReader> { EventsJson(SignedFiles(SiteConfig.PUBLIC_KEY), get()) }
    single<CityListReader> { CitiesJson(SignedFiles(SiteConfig.PUBLIC_KEY), get()) }
    single<AppInfoSource> { AndroidAppInfoSource(androidContext()) }
    single { AlertPlayer(androidContext()) }
    single { RideStateHolder() }
    single<BleScanner> { AndroidBleScanner(androidContext()) }
    single<SensorProbe> { AndroidSensorProbe(androidContext(), get(), get()) }
    single<PowerMeterCalibrator> { AndroidPowerMeterCalibrator(androidContext(), get(), get()) }
    single { TrainerControl() }
    single { AndroidOfflineMapStore(androidContext(), get(), get()) }
    single<OfflineMapRepository> { get<AndroidOfflineMapStore>() }
    single<MapPackDownloader> { AndroidMapPackDownloader(get(), get(), get(), get(), get(), get()) }
    single { AndroidElevationPackStore(androidContext(), get(), get()) }
    single<ElevationPackRepository> { get<AndroidElevationPackStore>() }
    single<TerrainSource> { get<AndroidElevationPackStore>() }
    single { AndroidPlacePackStore(androidContext(), get(), get()) }
    single<PlacePackRepository> { get<AndroidPlacePackStore>() }
    single<RoadTileSource> {
        AndroidRoadTileSource(get(), { androidContext().assets.open(it) }, get(), get())
    }
    single<MapRegionIndexSource> { regionIndex(AndroidMapRegionIndexSource.MAPS_ASSET) }
    single<MapRegionIndexSource>(ELEVATION_INDEX) { regionIndex(AndroidMapRegionIndexSource.ELEVATION_ASSET) }
    single<MapRegionIndexSource>(PLACES_INDEX) { regionIndex(AndroidMapRegionIndexSource.PLACES_ASSET) }
    single<NetworkStatusSource> { AndroidNetworkStatusSource(androidContext()) }
    single<MapCacheSource> { AndroidMapCacheSource(androidContext(), get()) }
    single<SensorConnector> { AndroidSensorConnector(androidContext(), get(), get(), get()) }
    single<SmsGateway> { AndroidSmsGateway(androidContext(), get(), get()) }
    single<SafetyMessages> { AndroidSafetyMessages(androidContext()) }
    single<PickedContactReader> { AndroidPickedContactReader(androidContext(), get()) }
    single<AccelerometerSource> { AndroidAccelerometerSource(androidContext(), get()) }
    single { IncidentManager(get(), get(), get(), get(), get(), get()) }
    single<BackupFiles> { AndroidBackupFiles(androidContext()) }
    single<DriveAuthorizer> { GoogleDriveAuthorizer(androidContext(), get(), get()) }
    single<DriveApi> { HttpDriveApi(get(), get()) }
    single<DriveBackupStore> { AndroidDriveBackupStore(androidContext(), get(), get()) }
    single<BackupManifestCodec> { JsonBackupManifestCodec() }
    single<AppRestarter> { AndroidAppRestarter(androidContext()) }
    single<GpxDocumentSource> { AndroidGpxDocumentSource(androidContext()) }
    single<RideController> { ServiceRideController(androidContext(), get()) }
    single<TrainingReminderScheduler> { AlarmManagerTrainingReminderScheduler(androidContext(), get()) }
    single<StreakReminderScheduler> { AlarmManagerStreakReminderScheduler(androidContext()) }
    factory { RecordingSession(get(), get(), get(), get()) }
}

/** Dependencies of the RecordingService, resolved from the Koin graph (decision D-20). */
class KoinRecordingDependencies(private val koin: Koin) : RecordingDependencies {
    override val activityRepository get() = koin.get<ActivityRepository>()
    override val settingsRepository get() = koin.get<SettingsRepository>()
    override val profileRepository get() = koin.get<ProfileRepository>()
    override val locationSource get() = koin.get<LocationSource>()
    override val pressureSource get() = koin.get<PressureSource>()
    override val batteryLevelSource get() = koin.get<BatteryLevelSource>()
    override val clock get() = koin.get<Clock>()
    override val dispatchers get() = koin.get<DispatcherProvider>()
    override val logger get() = koin.get<Logger>()
    override val stateHolder get() = koin.get<RideStateHolder>()
    override val alertPlayer get() = koin.get<AlertPlayer>()
    override val exportFit get() = koin.get<ExportFitUseCase>()
    override val getRideProfile get() = koin.get<GetRideProfileUseCase>()
    override val resolveRideStart get() = koin.get<ResolveRideStartUseCase>()
    override val getSelectedBike get() = koin.get<GetSelectedBikeUseCase>()
    override val rideSession get() = koin.get<RideSessionUseCase>()
    override val getWorkout get() = koin.get<GetWorkoutUseCase>()
    override val trainerControl get() = koin.get<TrainerControl>()
    override val rideWidget get() = RideWidget { RideCompWidget.refresh(koin.get<Context>()) }
    override val incidentManager get() = koin.get<IncidentManager>()
    override val accelerometerSource get() = koin.get<AccelerometerSource>()
    override val routeRepository get() = koin.get<RouteRepository>()
    override val getRouteGuidance get() = koin.get<GetRouteGuidanceUseCase>()
    override val getLiveSegments get() = koin.get<GetLiveSegmentsUseCase>()
    override val loadGhost get() = koin.get<LoadGhostUseCase>()
    override val loadRouteTimeline get() = koin.get<LoadRouteTimelineUseCase>()
    override val loadSegmentPace get() = koin.get<LoadSegmentPaceUseCase>()
    override val getRideForecast get() = koin.get<GetRideForecastUseCase>()
    override val sensorRepository get() = koin.get<SensorRepository>()
    override val sensorConnector get() = koin.get<SensorConnector>()
    override val bleScanner get() = koin.get<BleScanner>()

    override suspend fun checkComponentServiceDue(activityId: Long) = ComponentServiceCheck(
        koin.get<Context>(),
        koin.get<ActivityRepository>(),
        koin.get<FindDueComponentsUseCase>(),
        koin.get<MarkComponentsNotifiedUseCase>(),
        koin.get<Logger>(),
    )(activityId)

    override fun newSession(): RecordingSession = koin.get()
}

/** The real GPS; the debug build can switch to a simulated one. */
internal fun Scope.gpsSource() = AndroidLocationSource(androidContext(), get(), get(), get()) {
    androidContext().assets.open(AndroidLocationSource.GEOID_ASSET)
}

private fun Scope.regionIndex(asset: String) =
    AndroidMapRegionIndexSource({ androidContext().assets.open(asset) }, get(), get())
