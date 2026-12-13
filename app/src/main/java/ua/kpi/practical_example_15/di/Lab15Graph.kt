package ua.kpi.practical_example_15.di

import android.app.Application
import ua.kpi.practical_example_15.search.PreferencesSearchHistoryStore
import ua.kpi.practical_example_15.viewmodel.StationCatalogViewModel
import ua.kpi.stations.di.StationsGraph

object Lab15Graph {
    fun catalog(application: Application): StationCatalogViewModel =
        StationCatalogViewModel(StationsGraph.repository, PreferencesSearchHistoryStore(application))
}
