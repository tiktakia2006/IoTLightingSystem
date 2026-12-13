package ua.kpi.practical_example_16.location

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale
import ua.kpi.stations.model.LightingStation

object MapIntents {

    fun navigationUri(station: LightingStation): String {
        val point = String.format(Locale.ROOT, "%.6f,%.6f", station.location.latitude, station.location.longitude)
        return "google.navigation:q=$point&mode=w"
    }

    fun geoUri(station: LightingStation): String {
        val point = String.format(Locale.ROOT, "%.6f,%.6f", station.location.latitude, station.location.longitude)
        return "geo:$point?q=$point(${Uri.encode(station.name)})"
    }

    fun openRoute(context: Context, station: LightingStation): Boolean {
        val navigation = Intent(Intent.ACTION_VIEW, Uri.parse(navigationUri(station)))
            .setPackage(GOOGLE_MAPS_PACKAGE)
        if (tryStart(context, navigation)) return true
        return tryStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(geoUri(station))))
    }

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
}
