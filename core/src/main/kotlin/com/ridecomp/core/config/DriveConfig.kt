package com.ridecomp.core.config

/** Google Drive backup: addresses, limits and rules (Phase 30, D-279). */
public object DriveConfig {
    /** Only files made or opened with RideComp; nothing else in the rider's Drive is visible. */
    public const val SCOPE: String = "https://www.googleapis.com/auth/drive.file"
    public const val HOST: String = "www.googleapis.com"
    public const val API_URL: String = "https://$HOST/drive/v3"
    public const val UPLOAD_URL: String = "https://$HOST/upload/drive/v3/files"
    public const val FOLDER_NAME: String = "RideComp Backup"

    public const val CONNECT_TIMEOUT_MS: Int = 15_000
    public const val READ_TIMEOUT_MS: Int = 60_000

    /** Replies above this size are not trusted (SEC-NET-04). */
    public const val MAX_RESPONSE_BYTES: Int = 512 * 1024

    /** Files asked per list page; Drive allows at most 1000. */
    public const val LIST_PAGE_SIZE: Int = 100
    public const val MAX_LIST_PAGES: Int = 10

    /** One request of an upload; Drive wants multiples of 256 KiB. Small, so a ride can stop it quickly. */
    public const val CHUNK_BYTES: Int = 512 * 1024

    /** Times one upload goes on after the connection broke, before the next app start tries again. */
    public const val MAX_RESUMES: Int = 3
    public const val RESUME_DELAY_MS: Long = 3_000

    /** Backups kept per phone, next to the one with the most rides. */
    public const val KEEP_LATEST: Int = 5

    /** Automatic runs wait this long after a failed one, unless a ride was added or changed. */
    public const val RETRY_AFTER_MS: Long = 10L * 60 * 1000

    /** How often an automatic run looks if the last backup is still on Drive. */
    public const val LOOK_EVERY_MS: Long = 24L * 60 * 60 * 1000

    public const val OVERDUE_DAYS: Long = 7
    public const val PASSWORD_CHECK_DAYS: Long = 30
}
