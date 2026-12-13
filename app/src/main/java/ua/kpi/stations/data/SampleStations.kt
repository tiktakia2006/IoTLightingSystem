package ua.kpi.stations.data

import ua.kpi.practical_example_7.model.LightingMode
import ua.kpi.stations.model.GeoPoint
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.stations.model.stationCode

object KyivDistricts {
    val centers: Map<String, GeoPoint> = linkedMapOf(
        "Голосіївський" to GeoPoint(50.3850, 30.5100),
        "Дарницький" to GeoPoint(50.4300, 30.6400),
        "Деснянський" to GeoPoint(50.5100, 30.6000),
        "Дніпровський" to GeoPoint(50.4450, 30.6000),
        "Оболонський" to GeoPoint(50.5050, 30.4900),
        "Печерський" to GeoPoint(50.4300, 30.5450),
        "Подільський" to GeoPoint(50.4650, 30.5200),
        "Святошинський" to GeoPoint(50.4500, 30.3600),
        "Солом'янський" to GeoPoint(50.4300, 30.4500),
        "Шевченківський" to GeoPoint(50.4550, 30.4800)
    )

    val names: List<String> = centers.keys.toList()

    val cityCenter = GeoPoint(50.4501, 30.5234)
}

object SampleStations {

    private fun station(
        id: Long,
        name: String,
        district: String,
        address: String,
        type: StationType,
        status: StationStatus,
        latitude: Double,
        longitude: Double,
        lamps: Int,
        ratedKw: Double,
        load: Int,
        mode: LightingMode,
        lastSeen: Int
    ) = LightingStation(
        id = id,
        code = stationCode(id),
        name = name,
        district = district,
        address = address,
        type = type,
        status = status,
        location = GeoPoint(latitude, longitude),
        lampCount = lamps,
        ratedPowerKw = ratedKw,
        loadPercent = load,
        mode = mode,
        lastSeenMinutesAgo = lastSeen
    )

    val all: List<LightingStation> = listOf(
        station(1, "Майдан Незалежності", "Шевченківський", "майдан Незалежності", StationType.SQUARE, StationStatus.ONLINE, 50.4501, 30.5234, 64, 12.8, 70, LightingMode.EVENING, 0),
        station(2, "Хрещатик", "Шевченківський", "вул. Хрещатик, 22", StationType.STREET, StationStatus.ONLINE, 50.4472, 30.5225, 48, 9.6, 65, LightingMode.EVENING, 1),
        station(3, "Парк Шевченка", "Шевченківський", "бульвар Тараса Шевченка", StationType.PARK, StationStatus.ONLINE, 50.4437, 30.5133, 40, 4.0, 40, LightingMode.NIGHT, 0),
        station(4, "КПІ, головний корпус", "Шевченківський", "просп. Берестейський, 37", StationType.FACADE, StationStatus.ONLINE, 50.4486, 30.4617, 36, 5.4, 60, LightingMode.EVENING, 2),
        station(5, "Контрактова площа", "Подільський", "Контрактова площа", StationType.SQUARE, StationStatus.ONLINE, 50.4655, 30.5156, 36, 7.2, 55, LightingMode.EVENING, 0),
        station(6, "Набережна Подолу", "Подільський", "Набережно-Хрещатицька вул.", StationType.STREET, StationStatus.MAINTENANCE, 50.4690, 30.5260, 30, 6.0, 50, LightingMode.DAY, 14),
        station(7, "Андріївський узвіз", "Подільський", "Андріївський узвіз", StationType.STREET, StationStatus.ONLINE, 50.4590, 30.5170, 22, 3.3, 45, LightingMode.EVENING, 3),
        station(8, "Києво-Печерська лавра", "Печерський", "вул. Лаврська, 15", StationType.FACADE, StationStatus.ONLINE, 50.4347, 30.5575, 52, 10.4, 80, LightingMode.EVENING, 0),
        station(9, "Арсенальна", "Печерський", "вул. Івана Мазепи", StationType.TRANSPORT, StationStatus.ONLINE, 50.4443, 30.5453, 28, 5.6, 60, LightingMode.EVENING, 1),
        station(10, "Парк Слави", "Печерський", "Парк Слави", StationType.PARK, StationStatus.ONLINE, 50.4290, 30.5600, 34, 3.4, 35, LightingMode.NIGHT, 5),
        station(11, "Гідропарк", "Дніпровський", "Венеціанський острів", StationType.PARK, StationStatus.ONLINE, 50.4421, 30.5703, 44, 5.0, 35, LightingMode.NIGHT, 0),
        station(12, "Лівобережна", "Дніпровський", "просп. Броварський", StationType.TRANSPORT, StationStatus.FAULT, 50.4258, 30.5983, 34, 6.8, 0, LightingMode.DAY, 25),
        station(13, "Русанівська набережна", "Дніпровський", "Русанівська набережна", StationType.STREET, StationStatus.ONLINE, 50.4420, 30.6070, 26, 5.2, 50, LightingMode.EVENING, 2),
        station(14, "Оболонь, Мінська", "Оболонський", "вул. Мінська, 2", StationType.STREET, StationStatus.ONLINE, 50.5017, 30.4983, 58, 11.6, 72, LightingMode.EVENING, 0),
        station(15, "Оболонська набережна", "Оболонський", "Оболонська набережна", StationType.PARK, StationStatus.OFFLINE, 50.5120, 30.4980, 38, 5.7, 45, LightingMode.NIGHT, 190),
        station(16, "Оболонський проспект", "Оболонський", "Оболонський просп., 20", StationType.STREET, StationStatus.ONLINE, 50.5090, 30.4955, 40, 8.0, 60, LightingMode.EVENING, 1),
        station(17, "Дарниця, вокзал", "Дарницький", "Дарницька площа", StationType.TRANSPORT, StationStatus.ONLINE, 50.4553, 30.6300, 42, 8.4, 66, LightingMode.EVENING, 0),
        station(18, "Позняки, двір", "Дарницький", "вул. Здолбунівська, 7", StationType.COURTYARD, StationStatus.ONLINE, 50.3990, 30.6350, 20, 2.4, 30, LightingMode.NIGHT, 4),
        station(19, "Осокорки, парк", "Дарницький", "вул. Ревуцького", StationType.PARK, StationStatus.MAINTENANCE, 50.3980, 30.6790, 30, 3.0, 35, LightingMode.DAY, 40),
        station(20, "Голосіївський парк", "Голосіївський", "просп. Голосіївський", StationType.PARK, StationStatus.ONLINE, 50.3965, 30.5180, 46, 4.6, 38, LightingMode.NIGHT, 0),
        station(21, "Теремки, двір", "Голосіївський", "вул. Максима Рильського", StationType.COURTYARD, StationStatus.ONLINE, 50.3590, 30.4870, 24, 2.9, 30, LightingMode.NIGHT, 2),
        station(22, "Залізничний вокзал", "Солом'янський", "Вокзальна площа", StationType.TRANSPORT, StationStatus.ONLINE, 50.4412, 30.4880, 54, 10.8, 74, LightingMode.EVENING, 0),
        station(23, "Жуляни, аеропорт", "Солом'янський", "вул. Повітрофлотський просп.", StationType.STREET, StationStatus.OFFLINE, 50.4017, 30.4506, 32, 6.4, 52, LightingMode.EVENING, 75),
        station(24, "Святошин, площа", "Святошинський", "просп. Перемоги, 130", StationType.SQUARE, StationStatus.ONLINE, 50.4579, 30.3650, 38, 7.6, 62, LightingMode.EVENING, 1),
        station(25, "Академмістечко", "Святошинський", "просп. Академіка Глушкова", StationType.STREET, StationStatus.ONLINE, 50.4647, 30.3555, 36, 7.2, 58, LightingMode.EVENING, 3),
        station(26, "Троєщина, двір", "Деснянський", "просп. Маяковського, 16", StationType.COURTYARD, StationStatus.ONLINE, 50.5160, 30.6040, 28, 3.4, 33, LightingMode.NIGHT, 2),
        station(27, "Лісовий масив", "Деснянський", "вул. Алішера Навої", StationType.PARK, StationStatus.FAULT, 50.4880, 30.6420, 34, 4.1, 0, LightingMode.DAY, 12)
    )
}
