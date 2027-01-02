package com.ridecomp.feature.history.di

import com.ridecomp.feature.history.viewmodel.ActivityDetailUseCases
import com.ridecomp.feature.history.viewmodel.ActivityDetailViewModel
import com.ridecomp.feature.history.viewmodel.ActivityMapDetailViewModel
import com.ridecomp.feature.history.viewmodel.ActivityStravaUseCases
import com.ridecomp.feature.history.viewmodel.BadgeShareViewModel
import com.ridecomp.feature.history.viewmodel.BadgeSummaryViewModel
import com.ridecomp.feature.history.viewmodel.BadgesViewModel
import com.ridecomp.feature.history.viewmodel.EditRideViewModel
import com.ridecomp.feature.history.viewmodel.HistoryViewModel
import com.ridecomp.feature.history.viewmodel.RewardsViewModel
import com.ridecomp.feature.history.viewmodel.RideComparisonViewModel
import com.ridecomp.feature.history.viewmodel.RideHeatmapViewModel
import com.ridecomp.feature.history.viewmodel.RoutePreviewViewModel
import com.ridecomp.feature.history.viewmodel.StravaHelpViewModel
import com.ridecomp.feature.history.viewmodel.StreakReminderViewModel
import com.ridecomp.feature.history.viewmodel.WorkoutResultViewModel
import com.ridecomp.feature.history.viewmodel.YearInRideViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** ViewModels of the history feature; use cases come from the app graph. */
val historyFeatureModule = module {
    factory {
        ActivityDetailUseCases(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(), get(), get(), get(),
        )
    }
    viewModel { HistoryViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    factory { ActivityStravaUseCases(get(), get(), get()) }
    viewModel { params ->
        ActivityDetailViewModel(activityId = params.get(), useCases = get(), strava = get(), dispatchers = get())
    }
    viewModel { params -> EditRideViewModel(params.get(), get(), get(), get()) }
    viewModel { StravaHelpViewModel(get()) }
    viewModel { params -> RoutePreviewViewModel(activityId = params.get(), loadPreview = get()) }
    viewModel { params -> ActivityMapDetailViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { params -> WorkoutResultViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { params -> RideComparisonViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { RideHeatmapViewModel(get(), get(), get(), get()) }
    viewModel { BadgesViewModel(get(), get()) }
    viewModel { BadgeShareViewModel(get(), get()) }
    viewModel { BadgeSummaryViewModel(get(), get()) }
    viewModel { StreakReminderViewModel(get(), get()) }
    viewModel { params -> RewardsViewModel(rideId = params.getOrNull(), get(), get(), get()) }
    viewModel { YearInRideViewModel(get(), get(), get(), get(), get()) }
}
