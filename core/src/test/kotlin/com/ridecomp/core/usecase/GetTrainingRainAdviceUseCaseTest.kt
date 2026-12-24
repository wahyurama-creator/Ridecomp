package com.ridecomp.core.usecase

import com.ridecomp.core.config.WeatherConfig
import com.ridecomp.core.engine.training.ComplianceStatus
import com.ridecomp.core.engine.training.DailyPlan
import com.ridecomp.core.engine.training.PlanReason
import com.ridecomp.core.engine.training.RainAdvice
import com.ridecomp.core.engine.training.ReviewInsight
import com.ridecomp.core.engine.training.TrainingDayReview
import com.ridecomp.core.engine.training.TrainingDayType
import com.ridecomp.core.engine.training.plannedRideS
import com.ridecomp.core.engine.weather.WeatherArea
import com.ridecomp.core.engine.weather.WeatherForecast
import com.ridecomp.core.engine.weather.WeatherHour
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeNetworkStatusSource
import com.ridecomp.core.testing.FakeSettingsRepository
import com.ridecomp.core.testing.FakeWeatherRepository
import com.ridecomp.core.testing.FakeWeatherSource
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class GetTrainingRainAdviceUseCaseTest {
    private val home = WeatherArea(-780, 11_037)
    private val clock = FakeClock()
    private val startMs = clock.nowMs()
    private val repository = FakeWeatherRepository(forecast(rainInHours = 2))
    private val source = FakeWeatherSource()

    private fun getAdvice(isOn: Boolean = true) = GetTrainingRainAdviceUseCase(
        GetWeatherUseCase(
            FakeSettingsRepository(RideSettings(isWeatherEnabled = isOn)),
            repository,
            source,
            FakeNetworkStatusSource(),
            clock,
        ),
        repository,
        clock,
    )

    private fun forecast(rainInHours: Int?) = WeatherForecast(
        home,
        clock.nowMs(),
        (0 until WeatherConfig.OUTLOOK_HOURS).map { hour ->
            val isRain = hour == rainInHours
            WeatherHour(
                startMs = clock.nowMs() + hour * HOUR_MS,
                endMs = clock.nowMs() + (hour + 1) * HOUR_MS,
                rainChancePct = if (isRain) 80 else 0,
                rainMm = if (isRain) 1.0 else 0.0,
                windMps = 2.0,
                gustMps = 4.0,
            )
        },
    )

    @Test
    fun `with time left it tells when to leave at the latest`() = runTest {
        assertEquals(
            RainAdvice.LeaveBy(rainAtMs = startMs + 2 * HOUR_MS, leaveByMs = startMs + HOUR_MS),
            getAdvice()(rideS = 3_600),
        )
    }

    @Test
    fun `a ride that no longer fits before the rain is too late`() = runTest {
        assertEquals(RainAdvice.TooLate(startMs + 2 * HOUR_MS), getAdvice()(rideS = 7_200))
    }

    @Test
    fun `rain in this hour is now`() = runTest {
        repository.stored = forecast(rainInHours = 0)

        assertEquals(RainAdvice.RainingNow, getAdvice()(rideS = 600))
    }

    @Test
    fun `a dry forecast, none at all, or switched off gives no advice`() = runTest {
        assertNull(getAdvice(isOn = false)(rideS = 600))
        repository.stored = forecast(rainInHours = null)
        assertNull(getAdvice()(rideS = 600))
        repository.stored = null
        assertNull(getAdvice()(rideS = 600))
        assertEquals(emptyList(), source.asked)
    }

    @Test
    fun `an old forecast is asked for again at the same place`() = runTest {
        clock.advanceBy(WeatherConfig.FRESH_MS)
        source.answer = forecast(rainInHours = null)

        assertNull(getAdvice()(rideS = 600))
        assertEquals(listOf(home), source.asked)
    }

    @Test
    fun `only a ride still to come counts`() {
        val plan = DailyPlan(1, LocalDate.EPOCH, TrainingDayType.TEMPO, 2_700, PlanReason.TEMPO_BUILD, 0)
        val review = TrainingDayReview(
            1,
            LocalDate.EPOCH,
            TrainingDayType.TEMPO,
            2_700,
            2_700,
            ComplianceStatus.ON_TARGET,
            ReviewInsight.ON_TARGET,
        )

        assertEquals(2_700, plannedRideS(plan, review = null))
        assertNull(plannedRideS(plan, review))
        assertNull(plannedRideS(plan.copy(dayType = TrainingDayType.REST, targetDurationS = 0), review = null))
        assertNull(plannedRideS(plan = null, review = null))
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
    }
}
