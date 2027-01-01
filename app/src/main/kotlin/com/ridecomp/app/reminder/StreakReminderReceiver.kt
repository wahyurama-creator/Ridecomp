package com.ridecomp.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ridecomp.core.usecase.GetStreakReminderUseCase
import com.ridecomp.core.usecase.RearmStreakReminderUseCase
import com.ridecomp.platform.reminder.StreakReminderNotifier
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** The Saturday of the streak reminder (T39.12): sets the next alarm, then tells the rider if the week is empty. */
class StreakReminderReceiver :
    BroadcastReceiver(),
    KoinComponent {
    private val rearm: RearmStreakReminderUseCase by inject()
    private val content: GetStreakReminderUseCase by inject()

    override fun onReceive(context: Context, intent: Intent) {
        doWork(TAG) {
            rearm()
            content()?.let { StreakReminderNotifier(context.applicationContext).show(it) }
        }
    }

    private companion object {
        const val TAG = "StreakReminderReceiver"
    }
}
