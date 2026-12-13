package ua.kpi.practical_example_12.error

import ua.kpi.practical_example_10.network.LightingApi
import ua.kpi.practical_example_10.network.dto.LampRequestDto
import ua.kpi.practical_example_10.network.fake.NetworkMode
import ua.kpi.practical_example_10.network.safeApiCall
import ua.kpi.practical_example_10.network.safeUnitCall
import ua.kpi.practical_example_10.network.toLamp
import ua.kpi.practical_example_10.network.toLamps
import ua.kpi.practical_example_11.auth.ProbeApi
import ua.kpi.practical_example_9.domain.Outcome
import ua.kpi.practical_example_9.domain.flatMap

class ErrorLabApis(val lighting: LightingApi, val probe: ProbeApi)

class ErrorScenario(
    val id: String,
    val title: String,
    val description: String,
    val mode: NetworkMode?,
    val run: suspend (ErrorLabApis) -> Outcome<*>
)

object ErrorScenarios {

    private suspend fun fetchLamps(apis: ErrorLabApis): Outcome<*> =
        safeApiCall { apis.lighting.getLamps(null) }.flatMap { it.toLamps() }

    val all: List<ErrorScenario> = listOf(
        ErrorScenario("offline", "Немає мережі", "Пристрій не може досягти сервера", NetworkMode.OFFLINE) {
            fetchLamps(it)
        },
        ErrorScenario("timeout", "Таймаут", "Сервер не відповідає у відведений час", NetworkMode.TIMEOUT) {
            fetchLamps(it)
        },
        ErrorScenario("server500", "Помилка сервера 500", "Збій на стороні сервера", NetworkMode.SERVER_ERROR) {
            fetchLamps(it)
        },
        ErrorScenario("unavailable503", "Сервіс недоступний 503", "Технічні роботи на сервері", NetworkMode.UNAVAILABLE) {
            fetchLamps(it)
        },
        ErrorScenario("badjson", "Пошкоджений JSON", "Відповідь обірвалась на півслові", NetworkMode.BAD_JSON) {
            fetchLamps(it)
        },
        ErrorScenario("unauthorized401", "Немає токена, 401", "Запит без заголовка Authorization", null) {
            safeApiCall { it.probe.lampsWithoutToken() }
        },
        ErrorScenario("forbidden403", "Заборонена дія, 403", "Видалення потребує прав адміністратора, а для admin сервер відповість 404", null) {
            safeUnitCall { it.probe.deleteLamp(999) }
        },
        ErrorScenario("notfound404", "Не знайдено, 404", "Світильника з таким номером немає", null) {
            safeApiCall { it.lighting.getLamp(999) }.flatMap { dto -> dto.toLamp() }
        },
        ErrorScenario("invalid422", "Некоректні дані, 422", "Сервер відхиляє форму з помилками", null) {
            safeApiCall {
                it.lighting.createLamp(
                    LampRequestDto(name = "A", zone = "Підвал", nominalPowerW = 0.0, brightnessPercent = 120)
                )
            }.flatMap { dto -> dto.toLamp() }
        }
    )
}
