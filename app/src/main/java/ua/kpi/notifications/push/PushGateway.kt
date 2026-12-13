package ua.kpi.notifications.push

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import ua.kpi.stations.model.LightingStation

interface PushGateway {
    fun feed(intervalMs: Long): Flow<String>

    fun send(json: String)
}

class SimulatedPushGateway(private val stations: () -> List<LightingStation>) : PushGateway {
    private val manual = MutableSharedFlow<String>(extraBufferCapacity = 16)

    override fun send(json: String) {
        manual.tryEmit(json)
    }

    override fun feed(intervalMs: Long): Flow<String> = merge(manual, scripted(intervalMs))

    private fun scripted(intervalMs: Long): Flow<String> = flow {
        var index = 0
        while (true) {
            val messages = PushSamples.scripted(stations())
            delay(intervalMs)
            emit(messages[index % messages.size])
            index++
        }
    }
}
