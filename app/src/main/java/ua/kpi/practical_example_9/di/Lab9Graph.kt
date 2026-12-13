package ua.kpi.practical_example_9.di

import android.app.Application
import ua.kpi.practical_example_9.data.local.InMemoryLampLocalDataSource
import ua.kpi.practical_example_9.data.local.IotCacheDatabase
import ua.kpi.practical_example_9.data.local.RoomLampLocalDataSource
import ua.kpi.practical_example_9.data.remote.SimulatedLampRemoteDataSource
import ua.kpi.practical_example_9.data.repository.LightingRepositoryImpl
import ua.kpi.practical_example_9.domain.OperationLog
import ua.kpi.practical_example_9.viewmodel.LampsViewModel

object Lab9Graph {
    fun inMemoryViewModel(): LampsViewModel {
        val log = OperationLog()
        val remote = SimulatedLampRemoteDataSource(latencyMs = 150, log = log)
        val repository = LightingRepositoryImpl(InMemoryLampLocalDataSource(), remote, log)
        return LampsViewModel(repository, log, hub = remote)
    }

    fun roomViewModel(application: Application): LampsViewModel {
        val log = OperationLog()
        val remote = SimulatedLampRemoteDataSource(log = log)
        val local = RoomLampLocalDataSource(IotCacheDatabase.get(application))
        val repository = LightingRepositoryImpl(local, remote, log)
        return LampsViewModel(repository, log, hub = remote)
    }
}
