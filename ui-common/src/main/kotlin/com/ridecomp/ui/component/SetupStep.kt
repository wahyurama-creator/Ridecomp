package com.ridecomp.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/**
 * One illustrated onboarding step (D-265): picture, title, one sentence, then the choices. The button stays pinned at
 * the bottom, always reachable. Shared by the features that own a step.
 */
@Composable
fun SetupStep(
    title: String,
    text: String,
    buttonText: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    isButtonEnabled: Boolean = true,
    art: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RideCompDimens.screenPaddingHorizontal)
                .padding(bottom = RideCompDimens.blockGap),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            art()
            Column(verticalArrangement = Arrangement.spacedBy(RideCompDimens.spacingXs)) {
                Text(
                    text = title,
                    style = RideCompTheme.typography.screenTitle,
                    color = RideCompTheme.colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(text = text, style = RideCompTheme.typography.body, color = RideCompTheme.colors.textTertiary)
            }
            content()
        }
        BigButton(
            text = buttonText,
            onClick = onButton,
            isEnabled = isButtonEnabled,
            size = BigButtonSize.SECONDARY,
            modifier = Modifier.padding(
                start = RideCompDimens.screenPaddingHorizontal,
                end = RideCompDimens.screenPaddingHorizontal,
                top = RideCompDimens.spacingS,
                bottom = RideCompDimens.screenPaddingBottom,
            ),
        )
    }
}

/**
 * An illustration drawn for a [RideCompDimens.artWidth] wide card and [height]: everything in it, text included, is
 * scaled with the card, so it looks the same on every screen and font size. TalkBack reads [description] instead.
 */
@Composable
fun ArtBox(
    height: Dp,
    description: String,
    modifier: Modifier = Modifier,
    /**
     * The card gets no taller than this (small screens, so the choices below stay in sight); the picture then has
     * more room at its sides.
     */
    maxHeight: Dp = RideCompTheme.dimens.setupArtMaxHeight,
    background: Color = RideCompTheme.colors.surface,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RideCompDimens.cornerRadiusHero))
            .background(background)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        val density = LocalDensity.current
        val natural = (maxWidth / RideCompDimens.artWidth).coerceAtMost(MAX_ART_SCALE)
        val scale = if (maxHeight == Dp.Unspecified) natural else minOf(natural, maxHeight / height)
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, fontScale = 1f)) {
            Box(modifier = Modifier.fillMaxWidth().height(height), content = content)
        }
    }
}

/** Tablets: the picture stops growing. */
private const val MAX_ART_SCALE = 1.2f

@ThemePreviews
@Composable
private fun SetupStepPreview() {
    RideCompPreview {
        SetupStep(
            title = "Tentang kamu",
            text = "Berat badan dipakai untuk menghitung kalori dan power.",
            buttonText = "Lanjut",
            onButton = {},
            art = {
                ArtBox(height = RideCompDimens.setupArtHeight, description = "") {
                    Text("70", style = RideCompTheme.typography.hugeNumber, modifier = Modifier.align(Alignment.Center))
                }
            },
            content = {},
        )
    }
}
