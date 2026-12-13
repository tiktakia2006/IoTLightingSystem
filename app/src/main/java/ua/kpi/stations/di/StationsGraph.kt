package ua.kpi.stations.di

import java.io.File
import ua.kpi.practical_example_9.data.remote.HubControl
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.stations.data.FileStationPersistence
import ua.kpi.stations.data.SimulatedStationRepository
import ua.kpi.stations.data.StationRepository

object StationsGraph {
    val log: OperationLog by lazy { OperationLog() }

    @Volatile
    private var storageFile: File? = null

    fun install(file: File) {
        storageFile = file
    }

    private val shared: SimulatedStationRepository by lazy {
        SimulatedStationRepository(log = log, persistence = storageFile?.let { FileStationPersistence(it) })
    }

    val repository: StationRepository
        get() = shared

    val hub: HubControl
        get() = shared
}
