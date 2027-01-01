package com.ridecomp.platform.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.ridecomp.core.engine.badges.StreakReminder
import com.ridecomp.platform.R
import java.time.format.TextStyle
import java.util.concurrent.TimeUnit

/** The streak reminder (T39.12), in its own channel so it can be switched off in the phone's settings too. */
class StreakReminderNotifier(private val context: Context) {
    private val manager: NotificationManager? = context.getSystemService(NotificationManager::class.java)

    fun show(reminder: StreakReminder) {
        createChannel()
        val text = text(reminder)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_streak)
            .setContentTitle(title(reminder))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setTimeoutAfter(SHOWN_FOR_MS)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(context.openAppIntent())
            .build()
        manager?.notify(NOTIFICATION_ID, notification)
    }

    fun cancel() {
        manager?.cancel(NOTIFICATION_ID)
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_streak_reminder),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_streak_reminder_description)
        }
        manager?.createNotificationChannel(channel)
    }

    private fun title(reminder: StreakReminder): String = if (reminder.monthOff == null) {
        context.getString(R.string.notification_title_streak_ending, reminder.weeks)
    } else {
        context.getString(R.string.notification_title_streak_waiting)
    }

    private fun text(reminder: StreakReminder): String {
        val month = reminder.monthOff?.month ?: return context.getString(R.string.notification_body_streak_ending)
        return context.getString(
            R.string.notification_body_streak_waiting,
            reminder.weeks,
            month.getDisplayName(TextStyle.FULL_STANDALONE, context.resources.configuration.locales[0]),
            reminder.weeks + 1,
        )
    }

    private companion object {
        const val CHANNEL_ID = "streak_reminder"
        const val NOTIFICATION_ID = 2_000

        /** From Saturday at four until Sunday night; on Monday it would speak of the wrong week. */
        val SHOWN_FOR_MS = TimeUnit.HOURS.toMillis(31)
    }
}
