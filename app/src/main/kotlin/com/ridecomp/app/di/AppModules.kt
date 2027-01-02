package com.ridecomp.app.di

import com.ridecomp.app.AppViewModel
import com.ridecomp.app.DriveBackupQueue
import com.ridecomp.app.StravaQueue
import com.ridecomp.app.UploadQueues
import com.ridecomp.app.map.MapStutterViewModel
import com.ridecomp.core.engine.events.EventImageKind
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.usecase.GetEventPictureUseCase
import com.ridecomp.feature.history.di.historyFeatureModule
import com.ridecomp.feature.ride.di.rideFeatureModule
import com.ridecomp.feature.routes.di.routesFeatureModule
import com.ridecomp.feature.sensors.di.sensorsFeatureModule
import com.ridecomp.feature.settings.di.settingsFeatureModule
import com.ridecomp.feature.training.di.trainingFeatureModule
import com.ridecomp.ui.component.EventPictureKind
import com.ridecomp.ui.component.EventPictures
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** App-level ViewModels, and the event pictures of every screen. */
val appModule = module {
    factory { StravaQueue(get(), get(), get(), get()) }
    viewModel { MapStutterViewModel(get(), get(), get(), get(), get(), get()) }
    factory { DriveBackupQueue(get(), get(), get()) }
    factory { UploadQueues(get(), get()) }
    viewModel { AppViewModel(get(), get(), get(), get(), get(), get()) }
    single {
        val getPicture = get<GetEventPictureUseCase>()
        EventPictures(get<DispatcherProvider>().io) { eventId, kind ->
            getPicture(
                eventId,
                when (kind) {
                    EventPictureKind.BADGE -> EventImageKind.BADGE
                    EventPictureKind.BANNER -> EventImageKind.BANNER
                    EventPictureKind.STORY -> EventImageKind.STORY
                    EventPictureKind.SQUARE -> EventImageKind.SQUARE
                },
            )
        }
    }
}

/** Every Koin module of the app, wired once in the composition root (ARCH-02). */
val appModules: List<Module> = listOf(
    platformModule,
    dataModule,
    useCaseModule,
    appModule,
    rideFeatureModule,
    historyFeatureModule,
    settingsFeatureModule,
    trainingFeatureModule,
    sensorsFeatureModule,
    routesFeatureModule,
)
