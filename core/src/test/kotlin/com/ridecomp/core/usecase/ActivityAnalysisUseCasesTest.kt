package com.ridecomp.core.usecase

import com.ridecomp.core.config.ActivityConfig
import com.ridecomp.core.model.RideSample
import com.ridecomp.core.repository.NewActivity
import com.ridecomp.core.testing.FakeActivityRepository
import com.ridecomp.core.testing.FakeBestEffortRepository
import com.ridecomp.core.testing.FakeClock
import com.ridecomp.core.testing.FakeGuideRepository
import com.ridecomp.core.testing.FakeProfileRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** Numbers of the ride detail on a ride longer than its chart (T38.3d). */
class ActivityAnalysisUseCasesTest {
    private val repository = FakeActivityRepository()
    private val profiles = FakeProfileRepository()
    private val estimateFtp =
        EstimateFtpUseCase(profiles, FakeBestEffortRepository(repository), FakeGuideRepository(), FakeClock())

    private fun analysisUseCase() =
        LoadActivityAnalysisUseCase(LoadRideChartUseCase(repository), repository, profiles, estimateFtp, FakeClock())

    @Test
    fun `highest cadence and highest and lowest point come from single seconds, not from the averaged chart`() =
        runTest {
            val id = repository.create(NewActivity("u", "Ride", 0))
            repository.appendSamples(
                id,
                // Three seconds to a chart point, with one second of 118 rpm, 130 m and 90 m.
                List(3 * ActivityConfig.CHART_MAX_POINTS) { i ->
                    RideSample(
                        (i + 1) * 1_000L,
                        distanceM = i * 5.0,
                        cadenceRpm = if (i == 100) 118 else 85,
                        altitudeM = if (i == 200) {
                            130.0
                        } else if (i == 400) {
                            90.0
                        } else {
                            100.0
                        },
                    )
                },
            )

            val sections = analysisUseCase()(id, totals = null).sections.associateBy { it.kind }
            fun value(section: AnalysisSectionKind, stat: AnalysisStatKind) =
                sections.getValue(section).stats.first { it.kind == stat }.value

            assertEquals(118.0, value(AnalysisSectionKind.CADENCE, AnalysisStatKind.MAX))
            assertEquals(130.0, value(AnalysisSectionKind.ELEVATION, AnalysisStatKind.MAX))
            assertEquals(90.0, value(AnalysisSectionKind.ELEVATION, AnalysisStatKind.MIN))
        }

    @Test
    fun `an impossible cadence stored by an older version is not the highest`() = runTest {
        val id = repository.create(NewActivity("u", "Ride", 0))
        repository.appendSamples(
            id,
            List(100) { i ->
                RideSample((i + 1) * 1_000L, distanceM = i * 5.0, cadenceRpm = mapOf(50 to 260, 60 to 97)[i] ?: 85)
            },
        )

        val cadence = analysisUseCase()(id, totals = null).sections.first { it.kind == AnalysisSectionKind.CADENCE }

        assertEquals(97.0, cadence.stats.first { it.kind == AnalysisStatKind.MAX }.value)
    }
}
