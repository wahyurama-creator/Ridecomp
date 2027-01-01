package com.ridecomp.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** One of a few choices that need a line of explanation; the whole card selects. */
@Composable
fun RadioCard(
    title: String,
    hint: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    /** Short value at the right (a size). */
    value: String? = null,
    isEnabled: Boolean = true,
    /** Leads the card; the radio button then closes it. */
    @DrawableRes iconRes: Int? = null,
) {
    val colors = RideCompTheme.colors
    val textColor = if (isEnabled) colors.textPrimary else colors.textSecondary
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(shape)
            .background(colors.surfaceRaised)
            .border(RideCompDimens.borderSelected, if (isSelected) colors.accent else colors.surfaceRaised, shape)
            .selectable(selected = isSelected, enabled = isEnabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        val radio = @Composable {
            RadioButton(
                selected = isSelected,
                onClick = null,
                enabled = isEnabled,
                colors = RadioButtonDefaults.colors(
                    selectedColor = colors.accent,
                    unselectedColor = colors.textSecondary,
                ),
            )
        }
        if (iconRes == null) {
            radio()
        } else {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (isSelected) colors.accent else colors.textTertiary,
                modifier = Modifier.size(RideCompDimens.iconSize),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = RideCompTheme.typography.bodyStrong, color = textColor)
            Text(text = hint, style = RideCompTheme.typography.caption, color = colors.textSecondary)
        }
        if (value != null) {
            Text(value, style = RideCompTheme.typography.bodyStrong, color = textColor, maxLines = 1)
        }
        if (iconRes != null) radio()
    }
}
