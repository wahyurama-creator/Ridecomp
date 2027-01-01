package com.ridecomp.core.config

/** Seasonal events read from the project's site (T39.5, D-374). The same limits check the files before upload. */
public object EventConfig {
    /** Folder on the site. */
    public const val FOLDER: String = "events/"

    /** The list with its signature; made from `events.json` by scripts/sign-events.sh. */
    public const val LIST_FILE: String = "events.signed"

    /** Where the list is on the site; the signature covers this too. */
    public const val LIST_PATH: String = FOLDER + LIST_FILE

    /** The only list format this app reads; one of a later version is left alone. */
    public const val FORMAT: Int = 1

    /** At most one look a day, while the home screen is open (BAT-05). */
    public const val CHECK_INTERVAL_MS: Long = 24L * 60 * 60 * 1_000

    /** Wait after the site could not be reached. */
    public const val RETRY_MS: Long = 60L * 60 * 1_000

    /** Images come this long before the event, so that it also starts offline. */
    public const val DOWNLOAD_AHEAD_DAYS: Long = 14

    /** Images stay this long after the event, for its share cards and a ride that is saved late. */
    public const val KEEP_DAYS: Long = 7

    public const val MAX_LIST_BYTES: Int = 64 * 1_024
    public const val MAX_EVENTS: Int = 20
    public const val MAX_DAYS: Int = 60
    public const val MAX_NAME_CHARS: Int = 20
    public const val MAX_TITLE_CHARS: Int = 40
    public const val MAX_TEXT_CHARS: Int = 240
}
