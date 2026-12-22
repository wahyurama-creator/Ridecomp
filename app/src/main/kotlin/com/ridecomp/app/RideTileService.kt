package com.ridecomp.app

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ridecomp.app.widget.WidgetConfig
import com.ridecomp.platform.R as PlatformR

/**
 * Quick Settings tile "Mulai ride" (T21.4, D-187): opens the pre-ride check, the same screen the
 * widget's "Mulai ride" button opens (T9.2). Does not start recording by itself (permissions/consent
 * stay in the app).
 */
class RideTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = getString(R.string.tile_start_ride_label)
            icon = Icon.createWithResource(this@RideTileService, PlatformR.drawable.ic_notification_ride)
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java)
            .setAction(WidgetConfig.ACTION_START_RIDE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                android.app.PendingIntent.getActivity(
                    this,
                    WidgetConfig.REQUEST_START,
                    intent,
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        } else {
            // Below API 34 only this overload exists; StartActivityAndCollapseDeprecated fires anyway.
            @Suppress("DEPRECATION")
            @SuppressLint("StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
