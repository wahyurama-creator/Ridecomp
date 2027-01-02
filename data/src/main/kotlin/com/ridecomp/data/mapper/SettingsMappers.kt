package com.ridecomp.data.mapper

import com.ridecomp.core.config.AdaptiveGpsConfig
import com.ridecomp.core.config.AutoDimConfig
import com.ridecomp.core.engine.map.MapCacheLimit
import com.ridecomp.core.engine.map.MapDetail
import com.ridecomp.core.engine.map.MapDetailChoice
import com.ridecomp.core.engine.map.MapStutter
import com.ridecomp.core.engine.map.OfflineMapLimit
import com.ridecomp.core.engine.map.OnlineMapMode
import com.ridecomp.core.engine.voice.VoiceSettings
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.RiderProfile
import com.ridecomp.core.model.RidingPosition
import com.ridecomp.core.model.ScreenMode
import com.ridecomp.core.model.Sex
import com.ridecomp.core.model.Surface
import com.ridecomp.core.model.TrainingReminderSettings
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.data.db.entity.ProfileEntity
import com.ridecomp.data.db.entity.SettingEntity

/** Keys of the `settings` table, in one place. Stable strings: never rename (data on users' phones). */
internal object SettingsKeys {
    const val AUTO_PAUSE_ENABLED = "ride.auto_pause_enabled"
    const val AUTO_PAUSE_SPEED_MPS = "ride.auto_pause_speed_mps"
    const val AUTO_PAUSE_DELAY_S = "ride.auto_pause_delay_s"
    const val IDLE_PROMPT_MIN = "ride.idle_prompt_min"
    const val AUTO_LAP_M = "ride.auto_lap_m"
    const val DRINK_INTERVAL_MIN = "ride.drink_interval_min"
    const val DRINK_INTERVAL_KM = "ride.drink_interval_km"
    const val EAT_INTERVAL_MIN = "ride.eat_interval_min"
    const val EAT_INTERVAL_KM = "ride.eat_interval_km"
    const val SCREEN_MODE = "ride.screen_mode"
    const val AUTO_DIM_DELAY_S = "ride.auto_dim_delay_s"
    const val BATTERY_SAVER_ENABLED = "ride.battery_saver_enabled"
    const val VOLUME_BUTTONS_ENABLED = "ride.volume_buttons_enabled"
    const val UNIT_SYSTEM = "app.unit_system"
    const val ONLINE_MAP_MODE = "app.online_map_mode"
    const val THEME = "app.theme"
    const val MAP_CACHE_LIMIT = "app.map_cache_limit"
    const val OFFLINE_MAP_LIMIT = "app.offline_map_limit"
    const val MAP_DETAIL = "app.map_detail"
    const val MAP_CACHE_FILLED = "map.cache_filled"

    /** About this phone only: left out of backups (T27.7). */
    const val MAP_STUTTER_SEEN = "map.stutter_seen"
    const val MAP_STUTTER_ASKING = "map.stutter_asking"
    const val MAP_STUTTER_KEPT = "map.stutter_kept"
    const val MAP_STUTTER_PHONE = "map.stutter_phone"
    const val MAP_PACKS_INSTALLED = "maps.installed"
    const val MAP_PACKS_DISMISSED = "maps.dismissed"
    const val MAP_PACKS_MOBILE_DATA = "maps.mobile_data"
    const val VOICE_EVERY = "ride.voice_every"
    const val VOICE_LAPS = "ride.voice_laps"
    const val LIGHT_REMINDER_ENABLED = "ride.light_reminder_enabled"
    const val LIGHT_REMINDER_MINUTES_BEFORE = "ride.light_reminder_minutes_before"
    const val LONG_RIDE_HOURS = "ride.long_ride_hours"
    const val WEATHER_ENABLED = "ride.weather_enabled"
    const val WIDGET_LINE_ENABLED = "app.widget_line_enabled"
    const val WEATHER_LAST = "weather.last"
    const val ONBOARDING_DONE = "app.onboarding_done"
    const val DATA_PAGES = "ride.data_pages"
    const val SHARE_STYLES = "app.share_styles"
    const val LAST_PROFILE_ID = "app.last_profile_id"
    const val LAST_BIKE_ID = "app.last_bike_id"
    const val BACKUP_LAST_AT = "backup.last_at"
    const val BACKUP_ACTIVITY_COUNT = "backup.activity_count"
    const val BACKUP_SNOOZED_UNTIL = "backup.reminder_snoozed_until"
    const val SAFETY_ENABLED = "safety.enabled"
    const val SAFETY_RIDER_NAME = "safety.rider_name"
    const val SAFETY_LAST_TEST_SMS_AT = "safety.last_test_sms_at"
    const val GUIDE_LEVEL = "guide.rider_level"
    const val GUIDE_DISMISSED_TIPS = "guide.dismissed_tips"

    /** Set once the rides from before the badges have been looked at (T39.2); an older backup has no such key. */
    const val BADGES_STARTED = "badges.started"

    /** Monday of the last week whose streak was shown after a ride (T39.4). */
    const val BADGES_STREAK_SHOWN = "badges.streak_shown"

    /** The streak reminder of T39.12; on without this key. */
    const val BADGES_REMINDER_ENABLED = "badges.reminder_enabled"

    /** Monday (epoch day) of the last week whose streak card was closed on Home (T39.6a). */
    const val BADGES_STREAK_CLOSED = "badges.streak_closed"

    /** The weekly missions (T39.7), all in one value; see `MissionLog.toSetting`. */
    const val BADGES_MISSIONS = "badges.missions"

    /** Seasonal events (T39.5); on without the first key. */
    const val EVENTS_ENABLED = "events.enabled"
    const val EVENTS_NEXT_CHECK_MS = "events.next_check_ms"

    /** Ids of the events whose card was closed on Home (T39.6a), with commas. */
    const val EVENTS_CLOSED = "events.closed"

    /** The list of cities (T39.10); `events.enabled` counts for it too. */
    const val CITIES_NEXT_CHECK_MS = "cities.next_check_ms"

    /** In-app update check (T10.9, D-103). */
    const val UPDATE_AUTO_CHECK = "update.auto_check"
    const val UPDATE_LAST_CHECK_MS = "update.last_check_ms"
    const val UPDATE_LATEST_VERSION = "update.latest_version"
    const val UPDATE_LATEST_URL = "update.latest_url"
    const val UPDATE_LATEST_NOTES = "update.latest_notes"
    const val UPDATE_DISMISSED_VERSION = "update.dismissed_version"
    const val TRAINING_CUSTOM_PLANS = "training.custom_plans"
    const val TRAINING_ACTIVE_PLAN = "training.active_plan"
    const val TRAINING_REMINDER_ENABLED = "training.reminder_enabled"
    const val TRAINING_REMINDER_HOUR = "training.reminder_hour"
    const val TRAINING_REMINDER_MINUTE = "training.reminder_minute"
    const val TRAINING_PLAN_START = "training.plan_start"
    const val TRAINING_RIDE_TARGET = "training.ride_target"

    /** Stored for an optional value that the user switched off (distinguishes "off" from "default"). */
    const val OFF = "off"
}

internal fun ProfileEntity.toDomain() = RiderProfile(
    weightKg = weightKg,
    bikeWeightKg = bikeWeightKg,
    wheelCircumferenceMm = wheelCircumferenceMm,
    hrMaxBpm = hrMax,
    hrRestBpm = hrRest,
    ftpW = ftpW,
    birthYear = birthYear,
    sex = sex?.toEnumOrNull<Sex>(),
    ridingPosition = ridingPosition.toEnumOrNull<RidingPosition>() ?: RidingPosition.HOODS,
    surface = surface.toEnumOrNull<Surface>() ?: Surface.ROAD,
)

internal fun RiderProfile.toEntity() = ProfileEntity(
    weightKg = weightKg,
    bikeWeightKg = bikeWeightKg,
    wheelCircumferenceMm = wheelCircumferenceMm,
    hrMax = hrMaxBpm,
    hrRest = hrRestBpm,
    ftpW = ftpW,
    birthYear = birthYear,
    sex = sex?.toDbValue(),
    ridingPosition = ridingPosition.toDbValue(),
    surface = surface.toDbValue(),
)

private fun Map<String, String>.lightReminderEnabled(default: Boolean): Boolean =
    this[SettingsKeys.LIGHT_REMINDER_ENABLED]?.toBooleanStrictOrNull() ?: default

private fun Map<String, String>.lightReminderMinutes(default: Int): Int =
    this[SettingsKeys.LIGHT_REMINDER_MINUTES_BEFORE]?.toIntOrNull() ?: default

private fun Map<String, String>.voice(default: VoiceSettings) = VoiceSettings(
    everyUnits = optional(SettingsKeys.VOICE_EVERY, default.everyUnits) { raw ->
        raw.toIntOrNull()?.takeIf { it > 0 }
    },
    isLapEnabled = this[SettingsKeys.VOICE_LAPS]?.toBooleanStrictOrNull() ?: default.isLapEnabled,
)

private fun Map<String, String>.autoDimDelayS(default: Int): Int =
    this[SettingsKeys.AUTO_DIM_DELAY_S]?.toIntOrNull()?.takeIf { it in AutoDimConfig.DELAY_CHOICES_S } ?: default

private fun Map<String, String>.longRideHours(): Int? =
    this[SettingsKeys.LONG_RIDE_HOURS]?.toIntOrNull()?.takeIf { it in AdaptiveGpsConfig.TARGET_HOURS }

private fun Map<String, String>.weatherEnabled(default: Boolean): Boolean =
    this[SettingsKeys.WEATHER_ENABLED]?.toBooleanStrictOrNull() ?: default

private fun Map<String, String>.widgetLineEnabled(default: Boolean): Boolean =
    this[SettingsKeys.WIDGET_LINE_ENABLED]?.toBooleanStrictOrNull() ?: default

private fun Map<String, String>.mapDetail(default: MapDetailChoice): MapDetailChoice =
    this[SettingsKeys.MAP_DETAIL]?.toEnumOrNull<MapDetailChoice>() ?: default

/** Builds [RideSettings] from stored rows; missing or unreadable values fall back to defaults. */
internal fun List<SettingEntity>.toRideSettings(): RideSettings {
    val values = associate { it.key to it.value }
    val defaults = RideSettings()
    return RideSettings(
        isAutoPauseEnabled = values[SettingsKeys.AUTO_PAUSE_ENABLED]?.toBooleanStrictOrNull()
            ?: defaults.isAutoPauseEnabled,
        autoPauseSpeedMps = values[SettingsKeys.AUTO_PAUSE_SPEED_MPS]?.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: defaults.autoPauseSpeedMps,
        autoPauseDelayS = values[SettingsKeys.AUTO_PAUSE_DELAY_S]?.toIntOrNull() ?: defaults.autoPauseDelayS,
        idlePromptMin = values[SettingsKeys.IDLE_PROMPT_MIN]?.toIntOrNull() ?: defaults.idlePromptMin,
        autoLapM = values.optional(SettingsKeys.AUTO_LAP_M, defaults.autoLapM) { it.toDoubleOrNull() },
        drinkIntervalMin = values.optional(SettingsKeys.DRINK_INTERVAL_MIN, defaults.drinkIntervalMin) {
            it.toIntOrNull()
        },
        drinkIntervalKm = values.optional(SettingsKeys.DRINK_INTERVAL_KM, defaults.drinkIntervalKm) {
            it.toDoubleOrNull()
        },
        eatIntervalMin = values.optional(SettingsKeys.EAT_INTERVAL_MIN, defaults.eatIntervalMin) { it.toIntOrNull() },
        eatIntervalKm = values.optional(SettingsKeys.EAT_INTERVAL_KM, defaults.eatIntervalKm) { it.toDoubleOrNull() },
        screenMode = values[SettingsKeys.SCREEN_MODE]?.toEnumOrNull<ScreenMode>() ?: defaults.screenMode,
        autoDimDelayS = values.autoDimDelayS(defaults.autoDimDelayS),
        isBatterySaverEnabled = values[SettingsKeys.BATTERY_SAVER_ENABLED]?.toBooleanStrictOrNull()
            ?: defaults.isBatterySaverEnabled,
        isVolumeButtonsEnabled = values[SettingsKeys.VOLUME_BUTTONS_ENABLED]?.toBooleanStrictOrNull()
            ?: defaults.isVolumeButtonsEnabled,
        unitSystem = values[SettingsKeys.UNIT_SYSTEM]?.toEnumOrNull<UnitSystem>() ?: defaults.unitSystem,
        onlineMapMode = values[SettingsKeys.ONLINE_MAP_MODE]?.toEnumOrNull<OnlineMapMode>() ?: defaults.onlineMapMode,
        mapCacheLimit = values[SettingsKeys.MAP_CACHE_LIMIT]?.toEnumOrNull<MapCacheLimit>() ?: defaults.mapCacheLimit,
        offlineMapLimit = values[SettingsKeys.OFFLINE_MAP_LIMIT]?.toEnumOrNull<OfflineMapLimit>()
            ?: defaults.offlineMapLimit,
        mapDetail = values.mapDetail(defaults.mapDetail),
        voice = values.voice(defaults.voice),
        isLightReminderEnabled = values.lightReminderEnabled(defaults.isLightReminderEnabled),
        lightReminderMinutesBefore = values.lightReminderMinutes(defaults.lightReminderMinutesBefore),
        longRideHours = values.longRideHours(),
        isWeatherEnabled = values.weatherEnabled(defaults.isWeatherEnabled),
        isWidgetLineEnabled = values.widgetLineEnabled(defaults.isWidgetLineEnabled),
    )
}

/** Rows to store for [RideSettings]. */
internal fun RideSettings.toEntities(): List<SettingEntity> = listOf(
    SettingEntity(SettingsKeys.AUTO_PAUSE_ENABLED, isAutoPauseEnabled.toString()),
    SettingEntity(SettingsKeys.AUTO_PAUSE_SPEED_MPS, autoPauseSpeedMps.toString()),
    SettingEntity(SettingsKeys.AUTO_PAUSE_DELAY_S, autoPauseDelayS.toString()),
    SettingEntity(SettingsKeys.IDLE_PROMPT_MIN, idlePromptMin.toString()),
    SettingEntity(SettingsKeys.AUTO_LAP_M, autoLapM?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.DRINK_INTERVAL_MIN, drinkIntervalMin?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.DRINK_INTERVAL_KM, drinkIntervalKm?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.EAT_INTERVAL_MIN, eatIntervalMin?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.EAT_INTERVAL_KM, eatIntervalKm?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.SCREEN_MODE, screenMode.toDbValue()),
    SettingEntity(SettingsKeys.AUTO_DIM_DELAY_S, autoDimDelayS.toString()),
    SettingEntity(SettingsKeys.BATTERY_SAVER_ENABLED, isBatterySaverEnabled.toString()),
    SettingEntity(SettingsKeys.VOLUME_BUTTONS_ENABLED, isVolumeButtonsEnabled.toString()),
    SettingEntity(SettingsKeys.WIDGET_LINE_ENABLED, isWidgetLineEnabled.toString()),
    SettingEntity(SettingsKeys.UNIT_SYSTEM, unitSystem.toDbValue()),
    SettingEntity(SettingsKeys.ONLINE_MAP_MODE, onlineMapMode.toDbValue()),
    SettingEntity(SettingsKeys.MAP_CACHE_LIMIT, mapCacheLimit.toDbValue()),
    SettingEntity(SettingsKeys.OFFLINE_MAP_LIMIT, offlineMapLimit.toDbValue()),
    SettingEntity(SettingsKeys.MAP_DETAIL, mapDetail.toDbValue()),
    SettingEntity(SettingsKeys.VOICE_EVERY, voice.everyUnits?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.VOICE_LAPS, voice.isLapEnabled.toString()),
    SettingEntity(SettingsKeys.LIGHT_REMINDER_ENABLED, isLightReminderEnabled.toString()),
    SettingEntity(SettingsKeys.LIGHT_REMINDER_MINUTES_BEFORE, lightReminderMinutesBefore.toString()),
    SettingEntity(SettingsKeys.LONG_RIDE_HOURS, longRideHours?.toString() ?: SettingsKeys.OFF),
    SettingEntity(SettingsKeys.WEATHER_ENABLED, isWeatherEnabled.toString()),
)

private const val LEVEL_SEPARATOR = ","

/** [MapStutter] of this phone from the settings rows; levels this version does not know are left out. */
internal fun List<SettingEntity>.toMapStutter(phoneModel: String): MapStutter {
    val values = associate { it.key to it.value }
    if (values[SettingsKeys.MAP_STUTTER_PHONE] != phoneModel) return MapStutter()
    return MapStutter(
        seen = values[SettingsKeys.MAP_STUTTER_SEEN].orEmpty().split(LEVEL_SEPARATOR)
            .mapNotNullTo(mutableSetOf()) { it.toEnumOrNull<MapDetail>() },
        asking = values[SettingsKeys.MAP_STUTTER_ASKING]?.toEnumOrNull<MapDetail>(),
        kept = values[SettingsKeys.MAP_STUTTER_KEPT]?.toEnumOrNull<MapDetail>(),
    )
}

/** Rows to store for [MapStutter]; empty for no level. */
internal fun MapStutter.toEntities(phoneModel: String): List<SettingEntity> = listOf(
    SettingEntity(SettingsKeys.MAP_STUTTER_SEEN, seen.joinToString(LEVEL_SEPARATOR) { it.toDbValue() }),
    SettingEntity(SettingsKeys.MAP_STUTTER_ASKING, asking?.toDbValue().orEmpty()),
    SettingEntity(SettingsKeys.MAP_STUTTER_KEPT, kept?.toDbValue().orEmpty()),
    SettingEntity(SettingsKeys.MAP_STUTTER_PHONE, phoneModel),
)

/** [TrainingReminderSettings] from the settings rows; defaults (off, 07:00) when any key is missing. */
internal fun List<SettingEntity>.toTrainingReminderSettings(): TrainingReminderSettings {
    val values = associate { it.key to it.value }
    val defaults = TrainingReminderSettings()
    return TrainingReminderSettings(
        isEnabled = values[SettingsKeys.TRAINING_REMINDER_ENABLED]?.toBooleanStrictOrNull() ?: defaults.isEnabled,
        hour = values[SettingsKeys.TRAINING_REMINDER_HOUR]?.toIntOrNull() ?: defaults.hour,
        minute = values[SettingsKeys.TRAINING_REMINDER_MINUTE]?.toIntOrNull() ?: defaults.minute,
    )
}

/** Rows to store for [TrainingReminderSettings]. */
internal fun TrainingReminderSettings.toEntities(): List<SettingEntity> = listOf(
    SettingEntity(SettingsKeys.TRAINING_REMINDER_ENABLED, isEnabled.toString()),
    SettingEntity(SettingsKeys.TRAINING_REMINDER_HOUR, hour.toString()),
    SettingEntity(SettingsKeys.TRAINING_REMINDER_MINUTE, minute.toString()),
)

/** Optional setting: missing → default, [SettingsKeys.OFF] → null, else parsed (unreadable → default). */
private fun <T> Map<String, String>.optional(key: String, default: T?, parse: (String) -> T?): T? =
    when (val raw = this[key]) {
        null -> default
        SettingsKeys.OFF -> null
        else -> parse(raw) ?: default
    }
