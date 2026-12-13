package ua.kpi.practical_example_15.composables

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.practical_example_15.di.Lab15Graph
import ua.kpi.practical_example_15.viewmodel.CatalogUiState
import ua.kpi.practical_example_15.viewmodel.StationCatalogViewModel
import ua.kpi.stations.data.KyivDistricts
import ua.kpi.stations.di.ViewModelBuilderFactory
import ua.kpi.stations.geo.formatDistance
import ua.kpi.stations.query.QueryPresets
import ua.kpi.stations.query.StationQuery
import ua.kpi.stations.ui.EmptyState
import ua.kpi.stations.ui.StationCard
import ua.kpi.stations.ui.StationSummaryCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedCatalogApp() {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: StationCatalogViewModel = viewModel(
        key = "lab15-advanced",
        factory = ViewModelBuilderFactory { Lab15Graph.catalog(application) }
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query = state.query
    var showFilters by rememberSaveable { mutableStateOf(false) }

    if (showFilters) {
        FilterSheet(state = state, viewModel = viewModel, onDismiss = { showFilters = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Каталог станцій") },
                actions = {
                    IconButton(onClick = { showFilters = true }) {
                        BadgedBox(
                            badge = {
                                if (query.activeFilterCount > 0) Badge { Text("${query.activeFilterCount}") }
                            }
                        ) {
                            Icon(imageVector = Icons.Filled.FilterList, contentDescription = "Фільтри")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                SearchField(
                    value = query.text,
                    onValueChange = { viewModel.setText(it) },
                    onSearch = { viewModel.commitSearch() },
                    onClear = { viewModel.clearText() },
                    searching = state.searching
                )
            }
            if (query.text.isBlank() && state.recent.isNotEmpty()) {
                item { RecentSearchesRow(state = state, viewModel = viewModel) }
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QueryPresets.all.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.applyPreset(preset) },
                            label = { Text(preset.title) }
                        )
                    }
                }
            }
            item { ActiveFilters(query = query, viewModel = viewModel) }
            item { SortChips(query = query, onSort = { viewModel.setSortKey(it) }) }
            item { StationSummaryCard(summary = state.summary, title = "Результат вибірки") }
            item { ResultsSummaryText(shown = state.results.size, total = state.total) }
            if (state.results.isEmpty() && !state.searching) {
                item {
                    EmptyState(
                        title = "Нічого не знайдено",
                        message = "Змініть запит або скиньте фільтри, щоб побачити всі станції.",
                        actionLabel = "Скинути все",
                        onAction = { viewModel.reset() }
                    )
                }
            }
            items(state.results, key = { it.id }) { station ->
                StationCard(
                    station = station,
                    tokens = state.tokens,
                    distanceM = state.distances[station.id]
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentSearchesRow(state: CatalogUiState, viewModel: StationCatalogViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(imageVector = Icons.Filled.History, contentDescription = null)
                Text("Останні запити", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = { viewModel.clearRecent() }) { Text("Очистити") }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.recent.forEach { text ->
                FilterChip(
                    selected = false,
                    onClick = { viewModel.useRecent(text) },
                    label = { Text(text) },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Видалити запит «$text»",
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { viewModel.removeRecent(text) }
                        )
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveFilters(query: StationQuery, viewModel: StationCatalogViewModel) {
    val hasChips = query.statuses.isNotEmpty() || query.types.isNotEmpty() || query.districts.isNotEmpty() ||
        query.powerRangeKw != null || query.onlyProblems || query.maxDistanceM != null
    if (!hasChips) return
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        query.statuses.forEach { RemovableChip(it.title) { viewModel.toggleStatus(it) } }
        query.types.forEach { RemovableChip(it.title) { viewModel.toggleType(it) } }
        query.districts.forEach { RemovableChip(it) { viewModel.toggleDistrict(it) } }
        query.powerRangeKw?.let { range ->
            RemovableChip("${range.start.toInt()}-${range.endInclusive.toInt()} кВт") { viewModel.setPowerRange(null) }
        }
        if (query.onlyProblems) RemovableChip("Лише проблемні") { viewModel.setOnlyProblems(false) }
        query.maxDistanceM?.let { meters ->
            RemovableChip("до ${formatDistance(meters)}") { viewModel.setMaxDistance(null) }
        }
        TextButton(onClick = { viewModel.reset() }) { Text("Скинути") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemovableChip(label: String, onRemove: () -> Unit) {
    FilterChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Прибрати фільтр $label"
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(state: CatalogUiState, viewModel: StationCatalogViewModel, onDismiss: () -> Unit) {
    val query = state.query
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Фільтри", style = MaterialTheme.typography.titleLarge)

            Text("Стан", style = MaterialTheme.typography.labelLarge)
            StatusChips(
                selected = query.statuses,
                counts = state.summary.byStatus,
                onToggle = { viewModel.toggleStatus(it) }
            )

            Text("Тип", style = MaterialTheme.typography.labelLarge)
            TypeChips(selected = query.types, onToggle = { viewModel.toggleType(it) })

            Text("Район", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KyivDistricts.names.forEach { district ->
                    FilterChip(
                        selected = district in query.districts,
                        onClick = { viewModel.toggleDistrict(district) },
                        label = { Text(district) }
                    )
                }
            }

            PowerRangeFilter(query = query, onChange = { viewModel.setPowerRange(it) })
            DistanceFilter(query = query, onChange = { viewModel.setMaxDistance(it) })

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Лише з проблемами (немає зв'язку, несправність)", modifier = Modifier.weight(1f))
                Switch(checked = query.onlyProblems, onCheckedChange = { viewModel.setOnlyProblems(it) })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.reset() }) { Text("Скинути") }
                OutlinedButton(onClick = onDismiss) { Text("Показати ${state.results.size}") }
            }
            Text(
                "Сортування за відстанню рахується від Майдану Незалежності.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PowerRangeFilter(query: StationQuery, onChange: (ClosedFloatingPointRange<Double>?) -> Unit) {
    val full = POWER_MIN..POWER_MAX
    val applied = query.powerRangeKw?.let { it.start.toFloat()..it.endInclusive.toFloat() } ?: full
    var draft by remember(applied) { mutableStateOf(applied) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "Номінальна потужність: ${draft.start.toInt()}-${draft.endInclusive.toInt()} кВт",
            style = MaterialTheme.typography.labelLarge
        )
        RangeSlider(
            value = draft,
            onValueChange = { draft = it },
            valueRange = full,
            steps = (POWER_MAX - POWER_MIN).toInt() - 1,
            onValueChangeFinished = {
                val untouched = draft.start <= full.start && draft.endInclusive >= full.endInclusive
                onChange(if (untouched) null else draft.start.toDouble()..draft.endInclusive.toDouble())
            }
        )
    }
}

@Composable
private fun DistanceFilter(query: StationQuery, onChange: (Double?) -> Unit) {
    val steps = listOf(null, 1_000.0, 3_000.0, 5_000.0, 10_000.0, 20_000.0)
    val index = steps.indexOf(query.maxDistanceM).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = steps[index]?.let { "Не далі ніж ${formatDistance(it)} від центру" } ?: "Відстань від центру: без обмежень",
            style = MaterialTheme.typography.labelLarge
        )
        Slider(
            value = index.toFloat(),
            onValueChange = { onChange(steps[it.toInt().coerceIn(0, steps.lastIndex)]) },
            valueRange = 0f..steps.lastIndex.toFloat(),
            steps = steps.size - 2
        )
    }
}

private const val POWER_MIN = 0f
private const val POWER_MAX = 13f
