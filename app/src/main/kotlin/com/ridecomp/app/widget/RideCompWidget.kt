package com.ridecomp.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.widget.RemoteViews
import com.ridecomp.core.config.Units
import com.ridecomp.core.model.RideStatus
import com.ridecomp.core.model.UnitSystem
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.usecase.LoadWidgetSummaryUseCase
import com.ridecomp.core.usecase.WidgetState
import com.ridecomp.core.usecase.widgetState
import com.ridecomp.core.util.UnitFormatter
import com.ridecomp.core.util.runCatchingCancellable
import com.ridecomp.platform.locale.AppLocale
import com.ridecomp.platform.service.RideStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Home screen widget (T9.2, D-96; its situations in three sizes, T33.6). Updated by the system every 30 min,
 * by the recording service at most once a minute while riding (BAT-03) and when the ride changes state, and when
 * the app goes to the background. No data leaves the phone.
 */
class RideCompWidget :
    AppWidgetProvider(),
    KoinComponent {
    private val loadSummary: LoadWidgetSummaryUseCase by inject()
    private val rideState: RideStateHolder by inject()
    private val dispatchers: DispatcherProvider by inject()
    private val logger: Logger by inject()

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(dispatchers.io).launch {
            try {
                val live = rideState.liveRide.value
                // Without the summary (database busy, timeout) the widget still shows the start button.
                val summary = withTimeoutOrNull(WidgetConfig.LOAD_TIMEOUT_MS) {
                    runCatchingCancellable { loadSummary(live, rideState.activeActivityId.value) }
                        .onFailure { logger.warn(TAG, it) { "Widget summary unavailable" } }
                        .getOrNull()
                }
                val state = widgetState(live, summary)
                val formatter = UnitFormatter(summary?.unitSystem ?: UnitSystem.METRIC)
                val corner = summary?.streak.takeUnless { state is WidgetState.Streak }
                val draw = { size: WidgetSize ->
                    WidgetRenderer(AppLocale.wrap(context), formatter, size, corner).render(state)
                }
                appWidgetIds.forEach { manager.updateAppWidget(it, views(manager, it, draw)) }
                if (live.status == RideStatus.RECORDING) checkAgainLater(context, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    /** Before Android 12 the widget is drawn for one size only, so a resize needs a new drawing. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) onUpdate(context, manager, intArrayOf(id))
    }

    private fun views(manager: AppWidgetManager, id: Int, draw: (WidgetSize) -> RemoteViews): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return RemoteViews(
                WidgetSize.entries.associate { SizeF(it.minWidthDp.toFloat(), it.minHeightDp.toFloat()) to draw(it) },
            )
        }
        // shortcut: the size in portrait; a launcher that turns sideways shows the same drawing.
        val options = manager.getAppWidgetOptions(id)
        return draw(
            WidgetSize.of(
                widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
                heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            ),
        )
    }

    /**
     * The clock on the widget runs in the launcher, also after the phone kills the app. Every update moves this alarm
     * on; if none comes any more, it draws the widget again and the clock goes. It never wakes the phone.
     */
    private fun checkAgainLater(context: Context, ids: IntArray) {
        context.getSystemService(AlarmManager::class.java).set(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + WidgetConfig.CHECK_AFTER_MS,
            PendingIntent.getBroadcast(
                context,
                WidgetConfig.REQUEST_CHECK,
                updateIntent(context, ids),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
    }

    companion object {
        private const val TAG = "RideCompWidget"

        /** Asks every placed widget to update (no-op without widgets). */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, RideCompWidget::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(updateIntent(context, ids))
        }

        private fun updateIntent(context: Context, ids: IntArray) = Intent(context, RideCompWidget::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
    }
}

/** Widget constants (T9.2). */
object WidgetConfig {
    /** What the widget opens; MainActivity shows the pre-ride check, the running ride or the plans. */
    const val ACTION_START_RIDE = "com.ridecomp.app.action.START_RIDE"
    const val ACTION_OPEN_RIDE = "com.ridecomp.app.action.OPEN_RIDE"
    const val ACTION_OPEN_TRAINING = "com.ridecomp.app.action.OPEN_TRAINING"
    const val REQUEST_OPEN = 2
    const val REQUEST_CHECK = 3

    /** A widget update must finish well within the broadcast limit. */
    const val LOAD_TIMEOUT_MS = 5_000L

    /** Longer than the time between two updates of a running ride. */
    const val CHECK_AFTER_MS = 3 * Units.MS_PER_MINUTE
}
