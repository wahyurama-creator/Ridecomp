package com.ridecomp.ui.component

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
import androidx.compose.ui.res.stringResource
import com.ridecomp.ui.R
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme
import com.ridecomp.ui.util.rememberLinkOpener

/** One line about the weather with its details; [isWarning] for likely rain. Always with a [WeatherSourceLink]. */
@Composable
fun WeatherRow(@DrawableRes iconRes: Int, title: String, detail: String, isWarning: Boolean = false) {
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

/** The link to the source, which must stand next to every forecast (Open-Meteo licence). */
@Composable
fun WeatherSourceLink(url: String) {
    val openLink = rememberLinkOpener()
    LinkText(stringResource(R.string.weather_source), onClick = { openLink(url) })
}

@ThemePreviews
@Composable
private fun WeatherRowPreview() {
    RideCompPreview {
        Column {
            WeatherRow(R.drawable.ic_rain, stringResource(R.string.weather_rain_now), "80%", isWarning = true)
            WeatherSourceLink(url = "")
        }
    }
}
