package com.pulsemesh.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class GpsFix(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val hasRealFix: Boolean = false
) {
    fun formattedCoords(): String = if (!hasRealFix) {
        "Acquiring exact GPS..."
    } else {
        String.format(
            Locale.US,
            "%.5f° N, %.5f° E (±%dm)",
            latitude,
            longitude,
            accuracyMeters.toInt()
        )
    }
}

/**
 * Play Store-grade hybrid location tracker:
 * 1) Google FusedLocationProviderClient (PRIORITY_HIGH_ACCURACY: GPS + Wi-Fi + Sensors)
 * 2) Direct LocationManager.GPS_PROVIDER (100% offline / Flight Mode satellite fallback)
 * Never overwrites an accurate GPS fix with a coarse cell-tower location.
 */
class OfflineGpsTracker(context: Context) {
    private val appContext = context.applicationContext
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val fusedClient =
        runCatching { LocationServices.getFusedLocationProviderClient(appContext) }.getOrNull()

    private val _fix = MutableStateFlow(GpsFix())
    val fix: StateFlow<GpsFix> = _fix.asStateFlow()

    private var isListening = false

    private fun acceptLocation(location: Location) {
        val current = _fix.value
        // Reject coarse cell-tower fixes (> 300m) if we already have an accurate fix (< 60m)
        if (current.hasRealFix && current.accuracyMeters < 60f && location.accuracy > 300f) {
            return
        }
        _fix.value = GpsFix(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy,
            hasRealFix = true
        )
    }

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            acceptLocation(location)
        }

        @Deprecated("Required for API 27-28 compatibility")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    private val fusedCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { acceptLocation(it) }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (isListening) return
        var startedAny = false

        // 1. Fused High-Accuracy Location (fast indoor/outdoor lock)
        fusedClient?.let { client ->
            runCatching {
                client.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) acceptLocation(loc)
                }
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { loc ->
                        if (loc != null) acceptLocation(loc)
                    }
                val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                    .setMinUpdateIntervalMillis(1000L)
                    .setMinUpdateDistanceMeters(1f)
                    .build()
                client.requestLocationUpdates(req, fusedCallback, Looper.getMainLooper())
                startedAny = true
            }
        }

        // 2. Direct Satellite GPS_PROVIDER (Flight Mode / zero-network fallback)
        locationManager?.let { lm ->
            runCatching {
                val lastGps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                if (lastGps != null) acceptLocation(lastGps)
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        2000L,
                        1f,
                        gpsListener,
                        Looper.getMainLooper()
                    )
                    startedAny = true
                }
            }
        }

        isListening = startedAny
    }

    fun stop() {
        if (!isListening) return
        runCatching { fusedClient?.removeLocationUpdates(fusedCallback) }
        runCatching { locationManager?.removeUpdates(gpsListener) }
        isListening = false
    }
}
