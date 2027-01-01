package com.ridecomp.feature.history

import com.ridecomp.core.config.BadgeConfig
import com.ridecomp.core.engine.badges.BadgeGroup
import com.ridecomp.core.engine.badges.BadgeSlot
import com.ridecomp.feature.history.ui.Mountain
import kotlin.test.Test
import kotlin.test.assertEquals

class BadgeLabelsTest {
    @Test
    fun `every climb target has its mountain`() {
        val mountains = BadgeConfig.TOTAL_ASCENT_M.map { Mountain.of(BadgeSlot(BadgeGroup.ASCENT, it.toString())) }

        assertEquals<List<Mountain?>>(Mountain.entries, mountains)
    }
}
