package ua.kpi.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.notifications.model.AlertSpecs
import ua.kpi.notifications.model.NotificationActionType
import ua.kpi.notifications.model.NotificationChannelId
import ua.kpi.notifications.model.NotificationConstants
import ua.kpi.sensors.model.SensorChannels
import ua.kpi.sensors.model.ThresholdStatus
import ua.kpi.sensors.processing.SensorAlert
import ua.kpi.stations.data.SampleStations
import ua.kpi.stations.model.StationStatus

class AlertSpecsTest {

    private val temperature = SensorChannels.PHONE_TEMPERATURE

    @Test
    fun stationIdIsParsedFromChannelId() {
        assertEquals(12L, AlertSpecs.stationIdOf("station.12.voltage"))
        assertNull(AlertSpecs.stationIdOf("phone.light"))
        assertNull(AlertSpecs.stationIdOf("station.x.voltage"))
    }

    @Test
    fun limitsAreDescribedInUkrainian() {
        assertEquals("Норма: не більше 40,0 °C", AlertSpecs.describeLimits(temperature))
        assertEquals("Норма: від 3,50 до 4,40 В", AlertSpecs.describeLimits(SensorChannels.PHONE_VOLTAGE))
        assertEquals("Межі не задано", AlertSpecs.describeLimits(SensorChannels.PHONE_LIGHT))
    }

    @Test
    fun criticalSensorAlertGoesToTheAlertChannel() {
        val alert = SensorAlert(temperature.id, temperature.title, ThresholdStatus.CRITICAL, 46.2, 0L)
        val spec = AlertSpecs.forSensor(alert, temperature)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
        assertEquals("Небезпека: Температура акумулятора", spec.title)
        assertEquals("sensor:phone.battery.temperature", spec.key)
        assertTrue(spec.text.contains("46,2 °C"))
        assertTrue(spec.bigText!!.contains("Норма: не більше 40,0 °C"))
        assertEquals(
            listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE, NotificationActionType.SNOOZE),
            spec.actions
        )
        assertEquals(NotificationConstants.GROUP_ALERTS, spec.group)
        assertNull(spec.stationId)
    }

    @Test
    fun warningSensorAlertIsInformational() {
        val alert = SensorAlert(temperature.id, temperature.title, ThresholdStatus.WARNING, 41.0, 0L)
        val spec = AlertSpecs.forSensor(alert, temperature)
        assertEquals(NotificationChannelId.INFO, spec.channel)
        assertTrue(spec.title.startsWith("Попередження"))
    }

    @Test
    fun stationSensorAlertKeepsTheStationId() {
        val station = SampleStations.all.first { it.id == 2L }
        val channel = SensorChannels.forStation(station)[1]
        val alert = SensorAlert(channel.id, channel.title, ThresholdStatus.CRITICAL, 260.0, 0L)
        assertEquals(2L, AlertSpecs.forSensor(alert, channel).stationId)
    }

    @Test
    fun faultStatusChangeIsAnAlert() {
        val station = SampleStations.all.first { it.id == 1L }
        val spec = AlertSpecs.forStatusChange(StatusChange(station, StationStatus.ONLINE, StationStatus.FAULT))
        assertEquals("status:1", spec.key)
        assertEquals(NotificationChannelId.ALERTS, spec.channel)
        assertEquals("ШК-01: Несправність", spec.title)
        assertEquals("Майдан Незалежності: стан змінився з «Працює» на «Несправність»", spec.text)
        assertEquals(listOf(NotificationActionType.ACKNOWLEDGE, NotificationActionType.MUTE), spec.actions)
        assertEquals(NotificationConstants.GROUP_ALERTS, spec.group)
        assertEquals(1L, spec.stationId)
    }

    @Test
    fun recoveryIsInformational() {
        val station = SampleStations.all.first { it.id == 1L }
        val spec = AlertSpecs.forStatusChange(StatusChange(station, StationStatus.FAULT, StationStatus.ONLINE))
        assertEquals(NotificationChannelId.INFO, spec.channel)
        assertEquals("ШК-01: Працює", spec.title)
        assertEquals(listOf(NotificationActionType.ACKNOWLEDGE), spec.actions)
    }
}
