package com.ridecomp.core.engine.badges

import com.ridecomp.core.config.Units.METERS_PER_KM
import com.ridecomp.core.engine.geo.GeoMath
import kotlin.math.ceil
import kotlin.math.roundToInt

/** A stop of the passport, [atM] metres from Sabang along the route. [id] is part of a stored badge id. */
public data class PassportCity(
    val id: String,
    val name: String,
    val latDeg: Double,
    val lonDeg: Double,
    val atM: Double,
    /** As it fits on a stamp. */
    val shortName: String,
) {
    public val km: Int get() = (atM / METERS_PER_KM).roundToInt()
}

/** Where the rider is on the passport's way after [totalM] metres: [legShare] of the way to [next]. */
public data class PassportProgress(
    val totalM: Double,
    val last: PassportCity,
    /** Null once in Merauke, where the way ends. */
    val next: PassportCity?,
    val legShare: Double,
) {
    /** From the start, in step with the distances on the stamps. */
    public val totalKm: Int get() = last.km + legDoneKm

    /** From [last] to [next]; [legDoneKm] and [toGoKm] add up to it. */
    public val legKm: Int get() = if (next == null) 0 else next.km - last.km
    public val legDoneKm: Int get() = legKm - toGoKm

    /** At least one until the rider is there. */
    public val toGoKm: Int
        get() = if (next == null) 0 else ceil((next.atM - totalM) / METERS_PER_KM).toInt().coerceIn(1, legKm)
}

/**
 * The way of the passport, Sabang to Merauke over every big island. The total distance of all rides moves the
 * rider along it, in straight lines between cities at most some 300 km apart. Never reorder or move a city: a
 * stamp would come at another distance. Positions checked against OpenStreetMap (within 8 km).
 */
public object PassportRoute {
    public val cities: List<PassportCity> = buildList {
        fun stop(id: String, name: String, latDeg: Double, lonDeg: Double, shortName: String = name) {
            val last = lastOrNull()
            val legM = last?.let { GeoMath.distanceM(it.latDeg, it.lonDeg, latDeg, lonDeg) } ?: 0.0
            add(PassportCity(id, name, latDeg, lonDeg, (last?.atM ?: 0.0) + legM, shortName))
        }
        stop("sabang", "Sabang", 5.89, 95.32)
        stop("banda_aceh", "Banda Aceh", 5.55, 95.32)
        stop("sigli", "Sigli", 5.38, 95.96)
        stop("lhokseumawe", "Lhokseumawe", 5.18, 97.14)
        stop("langsa", "Langsa", 4.47, 97.97)
        stop("medan", "Medan", 3.59, 98.67)
        stop("pematangsiantar", "Pematangsiantar", 2.96, 99.06, shortName = "P. Siantar")
        stop("padangsidimpuan", "Padangsidimpuan", 1.38, 99.27, shortName = "Sidimpuan")
        stop("bukittinggi", "Bukittinggi", -0.31, 100.37)
        stop("pekanbaru", "Pekanbaru", 0.51, 101.45)
        stop("rengat", "Rengat", -0.38, 102.55)
        stop("jambi", "Jambi", -1.61, 103.61)
        stop("palembang", "Palembang", -2.98, 104.76)
        stop("bandar_lampung", "Bandar Lampung", -5.43, 105.26)
        stop("jakarta", "Jakarta", -6.2, 106.82)
        stop("bandung", "Bandung", -6.92, 107.61)
        stop("cirebon", "Cirebon", -6.73, 108.55)
        stop("semarang", "Semarang", -6.97, 110.42)
        stop("yogyakarta", "Yogyakarta", -7.8, 110.37)
        stop("surabaya", "Surabaya", -7.26, 112.75)
        stop("banyuwangi", "Banyuwangi", -8.22, 114.37)
        stop("denpasar", "Denpasar", -8.65, 115.22)
        stop("mataram", "Mataram", -8.58, 116.12)
        stop("bima", "Bima", -8.46, 118.73)
        stop("waingapu", "Waingapu", -9.66, 120.26)
        stop("ende", "Ende", -8.85, 121.66)
        stop("kupang", "Kupang", -10.17, 123.61)
        stop("maumere", "Maumere", -8.62, 122.21)
        stop("labuan_bajo", "Labuan Bajo", -8.5, 119.89)
        stop("benteng", "Benteng", -6.12, 120.46)
        stop("makassar", "Makassar", -5.15, 119.43)
        stop("mamuju", "Mamuju", -2.68, 118.89)
        stop("balikpapan", "Balikpapan", -1.27, 116.83)
        stop("kotabaru", "Kotabaru", -3.24, 116.22)
        stop("banjarmasin", "Banjarmasin", -3.32, 114.59)
        stop("palangka_raya", "Palangka Raya", -2.21, 113.92)
        stop("pangkalan_bun", "Pangkalan Bun", -2.68, 111.62)
        stop("ketapang", "Ketapang", -1.85, 109.98)
        stop("pontianak", "Pontianak", -0.03, 109.34)
        stop("sintang", "Sintang", 0.07, 111.49)
        stop("putussibau", "Putussibau", 0.86, 112.93)
        stop("puruk_cahu", "Puruk Cahu", -0.63, 114.57)
        stop("samarinda", "Samarinda", -0.5, 117.15)
        stop("bontang", "Bontang", 0.13, 117.5)
        stop("palu", "Palu", -0.9, 119.87)
        stop("poso", "Poso", -1.4, 120.75)
        stop("luwuk", "Luwuk", -0.95, 122.79)
        stop("gorontalo", "Gorontalo", 0.54, 123.06)
        stop("manado", "Manado", 1.47, 124.84)
        stop("ternate", "Ternate", 0.79, 127.38)
        stop("labuha", "Labuha", -0.63, 127.48)
        stop("namlea", "Namlea", -3.25, 127.09)
        stop("ambon", "Ambon", -3.7, 128.18)
        stop("bula", "Bula", -3.1, 130.49)
        stop("sorong", "Sorong", -0.88, 131.26)
        stop("manokwari", "Manokwari", -0.86, 134.06)
        stop("biak", "Biak", -1.18, 136.08)
        stop("nabire", "Nabire", -3.37, 135.5)
        stop("timika", "Timika", -4.53, 136.89)
        stop("wamena", "Wamena", -4.1, 138.95)
        stop("jayapura", "Jayapura", -2.53, 140.72)
        stop("oksibil", "Oksibil", -4.9, 140.63)
        stop("tanah_merah", "Tanah Merah", -6.1, 140.3)
        stop("merauke", "Merauke", -8.49, 140.4)
    }

    /** [totalM] beyond Merauke counts as there. */
    public fun progress(totalM: Double): PassportProgress {
        val last = cities.last { it.atM <= totalM }
        val next = cities.getOrNull(cities.indexOf(last) + 1)
        return PassportProgress(
            totalM = totalM.coerceAtMost(cities.last().atM),
            last = last,
            next = next,
            legShare = if (next == null) 0.0 else (totalM - last.atM) / (next.atM - last.atM),
        )
    }
}
