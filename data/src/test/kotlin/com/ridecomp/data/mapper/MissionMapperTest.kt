package com.ridecomp.data.mapper

import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionDone
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.engine.badges.PickedMission
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** The weekly missions as one value in the settings (T39.7); a restored backup may hold any text there. */
class MissionMapperTest {
    private val monday = LocalDate.of(2027, 2, 8)
    private val picked = PickedMission(monday, Mission(MissionKind.WEEK_KM, 45))

    @Test
    fun `missions come back as they were stored`() {
        listOf(
            MissionLog(),
            MissionLog(3),
            MissionLog(3, picked),
            MissionLog(4, picked.copy(done = MissionDone(12, 47.25, isShown = false))),
            MissionLog(4, picked.copy(done = MissionDone(12, 47.25, isShown = true))),
        ).forEach { log -> assertEquals(log, missionLogOf(log.toSetting())) }
        MissionKind.entries.forEach { kind ->
            val log = MissionLog(0, PickedMission(monday, Mission(kind, 2)))
            assertEquals(log, missionLogOf(log.toSetting()))
        }
    }

    @Test
    fun `the stored text stays readable for later versions`() {
        assertEquals("3;20857;week_km;45", MissionLog(3, picked).toSetting())
        assertEquals(
            "4;20857;week_km;45;12;47.25;true",
            MissionLog(4, picked.copy(done = MissionDone(12, 47.25, isShown = true))).toSetting(),
        )
    }

    @Test
    fun `text that is no mission keeps the number done`() {
        assertEquals(MissionLog(), missionLogOf(null))
        listOf("", "x", "-3", ";;;", "99999999999").forEach { assertEquals(MissionLog(), missionLogOf(it), it) }
        listOf(
            "7;x;week_km;45",
            "7;20857;fly_to_the_moon;45",
            "7;20857;week_km",
            "7;20857;week_km;0",
            "7;20857;week_km;-5",
            "7;99999999999999;week_km;45",
            "7;20857;week_km;45;12",
            "7;20857;week_km;45;12;x;true",
            "7;20857;week_km;45;12;NaN;true",
            "7;20857;week_km;45;12;47.25;perhaps",
        ).forEach { assertEquals(MissionLog(7), missionLogOf(it), it) }
    }
}
