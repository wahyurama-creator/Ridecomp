package com.ridecomp.app.navigation

import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.ridecomp.app.DevTools
import com.ridecomp.app.R
import com.ridecomp.core.model.BuiltInWorkout
import com.ridecomp.core.model.GuideTip
import com.ridecomp.core.model.GuideTopic
import com.ridecomp.core.model.PlanRef
import com.ridecomp.feature.history.ui.ActivityDetailRoute
import com.ridecomp.feature.history.ui.ActivityMapDetailRoute
import com.ridecomp.feature.history.ui.AlmostThereEntry
import com.ridecomp.feature.history.ui.BadgeSummaryPrompt
import com.ridecomp.feature.history.ui.BadgeSummaryRoute
import com.ridecomp.feature.history.ui.BadgesRoute
import com.ridecomp.feature.history.ui.CitiesRoute
import com.ridecomp.feature.history.ui.CityRoute
import com.ridecomp.feature.history.ui.EditRideRoute
import com.ridecomp.feature.history.ui.HistoryRoute
import com.ridecomp.feature.history.ui.PassportPageRoute
import com.ridecomp.feature.history.ui.RewardsRoute
import com.ridecomp.feature.history.ui.RideComparisonRoute
import com.ridecomp.feature.history.ui.RideHeatmapRoute
import com.ridecomp.feature.history.ui.StravaHelpRoute
import com.ridecomp.feature.history.ui.StreakButton
import com.ridecomp.feature.history.ui.WorkoutResultRoute
import com.ridecomp.feature.history.ui.YearInRideRoute
import com.ridecomp.feature.history.viewmodel.RideComparisonArgs
import com.ridecomp.feature.ride.ui.ActivityProfileEditorRoute
import com.ridecomp.feature.ride.ui.ActivityProfilesRoute
import com.ridecomp.feature.ride.ui.BikeEditorRoute
import com.ridecomp.feature.ride.ui.BikesRoute
import com.ridecomp.feature.ride.ui.ComponentEditorRoute
import com.ridecomp.feature.ride.ui.DataPagesEditorRoute
import com.ridecomp.feature.ride.ui.HomeRoute
import com.ridecomp.feature.ride.ui.OnboardingBikeStep
import com.ridecomp.feature.ride.ui.PreRideRoute
import com.ridecomp.feature.ride.ui.RideRoute
import com.ridecomp.feature.ride.ui.SummaryRoute
import com.ridecomp.feature.ride.viewmodel.BikeTarget
import com.ridecomp.feature.ride.viewmodel.ComponentTarget
import com.ridecomp.feature.ride.viewmodel.PreRideArgs
import com.ridecomp.feature.routes.ui.RouteDetailRoute
import com.ridecomp.feature.routes.ui.RouteMapDetailRoute
import com.ridecomp.feature.routes.ui.RoutePlannerRoute
import com.ridecomp.feature.routes.ui.RoutesRoute
import com.ridecomp.feature.sensors.ui.SensorsRoute
import com.ridecomp.feature.settings.ui.AppUpdateRoute
import com.ridecomp.feature.settings.ui.BackupRoute
import com.ridecomp.feature.settings.ui.BatteryHelpRoute
import com.ridecomp.feature.settings.ui.DisplayRoute
import com.ridecomp.feature.settings.ui.DriveBackupRoute
import com.ridecomp.feature.settings.ui.GuideTip
import com.ridecomp.feature.settings.ui.HelpRoute
import com.ridecomp.feature.settings.ui.HelpTopicScreen
import com.ridecomp.feature.settings.ui.LanguageRoute
import com.ridecomp.feature.settings.ui.MapDetailRoute
import com.ridecomp.feature.settings.ui.OfflineMapsRoute
import com.ridecomp.feature.settings.ui.OnboardingLinks
import com.ridecomp.feature.settings.ui.OnboardingRoute
import com.ridecomp.feature.settings.ui.OssLicensesRoute
import com.ridecomp.feature.settings.ui.ProfileRoute
import com.ridecomp.feature.settings.ui.RideSettingsRoute
import com.ridecomp.feature.settings.ui.SafetyRoute
import com.ridecomp.feature.settings.ui.SettingsRoute
import com.ridecomp.feature.settings.ui.SettingsSection
import com.ridecomp.feature.settings.ui.StravaRoute
import com.ridecomp.feature.training.model.PlanRefArg
import com.ridecomp.feature.training.ui.NewRecordsCard
import com.ridecomp.feature.training.ui.PlanBuilderRoute
import com.ridecomp.feature.training.ui.PlanDetailRoute
import com.ridecomp.feature.training.ui.PlansRoute
import com.ridecomp.feature.training.ui.RecordsRoute
import com.ridecomp.feature.training.ui.RideResultsCard
import com.ridecomp.feature.training.ui.SegmentDetailRoute
import com.ridecomp.feature.training.ui.SegmentEditorRoute
import com.ridecomp.feature.training.ui.SegmentsRoute
import com.ridecomp.feature.training.ui.TrainingRoute
import com.ridecomp.feature.training.ui.WorkoutEditorRoute
import com.ridecomp.feature.training.ui.WorkoutsRoute
import com.ridecomp.feature.training.ui.share.ShareCardRoute
import com.ridecomp.ui.component.ScreenScaffold

/** Routes that are not bottom-bar tabs, in one place. */
@Suppress("TooManyFunctions") // One route builder per destination.
object AppRoutes {
    const val ONBOARDING = "onboarding"

    /** Sensors (T16.5): no longer a bottom-bar tab, reached from Home and the pre-ride flow. */
    const val SENSORS = "sensors"
    const val ARG_ROUTE_ID = "routeId"
    private const val PRE_RIDE_PATH = "pre_ride"
    const val PRE_RIDE = "$PRE_RIDE_PATH?$ARG_ROUTE_ID={$ARG_ROUTE_ID}&" +
        "${WorkoutRoutes.ARG_WORKOUT_ID}={${WorkoutRoutes.ARG_WORKOUT_ID}}"

    /** Pre-ride with a route to follow (T3.6) and a workout to ride (T23.3b). */
    fun preRide(routeId: Long? = null, workoutId: Long? = null): String =
        "$PRE_RIDE_PATH?$ARG_ROUTE_ID=${routeId ?: NO_ID}&${WorkoutRoutes.ARG_WORKOUT_ID}=${workoutId ?: NO_ID}"
    const val RIDE = "ride"
    const val SUMMARY = "summary"
    const val PROFILE = "profile"
    const val RIDE_SETTINGS = "ride_settings"
    const val BATTERY_HELP = "battery_help"
    const val ARG_PROFILE_ID = "profileId"
    const val DATA_PAGES = "data_pages?$ARG_PROFILE_ID={$ARG_PROFILE_ID}"
    const val ACTIVITY_PROFILES = "activity_profiles"
    const val SAFETY = "safety"
    const val BACKUP = "backup"
    const val ARG_BACKUP_URI = "uri"
    const val BACKUP_FILE = "backup_file?$ARG_BACKUP_URI={$ARG_BACKUP_URI}"

    /** Backup to a file; with [driveUri] the restore of a backup brought from Google Drive. */
    fun backupFile(driveUri: String? = null): String =
        if (driveUri == null) "backup_file" else "backup_file?$ARG_BACKUP_URI=${Uri.encode(driveUri)}"
    const val OFFLINE_MAPS = "offline_maps"
    const val MAP_DETAIL = "map_detail"
    const val LICENSES = "licenses"
    const val APP_UPDATE = "app_update"
    const val STRAVA = "strava"
    const val LANGUAGE = "language"
    const val DISPLAY = "display"
    const val HELP = "help"
    const val ARG_TOPIC = "topic"
    const val HELP_TOPIC = "help/{$ARG_TOPIC}"

    fun helpTopic(topic: GuideTopic): String = "help/${topic.name}"
    const val ROUTE_DETAIL = "route/{$ARG_ROUTE_ID}"

    fun routeDetail(routeId: Long): String = "route/$routeId"

    /** The rider draws a route (T31.3). */
    private const val ROUTE_PLANNER_PATH = "route_planner"
    const val ARG_SPOT_ID = "spotId"
    const val ROUTE_PLANNER = "$ROUTE_PLANNER_PATH?$ARG_ROUTE_ID={$ARG_ROUTE_ID}&$ARG_SPOT_ID={$ARG_SPOT_ID}"

    /** [routeId]: a drawn route to edit (T31.5). */
    fun routePlanner(routeId: Long? = null): String = "$ROUTE_PLANNER_PATH?$ARG_ROUTE_ID=${routeId ?: NO_ID}"

    /** With the way to a spot of a city (T39.10b). */
    fun routeToSpot(spotId: String): String = "$ROUTE_PLANNER_PATH?$ARG_SPOT_ID=$spotId"
    const val ROUTE_MAP = "route_map/{$ARG_ROUTE_ID}"

    fun routeMap(routeId: Long): String = "route_map/$routeId"
    const val ACTIVITY_PROFILE = "activity_profile/{$ARG_PROFILE_ID}"

    fun dataPages(profileId: Long? = null): String =
        if (profileId == null) "data_pages" else "data_pages?$ARG_PROFILE_ID=$profileId"

    fun activityProfile(profileId: Long): String = "activity_profile/$profileId"
    const val STRAVA_HELP = "strava_help"
    const val YEAR_IN_RIDE = "year_in_ride"
    const val RIDE_HEATMAP = "ride_heatmap"
    const val BADGES = "badges"
    const val PASSPORT = "passport"
    const val CITIES = "cities"
    const val ARG_CITY_ID = "cityId"
    const val CITY = "city/{$ARG_CITY_ID}"

    fun city(cityId: String): String = "city/$cityId"
    const val BADGE_SUMMARY = "badge_summary"
    const val DEVELOPER = "developer"
    const val ARG_ACTIVITY_ID = "activityId"
    const val ACTIVITY_MAP = "activity_map/{$ARG_ACTIVITY_ID}"
    const val ARG_JUST_SAVED = "justSaved"
    const val ACTIVITY_DETAIL = "activity/{$ARG_ACTIVITY_ID}?$ARG_JUST_SAVED={$ARG_JUST_SAVED}"
    const val REWARDS = "rewards?$ARG_ACTIVITY_ID={$ARG_ACTIVITY_ID}"

    const val NO_ACTIVITY = -1L

    /** Missing optional id argument. */
    const val NO_ID = -1L

    fun activityDetail(activityId: Long): String = "activity/$activityId"

    /** Followed by what the ride brought, once that is known (T39.4). */
    fun savedActivityDetail(activityId: Long): String = "activity/$activityId?$ARG_JUST_SAVED=true"

    /** The streak and new badges of a ride, or every badge not opened yet. */
    fun rewards(activityId: Long? = null): String = "rewards?$ARG_ACTIVITY_ID=${activityId ?: NO_ID}"

    const val EDIT_RIDE = "edit_ride/{$ARG_ACTIVITY_ID}"

    fun editRide(activityId: Long): String = "edit_ride/$activityId"

    const val WORKOUT_RESULT = "workout_result/{$ARG_ACTIVITY_ID}"

    fun workoutResult(activityId: Long): String = "workout_result/$activityId"

    const val ARG_OTHER_ID = "otherId"
    const val COMPARE_RIDES = "compare_rides/{$ARG_ACTIVITY_ID}?$ARG_OTHER_ID={$ARG_OTHER_ID}"

    /** Two rides over the same route (T29.2); without [otherId] the ride is the only one there. */
    fun compareRides(activityId: Long, otherId: Long?): String =
        "compare_rides/$activityId?$ARG_OTHER_ID=${otherId ?: NO_ID}"

    fun activityMap(activityId: Long): String = "activity_map/$activityId"

    const val ARG_SEGMENT_ID = "segmentId"
    const val SEGMENT_DETAIL = "segment/{$ARG_SEGMENT_ID}"
    const val ARG_START_MS = "startMs"
    const val ARG_END_MS = "endMs"
    const val NO_WINDOW = -1L
    const val NEW_SEGMENT = "segment_new/{$ARG_ACTIVITY_ID}?$ARG_START_MS={$ARG_START_MS}&$ARG_END_MS={$ARG_END_MS}"

    fun segmentDetail(segmentId: Long): String = "segment/$segmentId"

    /** The segment editor, on a best effort's [windowMs] when given ("mark as sprint", T11.8). */
    fun newSegment(activityId: Long, windowMs: LongRange? = null): String = if (windowMs == null) {
        "segment_new/$activityId"
    } else {
        "segment_new/$activityId?$ARG_START_MS=${windowMs.first}&$ARG_END_MS=${windowMs.last}"
    }

    const val SHARE_CARD = "share/{$ARG_ACTIVITY_ID}"

    fun shareCard(activityId: Long): String = "share/$activityId"

    /** Full-screen routes where the bottom bar is hidden (ride flow, onboarding, unsaved text). */
    private val FULL_SCREEN: Set<String> =
        setOf(ONBOARDING, PRE_RIDE, RIDE, SUMMARY, ROUTE_PLANNER, SHARE_CARD, REWARDS, BADGE_SUMMARY, EDIT_RIDE)

    /** Maps that need the height of the bottom bar when the phone lies on its side (T10.25). */
    private val FULL_SCREEN_LANDSCAPE: Set<String> = setOf(ROUTE_MAP, ACTIVITY_MAP, RIDE_HEATMAP)

    fun isFullScreen(route: String?, isLandscape: Boolean): Boolean =
        route in FULL_SCREEN || (isLandscape && route in FULL_SCREEN_LANDSCAPE)
}

/**
 * App navigation graph. Feature screens only expose callbacks; navigation decisions live here
 * (ARCH-07: ViewModels and screens never hold a NavController).
 */
@Composable
fun RideCompNavHost(navController: NavHostController, startDestination: String, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable(AppRoutes.ONBOARDING) {
            OnboardingRoute(
                onDone = { navController.navigateClearingBackStack(TopLevelDestination.HOME.route) },
                links = OnboardingLinks(
                    onOpenMaps = { navController.navigate(AppRoutes.OFFLINE_MAPS) },
                    onOpenSensors = { navController.navigate(AppRoutes.SENSORS) },
                    onRestore = { navController.navigate(AppRoutes.BACKUP) },
                ),
                bikeStep = { onSaved -> OnboardingBikeStep(onSaved = onSaved) },
            )
        }
        rideGraph(navController)
        bikeGraph(navController)
        planGraph(navController)
        workoutGraph(navController)
        historyGraph(navController)
        composable(TopLevelDestination.TRAINING.route) {
            ScreenScaffold(title = stringResource(R.string.nav_training)) {
                TrainingTab(navController)
            }
        }
        segmentGraph(navController)
        composable(TopLevelDestination.ROUTES.route) {
            val incoming by IncomingGpx.uri.collectAsStateWithLifecycle()
            RoutesRoute(
                onOpenRoute = { navController.navigate(AppRoutes.routeDetail(it)) },
                onCreateRoute = { navController.navigate(AppRoutes.routePlanner()) { launchSingleTop = true } },
                incomingUri = incoming,
                onIncomingHandled = IncomingGpx::consumed,
                tipContent = {
                    GuideTip(GuideTip.ROUTES, onLearnMore = { navController.navigate(AppRoutes.helpTopic(it)) })
                },
            )
        }
        composable(
            AppRoutes.ROUTE_PLANNER,
            arguments = listOf(
                optionalIdArgument(AppRoutes.ARG_ROUTE_ID),
                navArgument(AppRoutes.ARG_SPOT_ID) { nullable = true },
            ),
        ) { entry ->
            RoutePlannerRoute(
                routeId = entry.optionalId(AppRoutes.ARG_ROUTE_ID),
                spotId = entry.arguments?.getString(AppRoutes.ARG_SPOT_ID),
                onSaved = { routeId, isEdited ->
                    navController.navigate(AppRoutes.routeDetail(routeId)) {
                        // The page of the edited route shows its old line: a new one takes its place.
                        popUpTo(if (isEdited) AppRoutes.ROUTE_DETAIL else AppRoutes.ROUTE_PLANNER) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() },
                onOpenOfflineMaps = { navController.navigate(AppRoutes.OFFLINE_MAPS) { launchSingleTop = true } },
            )
        }
        composable(
            AppRoutes.ROUTE_MAP,
            arguments = listOf(navArgument(AppRoutes.ARG_ROUTE_ID) { type = NavType.LongType }),
        ) { entry ->
            RouteMapDetailRoute(
                routeId = entry.arguments?.getLong(AppRoutes.ARG_ROUTE_ID) ?: AppRoutes.NO_ID,
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            AppRoutes.ROUTE_DETAIL,
            arguments = listOf(navArgument(AppRoutes.ARG_ROUTE_ID) { type = NavType.LongType }),
        ) { entry ->
            RouteDetailRoute(
                routeId = entry.arguments?.getLong(AppRoutes.ARG_ROUTE_ID) ?: AppRoutes.NO_ID,
                onOpenOfflineMaps = { navController.navigate(AppRoutes.OFFLINE_MAPS) },
                onBack = { navController.popBackStack() },
                onOpenRoute = {
                    navController.navigate(AppRoutes.routeDetail(it)) {
                        popUpTo(AppRoutes.ROUTE_DETAIL) {
                            inclusive =
                                true
                        }
                    }
                },
                onDeleted = { navController.popBackStack() },
                onEditRoute = { navController.navigate(AppRoutes.routePlanner(it)) { launchSingleTop = true } },
                onOpenRouteMap = { navController.navigate(AppRoutes.routeMap(it)) },
                onRideRoute = { navController.navigate(AppRoutes.preRide(it, navController.workoutOfRouteChoice())) },
            )
        }
        composable(AppRoutes.SENSORS) {
            SensorsRoute(
                onBack = { navController.popBackStack() },
                onOpenWatchGuide = { navController.navigate(AppRoutes.helpTopic(GuideTopic.WATCHES)) },
                tipContent = {
                    GuideTip(GuideTip.SENSORS, onLearnMore = { navController.navigate(AppRoutes.helpTopic(it)) })
                },
            )
        }
        composable(TopLevelDestination.SETTINGS.route) {
            SettingsRoute(
                onSectionClick = { section -> openSection(section, navController) },
                isDeveloperMenuVisible = DevTools.IS_DEVELOPER_MENU_AVAILABLE,
            )
        }
        composable(AppRoutes.PROFILE) { ProfileRoute(onSaved = { navController.popBackStack() }) }
        composable(AppRoutes.RIDE_SETTINGS) { RideSettingsRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.BATTERY_HELP) { BatteryHelpRoute(onBack = { navController.popBackStack() }) }
        composable(
            AppRoutes.DATA_PAGES,
            arguments = listOf(optionalIdArgument(AppRoutes.ARG_PROFILE_ID)),
        ) { entry ->
            DataPagesEditorRoute(
                onDone = { navController.popBackStack() },
                profileId = entry.optionalId(AppRoutes.ARG_PROFILE_ID),
            )
        }
        composable(AppRoutes.SAFETY) { SafetyRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.OFFLINE_MAPS) {
            OfflineMapsRoute(
                onBack = { navController.popBackStack() },
                onOpenMapDetail = { navController.navigate(AppRoutes.MAP_DETAIL) { launchSingleTop = true } },
                tipContent = {
                    GuideTip(GuideTip.OFFLINE_MAPS, onLearnMore = { navController.navigate(AppRoutes.helpTopic(it)) })
                },
            )
        }
        composable(AppRoutes.MAP_DETAIL) { MapDetailRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.LICENSES) { OssLicensesRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.APP_UPDATE) { AppUpdateRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.LANGUAGE) { LanguageRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.DISPLAY) { DisplayRoute(onBack = { navController.popBackStack() }) }
        composable(AppRoutes.STRAVA) {
            val redirect by IncomingStravaAuth.redirect.collectAsStateWithLifecycle()
            StravaRoute(
                onBack = { navController.popBackStack() },
                redirect = redirect,
                onRedirectHandled = IncomingStravaAuth::consumed,
            )
        }
        composable(AppRoutes.BACKUP) {
            DriveBackupRoute(
                rememberConsent = { rememberDriveConsentLauncher(it) },
                onOpenFile = { navController.navigate(AppRoutes.backupFile()) },
                onRestore = { navController.navigate(AppRoutes.backupFile(it)) },
                onBack = { navController.popBackStack() },
                tipContent = {
                    GuideTip(GuideTip.BACKUP, onLearnMore = { navController.navigate(AppRoutes.helpTopic(it)) })
                },
            )
        }
        composable(
            AppRoutes.BACKUP_FILE,
            arguments = listOf(
                navArgument(AppRoutes.ARG_BACKUP_URI) {
                    type = NavType.StringType
                    nullable = true
                },
            ),
        ) { entry ->
            BackupRoute(
                onBack = { navController.popBackStack() },
                driveUri = entry.arguments?.getString(AppRoutes.ARG_BACKUP_URI),
            )
        }
        composable(AppRoutes.HELP) {
            HelpRoute(
                onOpenTopic = { navController.navigate(AppRoutes.helpTopic(it)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            AppRoutes.HELP_TOPIC,
            arguments = listOf(navArgument(AppRoutes.ARG_TOPIC) { type = NavType.StringType }),
        ) { entry ->
            val topic = GuideTopic.entries.firstOrNull { it.name == entry.arguments?.getString(AppRoutes.ARG_TOPIC) }
            if (topic != null) HelpTopicScreen(topic, onBack = { navController.popBackStack() })
        }
        composable(AppRoutes.ACTIVITY_PROFILES) {
            ActivityProfilesRoute(
                onOpen = { navController.navigate(AppRoutes.activityProfile(it)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            AppRoutes.ACTIVITY_PROFILE,
            arguments = listOf(navArgument(AppRoutes.ARG_PROFILE_ID) { type = NavType.LongType }),
        ) { entry ->
            val profileId = entry.arguments?.getLong(AppRoutes.ARG_PROFILE_ID) ?: AppRoutes.NO_ID
            ActivityProfileEditorRoute(
                profileId = profileId,
                onEditPages = { navController.navigate(AppRoutes.dataPages(it)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppRoutes.DEVELOPER) { DevTools.DeveloperScreen() }
    }
}

private fun NavGraphBuilder.homeDestination(navController: NavHostController) {
    composable(TopLevelDestination.HOME.route) {
        HomeRoute(
            onOpenPreRide = { navController.navigate(AppRoutes.preRide()) },
            onOpenRide = { navController.navigate(AppRoutes.RIDE) { launchSingleTop = true } },
            onOpenBackup = { navController.navigate(AppRoutes.BACKUP) },
            tipContent = {
                GuideTip(GuideTip.FIRST_RIDE, onLearnMore = { navController.navigate(AppRoutes.helpTopic(it)) })
            },
            onOpenSensors = { navController.navigate(AppRoutes.SENSORS) },
            onOpenTraining = { navController.navigateToTopLevel(TopLevelDestination.TRAINING) },
            onOpenMaps = { navController.navigate(AppRoutes.OFFLINE_MAPS) },
            onOpenUpdate = { navController.navigate(AppRoutes.APP_UPDATE) },
            onOpenActivity = { navController.navigate(AppRoutes.activityDetail(it)) },
            streakContent = { StreakButton() },
        )
        BadgeSummaryPrompt(onShow = { navController.navigate(AppRoutes.BADGE_SUMMARY) })
    }
}

private fun NavGraphBuilder.rideGraph(navController: NavHostController) {
    homeDestination(navController)
    preRideDestination(navController)
    composable(AppRoutes.RIDE) {
        RideRoute(
            onFinished = {
                navController.navigate(AppRoutes.SUMMARY) { popUpTo(AppRoutes.RIDE) { inclusive = true } }
            },
            onClosed = { navController.navigateClearingBackStack(TopLevelDestination.HOME.route) },
        )
    }
    composable(AppRoutes.SUMMARY) {
        SummaryRoute(
            onSaved = { activityId ->
                navController.navigateClearingBackStack(TopLevelDestination.HISTORY.route)
                navController.navigate(AppRoutes.savedActivityDetail(activityId))
            },
            onContinued = {
                navController.navigate(AppRoutes.RIDE) { popUpTo(AppRoutes.SUMMARY) { inclusive = true } }
            },
            onDiscarded = { navController.navigateClearingBackStack(TopLevelDestination.HOME.route) },
            newRecordsContent = { activityId -> NewRecordsCard(activityId) },
        )
    }
}

/** Pages about all rides together, opened from History. */
private fun NavGraphBuilder.allRidesGraph(navController: NavHostController) {
    composable(AppRoutes.YEAR_IN_RIDE) { YearInRideRoute(onBack = { navController.popBackStack() }) }
    composable(AppRoutes.RIDE_HEATMAP) { RideHeatmapRoute(onBack = { navController.popBackStack() }) }
    composable(AppRoutes.BADGES) {
        BadgesRoute(
            onBack = { navController.popBackStack() },
            onOpenPassport = { navController.navigate(AppRoutes.PASSPORT) },
            onOpenCities = { navController.navigate(AppRoutes.CITIES) },
            onOpenNew = { navController.navigate(AppRoutes.rewards()) },
        )
    }
    cityBadges(navController)
    composable(AppRoutes.PASSPORT) { PassportPageRoute(onBack = { navController.popBackStack() }) }
    composable(AppRoutes.REWARDS, arguments = listOf(optionalIdArgument(AppRoutes.ARG_ACTIVITY_ID))) { entry ->
        RewardsRoute(
            rideId = entry.optionalId(AppRoutes.ARG_ACTIVITY_ID),
            onDone = { navController.popBackStack() },
        )
    }
    composable(AppRoutes.BADGE_SUMMARY) {
        BadgeSummaryRoute(
            onOpenBadges = {
                navController.navigate(AppRoutes.BADGES) { popUpTo(AppRoutes.BADGE_SUMMARY) { inclusive = true } }
            },
            onClose = { navController.popBackStack() },
        )
    }
}

/** The badges of cities (T39.10b). */
private fun NavGraphBuilder.cityBadges(navController: NavHostController) {
    composable(AppRoutes.CITIES) {
        CitiesRoute(
            onBack = { navController.popBackStack() },
            onOpenCity = { navController.navigate(AppRoutes.city(it)) },
            onOpenNew = { navController.navigate(AppRoutes.rewards()) },
        )
    }
    composable(AppRoutes.CITY) { entry ->
        CityRoute(
            cityId = entry.arguments?.getString(AppRoutes.ARG_CITY_ID).orEmpty(),
            onBack = { navController.popBackStack() },
            onOpenNew = { navController.navigate(AppRoutes.rewards()) },
            onMakeRoute = { navController.navigate(AppRoutes.routeToSpot(it)) { launchSingleTop = true } },
        )
    }
}

private fun NavGraphBuilder.historyGraph(navController: NavHostController) {
    composable(TopLevelDestination.HISTORY.route) {
        HistoryRoute(
            onStartRide = { navController.navigate(AppRoutes.preRide()) },
            onOpenActivity = { id -> navController.navigate(AppRoutes.activityDetail(id)) },
            onOpenActivityMap = { id -> navController.navigate(AppRoutes.activityMap(id)) },
            onRestore = { navController.navigate(AppRoutes.BACKUP) },
            onOpenYearInRide = { navController.navigate(AppRoutes.YEAR_IN_RIDE) },
            onOpenHeatmap = { navController.navigate(AppRoutes.RIDE_HEATMAP) },
            onOpenBadges = { navController.navigate(AppRoutes.BADGES) },
            recordsContent = {
                RecordsRoute(onOpenActivity = { id -> navController.navigate(AppRoutes.activityDetail(id)) })
            },
            segmentsContent = {
                SegmentsRoute(onOpenSegment = { id -> navController.navigate(AppRoutes.segmentDetail(id)) })
            },
        )
    }
    allRidesGraph(navController)
    composable(
        AppRoutes.ACTIVITY_MAP,
        arguments = listOf(navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType }),
    ) { entry ->
        ActivityMapDetailRoute(
            activityId = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
            onBack = { navController.popBackStack() },
        )
    }
    activityDetailDestination(navController)
    editRideDestination(navController)
    workoutResultGraph(navController)
    compareRidesGraph(navController)
}

private fun NavGraphBuilder.activityDetailDestination(navController: NavHostController) {
    composable(
        AppRoutes.ACTIVITY_DETAIL,
        arguments = listOf(
            navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType },
            navArgument(AppRoutes.ARG_JUST_SAVED) {
                type = NavType.BoolType
                defaultValue = false
            },
        ),
    ) { entry ->
        ActivityDetail(
            id = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
            isSavedJustNow = entry.arguments?.getBoolean(AppRoutes.ARG_JUST_SAVED) == true,
            navController = navController,
        )
    }
}

/** Title, bike and note of a ride (T10.32). */
private fun NavGraphBuilder.editRideDestination(navController: NavHostController) {
    composable(
        AppRoutes.EDIT_RIDE,
        arguments = listOf(navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType }),
    ) { entry ->
        EditRideRoute(
            activityId = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
            onClose = { navController.popBackStack() },
        )
    }
}

/** The workout of a ride against its plan (T23.4). */
private fun NavGraphBuilder.workoutResultGraph(navController: NavHostController) {
    composable(
        AppRoutes.WORKOUT_RESULT,
        arguments = listOf(navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType }),
    ) { entry ->
        WorkoutResultRoute(
            activityId = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
            onBack = { navController.popBackStack() },
        )
    }
}

/** Two rides over the same route next to each other (T29.2). */
private fun NavGraphBuilder.compareRidesGraph(navController: NavHostController) {
    composable(
        AppRoutes.COMPARE_RIDES,
        arguments = listOf(
            navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType },
            optionalIdArgument(AppRoutes.ARG_OTHER_ID),
        ),
    ) { entry ->
        RideComparisonRoute(
            args = RideComparisonArgs(
                activityId = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
                otherId = entry.optionalId(AppRoutes.ARG_OTHER_ID),
            ),
            onBack = { navController.popBackStack() },
            onRideRoute = { navController.navigate(AppRoutes.preRide(it)) },
        )
    }
}

/** Ride detail with its links: export help, segment, share card, Strava, sensors, profile and results (T11.7). */
@Composable
private fun ActivityDetail(id: Long, isSavedJustNow: Boolean, navController: NavHostController) {
    ActivityDetailRoute(
        activityId = id,
        onDeleted = { navController.popBackStack() },
        onOpenStravaHelp = { navController.navigate(AppRoutes.STRAVA_HELP) },
        onOpenSensors = { navController.navigate(AppRoutes.SENSORS) },
        onOpenProfile = { navController.navigate(AppRoutes.PROFILE) },
        onBack = { navController.popBackStack() },
        tipContent = {
            GuideTip(GuideTip.EXPORT, onLearnMore = { navController.navigate(AppRoutes.helpTopic(it)) })
        },
        onCreateSegment = { navController.navigate(AppRoutes.newSegment(id)) },
        onShareCard = { navController.navigate(AppRoutes.shareCard(id)) },
        onOpenStravaSettings = { navController.navigate(AppRoutes.STRAVA) },
        onOpenWorkoutResult = { navController.navigate(AppRoutes.workoutResult(id)) },
        onCompare = { otherId -> navController.navigate(AppRoutes.compareRides(id, otherId)) },
        onOpenMaps = { navController.navigate(AppRoutes.OFFLINE_MAPS) },
        onEdit = { navController.navigate(AppRoutes.editRide(id)) },
        onContinued = {
            navController.navigate(AppRoutes.RIDE) { popUpTo(AppRoutes.ACTIVITY_DETAIL) { inclusive = true } }
        },
        onContinueFailed = { navController.navigateClearingBackStack(TopLevelDestination.HOME.route) },
        isSavedJustNow = isSavedJustNow,
        onRewarded = { navController.navigate(AppRoutes.rewards(id)) },
        almostThereContent = {
            AlmostThereEntry(
                id,
                onOpenBadges = { navController.navigate(AppRoutes.BADGES) },
                onOpenPassport = { navController.navigate(AppRoutes.PASSPORT) },
            )
        },
        resultsContent = {
            RideResultsCard(
                id,
                onOpenSegment = { segmentId -> navController.navigate(AppRoutes.segmentDetail(segmentId)) },
                onMakeSegment = { windowMs -> navController.navigate(AppRoutes.newSegment(id, windowMs)) },
            )
        },
    )
}

/** The segment editor: from a ride's detail, or on a best effort's stretch (T11.8). */
private fun NavGraphBuilder.newSegmentGraph(navController: NavHostController) {
    composable(
        AppRoutes.NEW_SEGMENT,
        arguments = listOf(
            navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType },
            windowArgument(AppRoutes.ARG_START_MS),
            windowArgument(AppRoutes.ARG_END_MS),
        ),
    ) { entry ->
        SegmentEditorRoute(
            activityId = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
            windowMs = entry.arguments?.windowMs(),
            onCreated = { id ->
                navController.popBackStack()
                navController.navigate(AppRoutes.segmentDetail(id))
            },
            onBack = { navController.popBackStack() },
        )
    }
}

/** An optional best effort time bound of the segment editor (T11.8). */
private fun windowArgument(name: String) = navArgument(name) {
    type = NavType.LongType
    defaultValue = AppRoutes.NO_WINDOW
}

private fun Bundle.windowMs(): LongRange? {
    val startMs = getLong(AppRoutes.ARG_START_MS, AppRoutes.NO_WINDOW)
    val endMs = getLong(AppRoutes.ARG_END_MS, AppRoutes.NO_WINDOW)
    return (startMs..endMs).takeIf { startMs != AppRoutes.NO_WINDOW && endMs > startMs }
}

private fun openSection(section: SettingsSection, navController: NavHostController) {
    navController.navigate(section.route())
}

/** The screen of a settings entry. */
private fun SettingsSection.route(): String = when (this) {
    SettingsSection.PROFILE -> AppRoutes.PROFILE
    SettingsSection.BIKES, SettingsSection.ACTIVITY_PROFILES, SettingsSection.DATA_PAGES -> rideSetupRoute()
    SettingsSection.RIDE_SCREEN_BATTERY, SettingsSection.AUTO_PAUSE, SettingsSection.REMINDERS ->
        AppRoutes.RIDE_SETTINGS
    SettingsSection.BATTERY_HELP -> AppRoutes.BATTERY_HELP
    SettingsSection.DEVELOPER -> AppRoutes.DEVELOPER
    SettingsSection.DISPLAY, SettingsSection.LANGUAGE, SettingsSection.BACKUP, SettingsSection.STRAVA -> appRoute()
    SettingsSection.SAFETY -> AppRoutes.SAFETY
    SettingsSection.OFFLINE_MAPS -> AppRoutes.OFFLINE_MAPS
    SettingsSection.OPEN_SOURCE_LICENSES -> AppRoutes.LICENSES
    SettingsSection.APP_UPDATE -> AppRoutes.APP_UPDATE
    SettingsSection.HELP -> AppRoutes.HELP
}

/** Display, language, backup and Strava: app-wide screens. */
private fun SettingsSection.appRoute(): String = when {
    this == SettingsSection.DISPLAY -> AppRoutes.DISPLAY
    this == SettingsSection.LANGUAGE -> AppRoutes.LANGUAGE
    this == SettingsSection.BACKUP -> AppRoutes.BACKUP
    else -> AppRoutes.STRAVA
}

/** Bikes, activity profiles and data pages: setup screens of the ride feature. */
private fun SettingsSection.rideSetupRoute(): String = when {
    this == SettingsSection.BIKES -> BikeRoutes.BIKES
    this == SettingsSection.DATA_PAGES -> AppRoutes.dataPages()
    else -> AppRoutes.ACTIVITY_PROFILES
}

/** Saved bikes and their parts (D-89, T7.3). */
object BikeRoutes {
    const val BIKES = "bikes"
    const val NEW_BIKE = "bike_new"
    const val ARG_BIKE_ID = "bikeId"
    const val BIKE = "bike/{$ARG_BIKE_ID}"
    const val ARG_COMPONENT_ID = "componentId"
    const val BIKE_COMPONENT = "bike_component/{$ARG_BIKE_ID}/{$ARG_COMPONENT_ID}"

    fun bike(bikeId: Long): String = "bike/$bikeId"

    /** A part of a bike; [componentId] null = a new part. */
    fun bikeComponent(bikeId: Long, componentId: Long?): String =
        "bike_component/$bikeId/${componentId ?: AppRoutes.NO_ID}"
}

/** Training tab of History with its plan card (T7.4). */
@Composable
private fun TrainingTab(navController: NavHostController) {
    TrainingRoute(
        onOpenPlans = { navController.navigate(PlanRoutes.PLANS) },
        onOpenPlan = { navController.navigate(PlanRoutes.plan(it)) },
        onOpenWorkouts = { navController.navigate(WorkoutRoutes.WORKOUTS) { launchSingleTop = true } },
    )
}

/** Structured workouts (T23.2b). */
object WorkoutRoutes {
    const val WORKOUTS = "workouts"
    const val ARG_WORKOUT_ID = "workoutId"
    const val ARG_TEMPLATE = "template"

    /** Saved state key of the pre-ride check: the workout picked for it. */
    const val KEY_PICKED = "pickedWorkoutId"

    /** Saved state key of the routes tab: the workout of the pre-ride check that asked for a route. */
    const val KEY_WAITING = "waitingWorkoutId"
    private const val EDITOR_PATH = "workout_editor"
    const val EDITOR = "$EDITOR_PATH?$ARG_WORKOUT_ID={$ARG_WORKOUT_ID}&$ARG_TEMPLATE={$ARG_TEMPLATE}"

    /** A new workout. */
    const val CREATE = EDITOR_PATH

    fun edit(workoutId: Long): String = "$EDITOR_PATH?$ARG_WORKOUT_ID=$workoutId"

    fun copyOf(template: BuiltInWorkout): String = "$EDITOR_PATH?$ARG_TEMPLATE=${template.name}"
}

/** Workout list and editor (T23.2b). */
private fun NavGraphBuilder.workoutGraph(navController: NavHostController) {
    // Single top: a quick double tap must not stack two editors of the same workout.
    val openEditor = { route: String -> navController.navigate(route) { launchSingleTop = true } }
    composable(WorkoutRoutes.WORKOUTS) {
        WorkoutsRoute(
            onOpenWorkout = { openEditor(WorkoutRoutes.edit(it)) },
            onOpenTemplate = { openEditor(WorkoutRoutes.copyOf(it)) },
            onCreate = { openEditor(WorkoutRoutes.CREATE) },
            onRide = { navController.rideWorkout(it) },
            onBack = { navController.popBackStack() },
        )
    }
    composable(
        WorkoutRoutes.EDITOR,
        arguments = listOf(
            optionalIdArgument(WorkoutRoutes.ARG_WORKOUT_ID),
            navArgument(WorkoutRoutes.ARG_TEMPLATE) {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) { entry ->
        val templateName = entry.arguments?.getString(WorkoutRoutes.ARG_TEMPLATE)
        WorkoutEditorRoute(
            workoutId = entry.optionalId(WorkoutRoutes.ARG_WORKOUT_ID),
            template = BuiltInWorkout.entries.firstOrNull { it.name == templateName },
            onClose = { navController.popBackStack() },
            onRide = { navController.rideWorkout(it) },
        )
    }
}

/**
 * "Ride with this workout": back to the pre-ride check that asked for one, keeping its bike and route, or to a
 * new check.
 */
private fun NavHostController.rideWorkout(workoutId: Long) {
    if (popBackStack(AppRoutes.PRE_RIDE, inclusive = false)) {
        currentBackStackEntry?.savedStateHandle?.set(WorkoutRoutes.KEY_PICKED, workoutId)
    } else {
        navigate(AppRoutes.preRide(workoutId = workoutId)) {
            popUpTo(WorkoutRoutes.WORKOUTS)
            launchSingleTop = true
        }
    }
}

/**
 * From the pre-ride check to the routes to choose one. That ends in a new check, so the chosen workout waits with
 * the routes list: it stays for a second look at another route, survives process death, and goes when the rider
 * leaves the tab ([navigateToTopLevel]).
 */
private fun NavHostController.chooseRouteFor(workoutId: Long?) {
    if (!popBackStack(TopLevelDestination.ROUTES.route, inclusive = false)) {
        navigateToTopLevel(TopLevelDestination.ROUTES)
    }
    keepForNextRoute(workoutId)
}

/** Lets [workoutId] (null = none) wait with the routes list, when that is open. */
private fun NavHostController.keepForNextRoute(workoutId: Long?) {
    routesEntry()?.savedStateHandle?.set(WorkoutRoutes.KEY_WAITING, workoutId)
}

/** The workout that waits for a route, or null. */
private fun NavHostController.workoutOfRouteChoice(): Long? =
    routesEntry()?.savedStateHandle?.get<Long>(WorkoutRoutes.KEY_WAITING)

/** The routes tab, when it is open. */
private fun NavHostController.routesEntry(): NavBackStackEntry? = try {
    getBackStackEntry(TopLevelDestination.ROUTES.route)
} catch (_: IllegalArgumentException) {
    null
}

/** Training plans (T7.4). */
object PlanRoutes {
    const val PLANS = "plans"
    const val ARG_PLAN = "plan"
    const val PLAN = "plan/{$ARG_PLAN}"
    const val ARG_PLAN_ID = "planId"
    const val BUILDER = "plan_builder?$ARG_PLAN_ID={$ARG_PLAN_ID}"

    fun plan(ref: PlanRef): String = "plan/${PlanRefArg.encode(ref)}"

    fun builder(planId: Long? = null): String = if (planId ==
        null
    ) {
        "plan_builder"
    } else {
        "plan_builder?$ARG_PLAN_ID=$planId"
    }
}

/** Plan list, plan detail and the plan builder (T7.4). */
private fun NavGraphBuilder.planGraph(navController: NavHostController) {
    composable(PlanRoutes.PLANS) {
        PlansRoute(
            onOpenPlan = { navController.navigate(PlanRoutes.plan(it)) },
            onBuild = { navController.navigate(PlanRoutes.builder()) },
            onBack = { navController.popBackStack() },
        )
    }
    composable(PlanRoutes.PLAN, arguments = listOf(navArgument(PlanRoutes.ARG_PLAN) { type = NavType.StringType })) {
        val ref = PlanRefArg.decode(it.arguments?.getString(PlanRoutes.ARG_PLAN))
        if (ref != null) {
            PlanDetailRoute(
                ref = ref,
                onEdit = { id -> navController.navigate(PlanRoutes.builder(id)) },
                onBack = { navController.popBackStack() },
            )
        }
    }
    composable(PlanRoutes.BUILDER, arguments = listOf(optionalIdArgument(PlanRoutes.ARG_PLAN_ID))) { entry ->
        PlanBuilderRoute(
            planId = entry.optionalId(PlanRoutes.ARG_PLAN_ID),
            onSaved = { ref ->
                navController.navigate(PlanRoutes.plan(ref)) { popUpTo(PlanRoutes.BUILDER) { inclusive = true } }
            },
            onBack = { navController.popBackStack() },
        )
    }
}

/** Switches tab without stacking duplicates and keeps each tab's state, but not a workout waiting for a route. */
fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    if (destination != TopLevelDestination.ROUTES) {
        routesEntry()?.savedStateHandle?.remove<Long>(WorkoutRoutes.KEY_WAITING)
    }
    val isHome = destination == TopLevelDestination.START
    // Pages opened on Home are saved under Home's own name: restoring them would open them again.
    if (isHome && popBackStack(destination.route, inclusive = false, saveState = true)) return
    navigate(destination.route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = !isHome
    }
}

/** Navigates to [route] and removes everything before it (end of a flow). */
fun NavHostController.navigateClearingBackStack(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

/** Pre-ride check, optionally with a route to follow (T3.6) and a workout to ride (T23.3b). */
private fun NavGraphBuilder.preRideDestination(navController: NavHostController) {
    composable(
        AppRoutes.PRE_RIDE,
        arguments = listOf(
            optionalIdArgument(AppRoutes.ARG_ROUTE_ID),
            optionalIdArgument(WorkoutRoutes.ARG_WORKOUT_ID),
        ),
    ) { entry ->
        val picked by entry.savedStateHandle.getStateFlow<Long?>(WorkoutRoutes.KEY_PICKED, null)
            .collectAsStateWithLifecycle()
        PreRideRoute(
            args = PreRideArgs(
                entry.optionalId(AppRoutes.ARG_ROUTE_ID),
                entry.optionalId(WorkoutRoutes.ARG_WORKOUT_ID),
            ),
            pickedWorkoutId = picked,
            onWorkoutTaken = { entry.savedStateHandle[WorkoutRoutes.KEY_PICKED] = null },
            onChooseWorkout = { navController.navigate(WorkoutRoutes.WORKOUTS) { launchSingleTop = true } },
            onCancel = { navController.popBackStack() },
            onWorkoutChange = { navController.keepForNextRoute(it) },
            onChooseRoute = { navController.chooseRouteFor(it) },
            onManageBikes = { navController.navigate(BikeRoutes.BIKES) },
            onOpenProfile = { navController.navigate(AppRoutes.PROFILE) },
            onOpenSensors = { navController.navigate(AppRoutes.SENSORS) },
            onStarted = {
                navController.navigate(AppRoutes.RIDE) {
                    popUpTo(AppRoutes.PRE_RIDE) { inclusive = true }
                }
            },
        )
    }
}

/** Saved bikes (D-89): list, new bike, edit bike. */
private fun NavGraphBuilder.bikeGraph(navController: NavHostController) {
    composable(BikeRoutes.BIKES) {
        BikesRoute(
            onOpen = { navController.navigate(BikeRoutes.bike(it)) },
            onAdd = { navController.navigate(BikeRoutes.NEW_BIKE) },
            onBack = { navController.popBackStack() },
        )
    }
    composable(BikeRoutes.NEW_BIKE) {
        BikeEditorRoute(target = BikeTarget.New, onDone = { navController.popBackStack() })
    }
    composable(
        BikeRoutes.BIKE,
        arguments = listOf(navArgument(BikeRoutes.ARG_BIKE_ID) { type = NavType.LongType }),
    ) { entry ->
        val bikeId = entry.arguments?.getLong(BikeRoutes.ARG_BIKE_ID) ?: AppRoutes.NO_ID
        BikeEditorRoute(
            target = BikeTarget.Existing(bikeId),
            onDone = { navController.popBackStack() },
            onOpenComponent = { bike, component -> navController.navigate(BikeRoutes.bikeComponent(bike, component)) },
        )
    }
    composable(
        BikeRoutes.BIKE_COMPONENT,
        arguments = listOf(
            navArgument(BikeRoutes.ARG_BIKE_ID) { type = NavType.LongType },
            navArgument(BikeRoutes.ARG_COMPONENT_ID) { type = NavType.LongType },
        ),
    ) { entry ->
        val bikeId = entry.arguments?.getLong(BikeRoutes.ARG_BIKE_ID) ?: AppRoutes.NO_ID
        val componentId = entry.arguments?.getLong(BikeRoutes.ARG_COMPONENT_ID)?.takeIf { it != AppRoutes.NO_ID }
        ComponentEditorRoute(
            target = ComponentTarget(bikeId, componentId),
            onDone = { navController.popBackStack() },
        )
    }
}

/** Optional Long id argument (`?name={name}`); absent = [AppRoutes.NO_ID]. */
private fun optionalIdArgument(name: String) = navArgument(name) {
    type = NavType.LongType
    defaultValue = AppRoutes.NO_ID
}

/** The optional id argument, or null when absent. */
private fun NavBackStackEntry.optionalId(name: String): Long? =
    arguments?.getLong(name)?.takeIf { it != AppRoutes.NO_ID }

/** Segment detail and editor (T4.2), share card editor (T4.5). */
private fun NavGraphBuilder.segmentGraph(navController: NavHostController) {
    composable(
        AppRoutes.SHARE_CARD,
        arguments = listOf(navArgument(AppRoutes.ARG_ACTIVITY_ID) { type = NavType.LongType }),
    ) { entry ->
        ShareCardRoute(
            activityId = entry.arguments?.getLong(AppRoutes.ARG_ACTIVITY_ID) ?: AppRoutes.NO_ACTIVITY,
            onBack = { navController.popBackStack() },
        )
    }
    composable(
        AppRoutes.SEGMENT_DETAIL,
        arguments = listOf(navArgument(AppRoutes.ARG_SEGMENT_ID) { type = NavType.LongType }),
    ) { entry ->
        SegmentDetailRoute(
            segmentId = entry.arguments?.getLong(AppRoutes.ARG_SEGMENT_ID) ?: AppRoutes.NO_ID,
            onBack = { navController.popBackStack() },
            onOpenActivity = { id -> navController.navigate(AppRoutes.activityDetail(id)) },
        )
    }
    newSegmentGraph(navController)
    composable(AppRoutes.STRAVA_HELP) {
        StravaHelpRoute(
            onBack = { navController.popBackStack() },
            onConnect = { navController.navigate(AppRoutes.STRAVA) },
        )
    }
}
