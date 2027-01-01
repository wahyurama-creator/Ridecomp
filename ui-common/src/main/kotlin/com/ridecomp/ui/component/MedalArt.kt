package com.ridecomp.ui.component

import androidx.compose.runtime.Immutable

/** Which colour of the medal's palette. */
enum class MedalInk { INK, FACE, RING, HIGHLIGHT, FLAG }

/** A part of the picture, in a box of 100 by 100. */
sealed interface MedalShape {
    data class Area(val path: String, val ink: MedalInk = MedalInk.INK) : MedalShape

    data class Line(val path: String, val width: Float, val ink: MedalInk = MedalInk.INK) : MedalShape

    data class Dot(val x: Float, val y: Float, val radius: Float, val ink: MedalInk) : MedalShape

    /** Centred; [spacing] between the letters in the units of the box. */
    data class Word(val text: String, val baseline: Float, val size: Float, val spacing: Float = 0f) : MedalShape

    /** A bike with its left wheel at the corner [x], [y]. */
    data class Bike(val x: Float, val y: Float, val scale: Float, val width: Float) : MedalShape
}

/** The picture on a medal (T39.1); [small] on a small medal, where the words could not be read. */
@Immutable
class MedalArt(val large: List<MedalShape>, val small: List<MedalShape> = large)

/** The pictures; words come from the caller, in the rider's language. */
@Suppress("MagicNumber", "TooManyFunctions") // Drawing coordinates of the mockup; one function per picture.
object MedalArts {
    private fun area(path: String, ink: MedalInk = MedalInk.INK) = MedalShape.Area(path, ink)

    private fun line(path: String, width: Float, ink: MedalInk = MedalInk.INK) = MedalShape.Line(path, width, ink)

    private fun light(x: Float, y: Float, radius: Float) = MedalShape.Dot(x, y, radius, MedalInk.HIGHLIGHT)

    private fun word(text: String, baseline: Float, size: Float, spacing: Float = 0f) =
        MedalShape.Word(text, baseline, size, spacing)

    /** A target with its [unit], e.g. "50 KM". */
    fun number(value: String, unit: String): MedalArt {
        val size = when (value.length) {
            1 -> 34f
            2 -> 30f
            3 -> 25f
            else -> 20f
        }
        return MedalArt(
            large = listOf(word(value, 54 + size * 0.18f, size), word(unit, 69f, 8.5f, 0.8f)),
            small = listOf(word(value, 50 + size * 0.42f, size * 1.22f)),
        )
    }

    val Monas = MedalArt(
        listOf(
            area("M33 74H67L64 69H36Z"),
            area("M37 69Q40 61 47.5 60H52.5Q60 61 63 69Z"),
            area("M47.6 60L48.8 36H51.2L52.4 60Z"),
            area("M44.5 33.5H55.5L53 37H47Z"),
            area("M50 22c4 4 4.5 8 0 11.5c-4.5 -3.5 -4 -7.5 0 -11.5z", MedalInk.HIGHLIGHT),
        ),
    )

    val Bromo = MedalArt(
        listOf(
            light(50f, 38f, 6f),
            light(57f, 32f, 5f),
            light(50f, 27f, 4f),
            area("M22 71L39 46L45 51L50 48L56 51L61 46L78 71Z"),
            line("M36 62L42 54M50 64V55M64 62L58 54", 1.8f, MedalInk.RING),
        ),
    )

    val Semeru = MedalArt(
        listOf(
            light(57f, 29f, 4.4f),
            light(63f, 24f, 3.4f),
            area("M23 71L50 32L77 71Z"),
            area("M50 32L59.5 45.7L54 43.5L50 50L46 43.5L40.5 45.7Z", MedalInk.HIGHLIGHT),
            line("M37 64L43 56M62 64L57 56", 1.8f, MedalInk.RING),
        ),
    )

    val PuncakJaya = MedalArt(
        listOf(
            area("M20 71L33 46L39 54L50 30L60 50L67 42L80 71Z"),
            area("M50 30L56 42L51.5 40L48 46L44.5 42Z", MedalInk.HIGHLIGHT),
            area("M33 46L36.5 50.7L33 53L29.8 52Z", MedalInk.HIGHLIGHT),
            area("M67 42L71 50.5L67 49.5L63.5 46Z", MedalInk.HIGHLIGHT),
        ),
    )

    val Everest = MedalArt(
        listOf(
            line("M55 30V19", 2f),
            area("M55 18.5L65 22L55 25.5Z", MedalInk.FLAG),
            area("M18 71L36 46L42 52L55 29L67 48L82 71Z"),
            area("M55 29L64 43.3L58 41.5L54 49L50.5 42.5L46.8 43.5Z", MedalInk.HIGHLIGHT),
            area("M36 46L40 50L36.5 53L32.5 51Z", MedalInk.HIGHLIGHT),
        ),
    )

    private const val HILL = "M20 60H80A31 31 0 0 1 20 60Z"
    private const val ROAD = "M48 60H52L58 79H42Z"
    private const val ROAD_LINE = "M50 64V67M50 71V75"

    val Dawn = MedalArt(
        listOf(
            area("M37 58a13 13 0 0 1 26 0z", MedalInk.HIGHLIGHT),
            line("M50 38V32M34.5 44L30.5 40M65.5 44L69.5 40M29 57H24M71 57H76", 2.6f, MedalInk.HIGHLIGHT),
            area(HILL),
            area(ROAD, MedalInk.FACE),
            line(ROAD_LINE, 1.8f),
        ),
    )

    val Night = MedalArt(
        listOf(
            area("M57 26a15 15 0 1 0 11 22a13 13 0 0 1 -11 -22z", MedalInk.HIGHLIGHT),
            light(33f, 32f, 1.7f),
            light(71f, 30f, 1.5f),
            light(28f, 46f, 1.3f),
            area(HILL),
            area(ROAD, MedalInk.RING),
            line(ROAD_LINE, 1.8f, MedalInk.HIGHLIGHT),
        ),
    )

    fun newYear(month: String): MedalArt {
        val one = word("1", 60f, 38f)
        val rays =
            line("M28 34L32 38M25 46H30M72 34L68 38M75 46H70M38 26L40 31M62 26L60 31", 2.4f, MedalInk.HIGHLIGHT)
        return MedalArt(large = listOf(one, word(month, 71f, 7.5f, 0.6f), rays), small = listOf(one, rays))
    }

    /** A year of [days]. */
    fun year(days: String): MedalArt = MedalArt(
        large = listOf(word("365", 58f, 25f), word(days, 69f, 8.5f, 1f)),
        small = listOf(word("365", 60f, 28f)),
    )

    fun bike(caption: String): MedalArt = MedalArt(
        large = listOf(MedalShape.Bike(27f, 33f, 0.92f, 2.8f), word(caption, 70f, 8.5f)),
        small = listOf(MedalShape.Bike(27f, 40f, 0.92f, 3.2f)),
    )

    /** On the shield of a city the rider has every place of; [count] is "8 OF 8", or empty. */
    fun wholeCity(count: String): MedalArt {
        val picture = listOf(
            MedalShape.Bike(26f, 37f, 0.96f, 3f),
            area(
                "M50 17L52.6 22.4L58.5 23.2L54.2 27.3L55.3 33.2L50 30.3L44.7 33.2L45.8 27.3L41.5 23.2L47.4 22.4Z",
            ),
        )
        return MedalArt(large = picture + word(count, 75f, 10f, 0.4f), small = picture)
    }

    /** A page of the calendar with [reached] of three challenges. */
    fun month(name: String, reached: Int): MedalArt = MedalArt(
        listOf(
            area("M31 35a4 4 0 0 1 4 -4H65a4 4 0 0 1 4 4V41H31Z"),
            area("M31 43H69V63a4 4 0 0 1 -4 4H35a4 4 0 0 1 -4 -4Z", MedalInk.HIGHLIGHT),
            line("M40 27V33M60 27V33", 2.8f),
            word(name, 57f, 12.5f),
        ) + List(3) {
            MedalShape.Dot(42f + 8 * it, 62.5f, 1.9f, if (it < reached) MedalInk.INK else MedalInk.RING)
        },
    )

    /** A flag over the number of missions done. */
    fun missions(count: String): MedalArt = MedalArt(
        listOf(
            line("M50 24V46M50 25H63L59.5 30.5L63 36H50", 2.6f),
            word(count, 68f, if (count.length > 2) 17f else 20f),
        ),
    )

    /** A new badge the rider has not opened yet: the needle of the RideComp mark. */
    val Closed = MedalArt(listOf(line("M41 61a13.5 13.5 0 1 1 18 0M50 50L57 44", 5f, MedalInk.HIGHLIGHT)))

    /** A secret badge the rider does not have yet. */
    val Unknown = MedalArt(listOf(word("?", 64f, 40f)))

    /** A big [value] over a [caption], for the secret badges. */
    fun caption(value: String, caption: String): MedalArt =
        MedalArt(listOf(word(value, 58f, if (value.length > 2) 21f else 27f), word(caption, 69f, 7.5f, 0.6f)))
}
