package ua.kpi.practical_example_16.di

import android.app.Application
import ua.kpi.practical_example_16.location.DeviceLocationSources
import ua.kpi.practical_example_16.location.SimulatedLocationSource
import ua.kpi.practical_example_16.viewmodel.LocationViewModel
import ua.kpi.stations.di.StationsGraph
import ua.kpi.stations.model.GeoPoint

object Lab16Graph {
    private val demoRoute: List<GeoPoint> by lazy {
        val byId = StationsGraph.repository.stations.value.associateBy { it.id }
        listOf(1L, 2L, 3L, 4L, 22L, 9L, 8L, 7L, 5L)
            .mapNotNull { byId[it]?.location }
            .ifEmpty { listOf(GeoPoint(50.4501, 30.5234), GeoPoint(50.4472, 30.5225)) }
    }

    fun location(application: Application): LocationViewModel = LocationViewModel(
        repository = StationsGraph.repository,
        device = DeviceLocationSources.create(application),
        simulator = SimulatedLocationSource(demoRoute)
    )
}
