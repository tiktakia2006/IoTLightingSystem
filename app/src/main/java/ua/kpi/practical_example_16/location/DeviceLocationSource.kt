package ua.kpi.practical_example_16.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import ua.kpi.stations.model.GeoPoint

fun Location.toUserLocation(): UserLocation = UserLocation(
    point = GeoPoint(latitude, longitude),
    accuracyM = if (hasAccuracy()) accuracy else null,
    speedMps = if (hasSpeed()) speed else null,
    timestamp = time,
    simulated = false
)

object DeviceLocationSources {
    fun create(context: Context): LocationSource {
        val app = context.applicationContext
        val available = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(app)
        return if (available == ConnectionResult.SUCCESS) FusedLocationSource(app) else PlatformLocationSource(app)
    }
}

@SuppressLint("MissingPermission")
class FusedLocationSource(context: Context) : LocationSource {
    private val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)

    override val title: String = "GPS (Google Play Services)"

    override fun updates(intervalMs: Long): Flow<UserLocation> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { trySend(it.toUserLocation()) }
            }
        }
        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                .addOnFailureListener { error -> close(error) }
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }
        awaitClose { runCatching { client.removeLocationUpdates(callback) } }
    }

    override suspend fun lastKnown(): UserLocation? = suspendCancellableCoroutine { continuation ->
        try {
            client.lastLocation
                .addOnSuccessListener { location ->
                    if (continuation.isActive) continuation.resume(location?.toUserLocation())
                }
                .addOnFailureListener {
                    if (continuation.isActive) continuation.resume(null)
                }
                .addOnCanceledListener {
                    if (continuation.isActive) continuation.resume(null)
                }
        } catch (e: SecurityException) {
            if (continuation.isActive) continuation.resume(null)
        }
    }
}

@SuppressLint("MissingPermission")
class PlatformLocationSource(context: Context) : LocationSource {
    private val manager = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    override val title: String = "GPS (LocationManager)"

    override fun updates(intervalMs: Long): Flow<UserLocation> = callbackFlow {
        val providers = try {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { manager.isProviderEnabled(it) }
        } catch (e: SecurityException) {
            close(e)
            return@callbackFlow
        }
        if (providers.isEmpty()) {
            close(IllegalStateException("Служби геолокації вимкнено"))
            return@callbackFlow
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location.toUserLocation())
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit
        }
        try {
            providers.forEach { manager.requestLocationUpdates(it, intervalMs, 0f, listener, Looper.getMainLooper()) }
        } catch (e: SecurityException) {
            runCatching { manager.removeUpdates(listener) }
            close(e)
            return@callbackFlow
        } catch (e: IllegalArgumentException) {
            runCatching { manager.removeUpdates(listener) }
            close(e)
            return@callbackFlow
        }
        awaitClose { runCatching { manager.removeUpdates(listener) } }
    }

    override suspend fun lastKnown(): UserLocation? = try {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { manager.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
            ?.toUserLocation()
    } catch (e: SecurityException) {
        null
    }
}
