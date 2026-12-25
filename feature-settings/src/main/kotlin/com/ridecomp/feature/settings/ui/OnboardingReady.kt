package com.ridecomp.feature.settings.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.ridecomp.core.usecase.GpsStatus
import com.ridecomp.feature.settings.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.ArtBox
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.SetupStep
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import kotlin.math.roundToInt

/** #22: GPS test, then two optional things to set up now: offline maps and sensors. */
@Composable
internal fun ReadyStep(gps: GpsStatus?, links: OnboardingLinks, onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val colors = RideCompTheme.colors
    SetupStep(
        title = stringResource(R.string.onboarding_ready_title),
        text = stringResource(R.string.onboarding_ready_text),
        buttonText = stringResource(R.string.onboarding_finish),
        onButton = onFinish,
        modifier = modifier,
        art = { GpsArt(gps) },
    ) {
        Column {
            SetupRow(
                iconRes = UiR.drawable.ic_map,
                tint = colors.track,
                title = stringResource(R.string.onboarding_maps_title),
                text = stringResource(R.string.onboarding_maps_text),
            ) { LinkText(stringResource(R.string.onboarding_maps_pick), links.onOpenMaps) }
            SetupRow(
                iconRes = UiR.drawable.ic_nav_sensors,
                tint = colors.accent,
                title = stringResource(R.string.onboarding_sensors_title),
                text = stringResource(R.string.onboarding_sensors_text),
            ) { LinkText(stringResource(R.string.onboarding_scan), links.onOpenSensors) }
        }
        Text(
            text = stringResource(R.string.onboarding_tips),
            style = RideCompTheme.typography.caption,
            color = colors.textSecondary,
        )
    }
}

// The drawing, in units of the 408 × 236 card.
private const val STREETS = "M-300 25L420 100L700 130M-300 200L420 150L700 130M80 -10L120 250M300 -10L330 250" +
    "M-60 -10L-40 250M460 -10L480 250"
private const val STREET_WIDTH = 8f
private const val CHECK = "M194 107l7 7 13-15"
private const val CHECK_WIDTH = 4f
private val GPS_CENTER = Offset(204f, 106f)
private const val DOT_RADIUS = 24f
private const val INNER_RADIUS = 54f
private const val OUTER_RADIUS = 84f
private const val INNER_ALPHA = 0.65f
private const val OUTER_ALPHA = 0.35f

/** The rings stay small while searching and open up once the position is good. */
private const val SEARCHING_SCALE = 0.6f

/** Searching (yellow) / ready (green) / permission or location off (red), as in 13-UI-SCREENS #22. */
@Composable
private fun GpsArt(gps: GpsStatus?) {
    val colors = RideCompTheme.colors
    val isReady = gps is GpsStatus.Ready
    val color by animateColorAsState(
        when (gps) {
            null, is GpsStatus.Searching -> colors.warn
            is GpsStatus.Ready -> colors.ok
            GpsStatus.NoPermission, GpsStatus.Disabled, GpsStatus.NotUsed -> colors.danger
        },
        label = "gpsColor",
    )
    val open by animateFloatAsState(
        targetValue = if (isReady) 1f else SEARCHING_SCALE,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
        label = "gpsRings",
    )
    val check by animateFloatAsState(if (isReady) 1f else 0f, label = "gpsCheck")
    val streets = remember { parsePath(STREETS) }
    val checkPath = remember { parsePath(CHECK) }
    val text = gpsText(gps)
    ArtBox(
        height = RideCompDimens.setupArtHeight,
        description = text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        background = colors.map.land,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            inCard {
                drawPath(streets, colors.map.roadMinor, style = Stroke(STREET_WIDTH))
                drawCircle(color, OUTER_RADIUS * open, GPS_CENTER, alpha = OUTER_ALPHA, style = Stroke(2f))
                drawCircle(color, INNER_RADIUS * open, GPS_CENTER, alpha = INNER_ALPHA, style = Stroke(CHECK_WIDTH))
                drawCircle(color, DOT_RADIUS, GPS_CENTER)
                drawPath(
                    checkPath,
                    colors.onOk,
                    alpha = check,
                    style = Stroke(CHECK_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
        Text(
            text = text,
            style = RideCompTheme.typography.bodyStrong,
            color = colors.textPrimary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(RideCompDimens.spacingSm)
                .background(colors.bg, RoundedCornerShape(RideCompDimens.cornerRadiusSmall))
                .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingXs),
        )
    }
}

@Composable
private fun gpsText(gps: GpsStatus?): String = when (gps) {
    null, is GpsStatus.Searching -> stringResource(R.string.onboarding_gps_searching)
    is GpsStatus.Ready -> gps.accuracyM?.let { stringResource(R.string.onboarding_gps_ready, it.roundToInt()) }
        ?: stringResource(R.string.onboarding_gps_ready_unknown)
    GpsStatus.NoPermission, GpsStatus.Disabled, GpsStatus.NotUsed ->
        stringResource(R.string.onboarding_gps_unavailable)
}

@ThemePreviews
@Composable
private fun ReadyStepPreview() {
    RideCompPreview { ReadyStep(GpsStatus.Ready(4.0), OnboardingLinks({}, {}), onFinish = {}) }
}
