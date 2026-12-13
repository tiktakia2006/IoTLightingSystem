package ua.kpi.stations.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ua.kpi.practical_example_7.util.fmt
import ua.kpi.stations.geo.formatDistance
import ua.kpi.stations.model.LightingStation
import ua.kpi.stations.model.StationStatus
import ua.kpi.stations.model.lampsCount
import ua.kpi.stations.query.SearchText
import ua.kpi.stations.query.StationSummary

@Composable
fun StatusBadge(status: StationStatus, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Spacer(
            modifier = Modifier
                .size(10.dp)
                .background(statusColor(status), CircleShape)
        )
        Text(text = status.title, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun HighlightedText(
    text: String,
    tokens: List<String>,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE
) {
    val highlight = MaterialTheme.colorScheme.tertiaryContainer
    val annotated = remember(text, tokens, highlight) {
        buildAnnotatedString {
            append(text)
            SearchText.highlightRanges(text, tokens).forEach { range ->
                addStyle(
                    SpanStyle(background = highlight, fontWeight = FontWeight.SemiBold),
                    range.first,
                    range.last + 1
                )
            }
        }
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun StationCard(
    station: LightingStation,
    modifier: Modifier = Modifier,
    tokens: List<String> = emptyList(),
    selected: Boolean = false,
    distanceM: Double? = null,
    onClick: (() -> Unit)? = null,
    actions: (@Composable ColumnScope.() -> Unit)? = null
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val clickable = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Card(
        modifier = clickable.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    HighlightedText(
                        text = station.name,
                        tokens = tokens,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2
                    )
                    HighlightedText(
                        text = "${station.code} · ${station.district} · ${station.type.title}",
                        tokens = tokens,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1
                    )
                    Text(
                        text = "${lampsCount(station.lampCount)} · ${station.ratedPowerKw.fmt()} кВт",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    StatusBadge(station.status)
                    Text(
                        text = "${station.currentPowerKw.fmt()} кВт",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (distanceM != null) {
                        Text(
                            text = formatDistance(distanceM),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { station.loadPercent.coerceIn(0, 100) / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = statusColor(station.status)
            )
            Text(
                text = "Режим «${station.mode.title}» · навантаження ${station.loadPercent}%",
                style = MaterialTheme.typography.labelSmall
            )
            actions?.invoke(this)
        }
    }
}

@Composable
fun StationSummaryCard(
    summary: StationSummary,
    modifier: Modifier = Modifier,
    title: String = "Мережа станцій"
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = Icons.Filled.Bolt, contentDescription = null)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text("Станцій: ${summary.total}, працює ${summary.online}, з проблемами ${summary.problems}")
            Text(
                "Потужність зараз: ${summary.currentPowerKw.fmt()} з ${summary.ratedPowerKw.fmt()} кВт (${summary.loadPercent}%)"
            )
            if (summary.byStatus.isNotEmpty()) {
                Text(
                    text = StationStatus.values()
                        .filter { (summary.byStatus[it] ?: 0) > 0 }
                        .joinToString(" · ") { "${it.title}: ${summary.byStatus[it]}" },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun StatusLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StationStatus.values().forEach { StatusBadge(it) }
    }
}
