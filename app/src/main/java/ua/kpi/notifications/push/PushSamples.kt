package ua.kpi.notifications.push

import com.google.gson.JsonObject
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus

data class PushSample(val title: String, val json: String)

object PushSamples {
    private fun json(topic: String, title: String, body: String, stationId: Long?, priority: String): String {
        val message = JsonObject()
        message.addProperty("topic", topic)
        message.addProperty("title", title)
        message.addProperty("body", body)
        message.addProperty("priority", priority)
        if (stationId != null) message.addProperty("stationId", stationId)
        return message.toString()
    }

    fun manual(stations: List<LightingStation>): List<PushSample> {
        val fault = stations.firstOrNull { it.status == StationStatus.FAULT } ?: stations.firstOrNull()
        val maintenance = stations.firstOrNull { it.status == StationStatus.MAINTENANCE } ?: stations.firstOrNull()
        return listOf(
            PushSample(
                "Аварія",
                json("alerts", "Несправність станції", "Станція не відповідає, потрібна перевірка", fault?.id, "high")
            ),
            PushSample(
                "Обслуговування",
                json("maintenance", "Роботи завершено", "Станцію повернено до роботи", maintenance?.id, "normal")
            ),
            PushSample(
                "Звіт",
                json("reports", "Звіт за добу", "Мережа спожила 1 240 кВт·год, економія 18%", null, "normal")
            ),
            PushSample("Помилковий JSON", """{"topic": "alerts", "title": """)
        )
    }

    fun scripted(stations: List<LightingStation>): List<String> {
        val problems = stations.filter { it.isProblem }
        val maintenance = stations.filter { it.status == StationStatus.MAINTENANCE }
        val messages = ArrayList<String>()
        problems.forEach {
            messages.add(json("alerts", "Втрата зв'язку: ${it.code}", "${it.name} не передає дані ${it.lastSeenMinutesAgo} хв", it.id, "high"))
        }
        maintenance.forEach {
            messages.add(json("maintenance", "Плановий огляд: ${it.code}", "Бригада працює на станції «${it.name}»", it.id, "normal"))
        }
        messages.add(json("reports", "Звіт за добу", "Споживання в межах норми", null, "normal"))
        messages.add("це не JSON")
        return messages
    }
}
