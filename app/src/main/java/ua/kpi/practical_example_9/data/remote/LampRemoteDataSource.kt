package ua.kpi.practical_example_9.data.remote

import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_9.domain.Outcome

interface LampRemoteDataSource {
    suspend fun fetchAll(): Outcome<List<Lamp>>
    suspend fun create(lamp: Lamp): Outcome<Lamp>
    suspend fun update(lamp: Lamp): Outcome<Lamp>
    suspend fun delete(id: Long): Outcome<Unit>
    suspend fun applyMode(mode: LightingMode): Outcome<List<Lamp>>
}
