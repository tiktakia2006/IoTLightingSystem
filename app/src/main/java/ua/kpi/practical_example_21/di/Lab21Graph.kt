package ua.kpi.practical_example_21.di

import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_21.viewmodel.AnimatedListViewModel
import ua.kpi.practical_example_21.viewmodel.LiveLabViewModel
import ua.kpi.stations.di.StationsGraph

object Lab21Graph {
    fun animatedList(): AnimatedListViewModel = AnimatedListViewModel(StationsGraph.repository)

    fun liveLab(): LiveLabViewModel = LiveLabViewModel(
        repository = StationsGraph.repository,
        telemetry = SimulatedTelemetrySource(intervalMs = { 500L })
    )
}
