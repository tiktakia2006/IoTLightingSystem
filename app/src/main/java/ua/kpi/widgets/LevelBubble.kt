package ua.kpi.widgets

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Locale
import ua.kpi.sensors.processing.Tilt

private val UK: Locale = Locale.forLanguageTag("uk-UA")

@Composable
fun LevelBubble(
    offsetX: Double,
    offsetY: Double,
    tilt: Tilt?,
    isLevel: Boolean,
    modifier: Modifier = Modifier
) {
    val ring = MaterialTheme.colorScheme.outline
    val track = MaterialTheme.colorScheme.surfaceVariant
    val x by animateFloatAsState(offsetX.toFloat(), spring(stiffness = Spring.StiffnessMediumLow), label = "bubble-x")
    val y by animateFloatAsState(offsetY.toFloat(), spring(stiffness = Spring.StiffnessMediumLow), label = "bubble-y")
    val bubbleColor = if (isLevel) StatusColors.normal else StatusColors.warning
    val text = if (tilt == null) "Датчик недоступний" else String.format(UK, "Нахил: %.1f° / %.1f°", tilt.pitchDeg, tilt.rollDeg)
    val description = if (tilt == null) "Рівень: датчик недоступний" else "Рівень: $text, ${if (isLevel) "горизонтально" else "є нахил"}"

    Column(
        modifier = modifier.semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) / 2f - 6.dp.toPx()
            drawCircle(track, radius, center)
            drawCircle(ring, radius, center, style = Stroke(2.dp.toPx()))
            drawCircle(ring, radius * 0.66f, center, style = Stroke(1.dp.toPx()))
            drawCircle(ring, radius * 0.33f, center, style = Stroke(1.dp.toPx()))
            drawLine(ring, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), strokeWidth = 1.dp.toPx())
            drawLine(ring, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), strokeWidth = 1.dp.toPx())
            val bubbleRadius = radius * 0.16f
            val travel = radius - bubbleRadius - 4.dp.toPx()
            var dx = x * travel
            var dy = y * travel
            val distance = kotlin.math.hypot(dx, dy)
            if (distance > travel) {
                dx *= travel / distance
                dy *= travel / distance
            }
            val bubble = Offset(center.x + dx, center.y + dy)
            drawCircle(bubbleColor.copy(alpha = 0.35f), bubbleRadius * 1.5f, bubble)
            drawCircle(bubbleColor, bubbleRadius, bubble)
        }
        Text(text, style = MaterialTheme.typography.titleSmall)
        Text(if (isLevel) "Поверхня горизонтальна" else "Вирівняйте пристрій", style = MaterialTheme.typography.labelMedium)
    }
}
