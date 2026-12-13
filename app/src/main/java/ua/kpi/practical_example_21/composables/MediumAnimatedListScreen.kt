package ua.kpi.practical_example_21.composables

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.animation.AnimationKind
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.ListSort
import ua.kpi.animation.LoadBands
import ua.kpi.animation.formatKpi
import ua.kpi.common.ui.ChoiceChips
import ua.kpi.common.ui.StatRow
import ua.kpi.practical_example_21.di.Lab21Graph
import ua.kpi.practical_example_21.viewmodel.AnimatedListViewModel
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.ui.SectionCard
import ua.kpi.widgets.StatusColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediumAnimatedListScreen() {
    val viewModel: AnimatedListViewModel = viewModel(
        key = "lab21-medium",
        factory = ViewModelBuilderFactory { Lab21Graph.animatedList() }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = remember { AnimationSettings(kind = AnimationKind.EASE_IN_OUT, durationMs = 700) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(
                title = "Анімований список",
                subtitle = "Картки переміщуються під час сортування (animateItemPlacement), смуги навантаження змінюються плавно, а аварійні станції пульсують"
            ) {
                ChoiceChips(
                    options = ListSort.values().toList(),
                    selected = state.sort,
                    label = { it.title },
                    onSelect = { viewModel.setSort(it) },
                    tagPrefix = "anim_sort_"
                )
                Button(
                    onClick = { viewModel.refresh() },
                    enabled = !state.refreshing,
                    modifier = Modifier.testTag("anim_refresh")
                ) {
                    Text(if (state.refreshing) "Оновлення..." else "Оновити дані станцій")
                }
            }
        }
        items(state.stations, key = { it.id }) { station ->
            AnimatedStationCard(
                station = station,
                expanded = state.expandedId == station.id,
                settings = settings,
                onToggle = { viewModel.toggleExpanded(station.id) },
                modifier = Modifier.animateItemPlacement()
            )
        }
    }
}

@Composable
private fun AnimatedStationCard(
    station: LightingStation,
    expanded: Boolean,
    settings: AnimationSettings,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = updateTransition(targetState = expanded, label = "cardExpand")
    val arrow by transition.animateFloat(
        transitionSpec = { tween(durationMillis = 300) },
        label = "arrowRotation"
    ) { isExpanded -> if (isExpanded) 180f else 0f }
    val loadColor = StatusColors.of(LoadBands.status(station.loadPercent))

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(onClick = onToggle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PulseDot(
                    active = station.status.isProblem,
                    color = if (station.status == StationStatus.ONLINE) StatusColors.normal else StatusColors.critical
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(station.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${station.code} · ${station.district}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("${station.loadPercent}%", style = MaterialTheme.typography.titleMedium)
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Згорнути" else "Розгорнути",
                    modifier = Modifier.rotate(arrow)
                )
            }
            AnimatedBar(
                fraction = station.loadPercent / 100f,
                color = loadColor,
                settings = settings
            )
            if (expanded) {
                StatRow("Стан", station.status.title)
                StatRow("Тип", station.type.title)
                StatRow("Світильників", station.lampCount.toString())
                StatRow("Номінальна потужність", "${formatKpi(station.ratedPowerKw)} кВт")
                StatRow("Режим", station.mode.title)
            }
        }
    }
}
