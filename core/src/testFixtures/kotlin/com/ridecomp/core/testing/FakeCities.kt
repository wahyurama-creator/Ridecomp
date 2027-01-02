package com.ridecomp.core.testing

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.CityList
import com.ridecomp.core.engine.cities.CitySpot
import com.ridecomp.core.engine.cities.Emblem
import com.ridecomp.core.engine.cities.EmblemColor
import com.ridecomp.core.engine.cities.EmblemShape
import com.ridecomp.core.engine.cities.RideSpots
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.events.EventText
import com.ridecomp.core.engine.map.MapBounds
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.repository.CityRepository
import com.ridecomp.core.repository.EventRepository
import com.ridecomp.core.usecase.CityBook
import com.ridecomp.core.usecase.TrainingCalendar

/** In-memory [CityRepository] over the saved rides of [activities]. */
public class FakeCityRepository(private val activities: FakeActivityRepository = FakeActivityRepository()) :
    CityRepository {
    public val stored: MutableMap<Long, RideSpots> = mutableMapOf()
    public var nextCheckMs: Long? = null

    override suspend fun rides(): Map<Long, RideSpots?> = activities.finishedBetween(0, Long.MAX_VALUE)
        .filter { (activities.analyzedVersions[it.id] ?: 0) > 0 }
        .sortedByDescending { it.startedAtMs }
        .associate { it.id to stored[it.id] }

    override suspend fun boundsOf(rideId: Long): MapBounds? {
        val lats = activities.samples[rideId].orEmpty().mapNotNull { it.latDeg }
        val lons = activities.samples[rideId].orEmpty().mapNotNull { it.lonDeg }
        return if (lats.isEmpty()) null else MapBounds(lons.min(), lats.min(), lons.max(), lats.max())
    }

    override suspend fun save(spots: RideSpots) {
        stored[spots.rideId] = spots
    }

    override suspend fun nextCheckMs(): Long? = nextCheckMs

    override suspend fun setNextCheckMs(atMs: Long) {
        nextCheckMs = atMs
    }
}

/** A [CityBook] with cities already on the phone ([put]) or still on the site ([publish]). */
public class FakeCities(
    calendar: TrainingCalendar,
    public val repository: FakeCityRepository = FakeCityRepository(),
    settings: EventRepository = FakeEventRepository(),
) {
    public val files: FakeSiteFiles = FakeSiteFiles()
    public val site: FakeSiteSource = FakeSiteSource()
    private val lists = mutableMapOf<String, CityList>()
    public val book: CityBook =
        CityBook(site, files, { lists[it.decodeToString()] }, settings, repository, calendar)

    public fun put(vararg cities: City) {
        files.content[CityConfig.LIST_FILE] = listOf(serial = 1, *cities)
    }

    public fun publish(vararg cities: City, serial: Long = 2) {
        site.content[CityConfig.LIST_PATH] = listOf(serial, *cities)
    }

    private fun listOf(serial: Long, vararg cities: City): ByteArray {
        val name = "$serial ${lists.size}"
        lists[name] = CityList(serial, cities.toList())
        return name.toByteArray()
    }
}

/** 1 km north from [latDeg], [lonDeg], with the top at the north end. */
public fun testClimb(id: String, latDeg: Double, lonDeg: Double): CitySpot = CitySpot(
    id = id,
    name = id.substringAfter('.'),
    title = EventText("Tanjakan $id", "$id climb"),
    area = "Candisari",
    goal = SpotGoal.Climb(listOf(TrailPoint(latDeg, lonDeg), TrailPoint(latDeg + KM_DEG, lonDeg)), gainM = 80.0),
    emblem = testEmblem(),
)

public fun testPlace(id: String, latDeg: Double, lonDeg: Double, radiusM: Double = 100.0): CitySpot = CitySpot(
    id = id,
    name = id.substringAfter('.'),
    title = EventText(id, id),
    area = "Semarang Tengah",
    goal = SpotGoal.Place(TrailPoint(latDeg, lonDeg), radiusM),
    emblem = testEmblem(),
)

public fun testEmblem(path: String = "M10 10L90 90Z"): Emblem =
    Emblem(EmblemColor.entries.associateWith { -1 }, listOf(EmblemShape(path, EmblemColor.GROUND, strokeWidth = null)))

private const val KM_DEG = 1.0 / 111.195
