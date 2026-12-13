package ua.kpi.practical_example_21.composables

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ua.kpi.animation.AnimationSettings
import ua.kpi.animation.RaceRow
import ua.kpi.animation.formatKpi

@Composable
fun AnimatedLamp(
    brightnessPercent: Int,
    on: Boolean,
    settings: AnimationSettings,
    modifier: Modifier = Modifier
) {
    val level by animateFloatAsState(
        targetValue = if (on) brightnessPercent.coerceIn(0, 100) / 100f else 0f,
        animationSpec = settings.spec<Float>(),
        label = "lampLevel"
    )
    val bulb by animateColorAsState(
        targetValue = if (on) Color(0xFFFFC107) else Color(0xFF9E9E9E),
        animationSpec = settings.spec<Color>(),
        label = "bulbColor"
    )
    val description = if (on) "Лампа світить на $brightnessPercent відсотків" else "Лампа вимкнена"
    Canvas(
        modifier = modifier
            .size(150.dp)
            .semantics { contentDescription = description }
    ) {
        val middle = center
        val radius = size.minDimension / 2f
        val glow = level.coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE082).copy(alpha = 0.9f * glow), Color.Transparent),
                center = middle,
                radius = radius * (0.55f + 0.45f * glow)
            ),
            radius = radius,
            center = middle
        )
        drawCircle(color = bulb, radius = radius * 0.32f, center = middle)
        drawRoundRect(
            color = Color(0xFF616161),
            topLeft = Offset(middle.x - radius * 0.16f, middle.y + radius * 0.30f),
            size = Size(radius * 0.32f, radius * 0.16f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }
}

@Composable
fun AnimatedBar(
    fraction: Float,
    color: Color,
    settings: AnimationSettings,
    modifier: Modifier = Modifier,
    barHeight: Dp = 10.dp
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = settings.spec<Float>(),
        label = "barFraction"
    )
    val tint by animateColorAsState(
        targetValue = color,
        animationSpec = settings.spec<Color>(),
        label = "barColor"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .clip(RoundedCornerShape(barHeight / 2))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(tint)
        )
    }
}

@Composable
fun PulseDot(active: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition()
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    Box(
        modifier = modifier
            .size(12.dp)
            .alpha(if (active) pulse else 1f)
            .background(color, CircleShape)
    )
}

@Composable
fun BarRaceChart(
    rows: List<RaceRow>,
    settings: AnimationSettings,
    modifier: Modifier = Modifier
) {
    val rowHeight = 30.dp
    val stable = remember(rows) { rows.sortedBy { it.item.id } }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight * rows.size.coerceAtLeast(1))
    ) {
        stable.forEach { row ->
            key(row.item.id) {
                val offsetY by animateDpAsState(
                    targetValue = rowHeight * row.rank,
                    animationSpec = settings.spec<Dp>(),
                    label = "raceRank"
                )
                val fraction by animateFloatAsState(
                    targetValue = row.fraction,
                    animationSpec = settings.spec<Float>(),
                    label = "raceFraction"
                )
                Row(
                    modifier = Modifier
                        .offset(y = offsetY)
                        .fillMaxWidth()
                        .height(rowHeight - 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.item.label,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.width(60.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text(
                        text = formatKpi(row.item.value, 2),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(52.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CurvePlot(
    recorded: List<Offset>,
    ideal: List<Pair<Float, Float>>?,
    modifier: Modifier = Modifier
) {
    val axis = MaterialTheme.colorScheme.outline
    val recordedColor = MaterialTheme.colorScheme.primary
    val idealColor = MaterialTheme.colorScheme.tertiary
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .semantics { contentDescription = "Графік кривої анімації" }
    ) {
        val pad = 8.dp.toPx()
        val plotWidth = size.width - pad * 2
        val plotHeight = size.height - pad * 2
        val lastX = recorded.maxOfOrNull { it.x }?.coerceAtLeast(1f) ?: 1f
        val lowY = minOf(0f, recorded.minOfOrNull { it.y } ?: 0f)
        val highY = maxOf(1f, recorded.maxOfOrNull { it.y } ?: 1f)
        val span = (highY - lowY).coerceAtLeast(0.001f)

        fun px(x: Float): Float = pad + plotWidth * (x / lastX)
        fun py(y: Float): Float = pad + plotHeight * (1f - (y - lowY) / span)

        drawLine(axis, Offset(pad, py(0f)), Offset(size.width - pad, py(0f)), strokeWidth = 1.dp.toPx())
        drawLine(axis, Offset(pad, py(1f)), Offset(size.width - pad, py(1f)), strokeWidth = 1.dp.toPx())

        if (ideal != null) {
            val path = Path()
            ideal.forEachIndexed { index, point ->
                val x = pad + plotWidth * point.first
                val y = py(point.second)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, idealColor, style = Stroke(width = 2.dp.toPx()), alpha = 0.6f)
        }
        if (recorded.size > 1) {
            val path = Path()
            recorded.forEachIndexed { index, point ->
                if (index == 0) path.moveTo(px(point.x), py(point.y)) else path.lineTo(px(point.x), py(point.y))
            }
            drawPath(path, recordedColor, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

@Composable
fun Sparkline(values: List<Double>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .semantics { contentDescription = "Графік потужності мережі" }
    ) {
        if (values.size < 2) return@Canvas
        val low = values.min()
        val high = values.max()
        val span = (high - low).coerceAtLeast(1e-6)
        val stepX = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { index, point ->
            val x = stepX * index
            val y = size.height * (1f - ((point - low) / span).toFloat())
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
    }
}
