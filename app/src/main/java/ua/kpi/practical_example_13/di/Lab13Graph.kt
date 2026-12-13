package ua.kpi.practical_example_13.di

import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_13.telemetry.TelemetryEnvironment
import ua.kpi.practical_example_13.viewmodel.CoroutineLabViewModel
import ua.kpi.practical_example_13.viewmodel.SingleStreamViewModel
import ua.kpi.practical_example_13.viewmodel.TelemetryCenterViewModel
import ua.kpi.stations.di.StationsGraph

object Lab13Graph {
    fun singleStream(): SingleStreamViewModel =
        SingleStreamViewModel(StationsGraph.repository, SimulatedTelemetrySource())

    fun coroutineLab(): CoroutineLabViewModel = CoroutineLabViewModel(StationsGraph.repository)

    fun telemetryCenter(): TelemetryCenterViewModel =
        TelemetryCenterViewModel(StationsGraph.repository, TelemetryEnvironment())
}
