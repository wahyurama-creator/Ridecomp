package com.ridecomp.app.di

import android.os.Build
import com.ridecomp.core.engine.sensors.SensorRepository
import com.ridecomp.core.repository.ActivityAnalysisRepository
import com.ridecomp.core.repository.ActivityDayRepository
import com.ridecomp.core.repository.ActivityProfileRepository
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.repository.ActivityRoutePreviewRepository
import com.ridecomp.core.repository.ActivityYearRepository
import com.ridecomp.core.repository.BadgeRepository
import com.ridecomp.core.repository.BestEffortRepository
import com.ridecomp.core.repository.BikeComponentRepository
import com.ridecomp.core.repository.BikeRepository
import com.ridecomp.core.repository.CityRepository
import com.ridecomp.core.repository.DailyPlanRepository
import com.ridecomp.core.repository.DamageNoticeRepository
import com.ridecomp.core.repository.EventRepository
import com.ridecomp.core.repository.GuideRepository
import com.ridecomp.core.repository.HeatmapRepository
import com.ridecomp.core.repository.IncidentRepository
import com.ridecomp.core.repository.MapPackStateRepository
import com.ridecomp.core.repository.ProfileRepository
import com.ridecomp.core.repository.RidePositionRepository
import com.ridecomp.core.repository.RouteRepository
import com.ridecomp.core.repository.RouteRideRepository
import com.ridecomp.core.repository.SafetyRepository
import com.ridecomp.core.repository.SegmentRepository
import com.ridecomp.core.repository.SettingsRepository
import com.ridecomp.core.repository.ShareStyleRepository
import com.ridecomp.core.repository.StravaUploadRepository
import com.ridecomp.core.repository.TrainingGoalRepository
import com.ridecomp.core.repository.TrainingPlanRepository
import com.ridecomp.core.repository.TrainingRepository
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.core.repository.WorkoutRepository
import com.ridecomp.core.usecase.BackupDatabase
import com.ridecomp.core.usecase.BackupStateRepository
import com.ridecomp.core.usecase.UpdateRepository
import com.ridecomp.data.backup.BackupStateRepositoryImpl
import com.ridecomp.data.backup.RoomBackupDatabase
import com.ridecomp.data.db.RideCompDatabase
import com.ridecomp.data.repository.ActivityAnalysisRepositoryImpl
import com.ridecomp.data.repository.ActivityDayRepositoryImpl
import com.ridecomp.data.repository.ActivityProfileRepositoryImpl
import com.ridecomp.data.repository.ActivityRepositoryImpl
import com.ridecomp.data.repository.ActivityRoutePreviewRepositoryImpl
import com.ridecomp.data.repository.ActivityYearRepositoryImpl
import com.ridecomp.data.repository.BadgeRepositoryImpl
import com.ridecomp.data.repository.BestEffortRepositoryImpl
import com.ridecomp.data.repository.BikeComponentRepositoryImpl
import com.ridecomp.data.repository.BikeRepositoryImpl
import com.ridecomp.data.repository.CityRepositoryImpl
import com.ridecomp.data.repository.DailyPlanRepositoryImpl
import com.ridecomp.data.repository.DamageNoticeRepositoryImpl
import com.ridecomp.data.repository.EventRepositoryImpl
import com.ridecomp.data.repository.GuideRepositoryImpl
import com.ridecomp.data.repository.HeatmapRepositoryImpl
import com.ridecomp.data.repository.IncidentRepositoryImpl
import com.ridecomp.data.repository.MapPackStateRepositoryImpl
import com.ridecomp.data.repository.ProfileRepositoryImpl
import com.ridecomp.data.repository.RidePositionRepositoryImpl
import com.ridecomp.data.repository.RouteRepositoryImpl
import com.ridecomp.data.repository.RouteRideRepositoryImpl
import com.ridecomp.data.repository.SafetyRepositoryImpl
import com.ridecomp.data.repository.SegmentRepositoryImpl
import com.ridecomp.data.repository.SensorRepositoryImpl
import com.ridecomp.data.repository.SettingsRepositoryImpl
import com.ridecomp.data.repository.ShareStyleRepositoryImpl
import com.ridecomp.data.repository.StravaUploadRepositoryImpl
import com.ridecomp.data.repository.TrainingGoalRepositoryImpl
import com.ridecomp.data.repository.TrainingPlanRepositoryImpl
import com.ridecomp.data.repository.TrainingRepositoryImpl
import com.ridecomp.data.repository.UpdateRepositoryImpl
import com.ridecomp.data.repository.WeatherRepositoryImpl
import com.ridecomp.data.repository.WorkoutRepositoryImpl
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** Database, DAOs and repository implementations (ARCH-03). */
val dataModule = module {
    single { RideCompDatabase.build(androidContext()) }
    single { get<RideCompDatabase>().activityDao() }
    single { get<RideCompDatabase>().trackPointDao() }
    single { get<RideCompDatabase>().eventDao() }
    single { get<RideCompDatabase>().lapDao() }
    single { get<RideCompDatabase>().profileDao() }
    single { get<RideCompDatabase>().settingsDao() }
    single { get<RideCompDatabase>().sensorDao() }
    single { get<RideCompDatabase>().activityProfileDao() }
    single { get<RideCompDatabase>().emergencyContactDao() }
    single { get<RideCompDatabase>().incidentDao() }
    single { get<RideCompDatabase>().routeDao() }
    single { get<RideCompDatabase>().bestEffortDao() }
    single { get<RideCompDatabase>().segmentDao() }
    single { get<RideCompDatabase>().trainingDao() }
    single { get<RideCompDatabase>().stravaUploadDao() }
    single { get<RideCompDatabase>().bikeDao() }
    single { get<RideCompDatabase>().bikeComponentDao() }
    single { get<RideCompDatabase>().trainingGoalDao() }
    single { get<RideCompDatabase>().dailyPlanDao() }
    single { get<RideCompDatabase>().badgeDao() }
    single { get<RideCompDatabase>().rideSpotsDao() }
    single<ActivityRepository> { ActivityRepositoryImpl(get(), get(), get(), get(), get()) }
    single<ActivityDayRepository> { ActivityDayRepositoryImpl(get()) }
    single<RouteRideRepository> { RouteRideRepositoryImpl(get()) }
    single<ActivityYearRepository> { ActivityYearRepositoryImpl(get()) }
    single<WeatherRepository> { WeatherRepositoryImpl(get()) }
    single<DamageNoticeRepository> { DamageNoticeRepositoryImpl(androidContext(), get(), get()) }
    single<HeatmapRepository> { HeatmapRepositoryImpl(get(), get()) }
    single<ActivityRoutePreviewRepository> { ActivityRoutePreviewRepositoryImpl(get()) }
    single<ProfileRepository> { ProfileRepositoryImpl(get()) }
    single<SettingsRepository> { SettingsRepositoryImpl(get(), phoneModel = Build.MODEL.orEmpty()) }
    single<ShareStyleRepository> { ShareStyleRepositoryImpl(get()) }
    single<MapPackStateRepository> { MapPackStateRepositoryImpl(get()) }
    single<RidePositionRepository> { RidePositionRepositoryImpl(get()) }
    single<SensorRepository> { SensorRepositoryImpl(get()) }
    single<ActivityProfileRepository> { ActivityProfileRepositoryImpl(get(), get()) }
    single<BikeRepository> { BikeRepositoryImpl(get(), get()) }
    single<BikeComponentRepository> { BikeComponentRepositoryImpl(get()) }
    single<WorkoutRepository> { WorkoutRepositoryImpl(get<RideCompDatabase>().workoutDao(), get()) }
    single<TrainingPlanRepository> { TrainingPlanRepositoryImpl(get()) }
    single<SafetyRepository> { SafetyRepositoryImpl(get(), get()) }
    single<IncidentRepository> { IncidentRepositoryImpl(get()) }
    single<RouteRepository> { RouteRepositoryImpl(get()) }
    single<BadgeRepository> { BadgeRepositoryImpl(get(), get()) }
    single<CityRepository> { CityRepositoryImpl(get(), get()) }
    single<BestEffortRepository> { BestEffortRepositoryImpl(get()) }
    single<ActivityAnalysisRepository> { ActivityAnalysisRepositoryImpl(get(), get()) }
    single<SegmentRepository> { SegmentRepositoryImpl(get()) }
    single<TrainingRepository> { TrainingRepositoryImpl(get()) }
    single<TrainingGoalRepository> { TrainingGoalRepositoryImpl(get()) }
    single<DailyPlanRepository> { DailyPlanRepositoryImpl(get()) }
    single<GuideRepository> { GuideRepositoryImpl(get()) }
    single<UpdateRepository> { UpdateRepositoryImpl(get()) }
    single<EventRepository> { EventRepositoryImpl(get()) }
    single<StravaUploadRepository> { StravaUploadRepositoryImpl(get()) }
    single<BackupDatabase> { RoomBackupDatabase(androidContext(), get(), get(), get()) }
    single<BackupStateRepository> { BackupStateRepositoryImpl(get()) }
}
