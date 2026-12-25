package com.ridecomp.feature.routes.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.engine.route.GpxError
import com.ridecomp.core.engine.route.Route
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.routes.R
import com.ridecomp.feature.routes.viewmodel.RouteShapeViewModel
import com.ridecomp.feature.routes.viewmodel.RoutesEffect
import com.ridecomp.feature.routes.viewmodel.RoutesUiEvent
import com.ridecomp.feature.routes.viewmodel.RoutesUiState
import com.ridecomp.feature.routes.viewmodel.RoutesViewModel
import com.ridecomp.ui.component.AlertBanner
import com.ridecomp.ui.component.AlertSeverity
import com.ridecomp.ui.component.BannerAction
import com.ridecomp.ui.component.BigButton
import com.ridecomp.ui.component.BigButtonSize
import com.ridecomp.ui.component.BigButtonStyle
import com.ridecomp.ui.component.EmptyState
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.TrackSketch
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.udf.ObserveEffects
import kotlinx.collections.immutable.persistentListOf
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * GPX types offered by the picker; some file managers report GPX as XML, and Android's media store has no
 * GPX type, so `.gpx` files are often `application/octet-stream` (D-51). The parser rejects anything that
 * is not a valid GPX, so offering octet-stream here is safe; the "Open with" filter stays narrow (D-44).
 */
private val GPX_MIME_TYPES = arrayOf(
    "application/gpx+xml",
    "application/gpx",
    "text/xml",
    "application/xml",
    "application/octet-stream",
)

/**
 * Routes entry point (T3.1). [incomingUri] is a GPX opened from another app ("Open with"); it is imported
 * once when the screen appears.
 */
@Composable
fun RoutesRoute(
    onOpenRoute: (Long) -> Unit,
    onCreateRoute: () -> Unit,
    modifier: Modifier = Modifier,
    incomingUri: String? = null,
    onIncomingHandled: () -> Unit = {},
    tipContent: (@Composable () -> Unit)? = null,
    viewModel: RoutesViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fallbackName = stringResource(R.string.routes_unnamed)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onEvent(RoutesUiEvent.Import(it.toString(), fallbackName)) }
    }
    LaunchedEffect(incomingUri) {
        incomingUri?.let {
            viewModel.onEvent(RoutesUiEvent.Import(it, fallbackName))
            onIncomingHandled()
        }
    }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is RoutesEffect.Imported -> onOpenRoute(effect.routeId)
        }
    }
    RoutesScreen(
        state = state,
        onImport = { picker.launch(GPX_MIME_TYPES) },
        onOpenRoute = onOpenRoute,
        onCreateRoute = onCreateRoute,
        onErrorShown = { viewModel.onEvent(RoutesUiEvent.ErrorShown) },
        modifier = modifier,
        tipContent = tipContent,
    )
}

@Composable
fun RoutesScreen(
    state: RoutesUiState,
    onImport: () -> Unit,
    onOpenRoute: (Long) -> Unit,
    onErrorShown: () -> Unit,
    modifier: Modifier = Modifier,
    onCreateRoute: () -> Unit = {},
    tipContent: (@Composable () -> Unit)? = null,
) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.routes_title),
        banner = state.importError?.let { error ->
            {
                AlertBanner(
                    message = stringResource(error.messageRes()),
                    severity = AlertSeverity.WARN,
                    actions = listOf(BannerAction(stringResource(R.string.routes_ok), onErrorShown)),
                )
            }
        },
    ) {
        tipContent?.let {
            Box(modifier = Modifier.padding(horizontal = RideCompDimens.screenPaddingHorizontal)) { it() }
        }
        Box(modifier = Modifier.weight(1f)) {
            if (state.isLoaded && state.routes.isEmpty()) {
                EmptyState(message = stringResource(R.string.routes_empty))
            } else {
                val format = remember(state.unitSystem) { UnitFormatter(state.unitSystem) }
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = RideCompDimens.screenPaddingHorizontal,
                        end = RideCompDimens.screenPaddingHorizontal,
                        bottom = RideCompDimens.screenPaddingBottom,
                    ),
                ) {
                    items(state.routes, key = { it.id }) { route ->
                        RouteRow(route, format) { onOpenRoute(route.id) }
                    }
                }
            }
        }
        RouteActions(state, onImport, onCreateRoute)
    }
}

@Composable
private fun RouteActions(state: RoutesUiState, onImport: () -> Unit, onCreateRoute: () -> Unit) {
    Column(
        modifier = Modifier.padding(RideCompDimens.spacingM),
        verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS),
    ) {
        if (state.isRiding) {
            Text(
                text = stringResource(R.string.routes_create_riding),
                style = RideCompTheme.typography.body,
                color = RideCompTheme.colors.textSecondary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm)) {
            BigButton(
                text = stringResource(
                    if (state.isImporting) R.string.routes_importing else R.string.routes_import_action,
                ),
                onClick = onImport,
                isEnabled = !state.isImporting,
                style = BigButtonStyle.SECONDARY,
                size = BigButtonSize.TERTIARY,
                modifier = Modifier.weight(1f),
            )
            BigButton(
                text = stringResource(R.string.routes_create),
                onClick = onCreateRoute,
                isEnabled = !state.isRiding,
                size = BigButtonSize.TERTIARY,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One line per route (T31.5): its shape, name, numbers and where it came from. The map is on its page. */
@Composable
private fun RouteRow(route: Route, format: UnitFormatter, onClick: () -> Unit) {
    val colors = RideCompTheme.colors
    val distance = "${format.distance(route.distanceM)}$NO_BREAK${format.distanceUnit}"
    // Without heights the stored climb is 0: not shown (case 46).
    val numbers = if (route.ascentM < MIN_ASCENT_M) {
        distance
    } else {
        stringResource(
            R.string.routes_row_numbers,
            distance,
            "${format.elevation(route.ascentM)}$NO_BREAK${format.elevationUnit}",
        )
    }
    Column(modifier = Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = RideCompDimens.spacingSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingM),
        ) {
            RouteShape(route)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = route.name,
                    style = RideCompTheme.typography.cardTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = numbers, style = RideCompTheme.typography.body, color = colors.textPrimary)
                route.originRes()?.let {
                    Text(
                        text = stringResource(it),
                        style = RideCompTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
            }
            Icon(
                painter = painterResource(com.ridecomp.ui.R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
        }
        HorizontalDivider(thickness = RideCompDimens.dividerThickness, color = colors.divider)
    }
}

/** Read only for rows on the screen (case 47); an empty box of the same size meanwhile. */
@Composable
private fun RouteShape(route: Route) {
    // An edited route has another length: read its new line.
    val key = "routeShape${route.id}/${route.distanceM}"
    val viewModel: RouteShapeViewModel = koinViewModel(key = key) { parametersOf(route.id) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrackSketch(
        points = state.points,
        description = "",
        modifier = Modifier.size(RideCompDimens.touchTargetMin),
        lineColor = RideCompTheme.colors.accent,
        contentPadding = RideCompDimens.spacingS,
    )
}

/** Null for a reversed copy, which says so in its name. */
@StringRes
private fun Route.originRes(): Int? = when {
    isDrawn -> R.string.routes_origin_drawn
    sourceRideId != null -> R.string.routes_origin_ride
    sourceLabel != null -> R.string.routes_origin_gpx
    else -> null
}

private const val MIN_ASCENT_M = 1.0

/** Keeps the unit on the line of its number. */
private const val NO_BREAK = "\u00A0"

@StringRes
internal fun GpxError.messageRes(): Int = when (this) {
    GpxError.TOO_LARGE -> R.string.routes_error_too_large
    GpxError.TOO_MANY_POINTS -> R.string.routes_error_too_many_points
    GpxError.DOCTYPE_NOT_ALLOWED, GpxError.MALFORMED -> R.string.routes_error_malformed
    GpxError.NO_POINTS -> R.string.routes_error_no_points
    GpxError.INVALID_VALUE -> R.string.routes_error_invalid_value
}

@ThemePreviews
@Composable
private fun RoutesScreenPreview() {
    RideCompPreview {
        RoutesScreen(
            state = RoutesUiState(
                routes = persistentListOf(Route(1, "Kaliurang loop", "kaliurang.gpx", 42_300.0, 780.0, 0)),
                isLoaded = true,
            ),
            onImport = {},
            onOpenRoute = {},
            onErrorShown = {},
        )
    }
}
