@file:OptIn(ExperimentalTextApi::class)

package ua.kpi.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import ua.kpi.sensors.processing.OrientationMath
import ua.kpi.stations.geo.GeoMath

@Composable
fun CompassView(azimuthDeg: Double?, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var continuous by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(azimuthDeg) {
        if (azimuthDeg != null) {
            val delta = OrientationMath.shortestDelta(continuous.toDouble(), azimuthDeg).toFloat()
            if (abs(delta) > 0.01f) continuous += delta
        }
    }
    val angle by animateFloatAsState(continuous, tween(250), label = "compass")
    val heading = azimuthDeg?.let { OrientationMath.normalizeDegrees(it) }
    val text = if (heading == null) "-" else "${heading.toInt()}° ${GeoMath.compassDirection(heading)}"

    Column(
        modifier = modifier.semantics { contentDescription = "Компас: $text" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) / 2f - 6.dp.toPx()
            drawCircle(track, radius, center)
            drawCircle(muted, radius, center, style = Stroke(2.dp.toPx()))
            rotate(degrees = -angle, pivot = center) {
                for (mark in 0 until 360 step 10) {
                    val long = mark % 30 == 0
                    val length = if (long) 12.dp.toPx() else 6.dp.toPx()
                    rotate(degrees = mark.toFloat(), pivot = center) {
                        drawLine(
                            muted,
                            Offset(center.x, center.y - radius + 2.dp.toPx()),
                            Offset(center.x, center.y - radius + 2.dp.toPx() + length),
                            strokeWidth = if (long) 2.dp.toPx() else 1.dp.toPx()
                        )
                    }
                }
                val letters = listOf("Пн" to 0f, "Сх" to 90f, "Пд" to 180f, "Зх" to 270f)
                for ((letter, mark) in letters) {
                    val layout = textMeasurer.measure(
                        letter,
                        TextStyle(fontSize = 16.sp, color = if (mark == 0f) StatusColors.critical else ink)
                    )
                    rotate(degrees = mark, pivot = center) {
                        rotate(degrees = -mark + angle, pivot = Offset(center.x, center.y - radius * 0.72f)) {
                            drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - radius * 0.72f - layout.size.height / 2f))
                        }
                    }
                }
                val north = Path().apply {
                    moveTo(center.x, center.y - radius * 0.5f)
                    lineTo(center.x - 7.dp.toPx(), center.y)
                    lineTo(center.x + 7.dp.toPx(), center.y)
                    close()
                }
                drawPath(north, StatusColors.critical)
                val south = Path().apply {
                    moveTo(center.x, center.y + radius * 0.5f)
                    lineTo(center.x - 7.dp.toPx(), center.y)
                    lineTo(center.x + 7.dp.toPx(), center.y)
                    close()
                }
                drawPath(south, muted)
            }
            val pointer = Path().apply {
                moveTo(center.x, center.y - radius - 2.dp.toPx())
                lineTo(center.x - 8.dp.toPx(), center.y - radius + 14.dp.toPx())
                lineTo(center.x + 8.dp.toPx(), center.y - radius + 14.dp.toPx())
                close()
            }
            drawPath(pointer, ink)
            drawCircle(ink, 5.dp.toPx(), center)
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
