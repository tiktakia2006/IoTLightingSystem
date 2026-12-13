package ua.kpi.practical_example_14.di

import ua.kpi.practical_example_14.viewmodel.StationListViewModel
import ua.kpi.stations.di.StationsGraph

object Lab14Graph {
    fun stationList(): StationListViewModel = StationListViewModel(StationsGraph.repository)
}
