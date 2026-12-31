package com.ridecomp.platform.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import com.ridecomp.core.engine.geo.Geoid
import com.ridecomp.core.model.LocationFix
import com.ridecomp.core.source.Clock
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.LocationSource
import com.ridecomp.core.source.Logger
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * GPS fixes straight from [LocationManager.GPS_PROVIDER] (no Google Play Services needed,
 * 03-ARCHITECTURE §5). Updates run only while the flow is collected and are removed in `awaitClose`
 * (CO-04, BAT-01, resource table 09 §1). The callback only forwards data (CONC-02).
 *
 * Fix time is derived from the monotonic fix age rather than the GPS clock, which is wrong on some phones. Heights are
 * above the sea, with [openGeoid] (T38.3c); GPS itself measures from an ellipsoid tens of meters away from it.
 */
class AndroidLocationSource(
    private val context: Context,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
    private val logger: Logger,
    private val openGeoid: () -> InputStream,
) : LocationSource {
    private val locationManager: LocationManager? = context.getSystemService(LocationManager::class.java)

    /** Read once per process; null when it is damaged: a ride does not stop for a height. */
    private val geoid: Geoid? by lazy {
        try {
            Geoid(openGeoid().use { it.readBytes() })
        } catch (error: IOException) {
            logger.warn(TAG, error) { "Geoid missing" }
            null
        } catch (error: IllegalArgumentException) {
            logger.warn(TAG, error) { "Geoid damaged" }
            null
        }
    }

    override fun isPermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun isGpsEnabled(): Boolean = locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true

    // Permission is checked with isPermissionGranted() at the start of the flow (STB-04); lint cannot see it.
    @SuppressLint("MissingPermission")
    override fun fixes(intervalMs: Long): Flow<LocationFix> = callbackFlow {
        val manager = requireNotNull(locationManager) { "No LocationManager on this device" }
        // STB-04: permission is checked every time; a revoked permission closes the flow with an error
        // that the service handles (retry + warning), never a crash.
        if (!isPermissionGranted()) throw SecurityException("Location permission not granted")
        // Compat: before Android 11 the plain listener has no default methods and crashes when GPS is switched off.
        val geoid = withContext(dispatchers.io) { geoid }
        val listener = LocationListenerCompat { location -> trySend(location.toFix(geoid)) }
        manager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            intervalMs,
            MIN_DISTANCE_M,
            listener,
            Looper.getMainLooper(),
        )
        awaitClose { manager.removeUpdates(listener) }
    }

    private fun Location.toFix(geoid: Geoid?): LocationFix {
        val ageMs = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / NANOS_PER_MS
        return LocationFix(
            timeMs = clock.nowMs() - ageMs.coerceAtLeast(0),
            latDeg = latitude,
            lonDeg = longitude,
            altitudeM = if (hasAltitude()) altitude - (geoid?.heightM(latitude, longitude) ?: 0.0) else null,
            accuracyM = if (hasAccuracy()) accuracy.toDouble() else null,
            speedMps = if (hasSpeed()) speed.toDouble() else null,
        )
    }

    companion object {
        const val GEOID_ASSET = "elevation/geoid.bin"
        private const val TAG = "LocationSource"

        /** Every fix is wanted; filtering happens in the domain (GpsFilter). */
        private const val MIN_DISTANCE_M = 0f
        private const val NANOS_PER_MS = 1_000_000L
    }
}
