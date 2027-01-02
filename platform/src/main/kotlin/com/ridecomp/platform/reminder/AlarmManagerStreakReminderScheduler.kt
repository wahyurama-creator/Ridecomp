package com.ridecomp.platform.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.ridecomp.core.source.StreakReminderScheduler

/**
 * Alarm for the streak reminder (T39.12), a documented exception to BAT-05 (D-395). Inexact like the one of the
 * training reminder: Android may hold it back for up to an hour, and it needs no extra permission (D-165).
 */
class AlarmManagerStreakReminderScheduler(private val context: Context) : StreakReminderScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val notifier = StreakReminderNotifier(context)

    override fun schedule(atMs: Long) {
        alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, pendingIntent())
        notifier.cancel()
    }

    override fun cancel() {
        alarmManager?.cancel(pendingIntent())
        notifier.cancel()
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(ACTION_STREAK_REMINDER).setPackage(context.packageName),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        /** As in the `<intent-filter>` of `StreakReminderReceiver` (`:app`), which :platform cannot name (ARCH-02). */
        const val ACTION_STREAK_REMINDER = "com.ridecomp.action.STREAK_REMINDER"
        const val REQUEST_CODE = 3_002
    }
}
