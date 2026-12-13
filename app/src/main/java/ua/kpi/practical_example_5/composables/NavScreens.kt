package ua.kpi.practical_example_5.composables

import ua.kpi.practical_example_7.util.fmt
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ua.kpi.iot_lighting_system.R
import ua.kpi.practical_example_2.data.LightingCalculator
import ua.kpi.practical_example_5.data.SampleZones
import ua.kpi.practical_example_5.data.ZoneInfo

@Composable
fun LightingScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.smart_lamp),
            contentDescription = "Розумна лампа",
            modifier = Modifier.height(180.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = "Режими: День, Вечір, Ніч", style = MaterialTheme.typography.bodyLarge)
        Text(text = "Поточна потужність: 40 Вт", style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun ZonesScreen(
    zones: List<ZoneInfo>,
    modifier: Modifier = Modifier,
    onZoneClick: ((ZoneInfo) -> Unit)? = null
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(zones, key = { it.id }) { zone ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = onZoneClick != null) { onZoneClick?.invoke(zone) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text = zone.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Світильників: ${zone.lamps} · ${zone.powerW} Вт",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
fun ZoneDetailScreen(
    zone: ZoneInfo?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (zone == null) {
            Text(text = "Зону не знайдено", style = MaterialTheme.typography.titleMedium)
        } else {
            Text(text = zone.name, style = MaterialTheme.typography.headlineSmall)
            Text(text = "Світильників: ${zone.lamps}", style = MaterialTheme.typography.bodyLarge)
            Text(text = "Сумарна потужність: ${zone.powerW} Вт", style = MaterialTheme.typography.bodyLarge)
            Text(text = "Режим: ${zone.mode}", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = onBack) {
            Text("До списку зон")
        }
    }
}

@Composable
fun EnergyScreen(modifier: Modifier = Modifier) {
    val calculator = remember { LightingCalculator() }
    val totalPower = SampleZones.totalPowerW().toDouble()
    val energy = calculator.dailyEnergyKwh(totalPower, 6.0)
    val cost = calculator.cost(energy, 4.32)
    val energyText = energy.fmt(3)
    val costText = cost.fmt(2)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = "Сумарна потужність: ${totalPower.toInt()} Вт", style = MaterialTheme.typography.bodyLarge)
        Text(text = "Споживання за добу (6 год): $energyText кВт·год", style = MaterialTheme.typography.bodyLarge)
        Text(text = "Вартість за добу: $costText грн", style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun TextScreen(lines: List<String>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        lines.forEach { line ->
            Text(text = line, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
