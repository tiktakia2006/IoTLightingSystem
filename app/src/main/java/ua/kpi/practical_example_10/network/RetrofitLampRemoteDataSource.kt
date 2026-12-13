package ua.kpi.practical_example_10.network

import ua.kpi.practical_example_7.model.Lamp
import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.practical_example_10.network.dto.ApplyModeDto
import ua.kpi.practical_example_9.data.remote.LampRemoteDataSource
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.flatMap

class RetrofitLampRemoteDataSource(private val api: LightingApi) : LampRemoteDataSource {

    override suspend fun fetchAll(): Outcome<List<Lamp>> =
        safeApiCall { api.getLamps(null) }.flatMap { it.toLamps() }

    override suspend fun create(lamp: Lamp): Outcome<Lamp> =
        safeApiCall { api.createLamp(lamp.toRequest()) }.flatMap { it.toLamp() }

    override suspend fun update(lamp: Lamp): Outcome<Lamp> =
        safeApiCall { api.updateLamp(lamp.id, lamp.toRequest()) }.flatMap { it.toLamp() }

    override suspend fun delete(id: Long): Outcome<Unit> =
        safeUnitCall { api.deleteLamp(id) }

    override suspend fun applyMode(mode: LightingMode): Outcome<List<Lamp>> =
        safeApiCall { api.applyMode(ApplyModeDto(mode.name)) }.flatMap { it.toLamps() }
}
