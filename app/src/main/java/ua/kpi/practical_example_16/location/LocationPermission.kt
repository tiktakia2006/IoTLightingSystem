package ua.kpi.practical_example_16.location

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

enum class LocationAccess(val title: String) {
    NOT_REQUESTED("Доступ до геолокації ще не надано"),
    PRECISE("Точна геолокація дозволена"),
    APPROXIMATE("Дозволено лише приблизну геолокацію"),
    DENIED("Доступ до геолокації відхилено"),
    DENIED_PERMANENTLY("Доступ заблоковано в налаштуваннях")
}

class LocationPermissionState(
    val access: LocationAccess,
    val servicesEnabled: Boolean,
    val request: () -> Unit,
    val openAppSettings: () -> Unit,
    val openLocationSettings: () -> Unit
) {
    val granted: Boolean
        get() = access == LocationAccess.PRECISE || access == LocationAccess.APPROXIMATE

    val canTrack: Boolean
        get() = granted && servicesEnabled
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun isGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun readAccess(context: Context, requested: Boolean): LocationAccess {
    val fine = isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    if (fine) return LocationAccess.PRECISE
    if (coarse) return LocationAccess.APPROXIMATE
    if (!requested) return LocationAccess.NOT_REQUESTED
    val activity = context.findActivity()
    val canAskAgain = activity != null && (
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    return if (canAskAgain) LocationAccess.DENIED else LocationAccess.DENIED_PERMANENTLY
}

private fun readServices(context: Context): Boolean {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return LocationManagerCompat.isLocationEnabled(manager)
}

@Composable
fun rememberLocationPermission(): LocationPermissionState {
    val context = LocalContext.current
    var requested by rememberSaveable { mutableStateOf(false) }
    var access by remember { mutableStateOf(readAccess(context, requested = false)) }
    var servicesEnabled by remember { mutableStateOf(readServices(context)) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        requested = true
        access = readAccess(context, requested = true)
        servicesEnabled = readServices(context)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, requested) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                access = readAccess(context, requested)
                servicesEnabled = readServices(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return remember(access, servicesEnabled, context) {
        LocationPermissionState(
            access = access,
            servicesEnabled = servicesEnabled,
            request = {
                launcher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            openAppSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                context.startActivity(intent)
            },
            openLocationSettings = {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        )
    }
}
