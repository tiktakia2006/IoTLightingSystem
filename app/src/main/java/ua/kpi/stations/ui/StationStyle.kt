package ua.kpi.stations.ui

import androidx.compose.ui.graphics.Color
import ua.kpi.stations.model.StationStatus

fun statusColor(status: StationStatus): Color = when (status) {
    StationStatus.ONLINE -> Color(0xFF2E7D32)
    StationStatus.MAINTENANCE -> Color(0xFFF9A825)
    StationStatus.OFFLINE -> Color(0xFF78909C)
    StationStatus.FAULT -> Color(0xFFC62828)
}
