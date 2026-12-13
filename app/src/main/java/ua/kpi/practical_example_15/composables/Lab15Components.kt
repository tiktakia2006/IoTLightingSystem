package ua.kpi.practical_example_15.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.StationType
import ua.kpi.stations.query.SortDirection
import ua.kpi.stations.query.SortKey
import ua.kpi.stations.query.StationQuery

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    searching: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text("Пошук станцій") },
        placeholder = { Text("Назва, район, адреса або код") },
        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            when {
                searching -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                value.isNotEmpty() -> IconButton(onClick = onClear) {
                    Icon(imageVector = Icons.Filled.Close, contentDescription = "Очистити пошук")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() })
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusChips(
    selected: Set<StationStatus>,
    counts: Map<StationStatus, Int>,
    onToggle: (StationStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StationStatus.values().forEach { status ->
            FilterChip(
                selected = status in selected,
                onClick = { onToggle(status) },
                label = { Text("${status.title} · ${counts[status] ?: 0}") }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypeChips(
    selected: Set<StationType>,
    onToggle: (StationType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StationType.values().forEach { type ->
            FilterChip(
                selected = type in selected,
                onClick = { onToggle(type) },
                label = { Text(type.title) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortChips(
    query: StationQuery,
    onSort: (SortKey) -> Unit,
    modifier: Modifier = Modifier,
    keys: List<SortKey> = SortKey.values().filter { it != SortKey.DISTANCE } + SortKey.DISTANCE
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keys.forEach { key ->
            val active = query.sortKey == key
            FilterChip(
                selected = active,
                onClick = { onSort(key) },
                label = { Text(key.title) },
                trailingIcon = if (active) {
                    {
                        Icon(
                            imageVector = if (query.direction == SortDirection.ASCENDING) {
                                Icons.Filled.ArrowUpward
                            } else {
                                Icons.Filled.ArrowDownward
                            },
                            contentDescription = if (query.direction == SortDirection.ASCENDING) {
                                "За зростанням"
                            } else {
                                "За спаданням"
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
fun ResultsSummaryText(shown: Int, total: Int, modifier: Modifier = Modifier) {
    Text(
        text = if (shown == total) "Станцій: $total" else "Знайдено $shown з $total",
        style = MaterialTheme.typography.titleSmall,
        modifier = modifier
    )
}
