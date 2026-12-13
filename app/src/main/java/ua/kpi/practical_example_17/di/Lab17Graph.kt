package ua.kpi.practical_example_17.di

import android.app.Application
import ua.kpi.practical_example_17.viewmodel.SensorMonitorViewModel
import ua.kpi.sensors.source.AndroidSensorSourceFactory
import ua.kpi.stations.di.StationsGraph

object Lab17Graph {
    fun monitor(application: Application): SensorMonitorViewModel =
        SensorMonitorViewModel(StationsGraph.repository, AndroidSensorSourceFactory(application))
}
