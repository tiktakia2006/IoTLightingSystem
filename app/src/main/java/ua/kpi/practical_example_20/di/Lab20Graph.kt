package ua.kpi.practical_example_20.di

import android.app.Application
import ua.kpi.practical_example_20.viewmodel.ComponentsViewModel
import ua.kpi.sensors.source.AndroidMotionSource
import ua.kpi.sensors.source.AndroidSensorSourceFactory
import ua.kpi.sensors.source.BatteryReader
import ua.kpi.sensors.source.SimulatedMotionSource
import ua.kpi.stations.di.StationsGraph

object Lab20Graph {
    fun components(application: Application): ComponentsViewModel {
        val reader = BatteryReader(application)
        return ComponentsViewModel(
            repository = StationsGraph.repository,
            factory = AndroidSensorSourceFactory(application),
            realMotion = AndroidMotionSource(application),
            simulatedMotion = SimulatedMotionSource(),
            readBattery = { reader.info() }
        )
    }
}
