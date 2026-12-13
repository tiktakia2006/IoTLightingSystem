package ua.kpi.practical_example_19.di

import ua.kpi.practical_example_13.telemetry.TelemetryEnvironment
import ua.kpi.practical_example_19.viewmodel.ChartsViewModel
import ua.kpi.stations.di.StationsGraph

object Lab19Graph {
    fun charts(): ChartsViewModel = ChartsViewModel(StationsGraph.repository, TelemetryEnvironment(initialIntervalMs = 400L))
}
