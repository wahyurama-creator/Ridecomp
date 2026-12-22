package com.ridecomp.platform.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ridecomp.core.model.ComponentType
import com.ridecomp.core.model.ComponentWear
import com.ridecomp.core.repository.ActivityRepository
import com.ridecomp.core.usecase.FindDueComponentsUseCase
import com.ridecomp.core.usecase.MarkComponentsNotifiedUseCase
import com.ridecomp.platform.R

/**
 * One-off notification for parts that just crossed their service limit (T22.2), separate from the
 * silent `ride_recording` channel so it can alert normally. Shown once per crossing: the caller only
 * passes parts not yet notified, and marks them notified once [show] reports it actually posted.
 */
class ComponentServiceNotifier(private val context: Context) {
    private val manager: NotificationManager? = context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_component_service),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_component_service_description)
        }
        manager?.createNotificationChannel(channel)
    }

    /** Posts one notification per [bikeId], so two bikes due at once don't replace each other. */
    fun show(bikeId: Long, due: List<ComponentWear>): Boolean {
        if (due.isEmpty() || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        createChannel()
        manager?.notify(NOTIFICATION_ID_BASE + (bikeId % ID_SPACE).toInt(), build(due))
        return true
    }

    private fun build(due: List<ComponentWear>): Notification = NotificationCompat
        .Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_ride)
        .setContentTitle(context.getString(R.string.notification_title_component_service))
        .setContentText(
            context.getString(
                R.string.notification_body_component_service,
                due.joinToString { displayName(it) },
            ),
        )
        .setAutoCancel(true)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setContentIntent(openAppIntent())
        .build()

    /** Rider's own part name, else the type's generic label. */
    private fun displayName(wear: ComponentWear): String {
        val name = wear.component.name
        if (name.isNotBlank()) return name
        return context.getString(
            when (wear.component.type) {
                ComponentType.CHAIN -> R.string.component_type_chain
                ComponentType.TIRES -> R.string.component_type_tires
                ComponentType.BRAKE_PADS -> R.string.component_type_brake_pads
                ComponentType.CASSETTE -> R.string.component_type_cassette
                ComponentType.SERVICE -> R.string.component_type_service
                ComponentType.OTHER -> R.string.component_type_other
            },
        )
    }

    /** Opens the app's launcher activity; explicit and immutable (SEC-PLT-02). */
    private fun openAppIntent(): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val CHANNEL_ID = "component_service"
        const val NOTIFICATION_ID_BASE = 2_002
        const val ID_SPACE = 1_000
    }
}

/**
 * After a ride is saved, shows [ComponentServiceNotifier] for its bike's parts that just crossed their
 * service limit (T22.2). Kept out of `RecordingService` (KT-05). Parts are marked notified only once the
 * notification actually posted (e.g. not when the permission is off), so a missed one retries next ride.
 */
class ComponentServiceCheck(
    private val context: Context,
    private val activityRepository: ActivityRepository,
    private val findDue: FindDueComponentsUseCase,
    private val markNotified: MarkComponentsNotifiedUseCase,
) {
    suspend operator fun invoke(activityId: Long) {
        val bikeId = activityRepository.get(activityId)?.bikeId ?: return
        val due = findDue(bikeId)
        if (ComponentServiceNotifier(context).show(bikeId, due)) {
            markNotified(due.map { it.component.id })
        }
    }
}
