package com.ridecomp.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ridecomp.ui.theme.RideCompColors
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** Tone of a [Badge] pill (Fase 18 redesign — shares the design system's status colors). */
enum class BadgeTone { ACCENT, ACCENT_TINT, OK, WARN, DANGER, NEUTRAL, CODE, TRACK }

private val badgeCornerRadius = 10.dp

/**
 * Small status pill (PR, export status, distance/elevation tag) used on redesigned cards
 * (Riwayat T18.1, reused by Latihan/Rute/Setelan). Solid background with the text color made for it.
 */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier, tone: BadgeTone = BadgeTone.ACCENT) {
    val (background, textColor) = tone.look(RideCompTheme.colors)
    Text(
        text = text,
        style = RideCompTheme.typography.caption,
        color = textColor,
        modifier = modifier
            .clip(RoundedCornerShape(badgeCornerRadius))
            .background(background)
            .padding(horizontal = RideCompDimens.spacingSm, vertical = RideCompDimens.spacingXs),
    )
}

/** Background and text. */
internal fun BadgeTone.look(colors: RideCompColors): Pair<Color, Color> = when (this) {
    BadgeTone.ACCENT -> colors.accent to colors.onAccent
    BadgeTone.ACCENT_TINT -> colors.accentTint to colors.accent
    BadgeTone.OK -> colors.ok to colors.onOk
    BadgeTone.WARN -> colors.warn to colors.onWarn
    BadgeTone.DANGER -> colors.danger to colors.onDangerBanner
    BadgeTone.NEUTRAL -> colors.surfaceRaised to colors.textSecondary
    // Has to be read, not just noticed (sensor code, T38.3f).
    BadgeTone.CODE -> colors.surfaceRaised to colors.textPrimary
    BadgeTone.TRACK -> colors.track to colors.onTrack
}
