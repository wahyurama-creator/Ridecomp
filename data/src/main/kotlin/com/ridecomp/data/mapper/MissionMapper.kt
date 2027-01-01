package com.ridecomp.data.mapper

import com.ridecomp.core.engine.badges.Mission
import com.ridecomp.core.engine.badges.MissionDone
import com.ridecomp.core.engine.badges.MissionKind
import com.ridecomp.core.engine.badges.MissionLog
import com.ridecomp.core.engine.badges.PickedMission
import com.ridecomp.core.util.runCatchingCancellable
import java.time.LocalDate

/** "4;20857;week_km;45;12;47.25;true": missions done, then the picked one and, once it is done, how. */
internal fun MissionLog.toSetting(): String = buildList {
    add(done)
    picked?.let { addAll(listOf(it.monday.toEpochDay(), it.mission.kind.key, it.mission.target)) }
    picked?.done?.let { addAll(listOf(it.rideId, it.value, it.isShown)) }
}.joinToString(SEPARATOR)

/** A restored file may hold any text: the number done is kept also where the mission cannot be read. */
internal fun missionLogOf(stored: String?): MissionLog {
    val fields = stored.orEmpty().split(SEPARATOR)
    val done = fields.first().toIntOrNull()?.coerceAtLeast(0) ?: 0
    return MissionLog(done, runCatchingCancellable { pickedMission(fields.drop(1)) }.getOrNull())
}

private fun pickedMission(fields: List<String>): PickedMission {
    val (monday, kind, target) = fields
    val mission = Mission(MissionKind.entries.first { it.key == kind }, target.toInt())
    require(mission.target > 0)
    return PickedMission(
        LocalDate.ofEpochDay(monday.toLong()),
        mission,
        fields.drop(MISSION_FIELDS).takeIf { it.isNotEmpty() }?.let { (rideId, value, isShown) ->
            require(value.toDouble().isFinite())
            MissionDone(rideId.toLong(), value.toDouble(), isShown.toBooleanStrict())
        },
    )
}

private const val SEPARATOR = ";"
private const val MISSION_FIELDS = 3
