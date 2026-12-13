package ua.kpi.practical_example_22.di

import ua.kpi.practical_example_13.telemetry.SimulatedTelemetrySource
import ua.kpi.practical_example_22.viewmodel.DataExchangeViewModel
import ua.kpi.stations.di.StationsGraph

object Lab22Graph {
    fun exchange(appVersion: String): DataExchangeViewModel = DataExchangeViewModel(
        repository = StationsGraph.repository,
        telemetry = SimulatedTelemetrySource(intervalMs = { 500L }),
        appVersion = appVersion
    )
}
