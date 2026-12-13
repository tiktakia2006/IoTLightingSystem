package ua.kpi.stations.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ua.kpi.stations.map.MapState
import ua.kpi.stations.model.GeoPoint

@Composable
fun MapControls(
    state: MapState,
    points: () -> List<GeoPoint>,
    modifier: Modifier = Modifier,
    onMyLocation: (() -> Unit)? = null
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SmallFloatingActionButton(onClick = { state.zoomBy(1.0) }) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = "Збільшити масштаб")
        }
        SmallFloatingActionButton(onClick = { state.zoomBy(-1.0) }) {
            Icon(imageVector = Icons.Filled.Remove, contentDescription = "Зменшити масштаб")
        }
        SmallFloatingActionButton(onClick = { state.fit(points()) }) {
            Icon(imageVector = Icons.Filled.ZoomOutMap, contentDescription = "Показати всі станції")
        }
        if (onMyLocation != null) {
            SmallFloatingActionButton(onClick = onMyLocation) {
                Icon(imageVector = Icons.Filled.MyLocation, contentDescription = "Моє місцезнаходження")
            }
        }
    }
}
