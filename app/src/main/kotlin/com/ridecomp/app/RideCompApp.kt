package com.ridecomp.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ridecomp.app.map.MapStutterViewModel
import com.ridecomp.app.navigation.AppRoutes
import com.ridecomp.app.navigation.IncomingDebugScreen
import com.ridecomp.app.navigation.IncomingGpx
import com.ridecomp.app.navigation.IncomingStravaAuth
import com.ridecomp.app.navigation.IncomingWidget
import com.ridecomp.app.navigation.RideCompNavHost
import com.ridecomp.app.navigation.TopLevelDestination
import com.ridecomp.app.navigation.navigateToTopLevel
import com.ridecomp.core.source.Logger
import com.ridecomp.feature.settings.ui.MapStutterCard
import com.ridecomp.ui.component.BottomNavItem
import com.ridecomp.ui.component.RideCompBottomNav
import com.ridecomp.ui.map.LocalMapMotionWatch
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.isLandscape
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Root composable: bottom navigation + navigation graph; first launch starts with onboarding. */
@Composable
fun RideCompApp(modifier: Modifier = Modifier, viewModel: AppViewModel = koinViewModel()) {
    val isOnboardingDone by viewModel.isOnboardingDone.collectAsStateWithLifecycle()
    val done = isOnboardingDone
    if (done == null) {
        // Loading the first-launch flag: keep the black window, no flash of the wrong screen.
        Box(modifier = modifier.fillMaxSize().background(RideCompTheme.colors.bg))
        return
    }
    LifecycleStartEffect(viewModel) {
        viewModel.onAppShown()
        onStopOrDispose { }
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val incomingGpx by IncomingGpx.uri.collectAsStateWithLifecycle()
    // A GPX opened from another app: show the routes tab, which imports it (onboarding comes first).
    LaunchedEffect(incomingGpx, done) {
        if (incomingGpx != null && done) navController.navigateToTopLevel(TopLevelDestination.ROUTES)
    }
    val stravaRedirect by IncomingStravaAuth.redirect.collectAsStateWithLifecycle()
    // Back from Strava's authorize page: the Strava screen finishes the connection.
    LaunchedEffect(stravaRedirect, done) {
        if (stravaRedirect != null && done) navController.navigate(AppRoutes.STRAVA) { launchSingleTop = true }
    }
    val widgetTarget by IncomingWidget.target.collectAsStateWithLifecycle()
    // The widget button: the pre-ride check, or the ride already running (T9.2).
    LaunchedEffect(widgetTarget, done) {
        val target = widgetTarget ?: return@LaunchedEffect
        if (!done) return@LaunchedEffect
        when (target) {
            IncomingWidget.Target.PRE_RIDE -> navController.navigate(AppRoutes.preRide()) { launchSingleTop = true }
            IncomingWidget.Target.RIDE -> navController.navigate(AppRoutes.RIDE) { launchSingleTop = true }
            IncomingWidget.Target.TRAINING -> navController.navigateToTopLevel(TopLevelDestination.TRAINING)
        }
        IncomingWidget.consumed()
    }
    DebugScreenEffect(navController, isOnboardingDone = done)
    val isFullScreen = AppRoutes.isFullScreen(route, isLandscape())
    Scaffold(
        modifier = modifier,
        containerColor = RideCompTheme.colors.bg,
        // Maps and sensors opened from onboarding must lead back to it, not to another tab.
        bottomBar = { if (done && !isFullScreen) RideCompBottomBar(navController, route) },
    ) { innerPadding ->
        // Consumed, so imePadding() on a page does not count the bottom bar a second time.
        MapStutterHost(route = route, modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
            RideCompNavHost(
                navController = navController,
                startDestination = if (done) TopLevelDestination.START.route else AppRoutes.ONBOARDING,
            )
        }
    }
}

/**
 * Watches the maps of [content] and lays the offer of a lighter level over the one that stuttered (T27.7). Never on the
 * ride screen; during a ride the offer itself is withheld on every screen. The route planner has its buttons at the
 * bottom, so there the card takes the upper half, over the map; its text scrolls when that is too low.
 */
@Composable
private fun MapStutterHost(
    route: String?,
    modifier: Modifier = Modifier,
    viewModel: MapStutterViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val offer by viewModel.offer.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalMapMotionWatch provides viewModel) {
        Box(modifier) {
            content()
            offer?.takeIf { route != AppRoutes.RIDE }?.let {
                LaunchedEffect(it) { viewModel.onOfferShown(it) }
                val isPlanner = route == AppRoutes.ROUTE_PLANNER
                Box(
                    modifier = Modifier
                        .align(if (isPlanner) Alignment.TopCenter else Alignment.BottomCenter)
                        .fillMaxHeight(if (isPlanner) PLANNER_CARD_MAX_PART else 1f)
                        .padding(horizontal = RideCompDimens.spacingM)
                        .padding(
                            top = RideCompDimens.spacingM,
                            // The planner has no bottom bar whose raised button must stay clear.
                            bottom = if (isPlanner) RideCompDimens.spacingM else RideCompDimens.screenPaddingBottom,
                        ),
                    contentAlignment = if (isPlanner) Alignment.TopCenter else Alignment.BottomCenter,
                ) {
                    MapStutterCard(
                        offer = it,
                        onSwitch = { viewModel.onSwitch(it) },
                        onKeep = { viewModel.onKeep(it) },
                    )
                }
            }
        }
    }
}

/** Debug builds only: the comparison screenshot script opens one screen on top of the start screen (T13.2). */
@Composable
private fun DebugScreenEffect(navController: NavHostController, isOnboardingDone: Boolean) {
    val debugScreen by IncomingDebugScreen.route.collectAsStateWithLifecycle()
    val logger = koinInject<Logger>()
    LaunchedEffect(debugScreen, isOnboardingDone) {
        val screen = debugScreen ?: return@LaunchedEffect
        if (!isOnboardingDone) return@LaunchedEffect
        try {
            navController.navigate(screen) {
                popUpTo(navController.graph.startDestinationId)
                launchSingleTop = true
            }
        } catch (e: IllegalArgumentException) {
            logger.warn(DEBUG_SCREEN_TAG, e) { "No screen $screen" }
        }
        IncomingDebugScreen.consumed()
    }
}

/** The planner keeps at least about half of the screen for the map. */
private const val PLANNER_CARD_MAX_PART = 0.5f

private const val DEBUG_SCREEN_TAG = "DebugScreen"

@Composable
private fun RideCompBottomBar(navController: NavHostController, route: String?) {
    val current = TopLevelDestination.fromRoute(route)
    val tabs = TopLevelDestination.TABS
    val items = tabs.map { destination ->
        BottomNavItem(
            label = stringResource(destination.labelRes),
            iconRes = destination.iconRes,
            isSelected = destination == current,
            selectedIconRes = destination.selectedIconRes,
        )
    }.toImmutableList()
    RideCompBottomNav(
        items = items,
        onSelect = { index -> navController.navigateToTopLevel(tabs[index]) },
        centerItem = BottomNavItem(
            stringResource(TopLevelDestination.HOME.labelRes),
            TopLevelDestination.HOME.iconRes,
            isSelected = current == TopLevelDestination.HOME,
        ),
        onCenterClick = { navController.navigateToTopLevel(TopLevelDestination.HOME) },
    )
}
