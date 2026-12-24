package com.ridecomp.feature.ride.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.weather.WeatherHour
import com.ridecomp.core.engine.weather.WeatherOutlook
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.feature.ride.R
import com.ridecomp.ui.R as UiR
import com.ridecomp.ui.component.LinkText
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.rememberLinkOpener
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The next hours before a ride (T26.1, mockup 6.1–6.3); null = still being asked for. The link to the source must
 * stand next to the forecast (Open-Meteo licence).
 */
@Composable
fun WeatherCard(outlook: WeatherOutlook?, formatter: UnitFormatter, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingS)) {
        SectionHeader(stringResource(R.string.pre_ride_weather), horizontalPadding = RideCompDimens.none)
        when (outlook) {
            null -> WeatherRow(UiR.drawable.ic_cloud, stringResource(R.string.pre_ride_weather_loading), LOADING_DETAIL)
            WeatherOutlook.Unavailable -> WeatherRow(
                UiR.drawable.ic_info,
                stringResource(R.string.pre_ride_weather_unavailable),
                stringResource(R.string.pre_ride_weather_unavailable_hint),
            )
            is WeatherOutlook.Dry -> WeatherRow(
                UiR.drawable.ic_cloud,
                pluralStringResource(R.plurals.pre_ride_weather_dry, outlook.hours, outlook.hours),
                outlook.now.wind(formatter),
            )
            is WeatherOutlook.Rain -> WeatherRow(
                UiR.drawable.ic_rain,
                if (outlook.isNow) {
                    stringResource(R.string.pre_ride_weather_rain_now)
                } else {
                    stringResource(R.string.pre_ride_weather_rain_at, outlook.hour.startTime())
                },
                stringResource(
                    R.string.pre_ride_weather_rain_detail,
                    outlook.hour.rainChancePct,
                    formatter.rain(outlook.hour.rainMm),
                ) + "\n" + outlook.hour.wind(formatter),
                isWarning = true,
            )
            is WeatherOutlook.Possible -> WeatherRow(
                UiR.drawable.ic_rain,
                outlook.title(),
                outlook.detail(formatter) + "\n" + outlook.peak.wind(formatter),
            )
        }
        val openLink = rememberLinkOpener()
        LinkText(
            stringResource(R.string.pre_ride_weather_source),
            onClick = { openLink(WeatherConfig.SOURCE_PAGE_URL) },
        )
    }
}

/** "From" only when a later hour is the worst: else the chance is about one hour. */
@Composable
private fun WeatherOutlook.Possible.title(): String = when {
    from == peak && isNow -> stringResource(R.string.pre_ride_weather_possible_now)
    from == peak -> stringResource(R.string.pre_ride_weather_possible_at, from.startTime())
    isNow -> stringResource(R.string.pre_ride_weather_possible_from_now)
    else -> stringResource(R.string.pre_ride_weather_possible_from, from.startTime())
}

@Composable
private fun WeatherOutlook.Possible.detail(formatter: UnitFormatter): String {
    val rain = stringResource(R.string.pre_ride_weather_rain_detail, peak.rainChancePct, formatter.rain(peak.rainMm))
    return if (from == peak) rain else stringResource(R.string.pre_ride_weather_possible_peak, peak.startTime(), rain)
}

private fun WeatherHour.startTime(): String =
    Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).format(TIME_FORMAT)

@Composable
private fun WeatherHour.wind(formatter: UnitFormatter): String = stringResource(
    R.string.pre_ride_weather_wind,
    formatter.wholeSpeed(windMps),
    formatter.wholeSpeed(gustMps),
    formatter.speedUnit,
)

@Composable
private fun WeatherRow(@DrawableRes iconRes: Int, title: String, detail: String, isWarning: Boolean = false) {
    val colors = RideCompTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusCard))
            .background(if (isWarning) colors.warnTint else colors.surface)
            .padding(RideCompDimens.spacingM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        val tint: Color = if (isWarning) colors.warnText else colors.textSecondary
        Icon(painterResource(iconRes), contentDescription = null, Modifier.size(RideCompDimens.iconSize), tint)
        Column {
            Text(
                text = title,
                style = RideCompTheme.typography.bodyStrong,
                color = if (isWarning) colors.warnText else colors.textPrimary,
            )
            Text(detail, style = RideCompTheme.typography.caption, color = colors.textSecondary)
        }
    }
}

/** Two empty lines, as high as the rain text: what is below hardly moves when the forecast comes. */
private const val LOADING_DETAIL = "\n"

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private val previewHour = WeatherHour(0, 3_600_000, 73, 1.2, 3.0, 8.0)

@ThemePreviews
@Composable
private fun WeatherCardPreview() {
    val formatter = UnitFormatter(UnitSystem.METRIC)
    RideCompPreview {
        Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap)) {
            WeatherCard(WeatherOutlook.Rain(previewHour, isNow = false), formatter)
            WeatherCard(WeatherOutlook.Possible(previewHour, isNow = false, peak = previewHour), formatter)
            WeatherCard(WeatherOutlook.Dry(previewHour, hours = 6), formatter)
            WeatherCard(WeatherOutlook.Unavailable, formatter)
            WeatherCard(outlook = null, formatter)
        }
    }
}
