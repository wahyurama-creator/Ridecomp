package com.ridecomp.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ridecomp.core.usecase.HandleStreakAlarmUseCase
import com.ridecomp.platform.reminder.StreakReminderNotifier
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** The Saturday of the streak reminder (T39.12): tells the rider if the week is still empty. */
class StreakReminderReceiver :
    BroadcastReceiver(),
    KoinComponent {
    private val handleAlarm: HandleStreakAlarmUseCase by inject()

    override fun onReceive(context: Context, intent: Intent) {
        doWork(TAG) {
            handleAlarm()?.let { StreakReminderNotifier(context.applicationContext).show(it) }
        }
    }

    private companion object {
        const val TAG = "StreakReminderReceiver"
    }
}
