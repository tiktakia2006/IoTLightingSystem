package ua.kpi.notifications.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

enum class NotificationAccess(val title: String) {
    GRANTED("Сповіщення дозволені"),
    NOT_REQUESTED("Дозвіл на сповіщення ще не надано"),
    DENIED("Дозвіл на сповіщення відхилено"),
    DENIED_PERMANENTLY("Дозвіл заблоковано в налаштуваннях"),
    DISABLED_IN_SETTINGS("Сповіщення вимкнені в налаштуваннях")
}

class NotificationPermissionState(
    val access: NotificationAccess,
    val request: () -> Unit,
    val openAppSettings: () -> Unit
) {
    val granted: Boolean
        get() = access == NotificationAccess.GRANTED
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun readAccess(context: Context, requested: Boolean): NotificationAccess {
    val manager = NotificationManagerCompat.from(context)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return if (manager.areNotificationsEnabled()) NotificationAccess.GRANTED else NotificationAccess.DISABLED_IN_SETTINGS
    }
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) {
        return if (manager.areNotificationsEnabled()) NotificationAccess.GRANTED else NotificationAccess.DISABLED_IN_SETTINGS
    }
    if (!requested) return NotificationAccess.NOT_REQUESTED
    val activity = context.findActivity()
    val canAskAgain = activity != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
    return if (canAskAgain) NotificationAccess.DENIED else NotificationAccess.DENIED_PERMANENTLY
}

@Composable
fun rememberNotificationPermission(): NotificationPermissionState {
    val context = LocalContext.current
    var requested by rememberSaveable { mutableStateOf(false) }
    var access by remember { mutableStateOf(readAccess(context, requested = false)) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        requested = true
        access = readAccess(context, requested = true)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, requested) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) access = readAccess(context, requested)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return remember(access, context) {
        NotificationPermissionState(
            access = access,
            request = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            openAppSettings = {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                context.startActivity(intent)
            }
        )
    }
}
