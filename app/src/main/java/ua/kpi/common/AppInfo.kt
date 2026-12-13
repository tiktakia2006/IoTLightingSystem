package ua.kpi.common

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build

object AppInfo {

    @Suppress("DEPRECATION")
    fun packageInfo(context: Context, flags: Int = 0): PackageInfo? =
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                context.packageManager.getPackageInfo(context.packageName, flags)
            }
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    fun versionName(context: Context): String = packageInfo(context)?.versionName ?: "?"
}
