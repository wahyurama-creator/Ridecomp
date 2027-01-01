package com.ridecomp.platform.city

import com.ridecomp.core.config.CityConfig
import com.ridecomp.core.engine.cities.City
import com.ridecomp.core.engine.cities.CityList
import com.ridecomp.core.engine.cities.CitySpot
import com.ridecomp.core.engine.cities.Emblem
import com.ridecomp.core.engine.cities.EmblemColor
import com.ridecomp.core.engine.cities.EmblemShape
import com.ridecomp.core.engine.cities.SpotGoal
import com.ridecomp.core.engine.cities.problem
import com.ridecomp.core.engine.map.TrailPoint
import com.ridecomp.core.engine.site.SignedFiles
import com.ridecomp.core.source.CityListReader
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.platform.site.color
import com.ridecomp.platform.site.listIn
import com.ridecomp.platform.site.text
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The site's list of cities (04-INTEGRATIONS §F), read as strictly as that of events: only when the project signed it
 * (D-400), and a city that is not right in every part is left out while the others stay.
 */
class CitiesJson(private val files: SignedFiles, private val logger: Logger) : CityListReader {
    override fun read(file: ByteArray): CityList? {
        val signed = files.open(CityConfig.LIST_PATH, file)
        if (signed == null) logger.warn(TAG) { "The list of cities is not signed by the project" }
        val cities = signed?.let {
            read(it.text) { index, reason -> logger.info(TAG) { "City ${index + 1} left out: ${reason.message}" } }
        }
        return cities?.let { CityList(signed.serial, it) }
    }

    /** The text of the list; [onLeftOut] gets the place in it and the reason. Also checks the file before upload. */
    fun read(json: String, onLeftOut: (index: Int, reason: Throwable) -> Unit): List<City>? {
        val list = try {
            listIn(json, CITIES, CityConfig.FORMAT)
        } catch (error: JSONException) {
            logger.warn(TAG, error) { "Unreadable list of cities: ${error.message}" }
            return null
        }
        val cities = linkedMapOf<String, City>()
        for (index in 0 until list.length()) {
            runCatchingCancellable {
                require(index < CityConfig.MAX_CITIES) { "more than ${CityConfig.MAX_CITIES} cities" }
                val city = list.getJSONObject(index).toCity()
                val problem = city.problem()
                require(problem == null) { "$problem" }
                require(city.id !in cities) { "its id is used twice" }
                cities[city.id] = city
            }.onFailure { onLeftOut(index, it) }
        }
        return cities.values.toList()
    }

    private fun JSONObject.toCity(): City {
        val id = getString("id")
        val spots = getJSONArray("spots").objects().map { it.toSpot(cityId = id) }
        return City(id, getString("name"), spots)
    }

    private fun JSONObject.toSpot(cityId: String) = CitySpot(
        id = "$cityId.${getString("id")}",
        name = getString("name"),
        title = text("title"),
        area = getString("area"),
        goal = if (has(CLIMB)) getJSONObject(CLIMB).toClimb() else getJSONObject("place").toPlace(),
        emblem = getJSONObject("emblem").toEmblem(),
    )

    private fun JSONObject.toClimb(): SpotGoal.Climb {
        val line = getJSONArray("line")
        val points = (0 until line.length()).map { i ->
            line.getJSONArray(i).let { TrailPoint(latDeg = it.getDouble(0), lonDeg = it.getDouble(1)) }
        }
        return SpotGoal.Climb(points, getDouble("gainM"))
    }

    private fun JSONObject.toPlace() =
        SpotGoal.Place(TrailPoint(latDeg = getDouble("lat"), lonDeg = getDouble("lon")), getDouble("radiusM"))

    private fun JSONObject.toEmblem(): Emblem {
        val colors = getJSONObject("colors")
        return Emblem(
            colors = EmblemColor.entries.associateWith { colors.color(it.key) },
            shapes = getJSONArray("shapes").objects().map { shape ->
                val name = shape.getString("color")
                val color = EmblemColor.entries.firstOrNull { it.key == name }
                EmblemShape(
                    path = shape.getString("path"),
                    color = requireNotNull(color) { "there is no colour \"$name\"" },
                    strokeWidth = if (shape.has(STROKE)) shape.getDouble(STROKE).toFloat() else null,
                )
            },
        )
    }

    private val EmblemColor.key: String get() = name.lowercase(Locale.ROOT)

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

    private companion object {
        const val TAG = "Cities"
        const val CITIES = "cities"
        const val CLIMB = "climb"
        const val STROKE = "stroke"
    }
}
