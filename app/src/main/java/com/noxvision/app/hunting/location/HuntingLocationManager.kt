package com.noxvision.app.hunting.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class HuntingLocationManager(private val context: Context) {
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private val legacyLocationManager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Fine or coarse location; approximate is enough for sun times. */
    fun hasApproximateLocationPermission(): Boolean =
        hasLocationPermission() || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * A fresh approximate position (network/cell based, low power), falling back to the last
     * known one. Works with coarse permission only.
     */
    @android.annotation.SuppressLint("MissingPermission")
    suspend fun getApproximateLocation(): Location? {
        if (!hasApproximateLocationPermission()) return null
        return suspendCancellableCoroutine { continuation ->
            fun finish(location: Location?) {
                if (continuation.isActive) continuation.resume(location)
            }
            try {
                fusedLocationClient
                    .getCurrentLocation(com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { location ->
                        if (location != null) {
                            finish(location)
                        } else {
                            fusedLocationClient.lastLocation
                                .addOnSuccessListener { finish(it) }
                                .addOnFailureListener { finish(null) }
                        }
                    }
                    .addOnFailureListener { finish(null) }
            } catch (_: SecurityException) {
                finish(null)
            }
        }
    }

    suspend fun getCurrentLocation(): Location? {
        if (!hasLocationPermission()) return null

        return suspendCancellableCoroutine { continuation ->
            try {
                fusedLocationClient.lastLocation
                    .addOnSuccessListener { location ->
                        continuation.resume(location)
                    }
                    .addOnFailureListener {
                        // Fallback to legacy location manager
                        val legacyLocation = getLegacyLastKnownLocation()
                        continuation.resume(legacyLocation)
                    }
            } catch (_: SecurityException) {
                continuation.resume(null)
            }
        }
    }

    private fun getLegacyLastKnownLocation(): Location? {
        if (!hasLocationPermission()) return null

        return try {
            legacyLocationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: legacyLocationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        } catch (_: SecurityException) {
            null
        }
    }

    fun getLocationUpdates(intervalMs: Long = 5000): Flow<Location> = callbackFlow {
        if (!hasLocationPermission()) {
            close()
            return@callbackFlow
        }

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                callback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }

        awaitClose {
            fusedLocationClient.removeLocationUpdates(callback)
        }
    }

    companion object {
        fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earthRadius = 6371000.0 // meters

            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)

            val a = sin(dLat / 2) * sin(dLat / 2) +
                    cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                    sin(dLon / 2) * sin(dLon / 2)

            val c = 2 * atan2(sqrt(a), sqrt(1 - a))

            return earthRadius * c
        }

        fun calculateBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
            val dLon = Math.toRadians(lon2 - lon1)
            val lat1Rad = Math.toRadians(lat1)
            val lat2Rad = Math.toRadians(lat2)

            val y = sin(dLon) * cos(lat2Rad)
            val x = cos(lat1Rad) * sin(lat2Rad) - sin(lat1Rad) * cos(lat2Rad) * cos(dLon)

            var bearing = Math.toDegrees(atan2(y, x))
            bearing = (bearing + 360) % 360

            return bearing.toFloat()
        }

        fun formatDistance(distanceMeters: Double): String {
            return when {
                distanceMeters < 1000 -> "${distanceMeters.toInt()} m"
                else -> String.format(Locale.US, "%.1f km", distanceMeters / 1000)
            }
        }

        fun formatCoordinates(latitude: Double, longitude: Double): String {
            val latDirection = if (latitude >= 0) "N" else "S"
            val lonDirection = if (longitude >= 0) "E" else "W"

            return String.format(
                Locale.US,
                "%.6f%s, %.6f%s",
                kotlin.math.abs(latitude), latDirection,
                kotlin.math.abs(longitude), lonDirection
            )
        }
    }
}
