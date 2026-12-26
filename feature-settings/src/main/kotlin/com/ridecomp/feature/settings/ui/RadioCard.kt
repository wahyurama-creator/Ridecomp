package com.ridecomp.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.ridecomp.ui.theme.RideCompDimens
import com.ridecomp.ui.theme.RideCompTheme

/** One of a few choices that need a line of explanation; the whole card selects. */
@Composable
internal fun RadioCard(
    title: String,
    hint: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    /** Short value at the right (a size). */
    value: String? = null,
    warning: String? = null,
) {
    val colors = RideCompTheme.colors
    val shape = RoundedCornerShape(RideCompDimens.cornerRadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RideCompDimens.touchTargetMin)
            .clip(shape)
            .background(colors.surfaceRaised)
            .border(RideCompDimens.borderSelected, if (isSelected) colors.accent else colors.surfaceRaised, shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = RideCompDimens.spacingM, vertical = RideCompDimens.spacingSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RideCompDimens.spacingSm),
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.accent,
                unselectedColor = colors.textSecondary,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = RideCompTheme.typography.bodyStrong, color = colors.textPrimary)
            Text(text = hint, style = RideCompTheme.typography.caption, color = colors.textSecondary)
            if (warning != null) {
                Text(text = warning, style = RideCompTheme.typography.caption, color = colors.warnText)
            }
        }
        if (value != null) {
            Text(value, style = RideCompTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1)
        }
    }
}
