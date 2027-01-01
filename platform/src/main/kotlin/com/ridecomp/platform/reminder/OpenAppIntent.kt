package com.ridecomp.platform.reminder

import android.app.PendingIntent
import android.content.Context

/** Opens the app's launcher activity; explicit and immutable (SEC-PLT-02). */
internal fun Context.openAppIntent(): PendingIntent? {
    val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
    return PendingIntent.getActivity(
        this,
        0,
        launch,
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
