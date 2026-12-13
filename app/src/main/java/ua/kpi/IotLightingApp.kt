package ua.kpi

import android.app.Application
import java.io.File
import ua.kpi.stations.di.StationsGraph

class IotLightingApp : Application() {
    override fun onCreate() {
        super.onCreate()
        StationsGraph.install(File(filesDir, "stations.tsv"))
    }
}
