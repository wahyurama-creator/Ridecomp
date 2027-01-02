package com.ridecomp.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ridecomp.core.config.AdaptiveGpsConfig
import com.ridecomp.core.config.AutoDimConfig
import com.ridecomp.core.config.AutoPauseConfig
import com.ridecomp.core.config.LapConfig
import com.ridecomp.core.config.ReminderConfig
import com.ridecomp.core.config.Units
import com.ridecomp.core.engine.voice.VoiceSettings
import com.ridecomp.core.model.RideSettings
import com.ridecomp.core.model.ScreenMode
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.feature.settings.R
import com.ridecomp.feature.settings.viewmodel.RideSettingsUiEvent
import com.ridecomp.feature.settings.viewmodel.RideSettingsViewModel
import com.ridecomp.ui.component.Choice
import com.ridecomp.ui.component.ChoiceRow
import com.ridecomp.ui.component.ListCard
import com.ridecomp.ui.component.ScreenScaffold
import com.ridecomp.ui.component.SectionHeader
import com.ridecomp.ui.component.SwitchRow
import com.ridecomp.ui.preview.RideCompPreview
import com.ridecomp.ui.preview.ThemePreviews
import com.ridecomp.ui.theme.RideCompDimens
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.compose.koinViewModel

@Composable
fun RideSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RideSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RideSettingsScreen(settings = state, onEvent = viewModel::onEvent, onBack = onBack, modifier = modifier)
}

/** Auto pause, auto lap, reminders, voice, screen mode, battery saver and units (02-DESIGN §3.10, T36.3). */
@Composable
fun RideSettingsScreen(
    settings: RideSettings,
    onEvent: (RideSettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    ScreenScaffold(
        modifier = modifier,
        title = stringResource(R.string.ride_settings_title),
        onBack = onBack,
        backLabel = stringResource(R.string.onboarding_back_label),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    start = RideCompDimens.screenPaddingHorizontal,
                    end = RideCompDimens.screenPaddingHorizontal,
                    bottom = RideCompDimens.screenPaddingBottom,
                ),
            verticalArrangement = Arrangement.spacedBy(RideCompDimens.blockGap),
        ) {
            SettingsSection(stringResource(R.string.ride_settings_section_recording)) { Recording(settings, onEvent) }
            SettingsSection(stringResource(R.string.ride_settings_section_reminders)) { Reminders(settings, onEvent) }
            SettingsSection(stringResource(R.string.ride_settings_section_voice)) { VoiceChoices(settings, onEvent) }
            SettingsSection(stringResource(R.string.ride_settings_section_screen_battery)) {
                ScreenAndBattery(settings, onEvent)
                UnitsAndWidget(settings, onEvent)
            }
        }
    }
}

/** One grouped, titled card of settings rows — visual grouping only, no state of its own. */
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionHeader(text = title, horizontalPadding = RideCompDimens.none)
        ListCard(content = content)
    }
}

@Composable
private fun Recording(settings: RideSettings, onEvent: (RideSettingsUiEvent) -> Unit) {
    SwitchRow(
        label = stringResource(R.string.ride_settings_auto_pause),
        description = stringResource(R.string.ride_settings_auto_pause_description),
        isChecked = settings.isAutoPauseEnabled,
        onCheckedChange = { onEvent(RideSettingsUiEvent.AutoPauseEnabled(it)) },
        hasDivider = true,
    )
    if (settings.isAutoPauseEnabled) {
        ChoiceRow(
            title = stringResource(R.string.ride_settings_auto_pause_delay),
            choices = AutoPauseConfig.DELAY_CHOICES_S.map {
                Choice(it, stringResource(R.string.ride_settings_seconds, it))
            }.toImmutableList(),
            selected = settings.autoPauseDelayS,
            onSelect = { onEvent(RideSettingsUiEvent.AutoPauseDelay(it)) },
        )
    }
    ChoiceRow(
        title = stringResource(R.string.ride_settings_auto_lap),
        choices = offOr(
            LapConfig.AUTO_LAP_CHOICES_M.map {
                Choice<Double?>(it, stringResource(R.string.ride_settings_km, (it / Units.METERS_PER_KM).toInt()))
            },
        ),
        selected = settings.autoLapM,
        onSelect = { onEvent(RideSettingsUiEvent.AutoLap(it)) },
        hasDivider = false,
    )
}

@Composable
private fun Reminders(settings: RideSettings, onEvent: (RideSettingsUiEvent) -> Unit) {
    ChoiceRow(
        title = stringResource(R.string.ride_settings_drink),
        choices = intervalChoices(RideSettingsUiEvent::DrinkInterval, RideSettingsUiEvent::DrinkIntervalKm),
        selected = settings.drinkIntervalKm?.let { RideSettingsUiEvent.DrinkIntervalKm(it) }
            ?: RideSettingsUiEvent.DrinkInterval(settings.drinkIntervalMin),
        onSelect = onEvent,
        description = stringResource(R.string.ride_settings_reminder_interval),
    )
    ChoiceRow(
        title = stringResource(R.string.ride_settings_eat),
        choices = intervalChoices(RideSettingsUiEvent::EatInterval, RideSettingsUiEvent::EatIntervalKm),
        selected = settings.eatIntervalKm?.let { RideSettingsUiEvent.EatIntervalKm(it) }
            ?: RideSettingsUiEvent.EatInterval(settings.eatIntervalMin),
        onSelect = onEvent,
        description = stringResource(R.string.ride_settings_reminder_interval),
    )
    SwitchRow(
        label = stringResource(R.string.ride_settings_light_reminder),
        description = stringResource(R.string.ride_settings_light_reminder_description),
        isChecked = settings.isLightReminderEnabled,
        onCheckedChange = { onEvent(RideSettingsUiEvent.LightReminderEnabled(it)) },
        hasDivider = true,
    )
    if (settings.isLightReminderEnabled) {
        ChoiceRow(
            title = stringResource(R.string.ride_settings_light_reminder_minutes),
            choices = ReminderConfig.LIGHT_MINUTES_CHOICES.map {
                Choice(it, stringResource(R.string.ride_settings_minutes, it))
            }.toImmutableList(),
            selected = settings.lightReminderMinutesBefore,
            onSelect = { onEvent(RideSettingsUiEvent.LightReminderMinutes(it)) },
        )
    }
    SwitchRow(
        label = stringResource(R.string.ride_settings_weather),
        description = stringResource(R.string.ride_settings_weather_description),
        isChecked = settings.isWeatherEnabled,
        onCheckedChange = { onEvent(RideSettingsUiEvent.WeatherEnabled(it)) },
    )
}

/** Off, then every N minutes, then every N km (T21.1). One list: choosing one basis clears the other. */
@Composable
private fun intervalChoices(
    byMinutes: (Int?) -> RideSettingsUiEvent,
    byKm: (Double?) -> RideSettingsUiEvent,
): ImmutableList<Choice<RideSettingsUiEvent>> = buildList {
    add(Choice(byMinutes(null), stringResource(R.string.ride_settings_off)))
    ReminderConfig.INTERVAL_CHOICES_MIN.forEach {
        add(Choice(byMinutes(it), stringResource(R.string.ride_settings_minutes, it)))
    }
    ReminderConfig.INTERVAL_CHOICES_KM.forEach {
        add(Choice(byKm(it), stringResource(R.string.ride_settings_km, it.toInt())))
    }
}.toImmutableList()

/** Voice announcements (T7.1): every N km (or mi), laps; reminders are spoken too when on. */
@Composable
private fun VoiceChoices(settings: RideSettings, onEvent: (RideSettingsUiEvent) -> Unit) {
    val unitRes = if (settings.unitSystem == UnitSystem.METRIC) R.string.ride_settings_km else R.string.ride_settings_mi
    ChoiceRow(
        title = stringResource(R.string.ride_settings_voice),
        choices = offOr(VoiceSettings.EVERY_CHOICES.map { Choice<Int?>(it, stringResource(unitRes, it)) }),
        selected = settings.voice.everyUnits,
        onSelect = { onEvent(RideSettingsUiEvent.VoiceEvery(it)) },
        hasDivider = settings.voice.isEnabled,
        description = stringResource(R.string.ride_settings_voice_description),
    )
    if (settings.voice.isEnabled) {
        SwitchRow(
            label = stringResource(R.string.ride_settings_voice_laps),
            isChecked = settings.voice.isLapEnabled,
            onCheckedChange = { onEvent(RideSettingsUiEvent.VoiceLaps(it)) },
        )
    }
}

@Composable
private fun ScreenAndBattery(settings: RideSettings, onEvent: (RideSettingsUiEvent) -> Unit) {
    ChoiceRow(
        title = stringResource(R.string.ride_settings_screen),
        choices = listOf(
            Choice(ScreenMode.ALWAYS_ON, stringResource(R.string.ride_settings_screen_always_on)),
            Choice(ScreenMode.AUTO_DIM, stringResource(R.string.ride_settings_screen_auto_dim)),
            Choice(ScreenMode.OFF, stringResource(R.string.ride_settings_screen_off)),
        ).toImmutableList(),
        selected = settings.screenMode,
        onSelect = { onEvent(RideSettingsUiEvent.Screen(it)) },
    )
    if (settings.screenMode == ScreenMode.AUTO_DIM) {
        ChoiceRow(
            title = stringResource(R.string.ride_settings_dim_delay),
            choices = AutoDimConfig.DELAY_CHOICES_S.map {
                Choice(it, stringResource(R.string.ride_settings_seconds, it))
            }.toImmutableList(),
            selected = settings.autoDimDelayS,
            onSelect = { onEvent(RideSettingsUiEvent.AutoDimDelay(it)) },
            description = stringResource(R.string.ride_settings_dim_delay_description),
        )
    }
    SwitchRow(
        label = stringResource(R.string.ride_settings_battery_saver),
        description = stringResource(R.string.ride_settings_battery_saver_description),
        isChecked = settings.isBatterySaverEnabled,
        onCheckedChange = { onEvent(RideSettingsUiEvent.BatterySaver(it)) },
        hasDivider = true,
    )
    ChoiceRow(
        title = stringResource(R.string.ride_settings_long_ride),
        choices = offOr(
            AdaptiveGpsConfig.TARGET_HOURS.map { Choice(it, stringResource(R.string.ride_settings_hours, it)) },
        ),
        selected = settings.longRideHours,
        onSelect = { onEvent(RideSettingsUiEvent.LongRide(it)) },
        description = stringResource(R.string.ride_settings_long_ride_description),
    )
    SwitchRow(
        label = stringResource(R.string.ride_settings_volume_buttons),
        description = stringResource(R.string.ride_settings_volume_buttons_description),
        isChecked = settings.isVolumeButtonsEnabled,
        onCheckedChange = { onEvent(RideSettingsUiEvent.VolumeButtons(it)) },
        hasDivider = true,
    )
}

@Composable
private fun UnitsAndWidget(settings: RideSettings, onEvent: (RideSettingsUiEvent) -> Unit) {
    ChoiceRow(
        title = stringResource(R.string.ride_settings_units),
        choices = listOf(
            Choice(UnitSystem.METRIC, stringResource(R.string.ride_settings_metric)),
            Choice(UnitSystem.IMPERIAL, stringResource(R.string.ride_settings_imperial)),
        ).toImmutableList(),
        selected = settings.unitSystem,
        onSelect = { onEvent(RideSettingsUiEvent.Units(it)) },
    )
    SwitchRow(
        label = stringResource(R.string.ride_settings_widget_line),
        description = stringResource(R.string.ride_settings_widget_line_description),
        isChecked = settings.isWidgetLineEnabled,
        onCheckedChange = { onEvent(RideSettingsUiEvent.WidgetLine(it)) },
    )
}

/** Prepends an "Off" choice (value null) to optional settings. */
@Composable
private fun <T> offOr(choices: List<Choice<T?>>): ImmutableList<Choice<T?>> =
    (listOf(Choice<T?>(null, stringResource(R.string.ride_settings_off))) + choices).toImmutableList()

@ThemePreviews
@Composable
private fun RideSettingsScreenPreview() {
    RideCompPreview { RideSettingsScreen(settings = RideSettings(), onEvent = {}) }
}
