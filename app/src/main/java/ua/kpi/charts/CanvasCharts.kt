@file:OptIn(ExperimentalTextApi::class)

package ua.kpi.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.hypot

data class ChartPoint(val x: Double, val y: Double)

data class ChartSeries(
    val name: String,
    val points: List<ChartPoint>,
    val color: Color,
    val fill: Boolean = false
)

data class ChartLimit(val value: Double, val label: String, val color: Color)

data class BarItem(val label: String, val value: Double, val color: Color)

data class PieSlice(val label: String, val value: Double, val color: Color)

object ChartPalette {
    val blue = Color(0xFF3F6FD8)
    val green = Color(0xFF2E8B57)
    val orange = Color(0xFFD98A1E)
    val red = Color(0xFFD6456B)
    val purple = Color(0xFF7A4CC8)
    val grey = Color(0xFF78909C)
    val series = listOf(blue, green, orange, red, purple, grey)
}

private val UK_LOCALE: Locale = Locale.forLanguageTag("uk-UA")

fun formatChartNumber(value: Double, decimals: Int = 1): String =
    String.format(UK_LOCALE, "%.${decimals}f", value)

private class PlotArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

private fun plotArea(width: Float, height: Float, density: Density): PlotArea = with(density) {
    PlotArea(
        left = 48.dp.toPx(),
        top = 12.dp.toPx(),
        right = width - 14.dp.toPx(),
        bottom = height - 26.dp.toPx()
    )
}

@Composable
fun CanvasLineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    xTicks: List<Double>? = null,
    xFormat: (Double) -> String = { formatChartNumber(it, 0) },
    yFormat: (Double) -> String = { formatChartNumber(it, 1) },
    yMin: Double? = null,
    yMax: Double? = null,
    limits: List<ChartLimit> = emptyList(),
    unit: String = "",
    animate: Boolean = true,
    animationKey: Any? = Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animationKey, animate) {
        if (animate) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 700))
        } else {
            progress.snapTo(1f)
        }
    }

    val allPoints = series.flatMap { it.points }
    val xValues = xTicks ?: allPoints.map { it.x }
    val xMin = xValues.minOrNull() ?: 0.0
    val xMax = (xValues.maxOrNull() ?: 1.0).let { if (it - xMin < 1e-9) xMin + 1.0 else it }
    val rawMin = yMin ?: minOf(allPoints.minOfOrNull { it.y } ?: 0.0, limits.minOfOrNull { it.value } ?: Double.MAX_VALUE)
    val rawMax = yMax ?: maxOf(allPoints.maxOfOrNull { it.y } ?: 1.0, limits.maxOfOrNull { it.value } ?: -Double.MAX_VALUE)
    val scale = if (yMin != null && yMax != null) NiceScale(yMin, yMax, (yMax - yMin) / 4.0) else ChartMath.niceScale(rawMin, rawMax)
    val scaleMin = scale.min
    val scaleMax = if (scale.max - scale.min < 1e-9) scale.min + 1.0 else scale.max
    var selectedX by remember { mutableStateOf<Double?>(null) }
    val xBounds by rememberUpdatedState(xMin to xMax)
    val description = "Графік: " + series.joinToString("; ") { "${it.name}, точок ${it.points.size}" }

    fun xAt(pixel: Float, area: PlotArea): Double {
        val (low, high) = xBounds
        return low + ((pixel - area.left) / area.width).coerceIn(0f, 1f) * (high - low)
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { offset ->
                    val area = plotArea(size.width.toFloat(), size.height.toFloat(), this)
                    selectedX = if (selectedX != null) null else xAt(offset.x, area)
                })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        selectedX = xAt(offset.x, plotArea(size.width.toFloat(), size.height.toFloat(), this))
                    },
                    onHorizontalDrag = { change, _ ->
                        selectedX = xAt(change.position.x, plotArea(size.width.toFloat(), size.height.toFloat(), this))
                    }
                )
            }
    ) {
        val area = plotArea(size.width, size.height, this)
        fun mapX(x: Double) = area.left + ((x - xMin) / (xMax - xMin)).toFloat() * area.width
        fun mapY(y: Double) = area.bottom - ((y - scaleMin) / (scaleMax - scaleMin)).toFloat() * area.height
        val labelStyle = TextStyle(fontSize = 10.sp, color = textColor)

        for (tick in scale.ticks) {
            val y = mapY(tick)
            drawLine(gridColor, Offset(area.left, y), Offset(area.right, y), strokeWidth = 1.dp.toPx())
            val layout = textMeasurer.measure(yFormat(tick), labelStyle)
            drawText(layout, topLeft = Offset(area.left - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2f))
        }

        val ticksX = xTicks ?: ChartMath.niceScale(xMin, xMax, 6).ticks.filter { it in xMin..xMax }
        var lastRight = -Float.MAX_VALUE
        for (tick in ticksX) {
            val x = mapX(tick)
            val layout = textMeasurer.measure(xFormat(tick), labelStyle)
            val left = x - layout.size.width / 2f
            if (left > lastRight + 4.dp.toPx() && left >= 0f && left + layout.size.width <= size.width) {
                drawText(layout, topLeft = Offset(left, area.bottom + 6.dp.toPx()))
                lastRight = left + layout.size.width
            }
        }

        for (limit in limits) {
            val y = mapY(limit.value)
            drawLine(
                limit.color, Offset(area.left, y), Offset(area.right, y),
                strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            )
            val layout = textMeasurer.measure(limit.label, TextStyle(fontSize = 9.sp, color = limit.color))
            drawText(layout, topLeft = Offset(area.right - layout.size.width - 4.dp.toPx(), y - layout.size.height - 1.dp.toPx()))
        }

        clipRect(area.left, area.top - 4.dp.toPx(), area.left + area.width * progress.value + 4.dp.toPx(), area.bottom + 4.dp.toPx()) {
            for (line in series) {
                if (line.points.size < 2) continue
                val path = Path()
                line.points.forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(mapX(p.x), mapY(p.y)) else path.lineTo(mapX(p.x), mapY(p.y))
                }
                if (line.fill) {
                    val fillPath = Path().apply {
                        addPath(path)
                        lineTo(mapX(line.points.last().x), area.bottom)
                        lineTo(mapX(line.points.first().x), area.bottom)
                        close()
                    }
                    drawPath(fillPath, Brush.verticalGradient(listOf(line.color.copy(alpha = 0.30f), line.color.copy(alpha = 0f)), startY = area.top, endY = area.bottom))
                }
                drawPath(path, line.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        val selected = selectedX
        val reference = series.firstOrNull { it.points.isNotEmpty() }
        if (selected != null && reference != null) {
            val index = ChartMath.nearestIndex(reference.points.map { it.x }, selected)
            val anchorX = reference.points[index].x
            val x = mapX(anchorX)
            drawLine(textColor.copy(alpha = 0.6f), Offset(x, area.top), Offset(x, area.bottom), strokeWidth = 1.dp.toPx())
            val rows = ArrayList<Pair<Color, String>>()
            for (line in series) {
                if (line.points.isEmpty()) continue
                val point = line.points[ChartMath.nearestIndex(line.points.map { it.x }, anchorX)]
                drawCircle(surface, 5.dp.toPx(), Offset(mapX(point.x), mapY(point.y)))
                drawCircle(line.color, 3.5.dp.toPx(), Offset(mapX(point.x), mapY(point.y)))
                rows.add(line.color to "${line.name}: ${yFormat(point.y)} $unit".trim())
            }
            drawTooltip(textMeasurer, xFormat(anchorX), rows, x, area, surface, onSurface, gridColor)
        }
    }
}

private fun DrawScope.drawTooltip(
    textMeasurer: TextMeasurer,
    header: String,
    rows: List<Pair<Color, String>>,
    anchorX: Float,
    area: PlotArea,
    background: Color,
    textColor: Color,
    border: Color
) {
    val headerLayout = textMeasurer.measure(header, TextStyle(fontSize = 11.sp, color = textColor))
    val rowLayouts = rows.map { textMeasurer.measure(it.second, TextStyle(fontSize = 10.sp, color = textColor)) }
    val padding = 6.dp.toPx()
    val dot = 8.dp.toPx()
    val contentWidth = maxOf(headerLayout.size.width.toFloat(), rowLayouts.maxOfOrNull { it.size.width + dot + 4.dp.toPx() } ?: 0f)
    val width = contentWidth + padding * 2
    val height = headerLayout.size.height + rowLayouts.sumOf { it.size.height } + padding * 2 + rowLayouts.size * 2.dp.toPx()
    val left = if (anchorX + width + 8.dp.toPx() > size.width) anchorX - width - 8.dp.toPx() else anchorX + 8.dp.toPx()
    val top = area.top + 4.dp.toPx()
    drawRoundRect(background.copy(alpha = 0.96f), Offset(left, top), Size(width, height), CornerRadius(8.dp.toPx()))
    drawRoundRect(border, Offset(left, top), Size(width, height), CornerRadius(8.dp.toPx()), style = Stroke(1.dp.toPx()))
    drawText(headerLayout, topLeft = Offset(left + padding, top + padding))
    var y = top + padding + headerLayout.size.height + 2.dp.toPx()
    rowLayouts.forEachIndexed { i, layout ->
        drawCircle(rows[i].first, dot / 2f, Offset(left + padding + dot / 2f, y + layout.size.height / 2f))
        drawText(layout, topLeft = Offset(left + padding + dot + 4.dp.toPx(), y))
        y += layout.size.height + 2.dp.toPx()
    }
}

@Composable
fun CanvasBarChart(
    items: List<BarItem>,
    modifier: Modifier = Modifier,
    valueFormat: (Double) -> String = { formatChartNumber(it, 0) },
    unit: String = "",
    animationKey: Any? = Unit
) {
    val textMeasurer = rememberTextMeasurer()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 700))
    }
    var selected by remember { mutableStateOf<Int?>(null) }
    val maxValue = items.maxOfOrNull { it.value }?.takeIf { it > 0.0 } ?: 1.0
    val scale = ChartMath.niceScale(0.0, maxValue)
    val description = "Стовпчаста діаграма, стовпців ${items.size}"

    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .pointerInput(items) {
                detectTapGestures(onTap = { offset ->
                    val area = plotArea(size.width.toFloat(), size.height.toFloat(), this)
                    val slot = area.width / items.size.coerceAtLeast(1)
                    val index = ((offset.x - area.left) / slot).toInt()
                    selected = if (index in items.indices && index != selected) index else null
                })
            }
    ) {
        val area = plotArea(size.width, size.height, this)
        val slot = area.width / items.size.coerceAtLeast(1)
        val barWidth = slot * 0.62f
        val labelStyle = TextStyle(fontSize = 10.sp, color = textColor)
        for (tick in scale.ticks) {
            val y = area.bottom - ((tick - scale.min) / (scale.max - scale.min)).toFloat() * area.height
            drawLine(gridColor, Offset(area.left, y), Offset(area.right, y), strokeWidth = 1.dp.toPx())
            val layout = textMeasurer.measure(valueFormat(tick), labelStyle)
            drawText(layout, topLeft = Offset(area.left - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2f))
        }
        items.forEachIndexed { index, item ->
            val fraction = ((item.value - scale.min) / (scale.max - scale.min)).toFloat() * progress.value
            val barHeight = area.height * fraction
            val left = area.left + slot * index + (slot - barWidth) / 2f
            val isSelected = selected == index
            val color = if (selected == null || isSelected) item.color else item.color.copy(alpha = 0.35f)
            drawRoundRect(color, Offset(left, area.bottom - barHeight), Size(barWidth, barHeight), CornerRadius(4.dp.toPx()))
            if (items.size <= 12 || index % 2 == 0) {
                val layout = textMeasurer.measure(item.label, labelStyle)
                drawText(layout, topLeft = Offset(left + barWidth / 2f - layout.size.width / 2f, area.bottom + 6.dp.toPx()))
            }
            if (isSelected) {
                val text = "${valueFormat(item.value)} $unit".trim()
                val layout = textMeasurer.measure(text, TextStyle(fontSize = 11.sp, color = onSurface))
                val x = (left + barWidth / 2f - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, (area.bottom - barHeight - layout.size.height - 3.dp.toPx()).coerceAtLeast(0f)))
            }
        }
    }
}

@Composable
fun RankBarChart(
    items: List<BarItem>,
    modifier: Modifier = Modifier,
    valueFormat: (Double) -> String = { formatChartNumber(it, 0) },
    unit: String = ""
) {
    val maxValue = items.maxOfOrNull { it.value }?.takeIf { it > 0.0 } ?: 1.0
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (item in items) {
            val target = (item.value / maxValue).toFloat().coerceIn(0f, 1f)
            val fraction by animateFloatAsState(target, tween(600), label = "rank-bar")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(112.dp), maxLines = 1)
                Box(modifier = Modifier.weight(1f).height(16.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction.coerceAtLeast(0.01f))
                            .height(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(item.color)
                    )
                }
                Text("${valueFormat(item.value)} $unit".trim(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(76.dp))
            }
        }
    }
}

@Composable
fun CanvasDonutChart(
    slices: List<PieSlice>,
    modifier: Modifier = Modifier,
    centerTitle: String = "Всього",
    valueFormat: (Double) -> String = { formatChartNumber(it, 0) }
) {
    val textMeasurer = rememberTextMeasurer()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 800))
    }
    var selected by remember { mutableStateOf<Int?>(null) }
    val fractions = ChartMath.sliceFractions(slices.map { it.value })
    val total = slices.sumOf { it.value }
    val active = selected?.takeIf { it in slices.indices }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val description = "Кругова діаграма: " + slices.joinToString("; ") { "${it.label} ${valueFormat(it.value)}" }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .size(180.dp)
                .semantics { contentDescription = description }
                .pointerInput(slices) {
                    detectTapGestures(onTap = { offset ->
                        val dx = (offset.x - size.width / 2f).toDouble()
                        val dy = (offset.y - size.height / 2f).toDouble()
                        val stroke = 28.dp.toPx()
                        val ringRadius = (minOf(size.width, size.height) - (stroke / 2f + 6.dp.toPx()) * 2f) / 2f
                        val distance = hypot(dx, dy)
                        val onRing = distance >= ringRadius - stroke / 2f - 4.dp.toPx() &&
                            distance <= ringRadius + stroke / 2f + 8.dp.toPx()
                        val index = if (onRing) ChartMath.sliceAt(ChartMath.polarAngleDegrees(dx, dy), fractions) else null
                        selected = if (index == selected) null else index
                    })
                }
        ) {
            val stroke = 28.dp.toPx()
            val inset = stroke / 2f + 6.dp.toPx()
            val diameter = size.minDimension - inset * 2
            var start = -90f
            fractions.forEachIndexed { index, fraction ->
                val sweep = (fraction * 360.0).toFloat() * progress.value
                val isSelected = active == index
                val width = if (isSelected) stroke + 8.dp.toPx() else stroke
                val color = slices[index].color.copy(alpha = if (active == null || isSelected) 1f else 0.4f)
                if (sweep > 0.5f) {
                    drawArc(
                        color = color,
                        startAngle = start + 0.8f,
                        sweepAngle = (sweep - 1.6f).coerceAtLeast(0.5f),
                        useCenter = false,
                        topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f),
                        size = Size(diameter, diameter),
                        style = Stroke(width = width, cap = StrokeCap.Butt)
                    )
                }
                start += (fraction * 360.0).toFloat() * progress.value
            }
            val centerValue = if (active != null) valueFormat(slices[active].value) else valueFormat(total)
            val centerLabel = if (active != null) slices[active].label else centerTitle
            val valueLayout = textMeasurer.measure(centerValue, TextStyle(fontSize = 20.sp, color = onSurface))
            val labelLayout = textMeasurer.measure(centerLabel, TextStyle(fontSize = 11.sp, color = muted))
            drawText(valueLayout, topLeft = Offset(size.width / 2f - valueLayout.size.width / 2f, size.height / 2f - valueLayout.size.height))
            drawText(labelLayout, topLeft = Offset(size.width / 2f - labelLayout.size.width / 2f, size.height / 2f + 2.dp.toPx()))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            slices.forEachIndexed { index, slice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = if (selected == index) null else index }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(slice.color))
                    Text(slice.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        "${valueFormat(slice.value)} · ${formatChartNumber(fractions[index] * 100.0, 0)}%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
