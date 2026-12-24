package com.ridecomp.core.config

/** Weather forecast before and during a ride (T26.1, T26.2, D-244): Open-Meteo, only when the rider switched it on. */
public object WeatherConfig {
    public const val FORECAST_URL: String = "https://api.open-meteo.com/v1/forecast"

    /** Page about the source and its licence, linked next to every forecast. */
    public const val SOURCE_PAGE_URL: String = "https://open-meteo.com/en/licence"

    /** Hours told about before a ride. */
    public const val OUTLOOK_HOURS: Int = 6

    /** Hours asked for: a long day on the bike. */
    public const val FORECAST_HOURS: Int = 24

    /** Hours read at most from a reply (SEC-IN). */
    public const val MAX_HOURS: Int = 48

    /** A forecast this young is not asked for again. */
    public const val FRESH_MS: Long = 60L * 60 * 1_000

    /** Without network, the last forecast still counts up to this far away: about 11 km, in 0.01° steps. */
    public const val NEARBY_CENTI_DEG: Int = 10

    /** Rain worth telling: this likely and at least this much in one hour. */
    public const val RAIN_CHANCE_PCT: Int = 50
    public const val RAIN_MM: Double = 0.3

    /** From this chance on, or from [RAIN_MM] at any chance, the rider is not told that it stays dry. */
    public const val POSSIBLE_CHANCE_PCT: Int = 25

    /** While the check before a ride is open, the outlook follows the clock. */
    public const val OUTLOOK_REFRESH_MS: Long = 60_000

    /** Wait after a failed request; doubles with every further one up to [MAX_RETRY_MS], to spare the battery. */
    public const val RETRY_MS: Long = 30_000
    public const val MAX_RETRY_MS: Long = 2L * 60 * 1_000

    /** During a ride (D-248): rain within this time is told, looked for once a minute. */
    public const val RIDE_AHEAD_MS: Long = 60L * 60 * 1_000
    public const val RIDE_LOOK_MS: Long = 60_000

    /** A rainy hour with less time left is not worth the one alert of a ride. */
    public const val RIDE_RAIN_LEFT_MS: Long = 10L * 60 * 1_000

    /** During a ride a forecast is asked for again after [FRESH_MS]; without a reply not before this. */
    public const val RIDE_RETRY_MS: Long = 15L * 60 * 1_000

    /** At this phone battery or less, the ride goes on without new forecasts. */
    public const val RIDE_MIN_BATTERY_PCT: Int = 20

    public const val CONNECT_TIMEOUT_MS: Int = 10_000
    public const val READ_TIMEOUT_MS: Int = 10_000

    /** A forecast is about 2 KB; a bigger reply is refused (SEC-IN). */
    public const val MAX_RESPONSE_BYTES: Int = 64 * 1_024
}
