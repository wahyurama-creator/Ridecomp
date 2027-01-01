package com.ridecomp.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ridecomp.core.usecase.RearmStreakReminderUseCase
import com.ridecomp.core.usecase.RearmTrainingReminderUseCase
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Android forgets alarms at a restart: sets those of the reminders again (T39.12, D-395). Nothing else runs then. */
class BootReceiver :
    BroadcastReceiver(),
    KoinComponent {
    private val rearmTraining: RearmTrainingReminderUseCase by inject()
    private val rearmStreak: RearmStreakReminderUseCase by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        doWork(TAG) {
            rearmTraining()
            rearmStreak()
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
