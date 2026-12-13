package ua.kpi.practical_example_16.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_16.location.LocationAccess
import ua.kpi.practical_example_16.location.LocationPermissionState
import ua.kpi.practical_example_16.location.UserLocation
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.practical_example_9.util.formatClock
import ua.kpi.stations.geo.GeofenceEvent
import ua.kpi.stations.geo.StationDistance
import ua.kpi.stations.geo.formatAccuracy
import ua.kpi.stations.geo.formatCoordinates
import ua.kpi.stations.geo.formatDistance
import ua.kpi.stations.ui.MessageCard
import ua.kpi.stations.ui.SectionCard

@Composable
fun PermissionCard(permission: LocationPermissionState, simulatorOn: Boolean, modifier: Modifier = Modifier) {
    if (simulatorOn) {
        MessageCard(
            text = "Увімкнено симуляцію: позиція береться з тестового маршруту, дозволи не потрібні.",
            modifier = modifier
        )
        return
    }
    when {
        !permission.granted -> SectionCard(
            title = permission.access.title,
            modifier = modifier,
            subtitle = "Застосунку потрібна геолокація, щоб показати найближчі станції освітлення та відстань до них."
        ) {
            if (permission.access == LocationAccess.DENIED_PERMANENTLY) {
                Text(
                    "Дозвіл вимкнено назавжди. Відкрийте налаштування застосунку та ввімкніть «Місцезнаходження».",
                    style = MaterialTheme.typography.bodySmall
                )
                Button(onClick = permission.openAppSettings) { Text("Відкрити налаштування застосунку") }
            } else {
                Button(onClick = permission.request) { Text("Дозволити доступ") }
            }
        }
        !permission.servicesEnabled -> SectionCard(
            title = "Геолокацію вимкнено на пристрої",
            modifier = modifier,
            subtitle = "Увімкніть місцезнаходження в системних налаштуваннях і поверніться до застосунку."
        ) {
            Button(onClick = permission.openLocationSettings) { Text("Відкрити налаштування") }
        }
        permission.access == LocationAccess.APPROXIMATE -> SectionCard(
            title = permission.access.title,
            modifier = modifier,
            subtitle = "Точність обмежена кількома сотнями метрів. Для точного положення дозвольте точну геолокацію."
        ) {
            OutlinedButton(onClick = permission.request) { Text("Запросити точну геолокацію") }
        }
        else -> Unit
    }
}

@Composable
fun LocationInfoCard(location: UserLocation?, sourceTitle: String, modifier: Modifier = Modifier) {
    SectionCard(title = "Ваше місцезнаходження", modifier = modifier, subtitle = "Джерело: $sourceTitle") {
        if (location == null) {
            Text("Позицію ще не визначено.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(formatCoordinates(location.point), style = MaterialTheme.typography.titleSmall)
            Text(
                "${formatAccuracy(location.accuracyM)} · швидкість ${((location.speedMps ?: 0f) * 3.6f).toDouble().fmt()} км/год",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Оновлено о ${formatClock(location.timestamp)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun NearestCard(
    nearest: StationDistance?,
    onRoute: (StationDistance) -> Unit,
    onShow: (StationDistance) -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(title = "Найближча станція", modifier = modifier) {
        if (nearest == null) {
            Text("З'явиться, щойно буде відома ваша позиція.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(
                "${nearest.station.name} (${nearest.station.code})",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "${formatDistance(nearest.distanceM)} на ${nearest.direction} · ${nearest.station.status.title}",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onRoute(nearest) }) { Text("Маршрут") }
                OutlinedButton(onClick = { onShow(nearest) }) { Text("На карті") }
            }
        }
    }
}

@Composable
fun GeofenceLog(events: List<GeofenceEvent>, onClear: () -> Unit, modifier: Modifier = Modifier) {
    SectionCard(
        title = "Події поблизу станцій",
        modifier = modifier,
        subtitle = "Подія виникає за 150 м від станції, вихід фіксується після 200 м."
    ) {
        if (events.isEmpty()) {
            Text("Подій ще немає.", style = MaterialTheme.typography.bodyMedium)
        } else {
            events.take(8).forEach { event ->
                Text(
                    "${formatClock(event.timestamp)} · ${event.kind.title} ${event.station.name} (${formatDistance(event.distanceM)})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            OutlinedButton(onClick = onClear) { Text("Очистити журнал") }
        }
    }
}
