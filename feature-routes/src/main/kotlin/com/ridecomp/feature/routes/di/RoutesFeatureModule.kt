package com.ridecomp.feature.routes.di

import com.ridecomp.feature.routes.viewmodel.RouteDetailUseCases
import com.ridecomp.feature.routes.viewmodel.RouteDetailViewModel
import com.ridecomp.feature.routes.viewmodel.RouteMapDetailViewModel
import com.ridecomp.feature.routes.viewmodel.RoutePlannerUseCases
import com.ridecomp.feature.routes.viewmodel.RoutePlannerViewModel
import com.ridecomp.feature.routes.viewmodel.RouteShapeViewModel
import com.ridecomp.feature.routes.viewmodel.RoutesViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** ViewModels of the routes feature; use cases come from the app graph. */
val routesFeatureModule = module {
    viewModel { RoutesViewModel(get(), get(), get(), get()) }
    factory {
        RoutePlannerUseCases(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModel { params ->
        RoutePlannerViewModel(
            routeId = params.getOrNull<Long>(),
            spotId = params.getOrNull<String>(),
            planner = get(),
            useCases = get(),
            savedState = get(),
        )
    }
    factory {
        RouteDetailUseCases(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
        )
    }
    viewModel { params -> RouteDetailViewModel(routeId = params.get(), useCases = get(), dispatchers = get()) }
    viewModel { params -> RouteShapeViewModel(routeId = params.get(), getPoints = get()) }
    viewModel { params -> RouteMapDetailViewModel(params.get(), get(), get(), get(), get()) }
}
