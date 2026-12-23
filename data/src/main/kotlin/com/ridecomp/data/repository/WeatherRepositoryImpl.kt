package com.ridecomp.data.repository

import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.repository.WeatherRepository
import com.ridecomp.data.db.dao.SettingsDao
import com.ridecomp.data.db.entity.SettingEntity
import com.ridecomp.data.mapper.SettingsKeys
import com.ridecomp.data.mapper.WeatherJson

/** The last forecast in the `settings` table (T26.1, no migration); empty = none. */
class WeatherRepositoryImpl(private val dao: SettingsDao) : WeatherRepository {
    override suspend fun get(): WeatherForecast? = dao.get(SettingsKeys.WEATHER_LAST)?.let(WeatherJson::decode)

    override suspend fun set(forecast: WeatherForecast?) {
        dao.upsert(SettingEntity(SettingsKeys.WEATHER_LAST, forecast?.let(WeatherJson::encode).orEmpty()))
    }
}
